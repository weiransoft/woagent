package com.weiransoft.woagent.business.swarm.communication;

import com.weiransoft.woagent.business.swarm.store.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 优先级消息队列
 * 
 * 实现基于优先级的消息队列，支持不同优先级消息的排序和调度
 * 
 * 核心功能：
 * 1. 支持 4 个优先级（紧急、高、普通、低）
 * 2. 自动按优先级排序
 * 3. 支持阻塞和非阻塞读取
 * 4. 线程安全
 * 5. 提供队列统计信息
 * 
 * @since 1.0.0
 */
@Component
public class PriorityMessageQueue {

    private static final Logger log = LoggerFactory.getLogger(PriorityMessageQueue.class);

    /**
     * 消息包装器，包含优先级和消息内容
     */
    private static class PriorityMessage implements Comparable<PriorityMessage> {
        private final ChatMessage message;
        private final AgentCommunication.MessagePriority priority;
        private final long timestamp;
        private final int sequenceNumber;

        private static final AtomicInteger sequenceGenerator = new AtomicInteger(0);

        public PriorityMessage(ChatMessage message, AgentCommunication.MessagePriority priority) {
            this.message = message;
            this.priority = priority;
            this.timestamp = System.currentTimeMillis();
            this.sequenceNumber = sequenceGenerator.getAndIncrement();
        }

        @Override
        public int compareTo(PriorityMessage other) {
            // 首先按优先级排序（优先级高的在前）
            int priorityCompare = Integer.compare(other.priority.getLevel(), this.priority.getLevel());
            if (priorityCompare != 0) {
                return priorityCompare;
            }
            // 优先级相同时，按时间戳排序（早的在前）
            int timeCompare = Long.compare(this.timestamp, other.timestamp);
            if (timeCompare != 0) {
                return timeCompare;
            }
            // 时间戳相同时，按序列号排序
            return Integer.compare(this.sequenceNumber, other.sequenceNumber);
        }

        public ChatMessage getMessage() {
            return message;
        }

        public AgentCommunication.MessagePriority getPriority() {
            return priority;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }

    /**
     * 紧急消息队列
     */
    private final BlockingQueue<PriorityMessage> urgentQueue;

    /**
     * 高优先级消息队列
     */
    private final BlockingQueue<PriorityMessage> highQueue;

    /**
     * 普通消息队列
     */
    private final BlockingQueue<PriorityMessage> normalQueue;

    /**
     * 低优先级消息队列
     */
    private final BlockingQueue<PriorityMessage> lowQueue;

    /**
     * 队列统计信息
     */
    private final QueueStatistics statistics;

    public PriorityMessageQueue() {
        this(1000); // 默认容量 1000
    }

    public PriorityMessageQueue(int capacity) {
        this.urgentQueue = new LinkedBlockingQueue<>(capacity);
        this.highQueue = new LinkedBlockingQueue<>(capacity);
        this.normalQueue = new LinkedBlockingQueue<>(capacity);
        this.lowQueue = new LinkedBlockingQueue<>(capacity);
        this.statistics = new QueueStatistics();
        log.info("PriorityMessageQueue 初始化完成，容量：{}", capacity);
    }

    /**
     * 添加消息到队列
     * 
     * @param message 消息
     * @param priority 优先级
     * @return 是否添加成功
     */
    public boolean offer(ChatMessage message, AgentCommunication.MessagePriority priority) {
        PriorityMessage priorityMessage = new PriorityMessage(message, priority);
        boolean success = false;

        switch (priority) {
            case URGENT:
                success = urgentQueue.offer(priorityMessage);
                break;
            case HIGH:
                success = highQueue.offer(priorityMessage);
                break;
            case NORMAL:
                success = normalQueue.offer(priorityMessage);
                break;
            case LOW:
                success = lowQueue.offer(priorityMessage);
                break;
        }

        if (success) {
            statistics.incrementTotalEnqueued();
            statistics.incrementEnqueueCount(priority);
            log.debug("消息已加入队列：priority={}, messageId={}", 
                     priority, message.getMessageId());
        } else {
            statistics.incrementDroppedMessages();
            log.warn("队列已满，消息被丢弃：priority={}, messageId={}", 
                    priority, message.getMessageId());
        }

        return success;
    }

    /**
     * 从队列中获取最高优先级的消息（非阻塞）
     * 
     * @return 消息，如果队列为空则返回 null
     */
    public ChatMessage poll() {
        PriorityMessage message = pollPriorityMessage();
        if (message != null) {
            statistics.incrementTotalDequeued();
            statistics.incrementDequeueCount(message.getPriority());
            statistics.recordWaitTime(System.currentTimeMillis() - message.getTimestamp());
        }
        return message != null ? message.getMessage() : null;
    }

    /**
     * 从队列中获取最高优先级的消息（阻塞）
     * 
     * @param timeout 超时时间（毫秒）
     * @return 消息，如果超时则返回 null
     * @throws InterruptedException 如果线程被中断
     */
    public ChatMessage poll(long timeout) throws InterruptedException {
        long startTime = System.currentTimeMillis();
        
        // 按优先级顺序尝试获取消息
        PriorityMessage message = tryPollWithTimeout(urgentQueue, timeout);
        if (message == null) {
            long remaining = timeout - (System.currentTimeMillis() - startTime);
            if (remaining > 0) {
                message = tryPollWithTimeout(highQueue, remaining);
            }
        }
        if (message == null) {
            long remaining = timeout - (System.currentTimeMillis() - startTime);
            if (remaining > 0) {
                message = tryPollWithTimeout(normalQueue, remaining);
            }
        }
        if (message == null) {
            long remaining = timeout - (System.currentTimeMillis() - startTime);
            if (remaining > 0) {
                message = tryPollWithTimeout(lowQueue, remaining);
            }
        }

        if (message != null) {
            statistics.incrementTotalDequeued();
            statistics.incrementDequeueCount(message.getPriority());
            statistics.recordWaitTime(System.currentTimeMillis() - message.getTimestamp());
            return message.getMessage();
        }

        return null;
    }

    /**
     * 尝试从队列中获取消息（带超时）
     * 
     * @param queue 目标队列
     * @param timeout 超时时间
     * @return 消息
     * @throws InterruptedException 如果线程被中断
     */
    private PriorityMessage tryPollWithTimeout(BlockingQueue<PriorityMessage> queue, long timeout) 
            throws InterruptedException {
        if (queue.isEmpty()) {
            return null;
        }
        return queue.poll(timeout, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    /**
     * 从队列中获取最高优先级的消息（内部方法）
     * 
     * @return 消息包装器
     */
    private PriorityMessage pollPriorityMessage() {
        // 按优先级顺序尝试获取消息
        PriorityMessage message = urgentQueue.poll();
        if (message == null) {
            message = highQueue.poll();
        }
        if (message == null) {
            message = normalQueue.poll();
        }
        if (message == null) {
            message = lowQueue.poll();
        }
        return message;
    }

    /**
     * 获取队列大小
     * 
     * @return 总队列大小
     */
    public int size() {
        return urgentQueue.size() + highQueue.size() + normalQueue.size() + lowQueue.size();
    }

    /**
     * 获取各优先级队列大小
     * 
     * @return 各队列大小
     */
    public QueueSizes getQueueSizes() {
        return new QueueSizes(
            urgentQueue.size(),
            highQueue.size(),
            normalQueue.size(),
            lowQueue.size()
        );
    }

    /**
     * 清空所有队列
     */
    public void clear() {
        urgentQueue.clear();
        highQueue.clear();
        normalQueue.clear();
        lowQueue.clear();
        log.info("所有队列已清空");
    }

    /**
     * 获取队列统计信息
     * 
     * @return 统计信息
     */
    public QueueStatistics getStatistics() {
        return statistics;
    }

    /**
     * 队列大小信息
     */
    public static class QueueSizes {
        private final int urgent;
        private final int high;
        private final int normal;
        private final int low;

        public QueueSizes(int urgent, int high, int normal, int low) {
            this.urgent = urgent;
            this.high = high;
            this.normal = normal;
            this.low = low;
        }

        public int getUrgent() { return urgent; }
        public int getHigh() { return high; }
        public int getNormal() { return normal; }
        public int getLow() { return low; }
        public int getTotal() { return urgent + high + normal + low; }

        @Override
        public String toString() {
            return String.format("QueueSizes{urgent=%d, high=%d, normal=%d, low=%d, total=%d}",
                               urgent, high, normal, low, getTotal());
        }
    }

    /**
     * 队列统计信息
     */
    public static class QueueStatistics {
        private final AtomicInteger totalEnqueued = new AtomicInteger(0);
        private final AtomicInteger totalDequeued = new AtomicInteger(0);
        private final AtomicInteger droppedMessages = new AtomicInteger(0);
        private final java.util.Map<AgentCommunication.MessagePriority, AtomicInteger> enqueueCounts = 
            new java.util.concurrent.ConcurrentHashMap<>();
        private final java.util.Map<AgentCommunication.MessagePriority, AtomicInteger> dequeueCounts = 
            new java.util.concurrent.ConcurrentHashMap<>();
        private final java.util.concurrent.atomic.LongAdder totalWaitTime = new java.util.concurrent.atomic.LongAdder();
        private final AtomicInteger waitTimeCount = new AtomicInteger(0);

        public void incrementTotalEnqueued() {
            totalEnqueued.incrementAndGet();
        }

        public void incrementTotalDequeued() {
            totalDequeued.incrementAndGet();
        }

        public void incrementDroppedMessages() {
            droppedMessages.incrementAndGet();
        }

        public void incrementEnqueueCount(AgentCommunication.MessagePriority priority) {
            enqueueCounts.computeIfAbsent(priority, k -> new AtomicInteger(0)).incrementAndGet();
        }

        public void incrementDequeueCount(AgentCommunication.MessagePriority priority) {
            dequeueCounts.computeIfAbsent(priority, k -> new AtomicInteger(0)).incrementAndGet();
        }

        public void recordWaitTime(long waitTime) {
            totalWaitTime.add(waitTime);
            waitTimeCount.incrementAndGet();
        }

        public int getTotalEnqueued() { return totalEnqueued.get(); }
        public int getTotalDequeued() { return totalDequeued.get(); }
        public int getDroppedMessages() { return droppedMessages.get(); }
        
        public int getEnqueueCount(AgentCommunication.MessagePriority priority) {
            return enqueueCounts.getOrDefault(priority, new AtomicInteger(0)).get();
        }
        
        public int getDequeueCount(AgentCommunication.MessagePriority priority) {
            return dequeueCounts.getOrDefault(priority, new AtomicInteger(0)).get();
        }

        public double getAverageWaitTime() {
            int count = waitTimeCount.get();
            return count > 0 ? (double) totalWaitTime.sum() / count : 0.0;
        }

        @Override
        public String toString() {
            return String.format("QueueStatistics{enqueued=%d, dequeued=%d, dropped=%d, avgWaitTime=%.2fms}",
                               totalEnqueued.get(), totalDequeued.get(), 
                               droppedMessages.get(), getAverageWaitTime());
        }
    }
}
