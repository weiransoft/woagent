package com.weiransoft.woagent.business.mcp;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MCP 工具适配器
 * 将 MCP 工具适配到 WoAgent 工具系统
 *
 * 功能：
 * - 适配 MCP 工具到 WoAgent 工具接口（双向适配）
 * - WoAgent → MCP：将 WoAgent 工具注册为 MCP 工具
 * - MCP → WoAgent：将 MCP 服务器提供的工具注册到 WoAgent ToolRegistry
 * - 处理工具调用的参数转换
 * - 处理工具执行结果的转换
 */
public class McpToolAdapter {

    private static final Logger logger = LoggerFactory.getLogger(McpToolAdapter.class);

    private final McpManager mcpManager;
    private final ToolExecutor toolExecutor;
    private final ToolRegistry toolRegistry;

    /** 已注册的 MCP 工具到客户端的映射 */
    private final Map<String, McpStdioClient> toolToClientMap = new ConcurrentHashMap<>();

    public McpToolAdapter(McpManager mcpManager, ToolExecutor toolExecutor, ToolRegistry toolRegistry) {
        this.mcpManager = mcpManager;
        this.toolExecutor = toolExecutor;
        this.toolRegistry = toolRegistry;
    }

    /**
     * MCP 工具注册信息
     */
    public static class McpToolRegistration {
        private String serverName;
        private String toolName;
        private String description;
        private Object inputSchema;

        public String getServerName() { return serverName; }
        public void setServerName(String serverName) { this.serverName = serverName; }
        public String getToolName() { return toolName; }
        public void setToolName(String toolName) { this.toolName = toolName; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public Object getInputSchema() { return inputSchema; }
        public void setInputSchema(Object inputSchema) { this.inputSchema = inputSchema; }
    }

    /**
     * 将 MCP 工具注册到 WoAgent ToolRegistry
     * 创建一个动态 Tool 代理，将调用转发到 MCP 服务器
     */
    public void registerMcpTool(McpToolRegistration registration, McpStdioClient client) {
        String toolName = registration.getToolName();

        // 创建动态 Tool 代理
        Tool mcpToolProxy = new Tool() {
            @Override
            public String getToolId() { return "mcp_" + toolName; }

            @Override
            public String getName() { return toolName; }

            @Override
            public String getDescription() {
                return registration.getDescription() != null ? registration.getDescription() : "MCP 工具: " + toolName;
            }

            @Override
            public String getVersion() { return "1.0.0"; }

            @Override
            public String getCategory() { return "mcp"; }

            @Override
            public boolean isDangerous() { return false; }

            @Override
            public long getTimeoutMs() { return 30000; }

            @Override
            public List<ToolParameter> getParameters() {
                // 从 inputSchema 解析参数
                List<ToolParameter> params = new ArrayList<>();
                if (registration.getInputSchema() instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> schema = (Map<String, Object>) registration.getInputSchema();
                    @SuppressWarnings("unchecked")
                    Map<String, Object> properties = (Map<String, Object>) schema.get("properties");
                    if (properties != null) {
                        @SuppressWarnings("unchecked")
                        List<String> required = (List<String>) schema.getOrDefault("required", Collections.emptyList());
                        for (Map.Entry<String, Object> entry : properties.entrySet()) {
                            String paramName = entry.getKey();
                            boolean isRequired = required.contains(paramName);
                            if (entry.getValue() instanceof Map) {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> paramSchema = (Map<String, Object>) entry.getValue();
                                String type = (String) paramSchema.getOrDefault("type", "string");
                                String paramDesc = (String) paramSchema.getOrDefault("description", "");
                                switch (type) {
                                    case "integer":
                                    case "number":
                                        params.add(ToolParameter.integer(paramName, paramDesc, isRequired));
                                        break;
                                    case "boolean":
                                        params.add(ToolParameter.bool(paramName, paramDesc, isRequired));
                                        break;
                                    default:
                                        params.add(ToolParameter.string(paramName, paramDesc, isRequired));
                                }
                            }
                        }
                    }
                }
                return params;
            }

            @Override
            public Mono<ToolResult> execute(ToolExecutionContext context) {
                // 收集参数
                Map<String, Object> arguments = new LinkedHashMap<>();
                for (ToolParameter param : getParameters()) {
                    Object value = context.getParameter(param.getName());
                    if (value != null) {
                        arguments.put(param.getName(), value);
                    }
                }

                // 通过 MCP stdio 客户端调用工具
                return client.callTool(toolName, arguments)
                    .map(mcpResponse -> {
                        if (mcpResponse.isSuccess()) {
                            Object result = mcpResponse.getResult();
                            // MCP tools/call 返回 content 数组
                            if (result instanceof Map) {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> resultMap = (Map<String, Object>) result;
                                Object content = resultMap.get("content");
                                if (content instanceof List) {
                                    @SuppressWarnings("unchecked")
                                    List<Map<String, Object>> contentList = (List<Map<String, Object>>) content;
                                    StringBuilder sb = new StringBuilder();
                                    for (Map<String, Object> item : contentList) {
                                        if ("text".equals(item.get("type"))) {
                                            sb.append(item.get("text"));
                                        }
                                    }
                                    return ToolResult.success(getToolId(), getName(), sb.toString(), 0);
                                }
                            }
                            return ToolResult.success(getToolId(), getName(), result, 0);
                        } else {
                            String error = mcpResponse.getError() != null ? mcpResponse.getError().getMessage() : "工具执行失败";
                            return ToolResult.failure(getToolId(), getName(), error, 0);
                        }
                    })
                    .onErrorResume(e -> {
                        logger.error("MCP 工具调用失败: {} - {}", toolName, e.getMessage());
                        return Mono.just(ToolResult.failure(getToolId(), getName(), "MCP 工具调用失败: " + e.getMessage(), 0));
                    });
            }

            @Override
            public String getExample() {
                return "{\"tool\": \"" + toolName + "\", \"arguments\": {}}";
            }
        };

        // 注册到 ToolRegistry（异步注册，同步等待结果）
        toolRegistry.register(mcpToolProxy).block();
        toolToClientMap.put(toolName, client);
        logger.info("MCP 工具已注册到 ToolRegistry: {} (from {})", toolName, registration.getServerName());
    }

    /**
     * 将 WoAgent 工具注册为 MCP 工具
     * 
     * @param tool WoAgent 工具实例
     * @param serverName MCP 服务器名称
     * @return 注册结果
     */
    public Mono<Boolean> registerWoAgentToolAsMcpTool(Tool tool, String serverName) {
        return mcpManager.getServer(serverName)
                .flatMap(server -> {
                    try {
                        server.registerTool(tool);
                        logger.info("注册 WoAgent 工具为 MCP 工具: {} -> {}", tool.getName(), serverName);
                        return Mono.just(true);
                    } catch (Exception e) {
                        logger.error("注册 WoAgent 工具为 MCP 工具失败: {}", tool.getName(), e);
                        return Mono.just(false);
                    }
                })
                .defaultIfEmpty(false);
    }

    /**
     * 执行 MCP 工具调用
     * 
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @param serverName MCP 服务器名称
     * @return 工具执行结果
     */
    public Mono<ToolResult> executeMcpTool(String toolName, Map<String, Object> arguments, String serverName) {
        return mcpManager.getServer(serverName)
                .flatMap(server -> {
                    McpRequest request = McpRequest.builder()
                            .method("call_tool")
                            .param("name", toolName)
                            .param("arguments", arguments)
                            .build();

                    return server.handleRequest(request)
                            .map(response -> {
                                if (response.isSuccess()) {
                                    // 转换 MCP 响应为 WoAgent 工具结果
                                    Object result = extractResultFromMcpResponse(response);
                                    return ToolResult.success(toolName, result, 0); // 使用默认执行时间为0
                                } else {
                                    String error = response.getError() != null ? response.getError().getMessage() : "工具执行失败";
                                    return ToolResult.failure(toolName, error, 0); // 使用默认执行时间为0
                                }
                            });
                })
                .defaultIfEmpty(ToolResult.failure("mcp-tool", "MCP 服务器不存在: " + serverName, 0));
    }

    /**
     * 从 MCP 响应中提取结果
     * 
     * @param response MCP 响应
     * @return 提取的结果
     */
    private Object extractResultFromMcpResponse(McpResponse response) {
        if (response.getResult() != null) {
            // 处理普通成功响应
            return response.getResult();
        }
        return null;
    }

    /**
     * 将 MCP 工具调用转换为 WoAgent 工具调用
     * 
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @return WoAgent 工具执行结果
     */
    public Mono<ToolResult> adaptMcpToolToWoAgent(String toolName, Map<String, Object> arguments) {
        // 直接使用 WoAgent 的工具执行器
        return toolExecutor.execute(toolName, arguments);
    }

    /**
     * 批量注册 WoAgent 工具到 MCP 服务器
     * 
     * @param tools WoAgent 工具列表
     * @param serverName MCP 服务器名称
     * @return 注册结果
     */
    public Mono<Boolean> registerWoAgentToolsAsMcpTools(Iterable<Tool> tools, String serverName) {
        return Mono.fromCallable(() -> {
            boolean allRegistered = true;
            for (Tool tool : tools) {
                boolean registered = registerWoAgentToolAsMcpTool(tool, serverName).block();
                if (!registered) {
                    allRegistered = false;
                }
            }
            return allRegistered;
        });
    }
}
