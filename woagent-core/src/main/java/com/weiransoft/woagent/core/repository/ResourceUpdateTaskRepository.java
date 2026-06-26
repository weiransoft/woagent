package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ResourceUpdateTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * 资源更新任务仓储接口
 * 用于数据库操作
 */
@Repository
public interface ResourceUpdateTaskRepository extends JpaRepository<ResourceUpdateTaskEntity, String> {

    /**
     * 根据资源类型和资源ID查询任务
     * 
     * @param resourceType 资源类型
     * @param resourceId 资源ID
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findByResourceTypeAndResourceId(String resourceType, String resourceId);

    /**
     * 根据提交者ID查询任务
     * 
     * @param submitterId 提交者ID
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findBySubmitterId(String submitterId);

    /**
     * 根据状态查询任务
     * 
     * @param status 任务状态
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findByStatus(String status);

    /**
     * 根据优先级查询任务
     * 
     * @param priority 任务优先级
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findByPriority(Integer priority);

    /**
     * 根据批次ID查询任务
     * 
     * @param batchId 批次ID
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findByBatchId(String batchId);

    /**
     * 根据操作类型查询任务
     * 
     * @param operationType 操作类型
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findByOperationType(String operationType);

    /**
     * 查询待处理任务
     * 
     * @return 任务列表
     */
    @Query("SELECT t FROM ResourceUpdateTaskEntity t WHERE t.status = 'PENDING' ORDER BY t.priority DESC, t.createdAt ASC")
    List<ResourceUpdateTaskEntity> findPendingTasksOrderByPriorityDescAndCreatedAtAsc();

    /**
     * 查询指定时间范围内创建的任务
     * 
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findByCreatedAtBetween(Instant startTime, Instant endTime);

    /**
     * 查询指定时间范围内更新的任务
     * 
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 任务列表
     */
    List<ResourceUpdateTaskEntity> findByUpdatedAtBetween(Instant startTime, Instant endTime);

    /**
     * 查询待处理且优先级大于等于指定优先级的任务
     * 
     * @param priority 任务优先级
     * @return 任务列表
     */
    @Query("SELECT t FROM ResourceUpdateTaskEntity t WHERE t.status = 'PENDING' AND t.priority >= :priority ORDER BY t.priority DESC, t.createdAt ASC")
    List<ResourceUpdateTaskEntity> findPendingTasksWithPriorityGreaterThanOrEqual(@Param("priority") Integer priority);

    /**
     * 查询已批准但未合并的任务
     * 
     * @return 任务列表
     */
    @Query("SELECT t FROM ResourceUpdateTaskEntity t WHERE t.status = 'APPROVED' ORDER BY t.approvedAt ASC")
    List<ResourceUpdateTaskEntity> findApprovedButNotMergedTasks();

    /**
     * 查询有冲突的任务
     * 
     * @return 任务列表
     */
    @Query("SELECT t FROM ResourceUpdateTaskEntity t WHERE t.status = 'CONFLICT' ORDER BY t.updatedAt DESC")
    List<ResourceUpdateTaskEntity> findConflictTasks();

    /**
     * 统计指定资源类型的任务数量
     * 
     * @param resourceType 资源类型
     * @return 任务数量
     */
    @Query("SELECT COUNT(t) FROM ResourceUpdateTaskEntity t WHERE t.resourceType = :resourceType")
    long countByResourceType(@Param("resourceType") String resourceType);

    /**
     * 统计指定状态的任务数量
     * 
     * @param status 任务状态
     * @return 任务数量
     */
    @Query("SELECT COUNT(t) FROM ResourceUpdateTaskEntity t WHERE t.status = :status")
    long countByStatus(@Param("status") String status);

    /**
     * 统计指定提交者的任务数量
     * 
     * @param submitterId 提交者ID
     * @return 任务数量
     */
    @Query("SELECT COUNT(t) FROM ResourceUpdateTaskEntity t WHERE t.submitterId = :submitterId")
    long countBySubmitterId(@Param("submitterId") String submitterId);

    /**
     * 删除指定时间之前已完成的任务
     * 
     * @param beforeTime 时间
     * @return 删除的任务数量
     */
    @Query("DELETE FROM ResourceUpdateTaskEntity t WHERE t.status IN ('MERGED', 'REJECTED') AND t.updatedAt < :beforeTime")
    int deleteCompletedTasksBeforeTime(@Param("beforeTime") Instant beforeTime);
}
