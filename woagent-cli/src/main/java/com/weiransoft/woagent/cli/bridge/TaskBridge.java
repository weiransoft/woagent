package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.business.task.ITaskManager;
import com.weiransoft.woagent.business.task.Task;
import com.weiransoft.woagent.business.task.TaskAssigneeType;
import com.weiransoft.woagent.business.task.TaskExecutionResult;
import com.weiransoft.woagent.business.task.TaskManager;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 任务服务桥接
 * 精确映射到 TaskManager 接口
 *
 * 审计验证: TaskManager.java (woagent-business)
 * @since 1.0.0
 */
public class TaskBridge {

    private final TaskManager taskManager;

    public TaskBridge(TaskManager taskManager) {
        this.taskManager = taskManager;
    }

    /**
     * CLI: 获取任务
     * 映射: TaskManager.getTask(String taskId)
     *
     * @param taskId 任务ID
     * @return 任务 Mono
     */
    public Mono<Task> getTask(String taskId) {
        return taskManager.getTask(taskId);
    }

    /**
     * CLI: 列出任务
     * 映射: TaskManager.listTasks(int limit)
     *
     * @param limit 返回数量限制
     * @return 任务列表 Mono
     */
    public Mono<List<Task>> listTasks(int limit) {
        return taskManager.listTasks(limit);
    }

    /**
     * CLI: 列出智能体任务
     * 映射: TaskManager.listAgentTasks(String agentId, int limit)
     *
     * @param agentId 智能体ID
     * @param limit 返回数量限制
     * @return 任务列表 Mono
     */
    public Mono<List<Task>> listAgentTasks(String agentId, int limit) {
        return taskManager.listAgentTasks(agentId, limit);
    }

    /**
     * CLI: 更新任务状态
     * 映射: TaskManager.updateTaskStatus(String taskId, TaskStatus status, String modifierId)
     *
     * @param taskId 任务ID
     * @param status 新状态
     * @param modifierId 修改者ID
     * @return 更新后的任务 Mono
     */
    public Mono<Task> updateTaskStatus(String taskId, TaskStatus status, String modifierId) {
        return taskManager.updateTaskStatus(taskId, status, modifierId);
    }

    /**
     * CLI: 分配任务
     * 映射: TaskManager.assignTask(String taskId, TaskAssigneeType type, List<String> assignees, String modifierId)
     *
     * @param taskId 任务ID
     * @param type 分配类型
     * @param assignees 被分配者列表
     * @param modifierId 修改者ID
     * @return 更新后的任务 Mono
     */
    public Mono<Task> assignTask(String taskId, TaskAssigneeType type, List<String> assignees, String modifierId) {
        return taskManager.assignTask(taskId, type, assignees, modifierId);
    }

    /**
     * CLI: 取消任务
     * 映射：TaskManager.cancelTask(String taskId, String modifierId)
     *
     * @param taskId 任务 ID
     * @param modifierId 修改者 ID
     * @return 更新后的任务 Mono
     */
    public Mono<Task> cancelTask(String taskId, String modifierId) {
        return taskManager.cancelTask(taskId, modifierId);
    }

    /**
     * CLI: 执行任务
     * 映射：TaskManager.executeTask(Task task, String agentId, String projectName)
     *
     * @param task 任务
     * @param agentId 智能体 ID
     * @param projectName 项目名称
     * @return 执行结果 Mono
     */
    public Mono<TaskExecutionResult> executeTask(Task task, String agentId, String projectName) {
        return taskManager.executeTask(task, agentId, projectName);
    }

    /**
     * CLI: 保存任务（用于更新任务任意字段）
     * 
     * @param task 任务对象
     */
    public void saveTask(Task task) {
        taskManager.saveTask(task);
    }

    /**
     * CLI: 更新任务标题
     * 
     * @param taskId 任务 ID
     * @param title 新标题
     * @param modifierId 修改者 ID
     * @return 更新后的任务 Mono
     */
    public Mono<Task> updateTaskTitle(String taskId, String title, String modifierId) {
        return taskManager.getTask(taskId)
            .map(task -> {
                task.setTitle(title);
                taskManager.updateTask(task);
                return task;
            });
    }

    /**
     * CLI: 更新任务描述
     * 
     * @param taskId 任务 ID
     * @param description 新描述
     * @param modifierId 修改者 ID
     * @return 更新后的任务 Mono
     */
    public Mono<Task> updateTaskDescription(String taskId, String description, String modifierId) {
        return taskManager.getTask(taskId)
            .map(task -> {
                task.setDescription(description);
                taskManager.updateTask(task);
                return task;
            });
    }

    /**
     * CLI: 更新任务优先级
     * 
     * @param taskId 任务 ID
     * @param priority 新优先级
     * @param modifierId 修改者 ID
     * @return 更新后的任务 Mono
     */
    public Mono<Task> updateTaskPriority(String taskId, int priority, String modifierId) {
        return taskManager.getTask(taskId)
            .map(task -> {
                task.setPriority(priority);
                taskManager.updateTask(task);
                return task;
            });
    }

    /**
     * 获取 TaskManager 实例
     * 供 CLI 意图直接调用任务管理功能
     *
     * @return TaskManager 实例
     */
    public TaskManager getTaskManager() {
        return taskManager;
    }
}