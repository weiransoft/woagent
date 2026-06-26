package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * 审计日志数据访问接口
 * 提供审计日志实体的数据库持久化操作
 * 
 * 功能特性：
 * - CRUD 操作：创建、读取、删除
 * - 查询操作：按用户、操作、资源、时间等条件查询
 * - 统计操作：统计审计事件
 */
@Repository
public interface AuditLogJpaRepository extends JpaRepository<AuditLogEntity, String> {

    /**
     * 根据用户 ID 查询审计日志
     * 
     * @param userId 用户 ID
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByUserId(String userId);

    /**
     * 根据用户 ID 和时间范围查询审计日志
     * 
     * @param userId 用户 ID
     * @param start 开始时间
     * @param end 结束时间
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByUserIdAndTimestampBetween(String userId, Instant start, Instant end);

    /**
     * 根据操作类型查询审计日志
     * 
     * @param action 操作类型
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByAction(String action);

    /**
     * 根据资源查询审计日志
     * 
     * @param resource 资源
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByResource(String resource);

    /**
     * 根据资源前缀查询审计日志
     * 
     * @param resourcePrefix 资源前缀
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByResourceStartingWith(String resourcePrefix);

    /**
     * 根据授权状态查询审计日志
     * 
     * @param granted 是否授权
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByGranted(boolean granted);

    /**
     * 查询授权失败的审计日志
     * 
     * @return 授权失败的审计日志列表
     */
    @Query("SELECT a FROM AuditLogEntity a WHERE a.granted = false ORDER BY a.timestamp DESC")
    List<AuditLogEntity> findDeniedLogs();

    /**
     * 根据风险等级查询审计日志
     * 
     * @param riskLevel 风险等级
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByRiskLevel(String riskLevel);

    /**
     * 查询高风险和关键风险的审计日志
     * 
     * @return 高风险审计日志列表
     */
    @Query("SELECT a FROM AuditLogEntity a WHERE a.riskLevel IN ('HIGH', 'CRITICAL') ORDER BY a.timestamp DESC")
    List<AuditLogEntity> findHighRiskLogs();

    /**
     * 根据时间范围查询审计日志
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByTimestampBetween(Instant start, Instant end);

    /**
     * 根据时间范围查询审计日志（按时间倒序）
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 审计日志列表
     */
    @Query("SELECT a FROM AuditLogEntity a WHERE a.timestamp BETWEEN :start AND :end ORDER BY a.timestamp DESC")
    List<AuditLogEntity> findByTimestampBetweenOrderByTimestampDesc(@Param("start") Instant start, @Param("end") Instant end);

    /**
     * 根据工作空间 ID 查询审计日志
     * 
     * @param workspaceId 工作空间 ID
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByWorkspaceId(String workspaceId);

    /**
     * 根据会话 ID 查询审计日志
     * 
     * @param sessionId 会话 ID
     * @return 审计日志列表
     */
    List<AuditLogEntity> findBySessionId(String sessionId);

    /**
     * 根据请求 ID 查询审计日志
     * 
     * @param requestId 请求 ID
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByRequestId(String requestId);

    /**
     * 根据用户 ID 和操作类型查询审计日志
     * 
     * @param userId 用户 ID
     * @param action 操作类型
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByUserIdAndAction(String userId, String action);

    /**
     * 根据用户 ID 和授权状态查询审计日志
     * 
     * @param userId 用户 ID
     * @param granted 是否授权
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByUserIdAndGranted(String userId, boolean granted);

    /**
     * 统计用户的审计日志数量
     * 
     * @param userId 用户 ID
     * @return 数量
     */
    long countByUserId(String userId);

    /**
     * 统计指定操作的审计日志数量
     * 
     * @param action 操作类型
     * @return 数量
     */
    long countByAction(String action);

    /**
     * 统计授权失败的审计日志数量
     * 
     * @return 数量
     */
    @Query("SELECT COUNT(a) FROM AuditLogEntity a WHERE a.granted = false")
    long countDeniedLogs();

    /**
     * 统计指定时间范围内的审计日志数量
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 数量
     */
    long countByTimestampBetween(Instant start, Instant end);

    /**
     * 查询最近的审计日志
     * 
     * @param limit 限制数量
     * @return 审计日志列表
     */
    @Query(value = "SELECT a FROM AuditLogEntity a ORDER BY a.timestamp DESC LIMIT :limit")
    List<AuditLogEntity> findRecentLogs(@Param("limit") int limit);

    /**
     * 根据来源系统查询审计日志
     * 
     * @param sourceSystem 来源系统
     * @return 审计日志列表
     */
    List<AuditLogEntity> findBySourceSystem(String sourceSystem);

    /**
     * 根据多个条件查询审计日志
     * 
     * @param userId 用户 ID（可选）
     * @param action 操作类型（可选）
     * @param granted 是否授权（可选）
     * @param start 开始时间（可选）
     * @param end 结束时间（可选）
     * @return 审计日志列表
     */
    @Query("SELECT a FROM AuditLogEntity a WHERE " +
           "(:userId IS NULL OR a.userId = :userId) AND " +
           "(:action IS NULL OR a.action = :action) AND " +
           "(:granted IS NULL OR a.granted = :granted) AND " +
           "(:start IS NULL OR a.timestamp >= :start) AND " +
           "(:end IS NULL OR a.timestamp <= :end) " +
           "ORDER BY a.timestamp DESC")
    List<AuditLogEntity> searchLogs(
            @Param("userId") String userId,
            @Param("action") String action,
            @Param("granted") Boolean granted,
            @Param("start") Instant start,
            @Param("end") Instant end);
}
