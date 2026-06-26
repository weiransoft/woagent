package com.weiransoft.woagent.business.longtask.controller;

import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.entity.LongTask;
import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 长程任务控制器
 *
 * 核心功能：
 * 1. Agent Loop 控制 - 控制Agent循环的执行和退出
 * 2. 任务完成检查 - 自动检查任务是否完成
 * 3. 断点续传支持 - 支持从检查点恢复
 * 4. 进度跟踪 - 记录和跟踪执行进度
 * 5. 并发控制 - 使用细粒度锁保证并发安全
 *
 * 架构改进（根据架构评审报告）：
 * - 添加 ReentrantLock 实现细粒度并发控制，防止状态不一致
 *
 * @author QA测试专家
 * @version 1.1.0
 * @since 2026-03-30
 */
@Component
public class LongTaskController {

    private static final Logger logger = LoggerFactory.getLogger(LongTaskController.class);

    /** 长程任务仓储 */
    private final LongTaskRepository longTaskRepository;

    /** 任务项仓储 */
    private final TaskItemRepository taskItemRepository;

    /** 检查点管理器 */
    private final CheckpointManager checkpointManager;

    /** 任务清单管理器 */
    private final TaskListManager taskListManager;

    /** 最大迭代次数 */
    @Value("${woagent.longtask.execution.max-iterations:100}")
    private int maxIterations;

    /** 检查点保存间隔（每完成多少个步骤后保存） */
    @Value("${woagent.longtask.checkpoint.interval:2}")
    private int checkpointInterval;

    /** 存储活跃的Agent循环状态 */
    private final Map<String, LoopProgress> activeLoops = new ConcurrentHashMap<>();

    /** 任务锁映射 - 用于细粒度并发控制 */
    private final Map<String, ReentrantLock> taskLocks = new ConcurrentHashMap<>();

    /** 锁等待超时时间（秒） */
    @Value("${woagent.longtask.concurrent.lock-timeout-seconds:30}")
    private long lockTimeoutSeconds;

    /**
     * 循环进度信息
     */
    public static class LoopProgress {
        private final String taskId;
        private final String agentId;
        private final AtomicInteger iterationCount;
        private final AtomicInteger completedStepsInCurrentCheckpoint;
        private Instant lastCheckpointTime;
        private Instant startTime;
        private volatile boolean paused;
        private volatile boolean cancelled;
        private String lastCheckpointId;
        private String exitReason;

        public LoopProgress(String taskId, String agentId) {
            this.taskId = taskId;
            this.agentId = agentId;
            this.iterationCount = new AtomicInteger(0);
            this.completedStepsInCurrentCheckpoint = new AtomicInteger(0);
            this.lastCheckpointTime = Instant.now();
            this.startTime = Instant.now();
            this.paused = false;
            this.cancelled = false;
            this.exitReason = "";
        }

        public String getTaskId() {
            return taskId;
        }

        public String getAgentId() {
            return agentId;
        }

        public int getIterationCount() {
            return iterationCount.get();
        }

        public int incrementIteration() {
            return iterationCount.incrementAndGet();
        }

        public int getCompletedStepsInCurrentCheckpoint() {
            return completedStepsInCurrentCheckpoint.get();
        }

        public int incrementCompletedSteps() {
            return completedStepsInCurrentCheckpoint.incrementAndGet();
        }

        public void resetCompletedSteps() {
            completedStepsInCurrentCheckpoint.set(0);
        }

        public Instant getLastCheckpointTime() {
            return lastCheckpointTime;
        }

        public void setLastCheckpointTime(Instant lastCheckpointTime) {
            this.lastCheckpointTime = lastCheckpointTime;
        }

        public Instant getStartTime() {
            return startTime;
        }

        public boolean isPaused() {
            return paused;
        }

        public void setPaused(boolean paused) {
            this.paused = paused;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        public void setCancelled(boolean cancelled) {
            this.cancelled = cancelled;
        }

        public String getLastCheckpointId() {
            return lastCheckpointId;
        }

        public void setLastCheckpointId(String lastCheckpointId) {
            this.lastCheckpointId = lastCheckpointId;
        }

        public String getExitReason() {
            return exitReason;
        }

        public void setExitReason(String exitReason) {
            this.exitReason = exitReason;
        }

        /**
         * 计算已运行时间（分钟）
         */
        public long getRunningMinutes() {
            return java.time.Duration.between(startTime, Instant.now()).toMinutes();
        }
    }

    /**
     * 构造函数
     */
    public LongTaskController(
            @Autowired(required = false) LongTaskRepository longTaskRepository,
            @Autowired(required = false) TaskItemRepository taskItemRepository,
            @Autowired(required = false) CheckpointManager checkpointManager,
            @Autowired(required = false) TaskListManager taskListManager) {
        this.longTaskRepository = longTaskRepository;
        this.taskItemRepository = taskItemRepository;
        this.checkpointManager = checkpointManager;
        this.taskListManager = taskListManager;
    }

    // ==================== 并发控制 ====================

    /**
     * 获取任务的锁
     * 使用细粒度锁，每个任务有独立的锁，避免锁竞争
     *
     * @param taskId 任务ID
     * @return 锁对象
     */
    private ReentrantLock getLock(String taskId) {
        return taskLocks.computeIfAbsent(taskId, k -> new ReentrantLock());
    }

    /**
     * 尝试获取任务锁
     *
     * @param taskId 任务ID
     * @return 是否获取成功
     */
    public boolean tryAcquireLock(String taskId) {
        ReentrantLock lock = getLock(taskId);
        try {
            return lock.tryLock(lockTimeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("获取任务锁被中断: {}", taskId);
            return false;
        }
    }

    /**
     * 释放任务锁
     *
     * @param taskId 任务ID
     */
    public void releaseLock(String taskId) {
        ReentrantLock lock = taskLocks.get(taskId);
        if (lock != null && lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }

    /**
     * 执行带锁的任务操作
     *
     * @param taskId 任务ID
     * @param action 要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     * @throws RuntimeException 如果无法获取锁
     */
    public <T> T executeWithLock(String taskId, java.util.function.Supplier<T> action) {
        ReentrantLock lock = getLock(taskId);
        try {
            if (!lock.tryLock(lockTimeoutSeconds, TimeUnit.SECONDS)) {
                throw new RuntimeException("无法获取任务锁，超时: " + taskId);
            }
            try {
                return action.get();
            } finally {
                lock.unlock();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("任务执行被中断: " + taskId, e);
        }
    }

    // ==================== 生命周期管理 ====================

    /**
     * 启动长程任务
     *
     * @param taskId 任务ID
     * @param agentId Agent ID
     * @return LoopProgress 循环进度对象
     */
    public LoopProgress startTask(String taskId, String agentId) {
        return executeWithLock(taskId, () -> {
            // 创建循环进度
            LoopProgress progress = new LoopProgress(taskId, agentId);
            activeLoops.put(taskId, progress);

            // 更新任务状态
            Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
            if (optionalTask.isPresent()) {
                LongTask task = optionalTask.get();
                task.start();
                task.setCurrentAgentId(agentId);
                longTaskRepository.save(task);
            }

            logger.info("启动长程任务: taskId={}, agentId={}", taskId, agentId);
            return progress;
        });
    }

    /**
     * 暂停长程任务
     *
     * @param taskId 任务ID
     * @param saveCheckpoint 是否保存检查点
     * @return 是否成功暂停
     */
    @Transactional
    public boolean pauseTask(String taskId, boolean saveCheckpoint) {
        LoopProgress progress = activeLoops.get(taskId);
        if (progress == null) {
            logger.warn("任务不在运行中，无法暂停: {}", taskId);
            return false;
        }

        progress.setPaused(true);

        // 保存检查点
        if (saveCheckpoint) {
            saveCheckpointForTask(taskId, progress, "用户暂停");
        }

        // 更新任务状态
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isPresent()) {
            LongTask task = optionalTask.get();
            task.pause();
            if (progress.getLastCheckpointId() != null) {
                task.setCheckpointId(progress.getLastCheckpointId());
            }
            longTaskRepository.save(task);
        }

        activeLoops.remove(taskId);
        logger.info("暂停长程任务: {}", taskId);
        return true;
    }

    /**
     * 恢复长程任务
     *
     * @param taskId 任务ID
     * @param agentId Agent ID
     * @return LoopProgress 循环进度对象
     */
    public LoopProgress resumeTask(String taskId, String agentId) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);

        if (optionalTask.isEmpty()) {
            throw new RuntimeException("任务不存在: " + taskId);
        }

        LongTask task = optionalTask.get();

        if (!task.canResume()) {
            throw new RuntimeException("任务无法恢复: " + taskId + ", 状态: " + task.getStatus());
        }

        // 创建循环进度
        LoopProgress progress = new LoopProgress(taskId, agentId);
        progress.setLastCheckpointId(task.getCheckpointId());
        activeLoops.put(taskId, progress);

        // 恢复任务状态
        task.resume();
        task.setCurrentAgentId(agentId);
        longTaskRepository.save(task);

        logger.info("恢复长程任务: taskId={}, agentId={}, checkpointId={}",
                taskId, agentId, task.getCheckpointId());
        return progress;
    }

    /**
     * 取消长程任务
     *
     * @param taskId 任务ID
     */
    @Transactional
    public void cancelTask(String taskId) {
        LoopProgress progress = activeLoops.get(taskId);
        if (progress != null) {
            progress.setCancelled(true);
        }

        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isPresent()) {
            LongTask task = optionalTask.get();
            task.cancel();
            longTaskRepository.save(task);
        }

        activeLoops.remove(taskId);
        logger.info("取消长程任务: {}", taskId);
    }

    /**
     * 完成长程任务
     *
     * @param taskId 任务ID
     */
    @Transactional
    public void completeTask(String taskId) {
        executeWithLock(taskId, () -> {
            LoopProgress progress = activeLoops.get(taskId);
            if (progress != null) {
                progress.setExitReason("任务完成");
            }

            Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
            if (optionalTask.isPresent()) {
                LongTask task = optionalTask.get();
                task.complete();
                longTaskRepository.save(task);
            }

            activeLoops.remove(taskId);
            logger.info("完成长程任务: {}", taskId);
            return null;
        });
    }

    // ==================== Agent Loop 控制 ====================

    /**
     * 开始一轮Agent循环
     *
     * @param taskId 任务ID
     * @return 这一轮是否应该继续执行
     */
    public boolean beginLoopIteration(String taskId) {
        LoopProgress progress = activeLoops.get(taskId);
        if (progress == null) {
            logger.error("任务循环进度不存在: {}", taskId);
            return false;
        }

        // 检查是否暂停或取消
        if (progress.isPaused() || progress.isCancelled()) {
            return false;
        }

        // 检查迭代次数
        if (progress.getIterationCount() >= maxIterations) {
            progress.setExitReason("达到最大迭代次数");
            return false;
        }

        // 增加迭代计数
        progress.incrementIteration();

        logger.debug("开始循环迭代: taskId={}, iteration={}", taskId, progress.getIterationCount());
        return true;
    }

    /**
     * 记录步骤完成
     *
     * @param taskId 任务ID
     * @param stepId 步骤ID
     * @param stepName 步骤名称
     */
    public void recordStepCompletion(String taskId, String stepId, String stepName) {
        LoopProgress progress = activeLoops.get(taskId);
        if (progress == null) {
            return;
        }

        progress.incrementCompletedSteps();

        // 检查是否需要保存检查点
        if (progress.getCompletedStepsInCurrentCheckpoint() >= checkpointInterval) {
            saveCheckpointForTask(taskId, progress, "定期保存");
            progress.resetCompletedSteps();
        }

        // 更新任务进度
        updateTaskProgress(taskId);
    }

    /**
     * 检查是否应该退出循环
     *
     * @param taskId 任务ID
     * @return 是否应该退出
     */
    public boolean shouldExitLoop(String taskId) {
        LoopProgress progress = activeLoops.get(taskId);
        if (progress == null) {
            return true;
        }

        // 检查是否暂停或取消
        if (progress.isPaused() || progress.isCancelled()) {
            progress.setExitReason(progress.isPaused() ? "用户暂停" : "用户取消");
            return true;
        }

        // 检查是否所有任务都完成
        if (isAllTasksCompleted(taskId)) {
            progress.setExitReason("所有任务完成");
            return true;
        }

        // 检查是否达到最大迭代次数
        if (progress.getIterationCount() >= maxIterations) {
            progress.setExitReason("达到最大迭代次数");
            return true;
        }

        return false;
    }

    /**
     * 获取退出原因
     *
     * @param taskId 任务ID
     * @return 退出原因
     */
    public String getExitReason(String taskId) {
        LoopProgress progress = activeLoops.get(taskId);
        return progress != null ? progress.getExitReason() : "";
    }

    /**
     * 获取循环进度
     *
     * @param taskId 任务ID
     * @return 循环进度对象
     */
    public LoopProgress getLoopProgress(String taskId) {
        return activeLoops.get(taskId);
    }

    // ==================== 检查点相关 ====================

    /**
     * 为任务保存检查点
     *
     * @param taskId 任务ID
     * @param progress 循环进度
     * @param reason 保存原因
     * @return 检查点ID
     */
    @Transactional
    public String saveCheckpointForTask(String taskId, LoopProgress progress, String reason) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);

        if (optionalTask.isEmpty()) {
            logger.error("任务不存在，无法保存检查点: {}", taskId);
            return null;
        }

        LongTask task = optionalTask.get();

        // 获取任务项信息
        List<TaskItem> completedItems = taskItemRepository.findByTaskListIdAndStatus(
                task.getTaskListId(), TaskItemStatus.COMPLETED);
        List<TaskItem> pendingItems = taskItemRepository.findByTaskListIdAndStatus(
                task.getTaskListId(), TaskItemStatus.PENDING);

        // 转换为步骤列表
        List<String> completedSteps = completedItems.stream()
                .map(TaskItem::getTaskId)
                .toList();
        List<String> remainingSteps = pendingItems.stream()
                .map(TaskItem::getTaskId)
                .toList();

        // 创建检查点
        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                String.format("step-%d", progress.getIterationCount()),
                String.format("Iteration %d", progress.getIterationCount()),
                progress.getAgentId(),
                completedSteps,
                remainingSteps,
                Map.of("taskName", task.getTitle()),
                Map.of("iteration", progress.getIterationCount()),
                Map.of(),
                reason
        );

        progress.setLastCheckpointTime(Instant.now());
        progress.setLastCheckpointId(checkpoint.getCheckpointId());

        logger.info("保存检查点: taskId={}, checkpointId={}, reason={}",
                taskId, checkpoint.getCheckpointId(), reason);

        return checkpoint.getCheckpointId();
    }

    /**
     * 从检查点恢复
     *
     * @param taskId 任务ID
     * @param checkpointId 检查点ID
     * @param agentId Agent ID
     * @return 恢复后的循环进度
     */
    @Transactional
    public LoopProgress restoreFromCheckpoint(String taskId, String checkpointId, String agentId) {
        // 恢复检查点
        Checkpoint checkpoint = checkpointManager.restoreFromCheckpoint(checkpointId);

        // 获取任务
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            throw new RuntimeException("任务不存在: " + taskId);
        }

        LongTask task = optionalTask.get();

        // 更新任务状态
        task.setCheckpointId(checkpointId);
        task.setStatus(com.weiransoft.woagent.business.longtask.enums.LongTaskStatus.RUNNING);
        task.setCurrentAgentId(agentId);
        longTaskRepository.save(task);

        // 恢复任务项状态
        List<String> completedSteps = checkpointManager.getCompletedSteps(checkpoint);
        for (String stepId : completedSteps) {
            taskItemRepository.findById(stepId).ifPresent(item -> {
                item.setStatus(TaskItemStatus.COMPLETED);
                taskItemRepository.save(item);
            });
        }

        // 创建循环进度
        LoopProgress progress = new LoopProgress(taskId, agentId);
        progress.setLastCheckpointId(checkpointId);
        activeLoops.put(taskId, progress);

        logger.info("从检查点恢复: taskId={}, checkpointId={}", taskId, checkpointId);
        return progress;
    }

    // ==================== 进度跟踪 ====================

    /**
     * 更新任务进度
     *
     * @param taskId 任务ID
     */
    private void updateTaskProgress(String taskId) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);

        if (optionalTask.isEmpty()) {
            return;
        }

        LongTask task = optionalTask.get();

        if (task.getTaskListId() == null) {
            return;
        }

        // 获取统计信息
        int[] stats = taskListManager.getTaskListStatistics(task.getTaskListId());

        task.updateProgress(stats[1], stats[0]); // [总数, 已完成]

        longTaskRepository.save(task);
    }

    /**
     * 检查所有任务是否完成
     *
     * @param taskId 长程任务ID
     * @return 是否全部完成
     */
    private boolean isAllTasksCompleted(String taskId) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);

        if (optionalTask.isEmpty()) {
            return false;
        }

        LongTask task = optionalTask.get();

        if (task.getTaskListId() == null) {
            return false;
        }

        int[] stats = taskListManager.getTaskListStatistics(task.getTaskListId());
        return stats[1] == stats[0]; // 已完成数 == 总数
    }

    // ==================== 状态查询 ====================

    /**
     * 获取任务状态
     *
     * @param taskId 任务ID
     * @return 任务状态信息
     */
    public Map<String, Object> getTaskStatus(String taskId) {
        Optional<LongTask> optionalTask = longTaskRepository.findById(taskId);

        if (optionalTask.isEmpty()) {
            return Map.of("error", "任务不存在");
        }

        LongTask task = optionalTask.get();
        LoopProgress progress = activeLoops.get(taskId);

        return Map.of(
                "taskId", task.getTaskId(),
                "title", task.getTitle(),
                "status", task.getStatus(),
                "currentAgentId", task.getCurrentAgentId() != null ? task.getCurrentAgentId() : "",
                "progress", task.calculateProgress(),
                "completedSteps", task.getCompletedStepsCount(),
                "totalSteps", task.getTotalStepsCount(),
                "iterationCount", progress != null ? progress.getIterationCount() : 0,
                "isRunning", progress != null && !progress.isPaused() && !progress.isCancelled(),
                "exitReason", progress != null ? progress.getExitReason() : ""
        );
    }

    /**
     * 检查任务是否在运行
     *
     * @param taskId 任务ID
     * @return 是否在运行
     */
    public boolean isTaskRunning(String taskId) {
        LoopProgress progress = activeLoops.get(taskId);
        return progress != null && !progress.isPaused() && !progress.isCancelled();
    }

    /**
     * 获取活跃循环数量
     *
     * @return 活跃循环数量
     */
    public int getActiveLoopCount() {
        return activeLoops.size();
    }
}