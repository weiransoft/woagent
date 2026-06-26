package com.weiransoft.woagent.core.channels.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * 通道安全审计管理器
 * 记录通道操作的安全相关事件，用于安全分析和审计
 */
public class ChannelSecurityAuditor {

    private static final Logger logger = LoggerFactory.getLogger(ChannelSecurityAuditor.class);

    private final Map<String, List<AuditEvent>> auditEvents;
    private final AtomicLong eventIdGenerator;

    /**
     * 构造方法
     */
    public ChannelSecurityAuditor() {
        this.auditEvents = new ConcurrentHashMap<>();
        this.eventIdGenerator = new AtomicLong(1);
        logger.info("通道安全审计管理器初始化完成");
    }

    /**
     * 记录审计事件
     * @param channelId 通道ID
     * @param eventType 事件类型
     * @param action 操作
     * @param actor 操作者
     * @param details 详细信息
     * @param success 是否成功
     */
    public void audit(String channelId, AuditEventType eventType, String action, String actor, 
                     Map<String, Object> details, boolean success) {
        AuditEvent event = new AuditEvent(
                eventIdGenerator.getAndIncrement(),
                channelId,
                eventType,
                action,
                actor,
                details,
                success,
                Instant.now()
        );

        // 记录到对应通道的事件列表
        auditEvents.computeIfAbsent(channelId, k -> new ArrayList<>()).add(event);

        // 记录日志
        logger.info("审计事件: [{}] {} - {} by {} - {}", 
                channelId, eventType, action, actor, success ? "成功" : "失败");

        // 检查是否需要触发告警
        checkForAlerts(event);
    }

    /**
     * 检查是否需要触发告警
     * @param event 审计事件
     */
    private void checkForAlerts(AuditEvent event) {
        // 示例：检查失败的认证事件
        if (event.getEventType() == AuditEventType.AUTHENTICATION && !event.isSuccess()) {
            logger.warn("可能的安全问题: 通道 {} 认证失败 - 操作者: {}", 
                    event.getChannelId(), event.getActor());
            // 这里可以添加告警逻辑，如发送通知等
        }

        // 示例：检查频繁的失败操作
        List<AuditEvent> recentEvents = getRecentEvents(event.getChannelId(), 5);
        long failedEvents = recentEvents.stream().filter(e -> !e.isSuccess()).count();
        if (failedEvents >= 3) {
            logger.warn("可能的安全问题: 通道 {} 在短时间内有 {} 次失败操作", 
                    event.getChannelId(), failedEvents);
            // 这里可以添加告警逻辑
        }
    }

    /**
     * 获取通道的审计事件
     * @param channelId 通道ID
     * @return 审计事件列表
     */
    public List<AuditEvent> getAuditEvents(String channelId) {
        return auditEvents.getOrDefault(channelId, new ArrayList<>());
    }

    /**
     * 获取通道的最近审计事件
     * @param channelId 通道ID
     * @param limit 限制数量
     * @return 最近的审计事件列表
     */
    public List<AuditEvent> getRecentEvents(String channelId, int limit) {
        List<AuditEvent> events = auditEvents.getOrDefault(channelId, new ArrayList<>());
        int size = events.size();
        int startIndex = Math.max(0, size - limit);
        return events.subList(startIndex, size);
    }

    /**
     * 根据事件类型获取审计事件
     * @param channelId 通道ID
     * @param eventType 事件类型
     * @return 审计事件列表
     */
    public List<AuditEvent> getEventsByType(String channelId, AuditEventType eventType) {
        return auditEvents.getOrDefault(channelId, new ArrayList<>()).stream()
                .filter(event -> event.getEventType() == eventType)
                .collect(Collectors.toList());
    }

    /**
     * 根据操作获取审计事件
     * @param channelId 通道ID
     * @param action 操作
     * @return 审计事件列表
     */
    public List<AuditEvent> getEventsByAction(String channelId, String action) {
        return auditEvents.getOrDefault(channelId, new ArrayList<>()).stream()
                .filter(event -> event.getAction().equals(action))
                .collect(Collectors.toList());
    }

    /**
     * 根据操作者获取审计事件
     * @param channelId 通道ID
     * @param actor 操作者
     * @return 审计事件列表
     */
    public List<AuditEvent> getEventsByActor(String channelId, String actor) {
        return auditEvents.getOrDefault(channelId, new ArrayList<>()).stream()
                .filter(event -> event.getActor().equals(actor))
                .collect(Collectors.toList());
    }

    /**
     * 清理通道的审计事件
     * @param channelId 通道ID
     * @return 清理的事件数量
     */
    public int clearAuditEvents(String channelId) {
        List<AuditEvent> events = auditEvents.remove(channelId);
        int count = events != null ? events.size() : 0;
        logger.info("清理通道 {} 的 {} 条审计事件", channelId, count);
        return count;
    }

    /**
     * 清理所有审计事件
     * @return 清理的事件数量
     */
    public int clearAllAuditEvents() {
        int totalCount = auditEvents.values().stream().mapToInt(List::size).sum();
        auditEvents.clear();
        logger.info("清理所有 {} 条审计事件", totalCount);
        return totalCount;
    }

    /**
     * 获取通道的审计统计
     * @param channelId 通道ID
     * @return 审计统计
     */
    public AuditStatistics getAuditStatistics(String channelId) {
        List<AuditEvent> events = auditEvents.getOrDefault(channelId, new ArrayList<>());
        long totalEvents = events.size();
        long successfulEvents = events.stream().filter(AuditEvent::isSuccess).count();
        long failedEvents = totalEvents - successfulEvents;

        // 按事件类型统计
        Map<AuditEventType, Long> eventsByType = events.stream()
                .collect(Collectors.groupingBy(AuditEvent::getEventType, Collectors.counting()));

        // 按操作统计
        Map<String, Long> eventsByAction = events.stream()
                .collect(Collectors.groupingBy(AuditEvent::getAction, Collectors.counting()));

        return new AuditStatistics(
                channelId,
                totalEvents,
                successfulEvents,
                failedEvents,
                eventsByType,
                eventsByAction
        );
    }

    /**
     * 审计事件类型枚举
     */
    public enum AuditEventType {
        CHANNEL_CREATION,     // 通道创建
        CHANNEL_DELETION,     // 通道删除
        MESSAGE_SEND,         // 消息发送
        MESSAGE_RECEIVE,      // 消息接收
        AUTHENTICATION,       // 认证
        AUTHORIZATION,        // 授权
        RATE_LIMIT,           // 限流
        ERROR,                // 错误
        SECURITY_VIOLATION    // 安全违规
    }

    /**
     * 审计事件
     */
    public static class AuditEvent {
        private final long eventId;
        private final String channelId;
        private final AuditEventType eventType;
        private final String action;
        private final String actor;
        private final Map<String, Object> details;
        private final boolean success;
        private final Instant timestamp;

        public AuditEvent(long eventId, String channelId, AuditEventType eventType, 
                         String action, String actor, Map<String, Object> details, 
                         boolean success, Instant timestamp) {
            this.eventId = eventId;
            this.channelId = channelId;
            this.eventType = eventType;
            this.action = action;
            this.actor = actor;
            this.details = details;
            this.success = success;
            this.timestamp = timestamp;
        }

        // Getters
        public long getEventId() { return eventId; }
        public String getChannelId() { return channelId; }
        public AuditEventType getEventType() { return eventType; }
        public String getAction() { return action; }
        public String getActor() { return actor; }
        public Map<String, Object> getDetails() { return details; }
        public boolean isSuccess() { return success; }
        public Instant getTimestamp() { return timestamp; }

        @Override
        public String toString() {
            return "AuditEvent{" +
                    "eventId=" + eventId +
                    ", channelId='" + channelId + '\'' +
                    ", eventType=" + eventType +
                    ", action='" + action + '\'' +
                    ", actor='" + actor + '\'' +
                    ", success=" + success +
                    ", timestamp=" + timestamp +
                    '}';
        }
    }

    /**
     * 审计统计
     */
    public static class AuditStatistics {
        private final String channelId;
        private final long totalEvents;
        private final long successfulEvents;
        private final long failedEvents;
        private final Map<AuditEventType, Long> eventsByType;
        private final Map<String, Long> eventsByAction;

        public AuditStatistics(String channelId, long totalEvents, long successfulEvents, 
                             long failedEvents, Map<AuditEventType, Long> eventsByType, 
                             Map<String, Long> eventsByAction) {
            this.channelId = channelId;
            this.totalEvents = totalEvents;
            this.successfulEvents = successfulEvents;
            this.failedEvents = failedEvents;
            this.eventsByType = eventsByType;
            this.eventsByAction = eventsByAction;
        }

        // Getters
        public String getChannelId() { return channelId; }
        public long getTotalEvents() { return totalEvents; }
        public long getSuccessfulEvents() { return successfulEvents; }
        public long getFailedEvents() { return failedEvents; }
        public Map<AuditEventType, Long> getEventsByType() { return eventsByType; }
        public Map<String, Long> getEventsByAction() { return eventsByAction; }

        @Override
        public String toString() {
            return "AuditStatistics{" +
                    "channelId='" + channelId + '\'' +
                    ", totalEvents=" + totalEvents +
                    ", successfulEvents=" + successfulEvents +
                    ", failedEvents=" + failedEvents +
                    '}';
        }
    }
}
