package com.weiransoft.woagent.core.reranker;

import java.util.List;
import java.util.Map;

/**
 * 重排序服务接口
 * 用于对检索结果进行二次排序，提高相关性
 * 支持多种重排序模型，包括 Qwen3-Reranker、BGE-Reranker 等
 */
public interface RerankerService {

    /**
     * 对文本列表进行重排序
     * @param query 查询文本
     * @param documents 待排序的文档列表
     * @return 重排序后的结果列表，按相关性从高到低排列
     */
    List<RerankResult> rerank(String query, List<String> documents);

    /**
     * 对文本列表进行重排序（带选项）
     * @param query 查询文本
     * @param documents 待排序的文档列表
     * @param options 重排序选项
     * @return 重排序后的结果列表，按相关性从高到低排列
     */
    List<RerankResult> rerank(String query, List<String> documents, RerankOptions options);

    /**
     * 获取重排序模型名称
     * @return 模型名称
     */
    String getModelName();

    /**
     * 获取重排序服务类型
     * @return 服务类型（如 qwen3, bge, openai 等）
     */
    String getServiceType();

    /**
     * 检查重排序服务是否可用
     * @return 是否可用
     */
    boolean isAvailable();

    /**
     * 初始化重排序服务
     * @param config 配置参数
     * @return 初始化是否成功
     */
    boolean initialize(Map<String, Object> config);

    /**
     * 健康检查
     * @return 服务是否健康
     */
    boolean healthCheck();

    /**
     * 关闭重排序服务
     */
    void close();

    /**
     * 重排序结果
     */
    class RerankResult {
        /**
         * 文档索引（在原始列表中的位置）
         */
        private final int index;

        /**
         * 文档内容
         */
        private final String document;

        /**
         * 相关性分数
         */
        private final double score;

        public RerankResult(int index, String document, double score) {
            this.index = index;
            this.document = document;
            this.score = score;
        }

        public int getIndex() {
            return index;
        }

        public String getDocument() {
            return document;
        }

        public double getScore() {
            return score;
        }

        @Override
        public String toString() {
            return "RerankResult{" +
                    "index=" + index +
                    ", score=" + score +
                    ", document='" + (document.length() > 50 ? document.substring(0, 50) + "..." : document) + '\'' +
                    '}';
        }
    }

    /**
     * 重排序选项
     */
    class RerankOptions {
        /**
         * 返回结果数量限制
         */
        private int topN = -1;

        /**
         * 是否返回分数
         */
        private boolean includeScore = true;

        /**
         * 批处理大小
         */
        private int batchSize = 32;

        /**
         * 最大文档长度
         */
        private int maxDocumentLength = 512;

        /**
         * 最大查询长度
         */
        private int maxQueryLength = 256;

        public RerankOptions() {
        }

        public RerankOptions(int topN) {
            this.topN = topN;
        }

        public int getTopN() {
            return topN;
        }

        public RerankOptions setTopN(int topN) {
            this.topN = topN;
            return this;
        }

        public boolean isIncludeScore() {
            return includeScore;
        }

        public RerankOptions setIncludeScore(boolean includeScore) {
            this.includeScore = includeScore;
            return this;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public RerankOptions setBatchSize(int batchSize) {
            this.batchSize = batchSize;
            return this;
        }

        public int getMaxDocumentLength() {
            return maxDocumentLength;
        }

        public RerankOptions setMaxDocumentLength(int maxDocumentLength) {
            this.maxDocumentLength = maxDocumentLength;
            return this;
        }

        public int getMaxQueryLength() {
            return maxQueryLength;
        }

        public RerankOptions setMaxQueryLength(int maxQueryLength) {
            this.maxQueryLength = maxQueryLength;
            return this;
        }
    }
}
