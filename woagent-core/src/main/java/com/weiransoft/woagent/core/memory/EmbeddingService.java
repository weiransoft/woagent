package com.weiransoft.woagent.core.memory;

/**
 * 嵌入服务接口
 * 用于生成文本的向量嵌入表示
 */
public interface EmbeddingService {

    /**
     * 生成文本的嵌入向量
     * @param text 输入文本
     * @return 嵌入向量
     */
    float[] generateEmbedding(String text);

    /**
     * 批量生成嵌入向量
     * @param texts 输入文本列表
     * @return 嵌入向量列表
     */
    java.util.List<float[]> generateEmbeddings(java.util.List<String> texts);

    /**
     * 获取嵌入维度
     * @return 嵌入向量的维度
     */
    int getDimension();

    /**
     * 计算两个向量的相似度
     * @param a 向量A
     * @param b 向量B
     * @return 相似度（0-1）
     */
    double similarity(float[] a, float[] b);
}
