package com.weiransoft.woagent.business.swarm;

/**
 * 增强共识管理器
 *
 * 在现有 ConsensusManager 基础上增加多维度评分机制：
 * 1. 多维度评估：技术可行性、业务价值、风险等级、资源需求
 * 2. 多维度决策：根据提案类型选择不同的评估维度
 * 3. 置信度评估：评估决策的质量
 *
 * @author Architect
 * @since 2026-03-29
 */
public class EnhancedConsensusManager extends ConsensusManager {

    /**
     * 评估维度枚举
     */
    public enum EvaluationDimension {
        TECHNICAL_FEASIBILITY("技术可行性", "评估提案的技术实现难度和可行性"),
        BUSINESS_VALUE("业务价值", "评估提案对业务的贡献程度"),
        RISK_LEVEL("风险等级", "评估提案的风险等级"),
        RESOURCE_REQUIREMENT("资源需求", "评估提案的资源消耗"),
        TIME_SENSITIVITY("时效性", "评估提案的紧急程度"),
        ALIGNMENT("目标一致性", "评估提案与团队目标的一致性");

        private final String displayName;
        private final String description;

        EvaluationDimension(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 提案类型
     */
    public enum ProposalType {
        TECHNICAL_DESIGN("技术设计", new EvaluationDimension[]{
            EvaluationDimension.TECHNICAL_FEASIBILITY,
            EvaluationDimension.RISK_LEVEL,
            EvaluationDimension.RESOURCE_REQUIREMENT
        }),
        BUSINESS_DECISION("业务决策", new EvaluationDimension[]{
            EvaluationDimension.BUSINESS_VALUE,
            EvaluationDimension.TIME_SENSITIVITY,
            EvaluationDimension.RISK_LEVEL
        }),
        TASK_ASSIGNMENT("任务分配", new EvaluationDimension[]{
            EvaluationDimension.RESOURCE_REQUIREMENT,
            EvaluationDimension.TIME_SENSITIVITY,
            EvaluationDimension.ALIGNMENT
        }),
        GENERAL("通用", new EvaluationDimension[]{
            EvaluationDimension.TECHNICAL_FEASIBILITY,
            EvaluationDimension.BUSINESS_VALUE,
            EvaluationDimension.RISK_LEVEL
        });

        private final String displayName;
        private final EvaluationDimension[] defaultDimensions;

        ProposalType(String displayName, EvaluationDimension[] defaultDimensions) {
            this.displayName = displayName;
            this.defaultDimensions = defaultDimensions;
        }

        public String getDisplayName() {
            return displayName;
        }

        public EvaluationDimension[] getDefaultDimensions() {
            return defaultDimensions;
        }
    }

    /**
     * 多维度投票评估
     */
    public static class MultiDimensionalVote extends Vote {
        /**
         * 各维度评分
         * key: 评估维度
         * value: 评分 (0-10)
         */
        private final java.util.Map<EvaluationDimension, Integer> dimensionScores;

        /**
         * 综合评分
         */
        private final double overallScore;

        /**
         * 置信度 (0-1)
         */
        private final double confidence;

        public MultiDimensionalVote(String proposalId, String voterId, String voterRole,
                                    VoteOption option, String reason, double weight,
                                    java.util.Map<EvaluationDimension, Integer> dimensionScores,
                                    double confidence) {
            super(proposalId, voterId, voterRole, option, reason, weight);
            this.dimensionScores = dimensionScores != null ? dimensionScores : new java.util.HashMap<>();
            this.overallScore = calculateOverallScore();
            this.confidence = confidence;
        }

        private double calculateOverallScore() {
            if (dimensionScores.isEmpty()) {
                return 0.0;
            }
            return dimensionScores.values().stream()
                    .mapToInt(Integer::intValue)
                    .average()
                    .orElse(0.0);
        }

        public java.util.Map<EvaluationDimension, Integer> getDimensionScores() {
            return new java.util.HashMap<>(dimensionScores);
        }

        public double getOverallScore() {
            return overallScore;
        }

        public double getConfidence() {
            return confidence;
        }

        public int getDimensionScore(EvaluationDimension dimension) {
            return dimensionScores.getOrDefault(dimension, 0);
        }
    }

    /**
     * 多维度投票统计
     */
    public static class MultiDimensionalVoteStats extends VoteStats {
        /**
         * 各维度的加权得分
         */
        private final java.util.Map<EvaluationDimension, Double> dimensionWeightedScores;

        /**
         * 各维度的投票分布
         */
        private final java.util.Map<EvaluationDimension, java.util.Map<VoteOption, Integer>> dimensionDistribution;

        /**
         * 综合得分
         */
        private double comprehensiveScore;

        /**
         * 决策置信度
         */
        private double decisionConfidence;

        public MultiDimensionalVoteStats() {
            this.dimensionWeightedScores = new java.util.HashMap<>();
            this.dimensionDistribution = new java.util.HashMap<>();
            this.comprehensiveScore = 0.0;
            this.decisionConfidence = 0.0;
        }

        public void addDimensionScore(EvaluationDimension dimension, double weightedScore) {
            dimensionWeightedScores.put(dimension, weightedScore);
        }

        public void addDimensionVote(EvaluationDimension dimension, VoteOption option) {
            dimensionDistribution.computeIfAbsent(dimension, k -> new java.util.HashMap<>())
                    .merge(option, 1, Integer::sum);
        }

        public double getDimensionScore(EvaluationDimension dimension) {
            return dimensionWeightedScores.getOrDefault(dimension, 0.0);
        }

        public int getDimensionVoteCount(EvaluationDimension dimension, VoteOption option) {
            java.util.Map<VoteOption, Integer> dist = dimensionDistribution.get(dimension);
            return dist != null ? dist.getOrDefault(option, 0) : 0;
        }

        public double getComprehensiveScore() {
            return comprehensiveScore;
        }

        public void setComprehensiveScore(double comprehensiveScore) {
            this.comprehensiveScore = comprehensiveScore;
        }

        public double getDecisionConfidence() {
            return decisionConfidence;
        }

        public void setDecisionConfidence(double decisionConfidence) {
            this.decisionConfidence = decisionConfidence;
        }

        /**
         * 获取决策建议
         */
        public String getDecisionRecommendation() {
            if (comprehensiveScore >= 7.0 && decisionConfidence >= 0.8) {
                return "强烈推荐";
            } else if (comprehensiveScore >= 5.0 && decisionConfidence >= 0.6) {
                return "建议通过";
            } else if (comprehensiveScore >= 3.0) {
                return "需要进一步讨论";
            } else {
                return "不建议通过";
            }
        }
    }

    /**
     * 增强提案
     */
    public static class EnhancedProposal extends Proposal {
        /**
         * 提案类型
         */
        private final ProposalType proposalType;

        /**
         * 评估维度权重
         */
        private final java.util.Map<EvaluationDimension, Double> dimensionWeights;

        /**
         * 各维度的阈值
         */
        private final java.util.Map<EvaluationDimension, Double> dimensionThresholds;

        /**
         * 多维度投票统计
         */
        private MultiDimensionalVoteStats multiDimensionalStats;

        /**
         * 综合得分
         */
        private double comprehensiveScore;

        /**
         * 决策置信度
         */
        private double decisionConfidence;

        public EnhancedProposal(String title, String description, String proposerId,
                              String teamId, ProposalType proposalType) {
            super(title, description, proposerId, teamId);
            this.proposalType = proposalType;
            this.dimensionWeights = new java.util.HashMap<>();
            this.dimensionThresholds = new java.util.HashMap<>();
            this.multiDimensionalStats = new MultiDimensionalVoteStats();
            this.comprehensiveScore = 0.0;
            this.decisionConfidence = 0.0;

            // 设置默认权重
            initializeDefaultWeights();
        }

        private void initializeDefaultWeights() {
            if (proposalType != null && proposalType.getDefaultDimensions() != null) {
                double defaultWeight = 1.0 / proposalType.getDefaultDimensions().length;
                for (EvaluationDimension dimension : proposalType.getDefaultDimensions()) {
                    dimensionWeights.put(dimension, defaultWeight);
                    dimensionThresholds.put(dimension, 5.0); // 默认阈值 5.0
                }
            } else {
                // 通用权重
                for (EvaluationDimension dimension : EvaluationDimension.values()) {
                    dimensionWeights.put(dimension, 1.0 / EvaluationDimension.values().length);
                    dimensionThresholds.put(dimension, 5.0);
                }
            }
        }

        /**
         * 添加多维度投票
         */
        public void addMultiDimensionalVote(MultiDimensionalVote vote) {
            super.addVote(vote);

            // 更新统计
            for (EvaluationDimension dimension : EvaluationDimension.values()) {
                int score = vote.getDimensionScore(dimension);
                double weight = vote.getWeight();
                double currentTotal = multiDimensionalStats.getDimensionScore(dimension);
                double currentCount = multiDimensionalStats.getDimensionVoteCount(dimension,
                    com.weiransoft.woagent.business.swarm.ConsensusManager.VoteOption.AGREE) +
                    multiDimensionalStats.getDimensionVoteCount(dimension,
                        com.weiransoft.woagent.business.swarm.ConsensusManager.VoteOption.DISAGREE);

                double newTotal = currentTotal * currentCount + score * weight;
                currentCount += weight;
                multiDimensionalStats.addDimensionScore(dimension, newTotal / currentCount);
            }

            // 更新投票分布
            multiDimensionalStats.addDimensionVote(
                EvaluationDimension.TECHNICAL_FEASIBILITY,
                vote.getOption()
            );
        }

        /**
         * 计算综合得分
         */
        public void calculateComprehensiveScore() {
            double totalScore = 0.0;
            double totalWeight = 0.0;

            for (EvaluationDimension dimension : dimensionWeights.keySet()) {
                double weight = dimensionWeights.get(dimension);
                double score = multiDimensionalStats.getDimensionScore(dimension);
                totalScore += score * weight;
                totalWeight += weight;
            }

            comprehensiveScore = totalWeight > 0 ? totalScore / totalWeight : 0.0;
        }

        /**
         * 计算决策置信度
         */
        public void calculateDecisionConfidence() {
            int totalVotes = getVotes().size();
            if (totalVotes == 0) {
                decisionConfidence = 0.0;
                return;
            }

            // 基于投票一致性和置信度计算
            long agreeCount = getVotes().values().stream()
                    .filter(v -> v instanceof MultiDimensionalVote)
                    .map(v -> (MultiDimensionalVote) v)
                    .filter(v -> v.getOption() == VoteOption.AGREE)
                    .count();

            double agreementRate = (double) agreeCount / totalVotes;

            // 置信度 = 同意率 * 平均投票置信度
            double avgConfidence = getVotes().values().stream()
                    .filter(v -> v instanceof MultiDimensionalVote)
                    .mapToDouble(v -> ((MultiDimensionalVote) v).getConfidence())
                    .average()
                    .orElse(0.0);

            decisionConfidence = agreementRate * avgConfidence;
        }

        /**
         * 获取决策结果
         */
        public String getEnhancedResult() {
            calculateComprehensiveScore();
            calculateDecisionConfidence();

            // 综合评分决策
            if (comprehensiveScore >= 6.0 && decisionConfidence >= 0.7) {
                return "通过-强烈推荐";
            } else if (comprehensiveScore >= 5.0 && decisionConfidence >= 0.5) {
                return "通过-建议通过";
            } else if (comprehensiveScore >= 4.0) {
                return "有条件通过";
            } else if (comprehensiveScore >= 3.0) {
                return "需要进一步讨论";
            } else {
                return "否决";
            }
        }

        // Getters
        public ProposalType getProposalType() {
            return proposalType;
        }

        public java.util.Map<EvaluationDimension, Double> getDimensionWeights() {
            return new java.util.HashMap<>(dimensionWeights);
        }

        public void setDimensionWeight(EvaluationDimension dimension, double weight) {
            dimensionWeights.put(dimension, weight);
        }

        public java.util.Map<EvaluationDimension, Double> getDimensionThresholds() {
            return new java.util.HashMap<>(dimensionThresholds);
        }

        public void setDimensionThreshold(EvaluationDimension dimension, double threshold) {
            dimensionThresholds.put(dimension, threshold);
        }

        public MultiDimensionalVoteStats getMultiDimensionalStats() {
            return multiDimensionalStats;
        }

        public double getComprehensiveScore() {
            return comprehensiveScore;
        }

        public double getDecisionConfidence() {
            return decisionConfidence;
        }
    }
}