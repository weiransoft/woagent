package com.weiransoft.woagent.business.task;

import org.springframework.stereotype.Component;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 团队任务同步器，用于管理团队任务的同步和协作
 */
@Component
public class TeamTaskSynchronizer {

    private final Map<String, TeamTaskContext> teamTaskContexts;

    /**
     * 构造方法
     */
    public TeamTaskSynchronizer() {
        this.teamTaskContexts = new ConcurrentHashMap<>();
    }

    /**
     * 同步团队任务状态
     * @param teamId 团队ID
     * @param taskId 任务ID
     * @param status 任务状态
     * @return 同步结果
     */
    public Mono<Boolean> syncTaskStatus(String teamId, String taskId, TaskStatus status) {
        TeamTaskContext context = teamTaskContexts.computeIfAbsent(teamId, k -> new TeamTaskContext());
        return context.updateTaskStatus(taskId, status);
    }

    /**
     * 获取团队任务状态
     * @param teamId 团队ID
     * @param taskId 任务ID
     * @return 任务状态
     */
    public Mono<TaskStatus> getTaskStatus(String teamId, String taskId) {
        TeamTaskContext context = teamTaskContexts.get(teamId);
        if (context != null) {
            return context.getTaskStatus(taskId);
        }
        return Mono.empty();
    }

    /**
     * 获取团队所有任务
     * @param teamId 团队ID
     * @return 任务列表
     */
    public Mono<List<Task>> getTeamTasks(String teamId) {
        TeamTaskContext context = teamTaskContexts.get(teamId);
        if (context != null) {
            return context.getTasks();
        }
        return Mono.just(Collections.emptyList());
    }

    /**
     * 分配团队任务
     * @param teamId 团队ID
     * @param taskId 任务ID
     * @param assignees 分配对象
     * @return 分配结果
     */
    public Mono<Boolean> assignTeamTask(String teamId, String taskId, List<String> assignees) {
        TeamTaskContext context = teamTaskContexts.computeIfAbsent(teamId, k -> new TeamTaskContext());
        return context.assignTask(taskId, assignees);
    }

    /**
     * 团队任务上下文
     */
    private static class TeamTaskContext {
        private final Map<String, TaskStatus> taskStatuses;
        private final Map<String, Task> tasks;

        /**
         * 构造方法
         */
        public TeamTaskContext() {
            this.taskStatuses = new ConcurrentHashMap<>();
            this.tasks = new ConcurrentHashMap<>();
        }

        /**
         * 更新任务状态
         * @param taskId 任务ID
         * @param status 任务状态
         * @return 更新结果
         */
        public Mono<Boolean> updateTaskStatus(String taskId, TaskStatus status) {
            taskStatuses.put(taskId, status);
            // 同时更新任务对象的状态
            Task task = tasks.get(taskId);
            if (task != null) {
                task.setStatus(status);
            }
            return Mono.just(true);
        }

        /**
         * 获取任务状态
         * @param taskId 任务ID
         * @return 任务状态
         */
        public Mono<TaskStatus> getTaskStatus(String taskId) {
            return Mono.justOrEmpty(taskStatuses.get(taskId));
        }

        /**
         * 获取任务列表
         * @return 任务列表
         */
        public Mono<List<Task>> getTasks() {
            return Mono.just(new ArrayList<>(tasks.values()));
        }

        /**
         * 分配任务
         * @param taskId 任务ID
         * @param assignees 分配对象
         * @return 分配结果
         */
        public Mono<Boolean> assignTask(String taskId, List<String> assignees) {
            Task task = tasks.get(taskId);
            if (task != null) {
                task.setBusinessAssigneeTypeEnum(TaskAssigneeType.TEAM);
                task.setAssignees(assignees);
                return Mono.just(true);
            }
            return Mono.just(false);
        }
    }
}
