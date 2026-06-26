package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.WorkflowEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 工作流数据访问接口
 * 提供工作流实体的数据库持久化操作
 * 
 * 功能特性：
 * - CRUD 操作：创建、读取、更新、删除
 * - 查询操作：按状态、工作空间、创建者等条件查询
 * - 统计操作：统计各状态工作流数量
 */
@Repository
public interface WorkflowJpaRepository extends JpaRepository<WorkflowEntity, String> {

    /**
     * 根据状态查询工作流
     * 
     * @param status 状态
     * @return 工作流列表
     */
    List<WorkflowEntity> findByStatus(String status);

    /**
     * 根据工作空间 ID 查询工作流
     * 
     * @param workspaceId 工作空间 ID
     * @return 工作流列表
     */
    List<WorkflowEntity> findByWorkspaceId(String workspaceId);

    /**
     * 根据工作空间 ID 和状态查询工作流
     * 
     * @param workspaceId 工作空间 ID
     * @param status 状态
     * @return 工作流列表
     */
    List<WorkflowEntity> findByWorkspaceIdAndStatus(String workspaceId, String status);

    /**
     * 根据创建者查询工作流
     * 
     * @param createdBy 创建者 ID
     * @return 工作流列表
     */
    List<WorkflowEntity> findByCreatedBy(String createdBy);

    /**
     * 根据创建者和状态查询工作流
     * 
     * @param createdBy 创建者 ID
     * @param status 状态
     * @return 工作流列表
     */
    List<WorkflowEntity> findByCreatedByAndStatus(String createdBy, String status);

    /**
     * 查询运行中的工作流
     * 
     * @return 运行中的工作流列表
     */
    @Query("SELECT w FROM WorkflowEntity w WHERE w.status = 'RUNNING'")
    List<WorkflowEntity> findRunningWorkflows();

    /**
     * 查询已完成的非终态工作流
     * 
     * @return 非终态工作流列表
     */
    @Query("SELECT w FROM WorkflowEntity w WHERE w.status NOT IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    List<WorkflowEntity> findActiveWorkflows();

    /**
     * 根据工作流 ID 和状态查询
     * 
     * @param workflowId 工作流 ID
     * @param status 状态
     * @return 工作流实体
     */
    Optional<WorkflowEntity> findByWorkflowIdAndStatus(String workflowId, String status);

    /**
     * 查询指定时间后创建的工作流
     * 
     * @param createdAt 创建时间
     * @return 工作流列表
     */
    List<WorkflowEntity> findByCreatedAtAfter(Instant createdAt);

    /**
     * 查询指定时间范围内创建的工作流
     * 
     * @param start 开始时间
     * @param end 结束时间
     * @return 工作流列表
     */
    List<WorkflowEntity> findByCreatedAtBetween(Instant start, Instant end);

    /**
     * 查询超时的工作流
     * 
     * @param timeoutThreshold 超时阈值时间
     * @return 超时的工作流列表
     */
    @Query("SELECT w FROM WorkflowEntity w WHERE w.status = 'RUNNING' AND w.startedAt < :timeoutThreshold")
    List<WorkflowEntity> findTimedOutWorkflows(@Param("timeoutThreshold") Instant timeoutThreshold);

    /**
     * 统计指定状态的工作流数量
     * 
     * @param status 状态
     * @return 数量
     */
    long countByStatus(String status);

    /**
     * 统计工作空间中的工作流数量
     * 
     * @param workspaceId 工作空间 ID
     * @return 数量
     */
    long countByWorkspaceId(String workspaceId);

    /**
     * 统计创建者的工作流数量
     * 
     * @param createdBy 创建者 ID
     * @return 数量
     */
    long countByCreatedBy(String createdBy);

    /**
     * 检查工作流 ID 是否存在
     * 
     * @param workflowId 工作流 ID
     * @return 是否存在
     */
    boolean existsByWorkflowId(String workflowId);

    /**
     * 查询优先级高于指定值的工作流
     * 
     * @param priority 优先级阈值
     * @return 工作流列表
     */
    @Query("SELECT w FROM WorkflowEntity w WHERE w.priority > :priority ORDER BY w.priority DESC")
    List<WorkflowEntity> findByPriorityGreaterThan(@Param("priority") Integer priority);

    /**
     * 查询待处理的按优先级排序的工作流
     * 
     * @return 工作流列表
     */
    @Query("SELECT w FROM WorkflowEntity w WHERE w.status = 'PENDING' ORDER BY w.priority DESC, w.createdAt ASC")
    List<WorkflowEntity> findPendingWorkflowsOrderByPriority();
}
