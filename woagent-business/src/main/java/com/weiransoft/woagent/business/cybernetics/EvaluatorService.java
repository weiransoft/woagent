package com.weiransoft.woagent.business.cybernetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 质量评估服务
 *
 * 五维评估 + Karpathy原则验证，对产出物进行全面质量评估。
 *
 * 评估维度及权重：
 * 1. 功能性(Functional) - 权重0.30：评估产出物是否满足功能需求
 * 2. 质量(Quality) - 权重0.25：评估代码质量、可维护性、可读性
 * 3. 安全性(Security) - 权重0.25：评估安全漏洞、风险点、合规性
 * 4. 性能(Performance) - 权重0.10：评估执行效率、资源消耗
 * 5. Karpathy合规(Karpathy) - 权重0.10：评估是否符合Karpathy四大核心原则
 *
 * 评估结论判定规则（可通过 @Value 配置阈值）：
 * - APPROVED: 综合评分 >= approvedThreshold（默认80）
 * - NEEDS_IMPROVEMENT: 综合评分 >= improvementThreshold（默认60）且 < approvedThreshold
 * - REJECTED: 综合评分 < improvementThreshold
 *
 * 综合评分计算公式：
 * overallScore = functionalScore * 0.30 + qualityScore * 0.25
 *              + securityScore * 0.25 + performanceScore * 0.10
 *              + karpathyScore * 0.10
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
@Service
public class EvaluatorService {

    private static final Logger logger = LoggerFactory.getLogger(EvaluatorService.class);

    /**
     * 功能性维度名称
     */
    private static final String DIMENSION_FUNCTIONAL = "functional";

    /**
     * 质量维度名称
     */
    private static final String DIMENSION_QUALITY = "quality";

    /**
     * 安全性维度名称
     */
    private static final String DIMENSION_SECURITY = "security";

    /**
     * 性能维度名称
     */
    private static final String DIMENSION_PERFORMANCE = "performance";

    /**
     * Karpathy合规维度名称
     */
    private static final String DIMENSION_KARPATHY = "karpathy";

    /**
     * 功能性权重
     */
    private static final double WEIGHT_FUNCTIONAL = 0.30;

    /**
     * 质量权重
     */
    private static final double WEIGHT_QUALITY = 0.25;

    /**
     * 安全性权重
     */
    private static final double WEIGHT_SECURITY = 0.25;

    /**
     * 性能权重
     */
    private static final double WEIGHT_PERFORMANCE = 0.10;

    /**
     * Karpathy合规权重
     */
    private static final double WEIGHT_KARPATHY = 0.10;

    /**
     * 评估通过阈值，综合评分 >= 此值判定为 APPROVED
     * 可通过配置 woagent.evaluation.approved-threshold 覆盖
     */
    @Value("${woagent.evaluation.approved-threshold:80.0}")
    private double approvedThreshold;

    /**
     * 评估改进阈值，综合评分 >= 此值判定为 NEEDS_IMPROVEMENT
     * 可通过配置 woagent.evaluation.improvement-threshold 覆盖
     */
    @Value("${woagent.evaluation.improvement-threshold:60.0}")
    private double improvementThreshold;

    /**
     * Karpathy原则验证器
     * 用于Karpathy合规维度的评估
     */
    private final KarpathyValidator karpathyValidator;

    /**
     * 构造函数 - 通过Spring依赖注入初始化
     *
     * @param karpathyValidator Karpathy原则验证器
     */
    @Autowired
    public EvaluatorService(KarpathyValidator karpathyValidator) {
        this.karpathyValidator = karpathyValidator;

        logger.info("EvaluatorService 初始化完成，通过阈值: {}, 改进阈值: {}",
                approvedThreshold, improvementThreshold);
    }

    /**
     * 五维评估方法
     *
     * 对产出物进行五维度全面评估，生成评估报告。
     *
     * 评估流程：
     * 1. 加载产出物：解析输入的产出物和评估标准
     * 2. 功能性评估：检查产出物是否满足功能需求
     * 3. 质量评估：评估代码质量、可维护性、可读性
     * 4. 安全性评估：检查安全漏洞和风险点
     * 5. 性能评估：评估执行效率和资源消耗
     * 6. Karpathy验证：验证是否符合Karpathy四大核心原则
     * 7. 综合评分：加权计算各维度得分
     * 8. 判定结论：根据综合评分判定评估结论
     *
     * @param artifact  待评估的产出物内容
     * @param criteria  评估标准描述
     * @return 评估报告 Mono，包含综合评分、维度评分、违规项、建议和结论
     */
    public Mono<EvaluationReport> evaluate(String artifact, String criteria) {
        logger.debug("五维评估开始，产出物长度: {}, 评估标准: {}",
                artifact != null ? artifact.length() : 0,
                criteria != null ? criteria : "无");

        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            // 第一步：加载产出物
            if (artifact == null || artifact.trim().isEmpty()) {
                logger.warn("产出物为空，返回拒绝评估报告");
                return createEmptyArtifactReport();
            }

            Map<String, Double> dimensionScores = new HashMap<>();
            List<String> suggestions = new ArrayList<>();
            List<ValidationViolation> allViolations = new ArrayList<>();

            // 第二步：功能性评估（权重0.30）
            double functionalScore = evaluateFunctional(artifact, criteria);
            dimensionScores.put(DIMENSION_FUNCTIONAL, functionalScore);
            generateDimensionSuggestions(DIMENSION_FUNCTIONAL, functionalScore, suggestions);

            // 第三步：质量评估（权重0.25）
            double qualityScore = evaluateQuality(artifact);
            dimensionScores.put(DIMENSION_QUALITY, qualityScore);
            generateDimensionSuggestions(DIMENSION_QUALITY, qualityScore, suggestions);

            // 第四步：安全性评估（权重0.25）
            double securityScore = evaluateSecurity(artifact);
            dimensionScores.put(DIMENSION_SECURITY, securityScore);
            generateDimensionSuggestions(DIMENSION_SECURITY, securityScore, suggestions);

            // 第五步：性能评估（权重0.10）
            double performanceScore = evaluatePerformance(artifact);
            dimensionScores.put(DIMENSION_PERFORMANCE, performanceScore);
            generateDimensionSuggestions(DIMENSION_PERFORMANCE, performanceScore, suggestions);

            // 第六步：Karpathy验证（权重0.10）
            KarpathyEvaluationResult karpathyResult = evaluateKarpathy(artifact);
            dimensionScores.put(DIMENSION_KARPATHY, karpathyResult.getScore());
            allViolations.addAll(karpathyResult.getViolations());
            generateDimensionSuggestions(DIMENSION_KARPATHY, karpathyResult.getScore(), suggestions);

            // 第七步：综合评分 = Σ(维度分数 × 权重)
            double overallScore = calculateOverallScore(dimensionScores);

            // 第八步：判定结论
            Verdict verdict = Verdict.fromScore(overallScore, approvedThreshold, improvementThreshold);

            long duration = System.currentTimeMillis() - startTime;
            logger.info("五维评估完成，综合评分: {}, 结论: {}, 耗时: {}ms",
                    String.format("%.2f", overallScore), verdict, duration);

            EvaluationReport report = new EvaluationReport();
            report.setOverallScore(overallScore);
            report.setDimensionScores(dimensionScores);
            report.setViolations(allViolations);
            report.setSuggestions(suggestions);
            report.setVerdict(verdict);
            report.setEvaluatedAt(Instant.now());
            report.setExecutionTimeMs(duration);
            return report;
        });
    }

    /**
     * 五维评估方法（兼容 FeedbackControlService 的重载版本）
     *
     * 同步返回 EvaluationReport，便于 FeedbackControlService 在迭代循环中直接调用。
     *
     * @param artifact 待评估的产出物内容
     * @param criteria 评估标准描述
     * @param context  额外评估上下文（如 qualityThreshold、complexity、taskId 等）
     * @return 评估报告，包含综合评分、维度评分、违规项、建议和结论
     */
    public EvaluationReport evaluate(String artifact, String criteria, Map<String, Object> context) {
        logger.debug("五维评估（同步版本），产出物长度: {}, 评估标准: {}",
                artifact != null ? artifact.length() : 0,
                criteria != null ? criteria : "无");

        return evaluate(artifact, criteria).block();
    }

    /**
     * 获取评估维度权重配置
     *
     * @return 维度名称到权重的映射
     */
    public Map<String, Double> getDimensionWeights() {
        Map<String, Double> weights = new HashMap<>();
        weights.put(DIMENSION_FUNCTIONAL, WEIGHT_FUNCTIONAL);
        weights.put(DIMENSION_QUALITY, WEIGHT_QUALITY);
        weights.put(DIMENSION_SECURITY, WEIGHT_SECURITY);
        weights.put(DIMENSION_PERFORMANCE, WEIGHT_PERFORMANCE);
        weights.put(DIMENSION_KARPATHY, WEIGHT_KARPATHY);
        return weights;
    }

    /**
     * 获取评估通过阈值
     *
     * @return 通过阈值
     */
    public double getApprovedThreshold() {
        return approvedThreshold;
    }

    /**
     * 获取评估改进阈值
     *
     * @return 改进阈值
     */
    public double getImprovementThreshold() {
        return improvementThreshold;
    }

    // ==================== 私有方法 ====================

    /**
     * 功能性评估
     *
     * 评估产出物是否满足功能需求，检查项包括：
     * 1. 产出物是否包含功能实现（非空、非占位）
     * 2. 产出物是否与评估标准相关
     * 3. 产出物是否包含完整的输入输出定义
     * 4. 产出物是否包含边界条件处理
     *
     * @param artifact 产出物内容
     * @param criteria 评估标准
     * @return 功能性评分（0-100）
     */
    private double evaluateFunctional(String artifact, String criteria) {
        double score = 100.0;

        // 检查1：产出物是否包含功能实现
        if (containsPlaceholderOnly(artifact)) {
            score -= 50.0;
            logger.debug("功能性评估：产出物仅包含占位符，扣50分");
        }

        // 检查2：产出物是否与评估标准相关
        if (criteria != null && !criteria.trim().isEmpty()) {
            double relevanceScore = calculateRelevance(artifact, criteria);
            score *= (0.5 + 0.5 * relevanceScore / 100.0);
            logger.debug("功能性评估：相关性评分 {}, 加权后分数 {}", relevanceScore, score);
        }

        // 检查3：产出物是否包含输入输出定义
        if (!containsInputOutputDefinition(artifact)) {
            score -= 15.0;
            logger.debug("功能性评估：缺少输入输出定义，扣15分");
        }

        // 检查4：产出物是否包含边界条件处理
        if (!containsBoundaryHandling(artifact)) {
            score -= 10.0;
            logger.debug("功能性评估：缺少边界条件处理，扣10分");
        }

        return Math.max(0.0, Math.min(100.0, score));
    }

    /**
     * 质量评估
     *
     * 评估代码质量、可维护性和可读性，检查项包括：
     * 1. 代码注释覆盖率
     * 2. 代码结构清晰度（方法长度、类长度）
     * 3. 命名规范性
     * 4. 重复代码检测
     *
     * @param artifact 产出物内容
     * @return 质量评分（0-100）
     */
    private double evaluateQuality(String artifact) {
        double score = 100.0;

        // 检查1：代码注释覆盖率
        double commentRatio = calculateCommentRatio(artifact);
        if (commentRatio < 0.1) {
            score -= 20.0;
            logger.debug("质量评估：注释覆盖率过低 ({})，扣20分", String.format("%.2f%%", commentRatio * 100));
        } else if (commentRatio < 0.2) {
            score -= 10.0;
            logger.debug("质量评估：注释覆盖率偏低 ({})，扣10分", String.format("%.2f%%", commentRatio * 100));
        }

        // 检查2：代码结构清晰度（行数过长扣分）
        int lineCount = artifact.split("\n").length;
        if (lineCount > 500) {
            score -= 15.0;
            logger.debug("质量评估：代码行数过多 ({}行)，扣15分", lineCount);
        } else if (lineCount > 300) {
            score -= 5.0;
            logger.debug("质量评估：代码行数偏多 ({}行)，扣5分", lineCount);
        }

        // 检查3：命名规范性（检查是否存在单字母变量或不符合规范的命名）
        double namingScore = evaluateNamingConventions(artifact);
        score *= (0.7 + 0.3 * namingScore / 100.0);
        logger.debug("质量评估：命名规范性评分 {}, 加权后分数 {}", namingScore, score);

        // 检查4：重复代码检测（简单检测连续重复行）
        int duplicateLines = countDuplicateLines(artifact);
        if (duplicateLines > 10) {
            score -= 15.0;
            logger.debug("质量评估：重复代码行数过多 ({}行)，扣15分", duplicateLines);
        } else if (duplicateLines > 5) {
            score -= 5.0;
            logger.debug("质量评估：存在重复代码 ({}行)，扣5分", duplicateLines);
        }

        return Math.max(0.0, Math.min(100.0, score));
    }

    /**
     * 安全性评估
     *
     * 评估安全漏洞和风险点，检查项包括：
     * 1. 硬编码密钥/密码检测
     * 2. SQL注入风险检测
     * 3. 命令注入风险检测
     * 4. 敏感信息泄露检测
     *
     * @param artifact 产出物内容
     * @return 安全性评分（0-100）
     */
    private double evaluateSecurity(String artifact) {
        double score = 100.0;
        String lowerArtifact = artifact.toLowerCase();

        // 检查1：硬编码密钥/密码检测
        if (containsHardcodedSecrets(lowerArtifact)) {
            score -= 30.0;
            logger.debug("安全性评估：检测到硬编码密钥/密码，扣30分");
        }

        // 检查2：SQL注入风险检测
        if (containsSqlInjectionRisk(lowerArtifact)) {
            score -= 25.0;
            logger.debug("安全性评估：检测到SQL注入风险，扣25分");
        }

        // 检查3：命令注入风险检测
        if (containsCommandInjectionRisk(lowerArtifact)) {
            score -= 25.0;
            logger.debug("安全性评估：检测到命令注入风险，扣25分");
        }

        // 检查4：敏感信息泄露检测
        if (containsSensitiveDataExposure(lowerArtifact)) {
            score -= 20.0;
            logger.debug("安全性评估：检测到敏感信息泄露风险，扣20分");
        }

        return Math.max(0.0, Math.min(100.0, score));
    }

    /**
     * 性能评估
     *
     * 评估执行效率和资源消耗，检查项包括：
     * 1. 嵌套循环深度检测
     * 2. 大对象创建检测
     * 3. 同步阻塞检测
     * 4. 资源未释放检测
     *
     * @param artifact 产出物内容
     * @return 性能评分（0-100）
     */
    private double evaluatePerformance(String artifact) {
        double score = 100.0;

        // 检查1：嵌套循环深度检测
        int maxNestingDepth = calculateMaxLoopNesting(artifact);
        if (maxNestingDepth >= 4) {
            score -= 25.0;
            logger.debug("性能评估：嵌套循环过深 ({}层)，扣25分", maxNestingDepth);
        } else if (maxNestingDepth >= 3) {
            score -= 10.0;
            logger.debug("性能评估：嵌套循环较深 ({}层)，扣10分", maxNestingDepth);
        }

        // 检查2：大对象创建检测
        if (containsLargeObjectCreation(artifact)) {
            score -= 15.0;
            logger.debug("性能评估：检测到大对象创建，扣15分");
        }

        // 检查3：同步阻塞检测
        if (containsSynchronousBlocking(artifact)) {
            score -= 15.0;
            logger.debug("性能评估：检测到同步阻塞操作，扣15分");
        }

        // 检查4：资源未释放检测
        if (containsResourceLeak(artifact)) {
            score -= 20.0;
            logger.debug("性能评估：检测到资源未释放风险，扣20分");
        }

        return Math.max(0.0, Math.min(100.0, score));
    }

    /**
     * Karpathy原则评估
     *
     * 调用 KarpathyValidator 验证产出物是否符合四大核心原则：
     * 1. Think Before Coding - 三思而后行
     * 2. Simplicity First - 简单优先
     * 3. Surgical Changes - 精准修改
     * 4. Goal-Driven - 目标驱动
     *
     * 评分规则：
     * - 基础分100分
     * - 每个CRITICAL违规扣25分
     * - 每个ERROR违规扣15分
     * - 每个WARNING违规扣5分
     * - 每个LOW违规扣2分
     *
     * @param artifact 产出物内容
     * @return Karpathy评估结果，包含评分和违规项
     */
    private KarpathyEvaluationResult evaluateKarpathy(String artifact) {
        double score = 100.0;
        List<ValidationViolation> violations = new ArrayList<>();

        try {
            List<ValidationViolation> detectedViolations = karpathyValidator.validate(artifact);
            if (detectedViolations != null) {
                violations.addAll(detectedViolations);
            }

            // 根据违规严重程度扣分
            for (ValidationViolation violation : violations) {
                Severity severity = violation.getSeverity();
                if (severity == Severity.CRITICAL) {
                    score -= 25.0;
                } else if (severity == Severity.ERROR || severity == Severity.HIGH) {
                    score -= 15.0;
                } else if (severity == Severity.WARNING || severity == Severity.MEDIUM) {
                    score -= 5.0;
                } else if (severity == Severity.LOW) {
                    score -= 2.0;
                }
            }
        } catch (Exception e) {
            logger.error("Karpathy验证异常: {}", e.getMessage(), e);
            score -= 20.0;
        }

        score = Math.max(0.0, Math.min(100.0, score));
        logger.debug("Karpathy评估完成，评分: {}, 违规数: {}", score, violations.size());

        return new KarpathyEvaluationResult(score, violations);
    }

    /**
     * 计算综合评分
     *
     * 综合评分 = Σ(维度分数 × 权重)
     * = functionalScore * 0.30 + qualityScore * 0.25
     * + securityScore * 0.25 + performanceScore * 0.10
     * + karpathyScore * 0.10
     *
     * @param dimensionScores 各维度评分
     * @return 综合评分（0-100）
     */
    private double calculateOverallScore(Map<String, Double> dimensionScores) {
        double overallScore = 0.0;

        overallScore += dimensionScores.getOrDefault(DIMENSION_FUNCTIONAL, 0.0) * WEIGHT_FUNCTIONAL;
        overallScore += dimensionScores.getOrDefault(DIMENSION_QUALITY, 0.0) * WEIGHT_QUALITY;
        overallScore += dimensionScores.getOrDefault(DIMENSION_SECURITY, 0.0) * WEIGHT_SECURITY;
        overallScore += dimensionScores.getOrDefault(DIMENSION_PERFORMANCE, 0.0) * WEIGHT_PERFORMANCE;
        overallScore += dimensionScores.getOrDefault(DIMENSION_KARPATHY, 0.0) * WEIGHT_KARPATHY;

        return Math.round(overallScore * 100.0) / 100.0;
    }

    /**
     * 创建产出物为空时的评估报告
     *
     * @return 拒绝评估报告
     */
    private EvaluationReport createEmptyArtifactReport() {
        Map<String, Double> dimensionScores = new HashMap<>();
        dimensionScores.put(DIMENSION_FUNCTIONAL, 0.0);
        dimensionScores.put(DIMENSION_QUALITY, 0.0);
        dimensionScores.put(DIMENSION_SECURITY, 0.0);
        dimensionScores.put(DIMENSION_PERFORMANCE, 0.0);
        dimensionScores.put(DIMENSION_KARPATHY, 0.0);

        List<String> suggestions = new ArrayList<>();
        suggestions.add("产出物为空，请提供有效的产出物内容");

        EvaluationReport report = new EvaluationReport();
        report.setOverallScore(0.0);
        report.setDimensionScores(dimensionScores);
        report.setViolations(new ArrayList<>());
        report.setSuggestions(suggestions);
        report.setVerdict(Verdict.REJECTED);
        report.setEvaluatedAt(Instant.now());
        return report;
    }

    /**
     * 根据维度评分生成改进建议
     *
     * @param dimension  维度名称
     * @param score      维度评分
     * @param suggestions 改进建议列表（输出参数）
     */
    private void generateDimensionSuggestions(String dimension, double score, List<String> suggestions) {
        if (score >= 80.0) {
            return;
        }

        String dimensionDisplayName = getDimensionDisplayName(dimension);

        if (score < 60.0) {
            suggestions.add(dimensionDisplayName + "维度评分严重不足（" + String.format("%.1f", score) + "分），需要重点改进");
        } else {
            suggestions.add(dimensionDisplayName + "维度评分偏低（" + String.format("%.1f", score) + "分），建议优化提升");
        }

        // 根据具体维度给出针对性建议
        switch (dimension) {
            case DIMENSION_FUNCTIONAL:
                if (score < 60.0) {
                    suggestions.add("功能性建议：确保产出物包含完整的功能实现，避免占位符代码");
                }
                break;
            case DIMENSION_QUALITY:
                if (score < 60.0) {
                    suggestions.add("质量建议：增加代码注释、优化命名规范、减少重复代码");
                }
                break;
            case DIMENSION_SECURITY:
                if (score < 60.0) {
                    suggestions.add("安全性建议：移除硬编码密钥、使用参数化查询、避免命令注入");
                }
                break;
            case DIMENSION_PERFORMANCE:
                if (score < 60.0) {
                    suggestions.add("性能建议：减少嵌套循环、使用异步操作、及时释放资源");
                }
                break;
            case DIMENSION_KARPATHY:
                if (score < 60.0) {
                    suggestions.add("Karpathy合规建议：遵循四大核心原则，移除占位符和投机性代码");
                }
                break;
            default:
                break;
        }
    }

    /**
     * 获取维度显示名称
     *
     * @param dimension 维度标识
     * @return 维度显示名称
     */
    private String getDimensionDisplayName(String dimension) {
        switch (dimension) {
            case DIMENSION_FUNCTIONAL:
                return "功能性";
            case DIMENSION_QUALITY:
                return "质量";
            case DIMENSION_SECURITY:
                return "安全性";
            case DIMENSION_PERFORMANCE:
                return "性能";
            case DIMENSION_KARPATHY:
                return "Karpathy合规";
            default:
                return dimension;
        }
    }

    // ==================== 功能性评估辅助方法 ====================

    /**
     * 检查产出物是否仅包含占位符
     *
     * @param artifact 产出物内容
     * @return 如果仅包含占位符则返回 true
     */
    private boolean containsPlaceholderOnly(String artifact) {
        String trimmed = artifact.trim().toLowerCase();
        return trimmed.contains("todo") && trimmed.length() < 100
                || trimmed.contains("placeholder") && trimmed.length() < 100
                || trimmed.equals("pass")
                || trimmed.equals("...");
    }

    /**
     * 计算产出物与评估标准的相关性
     *
     * 通过关键词匹配计算相关性评分
     *
     * @param artifact 产出物内容
     * @param criteria 评估标准
     * @return 相关性评分（0-100）
     */
    private double calculateRelevance(String artifact, String criteria) {
        if (criteria == null || criteria.trim().isEmpty()) {
            return 80.0;
        }

        String[] criteriaKeywords = criteria.toLowerCase().split("[\\s,;，；]+");
        String lowerArtifact = artifact.toLowerCase();

        int matchedCount = 0;
        for (String keyword : criteriaKeywords) {
            if (keyword.length() >= 2 && lowerArtifact.contains(keyword)) {
                matchedCount++;
            }
        }

        if (criteriaKeywords.length == 0) {
            return 80.0;
        }

        double matchRate = (double) matchedCount / criteriaKeywords.length;
        return Math.min(100.0, matchRate * 120.0);
    }

    /**
     * 检查产出物是否包含输入输出定义
     *
     * @param artifact 产出物内容
     * @return 如果包含输入输出定义则返回 true
     */
    private boolean containsInputOutputDefinition(String artifact) {
        String lower = artifact.toLowerCase();
        return lower.contains("input") || lower.contains("output")
                || lower.contains("输入") || lower.contains("输出")
                || lower.contains("param") || lower.contains("return")
                || lower.contains("参数") || lower.contains("返回");
    }

    /**
     * 检查产出物是否包含边界条件处理
     *
     * @param artifact 产出物内容
     * @return 如果包含边界条件处理则返回 true
     */
    private boolean containsBoundaryHandling(String artifact) {
        String lower = artifact.toLowerCase();
        return lower.contains("null") || lower.contains("empty") || lower.contains("boundary")
                || lower.contains("边界") || lower.contains("异常") || lower.contains("exception")
                || lower.contains("validate") || lower.contains("check");
    }

    // ==================== 质量评估辅助方法 ====================

    /**
     * 计算注释覆盖率
     *
     * 注释行数 / 总行数
     *
     * @param artifact 产出物内容
     * @return 注释覆盖率（0.0 ~ 1.0）
     */
    private double calculateCommentRatio(String artifact) {
        String[] lines = artifact.split("\n");
        int totalLines = lines.length;
        if (totalLines == 0) {
            return 0.0;
        }

        int commentLines = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("//") || trimmed.startsWith("/*")
                    || trimmed.startsWith("*") || trimmed.startsWith("<!--")
                    || trimmed.startsWith("#") || trimmed.startsWith("--")) {
                commentLines++;
            }
        }

        return (double) commentLines / totalLines;
    }

    /**
     * 评估命名规范
     *
     * 检查是否存在不规范的命名（单字母变量、全大写变量名等）
     *
     * @param artifact 产出物内容
     * @return 命名规范性评分（0-100）
     */
    private double evaluateNamingConventions(String artifact) {
        double score = 100.0;

        // 检测单字母变量声明（排除循环变量 i, j, k）
        String[] lines = artifact.split("\n");
        int singleLetterCount = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.matches(".*\\b(int|long|double|float|String|var)\\s+[a-z]\\s*[=;].*")) {
                String varName = trimmed.replaceAll(".*\\b(int|long|double|float|String|var)\\s+([a-z])\\s*[=;].*", "$2");
                if (!varName.equals("i") && !varName.equals("j") && !varName.equals("k")
                        && !varName.equals("e") && !varName.equals("x")) {
                    singleLetterCount++;
                }
            }
        }

        if (singleLetterCount > 5) {
            score -= 20.0;
        } else if (singleLetterCount > 2) {
            score -= 10.0;
        }

        return Math.max(0.0, score);
    }

    /**
     * 统计重复代码行数
     *
     * 检测连续重复的代码行
     *
     * @param artifact 产出物内容
     * @return 重复代码行数
     */
    private int countDuplicateLines(String artifact) {
        String[] lines = artifact.split("\n");
        int duplicateCount = 0;
        String prevLine = "";

        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && trimmed.equals(prevLine)) {
                duplicateCount++;
            }
            prevLine = trimmed;
        }

        return duplicateCount;
    }

    // ==================== 安全性评估辅助方法 ====================

    /**
     * 检测硬编码密钥/密码
     *
     * @param lowerArtifact 小写化的产出物内容
     * @return 如果检测到硬编码密钥则返回 true
     */
    private boolean containsHardcodedSecrets(String lowerArtifact) {
        return lowerArtifact.contains("password=") || lowerArtifact.contains("passwd=")
                || lowerArtifact.contains("secret=") || lowerArtifact.contains("api_key=")
                || lowerArtifact.contains("apikey=") || lowerArtifact.contains("token=")
                || lowerArtifact.contains("private_key=") || lowerArtifact.contains("accesskey=")
                || lowerArtifact.contains("密码=") || lowerArtifact.contains("密钥=");
    }

    /**
     * 检测SQL注入风险
     *
     * @param lowerArtifact 小写化的产出物内容
     * @return 如果检测到SQL注入风险则返回 true
     */
    private boolean containsSqlInjectionRisk(String lowerArtifact) {
        return (lowerArtifact.contains("select ") && lowerArtifact.contains("+"))
                || (lowerArtifact.contains("insert ") && lowerArtifact.contains("+"))
                || (lowerArtifact.contains("update ") && lowerArtifact.contains("+"))
                || (lowerArtifact.contains("delete ") && lowerArtifact.contains("+"))
                || lowerArtifact.contains("statement.execute(")
                || lowerArtifact.contains("string.format") && lowerArtifact.contains("sql");
    }

    /**
     * 检测命令注入风险
     *
     * @param lowerArtifact 小写化的产出物内容
     * @return 如果检测到命令注入风险则返回 true
     */
    private boolean containsCommandInjectionRisk(String lowerArtifact) {
        return (lowerArtifact.contains("runtime.exec") || lowerArtifact.contains("processbuilder"))
                && lowerArtifact.contains("+")
                || lowerArtifact.contains("eval(")
                || lowerArtifact.contains("system(") && lowerArtifact.contains("+");
    }

    /**
     * 检测敏感信息泄露风险
     *
     * @param lowerArtifact 小写化的产出物内容
     * @return 如果检测到敏感信息泄露风险则返回 true
     */
    private boolean containsSensitiveDataExposure(String lowerArtifact) {
        return lowerArtifact.contains("log.info") && (lowerArtifact.contains("password") || lowerArtifact.contains("token"))
                || lowerArtifact.contains("print") && lowerArtifact.contains("password")
                || lowerArtifact.contains("system.out") && lowerArtifact.contains("secret")
                || lowerArtifact.contains("console.log") && lowerArtifact.contains("password");
    }

    // ==================== 性能评估辅助方法 ====================

    /**
     * 计算最大循环嵌套深度
     *
     * @param artifact 产出物内容
     * @return 最大循环嵌套深度
     */
    private int calculateMaxLoopNesting(String artifact) {
        int maxDepth = 0;
        int currentDepth = 0;

        String[] lines = artifact.split("\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("for ") || trimmed.startsWith("while ") || trimmed.startsWith("for(")
                    || trimmed.startsWith("while(") || trimmed.contains(".stream().for")
                    || trimmed.contains(".foreach(")) {
                currentDepth++;
                maxDepth = Math.max(maxDepth, currentDepth);
            }
            if (trimmed.equals("}") && currentDepth > 0) {
                currentDepth--;
            }
        }

        return maxDepth;
    }

    /**
     * 检测大对象创建
     *
     * @param artifact 产出物内容
     * @return 如果检测到大对象创建则返回 true
     */
    private boolean containsLargeObjectCreation(String artifact) {
        String lower = artifact.toLowerCase();
        return lower.contains("new byte[") && (lower.contains("10000") || lower.contains("100000"))
                || lower.contains("new arraylist<>(") && (lower.contains("10000") || lower.contains("100000"))
                || lower.contains("new hashmap<>(") && (lower.contains("10000") || lower.contains("100000"))
                || lower.contains("arrays.fill(") && (lower.contains("10000") || lower.contains("100000"));
    }

    /**
     * 检测同步阻塞操作
     *
     * @param artifact 产出物内容
     * @return 如果检测到同步阻塞则返回 true
     */
    private boolean containsSynchronousBlocking(String artifact) {
        String lower = artifact.toLowerCase();
        return lower.contains("thread.sleep(") || lower.contains(".wait(")
                || lower.contains(".join()") || lower.contains("countdownlatch")
                || lower.contains("synchronized") && lower.contains("block");
    }

    /**
     * 检测资源未释放风险
     *
     * @param artifact 产出物内容
     * @return 如果检测到资源未释放风险则返回 true
     */
    private boolean containsResourceLeak(String artifact) {
        String lower = artifact.toLowerCase();
        boolean opensResource = lower.contains("new fileinputstream(") || lower.contains("new fileoutputstream(")
                || lower.contains("new bufferedreader(") || lower.contains("new connection(")
                || lower.contains("openconnection()") || lower.contains("getconnection()");
        boolean usesTryWithResources = lower.contains("try(") || lower.contains("try (")
                || lower.contains("finally") && (lower.contains("close()") || lower.contains(".close()"));

        return opensResource && !usesTryWithResources;
    }

    // ==================== 内部类 ====================

    /**
     * Karpathy评估结果
     *
     * 封装Karpathy验证的评分和违规项
     */
    private static class KarpathyEvaluationResult {

        /** Karpathy合规评分（0-100） */
        private final double score;

        /** Karpathy验证违规项 */
        private final List<ValidationViolation> violations;

        /**
         * 构造函数
         *
         * @param score      评分
         * @param violations 违规项
         */
        KarpathyEvaluationResult(double score, List<ValidationViolation> violations) {
            this.score = score;
            this.violations = violations != null ? new ArrayList<>(violations) : new ArrayList<>();
        }

        double getScore() {
            return score;
        }

        List<ValidationViolation> getViolations() {
            return violations;
        }
    }
}
