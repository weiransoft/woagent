package com.weiransoft.woagent.core.agent;

import java.util.Map;

/**
 * 智能体状态
 */
public class AgentStatus {

    /**
     * 状态枚举
     */
    public enum Status {
        INITIALIZING, // 初始化中
        RUNNING,      // 运行中
        STOPPED,      // 已停止
        ERROR,        // 错误
        PAUSED        // 已暂停
    }

    private String agentId;
    private Status status;
    private String statusMessage;
    private long lastUpdated;
    private Map<String, Object> metrics;

    /**
     * 构造方法
     */
    public AgentStatus() {
        this.lastUpdated = System.currentTimeMillis();
    }

    /**
     * 构造方法
     * @param agentId 智能体ID
     * @param status 状态
     */
    public AgentStatus(String agentId, Status status) {
        this.agentId = agentId;
        this.status = status;
        this.lastUpdated = System.currentTimeMillis();
    }

    /**
     * 构造方法
     * @param agentId 智能体ID
     * @param status 状态
     * @param statusMessage 状态消息
     */
    public AgentStatus(String agentId, Status status, String statusMessage) {
        this.agentId = agentId;
        this.status = status;
        this.statusMessage = statusMessage;
        this.lastUpdated = System.currentTimeMillis();
    }

    /**
     * 获取智能体ID
     * @return 智能体ID
     */
    public String getAgentId() {
        return agentId;
    }

    /**
     * 设置智能体ID
     * @param agentId 智能体ID
     */
    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    /**
     * 获取状态
     * @return 状态
     */
    public Status getStatus() {
        return status;
    }

    /**
     * 设置状态
     * @param status 状态
     */
    public void setStatus(Status status) {
        this.status = status;
        this.lastUpdated = System.currentTimeMillis();
    }

    /**
     * 获取状态消息
     * @return 状态消息
     */
    public String getStatusMessage() {
        return statusMessage;
    }

    /**
     * 设置状态消息
     * @param statusMessage 状态消息
     */
    public void setStatusMessage(String statusMessage) {
        this.statusMessage = statusMessage;
    }

    /**
     * 获取最后更新时间
     * @return 最后更新时间
     */
    public long getLastUpdated() {
        return lastUpdated;
    }

    /**
     * 设置最后更新时间
     * @param lastUpdated 最后更新时间
     */
    public void setLastUpdated(long lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    /**
     * 获取指标
     * @return 指标
     */
    public Map<String, Object> getMetrics() {
        return metrics;
    }

    /**
     * 设置指标
     * @param metrics 指标
     */
    public void setMetrics(Map<String, Object> metrics) {
        this.metrics = metrics;
    }
}
