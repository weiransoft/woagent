package com.weiransoft.woagent.business.boss.notification;

import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 通知渠道注册表
 * 管理所有通知渠道实例的生命周期
 *
 * v3.0 改进：
 * - 增加渠道健康检查（定期检查）
 * - 增加健康状态记录
 * - 线程安全设计
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Component
@Profile("!cli")
public class NotificationChannelRegistry {

    private static final Logger log = LoggerFactory.getLogger(NotificationChannelRegistry.class);

    /**
     * 渠道实例存储（线程安全）
     */
    private final Map<String, NotificationChannel> channels = new ConcurrentHashMap<>();

    /**
     * 渠道健康状态存储（v3.0 新增）
     */
    private final Map<String, ChannelHealth> healthStatus = new ConcurrentHashMap<>();

    /**
     * 注册渠道
     *
     * @param channel 渠道实例
     */
    public void registerChannel(NotificationChannel channel) {
        if (channel == null) {
            throw new IllegalArgumentException("Channel cannot be null");
        }

        String channelName = channel.getChannelName();
        if (channelName == null || channelName.trim().isEmpty()) {
            throw new IllegalArgumentException("Channel name cannot be empty");
        }

        channels.put(channelName, channel);
        log.info("注册通知渠道: {} (优先级: {}, 最小级别: {})",
                channelName, channel.getPriority(), channel.getMinPriority());

        // 初始化健康状态
        healthStatus.put(channelName, new ChannelHealth(true, Instant.now()));
    }

    /**
     * 注销渠道
     *
     * @param channelName 渠道名称
     */
    public void unregisterChannel(String channelName) {
        NotificationChannel removed = channels.remove(channelName);
        healthStatus.remove(channelName);

        if (removed != null) {
            log.info("注销通知渠道: {}", channelName);
        }
    }

    /**
     * 根据名称获取渠道
     *
     * @param channelName 渠道名称
     * @return 渠道实例（可能为 null）
     */
    public NotificationChannel getChannel(String channelName) {
        return channels.get(channelName);
    }

    /**
     * 获取所有渠道
     *
     * @return 所有渠道列表
     */
    public List<NotificationChannel> getAllChannels() {
        return new ArrayList<>(channels.values());
    }

    /**
     * 获取所有启用的渠道
     *
     * @return 启用的渠道列表
     */
    public List<NotificationChannel> getEnabledChannels() {
        return channels.values().stream()
                .filter(NotificationChannel::isEnabled)
                .collect(Collectors.toList());
    }

    /**
     * 根据优先级过滤渠道
     *
     * @param minPriority 最小优先级
     * @return 符合条件的渠道列表
     */
    public List<NotificationChannel> getChannelsByPriority(AgentMessage.MessagePriority minPriority) {
        return channels.values().stream()
                .filter(NotificationChannel::isEnabled)
                .filter(ch -> minPriority.ordinal() >= ch.getMinPriority().ordinal())
                .sorted(Comparator.comparingInt(NotificationChannel::getPriority))
                .collect(Collectors.toList());
    }

    /**
     * 获取渠道数量
     *
     * @return 渠道数量
     */
    public int getChannelCount() {
        return channels.size();
    }

    /**
     * 获取启用的渠道数量
     *
     * @return 启用的渠道数量
     */
    public int getEnabledChannelCount() {
        return (int) channels.values().stream()
                .filter(NotificationChannel::isEnabled)
                .count();
    }

    /**
     * 检查渠道是否存在
     *
     * @param channelName 渠道名称
     * @return 是否存在
     */
    public boolean hasChannel(String channelName) {
        return channels.containsKey(channelName);
    }

    /**
     * 获取渠道健康状态（v3.0 新增）
     *
     * @param channelName 渠道名称
     * @return 健康状态
     */
    public ChannelHealth getChannelHealth(String channelName) {
        return healthStatus.get(channelName);
    }

    /**
     * 获取所有渠道健康状态（v3.0 新增）
     *
     * @return 健康状态映射
     */
    public Map<String, ChannelHealth> getAllChannelHealth() {
        return new HashMap<>(healthStatus);
    }

    /**
     * 定期健康检查（v3.0 新增）
     * 每分钟检查一次所有渠道的健康状态
     */
    @Scheduled(fixedRate = 60000)
    public void performHealthCheck() {
        log.debug("开始渠道健康检查...");

        channels.forEach((name, channel) -> {
            try {
                boolean healthy = channel.healthCheck();
                healthStatus.put(name, new ChannelHealth(healthy, Instant.now()));

                if (!healthy) {
                    log.warn("渠道健康检查失败: {}", name);
                }
            } catch (Exception e) {
                log.error("渠道健康检查异常: {}", name, e);
                healthStatus.put(name, new ChannelHealth(false, Instant.now()));
            }
        });

        log.debug("渠道健康检查完成，总数: {}, 健康: {}",
                channels.size(),
                healthStatus.values().stream().filter(ChannelHealth::isHealthy).count());
    }

    /**
     * 渠道健康状态记录（v3.0 新增）
     */
    public static class ChannelHealth {
        private final boolean healthy;
        private final Instant lastCheckTime;

        public ChannelHealth(boolean healthy, Instant lastCheckTime) {
            this.healthy = healthy;
            this.lastCheckTime = lastCheckTime;
        }

        public boolean isHealthy() {
            return healthy;
        }

        public Instant getLastCheckTime() {
            return lastCheckTime;
        }

        @Override
        public String toString() {
            return "ChannelHealth{" +
                    "healthy=" + healthy +
                    ", lastCheckTime=" + lastCheckTime +
                    '}';
        }
    }
}
