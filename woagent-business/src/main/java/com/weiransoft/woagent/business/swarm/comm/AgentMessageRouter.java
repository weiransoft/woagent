package com.weiransoft.woagent.business.swarm.comm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Agent 消息路由器
 *
 * 核心功能：
 * 1. 管理 Agent 订阅关系
 * 2. 路由消息到目标 Agent
 * 3. 支持消息过滤和转换
 * 4. 支持消息追踪
 *
 * @author Architect
 * @since 2026-03-29
 */
@Component
public class AgentMessageRouter {

    private static final Logger log = LoggerFactory.getLogger(AgentMessageRouter.class);

    /**
     * Agent 订阅表
     * key: agentId
     * value: 订阅的消息类型集合
     */
    private final Map<String, Set<AgentMessage.MessageType>> subscriptions;

    /**
     * Agent 处理器映射
     * key: agentId
     * value: 消息处理器
     */
    private final Map<String, AgentMessageHandler> handlers;

    /**
     * 消息队列（模拟消息中间件）
     * key: agentId
     * value: 消息队列
     */
    private final Map<String, Queue<AgentMessage>> messageQueues;

    /**
     * 消息历史
     */
    private final List<AgentMessage> messageHistory;

    /**
     * 消息监听器
     */
    private final List<MessageListener> listeners;

    /**
     * 消息过滤器
     */
    private final List<MessageFilter> filters;

    /**
     * 构造函数
     */
    public AgentMessageRouter() {
        this.subscriptions = new ConcurrentHashMap<>();
        this.handlers = new ConcurrentHashMap<>();
        this.messageQueues = new ConcurrentHashMap<>();
        this.messageHistory = Collections.synchronizedList(new ArrayList<>());
        this.listeners = new ArrayList<>();
        this.filters = new ArrayList<>();
    }

    /**
     * 注册 Agent 处理器
     *
     * @param agentId Agent ID
     * @param handler 消息处理器
     */
    public void registerHandler(String agentId, AgentMessageHandler handler) {
        if (agentId == null || handler == null) {
            throw new IllegalArgumentException("agentId 和 handler 不能为空");
        }
        handlers.put(agentId, handler);
        log.info("注册 Agent 处理器: agentId={}", agentId);
    }

    /**
     * 注销 Agent 处理器
     *
     * @param agentId Agent ID
     */
    public void unregisterHandler(String agentId) {
        handlers.remove(agentId);
        subscriptions.remove(agentId);
        log.info("注销 Agent 处理器: agentId={}", agentId);
    }

    /**
     * 订阅消息类型
     *
     * @param agentId Agent ID
     * @param messageTypes 要订阅的消息类型
     */
    public void subscribe(String agentId, AgentMessage.MessageType... messageTypes) {
        if (agentId == null || messageTypes == null) {
            return;
        }

        subscriptions.computeIfAbsent(agentId, k -> new HashSet<>())
                .addAll(Arrays.asList(messageTypes));

        log.debug("Agent {} 订阅了 {} 个消息类型", agentId, messageTypes.length);
    }

    /**
     * 取消订阅
     *
     * @param agentId Agent ID
     * @param messageTypes 要取消订阅的消息类型
     */
    public void unsubscribe(String agentId, AgentMessage.MessageType... messageTypes) {
        if (agentId == null || messageTypes == null) {
            return;
        }

        Set<AgentMessage.MessageType> agentSubscriptions = subscriptions.get(agentId);
        if (agentSubscriptions != null) {
            agentSubscriptions.removeAll(Arrays.asList(messageTypes));
        }
    }

    /**
     * 发送消息
     *
     * @param message 消息
     * @return 是否发送成功
     */
    public boolean sendMessage(AgentMessage message) {
        if (message == null) {
            log.warn("发送空消息");
            return false;
        }

        // 应用过滤器
        for (MessageFilter filter : filters) {
            if (!filter.accept(message)) {
                log.debug("消息被过滤器拦截: {}", message.getMessageId());
                return false;
            }
        }

        // 记录消息历史
        messageHistory.add(message);

        // 触发监听器
        for (MessageListener listener : listeners) {
            try {
                listener.onMessageSent(message);
            } catch (Exception e) {
                log.warn("消息监听器执行异常: {}", e.getMessage());
            }
        }

        // 如果是广播消息
        if (message.isBroadcast()) {
            return broadcastMessage(message);
        }

        // 单播消息
        return deliverMessage(message);
    }

    /**
     * 广播消息
     */
    private boolean broadcastMessage(AgentMessage message) {
        Set<String> targetAgents = subscriptions.keySet();
        int successCount = 0;

        for (String agentId : targetAgents) {
            // 检查是否订阅了该消息类型
            Set<AgentMessage.MessageType> agentSubscriptions = subscriptions.get(agentId);
            if (agentSubscriptions != null && agentSubscriptions.contains(message.getMessageType())) {
                // 创建副本消息
                AgentMessage copy = createMessageCopy(message, agentId);
                if (enqueueMessage(agentId, copy)) {
                    successCount++;
                }
            }
        }

        log.info("广播消息: type={}, targetAgents={}, delivered={}",
                message.getMessageType(), targetAgents.size(), successCount);

        return successCount > 0;
    }

    /**
     * 投递消息
     */
    private boolean deliverMessage(AgentMessage message) {
        String targetAgentId = message.getTargetAgentId();

        // 检查目标是否订阅了该消息类型
        Set<AgentMessage.MessageType> agentSubscriptions = subscriptions.get(targetAgentId);
        if (agentSubscriptions != null && !agentSubscriptions.contains(message.getMessageType())) {
            log.debug("目标 Agent {} 未订阅消息类型 {}", targetAgentId, message.getMessageType());
            // 即使未订阅也投递，确保重要消息能到达
        }

        return enqueueMessage(targetAgentId, message);
    }

    /**
     * 入队消息
     */
    private boolean enqueueMessage(String agentId, AgentMessage message) {
        Queue<AgentMessage> queue = messageQueues.computeIfAbsent(agentId, k -> new LinkedList<>());
        synchronized (queue) {
            queue.offer(message);
        }

        // 触发直接投递（如果处理器在线）
        AgentMessageHandler handler = handlers.get(agentId);
        if (handler != null) {
            try {
                handler.handleMessage(message);
                return true;
            } catch (Exception e) {
                log.error("消息处理异常: agentId={}, error={}", agentId, e.getMessage());
                return false;
            }
        }

        return true;
    }

    /**
     * 创建消息副本
     */
    private AgentMessage createMessageCopy(AgentMessage original, String targetAgentId) {
        return AgentMessage.builder()
                .messageId(original.getMessageId())
                .sourceAgentId(original.getSourceAgentId())
                .targetAgentId(targetAgentId)
                .swarmId(original.getSwarmId())
                .messageType(original.getMessageType())
                .content(original.getContent())
                .taskId(original.getTaskId())
                .priority(original.getPriority())
                .expiresAt(original.getExpiresAt())
                .persistent(original.isPersistent())
                .parentMessageId(original.getParentMessageId())
                .build();
    }

    /**
     * 获取 Agent 的待处理消息
     *
     * @param agentId Agent ID
     * @return 消息列表
     */
    public List<AgentMessage> getPendingMessages(String agentId) {
        Queue<AgentMessage> queue = messageQueues.get(agentId);
        if (queue == null) {
            return Collections.emptyList();
        }

        synchronized (queue) {
            List<AgentMessage> messages = new ArrayList<>();
            while (!queue.isEmpty()) {
                AgentMessage msg = queue.peek();
                if (msg != null && !msg.isExpired()) {
                    messages.add(queue.poll());
                } else {
                    queue.poll(); // 移除过期消息
                }
            }
            return messages;
        }
    }

    /**
     * 添加消息监听器
     */
    public void addListener(MessageListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    /**
     * 移除消息监听器
     */
    public void removeListener(MessageListener listener) {
        listeners.remove(listener);
    }

    /**
     * 添加消息过滤器
     */
    public void addFilter(MessageFilter filter) {
        if (filter != null) {
            filters.add(filter);
        }
    }

    /**
     * 清除所有过滤器
     */
    public void clearFilters() {
        filters.clear();
    }

    /**
     * 获取消息历史
     */
    public List<AgentMessage> getMessageHistory() {
        return new ArrayList<>(messageHistory);
    }

    /**
     * 获取消息历史（按条件过滤）
     */
    public List<AgentMessage> getMessageHistory(AgentMessage.MessageType type, String agentId) {
        return messageHistory.stream()
                .filter(msg -> type == null || msg.getMessageType() == type)
                .filter(msg -> agentId == null ||
                        agentId.equals(msg.getSourceAgentId()) ||
                        agentId.equals(msg.getTargetAgentId()))
                .collect(Collectors.toList());
    }

    /**
     * 获取订阅统计
     */
    public Map<String, Integer> getSubscriptionStats() {
        Map<String, Integer> stats = new HashMap<>();
        for (Map.Entry<String, Set<AgentMessage.MessageType>> entry : subscriptions.entrySet()) {
            stats.put(entry.getKey(), entry.getValue().size());
        }
        return stats;
    }

    /**
     * 获取队列大小
     */
    public int getQueueSize(String agentId) {
        Queue<AgentMessage> queue = messageQueues.get(agentId);
        return queue != null ? queue.size() : 0;
    }

    /**
     * 清空 Agent 的消息队列
     */
    public void clearQueue(String agentId) {
        Queue<AgentMessage> queue = messageQueues.get(agentId);
        if (queue != null) {
            synchronized (queue) {
                queue.clear();
            }
        }
    }

    // ==================== 内部接口 ====================

    /**
     * Agent 消息处理器接口
     */
    public interface AgentMessageHandler {
        /**
         * 处理消息
         *
         * @param message 消息
         */
        void handleMessage(AgentMessage message);
    }

    /**
     * 消息监听器接口
     */
    public interface MessageListener {
        /**
         * 消息发送后回调
         *
         * @param message 消息
         */
        void onMessageSent(AgentMessage message);
    }

    /**
     * 消息过滤器接口
     */
    public interface MessageFilter {
        /**
         * 判断消息是否被接受
         *
         * @param message 消息
         * @return 是否接受
         */
        boolean accept(AgentMessage message);
    }
}