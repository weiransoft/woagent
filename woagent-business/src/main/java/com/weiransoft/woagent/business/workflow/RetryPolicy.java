package com.weiransoft.woagent.business.workflow;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 重试策略
 * 定义节点执行失败时的重试策略
 * 
 * 功能特性：
 * - 支持固定间隔重试
 * - 支持指数退避重试
 * - 支持自定义重试条件
 * - 支持最大重试次数限制
 * - 支持超时重试
 */
public class RetryPolicy {

    /**
     * 重试策略类型
     */
    public enum RetryType {
        /**
         * 固定间隔重试
         */
        FIXED("固定间隔", "每次重试使用固定间隔"),

        /**
         * 指数退避重试
         */
        EXPONENTIAL("指数退避", "重试间隔指数增长"),

        /**
         * 线性退避重试
         */
        LINEAR("线性退避", "重试间隔线性增长"),

        /**
         * 随机间隔重试
         */
        RANDOM("随机间隔", "重试间隔随机");

        private final String displayName;
        private final String description;

        RetryType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 重试策略类型
     */
    private RetryType retryType = RetryType.FIXED;

    /**
     * 最大重试次数
     */
    private int maxRetries = 3;

    /**
     * 初始延迟（毫秒）
     */
    private long initialDelayMs = 1000;

    /**
     * 最大延迟（毫秒）
     */
    private long maxDelayMs = 60000;

    /**
     * 延迟因子（用于指数和线性退避）
     */
    private double delayFactor = 2.0;

    /**
     * 重试条件（哪些异常需要重试）
     */
    private Predicate<Throwable> retryCondition;

    /**
     * 重试前钩子
     */
    private Function<Integer, Void> beforeRetry;

    /**
     * 重试后钩子
     */
    private Function<Integer, Void> afterRetry;

    /**
     * 记录的重试历史
     */
    private final List<RetryAttempt> retryHistory = new ArrayList<>();

    /**
     * 重试尝试记录
     */
    public static class RetryAttempt {
        private final int attemptNumber;
        private final long timestamp;
        private final long delayMs;
        private final Throwable error;
        private final boolean successful;

        public RetryAttempt(int attemptNumber, long delayMs, Throwable error, boolean successful) {
            this.attemptNumber = attemptNumber;
            this.timestamp = System.currentTimeMillis();
            this.delayMs = delayMs;
            this.error = error;
            this.successful = successful;
        }

        public int getAttemptNumber() {
            return attemptNumber;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public long getDelayMs() {
            return delayMs;
        }

        public Throwable getError() {
            return error;
        }

        public boolean isSuccessful() {
            return successful;
        }
    }

    /**
     * 默认构造方法
     */
    public RetryPolicy() {
        this.retryCondition = throwable -> true;
    }

    /**
     * 创建固定间隔重试策略
     * 
     * @param maxRetries 最大重试次数
     * @param delayMs 延迟毫秒
     * @return 重试策略
     */
    public static RetryPolicy fixedDelay(int maxRetries, long delayMs) {
        RetryPolicy policy = new RetryPolicy();
        policy.retryType = RetryType.FIXED;
        policy.maxRetries = maxRetries;
        policy.initialDelayMs = delayMs;
        policy.maxDelayMs = delayMs;
        return policy;
    }

    /**
     * 创建指数退避重试策略
     * 
     * @param maxRetries 最大重试次数
     * @param initialDelayMs 初始延迟
     * @param maxDelayMs 最大延迟
     * @return 重试策略
     */
    public static RetryPolicy exponentialBackoff(int maxRetries, long initialDelayMs, long maxDelayMs) {
        RetryPolicy policy = new RetryPolicy();
        policy.retryType = RetryType.EXPONENTIAL;
        policy.maxRetries = maxRetries;
        policy.initialDelayMs = initialDelayMs;
        policy.maxDelayMs = maxDelayMs;
        policy.delayFactor = 2.0;
        return policy;
    }

    /**
     * 不重试策略
     * 
     * @return 重试策略
     */
    public static RetryPolicy noRetry() {
        RetryPolicy policy = new RetryPolicy();
        policy.maxRetries = 0;
        policy.retryCondition = throwable -> false;
        return policy;
    }

    /**
     * 设置重试类型
     * 
     * @param retryType 重试类型
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setRetryType(RetryType retryType) {
        this.retryType = retryType;
        return this;
    }

    /**
     * 设置最大重试次数
     * 
     * @param maxRetries 最大重试次数
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
        return this;
    }

    /**
     * 设置初始延迟
     * 
     * @param initialDelayMs 初始延迟（毫秒）
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setInitialDelayMs(long initialDelayMs) {
        this.initialDelayMs = initialDelayMs;
        return this;
    }

    /**
     * 设置最大延迟
     * 
     * @param maxDelayMs 最大延迟（毫秒）
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setMaxDelayMs(long maxDelayMs) {
        this.maxDelayMs = maxDelayMs;
        return this;
    }

    /**
     * 设置延迟因子
     * 
     * @param delayFactor 延迟因子
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setDelayFactor(double delayFactor) {
        this.delayFactor = delayFactor;
        return this;
    }

    /**
     * 设置重试条件
     * 
     * @param retryCondition 重试条件
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setRetryCondition(Predicate<Throwable> retryCondition) {
        this.retryCondition = retryCondition;
        return this;
    }

    /**
     * 设置重试前钩子
     * 
     * @param beforeRetry 重试前钩子
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setBeforeRetry(Function<Integer, Void> beforeRetry) {
        this.beforeRetry = beforeRetry;
        return this;
    }

    /**
     * 设置重试后钩子
     * 
     * @param afterRetry 重试后钩子
     * @return 当前策略（支持链式调用）
     */
    public RetryPolicy setAfterRetry(Function<Integer, Void> afterRetry) {
        this.afterRetry = afterRetry;
        return this;
    }

    /**
     * 计算第 n 次重试的延迟
     * 
     * @param attemptNumber 尝试次数（从 1 开始）
     * @return 延迟毫秒
     */
    public long calculateDelay(int attemptNumber) {
        if (attemptNumber <= 0) {
            return 0;
        }

        long delay;
        switch (retryType) {
            case FIXED:
                delay = initialDelayMs;
                break;
            case EXPONENTIAL:
                double exponentialDelay = initialDelayMs * Math.pow(delayFactor, attemptNumber - 1);
                delay = (long) exponentialDelay;
                break;
            case LINEAR:
                delay = initialDelayMs + (attemptNumber - 1) * initialDelayMs;
                break;
            case RANDOM:
                delay = (long) (initialDelayMs * (0.5 + Math.random()));
                break;
            default:
                delay = initialDelayMs;
        }

        return Math.min(delay, maxDelayMs);
    }

    /**
     * 检查是否应该重试
     * 
     * @param attemptNumber 当前尝试次数
     * @param error 异常
     * @return 是否应该重试
     */
    public boolean shouldRetry(int attemptNumber, Throwable error) {
        if (attemptNumber >= maxRetries) {
            return false;
        }
        if (retryCondition != null && !retryCondition.test(error)) {
            return false;
        }
        return true;
    }

    /**
     * 记录重试尝试
     * 
     * @param attemptNumber 尝试次数
     * @param delayMs 延迟毫秒
     * @param error 异常
     * @param successful 是否成功
     */
    public void recordAttempt(int attemptNumber, long delayMs, Throwable error, boolean successful) {
        RetryAttempt attempt = new RetryAttempt(attemptNumber, delayMs, error, successful);
        retryHistory.add(attempt);
    }

    /**
     * 执行重试（带延迟）
     * 
     * @param attemptNumber 尝试次数
     * @throws InterruptedException 中断异常
     */
    public void doDelay(int attemptNumber) throws InterruptedException {
        long delay = calculateDelay(attemptNumber);
        if (delay > 0) {
            Thread.sleep(delay);
        }
    }

    /**
     * 触发重试前钩子
     * 
     * @param attemptNumber 尝试次数
     */
    public void triggerBeforeRetry(int attemptNumber) {
        if (beforeRetry != null) {
            beforeRetry.apply(attemptNumber);
        }
    }

    /**
     * 触发重试后钩子
     * 
     * @param attemptNumber 尝试次数
     */
    public void triggerAfterRetry(int attemptNumber) {
        if (afterRetry != null) {
            afterRetry.apply(attemptNumber);
        }
    }

    /**
     * 清空重试历史
     */
    public void clearHistory() {
        retryHistory.clear();
    }

    // Getters

    public RetryType getRetryType() {
        return retryType;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public long getInitialDelayMs() {
        return initialDelayMs;
    }

    public long getMaxDelayMs() {
        return maxDelayMs;
    }

    public double getDelayFactor() {
        return delayFactor;
    }

    public Predicate<Throwable> getRetryCondition() {
        return retryCondition;
    }

    public Function<Integer, Void> getBeforeRetry() {
        return beforeRetry;
    }

    public Function<Integer, Void> getAfterRetry() {
        return afterRetry;
    }

    public List<RetryAttempt> getRetryHistory() {
        return new ArrayList<>(retryHistory);
    }

    public int getTotalAttempts() {
        return retryHistory.size();
    }

    public int getSuccessfulAttempts() {
        return (int) retryHistory.stream().filter(RetryAttempt::isSuccessful).count();
    }

    public int getFailedAttempts() {
        return (int) retryHistory.stream().filter(a -> !a.isSuccessful()).count();
    }
}
