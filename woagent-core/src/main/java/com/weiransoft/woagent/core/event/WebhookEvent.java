package com.weiransoft.woagent.core.event;

import java.util.Map;

/**
 * Webhook 事件
 */
public class WebhookEvent extends BaseEvent {

    /**
     * Webhook 事件类型
     */
    public static final String TYPE_WEBHOOK_RECEIVED = "webhook.received";

    private final String webhookId;
    private final String payload;
    private final Map<String, String> headers;

    /**
     * 构造方法
     * @param source 事件源
     * @param webhookId Webhook ID
     * @param payload 事件载荷
     * @param headers 请求头
     */
    public WebhookEvent(String source, String webhookId, String payload, Map<String, String> headers) {
        super(TYPE_WEBHOOK_RECEIVED, source);
        this.webhookId = webhookId;
        this.payload = payload;
        this.headers = headers;
    }

    /**
     * 获取 Webhook ID
     * @return Webhook ID
     */
    public String getWebhookId() {
        return webhookId;
    }

    /**
     * 获取事件载荷
     * @return 事件载荷
     */
    public String getPayload() {
        return payload;
    }

    /**
     * 获取请求头
     * @return 请求头
     */
    public Map<String, String> getHeaders() {
        return headers;
    }
}
