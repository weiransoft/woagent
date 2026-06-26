package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.WorkflowEvent;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 工作流引擎，负责管理工作流的执行
 */
@Component
public class WorkflowEngine {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowEngine.class);

    private final Map<String, WorkflowExecution> executions;
    private final AtomicBoolean running;
    private final EventBus eventBus;
    private final WorkflowExecutionHistory executionHistory;

    /**
     * 构造方法，通过构造器注入依赖
     * @param eventBus 事件总线
     * @param executionHistory 工作流执行历史
     */
    public WorkflowEngine(EventBus eventBus, WorkflowExecutionHistory executionHistory) {
        this.executions = new ConcurrentHashMap<>();
        this.running = new AtomicBoolean(true);
        this.eventBus = eventBus;
        this.executionHistory = executionHistory;
    }

    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_START,
            message = "启动工作流：#workflow.workflowId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<WorkflowExecution> startWorkflow(Workflow workflow, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            // 验证工作流定义
            if (workflow == null) {
                logger.error("工作流定义为 null");
                throw new IllegalArgumentException("工作流定义不能为空");
            }
            
            if (workflow.getNodes() == null || workflow.getNodes().isEmpty()) {
                logger.error("工作流没有节点：workflowId={}", workflow.getWorkflowId());
                throw new IllegalArgumentException("工作流必须至少包含一个节点");
            }
            
            // 检查是否已存在运行中的执行（幂等性检查）
            boolean hasRunningExecution = executions.values().stream()
                    .anyMatch(e -> e.getWorkflow().getWorkflowId().equals(workflow.getWorkflowId())
                            && e.getStatus() == WorkflowExecution.Status.RUNNING);
            
            if (hasRunningExecution) {
                logger.warn("工作流已在运行中：workflowId={}", workflow.getWorkflowId());
                throw new IllegalStateException("工作流已在运行中，无法重复启动");
            }
            
            String executionId = java.util.UUID.randomUUID().toString();
            WorkflowExecution execution = new WorkflowExecution(executionId, workflow, context, eventBus);
            executions.put(executionId, execution);
            
            logger.info("启动工作流：workflowId={}, executionId={}", workflow.getWorkflowId(), executionId);
            
            // 记录工作流执行到历史
            executionHistory.recordExecution(execution);
            
            // 发布工作流启动事件
            eventBus.publish(new WorkflowEvent(
                    WorkflowEvent.TYPE_WORKFLOW_STARTED,
                    "WorkflowEngine",
                    workflow.getWorkflowId(),
                    executionId
            ));
            
            // 启动工作流执行
            execution.start();
            
            return execution;
        }).onErrorResume(e -> {
            logger.error("启动工作流失败：{}", e.getMessage(), e);
            return Mono.error(e);
        });
    }

    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_PAUSE,
            message = "暂停工作流：#executionId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> pauseWorkflow(String executionId) {
        WorkflowExecution execution = executions.get(executionId);
        if (execution != null && execution.getStatus() == WorkflowExecution.Status.RUNNING) {
            execution.pause();
            
            // 发布工作流暂停事件
            eventBus.publish(new WorkflowEvent(
                    WorkflowEvent.TYPE_WORKFLOW_PAUSED,
                    "WorkflowEngine",
                    execution.getWorkflow().getWorkflowId(),
                    executionId
            ));
            
            return Mono.just(true);
        }
        return Mono.just(false);
    }

    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_RESUME,
            message = "恢复工作流：#executionId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> resumeWorkflow(String executionId) {
        WorkflowExecution execution = executions.get(executionId);
        if (execution != null && execution.getStatus() == WorkflowExecution.Status.PAUSED) {
            execution.resume();
            
            // 发布工作流恢复事件
            eventBus.publish(new WorkflowEvent(
                    WorkflowEvent.TYPE_WORKFLOW_RESUMED,
                    "WorkflowEngine",
                    execution.getWorkflow().getWorkflowId(),
                    executionId
            ));
            
            return Mono.just(true);
        }
        return Mono.just(false);
    }

    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_CANCEL,
            message = "停止工作流：#executionId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> stopWorkflow(String executionId) {
        WorkflowExecution execution = executions.get(executionId);
        if (execution != null && execution.getStatus() != WorkflowExecution.Status.COMPLETED) {
            execution.stop();
            
            // 发布工作流停止事件
            eventBus.publish(new WorkflowEvent(
                    WorkflowEvent.TYPE_WORKFLOW_STOPPED,
                    "WorkflowEngine",
                    execution.getWorkflow().getWorkflowId(),
                    executionId
            ));
            
            executions.remove(executionId);
            return Mono.just(true);
        }
        return Mono.just(false);
    }

    public Mono<WorkflowExecution> getExecution(String executionId) {
        return Mono.justOrEmpty(executions.get(executionId));
    }

    public void autoStartNextStep(String executionId, String currentNodeId) {
        WorkflowExecution execution = executions.get(executionId);
        if (execution != null && execution.getStatus() == WorkflowExecution.Status.RUNNING) {
            execution.startNextStep(currentNodeId);
        }
    }

    public void shutdown() {
        running.set(false);
        executions.values().forEach(execution -> {
            if (execution.getStatus() == WorkflowExecution.Status.RUNNING) {
                execution.stop();
            }
        });
        executions.clear();
    }
}
