package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 列出技能意图
 *
 * @since 1.0.0
 */
public class ListSkillIntent extends Intent {

    @Override
    public String getIntentName() {
        return "list_skill";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return bridge.getSkillBridge().listInstalledSkills().map(r -> (Object) r);
    }
}
