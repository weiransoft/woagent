package com.weiransoft.woagent.business.mcp;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MCP 管理器
 * 管理多个 MCP 服务器实例
 * 
 * 功能：
 * - 管理多个 MCP 服务器实例
 * - 提供服务器注册和发现
 * - 负载均衡和故障转移
 * - 统一的服务管理接口
 */
public class McpManager {

    private static final Logger logger = LoggerFactory.getLogger(McpManager.class);

    /**
     * 服务器实例映射
     */
    private final Map<String, McpServer> servers;

    /**
     * 默认服务器名称
     */
    private String defaultServerName;

    /**
     * 轮询计数器（用于负载均衡）
     * 修复点（P1-6）：引入 AtomicInteger 轮询计数器，支持轮询负载均衡策略
     */
    private final AtomicInteger roundRobinCounter = new AtomicInteger(0);

    public McpManager() {
        this.servers = new ConcurrentHashMap<>();
    }

    /**
     * 注册 MCP 服务器
     * 
     * @param serverName 服务器名称
     * @param server 服务器实例
     * @return 注册结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.MCP_SERVER_REGISTER,
            message = "注册 MCP 服务器：#serverName",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> registerServer(String serverName, McpServer server) {
        return Mono.fromCallable(() -> {
            servers.put(serverName, server);
            logger.info("注册 MCP 服务器: {}", serverName);
            
            // 如果是第一个服务器，设置为默认
            if (servers.size() == 1) {
                setDefaultServer(serverName);
            }
            
            return true;
        });
    }

    /**
     * 注销 MCP 服务器
     * 
     * @param serverName 服务器名称
     * @return 注销结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.MCP_SERVER_UNREGISTER,
            message = "注销 MCP 服务器：#serverName",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> unregisterServer(String serverName) {
        return Mono.fromCallable(() -> {
            McpServer removed = servers.remove(serverName);
            if (removed != null) {
                logger.info("注销 MCP 服务器: {}", serverName);
                
                // 如果注销的是默认服务器，重新设置默认
                if (serverName.equals(defaultServerName) && !servers.isEmpty()) {
                    setDefaultServer(servers.keySet().iterator().next());
                }
                
                // 停止服务器
                removed.stop().block();
                return true;
            }
            return false;
        });
    }

    /**
     * 获取 MCP 服务器
     * 
     * @param serverName 服务器名称
     * @return 服务器实例
     */
    public Mono<McpServer> getServer(String serverName) {
        return Mono.justOrEmpty(servers.get(serverName));
    }

    /**
     * 获取默认 MCP 服务器
     * 
     * @return 默认服务器实例
     */
    public Mono<McpServer> getDefaultServer() {
        return Mono.justOrEmpty(servers.get(defaultServerName));
    }

    /**
     * 获取所有 MCP 服务器
     * 
     * @return 服务器映射
     */
    public Mono<Map<String, McpServer>> getAllServers() {
        return Mono.just(servers);
    }

    /**
     * 设置默认服务器
     * 
     * @param serverName 服务器名称
     */
    public void setDefaultServer(String serverName) {
        if (servers.containsKey(serverName)) {
            defaultServerName = serverName;
            logger.info("设置默认 MCP 服务器: {}", serverName);
        }
    }

    /**
     * 启动所有服务器
     * 
     * @return 启动结果
     */
    public Mono<Boolean> startAllServers() {
        return Mono.fromCallable(() -> {
            boolean allStarted = true;
            for (Map.Entry<String, McpServer> entry : servers.entrySet()) {
                try {
                    boolean started = entry.getValue().start().block();
                    if (!started) {
                        allStarted = false;
                        logger.warn("启动服务器失败: {}", entry.getKey());
                    }
                } catch (Exception e) {
                    allStarted = false;
                    logger.error("启动服务器异常: {}", entry.getKey(), e);
                }
            }
            return allStarted;
        });
    }

    /**
     * 停止所有服务器
     * 
     * @return 停止结果
     */
    public Mono<Boolean> stopAllServers() {
        return Mono.fromCallable(() -> {
            boolean allStopped = true;
            for (Map.Entry<String, McpServer> entry : servers.entrySet()) {
                try {
                    boolean stopped = entry.getValue().stop().block();
                    if (!stopped) {
                        allStopped = false;
                        logger.warn("停止服务器失败: {}", entry.getKey());
                    }
                } catch (Exception e) {
                    allStopped = false;
                    logger.error("停止服务器异常: {}", entry.getKey(), e);
                }
            }
            return allStopped;
        });
    }

    /**
     * 获取服务器状态
     * 
     * @param serverName 服务器名称
     * @return 服务器状态
     */
    public Mono<McpServer.ServerState> getServerState(String serverName) {
        return getServer(serverName)
                .map(McpServer::getState);
    }

    /**
     * 获取所有服务器状态
     * 
     * @return 服务器状态映射
     */
    public Mono<Map<String, McpServer.ServerState>> getAllServerStates() {
        return Mono.fromCallable(() -> {
            Map<String, McpServer.ServerState> states = new ConcurrentHashMap<>();
            for (Map.Entry<String, McpServer> entry : servers.entrySet()) {
                states.put(entry.getKey(), entry.getValue().getState());
            }
            return states;
        });
    }

    /**
     * 执行负载均衡的工具调用
     * 修复点（P1-6）：使用 AtomicInteger 轮询计数器实现真正的轮询负载均衡
     * 
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @return 工具执行结果
     */
    public Mono<McpResponse> loadBalancedToolCall(String toolName, Map<String, Object> arguments) {
        return Mono.fromCallable(() -> {
            if (servers.isEmpty()) {
                return McpResponse.error("load-balanced", 
                        McpResponse.McpError.INTERNAL_ERROR, "没有可用的 MCP 服务器");
            }

            // 获取所有运行中的服务器
            List<McpServer> runningServers = new ArrayList<>();
            for (McpServer server : servers.values()) {
                if (server.getState() == McpServer.ServerState.RUNNING) {
                    runningServers.add(server);
                }
            }

            if (runningServers.isEmpty()) {
                return McpResponse.error("load-balanced", 
                        McpResponse.McpError.INTERNAL_ERROR, "没有运行中的 MCP 服务器");
            }

            // 使用轮询计数器选择服务器
            int index = Math.abs(roundRobinCounter.getAndIncrement() % runningServers.size());
            McpServer selectedServer = runningServers.get(index);
            
            logger.debug("负载均衡选择服务器: index={}, total={}, server={}", 
                    index, runningServers.size(), selectedServer);

            // 构建工具调用请求
            McpRequest request = McpRequest.builder()
                    .method("tools/call")
                    .param("name", toolName)
                    .param("arguments", arguments)
                    .build();

            return selectedServer.handleRequest(request).block();
        });
    }
}
