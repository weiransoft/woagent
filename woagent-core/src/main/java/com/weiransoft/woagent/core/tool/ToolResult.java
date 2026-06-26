package com.weiransoft.woagent.core.tool;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具执行结果
 * 封装工具执行的结果信息，支持成功、失败、超时等多种状态
 */
public class ToolResult {

    /**
     * 执行状态枚举
     */
    public enum ExecutionStatus {
        SUCCESS("成功", "工具执行成功"),
        FAILURE("失败", "工具执行失败"),
        TIMEOUT("超时", "工具执行超时"),
        PERMISSION_DENIED("权限拒绝", "无权限执行该工具"),
        INVALID_INPUT("输入无效", "输入参数验证失败"),
        TOOL_NOT_FOUND("工具未找到", "请求的工具不存在"),
        SECURITY_VIOLATION("安全违规", "工具执行违反安全策略");

        private final String displayName;
        private final String description;

        ExecutionStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    private final String resultId;
    private final String toolId;
    private final String toolName;
    private final ExecutionStatus status;
    private final Object output;
    private final String error;
    private final long executionTimeMs;
    private final Instant executedAt;
    private final Map<String, Object> metadata;

    public ToolResult(String toolId, String toolName, ExecutionStatus status, Object output,
                      String error, long executionTimeMs) {
        this.resultId = UUID.randomUUID().toString();
        this.toolId = toolId;
        this.toolName = toolName;
        this.status = status;
        this.output = output;
        this.error = error;
        this.executionTimeMs = executionTimeMs;
        this.executedAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }

    // ========== 静态工厂方法 ==========

    public static ToolResult success(String toolName, Object output, long executionTimeMs) {
        return new ToolResult(toolName, toolName, ExecutionStatus.SUCCESS, output, null, executionTimeMs);
    }

    public static ToolResult success(String toolId, String toolName, Object output, long executionTimeMs) {
        return new ToolResult(toolId, toolName, ExecutionStatus.SUCCESS, output, null, executionTimeMs);
    }

    public static ToolResult failure(String toolName, String error, long executionTimeMs) {
        return new ToolResult(toolName, toolName, ExecutionStatus.FAILURE, null, error, executionTimeMs);
    }

    public static ToolResult failure(String toolName, String error, String details, long executionTimeMs) {
        return new ToolResult(toolName, toolName, ExecutionStatus.FAILURE, null, error + (details != null ? ": " + details : ""), executionTimeMs);
    }

    public static ToolResult timeout(String toolName, String message, long executionTimeMs) {
        return new ToolResult(toolName, toolName, ExecutionStatus.TIMEOUT, null, "执行超时: " + message, executionTimeMs);
    }
    
    public static ToolResult timeout(String toolName, long executionTimeMs) {
        return new ToolResult(toolName, toolName, ExecutionStatus.TIMEOUT, null, "执行超时", executionTimeMs);
    }

    public static ToolResult invalidInput(String toolName, String paramName, String reason) {
        return new ToolResult(toolName, toolName, ExecutionStatus.INVALID_INPUT, null, "参数 " + paramName + " 无效: " + reason, 0);
    }
    
    // Collides with invalidInput(String, String, String)
    // public static ToolResult invalidInput(String toolId, String toolName, String error) { ... }

    public static ToolResult securityViolation(String toolName, String reason, String details) {
        return new ToolResult(toolName, toolName, ExecutionStatus.SECURITY_VIOLATION, null, "安全违规: " + reason + " (" + details + ")", 0);
    }
    
    // Collides with securityViolation(String, String, String)
    // public static ToolResult securityViolation(String toolId, String toolName, String violation) { ... }

    public static ToolResult notFound(String toolName, String message) {
        return new ToolResult(toolName, toolName, ExecutionStatus.TOOL_NOT_FOUND, null, message, 0);
    }
    
    // Collides with notFound(String, String)
    // public static ToolResult notFound(String toolId, String toolName) { ... }
    
    public static ToolResult notFound(String toolName) {
        return new ToolResult(toolName, toolName, ExecutionStatus.TOOL_NOT_FOUND, null, "工具不存在: " + toolName, 0);
    }

    public static ToolResult permissionDenied(String toolName, String message) {
        return new ToolResult(toolName, toolName, ExecutionStatus.PERMISSION_DENIED, null, message, 0);
    }
    
    // Collides with permissionDenied(String, String)
    // public static ToolResult permissionDenied(String toolId, String toolName) { ... }
    
    public static ToolResult permissionDenied(String toolName) {
        return new ToolResult(toolName, toolName, ExecutionStatus.PERMISSION_DENIED, null, "无权限执行该工具", 0);
    }

    // ========== 辅助方法 ==========

    public boolean isSuccess() {
        return status == ExecutionStatus.SUCCESS;
    }

    public void addMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    // ========== Getters ==========

    public String getResultId() {
        return resultId;
    }

    public String getToolId() {
        return toolId;
    }

    public String getToolName() {
        return toolName;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public Object getOutput() {
        return output;
    }
    
    public String getOutputString() {
        return output != null ? output.toString() : null;
    }

    public String getError() {
        return error;
    }

    public long getExecutionTimeMs() {
        return executionTimeMs;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    @Override
    public String toString() {
        return String.format("ToolResult{toolName='%s', status=%s, executionTimeMs=%d}",
                toolName, status.getDisplayName(), executionTimeMs);
    }
}
