package com.weiransoft.woagent.business.task;



/**
 * 任务动作类型枚举
 */
public enum TaskActionType {
    /**
     * 创建任务
     */
    CREATE,
    /**
     * 更新任务
     */
    UPDATE,
    /**
     * 完成任务
     */
    COMPLETE,
    /**
     * 分配任务
     */
    ASSIGN,
    /**
     * 分配给团队
     */
    ASSIGN_TEAM,
    /**
     * 分配给个人
     */
    ASSIGN_INDIVIDUAL,
    /**
     * 纠正任务
     */
    CORRECT,
    /**
     * 纠正个人任务
     */
    CORRECT_INDIVIDUAL
}
