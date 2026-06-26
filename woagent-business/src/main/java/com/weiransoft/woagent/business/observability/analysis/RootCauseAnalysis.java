package com.weiransoft.woagent.business.observability.analysis;

import java.time.Instant;
import java.util.List;

/**
 * 根因分析报告
 */
public class RootCauseAnalysis {

    /**
     * 事件 ID
     */
    private String incidentId;

    /**
     * 分析时间
     */
    private Instant analysisTime;

    /**
     * 问题描述
     */
    private String problemDescription;

    /**
     * 根因分析过程 (5 Whys)
     */
    private List<String> analysisProcess;

    /**
     * 根本原因
     */
    private String rootCause;

    /**
     * 促成因素列表
     */
    private List<String> contributingFactors;

    /**
     * 建议措施列表
     */
    private List<RecommendedAction> recommendedActions;

    /**
     * 预防措施
     */
    private List<String> preventiveMeasures;

    /**
     * 关联的分析报告
     */
    private AnalysisReport analysisReport;

    // Getters and Setters

    /**
     * 获取事件 ID
     * 
     * @return 事件 ID
     */
    public String getIncidentId() {
        return incidentId;
    }

    /**
     * 设置事件 ID
     * 
     * @param incidentId 事件 ID
     */
    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId;
    }

    /**
     * 获取分析时间
     * 
     * @return 分析时间
     */
    public Instant getAnalysisTime() {
        return analysisTime;
    }

    /**
     * 设置分析时间
     * 
     * @param analysisTime 分析时间
     */
    public void setAnalysisTime(Instant analysisTime) {
        this.analysisTime = analysisTime;
    }

    /**
     * 获取问题描述
     * 
     * @return 问题描述
     */
    public String getProblemDescription() {
        return problemDescription;
    }

    /**
     * 设置问题描述
     * 
     * @param problemDescription 问题描述
     */
    public void setProblemDescription(String problemDescription) {
        this.problemDescription = problemDescription;
    }

    /**
     * 获取分析过程
     * 
     * @return 分析过程
     */
    public List<String> getAnalysisProcess() {
        return analysisProcess;
    }

    /**
     * 设置分析过程
     * 
     * @param analysisProcess 分析过程
     */
    public void setAnalysisProcess(List<String> analysisProcess) {
        this.analysisProcess = analysisProcess;
    }

    /**
     * 获取根本原因
     * 
     * @return 根本原因
     */
    public String getRootCause() {
        return rootCause;
    }

    /**
     * 设置根本原因
     * 
     * @param rootCause 根本原因
     */
    public void setRootCause(String rootCause) {
        this.rootCause = rootCause;
    }

    /**
     * 获取促成因素列表
     * 
     * @return 促成因素列表
     */
    public List<String> getContributingFactors() {
        return contributingFactors;
    }

    /**
     * 设置促成因素列表
     * 
     * @param contributingFactors 促成因素列表
     */
    public void setContributingFactors(List<String> contributingFactors) {
        this.contributingFactors = contributingFactors;
    }

    /**
     * 获取建议措施列表
     * 
     * @return 建议措施列表
     */
    public List<RecommendedAction> getRecommendedActions() {
        return recommendedActions;
    }

    /**
     * 设置建议措施列表
     * 
     * @param recommendedActions 建议措施列表
     */
    public void setRecommendedActions(List<RecommendedAction> recommendedActions) {
        this.recommendedActions = recommendedActions;
    }

    /**
     * 获取预防措施
     * 
     * @return 预防措施
     */
    public List<String> getPreventiveMeasures() {
        return preventiveMeasures;
    }

    /**
     * 设置预防措施
     * 
     * @param preventiveMeasures 预防措施
     */
    public void setPreventiveMeasures(List<String> preventiveMeasures) {
        this.preventiveMeasures = preventiveMeasures;
    }

    /**
     * 获取关联的分析报告
     * 
     * @return 关联的分析报告
     */
    public AnalysisReport getAnalysisReport() {
        return analysisReport;
    }

    /**
     * 设置关联的分析报告
     * 
     * @param analysisReport 关联的分析报告
     */
    public void setAnalysisReport(AnalysisReport analysisReport) {
        this.analysisReport = analysisReport;
    }

    /**
     * 建议行动
     */
    public static class RecommendedAction {
        /**
         * 行动描述
         */
        private String description;

        /**
         * 优先级
         */
        private String priority;

        /**
         * 预计实施时间
         */
        private String estimatedTime;

        /**
         * 预期效果
         */
        private String expectedOutcome;

        // Getters and Setters
        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getPriority() {
            return priority;
        }

        public void setPriority(String priority) {
            this.priority = priority;
        }

        public String getEstimatedTime() {
            return estimatedTime;
        }

        public void setEstimatedTime(String estimatedTime) {
            this.estimatedTime = estimatedTime;
        }

        public String getExpectedOutcome() {
            return expectedOutcome;
        }

        public void setExpectedOutcome(String expectedOutcome) {
            this.expectedOutcome = expectedOutcome;
        }
    }
}
