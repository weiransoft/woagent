package com.weiransoft.woagent.business.task.repository;

import com.weiransoft.woagent.business.task.entity.TaskHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 任务历史存储库
 * 用于管理任务历史记录的数据访问
 */
@Repository
public interface TaskHistoryRepository extends JpaRepository<TaskHistoryEntity, String> {

    /**
     * 根据任务ID查找历史记录
     * @param taskId 任务ID
     * @return 历史记录列表
     */
    List<TaskHistoryEntity> findByTaskIdOrderByTimestampDesc(String taskId);

    /**
     * 查找所有历史记录（按时间倒序）
     * @return 历史记录列表
     */
    List<TaskHistoryEntity> findAllByOrderByTimestampDesc();

    /**
     * 根据修改者ID查找历史记录
     * @param modifierId 修改者ID
     * @return 历史记录列表
     */
    List<TaskHistoryEntity> findByModifierIdOrderByTimestampDesc(String modifierId);

    /**
     * 删除指定时间之前的历史记录
     * @param timestamp 时间戳
     * @return 删除的记录数量
     */
    @Query("DELETE FROM TaskHistoryEntity t WHERE t.timestamp < :timestamp")
    int deleteByTimestampBefore(long timestamp);
}