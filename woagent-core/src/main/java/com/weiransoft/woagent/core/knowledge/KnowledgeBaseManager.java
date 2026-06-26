package com.weiransoft.woagent.core.knowledge;

import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.reranker.RerankerManager;
import com.weiransoft.woagent.core.reranker.RerankerService;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 知识库管理器
 * 支持基于向量相似度和重排序的智能搜索
 */
@Component
public class KnowledgeBaseManager {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseManager.class);

    private final Map<String, KnowledgeBase> knowledgeBases;

    /**
     * 嵌入服务
     */
    private final EmbeddingService embeddingService;

    /**
     * 重排序服务管理器
     */
    private final RerankerManager rerankerManager;

    /**
     * 是否启用重排序
     */
    private boolean rerankingEnabled = true;

    /**
     * 重排序返回 top 结果数量
     */
    private int defaultTopN = 10;

    /**
     * 是否启用语义搜索
     */
    private boolean semanticSearchEnabled = true;

    /**
     * 语义搜索阈值
     */
    private double semanticThreshold = 0.3;

    /**
     * 构造方法，通过构造器注入依赖
     * @param embeddingService 嵌入服务
     * @param rerankerManager 重排序服务管理器
     */
    public KnowledgeBaseManager(
            EmbeddingService embeddingService,
            RerankerManager rerankerManager,
            @Value("${woagent.knowledge.semantic-search-enabled:true}") boolean semanticSearchEnabled,
            @Value("${woagent.knowledge.semantic-threshold:0.3}") double semanticThreshold) {
        this.knowledgeBases = new ConcurrentHashMap<>();
        this.embeddingService = embeddingService;
        this.rerankerManager = rerankerManager;
        this.semanticSearchEnabled = semanticSearchEnabled;
        this.semanticThreshold = semanticThreshold;
    }

    /**
     * 设置是否启用重排序
     * @param enabled 是否启用
     */
    public void setRerankingEnabled(boolean enabled) {
        this.rerankingEnabled = enabled;
        log.info("知识库重排序功能: {}", enabled ? "启用" : "禁用");
    }

    /**
     * 设置默认返回结果数量
     * @param topN 数量
     */
    public void setDefaultTopN(int topN) {
        this.defaultTopN = Math.max(1, topN);
    }

    /**
     * 创建知识库
     *
     * @param knowledgeBaseId 知识库 ID
     * @param name 知识库名称
     * @param type 知识库类型
     * @return 知识库
     */
    @Observe(
            eventType = ObserverEvent.EventType.KNOWLEDGE_CREATE,
            message = "创建知识库: #name",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "knowledge-base-manager"
    )
    public Mono<KnowledgeBase> createKnowledgeBase(String knowledgeBaseId, String name, String type) {
        KnowledgeBase knowledgeBase = new KnowledgeBase(knowledgeBaseId, name, type);
        // 为知识库设置嵌入服务
        knowledgeBase.setEmbeddingService(embeddingService);
        knowledgeBase.setSemanticThreshold(semanticThreshold);
        knowledgeBases.put(knowledgeBaseId, knowledgeBase);
        log.info("创建知识库：id={}, name={}, type={}", knowledgeBaseId, name, type);
        return Mono.just(knowledgeBase);
    }

    /**
     * 获取知识库
     * @param knowledgeBaseId 知识库ID
     * @return 知识库
     */
    public Mono<KnowledgeBase> getKnowledgeBase(String knowledgeBaseId) {
        return Mono.justOrEmpty(knowledgeBases.get(knowledgeBaseId));
    }

    /**
     * 删除知识库
     * @param knowledgeBaseId 知识库ID
     * @return 是否成功
     */
    public Mono<Boolean> removeKnowledgeBase(String knowledgeBaseId) {
        knowledgeBases.remove(knowledgeBaseId);
        return Mono.just(true);
    }

    /**
     * 获取所有知识库
     * @return 知识库映射
     */
    public Mono<Map<String, KnowledgeBase>> getAllKnowledgeBases() {
        return Mono.just(knowledgeBases);
    }

    /**
     * 检查知识库是否存在
     * @param knowledgeBaseId 知识库ID
     * @return 是否存在
     */
    public Mono<Boolean> exists(String knowledgeBaseId) {
        return Mono.just(knowledgeBases.containsKey(knowledgeBaseId));
    }

    /**
     * 更新知识库
     * @param knowledgeBase 知识库
     * @return 是否成功
     */
    public Mono<Boolean> updateKnowledgeBase(KnowledgeBase knowledgeBase) {
        knowledgeBases.put(knowledgeBase.getKnowledgeBaseId(), knowledgeBase);
        return Mono.just(true);
    }

    /**
     * 获取指定类型的知识库
     * @param type 知识库类型
     * @return 知识库映射
     */
    public Mono<Map<String, KnowledgeBase>> getKnowledgeBasesByType(String type) {
        Map<String, KnowledgeBase> result = new ConcurrentHashMap<>();
        knowledgeBases.forEach((kbId, kb) -> {
            if (kb.getType().equals(type)) {
                result.put(kbId, kb);
            }
        });
        return Mono.just(result);
    }

    /**
     * 搜索知识（基础搜索）
     * @param query 查询
     * @param knowledgeBaseIds 知识库 ID 列表
     * @return 搜索结果
     */
    public Mono<List<KnowledgeItem>> searchKnowledge(String query, List<String> knowledgeBaseIds) {
        return searchKnowledge(query, knowledgeBaseIds, defaultTopN);
    }

    /**
     * 搜索知识（支持语义搜索和重排序）
     *
     * @param query 查询
     * @param knowledgeBaseIds 知识库 ID 列表
     * @param topN 返回结果数量
     * @return 搜索结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.KNOWLEDGE_SEARCH,
            message = "搜索知识库: query=#query",
            recordParameters = true,
            recordDuration = true,
            source = "knowledge-base-manager"
    )
    public Mono<List<KnowledgeItem>> searchKnowledge(String query, List<String> knowledgeBaseIds, int topN) {
        // 如果启用语义搜索，使用混合搜索
        if (semanticSearchEnabled) {
            return performHybridSearch(query, knowledgeBaseIds, topN);
        }
        
        // 否则使用传统的关键词搜索 + 重排序
        return performKeywordSearchWithReranking(query, knowledgeBaseIds, topN);
    }
    
    /**
     * 执行关键词搜索 + 重排序
     */
    private Mono<List<KnowledgeItem>> performKeywordSearchWithReranking(String query, List<String> knowledgeBaseIds, int topN) {
        // 第一阶段：基于关键词的初步召回
        List<KnowledgeItem> initialResults = new ArrayList<>();
        
        for (String kbId : knowledgeBaseIds) {
            KnowledgeBase kb = knowledgeBases.get(kbId);
            if (kb != null) {
                initialResults.addAll(kb.search(query));
            }
        }

        if (initialResults.isEmpty()) {
            return Mono.just(Collections.emptyList());
        }

        // 第二阶段：重排序（如果启用）
        if (rerankingEnabled && rerankerManager.isServiceAvailable("qwen3")) {
            return performRerankedSearch(query, initialResults, topN);
        } else {
            // 不启用重排序时，直接返回初步结果
            List<KnowledgeItem> limitedResults = initialResults.stream()
                    .limit(topN)
                    .collect(Collectors.toList());
            return Mono.just(limitedResults);
        }
    }
    
    /**
     * 执行混合搜索（关键词 + 语义）
     */
    private Mono<List<KnowledgeItem>> performHybridSearch(String query, List<String> knowledgeBaseIds, int topN) {
        List<KnowledgeItem> allResults = new ArrayList<>();
        
        for (String kbId : knowledgeBaseIds) {
            KnowledgeBase kb = knowledgeBases.get(kbId);
            if (kb != null) {
                // 使用混合搜索
                List<KnowledgeItem> kbResults = kb.hybridSearch(query, topN);
                allResults.addAll(kbResults);
            }
        }
        
        if (allResults.isEmpty()) {
            return Mono.just(Collections.emptyList());
        }
        
        // 去重（按 itemId）
        Map<String, KnowledgeItem> uniqueResults = new LinkedHashMap<>();
        for (KnowledgeItem item : allResults) {
            uniqueResults.put(item.getItemId(), item);
        }
        
        // 按分数排序
        List<KnowledgeItem> sortedResults = uniqueResults.values().stream()
            .sorted((a, b) -> {
                double scoreA = getScoreFromMetadata(a);
                double scoreB = getScoreFromMetadata(b);
                return Double.compare(scoreB, scoreA);
            })
            .limit(topN)
            .collect(Collectors.toList());
        
        log.info("混合搜索：query='{}', 知识库数={}, 结果={}", query, knowledgeBaseIds.size(), sortedResults.size());
        return Mono.just(sortedResults);
    }
    
    /**
     * 从元数据获取分数
     */
    private double getScoreFromMetadata(KnowledgeItem item) {
        Object scoreObj = item.getMetadata().get("hybrid_score");
        if (scoreObj == null) {
            scoreObj = item.getMetadata().get("semantic_score");
        }
        if (scoreObj == null) {
            scoreObj = item.getMetadata().get("relevance_score");
        }
        return scoreObj instanceof Number ? ((Number) scoreObj).doubleValue() : 0.5;
    }

    /**
     * 执行重排序搜索
     * @param query 查询
     * @param initialResults 初步结果
     * @param topN 返回数量
     * @return 重排序后的结果
     */
    private Mono<List<KnowledgeItem>> performRerankedSearch(String query, 
                                                             List<KnowledgeItem> initialResults, 
                                                             int topN) {
        try {
            // 将知识项转换为文档列表
            List<String> documents = initialResults.stream()
                    .map(item -> item.getTitle() + "\n" + item.getContent())
                    .collect(Collectors.toList());

            // 调用重排序服务
            RerankerService.RerankOptions options = new RerankerService.RerankOptions(topN);
            List<RerankerService.RerankResult> rerankedResults = rerankerManager.rerank(query, documents, options);

            // 将重排序结果转换回知识项列表
            List<KnowledgeItem> finalResults = new ArrayList<>();
            for (RerankerService.RerankResult result : rerankedResults) {
                int originalIndex = result.getIndex();
                if (originalIndex >= 0 && originalIndex < initialResults.size()) {
                    KnowledgeItem item = initialResults.get(originalIndex);
                    // 添加相关性分数到元数据
                    item.addMetadata("relevance_score", result.getScore());
                    finalResults.add(item);
                }
            }

            log.info("知识库搜索: query='{}', 初步结果={}, 重排序后={}", 
                    query, initialResults.size(), finalResults.size());

            return Mono.just(finalResults);

        } catch (Exception e) {
            log.error("重排序失败，使用原始结果: {}", e.getMessage());
            List<KnowledgeItem> limitedResults = initialResults.stream()
                    .limit(topN)
                    .collect(Collectors.toList());
            return Mono.just(limitedResults);
        }
    }

    /**
     * 跨知识库搜索（支持重排序）
     * @param query 查询
     * @param topN 返回结果数量
     * @return 搜索结果
     */
    public Mono<List<KnowledgeItem>> searchAllKnowledgeBases(String query, int topN) {
        List<String> allKbIds = new ArrayList<>(knowledgeBases.keySet());
        return searchKnowledge(query, allKbIds, topN);
    }

    /**
     * 获取知识库统计信息
     * @return 统计信息
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        
        int totalKnowledgeBases = knowledgeBases.size();
        int totalItems = knowledgeBases.values().stream()
                .mapToInt(KnowledgeBase::getItemCount)
                .sum();
        
        stats.put("totalKnowledgeBases", totalKnowledgeBases);
        stats.put("totalItems", totalItems);
        stats.put("rerankingEnabled", rerankingEnabled);
        stats.put("defaultTopN", defaultTopN);
        
        // 按类型统计
        Map<String, Long> typeStats = knowledgeBases.values().stream()
                .collect(Collectors.groupingBy(
                        KnowledgeBase::getType,
                        Collectors.counting()
                ));
        stats.put("typeDistribution", typeStats);
        
        return stats;
    }
}
