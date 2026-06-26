package com.weiransoft.woagent.business.swarm.workflow;

/**
 * 完成状态类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class CompletionStatus {
    private final String phaseId;
    private final double taskCompletion;
    private final double documentCompletion;
    private final double reviewCompletion;
    private final double consensusCompletion;
    private final boolean metricsMet;
    private final boolean canAdvance;

    /**
     * 构造方法
     * 
     * @param phaseId 阶段 ID
     * @param taskCompletion 任务完成度
     * @param documentCompletion 文档完成度
     * @param reviewCompletion 审查完成度
     * @param consensusCompletion 共识完成度
     * @param metricsMet 指标是否满足
     * @param canAdvance 是否可以推进
     */
    public CompletionStatus(String phaseId, double taskCompletion, double documentCompletion,
                            double reviewCompletion, double consensusCompletion,
                            boolean metricsMet, boolean canAdvance) {
        this.phaseId = phaseId;
        this.taskCompletion = taskCompletion;
        this.documentCompletion = documentCompletion;
        this.reviewCompletion = reviewCompletion;
        this.consensusCompletion = consensusCompletion;
        this.metricsMet = metricsMet;
        this.canAdvance = canAdvance;
    }

    /**
     * 创建未找到状态
     * @return 未找到的完成状态
     */
    public static CompletionStatus notFound() {
        return new CompletionStatus(null, 0, 0, 0, 0, false, false);
    }

    /**
     * 获取阶段 ID
     * @return 阶段 ID
     */
    public String getPhaseId() {
        return phaseId;
    }

    /**
     * 获取任务完成度
     * @return 任务完成度
     */
    public double getTaskCompletion() {
        return taskCompletion;
    }

    /**
     * 获取文档完成度
     * @return 文档完成度
     */
    public double getDocumentCompletion() {
        return documentCompletion;
    }

    /**
     * 获取审查完成度
     * @return 审查完成度
     */
    public double getReviewCompletion() {
        return reviewCompletion;
    }

    /**
     * 获取共识完成度
     * @return 共识完成度
     */
    public double getConsensusCompletion() {
        return consensusCompletion;
    }

    /**
     * 指标是否满足
     * @return 是否满足指标
     */
    public boolean isMetricsMet() {
        return metricsMet;
    }

    /**
     * 是否可以推进
     * @return 是否可以推进
     */
    public boolean isCanAdvance() {
        return canAdvance;
    }
}
