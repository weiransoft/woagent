package com.weiransoft.woagent.core.index;

import com.weiransoft.woagent.core.soul.MemoryImprint;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 倒排索引实现
 * 用于快速查找包含指定关键词的记忆印记
 * 
 * 功能特性：
 * - 基于关键词的倒排索引
 * - 支持快速查询包含特定关键词的记忆印记
 * - 线程安全的索引操作
 * - 支持权重和评分排序
 * 
 * 性能优势：
 * - 插入时间复杂度：O(m*n)，m 为关键词数量，n 为平均关键词长度
 * - 查询时间复杂度：O(k)，k 为查询关键词数量
 * - 空间复杂度：O(n*m)，n 为记忆印记数量，m 为平均关键词数量
 * 
 * 使用场景：
 * - 记忆印记激活算法优化
 * - 快速查找相关记忆印记
 * - 基于关键词的智能推荐
 * 
 * 示例：
 * <pre>
 * InvertedIndex index = new InvertedIndex();
 * 
 * // 添加记忆印记
 * MemoryImprint imprint1 = new MemoryImprint("imprint-1", "重要会议", "今天开会讨论了项目进度");
 * index.add(imprint1, Arrays.asList("会议", "项目", "进度"));
 * 
 * MemoryImprint imprint2 = new MemoryImprint("imprint-2", "技术讨论", "讨论了技术架构和性能优化");
 * index.add(imprint2, Arrays.asList("技术", "架构", "性能"));
 * 
 * // 查询相关记忆印记
 * List<SearchResult> results = index.search(Arrays.asList("会议", "技术"));
 * // results: [imprint1, imprint2] 按相关度排序
 * </pre>
 */
public class InvertedIndex {

    /**
     * 倒排索引映射
     * 键为关键词，值为包含该关键词的记忆印记 ID 集合
     */
    private final Map<String, Set<String>> index;

    /**
     * 记忆印记映射
     * 键为记忆印记 ID，值为记忆印记对象
     */
    private final Map<String, MemoryImprint> imprints;

    /**
     * 关键词权重映射
     * 键为关键词，值为该关键词的权重
     */
    private final Map<String, Double> keywordWeights;

    /**
     * 构造方法
     */
    public InvertedIndex() {
        this.index = new ConcurrentHashMap<>();
        this.imprints = new ConcurrentHashMap<>();
        this.keywordWeights = new ConcurrentHashMap<>();
    }

    /**
     * 添加记忆印记到索引
     * 
     * @param imprint 记忆印记
     * @param keywords 关键词列表
     */
    public void add(MemoryImprint imprint, List<String> keywords) {
        if (imprint == null || keywords == null || keywords.isEmpty()) {
            return;
        }

        String imprintId = imprint.getId();
        imprints.put(imprintId, imprint);

        for (String keyword : keywords) {
            if (keyword == null || keyword.isEmpty()) {
                continue;
            }

            index.computeIfAbsent(keyword, k -> ConcurrentHashMap.newKeySet()).add(imprintId);
            
            // 更新关键词权重
            keywordWeights.merge(keyword, 1.0, Double::sum);
        }
    }

    /**
     * 添加记忆印记到索引（带权重）
     * 
     * @param imprint 记忆印记
     * @param keywords 关键词列表
     * @param weights 关键词权重列表
     */
    public void add(MemoryImprint imprint, List<String> keywords, List<Double> weights) {
        if (imprint == null || keywords == null || weights == null || keywords.size() != weights.size()) {
            return;
        }

        String imprintId = imprint.getId();
        imprints.put(imprintId, imprint);

        for (int i = 0; i < keywords.size(); i++) {
            String keyword = keywords.get(i);
            Double weight = weights.get(i);

            if (keyword == null || keyword.isEmpty() || weight == null) {
                continue;
            }

            index.computeIfAbsent(keyword, k -> ConcurrentHashMap.newKeySet()).add(imprintId);
            keywordWeights.merge(keyword, weight, Double::sum);
        }
    }

    /**
     * 从索引中移除记忆印记
     * 
     * @param imprintId 记忆印记 ID
     * @return 如果移除成功返回 true
     */
    public boolean remove(String imprintId) {
        if (imprintId == null || imprintId.isEmpty()) {
            return false;
        }

        // 从所有关键词的索引中移除该记忆印记
        for (Set<String> imprintIds : index.values()) {
            imprintIds.remove(imprintId);
        }

        // 从记忆印记映射中移除
        imprints.remove(imprintId);
        return true;
    }

    /**
     * 搜索包含指定关键词的记忆印记
     * 
     * @param keywords 关键词列表
     * @return 搜索结果列表，按相关度排序
     */
    public List<SearchResult> search(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, Double> scores = new HashMap<>();

        // 计算每个记忆印记的得分
        for (String keyword : keywords) {
            if (keyword == null || keyword.isEmpty()) {
                continue;
            }

            Set<String> imprintIds = index.get(keyword);
            if (imprintIds == null) {
                continue;
            }

            double keywordWeight = keywordWeights.getOrDefault(keyword, 1.0);

            for (String imprintId : imprintIds) {
                scores.merge(imprintId, keywordWeight, Double::sum);
            }
        }

        // 转换为搜索结果并排序
        List<SearchResult> results = new ArrayList<>();
        for (Map.Entry<String, Double> entry : scores.entrySet()) {
            String imprintId = entry.getKey();
            double score = entry.getValue();
            MemoryImprint imprint = imprints.get(imprintId);

            if (imprint != null) {
                results.add(new SearchResult(imprint, score));
            }
        }

        // 按得分降序排序
        results.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));

        return results;
    }

    /**
     * 搜索包含指定关键词的记忆印记（OR 逻辑）
     * 
     * @param keywords 关键词列表
     * @return 搜索结果列表，按相关度排序
     */
    public List<SearchResult> searchAny(List<String> keywords) {
        return search(keywords);
    }

    /**
     * 搜索包含所有指定关键词的记忆印记（AND 逻辑）
     * 
     * @param keywords 关键词列表
     * @return 搜索结果列表，按相关度排序
     */
    public List<SearchResult> searchAll(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> candidateImprintIds = null;

        // 找出包含所有关键词的记忆印记
        for (String keyword : keywords) {
            if (keyword == null || keyword.isEmpty()) {
                continue;
            }

            Set<String> imprintIds = index.get(keyword);
            if (imprintIds == null || imprintIds.isEmpty()) {
                return Collections.emptyList();
            }

            if (candidateImprintIds == null) {
                candidateImprintIds = new HashSet<>(imprintIds);
            } else {
                candidateImprintIds.retainAll(imprintIds);
            }

            if (candidateImprintIds.isEmpty()) {
                return Collections.emptyList();
            }
        }

        if (candidateImprintIds == null || candidateImprintIds.isEmpty()) {
            return Collections.emptyList();
        }

        // 计算得分并转换为搜索结果
        List<SearchResult> results = new ArrayList<>();
        for (String imprintId : candidateImprintIds) {
            MemoryImprint imprint = imprints.get(imprintId);
            if (imprint != null) {
                double score = calculateScore(imprintId, keywords);
                results.add(new SearchResult(imprint, score));
            }
        }

        // 按得分降序排序
        results.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));

        return results;
    }

    /**
     * 计算记忆印记的得分
     * 
     * @param imprintId 记忆印记 ID
     * @param keywords 关键词列表
     * @return 得分
     */
    private double calculateScore(String imprintId, List<String> keywords) {
        double score = 0.0;

        for (String keyword : keywords) {
            if (keyword == null || keyword.isEmpty()) {
                continue;
            }

            Set<String> imprintIds = index.get(keyword);
            if (imprintIds != null && imprintIds.contains(imprintId)) {
                score += keywordWeights.getOrDefault(keyword, 1.0);
            }
        }

        return score;
    }

    /**
     * 获取所有记忆印记
     * 
     * @return 记忆印记列表
     */
    public List<MemoryImprint> getAllImprints() {
        return new ArrayList<>(imprints.values());
    }

    /**
     * 获取索引大小
     * 
     * @return 关键词数量
     */
    public int size() {
        return index.size();
    }

    /**
     * 清空索引
     */
    public void clear() {
        index.clear();
        imprints.clear();
        keywordWeights.clear();
    }

    /**
     * 搜索结果
     * 存储搜索到的记忆印记及其得分
     */
    public static class SearchResult {

        /**
         * 记忆印记
         */
        private final MemoryImprint imprint;

        /**
         * 得分
         */
        private final double score;

        /**
         * 构造方法
         * 
         * @param imprint 记忆印记
         * @param score 得分
         */
        public SearchResult(MemoryImprint imprint, double score) {
            this.imprint = imprint;
            this.score = score;
        }

        /**
         * 获取记忆印记
         * 
         * @return 记忆印记
         */
        public MemoryImprint getImprint() {
            return imprint;
        }

        /**
         * 获取得分
         * 
         * @return 得分
         */
        public double getScore() {
            return score;
        }

        @Override
        public String toString() {
            return String.format("SearchResult{imprintId='%s', score=%.2f}", 
                    imprint != null ? imprint.getId() : "null", score);
        }
    }
}
