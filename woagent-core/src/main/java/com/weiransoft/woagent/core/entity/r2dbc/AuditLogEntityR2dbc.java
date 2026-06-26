package com.weiransoft.woagent.core.entity.r2dbc;

import com.weiransoft.woagent.core.entity.AuditLogEntity;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 审计日志 R2DBC 实体
 * 与 JPA 版 {@link AuditLogEntity} 共存，提供高频写路径的响应式访问
 * 
 * 命名规则遵循 {@code audit_logs} 表（与 JPA 实体保持一致）
 */
@Table("audit_logs")
public class AuditLogEntityR2dbc {

    @Id
    @Column("log_id")
    private String logId;

    @Column("user_id")
    private String userId;

    @Column("action")
    private String action;

    @Column("resource")
    private String resource;

    /**
     * 是否授权
     * 与 JPA 实体（{@link AuditLogEntity}）字段类型保持一致：基本类型 boolean
     * 数据库列定义 NOT NULL DEFAULT false，确保不会写入 null
     * 基本类型避免了"null 反序列化 -> 拆箱 NPE"的运行时风险
     */
    @Column("granted")
    private boolean granted;

    @Column("reason")
    private String reason;

    @Column("timestamp")
    private Instant timestamp;

    @Column("ip_address")
    private String ipAddress;

    @Column("user_agent")
    private String userAgent;

    @Column("workspace_id")
    private String workspaceId;

    @Column("session_id")
    private String sessionId;

    @Column("request_id")
    private String requestId;

    @Column("details")
    private String details;

    @Column("risk_level")
    private String riskLevel;

    @Column("source_system")
    private String sourceSystem;

    @Column("event_type")
    private String eventType;

    @Column("object_type")
    private String objectType;

    @Column("object_id")
    private String objectId;

    @Column("before_data")
    private String beforeData;

    @Column("after_data")
    private String afterData;

    @Column("duration_ms")
    private Long durationMs;

    @Column("status_code")
    private String statusCode;

    @Column("error_message")
    private String errorMessage;

    @Column("client_info")
    private String clientInfo;

    @Column("location")
    private String location;

    @Column("device_fingerprint")
    private String deviceFingerprint;

    /**
     * 是否已读
     * 字段类型与 JPA 实体（{@link AuditLogEntity}）保持一致（包装类型，默认可空）
     * 数据库列定义 NOT NULL DEFAULT false，应用层保证不会写入 null
     */
    @Column("is_read")
    private Boolean isRead = false;

    @Column("tags")
    private String tags;

    @Column("extra_data")
    private String extraData;

    public AuditLogEntityR2dbc() {
    }

    /**
     * 从 JPA 版本转换
     */
    public static AuditLogEntityR2dbc fromJpa(AuditLogEntity jpa) {
        if (jpa == null) {
            return null;
        }
        AuditLogEntityR2dbc r2dbc = new AuditLogEntityR2dbc();
        r2dbc.setLogId(jpa.getLogId());
        r2dbc.setUserId(jpa.getUserId());
        r2dbc.setAction(jpa.getAction());
        r2dbc.setResource(jpa.getResource());
        r2dbc.setGranted(jpa.isGranted());
        r2dbc.setReason(jpa.getReason());
        r2dbc.setTimestamp(jpa.getTimestamp());
        r2dbc.setIpAddress(jpa.getIpAddress());
        r2dbc.setUserAgent(jpa.getUserAgent());
        r2dbc.setWorkspaceId(jpa.getWorkspaceId());
        r2dbc.setSessionId(jpa.getSessionId());
        r2dbc.setRequestId(jpa.getRequestId());
        r2dbc.setDetails(jpa.getDetails());
        r2dbc.setRiskLevel(jpa.getRiskLevel());
        r2dbc.setSourceSystem(jpa.getSourceSystem());
        r2dbc.setEventType(jpa.getEventType());
        r2dbc.setObjectType(jpa.getObjectType());
        r2dbc.setObjectId(jpa.getObjectId());
        r2dbc.setBeforeData(jpa.getBeforeData());
        r2dbc.setAfterData(jpa.getAfterData());
        r2dbc.setDurationMs(jpa.getDurationMs());
        r2dbc.setStatusCode(jpa.getStatusCode());
        r2dbc.setErrorMessage(jpa.getErrorMessage());
        r2dbc.setClientInfo(jpa.getClientInfo());
        r2dbc.setLocation(jpa.getLocation());
        r2dbc.setDeviceFingerprint(jpa.getDeviceFingerprint());
        r2dbc.setIsRead(jpa.getIsRead());
        r2dbc.setTags(jpa.getTags());
        r2dbc.setExtraData(jpa.getExtraData());
        return r2dbc;
    }

    /**
     * 转换为 JPA 版本
     */
    public AuditLogEntity toJpa() {
        AuditLogEntity jpa = new AuditLogEntity();
        jpa.setLogId(this.logId);
        jpa.setUserId(this.userId);
        jpa.setAction(this.action);
        jpa.setResource(this.resource);
        jpa.setGranted(this.granted);
        jpa.setReason(this.reason);
        jpa.setTimestamp(this.timestamp);
        jpa.setIpAddress(this.ipAddress);
        jpa.setUserAgent(this.userAgent);
        jpa.setWorkspaceId(this.workspaceId);
        jpa.setSessionId(this.sessionId);
        jpa.setRequestId(this.requestId);
        jpa.setDetails(this.details);
        jpa.setRiskLevel(this.riskLevel);
        jpa.setSourceSystem(this.sourceSystem);
        jpa.setEventType(this.eventType);
        jpa.setObjectType(this.objectType);
        jpa.setObjectId(this.objectId);
        jpa.setBeforeData(this.beforeData);
        jpa.setAfterData(this.afterData);
        jpa.setDurationMs(this.durationMs);
        jpa.setStatusCode(this.statusCode);
        jpa.setErrorMessage(this.errorMessage);
        jpa.setClientInfo(this.clientInfo);
        jpa.setLocation(this.location);
        jpa.setDeviceFingerprint(this.deviceFingerprint);
        jpa.setIsRead(this.isRead);
        jpa.setTags(this.tags);
        jpa.setExtraData(this.extraData);
        return jpa;
    }

    /**
     * 应用审计时间戳
     * 替代 JPA @PrePersist 钩子
     */
    public void applyAuditTimestamps() {
        if (this.timestamp == null) {
            this.timestamp = Instant.now();
        }
    }

    // ==================== Getter / Setter ====================

    public String getLogId() { return logId; }
    public void setLogId(String logId) { this.logId = logId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getResource() { return resource; }
    public void setResource(String resource) { this.resource = resource; }

    /**
     * 获取授权结果
     * 字段类型为基本类型 boolean，永不为 null
     *
     * @return 是否授权
     */
    public boolean isGranted() { return granted; }

    /**
     * 获取授权结果（包装类型）
     * 供需要包装类型的场景使用（如与 Boolean 参数比较等）
     *
     * @return Boolean 包装值
     */
    public Boolean getGranted() { return granted; }

    /**
     * 设置授权结果（基本类型）
     * 与数据库 NOT NULL DEFAULT false 约束保持一致
     *
     * @param granted 是否授权
     */
    public void setGranted(boolean granted) {
        this.granted = granted;
    }

    /**
     * 设置授权结果（包装类型）
     * 防御性赋值：null 视为 false，与数据库 NOT NULL DEFAULT false 约束保持一致
     * 适用于上游可能传入 Boolean 包装类型的场景
     *
     * @param granted 是否授权（Boolean 包装类型）
     */
    public void setGranted(Boolean granted) {
        this.granted = granted != null && granted;
    }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }

    public String getWorkspaceId() { return workspaceId; }
    public void setWorkspaceId(String workspaceId) { this.workspaceId = workspaceId; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getObjectType() { return objectType; }
    public void setObjectType(String objectType) { this.objectType = objectType; }

    public String getObjectId() { return objectId; }
    public void setObjectId(String objectId) { this.objectId = objectId; }

    public String getBeforeData() { return beforeData; }
    public void setBeforeData(String beforeData) { this.beforeData = beforeData; }

    public String getAfterData() { return afterData; }
    public void setAfterData(String afterData) { this.afterData = afterData; }

    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }

    public String getStatusCode() { return statusCode; }
    public void setStatusCode(String statusCode) { this.statusCode = statusCode; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getClientInfo() { return clientInfo; }
    public void setClientInfo(String clientInfo) { this.clientInfo = clientInfo; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getDeviceFingerprint() { return deviceFingerprint; }
    public void setDeviceFingerprint(String deviceFingerprint) { this.deviceFingerprint = deviceFingerprint; }

    public Boolean getIsRead() { return isRead; }
    public void setIsRead(Boolean isRead) { this.isRead = isRead; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public String getExtraData() { return extraData; }
    public void setExtraData(String extraData) { this.extraData = extraData; }
}