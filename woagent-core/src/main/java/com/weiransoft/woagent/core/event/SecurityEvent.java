package com.weiransoft.woagent.core.event;

import java.util.Map;
import java.util.UUID;

/**
 * 安全事件
 * 用于安全监控和威胁检测
 */
public class SecurityEvent extends BaseEvent {

    /**
     * 事件类型
     */
    public static final String TYPE_AUTHENTICATION_SUCCESS = "AUTHENTICATION_SUCCESS";
    public static final String TYPE_AUTHENTICATION_FAILED = "AUTHENTICATION_FAILED";
    public static final String TYPE_AUTHORIZATION_SUCCESS = "AUTHORIZATION_SUCCESS";
    public static final String TYPE_AUTHORIZATION_FAILED = "AUTHORIZATION_FAILED";
    public static final String TYPE_SECURITY_VIOLATION = "SECURITY_VIOLATION";
    public static final String TYPE_THREAT_DETECTED = "THREAT_DETECTED";
    public static final String TYPE_SECURITY_ALERT = "SECURITY_ALERT";
    public static final String TYPE_AUDIT_LOG = "AUDIT_LOG";
    public static final String TYPE_SANDBOX_VIOLATION = "SANDBOX_VIOLATION";
    public static final String TYPE_KEY_OPERATION = "KEY_OPERATION";
    public static final String TYPE_TOOL_APPROVAL_REQUEST = "TOOL_APPROVAL_REQUEST";

    private final String source;
    private final String action;
    private final String target;
    private final String type;
    private final Map<String, Object> data;

    /**
     * 构造方法
     * @param source 事件来源
     * @param action 事件动作
     * @param target 事件目标
     * @param type 事件类型
     * @param data 事件数据
     */
    public SecurityEvent(String source, String action, String target, String type, Map<String, Object> data) {
        super(type, source);
        this.source = source;
        this.action = action;
        this.target = target;
        this.type = type;
        this.data = data;
    }

    /**
     * 构造方法
     * @param source 事件来源
     * @param action 事件动作
     * @param target 事件目标
     * @param type 事件类型
     */
    public SecurityEvent(String source, String action, String target, String type) {
        this(source, action, target, type, null);
    }

    public String getSource() {
        return source;
    }

    public String getAction() {
        return action;
    }

    public String getTarget() {
        return target;
    }

    public String getType() {
        return type;
    }

    public Map<String, Object> getData() {
        return data;
    }

    @Override
    public String toString() {
        return "SecurityEvent{" +
                "source='" + source + '\'' +
                ", action='" + action + '\'' +
                ", target='" + target + '\'' +
                ", type='" + type + '\'' +
                ", timestamp=" + getTimestamp() +
                '}';
    }

    /**
     * 创建认证成功事件
     */
    public static SecurityEvent createAuthenticationSuccessEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "AUTHENTICATE", target, TYPE_AUTHENTICATION_SUCCESS, data);
    }

    /**
     * 创建认证失败事件
     */
    public static SecurityEvent createAuthenticationFailedEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "AUTHENTICATE", target, TYPE_AUTHENTICATION_FAILED, data);
    }

    /**
     * 创建授权成功事件
     */
    public static SecurityEvent createAuthorizationSuccessEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "AUTHORIZE", target, TYPE_AUTHORIZATION_SUCCESS, data);
    }

    /**
     * 创建授权失败事件
     */
    public static SecurityEvent createAuthorizationFailedEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "AUTHORIZE", target, TYPE_AUTHORIZATION_FAILED, data);
    }

    /**
     * 创建安全违规事件
     */
    public static SecurityEvent createSecurityViolationEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "VIOLATE", target, TYPE_SECURITY_VIOLATION, data);
    }

    /**
     * 创建威胁检测事件
     */
    public static SecurityEvent createThreatDetectedEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "DETECT", target, TYPE_THREAT_DETECTED, data);
    }

    /**
     * 创建安全告警事件
     */
    public static SecurityEvent createSecurityAlertEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "ALERT", target, TYPE_SECURITY_ALERT, data);
    }

    /**
     * 创建审计日志事件
     */
    public static SecurityEvent createAuditLogEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "LOG", target, TYPE_AUDIT_LOG, data);
    }

    /**
     * 创建沙箱违规事件
     */
    public static SecurityEvent createSandboxViolationEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "VIOLATE", target, TYPE_SANDBOX_VIOLATION, data);
    }

    /**
     * 创建密钥操作事件
     */
    public static SecurityEvent createKeyOperationEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "OPERATE", target, TYPE_KEY_OPERATION, data);
    }
    
    /**
     * 创建工具审批请求事件
     */
    public static SecurityEvent createToolApprovalRequestEvent(String source, String target, Map<String, Object> data) {
        return new SecurityEvent(source, "REQUEST_APPROVAL", target, TYPE_TOOL_APPROVAL_REQUEST, data);
    }

    /**
     * 创建安全事件
     * @param source 事件来源
     * @param target 事件目标
     * @param type 事件类型
     * @param data 事件数据
     * @return 安全事件实例
     */
    public static SecurityEvent createSecurityEvent(String source, String target, String type, Map<String, Object> data) {
        return new SecurityEvent(source, "EVENT", target, type, data);
    }
}