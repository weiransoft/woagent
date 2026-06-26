package com.weiransoft.woagent.business.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 请求消息
 * 客户端发送的请求消息
 * 
 * 根据 MCP 模块 PRD，McpRequest 用于：
 * - 工具调用请求
 * - 资源访问请求
 * - 能力查询请求
 */
public class McpRequest extends McpMessage {

    /**
     * JSON 序列化工具（线程安全）
     */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 请求方法
     */
    private final String method;

    /**
     * 请求参数
     */
    private final Map<String, Object> params;

    /**
     * 请求方法枚举
     */
    public enum Method {
        INITIALIZE("initialize", "初始化连接"),
        LIST_TOOLS("tools/list", "列出可用工具"),
        CALL_TOOL("tools/call", "调用工具"),
        LIST_RESOURCES("resources/list", "列出可用资源"),
        READ_RESOURCE("resources/read", "读取资源"),
        LIST_PROMPTS("prompts/list", "列出可用提示词"),
        GET_PROMPT("prompts/get", "获取提示词"),
        COMPLETE("completion/complete", "补全请求");

        private final String name;
        private final String description;

        Method(String name, String description) {
            this.name = name;
            this.description = description;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public static Method fromName(String name) {
            for (Method method : values()) {
                if (method.name.equals(name)) {
                    return method;
                }
            }
            return null;
        }
    }

    /**
     * 构造方法
     * 
     * @param method 请求方法
     * @param params 请求参数
     */
    public McpRequest(String method, Map<String, Object> params) {
        super(MessageType.REQUEST);
        this.method = method;
        this.params = params;
    }

    /**
     * 创建请求
     * 
     * @param method 方法名
     * @param params 参数
     * @return 请求实例
     */
    public static McpRequest create(String method, Map<String, Object> params) {
        return new McpRequest(method, params);
    }

    /**
     * 创建初始化请求
     * 
     * @param clientInfo 客户端信息
     * @param protocolVersion 协议版本
     * @return 请求实例
     */
    public static McpRequest createInitialize(Map<String, Object> clientInfo, String protocolVersion) {
        return new McpRequest(Method.INITIALIZE.getName(), Map.of(
                "clientInfo", clientInfo,
                "protocolVersion", protocolVersion
        ));
    }

    /**
     * 创建工具调用请求
     * 
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @return 请求实例
     */
    public static McpRequest createToolCall(String toolName, Map<String, Object> arguments) {
        return new McpRequest(Method.CALL_TOOL.getName(), Map.of(
                "name", toolName,
                "arguments", arguments
        ));
    }

    /**
     * 创建资源读取请求
     * 
     * @param uri 资源 URI
     * @return 请求实例
     */
    public static McpRequest createResourceRead(String uri) {
        return new McpRequest(Method.READ_RESOURCE.getName(), Map.of(
                "uri", uri
        ));
    }

    /**
     * 获取请求方法枚举
     * 
     * @return 方法枚举
     */
    public Method getMethodEnum() {
        return Method.fromName(method);
    }

    /**
     * 获取参数值
     * 
     * @param key 参数键
     * @return 参数值
     */
    public Object getParam(String key) {
        return params != null ? params.get(key) : null;
    }

    /**
     * 获取字符串参数
     * 
     * @param key 参数键
     * @return 字符串值
     */
    public String getStringParam(String key) {
        Object value = getParam(key);
        return value != null ? value.toString() : null;
    }

    @Override
    public String toJson() {
        // 使用 Jackson ObjectMapper 进行 JSON 序列化，避免手动拼接字符串导致的注入风险
        // 修复点（P1-5）：统一使用 ObjectMapper 进行 JSON 序列化
        try {
            return OBJECT_MAPPER.writeValueAsString(toMap());
        } catch (Exception e) {
            // 序列化失败时返回空 JSON 对象，避免抛出异常
            return "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32603,\"message\":\"JSON 序列化失败\"}}";
        }
    }

    /**
     * 转换为 Map 格式，用于 JSON 序列化
     * 
     * @return Map 格式的请求
     */
    public Map<String, Object> toMap() {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("jsonrpc", "2.0");
        map.put("id", messageId);
        map.put("method", method);
        if (params != null && !params.isEmpty()) {
            map.put("params", params);
        }
        return map;
    }

    // Getters

    public String getMethod() {
        return method;
    }

    public Map<String, Object> getParams() {
        return params;
    }

    /**
     * McpRequest Builder 类
     */
    public static class Builder {
        private String method;
        private Map<String, Object> params = new java.util.HashMap<>();

        public static Builder builder() {
            return new Builder();
        }

        public Builder method(String method) {
            this.method = method;
            return this;
        }

        public Builder param(String key, Object value) {
            this.params.put(key, value);
            return this;
        }

        public Builder params(Map<String, Object> params) {
            this.params = params;
            return this;
        }

        public McpRequest build() {
            return new McpRequest(this.method, this.params);
        }
    }

    /**
     * 获取 Builder 实例
     * @return Builder 实例
     */
    public static Builder builder() {
        return new Builder();
    }
}
