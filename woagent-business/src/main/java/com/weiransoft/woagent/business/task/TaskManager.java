package com.weiransoft.woagent.business.task;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.business.task.entity.TaskEntity;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.business.task.repository.TaskRepository;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.workflow.template.WorkflowTemplateManager;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.*;

/**
 * 任务管理服务
 * 整合任务计划和任务工作流的功能
 * 支持 BOSS 发布任务和 LLM 自动规划分解任务
 * 所有任务信息存储在数据库中
 */
@Service
@SuppressWarnings("null")
public class TaskManager {

    private static final Logger log = LoggerFactory.getLogger(TaskManager.class);

    private final TaskRepository taskRepository;
    private final WorkflowEngine workflowEngine;
    private final WorkflowTemplateManager workflowTemplateManager;
    private final TaskExecutor taskExecutor;

    // 任务处理状态，使用 Caffeine Cache 替代 ConcurrentHashMap
    private final Cache<String, TaskProcessingStatus> processingStatuses;

    /**
     * 构造函数，通过构造器注入依赖
     * @param taskRepository 任务仓储
     * @param workflowEngine 工作流引擎
     * @param workflowTemplateManager 工作流模板管理器
     * @param taskExecutor 任务执行器
     */
    public TaskManager(TaskRepository taskRepository,
                      WorkflowEngine workflowEngine, WorkflowTemplateManager workflowTemplateManager,
                      TaskExecutor taskExecutor) {
        this.taskRepository = taskRepository;
        this.workflowEngine = workflowEngine;
        this.workflowTemplateManager = workflowTemplateManager;
        this.taskExecutor = taskExecutor;

        // 初始化 Caffeine Cache
        this.processingStatuses = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(Duration.ofHours(24))
            .recordStats()
            .build();
    }

    /**
     * 处理任务
     * 支持 BOSS 发布任务和 LLM 自动规划分解任务
     * @param task 任务对象
     * @param agentId 智能体 ID
     * @param isBossTask 是否是 BOSS 发布的任务
     * @return 处理结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.TASK_CREATE,
            message = "处理任务：#task.title",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<TaskProcessingResult> processTask(Task task, String agentId, boolean isBossTask) {
        log.info("开始处理任务: taskId={}, title={}, agentId={}, isBossTask={}",
                task.getId(), task.getTitle(), agentId, isBossTask);

        // 设置任务处理状态为处理中
        processingStatuses.put(task.getId(), TaskProcessingStatus.PROCESSING);

        // 获取项目名称（优先使用任务中的项目名称）
        String projectName = task.getProjectName() != null ? task.getProjectName() : "default";

        // 异步保存任务到数据库，然后启动工作流
        return Mono.fromRunnable(() -> {
                    try {
                        RetryUtil.executeWithRetry("saveTask-" + task.getId(),
                                () -> saveTaskToDatabase(task, agentId),
                                3, 500);
                    } catch (TaskExecutionException e) {
                        log.error("保存任务到数据库失败: taskId={}, errorCode={}, error={}",
                                task.getId(), e.getErrorCode(), e.getMessage());
                        processingStatuses.put(task.getId(), TaskProcessingStatus.FAILED);
                        throw e;
                    }
                })
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .then(startTaskProcessingWorkflow(task, agentId, isBossTask))
                .flatMap(result -> {
                    // 执行任务
                    return executeTask(task, agentId, projectName)
                            .flatMap(executionResult -> {
                                // 更新任务状态（异步）
                                if (executionResult.isSuccess()) {
                                    task.setStatus(com.weiransoft.woagent.core.collaboration.TaskStatus.COMPLETED);
                                } else {
                                    task.setStatus(com.weiransoft.woagent.core.collaboration.TaskStatus.FAILED);
                                }
                                return Mono.fromRunnable(() -> {
                                            try {
                                                RetryUtil.executeWithRetry("updateTask-" + task.getId(),
                                                        () -> updateTask(task),
                                                        3, 500);
                                            } catch (TaskExecutionException e) {
                                                log.error("更新任务状态失败: taskId={}, errorCode={}, error={}",
                                                        task.getId(), e.getErrorCode(), e.getMessage());
                                            }
                                        })
                                        .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                                        .thenReturn(result);
                            });
                })
                .doOnSuccess(result -> {
                    // 更新任务处理状态为完成
                    processingStatuses.put(task.getId(), TaskProcessingStatus.COMPLETED);
                    log.info("任务处理完成: taskId={}, success={}, message={}",
                            task.getId(), result.isSuccess(), result.getMessage());
                })
                .doOnError(error -> {
                    // 更新任务处理状态为失败
                    processingStatuses.put(task.getId(), TaskProcessingStatus.FAILED);
                    log.error("任务处理失败: taskId={}, agentId={}, isBossTask={}, error={}",
                            task.getId(), agentId, isBossTask,
                            error instanceof TaskExecutionException
                                    ? ((TaskExecutionException) error).getErrorCode() + ": " + error.getMessage()
                                    : error.getMessage());
                });
    }

    /**
     * 启动任务处理工作流
     * @param task 任务对象
     * @param agentId 智能体ID
     * @param isBossTask 是否是 BOSS 发布的任务
     * @return 处理结果
     */
    private Mono<TaskProcessingResult> startTaskProcessingWorkflow(Task task, String agentId, boolean isBossTask) {
        // 获取任务处理工作流模板
        com.weiransoft.woagent.business.workflow.Workflow workflow = workflowTemplateManager.createWorkflow(
                "task_processing_workflow",
                Map.of(
                        "task", task,
                        "agentId", agentId,
                        "isBossTask", isBossTask
                )
        );

        if (workflow == null) {
            return Mono.error(new RuntimeException("任务处理工作流模板不存在"));
        }

        // 启动工作流执行
        return workflowEngine.startWorkflow(workflow, Map.of(
                "task", task,
                "agentId", agentId,
                "isBossTask", isBossTask
        )).flatMap(execution -> {
            // 等待工作流执行完成
            // 实际项目中应该通过事件监听或轮询来获取执行结果
            return Mono.just(new TaskProcessingResult(
                    true,
                    "任务处理成功",
                    task.getId(),
                    Collections.emptyList()
            ));
        });
    }

    /**
     * 保存任务到数据库
     * @param task 任务对象
     * @param creatorId 创建者ID
     */
    @Transactional
    private void saveTaskToDatabase(Task task, String creatorId) {
        TaskEntity entity = convertToEntity(task);
        entity.setCreatorId(creatorId);
        entity.setLastModifiedBy(creatorId);
        taskRepository.save(entity);
    }

    /**
     * 将 Task 对象转换为 TaskEntity
     * @param task 任务对象
     * @return 任务实体
     */
    private TaskEntity convertToEntity(Task task) {
        TaskEntity entity = new TaskEntity();
        entity.setId(task.getId());
        entity.setTitle(task.getTitle());
        entity.setDescription(task.getDescription());
        entity.setStatus(task.getStatus());
        entity.setPriority(task.getBusinessPriorityEnum());
        entity.setType(task.getBusinessTypeEnum());
        entity.setParentTaskId(task.getParentTaskId());
        entity.setSubtasks(task.getSubtasks());
        entity.setDependencies(task.getDependencies());
        entity.setAssigneeType(task.getBusinessAssigneeTypeEnum());
        entity.setAssignees(task.getAssignees());
        entity.setCreatedAt(task.getCreatedAtMillis());
        entity.setUpdatedAt(task.getUpdatedAtMillis());
        
        // 资源更新任务相关字段
        entity.setResourceType(task.getResourceType());
        entity.setResourceId(task.getResourceId());
        entity.setOperationType(task.getOperationType());
        entity.setResourceData(task.getResourceData());
        entity.setChangeDescription(task.getChangeDescription());
        entity.setConflictTaskIds(task.getConflictTaskIds());
        entity.setRelatedTaskIds(task.getRelatedTaskIds());
        entity.setBatchId(task.getBatchId());
        entity.setApprovalRequestId(task.getApprovalRequestId());
        
        // 项目相关字段
        entity.setProjectName(task.getProjectName());
        entity.setFilePath(task.getFilePath());
        
        return entity;
    }

    /**
     * 将 TaskEntity 转换为 Task
     * @param entity 任务实体
     * @return 任务对象
     */
    private Task convertToTask(TaskEntity entity) {
        Task task = new Task(
                entity.getId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getPriority(),
                entity.getType(),
                entity.getParentTaskId(),
                entity.getSubtasks(),
                entity.getDependencies(),
                entity.getAssigneeType(),
                entity.getAssignees()
        );
        
        // 资源更新任务相关字段
        task.setResourceType(entity.getResourceType());
        task.setResourceId(entity.getResourceId());
        task.setOperationType(entity.getOperationType());
        task.setResourceData(entity.getResourceData());
        task.setChangeDescription(entity.getChangeDescription());
        task.setConflictTaskIds(entity.getConflictTaskIds());
        task.setRelatedTaskIds(entity.getRelatedTaskIds());
        task.setBatchId(entity.getBatchId());
        task.setApprovalRequestId(entity.getApprovalRequestId());
        
        // 项目相关字段
        task.setProjectName(entity.getProjectName());
        task.setFilePath(entity.getFilePath());
        
        return task;
    }

    /**
     * 更新任务状态
     * @param taskId 任务ID
     * @param status 新状态
     * @param modifierId 修改者ID
     * @return 更新后的任务
     */
    public Mono<Task> updateTaskStatus(String taskId, TaskStatus status, String modifierId) {
        log.info("更新任务状态: taskId={}, newStatus={}, modifierId={}", taskId, status, modifierId);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("updateTaskStatus-" + taskId, () -> {
                    TaskEntity entity = taskRepository.findById(taskId)
                            .orElseThrow(() -> new TaskExecutionException("TASK_NOT_FOUND",
                                    "任务不存在: " + taskId, taskId, "updateTaskStatus", false));
                    entity.setStatus(status);
                    entity.setUpdatedAt(System.currentTimeMillis());
                    entity.setLastModifiedBy(modifierId);
                    taskRepository.save(entity);
                    log.info("任务状态已更新: taskId={}, status={}", taskId, status);
                    return convertToTask(entity);
                }, 3, 500);
            } catch (TaskExecutionException e) {
                log.error("更新任务状态失败: taskId={}, newStatus={}, errorCode={}, error={}",
                        taskId, status, e.getErrorCode(), e.getMessage());
                throw e;
            } catch (Exception e) {
                log.error("更新任务状态异常: taskId={}, newStatus={}, error={}", taskId, status, e.getMessage());
                throw new TaskExecutionException("TASK_UPDATE_STATUS_ERROR",
                        "更新任务状态失败: " + e.getMessage(), taskId, "updateTaskStatus", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * 分配任务
     * @param taskId 任务ID
     * @param assigneeType 分配类型
     * @param assignees 分配对象
     * @param modifierId 修改者ID
     * @return 分配后的任务
     */
    public Mono<Task> assignTask(String taskId, TaskAssigneeType assigneeType, List<String> assignees, String modifierId) {
        log.info("分配任务: taskId={}, assigneeType={}, assignees={}, modifierId={}",
                taskId, assigneeType, assignees, modifierId);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("assignTask-" + taskId, () -> {
                    TaskEntity entity = taskRepository.findById(taskId)
                            .orElseThrow(() -> new TaskExecutionException("TASK_NOT_FOUND",
                                    "任务不存在: " + taskId, taskId, "assignTask", false));
                    entity.setAssigneeType(assigneeType);
                    entity.setAssignees(assignees);
                    entity.setUpdatedAt(System.currentTimeMillis());
                    entity.setLastModifiedBy(modifierId);
                    taskRepository.save(entity);
                    log.info("任务已分配: taskId={}, assigneeType={}", taskId, assigneeType);
                    return convertToTask(entity);
                }, 3, 500);
            } catch (TaskExecutionException e) {
                log.error("分配任务失败: taskId={}, assigneeType={}, errorCode={}, error={}",
                        taskId, assigneeType, e.getErrorCode(), e.getMessage());
                throw e;
            } catch (Exception e) {
                log.error("分配任务异常: taskId={}, assigneeType={}, error={}", taskId, assigneeType, e.getMessage());
                throw new TaskExecutionException("TASK_ASSIGN_ERROR",
                        "分配任务失败: " + e.getMessage(), taskId, "assignTask", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * 取消任务
     * @param taskId 任务ID
     * @param modifierId 修改者ID
     * @return 取消后的任务
     */
    @Transactional
    public Mono<Task> cancelTask(String taskId, String modifierId) {
        log.info("取消任务: taskId={}, modifierId={}", taskId, modifierId);
        return updateTaskStatus(taskId, TaskStatus.CANCELLED, modifierId)
                .doOnError(error -> log.error("取消任务失败: taskId={}, error={}", taskId,
                        error instanceof TaskExecutionException
                                ? ((TaskExecutionException) error).getErrorCode() + ": " + error.getMessage()
                                : error.getMessage()));
    }

    /**
     * 获取任务
     * @param taskId 任务ID
     * @return 任务
     */
    public Mono<Task> getTask(String taskId) {
        log.debug("获取任务: taskId={}", taskId);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("getTask-" + taskId, () -> {
                    TaskEntity entity = taskRepository.findById(taskId)
                            .orElseThrow(() -> new TaskExecutionException("TASK_NOT_FOUND",
                                    "任务不存在: " + taskId, taskId, "getTask", false));
                    return convertToTask(entity);
                }, 3, 500);
            } catch (TaskExecutionException e) {
                log.error("获取任务失败: taskId={}, errorCode={}, error={}",
                        taskId, e.getErrorCode(), e.getMessage());
                throw e;
            } catch (Exception e) {
                log.error("获取任务异常: taskId={}, error={}", taskId, e.getMessage());
                throw new TaskExecutionException("TASK_GET_ERROR",
                        "获取任务失败: " + e.getMessage(), taskId, "getTask", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * 列出任务
     * @param limit 限制数量
     * @return 任务列表
     */
    public Mono<List<Task>> listTasks(int limit) {
        log.debug("列出任务: limit={}", limit);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("listTasks", () -> {
                    List<TaskEntity> entities = taskRepository.findAll().stream()
                            .limit(limit)
                            .toList();
                    List<Task> tasks = entities.stream()
                            .map(this::convertToTask)
                            .toList();
                    log.debug("列出任务完成: count={}, limit={}", tasks.size(), limit);
                    return tasks;
                }, 3, 500);
            } catch (Exception e) {
                log.error("列出任务异常: limit={}, error={}", limit, e.getMessage());
                throw new TaskExecutionException("TASK_LIST_ERROR",
                        "列出任务失败: " + e.getMessage(), null, "listTasks", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * 列出指定智能体的任务
     * @param agentId 智能体ID
     * @param limit 限制数量
     * @return 任务列表
     */
    public Mono<List<Task>> listAgentTasks(String agentId, int limit) {
        log.debug("列出智能体任务: agentId={}, limit={}", agentId, limit);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("listAgentTasks-" + agentId, () -> {
                    List<TaskEntity> entities = taskRepository.findByAssignee(agentId).stream()
                            .limit(limit)
                            .toList();
                    List<Task> tasks = entities.stream()
                            .map(this::convertToTask)
                            .toList();
                    log.debug("列出智能体任务完成: agentId={}, count={}, limit={}", agentId, tasks.size(), limit);
                    return tasks;
                }, 3, 500);
            } catch (Exception e) {
                log.error("列出智能体任务异常: agentId={}, limit={}, error={}", agentId, limit, e.getMessage());
                throw new TaskExecutionException("TASK_LIST_AGENT_ERROR",
                        "列出智能体任务失败: " + e.getMessage(), null, "listAgentTasks", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }
    
    /**
     * 创建资源更新任务
     * @param taskId 任务ID
     * @param resourceType 资源类型
     * @param resourceId 资源ID
     * @param operationType 操作类型
     * @param resourceData 资源数据
     * @param changeDescription 变更说明
     * @param submitterId 提交者ID
     * @return 创建的任务
     */
    public Mono<Task> createResourceUpdateTask(String taskId, String resourceType, String resourceId,
                                              String operationType, String resourceData,
                                              String changeDescription, String submitterId) {
        log.info("创建资源更新任务: resourceType={}, resourceId={}, operationType={}, submitterId={}",
                resourceType, resourceId, operationType, submitterId);
        String actualTaskId = taskId != null ? taskId
                : "task-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);

        Task task = new Task(
                actualTaskId,
                "资源更新任务: " + resourceType + " - " + operationType,
                changeDescription,
                TaskStatus.PENDING,
                TaskPriority.MEDIUM,
                TaskType.RESOURCE_UPDATE,
                null,
                Collections.emptyList(),
                Collections.emptyList(),
                TaskAssigneeType.UNASSIGNED,
                Collections.emptyList()
        );

        // 设置资源更新任务相关字段
        task.setResourceType(resourceType);
        task.setResourceId(resourceId);
        task.setOperationType(operationType);
        task.setResourceData(resourceData);
        task.setChangeDescription(changeDescription);

        // 保存任务到数据库（带重试）
        try {
            RetryUtil.executeWithRetry("saveResourceUpdateTask-" + actualTaskId,
                    () -> saveTaskToDatabase(task, submitterId),
                    3, 500);
        } catch (TaskExecutionException e) {
            log.error("保存资源更新任务失败: taskId={}, errorCode={}, error={}",
                    actualTaskId, e.getErrorCode(), e.getMessage());
            return Mono.error(e);
        }

        return Mono.just(task);
    }

    /**
     * 批量创建资源更新任务
     * @param tasks 资源更新任务列表
     * @param batchId 批次ID
     * @param submitterId 提交者ID
     * @return 创建的任务列表
     */
    public Mono<List<Task>> createResourceUpdateTasks(List<Task> tasks, String batchId, String submitterId) {
        log.info("批量创建资源更新任务: batchId={}, count={}, submitterId={}", batchId, tasks.size(), submitterId);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("createResourceUpdateTasks-" + batchId, () -> {
                    List<Task> createdTasks = new ArrayList<>();
                    for (Task task : tasks) {
                        task.setBusinessTypeEnum(TaskType.RESOURCE_UPDATE);
                        task.setBatchId(batchId);
                        saveTaskToDatabase(task, submitterId);
                        createdTasks.add(task);
                    }
                    log.info("批量创建资源更新任务完成: batchId={}, createdCount={}", batchId, createdTasks.size());
                    return createdTasks;
                }, 3, 500);
            } catch (Exception e) {
                log.error("批量创建资源更新任务异常: batchId={}, count={}, error={}",
                        batchId, tasks.size(), e.getMessage());
                throw new TaskExecutionException("TASK_BATCH_CREATE_ERROR",
                        "批量创建资源更新任务失败: " + e.getMessage(), null, "createResourceUpdateTasks", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * 关联审批请求ID
     * @param taskId 任务ID
     * @param approvalRequestId 审批请求ID
     * @param modifierId 修改者ID
     * @return 关联后的任务
     */
    public Mono<Task> linkApprovalRequest(String taskId, String approvalRequestId, String modifierId) {
        log.info("关联审批请求: taskId={}, approvalRequestId={}, modifierId={}",
                taskId, approvalRequestId, modifierId);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("linkApprovalRequest-" + taskId, () -> {
                    TaskEntity entity = taskRepository.findById(taskId)
                            .orElseThrow(() -> new TaskExecutionException("TASK_NOT_FOUND",
                                    "任务不存在: " + taskId, taskId, "linkApprovalRequest", false));
                    entity.setApprovalRequestId(approvalRequestId);
                    entity.setUpdatedAt(System.currentTimeMillis());
                    entity.setLastModifiedBy(modifierId);
                    taskRepository.save(entity);
                    log.info("审批请求已关联: taskId={}, approvalRequestId={}", taskId, approvalRequestId);
                    return convertToTask(entity);
                }, 3, 500);
            } catch (TaskExecutionException e) {
                log.error("关联审批请求失败: taskId={}, errorCode={}, error={}",
                        taskId, e.getErrorCode(), e.getMessage());
                throw e;
            } catch (Exception e) {
                log.error("关联审批请求异常: taskId={}, error={}", taskId, e.getMessage());
                throw new TaskExecutionException("TASK_LINK_APPROVAL_ERROR",
                        "关联审批请求失败: " + e.getMessage(), taskId, "linkApprovalRequest", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * 标记任务为冲突
     * @param taskId 任务ID
     * @param conflictTaskIds 冲突任务ID列表
     * @param modifierId 修改者ID
     * @return 标记后的任务
     */
    public Mono<Task> markTaskAsConflict(String taskId, String conflictTaskIds, String modifierId) {
        log.info("标记任务冲突: taskId={}, conflictTaskIds={}, modifierId={}",
                taskId, conflictTaskIds, modifierId);
        return Mono.fromCallable(() -> {
            try {
                return RetryUtil.executeWithRetry("markTaskAsConflict-" + taskId, () -> {
                    TaskEntity entity = taskRepository.findById(taskId)
                            .orElseThrow(() -> new TaskExecutionException("TASK_NOT_FOUND",
                                    "任务不存在: " + taskId, taskId, "markTaskAsConflict", false));
                    entity.setConflictTaskIds(conflictTaskIds);
                    entity.setStatus(TaskStatus.BLOCKED);
                    entity.setUpdatedAt(System.currentTimeMillis());
                    entity.setLastModifiedBy(modifierId);
                    taskRepository.save(entity);
                    log.info("任务已标记为冲突: taskId={}, newStatus=BLOCKED", taskId);
                    return convertToTask(entity);
                }, 3, 500);
            } catch (TaskExecutionException e) {
                log.error("标记任务冲突失败: taskId={}, errorCode={}, error={}",
                        taskId, e.getErrorCode(), e.getMessage());
                throw e;
            } catch (Exception e) {
                log.error("标记任务冲突异常: taskId={}, error={}", taskId, e.getMessage());
                throw new TaskExecutionException("TASK_MARK_CONFLICT_ERROR",
                        "标记任务冲突失败: " + e.getMessage(), taskId, "markTaskAsConflict", e);
            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }
    
    /**
     * 保存任务
     * @param task 任务对象
     */
    public void saveTask(Task task) {
        String modifierId = task.getAssignees() != null && !task.getAssignees().isEmpty()
                ? task.getAssignees().get(0) : "system";
        log.debug("保存任务: taskId={}, title={}", task.getId(), task.getTitle());
        try {
            RetryUtil.executeWithRetry("saveTask-" + task.getId(),
                    () -> saveTaskToDatabase(task, modifierId),
                    3, 500);
        } catch (TaskExecutionException e) {
            log.error("保存任务失败: taskId={}, errorCode={}, error={}",
                    task.getId(), e.getErrorCode(), e.getMessage());
            throw e;
        }
    }

    /**
     * 批量保存任务
     * @param tasks 任务列表
     */
    public void saveTasks(List<Task> tasks) {
        log.info("批量保存任务: count={}", tasks.size());
        for (int i = 0; i < tasks.size(); i++) {
            Task task = tasks.get(i);
            try {
                saveTask(task);
            } catch (TaskExecutionException e) {
                log.error("批量保存任务中单个任务失败: taskId={}, index={}/{}, errorCode={}, error={}",
                        task.getId(), i + 1, tasks.size(), e.getErrorCode(), e.getMessage());
                throw e;
            }
        }
        log.info("批量保存任务完成: count={}", tasks.size());
    }

    /**
     * 更新任务
     * @param task 任务对象
     */
    public void updateTask(Task task) {
        String modifierId = task.getAssignees() != null && !task.getAssignees().isEmpty()
                ? task.getAssignees().get(0) : "system";
        log.debug("更新任务: taskId={}, title={}, status={}", task.getId(), task.getTitle(), task.getStatus());
        try {
            RetryUtil.executeWithRetry("updateTask-" + task.getId(),
                    () -> saveTaskToDatabase(task, modifierId),
                    3, 500);
        } catch (TaskExecutionException e) {
            log.error("更新任务失败: taskId={}, errorCode={}, error={}",
                    task.getId(), e.getErrorCode(), e.getMessage());
            throw e;
        }
    }

    /**
     * 执行任务
     * @param task 任务对象
     * @param agentId 智能体ID
     * @param projectName 项目名称
     * @return 执行结果
     */
    public Mono<TaskExecutionResult> executeTask(Task task, String agentId, String projectName) {
        log.info("执行任务: taskId={}, agentId={}, projectName={}", task.getId(), agentId, projectName);
        return taskExecutor.executeTask(task, projectName, agentId)
                .doOnError(error -> log.error("执行任务失败: taskId={}, agentId={}, projectName={}, error={}",
                        task.getId(), agentId, projectName,
                        error instanceof TaskExecutionException
                                ? ((TaskExecutionException) error).getErrorCode() + ": " + error.getMessage()
                                : error.getMessage()));
    }

    /**
     * 任务处理状态枚举
     */
    public enum TaskProcessingStatus {
        PROCESSING,
        COMPLETED,
        FAILED
    }

    /**
     * 任务处理结果
     */
    public static class TaskProcessingResult {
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

        // Getters and setters
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public List<String> getSubtaskIds() { return subtaskIds; }
        public void setSubtaskIds(List<String> subtaskIds) { this.subtaskIds = subtaskIds; }
    }
}
