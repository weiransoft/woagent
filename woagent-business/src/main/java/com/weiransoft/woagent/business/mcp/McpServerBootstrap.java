package com.weiransoft.woagent.business.mcp;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MCP 服务器启动引导器
 * 在所有单例 Bean 初始化完成后自动连接配置的 MCP 服务器，发现并注册工具
 *
 * 配置方式（application-cli.yml）：
 * woagent:
 *   mcp:
 *     enabled: true
 *     servers:
 *       - name: duckduckgo-search
 *         command: npx
 *         args: ["-y", "duckduckgo-websearch"]
 *       - name: duckduckgo-advanced
 *         command: npx
 *         args: ["-y", "@ericthered926/duckduckgo-mcp-server"]
 *
 * 工作流程：
 * 1. 读取配置中的 MCP 服务器列表
 * 2. 对每个服务器，启动子进程并建立 stdio 连接
 * 3. 发送 initialize 请求完成握手
 * 4. 发送 tools/list 请求获取工具列表
 * 5. 通过 McpToolAdapter 将 MCP 工具注册到 ToolRegistry
 *
 * 设计说明：
 * 使用 SmartInitializingSingleton 而非 ApplicationListener<ApplicationReadyEvent>，
 * 因为在 CLI 懒初始化模式下，ApplicationListener 可能无法正确注册。
 * McpStdioClient 使用同步阻塞方式通信，避免 Reactor 异步调度导致的 EPIPE 问题。
 */
public class McpServerBootstrap implements SmartInitializingSingleton {

    private static final Logger logger = LoggerFactory.getLogger(McpServerBootstrap.class);

    /** 已连接的 MCP stdio 客户端 */
    private final Map<String, McpStdioClient> clients = new ConcurrentHashMap<>();

    /** MCP 服务器配置属性 */
    private final McpServerProperties properties;

    /** MCP 工具适配器 */
    private final McpToolAdapter mcpToolAdapter;

    public McpServerBootstrap(McpServerProperties properties, McpToolAdapter mcpToolAdapter) {
        this.properties = properties;
        this.mcpToolAdapter = mcpToolAdapter;
        logger.info("[MCP] McpServerBootstrap 构造, enabled={}, servers={}",
            properties.isEnabled(),
            properties.getServers() != null ? properties.getServers().size() : "null");
    }

    /**
     * 所有单例 Bean 初始化完成后自动连接 MCP 服务器
     * SmartInitializingSingleton 回调，比 ApplicationListener<ApplicationReadyEvent> 更可靠
     *
     * 使用同步方式逐个连接 MCP 服务器，确保每个连接完成后再继续。
     * McpStdioClient.connect() 内部使用 BlockingQueue 同步等待响应，
     * 不会出现 Reactor 异步调度导致的 EPIPE 问题。
     */
    @Override
    public void afterSingletonsInstantiated() {
        logger.info("[MCP] afterSingletonsInstantiated 被调用, enabled={}", properties.isEnabled());
        if (!properties.isEnabled()) {
            logger.info("MCP 服务器集成未启用 (woagent.mcp.enabled=false)");
            return;
        }

        List<McpServerProperties.McpServerConfig> servers = properties.getServers();
        if (servers == null || servers.isEmpty()) {
            logger.info("未配置 MCP 服务器，跳过自动连接");
            return;
        }

        logger.info("开始连接 {} 个 MCP 服务器...", servers.size());

        for (McpServerProperties.McpServerConfig serverConfig : servers) {
            McpStdioClient.McpServerConfig stdioConfig = serverConfig.toStdioConfig();
            String serverName = serverConfig.getName();

            try {
                /* 直接调用 connectSync()，在当前线程同步执行，避免 Reactor 调度问题 */
                McpStdioClient client = new McpStdioClient(stdioConfig);
                clients.put(serverName, client);

                boolean success = client.connectSync();
                if (success) {
                    logger.info("MCP 服务器连接成功: {}", serverName);
                    discoverAndRegisterTools(serverName);
                } else {
                    logger.warn("MCP 服务器连接失败: {}", serverName);
                }
            } catch (Exception e) {
                logger.error("MCP 服务器连接异常: {} - {}", serverName, e.getMessage());
            }
        }
    }

    /**
     * 发现并注册 MCP 服务器的工具
     * 使用同步方式获取工具列表
     */
    private void discoverAndRegisterTools(String serverName) {
        McpStdioClient client = clients.get(serverName);
        if (client == null || !client.isConnected()) {
            logger.warn("MCP 服务器未连接，无法发现工具: {}", serverName);
            return;
        }

        try {
            /* 直接调用同步方法获取工具列表 */
            McpResponse response = client.listToolsSync();
            if (response != null && response.isSuccess() && response.getResult() instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> resultMap = (Map<String, Object>) response.getResult();
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> tools = (List<Map<String, Object>>) resultMap.get("tools");

                if (tools != null && !tools.isEmpty()) {
                    logger.info("MCP 服务器 {} 提供 {} 个工具", serverName, tools.size());

                    for (Map<String, Object> toolInfo : tools) {
                        String toolName = (String) toolInfo.get("name");
                        String description = (String) toolInfo.get("description");

                        logger.info("  - {}: {}", toolName,
                            description != null ? description.substring(0, Math.min(description.length(), 80)) : "");

                        try {
                            McpToolAdapter.McpToolRegistration registration = new McpToolAdapter.McpToolRegistration();
                            registration.setServerName(serverName);
                            registration.setToolName(toolName);
                            registration.setDescription(description);
                            registration.setInputSchema(toolInfo.get("inputSchema"));

                            mcpToolAdapter.registerMcpTool(registration, client);
                            logger.info("MCP 工具已注册: {} (from {})", toolName, serverName);
                        } catch (Exception e) {
                            logger.warn("注册 MCP 工具失败: {} - {}", toolName, e.getMessage());
                        }
                    }
                } else {
                    logger.info("MCP 服务器 {} 未提供工具", serverName);
                }
            } else {
                logger.warn("获取 MCP 工具列表失败: {}", serverName);
            }
        } catch (Exception e) {
            logger.error("获取 MCP 工具列表异常: {} - {}", serverName, e.getMessage());
        }
    }

    /**
     * 获取已连接的 MCP 客户端
     */
    public McpStdioClient getClient(String serverName) {
        return clients.get(serverName);
    }

    /**
     * 获取所有已连接的 MCP 客户端
     */
    public Map<String, McpStdioClient> getClients() {
        return Collections.unmodifiableMap(clients);
    }

    /**
     * 关闭所有 MCP 连接（应用关闭时自动调用）
     */
    @PreDestroy
    public void shutdown() {
        for (Map.Entry<String, McpStdioClient> entry : clients.entrySet()) {
            try {
                entry.getValue().disconnect().block(java.time.Duration.ofSeconds(5));
                logger.info("MCP 服务器已断开: {}", entry.getKey());
            } catch (Exception e) {
                logger.warn("MCP 服务器断开失败: {} - {}", entry.getKey(), e.getMessage());
            }
        }
        clients.clear();
    }
}
