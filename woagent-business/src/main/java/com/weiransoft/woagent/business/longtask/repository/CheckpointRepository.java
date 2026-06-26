package com.weiransoft.woagent.business.longtask.repository;

import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.enums.CheckpointStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 检查点数据访问接口
 *
 * 提供检查点的CRUD操作以及按任务ID、状态、时间等条件的查询功能
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Repository
public interface CheckpointRepository extends JpaRepository<Checkpoint, String> {

    /**
     * 根据任务ID查找所有检查点
     *
     * @param taskId 任务ID
     * @return 检查点列表，按创建时间降序排列
     */
    List<Checkpoint> findByTaskIdOrderByCreatedAtDesc(String taskId);

    /**
     * 根据任务ID查找最新的检查点
     *
     * @param taskId 任务ID
     * @return 最新的检查点，如果不存在则返回空
     */
    Optional<Checkpoint> findFirstByTaskIdOrderByCreatedAtDesc(String taskId);

    /**
     * 根据任务ID和状态查找检查点
     *
     * @param taskId 任务ID
     * @param status 检查点状态
     * @return 检查点列表
     */
    List<Checkpoint> findByTaskIdAndStatus(String taskId, CheckpointStatus status);

    /**
     * 根据任务ID和状态查找活跃的检查点
     *
     * @param taskId 任务ID
     * @param status 检查点状态
     * @return 活跃的检查点
     */
    Optional<Checkpoint> findFirstByTaskIdAndStatusOrderByCreatedAtDesc(String taskId, CheckpointStatus status);

    /**
     * 根据检查点ID和任务ID查找检查点
     *
     * @param checkpointId 检查点ID
     * @param taskId 任务ID
     * @return 检查点
     */
    Optional<Checkpoint> findByCheckpointIdAndTaskId(String checkpointId, String taskId);

    /**
     * 查找所有已过期的检查点
     *
     * @param now 当前时间
     * @return 已过期的检查点列表
     */
    @Query("SELECT c FROM Checkpoint c WHERE c.expiresAt IS NOT NULL AND c.expiresAt < :now")
    List<Checkpoint> findExpiredCheckpoints(@Param("now") Instant now);

    /**
     * 查找超过指定时间的检查点
     *
     * @param taskId 任务ID
     * @param beforeTime 指定时间
     * @return 检查点列表
     */
    List<Checkpoint> findByTaskIdAndCreatedAtBefore(String taskId, Instant beforeTime);

    /**
     * 统计任务ID对应的检查点数量
     *
     * @param taskId 任务ID
     * @return 检查点数量
     */
    long countByTaskId(String taskId);

    /**
     * 查找任务ID对应的检查点，按创建时间降序
     *
     * @param taskId 任务ID
     * @param status 检查点状态
     * @return 检查点列表
     */
    List<Checkpoint> findByTaskIdAndStatusOrderByCreatedAtDesc(String taskId, CheckpointStatus status);

    /**
     * 删除任务的所有检查点
     *
     * @param taskId 任务ID
     */
    void deleteByTaskId(String taskId);

    /**
     * 删除超过指定时间的检查点
     *
     * @param beforeTime 指定时间
     * @return 删除的检查点数量
     */
    @Query("DELETE FROM Checkpoint c WHERE c.createdAt < :beforeTime")
    int deleteByCreatedAtBefore(@Param("beforeTime") Instant beforeTime);

    /**
     * 检查检查点是否存在
     *
     * @param checkpointId 检查点ID
     * @return 如果存在返回true
     */
    boolean existsByCheckpointId(String checkpointId);

    /**
     * 根据检查点Hash查找检查点（用于完整性校验）
     *
     * @param checkpointHash 检查点Hash
     * @return 检查点
     */
    Optional<Checkpoint> findByCheckpointHash(String checkpointHash);
}