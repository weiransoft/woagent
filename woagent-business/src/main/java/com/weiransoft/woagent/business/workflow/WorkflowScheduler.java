package com.weiransoft.woagent.business.workflow;

import org.quartz.*;
import org.quartz.impl.StdSchedulerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 工作流调度器，支持基于 cron 表达式和固定间隔的调度
 */
@Component
public class WorkflowScheduler {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowScheduler.class);

    /**
     * 调度类型
     */
    public enum ScheduleType {
        /**
         * 基于 cron 表达式
         */
        CRON,
        /**
         * 基于固定间隔（秒）
         */
        FIXED_RATE
    }

    private final Scheduler scheduler;
    private final Map<String, WorkflowSchedule> schedules;
    private final AtomicBoolean running;
    private final WorkflowManager workflowManager;

    /**
     * 构造方法
     * @param workflowManager 工作流管理器
     * @throws SchedulerException 调度器异常
     */
    public WorkflowScheduler(WorkflowManager workflowManager) throws SchedulerException {
        this.scheduler = StdSchedulerFactory.getDefaultScheduler();
        this.schedules = new ConcurrentHashMap<>();
        this.running = new AtomicBoolean(true);
        this.workflowManager = workflowManager;
        // 将 workflowScheduler 放入调度器的上下文中，以便 WorkflowJob 能够访问它
        this.scheduler.getContext().put("workflowScheduler", this);
        this.scheduler.start();
    }

    /**
     * 调度工作流
     * @param workflowId 工作流ID
     * @param scheduleType 调度类型
     * @param scheduleExpression 调度表达式（cron 表达式或固定间隔秒数）
     * @param context 执行上下文
     * @param maxExecutions 最大执行次数（-1 表示无限）
     * @param maxFailures 最大失败次数（-1 表示无限）
     * @return 调度ID
     */
    public Mono<String> scheduleWorkflow(String workflowId, ScheduleType scheduleType, String scheduleExpression, Map<String, Object> context, int maxExecutions, int maxFailures) {
        String scheduleId = java.util.UUID.randomUUID().toString();
        
        try {
            JobDetail jobDetail = JobBuilder.newJob(WorkflowJob.class)
                    .withIdentity(scheduleId)
                    .build();
            
            jobDetail.getJobDataMap().put("workflowId", workflowId);
            jobDetail.getJobDataMap().put("scheduleId", scheduleId);
            jobDetail.getJobDataMap().put("context", context);
            jobDetail.getJobDataMap().put("workflowManager", workflowManager);
            
            Trigger trigger;
            if (scheduleType == ScheduleType.CRON) {
                // 基于 cron 表达式调度
                trigger = TriggerBuilder.newTrigger()
                        .withIdentity(scheduleId)
                        .withSchedule(CronScheduleBuilder.cronSchedule(scheduleExpression))
                        .build();
            } else {
                // 基于固定间隔调度
                int intervalSeconds = Integer.parseInt(scheduleExpression);
                trigger = TriggerBuilder.newTrigger()
                        .withIdentity(scheduleId)
                        .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                                .withIntervalInSeconds(intervalSeconds)
                                .repeatForever())
                        .build();
            }
            
            scheduler.scheduleJob(jobDetail, trigger);
            
            WorkflowSchedule schedule = new WorkflowSchedule(
                    scheduleId,
                    workflowId,
                    scheduleType,
                    scheduleExpression,
                    context,
                    maxExecutions,
                    maxFailures,
                    0,
                    0,
                    trigger.getNextFireTime()
            );
            
            schedules.put(scheduleId, schedule);
            
            return Mono.just(scheduleId);
        } catch (SchedulerException e) {
            return Mono.error(e);
        }
    }

    /**
     * 取消调度
     * @param scheduleId 调度ID
     * @return 是否成功
     */
    public Mono<Boolean> unscheduleWorkflow(String scheduleId) {
        try {
            boolean success = scheduler.deleteJob(new JobKey(scheduleId));
            if (success) {
                schedules.remove(scheduleId);
            }
            return Mono.just(success);
        } catch (SchedulerException e) {
            return Mono.error(e);
        }
    }

    /**
     * 获取调度信息
     * @param scheduleId 调度ID
     * @return 调度信息
     */
    public Mono<WorkflowSchedule> getSchedule(String scheduleId) {
        return Mono.justOrEmpty(schedules.get(scheduleId));
    }

    /**
     * 获取所有调度信息
     * @return 调度信息映射
     */
    public Mono<Map<String, WorkflowSchedule>> getAllSchedules() {
        return Mono.just(schedules);
    }

    /**
     * 计算下次执行时间
     * @param scheduleType 调度类型
     * @param scheduleExpression 调度表达式
     * @return 下次执行时间
     */
    public Mono<Date> calculateNextRun(ScheduleType scheduleType, String scheduleExpression) {
        try {
            if (scheduleType == ScheduleType.CRON) {
                CronExpression cronExpression = new CronExpression(scheduleExpression);
                return Mono.just(cronExpression.getNextValidTimeAfter(new Date()));
            } else {
                int intervalSeconds = Integer.parseInt(scheduleExpression);
                return Mono.just(new Date(System.currentTimeMillis() + intervalSeconds * 1000));
            }
        } catch (Exception e) {
            return Mono.error(e);
        }
    }

    /**
     * 启动调度器
     * @return 是否成功
     */
    public Mono<Boolean> start() {
        try {
            if (!scheduler.isStarted()) {
                scheduler.start();
                running.set(true);
            }
            return Mono.just(true);
        } catch (SchedulerException e) {
            return Mono.error(e);
        }
    }

    /**
     * 停止调度器
     * @return 是否成功
     */
    public Mono<Boolean> stop() {
        try {
            if (scheduler.isStarted()) {
                scheduler.standby();
                running.set(false);
            }
            return Mono.just(true);
        } catch (SchedulerException e) {
            return Mono.error(e);
        }
    }

    /**
     * 关闭调度器
     * @return 是否成功
     */
    public Mono<Boolean> shutdown() {
        try {
            scheduler.shutdown();
            running.set(false);
            schedules.clear();
            return Mono.just(true);
        } catch (SchedulerException e) {
            return Mono.error(e);
        }
    }

    /**
     * 更新调度执行统计信息
     * @param scheduleId 调度ID
     * @param success 是否成功
     */
    public void updateExecutionStats(String scheduleId, boolean success) {
        WorkflowSchedule schedule = schedules.get(scheduleId);
        if (schedule != null) {
            if (success) {
                schedule.incrementExecutionCount();
            } else {
                schedule.incrementFailureCount();
            }
            
            // 检查是否达到最大执行次数或最大失败次数
            if ((schedule.getMaxExecutions() > 0 && schedule.getExecutionCount() >= schedule.getMaxExecutions()) ||
                    (schedule.getMaxFailures() > 0 && schedule.getFailureCount() >= schedule.getMaxFailures())) {
                // 取消调度
                unscheduleWorkflow(scheduleId).subscribe();
            }
        }
    }

    /**
     * 工作流调度信息
     */
    public static class WorkflowSchedule {
        private final String scheduleId;
        private final String workflowId;
        private final ScheduleType scheduleType;
        private final String scheduleExpression;
        private final Map<String, Object> context;
        private final int maxExecutions;
        private final int maxFailures;
        private int executionCount;
        private int failureCount;
        private Date nextRunTime;

        public WorkflowSchedule(String scheduleId, String workflowId, ScheduleType scheduleType, String scheduleExpression, Map<String, Object> context, int maxExecutions, int maxFailures, int executionCount, int failureCount, Date nextRunTime) {
            this.scheduleId = scheduleId;
            this.workflowId = workflowId;
            this.scheduleType = scheduleType;
            this.scheduleExpression = scheduleExpression;
            this.context = context;
            this.maxExecutions = maxExecutions;
            this.maxFailures = maxFailures;
            this.executionCount = executionCount;
            this.failureCount = failureCount;
            this.nextRunTime = nextRunTime;
        }

        public String getScheduleId() {
            return scheduleId;
        }

        public String getWorkflowId() {
            return workflowId;
        }

        public ScheduleType getScheduleType() {
            return scheduleType;
        }

        public String getScheduleExpression() {
            return scheduleExpression;
        }

        public Map<String, Object> getContext() {
            return context;
        }

        public int getMaxExecutions() {
            return maxExecutions;
        }

        public int getMaxFailures() {
            return maxFailures;
        }

        public int getExecutionCount() {
            return executionCount;
        }

        public void incrementExecutionCount() {
            this.executionCount++;
        }

        public int getFailureCount() {
            return failureCount;
        }

        public void incrementFailureCount() {
            this.failureCount++;
        }

        public Date getNextRunTime() {
            return nextRunTime;
        }

        public void setNextRunTime(Date nextRunTime) {
            this.nextRunTime = nextRunTime;
        }
    }

    /**
     * 工作流任务
     */
    @SuppressWarnings("unchecked")
    public static class WorkflowJob implements Job {
        @Override
        public void execute(JobExecutionContext context) throws JobExecutionException {
            JobDataMap jobDataMap = context.getMergedJobDataMap();
            String workflowId = jobDataMap.getString("workflowId");
            String scheduleId = jobDataMap.getString("scheduleId");
            Map<String, Object> executionContext = (Map<String, Object>) jobDataMap.get("context");
            WorkflowManager workflowManager = (WorkflowManager) jobDataMap.get("workflowManager");

            try {
                // 执行工作流
                workflowManager.executeWorkflow(workflowId, executionContext).subscribe(
                        execution -> {
                            // 工作流执行成功
                            try {
                                if (context.getScheduler().getContext().containsKey("workflowScheduler")) {
                                    WorkflowScheduler scheduler = (WorkflowScheduler) context.getScheduler().getContext().get("workflowScheduler");
                                    scheduler.updateExecutionStats(scheduleId, true);
                                }
                            } catch (org.quartz.SchedulerException e) {
                                logger.error("获取调度器上下文失败: {}", e.getMessage(), e);
                            }
                        },
                        error -> {
                            // 工作流执行失败
                            try {
                                if (context.getScheduler().getContext().containsKey("workflowScheduler")) {
                                    WorkflowScheduler scheduler = (WorkflowScheduler) context.getScheduler().getContext().get("workflowScheduler");
                                    scheduler.updateExecutionStats(scheduleId, false);
                                }
                            } catch (org.quartz.SchedulerException e) {
                                logger.error("获取调度器上下文失败: {}", e.getMessage(), e);
                            }
                        }
                );
            } catch (Exception e) {
                throw new JobExecutionException(e);
            }
        }
    }
}
