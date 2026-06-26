package com.weiransoft.woagent.business.task;

import java.util.Map;

/**
 * 任务执行结果
 */
public class TaskExecutionResult {

    private String taskId;
    private String agentId;
    private boolean success;
    private String message;
    private Map<String, Object> deliverables;

    /**
     * 获取任务ID
     * @return 任务ID
     */
    public String getTaskId() {
        return taskId;
    }

    /**
     * 设置任务ID
     * @param taskId 任务ID
     */
    public void setTaskId(String taskId) {
        this.taskId = taskId;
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
     * 是否成功
     * @return 是否成功
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * 设置是否成功
     * @param success 是否成功
     */
    public void setSuccess(boolean success) {
        this.success = success;
    }

    /**
     * 获取消息
     * @return 消息
     */
    public String getMessage() {
        return message;
    }

    /**
     * 设置消息
     * @param message 消息
     */
    public void setMessage(String message) {
        this.message = message;
    }

    /**
     * 获取交付物
     * @return 交付物
     */
    public Map<String, Object> getDeliverables() {
        return deliverables;
    }

    /**
     * 设置交付物
     * @param deliverables 交付物
     */
    public void setDeliverables(Map<String, Object> deliverables) {
        this.deliverables = deliverables;
    }
}
