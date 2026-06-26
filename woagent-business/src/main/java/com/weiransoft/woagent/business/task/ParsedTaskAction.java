package com.weiransoft.woagent.business.task;

import java.util.List;

/**
 * 解析后的任务动作
 */
public class ParsedTaskAction {

    private final TaskActionType actionType;
    private final String title;
    private final String description;
    private final TaskPriority priority;
    private final TaskAssigneeType assigneeType;
    private final List<String> assignees;
    private final List<String> mentions;
    private final boolean isCorrection;
    private final String parentTaskId;

    /**
     * 构造方法
     * @param actionType 任务动作类型
     * @param title 任务标题
     * @param description 任务描述
     * @param priority 任务优先级
     * @param assigneeType 任务分配类型
     * @param assignees 任务分配对象列表
     * @param mentions 提及的用户列表
     * @param isCorrection 是否是任务纠正
     * @param parentTaskId 父任务ID
     */
    public ParsedTaskAction(TaskActionType actionType, String title, String description, TaskPriority priority, TaskAssigneeType assigneeType, List<String> assignees, List<String> mentions, boolean isCorrection, String parentTaskId) {
        this.actionType = actionType;
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.assigneeType = assigneeType;
        this.assignees = assignees;
        this.mentions = mentions;
        this.isCorrection = isCorrection;
        this.parentTaskId = parentTaskId;
    }

    /**
     * 获取任务动作类型
     * @return 任务动作类型
     */
    public TaskActionType getActionType() {
        return actionType;
    }

    /**
     * 获取任务标题
     * @return 任务标题
     */
    public String getTitle() {
        return title;
    }

    /**
     * 获取任务描述
     * @return 任务描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 获取任务优先级
     * @return 任务优先级
     */
    public TaskPriority getPriority() {
        return priority;
    }

    /**
     * 获取任务分配类型
     * @return 任务分配类型
     */
    public TaskAssigneeType getAssigneeType() {
        return assigneeType;
    }

    /**
     * 获取任务分配对象列表
     * @return 任务分配对象列表
     */
    public List<String> getAssignees() {
        return assignees;
    }

    /**
     * 获取提及的用户列表
     * @return 提及的用户列表
     */
    public List<String> getMentions() {
        return mentions;
    }

    /**
     * 是否是任务纠正
     * @return 是否是任务纠正
     */
    public boolean isCorrection() {
        return isCorrection;
    }

    /**
     * 获取父任务ID
     * @return 父任务ID
     */
    public String getParentTaskId() {
        return parentTaskId;
    }
}
