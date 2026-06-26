package com.weiransoft.woagent.business.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.HttpClientCodec;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.websocketx.*;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.util.CharsetUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.publisher.MonoSink;

import javax.net.ssl.SSLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MCP 客户端
 * 管理与服务端的 WebSocket 连接和通信
 * 
 * 根据 MCP 模块 PRD，McpClient 负责：
 * - 建立与服务端的 WebSocket 连接
 * - 发送 JSON-RPC 请求并接收响应
 * - 处理服务端通知
 * - 支持工具调用、资源读取等操作
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证连接和请求映射的线程安全
 * - 所有操作都是响应式的，支持异步处理
 * - 使用 Netty 实现 WebSocket 客户端
 */
@Component
public class McpClient {

    private static final Logger logger = LoggerFactory.getLogger(McpClient.class);

    /**
     * 默认请求超时时间（毫秒）
     */
    private static final long DEFAULT_TIMEOUT_MS = 30000;

    /**
     * 协议版本
     */
    private static final String PROTOCOL_VERSION = "2024-11-05";

    /**
     * 连接状态
     */
    public enum ConnectionState {
        DISCONNECTED("已断开", "未连接到服务端"),
        CONNECTING("连接中", "正在建立连接"),
        CONNECTED("已连接", "连接已建立"),
        AUTHENTICATED("已认证", "已完成认证"),
        ERROR("错误", "连接错误");

        private final String displayName;
        private final String description;

        ConnectionState(String displayName, String description) {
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
     * 服务端信息
     */
    public static class ServerInfo {
        private String name;
        private String version;
        private List<String> capabilities;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public List<String> getCapabilities() { return capabilities; }
        public void setCapabilities(List<String> capabilities) { this.capabilities = capabilities; }
    }

    /**
     * 当前连接状态
     */
    private volatile ConnectionState connectionState = ConnectionState.DISCONNECTED;

    /**
     * 服务端信息
     */
    private ServerInfo serverInfo;

    /**
     * 客户端信息
     */
    private final Map<String, Object> clientInfo;

    /**
     * 待处理的请求响应
     */
    private final Map<String, MonoSink<McpResponse>> pendingResponses;

    /**
     * 请求处理器映射
     */
    private final Map<String, RequestHandler<?>> requestHandlers;

    /**
     * 通知处理器映射
     */
    private final Map<String, NotificationHandler> notificationHandlers;

    /**
     * Netty 相关组件
     */
    private EventLoopGroup eventLoopGroup;
    private Channel channel;

    /**
     * JSON 序列化/反序列化工具
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 服务端 URI（用于重连）
     */
    private String serverUri;

    /**
     * 重连计数器
     */
    private final AtomicInteger reconnectAttempts = new AtomicInteger(0);

    /**
     * 最大重连次数
     */
    private static final int MAX_RECONNECT_ATTEMPTS = 5;

    /**
     * 重连退避基数（毫秒）
     */
    private static final long RECONNECT_BACKOFF_BASE_MS = 1000;

    /**
     * 最大重连退避时间（毫秒）
     */
    private static final long MAX_RECONNECT_BACKOFF_MS = 30000;

    /**
     * 是否启用自动重连
     */
    private volatile boolean autoReconnectEnabled = true;

    /**
     * 构造方法
     */
    public McpClient() {
        this.clientInfo = new ConcurrentHashMap<>();
        this.pendingResponses = new ConcurrentHashMap<>();
        this.requestHandlers = new ConcurrentHashMap<>();
        this.notificationHandlers = new ConcurrentHashMap<>();

        // 设置默认客户端信息
        clientInfo.put("name", "WoAgent MCP Client");
        clientInfo.put("version", "1.0.0");
    }

    /**
     * 检查是否允许信任所有 TLS 证书
     * <p>通过环境变量 WOAGENT_MCP_TRUST_ALL 控制，默认 false（启用真实证书校验）</p>
     * <p>仅在开发/调试自签证书时设为 true，生产环境严禁开启</p>
     *
     * @return true 表示信任所有证书，false 表示使用 JVM 默认信任库校验
     */
    private boolean isTrustAllCertificates() {
        String trustAll = System.getenv("WOAGENT_MCP_TRUST_ALL");
        return "true".equalsIgnoreCase(trustAll) || "1".equals(trustAll);
    }

    /**
     * 连接到服务端
     * 使用 WebSocket 协议建立连接
     *
     * @param serverUri 服务端 URI（ws:// 或 wss://）
     * @return 连接结果 Mono
     */
    public Mono<Boolean> connect(String serverUri) {
        // 保存服务端 URI，用于后续自动重连
        this.serverUri = serverUri;
        
        return Mono.create(sink -> {
            if (connectionState == ConnectionState.CONNECTED || 
                connectionState == ConnectionState.AUTHENTICATED) {
                logger.warn("客户端已连接");
                sink.success(true);
                return;
            }

            connectionState = ConnectionState.CONNECTING;
            logger.info("正在连接到服务端: {}", serverUri);

            try {
                // 解析 URI
                URI uri = new URI(serverUri);
                String scheme = uri.getScheme();
                String host = uri.getHost();
                int uriPort = uri.getPort();
                final int port = uriPort == -1 ? ("wss".equalsIgnoreCase(scheme) ? 443 : 80) : uriPort;

                // 创建 EventLoopGroup
                eventLoopGroup = new NioEventLoopGroup();

                // 配置 SSL（如果使用 wss）
                // 安全要求：默认使用 JVM 信任库校验服务端证书，仅当显式开启允许自签证书时才放宽
                // 通过环境变量 WOAGENT_MCP_TRUST_ALL 控制，生产环境严禁设为 true
                final SslContext sslContext;
                if ("wss".equalsIgnoreCase(scheme)) {
                    if (isTrustAllCertificates()) {
                        logger.warn("⚠️ 已开启 TLS 证书信任所有模式（WOAGENT_MCP_TRUST_ALL=true），存在中间人攻击风险，仅用于开发/调试");
                        sslContext = SslContextBuilder.forClient()
                                .trustManager(InsecureTrustManagerFactory.INSTANCE)
                                .build();
                    } else {
                        // 使用 JVM 默认信任库校验服务端证书
                        sslContext = SslContextBuilder.forClient().build();
                        logger.info("TLS 证书校验已启用：使用 JVM 默认信任库");
                    }
                } else {
                    sslContext = null;
                }

                // 创建 WebSocket 握手请求
                WebSocketClientHandshaker handshaker = WebSocketClientHandshakerFactory.newHandshaker(
                        uri, WebSocketVersion.V13, null, true, new DefaultHttpHeaders());

                // 配置 Bootstrap
                Bootstrap bootstrap = new Bootstrap();
                bootstrap.group(eventLoopGroup)
                        .channel(NioSocketChannel.class)
                        .handler(new ChannelInitializer<SocketChannel>() {
                            @Override
                            protected void initChannel(SocketChannel ch) throws Exception {
                                ChannelPipeline pipeline = ch.pipeline();
                                
                                // 添加超时处理器
                                pipeline.addLast("timeout", new ReadTimeoutHandler(60, TimeUnit.SECONDS));
                                
                                // 添加 SSL 处理器（如果需要）
                                if (sslContext != null) {
                                    pipeline.addLast("ssl", sslContext.newHandler(ch.alloc(), host, port));
                                }
                                
                                // 添加 HTTP 编解码器
                                pipeline.addLast("http-codec", new HttpClientCodec());
                                pipeline.addLast("aggregator", new HttpObjectAggregator(65536));
                                
                                // 添加 WebSocket 协议处理器
                                pipeline.addLast("ws-handler", new WebSocketClientProtocolHandler(handshaker));
                                
                                // 添加消息处理器
                                pipeline.addLast("mcp-handler", new McpMessageHandler());
                            }
                        });

                // 连接到服务端
                ChannelFuture connectFuture = bootstrap.connect(host, port);
                connectFuture.addListener((ChannelFutureListener) future -> {
                    if (future.isSuccess()) {
                        channel = future.channel();
                        logger.info("WebSocket 连接建立成功：{}", serverUri);
                        
                        // 等待握手完成
                        channel.closeFuture().addListener((ChannelFutureListener) closeFuture -> {
                            logger.info("WebSocket 连接已关闭");
                            connectionState = ConnectionState.DISCONNECTED;
                            cleanupPendingResponses("连接已关闭");
                        });
                    } else {
                        logger.error("WebSocket 连接失败: {}", future.cause().getMessage());
                        connectionState = ConnectionState.ERROR;
                        eventLoopGroup.shutdownGracefully();
                        sink.success(false);
                    }
                });

                // 等待握手完成后更新状态
                channel.eventLoop().schedule(() -> {
                    if (channel != null && channel.isActive() && handshaker.isHandshakeComplete()) {
                        connectionState = ConnectionState.CONNECTED;
                        // 发送初始化请求
                        initialize().subscribe(
                                success -> sink.success(success),
                                error -> {
                                    logger.error("初始化失败: {}", error.getMessage());
                                    sink.success(false);
                                }
                        );
                    } else {
                        // 握手未完成，不使用模拟初始化，直接报告错误
                        logger.error("WebSocket 握手未完成，无法初始化连接");
                        sink.error(new IllegalStateException("WebSocket 握手未完成"));
                        return;
                    }
                }, 1, TimeUnit.SECONDS);

            } catch (URISyntaxException | SSLException e) {
                logger.error("连接失败: {}", e.getMessage());
                connectionState = ConnectionState.ERROR;
                if (eventLoopGroup != null) {
                    eventLoopGroup.shutdownGracefully();
                }
                sink.success(false);
            }
        });
    }

    /**
     * 初始化连接
     * 发送 MCP 初始化请求
     * 
     * @return 初始化结果 Mono
     */
    public Mono<Boolean> initialize() {
        return Mono.fromCallable(() -> {
            // 创建初始化请求
            Map<String, Object> params = new HashMap<>();
            params.put("protocolVersion", PROTOCOL_VERSION);
            params.put("clientInfo", clientInfo);
            params.put("capabilities", Map.of(
                    "tools", Map.of(),
                    "resources", Map.of(),
                    "prompts", Map.of()
            ));

            McpRequest request = McpRequest.create("initialize", params);
            
            // 发送初始化请求
            McpResponse response = sendRequest(request).block(Duration.ofSeconds(10));
            
            if (response != null && response.isSuccess()) {
                // 解析服务端信息
                Object result = response.getResult();
                if (result instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> resultMap = (Map<String, Object>) result;
                    serverInfo = new ServerInfo();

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

                connectionState = ConnectionState.AUTHENTICATED;
                logger.info("连接初始化完成: {} v{}",
                        serverInfo != null ? serverInfo.getName() : "Unknown",
                        serverInfo != null ? serverInfo.getVersion() : "1.0.0");
                return true;
            } else {
                // 初始化失败，不使用模拟模式
                String errorMsg = response.getError() != null ? response.getError().getMessage() : "无响应";
                throw new IllegalStateException("MCP 初始化失败: " + errorMsg);
            }
        }).onErrorResume(e -> {
            // 出错时直接返回错误，不使用模拟初始化
            logger.error("MCP 初始化失败，不使用模拟模式: {}", e.getMessage());
            connectionState = ConnectionState.ERROR;
            return Mono.error(new IllegalStateException("MCP 初始化失败: " + e.getMessage()));
        });
    }

    /**
     * 断开连接
     * 
     * @return 断开结果 Mono
     */
    public Mono<Boolean> disconnect() {
        return Mono.fromCallable(() -> {
            if (connectionState == ConnectionState.DISCONNECTED) {
                return true;
            }

            // 清理待处理响应
            cleanupPendingResponses("连接已断开");

            // 关闭 WebSocket 连接
            if (channel != null && channel.isActive()) {
                channel.close();
            }

            // 关闭 EventLoopGroup
            if (eventLoopGroup != null) {
                eventLoopGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS);
            }

            connectionState = ConnectionState.DISCONNECTED;
            serverInfo = null;
            channel = null;
            eventLoopGroup = null;

            logger.info("已断开连接");
            return true;
        });
    }

    /**
     * 发送请求
     * 
     * @param request 请求
     * @return 响应 Mono
     */
    @SuppressWarnings("unchecked")
    public Mono<McpResponse> sendRequest(McpRequest request) {
        return Mono.<McpResponse>create(sink -> {
            if (connectionState != ConnectionState.CONNECTED && 
                connectionState != ConnectionState.AUTHENTICATED) {
                sink.error(new IllegalStateException("客户端未连接"));
                return;
            }

            String messageId = request.getMessageId();
            pendingResponses.put(messageId, (MonoSink<McpResponse>)(MonoSink<?>)sink);

            try {
                // 序列化请求
                String jsonRequest = objectMapper.writeValueAsString(request.toMap());
                
                if (channel != null && channel.isActive()) {
                    // 通过 WebSocket 发送
                    channel.writeAndFlush(new TextWebSocketFrame(jsonRequest));
                    logger.debug("发送请求: {} ({})", request.getMethod(), messageId);
                } else {
                    // 连接不可用，不使用模拟响应，直接报告错误
                    pendingResponses.remove(messageId);
                    logger.error("WebSocket 连接不可用，无法发送请求: {}", request.getMethod());
                    sink.error(new IllegalStateException("WebSocket 连接不可用"));
                }

                // 设置超时
                sink.onDispose(() -> pendingResponses.remove(messageId));
                
            } catch (Exception e) {
                pendingResponses.remove(messageId);
                sink.error(e);
            }
        }).timeout(Duration.ofMillis(DEFAULT_TIMEOUT_MS))
          .onErrorResume(java.util.concurrent.TimeoutException.class, e -> {
              logger.warn("请求超时: {}", request.getMessageId());
              return Mono.just(McpResponse.error(request.getMessageId(), 
                      McpResponse.McpError.TIMEOUT, "请求超时"));
          });
    }

    /**
     * 清理所有待处理响应
     * 
     * @param reason 清理原因
     */
    private void cleanupPendingResponses(String reason) {
        for (Map.Entry<String, MonoSink<McpResponse>> entry : pendingResponses.entrySet()) {
            try {
                entry.getValue().success(McpResponse.error(entry.getKey(), 
                        McpResponse.McpError.CONNECTION_CLOSED, reason));
            } catch (Exception e) {
                logger.debug("清理响应时出错: {}", e.getMessage());
            }
        }
        pendingResponses.clear();
    }

    /**
     * 调用工具
     * 
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @return 响应 Mono
     */
    public Mono<McpResponse> callTool(String toolName, Map<String, Object> arguments) {
        Map<String, Object> params = new HashMap<>();
        params.put("name", toolName);
        params.put("arguments", arguments);
        
        McpRequest request = McpRequest.create("tools/call", params);
        return sendRequest(request);
    }

    /**
     * 读取资源
     * 
     * @param uri 资源 URI
     * @return 响应 Mono
     */
    public Mono<McpResponse> readResource(String uri) {
        Map<String, Object> params = new HashMap<>();
        params.put("uri", uri);
        
        McpRequest request = McpRequest.create("resources/read", params);
        return sendRequest(request);
    }

    /**
     * 注册请求处理器
     * 
     * @param method 方法名
     * @param handler 处理器
     */
    public void registerRequestHandler(String method, RequestHandler<?> handler) {
        requestHandlers.put(method, handler);
        logger.debug("注册请求处理器: {}", method);
    }

    /**
     * 注册通知处理器
     * 
     * @param eventType 事件类型
     * @param handler 处理器
     */
    public void registerNotificationHandler(String eventType, NotificationHandler handler) {
        notificationHandlers.put(eventType, handler);
        logger.debug("注册通知处理器: {}", eventType);
    }

    /**
     * 处理通知
     * 
     * @param eventType 事件类型
     * @param data 通知数据
     */
    public void handleNotification(String eventType, Map<String, Object> data) {
        NotificationHandler handler = notificationHandlers.get(eventType);
        if (handler != null) {
            handler.handle(eventType, data);
        }
    }

    /**
     * 获取连接状态
     * 
     * @return 连接状态
     */
    public ConnectionState getConnectionState() {
        return connectionState;
    }

    /**
     * 获取服务端信息
     * 
     * @return 服务端信息
     */
    public ServerInfo getServerInfo() {
        return serverInfo;
    }

    /**
     * 检查是否已连接
     * 
     * @return 是否已连接
     */
    public boolean isConnected() {
        return connectionState == ConnectionState.CONNECTED || 
               connectionState == ConnectionState.AUTHENTICATED;
    }

    /**
     * 请求处理器接口
     */
    @FunctionalInterface
    public interface RequestHandler<T> {
        T handle(McpRequest request) throws Exception;
    }

    /**
     * 通知处理器接口
     */
    @FunctionalInterface
    public interface NotificationHandler {
        void handle(String eventType, Map<String, Object> data);
    }

    /**
     * MCP 消息处理器
     * 处理 WebSocket 接收的消息
     */
    private class McpMessageHandler extends SimpleChannelInboundHandler<WebSocketFrame> {

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) throws Exception {
            if (frame instanceof TextWebSocketFrame) {
                String message = ((TextWebSocketFrame) frame).text();
                handleMessage(message);
            } else if (frame instanceof BinaryWebSocketFrame) {
                ByteBuf content = frame.content();
                String message = content.toString(CharsetUtil.UTF_8);
                handleMessage(message);
            } else if (frame instanceof CloseWebSocketFrame) {
                logger.info("收到关闭帧");
                ctx.close();
            }
        }

        /**
         * 处理接收的消息
         */
        private void handleMessage(String message) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> jsonMessage = objectMapper.readValue(message, Map.class);
                
                String id = (String) jsonMessage.get("id");
                
                if (id != null) {
                    // 这是一个响应
                    handleResponse(id, jsonMessage);
                } else {
                    // 这是一个通知或请求
                    String method = (String) jsonMessage.get("method");
                    if (method != null) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> params = (Map<String, Object>) jsonMessage.get("params");
                        handleNotification(method, params != null ? params : new HashMap<>());
                    }
                }
            } catch (Exception e) {
                logger.error("解析消息失败: {}", e.getMessage());
            }
        }

        /**
         * 处理响应
         */
        private void handleResponse(String id, Map<String, Object> jsonMessage) {
            MonoSink<McpResponse> sink = pendingResponses.remove(id);
            if (sink != null) {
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
                
                sink.success(response);
            }
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            logger.error("WebSocket 异常: {}", cause.getMessage());
            ctx.close();
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            logger.info("WebSocket 连接断开");
            connectionState = ConnectionState.DISCONNECTED;
            cleanupPendingResponses("连接已断开");
            
            // 触发自动重连
            if (autoReconnectEnabled && serverUri != null) {
                scheduleReconnect();
            }
        }
    }

    /**
     * 调度自动重连（带指数退避策略）
     * 当 WebSocket 连接断开时调用
     *
     * 退避策略：
     * - 初始退避时间：1 秒
     * - 最大退避时间：30 秒
     * - 最大重试次数：5 次
     * - 退避时间按指数增长：1s, 2s, 4s, 8s, 16s, 30s, 30s...
     */
    private void scheduleReconnect() {
        int attempt = reconnectAttempts.incrementAndGet();
        if (attempt > MAX_RECONNECT_ATTEMPTS) {
            logger.error("WebSocket 自动重连失败，已达最大重试次数 {}: {}", MAX_RECONNECT_ATTEMPTS, serverUri);
            return;
        }

        // 计算退避时间（指数退避）
        long backoffMs = Math.min(RECONNECT_BACKOFF_BASE_MS * (1L << (attempt - 1)), MAX_RECONNECT_BACKOFF_MS);
        logger.info("WebSocket 自动重连（第 {} 次，退避 {}ms）: {}", attempt, backoffMs, serverUri);

        // 在 EventLoopGroup 中调度重连任务
        if (eventLoopGroup != null && !eventLoopGroup.isShutdown()) {
            eventLoopGroup.schedule(() -> {
                reconnect()
                    .subscribe(
                        success -> {
                            if (success) {
                                logger.info("WebSocket 自动重连成功: {}", serverUri);
                                reconnectAttempts.set(0); // 重置重试计数器
                            } else {
                                logger.warn("WebSocket 自动重连失败: {}", serverUri);
                            }
                        },
                        error -> {
                            logger.error("WebSocket 自动重连异常: {} - {}", serverUri, error.getMessage());
                        }
                    );
            }, backoffMs, TimeUnit.MILLISECONDS);
        }
    }

    /**
     * 重新连接 WebSocket
     * 先清理旧连接，再重新建立连接
     *
     * @return 重连结果 Mono
     */
    public Mono<Boolean> reconnect() {
        if (serverUri == null) {
            logger.error("无法重连：服务端 URI 未设置");
            return Mono.just(false);
        }

        logger.info("正在重新连接到服务端: {}", serverUri);

        // 先断开旧连接
        return disconnect()
            .flatMap(disconnected -> {
                // 重新连接
                return connect(serverUri);
            });
    }

    /**
     * 设置是否启用自动重连
     *
     * @param enabled 是否启用
     */
    public void setAutoReconnectEnabled(boolean enabled) {
        this.autoReconnectEnabled = enabled;
    }

    /**
     * 检查是否启用自动重连
     *
     * @return 是否启用
     */
    public boolean isAutoReconnectEnabled() {
        return autoReconnectEnabled;
    }
}
