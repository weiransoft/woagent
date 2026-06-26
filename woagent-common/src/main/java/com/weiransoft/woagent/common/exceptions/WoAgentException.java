package com.weiransoft.woagent.common.exceptions;

/**
 * WoAgent 基础异常类
 */
public class WoAgentException extends RuntimeException {

    private final String errorCode;
    private final Object[] params;

    /**
     * 构造方法
     * @param message 错误消息
     */
    public WoAgentException(String message) {
        super(message);
        this.errorCode = "WoAgent_ERROR";
        this.params = new Object[0];
    }

    /**
     * 构造方法
     * @param message 错误消息
     * @param cause 根本原因
     */
    public WoAgentException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "WoAgent_ERROR";
        this.params = new Object[0];
    }

    /**
     * 构造方法
     * @param errorCode 错误码
     * @param message 错误消息
     */
    public WoAgentException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.params = new Object[0];
    }

    /**
     * 构造方法
     * @param errorCode 错误码
     * @param message 错误消息
     * @param params 错误参数
     */
    public WoAgentException(String errorCode, String message, Object... params) {
        super(message);
        this.errorCode = errorCode;
        this.params = params;
    }

    /**
     * 构造方法
     * @param errorCode 错误码
     * @param message 错误消息
     * @param cause 根本原因
     */
    public WoAgentException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.params = new Object[0];
    }

    /**
     * 获取错误码
     * @return 错误码
     */
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * 获取错误参数
     * @return 错误参数
     */
    public Object[] getParams() {
        return params;
    }
}