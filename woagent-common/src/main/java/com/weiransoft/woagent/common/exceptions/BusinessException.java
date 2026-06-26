package com.weiransoft.woagent.common.exceptions;

/**
 * 业务异常基类
 * 所有业务异常都应该继承此类
 */
public class BusinessException extends WoAgentException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode != null ? String.valueOf(errorCode.getCode()) : "BUSINESS_ERROR";
    }

    public ErrorCode getBusinessErrorCode() {
        return errorCode;
    }
}
