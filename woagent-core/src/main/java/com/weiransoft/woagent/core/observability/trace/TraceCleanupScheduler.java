package com.weiransoft.woagent.core.observability.trace;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Trace 数据清理调度器
 * 定期清理过期的 Trace 数据，优化数据库性能
 */
@Component
public class TraceCleanupScheduler {

    private static final Logger logger = LoggerFactory.getLogger(TraceCleanupScheduler.class);

    private final TraceStore traceStore;

    /**
     * 保留天数，默认 30 天
     */
    @Value("${woagent.observability.trace.retention-days:30}")
    private int retentionDays;

    /**
     * 是否启用定期清理，默认启用
     */
    @Value("${woagent.observability.trace.cleanup.enabled:true}")
    private boolean cleanupEnabled;

    /**
     * 构造方法
     * 
     * @param traceStore 跟踪存储
     */
    public TraceCleanupScheduler(TraceStore traceStore) {
        this.traceStore = traceStore;
        logger.info("Trace 清理调度器初始化完成，保留天数：{} 天", retentionDays);
    }

    /**
     * 每天凌晨 2 点执行清理任务
     * 清理过期的 Trace 数据并优化数据库
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void executeDailyCleanup() {
        if (!cleanupEnabled) {
            logger.debug("Trace 清理功能未启用，跳过清理任务");
            return;
        }

        logger.info("开始执行每日 Trace 数据清理任务，保留天数：{} 天", retentionDays);
        
        try {
            if (traceStore instanceof SQLiteTraceStore) {
                ((SQLiteTraceStore) traceStore).performFullCleanup(retentionDays)
                        .doOnNext(result -> 
                            logger.info("Trace 数据清理完成：{}", result))
                        .onErrorResume(error -> {
                            logger.error("执行 Trace 数据清理失败：{}", error.getMessage(), error);
                            return Mono.empty();
                        })
                        .subscribe();
            } else {
                logger.debug("当前 TraceStore 不支持清理操作: {}", traceStore.getClass().getSimpleName());
            }
        } catch (Exception e) {
            logger.error("调度 Trace 清理任务失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 手动触发清理任务
     * 
     * @param daysToKeep 保留天数
     * @return 清理结果 Mono
     */
    public Mono<SQLiteTraceStore.CleanupResult> triggerManualCleanup(int daysToKeep) {
        logger.info("手动触发 Trace 数据清理任务，保留天数：{} 天", daysToKeep);
        
        if (traceStore instanceof SQLiteTraceStore) {
            return ((SQLiteTraceStore) traceStore).performFullCleanup(daysToKeep)
                    .doOnNext(result -> 
                        logger.info("手动 Trace 数据清理完成：{}", result))
                    .doOnError(error -> 
                        logger.error("手动 Trace 数据清理失败：{}", error.getMessage(), error));
        } else {
            logger.warn("当前 TraceStore 不支持清理操作: {}", traceStore.getClass().getSimpleName());
            return Mono.empty();
        }
    }

    /**
     * 使用默认保留天数手动触发清理任务
     * 
     * @return 清理结果 Mono
     */
    public Mono<SQLiteTraceStore.CleanupResult> triggerManualCleanup() {
        return triggerManualCleanup(retentionDays);
    }
}
