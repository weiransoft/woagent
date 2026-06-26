package com.weiransoft.woagent.business.cybernetics;

/**
 * 反馈循环请求
 *
 * 封装反馈控制循环的输入参数，
 * 包含待改进内容、评估标准、迭代限制等配置。
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class FeedbackLoopRequest {

    /** 任务ID */
    private String taskId;

    /** 待改进的内容 */
    private String content;

    /** 评估标准描述 */
    private String criteria;

    /** 最大迭代次数（默认3） */
    private int maxIterations = 3;

    /** 最大执行时间（分钟，默认30） */
    private int maxTimeMinutes = 30;

    /** 质量达标阈值（0-100，默认80.0） */
    private double qualityThreshold = 80.0;

    /** 任务复杂度评分（1-10，默认5） */
    private int complexity = 5;

    /**
     * 默认构造函数
     */
    public FeedbackLoopRequest() {
    }

    /**
     * 基础构造函数
     *
     * @param taskId 任务ID
     * @param content 待改进内容
     * @param criteria 评估标准
     */
    public FeedbackLoopRequest(String taskId, String content, String criteria) {
        this.taskId = taskId;
        this.content = content;
        this.criteria = criteria;
    }

    /**
     * 完整构造函数
     *
     * @param taskId 任务ID
     * @param content 待改进内容
     * @param criteria 评估标准
     * @param maxIterations 最大迭代次数
     * @param maxTimeMinutes 最大执行时间（分钟）
     * @param qualityThreshold 质量达标阈值
     * @param complexity 任务复杂度评分
     */
    public FeedbackLoopRequest(String taskId, String content, String criteria,
                               int maxIterations, int maxTimeMinutes,
                               double qualityThreshold, int complexity) {
        this.taskId = taskId;
        this.content = content;
        this.criteria = criteria;
        this.maxIterations = maxIterations;
        this.maxTimeMinutes = maxTimeMinutes;
        this.qualityThreshold = qualityThreshold;
        this.complexity = Math.max(1, Math.min(10, complexity));
    }

    /**
     * 验证请求参数是否有效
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
        if (maxIterations < 1 || maxIterations > 20) {
            return false;
        }
        if (maxTimeMinutes < 1) {
            return false;
        }
        if (qualityThreshold < 0 || qualityThreshold > 100) {
            return false;
        }
        return complexity >= 1 && complexity <= 10;
    }

    // ==================== Getters and Setters ====================

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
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

    public int getMaxTimeMinutes() {
        return maxTimeMinutes;
    }

    public void setMaxTimeMinutes(int maxTimeMinutes) {
        this.maxTimeMinutes = maxTimeMinutes;
    }

    public double getQualityThreshold() {
        return qualityThreshold;
    }

    public void setQualityThreshold(double qualityThreshold) {
        this.qualityThreshold = qualityThreshold;
    }

    public int getComplexity() {
        return complexity;
    }

    public void setComplexity(int complexity) {
        this.complexity = Math.max(1, Math.min(10, complexity));
    }
}
