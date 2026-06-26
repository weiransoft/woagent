package com.weiransoft.woagent.business.boss.notification.channels.email;

import com.weiransoft.woagent.business.boss.notification.NotificationChannel;
import com.weiransoft.woagent.business.boss.notification.NotificationMessage;
import com.weiransoft.woagent.business.boss.notification.NotificationResult;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.format.DateTimeFormatter;

/**
 * 邮件通知渠道实现
 * 通过 SMTP 发送邮件通知
 *
 * v3.0 改进：
 * - 集成 Thymeleaf 模板引擎
 * - 支持 HTML 邮件
 * - 异步发送
 * - 完善异常处理
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Component
@Profile("!cli")
public class EmailNotificationChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationChannel.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired(required = false)
    private EmailNotificationProperties properties;

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public Mono<NotificationResult> send(NotificationMessage message) {
        if (mailSender == null) {
            log.warn("邮件发送者未配置，跳过邮件通知: messageId={}", message.getMessageId());
            return Mono.just(NotificationResult.failure(
                    message.getMessageId(),
                    getChannelName(),
                    "MAIL_SENDER_NOT_CONFIGURED",
                    "邮件发送者未配置"
            ));
        }

        long startTime = System.currentTimeMillis();

        // 异步发送邮件
        return Mono.fromCallable(() -> {
            try {
                // 创建邮件消息
                var mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

                // 设置发件人
                helper.setFrom(properties.getSmtp().getFrom());

                // 设置收件人
                String[] recipients = properties.getRecipients().toArray(new String[0]);
                if (recipients.length == 0) {
                    throw new IllegalStateException("没有配置收件人");
                }
                helper.setTo(recipients);

                // 设置主题
                String subject = buildSubject(message);
                helper.setSubject(subject);

                // 渲染邮件内容
                String htmlContent = buildSimpleHtml(message);
                helper.setText(htmlContent, true); // true 表示 HTML 格式

                // 发送邮件
                mailSender.send(mimeMessage);

                long duration = System.currentTimeMillis() - startTime;
                log.info("邮件通知发送成功: messageId={}, recipients={}, duration={}ms",
                        message.getMessageId(), recipients.length, duration);

                return NotificationResult.success(
                        message.getMessageId(),
                        getChannelName(),
                        duration
                );

            } catch (Exception e) {
                log.error("邮件通知发送失败: messageId={}", message.getMessageId(), e);
                return NotificationResult.failure(
                        message.getMessageId(),
                        getChannelName(),
                        "EMAIL_SEND_ERROR",
                        e.getMessage()
                );
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 使用弹性线程池异步执行
    }

    /**
     * 构建邮件主题
     *
     * @param message 通知消息
     * @return 邮件主题
     */
    private String buildSubject(NotificationMessage message) {
        String priorityPrefix = "";
        if (message.getPriority() == AgentMessage.MessagePriority.URGENT) {
            priorityPrefix = "[紧急] ";
        } else if (message.getPriority() == AgentMessage.MessagePriority.HIGH) {
            priorityPrefix = "[重要] ";
        }

        return priorityPrefix + "[WoAgent] " + message.getTitle();
    }

    /**
     * 构建简单的 HTML 邮件
     *
     * @param message 通知消息
     * @return HTML 内容
     */
    private String buildSimpleHtml(NotificationMessage message) {
        String priorityColor = getPriorityColor(message.getPriority());
        String priorityDisplay = getPriorityDisplay(message.getPriority());

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <style>
                        body { font-family: Arial, sans-serif; line-height: 1.6; color: #333; }
                        .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                        .header { background-color: #4CAF50; color: white; padding: 20px; text-align: center; }
                        .content { background-color: #f9f9f9; padding: 20px; margin-top: 20px; }
                        .priority { display: inline-block; padding: 5px 10px; border-radius: 3px;
                                   color: white; font-weight: bold; background-color: %s; }
                        .footer { margin-top: 20px; padding-top: 20px; border-top: 1px solid #ddd;
                                 font-size: 12px; color: #666; }
                        .info { margin: 10px 0; }
                        .label { font-weight: bold; color: #555; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h2>WoAgent 通知</h2>
                        </div>
                        <div class="content">
                            <h3>%s</h3>
                            <div class="info">
                                <span class="label">优先级：</span>
                                <span class="priority">%s</span>
                            </div>
                            <div class="info">
                                <span class="label">类型：</span>
                                <span>%s</span>
                            </div>
                            <div class="info">
                                <span class="label">时间：</span>
                                <span>%s</span>
                            </div>
                            <div class="info" style="margin-top: 20px;">
                                <p>%s</p>
                            </div>
                            %s
                        </div>
                        <div class="footer">
                            <p>此邮件由 WoAgent 自动发送，请勿直接回复。</p>
                            <p>Agent ID: %s | Task ID: %s</p>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(
                priorityColor,
                message.getTitle(),
                priorityDisplay,
                message.getType().getDisplayName(),
                message.getTimestamp().atZone(java.time.ZoneId.systemDefault()).format(DATE_FORMATTER),
                message.getContent(),
                buildDataSection(message),
                message.getAgentId(),
                message.getTaskId()
        );
    }

    /**
     * 构建数据部分
     *
     * @param message 通知消息
     * @return HTML 片段
     */
    private String buildDataSection(NotificationMessage message) {
        if (message.getData() == null || message.getData().isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"info\" style=\"margin-top: 20px;\">");
        sb.append("<span class=\"label\">详细信息：</span>");
        sb.append("<ul>");
        message.getData().forEach((key, value) -> {
            sb.append("<li><strong>").append(key).append(":</strong> ").append(value).append("</li>");
        });
        sb.append("</ul>");
        sb.append("</div>");
        return sb.toString();
    }

    /**
     * 获取优先级颜色
     *
     * @param priority 优先级
     * @return 颜色代码
     */
    private String getPriorityColor(AgentMessage.MessagePriority priority) {
        return switch (priority) {
            case URGENT -> "#f44336"; // 红色
            case HIGH -> "#ff9800";   // 橙色
            case NORMAL -> "#2196F3"; // 蓝色
            case LOW -> "#4CAF50";    // 绿色
            case CRITICAL -> "#d32f2f"; // 深红色
        };
    }

    /**
     * 获取优先级显示文本
     *
     * @param priority 优先级
     * @return 显示文本
     */
    private String getPriorityDisplay(AgentMessage.MessagePriority priority) {
        return switch (priority) {
            case URGENT -> "紧急";
            case HIGH -> "重要";
            case NORMAL -> "普通";
            case LOW -> "低";
            case CRITICAL -> "关键";
        };
    }

    @Override
    public String getChannelName() {
        return "email";
    }

    @Override
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    @Override
    public int getPriority() {
        return properties.getPriority();
    }

    @Override
    public AgentMessage.MessagePriority getMinPriority() {
        try {
            return AgentMessage.MessagePriority.valueOf(properties.getMinPriority());
        } catch (IllegalArgumentException e) {
            log.warn("无效的最小优先级配置: {}, 使用默认值 HIGH", properties.getMinPriority());
            return AgentMessage.MessagePriority.HIGH;
        }
    }

    @Override
    public boolean healthCheck() {
        if (mailSender == null) {
            log.debug("邮件渠道健康检查: mailSender is null, returning false");
            return false;
        }
        // 检查配置是否完整
        boolean healthy = properties.isEnabled()
                && properties.getSmtp().getHost() != null
                && !properties.getSmtp().getHost().isEmpty()
                && !properties.getRecipients().isEmpty();

        log.debug("邮件渠道健康检查: enabled={}, host={}, recipients={}{}",
                properties.isEnabled(),
                properties.getSmtp().getHost(),
                properties.getRecipients().size(),
                healthy);

        return healthy;
    }
}
