package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.business.swarm.ChatMessage;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.business.swarm.communication.AgentCommunication;
import com.weiransoft.woagent.business.swarm.store.ChatMessage.ChatMessageType;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Swarm 服务桥接
 * 精确映射到 SwarmManager 公开方法
 * 集成 AgentCommunication 实现消息发送
 *
 * 审计验证: SwarmManager.java, AgentCommunication.java (woagent-business)
 * @since 1.0.0
 */
public class SwarmBridge {

    private final SwarmManager swarmManager;
    private final AgentCommunication agentCommunication;

    /**
     * 构造函数
     *
     * @param swarmManager Swarm 管理器
     * @param agentCommunication 智能体通信管理器
     */
    public SwarmBridge(SwarmManager swarmManager, AgentCommunication agentCommunication) {
        this.swarmManager = swarmManager;
        this.agentCommunication = agentCommunication;
    }

    /**
     * CLI: 创建 Swarm
     * 映射: SwarmManager.createSwarm(String swarmId, String name, String description)
     *
     * @param swarmId Swarm ID
     * @param name Swarm 名称
     * @param description Swarm 描述
     * @return 创建的 Swarm Mono
     */
    public Mono<Swarm> createSwarm(String swarmId, String name, String description) {
        return swarmManager.createSwarm(swarmId, name, description);
    }

    /**
     * CLI: 获取 Swarm
     * 映射: SwarmManager.getSwarm(String swarmId)
     *
     * @param swarmId Swarm ID
     * @return Swarm Mono
     */
    public Mono<Swarm> getSwarm(String swarmId) {
        return swarmManager.getSwarm(swarmId);
    }

    /**
     * CLI: 删除 Swarm
     * 映射: SwarmManager.removeSwarm(String swarmId)
     *
     * @param swarmId Swarm ID
     * @return 是否删除成功 Mono
     */
    public Mono<Boolean> deleteSwarm(String swarmId) {
        return swarmManager.removeSwarm(swarmId);
    }

    /**
     * CLI: 获取 Swarm 列表
     * 映射: SwarmManager.getAllSwarmsAsList()
     *
     * @return Swarm 列表 Mono
     */
    public Mono<List<Swarm>> listSwarms() {
        return swarmManager.getAllSwarmsAsList().collectList();
    }

    /**
     * CLI: 获取 Swarm 成员
     * 映射: SwarmManager.getSwarm(String swarmId)
     *
     * @param swarmId Swarm ID
     * @return 成员列表 Mono
     */
    public Mono<List<String>> getSwarmMembers(String swarmId) {
        return swarmManager.getSwarm(swarmId)
            .map(swarm -> {
                if (swarm.getAgents() != null) {
                    return List.copyOf(swarm.getAgents().keySet());
                }
                return List.<String>of();
            })
            .defaultIfEmpty(List.of());
    }

    /**
     * CLI: 检查 Swarm 是否存在
     * 映射: SwarmManager.exists(String swarmId)
     *
     * @param swarmId Swarm ID
     * @return 是否存在 Mono
     */
    public Mono<Boolean> swarmExists(String swarmId) {
        return swarmManager.exists(swarmId);
    }

    /**
     * CLI: 发送 Swarm 消息
     * 通过 AgentCommunication 实现消息发送
     *
     * @param swarmId Swarm ID
     * @param message 消息内容
     * @param fromAgentId 发送者智能体ID
     * @return 消息发送结果 Mono
     */
    public Mono<ChatMessage> sendMessage(String swarmId, String message, String fromAgentId) {
        return swarmManager.getSwarm(swarmId)
            .flatMap(swarm -> {
                String senderId = fromAgentId != null ? fromAgentId : "cli-user";
                ChatMessage chatMessage = ChatMessage.create(senderId, senderId, message, "user");

                List<String> recipients = swarm.getAgents() != null ?
                    List.copyOf(swarm.getAgents().keySet()) : List.of();

                if (recipients.isEmpty()) {
                    return Mono.just(chatMessage);
                }

                String firstRecipient = recipients.get(0);
                com.weiransoft.woagent.business.swarm.store.ChatMessage storeMessage =
                    new com.weiransoft.woagent.business.swarm.store.ChatMessage(
                        swarmId,
                        null,
                        senderId,
                        "user",
                        ChatMessageType.INFO,
                        message,
                        "zh",
                        null
                    );
                return agentCommunication.sendToAgent(storeMessage, firstRecipient)
                    .map(record -> chatMessage)
                    .defaultIfEmpty(chatMessage);
            })
            .defaultIfEmpty(ChatMessage.create("system", "system", "Swarm 不存在: " + swarmId, "system"));
    }

    /**
     * CLI: 获取 Swarm 对话历史
     *
     * @param swarmId Swarm ID
     * @param limit 限制条数
     * @return 对话历史 Mono
     */
    public Mono<List<ChatMessage>> getChatHistory(String swarmId, int limit) {
        return swarmManager.getSwarm(swarmId)
            .map(swarm -> {
                if (swarm.getChatHistory() != null) {
                    return swarm.getChatHistory().stream()
                        .limit(limit)
                        .toList();
                }
                return List.<ChatMessage>of();
            })
            .defaultIfEmpty(List.of());
    }

    /**
     * 获取 SwarmManager 实例
     *
     * @return SwarmManager 实例
     */
    public SwarmManager getSwarmManager() {
        return swarmManager;
    }

    /**
     * 获取 AgentCommunication 实例
     *
     * @return AgentCommunication 实例
     */
    public AgentCommunication getAgentCommunication() {
        return agentCommunication;
    }

}