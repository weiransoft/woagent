package com.weiransoft.woagent.business.swarm.llm;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 速率限制器
 * 控制 LLM 请求的速率
 * 
 * 根据智能代理集群模块 PRD，RateLimiter 负责：
 * - 控制每分钟请求数
 * - 控制每分钟 Token 数
 * - 滑动窗口限流
 */
public class RateLimiter {

    /**
     * 每分钟最大请求数
     */
    private final int maxRequestsPerMinute;

    /**
     * 每分钟最大 Token 数
     */
    private final int maxTokensPerMinute;

    /**
     * 当前窗口请求数
     */
    private final AtomicInteger currentRequests;

    /**
     * 当前窗口 Token 数
     */
    private final AtomicInteger currentTokens;

    /**
     * 窗口开始时间
     */
    private final AtomicLong windowStart;

    /**
     * 窗口大小（毫秒）
     */
    private static final long WINDOW_SIZE_MS = 60000; // 1 分钟

    /**
     * 构造方法
     * 
     * @param maxRequestsPerMinute 每分钟最大请求数
     * @param maxTokensPerMinute 每分钟最大 Token 数
     */
    public RateLimiter(int maxRequestsPerMinute, int maxTokensPerMinute) {
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.maxTokensPerMinute = maxTokensPerMinute;
        this.currentRequests = new AtomicInteger(0);
        this.currentTokens = new AtomicInteger(0);
        this.windowStart = new AtomicLong(System.currentTimeMillis());
    }

    /**
     * 检查是否可以发起请求
     * 
     * @param estimatedTokens 估算 Token 数
     * @return 是否可以请求
     */
    public boolean canRequest(int estimatedTokens) {
        checkAndResetWindow();

        int requests = currentRequests.get();
        int tokens = currentTokens.get();

        return requests < maxRequestsPerMinute && 
               tokens + estimatedTokens <= maxTokensPerMinute;
    }

    /**
     * 尝试获取许可
     * 
     * @param estimatedTokens 估算 Token 数
     * @return 是否成功
     */
    public boolean tryAcquire(int estimatedTokens) {
        checkAndResetWindow();

        // 使用 CAS 操作保证原子性
        while (true) {
            int requests = currentRequests.get();
            int tokens = currentTokens.get();

            if (requests >= maxRequestsPerMinute) {
                return false;
            }

            if (tokens + estimatedTokens > maxTokensPerMinute) {
                return false;
            }

            if (currentRequests.compareAndSet(requests, requests + 1)) {
                currentTokens.addAndGet(estimatedTokens);
                return true;
            }
        }
    }

    /**
     * 获取许可（阻塞直到可用）
     * 
     * @param estimatedTokens 估算 Token 数
     */
    public void acquire(int estimatedTokens) {
        while (!tryAcquire(estimatedTokens)) {
            long waitTime = getWaitTime();
            if (waitTime > 0) {
                try {
                    Thread.sleep(Math.min(waitTime, 1000));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("等待被中断", e);
                }
            }
        }
    }

    /**
     * 获取需要等待的时间（毫秒）
     * 
     * @return 等待时间
     */
    public long getWaitTime() {
        long now = System.currentTimeMillis();
        long windowStartMs = windowStart.get();
        long elapsed = now - windowStartMs;

        if (elapsed >= WINDOW_SIZE_MS) {
            return 0;
        }

        return WINDOW_SIZE_MS - elapsed;
    }

    /**
     * 获取当前状态
     * 
     * @return 状态信息
     */
    public RateLimiterStatus getStatus() {
        checkAndResetWindow();

        RateLimiterStatus status = new RateLimiterStatus();
        status.setMaxRequestsPerMinute(maxRequestsPerMinute);
        status.setMaxTokensPerMinute(maxTokensPerMinute);
        status.setCurrentRequests(currentRequests.get());
        status.setCurrentTokens(currentTokens.get());
        status.setWindowStart(Instant.ofEpochMilli(windowStart.get()));
        status.setAvailableRequests(Math.max(0, maxRequestsPerMinute - currentRequests.get()));
        status.setAvailableTokens(Math.max(0, maxTokensPerMinute - currentTokens.get()));

        return status;
    }

    /**
     * 检查并重置窗口
     */
    private void checkAndResetWindow() {
        long now = System.currentTimeMillis();
        long windowStartMs = windowStart.get();
        long elapsed = now - windowStartMs;

        if (elapsed >= WINDOW_SIZE_MS) {
            // 尝试重置窗口
            if (windowStart.compareAndSet(windowStartMs, now)) {
                currentRequests.set(0);
                currentTokens.set(0);
            }
        }
    }

    /**
     * 速率限制器状态类
     */
    public static class RateLimiterStatus {
        private int maxRequestsPerMinute;
        private int maxTokensPerMinute;
        private int currentRequests;
        private int currentTokens;
        private Instant windowStart;
        private int availableRequests;
        private int availableTokens;

        // Getters and Setters
        public int getMaxRequestsPerMinute() { return maxRequestsPerMinute; }
        public void setMaxRequestsPerMinute(int maxRequestsPerMinute) { this.maxRequestsPerMinute = maxRequestsPerMinute; }
        public int getMaxTokensPerMinute() { return maxTokensPerMinute; }
        public void setMaxTokensPerMinute(int maxTokensPerMinute) { this.maxTokensPerMinute = maxTokensPerMinute; }
        public int getCurrentRequests() { return currentRequests; }
        public void setCurrentRequests(int currentRequests) { this.currentRequests = currentRequests; }
        public int getCurrentTokens() { return currentTokens; }
        public void setCurrentTokens(int currentTokens) { this.currentTokens = currentTokens; }
        public Instant getWindowStart() { return windowStart; }
        public void setWindowStart(Instant windowStart) { this.windowStart = windowStart; }
        public int getAvailableRequests() { return availableRequests; }
        public void setAvailableRequests(int availableRequests) { this.availableRequests = availableRequests; }
        public int getAvailableTokens() { return availableTokens; }
        public void setAvailableTokens(int availableTokens) { this.availableTokens = availableTokens; }
    }
}
