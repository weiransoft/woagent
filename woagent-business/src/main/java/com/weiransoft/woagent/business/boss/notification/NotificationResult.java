package com.weiransoft.woagent.business.boss.notification;

import java.time.Instant;

/**
 * 通知结果模型
 * 记录通知发送的结果
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
public class NotificationResult {

    /**
     * 消息 ID
     */
    private String messageId;

    /**
     * 渠道名称
     */
    private String channelName;

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 错误信息（失败时）
     */
    private String errorMessage;

    /**
     * 错误代码（失败时）
     */
    private String errorCode;

    /**
     * 发送时间戳
     */
    private Instant timestamp = Instant.now();

    /**
     * 发送耗时（毫秒）
     */
    private long durationMs;

    /**
     * 重试次数
     */
    private int retryCount = 0;

    public NotificationResult() {
    }

    public NotificationResult(String messageId, String channelName, boolean success,
                             String errorMessage, String errorCode, Instant timestamp,
                             long durationMs, int retryCount) {
        this.messageId = messageId;
        this.channelName = channelName;
        this.success = success;
        this.errorMessage = errorMessage;
        this.errorCode = errorCode;
        this.timestamp = timestamp != null ? timestamp : Instant.now();
        this.durationMs = durationMs;
        this.retryCount = retryCount;
    }

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getChannelName() {
        return channelName;
    }

    public void setChannelName(String channelName) {
        this.channelName = channelName;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String messageId;
        private String channelName;
        private boolean success;
        private String errorMessage;
        private String errorCode;
        private Instant timestamp = Instant.now();
        private long durationMs;
        private int retryCount = 0;

        public Builder messageId(String messageId) {
            this.messageId = messageId;
            return this;
        }

        public Builder channelName(String channelName) {
            this.channelName = channelName;
            return this;
        }

        public Builder success(boolean success) {
            this.success = success;
            return this;
        }

        public Builder errorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
            return this;
        }

        public Builder errorCode(String errorCode) {
            this.errorCode = errorCode;
            return this;
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder durationMs(long durationMs) {
            this.durationMs = durationMs;
            return this;
        }

        public Builder retryCount(int retryCount) {
            this.retryCount = retryCount;
            return this;
        }

        public NotificationResult build() {
            return new NotificationResult(messageId, channelName, success,
                    errorMessage, errorCode, timestamp, durationMs, retryCount);
        }
    }

    /**
     * 创建成功结果
     *
     * @param messageId 消息 ID
     * @param channelName 渠道名称
     * @param durationMs 耗时
     * @return 成功结果
     */
    public static NotificationResult success(String messageId, String channelName, long durationMs) {
        return NotificationResult.builder()
                .messageId(messageId)
                .channelName(channelName)
                .success(true)
                .durationMs(durationMs)
                .timestamp(Instant.now())
                .build();
    }

    /**
     * 创建失败结果
     *
     * @param messageId 消息 ID
     * @param channelName 渠道名称
     * @param errorMessage 错误信息
     * @return 失败结果
     */
    public static NotificationResult failure(String messageId, String channelName, String errorMessage) {
        return NotificationResult.builder()
                .messageId(messageId)
                .channelName(channelName)
                .success(false)
                .errorMessage(errorMessage)
                .timestamp(Instant.now())
                .build();
    }

    /**
     * 创建失败结果（带错误代码）
     *
     * @param messageId 消息 ID
     * @param channelName 渠道名称
     * @param errorCode 错误代码
     * @param errorMessage 错误信息
     * @return 失败结果
     */
    public static NotificationResult failure(String messageId, String channelName,
                                             String errorCode, String errorMessage) {
        return NotificationResult.builder()
                .messageId(messageId)
                .channelName(channelName)
                .success(false)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .timestamp(Instant.now())
                .build();
    }
}
