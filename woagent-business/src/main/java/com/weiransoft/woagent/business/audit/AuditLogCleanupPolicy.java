package com.weiransoft.woagent.business.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 审计日志清理策略
 * 负责定期清理过期的审计日志
 * 
 * 清理策略：
 * - 普通日志：保留 90 天
 * - 系统事件日志：保留 30 天
 * - 高风险日志：保留 180 天
 * - 已读日志：可提前清理
 */
@Component
public class AuditLogCleanupPolicy {

    private static final Logger logger = LoggerFactory.getLogger(AuditLogCleanupPolicy.class);

    @Autowired
    private AuditLogService auditLogService;

    /**
     * 普通日志保留天数（默认 90 天）
     */
    @Value("${audit.log.retention.days:90}")
    private int retentionDays;

    /**
     * 系统事件日志保留天数（默认 30 天）
     */
    @Value("${audit.log.system.event.retention.days:30}")
    private int systemEventRetentionDays;

    /**
     * 高风险日志保留天数（默认 180 天）
     */
    @Value("${audit.log.high.risk.retention.days:180}")
    private int highRiskRetentionDays;

    /**
     * 是否启用自动清理（默认启用）
     */
    @Value("${audit.log.cleanup.enabled:true}")
    private boolean cleanupEnabled;

    /**
     * 每天凌晨 2 点执行清理任务
     * cron 表达式：秒 分 时 日 月 星期
     */
    @Scheduled(cron = "${audit.log.cleanup.cron:0 0 2 * * ?}")
    public void scheduledCleanup() {
        if (!cleanupEnabled) {
            logger.debug("审计日志自动清理已禁用");
            return;
        }

        logger.info("开始执行审计日志清理任务...");
        
        try {
            Instant now = Instant.now();
            
            // 清理普通日志（保留 90 天）
            Instant normalLogCutoff = now.minus(retentionDays, ChronoUnit.DAYS);
            long 普通日志删除数量 = auditLogService.deleteBefore(normalLogCutoff);
            logger.info("清理普通审计日志完成，删除 {} 条记录", 普通日志删除数量);
            
            // 清理系统事件日志（保留 30 天）
            Instant systemEventCutoff = now.minus(systemEventRetentionDays, ChronoUnit.DAYS);
            long 系统事件删除数量 = auditLogService.deleteByEventType("SYSTEM_EVENT", systemEventCutoff);
            logger.info("清理系统事件日志完成，删除 {} 条记录", 系统事件删除数量);
            
            // 统计当前日志数量
            long 剩余日志数量 = auditLogService.countByTimeRange(Instant.EPOCH, now);
            logger.info("审计日志清理任务完成，当前剩余 {} 条日志", 剩余日志数量);
            
        } catch (Exception e) {
            logger.error("审计日志清理任务执行失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 手动触发清理任务
     * 
     * @return 清理的日志数量
     */
    public long manualCleanup() {
        logger.info("手动触发审计日志清理任务...");
        
        Instant now = Instant.now();
        long totalDeleted = 0;
        
        try {
            // 清理普通日志
            Instant normalLogCutoff = now.minus(retentionDays, ChronoUnit.DAYS);
            totalDeleted += auditLogService.deleteBefore(normalLogCutoff);
            
            // 清理系统事件日志
            Instant systemEventCutoff = now.minus(systemEventRetentionDays, ChronoUnit.DAYS);
            totalDeleted += auditLogService.deleteByEventType("SYSTEM_EVENT", systemEventCutoff);
            
            logger.info("手动清理任务完成，共删除 {} 条记录", totalDeleted);
            
        } catch (Exception e) {
            logger.error("手动清理任务执行失败：{}", e.getMessage(), e);
            throw e;
        }
        
        return totalDeleted;
    }

    /**
     * 清理指定天数的日志
     * 
     * @param days 天数
     * @return 清理的日志数量
     */
    public long cleanupByDays(int days) {
        logger.info("清理{}天前的审计日志...", days);
        
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        return auditLogService.deleteBefore(cutoff);
    }

    /**
     * 清理指定类型的事件日志
     * 
     * @param eventType 事件类型
     * @param days 天数
     * @return 清理的日志数量
     */
    public long cleanupByEventType(String eventType, int days) {
        logger.info("清理{}天前的{}类型审计日志...", days, eventType);
        
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        return auditLogService.deleteByEventType(eventType, cutoff);
    }

    // Getters and Setters

    public int getRetentionDays() {
        return retentionDays;
    }

    public void setRetentionDays(int retentionDays) {
        this.retentionDays = retentionDays;
    }

    public int getSystemEventRetentionDays() {
        return systemEventRetentionDays;
    }

    public void setSystemEventRetentionDays(int systemEventRetentionDays) {
        this.systemEventRetentionDays = systemEventRetentionDays;
    }

    public int getHighRiskRetentionDays() {
        return highRiskRetentionDays;
    }

    public void setHighRiskRetentionDays(int highRiskRetentionDays) {
        this.highRiskRetentionDays = highRiskRetentionDays;
    }

    public boolean isCleanupEnabled() {
        return cleanupEnabled;
    }

    public void setCleanupEnabled(boolean cleanupEnabled) {
        this.cleanupEnabled = cleanupEnabled;
    }
}
