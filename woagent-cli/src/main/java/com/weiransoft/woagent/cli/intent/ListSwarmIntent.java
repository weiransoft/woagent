package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 列出 Swarm 意图
 *
 * @since 1.0.0
 */
public class ListSwarmIntent extends Intent {

    @Override
    public String getIntentName() {
        return "list_swarm";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return bridge.getSwarmBridge().listSwarms()
                .map(r -> (Object) r);
    }
}
