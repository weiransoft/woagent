package com.weiransoft.woagent.business.task;

import java.util.List;

/**
 * 任务处理结果
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class TaskProcessingResult {
    private boolean success;
    private String message;
    private String taskId;
    private List<String> subtaskIds;

    public TaskProcessingResult(boolean success, String message, String taskId, List<String> subtaskIds) {
        this.success = success;
        this.message = message;
        this.taskId = taskId;
        this.subtaskIds = subtaskIds;
    }

    /**
     * 获取是否成功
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
     * 获取任务 ID
     * @return 任务 ID
     */
    public String getTaskId() {
        return taskId;
    }

    /**
     * 设置任务 ID
     * @param taskId 任务 ID
     */
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    /**
     * 获取子任务 ID 列表
     * @return 子任务 ID 列表
     */
    public List<String> getSubtaskIds() {
        return subtaskIds;
    }

    /**
     * 设置子任务 ID 列表
     * @param subtaskIds 子任务 ID 列表
     */
    public void setSubtaskIds(List<String> subtaskIds) {
        this.subtaskIds = subtaskIds;
    }
}
