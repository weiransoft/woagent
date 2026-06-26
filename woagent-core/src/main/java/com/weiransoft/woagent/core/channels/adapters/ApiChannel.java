package com.weiransoft.woagent.core.channels.adapters;

import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * API通道
 * 用于处理HTTP API请求
 */
public class ApiChannel extends Channel {

    private static final Logger logger = LoggerFactory.getLogger(ApiChannel.class);

    /**
     * 构造方法
     * @param channelId 通道ID
     * @param name 通道名称
     */
    public ApiChannel(String channelId, String name) {
        super(channelId, name, "api");
        logger.info("创建API通道: {}", name);
    }

    /**
     * 发送消息到API通道
     * @param message 消息
     * @return 是否成功
     */
    @Override
    public boolean send(ChannelMessage message) {
        if (isClosed()) {
            return false;
        }
        
        // 记录API消息
        logger.info("API消息 [{}]: {}", message.getSenderId(), message.getPayload());
        
        // 调用父类方法，将消息发送到订阅者
        return super.send(message);
    }

    /**
     * 从API接收消息
     * @param senderId 发送者ID
     * @param content 消息内容
     * @return 消息ID
     */
    public String receiveApiMessage(String senderId, Object content) {
        String messageId = UUID.randomUUID().toString();
        ChannelMessage message = new ChannelMessage(
                messageId,
                getChannelId(),
                senderId,
                "api",
                content
        );
        return send(message) ? messageId : null;
    }
}
