package com.weiransoft.woagent.business.boss.notification;

/**
 * 通知类型枚举
 * 定义所有支持的通知类型
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
public enum NotificationType {

    /**
     * 批准请求通知
     * 优先级：HIGH
     * 推荐渠道：WebSocket + 邮件
     */
    APPROVAL_REQUEST("批准请求", "需要 BOSS 及时响应"),

    /**
     * 问题询问通知
     * 优先级：NORMAL/HIGH/URGENT（根据具体问题）
     * 推荐渠道：WebSocket（普通）/ WebSocket + 钉钉 + 邮件（紧急）
     */
    QUESTION("问题询问", "Agent 需要 BOSS 回答问题"),

    /**
     * 进度反馈通知
     * 优先级：LOW
     * 推荐渠道：批量通知
     */
    PROGRESS_FEEDBACK("进度反馈", "任务进度更新"),

    /**
     * 异常反馈通知
     * 优先级：HIGH
     * 推荐渠道：WebSocket + 钉钉
     */
    EXCEPTION_FEEDBACK("异常反馈", "任务执行异常"),

    /**
     * 完成反馈通知
     * 优先级：MEDIUM
     * 推荐渠道：WebSocket + 邮件
     */
    COMPLETION_FEEDBACK("完成反馈", "任务完成通知"),

    /**
     * 发现反馈通知
     * 优先级：MEDIUM
     * 推荐渠道：WebSocket
     */
    DISCOVERY_FEEDBACK("发现反馈", "Agent 发现重要信息");

    private final String displayName;
    private final String description;

    NotificationType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 根据名称获取通知类型
     *
     * @param name 名称
     * @return 通知类型
     */
    public static NotificationType fromName(String name) {
        for (NotificationType type : values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown notification type: " + name);
    }
}
