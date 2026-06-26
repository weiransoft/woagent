package com.weiransoft.woagent.core.repository.r2dbc;

import com.weiransoft.woagent.core.entity.r2dbc.AuditLogEntityR2dbc;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Collection;

/**
 * 审计日志响应式仓库
 * 提供非阻塞的审计日志访问能力，专为高频写入场景优化
 * 
 * 与 JPA 版 {@link com.weiransoft.woagent.core.repository.AuditLogJpaRepository} 共存
 */
@Repository
public interface ReactiveAuditLogRepository extends R2dbcRepository<AuditLogEntityR2dbc, String> {

    /**
     * 根据用户 ID 查询审计日志
     */
    Flux<AuditLogEntityR2dbc> findByUserId(@Param("userId") String userId);

    /**
     * 根据用户 ID 和时间范围查询
     */
    Flux<AuditLogEntityR2dbc> findByUserIdAndTimestampBetween(@Param("userId") String userId, @Param("start") Instant start, @Param("end") Instant end);

    /**
     * 根据操作类型查询
     */
    Flux<AuditLogEntityR2dbc> findByAction(@Param("action") String action);

    /**
     * 根据资源查询
     */
    Flux<AuditLogEntityR2dbc> findByResource(@Param("resource") String resource);

    /**
     * 根据资源前缀查询
     */
    Flux<AuditLogEntityR2dbc> findByResourceStartingWith(@Param("resourcePrefix") String resourcePrefix);

    /**
     * 根据授权状态查询
     */
    Flux<AuditLogEntityR2dbc> findByGranted(@Param("granted") boolean granted);

    /**
     * 查询授权失败的审计日志（按时间倒序）
     */
    @Query("SELECT * FROM audit_logs WHERE granted = false ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> findDeniedLogs();

    /**
     * 根据风险等级查询
     */
    Flux<AuditLogEntityR2dbc> findByRiskLevel(@Param("riskLevel") String riskLevel);

    /**
     * 查询高风险日志
     */
    @Query("SELECT * FROM audit_logs WHERE risk_level IN ('HIGH', 'CRITICAL') ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> findHighRiskLogs();

    /**
     * 根据时间范围查询（按时间倒序）
     */
    @Query("SELECT * FROM audit_logs WHERE timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> findByTimestampBetweenOrderByTimestampDesc(@Param("start") Instant start, @Param("end") Instant end);

    /**
     * 根据工作空间 ID 查询
     */
    Flux<AuditLogEntityR2dbc> findByWorkspaceId(@Param("workspaceId") String workspaceId);

    /**
     * 根据会话 ID 查询
     */
    Flux<AuditLogEntityR2dbc> findBySessionId(@Param("sessionId") String sessionId);

    /**
     * 根据请求 ID 查询
     */
    Flux<AuditLogEntityR2dbc> findByRequestId(@Param("requestId") String requestId);

    /**
     * 根据用户 ID 和授权状态查询
     */
    Flux<AuditLogEntityR2dbc> findByUserIdAndGranted(@Param("userId") String userId, @Param("granted") boolean granted);

    /**
     * 统计用户的审计日志数量
     */
    Mono<Long> countByUserId(@Param("userId") String userId);

    /**
     * 统计授权失败的审计日志数量
     */
    @Query("SELECT COUNT(*) FROM audit_logs WHERE granted = false")
    Mono<Long> countDeniedLogs();

    /**
     * 统计指定时间范围内的审计日志数量
     */
    Mono<Long> countByTimestampBetween(@Param("start") Instant start, @Param("end") Instant end);

    /**
     * 查询最近的审计日志
     */
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT :limit")
    Flux<AuditLogEntityR2dbc> findRecentLogs(@Param("limit") int limit);

    /**
     * 标记日志为已读
     */
    @Query("UPDATE audit_logs SET is_read = true WHERE log_id = :logId")
    Mono<Integer> markAsRead(@Param("logId") String logId);

    /**
     * 批量标记日志为已读
     * 
     * 注意：调用方应在传入前将 logIds 切分到安全大小（推荐单次不超过 500 条）
     * 以避免超出数据库 prepared statement 的参数上限（如 PostgreSQL 32767）
     */
    @Query("UPDATE audit_logs SET is_read = true WHERE log_id IN (:logIds)")
    Mono<Integer> markMultipleAsRead(@Param("logIds") Iterable<String> logIds);

    /**
     * 删除指定时间之前的日志
     */
    @Query("DELETE FROM audit_logs WHERE timestamp < :before")
    Mono<Long> deleteByTimestampBefore(@Param("before") Instant before);

    /**
     * 统计指定操作的审计日志数量
     */
    Mono<Long> countByAction(@Param("action") String action);

    /**
     * 多条件搜索（注意 R2DBC 不支持 JPA 的 IS NULL OR 语法）
     * 使用 COALESCE 实现 NULL-safe 多条件过滤
     */
    @Query("SELECT * FROM audit_logs WHERE " +
           "user_id = COALESCE(:userId, user_id) AND " +
           "action = COALESCE(:action, action) AND " +
           "granted = COALESCE(:granted, granted) AND " +
           "timestamp >= COALESCE(:start, timestamp) AND " +
           "timestamp <= COALESCE(:end, timestamp) " +
           "ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> searchLogs(
            @Param("userId") String userId,
            @Param("action") String action,
            @Param("granted") Boolean granted,
            @Param("start") Instant start,
            @Param("end") Instant end);

    /**
     * 根据用户 ID 查询并按时间倒序排列
     */
    @Query("SELECT * FROM audit_logs WHERE user_id = :userId ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> findByUserIdOrderByTimestampDesc(@Param("userId") String userId);

    /**
     * 根据用户 ID 分页查询并按时间倒序排列
     *
     * @param userId 用户 ID
     * @param limit  每页条数
     * @param offset 偏移量
     * @return 审计日志列表
     */
    @Query("SELECT * FROM audit_logs WHERE user_id = :userId ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
    Flux<AuditLogEntityR2dbc> findByUserIdOrderByTimestampDesc(
            @Param("userId") String userId,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * 根据工作空间 ID 和时间范围查询并按时间倒序排列
     */
    @Query("SELECT * FROM audit_logs WHERE workspace_id = :workspaceId AND " +
           "timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> findByWorkspaceIdAndTimestampBetween(
            @Param("workspaceId") String workspaceId,
            @Param("start") Instant start,
            @Param("end") Instant end);

    /**
     * 根据操作类型和时间范围查询并按时间倒序排列
     */
    @Query("SELECT * FROM audit_logs WHERE action = :action AND " +
           "timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> findByActionAndTimestampBetween(
            @Param("action") String action,
            @Param("start") Instant start,
            @Param("end") Instant end);

    /**
     * 根据风险等级和时间起始点查询并按时间倒序排列
     */
    @Query("SELECT * FROM audit_logs WHERE risk_level = :riskLevel AND " +
           "timestamp > :start ORDER BY timestamp DESC")
    Flux<AuditLogEntityR2dbc> findByRiskLevelAndTimestampGreaterThan(
            @Param("riskLevel") String riskLevel,
            @Param("start") Instant start);

    /**
     * 统计指定风险等级自某时刻起的日志数量
     */
    @Query("SELECT COUNT(*) FROM audit_logs WHERE risk_level = :riskLevel AND timestamp > :start")
    Mono<Long> countByRiskLevelAndTimestampGreaterThan(
            @Param("riskLevel") String riskLevel,
            @Param("start") Instant start);

    /**
     * 统计指定用户自某时刻起的日志数量
     */
    @Query("SELECT COUNT(*) FROM audit_logs WHERE user_id = :userId AND timestamp >= :start")
    Mono<Long> countByUserIdSince(@Param("userId") String userId, @Param("start") Instant start);

    /**
     * 统计 HIGH / CRITICAL 风险等级自某时刻起的日志数量
     */
    @Query("SELECT COUNT(*) FROM audit_logs WHERE risk_level IN ('HIGH', 'CRITICAL') AND timestamp >= :start")
    Mono<Long> countHighRiskSince(@Param("start") Instant start);

    /**
     * 删除指定时间之前的日志
     * 与 deleteByTimestampBefore 语义等价，使用设计文档约定命名
     */
    @Query("DELETE FROM audit_logs WHERE timestamp < :cutoffTime")
    Mono<Long> deleteOlderThan(@Param("cutoffTime") Instant cutoffTime);

    /**
     * 批量插入审计日志
     * 默认复用 R2dbcRepository 的 saveAll，便于后续替换为自定义多值 INSERT
     *
     * @param entities 审计日志实体集合
     * @return 保存后的实体流
     */
    default Flux<AuditLogEntityR2dbc> batchInsert(Collection<AuditLogEntityR2dbc> entities) {
        return saveAll(entities);
    }
}