package com.weiransoft.woagent.core.config;

/**
 * 系统配置键常量类
 * 定义所有系统配置项的键名，确保配置管理的一致性和可维护性
 */
public final class SystemConfigKeys {

    private SystemConfigKeys() {
    }

    /**
     * 认证相关配置
     */
    public static final class Auth {

        private Auth() {
        }

        /**
         * 是否开启用户注册
         * 类型: BOOLEAN
         * 默认值: true
         * 安全级别: HIGH
         */
        public static final String REGISTRATION_ENABLED = "system.auth.registration.enabled";

        /**
         * 默认用户名
         * 类型: STRING
         * 默认值: admin
         * 安全级别: CRITICAL
         */
        public static final String DEFAULT_USERNAME = "system.auth.default.username";

        /**
         * 默认密码（加密存储）
         * 类型: STRING
         * 默认值: Admin@123
         * 安全级别: CRITICAL
         */
        public static final String DEFAULT_PASSWORD = "system.auth.default.password";

        /**
         * 默认用户角色
         * 类型: STRING
         * 默认值: USER
         * 安全级别: HIGH
         */
        public static final String DEFAULT_ROLE = "system.auth.default.role";

        /**
         * 默认显示名称
         * 类型: STRING
         * 默认值: 系统用户
         * 安全级别: MEDIUM
         */
        public static final String DEFAULT_DISPLAY_NAME = "system.auth.default.displayName";

        /**
         * 密码最小长度
         * 类型: INTEGER
         * 默认值: 8
         * 安全级别: MEDIUM
         */
        public static final String PASSWORD_MIN_LENGTH = "system.auth.password.minLength";

        /**
         * 密码必须包含数字
         * 类型: BOOLEAN
         * 默认值: true
         * 安全级别: LOW
         */
        public static final String PASSWORD_REQUIRE_NUMBER = "system.auth.password.requireNumber";

        /**
         * 密码必须包含特殊字符
         * 类型: BOOLEAN
         * 默认值: true
         * 安全级别: LOW
         */
        public static final String PASSWORD_REQUIRE_SPECIAL = "system.auth.password.requireSpecial";
    }

    /**
     * 用户配置相关
     */
    public static final class User {

        private User() {
        }

        /**
         * 默认时区
         * 类型: STRING
         * 默认值: Asia/Shanghai
         * 安全级别: LOW
         */
        public static final String DEFAULT_TIMEZONE = "user.profile.default.timezone";

        /**
         * 默认语言
         * 类型: STRING
         * 默认值: zh-CN
         * 安全级别: LOW
         */
        public static final String DEFAULT_LANGUAGE = "user.profile.default.language";

        /**
         * 默认主题
         * 类型: STRING
         * 默认值: dark
         * 安全级别: LOW
         */
        public static final String DEFAULT_THEME = "user.profile.default.theme";
    }

    /**
     * BOSS 画像相关配置
     */
    public static final class Boss {

        private Boss() {
        }

        /**
         * BOSS 默认决策风格
         * 类型: STRING
         * 默认值: DATA_DRIVEN
         * 安全级别: MEDIUM
         */
        public static final String DEFAULT_DECISION_STYLE = "boss.profile.default.decisionStyle";

        /**
         * BOSS 默认沟通偏好
         * 类型: STRING (JSON数组)
         * 默认值: ["简洁", "直接"]
         * 安全级别: LOW
         */
        public static final String DEFAULT_COMMUNICATION_PREFERENCES = "boss.profile.default.communicationPreferences";

        /**
         * BOSS 默认语言风格
         * 类型: STRING
         * 默认值: 正式
         * 安全级别: LOW
         */
        public static final String DEFAULT_LANGUAGE_STYLE = "boss.profile.default.languageStyle";
    }

    /**
     * 系统配置相关
     */
    public static final class System {

        private System() {
        }

        /**
         * 系统名称
         * 类型: STRING
         * 默认值: WoAgent
         * 安全级别: LOW
         */
        public static final String SYSTEM_NAME = "system.name";

        /**
         * 系统版本
         * 类型: STRING
         * 默认值: 1.0.0
         * 安全级别: LOW
         */
        public static final String SYSTEM_VERSION = "system.version";

        /**
         * 系统时区
         * 类型: STRING
         * 默认值: Asia/Shanghai
         * 安全级别: MEDIUM
         */
        public static final String SYSTEM_TIMEZONE = "system.timezone";
    }

    /**
     * 获取配置的数据类型
     * 根据配置键返回对应的数据类型
     *
     * @param key 配置键
     * @return 数据类型 (STRING, INTEGER, BOOLEAN, JSON)
     */
    public static String getDataType(String key) {
        if (key.endsWith(".enabled") || key.endsWith(".requireNumber") || key.endsWith(".requireSpecial")) {
            return "BOOLEAN";
        }
        if (key.endsWith(".minLength") || key.endsWith(".version")) {
            return "INTEGER";
        }
        if (key.contains(".preferences") || key.endsWith(".list")) {
            return "JSON";
        }
        return "STRING";
    }

    /**
     * 获取配置的安全级别
     * 根据配置键返回对应的安全级别
     *
     * @param key 配置键
     * @return 安全级别 (CRITICAL, HIGH, MEDIUM, LOW)
     */
    public static String getSecurityLevel(String key) {
        if (key.contains(".password") || key.contains(".secret") || key.contains(".key")) {
            return "CRITICAL";
        }
        if (key.contains(".registration") || key.contains(".role") || key.contains(".permission")) {
            return "HIGH";
        }
        if (key.contains(".timezone") || key.contains(".default.displayName")) {
            return "MEDIUM";
        }
        return "LOW";
    }
}