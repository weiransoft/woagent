package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 消息队列服务
 * 基于智能体群聊机制实现
 */
@Service
public class MessageQueueService {

    private static final Logger logger = LoggerFactory.getLogger(MessageQueueService.class);

    private final SwarmManager swarmManager;

    /**
     * 构造方法
     * @param swarmManager 智能体群组管理器
     */
    @Autowired
    public MessageQueueService(SwarmManager swarmManager) {
        this.swarmManager = swarmManager;
    }

    /**
     * 创建消息队列
     * @param queueName 队列名称
     * @param description 队列描述
     * @return 队列ID
     */
    public Mono<String> createQueue(String queueName, String description) {
        String queueId = "queue-" + UUID.randomUUID().toString();
        return swarmManager.createSwarm(queueId, queueName, description)
                .map(Swarm::getSwarmId)
                .doOnSuccess(id -> logger.info("创建消息队列: {} ({})", queueName, id));
    }

    /**
     * 发送消息到队列
     * @param queueId 队列ID
     * @param message 消息内容
     * @param senderId 发送者ID
     * @param senderName 发送者名称
     * @return 消息ID
     */
    public Mono<String> sendMessage(String queueId, String message, String senderId, String senderName) {
        return swarmManager.getSwarm(queueId)
                .map(swarm -> {
                    String messageId = swarm.sendMessage(senderId, senderName, message, "sender");
                    logger.debug("发送消息到队列 {}: {} (消息ID: {})", queueId, message, messageId);
                    return messageId;
                })
                .switchIfEmpty(Mono.error(new RuntimeException("队列不存在: " + queueId)));
    }

    /**
     * 从队列接收消息
     * @param queueId 队列ID
     * @return 消息列表
     */
    public Mono<java.util.List<com.weiransoft.woagent.business.swarm.ChatMessage>> receiveMessages(String queueId) {
        return swarmManager.getSwarm(queueId)
                .map(Swarm::getChatHistory)
                .switchIfEmpty(Mono.error(new RuntimeException("队列不存在: " + queueId)));
    }

    /**
     * 清空队列消息
     * @param queueId 队列ID
     * @return 是否成功
     */
    public Mono<Boolean> clearQueue(String queueId) {
        return swarmManager.getSwarm(queueId)
                .map(swarm -> {
                    swarm.clearChatHistory();
                    logger.info("清空队列消息: {}", queueId);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 删除队列
     * @param queueId 队列ID
     * @return 是否成功
     */
    public Mono<Boolean> deleteQueue(String queueId) {
        return swarmManager.removeSwarm(queueId)
                .doOnSuccess(success -> {
                    if (success) {
                        logger.info("删除消息队列: {}", queueId);
                    } else {
                        logger.warn("删除消息队列失败，队列不存在: {}", queueId);
                    }
                });
    }

    /**
     * 检查队列是否存在
     * @param queueId 队列ID
     * @return 是否存在
     */
    public Mono<Boolean> queueExists(String queueId) {
        return swarmManager.exists(queueId);
    }
}
