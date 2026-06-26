package com.weiransoft.woagent.business.mcp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * MCP SSE 传输层控制器
 * 实现 MCP 协议的 SSE/HTTP 传输层，使外部 MCP Client 可以连接到 WoAgent MCP Server
 *
 * 根据 MCP 2024-11-05 协议规范：
 * - GET /mcp/sse: SSE 端点，客户端通过此端点接收服务端通知
 * - POST /mcp/message: 消息端点，客户端通过此端点发送 JSON-RPC 请求
 *
 * 工作流程：
 * 1. 客户端建立 SSE 连接（GET /mcp/sse）
 * 2. 客户端发送 JSON-RPC 请求（POST /mcp/message）
 * 3. 服务端通过 SSE 推送通知（如 tools/list_changed）
 *
 * 线程安全：
 * - 使用 UUID 标识每个客户端会话
 * - 使用 CopyOnWriteArrayList 管理客户端会话列表
 */
@RestController
@RequestMapping("/mcp")
public class McpSseController {

    private static final Logger logger = LoggerFactory.getLogger(McpSseController.class);

    /**
     * MCP 服务端实例
     */
    private final McpServer mcpServer;

    /**
     * 构造方法
     *
     * @param mcpServer MCP 服务端 Bean
     */
    public McpSseController(McpServer mcpServer) {
        this.mcpServer = mcpServer;
    }

    /**
     * SSE 端点：客户端通过此端点接收服务端通知
     * 返回 text/event-stream 类型的 Flux，持续推送事件给客户端
     *
     * @param clientId 客户端 ID（可选，不传则自动生成）
     * @return SSE 事件流
     */
    @GetMapping(value = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> sseEndpoint(@RequestParam(value = "clientId", required = false) String clientId) {
        // 如果没有提供 clientId，则自动生成
        if (clientId == null || clientId.isEmpty()) {
            clientId = UUID.randomUUID().toString();
        }

        final String finalClientId = clientId;

        // 创建客户端会话
        McpServer.ClientSession session = new McpServer.ClientSession(finalClientId, java.util.Map.of(
                "name", "MCP SSE Client",
                "version", "1.0.0"
        ));
        mcpServer.addClientSession(session);

        logger.info("SSE 客户端已连接: {}", finalClientId);

        // 返回通知流，序列化为 SSE 格式
        return mcpServer.getNotificationFlux()
                .map(notification -> {
                    // 将通知序列化为 JSON-RPC 格式
                    String jsonRpcNotification = mcpServer.serializeNotification(notification);
                    // 包装为 SSE 格式（data: ...）
                    return "data: " + jsonRpcNotification + "\n\n";
                })
                .doFinally(signalType -> {
                    // 客户端断开连接时移除会话
                    mcpServer.removeClientSession(finalClientId);
                    logger.info("SSE 客户端已断开: {}, signal: {}", finalClientId, signalType);
                });
    }

    /**
     * 消息端点：客户端通过此端点发送 JSON-RPC 请求
     * 接收 JSON-RPC 请求，返回 JSON-RPC 响应
     *
     * @param requestBody JSON 请求体字符串
     * @return JSON 响应字符串
     */
    @PostMapping(value = "/message", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<String> messageEndpoint(@RequestBody String requestBody) {
        logger.debug("收到 MCP 消息: {}", requestBody);
        return mcpServer.handleSseMessage(requestBody);
    }

    /**
     * 健康检查端点
     * 返回服务端状态信息
     *
     * @return 服务端状态
     */
    @GetMapping("/health")
    public Mono<java.util.Map<String, Object>> health() {
        return Mono.just(java.util.Map.of(
                "status", mcpServer.getState().getDisplayName(),
                "clientCount", mcpServer.getClientCount(),
                "capabilities", mcpServer.getCapabilities(),
                "serverInfo", mcpServer.getServerInfo()
        ));
    }
}
