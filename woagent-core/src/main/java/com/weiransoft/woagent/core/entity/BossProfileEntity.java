package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * BOSS 画像实体
 * 存储 BOSS 用户的个性化配置和特征信息
 */
@Entity
@Table(name = "boss_profiles", indexes = {
    @Index(name = "idx_boss_user_id", columnList = "user_id"),
    @Index(name = "idx_boss_active", columnList = "active")
})
public class BossProfileEntity {

    /**
     * BOSS 用户唯一标识（关联 User 实体的 ID）
     */
    @Id
    @Column(name = "user_id", length = 36)
    private String userId;

    /**
     * BOSS 用户名称
     */
    @Column(name = "name", length = 200)
    private String name;

    /**
     * 决策风格
     * QUICK: 快速决策
     * DEEP_ANALYSIS: 深度分析
     * COLLABORATIVE: 团队协作
     * DATA_DRIVEN: 数据驱动
     * INTUITIVE: 直觉导向
     */
    @Column(name = "decision_style", length = 50)
    private String decisionStyle;

    /**
     * 沟通偏好列表（JSON 格式存储）
     * 例如：["简洁", "直接", "数据导向"]
     */
    @Column(name = "communication_preferences", columnDefinition = "TEXT")
    private String communicationPreferences;

    /**
     * 工作习惯列表（JSON 格式存储）
     * 例如：["早起", "午休后处理重要决策"]
     */
    @Column(name = "work_habits", columnDefinition = "TEXT")
    private String workHabits;

    /**
     * 任务优先级规则（JSON 格式存储）
     * 例如：{"紧急任务": 1, "重要任务": 2, "常规任务": 5}
     */
    @Column(name = "task_priorities", columnDefinition = "TEXT")
    private String taskPriorities;

    /**
     * 响应时间期望
     * 例如：{"紧急": "1小时内", "重要": "4小时内", "常规": "24小时内"}
     */
    @Column(name = "response_time_expectations", columnDefinition = "TEXT")
    private String responseTimeExpectations;

    /**
     * 禁忌话题列表（JSON 格式存储）
     * 例如：["政治", "宗教", "个人隐私"]
     */
    @Column(name = "forbidden_topics", columnDefinition = "TEXT")
    private String forbiddenTopics;

    /**
     * 偏好的语言风格
     * 例如：正式、简洁、技术化、口语化
     */
    @Column(name = "preferred_language_style", length = 50)
    private String preferredLanguageStyle;

    /**
     * 偏好的报告格式
     * 例如：详细、概要、图表、纯文本
     */
    @Column(name = "preferred_report_format", length = 50)
    private String preferredReportFormat;

    /**
     * 是否为活跃的 BOSS 画像
     */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * 最后更新时间
     */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * 版本号（用于乐观锁）
     */
    @Version
    @Column(name = "version")
    private Long version;

    /**
     * 构造函数
     */
    public BossProfileEntity() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 构造函数
     *
     * @param userId 用户ID
     */
    public BossProfileEntity(String userId) {
        this();
        this.userId = userId;
    }

    /**
     * 更新时间戳
     */
    public void updateTimestamp() {
        this.updatedAt = Instant.now();
    }

    // Getters and Setters

    /**
     * 获取用户ID
     *
     * @return 用户ID
     */
    public String getUserId() {
        return userId;
    }

    /**
     * 设置用户ID
     *
     * @param userId 用户ID
     */
    public void setUserId(String userId) {
        this.userId = userId;
        updateTimestamp();
    }

    /**
     * 获取 BOSS 名称
     *
     * @return 名称
     */
    public String getName() {
        return name;
    }

    /**
     * 设置 BOSS 名称
     *
     * @param name 名称
     */
    public void setName(String name) {
        this.name = name;
        updateTimestamp();
    }

    /**
     * 获取决策风格
     *
     * @return 决策风格
     */
    public String getDecisionStyle() {
        return decisionStyle;
    }

    /**
     * 设置决策风格
     *
     * @param decisionStyle 决策风格
     */
    public void setDecisionStyle(String decisionStyle) {
        this.decisionStyle = decisionStyle;
        updateTimestamp();
    }

    /**
     * 获取沟通偏好列表
     *
     * @return 沟通偏好（JSON 格式）
     */
    public String getCommunicationPreferences() {
        return communicationPreferences;
    }

    /**
     * 设置沟通偏好列表
     *
     * @param communicationPreferences 沟通偏好（JSON 格式）
     */
    public void setCommunicationPreferences(String communicationPreferences) {
        this.communicationPreferences = communicationPreferences;
        updateTimestamp();
    }

    /**
     * 获取工作习惯列表
     *
     * @return 工作习惯（JSON 格式）
     */
    public String getWorkHabits() {
        return workHabits;
    }

    /**
     * 设置工作习惯列表
     *
     * @param workHabits 工作习惯（JSON 格式）
     */
    public void setWorkHabits(String workHabits) {
        this.workHabits = workHabits;
        updateTimestamp();
    }

    /**
     * 获取任务优先级规则
     *
     * @return 任务优先级（JSON 格式）
     */
    public String getTaskPriorities() {
        return taskPriorities;
    }

    /**
     * 设置任务优先级规则
     *
     * @param taskPriorities 任务优先级（JSON 格式）
     */
    public void setTaskPriorities(String taskPriorities) {
        this.taskPriorities = taskPriorities;
        updateTimestamp();
    }

    /**
     * 获取响应时间期望
     *
     * @return 响应时间期望（JSON 格式）
     */
    public String getResponseTimeExpectations() {
        return responseTimeExpectations;
    }

    /**
     * 设置响应时间期望
     *
     * @param responseTimeExpectations 响应时间期望（JSON 格式）
     */
    public void setResponseTimeExpectations(String responseTimeExpectations) {
        this.responseTimeExpectations = responseTimeExpectations;
        updateTimestamp();
    }

    /**
     * 获取禁忌话题列表
     *
     * @return 禁忌话题（JSON 格式）
     */
    public String getForbiddenTopics() {
        return forbiddenTopics;
    }

    /**
     * 设置禁忌话题列表
     *
     * @param forbiddenTopics 禁忌话题（JSON 格式）
     */
    public void setForbiddenTopics(String forbiddenTopics) {
        this.forbiddenTopics = forbiddenTopics;
        updateTimestamp();
    }

    /**
     * 获取偏好的语言风格
     *
     * @return 语言风格
     */
    public String getPreferredLanguageStyle() {
        return preferredLanguageStyle;
    }

    /**
     * 设置偏好的语言风格
     *
     * @param preferredLanguageStyle 语言风格
     */
    public void setPreferredLanguageStyle(String preferredLanguageStyle) {
        this.preferredLanguageStyle = preferredLanguageStyle;
        updateTimestamp();
    }

    /**
     * 获取偏好的报告格式
     *
     * @return 报告格式
     */
    public String getPreferredReportFormat() {
        return preferredReportFormat;
    }

    /**
     * 设置偏好的报告格式
     *
     * @param preferredReportFormat 报告格式
     */
    public void setPreferredReportFormat(String preferredReportFormat) {
        this.preferredReportFormat = preferredReportFormat;
        updateTimestamp();
    }

    /**
     * 检查是否为活跃状态
     *
     * @return 是否活跃
     */
    public boolean isActive() {
        return active;
    }

    /**
     * 设置活跃状态
     *
     * @param active 是否活跃
     */
    public void setActive(boolean active) {
        this.active = active;
        updateTimestamp();
    }

    /**
     * 获取创建时间
     *
     * @return 创建时间
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间
     *
     * @param createdAt 创建时间
     */
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 获取最后更新时间
     *
     * @return 最后更新时间
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置最后更新时间
     *
     * @param updatedAt 最后更新时间
     */
    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * 获取版本号
     *
     * @return 版本号
     */
    public Long getVersion() {
        return version;
    }

    /**
     * 设置版本号
     *
     * @param version 版本号
     */
    public void setVersion(Long version) {
        this.version = version;
    }

    @Override
    public String toString() {
        return "BossProfileEntity{" +
                "userId='" + userId + '\'' +
                ", name='" + name + '\'' +
                ", decisionStyle='" + decisionStyle + '\'' +
                ", active=" + active +
                ", updatedAt=" + updatedAt +
                '}';
    }
}