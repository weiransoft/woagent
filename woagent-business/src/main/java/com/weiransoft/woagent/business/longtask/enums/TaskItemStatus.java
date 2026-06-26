package com.weiransoft.woagent.business.longtask.enums;

/**
 * 任务项状态枚举
 * 定义任务清单中单个任务项的状态
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
public enum TaskItemStatus {

    /**
     * 待处理状态 - 任务尚未开始执行
     */
    PENDING,

    /**
     * 进行中状态 - 任务正在被执行
     */
    IN_PROGRESS,

    /**
     * 已完成状态 - 任务已成功完成
     */
    COMPLETED,

    /**
     * 被阻塞状态 - 任务因依赖未完成或其他原因无法执行
     */
    BLOCKED,

    /**
     * 已取消状态 - 任务被用户取消
     */
    CANCELLED
}