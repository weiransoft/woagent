package com.weiransoft.woagent.business.mcp;

import com.weiransoft.woagent.business.tools.ToolRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MCP 协议端到端测试
 * 验证 MCP Server/Client/Manager 的完整交互流程
 * 
 * 测试覆盖：
 * - MCP Server 启动/停止
 * - MCP Server 状态管理
 * - MCP 请求/响应序列化
 * - MCP Manager 服务器注册/注销
 * - MCP 消息构造
 * - MCP 错误处理
 * 
 * @author woagent
 */
@DisplayName("MCP 协议端到端测试")
class McpProtocolE2ETest {

    private McpManager mcpManager;
    private ToolRegistry toolRegistry;

    @BeforeEach
    void setUp() {
        mcpManager = new McpManager();
        toolRegistry = new ToolRegistry();
    }

    /**
     * 测试 MCP Server 创建和启动
     * 验证 McpServer 通过 ToolRegistry 构造，start/stop 方法正确
     */
    @Test
    @DisplayName("MCP Server - 创建和启动")
    void mcpServer_createAndStart_shouldSucceed() {
        // 创建 MCP Server（通过 ToolRegistry 构造）
        McpServer server = new McpServer(toolRegistry);

        assertNotNull(server, "MCP Server 不应为空");
        assertEquals(McpServer.ServerState.STOPPED, server.getState(), "初始状态应为 STOPPED");

        // 启动服务器
        Boolean started = server.start().block();
        assertTrue(started, "启动应成功");
        assertEquals(McpServer.ServerState.RUNNING, server.getState(), "启动后状态应为 RUNNING");

        // 停止服务器
        Boolean stopped = server.stop().block();
        assertTrue(stopped, "停止应成功");
        assertEquals(McpServer.ServerState.STOPPED, server.getState(), "停止后状态应为 STOPPED");
    }

    /**
     * 测试 MCP Server 重复启动
     * 验证重复启动是安全的
     */
    @Test
    @DisplayName("MCP Server - 重复启动是安全的")
    void mcpServer_doubleStart_shouldBeSafe() {
        McpServer server = new McpServer(toolRegistry);

        // 第一次启动
        assertTrue(server.start().block(), "第一次启动应成功");
        assertEquals(McpServer.ServerState.RUNNING, server.getState());

        // 第二次启动（已在运行中）
        assertTrue(server.start().block(), "重复启动应安全返回 true");

        // 停止
        server.stop().block();
    }

    /**
     * 测试 MCP Server 获取能力声明
     */
    @Test
    @DisplayName("MCP Server - 能力声明")
    void mcpServer_capabilities_shouldBeAvailable() {
        McpServer server = new McpServer(toolRegistry);

        Map<String, Object> capabilities = server.getCapabilities();
        assertNotNull(capabilities, "能力声明不应为空");
        assertTrue(capabilities.containsKey("tools"), "应包含 tools 能力");
        assertTrue(capabilities.containsKey("resources"), "应包含 resources 能力");
        assertTrue(capabilities.containsKey("prompts"), "应包含 prompts 能力");
    }

    /**
     * 测试 MCP Server 获取服务端信息
     */
    @Test
    @DisplayName("MCP Server - 服务端信息")
    void mcpServer_serverInfo_shouldBeAvailable() {
        McpServer server = new McpServer(toolRegistry);

        Map<String, Object> serverInfo = server.getServerInfo();
        assertNotNull(serverInfo, "服务端信息不应为空");
        assertTrue(serverInfo.containsKey("name"), "应包含 name");
        assertTrue(serverInfo.containsKey("version"), "应包含 version");
    }

    /**
     * 测试 MCP 请求消息序列化
     * 验证 McpRequest.toJson() 和 toMap() 方法
     */
    @Test
    @DisplayName("MCP Request - 序列化")
    void mcpRequest_serialize_shouldWork() {
        // 创建请求消息
        McpRequest request = McpRequest.builder()
                .method("tools/call")
                .param("name", "test-tool")
                .param("arguments", Map.of("param1", "value1"))
                .build();

        assertNotNull(request, "请求不应为空");
        assertEquals("tools/call", request.getMethod(), "方法名应匹配");

        // 序列化为 JSON
        String json = request.toJson();
        assertNotNull(json, "序列化的 JSON 不应为空");
        assertTrue(json.contains("tools/call"), "JSON 应包含方法名");
        assertTrue(json.contains("jsonrpc"), "JSON 应包含 jsonrpc 版本");

        // 转换为 Map
        Map<String, Object> map = request.toMap();
        assertNotNull(map, "Map 不应为空");
        assertEquals("tools/call", map.get("method"), "Map 中的方法名应匹配");
    }

    /**
     * 测试 MCP 请求工厂方法
     * 验证 McpRequest.create() 静态工厂方法
     */
    @Test
    @DisplayName("MCP Request - 工厂方法")
    void mcpRequest_factoryMethods_shouldWork() {
        // createToolCall
        McpRequest toolCall = McpRequest.createToolCall("test-tool",
                Map.of("param1", "value1"));
        assertEquals("tools/call", toolCall.getMethod());
        assertEquals("test-tool", toolCall.getStringParam("name"));

        // createResourceRead
        McpRequest resourceRead = McpRequest.createResourceRead("file:///test.txt");
        assertEquals("resources/read", resourceRead.getMethod());
        assertEquals("file:///test.txt", resourceRead.getStringParam("uri"));

        // createInitialize
        McpRequest init = McpRequest.createInitialize(
                Map.of("name", "test-client"), "2024-11-05");
        assertEquals("initialize", init.getMethod());
    }

    /**
     * 测试 MCP 响应成功消息
     * 验证 McpResponse.success() 工厂方法
     */
    @Test
    @DisplayName("MCP Response - 成功响应")
    void mcpResponse_success_shouldWork() {
        McpResponse response = McpResponse.success("resp-001", Map.of("result", "success"));

        assertNotNull(response, "响应不应为空");
        assertEquals("resp-001", response.getRequestId(), "响应 ID 应匹配");
        assertTrue(response.isSuccess(), "响应应为成功");
        assertNull(response.getError(), "成功响应不应有错误");
        assertNotNull(response.getResult(), "成功响应应有结果");
    }

    /**
     * 测试 MCP 响应错误消息
     * 验证 McpResponse.error() 工厂方法
     */
    @Test
    @DisplayName("MCP Response - 错误响应")
    void mcpResponse_error_shouldWork() {
        // 使用 int code 创建错误
        McpResponse response = McpResponse.error("resp-002",
                McpResponse.McpError.INVALID_REQUEST, "请求格式无效");

        assertNotNull(response, "响应不应为空");
        assertEquals("resp-002", response.getRequestId(), "响应 ID 应匹配");
        assertFalse(response.isSuccess(), "响应应为失败");
        assertNotNull(response.getError(), "错误响应应有错误信息");
        assertEquals(McpResponse.McpError.INVALID_REQUEST, response.getError().getCode(),
                "错误码应匹配");
        assertEquals("请求格式无效", response.getError().getMessage(), "错误消息应匹配");
    }

    /**
     * 测试 MCP 响应工具结果
     */
    @Test
    @DisplayName("MCP Response - 工具结果")
    void mcpResponse_toolResult_shouldWork() {
        List<Map<String, Object>> content = List.of(
                Map.of("type", "text", "text", "工具执行成功"));

        McpResponse response = McpResponse.toolResult("resp-003", content, false);

        assertTrue(response.isSuccess(), "工具结果应为成功");
        assertNotNull(response.getResult(), "应有结果内容");
    }

    /**
     * 测试 MCP Manager 服务器注册和注销
     * 验证 McpManager.registerServer() 和 unregisterServer() 方法
     */
    @Test
    @DisplayName("MCP Manager - 注册和注销服务器")
    void mcpManager_registerAndUnregister_shouldWork() {
        McpServer server1 = new McpServer(toolRegistry);
        McpServer server2 = new McpServer(toolRegistry);

        // 注册服务器
        Boolean registered1 = mcpManager.registerServer("server-1", server1).block();
        assertTrue(registered1, "注册 server-1 应成功");

        Boolean registered2 = mcpManager.registerServer("server-2", server2).block();
        assertTrue(registered2, "注册 server-2 应成功");

        // 获取所有服务器
        Map<String, McpServer> servers = mcpManager.getAllServers().block();
        assertNotNull(servers, "服务器列表不应为空");
        assertTrue(servers.size() >= 2, "应至少有 2 个服务器");

        // 验证可以按 ID 查找
        McpServer found = mcpManager.getServer("server-1").block();
        assertNotNull(found, "应能找到 server-1");

        // 注销服务器
        Boolean unregistered = mcpManager.unregisterServer("server-1").block();
        assertTrue(unregistered, "注销 server-1 应成功");

        // 验证已注销
        McpServer notFound = mcpManager.getServer("server-1").block();
        assertNull(notFound, "注销后不应找到 server-1");

        // server-2 应仍然存在
        McpServer stillExists = mcpManager.getServer("server-2").block();
        assertNotNull(stillExists, "server-2 应仍然存在");

        // 清理
        mcpManager.unregisterServer("server-2").block();
    }

    /**
     * 测试 MCP Manager 获取服务器状态
     */
    @Test
    @DisplayName("MCP Manager - 获取服务器状态")
    void mcpManager_getServerState_shouldWork() {
        McpServer server = new McpServer(toolRegistry);
        mcpManager.registerServer("state-server", server).block();

        // 获取状态
        McpServer.ServerState state = mcpManager.getServerState("state-server").block();
        assertEquals(McpServer.ServerState.STOPPED, state, "未启动状态应为 STOPPED");

        // 启动后获取状态
        server.start().block();
        state = mcpManager.getServerState("state-server").block();
        assertEquals(McpServer.ServerState.RUNNING, state, "启动后状态应为 RUNNING");

        // 清理
        server.stop().block();
        mcpManager.unregisterServer("state-server").block();
    }

    /**
     * 测试 MCP Manager 获取所有服务器状态
     */
    @Test
    @DisplayName("MCP Manager - 获取所有服务器状态")
    void mcpManager_getAllServerStates_shouldWork() {
        McpServer server = new McpServer(toolRegistry);
        mcpManager.registerServer("state-server-2", server).block();

        Map<String, McpServer.ServerState> states = mcpManager.getAllServerStates().block();
        assertNotNull(states, "状态映射不应为空");
        assertTrue(states.containsKey("state-server-2"), "应包含已注册的服务器");

        // 清理
        mcpManager.unregisterServer("state-server-2").block();
    }

    /**
     * 测试 MCP StdioClient 配置
     * 验证 McpServerConfig 配置正确
     */
    @Test
    @DisplayName("MCP StdioClient - 配置")
    void mcpStdioClient_config_shouldWork() {
        // 创建配置
        McpStdioClient.McpServerConfig config = new McpStdioClient.McpServerConfig();
        config.setName("test-server");
        config.setCommand("echo");
        config.setArgs(List.of("hello"));

        assertEquals("test-server", config.getName(), "服务器名称应匹配");
        assertEquals("echo", config.getCommand(), "命令应匹配");
        assertEquals(List.of("hello"), config.getArgs(), "参数应匹配");

        // 创建 StdioClient 不应抛出异常
        assertDoesNotThrow(() -> {
            McpStdioClient stdioClient = new McpStdioClient(config);
            assertNotNull(stdioClient, "StdioClient 不应为空");
        }, "创建 StdioClient 时不应抛出异常");
    }

    /**
     * 测试 McpError 错误码
     */
    @Test
    @DisplayName("MCP Error - 错误码")
    void mcpError_codes_shouldBeCorrect() {
        // 验证标准错误码
        assertEquals(-32700, McpResponse.McpError.PARSE_ERROR);
        assertEquals(-32600, McpResponse.McpError.INVALID_REQUEST);
        assertEquals(-32601, McpResponse.McpError.METHOD_NOT_FOUND);
        assertEquals(-32602, McpResponse.McpError.INVALID_PARAMS);
        assertEquals(-32603, McpResponse.McpError.INTERNAL_ERROR);

        // 验证自定义错误码
        assertEquals(-32001, McpResponse.McpError.TIMEOUT);
        assertEquals(-32002, McpResponse.McpError.CONNECTION_CLOSED);
        assertEquals(-32000, McpResponse.McpError.SERVER_ERROR);

        // 验证 fromCode 工厂方法
        McpResponse.McpError error = McpResponse.McpError.fromCode(-32600);
        assertEquals(-32600, error.getCode());
        assertEquals("Invalid request", error.getMessage());
    }

    /**
     * 测试 MCP 请求方法枚举
     */
    @Test
    @DisplayName("MCP Request Method - 枚举")
    void mcpRequest_methodEnum_shouldWork() {
        // 验证所有方法枚举
        assertEquals("initialize", McpRequest.Method.INITIALIZE.getName());
        assertEquals("tools/list", McpRequest.Method.LIST_TOOLS.getName());
        assertEquals("tools/call", McpRequest.Method.CALL_TOOL.getName());
        assertEquals("resources/list", McpRequest.Method.LIST_RESOURCES.getName());
        assertEquals("resources/read", McpRequest.Method.READ_RESOURCE.getName());
        assertEquals("prompts/list", McpRequest.Method.LIST_PROMPTS.getName());
        assertEquals("prompts/get", McpRequest.Method.GET_PROMPT.getName());

        // 验证 fromName 方法
        assertEquals(McpRequest.Method.CALL_TOOL,
                McpRequest.Method.fromName("tools/call"));
        assertNull(McpRequest.Method.fromName("unknown/method"));
    }

    /**
     * 测试 MCP Server 获取 ToolRegistry
     */
    @Test
    @DisplayName("MCP Server - 获取 ToolRegistry")
    void mcpServer_getToolRegistry_shouldWork() {
        McpServer server = new McpServer(toolRegistry);
        ToolRegistry registry = server.getToolRegistry();
        assertNotNull(registry, "ToolRegistry 不应为空");
        assertSame(toolRegistry, registry, "应返回相同的 ToolRegistry 实例");
    }

    /**
     * 测试 MCP Server 客户端数量
     */
    @Test
    @DisplayName("MCP Server - 客户端数量")
    void mcpServer_clientCount_shouldBeZero() {
        McpServer server = new McpServer(toolRegistry);
        assertEquals(0, server.getClientCount(), "初始客户端数量应为0");
    }
}