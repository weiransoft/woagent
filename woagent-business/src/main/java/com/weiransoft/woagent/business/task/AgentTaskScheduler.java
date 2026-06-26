package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.core.agent.AgentManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 智能体任务调度器
 * 负责智能体任务的调度、周期性任务管理和事件驱动机制
 * 
 * 主要职责：
 * - 调度智能体执行任务
 * - 管理周期性系统任务
 * - 提供任务更新事件通知机制
 * 
 * @author WoAgent Team
 * @version 2.0
 */
@Component("agentTaskScheduler")
public class AgentTaskScheduler {

    private static final Logger logger = LoggerFactory.getLogger(AgentTaskScheduler.class);

    /**
     * 调度器线程池
     */
    private final ScheduledExecutorService scheduler;

    /**
     * 周期性任务存储
     */
    private final Map<String, ScheduledFuture<?>> periodicTasks;

    /**
     * 事件监听器
     */
    private final List<TaskEventListener> eventListeners;

    /**
     * 构造方法
     */
    public AgentTaskScheduler() {
        this.scheduler = Executors.newScheduledThreadPool(10, new ThreadFactory() {
            private final AtomicInteger threadCounter = new AtomicInteger(0);
            @Override
            public Thread newThread(Runnable r) {
                return new Thread(r, "task-scheduler-" + threadCounter.incrementAndGet());
            }
        });
        this.periodicTasks = new ConcurrentHashMap<>();
        this.eventListeners = new CopyOnWriteArrayList<>();
        
        logger.info("任务调度器初始化完成");
    }

    /**
     * 启动调度器
     */
    public Mono<Boolean> start() {
        return Mono.fromCallable(() -> {
            logger.info("启动任务调度器");
            // 启动系统级周期性任务
            scheduleSystemTasks();
            return true;
        });
    }

    /**
     * 停止调度器
     */
    public Mono<Boolean> stop() {
        return Mono.fromCallable(() -> {
            logger.info("停止任务调度器");
            // 取消所有周期性任务
            periodicTasks.values().forEach(future -> future.cancel(true));
            periodicTasks.clear();
            // 关闭线程池
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(60, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
            return true;
        });
    }

    /**
     * 调度系统级任务
     */
    private void scheduleSystemTasks() {
        // 每小时执行一次记忆卫生
        schedulePeriodicTask("memory_hygiene", 
                this::performMemoryHygiene, 
                Duration.ofHours(1), 
                Duration.ofHours(1));
        
        // 每天执行一次任务清理
        schedulePeriodicTask("task_cleanup", 
                this::cleanupTasks, 
                Duration.ofDays(1), 
                Duration.ofDays(1));
        
        // 每30分钟执行一次智能体状态检查
        schedulePeriodicTask("agent_status_check", 
                this::checkAgentStatus, 
                Duration.ofMinutes(30), 
                Duration.ofMinutes(30));
    }

    /**
     * 执行记忆卫生
     */
    private void performMemoryHygiene() {
        logger.info("执行系统记忆卫生任务");
        // 这里应该调用记忆卫生工具
    }

    /**
     * 清理任务
     */
    private void cleanupTasks() {
        logger.info("执行系统任务清理");
        // 清理过期任务
    }

    /**
     * 检查智能体状态
     */
    private void checkAgentStatus() {
        logger.info("执行智能体状态检查");
        // 检查智能体状态
    }

    /**
     * 调度周期性任务
     * @param taskId 任务ID
     * @param task 任务函数
     * @param initialDelay 初始延迟
     * @param period 周期
     * @return 任务ID
     */
    public String schedulePeriodicTask(String taskId, Runnable task, Duration initialDelay, Duration period) {
        logger.info("调度周期性任务: {}，初始延迟: {}，周期: {}", taskId, initialDelay, period);
        
        // 取消已存在的同名任务
        if (periodicTasks.containsKey(taskId)) {
            periodicTasks.get(taskId).cancel(true);
        }
        
        // 调度新任务
        ScheduledFuture<?> future = scheduler.scheduleAtFixedRate(() -> {
            try {
                logger.debug("执行周期性任务: {}", taskId);
                task.run();
                // 触发任务执行事件
                fireTaskExecutedEvent(taskId, TaskEventType.PERIODIC);
            } catch (Exception e) {
                logger.error("执行周期性任务失败: {}", taskId, e);
                // 触发任务失败事件
                fireTaskFailedEvent(taskId, e.getMessage());
            }
        }, initialDelay.toMillis(), period.toMillis(), TimeUnit.MILLISECONDS);
        
        periodicTasks.put(taskId, future);
        return taskId;
    }

    /**
     * 调度延迟任务
     * @param taskId 任务ID
     * @param task 任务函数
     * @param delay 延迟时间
     * @return 任务ID
     */
    public String scheduleDelayedTask(String taskId, Runnable task, Duration delay) {
        logger.info("调度延迟任务: {}，延迟: {}", taskId, delay);
        
        scheduler.schedule(() -> {
            try {
                logger.debug("执行延迟任务: {}", taskId);
                task.run();
                // 触发任务执行事件
                fireTaskExecutedEvent(taskId, TaskEventType.DELAYED);
            } catch (Exception e) {
                logger.error("执行延迟任务失败: {}", taskId, e);
                // 触发任务失败事件
                fireTaskFailedEvent(taskId, e.getMessage());
            }
        }, delay.toMillis(), TimeUnit.MILLISECONDS);
        
        return taskId;
    }

    /**
     * 取消周期性任务
     * @param taskId 任务ID
     * @return 是否成功
     */
    public Mono<Boolean> cancelPeriodicTask(String taskId) {
        return Mono.fromCallable(() -> {
            logger.info("取消周期性任务: {}", taskId);
            ScheduledFuture<?> future = periodicTasks.remove(taskId);
            if (future != null) {
                boolean cancelled = future.cancel(true);
                logger.info("取消任务结果: {}", cancelled);
                return cancelled;
            }
            return false;
        });
    }

    /**
     * 注册事件监听器
     * @param listener 事件监听器
     */
    public void registerEventListener(TaskEventListener listener) {
        eventListeners.add(listener);
        logger.info("注册任务事件监听器: {}", listener.getClass().getSimpleName());
    }

    /**
     * 注销事件监听器
     * @param listener 事件监听器
     */
    public void unregisterEventListener(TaskEventListener listener) {
        eventListeners.remove(listener);
        logger.info("注销任务事件监听器: {}", listener.getClass().getSimpleName());
    }

    /**
     * 触发任务创建事件
     * @param task 任务
     */
    public void fireTaskCreatedEvent(Task task) {
        TaskEvent event = new TaskEvent(TaskEventType.CREATED, task);
        eventListeners.forEach(listener -> {
            try {
                listener.onTaskCreated(event);
            } catch (Exception e) {
                logger.error("事件监听器执行失败", e);
            }
        });
    }

    /**
     * 触发任务更新事件
     * @param task 任务
     */
    public void fireTaskUpdatedEvent(Task task) {
        TaskEvent event = new TaskEvent(TaskEventType.UPDATED, task);
        eventListeners.forEach(listener -> {
            try {
                listener.onTaskUpdated(event);
            } catch (Exception e) {
                logger.error("事件监听器执行失败", e);
            }
        });
    }

    /**
     * 触发任务执行事件
     * @param taskId 任务ID
     * @param eventType 事件类型
     */
    public void fireTaskExecutedEvent(String taskId, TaskEventType eventType) {
        TaskEvent event = new TaskEvent(eventType, null);
        event.setTaskId(taskId);
        eventListeners.forEach(listener -> {
            try {
                listener.onTaskExecuted(event);
            } catch (Exception e) {
                logger.error("事件监听器执行失败", e);
            }
        });
    }

    /**
     * 触发任务失败事件
     * @param taskId 任务ID
     * @param errorMessage 错误信息
     */
    public void fireTaskFailedEvent(String taskId, String errorMessage) {
        TaskEvent event = new TaskEvent(TaskEventType.FAILED, null);
        event.setTaskId(taskId);
        event.setErrorMessage(errorMessage);
        eventListeners.forEach(listener -> {
            try {
                listener.onTaskFailed(event);
            } catch (Exception e) {
                logger.error("事件监听器执行失败", e);
            }
        });
    }

    /**
     * 触发任务完成事件
     * @param task 任务
     */
    public void fireTaskCompletedEvent(Task task) {
        TaskEvent event = new TaskEvent(TaskEventType.COMPLETED, task);
        eventListeners.forEach(listener -> {
            try {
                listener.onTaskCompleted(event);
            } catch (Exception e) {
                logger.error("事件监听器执行失败", e);
            }
        });
    }

    /**
     * 为团队成员智能体调度角色任务
     * @param agentId 智能体ID
     * @param role 角色
     */
    public Mono<Boolean> scheduleAgentRoleTasks(String agentId, String role) {
        return Mono.fromCallable(() -> {
            logger.info("为智能体 {} 调度角色任务: {}", agentId, role);
            
            // 根据角色调度不同的任务
            switch (role.toLowerCase()) {
                case "product_owner":
                    scheduleProductOwnerTasks(agentId);
                    break;
                case "scrum_master":
                    scheduleScrumMasterTasks(agentId);
                    break;
                case "developer":
                    scheduleDeveloperTasks(agentId);
                    break;
                case "tester":
                    scheduleTesterTasks(agentId);
                    break;
                case "devops":
                    scheduleDevOpsTasks(agentId);
                    break;
                default:
                    logger.warn("未知角色: {}", role);
                    break;
            }
            
            return true;
        });
    }

    /**
     * 调度产品负责人任务
     * @param agentId 智能体ID
     */
    private void scheduleProductOwnerTasks(String agentId) {
        // 每天检查产品待办列表
        schedulePeriodicTask("po_backlog_check_" + agentId,
                () -> checkProductBacklog(agentId),
                Duration.ofHours(24),
                Duration.ofHours(24));
        
        // 每周进行需求分析
        schedulePeriodicTask("po_requirements_analysis_" + agentId,
                () -> analyzeRequirements(agentId),
                Duration.ofDays(7),
                Duration.ofDays(7));
    }

    /**
     * 调度Scrum Master任务
     * @param agentId 智能体ID
     */
    private void scheduleScrumMasterTasks(String agentId) {
        // 每天检查团队状态
        schedulePeriodicTask("sm_team_check_" + agentId,
                () -> checkTeamStatus(agentId),
                Duration.ofHours(24),
                Duration.ofHours(24));
        
        // 每两周进行 retrospective
        schedulePeriodicTask("sm_retrospective_" + agentId,
                () -> conductRetrospective(agentId),
                Duration.ofDays(14),
                Duration.ofDays(14));
    }

    /**
     * 调度开发人员任务
     * @param agentId 智能体ID
     */
    private void scheduleDeveloperTasks(String agentId) {
        // 每天更新开发进度
        schedulePeriodicTask("dev_progress_update_" + agentId,
                () -> updateDevelopmentProgress(agentId),
                Duration.ofHours(24),
                Duration.ofHours(24));
        
        // 每周进行代码审查
        schedulePeriodicTask("dev_code_review_" + agentId,
                () -> conductCodeReview(agentId),
                Duration.ofDays(7),
                Duration.ofDays(7));
    }

    /**
     * 调度测试人员任务
     * @param agentId 智能体ID
     */
    private void scheduleTesterTasks(String agentId) {
        // 每天执行回归测试
        schedulePeriodicTask("tester_regression_test_" + agentId,
                () -> runRegressionTests(agentId),
                Duration.ofHours(24),
                Duration.ofHours(24));
        
        // 每周更新测试计划
        schedulePeriodicTask("tester_plan_update_" + agentId,
                () -> updateTestPlan(agentId),
                Duration.ofDays(7),
                Duration.ofDays(7));
    }

    /**
     * 调度DevOps任务
     * @param agentId 智能体ID
     */
    private void scheduleDevOpsTasks(String agentId) {
        // 每小时检查系统状态
        schedulePeriodicTask("devops_system_check_" + agentId,
                () -> checkSystemStatus(agentId),
                Duration.ofHours(1),
                Duration.ofHours(1));
        
        // 每天进行部署准备
        schedulePeriodicTask("devops_deployment_prep_" + agentId,
                () -> prepareDeployment(agentId),
                Duration.ofHours(24),
                Duration.ofHours(24));
    }

    /**
     * 检查产品待办列表
     * @param agentId 智能体ID
     */
    private void checkProductBacklog(String agentId) {
        logger.info("产品负责人智能体 {} 检查产品待办列表", agentId);
        // 实现待办列表检查逻辑
    }

    /**
     * 分析需求
     * @param agentId 智能体ID
     */
    private void analyzeRequirements(String agentId) {
        logger.info("产品负责人智能体 {} 分析需求", agentId);
        // 实现需求分析逻辑
    }

    /**
     * 检查团队状态
     * @param agentId 智能体ID
     */
    private void checkTeamStatus(String agentId) {
        logger.info("Scrum Master智能体 {} 检查团队状态", agentId);
        // 实现团队状态检查逻辑
    }

    /**
     * 进行回顾会议
     * @param agentId 智能体ID
     */
    private void conductRetrospective(String agentId) {
        logger.info("Scrum Master智能体 {} 进行回顾会议", agentId);
        // 实现回顾会议逻辑
    }

    /**
     * 更新开发进度
     * @param agentId 智能体ID
     */
    private void updateDevelopmentProgress(String agentId) {
        logger.info("开发人员智能体 {} 更新开发进度", agentId);
        // 实现开发进度更新逻辑
    }

    /**
     * 进行代码审查
     * @param agentId 智能体ID
     */
    private void conductCodeReview(String agentId) {
        logger.info("开发人员智能体 {} 进行代码审查", agentId);
        // 实现代码审查逻辑
    }

    /**
     * 执行回归测试
     * @param agentId 智能体ID
     */
    private void runRegressionTests(String agentId) {
        logger.info("测试人员智能体 {} 执行回归测试", agentId);
        // 实现回归测试逻辑
    }

    /**
     * 更新测试计划
     * @param agentId 智能体ID
     */
    private void updateTestPlan(String agentId) {
        logger.info("测试人员智能体 {} 更新测试计划", agentId);
        // 实现测试计划更新逻辑
    }

    /**
     * 检查系统状态
     * @param agentId 智能体ID
     */
    private void checkSystemStatus(String agentId) {
        logger.info("DevOps智能体 {} 检查系统状态", agentId);
        // 实现系统状态检查逻辑
    }

    /**
     * 准备部署
     * @param agentId 智能体ID
     */
    private void prepareDeployment(String agentId) {
        logger.info("DevOps智能体 {} 准备部署", agentId);
        // 实现部署准备逻辑
    }

    /**
     * 获取周期性任务列表
     * @return 周期性任务列表
     */
    public Mono<List<String>> getPeriodicTasks() {
        return Mono.just(new ArrayList<>(periodicTasks.keySet()));
    }

    /**
     * 任务事件类型
     */
    public enum TaskEventType {
        CREATED,        // 任务创建
        UPDATED,        // 任务更新
        EXECUTED,       // 任务执行
        COMPLETED,      // 任务完成
        FAILED,         // 任务失败
        PERIODIC,       // 周期性任务
        DELAYED         // 延迟任务
    }

    /**
     * 任务事件
     */
    public static class TaskEvent {
        private final TaskEventType type;
        private final Task task;
        private String taskId;
        private String errorMessage;
        private final LocalDateTime timestamp;

        public TaskEvent(TaskEventType type, Task task) {
            this.type = type;
            this.task = task;
            this.timestamp = LocalDateTime.now();
            if (task != null) {
                this.taskId = task.getId();
            }
        }

        public TaskEventType getType() { return type; }
        public Task getTask() { return task; }
        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        public LocalDateTime getTimestamp() { return timestamp; }
    }

    /**
     * 任务事件监听器
     */
    public interface TaskEventListener {
        default void onTaskCreated(TaskEvent event) {}
        default void onTaskUpdated(TaskEvent event) {}
        default void onTaskExecuted(TaskEvent event) {}
        default void onTaskCompleted(TaskEvent event) {}
        default void onTaskFailed(TaskEvent event) {}
    }
}
