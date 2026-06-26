package com.weiransoft.woagent.business.support.support;

import com.weiransoft.woagent.core.llm.LLMService;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.model.function.FunctionCallback;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 测试用的 LLMService 桩实现 (Stub)
 * 替代真实的 LLM 服务，返回固定的测试数据
 */
public class StubLLMService implements LLMService {

    @Override
    public String getName() {
        return "StubLLM";
    }

    @Override
    public LLMServiceType getType() {
        return LLMServiceType.CUSTOM;
    }

    @Override
    public Mono<Boolean> isAvailable() {
        return Mono.just(true);
    }

    @Override
    public Mono<LLMResponse> chat(String userMessage) {
        return Mono.just(LLMResponse.success("Stub 响应: " + userMessage, "stub-model", 10, 10));
    }

    @Override
    public Mono<LLMResponse> chat(String systemPrompt, String userMessage) {
        return Mono.just(LLMResponse.success("Stub 响应(带系统提示): " + userMessage, "stub-model", 10, 10));
    }

    @Override
    public Mono<LLMResponse> chat(List<Message> messages) {
        return Mono.just(LLMResponse.success("Stub 多轮对话响应", "stub-model", 10, 10));
    }

    @Override
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        return Mono.just(LLMResponse.success("Stub 带参数对话响应", "stub-model", 10, 10));
    }

    @Override
    public Flux<String> chatStream(String userMessage) {
        return Flux.just("Stub", " ", "Stream", " ", "Response");
    }

    @Override
    public Flux<String> chatStream(String systemPrompt, String userMessage) {
        return Flux.just("Stub", " ", "Stream", " ", "Response", " ", "(System)");
    }

    @Override
    public Flux<String> chatStream(List<Message> messages) {
        return Flux.just("Stub", " ", "Multi-turn", " ", "Stream");
    }

    @Override
    public void registerFunction(FunctionCallback functionCallback) {
        // Do nothing
    }

    @Override
    public void registerFunctions(List<FunctionCallback> functionCallbacks) {
        // Do nothing
    }

    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return Mono.just(Collections.singletonList(
            new ModelInfo("stub-model", "Stub", 4096, true, true, false, 0.0, 0.0)
        ));
    }

    @Override
    public ModelInfo getCurrentModel() {
        return new ModelInfo("stub-model", "Stub", 4096, true, true, false, 0.0, 0.0);
    }

    @Override
    public void setModel(String modelName) {
        // Do nothing
    }

    @Override
    public Mono<Integer> countTokens(String text) {
        return Mono.just(text.length());
    }

    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        return Mono.just(messages.size() * 10);
    }

    @Override
    public void close() {
        // Do nothing
    }
}
