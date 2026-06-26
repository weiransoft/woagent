package com.weiransoft.woagent.core.benchmark;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * LLM 调用微基准测试
 *
 * 评估 LLM 调用路径上关键操作的开销：
 * - 缓存键生成（SHA-256）
 * - 缓存命中 vs 缓存未命中
 * - Token 估算
 * - 消息构造
 * - 提示词构建
 *
 * 注意：此基准不发起真实网络请求，仅模拟本地 LLM 调用路径。
 *
 * 运行方式：
 *   mvn test-compile
 *   java -cp target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout) org.openjdk.jmh.Main LLMBenchmark
 *
 * 报告输出：
 *   target/jmh-results/llm-benchmark.json
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Fork(2)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class LLMBenchmark {

    @Param({"100", "500", "2000"})
    private int promptLength;

    @Param({"1000", "10000"})
    private int cacheSize;

    private String systemPrompt;
    private String userPrompt;
    private Cache<String, String> responseCache;
    private Map<String, String> hashMapCache;
    private String[] keys;
    private String[] values;

    @Setup(Level.Trial)
    public void setup() {
        // 准备测试数据
        systemPrompt = generateTextOfLength(promptLength);
        userPrompt = "请帮我分析以下问题：" + generateTextOfLength(promptLength / 2);

        // 初始化 Caffeine 缓存
        responseCache = Caffeine.newBuilder()
                .maximumSize(cacheSize)
                .recordStats()
                .build();

        // 初始化 HashMap 参考
        hashMapCache = new HashMap<>(cacheSize);

        // 预填充缓存，模拟 80% 命中率
        keys = new String[cacheSize];
        values = new String[cacheSize];
        for (int i = 0; i < cacheSize; i++) {
            String sys = generateTextOfLength(promptLength / 2) + "-" + i;
            String user = "user-input-" + i;
            String key = generateCacheKey(sys, user);
            String value = "Response for prompt " + i + ": " + generateTextOfLength(200);
            keys[i] = key;
            values[i] = value;
            // 仅填充 80% 的缓存
            if (i < cacheSize * 0.8) {
                responseCache.put(key, value);
                hashMapCache.put(key, value);
            }
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        responseCache.invalidateAll();
        hashMapCache.clear();
    }

    /**
     * 基准1：SHA-256 缓存键生成
     * 真实 LLM 调用每次都需要计算 prompt 哈希
     */
    @Benchmark
    public String sha256_GenerateKey() {
        return generateCacheKey(systemPrompt, userPrompt);
    }

    /**
     * 基准2：简单哈希缓存键生成（参考）
     */
    @Benchmark
    public String simple_GenerateKey() {
        return (systemPrompt + "|" + userPrompt).hashCode() + "";
    }

    /**
     * 基准3：Caffeine 缓存命中（同步）
     * 真实场景：用户问题命中缓存，跳过 LLM 调用
     */
    @Benchmark
    public String caffeine_CacheHit() {
        // 80% 命中
        int idx = (int) (Math.random() * cacheSize * 0.8);
        return responseCache.getIfPresent(keys[idx]);
    }

    /**
     * 基准4：HashMap 缓存命中（参考）
     */
    @Benchmark
    public String hashMap_CacheHit() {
        int idx = (int) (Math.random() * cacheSize * 0.8);
        return hashMapCache.get(keys[idx]);
    }

    /**
     * 基准5：缓存写入（Caffeine）
     */
    @Benchmark
    public void caffeine_CachePut() {
        int idx = (int) (Math.random() * cacheSize);
        responseCache.put(keys[idx], values[idx]);
    }

    /**
     * 基准6：缓存写入（HashMap）
     */
    @Benchmark
    public void hashMap_CachePut() {
        int idx = (int) (Math.random() * cacheSize);
        hashMapCache.put(keys[idx], values[idx]);
    }

    /**
     * 基准7：Token 估算（基于字符数）
     */
    @Benchmark
    public int tokenEstimation_CharBased() {
        int totalChars = systemPrompt.length() + userPrompt.length();
        // 经验值：英文 4 字符 ≈ 1 token，中文 1 字符 ≈ 1.5 token
        return totalChars / 4;
    }

    /**
     * 基准8：提示词拼接
     * 真实场景：将系统提示、用户输入、历史消息拼接为 LLM 请求
     */
    @Benchmark
    public String promptBuilding_Concat() {
        StringBuilder sb = new StringBuilder(systemPrompt.length() + userPrompt.length() + 100);
        sb.append("System: ").append(systemPrompt).append("\n");
        sb.append("User: ").append(userPrompt).append("\n");
        sb.append("Assistant: ");
        return sb.toString();
    }

    /**
     * 基准9：消息对象创建
     * 真实场景：构建 Spring AI Message 列表
     */
    @Benchmark
    public Object[] messageConstruction() {
        Object[] messages = new Object[2];
        messages[0] = new SimulatedSystemMessage(systemPrompt);
        messages[1] = new SimulatedUserMessage(userPrompt);
        return messages;
    }

    /**
     * 基准10：完整 LLM 调用路径模拟
     * 包含：键生成 + 缓存查找 + 模拟响应
     */
    @Benchmark
    public String fullLLMCallSimulation_CacheHit() {
        String key = generateCacheKey(systemPrompt, userPrompt);
        String cached = responseCache.getIfPresent(key);
        if (cached != null) {
            return cached;
        }
        // 模拟 LLM 调用延迟（避免真实网络）
        return "Simulated LLM response for: " + userPrompt.substring(0, Math.min(50, userPrompt.length()));
    }

    /**
     * 基准11：UUID 生成（用于追踪 ID）
     */
    @Benchmark
    public String uuid_Generation() {
        return UUID.randomUUID().toString();
    }

    /**
     * 基准12：并发 Caffeine 缓存读取
     * 模拟多线程访问 LLM 缓存
     */
    @Benchmark
    @Threads(8)
    public String caffeine_ConcurrentRead() {
        int idx = (int) (Math.random() * cacheSize * 0.8);
        return responseCache.getIfPresent(keys[idx]);
    }

    // =================== 辅助方法 ===================

    /**
     * 生成缓存键：使用 SHA-256
     */
    private String generateCacheKey(String systemPrompt, String userPrompt) {
        String combined = (systemPrompt != null ? systemPrompt : "") + "|" + (userPrompt != null ? userPrompt : "");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(combined.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(combined.hashCode());
        }
    }

    /**
     * 生成指定长度的文本
     */
    private String generateTextOfLength(int length) {
        StringBuilder sb = new StringBuilder(length);
        String baseText = "这是一个用于基准测试的示例文本，模拟真实 LLM 调用中的系统提示词内容。";
        while (sb.length() < length) {
            sb.append(baseText);
        }
        return sb.substring(0, length);
    }

    /**
     * 模拟系统消息（避免依赖 Spring AI 类）
     */
    private static class SimulatedSystemMessage {
        final String content;
        SimulatedSystemMessage(String content) { this.content = content; }
        public String getContent() { return content; }
    }

    /**
     * 模拟用户消息
     */
    private static class SimulatedUserMessage {
        final String content;
        SimulatedUserMessage(String content) { this.content = content; }
        public String getContent() { return content; }
    }
}
