package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 搜索技能意图
 *
 * @since 1.0.0
 */
public class SearchSkillIntent extends Intent {

    private String keyword;

    @Override
    public String getIntentName() {
        return "search_skill";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return bridge.getSkillBridge().searchSkills(keyword).map(r -> (Object) r);
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}
