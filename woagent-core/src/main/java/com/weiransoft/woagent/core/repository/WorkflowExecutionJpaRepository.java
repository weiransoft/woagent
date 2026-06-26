package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.WorkflowExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 工作流执行记录数据访问接口
 * 提供工作流执行记录的数据库持久化操作
 * 
 * 功能特性：
 * - CRUD 操作：创建、读取、更新、删除
 * - 查询操作：按工作流、阶段、智能体、状态等条件查询
 * - 统计操作：统计执行次数、成功率、平均时长等
 */
@Repository
public interface WorkflowExecutionJpaRepository extends JpaRepository<WorkflowExecutionEntity, String> {

    /**
     * 根据工作流 ID 查询执行记录
     * 
     * @param workflowId 工作流 ID
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByWorkflowId(String workflowId);

    /**
     * 根据工作流 ID 按执行顺序查询执行记录
     * 
     * @param workflowId 工作流 ID
     * @return 执行记录列表
     */
    @Query("SELECT e FROM WorkflowExecutionEntity e WHERE e.workflowId = :workflowId ORDER BY e.executionOrder ASC")
    List<WorkflowExecutionEntity> findByWorkflowIdOrderByExecutionOrder(@Param("workflowId") String workflowId);

    /**
     * 根据阶段 ID 查询执行记录
     * 
     * @param phaseId 阶段 ID
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByPhaseId(String phaseId);

    /**
     * 根据工作流 ID 和阶段 ID 查询执行记录
     * 
     * @param workflowId 工作流 ID
     * @param phaseId 阶段 ID
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByWorkflowIdAndPhaseId(String workflowId, String phaseId);

    /**
     * 根据智能体 ID 查询执行记录
     * 
     * @param agentId 智能体 ID
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByAgentId(String agentId);

    /**
     * 根据智能体 ID 和状态查询执行记录
     * 
     * @param agentId 智能体 ID
     * @param status 状态
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByAgentIdAndStatus(String agentId, String status);

    /**
     * 根据状态查询执行记录
     * 
     * @param status 状态
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByStatus(String status);

    /**
     * 查询运行中的执行记录
     * 
     * @return 运行中的执行记录列表
     */
    @Query("SELECT e FROM WorkflowExecutionEntity e WHERE e.status = 'RUNNING'")
    List<WorkflowExecutionEntity> findRunningExecutions();

    /**
     * 查询失败的执行记录
     * 
     * @return 失败的执行记录列表
     */
    @Query("SELECT e FROM WorkflowExecutionEntity e WHERE e.status = 'FAILED' ORDER BY e.completedAt DESC")
    List<WorkflowExecutionEntity> findFailedExecutions();

    /**
     * 根据父执行 ID 查询子执行记录
     * 
     * @param parentExecutionId 父执行 ID
     * @return 子执行记录列表
     */
    List<WorkflowExecutionEntity> findByParentExecutionId(String parentExecutionId);

    /**
     * 根据工作空间 ID 查询执行记录
     * 
     * @param workspaceId 工作空间 ID
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByWorkspaceId(String workspaceId);

    /**
     * 根据时间范围查询执行记录
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 执行记录列表
     */
    List<WorkflowExecutionEntity> findByStartedAtBetween(Instant start, Instant end);

    /**
     * 根据工作流 ID 和任务 ID 查询执行记录
     * 
     * @param workflowId 工作流 ID
     * @param taskId 任务 ID
     * @return 执行记录
     */
    Optional<WorkflowExecutionEntity> findByWorkflowIdAndTaskId(String workflowId, String taskId);

    /**
     * 统计工作流的执行记录数量
     * 
     * @param workflowId 工作流 ID
     * @return 数量
     */
    long countByWorkflowId(String workflowId);

    /**
     * 统计智能体的执行记录数量
     * 
     * @param agentId 智能体 ID
     * @return 数量
     */
    long countByAgentId(String agentId);

    /**
     * 统计指定状态的执行记录数量
     * 
     * @param status 状态
     * @return 数量
     */
    long countByStatus(String status);

    /**
     * 统计工作流的成功执行数量
     * 
     * @param workflowId 工作流 ID
     * @return 数量
     */
    @Query("SELECT COUNT(e) FROM WorkflowExecutionEntity e WHERE e.workflowId = :workflowId AND e.status = 'COMPLETED'")
    long countSuccessfulByWorkflowId(@Param("workflowId") String workflowId);

    /**
     * 统计工作流的失败执行数量
     * 
     * @param workflowId 工作流 ID
     * @return 数量
     */
    @Query("SELECT COUNT(e) FROM WorkflowExecutionEntity e WHERE e.workflowId = :workflowId AND e.status = 'FAILED'")
    long countFailedByWorkflowId(@Param("workflowId") String workflowId);

    /**
     * 计算工作流的平均执行时长
     * 
     * @param workflowId 工作流 ID
     * @return 平均时长（毫秒）
     */
    @Query("SELECT AVG(e.durationMs) FROM WorkflowExecutionEntity e WHERE e.workflowId = :workflowId AND e.status = 'COMPLETED' AND e.durationMs IS NOT NULL")
    Double calculateAverageDurationByWorkflowId(@Param("workflowId") String workflowId);

    /**
     * 计算智能体的平均执行时长
     * 
     * @param agentId 智能体 ID
     * @return 平均时长（毫秒）
     */
    @Query("SELECT AVG(e.durationMs) FROM WorkflowExecutionEntity e WHERE e.agentId = :agentId AND e.status = 'COMPLETED' AND e.durationMs IS NOT NULL")
    Double calculateAverageDurationByAgentId(@Param("agentId") String agentId);

    /**
     * 计算工作流的总 Token 使用量
     * 
     * @param workflowId 工作流 ID
     * @return Token 使用量
     */
    @Query("SELECT SUM(e.tokenUsage) FROM WorkflowExecutionEntity e WHERE e.workflowId = :workflowId AND e.tokenUsage IS NOT NULL")
    Long calculateTotalTokenUsageByWorkflowId(@Param("workflowId") String workflowId);

    /**
     * 查询超时的执行记录
     * 
     * @param timeoutThreshold 超时阈值时间
     * @return 超时的执行记录列表
     */
    @Query("SELECT e FROM WorkflowExecutionEntity e WHERE e.status = 'RUNNING' AND e.startedAt < :timeoutThreshold")
    List<WorkflowExecutionEntity> findTimedOutExecutions(@Param("timeoutThreshold") Instant timeoutThreshold);

    /**
     * 查询可重试的失败执行记录
     * 
     * @return 可重试的执行记录列表
     */
    @Query("SELECT e FROM WorkflowExecutionEntity e WHERE e.status = 'FAILED' AND e.retryCount < e.maxRetries")
    List<WorkflowExecutionEntity> findRetryableExecutions();

    /**
     * 查询最近完成的执行记录
     * 
     * @param limit 限制数量
     * @return 执行记录列表
     */
    @Query(value = "SELECT e FROM WorkflowExecutionEntity e WHERE e.status = 'COMPLETED' ORDER BY e.completedAt DESC LIMIT :limit")
    List<WorkflowExecutionEntity> findRecentCompletedExecutions(@Param("limit") int limit);

    /**
     * 根据工作流 ID 删除所有执行记录
     * 
     * @param workflowId 工作流 ID
     */
    void deleteByWorkflowId(String workflowId);

    /**
     * 查询并行执行的执行记录
     * 
     * @param workflowId 工作流 ID
     * @return 并行执行的执行记录列表
     */
    @Query("SELECT e FROM WorkflowExecutionEntity e WHERE e.workflowId = :workflowId AND e.parallelExecution = true")
    List<WorkflowExecutionEntity> findParallelExecutionsByWorkflowId(@Param("workflowId") String workflowId);
}
