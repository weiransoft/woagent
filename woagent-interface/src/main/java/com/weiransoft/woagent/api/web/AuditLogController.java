package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.audit.AuditLogService;
import com.weiransoft.woagent.core.entity.AuditLogEntity;
import com.weiransoft.woagent.core.security.RequirePermission;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 审计日志 API 控制器（响应式）
 * 提供审计日志的查询、导出和管理功能
 * 所有方法返回 Mono<ResponseEntity<T>>，阻塞操作运行在 boundedElastic 调度器上
 */
@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private static final Logger logger = LoggerFactory.getLogger(AuditLogController.class);

    @Autowired
    private AuditLogService auditLogService;

    /**
     * 根据 ID 查询审计日志
     * 
     * @param logId 日志 ID
     * @return 审计日志实体
     */
    @GetMapping("/{logId}")
    @RequirePermission("audit:read")
    public Mono<ResponseEntity<AuditLogEntity>> getAuditLogById(@PathVariable String logId) {
        return Mono.fromCallable(() -> {
            Optional<AuditLogEntity> log = auditLogService.getById(logId);
            return log.<ResponseEntity<AuditLogEntity>>map(ResponseEntity::ok)
                    .orElseGet(() -> ResponseEntity.notFound().build());
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据用户 ID 查询审计日志（分页）
     * 
     * @param userId 用户 ID
     * @param page 页码（默认 0）
     * @param size 每页大小（默认 20）
     * @return 分页结果
     */
    @GetMapping("/user/{userId}")
    @RequirePermission("audit:read")
    public Mono<ResponseEntity<Page<AuditLogEntity>>> getAuditLogsByUserId(
            @PathVariable String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Mono.fromCallable(() -> {
            Page<AuditLogEntity> logs = auditLogService.getByUserId(userId, page, size);
            return ResponseEntity.ok(logs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 根据时间范围查询审计日志
     * 
     * @param start 开始时间（ISO 8601 格式）
     * @param end 结束时间（ISO 8601 格式）
     * @param page 页码（默认 0）
     * @param size 每页大小（默认 20）
     * @return 分页结果
     */
    @GetMapping("/time-range")
    @RequirePermission("audit:read")
    public Mono<ResponseEntity<Page<AuditLogEntity>>> getAuditLogsByTimeRange(
            @RequestParam Instant start,
            @RequestParam Instant end,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Mono.fromCallable(() -> {
            Page<AuditLogEntity> logs = auditLogService.getByTimeRange(start, end, page, size);
            return ResponseEntity.ok(logs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 搜索审计日志
     * 
     * @param userId 用户 ID（可选）
     * @param action 操作类型（可选）
     * @param eventType 事件类型（可选）
     * @param objectType 对象类型（可选）
     * @param granted 是否授权（可选）
     * @param start 开始时间（可选）
     * @param end 结束时间（可选）
     * @param page 页码（默认 0）
     * @param size 每页大小（默认 20）
     * @return 分页结果
     */
    @GetMapping("/search")
    @RequirePermission("audit:read")
    public Mono<ResponseEntity<Page<AuditLogEntity>>> searchAuditLogs(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String objectType,
            @RequestParam(required = false) Boolean granted,
            @RequestParam(required = false) Instant start,
            @RequestParam(required = false) Instant end,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Mono.fromCallable(() -> {
            Page<AuditLogEntity> logs = auditLogService.searchLogs(
                userId, action, eventType, objectType, granted, start, end, page, size
            );
            return ResponseEntity.ok(logs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 查询高风险日志
     * 
     * @return 高风险日志列表
     */
    @GetMapping("/high-risk")
    @RequirePermission("audit:admin")
    public Mono<ResponseEntity<List<AuditLogEntity>>> getHighRiskLogs() {
        return Mono.fromCallable(() -> {
            List<AuditLogEntity> logs = auditLogService.getHighRiskLogs();
            return ResponseEntity.ok(logs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 查询授权失败的日志
     * 
     * @return 授权失败日志列表
     */
    @GetMapping("/denied")
    @RequirePermission("audit:read")
    public Mono<ResponseEntity<List<AuditLogEntity>>> getDeniedLogs() {
        return Mono.fromCallable(() -> {
            List<AuditLogEntity> logs = auditLogService.getDeniedLogs();
            return ResponseEntity.ok(logs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 查询最近的审计日志
     * 
     * @param limit 限制数量（默认 50）
     * @return 日志列表
     */
    @GetMapping("/recent")
    @RequirePermission("audit:read")
    public Mono<ResponseEntity<List<AuditLogEntity>>> getRecentLogs(
            @RequestParam(defaultValue = "50") int limit) {
        return Mono.fromCallable(() -> {
            List<AuditLogEntity> logs = auditLogService.getRecentLogs(limit);
            return ResponseEntity.ok(logs);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取统计信息
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 统计信息
     */
    @GetMapping("/statistics")
    @RequirePermission("audit:admin")
    public Mono<ResponseEntity<Map<String, Object>>> getStatistics(
            @RequestParam Instant start,
            @RequestParam Instant end) {
        return Mono.fromCallable(() -> {
            Map<String, Object> stats = auditLogService.getStatistics(start, end);
            return ResponseEntity.ok(stats);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 导出 CSV 格式的审计日志
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return CSV 文件
     */
    @GetMapping("/export/csv")
    @RequirePermission("audit:export")
    public Mono<ResponseEntity<String>> exportToCsv(
            @RequestParam Instant start,
            @RequestParam Instant end) {
        return Mono.fromCallable(() -> {
            String csv = auditLogService.exportToCsv(start, end);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.TEXT_PLAIN);
            headers.set("Content-Disposition", 
                "attachment; filename=\"audit-logs-" + start.toString() + "-" + end.toString() + ".csv\"");
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(csv);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 导出 JSON 格式的审计日志
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return JSON 文件
     */
    @GetMapping("/export/json")
    @RequirePermission("audit:export")
    public Mono<ResponseEntity<String>> exportToJson(
            @RequestParam Instant start,
            @RequestParam Instant end) {
        return Mono.fromCallable(() -> {
            String json = auditLogService.exportToJson(start, end);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Content-Disposition", 
                "attachment; filename=\"audit-logs-" + start.toString() + "-" + end.toString() + ".json\"");
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(json);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 标记日志为已读
     * 
     * @param logId 日志 ID
     * @return 响应
     */
    @PostMapping("/{logId}/read")
    public Mono<ResponseEntity<Void>> markAsRead(@PathVariable String logId) {
        return Mono.fromRunnable(() -> auditLogService.markAsRead(logId))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.just(ResponseEntity.ok().build()));
    }

    /**
     * 批量标记日志为已读
     * 
     * @param logIds 日志 ID 列表
     * @return 响应
     */
    @PostMapping("/read-batch")
    public Mono<ResponseEntity<Void>> markMultipleAsRead(@RequestParam List<String> logIds) {
        return Mono.fromRunnable(() -> auditLogService.markMultipleAsRead(logIds))
                .subscribeOn(Schedulers.boundedElastic())
                .then(Mono.just(ResponseEntity.ok().build()));
    }

    /**
     * 手动触发清理任务
     * 
     * @return 清理的日志数量
     */
    @PostMapping("/cleanup")
    @RequirePermission("audit:admin")
    public Mono<ResponseEntity<Map<String, Object>>> manualCleanup() {
        return Mono.fromCallable(() -> {
            long deletedCount = auditLogService.deleteBefore(Instant.now().minusSeconds(0));
            Map<String, Object> result = Map.of(
                "deletedCount", deletedCount,
                "message", "清理任务执行成功"
            );
            return ResponseEntity.ok(result);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 删除指定天数的日志
     * 
     * @param days 天数
     * @return 响应
     */
    @DeleteMapping("/cleanup/days/{days}")
    @RequirePermission("audit:admin")
    public Mono<ResponseEntity<Map<String, Object>>> cleanupByDays(@PathVariable int days) {
        return Mono.fromCallable(() -> {
            long deletedCount = auditLogService.deleteBefore(Instant.now().minusSeconds(days * 86400L));
            Map<String, Object> result = Map.of(
                "deletedCount", deletedCount,
                "days", days,
                "message", "清理任务执行成功"
            );
            return ResponseEntity.ok(result);
        }).subscribeOn(Schedulers.boundedElastic())
        .onErrorResume(e -> {
            logger.error("清理任务执行失败：{}", e.getMessage(), e);
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                    "error", "清理任务执行失败",
                    "message", e.getMessage()
                )));
        });
    }

    /**
     * 获取当前日志数量统计
     * 
     * @return 统计信息
     */
    @GetMapping("/count")
    public Mono<ResponseEntity<Map<String, Long>>> getCount() {
        return Mono.fromCallable(() -> {
            long totalCount = auditLogService.countByTimeRange(Instant.EPOCH, Instant.now());
            long deniedCount = auditLogService.countDeniedLogs();
            
            return ResponseEntity.ok(Map.of(
                "totalCount", totalCount,
                "deniedCount", deniedCount
            ));
        }).subscribeOn(Schedulers.boundedElastic());
    }
}