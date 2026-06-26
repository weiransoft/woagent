package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.core.entity.WorkflowEntity;
import com.weiransoft.woagent.core.repository.WorkflowJpaRepository;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流管理器
 * 支持内存缓存和数据库持久化
 */
@Component
public class WorkflowManager {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowManager.class);

    private final Map<String, Workflow> workflows;
    private WorkflowJpaRepository workflowJpaRepository;
    private TransactionTemplate transactionTemplate;
    private WorkflowEngine workflowEngine;

    /**
     * 无参构造方法，用于 Spring 自动注入
     */
    public WorkflowManager() {
        this.workflows = new ConcurrentHashMap<>();
    }

    /**
     * 设置工作流引擎
     * 用于解决循环依赖
     * @param workflowEngine 工作流引擎
     */
    @Autowired
    public void setWorkflowEngine(WorkflowEngine workflowEngine) {
        this.workflowEngine = workflowEngine;
    }

    /**
     * 设置工作流 JPA 仓储
     * @param workflowJpaRepository 工作流 JPA 仓储
     */
    @Autowired
    public void setWorkflowJpaRepository(WorkflowJpaRepository workflowJpaRepository) {
        this.workflowJpaRepository = workflowJpaRepository;
    }

    /**
     * 设置事务模板
     * @param transactionTemplate 事务模板
     */
    @Autowired
    public void setTransactionTemplate(TransactionTemplate transactionTemplate) {
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * 创建工作流
     * 同时保存到内存和数据库
     *
     * @param workflowId 工作流ID
     * @param name 工作流名称
     * @param description 工作流描述
     * @return 工作流
     */
    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_START,
            message = "创建工作流: #workflowId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "workflow-manager"
    )
    public Mono<Workflow> createWorkflow(String workflowId, String name, String description) {
        return Mono.fromCallable(() -> {
            // 创建内存中的工作流对象
            Workflow workflow = new Workflow(workflowId, name, description);
            workflows.put(workflowId, workflow);
            
            // 在事务中持久化到数据库
            transactionTemplate.executeWithoutResult(status -> {
                WorkflowEntity entity = WorkflowEntity.create(workflowId, name, description);
                entity.setStatus("PENDING");
                workflowJpaRepository.save(entity);
            });
            
            return workflow;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取工作流
     * 优先从内存获取，如果没有则从数据库加载
     * @param workflowId 工作流ID
     * @return 工作流
     */
    public Mono<Workflow> getWorkflow(String workflowId) {
        // 先从内存获取
        Workflow workflow = workflows.get(workflowId);
        if (workflow != null) {
            return Mono.just(workflow);
        }
        
        // 从数据库加载
        return Mono.fromCallable(() -> {
            return workflowJpaRepository.findById(workflowId);
        })
        .subscribeOn(Schedulers.boundedElastic())
        .flatMap(optionalEntity -> {
            if (optionalEntity.isPresent()) {
                WorkflowEntity entity = optionalEntity.get();
                Workflow wf = new Workflow(entity.getWorkflowId(), entity.getName(), entity.getDescription());
                workflows.put(workflowId, wf);
                return Mono.just(wf);
            }
            return Mono.empty();
        });
    }

    /**
     * 删除工作流
     * 同时从内存和数据库删除
     *
     * @param workflowId 工作流ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_COMPLETE,
            message = "删除工作流: #workflowId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "workflow-manager"
    )
    public Mono<Boolean> removeWorkflow(String workflowId) {
        logger.info("开始删除工作流: {}", workflowId);
        
        return Mono.fromCallable(() -> {
            try {
                // 从内存中删除
                Workflow removed = workflows.remove(workflowId);
                logger.debug("从内存中删除工作流: {}, 结果: {}", workflowId, removed != null);
                
                // 在事务中删除数据库记录
                transactionTemplate.executeWithoutResult(status -> {
                    try {
                        workflowJpaRepository.deleteById(workflowId);
                        logger.debug("从数据库中删除工作流: {}", workflowId);
                    } catch (Exception e) {
                        logger.error("从数据库删除工作流失败: {}", workflowId, e);
                        status.setRollbackOnly();
                        throw e;
                    }
                });
                
                logger.info("工作流删除成功: {}", workflowId);
                return true;
            } catch (Exception e) {
                logger.error("删除工作流失败: {}", workflowId, e);
                throw new RuntimeException("删除工作流失败: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取所有工作流
     * 合并内存和数据库中的工作流
     * @return 工作流映射
     */
    public Mono<Map<String, Workflow>> getAllWorkflows() {
        return Mono.fromCallable(() -> {
            Map<String, Workflow> allWorkflows = new HashMap<>(workflows);
            
            // 从数据库加载所有工作流
            workflowJpaRepository.findAll().forEach(entity -> {
                if (!allWorkflows.containsKey(entity.getWorkflowId())) {
                    Workflow wf = new Workflow(entity.getWorkflowId(), entity.getName(), entity.getDescription());
                    allWorkflows.put(entity.getWorkflowId(), wf);
                }
            });
            
            return allWorkflows;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 检查工作流是否存在
     * @param workflowId 工作流ID
     * @return 是否存在
     */
    public Mono<Boolean> exists(String workflowId) {
        if (workflows.containsKey(workflowId)) {
            return Mono.just(true);
        }
        
        return Mono.fromCallable(() -> workflowJpaRepository.existsById(workflowId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 更新工作流
     * 同时更新内存和数据库
     * @param workflow 工作流
     * @return 是否成功
     */
    public Mono<Boolean> updateWorkflow(Workflow workflow) {
        return Mono.fromCallable(() -> {
            workflows.put(workflow.getWorkflowId(), workflow);
            
            // 在事务中更新数据库
            transactionTemplate.executeWithoutResult(status -> {
                workflowJpaRepository.findById(workflow.getWorkflowId()).ifPresent(entity -> {
                    entity.setName(workflow.getName());
                    entity.setDescription(workflow.getDescription());
                    entity.setUpdatedAt(Instant.now());
                    workflowJpaRepository.save(entity);
                });
            });
            
            return true;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 执行工作流
     *
     * @param workflowId 工作流ID
     * @param context 执行上下文
     * @return 执行实例
     */
    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_START,
            message = "执行工作流: #workflowId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "workflow-manager"
    )
    public Mono<WorkflowExecution> executeWorkflow(String workflowId, Map<String, Object> context) {
        return getWorkflow(workflowId)
                .flatMap(workflow -> workflowEngine.startWorkflow(workflow, context));
    }

    /**
     * 暂停工作流执行
     *
     * @param executionId 执行ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_PAUSE,
            message = "暂停工作流执行: #executionId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "workflow-manager"
    )
    public Mono<Boolean> pauseWorkflow(String executionId) {
        return workflowEngine.pauseWorkflow(executionId);
    }

    /**
     * 恢复工作流执行
     *
     * @param executionId 执行ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_RESUME,
            message = "恢复工作流执行: #executionId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "workflow-manager"
    )
    public Mono<Boolean> resumeWorkflow(String executionId) {
        return workflowEngine.resumeWorkflow(executionId);
    }

    /**
     * 停止工作流执行
     *
     * @param executionId 执行ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.WORKFLOW_CANCEL,
            message = "停止工作流执行: #executionId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "workflow-manager"
    )
    public Mono<Boolean> stopWorkflow(String executionId) {
        return workflowEngine.stopWorkflow(executionId);
    }

    /**
     * 获取工作流执行实例
     * @param executionId 执行ID
     * @return 执行实例
     */
    public Mono<WorkflowExecution> getExecution(String executionId) {
        return workflowEngine.getExecution(executionId);
    }
}
