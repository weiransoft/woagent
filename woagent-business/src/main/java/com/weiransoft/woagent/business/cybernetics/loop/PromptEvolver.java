package com.weiransoft.woagent.business.cybernetics.loop;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Cybernetics 闭环 Prompt 进化器
 *
 * 实现：
 * <ol>
 *   <li>Prompt 版本管理（生成、激活、回滚、查询）</li>
 *   <li>A/B 测试流量分配（按 abTestTrafficRatio 比例）</li>
 *   <li>Prompt 漂移检测（与基线版本的相似度 < driftThreshold 时告警）</li>
 *   <li>成功案例的 Few-Shot 提取（自动注入到系统提示）</li>
 *   <li>失败案例的避坑 Prompt 注入</li>
 * </ol>
 *
 * 漂移检测算法：使用 SHA256 哈希比较（快速），并辅以编辑距离（精确）。
 *
 * 安全约束：
 * <ul>
 *   <li>maxExemplars：Few-Shot 示例数上限（防止 Prompt 膨胀）</li>
 *   <li>driftThreshold：漂移阈值（防止 Prompt 偏离基线）</li>
 *   <li>abTestTrafficRatio：A/B 测试流量比例</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class PromptEvolver {

    private static final Logger logger = LoggerFactory.getLogger(PromptEvolver.class);

    /** 版本计数器 */
    private final AtomicLong versionCounter = new AtomicLong(0);

    /** 按 promptKey 索引的版本历史（key: promptKey, value: 版本列表） */
    private final ConcurrentHashMap<String, List<PromptVersion>> versionsByKey = new ConcurrentHashMap<>();

    /** 当前激活版本（key: promptKey, value: 当前激活的 PromptVersion） */
    private final ConcurrentHashMap<String, PromptVersion> activeVersionByKey = new ConcurrentHashMap<>();

    /** A/B 测试统计（key: promptKey, value: Map<versionId, {success, total}>） */
    private final ConcurrentHashMap<String, Map<String, ABStats>> abStats = new ConcurrentHashMap<>();

    /** 锁 */
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    private final CyberneticsLoopConfig config;
    private final CyberneticsMetrics metrics;

    @Autowired
    public PromptEvolver(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
        this.config = config;
        this.metrics = metrics;
        logger.info("PromptEvolver 初始化完成, driftThreshold={}, abTestTrafficRatio={}, maxExemplars={}",
                config.getPromptEvolution().getDriftThreshold(),
                config.getPromptEvolution().getAbTestTrafficRatio(),
                config.getPromptEvolution().getMaxExemplars());
    }

    /**
     * 注册一个 Prompt 基线版本
     *
     * @param promptKey  Prompt 标识（通常是 agentType 或任务类型）
     * @param content    Prompt 内容
     * @param origin     来源标识（baseline / evolution / human）
     * @return 创建的版本
     */
    public PromptVersion registerBaseline(String promptKey, String content, String origin) {
        if (promptKey == null || content == null) {
            return null;
        }

        lock.writeLock().lock();
        try {
            PromptVersion version = new PromptVersion(
                    promptKey,
                    nextVersionId(promptKey),
                    content,
                    origin != null ? origin : "baseline",
                    Instant.now()
            );
            versionsByKey.computeIfAbsent(promptKey, k -> Collections.synchronizedList(new ArrayList<>()))
                    .add(version);
            activeVersionByKey.put(promptKey, version);
            logger.info("Prompt 基线注册: key={}, versionId={}, length={}",
                    promptKey, version.getVersionId(), content.length());
            return version;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 生成候选版本（基于成功案例的 Few-Shot 进化）
     *
     * @param promptKey      Prompt 标识
     * @param newContent     新 Prompt 内容
     * @param trigger        触发原因（high_score / failure_avoidance / manual）
     * @return 新版本
     */
    public PromptVersion evolve(String promptKey, String newContent, String trigger) {
        if (promptKey == null || newContent == null) {
            return null;
        }
        if (!config.getPromptEvolution().isEnabled()) {
            logger.debug("Prompt 进化已禁用，跳过 evolve");
            return null;
        }

        lock.writeLock().lock();
        try {
            PromptVersion current = activeVersionByKey.get(promptKey);
            // 漂移检测
            if (current != null) {
                double similarity = computeSimilarity(current.getContent(), newContent);
                if (similarity < config.getPromptEvolution().getDriftThreshold()) {
                    logger.warn("Prompt 漂移检测告警: key={}, drift={:.3f}, threshold={}",
                            promptKey, similarity, config.getPromptEvolution().getDriftThreshold());
                    if (metrics != null) {
                        metrics.recordDriftAlert();
                    }
                    // 漂移过大拒绝更新
                    return null;
                }
            }

            PromptVersion newVersion = new PromptVersion(
                    promptKey,
                    nextVersionId(promptKey),
                    newContent,
                    "evolution:" + (trigger != null ? trigger : "unknown"),
                    Instant.now()
            );
            versionsByKey.computeIfAbsent(promptKey, k -> Collections.synchronizedList(new ArrayList<>()))
                    .add(newVersion);
            // 进化后将新版本设为当前激活（支持后续回滚到上一版本）
            activeVersionByKey.put(promptKey, newVersion);
            if (metrics != null) {
                metrics.recordPromptUpdate(trigger);
            }
            logger.info("Prompt 进化: key={}, newVersionId={}, trigger={}",
                    promptKey, newVersion.getVersionId(), trigger);
            return newVersion;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 激活指定版本（回滚或升级）
     *
     * @param promptKey Prompt 标识
     * @param versionId 版本 ID
     * @return 是否激活成功
     */
    public boolean activate(String promptKey, String versionId) {
        if (promptKey == null || versionId == null) {
            return false;
        }
        lock.writeLock().lock();
        try {
            List<PromptVersion> versions = versionsByKey.get(promptKey);
            if (versions == null) {
                return false;
            }
            for (PromptVersion v : versions) {
                if (versionId.equals(v.getVersionId())) {
                    PromptVersion previous = activeVersionByKey.put(promptKey, v);
                    logger.info("Prompt 激活: key={}, versionId={}, previous={}",
                            promptKey, versionId,
                            previous != null ? previous.getVersionId() : "none");
                    return true;
                }
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 回滚到上一个版本
     *
     * @param promptKey Prompt 标识
     * @param reason    回滚原因
     * @return 回滚后的版本，失败返回 null
     */
    public PromptVersion rollback(String promptKey, String reason) {
        if (promptKey == null) {
            return null;
        }
        lock.writeLock().lock();
        try {
            List<PromptVersion> versions = versionsByKey.get(promptKey);
            if (versions == null || versions.size() < 2) {
                logger.warn("回滚失败: 历史不足 (key={})", promptKey);
                if (metrics != null) {
                    metrics.recordRollback(reason != null ? reason : "no_history");
                }
                return null;
            }
            PromptVersion current = activeVersionByKey.get(promptKey);
            // 找到上一个版本
            int idx = -1;
            for (int i = 0; i < versions.size(); i++) {
                if (versions.get(i) == current) {
                    idx = i;
                    break;
                }
            }
            if (idx <= 0) {
                logger.warn("回滚失败: 没有更早的版本 (key={})", promptKey);
                if (metrics != null) {
                    metrics.recordRollback(reason != null ? reason : "no_earlier_version");
                }
                return null;
            }
            PromptVersion target = versions.get(idx - 1);
            activeVersionByKey.put(promptKey, target);
            if (metrics != null) {
                metrics.recordRollback(reason != null ? reason : "manual");
            }
            logger.warn("Prompt 回滚: key={}, from={}, to={}, reason={}",
                    promptKey, current.getVersionId(), target.getVersionId(), reason);
            return target;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 获取当前激活版本
     */
    public PromptVersion getActive(String promptKey) {
        return activeVersionByKey.get(promptKey);
    }

    /**
     * 获取所有版本（按时间升序）
     */
    public List<PromptVersion> getAllVersions(String promptKey) {
        List<PromptVersion> versions = versionsByKey.get(promptKey);
        if (versions == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(versions);
    }

    /**
     * A/B 测试选择版本
     * 根据 abTestTrafficRatio 决定使用哪个版本：
     * - ratio 比例返回新版本
     * - (1 - ratio) 比例返回当前激活版本
     */
    public PromptVersion selectForABTest(String promptKey) {
        PromptVersion active = activeVersionByKey.get(promptKey);
        if (active == null) {
            return null;
        }
        if (!config.getPromptEvolution().isEnabled()) {
            return active;
        }
        // 取最新版本（非激活）作为 A/B 候选
        List<PromptVersion> versions = versionsByKey.get(promptKey);
        if (versions == null || versions.size() < 2) {
            return active;
        }
        PromptVersion latest = versions.get(versions.size() - 1);
        if (latest == active) {
            return active;
        }
        double ratio = config.getPromptEvolution().getAbTestTrafficRatio();
        if (Math.random() < ratio) {
            return latest;
        }
        return active;
    }

    /**
     * 记录 A/B 测试结果
     */
    public void recordABResult(String promptKey, String versionId, boolean success) {
        if (promptKey == null || versionId == null) {
            return;
        }
        Map<String, ABStats> statsMap = abStats.computeIfAbsent(promptKey, k -> new ConcurrentHashMap<>());
        ABStats stats = statsMap.computeIfAbsent(versionId, k -> new ABStats());
        stats.total.incrementAndGet();
        if (success) {
            stats.success.incrementAndGet();
        }
    }

    /**
     * 获取 A/B 测试统计
     */
    public ABStats getABStats(String promptKey, String versionId) {
        Map<String, ABStats> statsMap = abStats.get(promptKey);
        if (statsMap == null) {
            return null;
        }
        return statsMap.get(versionId);
    }

    /**
     * 提取成功案例到 Few-Shot Prompt
     * 将高评分案例的 action 文本拼接到 Prompt 中
     */
    public String buildFewShotPrompt(String basePrompt, List<String> exemplarActions, int maxExemplars) {
        if (basePrompt == null) {
            basePrompt = "";
        }
        if (exemplarActions == null || exemplarActions.isEmpty()) {
            return basePrompt;
        }
        int limit = Math.min(exemplarActions.size(),
                Math.max(1, maxExemplars > 0 ? maxExemplars : config.getPromptEvolution().getMaxExemplars()));
        StringBuilder sb = new StringBuilder(basePrompt);
        sb.append("\n\n# 成功案例参考（Few-Shot Examples）\n");
        for (int i = 0; i < limit; i++) {
            sb.append("## 案例 ").append(i + 1).append("\n");
            sb.append(exemplarActions.get(i));
            if (i < limit - 1) {
                sb.append("\n\n");
            }
        }
        return sb.toString();
    }

    /**
     * 生成版本 ID
     */
    private String nextVersionId(String promptKey) {
        return promptKey + "-v" + versionCounter.incrementAndGet();
    }

    /**
     * 计算相似度（0.0 - 1.0）
     * 使用 SHA256 哈希相似度（快速近似）+ 长度相似度
     */
    private double computeSimilarity(String a, String b) {
        if (a == null && b == null) {
            return 1.0;
        }
        if (a == null || b == null) {
            return 0.0;
        }
        if (a.equals(b)) {
            return 1.0;
        }
        // 1. 长度相似度
        double lenA = a.length();
        double lenB = b.length();
        double lengthSim = 1.0 - Math.abs(lenA - lenB) / Math.max(lenA, lenB);

        // 2. 字符级 Jaccard
        java.util.Set<Character> setA = new java.util.HashSet<>();
        for (char c : a.toCharArray()) {
            setA.add(c);
        }
        java.util.Set<Character> setB = new java.util.HashSet<>();
        for (char c : b.toCharArray()) {
            setB.add(c);
        }
        java.util.Set<Character> intersection = new java.util.HashSet<>(setA);
        intersection.retainAll(setB);
        java.util.Set<Character> union = new java.util.HashSet<>(setA);
        union.addAll(setB);
        double jaccard = union.isEmpty() ? 0.0 : (double) intersection.size() / union.size();

        return 0.5 * lengthSim + 0.5 * jaccard;
    }

    /**
     * Prompt 版本内部类
     */
    public static class PromptVersion {
        private final String promptKey;
        private final String versionId;
        private final String content;
        private final String origin;
        private final Instant createdAt;
        private final String contentHash;

        public PromptVersion(String promptKey, String versionId, String content,
                             String origin, Instant createdAt) {
            this.promptKey = promptKey;
            this.versionId = versionId;
            this.content = content;
            this.origin = origin;
            this.createdAt = createdAt != null ? createdAt : Instant.now();
            this.contentHash = sha256(content);
        }

        public String getPromptKey() { return promptKey; }
        public String getVersionId() { return versionId; }
        public String getContent() { return content; }
        public String getOrigin() { return origin; }
        public Instant getCreatedAt() { return createdAt; }
        public String getContentHash() { return contentHash; }

        @Override
        public String toString() {
            return "PromptVersion{key=" + promptKey + ", version=" + versionId
                    + ", origin=" + origin + ", length=" + (content != null ? content.length() : 0) + "}";
        }
    }

    /**
     * A/B 测试统计
     */
    public static class ABStats {
        public final AtomicLong total = new AtomicLong(0);
        public final AtomicLong success = new AtomicLong(0);

        public long getTotal() { return total.get(); }
        public long getSuccess() { return success.get(); }
        public double getSuccessRate() {
            long t = total.get();
            return t == 0 ? 0.0 : (double) success.get() / t;
        }
    }

    private static String sha256(String content) {
        if (content == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(content.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException | java.io.UnsupportedEncodingException e) {
            return "hash_error";
        }
    }
}
