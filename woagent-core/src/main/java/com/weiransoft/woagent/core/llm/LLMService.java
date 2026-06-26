package com.weiransoft.woagent.core.llm;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.model.function.FunctionCallback;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * LLM 服务接口
 * 定义大语言模型的核心操作
 */
public interface LLMService {

    /**
     * 获取服务名称
     * @return 服务名称
     */
    String getName();

    /**
     * 获取服务类型
     * @return 服务类型
     */
    LLMServiceType getType();

    /**
     * 检查服务是否可用
     * @return 是否可用
     */
    Mono<Boolean> isAvailable();

    /**
     * 执行单轮对话
     * @param userMessage 用户消息
     * @return 响应
     */
    Mono<LLMResponse> chat(String userMessage);

    /**
     * 执行单轮对话（带系统提示）
     * @param systemPrompt 系统提示
     * @param userMessage 用户消息
     * @return 响应
     */
    Mono<LLMResponse> chat(String systemPrompt, String userMessage);

    /**
     * 执行多轮对话
     * @param messages 消息列表
     * @return 响应
     */
    Mono<LLMResponse> chat(List<Message> messages);

    /**
     * 执行多轮对话（带参数）
     * @param messages 消息列表
     * @param parameters 模型参数（支持 "model" 键覆盖当前模型）
     * @return 响应
     */
    Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters);

    /**
     * 使用缓存优先格式化消息执行对话
     * <p>此方法必须由 Provider 自行实现，禁止走 Spring AI Message 转换路径，
     * 以保证不可变前缀的字节级一致性，激活 DeepSeek / Claude / OpenAI
     * 的提示词前缀缓存命中率（实测 99%+）</p>
     *
     * <p>默认实现：抛 {@link UnsupportedOperationException} 强制 Provider 实现，
     * 避免无意识调用 default 实现导致缓存命中率归零</p>
     *
     * <p>实现要点：</p>
     * <ul>
     *   <li>直接使用 formattedMessages（Map&lt;role, content&gt;）构造 HTTP 请求体</li>
     *   <li>不要将 Map 转换为 Spring AI Message 再走 chat(List&lt;Message&gt;)</li>
     *   <li>响应中提取 prompt_cache_hit_tokens / prompt_cache_miss_tokens 写入 metadata</li>
     *   <li>metadata 中标记 cache_first=true 用于后续统计</li>
     * </ul>
     *
     * @param formattedMessages 已格式化的消息列表（role + content 键值对）
     * @param parameters        模型参数（支持 "model" 键覆盖当前模型）
     * @return 响应
     * @throws UnsupportedOperationException 如果 Provider 未实现此方法
     */
    default Mono<LLMResponse> chatWithCacheFirstMessages(
            java.util.List<java.util.Map<String, String>> formattedMessages,
            java.util.Map<String, Object> parameters) {
        return Mono.error(new UnsupportedOperationException(
                "chatWithCacheFirstMessages 必须在 Provider (" + getClass().getSimpleName()
                        + ") 中实现，禁止走 default 回退路径，否则会破坏 Cache-First 字节前缀一致性。"
                        + "请参考 DeepSeekLLMService.chatWithCacheFirstMessages 的真实实现。"));
    }

    /**
     * 使用指定模型执行对话（不改变默认模型，线程安全）
     * 通过 parameters 传递 model 参数实现按请求选模型
     *
     * @param messages 消息列表
     * @param model 指定模型名称（如 deepseek-v4-flash 或 deepseek-v4-pro）
     * @return 响应
     */
    default Mono<LLMResponse> chatWithModel(List<Message> messages, String model) {
        Map<String, Object> params = new java.util.HashMap<>();
        params.put("model", model);
        return chat(messages, params);
    }

    /**
     * 使用指定模型执行对话（带系统提示，不改变默认模型，线程安全）
     *
     * @param systemPrompt 系统提示
     * @param userMessage 用户消息
     * @param model 指定模型名称
     * @return 响应
     */
    default Mono<LLMResponse> chatWithModel(String systemPrompt, String userMessage, String model) {
        List<Message> messages = new java.util.ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            messages.add(new SystemMessage(systemPrompt));
        }
        messages.add(new UserMessage(userMessage));
        return chatWithModel(messages, model);
    }

    /**
     * 流式对话
     * @param userMessage 用户消息
     * @return 响应流
     */
    Flux<String> chatStream(String userMessage);

    /**
     * 流式对话（带系统提示）
     * @param systemPrompt 系统提示
     * @param userMessage 用户消息
     * @return 响应流
     */
    Flux<String> chatStream(String systemPrompt, String userMessage);

    /**
     * 流式对话（多轮）
     * @param messages 消息列表
     * @return 响应流
     */
    Flux<String> chatStream(List<Message> messages);

    /**
     * 注册函数回调
     * @param functionCallback 函数回调
     */
    void registerFunction(FunctionCallback functionCallback);

    /**
     * 注册函数回调列表
     * @param functionCallbacks 函数回调列表
     */
    void registerFunctions(List<FunctionCallback> functionCallbacks);

    /**
     * 获取可用模型列表
     * @return 模型列表
     */
    Mono<List<ModelInfo>> getAvailableModels();

    /**
     * 获取当前使用的模型
     * @return 当前模型信息
     */
    ModelInfo getCurrentModel();

    /**
     * 设置使用的模型
     * @param modelName 模型名称
     */
    void setModel(String modelName);

    /**
     * 计算 Token 数量
     * @param text 文本
     * @return Token 数量
     */
    Mono<Integer> countTokens(String text);

    /**
     * 计算消息列表的 Token 数量
     * @param messages 消息列表
     * @return Token 数量
     */
    Mono<Integer> countTokens(List<Message> messages);

    /**
     * 关闭服务
     */
    void close();

    /**
     * LLM 服务类型枚举
     */
    enum LLMServiceType {
        OPENAI("OpenAI"),
        AZURE_OPENAI("Azure OpenAI"),
        OLLAMA("Ollama"),
        ANTHROPIC("Anthropic"),
        DEEPSEEK("DeepSeek"),
        MOKA("MokaAI"),
        LOCAL("Local Model"),
        CUSTOM("Custom");

        private final String displayName;

        LLMServiceType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * 模型信息
     */
    record ModelInfo(
        String name,
        String provider,
        int maxTokens,
        boolean supportsStreaming,
        boolean supportsFunctionCalling,
        boolean supportsVision,
        double inputCostPer1kTokens,
        double outputCostPer1kTokens
    ) {}

    /**
     * LLM 响应
     */
    record LLMResponse(
        String content,
        String model,
        int promptTokens,
        int completionTokens,
        int totalTokens,
        double cost,
        Map<String, Object> metadata,
        boolean success,
        String errorMessage
    ) {
        /**
         * 创建成功响应
         */
        public static LLMResponse success(String content, String model, 
                                          int promptTokens, int completionTokens) {
            return new LLMResponse(
                content, model, promptTokens, completionTokens,
                promptTokens + completionTokens, 0.0,
                Map.of(), true, null
            );
        }

        /**
         * 创建失败响应
         */
        public static LLMResponse failure(String errorMessage) {
            return new LLMResponse(
                null, null, 0, 0, 0, 0.0,
                Map.of(), false, errorMessage
            );
        }
    }
}
