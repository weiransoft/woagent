package com.weiransoft.woagent.business.swarm.communication;

import com.weiransoft.woagent.business.swarm.store.ChatMessage;
import com.weiransoft.woagent.business.swarm.store.ChatMessage.ChatMessageType;
import com.weiransoft.woagent.business.swarm.store.SwarmEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * 智能体通信管理器
 * 管理智能体之间的消息传递和事件分发
 *
 * 功能特性：
 * - 支持点对点消息发送
 * - 支持广播消息
 * - 支持消息订阅和发布
 * - 支持消息过滤器
 * - 支持消息优先级
 * - 提供消息历史记录
 * - 支持事件驱动通信
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 使用 UnicastProcessor 实现消息流
 */
@Component
public class AgentCommunication {

    private static final Logger logger = LoggerFactory.getLogger(AgentCommunication.class);

    /**
     * 消息处理器
     */
    @FunctionalInterface
    public interface MessageHandler {
        /**
         * 处理接收到的消息
         *
         * @param message 聊天消息
         * @return 处理结果 Mono
         */
        Mono<Void> handle(ChatMessage message);
    }

    /**
     * 消息过滤器
     */
    @FunctionalInterface
    public interface MessageFilter {
        /**
         * 判断消息是否应该被处理
         *
         * @param message 聊天消息
         * @return 是否应该处理
         */
        boolean filter(ChatMessage message);
    }

    /**
     * 消息优先级
     */
    public enum MessagePriority {
        LOW(0, "低优先级"),
        NORMAL(1, "普通优先级"),
        HIGH(2, "高优先级"),
        URGENT(3, "紧急优先级");

        private final int level;
        private final String description;

        MessagePriority(int level, String description) {
            this.level = level;
            this.description = description;
        }

        public int getLevel() {
            return level;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 消息路由策略
     */
    public enum RoutingStrategy {
        /**
         * 直接发送到目标
         */
        DIRECT("直接路由", "直接发送到目标智能体"),

        /**
         * 通过广播发送
         */
        BROADCAST("广播路由", "广播到所有智能体"),

        /**
         * 基于主题的路由
         */
        TOPIC("主题路由", "基于主题发布/订阅"),

        /**
         * 基于规则的路由
         */
        RULE("规则路由", "基于配置规则路由");

        private final String displayName;
        private final String description;

        RoutingStrategy(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 消息记录
     */
    public static class MessageRecord {
        private final String messageId;
        private final ChatMessage message;
        private final MessagePriority priority;
        private final RoutingStrategy routingStrategy;
        private final Instant sentAt;
        private Instant deliveredAt;
        private boolean delivered;
        private final List<String> recipients;

        public MessageRecord(ChatMessage message, MessagePriority priority,
                            RoutingStrategy routingStrategy) {
            this.messageId = message.getMessageId();
            this.message = message;
            this.priority = priority;
            this.routingStrategy = routingStrategy;
            this.sentAt = Instant.now();
            this.deliveredAt = null;
            this.delivered = false;
            this.recipients = new ArrayList<>();
        }

        public void markDelivered(String recipient) {
            this.delivered = true;
            this.deliveredAt = Instant.now();
            this.recipients.add(recipient);
        }

        public String getMessageId() {
            return messageId;
        }

        public ChatMessage getMessage() {
            return message;
        }

        public MessagePriority getPriority() {
            return priority;
        }

        public RoutingStrategy getRoutingStrategy() {
            return routingStrategy;
        }

        public Instant getSentAt() {
            return sentAt;
        }

        public Instant getDeliveredAt() {
            return deliveredAt;
        }

        public boolean isDelivered() {
            return delivered;
        }

        public List<String> getRecipients() {
            return new ArrayList<>(recipients);
        }

        public long getDeliveryLatencyMs() {
            if (deliveredAt == null) {
                return -1;
            }
            return Duration.between(sentAt, deliveredAt).toMillis();
        }
    }

    /**
     * 订阅者信息
     */
    private static class Subscriber {
        final String subscriberId;
        final MessageHandler handler;
        final MessageFilter filter;
        final List<ChatMessageType> messageTypes;

        Subscriber(String subscriberId, MessageHandler handler, MessageFilter filter,
                   List<ChatMessageType> messageTypes, List<String> topics) {
            this.subscriberId = subscriberId;
            this.handler = handler;
            this.filter = filter;
            this.messageTypes = messageTypes;
        }
    }

    /**
     * 按智能体ID索引的消息处理器
     */
    private final Map<String, List<Subscriber>> agentSubscribers;

    /**
     * 全局订阅者
     */
    private final List<Subscriber> globalSubscribers;

    /**
     * 主题订阅者
     */
    private final Map<String, List<Subscriber>> topicSubscribers;

    /**
     * 消息历史记录
     */
    private final Map<String, List<MessageRecord>> messageHistory;

    /**
     * 优先级消息队列
     */
    private final PriorityMessageQueue priorityMessageQueue;

    /**
     * 待发送消息队列（优先级队列，向后兼容）
     */
    private final Sinks.Many<ChatMessage> messageQueue;

    /**
     * 消息计数器
     */
    private final AtomicLong messageCount;

    /**
     * 已发送消息计数
     */
    private final AtomicLong sentCount;

    /**
     * 已接收消息计数
     */
    private final AtomicLong receivedCount;

    /**
     * 消息统计
     */
    private final Map<ChatMessageType, AtomicLong> messageTypeCounters;

    /**
     * 默认消息优先级
     */
    private MessagePriority defaultPriority = MessagePriority.NORMAL;

    /**
     * 默认路由策略
     */
    private RoutingStrategy defaultRoutingStrategy = RoutingStrategy.DIRECT;

    /**
     * 最大历史记录数
     */
    private int maxHistorySize = 1000;

    /**
     * 是否启用消息历史
     */
    private boolean enableHistory = true;

    /**
     * 消息传递回调
     */
    private BiConsumer<ChatMessage, String> onMessageDelivered;

    /**
     * 构造方法
     */
    public AgentCommunication() {
        this(new PriorityMessageQueue(1000));
    }

    /**
     * 构造方法（带 PriorityMessageQueue）
     *
     * @param priorityMessageQueue 优先级消息队列
     */
    public AgentCommunication(PriorityMessageQueue priorityMessageQueue) {
        this.priorityMessageQueue = priorityMessageQueue != null ? priorityMessageQueue : new PriorityMessageQueue(1000);
        this.agentSubscribers = new ConcurrentHashMap<>();
        this.globalSubscribers = new ArrayList<>();
        this.topicSubscribers = new ConcurrentHashMap<>();
        this.messageHistory = new ConcurrentHashMap<>();
        this.messageQueue = Sinks.many().unicast().onBackpressureBuffer();
        this.messageCount = new AtomicLong(0);
        this.sentCount = new AtomicLong(0);
        this.receivedCount = new AtomicLong(0);
        this.messageTypeCounters = new ConcurrentHashMap<>();

        for (ChatMessageType type : ChatMessageType.values()) {
            messageTypeCounters.put(type, new AtomicLong(0));
        }

        initializeMessageFlow();
        logger.info("AgentCommunication 初始化完成，使用 PriorityMessageQueue");
    }

    /**
     * 初始化消息流处理
     */
    private void initializeMessageFlow() {
        messageQueue.asFlux()
                .flatMap(this::processMessage, 10)
                .subscribe(
                        result -> logger.debug("消息处理完成: {}", result),
                        error -> logger.error("消息处理错误: {}", error.getMessage())
                );
    }

    /**
     * 发送消息到指定智能体
     *
     * @param message 聊天消息
     * @param recipientId 接收者智能体ID
     * @param priority 消息优先级
     * @return 消息记录 Mono
     */
    public Mono<MessageRecord> sendToAgent(ChatMessage message, String recipientId, MessagePriority priority) {
        return Mono.fromCallable(() -> {
            MessageRecord record = new MessageRecord(message, priority, RoutingStrategy.DIRECT);
            messageCount.incrementAndGet();
            sentCount.incrementAndGet();
            messageTypeCounters.get(message.getMessageType()).incrementAndGet();

            if (enableHistory) {
                addToHistory(message.getRunId(), record);
            }

            logger.debug("发送消息到智能体 {}: {} (优先级: {})",
                    recipientId, message.getMessageId(), priority);

            return record;
        }).flatMap(record -> deliverMessage(record, recipientId));
    }

    /**
     * 发送消息到指定智能体（使用默认优先级）
     *
     * @param message 聊天消息
     * @param recipientId 接收者智能体ID
     * @return 消息记录 Mono
     */
    public Mono<MessageRecord> sendToAgent(ChatMessage message, String recipientId) {
        return sendToAgent(message, recipientId, defaultPriority);
    }

    /**
     * 广播消息到所有智能体
     *
     * @param message 聊天消息
     * @param agentIds 接收者智能体ID列表
     * @param priority 消息优先级
     * @return 消息记录列表 Mono
     */
    public Mono<List<MessageRecord>> broadcast(ChatMessage message, List<String> agentIds, MessagePriority priority) {
        return Flux.fromIterable(agentIds)
                .flatMap(agentId -> sendToAgent(message, agentId, priority))
                .collectList();
    }

    /**
     * 广播消息（使用默认优先级）
     *
     * @param message 聊天消息
     * @param agentIds 接收者智能体ID列表
     * @return 消息记录列表 Mono
     */
    public Mono<List<MessageRecord>> broadcast(ChatMessage message, List<String> agentIds) {
        return broadcast(message, agentIds, defaultPriority);
    }

    /**
     * 发布消息到主题
     *
     * @param message 聊天消息
     * @param topic 主题
     * @return 消息记录 Mono
     */
    public Mono<MessageRecord> publishToTopic(ChatMessage message, String topic) {
        return Mono.fromCallable(() -> {
            MessageRecord record = new MessageRecord(message, defaultPriority, RoutingStrategy.TOPIC);
            messageCount.incrementAndGet();
            sentCount.incrementAndGet();

            if (enableHistory) {
                addToHistory(message.getRunId(), record);
            }

            message.setMetadata("topic", topic);

            logger.debug("发布消息到主题 {}: {}", topic, message.getMessageId());

            return record;
        }).flatMap(this::publishToTopicSubscribers);
    }

    /**
     * 订阅消息
     *
     * @param subscriberId 订阅者ID
     * @param handler 消息处理器
     * @return 订阅ID
     */
    public String subscribe(String subscriberId, MessageHandler handler) {
        return subscribe(subscriberId, handler, null, null, null);
    }

    /**
     * 订阅指定类型的消息
     *
     * @param subscriberId 订阅者ID
     * @param handler 消息处理器
     * @param messageTypes 消息类型列表
     * @return 订阅ID
     */
    public String subscribe(String subscriberId, MessageHandler handler, List<ChatMessageType> messageTypes) {
        return subscribe(subscriberId, handler, null, messageTypes, null);
    }

    /**
     * 订阅主题
     *
     * @param subscriberId 订阅者ID
     * @param handler 消息处理器
     * @param topics 主题列表
     * @return 订阅ID
     */
    public String subscribeToTopic(String subscriberId, MessageHandler handler, List<String> topics) {
        return subscribe(subscriberId, handler, null, null, topics);
    }

    /**
     * 订阅消息（完整参数）
     *
     * @param subscriberId 订阅者ID
     * @param handler 消息处理器
     * @param filter 消息过滤器
     * @param messageTypes 消息类型列表
     * @param topics 主题列表
     * @return 订阅ID
     */
    public String subscribe(String subscriberId, MessageHandler handler, MessageFilter filter,
                          List<ChatMessageType> messageTypes, List<String> topics) {
        Subscriber subscriber = new Subscriber(subscriberId, handler, filter, messageTypes, topics);

        if (topics != null && !topics.isEmpty()) {
            for (String topic : topics) {
                topicSubscribers.computeIfAbsent(topic, k -> new ArrayList<>()).add(subscriber);
            }
        } else {
            agentSubscribers.computeIfAbsent(subscriberId, k -> new ArrayList<>()).add(subscriber);
        }

        logger.debug("订阅者 {} 注册成功", subscriberId);
        return subscriberId;
    }

    /**
     * 取消订阅
     *
     * @param subscriberId 订阅者ID
     * @return 是否成功
     */
    public boolean unsubscribe(String subscriberId) {
        boolean removed = false;

        List<Subscriber> agentList = agentSubscribers.get(subscriberId);
        if (agentList != null) {
            agentList.clear();
            agentSubscribers.remove(subscriberId);
            removed = true;
        }

        topicSubscribers.values().forEach(list -> {
            list.removeIf(s -> s.subscriberId.equals(subscriberId));
        });

        globalSubscribers.removeIf(s -> s.subscriberId.equals(subscriberId));

        if (removed) {
            logger.debug("取消订阅: {}", subscriberId);
        }

        return removed;
    }

    /**
     * 处理接收到的消息
     *
     * @param message 聊天消息
     * @return 处理结果 Mono
     */
    public Mono<String> receiveMessage(ChatMessage message) {
        return Mono.fromCallable(() -> {
            receivedCount.incrementAndGet();
            logger.debug("接收消息: {} from {} to {} (类型: {})",
                    message.getMessageId(), message.getAuthor(), message.getTaskId(),
                    message.getMessageType());

            return message.getMessageId();
        }).flatMap(this::notifySubscribers);
    }

    /**
     * 处理消息（内部方法）
     *
     * @param message 聊天消息
     * @return 处理结果
     */
    private Mono<String> processMessage(ChatMessage message) {
        return receiveMessage(message);
    }

    /**
     * 投递消息到接收者
     *
     * @param record 消息记录
     * @param recipientId 接收者ID
     * @return 消息记录 Mono
     */
    private Mono<MessageRecord> deliverMessage(MessageRecord record, String recipientId) {
        return Mono.fromCallable(() -> {
            List<Subscriber> subscribers = agentSubscribers.get(recipientId);

            if (subscribers == null || subscribers.isEmpty()) {
                logger.debug("接收者 {} 没有订阅者", recipientId);
                return record;
            }

            for (Subscriber subscriber : subscribers) {
                if (shouldDeliver(subscriber, record.getMessage())) {
                    subscriber.handler.handle(record.getMessage())
                            .doOnSuccess(v -> record.markDelivered(recipientId))
                            .subscribe();

                    if (onMessageDelivered != null) {
                        onMessageDelivered.accept(record.getMessage(), recipientId);
                    }
                }
            }

            return record;
        });
    }

    /**
     * 发布到主题订阅者
     *
     * @param record 消息记录
     * @return 消息记录 Mono
     */
    private Mono<MessageRecord> publishToTopicSubscribers(MessageRecord record) {
        String topic = (String) record.getMessage().getMetadata("topic");
        if (topic == null) {
            return Mono.just(record);
        }

        return Mono.fromCallable(() -> {
            List<Subscriber> subscribers = topicSubscribers.get(topic);

            if (subscribers == null || subscribers.isEmpty()) {
                return record;
            }

            for (Subscriber subscriber : subscribers) {
                if (shouldDeliver(subscriber, record.getMessage())) {
                    subscriber.handler.handle(record.getMessage()).subscribe();
                }
            }

            return record;
        });
    }

    /**
     * 通知订阅者
     *
     * @param messageId 消息ID
     * @return 消息ID Mono
     */
    private Mono<String> notifySubscribers(String messageId) {
        List<MessageRecord> records = messageHistory.values().stream()
                .flatMap(List::stream)
                .filter(r -> r.getMessageId().equals(messageId))
                .toList();

        if (records.isEmpty()) {
            return Mono.just(messageId);
        }

        ChatMessage message = records.get(0).getMessage();

        return Flux.fromIterable(globalSubscribers)
                .filter(s -> shouldDeliver(s, message))
                .flatMap(s -> s.handler.handle(message))
                .then(Mono.just(messageId));
    }

    /**
     * 判断是否应该投递消息
     *
     * @param subscriber 订阅者
     * @param message 消息
     * @return 是否应该投递
     */
    private boolean shouldDeliver(Subscriber subscriber, ChatMessage message) {
        if (subscriber.filter != null && !subscriber.filter.filter(message)) {
            return false;
        }

        if (subscriber.messageTypes != null && !subscriber.messageTypes.isEmpty()) {
            if (!subscriber.messageTypes.contains(message.getMessageType())) {
                return false;
            }
        }

        return true;
    }

    /**
     * 添加到历史记录
     *
     * @param runId 运行ID
     * @param record 消息记录
     */
    private void addToHistory(String runId, MessageRecord record) {
        messageHistory.computeIfAbsent(runId, k -> new ArrayList<>()).add(record);

        List<MessageRecord> runHistory = messageHistory.get(runId);
        if (runHistory.size() > maxHistorySize) {
            runHistory.remove(0);
        }
    }

    /**
     * 获取消息历史
     *
     * @param runId 运行ID
     * @return 消息记录列表
     */
    public List<MessageRecord> getMessageHistory(String runId) {
        List<MessageRecord> records = messageHistory.get(runId);
        return records != null ? new ArrayList<>(records) : new ArrayList<>();
    }

    /**
     * 获取所有消息计数
     *
     * @return 消息计数
     */
    public long getTotalMessageCount() {
        return messageCount.get();
    }

    /**
     * 获取已发送消息计数
     *
     * @return 已发送消息计数
     */
    public long getSentCount() {
        return sentCount.get();
    }

    /**
     * 获取已接收消息计数
     *
     * @return 已接收消息计数
     */
    public long getReceivedCount() {
        return receivedCount.get();
    }

    /**
     * 获取指定类型的消息计数
     *
     * @param messageType 消息类型
     * @return 消息计数
     */
    public long getMessageTypeCount(ChatMessageType messageType) {
        AtomicLong counter = messageTypeCounters.get(messageType);
        return counter != null ? counter.get() : 0;
    }

    /**
     * 获取统计信息
     *
     * @return 统计信息映射
     */
    public Map<String, Long> getStatistics() {
        Map<String, Long> stats = new ConcurrentHashMap<>();
        stats.put("total", messageCount.get());
        stats.put("sent", sentCount.get());
        stats.put("received", receivedCount.get());

        messageTypeCounters.forEach((type, counter) ->
                stats.put("type." + type.name(), counter.get()));

        return stats;
    }

    /**
     * 清空历史记录
     */
    public void clearHistory() {
        messageHistory.clear();
    }

    /**
     * 设置默认优先级
     *
     * @param priority 优先级
     * @return 当前通信管理器
     */
    public AgentCommunication setDefaultPriority(MessagePriority priority) {
        this.defaultPriority = priority;
        return this;
    }

    /**
     * 设置默认路由策略
     *
     * @param strategy 路由策略
     * @return 当前通信管理器
     */
    public AgentCommunication setDefaultRoutingStrategy(RoutingStrategy strategy) {
        this.defaultRoutingStrategy = strategy;
        return this;
    }

    /**
     * 设置最大历史记录数
     *
     * @param maxSize 最大大小
     * @return 当前通信管理器
     */
    public AgentCommunication setMaxHistorySize(int maxSize) {
        this.maxHistorySize = maxSize;
        return this;
    }

    /**
     * 设置是否启用历史记录
     *
     * @param enable 是否启用
     * @return 当前通信管理器
     */
    public AgentCommunication setEnableHistory(boolean enable) {
        this.enableHistory = enable;
        return this;
    }

    /**
     * 设置消息传递回调
     *
     * @param callback 回调
     * @return 当前通信管理器
     */
    public AgentCommunication setOnMessageDelivered(BiConsumer<ChatMessage, String> callback) {
        this.onMessageDelivered = callback;
        return this;
    }

    /**
     * 设置事件处理器
     *
     * @param handler 处理器
     * @return 当前通信管理器
     */
    public AgentCommunication setEventHandler(Consumer<SwarmEvent> handler) {
        // 事件处理器已移除，保留方法签名以兼容外部调用
        return this;
    }

    /**
     * 发送消息（排队处理，使用默认优先级）
     *
     * @param message 消息
     * @deprecated 请使用 {@link #enqueueMessage(ChatMessage, MessagePriority)} 以指定优先级
     */
    @Deprecated
    public void enqueueMessage(ChatMessage message) {
        enqueueMessage(message, defaultPriority);
    }

    /**
     * 发送消息到优先级队列（增强版）
     *
     * @param message 消息
     * @param priority 消息优先级
     */
    public void enqueueMessage(ChatMessage message, MessagePriority priority) {
        if (priorityMessageQueue != null) {
            boolean success = priorityMessageQueue.offer(message, priority);
            if (success) {
                logger.debug("消息已加入优先级队列：priority={}, messageId={}", 
                           priority, message.getMessageId());
            } else {
                logger.warn("优先级队列已满，消息被丢弃：priority={}, messageId={}", 
                          priority, message.getMessageId());
            }
        } else {
            // 向后兼容：使用原有队列
            messageQueue.tryEmitNext(message);
        }
    }

    /**
     * 从优先级队列获取消息（非阻塞）
     *
     * @return 消息，如果队列为空则返回 null
     */
    public ChatMessage pollMessage() {
        if (priorityMessageQueue != null) {
            return priorityMessageQueue.poll();
        }
        return null;
    }

    /**
     * 从优先级队列获取消息（阻塞）
     *
     * @param timeout 超时时间（毫秒）
     * @return 消息，如果超时则返回 null
     * @throws InterruptedException 如果线程被中断
     */
    public ChatMessage pollMessage(long timeout) throws InterruptedException {
        if (priorityMessageQueue != null) {
            return priorityMessageQueue.poll(timeout);
        }
        return null;
    }

    /**
     * 获取优先级队列统计信息
     *
     * @return 队列统计信息
     */
    public PriorityMessageQueue.QueueStatistics getQueueStatistics() {
        return priorityMessageQueue != null ? priorityMessageQueue.getStatistics() : null;
    }

    /**
     * 获取优先级队列大小
     *
     * @return 队列大小
     */
    public int getQueueSize() {
        return priorityMessageQueue != null ? priorityMessageQueue.size() : 0;
    }

    // Getters

    /**
     * 获取优先级消息队列
     *
     * @return PriorityMessageQueue 实例
     */
    public PriorityMessageQueue getPriorityMessageQueue() {
        return priorityMessageQueue;
    }

    public MessagePriority getDefaultPriority() {
        return defaultPriority;
    }

    public RoutingStrategy getDefaultRoutingStrategy() {
        return defaultRoutingStrategy;
    }

    public int getMaxHistorySize() {
        return maxHistorySize;
    }

    public boolean isEnableHistory() {
        return enableHistory;
    }

    public Map<String, List<Subscriber>> getAgentSubscribers() {
        return new ConcurrentHashMap<>(agentSubscribers);
    }

    public Map<String, List<Subscriber>> getTopicSubscribers() {
        return new ConcurrentHashMap<>(topicSubscribers);
    }
}
