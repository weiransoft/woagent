package com.weiransoft.woagent.business.collaboration;

import com.weiransoft.woagent.business.task.Task;
import com.weiransoft.woagent.common.exceptions.BusinessException;
import com.weiransoft.woagent.common.exceptions.ErrorCode;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.business.task.TaskManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 资源更新任务池
 * 管理资源更新任务的提交、执行和状态跟踪
 */
@Component
public class ResourceUpdateTaskPool {

    private static final Logger log = LoggerFactory.getLogger(ResourceUpdateTaskPool.class);

    /**
     * 任务映射，按任务ID索引
     */
    private final Map<String, ResourceUpdateTask> taskMap = new ConcurrentHashMap<>();

    /**
     * 任务统计信息
     */
    private final TaskStatistics statistics = new TaskStatistics();

    /**
     * 批量任务映射，按批次ID索引
     */
    private final Map<String, Set<String>> batchTaskMap = new ConcurrentHashMap<>();

    /**
     * 任务管理器
     */
    private final TaskManager taskManager;

    /**
     * 构造函数，通过构造器注入依赖
     * @param taskManager 任务管理器
     */
    public ResourceUpdateTaskPool(TaskManager taskManager) {
        this.taskManager = taskManager;
    }

    /**
     * 提交单个任务
     * 
     * @param task 资源更新任务
     * @return 提交结果
     */
    public Mono<ResourceUpdateTask> submitTask(ResourceUpdateTask task) {
        return Mono.fromCallable(() -> {
            if (taskMap.containsKey(task.getId())) {
                throw new BusinessException(ErrorCode.TASK_ALREADY_EXISTS, "任务已存在: " + task.getId());
            }

            // 添加到任务池
            taskMap.put(task.getId(), task);
            
            // 更新统计信息
            statistics.incrementSubmittedTasks();
            
            // 保存到TaskManager
            Task taskEntity = convertToTaskEntity(task);
            taskManager.saveTask(taskEntity);
            
            log.info("任务提交成功: taskId={}, resourceType={}, resourceId={}, operationType={}", 
                task.getId(), task.getResourceType(), task.getResourceId(), task.getOperationType());
            
            return task;
        });
    }

    /**
     * 批量提交任务
     * 
     * @param tasks 任务列表
     * @return 提交结果
     */
    public Mono<List<ResourceUpdateTask>> submitTasks(List<ResourceUpdateTask> tasks) {
        return Mono.fromCallable(() -> {
            if (tasks == null || tasks.isEmpty()) {
                throw new BusinessException(ErrorCode.INVALID_PARAMETER, "任务列表不能为空");
            }

            List<ResourceUpdateTask> submittedTasks = new ArrayList<>();
            List<String> taskIds = new ArrayList<>();
            String batchId = "batch_" + System.currentTimeMillis() + "_" + UUID.randomUUID();

            for (ResourceUpdateTask task : tasks) {
                if (taskMap.containsKey(task.getId())) {
                    throw new BusinessException(ErrorCode.TASK_ALREADY_EXISTS, "任务已存在: " + task.getId());
                }

                // 设置批次ID
                task.setBatchId(batchId);
                
                // 添加到任务池
                taskMap.put(task.getId(), task);
                submittedTasks.add(task);
                taskIds.add(task.getId());
                
                // 更新统计信息
                statistics.incrementSubmittedTasks();
            }

            // 添加到批量任务映射
            batchTaskMap.computeIfAbsent(batchId, k -> ConcurrentHashMap.newKeySet())
                .addAll(taskIds);

            // 为每个任务设置关联任务ID
            for (ResourceUpdateTask task : submittedTasks) {
                task.setRelatedTaskIdArray(taskIds.toArray(new String[0]));
            }

            // 批量保存到TaskManager
            List<Task> taskList = submittedTasks.stream()
                .map(this::convertToTaskEntity)
                .collect(Collectors.toList());
            taskManager.saveTasks(taskList);

            log.info("批量任务提交成功: batchId={}, taskCount={}", batchId, tasks.size());
            
            return submittedTasks;
        });
    }

    /**
     * 执行任务
     * 
     * @param taskId 任务ID
     * @return 执行结果
     */
    public Mono<ResourceUpdateTask> executeTask(String taskId) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTask task = taskMap.get(taskId);
            if (task == null) {
                throw new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
            }

            if (!task.isPending()) {
                throw new BusinessException(ErrorCode.TASK_STATUS_INVALID, "任务状态不是待处理: " + task.getStatus());
            }

            // 标记为执行中
            task.markAsExecuting();
            statistics.incrementExecutingTasks();

            try {
                // 这里可以添加实际的执行逻辑
                // 例如调用相应的资源更新服务
                
                // 模拟执行成功
                Thread.sleep(100);
                
                // 标记为已完成
                task.markAsCompleted();
                statistics.decrementExecutingTasks();
                statistics.incrementCompletedTasks();

                // 更新到TaskManager
                Task taskEntity = convertToTaskEntity(task);
                taskManager.updateTask(taskEntity);

                log.info("任务执行成功: taskId={}", taskId);
                return task;
            } catch (Exception e) {
                // 标记为失败
                task.markAsFailed(e.getMessage());
                statistics.decrementExecutingTasks();
                statistics.incrementFailedTasks();

                // 更新到TaskManager
                Task taskEntity = convertToTaskEntity(task);
                taskManager.updateTask(taskEntity);

                log.error("任务执行失败: taskId={}", taskId, e);
                throw e;
            }
        });
    }

    /**
     * 批量执行任务
     * 
     * @param batchId 批次ID
     * @return 执行结果
     */
    public Mono<List<ResourceUpdateTask>> executeBatch(String batchId) {
        return Mono.fromCallable(() -> {
            Set<String> taskIds = batchTaskMap.get(batchId);
            if (taskIds == null || taskIds.isEmpty()) {
                throw new BusinessException(ErrorCode.TASK_NOT_FOUND, "批次不存在或无任务: " + batchId);
            }

            List<ResourceUpdateTask> tasks = new ArrayList<>();
            for (String taskId : taskIds) {
                ResourceUpdateTask task = taskMap.get(taskId);
                if (task != null) {
                    tasks.add(task);
                }
            }

            List<ResourceUpdateTask> executedTasks = new ArrayList<>();
            for (ResourceUpdateTask task : tasks) {
                try {
                    executeTask(task.getId()).block();
                    executedTasks.add(task);
                } catch (Exception e) {
                    log.error("批量执行任务失败: taskId={}", task.getId(), e);
                }
            }

            log.info("批量执行完成: batchId={}, totalTasks={}, executedTasks={}", 
                batchId, tasks.size(), executedTasks.size());
            
            return executedTasks;
        });
    }

    /**
     * 取消任务
     * 
     * @param taskId 任务ID
     * @return 取消结果
     */
    public Mono<ResourceUpdateTask> cancelTask(String taskId) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTask task = taskMap.get(taskId);
            if (task == null) {
                throw new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
            }

            if (task.getStatus() == TaskStatus.COMPLETED) {
                throw new BusinessException(ErrorCode.TASK_STATUS_INVALID, "任务已完成，无法取消");
            }

            // 标记为取消
            task.setStatus(TaskStatus.CANCELLED);

            // 更新到TaskManager
            Task taskEntity = convertToTaskEntity(task);
            taskManager.updateTask(taskEntity);

            log.info("任务取消成功: taskId={}", taskId);
            return task;
        });
    }

    /**
     * 获取任务
     * 
     * @param taskId 任务ID
     * @return 任务
     */
    public Mono<ResourceUpdateTask> getTask(String taskId) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTask task = taskMap.get(taskId);
            if (task == null) {
                throw new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
            }
            return task;
        });
    }

    /**
     * 获取所有任务
     * 
     * @return 任务列表
     */
    public Flux<ResourceUpdateTask> getAllTasks() {
        return Flux.fromIterable(taskMap.values());
    }

    /**
     * 获取待处理任务
     * 
     * @return 待处理任务列表
     */
    public Flux<ResourceUpdateTask> getPendingTasks() {
        return Flux.fromIterable(taskMap.values())
            .filter(ResourceUpdateTask::isPending);
    }

    /**
     * 获取执行中任务
     * 
     * @return 执行中任务列表
     */
    public Flux<ResourceUpdateTask> getExecutingTasks() {
        return Flux.fromIterable(taskMap.values())
            .filter(task -> task.getStatus() == TaskStatus.IN_PROGRESS);
    }

    /**
     * 获取已完成任务
     * 
     * @return 已完成任务列表
     */
    public Flux<ResourceUpdateTask> getCompletedTasks() {
        return Flux.fromIterable(taskMap.values())
            .filter(task -> task.getStatus() == TaskStatus.COMPLETED);
    }

    /**
     * 获取失败任务
     * 
     * @return 失败任务列表
     */
    public Flux<ResourceUpdateTask> getFailedTasks() {
        return Flux.fromIterable(taskMap.values())
            .filter(task -> task.getStatus() == TaskStatus.CANCELLED);
    }

    /**
     * 获取冲突任务
     * 
     * @return 冲突任务列表
     */
    public Flux<ResourceUpdateTask> getConflictTasks() {
        return Flux.fromIterable(taskMap.values())
            .filter(ResourceUpdateTask::hasConflict);
    }

    /**
     * 获取任务统计信息
     * 
     * @return 任务统计信息
     */
    public TaskStatistics getStatistics() {
        return statistics;
    }

    /**
     * 清理已完成的任务
     * 
     * @return 清理的任务数量
     */
    public Mono<Integer> cleanupCompletedTasks() {
        return Mono.fromCallable(() -> {
            List<String> completedTaskIds = taskMap.entrySet().stream()
                .filter(entry -> entry.getValue().getStatus() == TaskStatus.COMPLETED)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

            for (String taskId : completedTaskIds) {
                taskMap.remove(taskId);
            }

            log.info("清理已完成任务: count={}", completedTaskIds.size());
            return completedTaskIds.size();
        });
    }

    /**
     * 标记任务为冲突
     * 
     * @param taskId 任务ID
     * @param conflictTaskIds 冲突任务ID列表
     * @return 标记结果
     */
    public Mono<ResourceUpdateTask> markTaskAsConflict(String taskId, String[] conflictTaskIds) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTask task = taskMap.get(taskId);
            if (task == null) {
                throw new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
            }

            task.markAsConflict(conflictTaskIds);

            // 更新到TaskManager
            Task taskEntity = convertToTaskEntity(task);
            taskManager.updateTask(taskEntity);

            log.info("任务标记为冲突: taskId={}, conflictTaskCount={}", taskId, conflictTaskIds.length);
            return task;
        });
    }

    /**
     * 关联审批请求
     * 
     * @param taskId 任务ID
     * @param approvalRequestId 审批请求ID
     * @return 关联结果
     */
    public Mono<ResourceUpdateTask> linkApprovalRequest(String taskId, String approvalRequestId) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTask task = taskMap.get(taskId);
            if (task == null) {
                throw new BusinessException(ErrorCode.TASK_NOT_FOUND, "任务不存在: " + taskId);
            }

            task.setApprovalRequestId(approvalRequestId);

            // 更新到TaskManager
            Task taskEntity = convertToTaskEntity(task);
            taskManager.updateTask(taskEntity);

            log.info("任务关联审批请求: taskId={}, approvalRequestId={}", taskId, approvalRequestId);
            return task;
        });
    }

    /**
     * 将ResourceUpdateTask转换为Task实体
     * 
     * @param task 资源更新任务
     * @return Task实体
     */
    private Task convertToTaskEntity(ResourceUpdateTask task) {
        // 处理类型转换
        com.weiransoft.woagent.business.task.TaskPriority priority = null;
        if (task.getPriority() != null) {
            priority = com.weiransoft.woagent.business.task.TaskPriority.values()[Math.min(task.getPriority(), com.weiransoft.woagent.business.task.TaskPriority.values().length - 1)];
        }
        
        com.weiransoft.woagent.business.task.TaskType type = null;
        if (task.getType() != null) {
            try {
                type = com.weiransoft.woagent.business.task.TaskType.valueOf(task.getType());
            } catch (Exception e) {
                type = com.weiransoft.woagent.business.task.TaskType.OTHER;
            }
        }
        
        com.weiransoft.woagent.business.task.TaskAssigneeType assigneeType = null;
        if (task.getAssigneeType() != null) {
            try {
                assigneeType = com.weiransoft.woagent.business.task.TaskAssigneeType.valueOf(task.getAssigneeType());
            } catch (Exception e) {
                assigneeType = com.weiransoft.woagent.business.task.TaskAssigneeType.INDIVIDUAL;
            }
        }

        Task taskEntity = new Task(
            task.getId(),
            task.getTitle(),
            task.getDescription(),
            task.getStatus(),
            priority,
            type,
            task.getParentTaskId(),
            task.getSubtasks(),
            task.getDependencies(),
            assigneeType,
            task.getAssignees()
        );

        // 设置资源更新相关字段
        taskEntity.setResourceType(task.getResourceType());
        taskEntity.setResourceId(task.getResourceId());
        taskEntity.setOperationType(task.getOperationType());
        taskEntity.setResourceData(task.getResourceData());
        taskEntity.setChangeDescription(task.getChangeDescription());
        
        // 处理列表到字符串的转换
        if (task.getConflictTaskIds() != null) {
            taskEntity.setConflictTaskIds(String.join(",", task.getConflictTaskIds()));
        }
        if (task.getRelatedTaskIds() != null) {
            taskEntity.setRelatedTaskIds(String.join(",", task.getRelatedTaskIds()));
        }
        
        taskEntity.setBatchId(task.getBatchId());
        taskEntity.setApprovalRequestId(task.getApprovalRequestId());

        return taskEntity;
    }

    /**
     * 任务统计信息
     */
    public static class TaskStatistics {
        private final AtomicInteger submittedTasks = new AtomicInteger(0);
        private final AtomicInteger executingTasks = new AtomicInteger(0);
        private final AtomicInteger completedTasks = new AtomicInteger(0);
        private final AtomicInteger failedTasks = new AtomicInteger(0);

        public int getSubmittedTasks() {
            return submittedTasks.get();
        }

        public int getExecutingTasks() {
            return executingTasks.get();
        }

        public int getCompletedTasks() {
            return completedTasks.get();
        }

        public int getFailedTasks() {
            return failedTasks.get();
        }

        public void incrementSubmittedTasks() {
            submittedTasks.incrementAndGet();
        }

        public void incrementExecutingTasks() {
            executingTasks.incrementAndGet();
        }

        public void decrementExecutingTasks() {
            executingTasks.decrementAndGet();
        }

        public void incrementCompletedTasks() {
            completedTasks.incrementAndGet();
        }

        public void incrementFailedTasks() {
            failedTasks.incrementAndGet();
        }

        @Override
        public String toString() {
            return "TaskStatistics{" +
                    "submittedTasks=" + submittedTasks.get() +
                    ", executingTasks=" + executingTasks.get() +
                    ", completedTasks=" + completedTasks.get() +
                    ", failedTasks=" + failedTasks.get() +
                    '}';
        }
    }
}