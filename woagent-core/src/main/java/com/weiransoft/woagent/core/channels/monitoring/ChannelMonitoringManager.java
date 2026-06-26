package com.weiransoft.woagent.core.channels.monitoring;

import com.weiransoft.woagent.core.channels.Channel;
import com.weiransoft.woagent.core.channels.ChannelMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 通道监控管理器
 * 管理所有通道的监控器，提供监控数据收集和报告功能
 */
public class ChannelMonitoringManager {

    private static final Logger logger = LoggerFactory.getLogger(ChannelMonitoringManager.class);

    private final Map<String, ChannelMonitor> channelMonitors;
    private final ScheduledExecutorService scheduler;

    /**
     * 构造方法
     */
    public ChannelMonitoringManager() {
        this.channelMonitors = new ConcurrentHashMap<>();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        startMonitoringTasks();
        logger.info("通道监控管理器初始化完成");
    }

    /**
     * 为通道创建监控器
     * @param channel 通道
     * @return 监控器
     */
    public ChannelMonitor createMonitor(Channel channel) {
        ChannelMonitor monitor = new ChannelMonitor(channel);
        channelMonitors.put(channel.getChannelId(), monitor);
        logger.info("为通道 {} 创建监控器", channel.getChannelId());
        return monitor;
    }

    /**
     * 获取通道监控器
     * @param channelId 通道ID
     * @return 监控器
     */
    public Mono<ChannelMonitor> getMonitor(String channelId) {
        ChannelMonitor monitor = channelMonitors.get(channelId);
        return monitor != null ? Mono.just(monitor) : Mono.empty();
    }

    /**
     * 移除通道监控器
     * @param channelId 通道ID
     * @return 是否成功
     */
    public Mono<Boolean> removeMonitor(String channelId) {
        ChannelMonitor removed = channelMonitors.remove(channelId);
        if (removed != null) {
            logger.info("移除通道 {} 的监控器", channelId);
        }
        return Mono.just(removed != null);
    }

    /**
     * 记录消息发送
     * @param channelId 通道ID
     * @param message 消息
     * @param processingTime 处理时间（毫秒）
     */
    public void recordMessageSent(String channelId, ChannelMessage message, long processingTime) {
        ChannelMonitor monitor = channelMonitors.get(channelId);
        if (monitor != null) {
            monitor.recordMessageSent(message, processingTime);
        }
    }

    /**
     * 记录消息接收
     * @param channelId 通道ID
     * @param message 消息
     * @param processingTime 处理时间（毫秒）
     */
    public void recordMessageReceived(String channelId, ChannelMessage message, long processingTime) {
        ChannelMonitor monitor = channelMonitors.get(channelId);
        if (monitor != null) {
            monitor.recordMessageReceived(message, processingTime);
        }
    }

    /**
     * 记录错误
     * @param channelId 通道ID
     * @param error 错误信息
     */
    public void recordError(String channelId, String error) {
        ChannelMonitor monitor = channelMonitors.get(channelId);
        if (monitor != null) {
            monitor.recordError(error);
        }
    }

    /**
     * 获取所有通道的监控报告
     * @return 监控报告映射
     */
    public Mono<Map<String, ChannelMonitor.ChannelMonitoringReport>> getAllMonitoringReports() {
        Map<String, ChannelMonitor.ChannelMonitoringReport> reports = new ConcurrentHashMap<>();
        channelMonitors.forEach((channelId, monitor) -> {
            reports.put(channelId, monitor.getMonitoringReport());
        });
        return Mono.just(reports);
    }

    /**
     * 获取通道的监控报告
     * @param channelId 通道ID
     * @return 监控报告
     */
    public Mono<ChannelMonitor.ChannelMonitoringReport> getMonitoringReport(String channelId) {
        ChannelMonitor monitor = channelMonitors.get(channelId);
        return monitor != null ? Mono.just(monitor.getMonitoringReport()) : Mono.empty();
    }

    /**
     * 启动监控任务
     */
    private void startMonitoringTasks() {
        // 每5秒更新消息速率
        scheduler.scheduleAtFixedRate(this::updateMessageRates, 5, 5, TimeUnit.SECONDS);

        // 每30秒检查通道活跃状态
        scheduler.scheduleAtFixedRate(this::checkChannelActivity, 30, 30, TimeUnit.SECONDS);

        // 每1分钟记录监控数据
        scheduler.scheduleAtFixedRate(this::logMonitoringData, 60, 60, TimeUnit.SECONDS);
    }

    /**
     * 更新消息速率
     */
    private void updateMessageRates() {
        // 简化实现：计算最近5秒的消息速率
        // 实际应用中可以使用更复杂的算法
        channelMonitors.forEach((channelId, monitor) -> {
            long totalMessages = monitor.getTotalMessagesSent() + monitor.getTotalMessagesReceived();
            // 这里只是示例，实际应该计算时间窗口内的速率
            monitor.setMessageRate(totalMessages / 5);
        });
    }

    /**
     * 检查通道活跃状态
     */
    private void checkChannelActivity() {
        long currentTime = System.currentTimeMillis();
        channelMonitors.forEach((channelId, monitor) -> {
            long lastActivity = monitor.getLastActivityTimestamp();
            if (currentTime - lastActivity > 300000) { // 5分钟无活动
                monitor.setActive(false);
                logger.warn("通道 {} 已变为非活跃状态", channelId);
            }
        });
    }

    /**
     * 记录监控数据
     */
    private void logMonitoringData() {
        channelMonitors.forEach((channelId, monitor) -> {
            ChannelMonitor.ChannelMonitoringReport report = monitor.getMonitoringReport();
            if (report.isActive()) {
                logger.info("通道监控数据: {}", report);
            }
        });
    }

    /**
     * 关闭监控管理器
     */
    public void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        logger.info("通道监控管理器已关闭");
    }
}
