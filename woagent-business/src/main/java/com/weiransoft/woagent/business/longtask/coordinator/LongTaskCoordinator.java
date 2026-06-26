package com.weiransoft.woagent.business.longtask.coordinator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.longtask.config.LongTaskSoulConfig;
import com.weiransoft.woagent.business.longtask.context.LongTaskContextBuilder;
import com.weiransoft.woagent.business.longtask.controller.LongTaskController;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.entity.LongTask;
import com.weiransoft.woagent.business.longtask.enums.LongTaskStatus;
import com.weiransoft.woagent.business.longtask.handoff.HandoffManager;
import com.weiransoft.woagent.business.longtask.manager.CheckpointManager;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.longtask.repository.LongTaskRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 长程任务协调器
 *
 * 核心功能：
 * 1. 协调整个长程任务的执行流程
 * 2. 管理任务规划器、长程任务控制器、交接班管理器
 * 3. 与 WoAgent 现有模块集成
 *
 * @author 架构评审改进
 * @version 1.0.0
 * @since 2026-03-30
 */
@Component
public class LongTaskCoordinator {

    private static final Logger logger = LoggerFactory.getLogger(LongTaskCoordinator.class);

    /** 长程任务仓储 */
    private final LongTaskRepository longTaskRepository;

    /** 长程任务控制器 */
    private final LongTaskController longTaskController;

    /** 检查点管理器 */
    private final CheckpointManager checkpointManager;

    /** 任务清单管理器 */
    private final TaskListManager taskListManager;

    /** 交接班管理器 */
    private final HandoffManager handoffManager;

    /** Soul 配置 */
    private final LongTaskSoulConfig soulConfig;

    /** 上下文构建器 */
    private final LongTaskContextBuilder contextBuilder;

    /** JSON处理对象 */
    private final ObjectMapper objectMapper;

    /** 是否启用自动交接班 */
    @Value("${woagent.longtask.execution.auto-handoff:true}")
    private boolean autoHandoff;

    /** 交接班间隔（分钟） */
    @Value("${woagent.longtask.execution.handoff-interval-minutes:30}")
    private int handoffIntervalMinutes;

    /**
     * 任务执行回调 - 使用 ConcurrentHashMap 保证线程安全
     * 修复 P1-7: 原 HashMap 非线程安全，方法可能并发调用
     */
    private final Map<String, Consumer<LongTask>> taskCallbacks = new ConcurrentHashMap<>();

    /**
     * 构造函数
     */
    public LongTaskCoordinator(
            @Autowired(required = false) LongTaskRepository longTaskRepository,
            @Autowired(required = false) LongTaskController longTaskController,
            @Autowired(required = false) CheckpointManager checkpointManager,
            @Autowired(required = false) TaskListManager taskListManager,
            @Autowired(required = false) HandoffManager handoffManager,
            @Autowired(required = false) LongTaskSoulConfig soulConfig,
            @Autowired(required = false) LongTaskContextBuilder contextBuilder,
            ObjectMapper objectMapper) {
        this.longTaskRepository = longTaskRepository;
        this.longTaskController = longTaskController;
        this.checkpointManager = checkpointManager;
        this.taskListManager = taskListManager;
        this.handoffManager = handoffManager;
        this.soulConfig = soulConfig;
        this.contextBuilder = contextBuilder;
        this.objectMapper = objectMapper;
    }

    /**
     * 创建并启动长程任务
     *
     * @param taskDescription 任务描述
     * @param agentId 负责的Agent ID
     * @param creatorId 创建者
     * @return 长程任务ID
     */
    @Transactional
    public String createAndStartLongTask(String taskDescription, String agentId, String creatorId) {
        String taskId = generateTaskId();

        // 创建任务清单（事务内数据库操作）
        String taskListId = taskListManager.createTaskList(
                "Task List for " + taskId,
                taskDescription,
                creatorId
        ).getTaskListId();

        // 创建长程任务（事务内数据库操作）
        LongTask task = new LongTask(taskId, taskDescription);
        task.setTaskListId(taskListId);
        task.setCurrentAgentId(agentId);
        task.setCreatorId(creatorId);
        task.setStatus(LongTaskStatus.PLANNING);

        LongTask savedTask = longTaskRepository.save(task);

        // 更新任务状态为运行中（事务内数据库操作）
        savedTask.setStatus(LongTaskStatus.RUNNING);
        savedTask.setStartedAt(Instant.now());
        longTaskRepository.save(savedTask);

        // 修复 P0-3: 事务提交后再执行异步操作，避免数据不一致
        // 注册事务同步回调，在事务提交后执行异步操作
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    // 事务提交后执行异步操作
                    try {
                        // 构建上下文（异步操作）
                        String taskType = soulConfig.identifyTaskType(taskDescription).name();
                        contextBuilder.buildAndSyncContext(taskId, creatorId, taskDescription, taskType)
                                .subscribe();

                        // 准备 Soul 配置（异步操作）
                        soulConfig.adaptSoulForTask(null, taskDescription);

                        // 启动任务（异步操作）
                        longTaskController.startTask(taskId, agentId);

                        logger.info("事务提交后执行异步操作完成: taskId={}", taskId);
                    } catch (Exception e) {
                        logger.error("事务提交后执行异步操作失败: taskId={}, error={}", taskId, e.getMessage(), e);
                    }
                }
            });
        } else {
            // 如果没有活跃事务，直接执行异步操作（兼容非事务场景）
            String taskType = soulConfig.identifyTaskType(taskDescription).name();
            contextBuilder.buildAndSyncContext(taskId, creatorId, taskDescription, taskType)
                    .subscribe();
            soulConfig.adaptSoulForTask(null, taskDescription);
            longTaskController.startTask(taskId, agentId);
        }

        logger.info("创建并启动长程任务: taskId={}, agentId={}, taskListId={}", taskId, agentId, taskListId);
        return taskId;
    }

    /**
     * 继续执行长程任务（从检查点恢复）
     *
     * @param taskId 长程任务ID
     * @param checkpointId 检查点ID
     * @return 是否恢复成功
     */
    @Transactional
    public boolean resumeFromCheckpoint(String taskId, String checkpointId) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            logger.warn("任务不存在: {}", taskId);
            return false;
        }

        // 加载检查点
        Optional<Checkpoint> optionalCheckpoint = checkpointManager.loadCheckpoint(checkpointId);
        if (optionalCheckpoint.isEmpty()) {
            logger.warn("检查点不存在: {}", checkpointId);
            return false;
        }

        Checkpoint checkpoint = optionalCheckpoint.get();

        // 验证检查点完整性
        if (!checkpointManager.verifyCheckpointIntegrity(checkpoint)) {
            logger.error("检查点完整性校验失败: {}", checkpointId);
            return false;
        }

        LongTask task = optionalTask.get();
        task.setCheckpointId(checkpointId);
        task.setStatus(LongTaskStatus.RUNNING);
        longTaskRepository.save(task);

        // 恢复任务
        LongTaskController.LoopProgress progress = longTaskController.resumeTask(taskId, checkpoint.getAgentId());

        if (progress != null) {
            logger.info("从检查点恢复任务成功: taskId={}, checkpointId={}", taskId, checkpointId);
        } else {
            logger.error("从检查点恢复任务失败: taskId={}, checkpointId={}", taskId, checkpointId);
        }

        return progress != null;
    }

    /**
     * 保存当前检查点
     *
     * @param taskId 长程任务ID
     * @param reason 保存原因
     * @return 检查点ID
     */
    public String saveCheckpoint(String taskId, String reason) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            logger.warn("任务不存在: {}", taskId);
            return null;
        }

        LongTask task = optionalTask.get();

        // 创建检查点
        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                null,
                "定期保存",
                task.getCurrentAgentId(),
                new ArrayList<>(),
                new ArrayList<>(),
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>(),
                reason
        );

        logger.info("保存检查点: taskId={}, checkpointId={}, reason={}", taskId, checkpoint.getCheckpointId(), reason);
        return checkpoint.getCheckpointId();
    }

    /**
     * 计算任务进度百分比
     */
    private double calculateProgress(LongTask task) {
        int total = task.getTotalStepsCount();
        int completed = task.getCompletedStepsCount();
        if (total == 0) {
            return 0.0;
        }
        return (double) completed / total * 100.0;
    }

    /**
     * 获取长程任务状态
     *
     * @param taskId 长程任务ID
     * @return 任务状态信息
     */
    public TaskStatusInfo getTaskStatus(String taskId) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            return null;
        }

        LongTask task = optionalTask.get();

        TaskStatusInfo info = new TaskStatusInfo();
        info.setTaskId(taskId);
        info.setStatus(task.getStatus());
        info.setCurrentAgentId(task.getCurrentAgentId());
        info.setCheckpointId(task.getCheckpointId());
        info.setProgressPercentage(calculateProgress(task));
        info.setStartedAt(task.getStartedAt());
        info.setCompletedAt(task.getCompletedAt());

        // 获取任务清单进度
        if (task.getTaskListId() != null) {
            int[] stats = taskListManager.getTaskListStatistics(task.getTaskListId());
            info.setTotalTasks(stats[0]);
            info.setCompletedTasks(stats[1]);
            info.setInProgressTasks(stats[2]);
            info.setPendingTasks(stats[3]);
            info.setBlockedTasks(stats[4]);
        }

        // 获取检查点信息
        if (task.getCheckpointId() != null) {
            Optional<Checkpoint> checkpoint = checkpointManager.loadCheckpoint(task.getCheckpointId());
            checkpoint.ifPresent(c -> info.setLastCheckpointAt(c.getCreatedAt()));
        }

        return info;
    }

    /**
     * 交接班
     *
     * @param taskId 长程任务ID
     * @param fromAgent 交出任务的Agent
     * @param toAgent 接收任务的Agent
     * @param notes 交接备注
     * @return 交接文档ID
     */
    @Transactional
    public String handoff(String taskId, String fromAgent, String toAgent, String... notes) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            logger.warn("任务不存在: {}", taskId);
            return null;
        }

        LongTask task = optionalTask.get();

        Map<String, Object> currentState = new HashMap<>();
        currentState.put("status", task.getStatus().name());
        currentState.put("progress", calculateProgress(task));
        currentState.put("checkpointId", task.getCheckpointId());

        // 创建交接文档
        HandoffManager.HandoffDocument handoffDoc = handoffManager.createHandoff(
                taskId,
                fromAgent,
                toAgent,
                HandoffManager.HandoffReason.SHIFT_END,
                new ArrayList<>(),
                currentState,
                new ArrayList<>(),
                new ArrayList<>(),
                notes != null ? List.of(notes) : new ArrayList<>()
        );

        // 更新任务当前Agent
        task.setCurrentAgentId(toAgent);
        longTaskRepository.save(task);

        // 调整 Soul 配置适应新 Agent
        soulConfig.adaptSoulForTask(null, task.getTitle());

        logger.info("任务交接: taskId={}, from={}, to={}, handoffId={}",
                taskId, fromAgent, toAgent, handoffDoc.getHandoffId());

        return handoffDoc.getHandoffId();
    }

    /**
     * 取消长程任务
     *
     * @param taskId 长程任务ID
     * @return 是否取消成功
     */
    @Transactional
    public boolean cancelLongTask(String taskId) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            logger.warn("任务不存在: {}", taskId);
            return false;
        }

        LongTask task = optionalTask.get();

        // 保存最终检查点
        saveCheckpoint(taskId, "任务取消前保存");

        // 取消任务
        task.setStatus(LongTaskStatus.CANCELLED);
        task.setCompletedAt(Instant.now());
        longTaskRepository.save(task);

        // 触发回调
        notifyTaskCancelled(taskId);

        logger.info("取消长程任务: taskId={}", taskId);
        return true;
    }

    /**
     * 完成任务
     *
     * @param taskId 长程任务ID
     * @param results 任务结果
     */
    @Transactional
    public void completeLongTask(String taskId, Map<String, Object> results) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            logger.warn("任务不存在: {}", taskId);
            return;
        }

        LongTask task = optionalTask.get();

        // 保存最终检查点
        saveCheckpoint(taskId, "任务完成前保存");

        // 完成任务
        longTaskController.completeTask(taskId);

        // 序列化结果
        try {
            task.setResultsJson(objectMapper.writeValueAsString(results));
        } catch (JsonProcessingException e) {
            logger.error("序列化任务结果失败", e);
        }

        task.setStatus(LongTaskStatus.COMPLETED);
        task.setCompletedAt(Instant.now());
        longTaskRepository.save(task);

        // 沉淀经验
        precipitateExperienceToGlobal(taskId, task, true);

        // 触发回调
        notifyTaskCompleted(taskId);

        logger.info("完成任务: taskId={}", taskId);
    }

    /**
     * 将经验沉淀到全局上下文
     */
    private void precipitateExperienceToGlobal(String taskId, LongTask task, boolean success) {
        LongTaskContextBuilder.ExperienceRecord experience = new LongTaskContextBuilder.ExperienceRecord();
        experience.setTaskId(taskId);
        experience.setTaskType(soulConfig.identifyTaskType(task.getTitle()).name());
        experience.setSuccess(success);
        experience.setDescription(task.getTitle());

        contextBuilder.precipitateExperience(experience, task.getCreatorId())
                .subscribe();

        logger.info("经验已沉淀: taskId={}, success={}", taskId, success);
    }

    /**
     * 注册任务回调
     *
     * @param taskId 任务ID
     * @param callback 回调函数
     */
    public void registerCallback(String taskId, Consumer<LongTask> callback) {
        taskCallbacks.put(taskId, callback);
    }

    /**
     * 通知任务完成
     */
    private void notifyTaskCompleted(String taskId) {
        Consumer<LongTask> callback = taskCallbacks.get(taskId);
        if (callback != null) {
            longTaskRepository.findById(taskId).ifPresent(callback);
            taskCallbacks.remove(taskId);
        }
    }

    /**
     * 通知任务取消
     */
    private void notifyTaskCancelled(String taskId) {
        Consumer<LongTask> callback = taskCallbacks.get(taskId);
        if (callback != null) {
            longTaskRepository.findById(taskId).ifPresent(callback);
            taskCallbacks.remove(taskId);
        }
    }

    /**
     * 生成任务ID
     */
    private String generateTaskId() {
        return String.format("lt-%s", UUID.randomUUID().toString().substring(0, 8));
    }

    /**
     * 任务状态信息
     */
    public static class TaskStatusInfo {
        private String taskId;
        private LongTaskStatus status;
        private String currentAgentId;
        private String checkpointId;
        private double progressPercentage;
        private Instant startedAt;
        private Instant completedAt;
        private Instant lastCheckpointAt;
        private int totalTasks;
        private int completedTasks;
        private int inProgressTasks;
        private int pendingTasks;
        private int blockedTasks;

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public LongTaskStatus getStatus() {
            return status;
        }

        public void setStatus(LongTaskStatus status) {
            this.status = status;
        }

        public String getCurrentAgentId() {
            return currentAgentId;
        }

        public void setCurrentAgentId(String currentAgentId) {
            this.currentAgentId = currentAgentId;
        }

        public String getCheckpointId() {
            return checkpointId;
        }

        public void setCheckpointId(String checkpointId) {
            this.checkpointId = checkpointId;
        }

        public double getProgressPercentage() {
            return progressPercentage;
        }

        public void setProgressPercentage(double progressPercentage) {
            this.progressPercentage = progressPercentage;
        }

        public Instant getStartedAt() {
            return startedAt;
        }

        public void setStartedAt(Instant startedAt) {
            this.startedAt = startedAt;
        }

        public Instant getCompletedAt() {
            return completedAt;
        }

        public void setCompletedAt(Instant completedAt) {
            this.completedAt = completedAt;
        }

        public Instant getLastCheckpointAt() {
            return lastCheckpointAt;
        }

        public void setLastCheckpointAt(Instant lastCheckpointAt) {
            this.lastCheckpointAt = lastCheckpointAt;
        }

        public int getTotalTasks() {
            return totalTasks;
        }

        public void setTotalTasks(int totalTasks) {
            this.totalTasks = totalTasks;
        }

        public int getCompletedTasks() {
            return completedTasks;
        }

        public void setCompletedTasks(int completedTasks) {
            this.completedTasks = completedTasks;
        }

        public int getInProgressTasks() {
            return inProgressTasks;
        }

        public void setInProgressTasks(int inProgressTasks) {
            this.inProgressTasks = inProgressTasks;
        }

        public int getPendingTasks() {
            return pendingTasks;
        }

        public void setPendingTasks(int pendingTasks) {
            this.pendingTasks = pendingTasks;
        }

        public int getBlockedTasks() {
            return blockedTasks;
        }

        public void setBlockedTasks(int blockedTasks) {
            this.blockedTasks = blockedTasks;
        }
    }
}
