package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 创建 Swarm 意图
 *
 * @since 1.0.0
 */
public class CreateSwarmIntent extends Intent {

    private String name;
    private String description;

    @Override
    public String getIntentName() {
        return "create_swarm";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        String swarmId = "swarm-" + System.currentTimeMillis();
        return bridge.getSwarmBridge().createSwarm(swarmId, name, description)
                .map(r -> (Object) r);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
