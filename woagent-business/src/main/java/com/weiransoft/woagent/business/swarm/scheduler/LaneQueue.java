package com.weiransoft.woagent.business.swarm.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 泳道队列
 * 支持多优先级通道的任务队列
 * 
 * 根据智能代理集群模块 PRD，LaneQueue 负责：
 * - 多优先级通道管理
 * - 公平调度
 * - 任务优先级提升
 * - 饥饿预防
 */
@Component
public class LaneQueue {

    private static final Logger logger = LoggerFactory.getLogger(LaneQueue.class);

    /**
     * 泳道定义
     */
    public enum Lane {
        CRITICAL(5, "紧急", "紧急任务通道"),
        HIGH(4, "高", "高优先级任务通道"),
        NORMAL(3, "普通", "普通任务通道"),
        LOW(2, "低", "低优先级任务通道"),
        BACKGROUND(1, "后台", "后台任务通道");

        private final int priority;
        private final String displayName;
        private final String description;

        Lane(int priority, String displayName, String description) {
            this.priority = priority;
            this.displayName = displayName;
            this.description = description;
        }

        public int getPriority() {
            return priority;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 各泳道队列
     */
    private final Map<Lane, PriorityBlockingQueue<LaneTask>> lanes;

    /**
     * 所有任务映射
     */
    private final Map<String, LaneTask> allTasks;

    /**
     * 泳道权重（用于公平调度）
     */
    private final Map<Lane, Integer> laneWeights;

    /**
     * 泳道计数器（用于公平调度）
     */
    private final Map<Lane, AtomicInteger> laneCounters;

    /**
     * 饥饿预防阈值（毫秒）
     */
    private long starvationThresholdMs = 30000; // 30 秒

    /**
     * 优先级提升阈值（毫秒）
     */
    private long priorityBoostThresholdMs = 10000; // 10 秒

    /**
     * 构造方法
     */
    public LaneQueue() {
        this.lanes = new ConcurrentHashMap<>();
        this.allTasks = new ConcurrentHashMap<>();
        this.laneWeights = new ConcurrentHashMap<>();
        this.laneCounters = new ConcurrentHashMap<>();

        // 初始化各泳道
        for (Lane lane : Lane.values()) {
            lanes.put(lane, new PriorityBlockingQueue<>(100, 
                    Comparator.comparingInt(t -> -t.getPriority())));
            laneWeights.put(lane, lane.getPriority());
            laneCounters.put(lane, new AtomicInteger(0));
        }
    }

    /**
     * 入队任务
     * 
     * @param task 任务
     * @return 任务 ID Mono
     */
    public Mono<String> enqueue(LaneTask task) {
        return Mono.fromCallable(() -> {
            if (task == null) {
                throw new IllegalArgumentException("任务不能为空");
            }

            Lane lane = task.getLane();
            lanes.get(lane).offer(task);
            allTasks.put(task.getTaskId(), task);

            logger.debug("任务入队: {} (泳道: {})", task.getTaskId(), lane.getDisplayName());
            return task.getTaskId();
        });
    }

    /**
     * 入队任务（便捷方法）
     * 
     * @param taskId 任务 ID
     * @param lane 泳道
     * @param priority 优先级
     * @param payload 负载
     * @return 任务 ID Mono
     */
    public Mono<String> enqueue(String taskId, Lane lane, int priority, Object payload) {
        LaneTask task = new LaneTask(taskId, lane, priority, payload);
        return enqueue(task);
    }

    /**
     * 出队任务
     * 使用加权公平调度算法
     * 
     * @return 任务 Mono
     */
    public Mono<LaneTask> dequeue() {
        return Mono.fromCallable(() -> {
            // 检查饥饿任务
            LaneTask starvedTask = checkStarvation();
            if (starvedTask != null) {
                logger.debug("处理饥饿任务: {}", starvedTask.getTaskId());
                return dequeueTask(starvedTask);
            }

            // 加权公平调度
            LaneTask task = weightedFairDequeue();
            if (task != null) {
                return dequeueTask(task);
            }

            return null;
        });
    }

    /**
     * 加权公平出队
     */
    private LaneTask weightedFairDequeue() {
        Lane selectedLane = null;
        double maxScore = -1;

        for (Lane lane : Lane.values()) {
            PriorityBlockingQueue<LaneTask> queue = lanes.get(lane);
            if (queue.isEmpty()) {
                continue;
            }

            // 计算调度分数
            int weight = laneWeights.get(lane);
            int counter = laneCounters.get(lane).get();
            double score = (double) weight / (1 + counter);

            if (score > maxScore) {
                maxScore = score;
                selectedLane = lane;
            }
        }

        if (selectedLane != null) {
            LaneTask task = lanes.get(selectedLane).poll();
            if (task != null) {
                laneCounters.get(selectedLane).incrementAndGet();
                return task;
            }
        }

        return null;
    }

    /**
     * 出队任务
     */
    private LaneTask dequeueTask(LaneTask task) {
        lanes.get(task.getLane()).remove(task);
        allTasks.remove(task.getTaskId());
        task.setDequeuedAt(Instant.now());
        logger.debug("任务出队: {} (泳道: {})", task.getTaskId(), task.getLane().getDisplayName());
        return task;
    }

    /**
     * 检查饥饿任务
     */
    private LaneTask checkStarvation() {
        Instant threshold = Instant.now().minusMillis(starvationThresholdMs);

        // 从低优先级泳道开始检查
        for (int i = Lane.values().length - 1; i >= 0; i--) {
            Lane lane = Lane.values()[i];
            PriorityBlockingQueue<LaneTask> queue = lanes.get(lane);

            for (LaneTask task : queue) {
                if (task.getEnqueuedAt().isBefore(threshold)) {
                    // 优先级提升
                    if (task.getEnqueuedAt().isBefore(
                            Instant.now().minusMillis(priorityBoostThresholdMs))) {
                        boostPriority(task);
                    }
                    return task;
                }
            }
        }

        return null;
    }

    /**
     * 提升优先级
     */
    private void boostPriority(LaneTask task) {
        Lane currentLane = task.getLane();
        Lane[] lanes = Lane.values();
        int currentIndex = currentLane.ordinal();

        if (currentIndex > 0) {
            Lane newLane = lanes[currentIndex - 1];
            task.setLane(newLane);
            task.setPriority(task.getPriority() + 1);
            logger.info("优先级提升: {} -> {} (任务: {})", 
                    currentLane.getDisplayName(), newLane.getDisplayName(), task.getTaskId());
        }
    }

    /**
     * 查看队首任务（不出队）
     * 
     * @return 任务 Mono
     */
    public Mono<LaneTask> peek() {
        return Mono.fromCallable(() -> {
            for (Lane lane : Lane.values()) {
                LaneTask task = lanes.get(lane).peek();
                if (task != null) {
                    return task;
                }
            }
            return null;
        });
    }

    /**
     * 移除任务
     * 
     * @param taskId 任务 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> remove(String taskId) {
        return Mono.fromCallable(() -> {
            LaneTask task = allTasks.get(taskId);
            if (task == null) {
                return false;
            }

            lanes.get(task.getLane()).remove(task);
            allTasks.remove(taskId);
            logger.debug("移除任务: {}", taskId);
            return true;
        });
    }

    /**
     * 获取任务
     * 
     * @param taskId 任务 ID
     * @return 任务 Mono
     */
    public Mono<LaneTask> getTask(String taskId) {
        return Mono.justOrEmpty(allTasks.get(taskId));
    }

    /**
     * 获取队列大小
     * 
     * @return 队列大小 Mono
     */
    public Mono<Integer> size() {
        return Mono.just(allTasks.size());
    }

    /**
     * 获取泳道大小
     * 
     * @param lane 泳道
     * @return 泳道大小 Mono
     */
    public Mono<Integer> laneSize(Lane lane) {
        return Mono.just(lanes.get(lane).size());
    }

    /**
     * 检查是否为空
     * 
     * @return 是否为空 Mono
     */
    public Mono<Boolean> isEmpty() {
        return Mono.just(allTasks.isEmpty());
    }

    /**
     * 清空队列
     */
    public void clear() {
        for (Lane lane : Lane.values()) {
            lanes.get(lane).clear();
        }
        allTasks.clear();
        logger.info("清空队列");
    }

    /**
     * 获取队列统计
     * 
     * @return 统计信息 Mono
     */
    public Mono<QueueStatistics> getStatistics() {
        return Mono.fromCallable(() -> {
            QueueStatistics stats = new QueueStatistics();
            stats.setTotalSize(allTasks.size());

            Map<Lane, Integer> laneSizes = new HashMap<>();
            for (Lane lane : Lane.values()) {
                laneSizes.put(lane, lanes.get(lane).size());
            }
            stats.setLaneSizes(laneSizes);

            return stats;
        });
    }

    /**
     * 设置饥饿预防阈值
     * 
     * @param thresholdMs 阈值（毫秒）
     */
    public void setStarvationThreshold(long thresholdMs) {
        this.starvationThresholdMs = thresholdMs;
    }

    /**
     * 设置优先级提升阈值
     * 
     * @param thresholdMs 阈值（毫秒）
     */
    public void setPriorityBoostThreshold(long thresholdMs) {
        this.priorityBoostThresholdMs = thresholdMs;
    }

    /**
     * 队列统计类
     */
    public static class QueueStatistics {
        private int totalSize;
        private Map<Lane, Integer> laneSizes;

        public int getTotalSize() { return totalSize; }
        public void setTotalSize(int totalSize) { this.totalSize = totalSize; }
        public Map<Lane, Integer> getLaneSizes() { return laneSizes; }
        public void setLaneSizes(Map<Lane, Integer> laneSizes) { this.laneSizes = laneSizes; }
    }
}
