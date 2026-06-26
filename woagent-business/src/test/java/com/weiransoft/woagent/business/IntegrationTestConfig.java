package com.weiransoft.woagent.business;

import com.weiransoft.woagent.core.llm.LLMService;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.JpaVendorAdapter;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * 集成测试配置
 *
 * 设计原则：
 * 1. 使用真实的 SQLite 内存数据库
 * 2. 提供简化的 LLMService 实现（不依赖外部 API）
 * 3. 排除需要外部依赖的组件（如 AgentLoader）
 * 4. 保留所有核心业务逻辑组件
 */
@SpringBootApplication(
    exclude = {
        R2dbcAutoConfiguration.class,
        ReactiveSecurityAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class,
        // 排除所有 Spring AI 自动配置
        org.springframework.ai.autoconfigure.openai.OpenAiAutoConfiguration.class,
        org.springframework.ai.autoconfigure.ollama.OllamaAutoConfiguration.class,
        org.springframework.boot.actuate.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration.class
    }
)
@ComponentScan(
    basePackages = "com.weiransoft.woagent",
    excludeFilters = {
        // 排除会自动加载智能体的组件
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
            com.weiransoft.woagent.business.agent.AgentLoader.class
        }),
        // 排除需要外部配置的组件
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.weiransoft\\.woagent\\.core\\.config\\..*"),
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.weiransoft\\.woagent\\.core\\.security\\..*"),
        // 排除 LLMServiceManager（我们提供测试专用的 LLMService）
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
            com.weiransoft.woagent.core.llm.LLMServiceManager.class
        }),
        // 排除 AgentLoop 相关组件（避免 ChatModel 冲突）
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.weiransoft\\.woagent\\.business\\.agent\\.loop\\..*"),
        // 排除会导致初始化阻塞的组件
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
            com.weiransoft.woagent.business.security.ToolApprovalEventListener.class,
            com.weiransoft.woagent.business.tools.annotation.ToolAutoRegistrationConfiguration.class
        }),
        // 排除 WebSocket 配置（测试环境不需要 WebSocket；@EnableWebSocketMessageBroker 会导致 subProtocolWebSocketHandler 报 No handlers）
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
            com.weiransoft.woagent.business.boss.notification.channels.websocket.WebSocketConfig.class
        }),
        // 排除 WebSocket 和通知相关组件
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.weiransoft\\.woagent\\.business\\.boss\\.notification\\..*"),
        // 排除测试配置类避免 Bean 重复定义
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.weiransoft\\.woagent\\.business\\.MinimalTestConfig"),
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.weiransoft\\.woagent\\.business\\.config\\.BusinessTestConfiguration")
    }
)
@EnableJpaRepositories(basePackages = {
    "com.weiransoft.woagent.core.repository",
    "com.weiransoft.woagent.business"
})
@EnableTransactionManagement
public class IntegrationTestConfig {

    /**
     * SQLite 内存数据库（使用 cache=shared 模式确保多连接共享 schema）
     */
    @Bean
    public DataSource dataSource() {
        DataSourceBuilder<?> builder = DataSourceBuilder.create();
        builder.driverClassName("org.sqlite.JDBC");
        builder.url("jdbc:sqlite:file:memdb?mode=memory&cache=shared");
        return builder.build();
    }

    /**
     * 显式创建 EntityManagerFactory，替代 Spring Boot JPA 自动配置
     * 解决 SQLite 驱动下自动配置 entityManagerFactory 失败的问题
     */
    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(dataSource);
        em.setPackagesToScan(
            "com.weiransoft.woagent.core.entity",
            "com.weiransoft.woagent.core.evolution",
            "com.weiransoft.woagent.business"
        );

        JpaVendorAdapter vendorAdapter = new HibernateJpaVendorAdapter();
        em.setJpaVendorAdapter(vendorAdapter);

        Properties jpaProperties = new Properties();
        jpaProperties.setProperty("hibernate.dialect", "org.hibernate.community.dialect.SQLiteDialect");
        jpaProperties.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        jpaProperties.setProperty("hibernate.show_sql", "false");
        jpaProperties.setProperty("hibernate.format_sql", "false");
        em.setJpaProperties(jpaProperties);

        return em;
    }

    /**
     * 显式创建 TransactionManager
     */
    @Bean
    public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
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
            public Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages) {
                return Mono.just(LLMResponse.success(
                    "测试响应",
                    "test-model",
                    10,
                    20
                ));
            }

            @Override
            public Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages, Map<String, Object> parameters) {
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
            public Flux<String> chatStream(List<org.springframework.ai.chat.messages.Message> messages) {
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
            public Mono<Integer> countTokens(List<org.springframework.ai.chat.messages.Message> messages) {
                return Mono.just(messages.size() * 10);
            }

            @Override
            public void close() {
                // 测试实现
            }
        };
    }

    /**
     * 测试用 ChatModel - Spring AI 兼容
     * 注意：不使用 @Primary，避免与 BusinessTestConfiguration 冲突
     */
    @SuppressWarnings("deprecation")
    @Bean("testChatModel")
    public ChatModel testChatModel() {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return ChatResponse.builder()
                    .withGenerations(List.of())
                    .build();
            }
        };
    }
}
