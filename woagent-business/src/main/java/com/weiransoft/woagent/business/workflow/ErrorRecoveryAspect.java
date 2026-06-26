package com.weiransoft.woagent.business.workflow;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 错误恢复切面
 * 基于 ErrorHandler 实现 AOP 风格的错误处理
 *
 * 功能特性：
 * - 方法执行异常自动处理
 * - 重试策略支持
 * - 降级处理支持
 * - 错误分类和过滤
 * - 详细错误历史记录
 *
 * 使用示例：
 * ```java
 * @ErrorRecoverable(strategy = ErrorStrategy.RETRY, maxRetries = 3)
 * public Order processOrder(OrderRequest request) { ... }
 * ```
 */
@Aspect
@Component
public class ErrorRecoveryAspect {

    private static final Logger log = LoggerFactory.getLogger(ErrorRecoveryAspect.class);

    private final ErrorHandler errorHandler;
    private final Map<String, ErrorHistory> errorHistories;

    @Autowired(required = false)
    public ErrorRecoveryAspect(ErrorHandler errorHandler) {
        this.errorHandler = errorHandler;
        this.errorHistories = new ConcurrentHashMap<>();
    }

    @Autowired(required = false)
    public ErrorRecoveryAspect() {
        this.errorHandler = new ErrorHandler();
        this.errorHistories = new ConcurrentHashMap<>();
    }

    @Pointcut("@annotation(ErrorRecoverable)")
    public void errorRecoverableMethod() {}

    @Around("errorRecoverableMethod() && @annotation(recoverable)")
    public Object handleError(ProceedingJoinPoint joinPoint, ErrorRecoverable recoverable) throws Throwable {
        String methodName = joinPoint.getSignature().toShortString();
        int maxRetries = recoverable.maxRetries();
        ErrorHandler.ErrorStrategy strategy = recoverable.strategy();

        int attempt = 0;
        Throwable lastException = null;

        while (attempt <= maxRetries) {
            try {
                Object result = joinPoint.proceed();
                if (attempt > 0) {
                    log.info("方法 {} 重试成功，尝试次数: {}", methodName, attempt);
                }
                return result;
            } catch (Throwable ex) {
                lastException = ex;
                attempt++;

                if (attempt > maxRetries) {
                    log.warn("方法 {} 执行失败，已达到最大重试次数 {}: {}",
                            methodName, maxRetries, ex.getClass().getSimpleName());
                    break;
                }

                if (strategy == ErrorHandler.ErrorStrategy.RETRY) {
                    log.warn("方法 {} 执行失败 (尝试 {}/{}): {}，{}ms 后重试",
                            methodName, attempt, maxRetries,
                            ex.getClass().getSimpleName(),
                            recoverable.retryDelayMs());

                    recordError(methodName, ex, attempt);

                    if (recoverable.retryDelayMs() > 0) {
                        try {
                            Thread.sleep(recoverable.retryDelayMs());
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw ex;
                        }
                    }
                } else if (strategy == ErrorHandler.ErrorStrategy.FALLBACK) {
                    log.warn("方法 {} 执行失败，尝试降级处理: {}",
                            methodName, ex.getClass().getSimpleName());
                    return handleFallback(joinPoint, recoverable, ex);
                } else if (strategy == ErrorHandler.ErrorStrategy.IGNORE) {
                    log.warn("方法 {} 执行失败，选择忽略继续: {}",
                            methodName, ex.getClass().getSimpleName());
                    return null;
                }
            }
        }

        if (strategy == ErrorHandler.ErrorStrategy.LOG_AND_CONTINUE || strategy == ErrorHandler.ErrorStrategy.IGNORE) {
            return null;
        }

        throw lastException;
    }

    @Around("execution(* com.weiransoft.woagent..*.execute*(..))")
    public Object handleExecutionError(ProceedingJoinPoint joinPoint) throws Throwable {
        String methodName = joinPoint.getSignature().toShortString();

        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            log.error("执行方法 {} 异常: {}", methodName, ex.getClass().getSimpleName());

            ErrorHistory history = errorHistories.computeIfAbsent(methodName, k -> new ErrorHistory());
            history.recordError(ex);

            if (history.getErrorCount() >= 3) {
                log.error("方法 {} 连续错误次数过多 ({})，触发熔断",
                        methodName, history.getErrorCount());
                throw new CircuitBreakerException("方法 " + methodName + " 触发熔断", ex);
            }

            throw ex;
        }
    }

    @Around("execution(* com.weiransoft.woagent..*.agent(..))")
    public Object handleAgentError(ProceedingJoinPoint joinPoint) throws Throwable {
        String methodName = joinPoint.getSignature().toShortString();
        long startTime = System.currentTimeMillis();

        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            long duration = System.currentTimeMillis() - startTime;

            ErrorHandler.ErrorStrategy strategy = errorHandler.getDefaultStrategy();

            log.warn("Agent 方法 {} 执行失败 (策略: {}, 耗时: {}ms): {}",
                    methodName, strategy.getDisplayName(), duration,
                    ex.getClass().getSimpleName());

            if (strategy == ErrorHandler.ErrorStrategy.FALLBACK) {
                return handleFallback(joinPoint, null, ex);
            }

            throw ex;
        }
    }

    private Object handleFallback(ProceedingJoinPoint joinPoint, ErrorRecoverable recoverable, Throwable originalError) {
        String methodName = joinPoint.getSignature().toShortString();

        if (recoverable != null && !"".equals(recoverable.fallbackMethod())) {
            try {
                Object fallbackResult = joinPoint.getTarget().getClass()
                        .getMethod(recoverable.fallbackMethod(), joinPoint.getArgs().getClass())
                        .invoke(joinPoint.getTarget(), (Object) joinPoint.getArgs());

                log.info("方法 {} 降级处理成功", methodName);
                return fallbackResult;
            } catch (Exception fe) {
                log.error("方法 {} 降级处理失败: {}", methodName, fe.getClass().getSimpleName());
            }
        }

        return null;
    }

    private void recordError(String methodName, Throwable ex, int attempt) {
        ErrorHistory history = errorHistories.computeIfAbsent(methodName, k -> new ErrorHistory());
        history.recordError(ex);
    }

    public ErrorHistory getErrorHistory(String methodName) {
        return errorHistories.get(methodName);
    }

    public void clearErrorHistory(String methodName) {
        errorHistories.remove(methodName);
    }

    /**
     * 错误历史记录
     */
    public static class ErrorHistory {
        private final java.util.List<ErrorRecord> errors = new java.util.concurrent.CopyOnWriteArrayList<>();

        public void recordError(Throwable ex) {
            errors.add(new ErrorRecord(ex, Instant.now()));
        }

        public int getErrorCount() {
            return errors.size();
        }

        public java.util.List<ErrorRecord> getRecentErrors(int count) {
            int size = errors.size();
            if (size <= count) {
                return new java.util.ArrayList<>(errors);
            }
            return new java.util.ArrayList<>(errors.subList(size - count, size));
        }

        public void clear() {
            errors.clear();
        }
    }

    /**
     * 错误记录
     */
    public static class ErrorRecord {
        private final String errorType;
        private final String message;
        private final Instant timestamp;

        public ErrorRecord(Throwable ex, Instant timestamp) {
            this.errorType = ex.getClass().getSimpleName();
            this.message = ex.getMessage();
            this.timestamp = timestamp;
        }

        public String getErrorType() { return errorType; }
        public String getMessage() { return message; }
        public Instant getTimestamp() { return timestamp; }
    }

    /**
     * 熔断器异常
     */
    public static class CircuitBreakerException extends RuntimeException {
        public CircuitBreakerException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}