package com.weiransoft.woagent.app;

import com.weiransoft.woagent.core.connector.ModelConnectorManager;
import com.weiransoft.woagent.core.connector.OpenAIConnector;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.llm.LLMServiceProperties;
import com.weiransoft.woagent.core.llm.OllamaLLMService;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.security.EncryptionService;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import javax.sql.DataSource;

/**
 * 测试应用配置
 * 用于配置测试环境所需的所有 Bean
 */
@SpringBootApplication(
    exclude = {
        R2dbcAutoConfiguration.class,
        ReactiveSecurityAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class
    }
)
@ComponentScan(
    basePackages = "com.weiransoft.woagent",
    excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = {
        "com\\.weiransoft\\.woagent\\.app\\.config.*",
        "com\\.weiransoft\\.woagent\\.app\\.controller.*",
        "com\\.weiransoft\\.woagent\\.app\\.listener.*",
        "com\\.weiransoft\\.woagent\\.app\\.task.*"
    })
)
@EnableJpaRepositories(
    basePackages = {
        "com.weiransoft.woagent.core.repository",
        "com.weiransoft.woagent.business.repository"
    }
)
public class TestApplication {
    public static void main(String[] args) {
        SpringApplication.run(TestApplication.class, args);
    }

    @Bean
    public DataSource dataSource() {
        DataSourceBuilder<?> dataSourceBuilder = DataSourceBuilder.create();
        dataSourceBuilder.driverClassName("org.sqlite.JDBC");
        dataSourceBuilder.url("jdbc:sqlite:/Users/wangwei/claw/WoAgent/woagent-app/data/WoAgent.db");
        return dataSourceBuilder.build();
    }

    @Bean
    public ModelProviderManager modelProviderManager() {
        return new ModelProviderManager();
    }

    @Bean
    public ModelConnectorManager modelConnectorManager() {
        ModelConnectorManager manager = new ModelConnectorManager();
        // 预先注册 OpenAI 连接器（数据库中的 provider 都使用 openai 连接器）
        manager.registerConnector(new OpenAIConnector()).block();
        return manager;
    }

    @Bean
    public EncryptionService encryptionService() {
        return new EncryptionService();
    }

    @Bean
    public OllamaApi ollamaApi() {
        return new OllamaApi("http://localhost:11434");
    }

    @Bean
    public ChatModel chatModel(OllamaApi ollamaApi) {
        // Spring AI 1.0.0-M5+ 改用无 with 前缀的新版 builder 方法
        OllamaOptions options = OllamaOptions.builder()
            .model("llama2")
            .build();

        return OllamaChatModel.builder()
            .ollamaApi(ollamaApi)
            .defaultOptions(options)
            .build();
    }

    @Bean
    public LLMService llmService(ChatModel chatModel) {
        return new OllamaLLMService(chatModel, "llama2");
    }

    @Bean
    public LLMServiceManager llmServiceManager(LLMService llmService) {
        LLMServiceManager manager = new LLMServiceManager(new LLMServiceProperties());
        manager.registerService("ollama", llmService);
        manager.setDefaultService("ollama");
        return manager;
    }
}
