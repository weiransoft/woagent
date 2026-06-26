package com.weiransoft.woagent.business.boss.notification.channels.email;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 邮件通知配置属性
 * 从配置文件加载邮件相关配置
 *
 * v3.0 改进：
 * - 支持模板配置
 * - 支持多收件人
 * - 支持环境变量
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Component
@ConfigurationProperties(prefix = "woagent.boss.communication.notification.email")
public class EmailNotificationProperties {

    /**
     * 是否启用邮件通知
     */
    private boolean enabled = true;

    /**
     * 渠道优先级
     */
    private int priority = 2;

    /**
     * 最小通知优先级
     */
    private String minPriority = "HIGH";

    /**
     * SMTP 配置
     */
    private SmtpConfig smtp = new SmtpConfig();

    /**
     * 收件人列表
     */
    private List<String> recipients = new ArrayList<>();

    /**
     * 模板配置（v3.0 新增）
     */
    private TemplateConfig templates = new TemplateConfig();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public String getMinPriority() {
        return minPriority;
    }

    public void setMinPriority(String minPriority) {
        this.minPriority = minPriority;
    }

    public SmtpConfig getSmtp() {
        return smtp;
    }

    public void setSmtp(SmtpConfig smtp) {
        this.smtp = smtp;
    }

    public List<String> getRecipients() {
        return recipients;
    }

    public void setRecipients(List<String> recipients) {
        this.recipients = recipients;
    }

    public TemplateConfig getTemplates() {
        return templates;
    }

    public void setTemplates(TemplateConfig templates) {
        this.templates = templates;
    }

    /**
     * SMTP 配置
     */
    public static class SmtpConfig {
        /**
         * SMTP 服务器地址
         */
        private String host = "smtp.example.com";

        /**
         * SMTP 端口
         */
        private int port = 587;

        /**
         * 用户名
         */
        private String username;

        /**
         * 密码
         */
        private String password;

        /**
         * 发件人地址
         */
        private String from = "WoAgent <noreply@example.com>";

        /**
         * 是否启用 TLS
         */
        private boolean enableTls = true;

        /**
         * 是否启用 SSL
         */
        private boolean enableSsl = false;

        /**
         * 连接超时（毫秒）
         */
        private int connectionTimeout = 5000;

        /**
         * 读取超时（毫秒）
         */
        private int timeout = 5000;

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }

        public boolean isEnableTls() {
            return enableTls;
        }

        public void setEnableTls(boolean enableTls) {
            this.enableTls = enableTls;
        }

        public boolean isEnableSsl() {
            return enableSsl;
        }

        public void setEnableSsl(boolean enableSsl) {
            this.enableSsl = enableSsl;
        }

        public int getConnectionTimeout() {
            return connectionTimeout;
        }

        public void setConnectionTimeout(int connectionTimeout) {
            this.connectionTimeout = connectionTimeout;
        }

        public int getTimeout() {
            return timeout;
        }

        public void setTimeout(int timeout) {
            this.timeout = timeout;
        }
    }

    /**
     * 模板配置（v3.0 新增）
     */
    public static class TemplateConfig {
        /**
         * 批准请求模板
         */
        private String approvalRequest = "classpath:templates/email/approval-request.html";

        /**
         * 问题询问模板
         */
        private String question = "classpath:templates/email/question.html";

        /**
         * 反馈通知模板
         */
        private String feedback = "classpath:templates/email/feedback.html";

        /**
         * 默认模板
         */
        private String defaultTemplate = "classpath:templates/email/default.html";

        public String getApprovalRequest() {
            return approvalRequest;
        }

        public void setApprovalRequest(String approvalRequest) {
            this.approvalRequest = approvalRequest;
        }

        public String getQuestion() {
            return question;
        }

        public void setQuestion(String question) {
            this.question = question;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
            this.feedback = feedback;
        }

        public String getDefaultTemplate() {
            return defaultTemplate;
        }

        public void setDefaultTemplate(String defaultTemplate) {
            this.defaultTemplate = defaultTemplate;
        }
    }
}
