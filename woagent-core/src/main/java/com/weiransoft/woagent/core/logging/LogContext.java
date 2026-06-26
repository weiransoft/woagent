package com.weiransoft.woagent.core.logging;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 日志上下文管理器
 * 管理日志的上下文信息，如 Trace ID、用户 ID 等
 */
@Component
public class LogContext {

    private static final String TRACE_ID = "traceId";
    private static final String USER_ID = "userId";
    private static final String WORKSPACE_ID = "workspaceId";
    private static final String REQUEST_ID = "requestId";
    private static final String SERVICE_NAME = "serviceName";
    private static final String SERVICE_INSTANCE = "serviceInstance";

    /**
     * 设置 Trace ID
     * 
     * @param traceId Trace ID
     */
    public static void setTraceId(String traceId) {
        if (traceId != null) {
            MDC.put(TRACE_ID, traceId);
        }
    }

    /**
     * 获取 Trace ID
     * 
     * @return Trace ID
     */
    public static String getTraceId() {
        return MDC.get(TRACE_ID);
    }

    /**
     * 生成并设置 Trace ID
     * 
     * @return 生成的 Trace ID
     */
    public static String generateAndSetTraceId() {
        String traceId = UUID.randomUUID().toString().replace("-", "");
        setTraceId(traceId);
        return traceId;
    }

    /**
     * 设置用户 ID
     * 
     * @param userId 用户 ID
     */
    public static void setUserId(String userId) {
        if (userId != null) {
            MDC.put(USER_ID, userId);
        }
    }

    /**
     * 获取用户 ID
     * 
     * @return 用户 ID
     */
    public static String getUserId() {
        return MDC.get(USER_ID);
    }

    /**
     * 设置请求 ID
     * 
     * @param requestId 请求 ID
     */
    public static void setRequestId(String requestId) {
        if (requestId != null) {
            MDC.put(REQUEST_ID, requestId);
        }
    }

    /**
     * 获取请求 ID
     * 
     * @return 请求 ID
     */
    public static String getRequestId() {
        return MDC.get(REQUEST_ID);
    }

    /**
     * 设置服务名称
     * 
     * @param serviceName 服务名称
     */
    public static void setServiceName(String serviceName) {
        if (serviceName != null) {
            MDC.put(SERVICE_NAME, serviceName);
        }
    }

    /**
     * 获取服务名称
     * 
     * @return 服务名称
     */
    public static String getServiceName() {
        return MDC.get(SERVICE_NAME);
    }

    /**
     * 设置服务实例
     * 
     * @param serviceInstance 服务实例
     */
    public static void setServiceInstance(String serviceInstance) {
        if (serviceInstance != null) {
            MDC.put(SERVICE_INSTANCE, serviceInstance);
        }
    }

    /**
     * 获取服务实例
     * 
     * @return 服务实例
     */
    public static String getServiceInstance() {
        return MDC.get(SERVICE_INSTANCE);
    }

    /**
     * 清除所有上下文
     */
    public static void clear() {
        MDC.clear();
    }

    /**
     * 清除指定的上下文
     * @param key 上下文键
     */
    public static void remove(String key) {
        MDC.remove(key);
    }

    /**
     * 设置工作空间 ID
     * @param workspaceId 工作空间 ID
     */
    public static void setWorkspaceId(String workspaceId) {
        if (workspaceId != null) {
            MDC.put(WORKSPACE_ID, workspaceId);
        }
    }

    /**
     * 获取工作空间 ID
     * @return 工作空间 ID
     */
    public static String getWorkspaceId() {
        return MDC.get(WORKSPACE_ID);
    }
}
