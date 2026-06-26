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
 * WhatsApp 渠道适配器
 * 用于处理与 WhatsApp 业务账户的消息交互
 */
public class WhatsAppChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(WhatsAppChannel.class);
    private static final String WHATSAPP_API_URL = "https://graph.facebook.com/v18.0";

    private final String phoneNumberId;
    private final String accessToken;
    private final Map<String, String> allowedContacts;
    private final HttpClient httpClient;
    private final AtomicBoolean running;
    private final Map<String, Object> channelInfo;
    private final ObjectMapper objectMapper;

    /**
     * 构造方法
     * @param channelId 渠道ID
     * @param phoneNumberId WhatsApp 电话号码ID
     * @param accessToken Facebook Graph API 访问令牌
     * @param allowedContacts 允许的联系人列表
     */
    public WhatsAppChannel(String channelId, String phoneNumberId, String accessToken, Map<String, String> allowedContacts) {
        super(channelId, "WhatsApp Channel", "whatsapp");
        this.phoneNumberId = phoneNumberId;
        this.accessToken = accessToken;
        this.allowedContacts = allowedContacts != null ? allowedContacts : new ConcurrentHashMap<>();
        this.httpClient = HttpClient.newHttpClient();
        this.running = new AtomicBoolean(false);
        this.channelInfo = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
        this.channelInfo.put("type", "whatsapp");
        this.channelInfo.put("phoneNumberId", phoneNumberId);
        this.channelInfo.put("accessToken", "***"); // 隐藏令牌
        this.channelInfo.put("allowedContacts", allowedContacts);
    }

    /**
     * 启动 WhatsApp 渠道
     * @return 是否启动成功
     */
    public Mono<Boolean> start() {
        return Mono.fromCallable(() -> {
            if (running.compareAndSet(false, true)) {
                logger.info("启动 WhatsApp 渠道: {}", getChannelId());
                // 启动消息监听
                startMessageListener();
                return true;
            }
            return false;
        });
    }

    /**
     * 停止 WhatsApp 渠道
     * @return 是否停止成功
     */
    public Mono<Boolean> stop() {
        return Mono.fromCallable(() -> {
            if (running.compareAndSet(true, false)) {
                logger.info("停止 WhatsApp 渠道: {}", getChannelId());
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

        String phoneNumber = message.getChannelId();
        String text = message.getPayload().toString();

        if (phoneNumber == null || text == null) {
            logger.warn("缺少电话号码或消息内容");
            return;
        }

        // 在后台线程中异步发送消息
        Mono.fromCallable(() -> {
            try {
                String url = WHATSAPP_API_URL + "/" + phoneNumberId + "/messages";
                String payload = String.format(
                        "{\"messaging_product\": \"whatsapp\", \"recipient_type\": \"individual\", \"to\": \"%s\", \"type\": \"text\", \"text\": {\"body\": \"%s\"}}",
                        phoneNumber, escapeJson(text)
                );

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + accessToken)
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                return response.statusCode() == 200;
            } catch (Exception e) {
                logger.error("发送 WhatsApp 消息失败: {}", e.getMessage());
                return false;
            }
        })
        .subscribe(
            success -> {
                if (success) {
                    logger.debug("WhatsApp 消息发送成功");
                } else {
                    logger.warn("WhatsApp 消息发送失败");
                }
            },
            error -> logger.error("WhatsApp 消息发送异常: {}", error.getMessage())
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

            String phoneNumber = message.getChannelId();
            String text = message.getPayload().toString();

            if (phoneNumber == null || text == null) {
                logger.warn("缺少电话号码或消息内容");
                return false;
            }

            try {
                String url = WHATSAPP_API_URL + "/" + phoneNumberId + "/messages";
                String payload = String.format(
                        "{\"messaging_product\": \"whatsapp\", \"recipient_type\": \"individual\", \"to\": \"%s\", \"type\": \"text\", \"text\": {\"body\": \"%s\"}}",
                        phoneNumber, escapeJson(text)
                );

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + accessToken)
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                return response.statusCode() == 200;
            } catch (Exception e) {
                logger.error("发送 WhatsApp 消息失败: {}", e.getMessage());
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
     * 注意：实际实现需要使用 Facebook Webhooks
     */
    private void startMessageListener() {
        new Thread(() -> {
            while (running.get()) {
                try {
                    // WhatsApp 消息监听逻辑
                    // 实际实现应该使用 Facebook Webhooks
                    // 这里模拟轮询实现，实际项目中应该使用 webhook
                    logger.debug("WhatsApp 消息监听器运行中...");
                    Thread.sleep(5000); // 模拟监听
                } catch (Exception e) {
                    logger.error("WhatsApp 消息监听失败: {}", e.getMessage());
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
     * 处理 WhatsApp Webhook 回调
     * @param payload webhook 负载
     * @return 处理结果
     */
    public Mono<Boolean> handleWebhook(String payload) {
        return Mono.fromCallable(() -> {
            try {
                JsonNode rootNode = objectMapper.readTree(payload);
                
                // 验证 webhook 签名（实际实现需要验证）
                // String signature = request.getHeader("X-Hub-Signature-256");
                // boolean isValid = verifySignature(payload, signature);
                // if (!isValid) {
                //     return false;
                // }
                
                // 处理消息
                if (rootNode.has("entry")) {
                    JsonNode entryNode = rootNode.get("entry").get(0);
                    if (entryNode.has("changes")) {
                        JsonNode changesNode = entryNode.get("changes").get(0);
                        if (changesNode.has("value")) {
                            JsonNode valueNode = changesNode.get("value");
                            if (valueNode.has("messages")) {
                                JsonNode messagesNode = valueNode.get("messages").get(0);
                                String phoneNumber = messagesNode.get("from").asText();
                                String text = messagesNode.get("text").get("body").asText();
                                
                                // 检查联系人是否被允许
                                if (isContactAllowed(phoneNumber)) {
                                    // 创建 ChannelMessage
                                    ChannelMessage message = new ChannelMessage(
                                        phoneNumber,
                                        getChannelId(),
                                        phoneNumber,
                                        "text",
                                        text
                                    );
                                    
                                    // 处理消息（这里可以通过事件总线发布或其他方式处理）
                                    logger.debug("收到 WhatsApp 消息: phoneNumber={}, text={}", phoneNumber, text);
                                    return true;
                                }
                            }
                        }
                    }
                }
                return false;
            } catch (Exception e) {
                logger.error("处理 WhatsApp Webhook 失败: {}", e.getMessage());
                return false;
            }
        });
    }
    
    /**
     * 验证 Webhook 签名
     * @param payload 负载
     * @param signature 签名
     * @return 是否有效
     */
    private boolean verifySignature(String payload, String signature) {
        // 实际实现需要使用 Facebook 提供的方法验证签名
        // 这里简化实现
        return signature != null && !signature.isEmpty();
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
     * 检查联系人是否被允许
     */
    private boolean isContactAllowed(String contactId) {
        if (allowedContacts.isEmpty() || allowedContacts.containsKey("*")) {
            return true;
        }
        return allowedContacts.containsKey(contactId);
    }
}
