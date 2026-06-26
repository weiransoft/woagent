package com.weiransoft.woagent.core.memory.retriever;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.memory.tag.TagManager;
import com.weiransoft.woagent.core.reranker.RerankerManager;
import com.weiransoft.woagent.core.reranker.RerankerService;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 记忆检索组件
 * 负责记忆的检索、语义搜索和混合搜索
 */
@Component
public class MemoryRetriever {

    private static final Logger log = LoggerFactory.getLogger(MemoryRetriever.class);

    private final MemoryRepository memoryRepository;
    private final EmbeddingService embeddingService;
    private final RerankerManager rerankerManager;
    private final TagManager tagManager;

    /**
     * 是否启用重排序
     */
    private boolean rerankingEnabled = true;

    /**
     * 重排序返回top结果数量
     */
    private int defaultTopN = 10;

    public MemoryRetriever(MemoryRepository memoryRepository, EmbeddingService embeddingService, RerankerManager rerankerManager, TagManager tagManager) {
        this.memoryRepository = memoryRepository;
        this.embeddingService = embeddingService;
        this.rerankerManager = rerankerManager;
        this.tagManager = tagManager;
    }

    /**
     * 设置是否启用重排序
     * @param enabled 是否启用
     */
    public void setRerankingEnabled(boolean enabled) {
        this.rerankingEnabled = enabled;
        log.info("记忆重排序功能: {}", enabled ? "启用" : "禁用");
    }

    /**
     * 设置默认返回结果数量
     * @param topN 数量
     */
    public void setDefaultTopN(int topN) {
        this.defaultTopN = Math.max(1, topN);
    }

    /**
     * 检索记忆
     * @param memoryId 记忆ID
     * @return 记忆对象
     */
    public Mono<Memory> retrieve(String memoryId) {
        return Mono.fromCallable(() -> {
            Optional<Memory> memory = memoryRepository.findById(memoryId);
            memory.ifPresent(m -> {
                m.incrementAccess();
                memoryRepository.save(m);
            });
            return memory.orElse(null);
        });
    }

    /**
     * 检索智能体的所有记忆
     * @param agentId 智能体ID
     * @return 记忆列表
     */
    public Flux<Memory> retrieveByAgent(String agentId) {
        return Flux.fromIterable(memoryRepository.findByAgentId(agentId));
    }

    /**
     * 按类型检索记忆
     * @param agentId 智能体ID
     * @param memoryType 记忆类型
     * @return 记忆列表
     */
    public Flux<Memory> retrieveByType(String agentId, String memoryType) {
        return Flux.fromIterable(memoryRepository.findByAgentIdAndMemoryType(agentId, memoryType));
    }

    /**
     * 根据标签检索记忆
     * @param tagId 标签ID
     * @return 记忆列表
     */
    public Mono<List<Memory>> retrieveByTag(String tagId) {
        return tagManager.getMemoriesByTag(tagId)
                .flatMap(memoryIds -> {
                    List<Memory> memories = new ArrayList<>();
                    for (String memoryId : memoryIds) {
                        Optional<Memory> memory = memoryRepository.findById(memoryId);
                        memory.ifPresent(memories::add);
                    }
                    return Mono.just(memories);
                });
    }

    /**
     * 根据多个标签检索记忆（交集）
     * @param tagIds 标签ID列表
     * @return 记忆列表
     */
    public Mono<List<Memory>> retrieveByTags(List<String> tagIds) {
        return tagManager.getMemoriesByTags(tagIds)
                .flatMap(memoryIds -> {
                    List<Memory> memories = new ArrayList<>();
                    for (String memoryId : memoryIds) {
                        Optional<Memory> memory = memoryRepository.findById(memoryId);
                        memory.ifPresent(memories::add);
                    }
                    return Mono.just(memories);
                });
    }

    /**
     * 根据标签维度检索记忆
     * @param dimension 标签维度
     * @param tagName 标签名称
     * @return 记忆列表
     */
    public Mono<List<Memory>> retrieveByDimensionTag(TagManager.TagDimension dimension, String tagName) {
        return tagManager.getMemoriesByDimensionTag(dimension, tagName)
                .flatMap(memoryIds -> {
                    List<Memory> memories = new ArrayList<>();
                    for (String memoryId : memoryIds) {
                        Optional<Memory> memory = memoryRepository.findById(memoryId);
                        memory.ifPresent(memories::add);
                    }
                    return Mono.just(memories);
                });
    }

    /**
     * 语义搜索记忆（支持重排序）
     * @param agentId 智能体ID
     * @param query 查询文本
     * @param limit 返回数量限制
     * @return 相关记忆列表
     */
    public Mono<List<Memory>> semanticSearch(String agentId, String query, int limit) {
        return Mono.fromCallable(() -> {
            // 生成查询向量
            float[] queryEmbedding = embeddingService.generateEmbedding(query);

            // 获取智能体的所有记忆
            List<Memory> memories = memoryRepository.findByAgentId(agentId);

            // 相关性阈值
            double relevanceThreshold = 0.2;

            // 计算相似度并排序，过滤低相关度的记忆
            List<Memory> initialResults = memories.stream()
                    .filter(m -> m.getEmbedding() != null)
                    .map(m -> {
                        float[] memoryEmbedding = bytesToFloats(m.getEmbedding());
                        double similarity = cosineSimilarity(queryEmbedding, memoryEmbedding);
                        return new AbstractMap.SimpleEntry<>(m, similarity);
                    })
                    .filter(entry -> entry.getValue() >= relevanceThreshold)
                    .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                    .limit(limit * 3) // 多召回一些结果用于重排序
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toList());

            // 如果启用了重排序，对结果进行精排
            if (rerankingEnabled && rerankerManager != null && !initialResults.isEmpty()) {
                return rerankMemories(query, initialResults, limit);
            }

            // 不启用重排序时，返回前limit个结果
            return initialResults.stream()
                    .limit(limit)
                    .collect(Collectors.toList());
        });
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
        return Mono.fromCallable(() -> {
            List<Memory> allMemories = memoryRepository.findByAgentId(agentId);

            // 生成查询向量（只生成一次）
            final float[] queryEmbedding = query != null ?
                    embeddingService.generateEmbedding(query) : null;

            // 相关性阈值
            final double relevanceThreshold = 0.2;

            // 计算得分并排序
            List<Memory> initialResults = allMemories.stream()
                    .map(memory -> {
                        double keywordScore = calculateKeywordScore(memory, keywords);
                        double semanticScore = 0;

                        if (memory.getEmbedding() != null && queryEmbedding != null) {
                            float[] memoryEmbedding = bytesToFloats(memory.getEmbedding());
                            semanticScore = cosineSimilarity(queryEmbedding, memoryEmbedding);
                        }

                        // 综合得分：关键词权重 0.4，语义权重 0.6
                        double finalScore = keywordScore * 0.4 + semanticScore * 0.6;
                        return new AbstractMap.SimpleEntry<>(memory, finalScore);
                    })
                    .filter(entry -> entry.getValue() >= relevanceThreshold)
                    .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                    .limit(limit * 3) // 多召回一些结果用于重排序
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toList());

            // 如果启用了重排序，对结果进行精排
            if (rerankingEnabled && rerankerManager != null && !initialResults.isEmpty()) {
                return rerankMemories(query, initialResults, limit);
            }

            // 不启用重排序时，返回前limit个结果
            return initialResults.stream()
                    .limit(limit)
                    .collect(Collectors.toList());
        });
    }

    /**
     * 对记忆进行重排序
     * @param query 查询文本
     * @param memories 待排序的记忆列表
     * @param limit 返回数量限制
     * @return 重排序后的记忆列表
     */
    private List<Memory> rerankMemories(String query, List<Memory> memories, int limit) {
        try {
            // 提取记忆内容用于重排序
            List<String> documents = memories.stream()
                    .map(Memory::getContent)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            if (documents.isEmpty()) {
                log.warn("没有可用于重排序的记忆内容");
                return memories.stream().limit(limit).collect(Collectors.toList());
            }

            // 执行重排序
            List<RerankerService.RerankResult> rerankResults = rerankerManager.rerank(query, documents);

            // 构建重排序后的记忆列表
            Map<String, Memory> memoryMap = memories.stream()
                    .filter(m -> m.getContent() != null)
                    .collect(Collectors.toMap(Memory::getContent, m -> m));

            List<Memory> rerankedMemories = new ArrayList<>();
            for (RerankerService.RerankResult result : rerankResults) {
                Memory memory = memoryMap.get(result.getDocument());
                if (memory != null) {
                    rerankedMemories.add(memory);
                    if (rerankedMemories.size() >= limit) {
                        break;
                    }
                }
            }

            // 如果重排序结果不足，补充原始记忆
            if (rerankedMemories.size() < limit) {
                for (Memory memory : memories) {
                    if (!rerankedMemories.contains(memory)) {
                        rerankedMemories.add(memory);
                        if (rerankedMemories.size() >= limit) {
                            break;
                        }
                    }
                }
            }

            log.debug("记忆重排序完成，原始结果数: {}, 重排序结果数: {}",
                    memories.size(), rerankedMemories.size());
            return rerankedMemories;

        } catch (Exception e) {
            log.error("记忆重排序失败: {}", e.getMessage(), e);
            // 重排序失败时返回原始排序
            return memories.stream().limit(limit).collect(Collectors.toList());
        }
    }

    /**
     * 计算关键词匹配得分
     */
    private double calculateKeywordScore(Memory memory, List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return 0;
        }

        String content = memory.getContent() != null ? memory.getContent().toLowerCase() : "";
        String memoryKeywords = memory.getKeywords() != null ? memory.getKeywords().toLowerCase() : "";

        int matches = 0;
        for (String keyword : keywords) {
            if (content.contains(keyword.toLowerCase()) || memoryKeywords.contains(keyword.toLowerCase())) {
                matches++;
            }
        }

        return (double) matches / keywords.size();
    }

    /**
     * 计算余弦相似度
     */
    private double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0;
        }

        double dotProduct = 0;
        double normA = 0;
        double normB = 0;

        for (int i = 0; i < a.length; i++) {
            dotProduct += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }

        if (normA == 0 || normB == 0) {
            return 0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * 字节数组转float数组
     */
    private float[] bytesToFloats(byte[] bytes) {
        if (bytes == null) return null;
        float[] floats = new float[bytes.length / 4];
        java.nio.ByteBuffer.wrap(bytes).asFloatBuffer().get(floats);
        return floats;
    }
}
