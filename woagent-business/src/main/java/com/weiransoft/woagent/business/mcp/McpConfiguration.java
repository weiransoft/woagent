package com.weiransoft.woagent.business.mcp;

import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/**
 * MCP 服务器集成配置类
 *
 * 职责：
 * - 注册 MCP 相关的 Spring Bean
 * - 通过 @Lazy(false) 确保 CLI 懒初始化模式下 MCP Bean 仍被急切创建
 * - 通过 McpServerProperties.isEnabled() 在运行时判断是否启用
 *
 * 设计说明：
 * CLI profile 启用了 spring.main.lazy-initialization=true，
 * 导致未被其他 Bean 直接依赖的 Bean 不会被自动创建。
 * McpServerBootstrap 实现了 SmartInitializingSingleton，
 * 必须在应用启动时就被创建，否则无法触发自动连接。
 * 因此使用 @Lazy(false) 强制急切初始化。
 *
 * 注意：不使用 @ConditionalOnProperty，因为该注解在懒初始化模式下
 * 可能导致整个 @Configuration 类被跳过。
 * 改为在 McpServerBootstrap.afterSingletonsInstantiated() 中检查 enabled 属性。
 */
@Configuration
@EnableConfigurationProperties(McpServerProperties.class)
@Lazy(false)
public class McpConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(McpConfiguration.class);

    /**
     * MCP 服务端 Bean
     * 处理客户端请求，提供工具和资源访问
     * 通过构造方法注入 Spring 管理的 ToolRegistry，确保与业务侧工具系统互通
     */
    @Bean
    @Lazy(false)
    public McpServer mcpServer(ToolRegistry toolRegistry) {
        logger.info("[MCP] McpServer Bean 创建");
        return new McpServer(toolRegistry);
    }

    /**
     * MCP 管理器 Bean
     * 管理多个 MCP 服务器实例的注册、发现和负载均衡
     */
    @Bean
    @Lazy(false)
    public McpManager mcpManager() {
        logger.info("[MCP] McpManager Bean 创建");
        return new McpManager();
    }

    /**
     * MCP 工具适配器 Bean
     * 双向适配：MCP→WoAgent（注册 MCP 工具到 ToolRegistry）和 WoAgent→MCP
     */
    @Bean
    @Lazy(false)
    public McpToolAdapter mcpToolAdapter(McpManager mcpManager, ToolExecutor toolExecutor, ToolRegistry toolRegistry) {
        logger.info("[MCP] McpToolAdapter Bean 创建");
        return new McpToolAdapter(mcpManager, toolExecutor, toolRegistry);
    }

    /**
     * MCP 服务器启动引导器 Bean
     * 在所有单例 Bean 初始化完成后自动连接配置的 MCP 服务器
     * 必须急切初始化，否则 SmartInitializingSingleton 回调不会触发
     */
    @Bean
    @Lazy(false)
    public McpServerBootstrap mcpServerBootstrap(McpServerProperties properties, McpToolAdapter mcpToolAdapter) {
        logger.info("[MCP] McpServerBootstrap Bean 创建, enabled={}, servers={}",
            properties.isEnabled(),
            properties.getServers() != null ? properties.getServers().size() : "null");
        return new McpServerBootstrap(properties, mcpToolAdapter);
    }
}
