package com.weiransoft.woagent.business.collaboration;

import org.slf4j.Logger;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.weiransoft.woagent.core.collaboration.ResourceUpdateTask;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 批量合并处理器
 * 用于处理批量任务的合并操作
 */
@Component
public class BatchMergeProcessor {

    private static final Logger logger = LoggerFactory.getLogger(BatchMergeProcessor.class);

    /**
     * 批量处理队列
     */
    private final ConcurrentLinkedQueue<ResourceUpdateTask> batchQueue;

    /**
     * 批处理大小
     */
    private static final int BATCH_SIZE = 10;

    /**
     * 构造方法
     */
    public BatchMergeProcessor() {
        this.batchQueue = new ConcurrentLinkedQueue<>();
    }

    /**
     * 添加任务到批处理队列
     * @param task 资源更新任务
     */
    public void addTask(ResourceUpdateTask task) {
        batchQueue.offer(task);
        logger.debug("添加任务到批处理队列: {}", task.getId());
        
        // 检查是否达到批处理大小
        if (batchQueue.size() >= BATCH_SIZE) {
            processBatch();
        }
    }

    /**
     * 处理批处理任务
     */
    public void processBatch() {
        logger.info("开始处理批处理任务，队列大小: {}", batchQueue.size());
        
        int processedCount = 0;
        while (!batchQueue.isEmpty() && processedCount < BATCH_SIZE) {
            ResourceUpdateTask task = batchQueue.poll();
            if (task != null) {
                processTask(task);
                processedCount++;
            }
        }
        
        logger.info("批处理完成，处理任务数: {}", processedCount);
    }

    /**
     * 处理单个任务
     * @param task 资源更新任务
     */
    private void processTask(ResourceUpdateTask task) {
        try {
            logger.debug("处理任务：{}", task.getId());
            // 这里可以实现具体的处理逻辑
            task.setStatus(TaskStatus.IN_PROGRESS);
            
            // 模拟处理时间
            Thread.sleep(100);
            
            task.setStatus(TaskStatus.COMPLETED);
            logger.debug("任务处理完成：{}", task.getId());
        } catch (Exception e) {
            task.setStatus(TaskStatus.FAILED);
            logger.error("任务处理失败：{}", task.getId(), e);
        }
    }

    /**
     * 处理指定的任务列表
     * @param tasks 任务列表
     * @return 处理结果
     */
    public Mono<Void> processTasks(List<ResourceUpdateTask> tasks) {
        return Mono.fromRunnable(() -> {
            for (ResourceUpdateTask task : tasks) {
                processTask(task);
            }
        });
    }

    /**
     * 获取队列大小
     * @return 队列大小
     */
    public int getQueueSize() {
        return batchQueue.size();
    }

    /**
     * 清空队列
     */
    public void clearQueue() {
        batchQueue.clear();
        logger.debug("清空批处理队列");
    }
}
