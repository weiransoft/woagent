package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 清除屏幕意图
 *
 * @since 1.0.0
 */
public class ClearIntent extends Intent {

    @Override
    public String getIntentName() {
        return "clear";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return Mono.just("clear"); // REPL 会处理清除
    }
}
