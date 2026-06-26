package com.weiransoft.woagent.business.boss;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.business.boss.event.BossCommunicationEvent;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import com.weiransoft.woagent.core.event.EventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * BOSS 反馈管理服务
 * 管理 Agent 向 BOSS 反馈进度、异常、发现的流程
 *
 * 核心功能：
 * 1. 接收 Agent 反馈消息
 * 2. 分类存储反馈（进度、异常、发现、完成）
 * 3. 智能批量反馈（低优先级消息批量发送）
 * 4. 反馈历史查询和统计
 *
 * @author Architect
 * @since 2026-04-03
 */
@Service
public class BossFeedbackService {

    private static final Logger logger = LoggerFactory.getLogger(BossFeedbackService.class);

    // 反馈历史（使用 Caffeine Cache）
    private final Cache<String, Feedback> feedbackHistory;

    // 未读反馈
    private final Set<String> unreadFeedback;

    // 批量反馈缓冲区（低优先级反馈）
    private final Map<String, List<Feedback>> batchBuffer;

    @Autowired
    private EventBus eventBus;

    // 配置
    private boolean smartBatchingEnabled = true;
    private int batchSize = 5;

    public BossFeedbackService() {
        this.feedbackHistory = Caffeine.newBuilder()
            .maximumSize(10000)
            .expireAfterWrite(Duration.ofDays(7))
            .recordStats()
            .build();
        this.unreadFeedback = ConcurrentHashMap.newKeySet();
        this.batchBuffer = new ConcurrentHashMap<>();
    }

    /**
     * 记录反馈
     *
     * @param message Agent 消息
     */
    public void recordFeedback(AgentMessage message) {
        logger.info("记录 Agent 反馈: messageId={}, type={}, priority={}",
            message.getMessageId(), message.getMessageType(), message.getPriority());

        // 创建反馈对象
        Feedback feedback = new Feedback();
        feedback.setFeedbackId(message.getMessageId());
        feedback.setAgentId(message.getSourceAgentId());
        feedback.setTaskId(message.getTaskId());
        feedback.setMessageType(message.getMessageType());
        feedback.setPriority(message.getPriority());
        feedback.setTimestamp(Instant.now());
        feedback.setAcknowledged(false);

        // 解析消息内容
        if (message.getContent() instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> content = (Map<String, Object>) message.getContent();
            feedback.setReportType((String) content.get("reportType"));
            feedback.setTitle((String) content.get("title"));
            feedback.setContent((String) content.get("content"));
            feedback.setSeverity((String) content.get("severity"));
            feedback.setData(content);
        }

        // 存储反馈
        feedbackHistory.put(feedback.getFeedbackId(), feedback);
        unreadFeedback.add(feedback.getFeedbackId());

        // 根据优先级决定是否批量
        if (shouldBatch(feedback)) {
            addToBatch(feedback);
        } else {
            // 高优先级立即发布事件
            publishFeedbackEvent(feedback);
        }
    }

    /**
     * 判断是否应该批量处理
     */
    private boolean shouldBatch(Feedback feedback) {
        if (!smartBatchingEnabled) {
            return false;
        }

        // 高优先级和紧急消息不批量
        if (feedback.getPriority() == AgentMessage.MessagePriority.HIGH ||
            feedback.getPriority() == AgentMessage.MessagePriority.URGENT ||
            feedback.getPriority() == AgentMessage.MessagePriority.CRITICAL) {
            return false;
        }

        // 异常和完成消息不批量
        if (feedback.getMessageType() == AgentMessage.MessageType.ESCALATION ||
            feedback.getMessageType() == AgentMessage.MessageType.COMPLETION) {
            return false;
        }

        return true;
    }

    /**
     * 添加到批量缓冲区
     */
    private void addToBatch(Feedback feedback) {
        String agentId = feedback.getAgentId();
        batchBuffer.computeIfAbsent(agentId, k -> new ArrayList<>()).add(feedback);

        // 检查是否达到批量大小
        List<Feedback> batch = batchBuffer.get(agentId);
        if (batch.size() >= batchSize) {
            flushBatch(agentId);
        }
    }

    /**
     * 刷新批量缓冲区
     */
    private void flushBatch(String agentId) {
        List<Feedback> batch = batchBuffer.remove(agentId);
        if (batch != null && !batch.isEmpty()) {
            logger.info("刷新批量反馈: agentId={}, count={}", agentId, batch.size());

            // 发布批量反馈事件
            Map<String, Object> eventData = Map.of(
                "type", "BATCH_FEEDBACK",
                "agentId", agentId,
                "count", batch.size(),
                "timestamp", Instant.now().toString()
            );

            try {
                BossCommunicationEvent event = new BossCommunicationEvent(
                    "BATCH_FEEDBACK",
                    "BossFeedbackService",
                    eventData
                );
                eventBus.publish(event);
            } catch (Exception e) {
                logger.warn("发布批量反馈事件失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 标记反馈为已读
     *
     * @param feedbackId 反馈ID
     */
    public void acknowledgeFeedback(String feedbackId) {
        Feedback feedback = feedbackHistory.getIfPresent(feedbackId);
        if (feedback != null) {
            feedback.setAcknowledged(true);
            feedback.setAcknowledgedTime(Instant.now());
            unreadFeedback.remove(feedbackId);
            logger.info("反馈已标记为已读: feedbackId={}", feedbackId);
        }
    }

    /**
     * 批量标记为已读
     *
     * @param feedbackIds 反馈ID列表
     */
    public void acknowledgeFeedbackBatch(List<String> feedbackIds) {
        feedbackIds.forEach(this::acknowledgeFeedback);
    }

    /**
     * 查询反馈
     *
     * @param agentId Agent ID（可选）
     * @param taskId 任务ID（可选）
     * @param reportType 报告类型（可选）
     * @return 反馈列表
     */
    public List<Feedback> queryFeedback(String agentId, String taskId, String reportType) {
        return feedbackHistory.asMap().values().stream()
            .filter(f -> agentId == null || agentId.equals(f.getAgentId()))
            .filter(f -> taskId == null || taskId.equals(f.getTaskId()))
            .filter(f -> reportType == null || reportType.equals(f.getReportType()))
            .sorted(Comparator.comparing(Feedback::getTimestamp).reversed())
            .collect(Collectors.toList());
    }

    /**
     * 获取未读反馈列表
     *
     * @return 未读反馈列表
     */
    public List<Feedback> getUnreadFeedback() {
        return unreadFeedback.stream()
            .map(feedbackHistory::getIfPresent)
            .filter(Objects::nonNull)
            .sorted(Comparator.comparing(Feedback::getTimestamp).reversed())
            .collect(Collectors.toList());
    }

    /**
     * 获取未读反馈数量
     *
     * @return 未读数量
     */
    public int getUnreadCount() {
        return unreadFeedback.size();
    }

    /**
     * 获取反馈详情
     *
     * @param feedbackId 反馈ID
     * @return 反馈
     */
    public Feedback getFeedback(String feedbackId) {
        return feedbackHistory.getIfPresent(feedbackId);
    }

    /**
     * 获取统计信息
     *
     * @return 统计信息
     */
    public FeedbackStats getStats() {
        Map<String, Feedback> allFeedback = feedbackHistory.asMap();

        long totalCount = allFeedback.size();
        long unreadCount = unreadFeedback.size();

        // 按类型统计
        Map<String, Long> byType = allFeedback.values().stream()
            .collect(Collectors.groupingBy(
                f -> f.getReportType() != null ? f.getReportType() : "UNKNOWN",
                Collectors.counting()
            ));

        // 按严重程度统计
        Map<String, Long> bySeverity = allFeedback.values().stream()
            .collect(Collectors.groupingBy(
                f -> f.getSeverity() != null ? f.getSeverity() : "UNKNOWN",
                Collectors.counting()
            ));

        // 按 Agent 统计
        Map<String, Long> byAgent = allFeedback.values().stream()
            .collect(Collectors.groupingBy(
                Feedback::getAgentId,
                Collectors.counting()
            ));

        FeedbackStats stats = new FeedbackStats();
        stats.setTotalCount(totalCount);
        stats.setUnreadCount(unreadCount);
        stats.setByType(byType);
        stats.setBySeverity(bySeverity);
        stats.setByAgent(byAgent);

        return stats;
    }

    /**
     * 清理过期反馈
     */
    public void cleanupExpiredFeedback() {
        feedbackHistory.cleanUp();
        logger.info("清理过期反馈完成");
    }

    /**
     * 发布反馈事件
     */
    private void publishFeedbackEvent(Feedback feedback) {
        try {
            Map<String, Object> eventData = Map.of(
                "type", "FEEDBACK_RECEIVED",
                "feedbackId", feedback.getFeedbackId(),
                "agentId", feedback.getAgentId(),
                "reportType", feedback.getReportType() != null ? feedback.getReportType() : "",
                "priority", feedback.getPriority().name(),
                "timestamp", feedback.getTimestamp().toString()
            );
            BossCommunicationEvent event = new BossCommunicationEvent(
                "FEEDBACK_RECEIVED",
                "BossFeedbackService",
                eventData
            );
            eventBus.publish(event);
        } catch (Exception e) {
            logger.warn("发布反馈事件失败: {}", e.getMessage());
        }
    }

    // ==================== 配置方法 ====================

    public void setSmartBatchingEnabled(boolean enabled) {
        this.smartBatchingEnabled = enabled;
    }

    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    // ==================== 数据模型 ====================

    /**
     * 反馈
     */
    public static class Feedback {
        private String feedbackId;
        private String agentId;
        private String taskId;
        private AgentMessage.MessageType messageType;
        private AgentMessage.MessagePriority priority;
        private String reportType;
        private String title;
        private String content;
        private String severity;
        private Map<String, Object> data;
        private Instant timestamp;
        private boolean acknowledged;
        private Instant acknowledgedTime;

        // Getters and Setters
        public String getFeedbackId() {
            return feedbackId;
        }

        public void setFeedbackId(String feedbackId) {
            this.feedbackId = feedbackId;
        }

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public AgentMessage.MessageType getMessageType() {
            return messageType;
        }

        public void setMessageType(AgentMessage.MessageType messageType) {
            this.messageType = messageType;
        }

        public AgentMessage.MessagePriority getPriority() {
            return priority;
        }

        public void setPriority(AgentMessage.MessagePriority priority) {
            this.priority = priority;
        }

        public String getReportType() {
            return reportType;
        }

        public void setReportType(String reportType) {
            this.reportType = reportType;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public String getSeverity() {
            return severity;
        }

        public void setSeverity(String severity) {
            this.severity = severity;
        }

        public Map<String, Object> getData() {
            return data;
        }

        public void setData(Map<String, Object> data) {
            this.data = data;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }

        public boolean isAcknowledged() {
            return acknowledged;
        }

        public void setAcknowledged(boolean acknowledged) {
            this.acknowledged = acknowledged;
        }

        public Instant getAcknowledgedTime() {
            return acknowledgedTime;
        }

        public void setAcknowledgedTime(Instant acknowledgedTime) {
            this.acknowledgedTime = acknowledgedTime;
        }
    }

    /**
     * 反馈统计
     */
    public static class FeedbackStats {
        private long totalCount;
        private long unreadCount;
        private Map<String, Long> byType;
        private Map<String, Long> bySeverity;
        private Map<String, Long> byAgent;

        // Getters and Setters
        public long getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(long totalCount) {
            this.totalCount = totalCount;
        }

        public long getUnreadCount() {
            return unreadCount;
        }

        public void setUnreadCount(long unreadCount) {
            this.unreadCount = unreadCount;
        }

        public Map<String, Long> getByType() {
            return byType;
        }

        public void setByType(Map<String, Long> byType) {
            this.byType = byType;
        }

        public Map<String, Long> getBySeverity() {
            return bySeverity;
        }

        public void setBySeverity(Map<String, Long> bySeverity) {
            this.bySeverity = bySeverity;
        }

        public Map<String, Long> getByAgent() {
            return byAgent;
        }

        public void setByAgent(Map<String, Long> byAgent) {
            this.byAgent = byAgent;
        }
    }
}
