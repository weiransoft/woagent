package com.weiransoft.woagent.core.agent;

import java.util.Map;

/**
 * 智能体任务
 */
public class AgentTask {

    private String taskId;
    private String taskType;
    private String taskName;
    private String taskDescription;
    private Map<String, Object> taskData;
    private Map<String, Object> taskMetadata;

    /**
     * 构造方法
     */
    public AgentTask() {
    }

    /**
     * 构造方法
     * @param taskId 任务ID
     * @param taskType 任务类型
     * @param taskName 任务名称
     */
    public AgentTask(String taskId, String taskType, String taskName) {
        this.taskId = taskId;
        this.taskType = taskType;
        this.taskName = taskName;
    }

    /**
     * 构造方法
     * @param taskId 任务ID
     * @param taskType 任务类型
     * @param taskName 任务名称
     * @param taskDescription 任务描述
     * @param taskData 任务数据
     */
    public AgentTask(String taskId, String taskType, String taskName, String taskDescription, Map<String, Object> taskData) {
        this.taskId = taskId;
        this.taskType = taskType;
        this.taskName = taskName;
        this.taskDescription = taskDescription;
        this.taskData = taskData;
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
     * 获取任务类型
     * @return 任务类型
     */
    public String getTaskType() {
        return taskType;
    }

    /**
     * 设置任务类型
     * @param taskType 任务类型
     */
    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }

    /**
     * 获取任务名称
     * @return 任务名称
     */
    public String getTaskName() {
        return taskName;
    }

    /**
     * 设置任务名称
     * @param taskName 任务名称
     */
    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }

    /**
     * 获取任务描述
     * @return 任务描述
     */
    public String getTaskDescription() {
        return taskDescription;
    }

    /**
     * 设置任务描述
     * @param taskDescription 任务描述
     */
    public void setTaskDescription(String taskDescription) {
        this.taskDescription = taskDescription;
    }

    /**
     * 获取任务数据
     * @return 任务数据
     */
    public Map<String, Object> getTaskData() {
        return taskData;
    }

    /**
     * 设置任务数据
     * @param taskData 任务数据
     */
    public void setTaskData(Map<String, Object> taskData) {
        this.taskData = taskData;
    }

    /**
     * 获取任务元数据
     * @return 任务元数据
     */
    public Map<String, Object> getTaskMetadata() {
        return taskMetadata;
    }

    /**
     * 设置任务元数据
     * @param taskMetadata 任务元数据
     */
    public void setTaskMetadata(Map<String, Object> taskMetadata) {
        this.taskMetadata = taskMetadata;
    }
}
