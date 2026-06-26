package com.weiransoft.woagent.core.channels.ratelimit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 通道限流管理器
 * 使用令牌桶算法控制通道的消息速率
 */
public class ChannelRateLimiter {

    private static final Logger logger = LoggerFactory.getLogger(ChannelRateLimiter.class);

    private final Map<String, RateLimiter> channelLimiters;
    private final ScheduledExecutorService scheduler;

    // 默认配置
    private static final long DEFAULT_RATE = 10; // 默认每秒10个消息
    private static final long DEFAULT_BURST = 20; // 默认突发量20个消息

    /**
     * 构造方法
     */
    public ChannelRateLimiter() {
        this.channelLimiters = new ConcurrentHashMap<>();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        startRefillTasks();
        logger.info("通道限流管理器初始化完成");
    }

    /**
     * 为通道创建限流器
     * @param channelId 通道ID
     * @param rate 速率（每秒消息数）
     * @param burst 突发量
     * @return 限流器
     */
    public RateLimiter createRateLimiter(String channelId, long rate, long burst) {
        RateLimiter limiter = new RateLimiter(rate, burst);
        channelLimiters.put(channelId, limiter);
        logger.info("为通道 {} 创建限流器: 速率={}/秒, 突发量={}", channelId, rate, burst);
        return limiter;
    }

    /**
     * 为通道创建限流器（使用默认值）
     * @param channelId 通道ID
     * @return 限流器
     */
    public RateLimiter createRateLimiter(String channelId) {
        return createRateLimiter(channelId, DEFAULT_RATE, DEFAULT_BURST);
    }

    /**
     * 获取通道限流器
     * @param channelId 通道ID
     * @return 限流器
     */
    public RateLimiter getRateLimiter(String channelId) {
        return channelLimiters.get(channelId);
    }

    /**
     * 移除通道限流器
     * @param channelId 通道ID
     * @return 是否成功
     */
    public boolean removeRateLimiter(String channelId) {
        RateLimiter removed = channelLimiters.remove(channelId);
        if (removed != null) {
            logger.info("移除通道 {} 的限流器", channelId);
        }
        return removed != null;
    }

    /**
     * 检查消息是否允许通过
     * @param channelId 通道ID
     * @return 是否允许
     */
    public boolean allowMessage(String channelId) {
        RateLimiter limiter = channelLimiters.get(channelId);
        if (limiter == null) {
            // 如果没有限流器，默认允许
            return true;
        }
        return limiter.tryAcquire();
    }

    /**
     * 设置通道速率
     * @param channelId 通道ID
     * @param rate 速率（每秒消息数）
     */
    public void setRate(String channelId, long rate) {
        RateLimiter limiter = channelLimiters.get(channelId);
        if (limiter != null) {
            limiter.setRate(rate);
            logger.info("设置通道 {} 速率: {}/秒", channelId, rate);
        }
    }

    /**
     * 设置通道突发量
     * @param channelId 通道ID
     * @param burst 突发量
     */
    public void setBurst(String channelId, long burst) {
        RateLimiter limiter = channelLimiters.get(channelId);
        if (limiter != null) {
            limiter.setBurst(burst);
            logger.info("设置通道 {} 突发量: {}", channelId, burst);
        }
    }

    /**
     * 启动令牌桶填充任务
     */
    private void startRefillTasks() {
        // 每100毫秒填充一次令牌
        scheduler.scheduleAtFixedRate(this::refillTokens, 100, 100, TimeUnit.MILLISECONDS);
    }

    /**
     * 填充令牌
     */
    private void refillTokens() {
        channelLimiters.forEach((channelId, limiter) -> {
            limiter.refill();
        });
    }

    /**
     * 关闭限流管理器
     */
    public void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        logger.info("通道限流管理器已关闭");
    }

    /**
     * 限流器
     * 使用令牌桶算法实现
     */
    public static class RateLimiter {
        private final AtomicLong tokens;
        private volatile long rate; // 每秒令牌数
        private volatile long burst; // 最大令牌数
        private volatile double tokenPerMillis; // 每毫秒生成的令牌数

        /**
         * 构造方法
         * @param rate 速率（每秒令牌数）
         * @param burst 突发量
         */
        public RateLimiter(long rate, long burst) {
            this.tokens = new AtomicLong(burst);
            this.rate = rate;
            this.burst = burst;
            this.tokenPerMillis = (double) rate / 1000.0;
        }

        /**
         * 尝试获取令牌
         * @return 是否成功
         */
        public boolean tryAcquire() {
            long currentTokens = tokens.get();
            if (currentTokens < 1) {
                return false;
            }
            return tokens.compareAndSet(currentTokens, currentTokens - 1);
        }

        /**
         * 填充令牌
         */
        public void refill() {
            long currentTokens = tokens.get();
            long newTokens = (long) Math.min(burst, currentTokens + tokenPerMillis * 100);
            if (newTokens > currentTokens) {
                tokens.compareAndSet(currentTokens, newTokens);
            }
        }

        /**
         * 设置速率
         * @param rate 速率（每秒令牌数）
         */
        public void setRate(long rate) {
            this.rate = rate;
            this.tokenPerMillis = (double) rate / 1000.0;
        }

        /**
         * 设置突发量
         * @param burst 突发量
         */
        public void setBurst(long burst) {
            this.burst = burst;
            // 确保当前令牌数不超过新的突发量
            tokens.updateAndGet(current -> Math.min(current, burst));
        }

        /**
         * 获取当前令牌数
         * @return 当前令牌数
         */
        public long getCurrentTokens() {
            return tokens.get();
        }

        /**
         * 获取速率
         * @return 速率（每秒令牌数）
         */
        public long getRate() {
            return rate;
        }

        /**
         * 获取突发量
         * @return 突发量
         */
        public long getBurst() {
            return burst;
        }
    }
}
