package com.weiransoft.woagent.core.knowledge;

import com.weiransoft.woagent.core.memory.EmbeddingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 知识库
 * 支持关键词搜索和语义搜索
 */
public class KnowledgeBase {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBase.class);

    private final String knowledgeBaseId;
    private final String name;
    private final String type;
    private final Map<String, KnowledgeItem> items;
    private final Map<String, String> tags;
    private final long createdAt;
    private long lastModified;
    
    /**
     * 嵌入服务（用于语义搜索）
     */
    private EmbeddingService embeddingService;
    
    /**
     * 语义搜索相关性阈值
     */
    private double semanticThreshold = 0.3;

    /**
     * 构造方法
     * @param knowledgeBaseId 知识库ID
     * @param name 知识库名称
     * @param type 知识库类型
     */
    public KnowledgeBase(String knowledgeBaseId, String name, String type) {
        this.knowledgeBaseId = knowledgeBaseId;
        this.name = name;
        this.type = type;
        this.items = new ConcurrentHashMap<>();
        this.tags = new ConcurrentHashMap<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
    }

    /**
     * 获取知识库ID
     * @return 知识库ID
     */
    public String getKnowledgeBaseId() {
        return knowledgeBaseId;
    }

    /**
     * 获取知识库名称
     * @return 知识库名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取知识库类型
     * @return 知识库类型
     */
    public String getType() {
        return type;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取最后修改时间
     * @return 最后修改时间
     */
    public long getLastModified() {
        return lastModified;
    }

    /**
     * 更新最后修改时间
     */
    public void updateLastModified() {
        this.lastModified = System.currentTimeMillis();
    }

    /**
     * 添加知识项
     * @param item 知识项
     */
    public void addItem(KnowledgeItem item) {
        updateLastModified();
        items.put(item.getItemId(), item);
    }

    /**
     * 移除知识项
     * @param itemId 知识项ID
     */
    public void removeItem(String itemId) {
        updateLastModified();
        items.remove(itemId);
    }

    /**
     * 获取知识项
     * @param itemId 知识项ID
     * @return 知识项
     */
    public KnowledgeItem getItem(String itemId) {
        return items.get(itemId);
    }

    /**
     * 获取所有知识项
     * @return 知识项映射
     */
    public Map<String, KnowledgeItem> getItems() {
        return items;
    }

    /**
     * 搜索知识（关键词搜索）
     * @param query 查询
     * @return 搜索结果
     */
    public List<KnowledgeItem> search(String query) {
        List<KnowledgeItem> results = new ArrayList<>();
        String lowerQuery = query.toLowerCase();
        
        for (KnowledgeItem item : items.values()) {
            if (item.getTitle().toLowerCase().contains(lowerQuery) ||
                item.getContent().toLowerCase().contains(lowerQuery)) {
                results.add(item);
            }
        }
        
        return results;
    }
    
    /**
     * 语义搜索（基于向量相似度）
     * @param query 查询文本
     * @param topN 返回结果数量
     * @return 搜索结果（按相似度排序）
     */
    public List<KnowledgeItem> semanticSearch(String query, int topN) {
        if (embeddingService == null) {
            log.warn("嵌入服务未设置，无法执行语义搜索");
            return Collections.emptyList();
        }
        
        try {
            // 生成查询的嵌入向量
            float[] queryEmbedding = embeddingService.generateEmbedding(query);
            
            // 计算所有知识项的相似度
            List<KnowledgeItemWithScore> scoredItems = new ArrayList<>();
            
            for (KnowledgeItem item : items.values()) {
                byte[] itemEmbedding = item.getEmbedding();
                if (itemEmbedding != null) {
                    float[] itemEmbeddingFloats = bytesToFloats(itemEmbedding);
                    double similarity = cosineSimilarity(queryEmbedding, itemEmbeddingFloats);
                    
                    if (similarity >= semanticThreshold) {
                        scoredItems.add(new KnowledgeItemWithScore(item, similarity));
                    }
                }
            }
            
            // 按相似度排序并返回 topN
            scoredItems.sort((a, b) -> Double.compare(b.score, a.score));
            
            List<KnowledgeItem> results = new ArrayList<>();
            for (int i = 0; i < Math.min(topN, scoredItems.size()); i++) {
                KnowledgeItemWithScore scoredItem = scoredItems.get(i);
                // 将相似度分数添加到元数据
                scoredItem.item.addMetadata("semantic_score", scoredItem.score);
                results.add(scoredItem.item);
            }
            
            log.info("语义搜索：query='{}', 匹配结果={}/{}, threshold={}", 
                query, results.size(), items.size(), semanticThreshold);
            
            return results;
            
        } catch (Exception e) {
            log.error("语义搜索失败：query={}, error={}", query, e.getMessage(), e);
            return Collections.emptyList();
        }
    }
    
    /**
     * 混合搜索（关键词 + 语义）
     * @param query 查询文本
     * @param topN 返回结果数量
     * @return 搜索结果（按综合得分排序）
     */
    public List<KnowledgeItem> hybridSearch(String query, int topN) {
        if (embeddingService == null) {
            // 如果没有嵌入服务，退化为关键词搜索
            List<KnowledgeItem> keywordResults = search(query);
            return keywordResults.subList(0, Math.min(topN, keywordResults.size()));
        }
        
        try {
            // 关键词搜索结果
            List<KnowledgeItem> keywordResults = search(query);
            Set<String> keywordItemIds = new HashSet<>();
            for (KnowledgeItem item : keywordResults) {
                keywordItemIds.add(item.getItemId());
            }
            
            // 语义搜索结果
            List<KnowledgeItem> semanticResults = semanticSearch(query, topN * 2);
            
            // 合并结果，去重
            Map<String, KnowledgeItemWithScore> mergedResults = new LinkedHashMap<>();
            
            // 添加关键词搜索结果（赋予基础分数）
            for (KnowledgeItem item : keywordResults) {
                mergedResults.put(item.getItemId(), new KnowledgeItemWithScore(item, 0.5));
            }
            
            // 添加或更新语义搜索结果
            for (KnowledgeItem item : semanticResults) {
                Object scoreObj = item.getMetadata().get("semantic_score");
                double semanticScore = scoreObj instanceof Number ? ((Number) scoreObj).doubleValue() : 0.5;
                
                if (mergedResults.containsKey(item.getItemId())) {
                    // 已有关键词搜索结果，综合得分 = 关键词分数 * 0.4 + 语义分数 * 0.6
                    KnowledgeItemWithScore existing = mergedResults.get(item.getItemId());
                    double combinedScore = existing.score * 0.4 + semanticScore * 0.6;
                    mergedResults.put(item.getItemId(), new KnowledgeItemWithScore(item, combinedScore));
                } else {
                    // 只有语义搜索结果
                    mergedResults.put(item.getItemId(), new KnowledgeItemWithScore(item, semanticScore * 0.6));
                }
            }
            
            // 按综合得分排序并返回 topN
            List<KnowledgeItemWithScore> sortedResults = new ArrayList<>(mergedResults.values());
            sortedResults.sort((a, b) -> Double.compare(b.score, a.score));
            
            List<KnowledgeItem> results = new ArrayList<>();
            for (int i = 0; i < Math.min(topN, sortedResults.size()); i++) {
                KnowledgeItemWithScore scoredItem = sortedResults.get(i);
                scoredItem.item.addMetadata("hybrid_score", scoredItem.score);
                results.add(scoredItem.item);
            }
            
            log.info("混合搜索：query='{}', 匹配结果={}/{}, 关键词结果={}", 
                query, results.size(), items.size(), keywordResults.size());
            
            return results;
            
        } catch (Exception e) {
            log.error("混合搜索失败：query={}, error={}", query, e.getMessage(), e);
            return Collections.emptyList();
        }
    }
    
    /**
     * 字节数组转浮点数组
     */
    private float[] bytesToFloats(byte[] bytes) {
        float[] floats = new float[bytes.length / 4];
        for (int i = 0; i < floats.length; i++) {
            int intBits = ((bytes[i * 4] & 0xFF) << 24) |
                         ((bytes[i * 4 + 1] & 0xFF) << 16) |
                         ((bytes[i * 4 + 2] & 0xFF) << 8) |
                         (bytes[i * 4 + 3] & 0xFF);
            floats[i] = Float.intBitsToFloat(intBits);
        }
        return floats;
    }
    
    /**
     * 计算余弦相似度
     */
    private double cosineSimilarity(float[] a, float[] b) {
        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        
        for (int i = 0; i < a.length; i++) {
            dotProduct += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        
        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }
        
        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }
    
    /**
     * 设置嵌入服务
     * @param embeddingService 嵌入服务
     */
    public void setEmbeddingService(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }
    
    /**
     * 设置语义搜索阈值
     * @param threshold 阈值
     */
    public void setSemanticThreshold(double threshold) {
        this.semanticThreshold = threshold;
    }
    
    /**
     * 带分数的知识项包装类
     */
    private static class KnowledgeItemWithScore {
        final KnowledgeItem item;
        final double score;
        
        KnowledgeItemWithScore(KnowledgeItem item, double score) {
            this.item = item;
            this.score = score;
        }
    }

    /**
     * 添加标签
     * @param tag 标签
     * @param value 值
     */
    public void addTag(String tag, String value) {
        updateLastModified();
        tags.put(tag, value);
    }

    /**
     * 移除标签
     * @param tag 标签
     */
    public void removeTag(String tag) {
        updateLastModified();
        tags.remove(tag);
    }

    /**
     * 获取标签
     * @param tag 标签
     * @return 标签值
     */
    public String getTag(String tag) {
        return tags.get(tag);
    }

    /**
     * 获取所有标签
     * @return 标签映射
     */
    public Map<String, String> getTags() {
        return tags;
    }

    /**
     * 获取知识项数量
     * @return 知识项数量
     */
    public int getItemCount() {
        return items.size();
    }
}
