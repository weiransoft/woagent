package com.weiransoft.woagent.core.vector;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 内存向量搜索服务实现
 * 使用余弦相似度计算向量相似性
 * 
 * @author WoAgent Team
 * @since 1.0.0
 */
@Component
public class InMemoryVectorSearchService implements VectorSearchService {

    private static final Logger log = LoggerFactory.getLogger(InMemoryVectorSearchService.class);

    /**
     * 向量存储：ID -> 向量
     */
    private final Map<String, float[]> vectors = new ConcurrentHashMap<>();

    /**
     * 元数据存储：ID -> 元数据
     */
    private final Map<String, Map<String, Object>> metadata = new ConcurrentHashMap<>();

    /**
     * 向量维度
     */
    private static final int VECTOR_DIMENSION = 384;

    /**
     * 默认相似度阈值
     */
    private static final double DEFAULT_THRESHOLD = 0.5;

    /**
     * 默认返回结果数量
     */
    private static final int DEFAULT_TOP_K = 10;

    @Override
    public float[] embed(String text) {
        log.debug("生成文本向量表示，文本长度：{}", text != null ? text.length() : 0);

        // 空文本返回零向量而非随机向量
        if (text == null || text.trim().isEmpty()) {
            log.warn("文本为空，返回零向量");
            return new float[VECTOR_DIMENSION];
        }

        // 实现基于哈希的文本向量化方法
        // 使用 TF-IDF 的简化版本 - 词频哈希向量化
        // 注：这是内存向量搜索的简化实现，生产环境应使用真实 embedding 模型（如 BERT、Sentence-BERT）
        String[] tokens = text.toLowerCase().split("[\\s\\p{Punct}]+");

        // 创建一个固定维度的向量
        float[] vector = new float[VECTOR_DIMENSION];

        // 使用哈希函数将每个词映射到向量维度
        for (String token : tokens) {
            if (token.trim().isEmpty()) {
                continue;
            }

            // 计算词的哈希值
            int hash = token.hashCode();

            // 将哈希值映射到向量维度
            int index = Math.abs(hash) % VECTOR_DIMENSION;

            // 在对应位置累加（模拟词频）
            vector[index] += 1.0f;

            // 使用二次哈希添加一些语义信息
            int hash2 = hash >>> 16;
            int index2 = Math.abs(hash2) % VECTOR_DIMENSION;
            vector[index2] += 0.5f;
        }

        // 归一化向量（L2 归一化）
        double norm = 0.0;
        for (int i = 0; i < VECTOR_DIMENSION; i++) {
            norm += vector[i] * vector[i];
        }

        if (norm > 0) {
            norm = Math.sqrt(norm);
            for (int i = 0; i < VECTOR_DIMENSION; i++) {
                vector[i] = (float) (vector[i] / norm);
            }
        }

        log.debug("生成向量完成，维度：{}, 非零元素：{}",
            VECTOR_DIMENSION, countNonZero(vector));
        
        return vector;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        log.debug("批量生成向量，文本数量：{}", texts.size());
        return texts.stream()
                .map(this::embed)
                .collect(Collectors.toList());
    }

    @Override
    public void addVector(String id, float[] vector, Map<String, Object> metadata) {
        log.debug("添加向量，ID: {}, 维度：{}", id, vector.length);
        
        if (vector == null || vector.length == 0) {
            throw new IllegalArgumentException("向量不能为空");
        }
        
        vectors.put(id, vector);
        if (metadata != null) {
            this.metadata.put(id, new HashMap<>(metadata));
        }
        
        log.debug("向量添加成功，总数：{}", vectors.size());
    }

    @Override
    public List<VectorSearchResult> search(float[] queryVector, int topK, double threshold) {
        log.debug("向量搜索，topK: {}, threshold: {}", topK, threshold);
        
        if (queryVector == null || vectors.isEmpty()) {
            return List.of();
        }
        
        List<VectorSearchResult> results = new ArrayList<>();
        
        // 计算与所有向量的相似度
        for (Map.Entry<String, float[]> entry : vectors.entrySet()) {
            String id = entry.getKey();
            float[] vector = entry.getValue();
            
            double similarity = cosineSimilarity(queryVector, vector);
            
            // 过滤低于阈值的結果
            if (similarity >= threshold) {
                Map<String, Object> meta = metadata.getOrDefault(id, new HashMap<>());
                results.add(new VectorSearchResult(id, similarity, meta));
            }
        }
        
        // 按相似度降序排序
        results.sort(Comparator.comparingDouble(VectorSearchResult::getScore).reversed());
        
        // 返回 topK 结果
        List<VectorSearchResult> topResults = results.stream()
                .limit(topK)
                .collect(Collectors.toList());
        
        log.debug("搜索完成，找到 {} 个结果", topResults.size());
        return topResults;
    }

    @Override
    public List<VectorSearchResult> search(String query, int topK, double threshold) {
        // 生成查询向量
        float[] queryVector = embed(query);
        // 执行向量搜索
        return search(queryVector, topK, threshold);
    }

    @Override
    public void deleteVector(String id) {
        log.debug("删除向量，ID: {}", id);
        vectors.remove(id);
        metadata.remove(id);
        log.debug("向量删除成功，剩余：{}", vectors.size());
    }

    @Override
    public void clear() {
        log.info("清空所有向量");
        vectors.clear();
        metadata.clear();
    }

    @Override
    public int size() {
        return vectors.size();
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    /**
     * 计算余弦相似度
     * 
     * @param vector1 向量 1
     * @param vector2 向量 2
     * @return 余弦相似度 (0-1 之间)
     */
    private double cosineSimilarity(float[] vector1, float[] vector2) {
        if (vector1.length != vector2.length) {
            throw new IllegalArgumentException("向量维度不匹配");
        }
        
        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;
        
        // 计算点积和范数
        for (int i = 0; i < vector1.length; i++) {
            dotProduct += vector1[i] * vector2[i];
            norm1 += vector1[i] * vector1[i];
            norm2 += vector2[i] * vector2[i];
        }
        
        norm1 = Math.sqrt(norm1);
        norm2 = Math.sqrt(norm2);
        
        if (norm1 == 0 || norm2 == 0) {
            return 0.0;
        }
        
        return dotProduct / (norm1 * norm2);
    }

    /**
     * 生成随机向量（仅用于内部测试，不适用于生产环境）
     *
     * @return 随机向量
     * @deprecated 此方法仅用于测试，生产环境应使用真实 embedding 模型
     */
    @Deprecated
    private float[] generateRandomVector() {
        Random random = new Random();
        float[] vector = new float[VECTOR_DIMENSION];

        // 生成归一化的随机向量
        double sum = 0;
        for (int i = 0; i < VECTOR_DIMENSION; i++) {
            vector[i] = (float) random.nextGaussian();
            sum += vector[i] * vector[i];
        }

        // 归一化
        double norm = Math.sqrt(sum);
        for (int i = 0; i < VECTOR_DIMENSION; i++) {
            vector[i] = (float) (vector[i] / norm);
        }

        return vector;
    }

    /**
     * 统计向量中非零元素的数量
     * 
     * @param vector 向量
     * @return 非零元素数量
     */
    private int countNonZero(float[] vector) {
        int count = 0;
        for (float value : vector) {
            if (value != 0.0f) {
                count++;
            }
        }
        return count;
    }

    /**
     * 获取所有向量 ID
     * 
     * @return ID 集合
     */
    public Set<String> getAllVectorIds() {
        return Collections.unmodifiableSet(vectors.keySet());
    }

    /**
     * 获取指定向量
     * 
     * @param id 向量 ID
     * @return 向量，不存在返回 null
     */
    public float[] getVector(String id) {
        return vectors.get(id);
    }

    /**
     * 获取向量维度
     * 
     * @return 向量维度
     */
    public int getVectorDimension() {
        return VECTOR_DIMENSION;
    }
}
