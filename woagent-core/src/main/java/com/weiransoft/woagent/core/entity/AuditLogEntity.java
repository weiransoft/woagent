package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 审计日志实体
 * 记录安全相关事件和操作日志
 * 
 * 用于：
 * - 安全审计
 * - 操作追踪
 * - 合规性检查
 * - 问题排查
 */
@Entity
@Table(name = "audit_logs", indexes = {
    @Index(name = "idx_audit_logs_user", columnList = "user_id"),
    @Index(name = "idx_audit_logs_action", columnList = "action"),
    @Index(name = "idx_audit_logs_resource", columnList = "resource"),
    @Index(name = "idx_audit_logs_timestamp", columnList = "timestamp"),
    @Index(name = "idx_audit_logs_granted", columnList = "granted"),
    @Index(name = "idx_audit_logs_workspace", columnList = "workspace_id"),
    @Index(name = "idx_audit_logs_session", columnList = "session_id"),
    @Index(name = "idx_audit_logs_risk", columnList = "risk_level"),
    @Index(name = "idx_audit_logs_source", columnList = "source_system"),
    @Index(name = "idx_audit_logs_event_type", columnList = "event_type")
})
public class AuditLogEntity {

    /**
     * 日志 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "log_id", length = 36)
    private String logId;

    /**
     * 用户 ID
     */
    @Column(name = "user_id", length = 36)
    private String userId;

    /**
     * 操作类型
     * 如：LOGIN, LOGOUT, CREATE, UPDATE, DELETE, READ, EXECUTE
     */
    @Column(name = "action", length = 100, nullable = false)
    private String action;

    /**
     * 资源标识
     * 如：/api/agents, /api/workflows/{id}
     */
    @Column(name = "resource", length = 500)
    private String resource;

    /**
     * 是否授权
     */
    @Column(name = "granted", nullable = false)
    private boolean granted;

    /**
     * 原因说明
     */
    @Column(name = "reason", length = 1000)
    private String reason;

    /**
     * 时间戳
     */
    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    /**
     * IP 地址
     */
    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    /**
     * 用户代理
     */
    @Column(name = "user_agent", length = 500)
    private String userAgent;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 会话 ID
     */
    @Column(name = "session_id", length = 36)
    private String sessionId;

    /**
     * 请求 ID（用于追踪）
     */
    @Column(name = "request_id", length = 36)
    private String requestId;

    /**
     * 详细信息（JSON 格式）
     */
    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    /**
     * 风险等级
     * LOW, MEDIUM, HIGH, CRITICAL
     */
    @Column(name = "risk_level", length = 20)
    private String riskLevel;

    /**
     * 来源系统
     */
    @Column(name = "source_system", length = 100)
    private String sourceSystem;

    /**
     * 事件类型
     * USER_OPERATION: 用户操作
     * SYSTEM_EVENT: 系统事件
     * SECURITY_EVENT: 安全事件
     * BUSINESS_OPERATION: 业务操作
     */
    @Column(name = "event_type", length = 50)
    private String eventType;

    /**
     * 操作对象类型
     * TASK: 任务
     * SWARM: 团队
     * AGENT: Agent
     * WORKFLOW: 工作流
     * SKILL: 技能
     * MEMORY: 记忆
     * RULE: 规则
     */
    @Column(name = "object_type", length = 50)
    private String objectType;

    /**
     * 操作对象 ID
     */
    @Column(name = "object_id", length = 36)
    private String objectId;

    /**
     * 操作前数据（JSON 格式）
     */
    @Column(name = "before_data", columnDefinition = "TEXT")
    private String beforeData;

    /**
     * 操作后数据（JSON 格式）
     */
    @Column(name = "after_data", columnDefinition = "TEXT")
    private String afterData;

    /**
     * 耗时（毫秒）
     */
    @Column(name = "duration_ms")
    private Long durationMs;

    /**
     * 状态码
     */
    @Column(name = "status_code", length = 20)
    private String statusCode;

    /**
     * 错误信息
     */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /**
     * 客户端信息（JSON 格式）
     */
    @Column(name = "client_info", columnDefinition = "TEXT")
    private String clientInfo;

    /**
     * 地理位置信息
     */
    @Column(name = "location", length = 200)
    private String location;

    /**
     * 设备指纹
     */
    @Column(name = "device_fingerprint", length = 100)
    private String deviceFingerprint;

    /**
     * 是否已读
     */
    @Column(name = "is_read")
    private Boolean isRead = false;

    /**
     * 标签（用于分类）
     */
    @Column(name = "tags", length = 500)
    private String tags;

    /**
     * 扩展字段（JSON 格式）
     */
    @Column(name = "extra_data", columnDefinition = "TEXT")
    private String extraData;

    /**
     * 默认构造方法
     */
    public AuditLogEntity() {
        this.timestamp = Instant.now();
    }

    /**
     * 创建审计日志
     * 
     * @param userId 用户 ID
     * @param action 操作
     * @param resource 资源
     * @param granted 是否授权
     * @return 审计日志实体
     */
    public static AuditLogEntity create(String userId, String action, String resource, boolean granted) {
        AuditLogEntity entity = new AuditLogEntity();
        entity.setUserId(userId);
        entity.setAction(action);
        entity.setResource(resource);
        entity.setGranted(granted);
        entity.setTimestamp(Instant.now());
        return entity;
    }

    /**
     * 创建授权成功的审计日志
     * 
     * @param userId 用户 ID
     * @param action 操作
     * @param resource 资源
     * @return 审计日志实体
     */
    public static AuditLogEntity granted(String userId, String action, String resource) {
        return create(userId, action, resource, true);
    }

    /**
     * 创建授权失败的审计日志
     * 
     * @param userId 用户 ID
     * @param action 操作
     * @param resource 资源
     * @param reason 失败原因
     * @return 审计日志实体
     */
    public static AuditLogEntity denied(String userId, String action, String resource, String reason) {
        AuditLogEntity entity = create(userId, action, resource, false);
        entity.setReason(reason);
        entity.setRiskLevel("MEDIUM");
        return entity;
    }

    /**
     * 创建用户操作审计日志
     * 
     * @param userId 用户 ID
     * @param action 操作
     * @param resource 资源
     * @param workspaceId 工作空间 ID
     * @return 审计日志实体
     */
    public static AuditLogEntity userOperation(String userId, String action, String resource, String workspaceId) {
        AuditLogEntity entity = create(userId, action, resource, true);
        entity.setEventType("USER_OPERATION");
        entity.setWorkspaceId(workspaceId);
        return entity;
    }

    /**
     * 创建系统事件审计日志
     * 
     * @param action 操作
     * @param resource 资源
     * @param sourceSystem 来源系统
     * @return 审计日志实体
     */
    public static AuditLogEntity systemEvent(String action, String resource, String sourceSystem) {
        AuditLogEntity entity = new AuditLogEntity();
        entity.setAction(action);
        entity.setResource(resource);
        entity.setGranted(true);
        entity.setEventType("SYSTEM_EVENT");
        entity.setSourceSystem(sourceSystem);
        entity.setTimestamp(Instant.now());
        return entity;
    }

    /**
     * 创建业务操作审计日志
     * 
     * @param userId 用户 ID
     * @param action 操作
     * @param objectType 对象类型
     * @param objectId 对象 ID
     * @param workspaceId 工作空间 ID
     * @return 审计日志实体
     */
    public static AuditLogEntity businessOperation(String userId, String action, String objectType, String objectId, String workspaceId) {
        AuditLogEntity entity = create(userId, action, objectType + "/" + objectId, true);
        entity.setEventType("BUSINESS_OPERATION");
        entity.setObjectType(objectType);
        entity.setObjectId(objectId);
        entity.setWorkspaceId(workspaceId);
        return entity;
    }

    /**
     * 创建错误事件审计日志
     * 
     * @param userId 用户 ID
     * @param action 操作
     * @param resource 资源
     * @param errorMessage 错误信息
     * @return 审计日志实体
     */
    public static AuditLogEntity errorEvent(String userId, String action, String resource, String errorMessage) {
        AuditLogEntity entity = create(userId, action, resource, false);
        entity.setEventType("SYSTEM_EVENT");
        entity.setErrorMessage(errorMessage);
        entity.setRiskLevel("HIGH");
        entity.setStatusCode("ERROR");
        entity.setTimestamp(Instant.now());
        return entity;
    }

    /**
     * 设置高风险等级
     */
    public void setHighRisk() {
        this.riskLevel = "HIGH";
    }

    /**
     * 设置关键风险等级
     */
    public void setCriticalRisk() {
        this.riskLevel = "CRITICAL";
    }

    /**
     * 标记为已读
     */
    public void markAsRead() {
        this.isRead = true;
    }

    /**
     * 添加标签
     * 
     * @param tag 标签
     */
    public void addTag(String tag) {
        if (this.tags == null) {
            this.tags = tag;
        } else if (!this.tags.contains(tag)) {
            this.tags = this.tags + "," + tag;
        }
    }

    @PrePersist
    protected void onPersist() {
        if (timestamp == null) {
            timestamp = Instant.now();
        }
    }

    // Getters and Setters

    public String getLogId() {
        return logId;
    }

    public void setLogId(String logId) {
        this.logId = logId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getResource() {
        return resource;
    }

    public void setResource(String resource) {
        this.resource = resource;
    }

    public boolean isGranted() {
        return granted;
    }

    public void setGranted(boolean granted) {
        this.granted = granted;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getSourceSystem() {
        return sourceSystem;
    }

    public void setSourceSystem(String sourceSystem) {
        this.sourceSystem = sourceSystem;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getObjectType() {
        return objectType;
    }

    public void setObjectType(String objectType) {
        this.objectType = objectType;
    }

    public String getObjectId() {
        return objectId;
    }

    public void setObjectId(String objectId) {
        this.objectId = objectId;
    }

    public String getBeforeData() {
        return beforeData;
    }

    public void setBeforeData(String beforeData) {
        this.beforeData = beforeData;
    }

    public String getAfterData() {
        return afterData;
    }

    public void setAfterData(String afterData) {
        this.afterData = afterData;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }

    public String getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(String statusCode) {
        this.statusCode = statusCode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getClientInfo() {
        return clientInfo;
    }

    public void setClientInfo(String clientInfo) {
        this.clientInfo = clientInfo;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getDeviceFingerprint() {
        return deviceFingerprint;
    }

    public void setDeviceFingerprint(String deviceFingerprint) {
        this.deviceFingerprint = deviceFingerprint;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public String getExtraData() {
        return extraData;
    }

    public void setExtraData(String extraData) {
        this.extraData = extraData;
    }
}
