package com.weiransoft.woagent.core.channels.adapters;

import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Slack渠道适配器
 * 用于与Slack平台集成
 */
public class SlackChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(SlackChannel.class);

    private final String webhookUrl;
    private final List<MessageListener> listeners;

    /**
     * 构造方法
     * @param channelId 渠道ID
     * @param name 渠道名称
     * @param webhookUrl Slack webhook URL
     */
    public SlackChannel(String channelId, String name, String webhookUrl) {
        super(channelId, name, "slack");
        this.webhookUrl = webhookUrl;
        this.listeners = new CopyOnWriteArrayList<>();
    }

    @Override
    public void sendMessage(ChannelMessage message) {
        try {
            // 模拟发送消息到Slack
            logger.info("发送消息到Slack渠道 {}: {}", getName(), message.getContent());
            
            // 实际实现中，这里应该使用Slack API发送消息
            // 例如使用OkHttpClient发送POST请求到webhook URL
            
            // 通知监听器
            listeners.forEach(listener -> {
                try {
                    listener.onMessageSent(message);
                } catch (Exception e) {
                    logger.error("通知监听器失败: {}", e.getMessage(), e);
                }
            });
        } catch (Exception e) {
            logger.error("发送消息到Slack失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public void receiveMessage(ChannelMessage message) {
        try {
            logger.info("从Slack渠道 {} 接收消息: {}", getName(), message.getContent());
            
            // 通知监听器
            listeners.forEach(listener -> {
                try {
                    listener.onMessageReceived(message);
                } catch (Exception e) {
                    logger.error("通知监听器失败: {}", e.getMessage(), e);
                }
            });
        } catch (Exception e) {
            logger.error("处理Slack消息失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public void addMessageListener(MessageListener listener) {
        listeners.add(listener);
    }

    @Override
    public void removeMessageListener(MessageListener listener) {
        listeners.remove(listener);
    }

    @Override
    public void connect() {
        logger.info("连接到Slack渠道: {}", getName());
        // 实际实现中，这里应该建立与Slack的连接
    }

    @Override
    public void disconnect() {
        logger.info("断开与Slack渠道的连接: {}", getName());
        // 实际实现中，这里应该断开与Slack的连接
    }

    @Override
    public boolean isConnected() {
        // 模拟连接状态
        return true;
    }

    /**
     * 获取Slack webhook URL
     * @return webhook URL
     */
    public String getWebhookUrl() {
        return webhookUrl;
    }

    @Override
    public String toString() {
        return "SlackChannel{" +
                "channelId='" + getChannelId() + '\'' +
                ", name='" + getName() + '\'' +
                ", webhookUrl='" + webhookUrl + '\'' +
                '}';
    }
}