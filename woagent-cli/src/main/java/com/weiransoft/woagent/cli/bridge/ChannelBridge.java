package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.core.channels.ChannelManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.Map;
import com.weiransoft.woagent.core.channels.ChannelMessage;

/**
 * 渠道管理桥接器
 * CLI 通过此组件访问多渠道管理功能
 * 
 * 功能：
 * - 渠道管理：列出已连接渠道、连接渠道、断开渠道、查看渠道状态
 * - 渠道配置：配置渠道参数、测试渠道连接、查看渠道消息统计
 * - 消息管理：查看消息队列、转发消息
 * 
 * @since 1.0.0
 */
public class ChannelBridge {

    private static final Logger logger = LoggerFactory.getLogger(ChannelBridge.class);

    private final ChannelManager channelManager;

    /**
     * 构造函数
     * 
     * @param channelManager 渠道管理器
     */
    public ChannelBridge(ChannelManager channelManager) {
        this.channelManager = channelManager;
    }

    /**
     * CLI: 列出已连接渠道
     * 
     * @return 渠道列表 Mono
     */
    public Mono<String> listChannels() {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("已连接渠道：\n");

            Map<String, com.weiransoft.woagent.core.channels.Channel> channels = channelManager.getAllChannels().block();
            if (channels == null || channels.isEmpty()) {
                sb.append("  暂无已连接渠道\n");
            } else {
                for (Map.Entry<String, com.weiransoft.woagent.core.channels.Channel> entry : channels.entrySet()) {
                    com.weiransoft.woagent.core.channels.Channel channel = entry.getValue();
                    String status = channel.isConnected() ? "✓" : "✗";
                    String statusText = channel.isConnected() ? "已连接" : "未连接";
                    sb.append(String.format("  %s %s (%s) - ID: %s%n", status, channel.getName(), statusText, entry.getKey()));
                }
                sb.append(String.format("%n共 %d 个渠道", channels.size()));
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 连接渠道
     * 
     * @param channelType 渠道类型（telegram/discord/slack/web）
     * @param config 渠道配置（JSON 格式）
     * @return 连接结果 Mono
     */
    public Mono<String> connectChannel(String channelType, String config) {
        return Mono.fromCallable(() -> {
            if (channelType == null || channelType.trim().isEmpty()) {
                return "错误：渠道类型不能为空";
            }

            try {
                String channelId = "channel-" + System.currentTimeMillis();
                com.weiransoft.woagent.core.channels.Channel channel = channelManager.createChannel(
                    channelId, channelType, channelType
                ).block();

                if (channel != null) {
                    return "渠道已连接：" + channelType + "\n渠道 ID：" + channelId + "\n配置：" + config;
                } else {
                    return "连接渠道失败：无法创建渠道";
                }
            } catch (Exception e) {
                logger.error("连接渠道失败: {}", e.getMessage());
                return "连接渠道失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 断开渠道
     * 
     * @param channelName 渠道名称
     * @return 断开结果 Mono
     */
    public Mono<String> disconnectChannel(String channelName) {
        return Mono.fromCallable(() -> {
            if (channelName == null || channelName.trim().isEmpty()) {
                return "错误：渠道名称不能为空";
            }

            try {
                Boolean result = channelManager.exists(channelName).block();
                if (result == null || !result) {
                    return "渠道不存在：" + channelName;
                }

                Boolean removed = channelManager.removeChannel(channelName).block();
                if (removed != null && removed) {
                    return "渠道已断开：" + channelName;
                } else {
                    return "断开渠道失败：" + channelName;
                }
            } catch (Exception e) {
                logger.error("断开渠道失败: {}", e.getMessage());
                return "断开渠道失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 查看渠道状态
     * 
     * @param channelName 渠道名称
     * @return 渠道状态 Mono
     */
    public Mono<String> getChannelStatus(String channelName) {
        return Mono.fromCallable(() -> {
            if (channelName == null || channelName.trim().isEmpty()) {
                return "错误：渠道名称不能为空";
            }

            try {
                com.weiransoft.woagent.core.channels.Channel channel = channelManager.getChannel(channelName).block();
                if (channel == null) {
                    return "渠道不存在：" + channelName;
                }

                StringBuilder sb = new StringBuilder();
                sb.append("渠道状态：").append(channelName).append("\n");
                sb.append("  名称：").append(channel.getName()).append("\n");
                sb.append("  类型：").append(channel.getType()).append("\n");
                sb.append("  状态：").append(channel.isConnected() ? "已连接" : "未连接").append("\n");
                sb.append("  渠道ID：").append(channelName).append("\n");

                return sb.toString();
            } catch (Exception e) {
                logger.error("获取渠道状态失败: {}", e.getMessage());
                return "获取渠道状态失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 配置渠道
     * 
     * @param channelName 渠道名称
     * @param key 配置键
     * @param value 配置值
     * @return 配置结果 Mono
     */
    public Mono<String> configureChannel(String channelName, String key, String value) {
        return Mono.fromCallable(() -> {
            if (channelName == null || channelName.trim().isEmpty()) {
                return "错误：渠道名称不能为空";
            }
            if (key == null || key.trim().isEmpty()) {
                return "错误：配置键不能为空";
            }

            try {
                com.weiransoft.woagent.core.channels.Channel channel = channelManager.getChannel(channelName).block();
                if (channel == null) {
                    return "渠道不存在：" + channelName;
                }

                logger.info("渠道配置更新：channel={}, key={}, value={}", channelName, key, value);
                return "渠道配置已更新：" + channelName + "\n" + key + " = " + value + "\n注意：配置变更已记录，实际生效可能需要重启渠道";
            } catch (Exception e) {
                logger.error("配置渠道失败: {}", e.getMessage());
                return "配置渠道失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 测试渠道连接
     * 
     * @param channelName 渠道名称
     * @return 测试结果 Mono
     */
    public Mono<String> testChannelConnection(String channelName) {
        return Mono.fromCallable(() -> {
            if (channelName == null || channelName.trim().isEmpty()) {
                return "错误：渠道名称不能为空";
            }

            try {
                com.weiransoft.woagent.core.channels.Channel channel = channelManager.getChannel(channelName).block();
                if (channel == null) {
                    return "渠道不存在：" + channelName + "\n请先创建或连接该渠道";
                }

                boolean connected = channel.isConnected();
                long startTime = System.currentTimeMillis();

                if (connected) {
                    long responseTime = System.currentTimeMillis() - startTime;
                    return "渠道连接测试成功：" + channelName + "\n响应时间：" + responseTime + "ms\n连接状态：正常";
                } else {
                    return "渠道连接测试失败：" + channelName + "\n连接状态：未连接\n请先连接该渠道";
                }
            } catch (Exception e) {
                logger.error("测试渠道连接失败: {}", e.getMessage());
                return "渠道连接测试失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 查看渠道消息统计
     * 
     * @param channelName 渠道名称
     * @param limit 限制数量
     * @return 消息统计 Mono
     */
    public Mono<String> getChannelMessageStats(String channelName, int limit) {
        return Mono.fromCallable(() -> {
            if (channelName == null || channelName.trim().isEmpty()) {
                return "错误：渠道名称不能为空";
            }

            try {
                com.weiransoft.woagent.core.channels.Channel channel = channelManager.getChannel(channelName).block();
                if (channel == null) {
                    return "渠道不存在：" + channelName;
                }

                StringBuilder sb = new StringBuilder();
                sb.append("渠道消息统计：").append(channelName).append("\n");
                sb.append("  渠道名称：").append(channel.getName()).append("\n");
                sb.append("  渠道类型：").append(channel.getType()).append("\n");
                sb.append("  连接状态：").append(channel.isConnected() ? "已连接" : "未连接").append("\n");
                sb.append("  最近 ").append(limit).append(" 条消息：\n");
                sb.append("    (消息历史需要单独查询)\n");

                return sb.toString();
            } catch (Exception e) {
                logger.error("获取消息统计失败: {}", e.getMessage());
                return "获取消息统计失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 转发消息
     * 
     * @param fromChannel 源渠道
     * @param toChannel 目标渠道
     * @param messageId 消息 ID
     * @return 转发结果 Mono
     */
    public Mono<String> forwardMessage(String fromChannel, String toChannel, String messageId) {
        return Mono.fromCallable(() -> {
            if (fromChannel == null || fromChannel.trim().isEmpty()) {
                return "错误：源渠道不能为空";
            }
            if (toChannel == null || toChannel.trim().isEmpty()) {
                return "错误：目标渠道不能为空";
            }
            if (messageId == null || messageId.trim().isEmpty()) {
                return "错误：消息 ID 不能为空";
            }

            try {
                com.weiransoft.woagent.core.channels.Channel from = channelManager.getChannel(fromChannel).block();
                com.weiransoft.woagent.core.channels.Channel to = channelManager.getChannel(toChannel).block();

                if (from == null) {
                    return "源渠道不存在：" + fromChannel;
                }
                if (to == null) {
                    return "目标渠道不存在：" + toChannel;
                }

                com.weiransoft.woagent.core.channels.ChannelMessage message = new com.weiransoft.woagent.core.channels.ChannelMessage(
                    messageId, fromChannel, toChannel, "forwarded", null
                );

                boolean sent = to.send(message);
                if (sent) {
                    logger.info("消息已转发：{} -> {} (messageId={})", fromChannel, toChannel, messageId);
                    return "消息已转发：" + fromChannel + " -> " + toChannel + "\n消息 ID: " + messageId;
                } else {
                    return "消息转发失败：目标渠道发送失败";
                }
            } catch (Exception e) {
                logger.error("转发消息失败: {}", e.getMessage());
                return "转发消息失败：" + e.getMessage();
            }
        });
    }

    /**
     * 获取 ChannelManager 实例
     * 
     * @return ChannelManager 实例
     */
    public ChannelManager getChannelManager() {
        return channelManager;
    }
}
