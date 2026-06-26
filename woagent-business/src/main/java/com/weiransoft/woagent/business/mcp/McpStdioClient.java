package com.weiransoft.woagent.business.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.io.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * MCP Stdio 客户端
 * 通过子进程 stdin/stdout 与 MCP 服务器通信（stdio 传输模式）
 *
 * 大多数 MCP 服务器（如 duckduckgo-mcp-server）使用 stdio 传输：
 * - 启动子进程（如 npx duckduckgo-websearch）
 * - 通过 stdin 发送 JSON-RPC 请求
 * - 从 stdout 读取 JSON-RPC 响应
 * - 从 stderr 读取日志信息
 *
 * 线程安全：
 * - 使用 ConcurrentHashMap + BlockingQueue 保证线程安全
 * - 同步写入 stdin，通过 BlockingQueue 接收响应
 * - 每个请求有独立的超时控制
 *
 * 设计说明：
 * 核心通信使用同步阻塞方式（BlockingQueue.poll + timeout），
 * 对外暴露 Mono API 以便与 WoAgent 的 Reactor 生态集成。
 * 避免纯 Reactor 异步调度导致的管道 EPIPE 问题。
 *
 * 自动重连机制：
 * - 子进程崩溃后自动重启（带指数退避策略）
 * - 最大重试次数和退避时间可配置
 * - 通过 sendRequestSync 发送 initialize 请求确认子进程已准备好
 */
public class McpStdioClient {

    private static final Logger logger = LoggerFactory.getLogger(McpStdioClient.class);

    /** MCP 协议版本 */
    private static final String PROTOCOL_VERSION = "2024-11-05";

    /** 默认请求超时时间（毫秒） */
    private static final long DEFAULT_TIMEOUT_MS = 60000;

    /** 最大重试次数 */
    private static final int MAX_RETRY_ATTEMPTS = 5;

    /** 初始退避时间（毫秒） */
    private static final long INITIAL_BACKOFF_MS = 1000;

    /** 最大退避时间（毫秒） */
    private static final long MAX_BACKOFF_MS = 30000;

    /** JSON 序列化工具 */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 消息 ID 计数器 */
    private final AtomicLong messageIdCounter = new AtomicLong(0);

    /** 响应队列映射：messageId -> BlockingQueue<McpResponse> */
    private final Map<String, BlockingQueue<McpResponse>> responseQueues = new ConcurrentHashMap<>();

    /** 子进程 */
    private Process process;

    /** 标准输入写入器 */
    private BufferedWriter stdinWriter;

    /** 标准输出读取线程 */
    private Thread stdoutReaderThread;

    /** 标准错误读取线程 */
    private Thread stderrReaderThread;

    /** 连接状态 */
    private volatile boolean connected = false;

    /** 服务器信息 */
    private McpClient.ServerInfo serverInfo;

    /** MCP 服务器配置 */
    private final McpServerConfig config;

    /** 重试计数器 */
    private final AtomicInteger retryCount = new AtomicInteger(0);

    /**
     * MCP 服务器配置
     */
    public static class McpServerConfig {
        private String name;
        private String command;
        private List<String> args = new ArrayList<>();
        private Map<String, String> env = new HashMap<>();

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getCommand() { return command; }
        public void setCommand(String command) { this.command = command; }
        public List<String> getArgs() { return args; }
        public void setArgs(List<String> args) { this.args = args; }
        public Map<String, String> getEnv() { return env; }
        public void setEnv(Map<String, String> env) { this.env = env; }
    }

    /**
     * 构造方法
     */
    public McpStdioClient(McpServerConfig config) {
        this.config = config;
    }

    /**
     * 连接到 MCP 服务器（启动子进程并完成初始化握手）
     *
     * 使用同步阻塞方式完成连接，避免 Reactor 异步调度导致的管道问题。
     * 对外返回 Mono 以便与 Reactor 生态集成。
     */
    public Mono<Boolean> connect() {
        return Mono.fromCallable(this::connectSync);
    }

    /**
     * 同步连接到 MCP 服务器（启动子进程并完成初始化握手）
     * 直接在当前线程执行，不经过 Reactor 调度
     *
     * 改进点（P1-8）：
     * - 移除 Thread.sleep(2000) 固定等待
     * - 通过发送 initialize 请求并等待响应来确认子进程已准备好
     */
    public boolean connectSync() {
        try {
            logger.info("启动 MCP 服务器: {} (command: {} {})", config.name, config.command, String.join(" ", config.args));

            // 构建子进程命令
            List<String> commandList = new ArrayList<>();
            commandList.add(config.command);
            if (config.args != null) {
                commandList.addAll(config.args);
            }

            // 创建进程构建器
            ProcessBuilder pb = new ProcessBuilder(commandList);

            // 继承当前进程的 PATH 环境变量，并添加常见 npm 全局安装路径
            Map<String, String> env = pb.environment();
            String currentPath = env.getOrDefault("PATH", "");
            String[] extraPaths = {
                "/opt/homebrew/bin",
                "/usr/local/bin",
                System.getenv().getOrDefault("HOME", "/root") + "/.npm-global/bin",
                System.getenv().getOrDefault("HOME", "/root") + "/.nvm/versions/node/current/bin"
            };
            StringBuilder pathBuilder = new StringBuilder(currentPath);
            for (String extraPath : extraPaths) {
                if (!currentPath.contains(extraPath)) {
                    if (pathBuilder.length() > 0) pathBuilder.append(":");
                    pathBuilder.append(extraPath);
                }
            }
            env.put("PATH", pathBuilder.toString());

            // 合并用户自定义环境变量
            if (config.env != null) {
                env.putAll(config.env);
            }

            pb.redirectErrorStream(false);
            pb.directory(new File(System.getProperty("user.home")));

            // 启动子进程
            process = pb.start();

            // 获取输入输出流
            stdinWriter = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), "UTF-8"));

            // 先设置连接状态为 true，再启动读取线程
            // 否则 readStdout 的 while(connected && ...) 条件为 false，线程会立即退出
            connected = true;

            // 启动 stdout 读取线程
            stdoutReaderThread = new Thread(this::readStdout, "mcp-stdio-" + config.name);
            stdoutReaderThread.setDaemon(true);
            stdoutReaderThread.start();

            // 启动 stderr 读取线程
            stderrReaderThread = new Thread(this::readStderr, "mcp-stderr-" + config.name);
            stderrReaderThread.setDaemon(true);
            stderrReaderThread.start();

            logger.info("MCP 服务器子进程已启动: {}", config.name);

            // 改进点（P1-8）：不再使用 Thread.sleep(2000)
            // 直接发送 initialize 请求，通过等待响应来确认子进程已准备好
            // 如果子进程启动较慢，initialize 请求会阻塞等待，直到收到响应或超时
            return doInitialize();

        } catch (IOException e) {
            logger.error("启动 MCP 服务器失败: {} - {}", config.name, e.getMessage());
            return false;
        }
    }

    /**
     * 同步执行 MCP 初始化握手
     * 1. 发送 initialize 请求
     * 2. 等待响应（阻塞等待，不使用固定 sleep）
     * 3. 发送 initialized 通知
     */
    private boolean doInitialize() {
        // 发送 initialize 请求
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("protocolVersion", PROTOCOL_VERSION);
        params.put("clientInfo", Map.of("name", "WoAgent MCP Client", "version", "1.0.0"));
        params.put("capabilities", Map.of("tools", Map.of(), "resources", Map.of(), "prompts", Map.of()));

        McpResponse response = sendRequestSync("initialize", params);
        if (response == null || !response.isSuccess()) {
            String errorMsg = response != null && response.getError() != null ? response.getError().getMessage() : "无响应";
            logger.error("MCP 初始化失败: {}", errorMsg);
            return false;
        }

        // 解析服务器信息
        if (response.getResult() instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> resultMap = (Map<String, Object>) response.getResult();

            serverInfo = new McpClient.ServerInfo();
            @SuppressWarnings("unchecked")
            Map<String, Object> serverInfoMap = (Map<String, Object>) resultMap.get("serverInfo");
            if (serverInfoMap != null) {
                serverInfo.setName((String) serverInfoMap.getOrDefault("name", "Unknown"));
                serverInfo.setVersion((String) serverInfoMap.getOrDefault("version", "1.0.0"));
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> capabilitiesMap = (Map<String, Object>) resultMap.get("capabilities");
            if (capabilitiesMap != null) {
                serverInfo.setCapabilities(new ArrayList<>(capabilitiesMap.keySet()));
            }
        }

        logger.info("MCP 服务器初始化成功: {} v{}", serverInfo.getName(), serverInfo.getVersion());

        // 发送 initialized 通知
        sendNotificationSync("notifications/initialized", Map.of());

        // 初始化成功，重置重试计数器
        retryCount.set(0);

        return true;
    }

    /**
     * 断开连接（终止子进程）
     */
    public Mono<Boolean> disconnect() {
        return Mono.fromCallable(() -> {
            connected = false;

            // 清理待处理响应
            for (Map.Entry<String, BlockingQueue<McpResponse>> entry : responseQueues.entrySet()) {
                try {
                    entry.getValue().offer(McpResponse.error(entry.getKey(),
                        McpResponse.McpError.CONNECTION_CLOSED, "连接已断开"));
                } catch (Exception ignored) {}
            }
            responseQueues.clear();

            // 关闭 stdin
            if (stdinWriter != null) {
                try { stdinWriter.close(); } catch (IOException ignored) {}
            }

            // 终止子进程
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
                logger.info("MCP 服务器子进程已终止: {}", config.name);
            }

            // 中断读取线程
            if (stdoutReaderThread != null) {
                stdoutReaderThread.interrupt();
            }
            if (stderrReaderThread != null) {
                stderrReaderThread.interrupt();
            }

            return true;
        });
    }

    /**
     * 自动重连（带指数退避策略）
     * 当子进程崩溃或连接断开时调用
     *
     * 退避策略：
     * - 初始退避时间：1 秒
     * - 最大退避时间：30 秒
     * - 最大重试次数：5 次
     * - 退避时间按指数增长：1s, 2s, 4s, 8s, 16s, 30s, 30s...
     *
     * @return 重连结果 Mono
     */
    public Mono<Boolean> reconnectWithBackoff() {
        return Mono.fromCallable(() -> {
            int attempt = retryCount.incrementAndGet();
            if (attempt > MAX_RETRY_ATTEMPTS) {
                logger.error("MCP 服务器重连失败，已达最大重试次数 {}: {}", MAX_RETRY_ATTEMPTS, config.name);
                return false;
            }

            // 计算退避时间（指数退避）
            long backoffMs = Math.min(INITIAL_BACKOFF_MS * (1L << (attempt - 1)), MAX_BACKOFF_MS);
            logger.info("MCP 服务器重连（第 {} 次，退避 {}ms）: {}", attempt, backoffMs, config.name);

            try {
                Thread.sleep(backoffMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }

            // 先断开旧连接
            disconnect().block(Duration.ofSeconds(5));

            // 重新连接
            boolean success = connectSync();
            if (success) {
                logger.info("MCP 服务器重连成功: {}", config.name);
                retryCount.set(0); // 重置重试计数器
            } else {
                logger.warn("MCP 服务器重连失败: {}", config.name);
            }
            return success;
        });
    }

    /**
     * 列出可用工具
     */
    public Mono<McpResponse> listTools() {
        return Mono.fromCallable(() -> sendRequestSync("tools/list", Map.of()));
    }

    /**
     * 同步列出可用工具
     */
    public McpResponse listToolsSync() {
        return sendRequestSync("tools/list", Map.of());
    }

    /**
     * 调用工具
     */
    public Mono<McpResponse> callTool(String toolName, Map<String, Object> arguments) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("name", toolName);
        params.put("arguments", arguments != null ? arguments : Map.of());
        return Mono.fromCallable(() -> sendRequestSync("tools/call", params));
    }

    /**
     * 同步调用工具
     */
    public McpResponse callToolSync(String toolName, Map<String, Object> arguments) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("name", toolName);
        params.put("arguments", arguments != null ? arguments : Map.of());
        return sendRequestSync("tools/call", params);
    }

    /**
     * 同步发送 JSON-RPC 请求并等待响应
     * 使用 BlockingQueue 实现请求-响应模式，避免 Reactor 异步调度问题
     *
     * @param method JSON-RPC 方法名
     * @param params 请求参数
     * @return MCP 响应，超时或异常时返回 null
     */
    private McpResponse sendRequestSync(String method, Map<String, Object> params) {
        if (!connected || stdinWriter == null) {
            logger.warn("MCP 客户端未连接: {}", config.name);
            return McpResponse.error("0", McpResponse.McpError.CONNECTION_CLOSED, "未连接");
        }

        String messageId = String.valueOf(messageIdCounter.incrementAndGet());
        BlockingQueue<McpResponse> queue = new LinkedBlockingQueue<>(1);
        responseQueues.put(messageId, queue);

        try {
            // 构建 JSON-RPC 请求
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("jsonrpc", "2.0");
            request.put("id", messageId);
            request.put("method", method);
            request.put("params", params);

            String jsonRequest = objectMapper.writeValueAsString(request);

            // 同步写入 stdin
            synchronized (stdinWriter) {
                stdinWriter.write(jsonRequest);
                stdinWriter.newLine();
                stdinWriter.flush();
            }

            logger.debug("发送 MCP 请求: {} -> {} (id={})", config.name, method, messageId);

            // 阻塞等待响应
            McpResponse response = queue.poll(DEFAULT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (response == null) {
                logger.warn("MCP 请求超时: {} - {} (id={})", config.name, method, messageId);
                return McpResponse.error(messageId, McpResponse.McpError.TIMEOUT, "请求超时");
            }

            return response;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return McpResponse.error(messageId, McpResponse.McpError.CONNECTION_CLOSED, "请求被中断");
        } catch (Exception e) {
            logger.error("发送 MCP 请求失败: {} - {} - {}", config.name, method, e.getMessage());
            return McpResponse.error(messageId, McpResponse.McpError.INTERNAL_ERROR, e.getMessage());
        } finally {
            responseQueues.remove(messageId);
        }
    }

    /**
     * 同步发送 JSON-RPC 通知（无 id，不需要响应）
     */
    private void sendNotificationSync(String method, Map<String, Object> params) {
        try {
            Map<String, Object> notification = new LinkedHashMap<>();
            notification.put("jsonrpc", "2.0");
            notification.put("method", method);
            notification.put("params", params);

            String jsonNotification = objectMapper.writeValueAsString(notification);

            synchronized (stdinWriter) {
                stdinWriter.write(jsonNotification);
                stdinWriter.newLine();
                stdinWriter.flush();
            }

            logger.debug("发送 MCP 通知: {} -> {}", config.name, method);
        } catch (Exception e) {
            logger.warn("发送 MCP 通知失败: {} - {}", config.name, e.getMessage());
        }
    }

    /**
     * 读取子进程 stdout（JSON-RPC 响应）
     * 在独立线程中运行，将响应分发到对应的 BlockingQueue
     */
    private void readStdout() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"))) {
            String line;
            while (connected && (line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;

                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> jsonMessage = objectMapper.readValue(line, Map.class);

                    String id = jsonMessage.get("id") != null ? jsonMessage.get("id").toString() : null;

                    if (id != null) {
                        // 这是一个响应，分发到对应的 BlockingQueue
                        BlockingQueue<McpResponse> queue = responseQueues.remove(id);
                        if (queue != null) {
                            Object result = jsonMessage.get("result");
                            @SuppressWarnings("unchecked")
                            Map<String, Object> error = (Map<String, Object>) jsonMessage.get("error");

                            McpResponse response;
                            if (error != null) {
                                response = McpResponse.error(id,
                                    McpResponse.McpError.fromCode((Integer) error.getOrDefault("code", -1)),
                                    (String) error.getOrDefault("message", "Unknown error"));
                            } else {
                                response = McpResponse.success(id, result);
                            }
                            queue.offer(response);
                        } else {
                            logger.warn("收到未匹配的 MCP 响应: id={}", id);
                        }
                    } else {
                        // 这是一个通知
                        String method = (String) jsonMessage.get("method");
                        if (method != null) {
                            logger.debug("收到 MCP 通知: {} -> {}", config.name, method);
                        }
                    }
                } catch (Exception e) {
                    logger.warn("解析 MCP 响应失败: {} - {}", config.name, e.getMessage());
                }
            }
        } catch (IOException e) {
            if (connected) {
                logger.error("读取 MCP stdout 失败: {} - {}", config.name, e.getMessage());
            }
        } finally {
            if (connected) {
                connected = false;
                logger.info("MCP stdout 读取结束: {}", config.name);
                // 触发自动重连
                triggerAutoReconnect();
            }
        }
    }

    /**
     * 触发自动重连
     * 当 stdout 读取结束时调用，说明子进程可能已崩溃
     */
    private void triggerAutoReconnect() {
        // 在独立线程中执行重连，避免阻塞当前线程
        Thread reconnectThread = new Thread(() -> {
            try {
                // 等待一小段时间，确保进程已完全退出
                Thread.sleep(500);
                reconnectWithBackoff().subscribe();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "mcp-reconnect-" + config.name);
        reconnectThread.setDaemon(true);
        reconnectThread.start();
    }

    /**
     * 读取子进程 stderr（日志信息）
     */
    private void readStderr() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream(), "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                logger.info("[MCP-stderr:{}] {}", config.name, line);
            }
        } catch (IOException e) {
            // stderr 读取结束是正常的
        }
    }

    public boolean isConnected() { return connected; }
    public McpClient.ServerInfo getServerInfo() { return serverInfo; }
    public String getServerName() { return config.name; }
}
