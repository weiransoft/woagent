package com.weiransoft.woagent.business.longtask.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 任务清单实体
 * 表示一个包含多个任务项的任务清单
 *
 * 功能说明：
 * 1. 任务清单创建 - 创建新的任务清单
 * 2. 任务项管理 - 管理清单中的任务项
 * 3. 进度跟踪 - 跟踪整体进度
 * 4. Markdown导出 - 导出为Markdown格式
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Entity
@Table(name = "task_lists")
public class TaskList {

    /** 任务清单唯一标识 */
    @Id
    @Column(name = "id", nullable = false, unique = true, length = 64)
    private String taskListId;

    /** 任务清单名称 */
    @Column(name = "name", nullable = false, length = 255)
    private String name;

    /** 任务清单描述 */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** 清单状态 */
    @Column(name = "status", length = 32)
    private String status;

    /** 创建者 */
    @Column(name = "created_by", length = 64)
    private String createdBy;

    /** 创建时间 */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** 更新时间 */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** 总预估工时 */
    @Column(name = "total_hours")
    private double totalHours;

    /** 已完成工时 */
    @Column(name = "completed_hours")
    private double completedHours;

    /** 关联的长程任务ID */
    @Column(name = "long_task_id", length = 64)
    private String longTaskId;

    // ==================== 构造函数 ====================

    /**
     * 默认构造函数
     * JPA要求
     */
    public TaskList() {
        this.status = "active";
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.totalHours = 0.0;
        this.completedHours = 0.0;
    }

    /**
     * 基础构造函数
     *
     * @param taskListId 任务清单ID
     * @param name 任务清单名称
     */
    public TaskList(String taskListId, String name) {
        this();
        this.taskListId = taskListId;
        this.name = name;
    }

    // ==================== 业务方法 ====================

    /**
     * 计算进度百分比
     *
     * @return 完成百分比 (0-100)
     */
    public double calculateProgress() {
        if (totalHours <= 0) {
            return 0.0;
        }
        return (completedHours / totalHours) * 100;
    }

    /**
     * 更新总工时
     *
     * @param hours 新的总工时
     */
    public void updateTotalHours(double hours) {
        this.totalHours = Math.max(0, hours);
        this.updatedAt = Instant.now();
    }

    /**
     * 更新已完成工时
     *
     * @param hours 新的已完成工时
     */
    public void updateCompletedHours(double hours) {
        this.completedHours = Math.max(0, Math.min(hours, totalHours));
        this.updatedAt = Instant.now();
    }

    /**
     * 添加工时到已完成
     *
     * @param hours 要添加的工时
     */
    public void addCompletedHours(double hours) {
        this.completedHours = Math.min(completedHours + hours, totalHours);
        this.updatedAt = Instant.now();
    }

    /**
     * 标记清单为完成
     */
    public void markCompleted() {
        this.status = "completed";
        this.completedHours = totalHours;
        this.updatedAt = Instant.now();
    }

    /**
     * 标记清单为归档
     */
    public void markArchived() {
        this.status = "archived";
        this.updatedAt = Instant.now();
    }

    /**
     * 生成Markdown格式的清单内容
     *
     * @return Markdown格式字符串
     */
    public String toMarkdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(name).append("\n\n");
        if (description != null && !description.isEmpty()) {
            sb.append(description).append("\n\n");
        }
        sb.append("进度: ").append(String.format("%.1f", calculateProgress())).append("%\n");
        sb.append("工时: ").append(completedHours).append("/").append(totalHours).append(" 小时\n\n");
        return sb.toString();
    }

    // ==================== Getters and Setters ====================

    public String getTaskListId() {
        return taskListId;
    }

    public void setTaskListId(String taskListId) {
        this.taskListId = taskListId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public double getTotalHours() {
        return totalHours;
    }

    public void setTotalHours(double totalHours) {
        this.totalHours = totalHours;
    }

    public double getCompletedHours() {
        return completedHours;
    }

    public void setCompletedHours(double completedHours) {
        this.completedHours = completedHours;
    }

    public String getLongTaskId() {
        return longTaskId;
    }

    public void setLongTaskId(String longTaskId) {
        this.longTaskId = longTaskId;
    }

    /**
     * 生成任务清单摘要信息
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format("TaskList[id=%s, name=%s, status=%s, progress=%.1f%%]",
                taskListId, name, status, calculateProgress());
    }
}