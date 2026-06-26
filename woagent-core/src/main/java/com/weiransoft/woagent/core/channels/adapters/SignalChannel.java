package com.weiransoft.woagent.core.channels.adapters;

import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Signal渠道适配器
 * 用于与Signal平台集成
 */
public class SignalChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(SignalChannel.class);

    private final String phoneNumber;
    private final String signalCliPath;
    private final List<MessageListener> listeners;

    /**
     * 构造方法
     * @param channelId 渠道ID
     * @param name 渠道名称
     * @param phoneNumber Signal电话号码
     * @param signalCliPath Signal CLI工具路径
     */
    public SignalChannel(String channelId, String name, String phoneNumber, String signalCliPath) {
        super(channelId, name, "signal");
        this.phoneNumber = phoneNumber;
        this.signalCliPath = signalCliPath;
        this.listeners = new CopyOnWriteArrayList<>();
    }

    @Override
    public void sendMessage(ChannelMessage message) {
        try {
            // 模拟发送消息到Signal
            logger.info("发送消息到Signal渠道 {}: {}", getName(), message.getContent());
            
            // 实际实现中，这里应该使用Signal CLI发送消息
            // 例如执行命令: signal-cli send -m "message" "recipient"
            
            // 通知监听器
            listeners.forEach(listener -> {
                try {
                    listener.onMessageSent(message);
                } catch (Exception e) {
                    logger.error("通知监听器失败: {}", e.getMessage(), e);
                }
            });
        } catch (Exception e) {
            logger.error("发送消息到Signal失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public void receiveMessage(ChannelMessage message) {
        try {
            logger.info("从Signal渠道 {} 接收消息: {}", getName(), message.getContent());
            
            // 通知监听器
            listeners.forEach(listener -> {
                try {
                    listener.onMessageReceived(message);
                } catch (Exception e) {
                    logger.error("通知监听器失败: {}", e.getMessage(), e);
                }
            });
        } catch (Exception e) {
            logger.error("处理Signal消息失败: {}", e.getMessage(), e);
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
        logger.info("连接到Signal渠道: {}", getName());
        // 实际实现中，这里应该建立与Signal的连接
        // 例如启动Signal CLI守护进程
    }

    @Override
    public void disconnect() {
        logger.info("断开与Signal渠道的连接: {}", getName());
        // 实际实现中，这里应该断开与Signal的连接
        // 例如停止Signal CLI守护进程
    }

    @Override
    public boolean isConnected() {
        // 模拟连接状态
        return true;
    }

    /**
     * 获取Signal电话号码
     * @return 电话号码
     */
    public String getPhoneNumber() {
        return phoneNumber;
    }

    /**
     * 获取Signal CLI工具路径
     * @return CLI工具路径
     */
    public String getSignalCliPath() {
        return signalCliPath;
    }

    @Override
    public String toString() {
        return "SignalChannel{" +
                "channelId='" + getChannelId() + '\'' +
                ", name='" + getName() + '\'' +
                ", phoneNumber='" + phoneNumber + '\'' +
                ", signalCliPath='" + signalCliPath + '\'' +
                '}';
    }
}