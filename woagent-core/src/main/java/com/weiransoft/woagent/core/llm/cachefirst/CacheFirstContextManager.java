package com.weiransoft.woagent.core.llm.cachefirst;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * 缓存优先上下文管理器
 *
 * 核心设计理念来自 Reasonix 框架的 Pillar 1 — Cache-First Loop，
 * 将每次 LLM 请求的上下文划分为三个严格不变的区域：
 *
 * <pre>
 * ┌─────────────────────────────────────────────────┐
 * │ IMMUTABLE PREFIX  (不可变前缀)                    │
 * │ system + tool_specs + few_shots                  │
 * │ 整个会话周期内冻结不变，作为缓存命中的核心靶子        │
 * ├─────────────────────────────────────────────────┤
 * │ APPEND-ONLY LOG  (仅追加日志)                     │
 * │ [user₁][assistant₁][tool₁]...                    │
 * │ 只能追加不能修改，旧轮次作为新轮次的前缀复用          │
 * ├─────────────────────────────────────────────────┤
 * │ VOLATILE SCRATCH  (易失草稿)                      │
 * │ R1 推理链、临时 plan state                        │
 * │ 每轮重置，绝不发给上游模型，避免污染缓存前缀          │
 * └─────────────────────────────────────────────────┘
 * </pre>
 *
 * DeepSeek 的前缀缓存是基于字节匹配的：如果新请求的字节前缀与上一次请求完全相同，
 * 则该匹配部分的 Token 不收费。缓存命中部分的输入 Token 仅收取约 10% 的费用。
 *
 * 这个类确保：
 * 1. 系统提示词和工具定义在会话期间永远不变（不可变前缀）
 * 2. 历史对话严格只追加不修改（仅追加日志）
 * 3. R1 推理过程和临时状态每轮重置（易失草稿）
 *
 * 线程安全说明：
 * - 使用 ReadWriteLock 保护前缀和日志，允许多读单写
 * - 哈希计算和序列化在锁内完成，保证字节级一致性
 *
 * @author woagent
 */
public class CacheFirstContextManager {

    private static final Logger logger = LoggerFactory.getLogger(CacheFirstContextManager.class);

    /** 会话唯一标识 */
    private final String sessionId;

    /** 不可变前缀：存储系统提示词、工具定义、few-shot 示例等 */
    private final List<Map<String, String>> immutablePrefix;

    /** 仅追加日志：存储对话历史 */
    private final List<Map<String, String>> appendOnlyLog;

    /** 易失草稿：存储 R1 推理链和临时 plan state，每轮开始前自动清空 */
    private final Map<String, Object> volatileScratch;

    /** 不可变前缀的 SHA-256 哈希值，用于快速检测前缀是否被意外修改 */
    private String prefixHash;

    /** 前缀是否已冻结，一旦冻结不可变前缀不能再修改 */
    private boolean prefixFrozen;

    /** 读写锁：保护前缀和日志的并发访问 */
    private final ReadWriteLock lock;

    /** 序列化分隔符，用于计算前缀哈希 */
    private static final String SERIALIZATION_DELIMITER = "\n<<MSG>>\n";

    /**
     * 构造方法
     *
     * @param sessionId 会话唯一标识
     */
    public CacheFirstContextManager(String sessionId) {
        this.sessionId = sessionId;
        this.immutablePrefix = new ArrayList<>();
        this.appendOnlyLog = new ArrayList<>();
        this.volatileScratch = new LinkedHashMap<>();
        this.prefixFrozen = false;
        this.lock = new ReentrantReadWriteLock();
        logger.debug("CacheFirstContextManager 初始化完成, sessionId={}", sessionId);
    }

    /**
     * 向不可变前缀添加消息
     * 仅在前缀未冻结时可用，冻结后调用将抛出 IllegalStateException
     *
     * @param role    消息角色（system、tool 等）
     * @param content 消息内容
     * @throws IllegalStateException 如果前缀已冻结
     */
    public void addToPrefix(String role, String content) {
        lock.writeLock().lock();
        try {
            if (prefixFrozen) {
                throw new IllegalStateException("不可变前缀已冻结，无法添加新消息");
            }
            Map<String, String> message = new LinkedHashMap<>();
            message.put("role", role);
            message.put("content", content);
            immutablePrefix.add(message);
            logger.debug("添加前缀消息: role={}, contentLen={}", role, content != null ? content.length() : 0);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 冻结不可变前缀
     * 冻结后计算 SHA-256 哈希，后续所有 addToPrefix 调用都将抛出异常
     */
    public void freezePrefix() {
        lock.writeLock().lock();
        try {
            if (prefixFrozen) {
                return;
            }
            prefixFrozen = true;
            prefixHash = computePrefixHash();
            logger.info("不可变前缀已冻结, hash={}, messageCount={}", prefixHash, immutablePrefix.size());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 向仅追加日志添加消息
     * 线程安全，支持并发追加
     *
     * @param role    消息角色（user、assistant、tool 等）
     * @param content 消息内容
     */
    public void appendToLog(String role, String content) {
        lock.writeLock().lock();
        try {
            Map<String, String> message = new LinkedHashMap<>();
            message.put("role", role);
            message.put("content", content);
            appendOnlyLog.add(message);
            logger.debug("追加日志消息: role={}, logSize={}", role, appendOnlyLog.size());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 向仅追加日志批量添加消息
     *
     * @param messages 消息列表，每个 Map 包含 role 和 content 键
     */
    public void appendToLogBatch(List<Map<String, String>> messages) {
        lock.writeLock().lock();
        try {
            for (Map<String, String> msg : messages) {
                Map<String, String> message = new LinkedHashMap<>();
                message.put("role", msg.getOrDefault("role", "unknown"));
                message.put("content", msg.getOrDefault("content", ""));
                appendOnlyLog.add(message);
            }
            logger.debug("批量追加日志消息: count={}, totalSize={}", messages.size(), appendOnlyLog.size());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 清空易失草稿
     * 每轮 LLM 调用开始前调用，确保 R1 推理链和临时状态不会污染缓存前缀
     */
    public void clearScratch() {
        lock.writeLock().lock();
        try {
            volatileScratch.clear();
            logger.debug("易失草稿已清空, sessionId={}", sessionId);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 向易失草稿写入键值对
     * 用于存储 R1 推理链、临时 plan state 等每轮重置的数据
     *
     * @param key   草稿键
     * @param value 草稿值
     */
    public void putScratch(String key, Object value) {
        lock.writeLock().lock();
        try {
            volatileScratch.put(key, value);
            logger.debug("写入易失草稿: key={}, sessionId={}", key, sessionId);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 从易失草稿读取值
     * 线程安全，使用读锁保护
     *
     * @param key 草稿键
     * @return 对应的值，不存在则返回 null
     */
    public Object getScratch(String key) {
        lock.readLock().lock();
        try {
            return volatileScratch.get(key);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 深度不可变包装：把可变 LinkedHashMap 转换为不可变 Map，并放入 unmodifiableList
     * 防止调用方通过获取的 Map 引用修改内部状态
     *
     * @param source 原始可变 Map
     * @return 不可变 Map
     */
    private static Map<String, String> deepUnmodifiable(Map<String, String> source) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }

    /**
     * 构建完整的 LLM 请求消息列表
     * 将不可变前缀 + 仅追加日志合并为按序排列的消息列表
     * 易失草稿不包含在输出中，避免污染缓存前缀
     *
     * <p>消息顺序：不可变前缀（system/tool_specs/few_shots） → 仅追加日志（对话历史）</p>
     *
     * @return 不可修改的消息列表，保证字节级前缀一致性
     */
    public List<Map<String, String>> buildMessages() {
        lock.readLock().lock();
        try {
            // 深度拷贝 + 不可变包装：避免调用方获取的 List/Map 引用意外修改内部状态
            List<Map<String, String>> result = new ArrayList<>(immutablePrefix.size() + appendOnlyLog.size());
            for (Map<String, String> msg : immutablePrefix) {
                result.add(deepUnmodifiable(msg));
            }
            for (Map<String, String> msg : appendOnlyLog) {
                result.add(deepUnmodifiable(msg));
            }
            return Collections.unmodifiableList(result);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 获取不可变前缀的消息列表（只读视图）
     * 用于调试和日志输出
     *
     * @return 不可修改的前缀消息列表
     */
    public List<Map<String, String>> getImmutablePrefix() {
        lock.readLock().lock();
        try {
            List<Map<String, String>> snapshot = new ArrayList<>(immutablePrefix.size());
            for (Map<String, String> msg : immutablePrefix) {
                snapshot.add(deepUnmodifiable(msg));
            }
            return Collections.unmodifiableList(snapshot);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 获取仅追加日志的消息列表（只读视图）
     * 用于调试和日志输出
     *
     * @return 不可修改的日志消息列表
     */
    public List<Map<String, String>> getAppendOnlyLog() {
        lock.readLock().lock();
        try {
            // 深度不可变包装：与 buildMessages 保持一致的安全语义
            List<Map<String, String>> snapshot = new ArrayList<>(appendOnlyLog.size());
            for (Map<String, String> msg : appendOnlyLog) {
                snapshot.add(deepUnmodifiable(msg));
            }
            return Collections.unmodifiableList(snapshot);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 获取当前仅追加日志的消息数量
     *
     * @return 日志消息数量
     */
    public int getLogSize() {
        lock.readLock().lock();
        try {
            return appendOnlyLog.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 获取当前不可变前缀的消息数量
     *
     * @return 前缀消息数量
     */
    public int getPrefixSize() {
        lock.readLock().lock();
        try {
            return immutablePrefix.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 计算不可变前缀的 SHA-256 哈希值
     * 将前缀中所有消息按序拼接（使用 SERIALIZATION_DELIMITER 分隔），
     * 然后对拼接结果计算 SHA-256 哈希，用于检测前缀是否被意外修改
     *
     * <p>序列化格式：role1<<MSG>>content1\n<<MSG>>\nrole2<<MSG>>content2\n<<MSG>>\n...</p>
     *
     * @return SHA-256 哈希的十六进制字符串表示
     */
    private String computePrefixHash() {
        lock.readLock().lock();
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < immutablePrefix.size(); i++) {
                Map<String, String> msg = immutablePrefix.get(i);
                if (i > 0) {
                    sb.append(SERIALIZATION_DELIMITER);
                }
                sb.append(msg.getOrDefault("role", ""));
                sb.append(SERIALIZATION_DELIMITER);
                sb.append(msg.getOrDefault("content", ""));
            }
            byte[] hashBytes = MessageDigest.getInstance("SHA-256")
                    .digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            logger.error("SHA-256 算法不可用，无法计算前缀哈希", e);
            return "ERROR-" + System.currentTimeMillis();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 验证不可变前缀的完整性
     * 重新计算哈希并与冻结时的哈希比对，检测前缀是否被意外修改
     *
     * @return true 表示前缀完整未被篡改，false 表示前缀已被修改
     */
    public boolean verifyPrefixIntegrity() {
        lock.readLock().lock();
        try {
            if (!prefixFrozen || prefixHash == null) {
                logger.warn("前缀尚未冻结，无法验证完整性, sessionId={}", sessionId);
                return false;
            }
            String currentHash = computePrefixHash();
            boolean valid = prefixHash.equals(currentHash);
            if (!valid) {
                logger.error("前缀完整性校验失败! expected={}, actual={}, sessionId={}",
                        prefixHash, currentHash, sessionId);
            }
            return valid;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 获取会话唯一标识
     *
     * @return 会话ID
     */
    public String getSessionId() {
        return sessionId;
    }

    /**
     * 获取不可变前缀的 SHA-256 哈希值
     * 仅在前缀冻结后有效，冻结前返回 null
     *
     * @return 前缀哈希值，或 null（未冻结时）
     */
    public String getPrefixHash() {
        return prefixHash;
    }

    /**
     * 检查不可变前缀是否已冻结
     *
     * @return true 表示前缀已冻结，不可再添加消息
     */
    public boolean isPrefixFrozen() {
        return prefixFrozen;
    }

    @Override
    public String toString() {
        return "CacheFirstContextManager{" +
                "sessionId='" + sessionId + '\'' +
                ", prefixSize=" + immutablePrefix.size() +
                ", logSize=" + appendOnlyLog.size() +
                ", scratchSize=" + volatileScratch.size() +
                ", prefixFrozen=" + prefixFrozen +
                ", prefixHash='" + prefixHash + '\'' +
                '}';
    }
}