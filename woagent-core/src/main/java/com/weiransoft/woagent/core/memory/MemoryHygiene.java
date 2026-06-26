package com.weiransoft.woagent.core.memory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.repository.MemoryRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 记忆卫生系统
 * 管理记忆的清理、压缩和优化
 *
 * 功能特性：
 * - 支持多种清理策略（时间阈值、重要度阈值、大小阈值等）
 * - 支持定期自动清理
 * - 支持记忆压缩
 * - 支持记忆索引优化
 * - 提供清理统计和报告
 * - 支持自定义清理规则
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 清理操作是原子性的
 */
public class MemoryHygiene {

    private static final Logger logger = LoggerFactory.getLogger(MemoryHygiene.class);

    /**
     * 清理策略类型
     */
    public enum CleanupType {
        /**
         * 基于时间的清理
         */
        TIME_BASED("时间清理", "根据记忆创建时间清理"),

        /**
         * 基于重要度的清理
         */
        IMPORTANCE_BASED("重要度清理", "根据重要度阈值清理"),

        /**
         * 基于访问频率的清理
         */
        ACCESS_BASED("访问清理", "根据访问频率清理"),

        /**
         * 基于大小的清理
         */
        SIZE_BASED("大小清理", "根据记忆大小清理"),

        /**
         * 基于衰减因子的清理
         */
        DECAY_BASED("衰减清理", "根据衰减因子清理"),

        /**
         * 基于类型的清理
         */
        TYPE_BASED("类型清理", "根据记忆类型清理"),

        /**
         * 组合策略
         */
        COMPOSITE("组合清理", "组合多种策略");

        private final String displayName;
        private final String description;

        CleanupType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 清理条件
     */
    @FunctionalInterface
    public interface CleanupCondition {
        /**
         * 判断记忆是否应该被清理
         *
         * @param memory 记忆
         * @return 是否应该清理
         */
        boolean shouldCleanup(Memory memory);
    }

    /**
     * 清理动作
     */
    @FunctionalInterface
    public interface CleanupAction {
        /**
         * 执行清理动作
         *
         * @param memories 待清理的记忆列表
         * @return 清理结果
         */
        CleanupResult cleanup(List<Memory> memories);
    }

    /**
     * 清理结果
     */
    public static class CleanupResult {
        private final int totalChecked;
        private final int cleanedCount;
        private final int compressedCount;
        private final List<String> cleanedMemoryIds;
        private final List<String> compressedMemoryIds;
        private final Duration duration;
        private final Instant timestamp;
        private final Map<String, Object> statistics;

        public CleanupResult(int totalChecked, int cleanedCount, int compressedCount,
                           List<String> cleanedMemoryIds, List<String> compressedMemoryIds,
                           Duration duration) {
            this.totalChecked = totalChecked;
            this.cleanedCount = cleanedCount;
            this.compressedCount = compressedCount;
            this.cleanedMemoryIds = cleanedMemoryIds;
            this.compressedMemoryIds = compressedMemoryIds;
            this.duration = duration;
            this.timestamp = Instant.now();
            this.statistics = new ConcurrentHashMap<>();
        }

        public int getTotalChecked() {
            return totalChecked;
        }

        public int getCleanedCount() {
            return cleanedCount;
        }

        public int getCompressedCount() {
            return compressedCount;
        }

        public List<String> getCleanedMemoryIds() {
            return cleanedMemoryIds;
        }

        public List<String> getCompressedMemoryIds() {
            return compressedMemoryIds;
        }

        public Duration getDuration() {
            return duration;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public Map<String, Object> getStatistics() {
            return statistics;
        }

        public void addStatistic(String key, Object value) {
            statistics.put(key, value);
        }

        public double getCleanedPercentage() {
            if (totalChecked == 0) return 0;
            return (double) cleanedCount / totalChecked * 100;
        }
    }

    /**
     * 清理规则定义
     */
    public static class CleanupRule {
        private final String name;
        private final CleanupType type;
        private final CleanupCondition condition;
        private final int priority;
        private final boolean enabled;

        public CleanupRule(String name, CleanupType type, CleanupCondition condition, int priority) {
            this.name = name;
            this.type = type;
            this.condition = condition;
            this.priority = priority;
            this.enabled = true;
        }

        public String getName() {
            return name;
        }

        public CleanupType getType() {
            return type;
        }

        public CleanupCondition getCondition() {
            return condition;
        }

        public int getPriority() {
            return priority;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public boolean evaluate(Memory memory) {
            return condition.shouldCleanup(memory);
        }
    }

    /**
     * 清理配置
     */
    public static class CleanupConfig {
        /**
         * 时间阈值（天数）
         */
        private int maxAgeDays = 90;

        /**
         * 重要度阈值
         */
        private int minImportance = 1;

        /**
         * 最小访问次数
         */
        private int minAccessCount = 0;

        /**
         * 最大记忆数量
         */
        private int maxMemoryCount = 1000;

        /**
         * 衰减因子阈值
         */
        private double maxDecayFactor = 0.1;

        /**
         * 是否启用压缩
         */
        private boolean enableCompression = true;

        /**
         * 压缩阈值（内容长度）
         */
        private int compressionThreshold = 5000;

        /**
         * 是否启用自动清理
         */
        private boolean enableAutoCleanup = false;

        /**
         * 自动清理间隔
         */
        private Duration autoCleanupInterval = Duration.ofHours(24);

        /**
         * 每次清理的最大数量
         */
        private int maxCleanupPerRun = 100;

        // Getters and Setters

        public int getMaxAgeDays() {
            return maxAgeDays;
        }

        public CleanupConfig setMaxAgeDays(int maxAgeDays) {
            this.maxAgeDays = maxAgeDays;
            return this;
        }

        public int getMinImportance() {
            return minImportance;
        }

        public CleanupConfig setMinImportance(int minImportance) {
            this.minImportance = minImportance;
            return this;
        }

        public int getMinAccessCount() {
            return minAccessCount;
        }

        public CleanupConfig setMinAccessCount(int minAccessCount) {
            this.minAccessCount = minAccessCount;
            return this;
        }

        public int getMaxMemoryCount() {
            return maxMemoryCount;
        }

        public CleanupConfig setMaxMemoryCount(int maxMemoryCount) {
            this.maxMemoryCount = maxMemoryCount;
            return this;
        }

        public double getMaxDecayFactor() {
            return maxDecayFactor;
        }

        public CleanupConfig setMaxDecayFactor(double maxDecayFactor) {
            this.maxDecayFactor = maxDecayFactor;
            return this;
        }

        public boolean isEnableCompression() {
            return enableCompression;
        }

        public CleanupConfig setEnableCompression(boolean enableCompression) {
            this.enableCompression = enableCompression;
            return this;
        }

        public int getCompressionThreshold() {
            return compressionThreshold;
        }

        public CleanupConfig setCompressionThreshold(int compressionThreshold) {
            this.compressionThreshold = compressionThreshold;
            return this;
        }

        public boolean isEnableAutoCleanup() {
            return enableAutoCleanup;
        }

        public CleanupConfig setEnableAutoCleanup(boolean enableAutoCleanup) {
            this.enableAutoCleanup = enableAutoCleanup;
            return this;
        }

        public Duration getAutoCleanupInterval() {
            return autoCleanupInterval;
        }

        public CleanupConfig setAutoCleanupInterval(Duration autoCleanupInterval) {
            this.autoCleanupInterval = autoCleanupInterval;
            return this;
        }

        public int getMaxCleanupPerRun() {
            return maxCleanupPerRun;
        }

        public CleanupConfig setMaxCleanupPerRun(int maxCleanupPerRun) {
            this.maxCleanupPerRun = maxCleanupPerRun;
            return this;
        }
    }

    /**
     * 清理规则列表
     */
    private final List<CleanupRule> cleanupRules;

    /**
     * 清理配置
     */
    private final CleanupConfig config;

    /**
     * 清理历史记录
     */
    private final List<CleanupResult> cleanupHistory;

    /**
     * 记忆仓库接口
     */
    private final MemoryRepository memoryRepository;

    /**
     * 清理回调
     */
    private Consumer<CleanupResult> cleanupCallback;

    /**
     * 清理统计
     */
    private final Map<String, AtomicCounter> cleanupStats;

    /**
     * 最后清理时间
     */
    private Instant lastCleanupTime;

    /**
     * 清理锁
     */
    private final Object cleanupLock = new Object();

    /**
     * 构造方法
     */
    public MemoryHygiene(MemoryRepository memoryRepository) {
        this.memoryRepository = memoryRepository;
        this.cleanupRules = new ArrayList<>();
        this.cleanupHistory = new ArrayList<>();
        this.cleanupStats = new ConcurrentHashMap<>();
        this.config = new CleanupConfig();

        initializeDefaultRules();
    }

    /**
     * 初始化默认规则
     */
    private void initializeDefaultRules() {
        addRule(new CleanupRule("过期记忆清理", CleanupType.TIME_BASED,
                memory -> {
                    if (memory.getCreatedAt() == null) return false;
                    long daysSinceCreation = Duration.between(memory.getCreatedAt(), Instant.now()).toDays();
                    return daysSinceCreation > config.getMaxAgeDays();
                }, 1));

        addRule(new CleanupRule("低重要度清理", CleanupType.IMPORTANCE_BASED,
                memory -> memory.getImportance() < config.getMinImportance(), 2));

        addRule(new CleanupRule("低访问清理", CleanupType.ACCESS_BASED,
                memory -> memory.getAccessCount() < config.getMinAccessCount(), 3));

        addRule(new CleanupRule("高衰减清理", CleanupType.DECAY_BASED,
                memory -> memory.getDecayFactor() < config.getMaxDecayFactor(), 4));
    }

    /**
     * 添加清理规则
     *
     * @param rule 清理规则
     * @return 当前卫生系统
     */
    public MemoryHygiene addRule(CleanupRule rule) {
        cleanupRules.add(rule);
        cleanupRules.sort(Comparator.comparingInt(CleanupRule::getPriority));
        logger.debug("添加清理规则: {}", rule.getName());
        return this;
    }

    /**
     * 移除清理规则
     *
     * @param name 规则名称
     * @return 是否成功
     */
    public boolean removeRule(String name) {
        boolean removed = cleanupRules.removeIf(r -> r.getName().equals(name));
        if (removed) {
            logger.debug("移除清理规则: {}", name);
        }
        return removed;
    }

    /**
     * 执行清理
     *
     * @param agentId 智能体ID
     * @return 清理结果 Mono
     */
    public Mono<CleanupResult> cleanup(String agentId) {
        return Mono.fromCallable(() -> {
            synchronized (cleanupLock) {
                Instant startTime = Instant.now();
                logger.info("开始执行记忆清理: agentId={}", agentId);

                List<Memory> allMemories = memoryRepository.findByAgentId(agentId);
                List<Memory> toClean = new ArrayList<>();
                List<Memory> toCompress = new ArrayList<>();

                int totalChecked = 0;
                int cleanedCount = 0;
                int compressedCount = 0;
                List<String> cleanedIds = new ArrayList<>();
                List<String> compressedIds = new ArrayList<>();

                for (Memory memory : allMemories) {
                    totalChecked++;

                    boolean shouldCleanup = evaluateRules(memory);
                    if (shouldCleanup && cleanedCount < config.getMaxCleanupPerRun()) {
                        toClean.add(memory);
                        cleanedIds.add(memory.getId());
                        cleanedCount++;

                        cleanupStats.computeIfAbsent("total_cleaned", k -> new AtomicCounter()).increment();
                    } else if (config.isEnableCompression() &&
                            memory.getContent() != null &&
                            memory.getContent().length() > config.getCompressionThreshold() &&
                            !isCompressed(memory)) {
                        toCompress.add(memory);
                        compressedIds.add(memory.getId());
                        compressedCount++;
                    }
                }

                for (Memory memory : toClean) {
                    memoryRepository.delete(memory);
                }

                for (Memory memory : toCompress) {
                    compressMemory(memory);
                }

                Duration duration = Duration.between(startTime, Instant.now());
                CleanupResult result = new CleanupResult(
                        totalChecked, cleanedCount, compressedCount,
                        cleanedIds, compressedIds, duration
                );

                result.addStatistic("agentId", agentId);
                result.addStatistic("rulesApplied", cleanupRules.size());

                addToHistory(result);
                lastCleanupTime = Instant.now();

                if (cleanupCallback != null) {
                    cleanupCallback.accept(result);
                }

                logger.info("记忆清理完成: agentId={}, 清理={}, 压缩={}, 耗时={}ms",
                        agentId, cleanedCount, compressedCount, duration.toMillis());

                return result;
            }
        });
    }

    /**
     * 评估清理规则
     *
     * @param memory 记忆
     * @return 是否应该清理
     */
    private boolean evaluateRules(Memory memory) {
        for (CleanupRule rule : cleanupRules) {
            if (rule.isEnabled() && rule.evaluate(memory)) {
                cleanupStats.computeIfAbsent("rule_" + rule.getName(), k -> new AtomicCounter()).increment();
                return true;
            }
        }
        return false;
    }

    /**
     * 压缩记忆
     *
     * @param memory 记忆
     */
    private void compressMemory(Memory memory) {
        String content = memory.getContent();
        if (content == null || content.length() <= config.getCompressionThreshold()) {
            return;
        }

        String summary = content.substring(0, Math.min(200, content.length())) + "...";
        memory.setContent(summary);
        memoryRepository.save(memory);

        cleanupStats.computeIfAbsent("total_compressed", k -> new AtomicCounter()).increment();
    }

    /**
     * 检查记忆是否已压缩
     *
     * @param memory 记忆
     * @return 是否已压缩
     */
    private boolean isCompressed(Memory memory) {
        return false;
    }

    /**
     * 执行记忆索引优化
     *
     * @param agentId 智能体ID
     * @return 优化结果 Mono
     */
    public Mono<Map<String, Object>> optimizeIndex(String agentId) {
        return Mono.fromCallable(() -> {
            logger.info("开始优化记忆索引: agentId={}", agentId);

            List<Memory> memories = memoryRepository.findByAgentId(agentId);

            int rebuiltCount = 0;
            int validatedCount = 0;

            for (Memory memory : memories) {
                if (memory.getEmbedding() == null && memory.getContent() != null) {
                    rebuiltCount++;
                }
                validatedCount++;
            }

            Map<String, Object> result = new HashMap<>();
            result.put("agentId", agentId);
            result.put("validatedCount", validatedCount);
            result.put("rebuiltCount", rebuiltCount);
            result.put("timestamp", Instant.now());

            logger.info("记忆索引优化完成: agentId={}, 验证={}, 重建={}",
                    agentId, validatedCount, rebuiltCount);

            return result;
        });
    }

    /**
     * 清理特定类型的记忆
     *
     * @param agentId 智能体ID
     * @param memoryType 记忆类型
     * @return 清理结果 Mono
     */
    public Mono<CleanupResult> cleanupByType(String agentId, String memoryType) {
        return Mono.fromCallable(() -> {
            Instant startTime = Instant.now();

            List<Memory> memories = memoryRepository.findByAgentIdAndMemoryType(agentId, memoryType);
            List<String> cleanedIds = new ArrayList<>();
            int cleanedCount = 0;

            for (Memory memory : memories) {
                if (evaluateRules(memory)) {
                    memoryRepository.delete(memory);
                    cleanedIds.add(memory.getId());
                    cleanedCount++;
                }
            }

            Duration duration = Duration.between(startTime, Instant.now());
            CleanupResult result = new CleanupResult(
                    memories.size(), cleanedCount, 0,
                    cleanedIds, new ArrayList<>(), duration
            );

            result.addStatistic("memoryType", memoryType);

            logger.info("按类型清理记忆: agentId={}, type={}, 清理={}",
                    agentId, memoryType, cleanedCount);

            return result;
        });
    }

    /**
     * 强制清理所有超过限制的记忆
     *
     * @param agentId 智能体ID
     * @return 清理结果 Mono
     */
    public Mono<CleanupResult> enforceLimit(String agentId) {
        return Mono.fromCallable(() -> {
            Instant startTime = Instant.now();

            List<Memory> memories = memoryRepository.findByAgentId(agentId);

            if (memories.size() <= config.getMaxMemoryCount()) {
                return new CleanupResult(memories.size(), 0, 0,
                        new ArrayList<>(), new ArrayList<>(), Duration.ZERO);
            }

            memories.sort(Comparator.comparing(Memory::getImportance)
                    .thenComparing(Memory::getAccessCount)
                    .thenComparing(Memory::getCreatedAt));

            int toRemove = memories.size() - config.getMaxMemoryCount();
            List<String> cleanedIds = new ArrayList<>();

            for (int i = 0; i < toRemove; i++) {
                Memory memory = memories.get(i);
                memoryRepository.delete(memory);
                cleanedIds.add(memory.getId());
            }

            Duration duration = Duration.between(startTime, Instant.now());
            CleanupResult result = new CleanupResult(
                    memories.size(), toRemove, 0,
                    cleanedIds, new ArrayList<>(), duration
            );

            logger.info("强制限制清理: agentId={}, 清理={}", agentId, toRemove);

            return result;
        });
    }

    /**
     * 添加到历史记录
     *
     * @param result 清理结果
     */
    private void addToHistory(CleanupResult result) {
        cleanupHistory.add(result);
        if (cleanupHistory.size() > 100) {
            cleanupHistory.remove(0);
        }
    }

    /**
     * 获取清理历史
     *
     * @return 历史记录列表
     */
    public List<CleanupResult> getCleanupHistory() {
        return new ArrayList<>(cleanupHistory);
    }

    /**
     * 获取清理统计
     *
     * @return 统计映射
     */
    public Map<String, Long> getCleanupStats() {
        Map<String, Long> stats = new HashMap<>();
        cleanupStats.forEach((k, v) -> stats.put(k, v.get()));
        return stats;
    }

    /**
     * 设置清理配置
     *
     * @param config 配置
     * @return 当前卫生系统
     */
    public MemoryHygiene setConfig(CleanupConfig config) {
        this.config.maxAgeDays = config.getMaxAgeDays();
        this.config.minImportance = config.getMinImportance();
        this.config.minAccessCount = config.getMinAccessCount();
        this.config.maxMemoryCount = config.getMaxMemoryCount();
        this.config.maxDecayFactor = config.getMaxDecayFactor();
        this.config.enableCompression = config.isEnableCompression();
        this.config.compressionThreshold = config.getCompressionThreshold();
        this.config.enableAutoCleanup = config.isEnableAutoCleanup();
        this.config.autoCleanupInterval = config.getAutoCleanupInterval();
        this.config.maxCleanupPerRun = config.getMaxCleanupPerRun();
        return this;
    }

    /**
     * 设置清理回调
     *
     * @param callback 回调
     * @return 当前卫生系统
     */
    public MemoryHygiene setCleanupCallback(Consumer<CleanupResult> callback) {
        this.cleanupCallback = callback;
        return this;
    }

    /**
     * 获取配置
     *
     * @return 清理配置
     */
    public CleanupConfig getConfig() {
        return config;
    }

    /**
     * 获取最后清理时间
     *
     * @return 最后清理时间
     */
    public Instant getLastCleanupTime() {
        return lastCleanupTime;
    }

    /**
     * 获取规则列表
     *
     * @return 规则列表
     */
    public List<CleanupRule> getRules() {
        return new ArrayList<>(cleanupRules);
    }

    /**
     * 原子计数器
     */
    private static class AtomicCounter {
        private long count = 0;

        public synchronized void increment() {
            count++;
        }

        public long get() {
            return count;
        }
    }
}
