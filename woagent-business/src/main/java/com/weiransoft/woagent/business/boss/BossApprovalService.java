package com.weiransoft.woagent.business.boss;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.business.boss.event.BossCommunicationEvent;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import com.weiransoft.woagent.business.swarm.comm.AgentMessageRouter;
import com.weiransoft.woagent.core.event.EventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * BOSS 批准管理服务
 * 管理 Agent 向 BOSS 请求批准的流程
 *
 * 核心功能：
 * 1. 接收 Agent 批准请求
 * 2. 异步等待 BOSS 批准
 * 3. 通知 Agent 批准结果
 * 4. 管理批准请求生命周期
 *
 * @author Architect
 * @since 2026-04-03
 */
@Service
public class BossApprovalService {

    private static final Logger logger = LoggerFactory.getLogger(BossApprovalService.class);

    // 待批准请求（使用 Caffeine Cache）
    private final Cache<String, ApprovalRequest> pendingApprovals;

    // 批准结果（使用 Sinks 实现响应式等待）
    private final Map<String, Sinks.One<ApprovalResult>> approvalSinks;

    @Autowired
    private EventBus eventBus;

    public BossApprovalService() {
        this.pendingApprovals = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofHours(1))
            .recordStats()
            .build();
        this.approvalSinks = new ConcurrentHashMap<>();
    }

    /**
     * 等待 BOSS 批准
     *
     * @param requestId 请求ID
     * @param timeout 超时时间
     * @return 批准结果
     */
    public Mono<ApprovalResult> waitForApproval(String requestId, Duration timeout) {
        logger.info("Agent 请求批准: requestId={}, timeout={}", requestId, timeout);

        // 创建 Sink 用于异步等待
        Sinks.One<ApprovalResult> sink = Sinks.one();
        approvalSinks.put(requestId, sink);

        // 记录待批准请求
        ApprovalRequest request = new ApprovalRequest();
        request.setRequestId(requestId);
        request.setRequestTime(Instant.now());
        request.setStatus(ApprovalStatus.PENDING);
        pendingApprovals.put(requestId, request);

        // 发布事件（通知前端/监控系统）
        publishApprovalRequestEvent(requestId);

        return sink.asMono()
            .timeout(timeout)
            .doOnError(error -> {
                logger.warn("批准请求超时: requestId={}", requestId);
                approvalSinks.remove(requestId);
                ApprovalRequest req = pendingApprovals.getIfPresent(requestId);
                if (req != null) {
                    req.setStatus(ApprovalStatus.TIMEOUT);
                }
            });
    }

    /**
     * BOSS 提供批准结果
     *
     * @param requestId 请求ID
     * @param approved 是否批准
     * @param reason 原因
     * @param feedback 反馈
     */
    public void provideApproval(String requestId, boolean approved, String reason, String feedback) {
        ApprovalRequest request = pendingApprovals.getIfPresent(requestId);
        if (request == null) {
            logger.warn("批准请求不存在或已过期: requestId={}", requestId);
            return;
        }

        logger.info("BOSS 提供批准结果: requestId={}, approved={}", requestId, approved);

        // 更新请求状态
        request.setStatus(approved ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED);
        request.setResponseTime(Instant.now());
        request.setReason(reason);
        request.setFeedback(feedback);

        // 创建批准结果
        ApprovalResult result = new ApprovalResult();
        result.setRequestId(requestId);
        result.setApproved(approved);
        result.setReason(reason);
        result.setFeedback(feedback);
        result.setTimestamp(Instant.now());

        // 通知等待的 Agent
        Sinks.One<ApprovalResult> sink = approvalSinks.remove(requestId);
        if (sink != null) {
            sink.tryEmitValue(result);
        }

        // 发布事件
        publishApprovalResponseEvent(requestId, approved);
    }

    /**
     * 获取待批准列表
     *
     * @return 待批准请求列表
     */
    public List<ApprovalRequest> getPendingApprovals() {
        return pendingApprovals.asMap().values().stream()
            .filter(req -> req.getStatus() == ApprovalStatus.PENDING)
            .sorted(Comparator.comparing(ApprovalRequest::getRequestTime))
            .collect(Collectors.toList());
    }

    /**
     * 获取所有批准请求（包括已处理）
     *
     * @return 所有批准请求列表
     */
    public List<ApprovalRequest> getAllApprovals() {
        return pendingApprovals.asMap().values().stream()
            .sorted(Comparator.comparing(ApprovalRequest::getRequestTime).reversed())
            .collect(Collectors.toList());
    }

    /**
     * 获取批准请求详情
     *
     * @param requestId 请求ID
     * @return 批准请求
     */
    public ApprovalRequest getApprovalRequest(String requestId) {
        return pendingApprovals.getIfPresent(requestId);
    }

    /**
     * 取消批准请求
     *
     * @param requestId 请求ID
     */
    public void cancelApproval(String requestId) {
        ApprovalRequest request = pendingApprovals.getIfPresent(requestId);
        if (request != null) {
            request.setStatus(ApprovalStatus.CANCELLED);

            Sinks.One<ApprovalResult> sink = approvalSinks.remove(requestId);
            if (sink != null) {
                ApprovalResult result = new ApprovalResult();
                result.setRequestId(requestId);
                result.setApproved(false);
                result.setReason("请求已取消");
                result.setTimestamp(Instant.now());
                sink.tryEmitValue(result);
            }
        }
    }

    /**
     * 获取统计信息
     *
     * @return 统计信息
     */
    public ApprovalStats getStats() {
        Map<String, ApprovalRequest> allRequests = pendingApprovals.asMap();

        long pending = allRequests.values().stream()
            .filter(req -> req.getStatus() == ApprovalStatus.PENDING)
            .count();

        long approved = allRequests.values().stream()
            .filter(req -> req.getStatus() == ApprovalStatus.APPROVED)
            .count();

        long rejected = allRequests.values().stream()
            .filter(req -> req.getStatus() == ApprovalStatus.REJECTED)
            .count();

        long timeout = allRequests.values().stream()
            .filter(req -> req.getStatus() == ApprovalStatus.TIMEOUT)
            .count();

        // 计算平均响应时间
        double avgResponseTime = allRequests.values().stream()
            .filter(req -> req.getResponseTime() != null)
            .mapToLong(req -> Duration.between(req.getRequestTime(), req.getResponseTime()).toSeconds())
            .average()
            .orElse(0.0);

        ApprovalStats stats = new ApprovalStats();
        stats.setPendingCount(pending);
        stats.setApprovedCount(approved);
        stats.setRejectedCount(rejected);
        stats.setTimeoutCount(timeout);
        stats.setTotalCount(allRequests.size());
        stats.setAvgResponseTimeSeconds(avgResponseTime);

        return stats;
    }

    /**
     * 发布批准请求事件
     */
    private void publishApprovalRequestEvent(String requestId) {
        try {
            Map<String, Object> eventData = Map.of(
                "type", "APPROVAL_REQUEST",
                "requestId", requestId,
                "timestamp", Instant.now().toString()
            );
            BossCommunicationEvent event = new BossCommunicationEvent(
                "APPROVAL_REQUEST",
                "BossApprovalService",
                eventData
            );
            eventBus.publish(event);
        } catch (Exception e) {
            logger.warn("发布批准请求事件失败: {}", e.getMessage());
        }
    }

    /**
     * 发布批准响应事件
     */
    private void publishApprovalResponseEvent(String requestId, boolean approved) {
        try {
            Map<String, Object> eventData = Map.of(
                "type", "APPROVAL_RESPONSE",
                "requestId", requestId,
                "approved", approved,
                "timestamp", Instant.now().toString()
            );
            BossCommunicationEvent event = new BossCommunicationEvent(
                "APPROVAL_RESPONSE",
                "BossApprovalService",
                eventData
            );
            eventBus.publish(event);
        } catch (Exception e) {
            logger.warn("发布批准响应事件失败: {}", e.getMessage());
        }
    }

    // ==================== 数据模型 ====================

    /**
     * 批准请求
     */
    public static class ApprovalRequest {
        private String requestId;
        private Instant requestTime;
        private Instant responseTime;
        private ApprovalStatus status;
        private String reason;
        private String feedback;
        private Map<String, Object> taskPlan;
        private Map<String, Object> assignments;
        private String agentId;
        private String taskId;

        // Getters and Setters
        public String getRequestId() {
            return requestId;
        }

        public void setRequestId(String requestId) {
            this.requestId = requestId;
        }

        public Instant getRequestTime() {
            return requestTime;
        }

        public void setRequestTime(Instant requestTime) {
            this.requestTime = requestTime;
        }

        public Instant getResponseTime() {
            return responseTime;
        }

        public void setResponseTime(Instant responseTime) {
            this.responseTime = responseTime;
        }

        public ApprovalStatus getStatus() {
            return status;
        }

        public void setStatus(ApprovalStatus status) {
            this.status = status;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
            this.feedback = feedback;
        }

        public Map<String, Object> getTaskPlan() {
            return taskPlan;
        }

        public void setTaskPlan(Map<String, Object> taskPlan) {
            this.taskPlan = taskPlan;
        }

        public Map<String, Object> getAssignments() {
            return assignments;
        }

        public void setAssignments(Map<String, Object> assignments) {
            this.assignments = assignments;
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
    }

    /**
     * 批准结果
     */
    public static class ApprovalResult {
        private String requestId;
        private boolean approved;
        private String reason;
        private String feedback;
        private Instant timestamp;

        // Getters and Setters
        public String getRequestId() {
            return requestId;
        }

        public void setRequestId(String requestId) {
            this.requestId = requestId;
        }

        public boolean isApproved() {
            return approved;
        }

        public void setApproved(boolean approved) {
            this.approved = approved;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
            this.feedback = feedback;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }
    }

    /**
     * 批准状态枚举
     */
    public enum ApprovalStatus {
        PENDING("待批准"),
        APPROVED("已批准"),
        REJECTED("已拒绝"),
        TIMEOUT("超时"),
        CANCELLED("已取消");

        private final String description;

        ApprovalStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 批准统计
     */
    public static class ApprovalStats {
        private long pendingCount;
        private long approvedCount;
        private long rejectedCount;
        private long timeoutCount;
        private long totalCount;
        private double avgResponseTimeSeconds;

        // Getters and Setters
        public long getPendingCount() {
            return pendingCount;
        }

        public void setPendingCount(long pendingCount) {
            this.pendingCount = pendingCount;
        }

        public long getApprovedCount() {
            return approvedCount;
        }

        public void setApprovedCount(long approvedCount) {
            this.approvedCount = approvedCount;
        }

        public long getRejectedCount() {
            return rejectedCount;
        }

        public void setRejectedCount(long rejectedCount) {
            this.rejectedCount = rejectedCount;
        }

        public long getTimeoutCount() {
            return timeoutCount;
        }

        public void setTimeoutCount(long timeoutCount) {
            this.timeoutCount = timeoutCount;
        }

        public long getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(long totalCount) {
            this.totalCount = totalCount;
        }

        public double getAvgResponseTimeSeconds() {
            return avgResponseTimeSeconds;
        }

        public void setAvgResponseTimeSeconds(double avgResponseTimeSeconds) {
            this.avgResponseTimeSeconds = avgResponseTimeSeconds;
        }
    }
}
