package com.weiransoft.woagent.api.e2e;

import com.weiransoft.woagent.business.swarm.ConsensusManager;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.core.agent.AgentManager;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Primary;

import static org.mockito.Mockito.mock;

/**
 * E2E 测试专用 Spring Boot 应用
 * 用于跨模块端到端场景测试，排除数据库自动配置，使用内存中的组件
 * 
 * 特点：
 * - 排除 JPA/DataSource 自动配置，避免数据库依赖
 * - 扫描 E2E 测试配置包，提供必要的 Bean
 * - 不启用 Web 环境（由 @SpringBootTest 中的 webEnvironment 控制）
 * 
 * @author woagent
 */
@SpringBootApplication(
    exclude = {
        DataSourceAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class
    }
)
@ComponentScan(basePackages = {
    "com.weiransoft.woagent.api.e2e"
})
public class E2ETestApplication {

    public static void main(String[] args) {
        SpringApplication.run(E2ETestApplication.class, args);
    }

    /**
     * 提供 SwarmManager Bean 用于 E2E 测试
     * 使用内存存储，不依赖数据库
     * 
     * @return SwarmManager 实例
     */
    @Bean
    @Primary
    public SwarmManager swarmManager() {
        return new SwarmManager();
    }

    /**
     * 提供 ConsensusManager Bean 用于 E2E 测试
     * 
     * @return ConsensusManager 实例
     */
    @Bean
    @Primary
    public ConsensusManager consensusManager() {
        return new ConsensusManager();
    }

    /**
     * 提供 AgentManager Bean 用于 E2E 测试
     * 
     * @return AgentManager 实例
     */
    @Bean
    @Primary
    public AgentManager agentManager() {
        return new AgentManager();
    }

    /**
     * 提供 WorkflowEngine Bean 用于 E2E 测试
     * 使用 Mockito mock 避免复杂的依赖
     * 
     * @return WorkflowEngine mock 实例
     */
    @Bean
    @Primary
    public WorkflowEngine workflowEngine() {
        return mock(WorkflowEngine.class);
    }
}