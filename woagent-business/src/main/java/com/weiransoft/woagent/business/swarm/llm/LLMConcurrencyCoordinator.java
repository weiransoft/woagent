package com.weiransoft.woagent.business.swarm.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * LLM 并发协调器
 * 管理 LLM 请求的并发控制、速率限制和 Token 预算
 * 
 * 根据智能代理集群模块 PRD，LLMConcurrencyCoordinator 负责：
 * - 并发控制：限制同时进行的 LLM 请求数量
 * - 速率限制：控制每分钟请求数和 Token 数
 * - 优先级队列：按优先级处理请求
 * - 使用统计：追踪请求历史和统计信息
 * 
 * 线程安全说明：
 * - 使用 Semaphore 保证并发控制
 * - 使用 AtomicInteger/AtomicLong 保证计数器的线程安全
 * - 使用 PriorityBlockingQueue 保证队列的线程安全
 */
@Component
public class LLMConcurrencyCoordinator {

    private static final Logger logger = LoggerFactory.getLogger(LLMConcurrencyCoordinator.class);

    /**
     * 最大并发请求数
     */
    private final int maxConcurrent;

    /**
     * 并发控制信号量
     */
    private final Semaphore semaphore;

    /**
     * 速率限制器
     */
    private final RateLimiter rateLimiter;

    /**
     * 请求队列
     */
    private final PriorityBlockingQueue<LLMRequest> requestQueue;

    /**
     * 活跃请求
     */
    private final Map<String, LLMRequest> activeRequests;

    /**
     * 请求历史
     */
    private final List<RequestRecord> requestHistory;

    /**
     * 统计信息
     */
    private final CoordinatorStatistics statistics;

    /**
     * 请求优先级枚举
     */
    public enum RequestPriority {
        URGENT(5, "紧急", "最高优先级，立即处理"),
        HIGH(4, "高", "高优先级请求"),
        NORMAL(3, "普通", "普通优先级请求"),
        LOW(2, "低", "低优先级请求"),
        BACKGROUND(1, "后台", "后台任务，空闲时处理");

        private final int level;
        private final String displayName;
        private final String description;

        RequestPriority(int level, String displayName, String description) {
            this.level = level;
            this.displayName = displayName;
            this.description = description;
        }

        public int getLevel() {
            return level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 请求类型枚举
     */
    public enum LLMRequestType {
        COMPLETION("补全", "文本补全请求"),
        CHAT("对话", "对话请求"),
        EMBEDDING("嵌入", "嵌入向量请求"),
        DECOMPOSE("分解", "任务分解请求"),
        CODE_GENERATION("代码生成", "代码生成请求"),
        ANALYSIS("分析", "分析请求");

        private final String displayName;
        private final String description;

        LLMRequestType(String displayName, String description) {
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
     * 构造方法
     */
    public LLMConcurrencyCoordinator() {
        this(10, 60, 100000);
    }

    /**
     * 构造方法
     * 
     * @param maxConcurrent 最大并发数
     * @param maxRequestsPerMinute 每分钟最大请求数
     * @param maxTokensPerMinute 每分钟最大 Token 数
     */
    public LLMConcurrencyCoordinator(int maxConcurrent, int maxRequestsPerMinute, int maxTokensPerMinute) {
        this.maxConcurrent = maxConcurrent;
        this.semaphore = new Semaphore(maxConcurrent);
        this.rateLimiter = new RateLimiter(maxRequestsPerMinute, maxTokensPerMinute);
        this.requestQueue = new PriorityBlockingQueue<>(100, 
                Comparator.comparingInt(r -> -r.getPriority().getLevel()));
        this.activeRequests = new ConcurrentHashMap<>();
        this.requestHistory = Collections.synchronizedList(new ArrayList<>());
        this.statistics = new CoordinatorStatistics();
    }

    /**
     * 提交请求
     * 
     * @param requester 请求者
     * @param prompt 提示词
     * @param priority 优先级
     * @param type 请求类型
     * @param timeoutSecs 超时时间（秒）
     * @return 响应 Mono
     */
    public Mono<LLMResponse> submitRequest(String requester, String prompt,
                                            RequestPriority priority, LLMRequestType type,
                                            long timeoutSecs) {
        return Mono.fromCallable(() -> {
            // 创建请求
            LLMRequest request = new LLMRequest(requester, prompt, priority, type, timeoutSecs);

            // 估算 Token 数
            int estimatedTokens = estimateTokens(prompt);
            request.setEstimatedTokens(estimatedTokens);

            // 检查速率限制
            if (!rateLimiter.canRequest(estimatedTokens)) {
                long waitTime = rateLimiter.getWaitTime();
                logger.warn("速率限制，需要等待: {}ms", waitTime);
                throw new RateLimitExceededException("速率限制，请稍后重试", waitTime);
            }

            // 加入队列
            requestQueue.offer(request);
            logger.debug("请求加入队列: {} (优先级: {}, 队列大小: {})", 
                    request.getRequestId(), priority.getDisplayName(), requestQueue.size());

            return request;

        }).flatMap(request -> {
            // 等待获取许可
            return acquirePermit(request)
                    .flatMap(req -> executeRequest(req, timeoutSecs));
        });
    }

    /**
     * 获取许可
     */
    private Mono<LLMRequest> acquirePermit(LLMRequest request) {
        return Mono.fromCallable(() -> {
            try {
                // 尝试获取许可
                boolean acquired = semaphore.tryAcquire(
                        request.getTimeoutSecs() > 0 ? request.getTimeoutSecs() : 30,
                        TimeUnit.SECONDS);

                if (!acquired) {
                    requestQueue.remove(request);
                    throw new TimeoutException("获取许可超时");
                }

                // 消耗速率配额
                rateLimiter.acquire(request.getEstimatedTokens());

                // 移动到活跃请求
                requestQueue.remove(request);
                activeRequests.put(request.getRequestId(), request);
                request.setStartedAt(Instant.now());

                logger.debug("获取许可成功: {}", request.getRequestId());
                return request;

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("请求被中断", e);
            }
        });
    }

    /**
     * 执行请求
     */
    private Mono<LLMResponse> executeRequest(LLMRequest request, long timeoutSecs) {
        return Mono.fromCallable(() -> {
            // 模拟 LLM 调用
            // 实际实现中，这里应该调用真实的 LLM 服务
            long startTime = System.currentTimeMillis();

            try {
                // 模拟处理时间
                Thread.sleep(100 + (long) (Math.random() * 500));

                String response = "LLM 响应: " + request.getPrompt().substring(0, 
                        Math.min(50, request.getPrompt().length())) + "...";
                int actualTokens = request.getEstimatedTokens() + (int) (Math.random() * 100);

                long duration = System.currentTimeMillis() - startTime;

                // 创建响应
                LLMResponse llmResponse = new LLMResponse(
                        request.getRequestId(),
                        response,
                        actualTokens,
                        duration
                );

                // 记录历史
                recordRequest(request, llmResponse, true, null);

                return llmResponse;

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LLMResponse errorResponse = new LLMResponse(
                        request.getRequestId(),
                        null,
                        0,
                        System.currentTimeMillis() - startTime
                );
                errorResponse.setError("请求被中断");
                recordRequest(request, errorResponse, false, "请求被中断");
                throw new RuntimeException("请求被中断", e);
            } finally {
                // 释放许可
                semaphore.release();
                activeRequests.remove(request.getRequestId());
            }
        });
    }

    /**
     * 取消请求
     * 
     * @param requestId 请求 ID
     * @return 是否成功
     */
    public boolean cancelRequest(String requestId) {
        // 检查队列中的请求
        for (LLMRequest request : requestQueue) {
            if (request.getRequestId().equals(requestId)) {
                requestQueue.remove(request);
                request.cancel();
                logger.info("取消队列中的请求: {}", requestId);
                return true;
            }
        }

        // 检查活跃请求
        LLMRequest activeRequest = activeRequests.get(requestId);
        if (activeRequest != null) {
            activeRequest.cancel();
            logger.info("标记活跃请求为取消: {}", requestId);
            return true;
        }

        return false;
    }

    /**
     * 获取队列状态
     * 
     * @return 队列状态
     */
    public QueueStatus getQueueStatus() {
        QueueStatus status = new QueueStatus();
        status.setQueueSize(requestQueue.size());
        status.setActiveCount(activeRequests.size());
        status.setAvailablePermits(semaphore.availablePermits());
        status.setMaxConcurrent(maxConcurrent);
        status.setRateLimiterStatus(rateLimiter.getStatus());
        return status;
    }

    /**
     * 获取统计信息
     * 
     * @return 统计信息
     */
    public CoordinatorStatistics getStatistics() {
        return statistics;
    }

    /**
     * 获取请求历史
     * 
     * @param limit 限制数量
     * @return 请求历史列表
     */
    public List<RequestRecord> getRequestHistory(int limit) {
        synchronized (requestHistory) {
            int start = Math.max(0, requestHistory.size() - limit);
            return new ArrayList<>(requestHistory.subList(start, requestHistory.size()));
        }
    }

    /**
     * 估算 Token 数
     */
    private int estimateTokens(String prompt) {
        if (prompt == null) {
            return 0;
        }
        // 简单估算：每 4 个字符约 1 个 Token
        return prompt.length() / 4 + 1;
    }

    /**
     * 记录请求
     */
    private void recordRequest(LLMRequest request, LLMResponse response, 
                                boolean success, String error) {
        RequestRecord record = new RequestRecord();
        record.setRequestId(request.getRequestId());
        record.setRequester(request.getRequester());
        record.setType(request.getType());
        record.setPriority(request.getPriority());
        record.setEstimatedTokens(request.getEstimatedTokens());
        record.setActualTokens(response.getTokensUsed());
        record.setDurationMs(response.getDurationMs());
        record.setSuccess(success);
        record.setError(error);
        record.setTimestamp(Instant.now());

        requestHistory.add(record);

        // 更新统计
        statistics.recordRequest(record);

        // 限制历史记录大小
        if (requestHistory.size() > 1000) {
            requestHistory.remove(0);
        }
    }

    /**
     * LLM 请求类
     */
    public static class LLMRequest {
        private final String requestId;
        private final String requester;
        private final String prompt;
        private final RequestPriority priority;
        private final LLMRequestType type;
        private final long timeoutSecs;
        private int estimatedTokens;
        private Instant createdAt;
        private Instant startedAt;
        private volatile boolean cancelled;

        public LLMRequest(String requester, String prompt, RequestPriority priority, 
                          LLMRequestType type, long timeoutSecs) {
            this.requestId = UUID.randomUUID().toString();
            this.requester = requester;
            this.prompt = prompt;
            this.priority = priority;
            this.type = type;
            this.timeoutSecs = timeoutSecs;
            this.createdAt = Instant.now();
            this.cancelled = false;
        }

        public void cancel() {
            this.cancelled = true;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        // Getters and Setters
        public String getRequestId() { return requestId; }
        public String getRequester() { return requester; }
        public String getPrompt() { return prompt; }
        public RequestPriority getPriority() { return priority; }
        public LLMRequestType getType() { return type; }
        public long getTimeoutSecs() { return timeoutSecs; }
        public int getEstimatedTokens() { return estimatedTokens; }
        public void setEstimatedTokens(int estimatedTokens) { this.estimatedTokens = estimatedTokens; }
        public Instant getCreatedAt() { return createdAt; }
        public Instant getStartedAt() { return startedAt; }
        public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    }

    /**
     * LLM 响应类
     */
    public static class LLMResponse {
        private final String requestId;
        private final String content;
        private final int tokensUsed;
        private final long durationMs;
        private String error;

        public LLMResponse(String requestId, String content, int tokensUsed, long durationMs) {
            this.requestId = requestId;
            this.content = content;
            this.tokensUsed = tokensUsed;
            this.durationMs = durationMs;
        }

        public boolean isSuccess() {
            return error == null;
        }

        // Getters and Setters
        public String getRequestId() { return requestId; }
        public String getContent() { return content; }
        public int getTokensUsed() { return tokensUsed; }
        public long getDurationMs() { return durationMs; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
    }

    /**
     * 请求记录类
     */
    public static class RequestRecord {
        private String requestId;
        private String requester;
        private LLMRequestType type;
        private RequestPriority priority;
        private int estimatedTokens;
        private int actualTokens;
        private long durationMs;
        private boolean success;
        private String error;
        private Instant timestamp;

        // Getters and Setters
        public String getRequestId() { return requestId; }
        public void setRequestId(String requestId) { this.requestId = requestId; }
        public String getRequester() { return requester; }
        public void setRequester(String requester) { this.requester = requester; }
        public LLMRequestType getType() { return type; }
        public void setType(LLMRequestType type) { this.type = type; }
        public RequestPriority getPriority() { return priority; }
        public void setPriority(RequestPriority priority) { this.priority = priority; }
        public int getEstimatedTokens() { return estimatedTokens; }
        public void setEstimatedTokens(int estimatedTokens) { this.estimatedTokens = estimatedTokens; }
        public int getActualTokens() { return actualTokens; }
        public void setActualTokens(int actualTokens) { this.actualTokens = actualTokens; }
        public long getDurationMs() { return durationMs; }
        public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
        public Instant getTimestamp() { return timestamp; }
        public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    }

    /**
     * 队列状态类
     */
    public static class QueueStatus {
        private int queueSize;
        private int activeCount;
        private int availablePermits;
        private int maxConcurrent;
        private RateLimiter.RateLimiterStatus rateLimiterStatus;

        // Getters and Setters
        public int getQueueSize() { return queueSize; }
        public void setQueueSize(int queueSize) { this.queueSize = queueSize; }
        public int getActiveCount() { return activeCount; }
        public void setActiveCount(int activeCount) { this.activeCount = activeCount; }
        public int getAvailablePermits() { return availablePermits; }
        public void setAvailablePermits(int availablePermits) { this.availablePermits = availablePermits; }
        public int getMaxConcurrent() { return maxConcurrent; }
        public void setMaxConcurrent(int maxConcurrent) { this.maxConcurrent = maxConcurrent; }
        public RateLimiter.RateLimiterStatus getRateLimiterStatus() { return rateLimiterStatus; }
        public void setRateLimiterStatus(RateLimiter.RateLimiterStatus rateLimiterStatus) { this.rateLimiterStatus = rateLimiterStatus; }
    }

    /**
     * 协调器统计类
     */
    public static class CoordinatorStatistics {
        private final AtomicLong totalRequests = new AtomicLong(0);
        private final AtomicLong successCount = new AtomicLong(0);
        private final AtomicLong failureCount = new AtomicLong(0);
        private final AtomicLong totalTokens = new AtomicLong(0);
        private final AtomicLong totalDurationMs = new AtomicLong(0);

        public void recordRequest(RequestRecord record) {
            totalRequests.incrementAndGet();
            if (record.isSuccess()) {
                successCount.incrementAndGet();
            } else {
                failureCount.incrementAndGet();
            }
            totalTokens.addAndGet(record.getActualTokens());
            totalDurationMs.addAndGet(record.getDurationMs());
        }

        public long getTotalRequests() { return totalRequests.get(); }
        public long getSuccessCount() { return successCount.get(); }
        public long getFailureCount() { return failureCount.get(); }
        public long getTotalTokens() { return totalTokens.get(); }
        public long getTotalDurationMs() { return totalDurationMs.get(); }
        public double getSuccessRate() {
            long total = totalRequests.get();
            return total > 0 ? (double) successCount.get() / total : 0;
        }
        public double getAverageDurationMs() {
            long total = totalRequests.get();
            return total > 0 ? (double) totalDurationMs.get() / total : 0;
        }
    }

    /**
     * 速率限制超出异常
     */
    public static class RateLimitExceededException extends RuntimeException {
        private final long waitTimeMs;

        public RateLimitExceededException(String message, long waitTimeMs) {
            super(message);
            this.waitTimeMs = waitTimeMs;
        }

        public long getWaitTimeMs() {
            return waitTimeMs;
        }
    }
}
