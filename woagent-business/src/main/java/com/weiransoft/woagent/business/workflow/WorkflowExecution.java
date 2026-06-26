package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.WorkflowEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 工作流执行实例
 */
public class WorkflowExecution {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowExecution.class);

    /**
     * 执行状态
     */
    public enum Status {
        /**
         * 待执行
         */
        PENDING,
        /**
         * 运行中
         */
        RUNNING,
        /**
         * 已暂停
         */
        PAUSED,
        /**
         * 已完成
         */
        COMPLETED,
        /**
         * 已失败
         */
        FAILED,
        /**
         * 已取消
         */
        CANCELLED,
        /**
         * 已停止
         */
        STOPPED
    }

    private final String executionId;
    private final Workflow workflow;
    private final Map<String, Object> context;
    private final Map<String, Object> nodeResults;
    private final Map<String, String> errors;
    private final AtomicReference<Status> status;
    private final long createdAt;
    private long startedAt;
    private long completedAt;
    private String currentNodeId;
    private final EventBus eventBus;
    
    /**
     * 执行历史记录，用于检测循环引用
     */
    private final List<String> executionHistory;
    
    /**
     * 最大执行历史长度，防止无限循环
     */
    private static final int MAX_EXECUTION_HISTORY = 1000;

    /**
     * 构造方法
     * @param executionId 执行 ID
     * @param workflow 工作流
     * @param context 执行上下文
     * @param eventBus 事件总线
     */
    public WorkflowExecution(String executionId, Workflow workflow, Map<String, Object> context, EventBus eventBus) {
        this.executionId = executionId;
        this.workflow = workflow;
        this.context = new ConcurrentHashMap<>(context != null ? context : Map.of());
        this.nodeResults = new ConcurrentHashMap<>();
        this.errors = new ConcurrentHashMap<>();
        this.status = new AtomicReference<>(Status.PENDING);
        this.createdAt = System.currentTimeMillis();
        this.eventBus = eventBus;
        this.executionHistory = new ArrayList<>();
    }

    /**
     * 启动工作流执行
     */
    public void start() {
        status.set(Status.RUNNING);
        startedAt = System.currentTimeMillis();
        
        // 开始执行第一个节点
        startFirstNode();
    }

    /**
     * 开始执行第一个节点
     */
    private void startFirstNode() {
        // 检查状态
        if (status.get() != Status.RUNNING) {
            logger.warn("工作流未处于运行状态，无法启动节点：status={}", status.get());
            return;
        }
        
        // 简单实现：获取第一个节点并执行
        if (!workflow.getNodes().isEmpty()) {
            Map.Entry<String, WorkflowNode> firstNode = workflow.getNodes().entrySet().iterator().next();
            currentNodeId = firstNode.getKey();
            executeNode(currentNodeId);
        } else {
            // 没有节点，直接完成
            logger.info("工作流没有节点，直接完成：executionId={}", executionId);
            complete();
        }
    }

    /**
     * 执行指定节点
     * @param nodeId 节点 ID
     */
    private void executeNode(String nodeId) {
        // 检查状态
        if (status.get() != Status.RUNNING) {
            logger.info("工作流未运行，跳过节点执行：nodeId={}, status={}", nodeId, status.get());
            return;
        }
        
        WorkflowNode node = workflow.getNode(nodeId);
        if (node != null) {
            try {
                logger.debug("开始执行节点：nodeId={}, type={}", nodeId, node.getType());
                
                Object result = node.execute(context);
                nodeResults.put(nodeId, result);
                
                logger.debug("节点执行完成：nodeId={}, result={}", nodeId, result);
                
                // 发布节点执行完成事件
                if (eventBus != null) {
                    eventBus.publish(new WorkflowEvent(
                            WorkflowEvent.TYPE_NODE_EXECUTED,
                            "WorkflowExecution",
                            workflow.getWorkflowId(),
                            executionId,
                            nodeId,
                            result
                    ));
                }
                
                // 节点执行完成，启动下一个步骤（只在运行状态下）
                if (status.get() == Status.RUNNING) {
                    startNextStep(nodeId);
                } else {
                    logger.info("节点执行后工作流状态已变更，不再启动下一步：nodeId={}, status={}", nodeId, status.get());
                }
            } catch (Exception e) {
                logger.error("节点执行失败：nodeId={}, error={}", nodeId, e.getMessage(), e);
                errors.put(nodeId, e.getMessage());
                status.set(Status.FAILED);
                completedAt = System.currentTimeMillis();
                
                // 发布节点执行失败事件
                if (eventBus != null) {
                    eventBus.publish(new WorkflowEvent(
                            WorkflowEvent.TYPE_NODE_FAILED,
                            "WorkflowExecution",
                            workflow.getWorkflowId(),
                            executionId,
                            nodeId,
                            e.getMessage()
                    ));
                    
                    // 发布工作流失败事件
                    eventBus.publish(new WorkflowEvent(
                            WorkflowEvent.TYPE_WORKFLOW_FAILED,
                            "WorkflowExecution",
                            workflow.getWorkflowId(),
                            executionId
                    ));
                }
            }
        } else {
            logger.error("节点不存在：nodeId={}", nodeId);
            errors.put(nodeId, "节点不存在");
            status.set(Status.FAILED);
            completedAt = System.currentTimeMillis();
        }
    }

    /**
     * 启动下一个步骤
     * @param currentNodeId 当前节点 ID
     */
    public void startNextStep(String currentNodeId) {
        // 检查状态
        if (status.get() != Status.RUNNING) {
            logger.warn("工作流未运行，无法启动下一步：status={}", status.get());
            return;
        }
        
        // 检测循环引用（添加执行历史追踪）
        executionHistory.add(currentNodeId);
        if (executionHistory.size() > MAX_EXECUTION_HISTORY) {
            logger.error("检测到可能的无限循环：执行历史超过 {} 个节点，工作流可能存在问题", MAX_EXECUTION_HISTORY);
            errors.put(currentNodeId, "执行历史过长，可能存在循环引用");
            status.set(Status.FAILED);
            completedAt = System.currentTimeMillis();
            return;
        }
        
        // 获取当前节点的执行结果
        Object nodeResult = nodeResults.get(currentNodeId);
        String nextNodeId = null;
        
        // 检查节点执行结果是否是下一个节点 ID
        if (nodeResult instanceof String) {
            nextNodeId = (String) nodeResult;
        } else {
            // 从 edges 中获取下一个节点 ID
            nextNodeId = workflow.getEdges().get(currentNodeId);
        }
        
        // 验证节点存在
        if (nextNodeId != null && !nextNodeId.isEmpty()) {
            // 检查节点是否存在
            if (workflow.getNode(nextNodeId) == null) {
                logger.error("下一个节点不存在：nextNodeId={}", nextNodeId);
                errors.put(currentNodeId, "下一个节点不存在：" + nextNodeId);
                status.set(Status.FAILED);
                completedAt = System.currentTimeMillis();
                return;
            }
            
            // 检查是否形成环路（简单检测）
            if (executionHistory.contains(nextNodeId)) {
                logger.warn("检测到节点循环：{} -> {}", executionHistory, nextNodeId);
                // 允许循环，但继续监控
            }
            
            this.currentNodeId = nextNodeId;
            executeNode(nextNodeId);
        } else {
            // 没有下一个节点，工作流执行完成
            logger.info("工作流执行完成：executionId={}, totalNodes={}", executionId, executionHistory.size());
            complete();
        }
    }

    /**
     * 暂停工作流执行
     */
    public void pause() {
        status.set(Status.PAUSED);
    }

    /**
     * 恢复工作流执行
     */
    public void resume() {
        status.set(Status.RUNNING);
        if (currentNodeId != null) {
            executeNode(currentNodeId);
        }
    }

    /**
     * 停止工作流执行
     */
    public void stop() {
        status.set(Status.CANCELLED);
        completedAt = System.currentTimeMillis();
    }

    /**
     * 完成工作流执行
     */
    public void complete() {
        status.set(Status.COMPLETED);
        completedAt = System.currentTimeMillis();
        
        // 发布工作流完成事件
        if (eventBus != null) {
            eventBus.publish(new WorkflowEvent(
                    WorkflowEvent.TYPE_WORKFLOW_COMPLETED,
                    "WorkflowExecution",
                    workflow.getWorkflowId(),
                    executionId
            ));
        }
    }

    /**
     * 获取执行ID
     * @return 执行ID
     */
    public String getExecutionId() {
        return executionId;
    }

    /**
     * 获取工作流
     * @return 工作流
     */
    public Workflow getWorkflow() {
        return workflow;
    }

    /**
     * 获取执行上下文
     * @return 执行上下文
     */
    public Map<String, Object> getContext() {
        return context;
    }

    /**
     * 获取节点执行结果
     * @return 节点执行结果
     */
    public Map<String, Object> getNodeResults() {
        return nodeResults;
    }

    /**
     * 获取错误信息
     * @return 错误信息
     */
    public Map<String, String> getErrors() {
        return errors;
    }

    /**
     * 获取执行状态
     * @return 执行状态
     */
    public Status getStatus() {
        return status.get();
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取开始时间
     * @return 开始时间
     */
    public long getStartedAt() {
        return startedAt;
    }

    /**
     * 获取完成时间
     * @return 完成时间
     */
    public long getCompletedAt() {
        return completedAt;
    }

    /**
     * 获取当前节点ID
     * @return 当前节点ID
     */
    public String getCurrentNodeId() {
        return currentNodeId;
    }

    /**
     * 检查是否已完成
     * @return 是否已完成
     */
    public boolean isCompleted() {
        Status currentStatus = status.get();
        return currentStatus == Status.COMPLETED || currentStatus == Status.FAILED || currentStatus == Status.CANCELLED;
    }
}
