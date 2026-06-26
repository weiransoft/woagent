package com.weiransoft.woagent.cli.config;

/**
 * 错误码定义
 *
 * @since 1.0.0
 */
public enum ErrorCode {

    /** 未知错误 */
    UNKNOWN(1, "未知错误: %s"),

    /** 输入验证失败 */
    VALIDATION_ERROR(2, "输入验证失败: %s"),

    /** 服务调用失败 */
    SERVICE_ERROR(3, "服务调用失败: %s"),

    /** 意图识别失败 */
    INTENT_ERROR(4, "无法理解输入: %s"),

    /** 超时错误 */
    TIMEOUT_ERROR(5, "操作超时，请稍后重试"),

    /** 认证失败 */
    AUTH_ERROR(10, "认证失败，请重新登录"),

    /** 权限不足 */
    PERMISSION_ERROR(11, "权限不足: %s"),

    /** 资源不存在 */
    NOT_FOUND(20, "%s 不存在: %s"),

    /** 资源冲突 */
    CONFLICT(21, "资源冲突: %s");

    private final int code;
    private final String template;

    ErrorCode(int code, String template) {
        this.code = code;
        this.template = template;
    }

    public String getMessage(Object... args) {
        return String.format(template, args);
    }

    public int getCode() {
        return code;
    }
}
