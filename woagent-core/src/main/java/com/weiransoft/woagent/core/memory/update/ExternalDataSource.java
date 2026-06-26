package com.weiransoft.woagent.core.memory.update;

import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 外部数据源接口
 * 用于从互联网、数据库等外部来源获取最新知识
 */
public interface ExternalDataSource {

    /**
     * 数据源类型
     */
    enum SourceType {
        /**
         * 互联网 API
         */
        WEB_API,

        /**
         * 数据库
         */
        DATABASE,

        /**
         * 文件系统
         */
        FILE_SYSTEM,

        /**
         * 消息队列
         */
        MESSAGE_QUEUE,

        /**
         * 第三方服务
         */
        THIRD_PARTY
    }

    /**
     * 更新内容
     */
    class UpdateContent {
        private final String content;
        private final String source;
        private final long timestamp;
        private final String contentType;
        private final double credibility;

        public UpdateContent(String content, String source, long timestamp, 
                           String contentType, double credibility) {
            this.content = content;
            this.source = source;
            this.timestamp = timestamp;
            this.contentType = contentType;
            this.credibility = credibility;
        }

        public String getContent() {
            return content;
        }

        public String getSource() {
            return source;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public String getContentType() {
            return contentType;
        }

        public double getCredibility() {
            return credibility;
        }
    }

    /**
     * 获取数据源类型
     * @return 数据源类型
     */
    SourceType getSourceType();

    /**
     * 获取数据源名称
     * @return 数据源名称
     */
    String getSourceName();

    /**
     * 获取最新更新内容
     * @param knowledgeId 知识 ID
     * @return 更新内容 Mono
     */
    Mono<List<UpdateContent>> getLatestUpdates(String knowledgeId);

    /**
     * 检查数据源是否可用
     * @return 是否可用
     */
    Mono<Boolean> isAvailable();

    /**
     * 获取支持的更新频率（秒）
     * @return 更新频率
     */
    long getUpdateFrequency();
}
