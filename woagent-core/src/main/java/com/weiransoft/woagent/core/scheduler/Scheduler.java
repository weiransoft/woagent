package com.weiransoft.woagent.core.scheduler;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 调度器
 */
@Component
public class Scheduler {

    private final ScheduledExecutorService executorService;
    private final Map<String, ScheduledFuture<?>> tasks;

    /**
     * 构造方法
     */
    public Scheduler() {
        this.executorService = new ScheduledThreadPoolExecutor(10);
        this.tasks = new ConcurrentHashMap<>();
    }

    /**
     * 调度任务
     * @param taskId 任务ID
     * @param task 任务
     * @param delay 延迟时间
     * @param unit 时间单位
     * @return 是否成功
     */
    public Mono<Boolean> schedule(String taskId, Runnable task, long delay, TimeUnit unit) {
        ScheduledFuture<?> future = executorService.schedule(task, delay, unit);
        tasks.put(taskId, future);
        return Mono.just(true);
    }

    /**
     * 调度周期性任务
     * @param taskId 任务ID
     * @param task 任务
     * @param initialDelay 初始延迟
     * @param period 周期
     * @param unit 时间单位
     * @return 是否成功
     */
    public Mono<Boolean> scheduleAtFixedRate(String taskId, Runnable task, long initialDelay, long period, TimeUnit unit) {
        ScheduledFuture<?> future = executorService.scheduleAtFixedRate(task, initialDelay, period, unit);
        tasks.put(taskId, future);
        return Mono.just(true);
    }

    /**
     * 调度延迟周期性任务
     * @param taskId 任务ID
     * @param task 任务
     * @param initialDelay 初始延迟
     * @param delay 延迟
     * @param unit 时间单位
     * @return 是否成功
     */
    public Mono<Boolean> scheduleWithFixedDelay(String taskId, Runnable task, long initialDelay, long delay, TimeUnit unit) {
        ScheduledFuture<?> future = executorService.scheduleWithFixedDelay(task, initialDelay, delay, unit);
        tasks.put(taskId, future);
        return Mono.just(true);
    }

    /**
     * 取消任务
     * @param taskId 任务ID
     * @return 是否成功
     */
    public Mono<Boolean> cancelTask(String taskId) {
        ScheduledFuture<?> future = tasks.remove(taskId);
        if (future != null) {
            future.cancel(false);
            return Mono.just(true);
        }
        return Mono.just(false);
    }

    /**
     * 取消所有任务
     * @return 是否成功
     */
    public Mono<Boolean> cancelAllTasks() {
        tasks.values().forEach(future -> future.cancel(false));
        tasks.clear();
        return Mono.just(true);
    }

    /**
     * 检查任务是否存在
     * @param taskId 任务ID
     * @return 是否存在
     */
    public Mono<Boolean> exists(String taskId) {
        return Mono.just(tasks.containsKey(taskId));
    }

    /**
     * 获取任务数量
     * @return 任务数量
     */
    public Mono<Integer> getTaskCount() {
        return Mono.just(tasks.size());
    }

    /**
     * 关闭调度器
     * @return 是否成功
     */
    public Mono<Boolean> shutdown() {
        cancelAllTasks();
        executorService.shutdown();
        return Mono.just(true);
    }
}
