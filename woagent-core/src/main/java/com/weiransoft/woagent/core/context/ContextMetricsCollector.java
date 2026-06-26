package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * 上下文性能监控器
 * 收集和分析上下文管理的性能指标
 * 
 * 核心功能：
 * 1. 记录操作耗时
 * 2. 统计命中率
 * 3. 监控上下文大小
 * 4. 生成性能报告
 */
@Component
public class ContextMetricsCollector {

    private static final Logger log = LoggerFactory.getLogger(ContextMetricsCollector.class);

    /**
     * 操作计数器
     */
    private final Map<String, LongAdder> operationCounters = new ConcurrentHashMap<>();

    /**
     * 操作耗时统计（毫秒）
     */
    private final Map<String, AtomicLong> operationDurations = new ConcurrentHashMap<>();

    /**
     * 操作次数统计
     */
    private final Map<String, AtomicLong> operationCounts = new ConcurrentHashMap<>();

    /**
     * 缓存命中统计
     */
    private final LongAdder cacheHits = new LongAdder();

    /**
     * 缓存未命中统计
     */
    private final LongAdder cacheMisses = new LongAdder();

    /**
     * 上下文大小统计（字节）
     */
    private final Map<String, AtomicLong> contextSizes = new ConcurrentHashMap<>();

    /**
     * 开始时间
     */
    private Instant startTime;

    /**
     * 构造函数
     */
    public ContextMetricsCollector() {
        this.startTime = Instant.now();
        log.info("上下文性能监控器已启动");
    }

    /**
     * 记录操作开始
     * 
     * @param operationName 操作名称
     * @return 开始时间
     */
    public Instant startOperation(String operationName) {
        return Instant.now();
    }

    /**
     * 记录操作结束并统计耗时
     * 
     * @param operationName 操作名称
     * @param startTime 开始时间
     */
    public void endOperation(String operationName, Instant startTime) {
        Duration duration = Duration.between(startTime, Instant.now());
        long millis = duration.toMillis();
        
        // 更新总耗时
        operationDurations.computeIfAbsent(operationName, k -> new AtomicLong(0))
            .addAndGet(millis);
        
        // 更新操作次数
        operationCounts.computeIfAbsent(operationName, k -> new AtomicLong(0))
            .incrementAndGet();
        
        // 更新操作计数
        operationCounters.computeIfAbsent(operationName, k -> new LongAdder())
            .increment();
        
        log.debug("操作完成：{}, 耗时：{}ms", operationName, millis);
    }

    /**
     * 记录缓存命中
     */
    public void recordCacheHit() {
        cacheHits.increment();
    }

    /**
     * 记录缓存未命中
     */
    public void recordCacheMiss() {
        cacheMisses.increment();
    }

    /**
     * 记录上下文大小
     * 
     * @param contextType 上下文类型
     * @param sizeBytes 大小（字节）
     */
    public void recordContextSize(String contextType, long sizeBytes) {
        contextSizes.computeIfAbsent(contextType, k -> new AtomicLong(0))
            .set(sizeBytes);
    }

    /**
     * 获取平均耗时
     * 
     * @param operationName 操作名称
     * @return 平均耗时（毫秒）
     */
    public double getAverageDuration(String operationName) {
        AtomicLong totalDuration = operationDurations.get(operationName);
        AtomicLong count = operationCounts.get(operationName);
        
        if (totalDuration == null || count == null || count.get() == 0) {
            return 0.0;
        }
        
        return (double) totalDuration.get() / count.get();
    }

    /**
     * 获取缓存命中率
     * 
     * @return 命中率 (0-1)
     */
    public double getCacheHitRate() {
        long hits = cacheHits.sum();
        long misses = cacheMisses.sum();
        long total = hits + misses;
        
        if (total == 0) {
            return 0.0;
        }
        
        return (double) hits / total;
    }

    /**
     * 获取上下文大小
     * 
     * @param contextType 上下文类型
     * @return 大小（字节）
     */
    public long getContextSize(String contextType) {
        AtomicLong size = contextSizes.get(contextType);
        return size != null ? size.get() : 0;
    }

    /**
     * 获取总操作次数
     * 
     * @param operationName 操作名称
     * @return 操作次数
     */
    public long getOperationCount(String operationName) {
        LongAdder counter = operationCounters.get(operationName);
        return counter != null ? counter.sum() : 0;
    }

    /**
     * 生成性能报告
     * 
     * @return 性能报告字符串
     */
    public String generateReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== 上下文性能监控报告 ===\n");
        report.append("运行时长：").append(Duration.between(startTime, Instant.now()).toString()).append("\n\n");
        
        // 操作统计
        report.append("操作统计:\n");
        for (Map.Entry<String, LongAdder> entry : operationCounters.entrySet()) {
            String operation = entry.getKey();
            long count = entry.getValue().sum();
            double avgDuration = getAverageDuration(operation);
            
            report.append(String.format("  - %s: 次数=%d, 平均耗时=%.2fms\n", 
                operation, count, avgDuration));
        }
        
        // 缓存统计
        report.append("\n缓存统计:\n");
        report.append(String.format("  - 命中次数：%d\n", cacheHits.sum()));
        report.append(String.format("  - 未命中次数：%d\n", cacheMisses.sum()));
        report.append(String.format("  - 命中率：%.2f%%\n", getCacheHitRate() * 100));
        
        // 上下文大小统计
        report.append("\n上下文大小统计:\n");
        for (Map.Entry<String, AtomicLong> entry : contextSizes.entrySet()) {
            String type = entry.getKey();
            long size = entry.getValue().get();
            report.append(String.format("  - %s: %d 字节\n", type, size));
        }
        
        report.append("\n========================\n");
        
        return report.toString();
    }

    /**
     * 重置所有统计
     */
    public void reset() {
        log.info("重置所有性能统计");
        operationCounters.clear();
        operationDurations.clear();
        operationCounts.clear();
        cacheHits.reset();
        cacheMisses.reset();
        contextSizes.clear();
        startTime = Instant.now();
    }

    /**
     * 记录过滤操作
     * 
     * @param taskType 任务类型
     * @param beforeSize 过滤前大小
     * @param afterSize 过滤后大小
     */
    public void recordFilterOperation(String taskType, int beforeSize, int afterSize) {
        String operationName = "filter_" + taskType;
        operationCounters.computeIfAbsent(operationName, k -> new LongAdder()).increment();
        
        // 记录压缩率
        double compressionRate = (double) afterSize / beforeSize;
        log.debug("上下文过滤：任务类型={}, 过滤前={}, 过滤后={}, 压缩率={:.2f}", 
            taskType, beforeSize, afterSize, compressionRate);
    }

    /**
     * 记录同步操作
     * 
     * @param taskId 任务 ID
     * @param duration 同步耗时（毫秒）
     */
    public void recordSyncOperation(String taskId, long duration) {
        String operationName = "sync";
        operationDurations.computeIfAbsent(operationName, k -> new AtomicLong(0))
            .addAndGet(duration);
        operationCounts.computeIfAbsent(operationName, k -> new AtomicLong(0))
            .incrementAndGet();
        
        log.debug("上下文同步：任务 ID={}, 耗时={}ms", taskId, duration);
    }

    /**
     * 记录持久化操作
     * 
     * @param userId 用户 ID
     * @param duration 持久化耗时（毫秒）
     */
    public void recordPersistOperation(String userId, long duration) {
        String operationName = "persist";
        operationDurations.computeIfAbsent(operationName, k -> new AtomicLong(0))
            .addAndGet(duration);
        operationCounts.computeIfAbsent(operationName, k -> new AtomicLong(0))
            .incrementAndGet();
        
        log.debug("上下文持久化：用户 ID={}, 耗时={}ms", userId, duration);
    }

    /**
     * 打印性能报告到日志
     */
    public void logReport() {
        String report = generateReport();
        log.info("\n{}", report);
    }

    /**
     * 获取运行时长
     * 
     * @return 运行时长（秒）
     */
    public long getUptimeSeconds() {
        return Duration.between(startTime, Instant.now()).getSeconds();
    }

    /**
     * 获取每秒操作数
     * 
     * @param operationName 操作名称
     * @return 每秒操作数
     */
    public double getOperationsPerSecond(String operationName) {
        long count = getOperationCount(operationName);
        long uptime = getUptimeSeconds();
        
        if (uptime == 0) {
            return 0.0;
        }
        
        return (double) count / uptime;
    }
}
