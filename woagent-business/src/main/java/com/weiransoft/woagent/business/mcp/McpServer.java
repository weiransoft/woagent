package com.weiransoft.woagent.business.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * MCP 服务端
 * 处理客户端请求，提供工具和资源
 *
 * 根据 MCP 模块 PRD，McpServer 负责：
 * - 处理客户端连接（通过 SSE/HTTP 传输层）
 * - 响应工具调用请求
 * - 提供资源访问
 * - 发送通知（tools/list_changed, resources/list_changed, prompts/list_changed）
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证客户端和资源映射的线程安全
 * - 使用 CopyOnWriteArrayList 管理客户端会话列表
 * - 所有操作都是响应式的，支持异步处理
 *
 * 设计说明：
 * - 不使用 @Component 注解，通过 McpConfiguration 定义 Bean
 * - 通过构造方法注入 Spring 管理的 ToolRegistry Bean，确保与业务侧工具系统互通
 * - 实现 SSE 传输层，外部 MCP Client 可通过 HTTP/SSE 连接
 * - 工具注册/注销时通过 Sinks.Many 发送 list_changed 通知
 */
public class McpServer {

    private static final Logger logger = LoggerFactory.getLogger(McpServer.class);

    /**
     * MCP 协议版本（2024-11-05 规范）
     */
    private static final String PROTOCOL_VERSION = "2024-11-05";

    /**
     * JSON 序列化工具（线程安全）
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 服务端信息
     */
    private final Map<String, Object> serverInfo;

    /**
     * 服务端能力声明
     */
    private final Map<String, Object> capabilities;

    /**
     * 工具注册表（Spring 管理的 Bean，与业务侧共享）
     */
    private final ToolRegistry toolRegistry;

    /**
     * 已连接的客户端会话列表（线程安全）
     */
    private final List<ClientSession> clientSessions;

    /**
     * 资源存储
     */
    private final Map<String, McpResource> resources;

    /**
     * 提示词存储
     */
    private final Map<String, McpPrompt> prompts;

    /**
     * 通知事件 Sink，用于向 SSE 客户端推送通知
     * 当工具/资源/提示词发生变更时，通过此 Sink 发送 notifications/tools/list_changed 等通知
     */
    private final Sinks.Many<McpNotification> notificationSink;

    /**
     * 服务端状态
     */
    public enum ServerState {
        STOPPED("已停止", "服务端未启动"),
        STARTING("启动中", "服务端正在启动"),
        RUNNING("运行中", "服务端正在运行"),
        STOPPING("停止中", "服务端正在停止");

        private final String displayName;
        private final String description;

        ServerState(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 当前状态
     */
    private volatile ServerState state;

    /**
     * 构造方法（通过 Spring 注入 ToolRegistry）
     *
     * @param toolRegistry Spring 管理的工具注册表 Bean，确保与业务侧工具系统互通
     */
    public McpServer(ToolRegistry toolRegistry) {
        this.toolRegistry = toolRegistry;
        this.clientSessions = new CopyOnWriteArrayList<>();
        this.resources = new ConcurrentHashMap<>();
        this.prompts = new ConcurrentHashMap<>();
        this.state = ServerState.STOPPED;
        // 创建多播 Sink，支持多个 SSE 客户端订阅通知
        this.notificationSink = Sinks.many().multicast().onBackpressureBuffer();

        // 初始化服务端信息
        this.serverInfo = new LinkedHashMap<>();
        serverInfo.put("name", "WoAgent MCP Server");
        serverInfo.put("version", "1.0.0");

        // 初始化能力声明（listChanged=true 表示支持变更通知）
        this.capabilities = new LinkedHashMap<>();
        capabilities.put("tools", Map.of("listChanged", true));
        capabilities.put("resources", Map.of("subscribe", true, "listChanged", true));
        capabilities.put("prompts", Map.of("listChanged", true));
    }

    /**
     * 启动服务端
     *
     * @return 启动结果 Mono
     */
    public Mono<Boolean> start() {
        return Mono.fromCallable(() -> {
            if (state == ServerState.RUNNING) {
                logger.warn("服务端已在运行");
                return true;
            }

            state = ServerState.STARTING;
            logger.info("正在启动 MCP 服务端...");

            // 初始化默认资源
            initializeDefaultResources();

            state = ServerState.RUNNING;
            logger.info("MCP 服务端已启动");

            return true;
        });
    }

    /**
     * 停止服务端
     *
     * @return 停止结果 Mono
     */
    public Mono<Boolean> stop() {
        return Mono.fromCallable(() -> {
            if (state == ServerState.STOPPED) {
                return true;
            }

            state = ServerState.STOPPING;
            logger.info("正在停止 MCP 服务端...");

            // 断开所有客户端会话
            clientSessions.clear();
            // 发送完成信号给通知 Sink
            notificationSink.tryEmitComplete();

            state = ServerState.STOPPED;
            logger.info("MCP 服务端已停止");

            return true;
        });
    }

    // ==================== 请求处理 ====================

    /**
     * 处理客户端请求
     *
     * @param request 请求
     * @return 响应 Mono
     */
    public Mono<McpResponse> handleRequest(McpRequest request) {
        if (state != ServerState.RUNNING) {
            return Mono.just(McpResponse.error(request.getMessageId(),
                    McpResponse.McpError.INTERNAL_ERROR, "服务端未运行"));
        }

        McpRequest.Method method = request.getMethodEnum();
        if (method == null) {
            return Mono.just(McpResponse.error(request.getMessageId(),
                    McpResponse.McpError.METHOD_NOT_FOUND, "未知方法: " + request.getMethod()));
        }

        logger.debug("处理请求: {} ({})", method.getName(), request.getMessageId());

        switch (method) {
            case INITIALIZE:
                return handleInitialize(request);
            case LIST_TOOLS:
                return handleListTools(request);
            case CALL_TOOL:
                return handleCallTool(request);
            case LIST_RESOURCES:
                return handleListResources(request);
            case READ_RESOURCE:
                return handleReadResource(request);
            case LIST_PROMPTS:
                return handleListPrompts(request);
            case GET_PROMPT:
                return handleGetPrompt(request);
            default:
                return Mono.just(McpResponse.error(request.getMessageId(),
                        McpResponse.McpError.METHOD_NOT_FOUND, "未实现的方法: " + method.getName()));
        }
    }

    /**
     * 处理初始化请求
     * 返回协议版本、服务端能力和服务端信息
     */
    private Mono<McpResponse> handleInitialize(McpRequest request) {
        return Mono.fromCallable(() -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("protocolVersion", PROTOCOL_VERSION);
            result.put("capabilities", capabilities);
            result.put("serverInfo", serverInfo);

            return McpResponse.success(request.getMessageId(), result);
        });
    }

    /**
     * 处理列出工具请求
     * 从 Spring 管理的 ToolRegistry 获取所有工具信息
     */
    private Mono<McpResponse> handleListTools(McpRequest request) {
        return toolRegistry.getAllToolInfos()
                .collectList()
                .map(tools -> {
                    List<Map<String, Object>> toolList = new ArrayList<>();
                    for (ToolRegistry.ToolInfo info : tools) {
                        Map<String, Object> tool = new LinkedHashMap<>();
                        tool.put("name", info.getName());
                        tool.put("description", info.getDescription());
                        tool.put("inputSchema", buildInputSchema(info));
                        toolList.add(tool);
                    }
                    return McpResponse.success(request.getMessageId(), Map.of("tools", toolList));
                });
    }

    /**
     * 构建工具输入 Schema（JSON Schema 格式）
     */
    private Map<String, Object> buildInputSchema(ToolRegistry.ToolInfo info) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");

        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();

        if (info.getParameters() != null) {
            for (ToolParameter param : info.getParameters()) {
                Map<String, Object> paramSchema = new LinkedHashMap<>();
                paramSchema.put("type", param.getType());
                paramSchema.put("description", param.getDescription());

                if (param.getAllowedValues() != null) {
                    paramSchema.put("enum", param.getAllowedValues());
                }

                properties.put(param.getName(), paramSchema);

                if (param.isRequired()) {
                    required.add(param.getName());
                }
            }
        }

        schema.put("properties", properties);
        if (!required.isEmpty()) {
            schema.put("required", required);
        }

        return schema;
    }

    /**
     * 处理工具调用请求
     */
    private Mono<McpResponse> handleCallTool(McpRequest request) {
        String toolName = request.getStringParam("name");
        @SuppressWarnings("unchecked")
        Map<String, Object> arguments = (Map<String, Object>) request.getParam("arguments");

        if (toolName == null) {
            return Mono.just(McpResponse.error(request.getMessageId(),
                    McpResponse.McpError.INVALID_PARAMS, "缺少工具名称"));
        }

        return toolRegistry.getTool(toolName)
                .flatMap(tool -> {
                    // 验证参数
                    String validationError = tool.validateParameters(arguments);
                    if (validationError != null) {
                        return Mono.just(McpResponse.error(request.getMessageId(),
                                McpResponse.McpError.INVALID_PARAMS, validationError));
                    }

                    // 创建执行上下文
                    ToolExecutionContext context = ToolExecutionContext.builder()
                            .parameters(arguments)
                            .build();

                    // 执行工具
                    return tool.execute(context)
                            .map(result -> {
                                List<Map<String, Object>> content = new ArrayList<>();
                                if (result.isSuccess()) {
                                    content.add(Map.of(
                                            "type", "text",
                                            "text", String.valueOf(result.getOutput())
                                    ));
                                } else {
                                    content.add(Map.of(
                                            "type", "text",
                                            "text", "错误: " + result.getError()
                                    ));
                                }
                                return McpResponse.toolResult(request.getMessageId(), content, !result.isSuccess());
                            });
                })
                .switchIfEmpty(Mono.just(McpResponse.error(request.getMessageId(),
                        McpResponse.McpError.METHOD_NOT_FOUND, "工具不存在: " + toolName)));
    }

    /**
     * 处理列出资源请求
     */
    private Mono<McpResponse> handleListResources(McpRequest request) {
        return Mono.fromCallable(() -> {
            List<Map<String, Object>> resourceList = new ArrayList<>();
            for (McpResource resource : resources.values()) {
                Map<String, Object> res = new LinkedHashMap<>();
                res.put("uri", resource.getUri());
                res.put("name", resource.getName());
                res.put("description", resource.getDescription());
                res.put("mimeType", resource.getMimeType());
                resourceList.add(res);
            }
            return McpResponse.success(request.getMessageId(), Map.of("resources", resourceList));
        });
    }

    /**
     * 处理读取资源请求
     */
    private Mono<McpResponse> handleReadResource(McpRequest request) {
        String uri = request.getStringParam("uri");
        if (uri == null) {
            return Mono.just(McpResponse.error(request.getMessageId(),
                    McpResponse.McpError.INVALID_PARAMS, "缺少资源 URI"));
        }

        return Mono.fromCallable(() -> {
            McpResource resource = resources.get(uri);
            if (resource == null) {
                return McpResponse.error(request.getMessageId(),
                        McpResponse.McpError.METHOD_NOT_FOUND, "资源不存在: " + uri);
            }

            List<Map<String, Object>> contents = new ArrayList<>();
            contents.add(Map.of(
                    "uri", uri,
                    "mimeType", resource.getMimeType(),
                    "text", resource.getContent()
            ));

            return McpResponse.success(request.getMessageId(), Map.of("contents", contents));
        });
    }

    /**
     * 处理列出提示词请求
     */
    private Mono<McpResponse> handleListPrompts(McpRequest request) {
        return Mono.fromCallable(() -> {
            List<Map<String, Object>> promptList = new ArrayList<>();
            for (McpPrompt prompt : prompts.values()) {
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("name", prompt.getName());
                p.put("description", prompt.getDescription());
                promptList.add(p);
            }
            return McpResponse.success(request.getMessageId(), Map.of("prompts", promptList));
        });
    }

    /**
     * 处理获取提示词请求
     */
    private Mono<McpResponse> handleGetPrompt(McpRequest request) {
        String name = request.getStringParam("name");
        if (name == null) {
            return Mono.just(McpResponse.error(request.getMessageId(),
                    McpResponse.McpError.INVALID_PARAMS, "缺少提示词名称"));
        }

        return Mono.fromCallable(() -> {
            McpPrompt prompt = prompts.get(name);
            if (prompt == null) {
                return McpResponse.error(request.getMessageId(),
                        McpResponse.McpError.METHOD_NOT_FOUND, "提示词不存在: " + name);
            }

            return McpResponse.success(request.getMessageId(), Map.of(
                    "description", prompt.getDescription(),
                    "messages", prompt.getMessages()
            ));
        });
    }

    // ==================== 工具/资源/提示词注册（带通知） ====================

    /**
     * 注册工具并发送 tools/list_changed 通知
     *
     * @param tool 工具实例
     * @return 注册结果 Mono
     */
    public Mono<Boolean> registerTool(Tool tool) {
        return toolRegistry.register(tool)
                .flatMap(success -> {
                    if (success) {
                        // 工具注册成功，发送 list_changed 通知给所有已连接的客户端
                        return sendToolListChangedNotification()
                                .thenReturn(true);
                    }
                    return Mono.just(false);
                });
    }

    /**
     * 注销工具并发送 tools/list_changed 通知
     *
     * @param toolName 工具名称
     * @return 注销结果 Mono
     */
    public Mono<Boolean> unregisterTool(String toolName) {
        return toolRegistry.unregister(toolName)
                .flatMap(success -> {
                    if (success) {
                        // 工具注销成功，发送 list_changed 通知给所有已连接的客户端
                        return sendToolListChangedNotification()
                                .thenReturn(true);
                    }
                    return Mono.just(false);
                });
    }

    /**
     * 注册资源并发送 resources/list_changed 通知
     *
     * @param resource 资源实例
     */
    public void registerResource(McpResource resource) {
        resources.put(resource.getUri(), resource);
        logger.debug("注册资源: {}", resource.getUri());
        // 发送资源列表变更通知
        sendResourceListChangedNotification().subscribe();
    }

    /**
     * 注册提示词并发送 prompts/list_changed 通知
     *
     * @param prompt 提示词实例
     */
    public void registerPrompt(McpPrompt prompt) {
        prompts.put(prompt.getName(), prompt);
        logger.debug("注册提示词: {}", prompt.getName());
        // 发送提示词列表变更通知
        sendPromptListChangedNotification().subscribe();
    }

    // ==================== 通知机制（MCP 2024-11-05 协议规范） ====================

    /**
     * 发送 tools/list_changed 通知
     * 当工具注册/注销时调用，通知所有已连接的客户端刷新本地工具缓存
     *
     * @return 发送结果 Mono
     */
    public Mono<Void> sendToolListChangedNotification() {
        return Mono.fromRunnable(() -> {
            McpNotification notification = new McpNotification(
                    "notifications/tools/list_changed",
                    Map.of()
            );
            Sinks.EmitResult result = notificationSink.tryEmitNext(notification);
            if (result.isFailure()) {
                logger.warn("发送 tools/list_changed 通知失败: {}", result);
            } else {
                logger.debug("已发送 tools/list_changed 通知，当前客户端数: {}", clientSessions.size());
            }
        });
    }

    /**
     * 发送 resources/list_changed 通知
     *
     * @return 发送结果 Mono
     */
    public Mono<Void> sendResourceListChangedNotification() {
        return Mono.fromRunnable(() -> {
            McpNotification notification = new McpNotification(
                    "notifications/resources/list_changed",
                    Map.of()
            );
            notificationSink.tryEmitNext(notification);
            logger.debug("已发送 resources/list_changed 通知");
        });
    }

    /**
     * 发送 prompts/list_changed 通知
     *
     * @return 发送结果 Mono
     */
    public Mono<Void> sendPromptListChangedNotification() {
        return Mono.fromRunnable(() -> {
            McpNotification notification = new McpNotification(
                    "notifications/prompts/list_changed",
                    Map.of()
            );
            notificationSink.tryEmitNext(notification);
            logger.debug("已发送 prompts/list_changed 通知");
        });
    }

    /**
     * 获取通知流（供 SSE 传输层订阅）
     * 外部 MCP Client 通过 SSE 连接后，订阅此 Flux 接收通知
     *
     * @return 通知事件流
     */
    public Flux<McpNotification> getNotificationFlux() {
        return notificationSink.asFlux();
    }

    /**
     * 将通知序列化为 JSON-RPC 格式字符串
     *
     * @param notification 通知对象
     * @return JSON 字符串
     */
    public String serializeNotification(McpNotification notification) {
        try {
            Map<String, Object> jsonRpcNotification = new LinkedHashMap<>();
            jsonRpcNotification.put("jsonrpc", "2.0");
            jsonRpcNotification.put("method", notification.getMethod());
            jsonRpcNotification.put("params", notification.getParams());
            return objectMapper.writeValueAsString(jsonRpcNotification);
        } catch (Exception e) {
            logger.error("序列化通知失败: {}", e.getMessage());
            return "{}";
        }
    }

    // ==================== SSE 传输层（供外部 MCP Client 连接） ====================

    /**
     * 添加客户端会话
     *
     * @param session 客户端会话
     */
    public void addClientSession(ClientSession session) {
        clientSessions.add(session);
        logger.info("客户端已连接: {}, 当前客户端数: {}", session.getClientId(), clientSessions.size());
    }

    /**
     * 移除客户端会话
     *
     * @param clientId 客户端 ID
     */
    public void removeClientSession(String clientId) {
        clientSessions.removeIf(session -> session.getClientId().equals(clientId));
        logger.info("客户端已断开: {}, 当前客户端数: {}", clientId, clientSessions.size());
    }

    /**
     * 处理 SSE 消息请求（POST /mcp/message）
     * 接收 JSON-RPC 请求，返回 JSON-RPC 响应
     *
     * @param requestBody JSON 请求体字符串
     * @return JSON 响应字符串
     */
    public Mono<String> handleSseMessage(String requestBody) {
        return Mono.fromCallable(() -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> jsonMessage = objectMapper.readValue(requestBody, Map.class);

            String id = jsonMessage.get("id") != null ? jsonMessage.get("id").toString() : null;
            String method = (String) jsonMessage.get("method");

            @SuppressWarnings("unchecked")
            Map<String, Object> params = jsonMessage.get("params") instanceof Map
                    ? (Map<String, Object>) jsonMessage.get("params")
                    : Map.of();

            // 构建 McpRequest
            McpRequest request = new McpRequest(method, params) {
                @Override
                public String getMessageId() {
                    return id != null ? id : super.getMessageId();
                }
            };

            // 处理请求
            McpResponse response = handleRequest(request).block();
            if (response == null) {
                response = McpResponse.error(id, McpResponse.McpError.INTERNAL_ERROR, "内部错误");
            }

            // 序列化为 JSON-RPC 响应格式
            return serializeResponse(response);
        });
    }

    /**
     * 将响应序列化为 JSON-RPC 格式字符串
     *
     * @param response 响应对象
     * @return JSON 字符串
     */
    private String serializeResponse(McpResponse response) {
        try {
            Map<String, Object> jsonRpcResponse = new LinkedHashMap<>();
            jsonRpcResponse.put("jsonrpc", "2.0");
            jsonRpcResponse.put("id", response.getRequestId());

            if (response.getError() != null) {
                Map<String, Object> error = new LinkedHashMap<>();
                error.put("code", response.getError().getCode());
                error.put("message", response.getError().getMessage());
                jsonRpcResponse.put("error", error);
            } else {
                jsonRpcResponse.put("result", response.getResult());
            }

            return objectMapper.writeValueAsString(jsonRpcResponse);
        } catch (Exception e) {
            logger.error("序列化响应失败: {}", e.getMessage());
            return "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32603,\"message\":\"序列化失败\"}}";
        }
    }

    // ==================== 初始化与状态管理 ====================

    /**
     * 初始化默认资源
     */
    private void initializeDefaultResources() {
        // 注册默认提示词
        registerPrompt(new McpPrompt(
                "system_prompt",
                "系统提示词",
                List.of(Map.of(
                        "role", "system",
                        "content", "你是一个智能助手，请帮助用户解决问题。"
                ))
        ));
    }

    /**
     * 获取服务端状态
     *
     * @return 服务端状态
     */
    public ServerState getState() {
        return state;
    }

    /**
     * 获取工具注册表（Spring 管理的 Bean）
     *
     * @return 工具注册表
     */
    public ToolRegistry getToolRegistry() {
        return toolRegistry;
    }

    /**
     * 获取客户端数量
     *
     * @return 客户端数量
     */
    public int getClientCount() {
        return clientSessions.size();
    }

    /**
     * 获取服务端能力声明
     *
     * @return 能力映射
     */
    public Map<String, Object> getCapabilities() {
        return Collections.unmodifiableMap(capabilities);
    }

    /**
     * 获取服务端信息
     *
     * @return 服务端信息映射
     */
    public Map<String, Object> getServerInfo() {
        return Collections.unmodifiableMap(serverInfo);
    }

    // ==================== 内部类定义 ====================

    /**
     * 客户端会话类
     * 记录每个 SSE 连接的客户端信息
     */
    public static class ClientSession {
        /** 客户端唯一标识 */
        private final String clientId;
        /** 客户端信息（name, version 等） */
        private final Map<String, Object> clientInfo;
        /** 连接时间 */
        private final Date connectedAt;

        public ClientSession(String clientId, Map<String, Object> clientInfo) {
            this.clientId = clientId;
            this.clientInfo = clientInfo;
            this.connectedAt = new Date();
        }

        public String getClientId() { return clientId; }
        public Map<String, Object> getClientInfo() { return clientInfo; }
        public Date getConnectedAt() { return connectedAt; }
    }

    /**
     * MCP 通知类
     * 表示一个 JSON-RPC 通知（无 id，单向推送）
     */
    public static class McpNotification {
        /** 通知方法名（如 notifications/tools/list_changed） */
        private final String method;
        /** 通知参数 */
        private final Map<String, Object> params;

        public McpNotification(String method, Map<String, Object> params) {
            this.method = method;
            this.params = params;
        }

        public String getMethod() { return method; }
        public Map<String, Object> getParams() { return params; }
    }

    /**
     * MCP 资源类
     */
    public static class McpResource {
        private final String uri;
        private final String name;
        private final String description;
        private final String mimeType;
        private final String content;

        public McpResource(String uri, String name, String description, String mimeType, String content) {
            this.uri = uri;
            this.name = name;
            this.description = description;
            this.mimeType = mimeType;
            this.content = content;
        }

        public String getUri() { return uri; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public String getMimeType() { return mimeType; }
        public String getContent() { return content; }
    }

    /**
     * MCP 提示词类
     */
    public static class McpPrompt {
        private final String name;
        private final String description;
        private final List<Map<String, Object>> messages;

        public McpPrompt(String name, String description, List<Map<String, Object>> messages) {
            this.name = name;
            this.description = description;
            this.messages = messages;
        }

        public String getName() { return name; }
        public String getDescription() { return description; }
        public List<Map<String, Object>> getMessages() { return messages; }
    }
}
