package com.weiransoft.woagent.business.longtask.enums;

/**
 * 检查点状态枚举
 * 定义检查点在整个生命周期中的状态
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
public enum CheckpointStatus {

    /**
     * 活跃状态 - 检查点正在被使用，可以更新
     */
    ACTIVE,

    /**
     * 已完成状态 - 关联的任务已成功完成
     */
    COMPLETED,

    /**
     * 失败状态 - 关联的任务执行失败
     */
    FAILED,

    /**
     * 已过期状态 - 检查点已过期，将被垃圾回收清理
     */
    EXPIRED
}