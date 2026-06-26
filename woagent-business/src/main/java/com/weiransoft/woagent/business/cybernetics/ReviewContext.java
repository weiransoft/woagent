package com.weiransoft.woagent.business.cybernetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 审查上下文
 *
 * 提供执行后审查所需的上下文信息，
 * 包含任务标识、执行结果、执行时长和错误消息列表。
 *
 * 该上下文由调用方构建并传入 GuardService.postReview() 方法，
 * 用于执行后审查和经验教训提取。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class ReviewContext {

    /**
     * 任务ID
     * 标识被审查的任务，用于关联审查结果
     */
    private String taskId;

    /**
     * 执行结果
     * 任务的最终执行结果描述，
     * 如 "SUCCESS"、"PARTIAL_SUCCESS"、"FAILURE" 等
     */
    private String executionResult;

    /**
     * 执行时长（毫秒）
     * 任务从开始到完成的实际执行时长
     */
    private long executionTime;

    /**
     * 错误消息列表
     * 执行过程中产生的所有错误消息，
     * 用于根因分析和经验教训提取
     */
    private List<String> errorMessages;

    /**
     * 默认构造函数
     */
    public ReviewContext() {
        this.errorMessages = new ArrayList<>();
    }

    /**
     * 全参数构造函数
     *
     * @param taskId         任务ID
     * @param executionResult 执行结果
     * @param executionTime  执行时长（毫秒）
     * @param errorMessages  错误消息列表
     */
    public ReviewContext(String taskId,
                         String executionResult,
                         long executionTime,
                         List<String> errorMessages) {
        this.taskId = taskId;
        this.executionResult = executionResult;
        this.executionTime = executionTime;
        this.errorMessages = errorMessages != null ? new ArrayList<>(errorMessages) : new ArrayList<>();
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
     * 设置任务ID
     *
     * @param taskId 任务ID
     */
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    /**
     * 获取执行结果
     *
     * @return 执行结果
     */
    public String getExecutionResult() {
        return executionResult;
    }

    /**
     * 设置执行结果
     *
     * @param executionResult 执行结果
     */
    public void setExecutionResult(String executionResult) {
        this.executionResult = executionResult;
    }

    /**
     * 获取执行时长
     *
     * @return 执行时长（毫秒）
     */
    public long getExecutionTime() {
        return executionTime;
    }

    /**
     * 设置执行时长
     *
     * @param executionTime 执行时长（毫秒）
     */
    public void setExecutionTime(long executionTime) {
        this.executionTime = executionTime;
    }

    /**
     * 获取错误消息列表（不可变视图）
     *
     * @return 错误消息列表的不可变视图
     */
    public List<String> getErrorMessages() {
        return Collections.unmodifiableList(errorMessages);
    }

    /**
     * 设置错误消息列表
     *
     * @param errorMessages 错误消息列表
     */
    public void setErrorMessages(List<String> errorMessages) {
        this.errorMessages = errorMessages != null ? new ArrayList<>(errorMessages) : new ArrayList<>();
    }

    /**
     * 添加单条错误消息
     *
     * @param errorMessage 错误消息
     */
    public void addErrorMessage(String errorMessage) {
        if (errorMessage != null && !errorMessage.isEmpty()) {
            this.errorMessages.add(errorMessage);
        }
    }

    /**
     * 判断任务是否执行成功
     *
     * @return 如果执行结果为 SUCCESS 则返回 true
     */
    public boolean isSuccess() {
        return "SUCCESS".equalsIgnoreCase(executionResult);
    }

    /**
     * 判断任务是否部分成功
     *
     * @return 如果执行结果为 PARTIAL_SUCCESS 则返回 true
     */
    public boolean isPartialSuccess() {
        return "PARTIAL_SUCCESS".equalsIgnoreCase(executionResult);
    }

    /**
     * 判断任务是否执行失败
     *
     * @return 如果执行结果为 FAILURE 则返回 true
     */
    public boolean isFailure() {
        return "FAILURE".equalsIgnoreCase(executionResult);
    }

    /**
     * 判断是否存在错误消息
     *
     * @return 如果存在错误消息则返回 true
     */
    public boolean hasErrors() {
        return !errorMessages.isEmpty();
    }

    /**
     * 获取错误消息数量
     *
     * @return 错误消息数量
     */
    public int getErrorCount() {
        return errorMessages.size();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ReviewContext that = (ReviewContext) o;
        return executionTime == that.executionTime
                && Objects.equals(taskId, that.taskId)
                && Objects.equals(executionResult, that.executionResult)
                && Objects.equals(errorMessages, that.errorMessages);
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskId, executionResult, executionTime, errorMessages);
    }

    @Override
    public String toString() {
        return "ReviewContext{" +
                "taskId='" + taskId + '\'' +
                ", executionResult='" + executionResult + '\'' +
                ", executionTime=" + executionTime +
                ", errorCount=" + errorMessages.size() +
                '}';
    }
}
