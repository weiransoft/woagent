package com.weiransoft.woagent.business.longtask.repository;

import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 任务项数据访问接口
 *
 * 提供任务项的CRUD操作以及按任务清单ID、状态等条件的查询功能
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Repository
public interface TaskItemRepository extends JpaRepository<TaskItem, String> {

    /**
     * 根据任务清单ID查找所有任务项
     *
     * @param taskListId 任务清单ID
     * @return 任务项列表
     */
    List<TaskItem> findByTaskListId(String taskListId);

    /**
     * 根据任务清单ID查找所有任务项，按优先级排序
     *
     * @param taskListId 任务清单ID
     * @return 任务项列表（按优先级排序）
     */
    List<TaskItem> findByTaskListIdOrderByPriority(String taskListId);

    /**
     * 根据任务清单ID和状态查找任务项
     *
     * @param taskListId 任务清单ID
     * @param status 任务状态
     * @return 任务项列表
     */
    List<TaskItem> findByTaskListIdAndStatus(String taskListId, TaskItemStatus status);

    /**
     * 根据任务清单ID查找待处理的任务项
     *
     * @param taskListId 任务清单ID
     * @return 待处理的任务项列表
     */
    List<TaskItem> findByTaskListIdAndStatusOrderByPriority(String taskListId, TaskItemStatus status);

    /**
     * 根据ID和任务清单ID查找任务项
     *
     * @param taskId 任务ID
     * @param taskListId 任务清单ID
     * @return 任务项
     */
    Optional<TaskItem> findByTaskIdAndTaskListId(String taskId, String taskListId);

    /**
     * 根据任务清单ID统计各状态的任务项数量
     *
     * @param taskListId 任务清单ID
     * @param status 任务状态
     * @return 任务项数量
     */
    long countByTaskListIdAndStatus(String taskListId, TaskItemStatus status);

    /**
     * 根据任务清单ID统计任务项总数
     *
     * @param taskListId 任务清单ID
     * @return 任务项总数
     */
    long countByTaskListId(String taskListId);

    /**
     * 根据任务清单ID删除所有任务项
     *
     * @param taskListId 任务清单ID
     */
    void deleteByTaskListId(String taskListId);

    /**
     * 根据分配Agent查找任务项
     *
     * @param agentId Agent ID
     * @return 任务项列表
     */
    List<TaskItem> findByAssignedAgent(String agentId);

    /**
     * 根据分配Agent和状态查找任务项
     *
     * @param agentId Agent ID
     * @param status 任务状态
     * @return 任务项列表
     */
    List<TaskItem> findByAssignedAgentAndStatus(String agentId, TaskItemStatus status);

    /**
     * 根据分类查找任务项
     *
     * @param category 任务分类
     * @return 任务项列表
     */
    List<TaskItem> findByCategory(String category);

    /**
     * 查找所有待处理且无依赖的任务项（可立即执行）
     *
     * @param taskListId 任务清单ID
     * @return 可执行的任务项列表
     */
    @Query("SELECT t FROM TaskItem t WHERE t.taskListId = :taskListId " +
           "AND t.status = 'PENDING' " +
           "AND (t.dependsOnJson IS NULL OR t.dependsOnJson = '' OR t.dependsOnJson = '[]')")
    List<TaskItem> findExecutableTasks(@Param("taskListId") String taskListId);

    /**
     * 检查任务是否存在
     *
     * @param taskId 任务ID
     * @return 如果存在返回true
     */
    boolean existsByTaskId(String taskId);
}