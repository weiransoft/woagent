package com.weiransoft.woagent.business.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Callable;
import java.util.function.Predicate;

/**
 * 重试工具类
 * 提供指数退避重试机制
 * 
 * 核心功能：
 * - 指数退避策略：每次重试间隔 = baseDelay * 2^attempt
 * - 最大重试次数限制
 * - 最大延迟时间上限
 * - 支持自定义异常过滤
 * - 详细的日志记录
 */
public final class RetryUtil {

    private static final Logger log = LoggerFactory.getLogger(RetryUtil.class);

    /**
     * 默认最大重试次数
     */
    private static final int DEFAULT_MAX_RETRIES = 3;

    /**
     * 默认基础延迟（毫秒）
     */
    private static final long DEFAULT_BASE_DELAY_MS = 500;

    /**
     * 默认最大延迟（毫秒）
     */
    private static final long DEFAULT_MAX_DELAY_MS = 10_000;

    /**
     * 私有构造方法，防止实例化
     */
    private RetryUtil() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 执行带重试的同步操作（使用默认配置：3次重试，500ms基础延迟）
     *
     * @param operation 操作名称（用于日志）
     * @param callable 要执行的操作
     * @param <T> 返回值类型
     * @return 操作结果
     * @throws TaskExecutionException 所有重试失败后抛出
     */
    public static <T> T executeWithRetry(String operation, Callable<T> callable) throws TaskExecutionException {
        return executeWithRetry(operation, callable, DEFAULT_MAX_RETRIES, DEFAULT_BASE_DELAY_MS, DEFAULT_MAX_DELAY_MS, null);
    }

    /**
     * 执行带重试的同步操作
     *
     * @param operation 操作名称（用于日志）
     * @param callable 要执行的操作
     * @param maxRetries 最大重试次数
     * @param baseDelayMs 基础延迟（毫秒）
     * @param <T> 返回值类型
     * @return 操作结果
     * @throws TaskExecutionException 所有重试失败后抛出
     */
    public static <T> T executeWithRetry(String operation, Callable<T> callable, int maxRetries, long baseDelayMs) throws TaskExecutionException {
        return executeWithRetry(operation, callable, maxRetries, baseDelayMs, DEFAULT_MAX_DELAY_MS, null);
    }

    /**
     * 执行带重试的同步操作（完整参数版本）
     *
     * @param operation 操作名称（用于日志）
     * @param callable 要执行的操作
     * @param maxRetries 最大重试次数
     * @param baseDelayMs 基础延迟（毫秒）
     * @param maxDelayMs 最大延迟上限（毫秒）
     * @param retryableFilter 可重试异常过滤器，为null则所有异常都可重试
     * @param <T> 返回值类型
     * @return 操作结果
     * @throws TaskExecutionException 所有重试失败后抛出
     */
    public static <T> T executeWithRetry(String operation, Callable<T> callable, int maxRetries, long baseDelayMs, long maxDelayMs,
            Predicate<Exception> retryableFilter) throws TaskExecutionException {
        Exception lastException = null;
        int attempt = 0;

        while (attempt <= maxRetries) {
            try {
                if (attempt > 0) {
                    log.info("重试操作 [{}]: 第 {}/{} 次重试", operation, attempt, maxRetries);
                }
                return callable.call();
            } catch (Exception e) {
                lastException = e;
                attempt++;

                // 检查是否可重试
                if (retryableFilter != null && !retryableFilter.test(e)) {
                    log.error("操作 [{}] 失败，不可重试的异常: {}", operation, e.getMessage());
                    throw new TaskExecutionException("TASK_RETRY_NOT_RETRYABLE",
                            "操作 [" + operation + "] 失败，不可重试：" + e.getMessage(),
                            null, operation, false, e);
                }

                if (attempt > maxRetries) {
                    log.error("操作 [{}] 失败，已达最大重试次数 {}: {}", operation, maxRetries, e.getMessage());
                    throw new TaskExecutionException("TASK_RETRY_EXHAUSTED",
                            "操作 [" + operation + "] 失败，已达最大重试次数 " + maxRetries + ": " + e.getMessage(),
                            null, operation, false, e);
                }

                // 计算指数退避延迟
                long delayMs = Math.min(baseDelayMs * (long) Math.pow(2, attempt - 1), maxDelayMs);
                log.warn("操作 [{}] 失败，将在 {}ms 后重试 (第 {}/{} 次): {}",
                        operation, delayMs, attempt, maxRetries, e.getMessage());

                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new TaskExecutionException("TASK_RETRY_INTERRUPTED",
                            "操作 [" + operation + "] 重试被中断", null, operation, ie);
                }
            }
        }

        // 不应该到达这里，但作为安全保障
        throw new TaskExecutionException("TASK_RETRY_FAILED",
                "操作 [" + operation + "] 重试失败",
                null, operation, lastException);
    }

    /**
     * 执行带重试的Runnable操作（无返回值）
     *
     * @param operation 操作名称（用于日志）
     * @param runnable 要执行的操作
     * @param maxRetries 最大重试次数
     * @param baseDelayMs 基础延迟（毫秒）
     * @throws TaskExecutionException 所有重试失败后抛出
     */
    public static void executeWithRetry(String operation, Runnable runnable, int maxRetries, long baseDelayMs) throws TaskExecutionException {
        executeWithRetry(operation, () -> {
            runnable.run();
            return null;
        }, maxRetries, baseDelayMs);
    }

    /**
     * 执行带重试的Runnable操作（使用默认参数：3次重试，500ms基础延迟）
     *
     * @param operation 操作名称（用于日志）
     * @param runnable 要执行的操作
     * @throws TaskExecutionException 所有重试失败后抛出
     */
    public static void executeWithRetry(String operation, Runnable runnable) throws TaskExecutionException {
        executeWithRetry(operation, runnable, DEFAULT_MAX_RETRIES, DEFAULT_BASE_DELAY_MS);
    }
}