package com.weiransoft.woagent.business.skill.evaluation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 技能评估引擎
 * 评估技能的质量、安全性和适用性
 *
 * 根据 Skill 模块 PRD：
 * - 支持质量评估
 * - 支持安全性检查
 * - 支持性能评估
 * - 支持适用性分析
 */
public class SkillEvaluator {

    private static final Logger logger = LoggerFactory.getLogger(SkillEvaluator.class);

    /**
     * 评估维度
     */
    public enum EvaluationDimension {
        /**
         * 质量评估
         */
        QUALITY("质量", "评估技能实现质量"),

        /**
         * 安全性评估
         */
        SECURITY("安全性", "评估技能安全性"),

        /**
         * 性能评估
         */
        PERFORMANCE("性能", "评估技能性能"),

        /**
         * 适用性评估
         */
        APPLICABILITY("适用性", "评估技能适用场景"),

        /**
         * 可靠性评估
         */
        RELIABILITY("可靠性", "评估技能可靠性");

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
     * 风险等级
     */
    public enum RiskLevel {
        /**
         * 低风险
         */
        LOW(1, "低", "低风险技能"),

        /**
         * 中风险
         */
        MEDIUM(2, "中", "中等风险技能"),

        /**
         * 高风险
         */
        HIGH(3, "高", "高风险技能"),

        /**
         * 严重风险
         */
        CRITICAL(4, "严重", "严重风险技能");

        private final int level;
        private final String displayName;
        private final String description;

        RiskLevel(int level, String displayName, String description) {
            this.level = level;
            this.displayName = displayName;
            this.description = description;
        }

        public int getLevel() {
            return level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 评估结果
     */
    public static class EvaluationResult implements Serializable {
        private final String skillId;
        private final Instant evaluatedAt;
        private final Map<EvaluationDimension, Double> dimensionScores;
        private double overallScore;
        private RiskLevel riskLevel;
        private final List<String> recommendations;
        private final List<String> issues;
        private final Map<String, Object> metadata;

        public EvaluationResult(String skillId) {
            this.skillId = skillId;
            this.evaluatedAt = Instant.now();
            this.dimensionScores = new ConcurrentHashMap<>();
            this.overallScore = 0.0;
            this.riskLevel = RiskLevel.LOW;
            this.recommendations = new ArrayList<>();
            this.issues = new ArrayList<>();
            this.metadata = new ConcurrentHashMap<>();
        }

        public String getSkillId() {
            return skillId;
        }

        public Instant getEvaluatedAt() {
            return evaluatedAt;
        }

        public Map<EvaluationDimension, Double> getDimensionScores() {
            return dimensionScores;
        }

        public void addDimensionScore(EvaluationDimension dimension, double score) {
            dimensionScores.put(dimension, score);
            recalculateOverallScore();
        }

        private void recalculateOverallScore() {
            if (dimensionScores.isEmpty()) {
                this.overallScore = 0.0;
                return;
            }
            double sum = dimensionScores.values().stream().mapToDouble(Double::doubleValue).sum();
            this.overallScore = sum / dimensionScores.size();
        }

        public double getOverallScore() {
            return overallScore;
        }

        public RiskLevel getRiskLevel() {
            return riskLevel;
        }

        public void setRiskLevel(RiskLevel riskLevel) {
            this.riskLevel = riskLevel;
        }

        public List<String> getRecommendations() {
            return recommendations;
        }

        public void addRecommendation(String recommendation) {
            recommendations.add(recommendation);
        }

        public List<String> getIssues() {
            return issues;
        }

        public void addIssue(String issue) {
            issues.add(issue);
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void addMetadata(String key, Object value) {
            metadata.put(key, value);
        }
    }

    /**
     * 评估配置
     */
    public static class EvaluationConfig {
        private double qualityWeight = 0.3;
        private double securityWeight = 0.3;
        private double performanceWeight = 0.2;
        private double applicabilityWeight = 0.1;
        private double reliabilityWeight = 0.1;

        private double minQualityScore = 0.5;
        private double minSecurityScore = 0.7;
        private RiskLevel maxRiskLevel = RiskLevel.HIGH;

        public double getQualityWeight() {
            return qualityWeight;
        }

        public EvaluationConfig setQualityWeight(double weight) {
            this.qualityWeight = weight;
            return this;
        }

        public double getSecurityWeight() {
            return securityWeight;
        }

        public EvaluationConfig setSecurityWeight(double weight) {
            this.securityWeight = weight;
            return this;
        }

        public double getPerformanceWeight() {
            return performanceWeight;
        }

        public EvaluationConfig setPerformanceWeight(double weight) {
            this.performanceWeight = weight;
            return this;
        }

        public double getApplicabilityWeight() {
            return applicabilityWeight;
        }

        public EvaluationConfig setApplicabilityWeight(double weight) {
            this.applicabilityWeight = weight;
            return this;
        }

        public double getReliabilityWeight() {
            return reliabilityWeight;
        }

        public EvaluationConfig setReliabilityWeight(double weight) {
            this.reliabilityWeight = weight;
            return this;
        }

        public double getMinQualityScore() {
            return minQualityScore;
        }

        public EvaluationConfig setMinQualityScore(double score) {
            this.minQualityScore = score;
            return this;
        }

        public double getMinSecurityScore() {
            return minSecurityScore;
        }

        public EvaluationConfig setMinSecurityScore(double score) {
            this.minSecurityScore = score;
            return this;
        }

        public RiskLevel getMaxRiskLevel() {
            return maxRiskLevel;
        }

        public EvaluationConfig setMaxRiskLevel(RiskLevel level) {
            this.maxRiskLevel = level;
            return this;
        }
    }

    /**
     * 评估结果缓存
     */
    private final Map<String, EvaluationResult> evaluationCache;

    /**
     * 评估历史
     */
    private final List<EvaluationResult> evaluationHistory;

    /**
     * 评估配置
     */
    private EvaluationConfig config;

    /**
     * 构造方法
     */
    public SkillEvaluator() {
        this.evaluationCache = new ConcurrentHashMap<>();
        this.evaluationHistory = new ArrayList<>();
        this.config = new EvaluationConfig();
    }

    /**
     * 评估技能
     *
     * @param skillId 技能 ID
     * @param skillContent 技能内容
     * @return 评估结果
     */
    public EvaluationResult evaluate(String skillId, String skillContent) {
        if (evaluationCache.containsKey(skillId)) {
            EvaluationResult cached = evaluationCache.get(skillId);
            if (System.currentTimeMillis() - cached.getEvaluatedAt().toEpochMilli() < 3600000) {
                logger.debug("使用缓存的评估结果: {}", skillId);
                return cached;
            }
        }

        EvaluationResult result = new EvaluationResult(skillId);

        double qualityScore = evaluateQuality(skillContent);
        result.addDimensionScore(EvaluationDimension.QUALITY, qualityScore);

        double securityScore = evaluateSecurity(skillContent);
        result.addDimensionScore(EvaluationDimension.SECURITY, securityScore);

        double performanceScore = evaluatePerformance(skillContent);
        result.addDimensionScore(EvaluationDimension.PERFORMANCE, performanceScore);

        double applicabilityScore = evaluateApplicability(skillContent);
        result.addDimensionScore(EvaluationDimension.APPLICABILITY, applicabilityScore);

        double reliabilityScore = evaluateReliability(skillContent);
        result.addDimensionScore(EvaluationDimension.RELIABILITY, reliabilityScore);

        RiskLevel riskLevel = calculateRiskLevel(result);
        result.setRiskLevel(riskLevel);

        generateRecommendations(result, qualityScore, securityScore, performanceScore);

        evaluationCache.put(skillId, result);
        evaluationHistory.add(result);

        logger.info("技能评估完成: {} - 得分: {}, 风险: {}",
                skillId, result.getOverallScore(), riskLevel.getDisplayName());

        return result;
    }

    /**
     * 评估质量
     */
    private double evaluateQuality(String content) {
        double score = 0.5;

        if (content == null || content.isEmpty()) {
            return 0.0;
        }

        if (content.contains("function") || content.contains("def ") || content.contains("class ")) {
            score += 0.2;
        }

        if (content.contains("return")) {
            score += 0.1;
        }

        if (content.contains("error") || content.contains("exception")) {
            score += 0.1;
        }

        if (content.length() > 100 && content.length() < 10000) {
            score += 0.1;
        }

        return Math.min(1.0, score);
    }

    /**
     * 评估安全性
     */
    private double evaluateSecurity(String content) {
        double score = 1.0;

        if (content == null || content.isEmpty()) {
            return 0.0;
        }

        String[] dangerousPatterns = {
                "eval(",
                "exec(",
                "system(",
                "shell_exec",
                "Runtime.getRuntime()",
                "ProcessBuilder",
                "rm -rf",
                "DROP TABLE",
                "DELETE FROM",
                "sql injection",
                "xss"
        };

        for (String pattern : dangerousPatterns) {
            if (content.toLowerCase().contains(pattern.toLowerCase())) {
                score -= 0.3; // 增加惩罚力度
            }
        }

        if (content.contains("password") || content.contains("secret") || content.contains("token")) {
            if (!content.contains("encrypt") && !content.contains("hash")) {
                score -= 0.2; // 增加惩罚力度
            }
        }

        if (content.contains("input(") || content.contains("readline")) {
            score -= 0.15; // 增加惩罚力度
        }

        return Math.max(0.0, Math.min(1.0, score));
    }

    /**
     * 评估性能
     */
    private double evaluatePerformance(String content) {
        double score = 0.5;

        if (content == null || content.isEmpty()) {
            return 0.0;
        }

        if (content.contains("cache") || content.contains("Cache")) {
            score += 0.2;
        }

        if (content.contains("async") || content.contains("await") || content.contains("Promise")) {
            score += 0.15;
        }

        if (content.contains("for ") && content.contains("while ")) {
            score -= 0.2;
        }

        if (content.contains("sleep") || content.contains("wait")) {
            score -= 0.2;
        }

        if (content.contains("loop") || content.contains("Loop")) {
            score -= 0.1;
        }

        return Math.max(0.0, Math.min(1.0, score));
    }

    /**
     * 评估适用性
     */
    private double evaluateApplicability(String content) {
        double score = 0.5;

        if (content == null || content.isEmpty()) {
            return 0.0;
        }

        if (content.contains("param") || content.contains("parameter") || content.contains("args")) {
            score += 0.2;
        }

        if (content.contains("example") || content.contains("Example") || content.contains("usage")) {
            score += 0.2;
        }

        if (content.contains("documentation") || content.contains("doc")) {
            score += 0.1;
        }

        return Math.min(1.0, score);
    }

    /**
     * 评估可靠性
     */
    private double evaluateReliability(String content) {
        double score = 0.4;

        if (content == null || content.isEmpty()) {
            return 0.0;
        }

        if (content.contains("try") && content.contains("catch")) {
            score += 0.3;
        }

        if (content.contains("if ") && content.contains("else")) {
            score += 0.15;
        }

        if (content.contains("assert") || content.contains("test")) {
            score += 0.15;
        }

        if (content.contains("null") && content.contains("check")) {
            score += 0.1;
        }

        return Math.min(1.0, score);
    }

    /**
     * 计算风险等级
     */
    private RiskLevel calculateRiskLevel(EvaluationResult result) {
        double securityScore = result.getDimensionScores().getOrDefault(EvaluationDimension.SECURITY, 1.0);
        double qualityScore = result.getDimensionScores().getOrDefault(EvaluationDimension.QUALITY, 0.5);

        if (securityScore < 0.4) {
            return RiskLevel.CRITICAL;
        }

        if (securityScore < 0.6 || qualityScore < 0.4) {
            return RiskLevel.HIGH;
        }

        if (securityScore < 0.8 || qualityScore < 0.6) {
            return RiskLevel.MEDIUM;
        }

        return RiskLevel.LOW;
    }

    /**
     * 生成建议
     */
    private void generateRecommendations(EvaluationResult result, double qualityScore,
                                     double securityScore, double performanceScore) {
        if (qualityScore < config.getMinQualityScore()) {
            result.addRecommendation("建议改进代码质量，添加更多的错误处理和验证逻辑");
        }

        if (securityScore < config.getMinSecurityScore()) {
            result.addIssue("安全风险: 代码包含可能不安全的操作");
            result.addRecommendation("建议审查并修复安全风险，特别是文件操作和命令执行");
        }

        if (performanceScore < 0.5) {
            result.addRecommendation("建议优化性能，考虑添加缓存或异步处理");
        }

        if (result.getDimensionScores().getOrDefault(EvaluationDimension.APPLICABILITY, 0.0) < 0.5) {
            result.addRecommendation("建议添加更多文档和使用示例");
        }

        if (result.getDimensionScores().getOrDefault(EvaluationDimension.RELIABILITY, 0.0) < 0.5) {
            result.addRecommendation("建议添加更多的错误处理和测试用例");
        }

        if (result.getRecommendations().isEmpty()) {
            result.addRecommendation("技能质量良好，继续保持");
        }
    }

    /**
     * 批量评估
     *
     * @param skills 技能映射
     * @return 评估结果映射
     */
    public Map<String, EvaluationResult> evaluateBatch(Map<String, String> skills) {
        Map<String, EvaluationResult> results = new ConcurrentHashMap<>();
        for (Map.Entry<String, String> entry : skills.entrySet()) {
            results.put(entry.getKey(), evaluate(entry.getKey(), entry.getValue()));
        }
        return results;
    }

    /**
     * 获取评估历史
     *
     * @param limit 限制数量
     * @return 历史列表
     */
    public List<EvaluationResult> getEvaluationHistory(int limit) {
        int size = evaluationHistory.size();
        int fromIndex = Math.max(0, size - limit);
        return new ArrayList<>(evaluationHistory.subList(fromIndex, size));
    }

    /**
     * 获取评估统计
     *
     * @return 统计映射
     */
    public Map<String, Object> getEvaluationStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalEvaluations", evaluationHistory.size());
        stats.put("cachedResults", evaluationCache.size());

        if (!evaluationHistory.isEmpty()) {
            double avgScore = evaluationHistory.stream()
                    .mapToDouble(EvaluationResult::getOverallScore)
                    .average()
                    .orElse(0.0);
            stats.put("averageScore", avgScore);

            Map<RiskLevel, Long> riskDistribution = new HashMap<>();
            for (EvaluationResult result : evaluationHistory) {
                riskDistribution.merge(result.getRiskLevel(), 1L, (oldVal, newVal) -> oldVal + newVal);
            }
            stats.put("riskDistribution", riskDistribution);
        }

        return stats;
    }

    /**
     * 验证技能是否通过评估
     *
     * @param skillId 技能 ID
     * @return 是否通过
     */
    public boolean isApproved(String skillId) {
        EvaluationResult result = evaluationCache.get(skillId);
        if (result == null) {
            return false;
        }

        if (result.getRiskLevel().getLevel() > config.getMaxRiskLevel().getLevel()) {
            return false;
        }

        double securityScore = result.getDimensionScores().getOrDefault(EvaluationDimension.SECURITY, 0.0);
        if (securityScore < config.getMinSecurityScore()) {
            return false;
        }

        // 额外检查：如果风险等级是 HIGH 或 CRITICAL，直接拒绝
        if (result.getRiskLevel() == RiskLevel.HIGH || result.getRiskLevel() == RiskLevel.CRITICAL) {
            return false;
        }

        return true;
    }

    /**
     * 清空缓存
     */
    public void clearCache() {
        evaluationCache.clear();
    }

    /**
     * 设置配置
     */
    public void setConfig(EvaluationConfig config) {
        this.config = config;
    }

    /**
     * 获取配置
     */
    public EvaluationConfig getConfig() {
        return config;
    }

    /**
     * 获取缓存数量
     */
    public int getCacheSize() {
        return evaluationCache.size();
    }
}
