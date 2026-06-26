package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.EventListener;
import com.weiransoft.woagent.core.event.WorkflowEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流执行历史管理器
 * 管理工作流执行的历史记录
 */
@Component
public class WorkflowExecutionHistory {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowExecutionHistory.class);

    /**
     * 执行历史存储
     */
    private final Map<String, WorkflowExecutionRecord> executionHistory = new ConcurrentHashMap<>();

    private final EventBus eventBus;

    /**
     * 构造函数，通过构造器注入依赖
     * @param eventBus 事件总线
     */
    public WorkflowExecutionHistory(EventBus eventBus) {
        this.eventBus = eventBus;
        init();
    }

    /**
     * 初始化方法
     */
    public void init() {
        // 创建并注册事件监听器
        EventListener listener = new EventListener(
            "workflow-execution-history",
            "workflow_event",
            event -> event instanceof WorkflowEvent,
            event -> {
                if (event instanceof WorkflowEvent workflowEvent) {
                    handleWorkflowEvent(workflowEvent);
                }
                return reactor.core.publisher.Mono.just(true);
            }
        );
        
        eventBus.addListener(listener).subscribe(
            result -> logger.info("工作流执行历史管理器事件监听器注册成功: {}", result),
            error -> logger.error("工作流执行历史管理器事件监听器注册失败: {}", error.getMessage())
        );
        
        logger.info("工作流执行历史管理器初始化完成");
    }

    /**
     * 记录工作流执行
     * @param execution 工作流执行实例
     */
    public void recordExecution(WorkflowExecution execution) {
        WorkflowExecutionRecord record = new WorkflowExecutionRecord(execution);
        executionHistory.put(execution.getExecutionId(), record);
        logger.info("记录工作流执行: {}", execution.getExecutionId());
    }

    /**
     * 获取执行记录
     * @param executionId 执行ID
     * @return 执行记录
     */
    public WorkflowExecutionRecord getExecutionRecord(String executionId) {
        return executionHistory.get(executionId);
    }

    /**
     * 获取所有执行记录
     * @return 执行记录列表
     */
    public List<WorkflowExecutionRecord> getAllExecutionRecords() {
        return new ArrayList<>(executionHistory.values());
    }

    /**
     * 根据工作流ID获取执行记录
     * @param workflowId 工作流ID
     * @return 执行记录列表
     */
    public List<WorkflowExecutionRecord> getExecutionRecordsByWorkflowId(String workflowId) {
        List<WorkflowExecutionRecord> records = new ArrayList<>();
        for (WorkflowExecutionRecord record : executionHistory.values()) {
            if (workflowId.equals(record.getWorkflowId())) {
                records.add(record);
            }
        }
        return records;
    }

    /**
     * 获取最近的执行记录
     * @param limit 限制数量
     * @return 执行记录列表
     */
    public List<WorkflowExecutionRecord> getRecentExecutionRecords(int limit) {
        List<WorkflowExecutionRecord> records = new ArrayList<>(executionHistory.values());
        // 按创建时间降序排序
        records.sort((r1, r2) -> Long.compare(r2.getCreatedAt(), r1.getCreatedAt()));
        // 限制返回数量
        return records.subList(0, Math.min(limit, records.size()));
    }

    /**
     * 清理过期的执行记录
     * @param maxAge 最大保留时间（毫秒）
     * @return 清理的记录数量
     */
    public int cleanupOldRecords(long maxAge) {
        long cutoffTime = System.currentTimeMillis() - maxAge;
        int cleanedCount = 0;
        Iterator<Map.Entry<String, WorkflowExecutionRecord>> iterator = executionHistory.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, WorkflowExecutionRecord> entry = iterator.next();
            if (entry.getValue().getCreatedAt() < cutoffTime) {
                iterator.remove();
                cleanedCount++;
            }
        }
        if (cleanedCount > 0) {
            logger.info("清理了 {} 条过期的工作流执行记录", cleanedCount);
        }
        return cleanedCount;
    }

    /**
     * 处理工作流事件
     * @param workflowEvent 工作流事件
     */
    private void handleWorkflowEvent(WorkflowEvent workflowEvent) {
        String executionId = workflowEvent.getExecutionId();
        WorkflowExecutionRecord record = executionHistory.get(executionId);
        if (record != null) {
            switch (workflowEvent.getType()) {
                case WorkflowEvent.TYPE_WORKFLOW_COMPLETED:
                    record.setStatus(WorkflowExecution.Status.COMPLETED);
                    record.setCompletedAt(System.currentTimeMillis());
                    break;
                case WorkflowEvent.TYPE_WORKFLOW_FAILED:
                    record.setStatus(WorkflowExecution.Status.FAILED);
                    record.setCompletedAt(System.currentTimeMillis());
                    break;
                case WorkflowEvent.TYPE_WORKFLOW_PAUSED:
                    record.setStatus(WorkflowExecution.Status.PAUSED);
                    break;
                case WorkflowEvent.TYPE_WORKFLOW_RESUMED:
                    record.setStatus(WorkflowExecution.Status.RUNNING);
                    break;
                case WorkflowEvent.TYPE_WORKFLOW_STOPPED:
                    record.setStatus(WorkflowExecution.Status.STOPPED);
                    record.setCompletedAt(System.currentTimeMillis());
                    break;
                case WorkflowEvent.TYPE_NODE_EXECUTED:
                    record.setLastExecutedNode(workflowEvent.getNodeId());
                    record.setLastExecutedAt(System.currentTimeMillis());
                    break;
                case WorkflowEvent.TYPE_NODE_FAILED:
                    record.setLastError(workflowEvent.getData().toString());
                    break;
            }
            logger.debug("更新工作流执行记录: {} 状态为 {}", executionId, record.getStatus());
        }
    }

    /**
     * 工作流执行记录
     */
    public static class WorkflowExecutionRecord {

        private final String executionId;
        private final String workflowId;
        private final String workflowName;
        private WorkflowExecution.Status status;
        private final long createdAt;
        private long startedAt;
        private long completedAt;
        private final Map<String, Object> context;
        private final Map<String, Object> nodeResults;
        private final Map<String, String> errors;
        private final List<NodeExecution> nodeExecutions;

        /**
         * 构造方法
         * @param execution 工作流执行实例
         */
        public WorkflowExecutionRecord(WorkflowExecution execution) {
            this.executionId = execution.getExecutionId();
            this.workflowId = execution.getWorkflow().getWorkflowId();
            this.workflowName = execution.getWorkflow().getName();
            this.status = execution.getStatus();
            this.createdAt = execution.getCreatedAt();
            this.startedAt = execution.getStartedAt();
            this.completedAt = execution.getCompletedAt();
            this.context = new HashMap<>(execution.getContext());
            this.nodeResults = new HashMap<>(execution.getNodeResults());
            this.errors = new HashMap<>(execution.getErrors());
            this.nodeExecutions = new ArrayList<>();
        }

        /**
         * 添加节点执行记录
         * @param nodeId 节点ID
         * @param result 执行结果
         */
        public void addNodeExecution(String nodeId, Object result) {
            nodeExecutions.add(new NodeExecution(nodeId, result, System.currentTimeMillis()));
        }

        /**
         * 添加节点错误记录
         * @param nodeId 节点ID
         * @param error 错误信息
         */
        public void addNodeError(String nodeId, String error) {
            errors.put(nodeId, error);
        }

        // Getters
        public String getExecutionId() { return executionId; }
        public String getWorkflowId() { return workflowId; }
        public String getWorkflowName() { return workflowName; }
        public WorkflowExecution.Status getStatus() { return status; }
        public void setStatus(WorkflowExecution.Status status) { this.status = status; }
        public long getCreatedAt() { return createdAt; }
        public long getStartedAt() { return startedAt; }
        public void setStartedAt(long startedAt) { this.startedAt = startedAt; }
        public long getCompletedAt() { return completedAt; }
        public void setCompletedAt(long completedAt) { this.completedAt = completedAt; }
        
        // Additional setter methods needed for workflow event handling
        public void setLastExecutedNode(String nodeId) {
            // Add node execution record
            addNodeExecution(nodeId, null);
        }
        
        public void setLastExecutedAt(long timestamp) {
            // Set startedAt as the last execution time
            this.startedAt = timestamp;
        }
        
        public void setLastError(String error) {
            // Add generic error (without specific node association)
            errors.put("general", error);
        }
        
        public Map<String, Object> getContext() { return context; }
        public Map<String, Object> getNodeResults() { return nodeResults; }
        public Map<String, String> getErrors() { return errors; }
        public List<NodeExecution> getNodeExecutions() { return nodeExecutions; }

        /**
         * 节点执行记录
         */
        public static class NodeExecution {
            private final String nodeId;
            private final Object result;
            private final long timestamp;

            public NodeExecution(String nodeId, Object result, long timestamp) {
                this.nodeId = nodeId;
                this.result = result;
                this.timestamp = timestamp;
            }

            // Getters
            public String getNodeId() { return nodeId; }
            public Object getResult() { return result; }
            public long getTimestamp() { return timestamp; }
        }
    }
}
