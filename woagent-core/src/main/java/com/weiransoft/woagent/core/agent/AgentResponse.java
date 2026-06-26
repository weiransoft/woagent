package com.weiransoft.woagent.core.agent;

import java.util.Map;

/**
 * 智能体响应
 */
public class AgentResponse {

    private String responseId;
    private String taskId;
    private String agentId;
    private Map<String, Object> responseData;
    private Map<String, Object> responseMetadata;
    private boolean success;
    private String errorMessage;

    /**
     * 构造方法
     */
    public AgentResponse() {
    }

    /**
     * 构造方法
     * @param responseId 响应ID
     * @param taskId 任务ID
     * @param agentId 智能体ID
     * @param success 是否成功
     */
    public AgentResponse(String responseId, String taskId, String agentId, boolean success) {
        this.responseId = responseId;
        this.taskId = taskId;
        this.agentId = agentId;
        this.success = success;
    }

    /**
     * 构造方法
     * @param responseId 响应ID
     * @param taskId 任务ID
     * @param agentId 智能体ID
     * @param responseData 响应数据
     * @param success 是否成功
     */
    public AgentResponse(String responseId, String taskId, String agentId, Map<String, Object> responseData, boolean success) {
        this.responseId = responseId;
        this.taskId = taskId;
        this.agentId = agentId;
        this.responseData = responseData;
        this.success = success;
    }

    /**
     * 构造方法
     * @param responseId 响应ID
     * @param taskId 任务ID
     * @param agentId 智能体ID
     * @param success 是否成功
     * @param errorMessage 错误消息
     */
    public AgentResponse(String responseId, String taskId, String agentId, boolean success, String errorMessage) {
        this.responseId = responseId;
        this.taskId = taskId;
        this.agentId = agentId;
        this.success = success;
        this.errorMessage = errorMessage;
    }

    /**
     * 获取响应ID
     * @return 响应ID
     */
    public String getResponseId() {
        return responseId;
    }

    /**
     * 设置响应ID
     * @param responseId 响应ID
     */
    public void setResponseId(String responseId) {
        this.responseId = responseId;
    }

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
     * 获取响应数据
     * @return 响应数据
     */
    public Map<String, Object> getResponseData() {
        return responseData;
    }

    /**
     * 设置响应数据
     * @param responseData 响应数据
     */
    public void setResponseData(Map<String, Object> responseData) {
        this.responseData = responseData;
    }

    /**
     * 获取响应元数据
     * @return 响应元数据
     */
    public Map<String, Object> getResponseMetadata() {
        return responseMetadata;
    }

    /**
     * 设置响应元数据
     * @param responseMetadata 响应元数据
     */
    public void setResponseMetadata(Map<String, Object> responseMetadata) {
        this.responseMetadata = responseMetadata;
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
     * 获取错误消息
     * @return 错误消息
     */
    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * 设置错误消息
     * @param errorMessage 错误消息
     */
    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
