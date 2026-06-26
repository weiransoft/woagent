package com.weiransoft.woagent.business.workflow;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流执行结果
 */
public class WorkflowExecutionResult {

    private final String executionId;
    private final String workflowId;
    private final Map<String, Object> nodeResults;
    private final Map<String, String> errors;
    private final long startTime;
    private long endTime;
    private boolean completed;
    private boolean cancelled;

    /**
     * 构造方法
     * @param executionId 执行ID
     * @param workflowId 工作流ID
     */
    public WorkflowExecutionResult(String executionId, String workflowId) {
        this.executionId = executionId;
        this.workflowId = workflowId;
        this.nodeResults = new ConcurrentHashMap<>();
        this.errors = new ConcurrentHashMap<>();
        this.startTime = System.currentTimeMillis();
        this.endTime = 0;
        this.completed = false;
        this.cancelled = false;
    }

    /**
     * 获取执行ID
     * @return 执行ID
     */
    public String getExecutionId() {
        return executionId;
    }

    /**
     * 获取工作流ID
     * @return 工作流ID
     */
    public String getWorkflowId() {
        return workflowId;
    }

    /**
     * 获取节点结果
     * @param nodeId 节点ID
     * @return 节点结果
     */
    public Object getNodeResult(String nodeId) {
        return nodeResults.get(nodeId);
    }

    /**
     * 添加节点结果
     * @param nodeId 节点ID
     * @param result 结果
     */
    public void addNodeResult(String nodeId, Object result) {
        nodeResults.put(nodeId, result);
    }

    /**
     * 获取所有节点结果
     * @return 节点结果映射
     */
    public Map<String, Object> getNodeResults() {
        return nodeResults;
    }

    /**
     * 获取错误
     * @param nodeId 节点ID
     * @return 错误消息
     */
    public String getError(String nodeId) {
        return errors.get(nodeId);
    }

    /**
     * 添加错误
     * @param nodeId 节点ID
     * @param errorMessage 错误消息
     */
    public void addError(String nodeId, String errorMessage) {
        errors.put(nodeId, errorMessage);
    }

    /**
     * 获取所有错误
     * @return 错误映射
     */
    public Map<String, String> getErrors() {
        return errors;
    }

    /**
     * 是否有错误
     * @return 是否有错误
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /**
     * 获取开始时间
     * @return 开始时间
     */
    public long getStartTime() {
        return startTime;
    }

    /**
     * 获取结束时间
     * @return 结束时间
     */
    public long getEndTime() {
        return endTime;
    }

    /**
     * 获取执行时长（毫秒）
     * @return 执行时长
     */
    public long getDuration() {
        if (endTime == 0) {
            return System.currentTimeMillis() - startTime;
        }
        return endTime - startTime;
    }

    /**
     * 是否完成
     * @return 是否完成
     */
    public boolean isCompleted() {
        return completed;
    }

    /**
     * 是否取消
     * @return 是否取消
     */
    public boolean isCancelled() {
        return cancelled;
    }

    /**
     * 是否正在执行
     * @return 是否正在执行
     */
    public boolean isRunning() {
        return !completed && !cancelled;
    }

    /**
     * 完成执行
     */
    public void complete() {
        this.completed = true;
        this.endTime = System.currentTimeMillis();
    }

    /**
     * 取消执行
     */
    public void cancel() {
        this.cancelled = true;
        this.endTime = System.currentTimeMillis();
    }

    /**
     * 获取执行状态
     * @return 执行状态
     */
    public String getStatus() {
        if (cancelled) {
            return "CANCELLED";
        } else if (completed) {
            return hasErrors() ? "COMPLETED_WITH_ERRORS" : "COMPLETED";
        } else {
            return "RUNNING";
        }
    }
}
