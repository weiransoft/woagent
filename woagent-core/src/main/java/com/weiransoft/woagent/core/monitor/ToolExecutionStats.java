package com.weiransoft.woagent.core.monitor;

import java.time.Instant;

/**
 * 工具执行统计实体
 * 用于记录和持久化监控数据
 */
public class ToolExecutionStats {
    
    /**
     * 统计 ID
     */
    private Long id;
    
    /**
     * 工具名称
     */
    private String toolName;
    
    /**
     * 用户 ID
     */
    private String userId;
    
    /**
     * 执行是否成功
     */
    private boolean success;
    
    /**
     * 执行耗时（毫秒）
     */
    private long durationMs;
    
    /**
     * 内存使用（MB）
     */
    private long memoryUsedMb;
    
    /**
     * 执行时间
     */
    private Instant executedAt;
    
    /**
     * 错误信息
     */
    private String errorMessage;
    
    /**
     * 默认构造函数
     */
    public ToolExecutionStats() {
    }

    /**
     * 构造方法
     * 
     * @param toolName 工具名称
     * @param userId 用户 ID
     * @param success 是否成功
     * @param durationMs 执行耗时
     */
    public ToolExecutionStats(String toolName, String userId, boolean success, long durationMs) {
        this.toolName = toolName;
        this.userId = userId;
        this.success = success;
        this.durationMs = durationMs;
        this.executedAt = Instant.now();
        this.memoryUsedMb = 0;
        this.errorMessage = null;
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public long getMemoryUsedMb() {
        return memoryUsedMb;
    }

    public void setMemoryUsedMb(long memoryUsedMb) {
        this.memoryUsedMb = memoryUsedMb;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }

    public void setExecutedAt(Instant executedAt) {
        this.executedAt = executedAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    @Override
    public String toString() {
        return "ToolExecutionStats{" +
                "toolName='" + toolName + '\'' +
                ", userId='" + userId + '\'' +
                ", success=" + success +
                ", durationMs=" + durationMs +
                ", executedAt=" + executedAt +
                '}';
    }
}
