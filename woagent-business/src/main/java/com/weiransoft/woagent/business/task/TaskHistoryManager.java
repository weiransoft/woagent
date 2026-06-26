package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.business.task.entity.TaskEntity;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.business.task.entity.TaskHistoryEntity;
import com.weiransoft.woagent.business.task.repository.TaskHistoryRepository;
import com.weiransoft.woagent.business.task.repository.TaskRepository;
import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.EventListener;
import com.weiransoft.woagent.core.event.TaskEvent;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 任务历史管理器
 * 管理任务的历史记录和状态变化
 */
@Component
@ReactiveJpaOperation
public class TaskHistoryManager {

    private static final Logger logger = LoggerFactory.getLogger(TaskHistoryManager.class);

    private final TaskHistoryRepository taskHistoryRepository;
    private final TaskRepository taskRepository;
    private final EventBus eventBus;

    /**
     * 构造函数，通过构造器注入依赖
     * @param taskHistoryRepository 任务历史仓储
     * @param taskRepository 任务仓储
     * @param eventBus 事件总线
     */
    public TaskHistoryManager(TaskHistoryRepository taskHistoryRepository, 
                               TaskRepository taskRepository,
                               EventBus eventBus) {
        this.taskHistoryRepository = taskHistoryRepository;
        this.taskRepository = taskRepository;
        this.eventBus = eventBus;
        init();
    }

    /**
     * 初始化方法
     */
    public void init() {
        // 创建并注册事件监听器
        EventListener listener = new EventListener(
            "task-history-manager",
            "task_event",
            event -> event instanceof TaskEvent,
            event -> {
                if (event instanceof TaskEvent taskEvent) {
                    handleTaskEvent(taskEvent);
                }
                return reactor.core.publisher.Mono.just(true);
            }
        );
        
        eventBus.addListener(listener).subscribe(
            result -> logger.info("任务历史管理器事件监听器注册成功: {}", result),
            error -> logger.error("任务历史管理器事件监听器注册失败: {}", error.getMessage())
        );
        
        logger.info("任务历史管理器初始化完成");
    }

    /**
     * 记录任务状态变化
     * @param taskId 任务ID
     * @param oldStatus 旧状态
     * @param newStatus 新状态
     * @param modifierId 修改者ID
     * @param comment 备注
     */
    @Transactional
    public void recordStatusChange(String taskId, TaskStatus oldStatus, TaskStatus newStatus, String modifierId, String comment) {
        try {
            TaskEntity task = taskRepository.findById(taskId).orElse(null);
            if (task != null) {
                TaskHistoryEntity historyEntity = new TaskHistoryEntity();
                historyEntity.setId(UUID.randomUUID().toString());
                historyEntity.setTaskId(taskId);
                historyEntity.setOldStatus(oldStatus);
                historyEntity.setNewStatus(newStatus);
                historyEntity.setModifierId(modifierId);
                historyEntity.setComment(comment);
                historyEntity.setTimestamp(System.currentTimeMillis());
                historyEntity.setTitle(task.getTitle());
                historyEntity.setPriority(task.getPriority());
                historyEntity.setAssignees(task.getAssignees());

                taskHistoryRepository.save(historyEntity);
                logger.info("记录任务状态变化: {} 从 {} 到 {}", taskId, oldStatus, newStatus);
            }
        } catch (Exception e) {
            logger.error("记录任务状态变化失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取任务的历史记录
     * @param taskId 任务ID
     * @return 历史记录列表
     */
    public List<TaskHistoryEntity> getTaskHistory(String taskId) {
        return taskHistoryRepository.findByTaskIdOrderByTimestampDesc(taskId);
    }

    /**
     * 获取所有任务的历史记录
     * @param limit 限制数量
     * @return 历史记录列表
     */
    public List<TaskHistoryEntity> getAllTaskHistory(int limit) {
        return taskHistoryRepository.findAllByOrderByTimestampDesc().stream()
                .limit(limit)
                .toList();
    }

    /**
     * 获取指定用户的任务历史记录
     * @param userId 用户ID
     * @param limit 限制数量
     * @return 历史记录列表
     */
    public List<TaskHistoryEntity> getUserTaskHistory(String userId, int limit) {
        return taskHistoryRepository.findByModifierIdOrderByTimestampDesc(userId).stream()
                .limit(limit)
                .toList();
    }

    /**
     * 清理过期的历史记录
     * @param maxAge 最大保留时间（毫秒）
     * @return 清理的记录数量
     */
    public int cleanupOldHistory(long maxAge) {
        long cutoffTime = System.currentTimeMillis() - maxAge;
        return taskHistoryRepository.deleteByTimestampBefore(cutoffTime);
    }

    /**
     * 处理任务事件
     * @param taskEvent 任务事件
     */
    private void handleTaskEvent(TaskEvent taskEvent) {
        switch (taskEvent.getEventType()) {
            case TaskEvent.TYPE_TASK_CREATED:
                recordStatusChange(
                        taskEvent.getTaskId(),
                        null,
                        TaskStatus.PENDING,
                        taskEvent.getUserId(),
                        "任务创建"
                );
                break;
            case TaskEvent.TYPE_TASK_STATUS_CHANGED:
                recordStatusChange(
                        taskEvent.getTaskId(),
                        (TaskStatus) taskEvent.getOldValue(),
                        (TaskStatus) taskEvent.getNewValue(),
                        taskEvent.getUserId(),
                        taskEvent.getComment()
                );
                break;
            case TaskEvent.TYPE_TASK_ASSIGNED:
                // 记录任务分配事件
                break;
            case TaskEvent.TYPE_TASK_COMPLETED:
                recordStatusChange(
                        taskEvent.getTaskId(),
                        TaskStatus.IN_PROGRESS,
                        TaskStatus.COMPLETED,
                        taskEvent.getUserId(),
                        "任务完成"
                );
                break;
            case TaskEvent.TYPE_TASK_CANCELLED:
                recordStatusChange(
                        taskEvent.getTaskId(),
                        TaskStatus.IN_PROGRESS,
                        TaskStatus.CANCELLED,
                        taskEvent.getUserId(),
                        "任务取消"
                );
                break;
        }
    }
}
