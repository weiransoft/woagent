package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 帮助意图
 *
 * @since 1.0.0
 */
public class HelpIntent extends Intent {

    private String topic;

    @Override
    public String getIntentName() {
        return "help";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return Mono.just("help"); // REPL 会处理帮助渲染
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }
}
