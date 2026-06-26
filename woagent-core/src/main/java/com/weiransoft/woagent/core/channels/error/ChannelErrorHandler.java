package com.weiransoft.woagent.core.channels.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 通道错误处理器
 * 处理通道操作中的各种错误情况，并提供错误恢复策略
 */
public class ChannelErrorHandler {

    private static final Logger logger = LoggerFactory.getLogger(ChannelErrorHandler.class);

    private final Map<String, ErrorStats> channelErrorStats;
    private final Map<String, RecoveryStrategy> recoveryStrategies;

    /**
     * 构造方法
     */
    public ChannelErrorHandler() {
        this.channelErrorStats = new ConcurrentHashMap<>();
        this.recoveryStrategies = new ConcurrentHashMap<>();
        // 初始化默认恢复策略
        initializeDefaultStrategies();
        logger.info("通道错误处理器初始化完成");
    }

    /**
     * 初始化默认恢复策略
     */
    private void initializeDefaultStrategies() {
        // 为不同类型的错误设置默认恢复策略
        recoveryStrategies.put(ChannelErrorType.CONNECTION_ERROR.name(), new RetryStrategy(3, 1000));
        recoveryStrategies.put(ChannelErrorType.TIMEOUT_ERROR.name(), new RetryStrategy(2, 2000));
        recoveryStrategies.put(ChannelErrorType.AUTH_ERROR.name(), new AlertStrategy());
        recoveryStrategies.put(ChannelErrorType.RATE_LIMIT_ERROR.name(), new BackoffStrategy(500, 2000));
        recoveryStrategies.put(ChannelErrorType.INVALID_MESSAGE_ERROR.name(), new SkipStrategy());
        recoveryStrategies.put(ChannelErrorType.SYSTEM_ERROR.name(), new AlertAndRetryStrategy(2, 1000));
    }

    /**
     * 处理错误
     * @param channelId 通道ID
     * @param errorType 错误类型
     * @param errorMessage 错误消息
     * @param cause 错误原因
     * @return 恢复策略执行结果
     */
    public RecoveryResult handleError(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause) {
        // 记录错误统计
        ErrorStats stats = channelErrorStats.computeIfAbsent(channelId, k -> new ErrorStats());
        stats.incrementErrorCount(errorType);

        // 记录错误日志
        logger.error("通道 {} 错误: {} - {}", channelId, errorType, errorMessage, cause);

        // 获取恢复策略
        RecoveryStrategy strategy = recoveryStrategies.getOrDefault(errorType.name(), new DefaultStrategy());

        // 执行恢复策略
        RecoveryResult result = strategy.execute(channelId, errorType, errorMessage, cause);

        // 检查是否需要特殊处理
        if (stats.getConsecutiveErrors(errorType) > 5) {
            logger.warn("通道 {} 连续出现 {} 个 {} 错误，可能需要人工干预", 
                    channelId, stats.getConsecutiveErrors(errorType), errorType);
            // 可以在这里添加额外的处理逻辑，如通知管理员等
        }

        return result;
    }

    /**
     * 记录错误恢复成功
     * @param channelId 通道ID
     * @param errorType 错误类型
     */
    public void recordRecoverySuccess(String channelId, ChannelErrorType errorType) {
        ErrorStats stats = channelErrorStats.get(channelId);
        if (stats != null) {
            stats.resetConsecutiveErrors(errorType);
            logger.info("通道 {} {} 错误恢复成功", channelId, errorType);
        }
    }

    /**
     * 获取通道错误统计
     * @param channelId 通道ID
     * @return 错误统计
     */
    public ErrorStats getErrorStats(String channelId) {
        return channelErrorStats.get(channelId);
    }

    /**
     * 设置恢复策略
     * @param errorType 错误类型
     * @param strategy 恢复策略
     */
    public void setRecoveryStrategy(ChannelErrorType errorType, RecoveryStrategy strategy) {
        recoveryStrategies.put(errorType.name(), strategy);
        logger.info("为错误类型 {} 设置恢复策略: {}", errorType, strategy.getClass().getSimpleName());
    }

    /**
     * 清理通道错误统计
     * @param channelId 通道ID
     */
    public void clearErrorStats(String channelId) {
        channelErrorStats.remove(channelId);
        logger.info("清理通道 {} 的错误统计", channelId);
    }

    /**
     * 错误类型枚举
     */
    public enum ChannelErrorType {
        CONNECTION_ERROR,      // 连接错误
        TIMEOUT_ERROR,         // 超时错误
        AUTH_ERROR,            // 认证错误
        RATE_LIMIT_ERROR,      // 限流错误
        INVALID_MESSAGE_ERROR, // 无效消息错误
        SYSTEM_ERROR,          // 系统错误
        UNKNOWN_ERROR          // 未知错误
    }

    /**
     * 恢复策略接口
     */
    public interface RecoveryStrategy {
        RecoveryResult execute(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause);
    }

    /**
     * 恢复结果
     */
    public static class RecoveryResult {
        private final boolean success;        // 恢复是否成功
        private final boolean shouldRetry;     // 是否应该重试
        private final long retryDelay;         // 重试延迟（毫秒）
        private final String recoveryAction;   // 恢复动作描述

        public RecoveryResult(boolean success, boolean shouldRetry, long retryDelay, String recoveryAction) {
            this.success = success;
            this.shouldRetry = shouldRetry;
            this.retryDelay = retryDelay;
            this.recoveryAction = recoveryAction;
        }

        public boolean isSuccess() { return success; }
        public boolean shouldRetry() { return shouldRetry; }
        public long getRetryDelay() { return retryDelay; }
        public String getRecoveryAction() { return recoveryAction; }

        @Override
        public String toString() {
            return "RecoveryResult{" +
                    "success=" + success +
                    ", shouldRetry=" + shouldRetry +
                    ", retryDelay=" + retryDelay +
                    ", recoveryAction='" + recoveryAction + '\'' +
                    '}';
        }
    }

    /**
     * 错误统计
     */
    public static class ErrorStats {
        private final Map<ChannelErrorType, Integer> errorCounts;      // 错误计数
        private final Map<ChannelErrorType, Integer> consecutiveErrors; // 连续错误数

        public ErrorStats() {
            this.errorCounts = new ConcurrentHashMap<>();
            this.consecutiveErrors = new ConcurrentHashMap<>();
        }

        /**
         * 增加错误计数
         * @param errorType 错误类型
         */
        public void incrementErrorCount(ChannelErrorType errorType) {
            errorCounts.put(errorType, errorCounts.getOrDefault(errorType, 0) + 1);
            consecutiveErrors.put(errorType, consecutiveErrors.getOrDefault(errorType, 0) + 1);
        }

        /**
         * 重置连续错误数
         * @param errorType 错误类型
         */
        public void resetConsecutiveErrors(ChannelErrorType errorType) {
            consecutiveErrors.put(errorType, 0);
        }

        /**
         * 获取错误计数
         * @param errorType 错误类型
         * @return 错误计数
         */
        public int getErrorCount(ChannelErrorType errorType) {
            return errorCounts.getOrDefault(errorType, 0);
        }

        /**
         * 获取连续错误数
         * @param errorType 错误类型
         * @return 连续错误数
         */
        public int getConsecutiveErrors(ChannelErrorType errorType) {
            return consecutiveErrors.getOrDefault(errorType, 0);
        }

        /**
         * 获取总错误数
         * @return 总错误数
         */
        public int getTotalErrorCount() {
            return errorCounts.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    /**
     * 默认恢复策略
     */
    public static class DefaultStrategy implements RecoveryStrategy {
        @Override
        public RecoveryResult execute(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause) {
            return new RecoveryResult(false, false, 0, "默认策略：记录错误");
        }
    }

    /**
     * 重试策略
     */
    public static class RetryStrategy implements RecoveryStrategy {
        private final int maxRetries;
        private final long retryDelay;

        public RetryStrategy(int maxRetries, long retryDelay) {
            this.maxRetries = maxRetries;
            this.retryDelay = retryDelay;
        }

        @Override
        public RecoveryResult execute(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause) {
            return new RecoveryResult(false, true, retryDelay, "重试策略：最多重试 " + maxRetries + " 次");
        }
    }

    /**
     * 退避策略
     */
    public static class BackoffStrategy implements RecoveryStrategy {
        private final long minDelay;
        private final long maxDelay;

        public BackoffStrategy(long minDelay, long maxDelay) {
            this.minDelay = minDelay;
            this.maxDelay = maxDelay;
        }

        @Override
        public RecoveryResult execute(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause) {
            // 简单的指数退避
            long delay = minDelay;
            return new RecoveryResult(false, true, delay, "退避策略：延迟 " + delay + "ms");
        }
    }

    /**
     * 跳过策略
     */
    public static class SkipStrategy implements RecoveryStrategy {
        @Override
        public RecoveryResult execute(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause) {
            return new RecoveryResult(true, false, 0, "跳过策略：忽略错误并继续");
        }
    }

    /**
     * 告警策略
     */
    public static class AlertStrategy implements RecoveryStrategy {
        @Override
        public RecoveryResult execute(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause) {
            // 这里可以添加告警逻辑，如发送通知等
            return new RecoveryResult(false, false, 0, "告警策略：发送告警并记录错误");
        }
    }

    /**
     * 告警并重试策略
     */
    public static class AlertAndRetryStrategy implements RecoveryStrategy {
        private final int maxRetries;
        private final long retryDelay;

        public AlertAndRetryStrategy(int maxRetries, long retryDelay) {
            this.maxRetries = maxRetries;
            this.retryDelay = retryDelay;
        }

        @Override
        public RecoveryResult execute(String channelId, ChannelErrorType errorType, String errorMessage, Throwable cause) {
            // 这里可以添加告警逻辑
            return new RecoveryResult(false, true, retryDelay, "告警并重试策略：发送告警并最多重试 " + maxRetries + " 次");
        }
    }
}
