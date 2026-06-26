package com.weiransoft.woagent.business;

import com.weiransoft.woagent.core.llm.LLMService;
import org.springframework.ai.chat.messages.Message;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

/**
 * 最小化测试配置 - 只加载必要的组件
 *
 * 设计原则：
 * 1. 不使用 @ComponentScan，避免自动加载所有组件
 * 2. 只提供最基础的 Bean（DataSource, LLMService）
 * 3. 手动创建需要测试的组件
 */
@SpringBootApplication(
    scanBasePackages = {},  // 不扫描任何包
    exclude = {
        R2dbcAutoConfiguration.class,
        ReactiveSecurityAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        org.springframework.ai.autoconfigure.openai.OpenAiAutoConfiguration.class,
        org.springframework.ai.autoconfigure.ollama.OllamaAutoConfiguration.class,
        org.springframework.boot.actuate.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration.class,
        org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration.class,
        org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration.class
    }
)
public class MinimalTestConfig {

    /**
     * SQLite 内存数据库
     */
    @Bean
    public DataSource dataSource() {
        DataSourceBuilder<?> builder = DataSourceBuilder.create();
        builder.driverClassName("org.sqlite.JDBC");
        builder.url("jdbc:sqlite::memory:?cache=shared");
        return builder.build();
    }

    /**
     * 测试用 LLMService - 返回简单的固定响应
     */
    @Bean("llmService")
    @Primary
    public LLMService testLLMService() {
        return new LLMService() {
            @Override
            public String getName() {
                return "test-llm";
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
                return Mono.just(LLMResponse.success(
                    "测试响应: " + userMessage,
                    "test-model",
                    10,
                    20
                ));
            }

            @Override
            public Mono<LLMResponse> chat(String systemPrompt, String userMessage) {
                return Mono.just(LLMResponse.success(
                    "测试响应: " + userMessage,
                    "test-model",
                    10,
                    20
                ));
            }

            @Override
            public Mono<LLMResponse> chat(List<Message> messages) {
                return Mono.just(LLMResponse.success(
                    "测试响应",
                    "test-model",
                    10,
                    20
                ));
            }

            @Override
            public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
                return Mono.just(LLMResponse.success(
                    "测试响应",
                    "test-model",
                    10,
                    20
                ));
            }

            @Override
            public Flux<String> chatStream(String userMessage) {
                return Flux.just("测试", "流式", "响应");
            }

            @Override
            public Flux<String> chatStream(String systemPrompt, String userMessage) {
                return Flux.just("测试", "流式", "响应");
            }

            @Override
            public Flux<String> chatStream(List<Message> messages) {
                return Flux.just("测试", "流式", "响应");
            }

            @Override
            public void registerFunction(org.springframework.ai.model.function.FunctionCallback functionCallback) {
                // 测试实现
            }

            @Override
            public void registerFunctions(List<org.springframework.ai.model.function.FunctionCallback> functionCallbacks) {
                // 测试实现
            }

            @Override
            public Mono<List<ModelInfo>> getAvailableModels() {
                return Mono.just(List.of(
                    new ModelInfo("test-model", "test", 4096, true, true, false, 0.0, 0.0)
                ));
            }

            @Override
            public ModelInfo getCurrentModel() {
                return new ModelInfo("test-model", "test", 4096, true, true, false, 0.0, 0.0);
            }

            @Override
            public void setModel(String modelName) {
                // 测试实现
            }

            @Override
            public Mono<Integer> countTokens(String text) {
                return Mono.just(text.length() / 4);
            }

            @Override
            public Mono<Integer> countTokens(List<Message> messages) {
                return Mono.just(messages.size() * 10);
            }

            @Override
            public void close() {
                // 测试实现
            }
        };
    }
}
