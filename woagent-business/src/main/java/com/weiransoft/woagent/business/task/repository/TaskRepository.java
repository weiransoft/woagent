package com.weiransoft.woagent.business.task.repository;

import com.weiransoft.woagent.business.task.entity.TaskEntity;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.business.task.TaskPriority;
import com.weiransoft.woagent.business.task.TaskType;
import com.weiransoft.woagent.business.task.TaskAssigneeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 任务仓库接口，用于数据库操作
 */
@Repository
public interface TaskRepository extends JpaRepository<TaskEntity, String> {

    /**
     * 根据状态查询任务
     * @param status 任务状态
     * @return 任务列表
     */
    List<TaskEntity> findByStatus(TaskStatus status);

    /**
     * 根据优先级查询任务
     * @param priority 任务优先级
     * @return 任务列表
     */
    List<TaskEntity> findByPriority(TaskPriority priority);

    /**
     * 根据类型查询任务
     * @param type 任务类型
     * @return 任务列表
     */
    List<TaskEntity> findByType(TaskType type);

    /**
     * 根据分配类型查询任务
     * @param assigneeType 任务分配类型
     * @return 任务列表
     */
    List<TaskEntity> findByAssigneeType(TaskAssigneeType assigneeType);

    /**
     * 根据分配对象查询任务
     * @param assignee 分配对象ID
     * @return 任务列表
     */
    @Query("SELECT t FROM TaskEntity t JOIN t.assignees a WHERE a = :assignee")
    List<TaskEntity> findByAssignee(@Param("assignee") String assignee);

    /**
     * 根据父任务ID查询子任务
     * @param parentTaskId 父任务ID
     * @return 子任务列表
     */
    List<TaskEntity> findByParentTaskId(String parentTaskId);

    /**
     * 根据创建者ID查询任务
     * @param creatorId 创建者ID
     * @return 任务列表
     */
    List<TaskEntity> findByCreatorId(String creatorId);

    /**
     * 查询所有进行中的任务
     * @return 任务列表
     */
    List<TaskEntity> findByStatusIn(List<TaskStatus> statuses);

    /**
     * 查询优先级高于指定优先级的任务
     * @param priority 任务优先级
     * @return 任务列表
     */
    @Query("SELECT t FROM TaskEntity t WHERE t.priority > :priority")
    List<TaskEntity> findByPriorityGreaterThan(@Param("priority") TaskPriority priority);

    /**
     * 查询指定时间范围内创建的任务
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 任务列表
     */
    List<TaskEntity> findByCreatedAtBetween(long startTime, long endTime);
}
