package com.weiransoft.woagent.common.exceptions;

/**
 * WoAgent 系统异常类
 */
public class SystemException extends WoAgentException {

    /**
     * 构造方法
     * @param message 错误消息
     */
    public SystemException(String message) {
        super("SYSTEM_ERROR", message);
    }

    /**
     * 构造方法
     * @param message 错误消息
     * @param cause 根本原因
     */
    public SystemException(String message, Throwable cause) {
        super("SYSTEM_ERROR", message, cause);
    }

    /**
     * 构造方法
     * @param errorCode 错误码
     * @param message 错误消息
     */
    public SystemException(String errorCode, String message) {
        super(errorCode, message);
    }

    /**
     * 构造方法
     * @param errorCode 错误码
     * @param message 错误消息
     * @param cause 根本原因
     */
    public SystemException(String errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}