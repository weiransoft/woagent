package com.weiransoft.woagent.core.channels.adapters;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Telegram 渠道适配器
 * 用于处理与 Telegram 机器人的消息交互
 */
public class TelegramChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(TelegramChannel.class);
    private static final String TELEGRAM_API_URL = "https://api.telegram.org/bot%s/%s";

    private final String botToken;
    private final Map<String, String> allowedUsers;
    private final HttpClient httpClient;
    private final AtomicBoolean running;
    private final Map<String, Object> channelInfo;
    private final ObjectMapper objectMapper;

    /**
     * 构造方法
     * @param channelId 渠道ID
     * @param botToken Telegram 机器人令牌
     * @param allowedUsers 允许的用户ID列表
     */
    public TelegramChannel(String channelId, String botToken, Map<String, String> allowedUsers) {
        super(channelId, "Telegram Channel", "telegram");
        this.botToken = botToken;
        this.allowedUsers = allowedUsers != null ? allowedUsers : new ConcurrentHashMap<>();
        this.httpClient = HttpClient.newHttpClient();
        this.running = new AtomicBoolean(false);
        this.channelInfo = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
        this.channelInfo.put("type", "telegram");
        this.channelInfo.put("botToken", "***"); // 隐藏令牌
        this.channelInfo.put("allowedUsers", allowedUsers);
    }

    /**
     * 启动 Telegram 渠道
     * @return 是否启动成功
     */
    public Mono<Boolean> start() {
        return Mono.fromCallable(() -> {
            if (running.compareAndSet(false, true)) {
                logger.info("启动 Telegram 渠道: {}", getChannelId());
                // 启动消息轮询
                startPolling();
                return true;
            }
            return false;
        });
    }

    /**
     * 停止 Telegram 渠道
     * @return 是否停止成功
     */
    public Mono<Boolean> stop() {
        return Mono.fromCallable(() -> {
            if (running.compareAndSet(true, false)) {
                logger.info("停止 Telegram 渠道: {}", getChannelId());
                return true;
            }
            return false;
        });
    }

    /**
     * 是否运行中
     * @return 是否运行中
     */
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public void sendMessage(ChannelMessage message) {
        if (!isRunning()) {
            return;
        }

        String chatId = message.getChannelId();
        String text = message.getPayload().toString();

        if (chatId == null || text == null) {
            logger.warn("缺少聊天ID或消息内容");
            return;
        }

        // 在后台线程中异步发送消息
        Mono.fromCallable(() -> {
            try {
                String url = String.format(TELEGRAM_API_URL, botToken, "sendMessage");
                String payload = String.format("{\"chat_id\": \"%s\", \"text\": \"%s\"}", chatId, escapeJson(text));

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                return response.statusCode() == 200;
            } catch (Exception e) {
                logger.error("发送 Telegram 消息失败: {}", e.getMessage());
                return false;
            }
        })
        .subscribe(
            success -> {
                if (success) {
                    logger.debug("Telegram 消息发送成功");
                } else {
                    logger.warn("Telegram 消息发送失败");
                }
            },
            error -> logger.error("Telegram 消息发送异常: {}", error.getMessage())
        );
    }
    
    /**
     * 异步发送消息
     * @param message 消息
     * @return 是否发送成功
     */
    public Mono<Boolean> sendMessageAsync(ChannelMessage message) {
        return Mono.fromCallable(() -> {
            if (!isRunning()) {
                return false;
            }

            String chatId = message.getChannelId();
            String text = message.getPayload().toString();

            if (chatId == null || text == null) {
                logger.warn("缺少聊天ID或消息内容");
                return false;
            }

            try {
                String url = String.format(TELEGRAM_API_URL, botToken, "sendMessage");
                String payload = String.format("{\"chat_id\": \"%s\", \"text\": \"%s\"}", chatId, escapeJson(text));

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                return response.statusCode() == 200;
            } catch (Exception e) {
                logger.error("发送 Telegram 消息失败: {}", e.getMessage());
                return false;
            }
        });
    }

    /**
     * 接收消息
     * @return 消息流
     */
    public Flux<ChannelMessage> receiveMessages() {
        return Flux.create(sink -> {
            // 消息接收逻辑在轮询线程中处理
            // 这里可以通过事件总线或其他机制将消息传递给订阅者
        });
    }

    /**
     * 启动消息轮询
     */
    private void startPolling() {
        new Thread(() -> {
            long offset = 0;
            while (running.get()) {
                try {
                    String url = String.format(TELEGRAM_API_URL, botToken, "getUpdates");
                    String payload = String.format("{\"offset\": %d, \"timeout\": 30}", offset);

                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create(url))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(payload))
                            .build();

                    HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode() == 200) {
                        // 解析响应并处理消息
                        String responseBody = response.body();
                        JsonNode rootNode = objectMapper.readTree(responseBody);
                        
                        if (rootNode.has("ok") && rootNode.get("ok").asBoolean()) {
                            JsonNode resultNode = rootNode.get("result");
                            if (resultNode.isArray()) {
                                for (JsonNode updateNode : resultNode) {
                                    // 获取更新ID
                                    long updateId = updateNode.get("update_id").asLong();
                                    offset = Math.max(offset, updateId + 1);
                                    
                                    // 处理消息
                                    if (updateNode.has("message")) {
                                        JsonNode messageNode = updateNode.get("message");
                                        String chatId = messageNode.get("chat").get("id").asText();
                                        String text = messageNode.get("text").asText();
                                        String userId = messageNode.get("from").get("id").asText();
                                        
                                        // 检查用户是否被允许
                                        if (isUserAllowed(userId)) {
                                            // 创建 ChannelMessage
                                            ChannelMessage message = new ChannelMessage(
                                                chatId,
                                                getChannelId(),
                                                userId,
                                                "text",
                                                text
                                            );
                                            
                                            // 处理消息（这里可以通过事件总线发布或其他方式处理）
                                            logger.debug("收到 Telegram 消息: chatId={}, text={}", chatId, text);
                                        }
                                    }
                                }
                            }
                        } else {
                            logger.warn("Telegram API 响应失败: {}", rootNode.get("description").asText());
                        }
                    }
                    Thread.sleep(1000); // 避免过于频繁的请求
                } catch (Exception e) {
                    logger.error("Telegram 轮询失败: {}", e.getMessage());
                    try {
                        Thread.sleep(5000); // 出错后暂停一段时间
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }).start();
    }

    /**
     * 转义JSON字符串
     */
    private String escapeJson(String text) {
        return text.replace("\"", "\\\"")
                .replace("\\", "\\\\")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    /**
     * 检查用户是否被允许
     */
    private boolean isUserAllowed(String userId) {
        if (allowedUsers.isEmpty() || allowedUsers.containsKey("*")) {
            return true;
        }
        return allowedUsers.containsKey(userId);
    }
}
