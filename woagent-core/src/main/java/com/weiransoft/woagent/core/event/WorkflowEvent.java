package com.weiransoft.woagent.core.event;

/**
 * 工作流事件
 */
public class WorkflowEvent extends BaseEvent {

    /**
     * 工作流事件类型
     */
    public static final String TYPE_WORKFLOW_STARTED = "workflow.started";
    public static final String TYPE_WORKFLOW_COMPLETED = "workflow.completed";
    public static final String TYPE_WORKFLOW_FAILED = "workflow.failed";
    public static final String TYPE_WORKFLOW_PAUSED = "workflow.paused";
    public static final String TYPE_WORKFLOW_RESUMED = "workflow.resumed";
    public static final String TYPE_WORKFLOW_STOPPED = "workflow.stopped";
    public static final String TYPE_NODE_EXECUTED = "node.executed";
    public static final String TYPE_NODE_FAILED = "node.failed";

    private final String workflowId;
    private final String executionId;
    private final String nodeId;
    private final Object result;

    /**
     * 构造方法
     * @param eventType 事件类型
     * @param source 事件源
     * @param workflowId 工作流ID
     * @param executionId 执行ID
     */
    public WorkflowEvent(String eventType, String source, String workflowId, String executionId) {
        this(eventType, source, workflowId, executionId, null, null);
    }

    /**
     * 构造方法
     * @param eventType 事件类型
     * @param source 事件源
     * @param workflowId 工作流ID
     * @param executionId 执行ID
     * @param nodeId 节点ID
     * @param result 执行结果
     */
    public WorkflowEvent(String eventType, String source, String workflowId, String executionId, String nodeId, Object result) {
        super(eventType, source);
        this.workflowId = workflowId;
        this.executionId = executionId;
        this.nodeId = nodeId;
        this.result = result;
    }

    /**
     * 获取工作流ID
     * @return 工作流ID
     */
    public String getWorkflowId() {
        return workflowId;
    }

    /**
     * 获取执行ID
     * @return 执行ID
     */
    public String getExecutionId() {
        return executionId;
    }

    /**
     * 获取节点ID
     * @return 节点ID
     */
    public String getNodeId() {
        return nodeId;
    }

    /**
     * 获取执行结果
     * @return 执行结果
     */
    public Object getResult() {
        return result;
    }
    
    /**
     * 获取事件类型（兼容性方法）
     * @return 事件类型
     */
    public String getType() {
        return getEventType();
    }
    
    /**
     * 获取数据（兼容性方法）
     * @return 数据
     */
    public Object getData() {
        return getResult();
    }
}
