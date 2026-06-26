package com.weiransoft.woagent.cli.config;

/**
 * CLI 异常基类
 *
 * @since 1.0.0
 */
public class CLIException extends RuntimeException {

    private final ErrorCode errorCode;
    private final Object[] args;

    public CLIException(String message) {
        super(message);
        this.errorCode = ErrorCode.UNKNOWN;
        this.args = new Object[0];
    }

    public CLIException(ErrorCode errorCode, Object... args) {
        super(errorCode.getMessage(args));
        this.errorCode = errorCode;
        this.args = args;
    }

    public CLIException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = ErrorCode.UNKNOWN;
        this.args = new Object[0];
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public Object[] getArgs() {
        return args;
    }

    public int getExitCode() {
        return errorCode.getCode();
    }
}
