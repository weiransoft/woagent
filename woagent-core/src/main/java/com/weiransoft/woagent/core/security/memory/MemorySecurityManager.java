package com.weiransoft.woagent.core.security.memory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.lang.management.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 内存安全管理器
 * 检测和防止内存泄露，确保系统稳定运行
 *
 * 根据安全模块 PRD：
 * - 实现内存泄露检测
 * - 实现内存清理
 * - 实现内存监控
 */
public class MemorySecurityManager {

    private static final Logger logger = LoggerFactory.getLogger(MemorySecurityManager.class);

    /**
     * 内存监控配置
     */
    private MemoryMonitoringConfig config;

    /**
     * 内存使用历史
     */
    private final List<MemoryUsageRecord> memoryUsageHistory;

    /**
     * 内存泄露检测结果
     */
    private final List<MemoryLeakReport> leakReports;

    /**
     * 监控线程池
     */
    private final ScheduledExecutorService scheduler;

    /**
     * 内存池MXBean
     */
    private final List<MemoryPoolMXBean> memoryPoolMXBeans;

    /**
     * 垃圾收集器MXBean
     */
    private final List<GarbageCollectorMXBean> garbageCollectorMXBeans;

    /**
     * 类加载器MXBean
     */
    private final ClassLoadingMXBean classLoadingMXBean;

    /**
     * 构造方法
     */
    public MemorySecurityManager() {
        this.config = new MemoryMonitoringConfig();
        this.memoryUsageHistory = Collections.synchronizedList(new ArrayList<>());
        this.leakReports = Collections.synchronizedList(new ArrayList<>());
        this.scheduler = Executors.newScheduledThreadPool(1);
        this.memoryPoolMXBeans = ManagementFactory.getMemoryPoolMXBeans();
        this.garbageCollectorMXBeans = ManagementFactory.getGarbageCollectorMXBeans();
        this.classLoadingMXBean = ManagementFactory.getClassLoadingMXBean();

        // 启动定期内存监控
        startMonitoring();
    }

    /**
     * 启动内存监控
     */
    private void startMonitoring() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                monitorMemory();
            } catch (Exception e) {
                logger.error("内存监控失败: {}", e.getMessage(), e);
            }
        }, 0, config.getMonitoringInterval().toMillis(), TimeUnit.MILLISECONDS);

        logger.info("内存安全管理器已启动，监控间隔: {}ms", config.getMonitoringInterval().toMillis());
    }

    /**
     * 监控内存使用情况
     */
    private void monitorMemory() {
        // 获取内存使用情况
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapMemoryUsage = memoryMXBean.getHeapMemoryUsage();
        MemoryUsage nonHeapMemoryUsage = memoryMXBean.getNonHeapMemoryUsage();

        // 记录内存使用历史
        MemoryUsageRecord record = new MemoryUsageRecord(
                Instant.now(),
                heapMemoryUsage.getUsed(),
                heapMemoryUsage.getCommitted(),
                heapMemoryUsage.getMax(),
                nonHeapMemoryUsage.getUsed(),
                nonHeapMemoryUsage.getCommitted(),
                nonHeapMemoryUsage.getMax(),
                getThreadCount(),
                getLoadedClassCount()
        );
        memoryUsageHistory.add(record);

        // 限制历史记录数量
        if (memoryUsageHistory.size() > config.getHistorySize()) {
            memoryUsageHistory.subList(0, memoryUsageHistory.size() - config.getHistorySize()).clear();
        }

        // 检测内存泄露
        detectMemoryLeak(record);

        // 检查内存使用是否超过阈值
        checkMemoryThresholds(heapMemoryUsage, nonHeapMemoryUsage);

        logger.debug("内存监控: 堆内存使用 {}/{}MB, 非堆内存使用 {}/{}MB",
                heapMemoryUsage.getUsed() / 1024 / 1024,
                heapMemoryUsage.getMax() / 1024 / 1024,
                nonHeapMemoryUsage.getUsed() / 1024 / 1024,
                nonHeapMemoryUsage.getMax() / 1024 / 1024);
    }

    /**
     * 检测内存泄露
     *
     * @param currentRecord 当前内存使用记录
     */
    private void detectMemoryLeak(MemoryUsageRecord currentRecord) {
        // 简单的内存泄露检测：连续多次内存使用持续增长
        if (memoryUsageHistory.size() < config.getLeakDetectionWindow()) {
            return;
        }

        List<MemoryUsageRecord> recentRecords = memoryUsageHistory.subList(
                memoryUsageHistory.size() - config.getLeakDetectionWindow(),
                memoryUsageHistory.size()
        );

        // 检查堆内存使用是否持续增长
        boolean isHeapGrowing = true;
        long previousHeapUsed = recentRecords.get(0).getHeapUsed();
        for (int i = 1; i < recentRecords.size(); i++) {
            long currentHeapUsed = recentRecords.get(i).getHeapUsed();
            if (currentHeapUsed <= previousHeapUsed) {
                isHeapGrowing = false;
                break;
            }
            previousHeapUsed = currentHeapUsed;
        }

        // 检查内存使用率是否超过阈值
        double heapUsagePercentage = (double) currentRecord.getHeapUsed() / currentRecord.getHeapMax() * 100;

        if (isHeapGrowing && heapUsagePercentage > config.getLeakDetectionThreshold()) {
            MemoryLeakReport report = new MemoryLeakReport(
                    Instant.now(),
                    "内存使用持续增长",
                    heapUsagePercentage,
                    currentRecord.getHeapUsed(),
                    currentRecord.getHeapMax(),
                    getMemoryPoolDetails(),
                    getGarbageCollectorDetails()
            );
            leakReports.add(report);
            logger.warn("检测到潜在内存泄露: {}%, 使用: {}MB, 最大: {}MB",
                    String.format("%.2f", heapUsagePercentage),
                    currentRecord.getHeapUsed() / 1024 / 1024,
                    currentRecord.getHeapMax() / 1024 / 1024);
        }
    }

    /**
     * 检查内存使用阈值
     *
     * @param heapMemoryUsage 堆内存使用情况
     * @param nonHeapMemoryUsage 非堆内存使用情况
     */
    private void checkMemoryThresholds(MemoryUsage heapMemoryUsage, MemoryUsage nonHeapMemoryUsage) {
        double heapUsagePercentage = (double) heapMemoryUsage.getUsed() / heapMemoryUsage.getMax() * 100;
        double nonHeapUsagePercentage = (double) nonHeapMemoryUsage.getUsed() / nonHeapMemoryUsage.getMax() * 100;

        if (heapUsagePercentage > config.getHeapWarningThreshold()) {
            logger.warn("堆内存使用超过警告阈值: {}%", String.format("%.2f", heapUsagePercentage));
        }

        if (nonHeapUsagePercentage > config.getNonHeapWarningThreshold()) {
            logger.warn("非堆内存使用超过警告阈值: {}%", String.format("%.2f", nonHeapUsagePercentage));
        }

        if (heapUsagePercentage > config.getHeapCriticalThreshold()) {
            logger.error("堆内存使用超过临界阈值: {}%", String.format("%.2f", heapUsagePercentage));
            // 尝试执行内存清理
            cleanMemory().block();
        }
    }

    /**
     * 检测内存泄露
     *
     * @return 内存泄露报告
     */
    public Mono<MemoryLeakReport> detectMemoryLeak() {
        return Mono.fromCallable(() -> {
            // 执行垃圾收集
            System.gc();

            // 获取内存使用情况
            MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
            MemoryUsage heapMemoryUsage = memoryMXBean.getHeapMemoryUsage();

            double heapUsagePercentage = (double) heapMemoryUsage.getUsed() / heapMemoryUsage.getMax() * 100;

            MemoryLeakReport report = new MemoryLeakReport(
                    Instant.now(),
                    "手动检测",
                    heapUsagePercentage,
                    heapMemoryUsage.getUsed(),
                    heapMemoryUsage.getMax(),
                    getMemoryPoolDetails(),
                    getGarbageCollectorDetails()
            );

            logger.info("手动内存泄露检测: {}%, 使用: {}MB, 最大: {}MB",
                    String.format("%.2f", heapUsagePercentage),
                    heapMemoryUsage.getUsed() / 1024 / 1024,
                    heapMemoryUsage.getMax() / 1024 / 1024);

            return report;
        });
    }

    /**
     * 清理内存
     *
     * @return 是否清理成功
     */
    public Mono<Boolean> cleanMemory() {
        return Mono.fromCallable(() -> {
            logger.info("开始内存清理");

            // 执行垃圾收集
            System.gc();

            // 等待垃圾收集完成
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            // 再次执行垃圾收集
            System.gc();

            // 检查内存使用情况
            MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
            MemoryUsage heapMemoryUsage = memoryMXBean.getHeapMemoryUsage();
            long usedBefore = heapMemoryUsage.getUsed();

            // 等待垃圾收集完成
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            heapMemoryUsage = memoryMXBean.getHeapMemoryUsage();
            long usedAfter = heapMemoryUsage.getUsed();
            long freed = usedBefore - usedAfter;

            logger.info("内存清理完成: 释放了 {}MB 内存", freed / 1024 / 1024);
            return true;
        });
    }

    /**
     * 获取内存池详情
     *
     * @return 内存池详情
     */
    private Map<String, MemoryPoolDetails> getMemoryPoolDetails() {
        Map<String, MemoryPoolDetails> details = new HashMap<>();
        for (MemoryPoolMXBean pool : memoryPoolMXBeans) {
            MemoryUsage usage = pool.getUsage();
            details.put(pool.getName(), new MemoryPoolDetails(
                    usage.getUsed(),
                    usage.getCommitted(),
                    usage.getMax(),
                    pool.getType().toString(),
                    pool.isUsageThresholdExceeded()
            ));
        }
        return details;
    }

    /**
     * 获取垃圾收集器详情
     *
     * @return 垃圾收集器详情
     */
    private Map<String, GarbageCollectorDetails> getGarbageCollectorDetails() {
        Map<String, GarbageCollectorDetails> details = new HashMap<>();
        for (GarbageCollectorMXBean collector : garbageCollectorMXBeans) {
            details.put(collector.getName(), new GarbageCollectorDetails(
                    collector.getCollectionCount(),
                    collector.getCollectionTime()
            ));
        }
        return details;
    }

    /**
     * 获取线程数量
     *
     * @return 线程数量
     */
    private int getThreadCount() {
        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
        return threadMXBean.getThreadCount();
    }

    /**
     * 获取加载的类数量
     *
     * @return 加载的类数量
     */
    private int getLoadedClassCount() {
        return classLoadingMXBean.getLoadedClassCount();
    }

    /**
     * 获取内存使用历史
     *
     * @return 内存使用历史
     */
    public List<MemoryUsageRecord> getMemoryUsageHistory() {
        return new ArrayList<>(memoryUsageHistory);
    }

    /**
     * 获取内存泄露报告
     *
     * @return 内存泄露报告
     */
    public List<MemoryLeakReport> getLeakReports() {
        return new ArrayList<>(leakReports);
    }

    /**
     * 获取当前内存使用情况
     *
     * @return 当前内存使用情况
     */
    public Mono<MemoryUsageRecord> getCurrentMemoryUsage() {
        return Mono.fromCallable(() -> {
            MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
            MemoryUsage heapMemoryUsage = memoryMXBean.getHeapMemoryUsage();
            MemoryUsage nonHeapMemoryUsage = memoryMXBean.getNonHeapMemoryUsage();

            return new MemoryUsageRecord(
                    Instant.now(),
                    heapMemoryUsage.getUsed(),
                    heapMemoryUsage.getCommitted(),
                    heapMemoryUsage.getMax(),
                    nonHeapMemoryUsage.getUsed(),
                    nonHeapMemoryUsage.getCommitted(),
                    nonHeapMemoryUsage.getMax(),
                    getThreadCount(),
                    getLoadedClassCount()
            );
        });
    }

    /**
     * 设置监控配置
     *
     * @param config 监控配置
     */
    public void setConfig(MemoryMonitoringConfig config) {
        this.config = config;
        logger.info("更新内存监控配置: 监控间隔={}ms, 历史大小={}, 泄露检测窗口={}",
                config.getMonitoringInterval().toMillis(),
                config.getHistorySize(),
                config.getLeakDetectionWindow());
    }

    /**
     * 获取监控配置
     *
     * @return 监控配置
     */
    public MemoryMonitoringConfig getConfig() {
        return config;
    }

    /**
     * 关闭内存安全管理器
     */
    public void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        logger.info("内存安全管理器已关闭");
    }

    /**
     * 内存监控配置类
     */
    public static class MemoryMonitoringConfig {
        private Duration monitoringInterval = Duration.ofSeconds(60);
        private int historySize = 100;
        private int leakDetectionWindow = 10;
        private double leakDetectionThreshold = 80.0;
        private double heapWarningThreshold = 70.0;
        private double heapCriticalThreshold = 90.0;
        private double nonHeapWarningThreshold = 80.0;

        public Duration getMonitoringInterval() {
            return monitoringInterval;
        }

        public MemoryMonitoringConfig setMonitoringInterval(Duration monitoringInterval) {
            this.monitoringInterval = monitoringInterval;
            return this;
        }

        public int getHistorySize() {
            return historySize;
        }

        public MemoryMonitoringConfig setHistorySize(int historySize) {
            this.historySize = historySize;
            return this;
        }

        public int getLeakDetectionWindow() {
            return leakDetectionWindow;
        }

        public MemoryMonitoringConfig setLeakDetectionWindow(int leakDetectionWindow) {
            this.leakDetectionWindow = leakDetectionWindow;
            return this;
        }

        public double getLeakDetectionThreshold() {
            return leakDetectionThreshold;
        }

        public MemoryMonitoringConfig setLeakDetectionThreshold(double leakDetectionThreshold) {
            this.leakDetectionThreshold = leakDetectionThreshold;
            return this;
        }

        public double getHeapWarningThreshold() {
            return heapWarningThreshold;
        }

        public MemoryMonitoringConfig setHeapWarningThreshold(double heapWarningThreshold) {
            this.heapWarningThreshold = heapWarningThreshold;
            return this;
        }

        public double getHeapCriticalThreshold() {
            return heapCriticalThreshold;
        }

        public MemoryMonitoringConfig setHeapCriticalThreshold(double heapCriticalThreshold) {
            this.heapCriticalThreshold = heapCriticalThreshold;
            return this;
        }

        public double getNonHeapWarningThreshold() {
            return nonHeapWarningThreshold;
        }

        public MemoryMonitoringConfig setNonHeapWarningThreshold(double nonHeapWarningThreshold) {
            this.nonHeapWarningThreshold = nonHeapWarningThreshold;
            return this;
        }
    }

    /**
     * 内存使用记录类
     */
    public static class MemoryUsageRecord {
        private final Instant timestamp;
        private final long heapUsed;
        private final long heapCommitted;
        private final long heapMax;
        private final long nonHeapUsed;
        private final long nonHeapCommitted;
        private final long nonHeapMax;
        private final int threadCount;
        private final int loadedClassCount;

        public MemoryUsageRecord(Instant timestamp, long heapUsed, long heapCommitted, long heapMax, long nonHeapUsed, long nonHeapCommitted, long nonHeapMax, int threadCount, int loadedClassCount) {
            this.timestamp = timestamp;
            this.heapUsed = heapUsed;
            this.heapCommitted = heapCommitted;
            this.heapMax = heapMax;
            this.nonHeapUsed = nonHeapUsed;
            this.nonHeapCommitted = nonHeapCommitted;
            this.nonHeapMax = nonHeapMax;
            this.threadCount = threadCount;
            this.loadedClassCount = loadedClassCount;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public long getHeapUsed() {
            return heapUsed;
        }

        public long getHeapCommitted() {
            return heapCommitted;
        }

        public long getHeapMax() {
            return heapMax;
        }

        public long getNonHeapUsed() {
            return nonHeapUsed;
        }

        public long getNonHeapCommitted() {
            return nonHeapCommitted;
        }

        public long getNonHeapMax() {
            return nonHeapMax;
        }

        public int getThreadCount() {
            return threadCount;
        }

        public int getLoadedClassCount() {
            return loadedClassCount;
        }
    }

    /**
     * 内存泄露报告类
     */
    public static class MemoryLeakReport {
        private final Instant timestamp;
        private final String description;
        private final double usagePercentage;
        private final long usedMemory;
        private final long maxMemory;
        private final Map<String, MemoryPoolDetails> memoryPoolDetails;
        private final Map<String, GarbageCollectorDetails> garbageCollectorDetails;

        public MemoryLeakReport(Instant timestamp, String description, double usagePercentage, long usedMemory, long maxMemory, Map<String, MemoryPoolDetails> memoryPoolDetails, Map<String, GarbageCollectorDetails> garbageCollectorDetails) {
            this.timestamp = timestamp;
            this.description = description;
            this.usagePercentage = usagePercentage;
            this.usedMemory = usedMemory;
            this.maxMemory = maxMemory;
            this.memoryPoolDetails = memoryPoolDetails;
            this.garbageCollectorDetails = garbageCollectorDetails;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public String getDescription() {
            return description;
        }

        public double getUsagePercentage() {
            return usagePercentage;
        }

        public long getUsedMemory() {
            return usedMemory;
        }

        public long getMaxMemory() {
            return maxMemory;
        }

        public Map<String, MemoryPoolDetails> getMemoryPoolDetails() {
            return memoryPoolDetails;
        }

        public Map<String, GarbageCollectorDetails> getGarbageCollectorDetails() {
            return garbageCollectorDetails;
        }
    }

    /**
     * 内存池详情类
     */
    public static class MemoryPoolDetails {
        private final long used;
        private final long committed;
        private final long max;
        private final String type;
        private final boolean thresholdExceeded;

        public MemoryPoolDetails(long used, long committed, long max, String type, boolean thresholdExceeded) {
            this.used = used;
            this.committed = committed;
            this.max = max;
            this.type = type;
            this.thresholdExceeded = thresholdExceeded;
        }

        public long getUsed() {
            return used;
        }

        public long getCommitted() {
            return committed;
        }

        public long getMax() {
            return max;
        }

        public String getType() {
            return type;
        }

        public boolean isThresholdExceeded() {
            return thresholdExceeded;
        }
    }

    /**
     * 垃圾收集器详情类
     */
    public static class GarbageCollectorDetails {
        private final long collectionCount;
        private final long collectionTime;

        public GarbageCollectorDetails(long collectionCount, long collectionTime) {
            this.collectionCount = collectionCount;
            this.collectionTime = collectionTime;
        }

        public long getCollectionCount() {
            return collectionCount;
        }

        public long getCollectionTime() {
            return collectionTime;
        }
    }
}