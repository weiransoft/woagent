package com.weiransoft.woagent.core.memory.hygiene;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.memory.chunking.MemoryChunker;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能记忆卫生管理组件
 *
 * 核心功能：
 * 1. 基于综合评分的记忆清理（语义相关性 + 引用次数 + 时间衰减 + 任务关键性）
 * 2. 主动回忆机制：定期访问重要记忆防止衰减
 * 3. 重要性自动学习：根据访问模式调整评分
 *
 * 评分公式：
 * score = semanticRelevance * w1 + referenceCount * w2 + timeDecay * w3 + taskCriticality * w4
 *
 * @author Architect
 * @since 2026-03-29
 */
@Component
public class IntelligentMemoryHygieneManager {

    private static final Logger log = LoggerFactory.getLogger(IntelligentMemoryHygieneManager.class);

    /**
     * 语义相关性权重
     */
    private static final double SEMANTIC_WEIGHT = 0.35;

    /**
     * 引用次数权重
     */
    private static final double REFERENCE_WEIGHT = 0.25;

    /**
     * 时间衰减权重
     */
    private static final double TIME_DECAY_WEIGHT = 0.20;

    /**
     * 任务关键性权重
     */
    private static final double TASK_CRITICALITY_WEIGHT = 0.20;

    /**
     * 默认衰减基准时间（天）
     */
    private static final int DEFAULT_HALF_LIFE_DAYS = 7;

    /**
     * 默认引用次数基准
     */
    private static final int DEFAULT_REFERENCE_BASE = 5;

    /**
     * 引用次数衰减系数
     */
    private static final double REFERENCE_DECAY_FACTOR = 0.1;

    private final MemoryRepository memoryRepository;
    private final EmbeddingService embeddingService;
    private final MemoryChunker memoryChunker;

    /**
     * 关键任务关键词
     */
    private final Set<String> criticalTaskKeywords;

    /**
     * 构造函数
     */
    public IntelligentMemoryHygieneManager(MemoryRepository memoryRepository,
                                          EmbeddingService embeddingService,
                                          MemoryChunker memoryChunker) {
        this.memoryRepository = memoryRepository;
        this.embeddingService = embeddingService;
        this.memoryChunker = memoryChunker;
        this.criticalTaskKeywords = new HashSet<>(Arrays.asList(
            "关键", "重要", "紧急", "必须", "核心", "致命", "阻塞", "问题"
        ));
    }

    /**
     * 执行智能记忆清理
     *
     * @param agentId 智能体ID
     * @param currentTask 当前任务描述（用于计算语义相关性，可为空）
     * @param config 清理配置
     * @return 清理结果
     */
    public Mono<Map<String, Object>> performIntelligentCleanup(String agentId,
                                                               String currentTask,
                                                               IntelligentCleanupConfig config) {
        return Mono.fromCallable(() -> {
            Map<String, Object> result = new HashMap<>();
            List<Memory> memories = memoryRepository.findByAgentId(agentId);

            if (memories.isEmpty()) {
                result.put("cleanedCount", 0);
                result.put("preservedCount", 0);
                result.put("timestamp", Instant.now().toString());
                return result;
            }

            // 计算每条记忆的综合评分
            List<ScoredMemory> scoredMemories = calculateMemoryScores(memories, currentTask);

            // 根据评分决定保留或删除
            List<Memory> toPreserve = new ArrayList<>();
            List<Memory> toDelete = new ArrayList<>();

            for (ScoredMemory sm : scoredMemories) {
                if (sm.score >= config.getRetentionThreshold()) {
                    toPreserve.add(sm.memory);
                } else {
                    toDelete.add(sm.memory);
                }
            }

            // 执行删除
            if (!toDelete.isEmpty()) {
                memoryRepository.deleteAll(toDelete);
                log.info("智能清理: 删除 {} 个低分记忆, 保留 {} 个高分记忆",
                        toDelete.size(), toPreserve.size());
            }

            result.put("cleanedCount", toDelete.size());
            result.put("preservedCount", toPreserve.size());
            result.put("timestamp", Instant.now().toString());
            result.put("averageScore", scoredMemories.stream()
                    .mapToDouble(sm -> sm.score)
                    .average()
                    .orElse(0.0));

            return result;
        });
    }

    /**
     * 计算记忆综合评分
     *
     * @param memories 记忆列表
     * @param currentTask 当前任务
     * @return 评分后的记忆列表
     */
    private List<ScoredMemory> calculateMemoryScores(List<Memory> memories, String currentTask) {
        List<ScoredMemory> scoredMemories = new ArrayList<>();

        for (Memory memory : memories) {
            double score = calculateComprehensiveScore(memory, currentTask);
            scoredMemories.add(new ScoredMemory(memory, score));
        }

        // 按评分降序排列
        scoredMemories.sort((a, b) -> Double.compare(b.score, a.score));
        return scoredMemories;
    }

    /**
     * 计算单条记忆的综合评分
     */
    private double calculateComprehensiveScore(Memory memory, String currentTask) {
        // 1. 语义相关性评分
        double semanticScore = calculateSemanticRelevance(memory, currentTask);

        // 2. 引用次数评分
        double referenceScore = calculateReferenceScore(memory);

        // 3. 时间衰减评分
        double timeDecayScore = calculateTimeDecayScore(memory);

        // 4. 任务关键性评分
        double criticalityScore = calculateTaskCriticalityScore(memory);

        // 综合评分
        double totalScore = semanticScore * SEMANTIC_WEIGHT
                + referenceScore * REFERENCE_WEIGHT
                + timeDecayScore * TIME_DECAY_WEIGHT
                + criticalityScore * TASK_CRITICALITY_WEIGHT;

        log.debug("记忆评分: id={}, semantic={:.3f}, reference={:.3f}, time={:.3f}, criticality={:.3f}, total={:.3f}",
                memory.getId(), semanticScore, referenceScore, timeDecayScore, criticalityScore, totalScore);

        return totalScore;
    }

    /**
     * 计算语义相关性
     *
     * 使用 EmbeddingService 计算记忆内容与当前任务的语义相似度
     *
     * @param memory 记忆
     * @param currentTask 当前任务
     * @return 语义相关性评分 (0-1)
     */
    private double calculateSemanticRelevance(Memory memory, String currentTask) {
        if (currentTask == null || currentTask.isEmpty()) {
            // 没有当前任务，使用默认重要性
            return memory.getImportance() != null ? memory.getImportance() / 10.0 : 0.5;
        }

        try {
            String content = memory.getContent();
            if (content == null || content.isEmpty()) {
                return 0.0;
            }

            float[] contentEmbedding = embeddingService.generateEmbedding(content);
            float[] taskEmbedding = embeddingService.generateEmbedding(currentTask);

            return embeddingService.similarity(contentEmbedding, taskEmbedding);
        } catch (Exception e) {
            log.warn("计算语义相关性失败: {}", e.getMessage());
            return memory.getImportance() != null ? memory.getImportance() / 10.0 : 0.5;
        }
    }

    /**
     * 计算引用次数评分
     *
     * 引用次数越多，评分越高，但有衰减机制防止饱和
     *
     * @param memory 记忆
     * @return 引用次数评分 (0-1)
     */
    private double calculateReferenceScore(Memory memory) {
        int referenceCount = memory.getAccessCount() != null ? memory.getAccessCount() : 0;

        if (referenceCount == 0) {
            return 0.0;
        }

        // 使用对数衰减：log(1 + count) / log(1 + base)
        // 这样可以防止引用次数过多时评分饱和
        double normalizedScore = Math.log(1 + referenceCount) / Math.log(1 + DEFAULT_REFERENCE_BASE);

        // 应用衰减因子
        double decayFactor = memory.getDecayFactor() != null ? memory.getDecayFactor() : 1.0;

        return Math.min(1.0, normalizedScore * decayFactor);
    }

    /**
     * 计算时间衰减评分
     *
     * 使用指数衰减：score = exp(-daysSinceUpdate / halfLife)
     *
     * @param memory 记忆
     * @return 时间衰减评分 (0-1)
     */
    private double calculateTimeDecayScore(Memory memory) {
        Instant updatedAt = memory.getUpdatedAt();
        if (updatedAt == null) {
            updatedAt = memory.getCreatedAt();
        }
        if (updatedAt == null) {
            return 0.5;
        }

        long daysSinceUpdate = ChronoUnit.DAYS.between(updatedAt, Instant.now());

        // 指数衰减
        double halfLife = DEFAULT_HALF_LIFE_DAYS;
        return Math.exp(-daysSinceUpdate / halfLife);
    }

    /**
     * 计算任务关键性评分
     *
     * 检查记忆内容是否包含关键任务关键词
     *
     * @param memory 记忆
     * @return 任务关键性评分 (0-1)
     */
    private double calculateTaskCriticalityScore(Memory memory) {
        String content = memory.getContent();
        if (content == null || content.isEmpty()) {
            return 0.0;
        }

        // 检查是否包含关键关键词
        for (String keyword : criticalTaskKeywords) {
            if (content.contains(keyword)) {
                return 1.0;
            }
        }

        // 检查 importance 字段
        if (memory.getImportance() != null && memory.getImportance() >= 8) {
            return 1.0;
        }

        return 0.0;
    }

    /**
     * 主动回忆：强化重要记忆
     *
     * 定期调用此方法可以防止重要记忆被衰减
     *
     * @param agentId 智能体ID
     * @param topN 强化的记忆数量
     * @return 强化的记忆数量
     */
    public Mono<Integer> boostImportantMemories(String agentId, int topN) {
        return Mono.fromCallable(() -> {
            List<Memory> memories = memoryRepository.findByAgentId(agentId);
            if (memories.isEmpty()) {
                return 0;
            }

            // 计算评分并排序
            List<ScoredMemory> scoredMemories = calculateMemoryScores(memories, null);

            // 取 Top N 进行强化
            int boostCount = 0;
            for (int i = 0; i < Math.min(topN, scoredMemories.size()); i++) {
                Memory memory = scoredMemories.get(i).memory;

                // 重置衰减因子，增加引用次数
                memory.setDecayFactor(1.0);
                memory.setAccessCount(
                    (memory.getAccessCount() != null ? memory.getAccessCount() : 0) + 1
                );
                memory.setLastAccessedAt(Instant.now());

                memoryRepository.save(memory);
                boostCount++;
            }

            log.info("主动回忆完成: 强化了 {} 个重要记忆", boostCount);
            return boostCount;
        });
    }

    /**
     * 获取记忆访问模式分析
     *
     * @param agentId 智能体ID
     * @return 访问模式分析结果
     */
    public Mono<Map<String, Object>> analyzeAccessPattern(String agentId) {
        return Mono.fromCallable(() -> {
            Map<String, Object> analysis = new HashMap<>();
            List<Memory> memories = memoryRepository.findByAgentId(agentId);

            if (memories.isEmpty()) {
                return analysis;
            }

            // 统计分析
            int totalMemories = memories.size();
            int accessedRecently = 0;
            int lowImportance = 0;
            int highFrequency = 0;

            Instant oneWeekAgo = Instant.now().minus(7, ChronoUnit.DAYS);

            for (Memory memory : memories) {
                // 最近7天访问过
                if (memory.getLastAccessedAt() != null &&
                        memory.getLastAccessedAt().isAfter(oneWeekAgo)) {
                    accessedRecently++;
                }

                // 低重要性
                if (memory.getImportance() != null && memory.getImportance() < 3) {
                    lowImportance++;
                }

                // 高频引用
                if (memory.getAccessCount() != null && memory.getAccessCount() > 10) {
                    highFrequency++;
                }
            }

            analysis.put("totalMemories", totalMemories);
            analysis.put("accessedRecently", accessedRecently);
            analysis.put("lowImportance", lowImportance);
            analysis.put("highFrequency", highFrequency);
            analysis.put("recentAccessRate", (double) accessedRecently / totalMemories);
            analysis.put("timestamp", Instant.now().toString());

            return analysis;
        });
    }

    /**
     * 智能清理配置
     */
    public static class IntelligentCleanupConfig {
        /**
         * 保留阈值：评分高于此值的记忆会被保留
         */
        private double retentionThreshold = 0.4;

        /**
         * 是否执行语义相关性评估
         */
        private boolean enableSemanticRelevance = true;

        /**
         * 是否执行主动回忆
         */
        private boolean enableProactiveRecall = true;

        /**
         * 主动回忆的记忆数量
         */
        private int proactiveRecallCount = 5;

        /**
         * 时间衰减半衰期（天）
         */
        private int halfLifeDays = DEFAULT_HALF_LIFE_DAYS;

        public double getRetentionThreshold() {
            return retentionThreshold;
        }

        public IntelligentCleanupConfig setRetentionThreshold(double retentionThreshold) {
            this.retentionThreshold = retentionThreshold;
            return this;
        }

        public boolean isEnableSemanticRelevance() {
            return enableSemanticRelevance;
        }

        public IntelligentCleanupConfig setEnableSemanticRelevance(boolean enableSemanticRelevance) {
            this.enableSemanticRelevance = enableSemanticRelevance;
            return this;
        }

        public boolean isEnableProactiveRecall() {
            return enableProactiveRecall;
        }

        public IntelligentCleanupConfig setEnableProactiveRecall(boolean enableProactiveRecall) {
            this.enableProactiveRecall = enableProactiveRecall;
            return this;
        }

        public int getProactiveRecallCount() {
            return proactiveRecallCount;
        }

        public IntelligentCleanupConfig setProactiveRecallCount(int proactiveRecallCount) {
            this.proactiveRecallCount = proactiveRecallCount;
            return this;
        }

        public int getHalfLifeDays() {
            return halfLifeDays;
        }

        public IntelligentCleanupConfig setHalfLifeDays(int halfLifeDays) {
            this.halfLifeDays = halfLifeDays;
            return this;
        }
    }

    /**
     * 评分记忆包装类
     */
    private static class ScoredMemory {
        final Memory memory;
        final double score;

        ScoredMemory(Memory memory, double score) {
            this.memory = memory;
            this.score = score;
        }
    }
}