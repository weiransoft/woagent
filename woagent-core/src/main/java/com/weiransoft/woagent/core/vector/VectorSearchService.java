package com.weiransoft.woagent.core.vector;

import java.util.List;
import java.util.Map;

/**
 * 向量搜索服务接口
 * 提供向量生成、存储和相似度搜索功能
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
public interface VectorSearchService {
    
    /**
     * 生成文本的向量表示
     * 
     * @param text 输入文本
     * @return 向量表示（浮点数组）
     */
    float[] embed(String text);
    
    /**
     * 批量生成向量
     * 
     * @param texts 输入文本列表
     * @return 向量列表
     */
    List<float[]> embed(List<String> texts);
    
    /**
     * 添加向量到索引
     * 
     * @param id 向量 ID
     * @param vector 向量表示
     * @param metadata 元数据（可选，用于存储额外信息）
     */
    void addVector(String id, float[] vector, Map<String, Object> metadata);
    
    /**
     * 相似度搜索
     * 
     * @param queryVector 查询向量
     * @param topK 返回结果数量
     * @param threshold 相似度阈值（0-1 之间）
     * @return 搜索结果列表（按相似度降序排列）
     */
    List<VectorSearchResult> search(float[] queryVector, int topK, double threshold);
    
    /**
     * 基于文本的相似度搜索
     * 
     * @param query 查询文本
     * @param topK 返回结果数量
     * @param threshold 相似度阈值
     * @return 搜索结果列表
     */
    List<VectorSearchResult> search(String query, int topK, double threshold);
    
    /**
     * 删除向量
     * 
     * @param id 向量 ID
     */
    void deleteVector(String id);
    
    /**
     * 清空所有向量
     */
    void clear();
    
    /**
     * 获取向量总数
     * 
     * @return 向量数量
     */
    int size();
    
    /**
     * 检查服务是否可用
     * 
     * @return true 如果可用
     */
    boolean isAvailable();
}
