package com.weiransoft.woagent.business.longtask.repository;

import com.weiransoft.woagent.business.longtask.entity.TaskList;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 任务清单数据访问接口
 *
 * 提供任务清单的CRUD操作以及按创建者、状态等条件的查询功能
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Repository
public interface TaskListRepository extends JpaRepository<TaskList, String> {

    /**
     * 根据创建者查找任务清单
     *
     * @param createdBy 创建者
     * @return 任务清单列表
     */
    List<TaskList> findByCreatedBy(String createdBy);

    /**
     * 根据创建者和状态查找任务清单
     *
     * @param createdBy 创建者
     * @param status 状态
     * @return 任务清单列表
     */
    List<TaskList> findByCreatedByAndStatus(String createdBy, String status);

    /**
     * 根据状态查找任务清单
     *
     * @param status 状态
     * @return 任务清单列表
     */
    List<TaskList> findByStatus(String status);

    /**
     * 根据名称模糊查找任务清单
     *
     * @param name 名称（支持模糊匹配）
     * @return 任务清单列表
     */
    List<TaskList> findByNameContaining(String name);

    /**
     * 根据ID和创建者查找任务清单
     *
     * @param taskListId 任务清单ID
     * @param createdBy 创建者
     * @return 任务清单
     */
    Optional<TaskList> findByTaskListIdAndCreatedBy(String taskListId, String createdBy);

    /**
     * 根据关联的长程任务ID查找任务清单
     *
     * @param longTaskId 长程任务ID
     * @return 任务清单
     */
    Optional<TaskList> findByLongTaskId(String longTaskId);

    /**
     * 检查任务清单是否存在
     *
     * @param taskListId 任务清单ID
     * @return 如果存在返回true
     */
    boolean existsByTaskListId(String taskListId);

    /**
     * 根据创建者统计任务清单数量
     *
     * @param createdBy 创建者
     * @return 任务清单数量
     */
    long countByCreatedBy(String createdBy);
}