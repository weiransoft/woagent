package com.weiransoft.woagent.business.longtask.repository;

import com.weiransoft.woagent.business.longtask.entity.LongTask;
import com.weiransoft.woagent.business.longtask.enums.LongTaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 长程任务数据访问接口
 *
 * 提供长程任务的CRUD操作以及按状态、Agent等条件的查询功能
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Repository
public interface LongTaskRepository extends JpaRepository<LongTask, String> {

    /**
     * 根据状态查找长程任务
     *
     * @param status 任务状态
     * @return 长程任务列表
     */
    List<LongTask> findByStatus(LongTaskStatus status);

    /**
     * 根据当前Agent查找长程任务
     *
     * @param agentId Agent ID
     * @return 长程任务列表
     */
    List<LongTask> findByCurrentAgentId(String agentId);

    /**
     * 根据当前Agent和状态查找长程任务
     *
     * @param agentId Agent ID
     * @param status 任务状态
     * @return 长程任务列表
     */
    List<LongTask> findByCurrentAgentIdAndStatus(String agentId, LongTaskStatus status);

    /**
     * 根据创建者查找长程任务
     *
     * @param creatorId 创建者
     * @return 长程任务列表
     */
    List<LongTask> findByCreatorId(String creatorId);

    /**
     * 根据任务清单ID查找长程任务
     *
     * @param taskListId 任务清单ID
     * @return 长程任务
     */
    Optional<LongTask> findByTaskListId(String taskListId);

    /**
     * 根据检查点ID查找长程任务
     *
     * @param checkpointId 检查点ID
     * @return 长程任务
     */
    Optional<LongTask> findByCheckpointId(String checkpointId);

    /**
     * 查找所有运行中的长程任务
     *
     * @return 运行中的长程任务列表
     */
    @Query("SELECT t FROM LongTask t WHERE t.status = 'RUNNING' OR t.status = 'PAUSED'")
    List<LongTask> findActiveTasks();

    /**
     * 统计各状态的长程任务数量
     *
     * @param status 任务状态
     * @return 任务数量
     */
    long countByStatus(LongTaskStatus status);

    /**
     * 查找超过指定时间未完成的任务
     *
     * @param beforeTime 指定时间
     * @return 长程任务列表
     */
    @Query("SELECT t FROM LongTask t WHERE t.status IN ('RUNNING', 'PAUSED') " +
           "AND t.startedAt IS NOT NULL AND t.startedAt < :beforeTime")
    List<LongTask> findStaleTasks(@Param("beforeTime") Instant beforeTime);

    /**
     * 根据标题模糊查找长程任务
     *
     * @param title 标题（支持模糊匹配）
     * @return 长程任务列表
     */
    List<LongTask> findByTitleContaining(String title);

    /**
     * 删除所有已完成的任务（超过指定时间的）
     *
     * @param beforeTime 指定时间
     * @return 删除的任务数量
     */
    @Query("DELETE FROM LongTask t WHERE t.status IN ('COMPLETED', 'FAILED', 'CANCELLED') " +
           "AND t.completedAt IS NOT NULL AND t.completedAt < :beforeTime")
    int deleteCompletedTasksBefore(@Param("beforeTime") Instant beforeTime);
}