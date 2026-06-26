package com.weiransoft.woagent.core.collaboration;

/**
 * 任务状态枚举
 * 统一的任务状态定义，用于整个系统
 */
public enum TaskStatus {
    /**
     * 待处理
     */
    PENDING,
    /**
     * 等待依赖
     */
    WAITING_FOR_DEPENDENCIES,
    /**
     * 进行中
     */
    IN_PROGRESS,
    /**
     * 已完成
     */
    COMPLETED,
    /**
     * 已取消
     */
    CANCELLED,
    /**
     * 失败
     */
    FAILED,
    /**
     * 阻塞
     */
    BLOCKED
}
