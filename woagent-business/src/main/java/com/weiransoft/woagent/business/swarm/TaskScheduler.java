package com.weiransoft.woagent.business.swarm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 任务调度器
 * 管理任务队列和任务分配
 * 
 * 根据智能代理集群模块 PRD，TaskScheduler 负责：
 * - 任务调度和优先级管理
 * - 任务分配给合适的代理
 * - 任务状态跟踪
 * 
 * 线程安全说明：
 * - 使用 PriorityBlockingQueue 保证任务队列的线程安全
 * - 使用 ConcurrentHashMap 保证任务映射的线程安全
 */
@Component("swarmTaskScheduler")
public class TaskScheduler {

    private static final Logger logger = LoggerFactory.getLogger(TaskScheduler.class);

    /**
     * 最大并发任务数
     */
    private static final int MAX_CONCURRENT_TASKS = 10;

    /**
     * 任务队列（按优先级排序）
     */
    private final PriorityBlockingQueue<TaskQueueItem> taskQueue;

    /**
     * 所有任务映射
     */
    private final Map<String, TaskQueueItem> allTasks;

    /**
     * 运行中的任务
     */
    private final Map<String, TaskQueueItem> runningTasks;

    /**
     * 已完成的任务
     */
    private final Map<String, TaskQueueItem> completedTasks;

    /**
     * 当前并发任务数
     */
    private final AtomicInteger concurrentCount;

    /**
     * 构造方法
     */
    public TaskScheduler() {
        this.taskQueue = new PriorityBlockingQueue<>(100, 
                Comparator.comparingInt(t -> -t.getPriority().getLevel()));
        this.allTasks = new ConcurrentHashMap<>();
        this.runningTasks = new ConcurrentHashMap<>();
        this.completedTasks = new ConcurrentHashMap<>();
        this.concurrentCount = new AtomicInteger(0);
    }

    /**
     * 调度任务
     * 将任务加入队列等待执行
     * 
     * @param task 任务项
     * @return 任务 ID
     */
    public Mono<String> scheduleTask(TaskQueueItem task) {
        return Mono.fromCallable(() -> {
            if (task == null) {
                throw new IllegalArgumentException("任务不能为空");
            }

            allTasks.put(task.getTaskId(), task);
            taskQueue.offer(task);
            
            logger.info("调度任务: {} (优先级: {})", task.getName(), task.getPriority().getDisplayName());
            return task.getTaskId();
        });
    }

    /**
     * 调度任务（带参数）
     * 
     * @param name 任务名称
     * @param description 任务描述
     * @param taskType 任务类型
     * @param priority 优先级
     * @return 任务 ID
     */
    public Mono<String> scheduleTask(String name, String description, String taskType, 
                                       TaskQueueItem.Priority priority) {
        TaskQueueItem task = new TaskQueueItem(name, description, taskType, priority);
        return scheduleTask(task);
    }

    /**
     * 获取下一个待执行任务
     * 
     * @return 任务项 Mono，如果没有可用任务返回 Mono.empty()
     */
    public Mono<TaskQueueItem> getNextTask() {
        return Mono.fromCallable(() -> {
            // 检查并发限制
            if (concurrentCount.get() >= MAX_CONCURRENT_TASKS) {
                logger.debug("并发数已达上限: {}/{}", concurrentCount.get(), MAX_CONCURRENT_TASKS);
                return null;
            }

            TaskQueueItem task = taskQueue.poll();
            if (task != null) {
                concurrentCount.incrementAndGet();
                runningTasks.put(task.getTaskId(), task);
                task.start();
                logger.debug("获取任务: {} (并发数: {})", task.getName(), concurrentCount.get());
            } else {
                logger.debug("任务队列为空");
            }
            return task;
        }).flatMap(task -> {
            if (task == null) {
                return Mono.empty();
            }
            return Mono.just(task);
        });
    }

    /**
     * 取消任务
     * 
     * @param taskId 任务 ID
     * @return 是否成功
     */
    public Mono<Boolean> cancelTask(String taskId) {
        return Mono.fromCallable(() -> {
            TaskQueueItem task = allTasks.get(taskId);
            if (task == null) {
                return false;
            }

            // 如果任务在队列中，直接移除
            if (taskQueue.remove(task)) {
                task.cancel();
                completedTasks.put(taskId, task);
                logger.info("取消队列中的任务: {}", task.getName());
                return true;
            }

            // 如果任务正在运行，标记为取消
            if (runningTasks.containsKey(taskId)) {
                task.cancel();
                runningTasks.remove(taskId);
                completedTasks.put(taskId, task);
                concurrentCount.decrementAndGet();
                logger.info("取消运行中的任务: {}", task.getName());
                return true;
            }

            return false;
        });
    }

    /**
     * 完成任务
     * 
     * @param taskId 任务 ID
     * @param result 执行结果
     * @return 是否成功
     */
    public Mono<Boolean> completeTask(String taskId, Object result) {
        return Mono.fromCallable(() -> {
            TaskQueueItem task = runningTasks.get(taskId);
            if (task == null) {
                return false;
            }

            task.complete(result);
            runningTasks.remove(taskId);
            completedTasks.put(taskId, task);
            concurrentCount.decrementAndGet();
            
            logger.info("完成任务: {} (并发数: {})", task.getName(), concurrentCount.get());
            return true;
        });
    }

    /**
     * 任务失败
     * 
     * @param taskId 任务 ID
     * @param error 错误信息
     * @return 是否可以重试
     */
    public Mono<Boolean> failTask(String taskId, String error) {
        return Mono.fromCallable(() -> {
            TaskQueueItem task = runningTasks.get(taskId);
            if (task == null) {
                return false;
            }

            boolean canRetry = task.fail(error);
            runningTasks.remove(taskId);
            
            if (canRetry) {
                // 重新加入队列
                taskQueue.offer(task);
                logger.warn("任务失败，将重试: {} (重试次数: {})", task.getName(), task.getRetryCount());
            } else {
                completedTasks.put(taskId, task);
                logger.error("任务最终失败: {}", task.getName());
            }
            
            concurrentCount.decrementAndGet();
            return canRetry;
        });
    }

    /**
     * 获取任务状态
     * 
     * @param taskId 任务 ID
     * @return 任务项
     */
    public Mono<TaskQueueItem> getTask(String taskId) {
        return Mono.justOrEmpty(allTasks.get(taskId));
    }

    /**
     * 获取队列大小
     * 
     * @return 队列大小
     */
    public int getQueueSize() {
        return taskQueue.size();
    }

    /**
     * 获取运行中任务数
     * 
     * @return 运行中任务数
     */
    public int getRunningCount() {
        return runningTasks.size();
    }

    /**
     * 获取已完成任务数
     * 
     * @return 已完成任务数
     */
    public int getCompletedCount() {
        return completedTasks.size();
    }

    /**
     * 获取所有运行中的任务
     * 
     * @return 运行中任务列表
     */
    public Flux<TaskQueueItem> getRunningTasks() {
        return Flux.fromIterable(runningTasks.values());
    }

    /**
     * 获取所有待执行任务
     * 
     * @return 待执行任务列表
     */
    public Flux<TaskQueueItem> getQueuedTasks() {
        return Flux.fromIterable(taskQueue);
    }

    /**
     * 清理过期任务
     * 
     * @param maxAgeMs 最大存活时间（毫秒）
     * @return 清理数量
     */
    public Mono<Long> cleanupExpiredTasks(long maxAgeMs) {
        return Mono.fromCallable(() -> {
            Instant threshold = Instant.now().minusMillis(maxAgeMs);
            long removed = 0;

            // 清理队列中的过期任务
            Iterator<TaskQueueItem> iterator = taskQueue.iterator();
            while (iterator.hasNext()) {
                TaskQueueItem task = iterator.next();
                if (task.isOverdue() || task.getCreatedAt().isBefore(threshold)) {
                    iterator.remove();
                    task.cancel();
                    completedTasks.put(task.getTaskId(), task);
                    removed++;
                }
            }

            if (removed > 0) {
                logger.info("清理过期任务: {} 个", removed);
            }
            return removed;
        });
    }

    /**
     * 获取调度器统计信息
     * 
     * @return 统计信息
     */
    public Mono<SchedulerStats> getStats() {
        return Mono.fromCallable(() -> {
            SchedulerStats stats = new SchedulerStats();
            stats.setQueueSize(taskQueue.size());
            stats.setRunningCount(runningTasks.size());
            stats.setCompletedCount(completedTasks.size());
            stats.setConcurrentCount(concurrentCount.get());
            stats.setMaxConcurrent(MAX_CONCURRENT_TASKS);
            return stats;
        });
    }

    /**
     * 调度器统计信息
     */
    public static class SchedulerStats {
        private int queueSize;
        private int runningCount;
        private int completedCount;
        private int concurrentCount;
        private int maxConcurrent;

        public int getQueueSize() {
            return queueSize;
        }

        public void setQueueSize(int queueSize) {
            this.queueSize = queueSize;
        }

        public int getRunningCount() {
            return runningCount;
        }

        public void setRunningCount(int runningCount) {
            this.runningCount = runningCount;
        }

        public int getCompletedCount() {
            return completedCount;
        }

        public void setCompletedCount(int completedCount) {
            this.completedCount = completedCount;
        }

        public int getConcurrentCount() {
            return concurrentCount;
        }

        public void setConcurrentCount(int concurrentCount) {
            this.concurrentCount = concurrentCount;
        }

        public int getMaxConcurrent() {
            return maxConcurrent;
        }

        public void setMaxConcurrent(int maxConcurrent) {
            this.maxConcurrent = maxConcurrent;
        }
    }
}
