package com.weiransoft.woagent.business.observability.analysis;

/**
 * 分析异常
 * 用于表示日志分析过程中的各种异常
 */
public class AnalysisException extends RuntimeException {

    /**
     * 错误代码
     */
    private final String errorCode;

    /**
     * 构造方法
     * 
     * @param message 错误消息
     */
    public AnalysisException(String message) {
        super(message);
        this.errorCode = "ANALYSIS_ERROR";
    }

    /**
     * 构造方法
     * 
     * @param message 错误消息
     * @param cause 根本原因
     */
    public AnalysisException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "ANALYSIS_ERROR";
    }

    /**
     * 构造方法
     * 
     * @param errorCode 错误代码
     * @param message 错误消息
     */
    public AnalysisException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * 构造方法
     * 
     * @param errorCode 错误代码
     * @param message 错误消息
     * @param cause 根本原因
     */
    public AnalysisException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    /**
     * 获取错误代码
     * 
     * @return 错误代码
     */
    public String getErrorCode() {
        return errorCode;
    }
}
