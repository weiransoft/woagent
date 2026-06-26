package com.weiransoft.woagent.core.memory.update;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

/**
 * 知识更新调度器
 * 负责定时调度知识更新任务
 */
@Component
public class UpdateScheduler {

    private static final Logger log = LoggerFactory.getLogger(UpdateScheduler.class);

    private final TaskScheduler taskScheduler;
    private final Map<String, ScheduledFuture<?>> scheduledTasks;
    private final Map<String, ScheduleConfig> scheduleConfigs;

    /**
     * 调度配置
     */
    public static class ScheduleConfig {
        private final String knowledgeId;
        private final Duration interval;
        private final Instant nextRunTime;
        private boolean enabled;

        public ScheduleConfig(String knowledgeId, Duration interval) {
            this.knowledgeId = knowledgeId;
            this.interval = interval;
            this.nextRunTime = Instant.now().plus(interval);
            this.enabled = true;
        }

        public String getKnowledgeId() {
            return knowledgeId;
        }

        public Duration getInterval() {
            return interval;
        }

        public Instant getNextRunTime() {
            return nextRunTime;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public UpdateScheduler() {
        this.taskScheduler = createTaskScheduler();
        this.scheduledTasks = new ConcurrentHashMap<>();
        this.scheduleConfigs = new ConcurrentHashMap<>();
    }

    /**
     * 创建任务调度器
     * @return TaskScheduler 实例
     */
    private TaskScheduler createTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("knowledge-update-scheduler-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        scheduler.initialize();
        log.info("创建知识更新调度器，线程池大小：4");
        return scheduler;
    }

    /**
     * 调度定时更新任务
     * @param knowledgeId 知识 ID
     * @param interval 更新间隔
     * @param updateTask 更新任务
     * @return 是否成功
     */
    public boolean schedule(String knowledgeId, Duration interval, Runnable updateTask) {
        if (knowledgeId == null || knowledgeId.trim().isEmpty()) {
            log.warn("知识 ID 不能为空");
            return false;
        }
        if (interval == null || interval.isNegative() || interval.isZero()) {
            log.warn("更新间隔必须为正数：{}", interval);
            return false;
        }
        if (updateTask == null) {
            log.warn("更新任务不能为空");
            return false;
        }
        if (scheduledTasks.containsKey(knowledgeId)) {
            log.warn("知识已存在调度任务：{}", knowledgeId);
            return false;
        }

        ScheduleConfig config = new ScheduleConfig(knowledgeId, interval);
        scheduleConfigs.put(knowledgeId, config);

        ScheduledFuture<?> future = taskScheduler.scheduleAtFixedRate(() -> {
            try {
                if (config.isEnabled()) {
                    log.info("执行定时知识更新：{}", knowledgeId);
                    updateTask.run();
                }
            } catch (Exception e) {
                log.error("执行知识更新失败：{} - {}", knowledgeId, e.getMessage(), e);
            }
        }, interval);

        scheduledTasks.put(knowledgeId, future);
        log.info("调度知识更新任务：{}, 间隔：{}", knowledgeId, interval);
        return true;
    }

    /**
     * 取消调度任务
     * @param knowledgeId 知识 ID
     * @return 是否成功
     */
    public boolean cancel(String knowledgeId) {
        ScheduledFuture<?> future = scheduledTasks.remove(knowledgeId);
        if (future != null) {
            future.cancel(false);
            scheduleConfigs.remove(knowledgeId);
            log.info("取消知识更新调度：{}", knowledgeId);
            return true;
        }
        return false;
    }

    /**
     * 暂停调度任务
     * @param knowledgeId 知识 ID
     * @return 是否成功
     */
    public boolean pause(String knowledgeId) {
        ScheduleConfig config = scheduleConfigs.get(knowledgeId);
        if (config != null) {
            config.setEnabled(false);
            log.info("暂停知识更新调度：{}", knowledgeId);
            return true;
        }
        return false;
    }

    /**
     * 恢复调度任务
     * @param knowledgeId 知识 ID
     * @return 是否成功
     */
    public boolean resume(String knowledgeId) {
        ScheduleConfig config = scheduleConfigs.get(knowledgeId);
        if (config != null) {
            config.setEnabled(true);
            log.info("恢复知识更新调度：{}", knowledgeId);
            return true;
        }
        return false;
    }

    /**
     * 获取所有调度配置
     * @return 调度配置映射
     */
    public Map<String, ScheduleConfig> getAllSchedules() {
        return new ConcurrentHashMap<>(scheduleConfigs);
    }

    /**
     * 获取调度任务状态
     * @param knowledgeId 知识 ID
     * @return 调度状态
     */
    public String getScheduleStatus(String knowledgeId) {
        ScheduledFuture<?> future = scheduledTasks.get(knowledgeId);
        ScheduleConfig config = scheduleConfigs.get(knowledgeId);

        if (future == null || config == null) {
            return "未调度";
        }

        if (!config.isEnabled()) {
            return "已暂停";
        }

        if (future.isCancelled()) {
            return "已取消";
        }

        if (future.isDone()) {
            return "已完成";
        }

        return "运行中";
    }

    /**
     * 关闭调度器
     */
    public void shutdown() {
        log.info("关闭知识更新调度器");
        scheduledTasks.forEach((key, future) -> future.cancel(true));
        scheduledTasks.clear();
        scheduleConfigs.clear();
        
        if (taskScheduler instanceof ThreadPoolTaskScheduler) {
            ((ThreadPoolTaskScheduler) taskScheduler).shutdown();
        }
    }
}
