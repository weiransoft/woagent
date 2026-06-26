package com.weiransoft.woagent.core.vector;

import java.util.List;
import java.util.Map;

/**
 * 向量搜索结果
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
public class VectorSearchResult {
    
    /**
     * 向量 ID
     */
    private final String id;
    
    /**
     * 相似度分数 (0-1 之间，越大越相似)
     */
    private final double score;
    
    /**
     * 元数据
     */
    private final Map<String, Object> metadata;
    
    /**
     * 构造函数
     * 
     * @param id 向量 ID
     * @param score 相似度分数
     * @param metadata 元数据
     */
    public VectorSearchResult(String id, double score, Map<String, Object> metadata) {
        this.id = id;
        this.score = score;
        this.metadata = metadata;
    }
    
    /**
     * 获取向量 ID
     * 
     * @return 向量 ID
     */
    public String getId() {
        return id;
    }
    
    /**
     * 获取相似度分数
     * 
     * @return 相似度分数
     */
    public double getScore() {
        return score;
    }
    
    /**
     * 获取元数据
     * 
     * @return 元数据
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    @Override
    public String toString() {
        return String.format("VectorSearchResult{id='%s', score=%.4f}", id, score);
    }
}
