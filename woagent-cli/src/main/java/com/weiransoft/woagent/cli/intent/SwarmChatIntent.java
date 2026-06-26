package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * Swarm 对话意图
 *
 * @since 1.0.0
 */
public class SwarmChatIntent extends Intent {

    private String swarmId;
    private String message;
    private String targetAgentId;

    @Override
    public String getIntentName() {
        return "swarm_chat";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return bridge.getSwarmBridge().sendMessage(swarmId, message, targetAgentId).map(r -> (Object) r);
    }

    @Override
    public Intent validate() {
        if (swarmId == null || swarmId.trim().isEmpty()) {
            throw new IllegalArgumentException("Swarm ID 不能为空");
        }
        if (message == null || message.trim().isEmpty()) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        return this;
    }

    public String getSwarmId() {
        return swarmId;
    }

    public void setSwarmId(String swarmId) {
        this.swarmId = swarmId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getTargetAgentId() {
        return targetAgentId;
    }

    public void setTargetAgentId(String targetAgentId) {
        this.targetAgentId = targetAgentId;
    }
}
