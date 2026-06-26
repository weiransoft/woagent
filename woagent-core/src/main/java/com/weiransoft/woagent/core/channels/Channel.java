package com.weiransoft.woagent.core.channels;

import com.weiransoft.woagent.core.channels.monitoring.ChannelMonitoringManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

/**
 * 通道
 */
public class Channel {

    private static final Logger logger = LoggerFactory.getLogger(Channel.class);

    private final String channelId;
    private final String name;
    private final String type;
    private final Sinks.Many<ChannelMessage> sink;
    private final Flux<ChannelMessage> messages;
    private boolean closed;
    private ChannelMonitoringManager monitoringManager;

    /**
     * 构造方法
     * @param channelId 通道ID
     * @param name 通道名称
     * @param type 通道类型
     */
    public Channel(String channelId, String name, String type) {
        this.channelId = channelId;
        this.name = name;
        this.type = type;
        this.sink = Sinks.many().multicast().onBackpressureBuffer();
        this.messages = sink.asFlux();
        this.closed = false;
    }

    /**
     * 获取通道ID
     * @return 通道ID
     */
    public String getChannelId() {
        return channelId;
    }

    /**
     * 获取通道名称
     * @return 通道名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取通道类型
     * @return 通道类型
     */
    public String getType() {
        return type;
    }

    /**
     * 设置监控管理器
     * @param monitoringManager 监控管理器
     */
    public void setMonitoringManager(ChannelMonitoringManager monitoringManager) {
        this.monitoringManager = monitoringManager;
    }

    /**
     * 发送消息
     * @param message 消息
     * @return 是否成功
     */
    public boolean send(ChannelMessage message) {
        if (closed) {
            return false;
        }

        long startTime = System.currentTimeMillis();
        try {
            sink.tryEmitNext(message);
            long processingTime = System.currentTimeMillis() - startTime;
            
            // 记录消息发送
            if (monitoringManager != null) {
                monitoringManager.recordMessageSent(channelId, message, processingTime);
            }
            
            return true;
        } catch (Exception e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("发送消息失败: {}", e.getMessage(), e);
            
            // 记录错误
            if (monitoringManager != null) {
                monitoringManager.recordError(channelId, e.getMessage());
            }
            
            return false;
        }
    }

    /**
     * 订阅消息
     * @return 消息流
     */
    public Flux<ChannelMessage> subscribe() {
        return messages.doOnNext(message -> {
            long startTime = System.currentTimeMillis();
            try {
                // 记录消息接收
                if (monitoringManager != null) {
                    long processingTime = System.currentTimeMillis() - startTime;
                    monitoringManager.recordMessageReceived(channelId, message, processingTime);
                }
            } catch (Exception e) {
                long processingTime = System.currentTimeMillis() - startTime;
                logger.error("处理消息失败: {}", e.getMessage(), e);
                
                // 记录错误
                if (monitoringManager != null) {
                    monitoringManager.recordError(channelId, e.getMessage());
                }
            }
        });
    }

    /**
     * 关闭通道
     */
    public void close() {
        if (!closed) {
            closed = true;
            sink.tryEmitComplete();
        }
    }

    /**
     * 是否关闭
     * @return 是否关闭
     */
    public boolean isClosed() {
        return closed;
    }

    /**
     * 发送消息（供适配器使用）
     * @param message 消息
     */
    public void sendMessage(ChannelMessage message) {
        // 默认实现调用父类的send方法，子类可以重写
        send(message);
    }

    /**
     * 接收消息
     * @param message 消息
     */
    public void receiveMessage(ChannelMessage message) {
        // 默认实现为空，子类可以重写
    }

    /**
     * 添加消息监听器
     * @param listener 监听器
     */
    public void addMessageListener(MessageListener listener) {
        // 默认实现为空，子类可以重写
    }

    /**
     * 移除消息监听器
     * @param listener 监听器
     */
    public void removeMessageListener(MessageListener listener) {
        // 默认实现为空，子类可以重写
    }

    /**
     * 连接
     */
    public void connect() {
        // 默认实现为空，子类可以重写
    }

    /**
     * 断开连接
     */
    public void disconnect() {
        // 默认实现为空，子类可以重写
    }

    /**
     * 是否已连接
     * @return 连接状态
     */
    public boolean isConnected() {
        // 默认实现返回false，子类可以重写
        return false;
    }

    /**
     * 消息监听器接口
     */
    public interface MessageListener {
        /**
         * 消息发送回调
         * @param message 消息
         */
        void onMessageSent(ChannelMessage message);

        /**
         * 消息接收回调
         * @param message 消息
         */
        void onMessageReceived(ChannelMessage message);
    }
}
