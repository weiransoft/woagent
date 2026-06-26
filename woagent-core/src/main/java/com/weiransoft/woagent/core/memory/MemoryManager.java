package com.weiransoft.woagent.core.memory;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.associator.MemoryAssociator;
import com.weiransoft.woagent.core.memory.chunking.MemoryChunker;
import com.weiransoft.woagent.core.memory.hygiene.MemoryHygieneManager;
import com.weiransoft.woagent.core.memory.retriever.MemoryRetriever;
import com.weiransoft.woagent.core.memory.store.MemoryStore;
import com.weiransoft.woagent.core.memory.update.ExternalDataSource;
import com.weiransoft.woagent.core.memory.update.KnowledgeUpdater;
import com.weiransoft.woagent.core.memory.update.UpdateScheduler;
import com.weiransoft.woagent.core.memory.update.UpdateValidator;
import com.weiransoft.woagent.core.memory.working.WorkingMemoryManager;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 记忆管理器
 * 管理智能体的记忆存储、检索和遗忘
 * 采用组合器模式，整合各个子组件的功能
 * 
 * 记忆类型：
 * - EPISODIC（情景记忆）：具体事件和经历
 * - SEMANTIC（语义记忆）：概念和知识
 * - PROCEDURAL（程序记忆）：技能和流程
 * - WORKING（工作记忆）：当前任务的临时信息
 */
@Component
public class MemoryManager {

    private static final Logger log = LoggerFactory.getLogger(MemoryManager.class);

    private final MemoryStore memoryStore;
    private final MemoryRetriever memoryRetriever;
    private final WorkingMemoryManager workingMemoryManager;
    private final MemoryHygieneManager memoryHygieneManager;
    private final MemoryAssociator memoryAssociator;
    private final MemoryChunker memoryChunker;
    private final MemoryRepository memoryRepository;
    private final KnowledgeUpdater knowledgeUpdater;
    private final UpdateScheduler updateScheduler;
    private final UpdateValidator updateValidator;

    public MemoryManager(
            MemoryStore memoryStore,
            MemoryRetriever memoryRetriever,
            WorkingMemoryManager workingMemoryManager,
            MemoryHygieneManager memoryHygieneManager,
            MemoryAssociator memoryAssociator,
            MemoryChunker memoryChunker,
            MemoryRepository memoryRepository,
            KnowledgeUpdater knowledgeUpdater,
            UpdateScheduler updateScheduler,
            UpdateValidator updateValidator) {
        this.memoryStore = memoryStore;
        this.memoryRetriever = memoryRetriever;
        this.workingMemoryManager = workingMemoryManager;
        this.memoryHygieneManager = memoryHygieneManager;
        this.memoryAssociator = memoryAssociator;
        this.memoryChunker = memoryChunker;
        this.memoryRepository = memoryRepository;
        this.knowledgeUpdater = knowledgeUpdater;
        this.updateScheduler = updateScheduler;
        this.updateValidator = updateValidator;
    }

    /**
     * 设置是否启用重排序
     * @param enabled 是否启用
     */
    public void setRerankingEnabled(boolean enabled) {
        memoryRetriever.setRerankingEnabled(enabled);
    }

    /**
     * 设置默认返回结果数量
     * @param topN 数量
     */
    public void setDefaultTopN(int topN) {
        memoryRetriever.setDefaultTopN(topN);
    }

    /**
     * 存储记忆
     * @param memory 记忆对象
     * @return 存储后的记忆
     */
    @Observe(
            eventType = ObserverEvent.EventType.MEMORY_ADD,
            message = "存储记忆",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Memory> store(Memory memory) {
        return memoryStore.store(memory);
    }

    /**
     * 存储情景记忆
     * @param agentId 智能体 ID
     * @param content 记忆内容
     * @param context 上下文
     * @return 存储后的记忆
     */
    @Observe(
            eventType = ObserverEvent.EventType.MEMORY_ADD,
            message = "存储情景记忆：agentId=#agentId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Memory> storeEpisodic(String agentId, String content, String context) {
        return memoryStore.storeEpisodic(agentId, content, context);
    }

    /**
     * 存储语义记忆
     * @param agentId 智能体 ID
     * @param content 记忆内容
     * @param keywords 关键词
     * @return 存储后的记忆
     */
    @Observe(
            eventType = ObserverEvent.EventType.MEMORY_ADD,
            message = "存储语义记忆：agentId=#agentId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Memory> storeSemantic(String agentId, String content, String keywords) {
        return memoryStore.storeSemantic(agentId, content, keywords);
    }

    /**
     * 存储程序记忆
     * @param agentId 智能体 ID
     * @param content 记忆内容
     * @param summary 摘要
     * @return 存储后的记忆
     */
    @Observe(
            eventType = ObserverEvent.EventType.MEMORY_ADD,
            message = "存储程序记忆：agentId=#agentId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Memory> storeProcedural(String agentId, String content, String summary) {
        return memoryStore.storeProcedural(agentId, content, summary);
    }

    /**
     * 检索记忆
     * @param memoryId 记忆 ID
     * @return 记忆对象
     */
    @Observe(
            eventType = ObserverEvent.EventType.MEMORY_SEARCH,
            message = "检索记忆：#memoryId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Memory> retrieve(String memoryId) {
        return memoryRetriever.retrieve(memoryId);
    }

    /**
     * 检索智能体的所有记忆
     * @param agentId 智能体ID
     * @return 记忆列表
     */
    public Flux<Memory> retrieveByAgent(String agentId) {
        return memoryRetriever.retrieveByAgent(agentId);
    }

    /**
     * 按类型检索记忆
     * @param agentId 智能体ID
     * @param memoryType 记忆类型
     * @return 记忆列表
     */
    public Flux<Memory> retrieveByType(String agentId, String memoryType) {
        return memoryRetriever.retrieveByType(agentId, memoryType);
    }

    /**
     * 根据标签检索记忆
     * @param tagId 标签ID
     * @return 记忆列表
     */
    public Mono<List<Memory>> retrieveByTag(String tagId) {
        return memoryRetriever.retrieveByTag(tagId);
    }

    /**
     * 根据多个标签检索记忆（交集）
     * @param tagIds 标签ID列表
     * @return 记忆列表
     */
    public Mono<List<Memory>> retrieveByTags(List<String> tagIds) {
        return memoryRetriever.retrieveByTags(tagIds);
    }

    /**
     * 根据标签维度检索记忆
     * @param dimension 标签维度
     * @param tagName 标签名称
     * @return 记忆列表
     */
    public Mono<List<Memory>> retrieveByDimensionTag(com.weiransoft.woagent.core.memory.tag.TagManager.TagDimension dimension, String tagName) {
        return memoryRetriever.retrieveByDimensionTag(dimension, tagName);
    }

    /**
     * 语义搜索记忆（支持重排序）
     * @param agentId 智能体ID
     * @param query 查询文本
     * @param limit 返回数量限制
     * @return 相关记忆列表
     */
    public Mono<List<Memory>> semanticSearch(String agentId, String query, int limit) {
        return memoryRetriever.semanticSearch(agentId, query, limit);
    }

    /**
     * 混合检索（关键词 + 语义，支持重排序）
     * @param agentId 智能体ID
     * @param query 查询文本
     * @param keywords 关键词
     * @param limit 返回数量限制
     * @return 相关记忆列表
     */
    public Mono<List<Memory>> hybridSearch(String agentId, String query, List<String> keywords, int limit) {
        return memoryRetriever.hybridSearch(agentId, query, keywords, limit);
    }

    /**
     * 应用记忆衰减
     * @param agentId 智能体ID
     */
    public Mono<Void> applyDecay(String agentId) {
        return memoryHygieneManager.applyDecay(agentId);
    }

    /**
     * 巩固记忆（增加重要性）
     * @param memoryId 记忆ID
     * @param importance 增加的重要性值
     */
    public Mono<Void> consolidate(String memoryId, int importance) {
        return memoryHygieneManager.consolidate(memoryId, importance);
    }

    /**
     * 关联记忆
     * @param memoryId1 记忆ID 1
     * @param memoryId2 记忆ID 2
     */
    public Mono<Void> associate(String memoryId1, String memoryId2) {
        return memoryAssociator.associate(memoryId1, memoryId2);
    }

    /**
     * 获取工作记忆
     * @param agentId 智能体ID
     * @return 工作记忆列表
     */
    public Mono<List<Memory>> getWorkingMemory(String agentId) {
        return workingMemoryManager.getWorkingMemory(agentId);
    }

    /**
     * 添加到工作记忆
     * @param agentId 智能体ID
     * @param memory 记忆
     * @return 操作结果
     */
    public Mono<Boolean> addToWorkingMemory(String agentId, Memory memory) {
        return workingMemoryManager.addToWorkingMemory(agentId, memory);
    }

    /**
     * 清空工作记忆
     * @param agentId 智能体ID
     * @return 操作结果
     */
    public Mono<Boolean> clearWorkingMemory(String agentId) {
        return workingMemoryManager.clearWorkingMemory(agentId);
    }

    /**
     * 合并相关记忆
     * @param agentId 智能体ID
     * @param similarityThreshold 相似度阈值
     * @return 合并后的记忆
     */
    public Mono<Memory> mergeRelatedMemories(String agentId, double similarityThreshold) {
        return memoryHygieneManager.mergeRelatedMemories(agentId, similarityThreshold);
    }

    /**
     * 获取记忆分块
     * 根据记忆 ID 获取记忆内容并进行分块处理
     *
     * @param memoryId 记忆ID
     * @param chunkSize 块大小
     * @return 分块结果 Mono，如果记忆不存在则返回 Mono.empty()
     */
    public Mono<MemoryChunker.ChunkingResult> getMemoryChunks(String memoryId, int chunkSize) {
        return Mono.fromCallable(() -> {
            // 1. 验证记忆 ID
            if (memoryId == null || memoryId.isEmpty()) {
                log.warn("记忆 ID 为空，无法获取分块");
                throw new IllegalArgumentException("记忆 ID 不能为空");
            }

            // 2. 查找记忆
            Memory memory = memoryRepository.findById(memoryId).orElse(null);
            if (memory == null) {
                log.warn("记忆不存在: {}", memoryId);
                throw new IllegalArgumentException("记忆不存在: " + memoryId);
            }

            // 3. 处理空内容
            String content = memory.getContent();
            if (content == null || content.isEmpty()) {
                log.debug("记忆内容为空，返回空分块结果: {}", memoryId);
                return new MemoryChunker.ChunkingResult("", List.of(),
                    MemoryChunker.ChunkingStrategy.FIXED_SIZE, 0);
            }

            // 4. 配置分块器
            MemoryChunker.ChunkingConfig config = new MemoryChunker.ChunkingConfig()
                .setChunkSize(chunkSize)
                .setOverlap(Math.max(chunkSize / 10, 50));

            // 5. 执行分块
            MemoryChunker chunker = new MemoryChunker(config);
            MemoryChunker.ChunkingResult result = chunker.chunk(content, MemoryChunker.ChunkingStrategy.FIXED_SIZE);

            log.debug("记忆分块完成: memoryId={}, chunkCount={}, totalChars={}",
                memoryId, result.getChunkCount(), result.getTotalCharacters());

            return result;
        }).onErrorResume(IllegalArgumentException.class, e -> {
            // 对于参数错误，返回空 Mono
            log.debug("参数错误，返回空结果: {}", e.getMessage());
            return Mono.empty();
        });
    }

    /**
     * 添加关联记忆
     * @param memoryId 记忆ID
     * @param relatedMemoryId 关联记忆ID
     * @param strength 关联强度（0-1）
     * @return 更新后的记忆
     */
    public Mono<Memory> addRelatedMemory(String memoryId, String relatedMemoryId, double strength) {
        return memoryAssociator.addRelatedMemory(memoryId, relatedMemoryId, strength);
    }

    /**
     * 移除关联记忆
     * @param memoryId 记忆ID
     * @param relatedMemoryId 关联记忆ID
     * @return 更新后的记忆
     */
    public Mono<Memory> removeRelatedMemory(String memoryId, String relatedMemoryId) {
        return memoryAssociator.removeRelatedMemory(memoryId, relatedMemoryId);
    }

    /**
     * 获取关联记忆
     * @param memoryId 记忆ID
     * @param limit 限制数量
     * @return 关联记忆列表
     */
    public Mono<List<Memory>> getRelatedMemories(String memoryId, int limit) {
        return memoryAssociator.getRelatedMemories(memoryId, limit);
    }

    /**
     * 自动建立记忆关联
     * @param memoryId 记忆ID
     * @param threshold 相似度阈值
     * @return 建立的关联数量
     */
    public Mono<Integer> autoRelateMemories(String memoryId, double threshold) {
        return memoryAssociator.autoRelateMemories(memoryId, threshold);
    }

    /**
     * 执行记忆卫生清理
     * @param agentId 智能体 ID
     * @param config 清理配置
     * @return 清理结果
     */
    public Mono<Map<String, Object>> performMemoryHygiene(String agentId, MemoryHygieneConfig config) {
        com.weiransoft.woagent.core.memory.hygiene.MemoryHygieneManager.MemoryHygieneConfig hygieneConfig = new com.weiransoft.woagent.core.memory.hygiene.MemoryHygieneManager.MemoryHygieneConfig();
        hygieneConfig.setCleanLowImportance(config.isCleanLowImportance());
        hygieneConfig.setCleanUnaccessed(config.isCleanUnaccessed());
        hygieneConfig.setMergeSimilar(config.isMergeSimilar());
        hygieneConfig.setOptimizeEmbeddings(config.isOptimizeEmbeddings());
        hygieneConfig.setMinImportance(config.getMinImportance());
        hygieneConfig.setMaxUnaccessedDays(config.getMaxUnaccessedDays());
        hygieneConfig.setSimilarityThreshold(config.getSimilarityThreshold());
        return memoryHygieneManager.performMemoryHygiene(agentId, hygieneConfig);
    }

    /**
     * 删除记忆
     * @param memoryId 记忆 ID
     * @return 是否成功
     */
    public Mono<Boolean> delete(String memoryId) {
        return Mono.fromCallable(() -> {
            memoryRepository.deleteById(memoryId);
            log.info("删除记忆：{}", memoryId);
            return true;
        });
    }

    /**
     * 根据智能体ID删除记忆
     * @param agentId 智能体 ID
     * @return 是否成功
     */
    @org.springframework.transaction.annotation.Transactional
    public Mono<Boolean> deleteMemoriesByAgentId(String agentId) {
        return Mono.fromCallable(() -> {
            memoryRepository.deleteByAgentId(agentId);
            log.info("删除智能体 {} 的所有记忆", agentId);
            return true;
        });
    }

    /**
     * 根据键删除记忆（模糊匹配）
     * @param agentId 智能体 ID
     * @param key 记忆键
     * @return 是否成功
     */
    public Mono<Boolean> forget(String agentId, String key) {
        return retrieveByAgent(agentId)
                .filter(m -> m.getContent() != null && m.getContent().contains(key))
                .flatMap(m -> delete(m.getId()))
                .then(Mono.just(true));
    }

    /**
     * 获取记忆统计信息
     * @return 统计信息
     */
    public Mono<MemoryStats> getStats() {
        return Mono.fromCallable(() -> {
            List<Memory> allMemories = memoryRepository.findAll();
            MemoryStats stats = new MemoryStats();
            stats.setTotal(allMemories.size());
            
            // 按类型统计
            Map<String, Long> byType = allMemories.stream()
                    .collect(java.util.stream.Collectors.groupingBy(
                            Memory::getMemoryType,
                            java.util.stream.Collectors.counting()));
            stats.setByType(byType);
            
            // 计算总大小（估算）
            long totalSize = allMemories.stream()
                    .filter(m -> m.getContent() != null)
                    .mapToLong(m -> m.getContent().length() * 2) // 每个字符 2 字节
                    .sum();
            stats.setSizeBytes(totalSize);
            
            log.debug("获取记忆统计信息：总数={}, 类型={}", stats.getTotal(), byType.keySet());
            return stats;
        });
    }

    /**
     * 清理过期记忆
     * @param agentId 智能体 ID
     * @param days 天数
     * @return 清理的记忆数量
     */
    public Mono<Long> cleanup(String agentId, int days) {
        return Mono.fromCallable(() -> {
            java.time.Instant cutoffDate = java.time.Instant.now().minus(java.time.Duration.ofDays(days));
            List<com.weiransoft.woagent.core.entity.Memory> memories = memoryRepository.findByAgentId(agentId);
            
            long count = memories.stream()
                    .filter(m -> m.getCreatedAt() != null && m.getCreatedAt().isBefore(cutoffDate))
                    .peek(m -> memoryRepository.deleteById(m.getId()))
                    .count();
            
            log.info("清理过期记忆：agentId={}, 天数={}, 清理数量={}", agentId, days, count);
            return count;
        });
    }

    /**
     * 记忆统计信息
     */
    public static class MemoryStats {
        private int total;
        private Map<String, Long> byType;
        private Map<String, Long> byClassification;
        private long sizeBytes;

        public int getTotal() {
            return total;
        }

        public void setTotal(int total) {
            this.total = total;
        }

        public Map<String, Long> getByType() {
            return byType;
        }

        public void setByType(Map<String, Long> byType) {
            this.byType = byType;
        }

        public Map<String, Long> getByClassification() {
            return byClassification;
        }

        public void setByClassification(Map<String, Long> byClassification) {
            this.byClassification = byClassification;
        }

        public long getSizeBytes() {
            return sizeBytes;
        }

        public void setSizeBytes(long sizeBytes) {
            this.sizeBytes = sizeBytes;
        }

        @Override
        public String toString() {
            return "MemoryStats{" +
                    "total=" + total +
                    ", byType=" + byType +
                    ", byClassification=" + byClassification +
                    ", sizeBytes=" + sizeBytes +
                    '}';
        }
    }

    /**
     * 记忆卫生清理配置
     */
    public static class MemoryHygieneConfig {
        private boolean cleanLowImportance = true;
        private boolean cleanUnaccessed = true;
        private boolean mergeSimilar = true;
        private boolean optimizeEmbeddings = true;
        private int minImportance = 3;
        private int maxUnaccessedDays = 30;
        private double similarityThreshold = 0.8;

        public boolean isCleanLowImportance() {
            return cleanLowImportance;
        }

        public MemoryHygieneConfig setCleanLowImportance(boolean cleanLowImportance) {
            this.cleanLowImportance = cleanLowImportance;
            return this;
        }

        public boolean isCleanUnaccessed() {
            return cleanUnaccessed;
        }

        public MemoryHygieneConfig setCleanUnaccessed(boolean cleanUnaccessed) {
            this.cleanUnaccessed = cleanUnaccessed;
            return this;
        }

        public boolean isMergeSimilar() {
            return mergeSimilar;
        }

        public MemoryHygieneConfig setMergeSimilar(boolean mergeSimilar) {
            this.mergeSimilar = mergeSimilar;
            return this;
        }

        public boolean isOptimizeEmbeddings() {
            return optimizeEmbeddings;
        }

        public MemoryHygieneConfig setOptimizeEmbeddings(boolean optimizeEmbeddings) {
            this.optimizeEmbeddings = optimizeEmbeddings;
            return this;
        }

        public int getMinImportance() {
            return minImportance;
        }

        public MemoryHygieneConfig setMinImportance(int minImportance) {
            this.minImportance = minImportance;
            return this;
        }

        public int getMaxUnaccessedDays() {
            return maxUnaccessedDays;
        }

        public MemoryHygieneConfig setMaxUnaccessedDays(int maxUnaccessedDays) {
            this.maxUnaccessedDays = maxUnaccessedDays;
            return this;
        }

        public double getSimilarityThreshold() {
            return similarityThreshold;
        }

        public MemoryHygieneConfig setSimilarityThreshold(double similarityThreshold) {
            this.similarityThreshold = similarityThreshold;
            return this;
        }
    }

    // ==================== 动态更新功能 ====================

    /**
     * 创建手动更新任务
     * @param memoryId 记忆 ID
     * @param newContent 新内容
     * @param reason 更新原因
     * @return 更新任务
     */
    public KnowledgeUpdater.UpdateTask createManualUpdate(String memoryId, String newContent, String reason) {
        return knowledgeUpdater.triggerManualUpdate(memoryId, newContent, reason);
    }

    /**
     * 执行更新任务
     * @param taskId 任务 ID
     * @param memoryId 记忆 ID
     * @return 是否成功
     */
    public Mono<Boolean> executeUpdate(String taskId, String memoryId) {
        return Mono.fromCallable(() -> {
            // 获取当前记忆内容
            List<Memory> memories = memoryRepository.findById(memoryId)
                    .map(java.util.List::of)
                    .orElseGet(java.util.List::of);
            
            if (memories.isEmpty()) {
                log.warn("记忆不存在：{}", memoryId);
                return false;
            }
            
            Memory memory = memories.get(0);
            String currentContent = memory.getContent();
            
            // 执行更新
            String updatedContent = knowledgeUpdater.executeUpdate(taskId, currentContent);
            
            if (updatedContent != null) {
                // 更新记忆内容
                memory.setContent(updatedContent);
                memoryRepository.save(memory);
                log.info("记忆更新成功：{} - {}", memoryId, taskId);
                return true;
            }
            
            return false;
        });
    }

    /**
     * 调度定时更新
     * @param memoryId 记忆 ID
     * @param interval 更新间隔
     * @param dataSource 数据源
     * @return 是否成功
     */
    public boolean scheduleUpdate(String memoryId, Duration interval, ExternalDataSource dataSource) {
        return updateScheduler.schedule(memoryId, interval, () -> {
            // 获取最新更新
            dataSource.getLatestUpdates(memoryId)
                    .flatMapIterable(updates -> updates)
                    .flatMap(update -> {
                        // 验证更新
                        Memory memory = memoryRepository.findById(memoryId).orElse(null);
                        if (memory == null) {
                            return Mono.empty();
                        }
                        
                        UpdateValidator.ValidationResult result = updateValidator.validate(
                                memory.getContent(),
                                update.getContent(),
                                update.getSource(),
                                update.getCredibility()
                        );
                        
                        if (result.isValid()) {
                            // 创建更新任务
                            KnowledgeUpdater.UpdateTask task = knowledgeUpdater.triggerEventUpdate(
                                    memoryId,
                                    update.getContent(),
                                    update.getSource()
                            );
                            log.info("创建事件触发更新：{} - {}", memoryId, task.getTaskId());
                            return Mono.just(task);
                        } else {
                            log.warn("更新验证失败：{} - {}", memoryId, result.getMessage());
                            return Mono.empty();
                        }
                    })
                    .subscribe();
        });
    }

    /**
     * 取消定时更新
     * @param memoryId 记忆 ID
     * @return 是否成功
     */
    public boolean cancelUpdate(String memoryId) {
        return updateScheduler.cancel(memoryId);
    }

    /**
     * 暂停定时更新
     * @param memoryId 记忆 ID
     * @return 是否成功
     */
    public boolean pauseUpdate(String memoryId) {
        return updateScheduler.pause(memoryId);
    }

    /**
     * 恢复定时更新
     * @param memoryId 记忆 ID
     * @return 是否成功
     */
    public boolean resumeUpdate(String memoryId) {
        return updateScheduler.resume(memoryId);
    }

    /**
     * 获取更新任务状态
     * @param taskId 任务 ID
     * @return 任务状态
     */
    public KnowledgeUpdater.UpdateTask getUpdateTaskStatus(String taskId) {
        return knowledgeUpdater.getTask(taskId);
    }

    /**
     * 获取版本历史
     * @param memoryId 记忆 ID
     * @return 版本列表
     */
    public List<KnowledgeUpdater.VersionRecord> getVersionHistory(String memoryId) {
        return knowledgeUpdater.getVersionHistory(memoryId);
    }

    /**
     * 回滚到指定版本
     * @param memoryId 记忆 ID
     * @param versionId 版本 ID
     * @return 更新任务
     */
    public KnowledgeUpdater.UpdateTask rollbackToVersion(String memoryId, String versionId) {
        return knowledgeUpdater.rollback(memoryId, versionId);
    }

    /**
     * 获取更新统计
     * @return 统计信息
     */
    public Map<KnowledgeUpdater.UpdateStatus, Integer> getUpdateStatistics() {
        return knowledgeUpdater.getUpdateStatistics();
    }
}
