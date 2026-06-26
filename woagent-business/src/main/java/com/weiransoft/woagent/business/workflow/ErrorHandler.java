package com.weiransoft.woagent.business.workflow;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 错误处理器
 * 提供工作流节点执行过程中的错误处理机制
 *
 * 功能特性：
 * - 集成重试策略（RetryPolicy）
 * - 支持错误降级处理
 * - 支持错误恢复回调
 * - 支持错误分类和过滤
 * - 支持超时处理
 * - 提供详细的错误历史记录
 */
public class ErrorHandler {

    /**
     * 错误处理策略类型
     */
    public enum ErrorStrategy {
        /**
         * 重试策略
         */
        RETRY("重试", "使用重试策略重新执行"),

        /**
         * 降级处理
         */
        FALLBACK("降级", "执行降级逻辑"),

        /**
         * 忽略错误继续执行
         */
        IGNORE("忽略", "忽略错误继续执行"),

        /**
         * 中断执行
         */
        ABORT("中断", "立即中断执行"),

        /**
         * 记录并继续
         */
        LOG_AND_CONTINUE("记录继续", "记录错误但继续执行");

        private final String displayName;
        private final String description;

        ErrorStrategy(String displayName, String description) {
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
     * 错误严重级别
     */
    public enum ErrorSeverity {
        /**
         * 信息级别
         */
        INFO("信息", 1),

        /**
         * 警告级别
         */
        WARNING("警告", 2),

        /**
         * 错误级别
         */
        ERROR("错误", 3),

        /**
         * 严重级别
         */
        CRITICAL("严重", 4);

        private final String displayName;
        private final int level;

        ErrorSeverity(String displayName, int level) {
            this.displayName = displayName;
            this.level = level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public int getLevel() {
            return level;
        }
    }

    /**
     * 错误分类器
     */
    public interface ErrorClassifier {
        /**
         * 对错误进行分类
         *
         * @param error 异常
         * @return 错误类别
         */
        String classify(Throwable error);
    }

    /**
     * 错误记录
     */
    public static class ErrorRecord {
        private final String nodeId;
        private final String nodeType;
        private final Throwable error;
        private final ErrorSeverity severity;
        private final ErrorStrategy strategy;
        private final Instant timestamp;
        private final Map<String, Object> metadata;
        private boolean recovered;
        private Object fallbackResult;

        public ErrorRecord(String nodeId, String nodeType, Throwable error,
                         ErrorSeverity severity, ErrorStrategy strategy) {
            this.nodeId = nodeId;
            this.nodeType = nodeType;
            this.error = error;
            this.severity = severity;
            this.strategy = strategy;
            this.timestamp = Instant.now();
            this.metadata = new ConcurrentHashMap<>();
            this.recovered = false;
        }

        public String getNodeId() {
            return nodeId;
        }

        public String getNodeType() {
            return nodeType;
        }

        public Throwable getError() {
            return error;
        }

        public ErrorSeverity getSeverity() {
            return severity;
        }

        public ErrorStrategy getStrategy() {
            return strategy;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void addMetadata(String key, Object value) {
            this.metadata.put(key, value);
        }

        public boolean isRecovered() {
            return recovered;
        }

        public void setRecovered(boolean recovered) {
            this.recovered = recovered;
        }

        public Object getFallbackResult() {
            return fallbackResult;
        }

        public void setFallbackResult(Object fallbackResult) {
            this.fallbackResult = fallbackResult;
        }

        @Override
        public String toString() {
            return String.format("ErrorRecord{nodeId='%s', severity=%s, strategy=%s, recovered=%s}",
                    nodeId, severity, strategy, recovered);
        }
    }

    /**
     * 默认错误处理器
     */
    public static class DefaultErrorHandler extends ErrorHandler {
        public DefaultErrorHandler() {
            super();
        }
    }

    /**
     * 重试策略
     */
    private RetryPolicy retryPolicy;

    /**
     * 错误处理策略
     */
    private ErrorStrategy defaultStrategy = ErrorStrategy.RETRY;

    /**
     * 错误严重级别
     */
    private ErrorSeverity defaultSeverity = ErrorSeverity.ERROR;

    /**
     * 错误分类器
     */
    private ErrorClassifier errorClassifier;

    /**
     * 错误条件谓词（满足条件才进行处理）
     */
    private Predicate<Throwable> errorCondition;

    /**
     * 降级处理函数
     */
    private Function<ErrorRecord, Object> fallbackHandler;

    /**
     * 错误恢复回调
     */
    private BiConsumer<ErrorRecord, Object> recoveryCallback;

    /**
     * 错误处理前后钩子
     */
    private BiFunction<ErrorRecord, ErrorStrategy, ErrorStrategy> strategyResolver;

    /**
     * 超时时间
     */
    private Duration timeout;

    /**
     * 错误历史记录
     */
    private final List<ErrorRecord> errorHistory = new ArrayList<>();

    /**
     * 按节点ID索引的错误记录
     */
    private final Map<String, List<ErrorRecord>> errorsByNode = new ConcurrentHashMap<>();

    /**
     * 错误计数统计
     */
    private final Map<String, Integer> errorCountByType = new ConcurrentHashMap<>();

    /**
     * 是否启用错误处理
     */
    private boolean enabled = true;

    /**
     * 是否记录所有错误
     */
    private boolean logAllErrors = true;

    /**
     * 最大错误记录数
     */
    private int maxErrorHistorySize = 1000;

    /**
     * 默认构造方法
     */
    public ErrorHandler() {
        this.retryPolicy = RetryPolicy.noRetry();
        this.errorCondition = throwable -> true;
    }

    /**
     * 创建带有重试策略的错误处理器
     *
     * @param retryPolicy 重试策略
     * @return 错误处理器
     */
    public static ErrorHandler withRetry(RetryPolicy retryPolicy) {
        ErrorHandler handler = new ErrorHandler();
        handler.retryPolicy = retryPolicy;
        handler.defaultStrategy = ErrorStrategy.RETRY;
        return handler;
    }

    /**
     * 创建带有降级处理的错误处理器
     *
     * @param fallbackHandler 降级处理函数
     * @return 错误处理器
     */
    public static ErrorHandler withFallback(Function<ErrorRecord, Object> fallbackHandler) {
        ErrorHandler handler = new ErrorHandler();
        handler.fallbackHandler = fallbackHandler;
        handler.defaultStrategy = ErrorStrategy.FALLBACK;
        return handler;
    }

    /**
     * 设置重试策略
     *
     * @param retryPolicy 重试策略
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setRetryPolicy(RetryPolicy retryPolicy) {
        this.retryPolicy = retryPolicy;
        return this;
    }

    /**
     * 设置默认错误处理策略
     *
     * @param strategy 错误处理策略
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setDefaultStrategy(ErrorStrategy strategy) {
        this.defaultStrategy = strategy;
        return this;
    }

    /**
     * 设置默认严重级别
     *
     * @param severity 错误严重级别
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setDefaultSeverity(ErrorSeverity severity) {
        this.defaultSeverity = severity;
        return this;
    }

    /**
     * 设置错误分类器
     *
     * @param classifier 错误分类器
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setErrorClassifier(ErrorClassifier classifier) {
        this.errorClassifier = classifier;
        return this;
    }

    /**
     * 设置错误条件
     *
     * @param condition 错误条件谓词
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setErrorCondition(Predicate<Throwable> condition) {
        this.errorCondition = condition;
        return this;
    }

    /**
     * 设置降级处理函数
     *
     * @param fallbackHandler 降级处理函数
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setFallbackHandler(Function<ErrorRecord, Object> fallbackHandler) {
        this.fallbackHandler = fallbackHandler;
        return this;
    }

    /**
     * 设置错误恢复回调
     *
     * @param callback 恢复回调
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setRecoveryCallback(BiConsumer<ErrorRecord, Object> callback) {
        this.recoveryCallback = callback;
        return this;
    }

    /**
     * 设置策略解析器
     *
     * @param resolver 策略解析器
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setStrategyResolver(
            BiFunction<ErrorRecord, ErrorStrategy, ErrorStrategy> resolver) {
        this.strategyResolver = resolver;
        return this;
    }

    /**
     * 设置超时时间
     *
     * @param timeout 超时时间
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setTimeout(Duration timeout) {
        this.timeout = timeout;
        return this;
    }

    /**
     * 设置是否启用
     *
     * @param enabled 是否启用
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * 设置是否记录所有错误
     *
     * @param logAllErrors 是否记录所有错误
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setLogAllErrors(boolean logAllErrors) {
        this.logAllErrors = logAllErrors;
        return this;
    }

    /**
     * 设置最大错误历史大小
     *
     * @param maxSize 最大大小
     * @return 当前处理器（支持链式调用）
     */
    public ErrorHandler setMaxErrorHistorySize(int maxSize) {
        this.maxErrorHistorySize = maxSize;
        return this;
    }

    /**
     * 处理错误
     *
     * @param nodeId 节点ID
     * @param nodeType 节点类型
     * @param error 异常
     * @return 处理结果
     */
    public ErrorHandleResult handleError(String nodeId, String nodeType, Throwable error) {
        if (!enabled) {
            return ErrorHandleResult.notHandled("错误处理已禁用");
        }

        if (!errorCondition.test(error)) {
            return ErrorHandleResult.notHandled("不满足错误处理条件");
        }

        ErrorSeverity severity = determineSeverity(error);
        ErrorStrategy strategy = determineStrategy(nodeId, error);

        ErrorRecord record = new ErrorRecord(nodeId, nodeType, error, severity, strategy);

        if (errorClassifier != null) {
            String classification = errorClassifier.classify(error);
            record.addMetadata("classification", classification);
            errorCountByType.merge(classification, 1, Integer::sum);
        }

        ErrorHandleResult result = executeStrategy(record);

        if (logAllErrors || result.getStrategy() != ErrorStrategy.IGNORE) {
            addErrorRecord(record);
        }

        return result;
    }

    /**
     * 确定错误严重级别
     *
     * @param error 异常
     * @return 严重级别
     */
    private ErrorSeverity determineSeverity(Throwable error) {
        if (error instanceof OutOfMemoryError || error instanceof StackOverflowError) {
            return ErrorSeverity.CRITICAL;
        }
        return defaultSeverity;
    }

    /**
     * 确定错误处理策略
     *
     * @param nodeId 节点ID
     * @param error 异常
     * @return 错误处理策略
     */
    private ErrorStrategy determineStrategy(String nodeId, Throwable error) {
        ErrorStrategy strategy = defaultStrategy;

        if (strategyResolver != null) {
            ErrorRecord tempRecord = new ErrorRecord(nodeId, "", error,
                    defaultSeverity, defaultStrategy);
            strategy = strategyResolver.apply(tempRecord, strategy);
        }

        return strategy;
    }

    /**
     * 执行错误处理策略
     *
     * @param record 错误记录
     * @return 处理结果
     */
    private ErrorHandleResult executeStrategy(ErrorRecord record) {
        ErrorStrategy strategy = record.getStrategy();

        switch (strategy) {
            case RETRY:
                return executeRetry(record);
            case FALLBACK:
                return executeFallback(record);
            case IGNORE:
                return ErrorHandleResult.ignored(record);
            case ABORT:
                return ErrorHandleResult.aborted(record);
            case LOG_AND_CONTINUE:
                return ErrorHandleResult.loggedAndContinued(record);
            default:
                return ErrorHandleResult.notHandled("未知策略: " + strategy);
        }
    }

    /**
     * 执行重试策略
     *
     * @param record 错误记录
     * @return 处理结果
     */
    private ErrorHandleResult executeRetry(ErrorRecord record) {
        int attempt = 0;
        Throwable lastError = record.getError();

        while (retryPolicy.shouldRetry(attempt, lastError)) {
            attempt++;
            retryPolicy.triggerBeforeRetry(attempt);

            try {
                retryPolicy.doDelay(attempt);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return ErrorHandleResult.retryInterrupted(record, attempt, e);
            }

            retryPolicy.triggerAfterRetry(attempt);
            retryPolicy.recordAttempt(attempt, retryPolicy.calculateDelay(attempt), lastError, false);
        }

        if (fallbackHandler != null) {
            try {
                Object fallbackResult = fallbackHandler.apply(record);
                record.setFallbackResult(fallbackResult);
                record.setRecovered(true);

                if (recoveryCallback != null) {
                    recoveryCallback.accept(record, fallbackResult);
                }

                return ErrorHandleResult.fallbackExecuted(record, fallbackResult);
            } catch (Exception e) {
                return ErrorHandleResult.fallbackFailed(record, e);
            }
        }

        return ErrorHandleResult.retryExhausted(record, attempt, lastError);
    }

    /**
     * 执行降级处理
     *
     * @param record 错误记录
     * @return 处理结果
     */
    private ErrorHandleResult executeFallback(ErrorRecord record) {
        if (fallbackHandler == null) {
            return ErrorHandleResult.notHandled("未配置降级处理");
        }

        try {
            Object fallbackResult = fallbackHandler.apply(record);
            record.setFallbackResult(fallbackResult);
            record.setRecovered(true);

            if (recoveryCallback != null) {
                recoveryCallback.accept(record, fallbackResult);
            }

            return ErrorHandleResult.fallbackExecuted(record, fallbackResult);
        } catch (Exception e) {
            return ErrorHandleResult.fallbackFailed(record, e);
        }
    }

    /**
     * 添加错误记录
     *
     * @param record 错误记录
     */
    private synchronized void addErrorRecord(ErrorRecord record) {
        errorHistory.add(record);

        String nodeId = record.getNodeId();
        errorsByNode.computeIfAbsent(nodeId, k -> new ArrayList<>()).add(record);

        while (errorHistory.size() > maxErrorHistorySize) {
            ErrorRecord oldest = errorHistory.remove(0);
            String oldNodeId = oldest.getNodeId();
            List<ErrorRecord> nodeErrors = errorsByNode.get(oldNodeId);
            if (nodeErrors != null && !nodeErrors.isEmpty()) {
                nodeErrors.remove(0);
            }
        }
    }

    /**
     * 获取错误历史
     *
     * @return 错误历史列表
     */
    public List<ErrorRecord> getErrorHistory() {
        return new ArrayList<>(errorHistory);
    }

    /**
     * 获取指定节点的错误记录
     *
     * @param nodeId 节点ID
     * @return 错误记录列表
     */
    public List<ErrorRecord> getErrorsByNode(String nodeId) {
        List<ErrorRecord> records = errorsByNode.get(nodeId);
        return records != null ? new ArrayList<>(records) : new ArrayList<>();
    }

    /**
     * 获取错误计数统计
     *
     * @return 错误计数映射
     */
    public Map<String, Integer> getErrorCountByType() {
        return new ConcurrentHashMap<>(errorCountByType);
    }

    /**
     * 获取总错误数
     *
     * @return 总错误数
     */
    public int getTotalErrorCount() {
        return errorHistory.size();
    }

    /**
     * 获取已恢复错误数
     *
     * @return 已恢复错误数
     */
    public int getRecoveredErrorCount() {
        return (int) errorHistory.stream().filter(ErrorRecord::isRecovered).count();
    }

    /**
     * 清空错误历史
     */
    public void clearErrorHistory() {
        errorHistory.clear();
        errorsByNode.clear();
        errorCountByType.clear();
    }

    /**
     * 检查是否包含严重错误
     *
     * @return 是否包含严重错误
     */
    public boolean hasCriticalErrors() {
        return errorHistory.stream()
                .anyMatch(r -> r.getSeverity() == ErrorSeverity.CRITICAL);
    }

    /**
     * 获取最后的错误记录
     *
     * @return 最后的错误记录（如果没有则返回null）
     */
    public ErrorRecord getLastError() {
        if (errorHistory.isEmpty()) {
            return null;
        }
        return errorHistory.get(errorHistory.size() - 1);
    }

    // Getters

    public RetryPolicy getRetryPolicy() {
        return retryPolicy;
    }

    public ErrorStrategy getDefaultStrategy() {
        return defaultStrategy;
    }

    public ErrorSeverity getDefaultSeverity() {
        return defaultSeverity;
    }

    public ErrorClassifier getErrorClassifier() {
        return errorClassifier;
    }

    public Predicate<Throwable> getErrorCondition() {
        return errorCondition;
    }

    public Function<ErrorRecord, Object> getFallbackHandler() {
        return fallbackHandler;
    }

    public BiConsumer<ErrorRecord, Object> getRecoveryCallback() {
        return recoveryCallback;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isLogAllErrors() {
        return logAllErrors;
    }

    public int getMaxErrorHistorySize() {
        return maxErrorHistorySize;
    }

    /**
     * 错误处理结果
     */
    public static class ErrorHandleResult {
        private final boolean handled;
        private final String message;
        private final ErrorStrategy strategy;
        private final ErrorRecord record;
        private final Object result;
        private final int retryCount;

        private ErrorHandleResult(boolean handled, String message, ErrorStrategy strategy,
                                  ErrorRecord record, Object result, int retryCount) {
            this.handled = handled;
            this.message = message;
            this.strategy = strategy;
            this.record = record;
            this.result = result;
            this.retryCount = retryCount;
        }

        public static ErrorHandleResult notHandled(String message) {
            return new ErrorHandleResult(false, message, null, null, null, 0);
        }

        public static ErrorHandleResult success(ErrorRecord record, Object result) {
            return new ErrorHandleResult(true, "成功", ErrorStrategy.RETRY, record, result, 0);
        }

        public static ErrorHandleResult ignored(ErrorRecord record) {
            return new ErrorHandleResult(true, "错误已忽略", ErrorStrategy.IGNORE, record, null, 0);
        }

        public static ErrorHandleResult aborted(ErrorRecord record) {
            return new ErrorHandleResult(true, "已中止", ErrorStrategy.ABORT, record, null, 0);
        }

        public static ErrorHandleResult loggedAndContinued(ErrorRecord record) {
            return new ErrorHandleResult(true, "已记录并继续", ErrorStrategy.LOG_AND_CONTINUE, record, null, 0);
        }

        public static ErrorHandleResult retryExhausted(ErrorRecord record, int retryCount, Throwable lastError) {
            return new ErrorHandleResult(true, "重试次数已用尽",
                    ErrorStrategy.RETRY, record, lastError, retryCount);
        }

        public static ErrorHandleResult retryInterrupted(ErrorRecord record, int retryCount, Throwable interruptError) {
            return new ErrorHandleResult(true, "重试被中断",
                    ErrorStrategy.RETRY, record, interruptError, retryCount);
        }

        public static ErrorHandleResult fallbackExecuted(ErrorRecord record, Object fallbackResult) {
            return new ErrorHandleResult(true, "降级处理已执行",
                    ErrorStrategy.FALLBACK, record, fallbackResult, 0);
        }

        public static ErrorHandleResult fallbackFailed(ErrorRecord record, Throwable fallbackError) {
            return new ErrorHandleResult(true, "降级处理失败",
                    ErrorStrategy.FALLBACK, record, fallbackError, 0);
        }

        public boolean isHandled() {
            return handled;
        }

        public String getMessage() {
            return message;
        }

        public ErrorStrategy getStrategy() {
            return strategy;
        }

        public ErrorRecord getRecord() {
            return record;
        }

        public Object getResult() {
            return result;
        }

        public int getRetryCount() {
            return retryCount;
        }

        public boolean isRecovered() {
            return record != null && record.isRecovered();
        }

        @Override
        public String toString() {
            return String.format("ErrorHandleResult{handled=%s, message='%s', strategy=%s, retryCount=%d}",
                    handled, message, strategy, retryCount);
        }
    }
}
