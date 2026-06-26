package com.weiransoft.woagent.core.channels.adapters;

import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * 控制台通道
 * 用于在控制台中显示和接收消息
 */
public class ConsoleChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(ConsoleChannel.class);

    /**
     * 构造方法
     * @param channelId 通道ID
     * @param name 通道名称
     */
    public ConsoleChannel(String channelId, String name) {
        super(channelId, name, "console");
        logger.info("创建控制台通道: {}", name);
    }

    /**
     * 发送消息到控制台
     * @param message 消息
     * @return 是否成功
     */
    @Override
    public boolean send(ChannelMessage message) {
        if (isClosed()) {
            return false;
        }
        
        // 打印消息到控制台
        logger.info("控制台消息 [{}]: {}", message.getSenderId(), message.getPayload());
        
        // 调用父类方法，将消息发送到订阅者
        return super.send(message);
    }

    /**
     * 从控制台接收消息
     * @param senderId 发送者ID
     * @param content 消息内容
     * @return 消息ID
     */
    public String receiveMessage(String senderId, String content) {
        String messageId = UUID.randomUUID().toString();
        ChannelMessage message = new ChannelMessage(
                messageId,
                getChannelId(),
                senderId,
                "text",
                content
        );
        return send(message) ? messageId : null;
    }
}
