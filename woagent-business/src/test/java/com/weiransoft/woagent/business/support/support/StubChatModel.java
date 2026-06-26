package com.weiransoft.woagent.business.support.support;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.AssistantMessage;
import reactor.core.publisher.Flux;

import java.util.Collections;

/**
 * 测试用的 ChatModel 桩实现 (Stub)
 * 替代真实的 AI 服务调用，返回固定的测试数据
 */
public class StubChatModel implements ChatModel {

    @Override
    public ChatResponse call(Prompt prompt) {
        Generation generation = new Generation(new AssistantMessage("这是一个测试响应 (Stub)"));
        return new ChatResponse(Collections.singletonList(generation));
    }

    @Override
    public ChatOptions getDefaultOptions() {
        return null;
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        Generation generation = new Generation(new AssistantMessage("这是一个测试流式响应 (Stub)"));
        return Flux.just(new ChatResponse(Collections.singletonList(generation)));
    }
}
