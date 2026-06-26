package com.weiransoft.woagent.core.llm;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.resilience.ResilientLLMService;
import com.weiransoft.woagent.core.security.PromptSanitizer;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 安全的 LLM 调用包装器
 * 在调用 LLM 前自动进行 Prompt 安全检查和清理
 *
 * 功能：
 * - 自动清理用户输入
 * - 防止 Prompt Injection 攻击
 * - 构建安全的 Prompt
 * - 记录安全事件
 *
 * 弹性保护 (2026-06-10 增强):
 * - 通过 ResilientLLMService 应用断路器、重试、限流
 * - 通过 @CircuitBreaker / @Retry / @RateLimiter 注解在调用层提供额外保护
 * - 关键路径在熔断时返回安全降级响应
 */
@Component
public class SecureLLMCaller {

    private static final Logger logger = LoggerFactory.getLogger(SecureLLMCaller.class);

    private final LLMServiceManager llmServiceManager;
    private final PromptSanitizer promptSanitizer;
    private final ResilientLLMService resilientLLMService;

    @Autowired
    public SecureLLMCaller(LLMServiceManager llmServiceManager,
                           PromptSanitizer promptSanitizer,
                           ResilientLLMService resilientLLMService) {
        this.llmServiceManager = llmServiceManager;
        this.promptSanitizer = promptSanitizer;
        this.resilientLLMService = resilientLLMService;
    }

    /**
     * 安全地调用 LLM（使用默认服务）
     *
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @return LLM 响应
     */
    @Observe(
            eventType = ObserverEvent.EventType.LLM_REQUEST,
            message = "安全 LLM 调用",
            recordParameters = true,
            recordDuration = true,
            source = "secure-llm-caller"
    )
    @CircuitBreaker(name = "llm-service", fallbackMethod = "fallbackCall")
    @Retry(name = "llm-service")
    @RateLimiter(name = "llm-service")
    public Mono<String> callSecurely(String systemPrompt, String userInput) {
        return callSecurely(null, systemPrompt, userInput, null);
    }

    /**
     * 安全地调用 LLM（指定服务）
     *
     * @param serviceName LLM 服务名称（null 使用默认）
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @param options 额外选项
     * @return LLM 响应
     */
    @Observe(
            eventType = ObserverEvent.EventType.LLM_REQUEST,
            message = "安全 LLM 调用: #serviceName",
            recordParameters = true,
            recordDuration = true,
            source = "secure-llm-caller"
    )
    @CircuitBreaker(name = "llm-service", fallbackMethod = "fallbackCall")
    @Retry(name = "llm-service")
    @RateLimiter(name = "llm-service")
    public Mono<String> callSecurely(String serviceName, String systemPrompt, String userInput, Map<String, Object> options) {
        return Mono.fromCallable(() -> {
            // 1. 清理用户输入
            String sanitizedInput;
            try {
                sanitizedInput = promptSanitizer.sanitize(userInput);
                logger.debug("用户输入已清理，原始长度：{}，清理后长度：{}",
                    userInput != null ? userInput.length() : 0,
                    sanitizedInput != null ? sanitizedInput.length() : 0);
            } catch (SecurityException e) {
                logger.warn("检测到潜在的 Prompt Injection 攻击：{}", e.getMessage());
                throw e;
            }

            // 2. 构建安全的 Prompt
            String safePrompt = promptSanitizer.buildSafePrompt(systemPrompt, sanitizedInput);

            return safePrompt;
        })
        .flatMap(safePrompt -> {
            // 3. 调用 LLM 服务
            LLMService service;
            if (serviceName != null && !serviceName.isEmpty()) {
                service = llmServiceManager.getService(serviceName)
                    .orElseThrow(() -> new IllegalArgumentException("LLM 服务不存在: " + serviceName));
            } else {
                service = llmServiceManager.getDefaultService()
                    .orElseThrow(() -> new IllegalStateException("未配置默认 LLM 服务"));
            }

            // 4. 执行调用（使用 ResilientLLMService 提供断路器/重试/限流保护）
            return resilientLLMService.chatWithResilience(service, systemPrompt, safePrompt, options == null ? Map.of() : options)
                    .map(response -> response.content() != null ? response.content() : "");
        })
        .doOnSuccess(response -> {
            logger.debug("LLM 调用成功，响应长度：{}", response != null ? response.length() : 0);
        })
        .doOnError(error -> {
            logger.error("LLM 调用失败：{}", error.getMessage());
        });
    }

    /**
     * 断路器开启时的降级方法
     * 当 LLM 服务熔断时, 返回友好提示信息, 避免级联失败
     *
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @param throwable 触发降级的异常
     * @return 降级响应
     */
    @SuppressWarnings("unused")
    private Mono<String> fallbackCall(String systemPrompt, String userInput, Throwable throwable) {
        logger.warn("[LLM-FALLBACK] 触发降级: error={}", throwable.getMessage());
        return Mono.just("LLM 服务暂时不可用，请稍后再试 (断路器已开启)");
    }

    /**
     * 断路器开启时的降级方法 (重载)
     *
     * @param serviceName LLM 服务名称
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @param options 额外选项
     * @param throwable 触发降级的异常
     * @return 降级响应
     */
    @SuppressWarnings("unused")
    private Mono<String> fallbackCall(String serviceName, String systemPrompt, String userInput,
                                      Map<String, Object> options, Throwable throwable) {
        logger.warn("[LLM-FALLBACK] 触发降级: service={}, error={}", serviceName, throwable.getMessage());
        return Mono.just("LLM 服务暂时不可用，请稍后再试 (断路器已开启)");
    }

    /**
     * 批量安全调用（用于多个独立的查询）
     *
     * @param systemPrompt 系统提示词
     * @param userInputs 用户输入列表
     * @return LLM 响应列表
     */
    public Mono<java.util.List<String>> callSecurelyBatch(String systemPrompt, java.util.List<String> userInputs) {
        return reactor.core.publisher.Flux.fromIterable(userInputs)
            .flatMap(input -> callSecurely(systemPrompt, input))
            .collectList();
    }

    /**
     * 验证用户输入是否安全（不执行调用）
     *
     * @param userInput 用户输入
     * @return 是否安全
     */
    public boolean isInputSafe(String userInput) {
        return promptSanitizer.isSafe(userInput);
    }

    /**
     * 清理用户输入（不执行调用）
     *
     * @param userInput 用户输入
     * @return 清理后的输入
     * @throws SecurityException 如果检测到攻击
     */
    public String sanitizeInput(String userInput) throws SecurityException {
        return promptSanitizer.sanitize(userInput);
    }
}
