package com.weiransoft.woagent.core.channels;

import com.weiransoft.woagent.core.channels.adapters.ApiChannel;
import com.weiransoft.woagent.core.channels.adapters.ConsoleChannel;
import com.weiransoft.woagent.core.channels.adapters.DiscordChannel;
import com.weiransoft.woagent.core.channels.adapters.WebSocketChannel;
import com.weiransoft.woagent.core.channels.adapters.WhatsAppChannel;
import com.weiransoft.woagent.core.channels.error.ChannelErrorHandler;
import com.weiransoft.woagent.core.channels.monitoring.ChannelMonitoringManager;
import com.weiransoft.woagent.core.channels.ratelimit.ChannelRateLimiter;
import com.weiransoft.woagent.core.channels.security.ChannelSecurityAuditor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 通道管理器
 */
@Component
public class ChannelManager {

    private static final Logger logger = LoggerFactory.getLogger(ChannelManager.class);

    private final Map<String, Channel> channels;
    private final ChannelMonitoringManager monitoringManager;
    private final ChannelRateLimiter rateLimiter;
    private final ChannelErrorHandler errorHandler;
    private final ChannelSecurityAuditor securityAuditor;

    /**
     * 构造方法
     */
    public ChannelManager() {
        this.channels = new ConcurrentHashMap<>();
        this.monitoringManager = new ChannelMonitoringManager();
        this.rateLimiter = new ChannelRateLimiter();
        this.errorHandler = new ChannelErrorHandler();
        this.securityAuditor = new ChannelSecurityAuditor();
    }

    /**
     * 创建通道
     * @param channelId 通道ID
     * @param name 通道名称
     * @param type 通道类型
     * @return 通道
     */
    public Mono<Channel> createChannel(String channelId, String name, String type) {
        try {
            Channel channel;
            switch (type.toLowerCase()) {
                case "console":
                    channel = new ConsoleChannel(channelId, name);
                    break;
                case "api":
                    channel = new ApiChannel(channelId, name);
                    break;
                case "websocket":
                    channel = new WebSocketChannel(channelId, name);
                    break;
                case "discord":
                    channel = new DiscordChannel(channelId, "", new java.util.HashMap<>());
                    break;
                case "whatsapp":
                    channel = new WhatsAppChannel(channelId, "", "", new java.util.HashMap<>());
                    break;
                default:
                    channel = new Channel(channelId, name, type);
            }
            // 设置监控管理器
            channel.setMonitoringManager(monitoringManager);
            channels.put(channelId, channel);
            // 为通道创建监控器
            monitoringManager.createMonitor(channel);
            // 为通道创建限流器
            rateLimiter.createRateLimiter(channelId);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("name", name);
            details.put("type", type);
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建通道", "system", details, true);

            return Mono.just(channel);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "创建通道失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建通道", "system", details, false);

            return Mono.error(e);
        }
    }

    /**
     * 创建控制台通道
     * @param channelId 通道ID
     * @param name 通道名称
     * @return 控制台通道
     */
    public Mono<ConsoleChannel> createConsoleChannel(String channelId, String name) {
        try {
            ConsoleChannel channel = new ConsoleChannel(channelId, name);
            // 设置监控管理器
            channel.setMonitoringManager(monitoringManager);
            channels.put(channelId, channel);
            // 为通道创建监控器
            monitoringManager.createMonitor(channel);
            // 为通道创建限流器
            rateLimiter.createRateLimiter(channelId);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("name", name);
            details.put("type", "console");
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建控制台通道", "system", details, true);

            return Mono.just(channel);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "创建控制台通道失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建控制台通道", "system", details, false);

            return Mono.error(e);
        }
    }

    /**
     * 创建API通道
     * @param channelId 通道ID
     * @param name 通道名称
     * @return API通道
     */
    public Mono<ApiChannel> createApiChannel(String channelId, String name) {
        try {
            ApiChannel channel = new ApiChannel(channelId, name);
            // 设置监控管理器
            channel.setMonitoringManager(monitoringManager);
            channels.put(channelId, channel);
            // 为通道创建监控器
            monitoringManager.createMonitor(channel);
            // 为通道创建限流器
            rateLimiter.createRateLimiter(channelId);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("name", name);
            details.put("type", "api");
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建API通道", "system", details, true);

            return Mono.just(channel);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "创建API通道失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建API通道", "system", details, false);

            return Mono.error(e);
        }
    }

    /**
     * 创建WebSocket通道
     * @param channelId 通道ID
     * @param name 通道名称
     * @return WebSocket通道
     */
    public Mono<WebSocketChannel> createWebSocketChannel(String channelId, String name) {
        try {
            WebSocketChannel channel = new WebSocketChannel(channelId, name);
            // 设置监控管理器
            channel.setMonitoringManager(monitoringManager);
            channels.put(channelId, channel);
            // 为通道创建监控器
            monitoringManager.createMonitor(channel);
            // 为通道创建限流器
            rateLimiter.createRateLimiter(channelId);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("name", name);
            details.put("type", "websocket");
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建WebSocket通道", "system", details, true);

            return Mono.just(channel);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "创建WebSocket通道失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建WebSocket通道", "system", details, false);

            return Mono.error(e);
        }
    }

    /**
     * 创建Discord通道
     * @param channelId 通道ID
     * @param name 通道名称
     * @param botToken Discord机器人令牌
     * @param allowedGuilds 允许的服务器ID列表
     * @return Discord通道
     */
    public Mono<DiscordChannel> createDiscordChannel(String channelId, String name, String botToken, Map<String, String> allowedGuilds) {
        try {
            DiscordChannel channel = new DiscordChannel(channelId, botToken, allowedGuilds);
            // 设置监控管理器
            channel.setMonitoringManager(monitoringManager);
            channels.put(channelId, channel);
            // 为通道创建监控器
            monitoringManager.createMonitor(channel);
            // 为通道创建限流器
            rateLimiter.createRateLimiter(channelId);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("name", name);
            details.put("type", "discord");
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建Discord通道", "system", details, true);

            return Mono.just(channel);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "创建Discord通道失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建Discord通道", "system", details, false);

            return Mono.error(e);
        }
    }

    /**
     * 创建WhatsApp通道
     * @param channelId 通道ID
     * @param name 通道名称
     * @param phoneNumberId WhatsApp电话号码ID
     * @param accessToken Facebook Graph API访问令牌
     * @param allowedContacts 允许的联系人列表
     * @return WhatsApp通道
     */
    public Mono<WhatsAppChannel> createWhatsAppChannel(String channelId, String name, String phoneNumberId, String accessToken, Map<String, String> allowedContacts) {
        try {
            WhatsAppChannel channel = new WhatsAppChannel(channelId, phoneNumberId, accessToken, allowedContacts);
            // 设置监控管理器
            channel.setMonitoringManager(monitoringManager);
            channels.put(channelId, channel);
            // 为通道创建监控器
            monitoringManager.createMonitor(channel);
            // 为通道创建限流器
            rateLimiter.createRateLimiter(channelId);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("name", name);
            details.put("type", "whatsapp");
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建WhatsApp通道", "system", details, true);

            return Mono.just(channel);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "创建WhatsApp通道失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_CREATION,
                    "创建WhatsApp通道", "system", details, false);

            return Mono.error(e);
        }
    }

    /**
     * 获取通道
     * @param channelId 通道ID
     * @return 通道
     */
    public Mono<Channel> getChannel(String channelId) {
        Channel channel = channels.get(channelId);
        if (channel == null) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR, 
                    "通道不存在", null);

            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "获取通道", "system", null, false);
        } else {
            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "获取通道", "system", null, true);
        }
        return Mono.justOrEmpty(channel);
    }

    /**
     * 获取控制台通道
     * @param channelId 通道ID
     * @return 控制台通道
     */
    public Mono<ConsoleChannel> getConsoleChannel(String channelId) {
        Channel channel = channels.get(channelId);
        if (channel == null) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR, 
                    "通道不存在", null);

            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "获取控制台通道", "system", null, false);

            return Mono.empty();
        }

        boolean success = channel instanceof ConsoleChannel;
        // 记录审计事件
        securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                "获取控制台通道", "system", null, success);

        return success ? Mono.just((ConsoleChannel) channel) : Mono.empty();
    }

    /**
     * 获取API通道
     * @param channelId 通道ID
     * @return API通道
     */
    public Mono<ApiChannel> getApiChannel(String channelId) {
        Channel channel = channels.get(channelId);
        if (channel == null) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR, 
                    "通道不存在", null);

            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "获取API通道", "system", null, false);

            return Mono.empty();
        }

        boolean success = channel instanceof ApiChannel;
        // 记录审计事件
        securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                "获取API通道", "system", null, success);

        return success ? Mono.just((ApiChannel) channel) : Mono.empty();
    }

    /**
     * 获取WebSocket通道
     * @param channelId 通道ID
     * @return WebSocket通道
     */
    public Mono<WebSocketChannel> getWebSocketChannel(String channelId) {
        Channel channel = channels.get(channelId);
        if (channel == null) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR, 
                    "通道不存在", null);

            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "获取WebSocket通道", "system", null, false);

            return Mono.empty();
        }

        boolean success = channel instanceof WebSocketChannel;
        // 记录审计事件
        securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                "获取WebSocket通道", "system", null, success);

        return success ? Mono.just((WebSocketChannel) channel) : Mono.empty();
    }

    /**
     * 获取Discord通道
     * @param channelId 通道ID
     * @return Discord通道
     */
    public Mono<DiscordChannel> getDiscordChannel(String channelId) {
        Channel channel = channels.get(channelId);
        if (channel == null) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR, 
                    "通道不存在", null);

            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "获取Discord通道", "system", null, false);

            return Mono.empty();
        }

        boolean success = channel instanceof DiscordChannel;
        // 记录审计事件
        securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                "获取Discord通道", "system", null, success);

        return success ? Mono.just((DiscordChannel) channel) : Mono.empty();
    }

    /**
     * 获取WhatsApp通道
     * @param channelId 通道ID
     * @return WhatsApp通道
     */
    public Mono<WhatsAppChannel> getWhatsAppChannel(String channelId) {
        Channel channel = channels.get(channelId);
        if (channel == null) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR, 
                    "通道不存在", null);

            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "获取WhatsApp通道", "system", null, false);

            return Mono.empty();
        }

        boolean success = channel instanceof WhatsAppChannel;
        // 记录审计事件
        securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                "获取WhatsApp通道", "system", null, success);

        return success ? Mono.just((WhatsAppChannel) channel) : Mono.empty();
    }

    /**
     * 检查消息是否允许通过（限流控制）
     * @param channelId 通道ID
     * @return 是否允许
     */
    public boolean allowMessage(String channelId) {
        boolean allowed = rateLimiter.allowMessage(channelId);
        if (!allowed) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.RATE_LIMIT_ERROR, 
                    "消息被限流", null);

            // 记录审计事件
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.RATE_LIMIT,
                    "消息限流", "system", null, false);
        }
        return allowed;
    }

    /**
     * 发送消息（带限流控制）
     * @param channelId 通道ID
     * @param message 消息
     * @return 是否成功
     */
    public boolean sendMessage(String channelId, ChannelMessage message) {
        try {
            // 检查限流
            if (!allowMessage(channelId)) {
                logger.warn("通道 {} 消息被限流", channelId);
                return false;
            }

            Channel channel = channels.get(channelId);
            if (channel == null) {
                logger.error("通道 {} 不存在", channelId);
                errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR, 
                        "通道不存在", null);

                // 记录审计事件
                securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.MESSAGE_SEND,
                        "发送消息", message.getSenderId(), null, false);

                return false;
            }

            boolean success = channel.send(message);
            if (success) {
                // 记录错误恢复成功
                errorHandler.recordRecoverySuccess(channelId, ChannelErrorHandler.ChannelErrorType.CONNECTION_ERROR);

                // 记录审计事件
                Map<String, Object> details = new HashMap<>();
                details.put("messageId", message.getMessageId());
                details.put("messageType", message.getMessageType());
                securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.MESSAGE_SEND,
                        "发送消息", message.getSenderId(), details, true);
            } else {
                // 记录审计事件
                Map<String, Object> details = new HashMap<>();
                details.put("messageId", message.getMessageId());
                details.put("messageType", message.getMessageType());
                securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.MESSAGE_SEND,
                        "发送消息", message.getSenderId(), details, false);
            }
            return success;
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "发送消息失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.ERROR,
                    "发送消息", "system", details, false);

            return false;
        }
    }

    /**
     * 设置通道速率
     * @param channelId 通道ID
     * @param rate 速率（每秒消息数）
     */
    public void setChannelRate(String channelId, long rate) {
        try {
            rateLimiter.setRate(channelId, rate);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("rate", rate);
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "设置通道速率", "system", details, true);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "设置通道速率失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("rate", rate);
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.ERROR,
                    "设置通道速率", "system", details, false);
        }
    }

    /**
     * 设置通道突发量
     * @param channelId 通道ID
     * @param burst 突发量
     */
    public void setChannelBurst(String channelId, long burst) {
        try {
            rateLimiter.setBurst(channelId, burst);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("burst", burst);
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "设置通道突发量", "system", details, true);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "设置通道突发量失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("burst", burst);
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.ERROR,
                    "设置通道突发量", "system", details, false);
        }
    }

    /**
     * 删除通道
     * @param channelId 通道ID
     * @return 是否成功
     */
    public Mono<Boolean> removeChannel(String channelId) {
        try {
            Channel channel = channels.remove(channelId);
            if (channel != null) {
                channel.close();
                // 移除通道监控器
                monitoringManager.removeMonitor(channelId).subscribe();
                // 移除通道限流器
                rateLimiter.removeRateLimiter(channelId);
                // 清理错误统计
                errorHandler.clearErrorStats(channelId);
                // 清理审计事件
                securityAuditor.clearAuditEvents(channelId);

                // 记录审计事件
                securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_DELETION,
                        "删除通道", "system", null, true);
            } else {
                // 记录审计事件
                securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.CHANNEL_DELETION,
                        "删除通道", "system", null, false);
            }
            return Mono.just(true);
        } catch (Exception e) {
            errorHandler.handleError(channelId, ChannelErrorHandler.ChannelErrorType.SYSTEM_ERROR, 
                    "删除通道失败: " + e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.ERROR,
                    "删除通道", "system", details, false);

            return Mono.just(false);
        }
    }

    /**
     * 获取所有通道
     * @return 通道映射
     */
    public Mono<Map<String, Channel>> getAllChannels() {
        // 记录审计事件
        securityAuditor.audit("system", ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                "获取所有通道", "system", null, true);

        return Mono.just(channels);
    }

    /**
     * 检查通道是否存在
     * @param channelId 通道ID
     * @return 是否存在
     */
    public Mono<Boolean> exists(String channelId) {
        boolean exists = channels.containsKey(channelId);

        // 记录审计事件
        securityAuditor.audit(channelId, ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                "检查通道是否存在", "system", null, true);

        return Mono.just(exists);
    }

    /**
     * 清理所有通道
     * @return 是否成功
     */
    public Mono<Boolean> clearAll() {
        try {
            channels.values().forEach(Channel::close);
            // 移除所有通道监控器
            channels.keySet().forEach(channelId -> monitoringManager.removeMonitor(channelId).subscribe());
            // 移除所有通道限流器
            channels.keySet().forEach(rateLimiter::removeRateLimiter);
            // 清理所有错误统计
            channels.keySet().forEach(errorHandler::clearErrorStats);
            // 清理所有审计事件
            securityAuditor.clearAllAuditEvents();
            channels.clear();

            // 记录审计事件
            securityAuditor.audit("system", ChannelSecurityAuditor.AuditEventType.AUTHORIZATION,
                    "清理所有通道", "system", null, true);

            return Mono.just(true);
        } catch (Exception e) {
            logger.error("清理所有通道失败: {}", e.getMessage(), e);

            // 记录审计事件
            Map<String, Object> details = new HashMap<>();
            details.put("error", e.getMessage());
            securityAuditor.audit("system", ChannelSecurityAuditor.AuditEventType.ERROR,
                    "清理所有通道", "system", details, false);

            return Mono.just(false);
        }
    }

    /**
     * 获取监控管理器
     * @return 监控管理器
     */
    public ChannelMonitoringManager getMonitoringManager() {
        return monitoringManager;
    }

    /**
     * 获取限流器
     * @return 限流器
     */
    public ChannelRateLimiter getRateLimiter() {
        return rateLimiter;
    }

    /**
     * 获取错误处理器
     * @return 错误处理器
     */
    public ChannelErrorHandler getErrorHandler() {
        return errorHandler;
    }

    /**
     * 获取安全审计器
     * @return 安全审计器
     */
    public ChannelSecurityAuditor getSecurityAuditor() {
        return securityAuditor;
    }
}
