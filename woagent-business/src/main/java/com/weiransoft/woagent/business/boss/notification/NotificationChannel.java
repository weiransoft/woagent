package com.weiransoft.woagent.business.boss.notification;

import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import reactor.core.publisher.Mono;

/**
 * 通知渠道接口
 * 定义所有通知渠道的统一接口
 *
 * v3.0 改进：
 * - 统一使用 NotificationMessage 模型
 * - 返回 Mono<NotificationResult> 支持响应式编程
 * - 增加优先级和最小通知级别配置
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
public interface NotificationChannel {

    /**
     * 发送通知
     *
     * @param message 通知消息
     * @return 发送结果（响应式）
     */
    Mono<NotificationResult> send(NotificationMessage message);

    /**
     * 获取渠道名称
     *
     * @return 渠道名称（如 "websocket", "email", "dingtalk"）
     */
    String getChannelName();

    /**
     * 检查渠道是否启用
     *
     * @return 是否启用
     */
    boolean isEnabled();

    /**
     * 获取渠道优先级（数字越小优先级越高）
     *
     * @return 优先级（1-10）
     */
    int getPriority();

    /**
     * 获取最小通知优先级（低于此优先级的消息不发送）
     *
     * @return 最小优先级
     */
    AgentMessage.MessagePriority getMinPriority();

    /**
     * 健康检查（可选实现）
     *
     * @return 是否健康
     */
    default boolean healthCheck() {
        return isEnabled();
    }
}
