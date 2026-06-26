package com.weiransoft.woagent.business.cybernetics;

/**
 * 控制论编排请求实体
 *
 * 封装三环控制编排器的输入参数，包含任务标识、描述、待处理内容、
 * 评估标准、迭代限制和可选的复杂度评分。
 *
 * 当 complexity 为 null 时，编排器将自动通过 assessComplexity() 方法
 * 基于任务描述中的关键词评估任务复杂度。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class CyberneticsRequest {

    /** 任务唯一标识 */
    private String taskId;

    /** 任务描述（用于复杂度评估和策略选择） */
    private String taskDescription;

    /** 待处理的内容文本 */
    private String content;

    /** 评估标准描述 */
    private String criteria;

    /** 最大迭代次数（默认3次） */
    private int maxIterations = 3;

    /**
     * 任务复杂度评分（1-10，可选）
     * 为 null 时由编排器自动评估，指定时跳过自动评估
     */
    private Integer complexity;

    /**
     * 默认构造函数
     */
    public CyberneticsRequest() {
    }

    /**
     * 基础构造函数
     *
     * @param taskId          任务唯一标识
     * @param taskDescription 任务描述
     * @param content         待处理内容
     * @param criteria        评估标准
     */
    public CyberneticsRequest(String taskId, String taskDescription,
                              String content, String criteria) {
        this.taskId = taskId;
        this.taskDescription = taskDescription;
        this.content = content;
        this.criteria = criteria;
    }

    /**
     * 完整构造函数
     *
     * @param taskId          任务唯一标识
     * @param taskDescription 任务描述
     * @param content         待处理内容
     * @param criteria        评估标准
     * @param maxIterations   最大迭代次数
     * @param complexity      任务复杂度评分（1-10，可为null表示自动评估）
     */
    public CyberneticsRequest(String taskId, String taskDescription,
                              String content, String criteria,
                              int maxIterations, Integer complexity) {
        this.taskId = taskId;
        this.taskDescription = taskDescription;
        this.content = content;
        this.criteria = criteria;
        this.maxIterations = maxIterations;
        this.complexity = complexity;
    }

    /**
     * 验证请求参数是否有效
     *
     * 必要条件：
     * 1. taskId 不为空
     * 2. content 不为空
     * 3. maxIterations >= 1
     * 4. complexity 如果指定，必须在 1-10 范围内
     *
     * @return 如果参数有效返回 true
     */
    public boolean isValid() {
        if (taskId == null || taskId.isEmpty()) {
            return false;
        }
        if (content == null || content.isEmpty()) {
            return false;
        }
        if (maxIterations < 1) {
            return false;
        }
        if (complexity != null && (complexity < 1 || complexity > 10)) {
            return false;
        }
        return true;
    }

    /**
     * 判断是否需要自动评估复杂度
     *
     * @return 如果 complexity 为 null 则返回 true
     */
    public boolean needsComplexityAssessment() {
        return complexity == null;
    }

    // ==================== Getters and Setters ====================

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getTaskDescription() {
        return taskDescription;
    }

    public void setTaskDescription(String taskDescription) {
        this.taskDescription = taskDescription;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getCriteria() {
        return criteria;
    }

    public void setCriteria(String criteria) {
        this.criteria = criteria;
    }

    public int getMaxIterations() {
        return maxIterations;
    }

    public void setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
    }

    public Integer getComplexity() {
        return complexity;
    }

    public void setComplexity(Integer complexity) {
        this.complexity = complexity;
    }

    @Override
    public String toString() {
        return "CyberneticsRequest{" +
                "taskId='" + taskId + '\'' +
                ", taskDescription='" + taskDescription + '\'' +
                ", contentLength=" + (content != null ? content.length() : 0) +
                ", criteria='" + criteria + '\'' +
                ", maxIterations=" + maxIterations +
                ", complexity=" + complexity +
                '}';
    }
}
