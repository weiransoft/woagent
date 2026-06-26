package com.weiransoft.woagent.business.boss.notification;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.business.boss.event.BossCommunicationEvent;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * BOSS 通知分发器
 * 监听 BossCommunicationEvent 并分发到合适的通知渠道
 *
 * v3.0 改进：
 * - 异步事件监听（@Async）
 * - 异常隔离（onErrorContinue）
 * - 免打扰时段检查
 * - 频率限制
 * - 通知去重
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Service
@Profile("!cli")
public class BossNotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(BossNotificationDispatcher.class);

    @Autowired
    private NotificationChannelRegistry registry;

    /**
     * 通知去重缓存（v3.0 新增）
     * 5 分钟内相同内容只发送一次
     */
    private final Cache<String, Instant> deduplicationCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();

    /**
     * 频率限制计数器（v3.0 新增）
     * 记录每个渠道每小时的发送次数
     */
    private final Map<String, AtomicLong> hourlyCounters = new ConcurrentHashMap<>();

    /**
     * 频率限制配置（v3.0 新增）
     */
    private final Map<String, Integer> rateLimits = new HashMap<>() {{
        put("email", 10);      // 邮件：10 条/小时
        put("dingtalk", 20);   // 钉钉：20 条/小时
        put("slack", 20);      // Slack：20 条/小时
        put("websocket", 1000); // WebSocket：1000 条/小时（基本不限制）
    }};

    /**
     * 免打扰时段配置（v3.0 新增）
     */
    private boolean quietHoursEnabled = true;
    private LocalTime quietHoursStart = LocalTime.of(22, 0);
    private LocalTime quietHoursEnd = LocalTime.of(8, 0);
    private ZoneId timezone = ZoneId.of("Asia/Shanghai");

    /**
     * 监听 BOSS 通信事件（v3.0 改进：异步处理）
     *
     * @param event BOSS 通信事件
     */
    @Async
    @EventListener
    public void onBossCommunicationEvent(BossCommunicationEvent event) {
        log.info("收到 BOSS 通信事件: {}", event.getCommunicationType());

        try {
            // 解析事件
            NotificationMessage message = buildNotificationMessage(event);

            // 检查是否在免打扰时段（v3.0 新增）
            if (isInQuietHours() && !isUrgent(message)) {
                log.info("当前处于免打扰时段，跳过非紧急通知: {}", message.getMessageId());
                return;
            }

            // 检查是否重复通知（v3.0 新增）
            if (isDuplicate(message)) {
                log.info("检测到重复通知，跳过: {}", message.getMessageId());
                return;
            }

            // 选择渠道
            List<NotificationChannel> channels = selectChannels(message);

            if (channels.isEmpty()) {
                log.warn("没有可用的通知渠道: {}", message.getMessageId());
                return;
            }

            // 并发发送（v3.0 改进：增加异常隔离）
            Flux.fromIterable(channels)
                    .flatMap(channel -> {
                        // 检查频率限制（v3.0 新增）
                        if (!checkRateLimit(channel.getChannelName())) {
                            log.warn("渠道 {} 超过频率限制，跳过", channel.getChannelName());
                            return Flux.empty();
                        }

                        return channel.send(message);
                    })
                    .onErrorContinue((error, obj) -> {
                        // 单个渠道失败不影响其他渠道（v3.0 改进）
                        log.error("渠道发送失败: {}", obj, error);
                        recordFailure(message.getMessageId(), obj, error);
                    })
                    .subscribe(result -> handleResult(result));

            // 记录到去重缓存
            recordDeduplication(message);

        } catch (Exception e) {
            log.error("处理 BOSS 通信事件失败", e);
        }
    }

    /**
     * 构建通知消息
     *
     * @param event BOSS 通信事件
     * @return 通知消息
     */
    private NotificationMessage buildNotificationMessage(BossCommunicationEvent event) {
        String communicationType = event.getCommunicationType();
        Map<String, Object> data = event.getData();

        // 生成消息 ID
        String messageId = UUID.randomUUID().toString();

        // 根据通信类型确定通知类型和优先级
        NotificationType notificationType;
        AgentMessage.MessagePriority priority;
        String title;
        String content;

        switch (communicationType) {
            case "APPROVAL_REQUEST":
                notificationType = NotificationType.APPROVAL_REQUEST;
                priority = AgentMessage.MessagePriority.HIGH;
                title = "批准请求";
                content = String.valueOf(data.getOrDefault("description", "需要您的批准"));
                break;

            case "QUESTION_ASKED":
                notificationType = NotificationType.QUESTION;
                priority = (AgentMessage.MessagePriority) data.getOrDefault("urgency",
                        AgentMessage.MessagePriority.NORMAL);
                title = "问题询问";
                content = String.valueOf(data.getOrDefault("question", "Agent 需要您的回答"));
                break;

            case "PROGRESS_FEEDBACK":
                notificationType = NotificationType.PROGRESS_FEEDBACK;
                priority = AgentMessage.MessagePriority.LOW;
                title = "进度反馈";
                content = String.valueOf(data.getOrDefault("message", "任务进度更新"));
                break;

            case "EXCEPTION_FEEDBACK":
                notificationType = NotificationType.EXCEPTION_FEEDBACK;
                priority = AgentMessage.MessagePriority.HIGH;
                title = "异常反馈";
                content = String.valueOf(data.getOrDefault("message", "任务执行异常"));
                break;

            case "COMPLETION_FEEDBACK":
                notificationType = NotificationType.COMPLETION_FEEDBACK;
                priority = AgentMessage.MessagePriority.NORMAL;
                title = "完成反馈";
                content = String.valueOf(data.getOrDefault("message", "任务已完成"));
                break;

            default:
                notificationType = NotificationType.DISCOVERY_FEEDBACK;
                priority = AgentMessage.MessagePriority.NORMAL;
                title = "通知";
                content = String.valueOf(data.getOrDefault("message", "新消息"));
        }

        return NotificationMessage.builder()
                .messageId(messageId)
                .title(title)
                .content(content)
                .priority(priority)
                .type(notificationType)
                .data(data)
                .timestamp(Instant.now())
                .agentId(String.valueOf(data.getOrDefault("agentId", "unknown")))
                .taskId(String.valueOf(data.getOrDefault("taskId", "")))
                .build();
    }

    /**
     * 选择通知渠道
     *
     * @param message 通知消息
     * @return 渠道列表
     */
    private List<NotificationChannel> selectChannels(NotificationMessage message) {
        return registry.getAllChannels().stream()
                .filter(NotificationChannel::isEnabled)
                .filter(ch -> message.getPriority().ordinal() >= ch.getMinPriority().ordinal())
                .sorted(Comparator.comparingInt(NotificationChannel::getPriority))
                .toList();
    }

    /**
     * 处理发送结果
     *
     * @param result 发送结果
     */
    private void handleResult(NotificationResult result) {
        if (result.isSuccess()) {
            log.info("通知发送成功: {} -> {} (耗时: {}ms)",
                    result.getMessageId(), result.getChannelName(), result.getDurationMs());
        } else {
            log.error("通知发送失败: {} -> {} (错误: {})",
                    result.getMessageId(), result.getChannelName(), result.getErrorMessage());
        }
    }

    /**
     * 记录发送失败
     *
     * @param messageId 消息 ID
     * @param obj 失败对象
     * @param error 错误信息
     */
    private void recordFailure(String messageId, Object obj, Throwable error) {
        log.error("记录发送失败: messageId={}, obj={}, error={}",
                messageId, obj, error.getMessage());
    }

    /**
     * 检查是否在免打扰时段（v3.0 新增）
     *
     * @return 是否在免打扰时段
     */
    private boolean isInQuietHours() {
        if (!quietHoursEnabled) {
            return false;
        }

        LocalTime now = LocalTime.now(timezone);

        // 跨天情况（如 22:00 - 08:00）
        if (quietHoursStart.isAfter(quietHoursEnd)) {
            return now.isAfter(quietHoursStart) || now.isBefore(quietHoursEnd);
        } else {
            return now.isAfter(quietHoursStart) && now.isBefore(quietHoursEnd);
        }
    }

    /**
     * 检查是否为紧急消息
     *
     * @param message 通知消息
     * @return 是否紧急
     */
    private boolean isUrgent(NotificationMessage message) {
        return message.getPriority() == AgentMessage.MessagePriority.URGENT;
    }

    /**
     * 检查是否重复通知（v3.0 新增）
     *
     * @param message 通知消息
     * @return 是否重复
     */
    private boolean isDuplicate(NotificationMessage message) {
        String key = generateDeduplicationKey(message);
        return deduplicationCache.getIfPresent(key) != null;
    }

    /**
     * 记录到去重缓存（v3.0 新增）
     *
     * @param message 通知消息
     */
    private void recordDeduplication(NotificationMessage message) {
        String key = generateDeduplicationKey(message);
        deduplicationCache.put(key, Instant.now());
    }

    /**
     * 生成去重键
     *
     * @param message 通知消息
     * @return 去重键
     */
    private String generateDeduplicationKey(NotificationMessage message) {
        return message.getType() + ":" + message.getTitle() + ":" + message.getContent();
    }

    /**
     * 检查频率限制（v3.0 新增）
     *
     * @param channelName 渠道名称
     * @return 是否允许发送
     */
    private boolean checkRateLimit(String channelName) {
        Integer limit = rateLimits.get(channelName);
        if (limit == null) {
            return true; // 没有配置限制，允许发送
        }

        AtomicLong counter = hourlyCounters.computeIfAbsent(channelName, k -> new AtomicLong(0));
        long count = counter.incrementAndGet();

        return count <= limit;
    }

    /**
     * 重置频率限制计数器（每小时执行一次）
     */
    @Async
    @org.springframework.scheduling.annotation.Scheduled(cron = "0 0 * * * *")
    public void resetRateLimitCounters() {
        log.info("重置频率限制计数器");
        hourlyCounters.clear();
    }
}
