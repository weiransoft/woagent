package com.weiransoft.woagent.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.weiransoft.woagent.core.agent.loop.adapter.SpringAIToolAdapterImpl;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolResult;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.boot.autoconfigure.data.r2dbc.R2dbcDataAutoConfiguration;
import org.springframework.boot.autoconfigure.data.r2dbc.R2dbcRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcTransactionManagerAutoConfiguration;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import reactor.core.publisher.Mono;

import java.io.File;
import java.util.UUID;

import javax.sql.DataSource;

@SpringBootApplication(exclude = {
    R2dbcAutoConfiguration.class,
    R2dbcDataAutoConfiguration.class,
    R2dbcRepositoriesAutoConfiguration.class,
    R2dbcTransactionManagerAutoConfiguration.class,
    org.springframework.ai.autoconfigure.openai.OpenAiAutoConfiguration.class
})
@ComponentScan(basePackages = "com.weiransoft.woagent.core")
@EnableJpaRepositories(basePackages = "com.weiransoft.woagent.core.repository")
@EntityScan(basePackages = "com.weiransoft.woagent.core.entity")
@EnableCaching
public class TestApplication {
    private static final Logger log = LoggerFactory.getLogger(TestApplication.class);
    
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(TestApplication.class);
        application.setAllowBeanDefinitionOverriding(true);
        application.run(args);
    }

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        // 注册 JavaTimeModule 以支持 JDK 8 日期/时间类型的序列化
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }

    @Bean
    public DataSource dataSource() {
        DataSourceBuilder<?> dataSourceBuilder = DataSourceBuilder.create();
        dataSourceBuilder.driverClassName("org.sqlite.JDBC");
        // 使用文件系统中的临时数据库，避免内存数据库的锁定问题
        try {
            String tempDir = System.getProperty("java.io.tmpdir");
            String uniqueId = UUID.randomUUID().toString().replace("-", "");
            String dbPath = tempDir + File.separator + "testdb_" + uniqueId + ".db";
            // 删除已存在的数据库文件
            File dbFile = new File(dbPath);
            if (dbFile.exists()) {
                dbFile.delete();
            }
            String dbUrl = "jdbc:sqlite:" + dbPath;
            dataSourceBuilder.url(dbUrl);
            log.info("使用临时数据库: {}", dbPath);
        } catch (Exception e) {
            log.error("创建临时数据库失败", e);
            // 回退到内存数据库
            String dbUrl = "jdbc:sqlite:file:mem:testdb_" + UUID.randomUUID().toString().replace("-", "") + "?cache=private";
            dataSourceBuilder.url(dbUrl);
        }
        return dataSourceBuilder.build();
    }

    @Bean
    public MeterRegistry meterRegistry() {
        return new SimpleMeterRegistry();
    }

    /**
     * 提供测试用的 ToolExecutionService 实现
     * 由于实际实现 ToolExecutionServiceImpl 位于 woagent-business 模块，
     * 在 woagent-core 模块的测试中无法加载，因此提供此测试桩实现
     */
    @Bean
    public SpringAIToolAdapterImpl.ToolExecutionService toolExecutionService() {
        return new SpringAIToolAdapterImpl.ToolExecutionService() {
            @Override
            public Mono<ToolResult> execute(String toolName, ToolExecutionContext context) {
                log.debug("测试桩执行工具: toolName={}", toolName);
                return Mono.just(ToolResult.success(toolName, "测试执行结果", 0));
            }
        };
    }
}
