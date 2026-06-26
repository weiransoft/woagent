package com.weiransoft.woagent.core.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.ResourceUpdateTaskEntity;
import com.weiransoft.woagent.core.repository.ResourceUpdateTaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 资源更新任务服务
 * 管理所有资源更新任务，支持任务提交、审批、合并、冲突处理
 * 使用数据库持久化，复用现有的审批机制
 */
@Service
@ReactiveJpaOperation
public class ResourceUpdateTaskService {

    private static final Logger log = LoggerFactory.getLogger(ResourceUpdateTaskService.class);

    private final ResourceUpdateTaskRepository taskRepository;
    private final ObjectMapper objectMapper;

    public ResourceUpdateTaskService(ResourceUpdateTaskRepository taskRepository, ObjectMapper objectMapper) {
        this.taskRepository = taskRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 提交资源更新任务
     * 
     * @param task 资源更新任务实体
     * @return 提交的任务
     */
    public Mono<ResourceUpdateTaskEntity> submitTask(ResourceUpdateTaskEntity task) {
        return Mono.fromCallable(() -> {
            // 生成任务ID（如果未提供）
            if (task.getId() == null || task.getId().isEmpty()) {
                task.setId(generateTaskId());
            }

            // 设置创建时间和更新时间
            if (task.getCreatedAt() == null) {
                task.setCreatedAt(Instant.now());
            }
            task.setUpdatedAt(Instant.now());

            // 保存到数据库
            ResourceUpdateTaskEntity savedTask = taskRepository.save(task);

            log.info("提交资源更新任务成功: taskId={}, resourceType={}, resourceId={}, submitterId={}", 
                savedTask.getId(), savedTask.getResourceType(), savedTask.getResourceId(), savedTask.getSubmitterId());
            return savedTask;
        });
    }

    /**
     * 批量提交资源更新任务
     * 
     * @param tasks 资源更新任务列表
     * @param batchId 批次ID
     * @return 提交的任务列表
     */
    public Mono<List<ResourceUpdateTaskEntity>> submitTasks(List<ResourceUpdateTaskEntity> tasks, String batchId) {
        return Mono.fromCallable(() -> {
            // 为每个任务生成ID并设置批次ID
            List<String> taskIds = tasks.stream()
                .map(task -> {
                    if (task.getId() == null || task.getId().isEmpty()) {
                        task.setId(generateTaskId());
                    }
                    task.setBatchId(batchId);
                    
                    // 设置创建时间和更新时间
                    if (task.getCreatedAt() == null) {
                        task.setCreatedAt(Instant.now());
                    }
                    task.setUpdatedAt(Instant.now());
                    
                    return task.getId();
                })
                .toList();

            // 保存所有任务到数据库
            List<ResourceUpdateTaskEntity> savedTasks = taskRepository.saveAll(tasks);

            // 为每个任务设置关联任务ID
            for (ResourceUpdateTaskEntity task : savedTasks) {
                try {
                    String relatedTaskIdsJson = objectMapper.writeValueAsString(taskIds);
                    task.setRelatedTaskIds(relatedTaskIdsJson);
                } catch (Exception e) {
                    log.warn("设置关联任务ID失败: taskId={}", task.getId(), e);
                }
            }

            // 重新保存以更新关联任务ID
            List<ResourceUpdateTaskEntity> finalTasks = taskRepository.saveAll(savedTasks);

            log.info("批量提交资源更新任务成功: batchId={}, count={}", batchId, finalTasks.size());
            return finalTasks;
        });
    }

    /**
     * 获取任务
     * 
     * @param taskId 任务ID
     * @return 任务
     */
    public Mono<ResourceUpdateTaskEntity> getTask(String taskId) {
        return Mono.justOrEmpty(taskRepository.findById(taskId));
    }

    /**
     * 获取资源的所有任务
     * 
     * @param resourceType 资源类型
     * @param resourceId 资源ID
     * @return 任务列表
     */
    public Flux<ResourceUpdateTaskEntity> getTasksByResource(String resourceType, String resourceId) {
        return Flux.fromIterable(taskRepository.findByResourceTypeAndResourceId(resourceType, resourceId));
    }

    /**
     * 获取提交者的所有任务
     * 
     * @param submitterId 提交者ID
     * @return 任务列表
     */
    public Flux<ResourceUpdateTaskEntity> getTasksBySubmitter(String submitterId) {
        return Flux.fromIterable(taskRepository.findBySubmitterId(submitterId));
    }

    /**
     * 获取批次的任务
     * 
     * @param batchId 批次ID
     * @return 任务列表
     */
    public Flux<ResourceUpdateTaskEntity> getTasksByBatch(String batchId) {
        return Flux.fromIterable(taskRepository.findByBatchId(batchId));
    }

    /**
     * 获取待处理任务
     * 
     * @param limit 数量限制
     * @return 任务列表
     */
    public Flux<ResourceUpdateTaskEntity> getPendingTasks(int limit) {
        return Flux.fromIterable(taskRepository.findPendingTasksOrderByPriorityDescAndCreatedAtAsc())
            .take(limit);
    }

    /**
     * 获取所有待处理任务
     * 
     * @return 任务列表
     */
    public Flux<ResourceUpdateTaskEntity> getAllPendingTasks() {
        return Flux.fromIterable(taskRepository.findPendingTasksOrderByPriorityDescAndCreatedAtAsc());
    }

    /**
     * 批准任务
     * 
     * @param taskId 任务ID
     * @param approverId 审批者ID
     * @param comment 审批意见
     * @return 是否成功
     */
    public Mono<Boolean> approveTask(String taskId, String approverId, String comment) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在: " + taskId));

            if (!task.isPending()) {
                throw new RuntimeException("任务状态不是待处理: " + task.getStatus());
            }

            task.approve(approverId, comment);
            taskRepository.save(task);

            log.info("批准资源更新任务成功: taskId={}, approverId={}", taskId, approverId);
            return true;
        });
    }

    /**
     * 拒绝任务
     * 
     * @param taskId 任务ID
     * @param approverId 审批者ID
     * @param comment 审批意见
     * @return 是否成功
     */
    public Mono<Boolean> rejectTask(String taskId, String approverId, String comment) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在: " + taskId));

            if (!task.isPending()) {
                throw new RuntimeException("任务状态不是待处理: " + task.getStatus());
            }

            task.reject(approverId, comment);
            taskRepository.save(task);

            log.info("拒绝资源更新任务成功: taskId={}, approverId={}", taskId, approverId);
            return true;
        });
    }

    /**
     * 标记任务为已合并
     * 
     * @param taskId 任务ID
     * @return 是否成功
     */
    public Mono<Boolean> markTaskAsMerged(String taskId) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在: " + taskId));

            if (!task.isApproved()) {
                throw new RuntimeException("任务状态不是已批准: " + task.getStatus());
            }

            task.markAsMerged();
            taskRepository.save(task);

            log.info("标记资源更新任务为已合并成功: taskId={}", taskId);
            return true;
        });
    }

    /**
     * 标记任务为冲突
     * 
     * @param taskId 任务ID
     * @param conflictTaskIds 冲突任务ID列表
     * @return 是否成功
     */
    public Mono<Boolean> markTaskAsConflict(String taskId, List<String> conflictTaskIds) {
        return Mono.fromCallable(() -> {
            ResourceUpdateTaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在: " + taskId));

            try {
                String conflictTaskIdsJson = objectMapper.writeValueAsString(conflictTaskIds);
                task.markAsConflict(conflictTaskIdsJson);
                taskRepository.save(task);

                log.info("标记资源更新任务为冲突成功: taskId={}, conflictCount={}", taskId, conflictTaskIds.size());
                return true;
            } catch (Exception e) {
                log.error("标记任务为冲突失败: taskId={}", taskId, e);
                throw new RuntimeException("标记任务为冲突失败", e);
            }
        });
    }

    /**
     * 获取冲突任务
     * 
     * @return 冲突任务列表
     */
    public Flux<ResourceUpdateTaskEntity> getConflictTasks() {
        return Flux.fromIterable(taskRepository.findConflictTasks());
    }

    /**
     * 获取已批准但未合并的任务
     * 
     * @return 任务列表
     */
    public Flux<ResourceUpdateTaskEntity> getApprovedButNotMergedTasks() {
        return Flux.fromIterable(taskRepository.findApprovedButNotMergedTasks());
    }

    /**
     * 删除任务
     * 
     * @param taskId 任务ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteTask(String taskId) {
        return Mono.fromCallable(() -> {
            if (!taskRepository.existsById(taskId)) {
                throw new RuntimeException("任务不存在: " + taskId);
            }

            taskRepository.deleteById(taskId);
            log.info("删除资源更新任务成功: taskId={}", taskId);
            return true;
        });
    }

    /**
     * 批量删除任务
     * 
     * @param taskIds 任务ID列表
     * @return 删除的任务数量
     */
    public Mono<Integer> deleteTasks(List<String> taskIds) {
        return Mono.fromCallable(() -> {
            int count = 0;
            for (String taskId : taskIds) {
                if (taskRepository.existsById(taskId)) {
                    taskRepository.deleteById(taskId);
                    count++;
                }
            }
            log.info("批量删除资源更新任务成功: count={}", count);
            return count;
        });
    }

    /**
     * 清理已完成的任务
     * 
     * @param beforeTime 时间
     * @return 删除的任务数量
     */
    public Mono<Integer> cleanupCompletedTasks(Instant beforeTime) {
        return Mono.fromCallable(() -> {
            int count = taskRepository.deleteCompletedTasksBeforeTime(beforeTime);
            log.info("清理已完成任务成功: count={}, beforeTime={}", count, beforeTime);
            return count;
        });
    }

    /**
     * 统计任务数量
     * 
     * @param resourceType 资源类型
     * @return 任务数量
     */
    public Mono<Long> countByResourceType(String resourceType) {
        return Mono.just(taskRepository.countByResourceType(resourceType));
    }

    /**
     * 统计任务数量
     * 
     * @param status 任务状态
     * @return 任务数量
     */
    public Mono<Long> countByStatus(String status) {
        return Mono.just(taskRepository.countByStatus(status));
    }

    /**
     * 统计任务数量
     * 
     * @param submitterId 提交者ID
     * @return 任务数量
     */
    public Mono<Long> countBySubmitterId(String submitterId) {
        return Mono.just(taskRepository.countBySubmitterId(submitterId));
    }

    /**
     * 解析关联任务ID列表
     * 
     * @param task 任务实体
     * @return 关联任务ID列表
     */
    public Mono<List<String>> parseRelatedTaskIds(ResourceUpdateTaskEntity task) {
        return Mono.fromCallable(() -> {
            if (task.getRelatedTaskIds() == null || task.getRelatedTaskIds().isEmpty()) {
                return Collections.emptyList();
            }
            try {
                return objectMapper.readValue(task.getRelatedTaskIds(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                log.warn("解析关联任务ID失败: taskId={}", task.getId(), e);
                return Collections.emptyList();
            }
        });
    }

    /**
     * 解析冲突任务ID列表
     * 
     * @param task 任务实体
     * @return 冲突任务ID列表
     */
    public Mono<List<String>> parseConflictTaskIds(ResourceUpdateTaskEntity task) {
        return Mono.fromCallable(() -> {
            if (task.getConflictTaskIds() == null || task.getConflictTaskIds().isEmpty()) {
                return Collections.emptyList();
            }
            try {
                return objectMapper.readValue(task.getConflictTaskIds(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                log.warn("解析冲突任务ID失败: taskId={}", task.getId(), e);
                return Collections.emptyList();
            }
        });
    }

    /**
     * 解析资源数据
     * 
     * @param task 任务实体
     * @param type 资源数据类型
     * @return 资源数据对象
     */
    public <T> Mono<T> parseResourceData(ResourceUpdateTaskEntity task, Class<T> type) {
        return Mono.fromCallable(() -> {
            if (task.getResourceData() == null || task.getResourceData().isEmpty()) {
                return null;
            }
            try {
                return objectMapper.readValue(task.getResourceData(), type);
            } catch (Exception e) {
                log.warn("解析资源数据失败: taskId={}", task.getId(), e);
                return null;
            }
        });
    }

    /**
     * 生成任务ID
     * 
     * @return 任务ID
     */
    private String generateTaskId() {
        return "task-" + System.currentTimeMillis() + "-" + 
               UUID.randomUUID().toString().substring(0, 8);
    }
}
