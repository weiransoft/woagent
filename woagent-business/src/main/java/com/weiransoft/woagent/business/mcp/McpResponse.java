package com.weiransoft.woagent.business.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 响应消息
 * 服务端返回的响应消息
 * 
 * 根据 MCP 模块 PRD，McpResponse 用于：
 * - 工具调用结果
 * - 资源访问结果
 * - 能力查询结果
 */
public class McpResponse extends McpMessage {

    private static final Logger logger = LoggerFactory.getLogger(McpResponse.class);

    /**
     * JSON 序列化工具（线程安全）
     */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 关联的请求 ID
     */
    private final String requestId;

    /**
     * 响应结果
     */
    private final Object result;

    /**
     * 错误信息
     */
    private final McpError error;

    /**
     * 构造方法（成功响应）
     * 
     * @param requestId 请求 ID
     * @param result 响应结果
     */
    public McpResponse(String requestId, Object result) {
        super(MessageType.RESPONSE);
        this.requestId = requestId;
        this.result = result;
        this.error = null;
    }

    /**
     * 构造方法（错误响应）
     * 
     * @param requestId 请求 ID
     * @param error 错误信息
     */
    public McpResponse(String requestId, McpError error) {
        super(MessageType.RESPONSE);
        this.requestId = requestId;
        this.result = null;
        this.error = error;
    }

    /**
     * 创建成功响应
     * 
     * @param requestId 请求 ID
     * @param result 结果
     * @return 响应实例
     */
    public static McpResponse success(String requestId, Object result) {
        return new McpResponse(requestId, result);
    }

    /**
     * 创建错误响应
     * 
     * @param requestId 请求 ID
     * @param code 错误码
     * @param message 错误消息
     * @return 响应实例
     */
    public static McpResponse error(String requestId, int code, String message) {
        return new McpResponse(requestId, new McpError(code, message));
    }

    /**
     * 创建错误响应（使用 McpError 枚举）
     * 
     * @param requestId 请求 ID
     * @param error 错误类型
     * @param message 错误消息
     * @return 响应实例
     */
    public static McpResponse error(String requestId, McpError error, String message) {
        return new McpResponse(requestId, new McpError(error.getCode(), message));
    }

    /**
     * 创建工具调用结果响应
     * 
     * @param requestId 请求 ID
     * @param content 内容列表
     * @param isError 是否错误
     * @return 响应实例
     */
    public static McpResponse toolResult(String requestId, List<Map<String, Object>> content, boolean isError) {
        return success(requestId, Map.of(
                "content", content,
                "isError", isError
        ));
    }

    /**
     * 创建文本内容响应
     * 
     * @param requestId 请求 ID
     * @param text 文本内容
     * @return 响应实例
     */
    public static McpResponse textContent(String requestId, String text) {
        List<Map<String, Object>> content = List.of(
                Map.of("type", "text", "text", text)
        );
        return toolResult(requestId, content, false);
    }

    /**
     * 检查是否成功
     * 
     * @return 是否成功
     */
    public boolean isSuccess() {
        return error == null;
    }

    @Override
    public String toJson() {
        // 使用 Jackson ObjectMapper 进行 JSON 序列化，避免手动拼接字符串导致的注入风险
        // 修复点（P1-5）：统一使用 ObjectMapper 进行 JSON 序列化
        try {
            Map<String, Object> jsonRpcResponse = new LinkedHashMap<>();
            jsonRpcResponse.put("jsonrpc", "2.0");
            jsonRpcResponse.put("id", requestId);

            if (error != null) {
                Map<String, Object> errorMap = new LinkedHashMap<>();
                errorMap.put("code", error.getCode());
                errorMap.put("message", error.getMessage());
                if (error.getData() != null) {
                    errorMap.put("data", error.getData());
                }
                jsonRpcResponse.put("error", errorMap);
            } else if (result != null) {
                jsonRpcResponse.put("result", result);
            }

            return OBJECT_MAPPER.writeValueAsString(jsonRpcResponse);
        } catch (Exception e) {
            logger.error("JSON 序列化失败: {}", e.getMessage());
            return "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32603,\"message\":\"JSON 序列化失败\"}}";
        }
    }

    // Getters

    public String getRequestId() {
        return requestId;
    }

    public Object getResult() {
        return result;
    }

    public McpError getError() {
        return error;
    }

    /**
     * MCP 错误类
     */
    public static class McpError {
        private final int code;
        private final String message;
        private final Object data;

        /**
         * 标准错误码
         */
        public static final int PARSE_ERROR = -32700;
        public static final int INVALID_REQUEST = -32600;
        public static final int METHOD_NOT_FOUND = -32601;
        public static final int INVALID_PARAMS = -32602;
        public static final int INTERNAL_ERROR = -32603;
        
        /**
         * 自定义错误码
         */
        public static final int TIMEOUT = -32001;
        public static final int CONNECTION_CLOSED = -32002;
        public static final int SERVER_ERROR = -32000;

        public McpError(int code, String message) {
            this(code, message, null);
        }

        public McpError(int code, String message, Object data) {
            this.code = code;
            this.message = message;
            this.data = data;
        }

        public int getCode() { return code; }
        public String getMessage() { return message; }
        public Object getData() { return data; }

        /**
         * 根据错误码创建 McpError 实例
         * 
         * @param code 错误码
         * @return McpError 实例
         */
        public static McpError fromCode(int code) {
            return new McpError(code, getErrorMessage(code));
        }

        /**
         * 根据错误码获取默认错误消息
         * 
         * @param code 错误码
         * @return 错误消息
         */
        private static String getErrorMessage(int code) {
            return switch (code) {
                case PARSE_ERROR -> "Parse error";
                case INVALID_REQUEST -> "Invalid request";
                case METHOD_NOT_FOUND -> "Method not found";
                case INVALID_PARAMS -> "Invalid params";
                case INTERNAL_ERROR -> "Internal error";
                case TIMEOUT -> "Request timeout";
                case CONNECTION_CLOSED -> "Connection closed";
                case SERVER_ERROR -> "Server error";
                default -> "Unknown error";
            };
        }
    }
}
