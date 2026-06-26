package com.weiransoft.woagent.business.longtask.enums;

/**
 * 长程任务状态枚举
 * 定义长程任务在整个生命周期中的状态
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
public enum LongTaskStatus {

    /**
     * 规划中状态 - 任务正在被分解和规划
     */
    PLANNING,

    /**
     * 执行中状态 - 任务正在被Agent执行
     */
    RUNNING,

    /**
     * 已暂停状态 - 任务被用户暂停，可以恢复
     */
    PAUSED,

    /**
     * 已完成状态 - 任务已成功完成
     */
    COMPLETED,

    /**
     * 失败状态 - 任务执行失败
     */
    FAILED,

    /**
     * 已取消状态 - 任务被用户取消
     */
    CANCELLED
}