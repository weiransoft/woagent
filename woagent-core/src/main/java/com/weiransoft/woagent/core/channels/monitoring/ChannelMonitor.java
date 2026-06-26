package com.weiransoft.woagent.core.channels.monitoring;

import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 通道监控器
 * 用于监控通道的运行状态和性能指标
 */
public class ChannelMonitor {

    private static final Logger logger = LoggerFactory.getLogger(ChannelMonitor.class);

    private final String channelId;
    private final String channelName;
    private final String channelType;

    // 消息统计
    private final AtomicLong totalMessagesSent = new AtomicLong(0);
    private final AtomicLong totalMessagesReceived = new AtomicLong(0);
    private final AtomicLong messageRate = new AtomicLong(0);

    // 错误统计
    private final AtomicLong totalErrors = new AtomicLong(0);
    private final AtomicLong consecutiveErrors = new AtomicLong(0);

    // 性能指标
    private final AtomicLong totalProcessingTime = new AtomicLong(0);
    private final AtomicReference<Double> avgProcessingTime = new AtomicReference<>(0.0);

    // 状态信息
    private boolean isActive = true;
    private long lastActivityTimestamp = System.currentTimeMillis();

    /**
     * 构造方法
     * @param channel 通道
     */
    public ChannelMonitor(Channel channel) {
        this.channelId = channel.getChannelId();
        this.channelName = channel.getName();
        this.channelType = channel.getType();
        logger.info("创建通道监控器: {} ({})", channelName, channelType);
    }

    /**
     * 记录消息发送
     * @param message 消息
     * @param processingTime 处理时间（毫秒）
     */
    public void recordMessageSent(ChannelMessage message, long processingTime) {
        totalMessagesSent.incrementAndGet();
        updatePerformanceMetrics(processingTime);
        updateActivityTimestamp();
        logger.debug("通道 {} 发送消息: {}, 处理时间: {}ms", channelName, message.getMessageId(), processingTime);
    }

    /**
     * 记录消息接收
     * @param message 消息
     * @param processingTime 处理时间（毫秒）
     */
    public void recordMessageReceived(ChannelMessage message, long processingTime) {
        totalMessagesReceived.incrementAndGet();
        updatePerformanceMetrics(processingTime);
        updateActivityTimestamp();
        logger.debug("通道 {} 接收消息: {}, 处理时间: {}ms", channelName, message.getMessageId(), processingTime);
    }

    /**
     * 记录错误
     * @param error 错误信息
     */
    public void recordError(String error) {
        totalErrors.incrementAndGet();
        consecutiveErrors.incrementAndGet();
        updateActivityTimestamp();
        logger.warn("通道 {} 错误: {}", channelName, error);
    }

    /**
     * 重置错误计数
     */
    public void resetErrorCount() {
        consecutiveErrors.set(0);
    }

    /**
     * 更新性能指标
     * @param processingTime 处理时间（毫秒）
     */
    private void updatePerformanceMetrics(long processingTime) {
        totalProcessingTime.addAndGet(processingTime);
        long totalMessages = totalMessagesSent.get() + totalMessagesReceived.get();
        if (totalMessages > 0) {
            double avgTime = (double) totalProcessingTime.get() / totalMessages;
            avgProcessingTime.set(avgTime);
        }
    }

    /**
     * 更新活动时间戳
     */
    private void updateActivityTimestamp() {
        lastActivityTimestamp = System.currentTimeMillis();
    }

    /**
     * 获取通道ID
     * @return 通道ID
     */
    public String getChannelId() {
        return channelId;
    }

    /**
     * 获取通道名称
     * @return 通道名称
     */
    public String getChannelName() {
        return channelName;
    }

    /**
     * 获取通道类型
     * @return 通道类型
     */
    public String getChannelType() {
        return channelType;
    }

    /**
     * 获取发送消息总数
     * @return 发送消息总数
     */
    public long getTotalMessagesSent() {
        return totalMessagesSent.get();
    }

    /**
     * 获取接收消息总数
     * @return 接收消息总数
     */
    public long getTotalMessagesReceived() {
        return totalMessagesReceived.get();
    }

    /**
     * 获取消息速率
     * @return 消息速率
     */
    public long getMessageRate() {
        return messageRate.get();
    }

    /**
     * 设置消息速率
     * @param rate 消息速率
     */
    public void setMessageRate(long rate) {
        messageRate.set(rate);
    }

    /**
     * 获取错误总数
     * @return 错误总数
     */
    public long getTotalErrors() {
        return totalErrors.get();
    }

    /**
     * 获取连续错误数
     * @return 连续错误数
     */
    public long getConsecutiveErrors() {
        return consecutiveErrors.get();
    }

    /**
     * 获取平均处理时间
     * @return 平均处理时间
     */
    public double getAvgProcessingTime() {
        return avgProcessingTime.get();
    }

    /**
     * 检查通道是否活跃
     * @return 是否活跃
     */
    public boolean isActive() {
        return isActive;
    }

    /**
     * 设置通道活跃状态
     * @param active 是否活跃
     */
    public void setActive(boolean active) {
        isActive = active;
    }

    /**
     * 获取最后活动时间戳
     * @return 最后活动时间戳
     */
    public long getLastActivityTimestamp() {
        return lastActivityTimestamp;
    }

    /**
     * 获取监控报告
     * @return 监控报告
     */
    public ChannelMonitoringReport getMonitoringReport() {
        return new ChannelMonitoringReport(
                channelId,
                channelName,
                channelType,
                totalMessagesSent.get(),
                totalMessagesReceived.get(),
                messageRate.get(),
                totalErrors.get(),
                consecutiveErrors.get(),
                avgProcessingTime.get(),
                isActive,
                lastActivityTimestamp
        );
    }

    /**
     * 通道监控报告
     */
    public static class ChannelMonitoringReport {
        private final String channelId;
        private final String channelName;
        private final String channelType;
        private final long totalMessagesSent;
        private final long totalMessagesReceived;
        private final long messageRate;
        private final long totalErrors;
        private final long consecutiveErrors;
        private final double avgProcessingTime;
        private final boolean isActive;
        private final long lastActivityTimestamp;

        /**
         * 构造方法
         */
        public ChannelMonitoringReport(String channelId, String channelName, String channelType, 
                                     long totalMessagesSent, long totalMessagesReceived, 
                                     long messageRate, long totalErrors, long consecutiveErrors, 
                                     double avgProcessingTime, boolean isActive, long lastActivityTimestamp) {
            this.channelId = channelId;
            this.channelName = channelName;
            this.channelType = channelType;
            this.totalMessagesSent = totalMessagesSent;
            this.totalMessagesReceived = totalMessagesReceived;
            this.messageRate = messageRate;
            this.totalErrors = totalErrors;
            this.consecutiveErrors = consecutiveErrors;
            this.avgProcessingTime = avgProcessingTime;
            this.isActive = isActive;
            this.lastActivityTimestamp = lastActivityTimestamp;
        }

        // Getters
        public String getChannelId() { return channelId; }
        public String getChannelName() { return channelName; }
        public String getChannelType() { return channelType; }
        public long getTotalMessagesSent() { return totalMessagesSent; }
        public long getTotalMessagesReceived() { return totalMessagesReceived; }
        public long getMessageRate() { return messageRate; }
        public long getTotalErrors() { return totalErrors; }
        public long getConsecutiveErrors() { return consecutiveErrors; }
        public double getAvgProcessingTime() { return avgProcessingTime; }
        public boolean isActive() { return isActive; }
        public long getLastActivityTimestamp() { return lastActivityTimestamp; }

        @Override
        public String toString() {
            return "ChannelMonitoringReport{" +
                    "channelId='" + channelId + '\'' +
                    ", channelName='" + channelName + '\'' +
                    ", channelType='" + channelType + '\'' +
                    ", totalMessagesSent=" + totalMessagesSent +
                    ", totalMessagesReceived=" + totalMessagesReceived +
                    ", messageRate=" + messageRate +
                    ", totalErrors=" + totalErrors +
                    ", consecutiveErrors=" + consecutiveErrors +
                    ", avgProcessingTime=" + avgProcessingTime +
                    ", isActive=" + isActive +
                    ", lastActivityTimestamp=" + lastActivityTimestamp +
                    '}';
        }
    }
}
