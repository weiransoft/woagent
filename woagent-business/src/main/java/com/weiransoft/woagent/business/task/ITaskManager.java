package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 任务管理器接口
 * 定义任务管理的核心操作
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public interface ITaskManager {

    /**
     * 处理任务
     * 支持 BOSS 发布任务和 LLM 自动规划分解任务
     * 
     * @param task 任务对象
     * @param agentId 智能体 ID
     * @param isBossTask 是否是 BOSS 发布的任务
     * @return 处理结果
     */
    Mono<TaskProcessingResult> processTask(Task task, String agentId, boolean isBossTask);

    /**
     * 更新任务状态
     * 
     * @param taskId 任务 ID
     * @param status 新状态
     * @param modifierId 修改者 ID
     * @return 更新后的任务
     */
    Mono<Task> updateTaskStatus(String taskId, TaskStatus status, String modifierId);

    /**
     * 分配任务
     * 
     * @param taskId 任务 ID
     * @param assigneeType 分配类型
     * @param assignees 分配对象列表
     * @param modifierId 修改者 ID
     * @return 更新后的任务
     */
    Mono<Task> assignTask(String taskId, TaskAssigneeType assigneeType, List<String> assignees, String modifierId);

    /**
     * 取消任务
     * 
     * @param taskId 任务 ID
     * @param modifierId 修改者 ID
     * @return 更新后的任务
     */
    Mono<Task> cancelTask(String taskId, String modifierId);

    /**
     * 获取任务
     * 
     * @param taskId 任务 ID
     * @return 任务
     */
    Mono<Task> getTask(String taskId);

    /**
     * 列出任务
     * 
     * @param limit 限制数量
     * @return 任务列表
     */
    Mono<List<Task>> listTasks(int limit);

    /**
     * 列出智能体的任务
     * 
     * @param agentId 智能体 ID
     * @param limit 限制数量
     * @return 任务列表
     */
    Mono<List<Task>> listAgentTasks(String agentId, int limit);

    /**
     * 创建资源更新任务
     * 
     * @param taskId 任务 ID
     * @param resourceType 资源类型
     * @param resourceId 资源 ID
     * @param submitterId 提交者 ID
     * @return 创建的任务
     */
    Mono<Task> createResourceUpdateTask(String taskId, String resourceType, String resourceId, String submitterId);

    /**
     * 批量创建资源更新任务
     * 
     * @param tasks 任务列表
     * @param batchId 批次 ID
     * @param submitterId 提交者 ID
     * @return 创建的任务列表
     */
    Mono<List<Task>> createResourceUpdateTasks(List<Task> tasks, String batchId, String submitterId);

    /**
     * 链接审批请求
     * 
     * @param taskId 任务 ID
     * @param approvalRequestId 审批请求 ID
     * @param modifierId 修改者 ID
     * @return 更新后的任务
     */
    Mono<Task> linkApprovalRequest(String taskId, String approvalRequestId, String modifierId);

    /**
     * 标记任务为冲突
     * 
     * @param taskId 任务 ID
     * @param conflictTaskIds 冲突任务 ID
     * @param modifierId 修改者 ID
     * @return 更新后的任务
     */
    Mono<Task> markTaskAsConflict(String taskId, String conflictTaskIds, String modifierId);

    /**
     * 保存任务
     * 
     * @param task 任务
     */
    void saveTask(Task task);

    /**
     * 保存任务列表
     * 
     * @param tasks 任务列表
     */
    void saveTasks(List<Task> tasks);

    /**
     * 更新任务
     * 
     * @param task 任务
     */
    void updateTask(Task task);

    /**
     * 执行任务
     * 
     * @param task 任务
     * @param agentId 智能体 ID
     * @param projectName 项目名称
     * @return 执行结果
     */
    Mono<TaskExecutionResult> executeTask(Task task, String agentId, String projectName);
}
