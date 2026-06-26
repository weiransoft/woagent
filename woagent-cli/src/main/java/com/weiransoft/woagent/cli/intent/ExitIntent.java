package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 退出意图
 *
 * @since 1.0.0
 */
public class ExitIntent extends Intent {

    @Override
    public String getIntentName() {
        return "exit";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return Mono.just("exit"); // REPL 会处理退出
    }
}
