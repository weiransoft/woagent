package com.weiransoft.woagent.business.task;

/**
 * 任务执行异常
 * 用于表示任务处理过程中的各种异常
 * 
 * 包含以下信息：
 * - 错误代码：用于分类和日志查询
 * - 任务ID：关联到具体任务
 * - 操作名称：描述产生异常的操作
 * - 可重试标记：标识是否可以通过重试解决
 */
public class TaskExecutionException extends RuntimeException {

    /**
     * 错误代码
     */
    private final String errorCode;

    /**
     * 任务ID
     */
    private final String taskId;

    /**
     * 操作名称
     */
    private final String operation;

    /**
     * 是否可重试
     */
    private final boolean retryable;

    /**
     * 构造方法
     * 
     * @param errorCode 错误代码
     * @param message 错误消息
     * @param taskId 任务ID
     * @param operation 操作名称
     */
    public TaskExecutionException(String errorCode, String message, String taskId, String operation) {
        super(message);
        this.errorCode = errorCode;
        this.taskId = taskId;
        this.operation = operation;
        this.retryable = true;
    }

    /**
     * 构造方法
     * 
     * @param errorCode 错误代码
     * @param message 错误消息
     * @param taskId 任务ID
     * @param operation 操作名称
     * @param retryable 是否可重试
     */
    public TaskExecutionException(String errorCode, String message, String taskId, String operation, boolean retryable) {
        super(message);
        this.errorCode = errorCode;
        this.taskId = taskId;
        this.operation = operation;
        this.retryable = retryable;
    }

    /**
     * 构造方法
     * 
     * @param errorCode 错误代码
     * @param message 错误消息
     * @param taskId 任务ID
     * @param operation 操作名称
     * @param cause 根本原因
     */
    public TaskExecutionException(String errorCode, String message, String taskId, String operation, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.taskId = taskId;
        this.operation = operation;
        this.retryable = true;
    }

    /**
     * 构造方法
     * 
     * @param errorCode 错误代码
     * @param message 错误消息
     * @param taskId 任务ID
     * @param operation 操作名称
     * @param retryable 是否可重试
     * @param cause 根本原因
     */
    public TaskExecutionException(String errorCode, String message, String taskId, String operation, boolean retryable, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.taskId = taskId;
        this.operation = operation;
        this.retryable = retryable;
    }

    /**
     * 获取错误代码
     * 
     * @return 错误代码
     */
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * 获取任务ID
     * 
     * @return 任务ID
     */
    public String getTaskId() {
        return taskId;
    }

    /**
     * 获取操作名称
     * 
     * @return 操作名称
     */
    public String getOperation() {
        return operation;
    }

    /**
     * 是否可重试
     * 
     * @return 是否可重试
     */
    public boolean isRetryable() {
        return retryable;
    }

    @Override
    public String toString() {
        return "TaskExecutionException{" +
                "errorCode='" + errorCode + '\'' +
                ", taskId='" + taskId + '\'' +
                ", operation='" + operation + '\'' +
                ", retryable=" + retryable +
                ", message='" + getMessage() + '\'' +
                '}';
    }
}