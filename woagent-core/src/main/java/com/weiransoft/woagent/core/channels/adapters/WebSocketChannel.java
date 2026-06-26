package com.weiransoft.woagent.core.channels.adapters;

import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * WebSocket通道
 * 用于处理WebSocket连接
 */
public class WebSocketChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketChannel.class);

    /**
     * 构造方法
     * @param channelId 通道ID
     * @param name 通道名称
     */
    public WebSocketChannel(String channelId, String name) {
        super(channelId, name, "websocket");
        logger.info("创建WebSocket通道: {}", name);
    }

    /**
     * 发送消息到WebSocket通道
     * @param message 消息
     * @return 是否成功
     */
    @Override
    public boolean send(ChannelMessage message) {
        if (isClosed()) {
            return false;
        }
        
        // 记录WebSocket消息
        logger.info("WebSocket消息 [{}]: {}", message.getSenderId(), message.getPayload());
        
        // 调用父类方法，将消息发送到订阅者
        return super.send(message);
    }

    /**
     * 从WebSocket接收消息
     * @param senderId 发送者ID
     * @param content 消息内容
     * @return 消息ID
     */
    public String receiveWebSocketMessage(String senderId, Object content) {
        String messageId = UUID.randomUUID().toString();
        ChannelMessage message = new ChannelMessage(
                messageId,
                getChannelId(),
                senderId,
                "websocket",
                content
        );
        return send(message) ? messageId : null;
    }
}
