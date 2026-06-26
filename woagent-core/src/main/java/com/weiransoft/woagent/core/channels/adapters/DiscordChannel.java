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
 * Discord 渠道适配器
 * 用于处理与 Discord 机器人的消息交互
 */
public class DiscordChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(DiscordChannel.class);
    private static final String DISCORD_API_URL = "https://discord.com/api/v10";

    private final String botToken;
    private final Map<String, String> allowedGuilds;
    private final HttpClient httpClient;
    private final AtomicBoolean running;
    private final Map<String, Object> channelInfo;
    private final ObjectMapper objectMapper;

    /**
     * 构造方法
     * @param channelId 渠道ID
     * @param botToken Discord 机器人令牌
     * @param allowedGuilds 允许的服务器ID列表
     */
    public DiscordChannel(String channelId, String botToken, Map<String, String> allowedGuilds) {
        super(channelId, "Discord Channel", "discord");
        this.botToken = botToken;
        this.allowedGuilds = allowedGuilds != null ? allowedGuilds : new ConcurrentHashMap<>();
        this.httpClient = HttpClient.newHttpClient();
        this.running = new AtomicBoolean(false);
        this.channelInfo = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
        this.channelInfo.put("type", "discord");
        this.channelInfo.put("botToken", "***"); // 隐藏令牌
        this.channelInfo.put("allowedGuilds", allowedGuilds);
    }

    /**
     * 启动 Discord 渠道
     * @return 是否启动成功
     */
    public Mono<Boolean> start() {
        return Mono.fromCallable(() -> {
            if (running.compareAndSet(false, true)) {
                logger.info("启动 Discord 渠道: {}", getChannelId());
                // 启动消息监听
                startMessageListener();
                return true;
            }
            return false;
        });
    }

    /**
     * 停止 Discord 渠道
     * @return 是否停止成功
     */
    public Mono<Boolean> stop() {
        return Mono.fromCallable(() -> {
            if (running.compareAndSet(true, false)) {
                logger.info("停止 Discord 渠道: {}", getChannelId());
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

        String discordChannelId = message.getChannelId();
        String text = message.getPayload().toString();

        if (discordChannelId == null || text == null) {
            logger.warn("缺少 Discord 频道ID或消息内容");
            return;
        }

        // 在后台线程中异步发送消息
        Mono.fromCallable(() -> {
            try {
                String url = DISCORD_API_URL + "/channels/" + discordChannelId + "/messages";
                String payload = String.format("{\"content\": \"%s\"}", escapeJson(text));

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bot " + botToken)
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                return response.statusCode() == 200;
            } catch (Exception e) {
                logger.error("发送 Discord 消息失败: {}", e.getMessage());
                return false;
            }
        })
        .subscribe(
            success -> {
                if (success) {
                    logger.debug("Discord 消息发送成功");
                } else {
                    logger.warn("Discord 消息发送失败");
                }
            },
            error -> logger.error("Discord 消息发送异常: {}", error.getMessage())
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

            String discordChannelId = message.getChannelId();
            String text = message.getPayload().toString();

            if (discordChannelId == null || text == null) {
                logger.warn("缺少 Discord 频道ID或消息内容");
                return false;
            }

            try {
                String url = DISCORD_API_URL + "/channels/" + discordChannelId + "/messages";
                String payload = String.format("{\"content\": \"%s\"}", escapeJson(text));

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bot " + botToken)
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                return response.statusCode() == 200;
            } catch (Exception e) {
                logger.error("发送 Discord 消息失败: {}", e.getMessage());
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
            // 消息接收逻辑在监听器线程中处理
            // 这里可以通过事件总线或其他机制将消息传递给订阅者
        });
    }

    /**
     * 启动消息监听器
     * 注意：实际实现需要使用 Discord 的 WebSocket API 或事件系统
     */
    private void startMessageListener() {
        new Thread(() -> {
            while (running.get()) {
                try {
                    // Discord 消息监听逻辑
                    // 实际实现应该使用 Discord4J 或其他 Discord 库
                    // 这里模拟 WebSocket 连接
                    logger.debug("Discord 消息监听器运行中...");
                    // 模拟接收消息
                    simulateMessageReception();
                    Thread.sleep(5000); // 模拟监听
                } catch (Exception e) {
                    logger.error("Discord 消息监听失败: {}", e.getMessage());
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
     * 模拟消息接收
     */
    private void simulateMessageReception() {
        // 实际实现应该使用 Discord WebSocket API
        // 这里简化实现，仅用于演示
        logger.debug("模拟 Discord 消息接收");
    }
    
    /**
     * 获取服务器信息
     * @param guildId 服务器ID
     * @return 服务器信息
     */
    public Mono<Map<String, Object>> getGuildInfo(String guildId) {
        return Mono.fromCallable(() -> {
            try {
                String url = DISCORD_API_URL + "/guilds/" + guildId;
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Authorization", "Bot " + botToken)
                        .GET()
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    JsonNode rootNode = objectMapper.readTree(response.body());
                    Map<String, Object> guildInfo = new ConcurrentHashMap<>();
                    guildInfo.put("id", rootNode.get("id").asText());
                    guildInfo.put("name", rootNode.get("name").asText());
                    guildInfo.put("icon", rootNode.get("icon").asText());
                    return guildInfo;
                }
                return null;
            } catch (Exception e) {
                logger.error("获取服务器信息失败: {}", e.getMessage());
                return null;
            }
        });
    }
    
    /**
     * 获取频道信息
     * @param channelId 频道ID
     * @return 频道信息
     */
    public Mono<Map<String, Object>> getChannelInfo(String channelId) {
        return Mono.fromCallable(() -> {
            try {
                String url = DISCORD_API_URL + "/channels/" + channelId;
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Authorization", "Bot " + botToken)
                        .GET()
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    JsonNode rootNode = objectMapper.readTree(response.body());
                    Map<String, Object> channelInfo = new ConcurrentHashMap<>();
                    channelInfo.put("id", rootNode.get("id").asText());
                    channelInfo.put("name", rootNode.get("name").asText());
                    channelInfo.put("type", rootNode.get("type").asInt());
                    return channelInfo;
                }
                return null;
            } catch (Exception e) {
                logger.error("获取频道信息失败: {}", e.getMessage());
                return null;
            }
        });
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
     * 检查服务器是否被允许
     */
    private boolean isGuildAllowed(String guildId) {
        if (allowedGuilds.isEmpty() || allowedGuilds.containsKey("*")) {
            return true;
        }
        return allowedGuilds.containsKey(guildId);
    }
}
