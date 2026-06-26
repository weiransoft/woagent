package com.weiransoft.woagent.business.cybernetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 守护协调服务
 *
 * 基于 trae-multi-agent 的 GuardCoordinator 机制，
 * 实现三阶段守护：执行前预验证 → 实时监控 → 执行后审查。
 *
 * 核心功能：
 * 1. 执行前预验证（preValidate）：Karpathy原则验证 + 业务规则检查 + 补偿策略推荐
 * 2. 实时监控（detectAnomalies）：异常模式检测（重复超时/错误集中/内存泄漏）
 * 3. 执行后审查（postReview）：结果分析 + 经验教训提取
 *
 * 内置补偿策略库，根据错误类型推荐对应的补偿策略：
 * - timeout → 前馈策略（增加超时时间、简化任务、启用缓存）
 * - memory_error → 反馈策略（减少并发、清理内存、优化数据结构）
 * - syntax_error → 前馈策略（语法检查、格式化代码、使用lint工具）
 * - network_error → 混合策略（重试连接、使用备用节点、降级服务）
 * - unknown → 反馈策略（记录详细日志、切换保守策略、通知监控系统）
 *
 * 内置异常模式库：
 * - repeated_timeout: 重复超时（超时次数 >= 3）
 * - error_concentration: 错误集中（错误率 > 30%）
 * - memory_leak: 内存泄漏（内存趋势 > 10%）
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
@Service
public class GuardService {

    private static final Logger logger = LoggerFactory.getLogger(GuardService.class);

    /**
     * Karpathy原则验证器
     * 用于执行前预验证中的Karpathy原则检查
     */
    private final KarpathyValidator karpathyValidator;

    /**
     * 控制论配置
     * 提供守护服务的可配置参数
     */
    private final CyberneticsConfig cyberneticsConfig;

    /**
     * 补偿策略库（线程安全）
     * Key: 错误类型（timeout, memory_error, syntax_error, network_error, unknown）
     * Value: 对应的补偿策略
     * 使用 ConcurrentHashMap 保证并发读写安全
     */
    private final ConcurrentHashMap<String, CompensationStrategy> compensationStrategies;

    /**
     * 异常模式库（线程安全）
     * 使用 CopyOnWriteArrayList 保证并发读写安全，适用于读多写少场景
     * 模式匹配通过遍历列表查找 patternType 实现
     */
    private final CopyOnWriteArrayList<AnomalyPatternDefinition> anomalyPatterns;

    /**
     * 构造函数 - 通过Spring依赖注入初始化
     *
     * @param karpathyValidator Karpathy原则验证器
     * @param cyberneticsConfig 控制论配置
     */
    @Autowired
    public GuardService(KarpathyValidator karpathyValidator,
                        CyberneticsConfig cyberneticsConfig) {
        this.karpathyValidator = karpathyValidator;
        this.cyberneticsConfig = cyberneticsConfig;
        this.compensationStrategies = new ConcurrentHashMap<>();
        this.anomalyPatterns = new CopyOnWriteArrayList<>();

        initializeDefaultStrategies();
        initializeDefaultPatterns();

        logger.info("GuardService 初始化完成，补偿策略数: {}, 异常模式数: {}",
                compensationStrategies.size(), anomalyPatterns.size());
    }

    /**
     * 执行前预验证
     *
     * 三步验证流程：
     * 1. Karpathy原则验证：调用 KarpathyValidator 检查内容是否符合四大核心原则
     * 2. 业务规则检查：检查内容的基本合法性（非空、长度限制、复杂度等）
     * 3. 补偿策略推荐：根据验证结果推荐对应的补偿策略
     *
     * @param content 待验证的内容文本
     * @return 验证结果 Mono，包含是否通过、违规列表、补偿策略和风险等级
     */
    public Mono<GuardValidationResult> preValidate(String content) {
        logger.debug("执行前预验证开始，内容长度: {}", content != null ? content.length() : 0);

        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();

            List<ValidationViolation> allViolations = new ArrayList<>();
            List<CompensationStrategy> recommendedCompensations = new ArrayList<>();

            // 第一步：Karpathy原则验证
            List<ValidationViolation> karpathyViolations = performKarpathyValidation(content);
            allViolations.addAll(karpathyViolations);

            // 第二步：业务规则检查
            List<ValidationViolation> businessViolations = performBusinessRuleCheck(content);
            allViolations.addAll(businessViolations);

            // 第三步：补偿策略推荐
            for (ValidationViolation violation : allViolations) {
                CompensationStrategy strategy = resolveCompensationStrategy(violation);
                if (strategy != null) {
                    recommendedCompensations.add(strategy);
                }
            }

            // 确定风险等级
            RiskLevel riskLevel = determineRiskLevel(allViolations);

            // 判断是否通过：无违规项或仅存在 LOW 级别违规时通过
            boolean passed = allViolations.isEmpty()
                    || allViolations.stream().allMatch(v -> v.getSeverity() == Severity.LOW);

            long duration = System.currentTimeMillis() - startTime;
            logger.info("执行前预验证完成，通过: {}, 违规数: {}, 风险等级: {}, 耗时: {}ms",
                    passed, allViolations.size(), riskLevel, duration);

            return new GuardValidationResult(passed, allViolations, recommendedCompensations, riskLevel);
        });
    }

    /**
     * 执行前预验证（兼容 FeedbackControlService 的重载版本）
     *
     * 提供 Map 形式的返回结果，包含 passed、riskLevel、compensations 等字段，
     * 便于 FeedbackControlService 直接使用。
     *
     * @param criteria   评估标准/内容描述
     * @param complexity 任务复杂度（1-10）
     * @param context    额外上下文信息（如 hasDependencies、isCritical 等）
     * @return 验证结果 Map，包含 passed(Boolean)、riskLevel(String)、compensations(List)
     */
    public Map<String, Object> preValidate(String criteria, int complexity, Map<String, Object> context) {
        logger.debug("执行前预验证（兼容版本），criteria: {}, complexity: {}", criteria, complexity);

        // 委托给核心 preValidate 方法
        GuardValidationResult result = preValidate(criteria).block();

        Map<String, Object> resultMap = new HashMap<>();
        if (result != null) {
            resultMap.put("passed", result.isPassed());
            resultMap.put("riskLevel", result.getRiskLevel() != null ? result.getRiskLevel().name() : "LOW");
            resultMap.put("violations", result.getViolations());
            resultMap.put("compensations", result.getCompensations());
        } else {
            resultMap.put("passed", false);
            resultMap.put("riskLevel", "CRITICAL");
            resultMap.put("violations", Collections.emptyList());
            resultMap.put("compensations", Collections.emptyList());
        }

        return resultMap;
    }

    /**
     * 异常模式检测
     *
     * 根据异常检测上下文中的指标数据，匹配内置异常模式库，
     * 检测重复超时、错误集中、内存泄漏等异常情况。
     *
     * 检测逻辑：
     * - repeated_timeout: 超时次数 >= 3 时触发
     * - error_concentration: 错误率 > 30% 时触发
     * - memory_leak: 内存趋势 > 10% 时触发
     *
     * @param context 异常检测上下文，包含超时次数、错误率等指标
     * @return 异常告警列表 Mono，包含所有检测到的异常告警
     */
    public Mono<List<AnomalyAlert>> detectAnomalies(AnomalyContext context) {
        logger.debug("异常模式检测开始，任务ID: {}", context != null ? context.getTaskId() : "null");

        return Mono.fromCallable(() -> {
            if (context == null) {
                logger.warn("异常检测上下文为空，跳过检测");
                return Collections.<AnomalyAlert>emptyList();
            }

            List<AnomalyAlert> alerts = new ArrayList<>();

            // 遍历所有异常模式进行匹配
            for (AnomalyPatternDefinition pattern : anomalyPatterns) {
                if (matchPattern(context, pattern)) {
                    AnomalyAlert alert = createAlert(context, pattern);
                    alerts.add(alert);
                    logger.warn("检测到异常模式: {}, 任务ID: {}, 严重程度: {}",
                            pattern.getPatternType(), context.getTaskId(), pattern.getSeverity());
                }
            }

            logger.info("异常模式检测完成，任务ID: {}, 检测到异常数: {}",
                    context.getTaskId(), alerts.size());

            return alerts;
        });
    }

    /**
     * 执行后审查
     *
     * 分析执行结果，提取经验教训，为后续执行提供改进建议。
     *
     * 审查流程：
     * 1. 结果分析：根据执行结果判定成功/部分成功/失败
     * 2. 错误分析：分析错误消息，识别错误类型和根因
     * 3. 经验教训提取：总结执行中的经验教训
     * 4. 改进建议生成：基于分析结果生成改进建议
     *
     * @param context 审查上下文，包含任务ID、执行结果、执行时长和错误消息
     * @return 审查结果 Mono，包含经验教训和改进建议
     */
    public Mono<ReviewResult> postReview(ReviewContext context) {
        logger.debug("执行后审查开始，任务ID: {}", context != null ? context.getTaskId() : "null");

        return Mono.fromCallable(() -> {
            if (context == null) {
                logger.warn("审查上下文为空，跳过审查");
                return ReviewResult.empty();
            }

            List<String> lessonsLearned = new ArrayList<>();
            List<String> improvementSuggestions = new ArrayList<>();
            List<String> patternsLearned = new ArrayList<>();

            // 第一步：结果分析
            if (context.isSuccess()) {
                patternsLearned.add("任务成功完成");
                lessonsLearned.add("当前策略适用于此类任务，可继续沿用");
            } else if (context.isPartialSuccess()) {
                patternsLearned.add("任务部分成功");
                lessonsLearned.add("任务部分完成，需关注失败部分的原因");
                improvementSuggestions.add("检查部分失败的原因，优化执行策略");
            } else {
                patternsLearned.add("任务失败");
                lessonsLearned.add("当前策略不适用于此类任务，需调整");
            }

            // 第二步：错误分析
            if (context.hasErrors()) {
                analyzeErrors(context, lessonsLearned, improvementSuggestions);
            }

            // 第三步：执行时长分析
            analyzeExecutionTime(context, lessonsLearned, improvementSuggestions);

            // 第四步：补偿策略推荐
            recommendStrategiesFromErrors(context, improvementSuggestions);

            logger.info("执行后审查完成，任务ID: {}, 经验教训数: {}, 改进建议数: {}",
                    context.getTaskId(), lessonsLearned.size(), improvementSuggestions.size());

            return new ReviewResult(
                    context.getExecutionResult(),
                    patternsLearned,
                    lessonsLearned,
                    improvementSuggestions
            );
        });
    }

    /**
     * 添加自定义补偿策略
     *
     * @param errorType 错误类型
     * @param strategy  补偿策略
     */
    public void addCompensationStrategy(String errorType, CompensationStrategy strategy) {
        if (errorType != null && strategy != null) {
            compensationStrategies.put(errorType, strategy);
            logger.info("添加自定义补偿策略: errorType={}", errorType);
        }
    }

    /**
     * 添加自定义异常模式
     *
     * @param patternType 异常模式类型
     * @param pattern     异常模式定义
     */
    public void addAnomalyPattern(String patternType, AnomalyPatternDefinition pattern) {
        if (patternType != null && pattern != null) {
            anomalyPatterns.add(pattern);
            logger.info("添加自定义异常模式: patternType={}", patternType);
        }
    }

    /**
     * 获取补偿策略数量
     *
     * @return 补偿策略数量
     */
    public int getCompensationStrategyCount() {
        return compensationStrategies.size();
    }

    /**
     * 获取异常模式数量
     *
     * @return 异常模式数量
     */
    public int getAnomalyPatternCount() {
        return anomalyPatterns.size();
    }

    // ==================== 私有方法 ====================

    /**
     * 初始化默认补偿策略库
     *
     * 使用 CompensationStrategy 枚举常量初始化策略映射：
     * - timeout → TIMEOUT（前馈策略，主动预防）
     * - memory_error → MEMORY_ERROR（反馈策略，事后修正）
     * - syntax_error → SYNTAX_ERROR（前馈策略，主动预防）
     * - network_error → NETWORK_ERROR（混合策略，前馈+反馈）
     * - unknown → UNKNOWN（反馈策略，保守处理）
     */
    private void initializeDefaultStrategies() {
        compensationStrategies.put("timeout", CompensationStrategy.TIMEOUT);
        compensationStrategies.put("memory_error", CompensationStrategy.MEMORY_ERROR);
        compensationStrategies.put("syntax_error", CompensationStrategy.SYNTAX_ERROR);
        compensationStrategies.put("network_error", CompensationStrategy.NETWORK_ERROR);
        compensationStrategies.put("unknown", CompensationStrategy.UNKNOWN);
    }

    /**
     * 初始化默认异常模式库
     *
     * 模式定义：
     * - repeated_timeout: 重复超时模式，超时次数 >= 3 时触发，高风险
     * - error_concentration: 错误集中模式，错误率 > 30% 时触发，严重风险
     * - memory_leak: 内存泄漏模式，内存趋势 > 10% 时触发，高风险
     */
    private void initializeDefaultPatterns() {
        anomalyPatterns.add(new AnomalyPatternDefinition(
                "pattern_timeout_repeated",
                "repeated_timeout",
                "超时次数 >= 3",
                List.of("执行时间持续增长", "超时频率增加"),
                "降低任务复杂度或启用快速失败模式",
                Severity.HIGH
        ));

        anomalyPatterns.add(new AnomalyPatternDefinition(
                "pattern_error_concentration",
                "error_concentration",
                "错误率 > 30%",
                List.of("错误率超过30%", "特定类型错误集中"),
                "暂停任务并分析根因",
                Severity.CRITICAL
        ));

        anomalyPatterns.add(new AnomalyPatternDefinition(
                "pattern_memory_leak",
                "memory_leak",
                "内存趋势 > 10%",
                List.of("内存使用持续增长", "GC频率增加"),
                "触发内存清理或重启执行环境",
                Severity.HIGH
        ));
    }

    /**
     * 执行Karpathy原则验证
     *
     * 调用 KarpathyValidator 对内容进行四大核心原则验证：
     * 1. Think Before Coding - 三思而后行
     * 2. Simplicity First - 简单优先
     * 3. Surgical Changes - 精准修改
     * 4. Goal-Driven - 目标驱动
     *
     * @param content 待验证内容
     * @return Karpathy验证发现的违规项列表
     */
    private List<ValidationViolation> performKarpathyValidation(String content) {
        if (content == null || content.isEmpty()) {
            logger.warn("待验证内容为空，跳过Karpathy验证");
            return Collections.emptyList();
        }

        try {
            List<ValidationViolation> violations = karpathyValidator.validate(content);
            logger.debug("Karpathy验证完成，发现违规项: {}", violations.size());
            return violations != null ? violations : Collections.emptyList();
        } catch (Exception e) {
            logger.error("Karpathy验证异常: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 执行业务规则检查
     *
     * 检查内容的基本合法性：
     * 1. 内容非空检查
     * 2. 内容长度限制检查
     * 3. 内容复杂度检查
     * 4. 占位符代码检测
     *
     * @param content 待检查内容
     * @return 业务规则检查发现的违规项列表
     */
    private List<ValidationViolation> performBusinessRuleCheck(String content) {
        List<ValidationViolation> violations = new ArrayList<>();

        // 检查1：内容非空
        if (content == null || content.trim().isEmpty()) {
            violations.add(new ValidationViolation(
                    "rule_content_empty",
                    "内容为空",
                    "待验证内容不能为空",
                    Severity.ERROR
            ));
            return violations;
        }

        // 检查2：内容长度限制
        int maxLength = cyberneticsConfig != null ? cyberneticsConfig.getMaxContentLength() : 100000;
        if (content.length() > maxLength) {
            violations.add(new ValidationViolation(
                    "rule_content_too_long",
                    "内容过长",
                    "内容长度 " + content.length() + " 超过限制 " + maxLength,
                    Severity.WARNING
            ));
        }

        // 检查3：占位符代码检测
        if (containsPlaceholderCode(content)) {
            violations.add(new ValidationViolation(
                    "rule_placeholder_code",
                    "包含占位符代码",
                    "内容包含 TODO/FIXME/mock/简化实现 等占位符标记，违反 Surgical Changes 原则",
                    Severity.CRITICAL
            ));
        }

        // 检查4：投机性代码检测
        if (containsSpeculativeCode(content)) {
            violations.add(new ValidationViolation(
                    "rule_speculative_code",
                    "包含投机性代码",
                    "内容包含为未来预留的代码，违反 Simplicity First 原则",
                    Severity.ERROR
            ));
        }

        return violations;
    }

    /**
     * 检测内容是否包含占位符代码
     *
     * 对应 Karpathy 原则：Surgical Changes（精准修改）
     * 禁止使用 TODO/FIXME/mock/简化/占位 等标记
     *
     * @param content 待检测内容
     * @return 如果包含占位符代码则返回 true
     */
    private boolean containsPlaceholderCode(String content) {
        if (content == null) {
            return false;
        }
        String lowerContent = content.toLowerCase();
        return lowerContent.contains("todo") || lowerContent.contains("fixme")
                || lowerContent.contains("mock") || lowerContent.contains("stub")
                || lowerContent.contains("简化实现") || lowerContent.contains("模拟实现")
                || lowerContent.contains("占位实现") || lowerContent.contains("placeholder");
    }

    /**
     * 检测内容是否包含投机性代码
     *
     * 对应 Karpathy 原则：Simplicity First（简单优先）
     * 禁止为未来预留代码、添加"以后可能用到"的功能
     *
     * @param content 待检测内容
     * @return 如果包含投机性代码则返回 true
     */
    private boolean containsSpeculativeCode(String content) {
        if (content == null) {
            return false;
        }
        String lowerContent = content.toLowerCase();
        return lowerContent.contains("以后可能") || lowerContent.contains("为未来")
                || lowerContent.contains("预留") || lowerContent.contains("暂时不用")
                || lowerContent.contains("先留着");
    }

    /**
     * 根据违规项解析对应的补偿策略
     *
     * 根据违规项的错误类型，从补偿策略库中查找匹配的策略
     *
     * @param violation 违规项
     * @return 对应的补偿策略，如果没有匹配则返回 unknown 策略
     */
    private CompensationStrategy resolveCompensationStrategy(ValidationViolation violation) {
        if (violation == null) {
            return null;
        }

        // 根据违规ID中的错误类型关键词匹配补偿策略
        String violationId = violation.getRuleId().toLowerCase();

        if (violationId.contains("timeout")) {
            return compensationStrategies.get("timeout");
        } else if (violationId.contains("memory")) {
            return compensationStrategies.get("memory_error");
        } else if (violationId.contains("syntax")) {
            return compensationStrategies.get("syntax_error");
        } else if (violationId.contains("network")) {
            return compensationStrategies.get("network_error");
        }

        // 默认返回 unknown 策略
        return compensationStrategies.get("unknown");
    }

    /**
     * 根据违规项列表确定风险等级
     *
     * 风险等级判定规则：
     * - 存在 CRITICAL 级别违规 → CRITICAL
     * - 存在 ERROR/HIGH 级别违规 → HIGH
     * - 存在 WARNING/MEDIUM 级别违规 → MEDIUM
     * - 仅存在 LOW/INFO 级别违规或无违规 → LOW
     *
     * @param violations 违规项列表
     * @return 综合风险等级
     */
    private RiskLevel determineRiskLevel(List<ValidationViolation> violations) {
        if (violations == null || violations.isEmpty()) {
            return RiskLevel.LOW;
        }

        RiskLevel riskLevel = RiskLevel.LOW;

        for (ValidationViolation violation : violations) {
            Severity severity = violation.getSeverity();
            if (severity == Severity.CRITICAL) {
                return RiskLevel.CRITICAL;
            } else if (severity == Severity.ERROR || severity == Severity.HIGH) {
                riskLevel = RiskLevel.max(riskLevel, RiskLevel.HIGH);
            } else if (severity == Severity.WARNING || severity == Severity.MEDIUM) {
                riskLevel = RiskLevel.max(riskLevel, RiskLevel.MEDIUM);
            }
        }

        return riskLevel;
    }

    /**
     * 匹配异常模式
     *
     * 根据异常模式定义的触发条件，检查上下文指标是否满足触发条件
     *
     * @param context 异常检测上下文
     * @param pattern 异常模式定义
     * @return 如果匹配则返回 true
     */
    private boolean matchPattern(AnomalyContext context, AnomalyPatternDefinition pattern) {
        switch (pattern.getPatternType()) {
            case "repeated_timeout":
                return context.getTimeoutCount() >= 3;
            case "error_concentration":
                return context.getErrorRate() > 0.3;
            case "memory_leak":
                return context.getMemoryTrend() > 0.1;
            default:
                logger.warn("未知异常模式类型: {}", pattern.getPatternType());
                return false;
        }
    }

    /**
     * 创建异常告警
     *
     * 根据匹配的异常模式生成告警信息
     *
     * @param context 异常检测上下文
     * @param pattern 匹配的异常模式
     * @return 异常告警
     */
    private AnomalyAlert createAlert(AnomalyContext context, AnomalyPatternDefinition pattern) {
        String alertId = "alert_" + Instant.now().toEpochMilli() + "_" + UUID.randomUUID().toString().substring(0, 8);

        String description = String.format("任务 %s 触发异常模式 [%s]：%s。指标详情：超时次数=%d, 错误率=%.2f%%, 内存趋势=%.2f%%",
                context.getTaskId(),
                pattern.getPatternType(),
                pattern.getTriggerCondition(),
                context.getTimeoutCount(),
                context.getErrorRate() * 100,
                context.getMemoryTrend() * 100);

        return new AnomalyAlert(
                alertId,
                pattern.getPatternType(),
                description,
                pattern.getSeverity(),
                pattern.getRecommendedResponse(),
                Instant.now()
        );
    }

    /**
     * 分析错误消息，提取经验教训和改进建议
     *
     * @param context               审查上下文
     * @param lessonsLearned        经验教训列表（输出参数）
     * @param improvementSuggestions 改进建议列表（输出参数）
     */
    private void analyzeErrors(ReviewContext context,
                               List<String> lessonsLearned,
                               List<String> improvementSuggestions) {
        for (String errorMessage : context.getErrorMessages()) {
            // 根据错误消息中的关键词识别错误类型
            String errorType = identifyErrorType(errorMessage);
            lessonsLearned.add("错误类型: " + errorType + "，错误信息: " + errorMessage);

            // 根据错误类型推荐补偿策略
            CompensationStrategy strategy = compensationStrategies.get(errorType);
            if (strategy != null) {
                improvementSuggestions.add("下次遇到 " + errorType + " 时使用策略: "
                        + strategy.getStrategyId() + "（" + strategy.getStrategyType() + "），"
                        + "建议操作: " + String.join("、", strategy.getActions()));
            } else {
                improvementSuggestions.add("建议为 " + errorType + " 添加补偿策略");
            }
        }
    }

    /**
     * 分析执行时长，提取经验教训
     *
     * @param context               审查上下文
     * @param lessonsLearned        经验教训列表（输出参数）
     * @param improvementSuggestions 改进建议列表（输出参数）
     */
    private void analyzeExecutionTime(ReviewContext context,
                                      List<String> lessonsLearned,
                                      List<String> improvementSuggestions) {
        long executionTime = context.getExecutionTime();
        long timeoutThreshold = cyberneticsConfig != null
                ? cyberneticsConfig.getTimeoutThresholdMs()
                : 300000;

        if (executionTime > timeoutThreshold) {
            lessonsLearned.add("执行时长 " + executionTime + "ms 超过阈值 " + timeoutThreshold + "ms");
            improvementSuggestions.add("优化执行效率或增加超时时间阈值");
        } else if (executionTime > timeoutThreshold * 0.8) {
            lessonsLearned.add("执行时长接近超时阈值（" + (executionTime * 100 / timeoutThreshold) + "%）");
            improvementSuggestions.add("关注执行效率，避免后续执行超时");
        }
    }

    /**
     * 根据错误消息推荐补偿策略
     *
     * @param context               审查上下文
     * @param improvementSuggestions 改进建议列表（输出参数）
     */
    private void recommendStrategiesFromErrors(ReviewContext context,
                                                List<String> improvementSuggestions) {
        for (String errorMessage : context.getErrorMessages()) {
            String errorType = identifyErrorType(errorMessage);
            CompensationStrategy strategy = compensationStrategies.get(errorType);
            if (strategy != null && !strategy.getActions().isEmpty()) {
                improvementSuggestions.add("推荐 " + errorType + " 补偿策略: "
                        + String.join("、", strategy.getActions()));
            }
        }
    }

    /**
     * 识别错误类型
     *
     * 根据错误消息中的关键词识别错误类型
     *
     * @param errorMessage 错误消息
     * @return 识别出的错误类型，默认为 unknown
     */
    private String identifyErrorType(String errorMessage) {
        if (errorMessage == null) {
            return "unknown";
        }
        String lowerMessage = errorMessage.toLowerCase();

        if (lowerMessage.contains("timeout") || lowerMessage.contains("超时")) {
            return "timeout";
        } else if (lowerMessage.contains("memory") || lowerMessage.contains("内存")
                || lowerMessage.contains("oom") || lowerMessage.contains("out of memory")) {
            return "memory_error";
        } else if (lowerMessage.contains("syntax") || lowerMessage.contains("语法")
                || lowerMessage.contains("parse") || lowerMessage.contains("解析")) {
            return "syntax_error";
        } else if (lowerMessage.contains("network") || lowerMessage.contains("网络")
                || lowerMessage.contains("connection") || lowerMessage.contains("连接")) {
            return "network_error";
        }

        return "unknown";
    }

    // ==================== 内部类 ====================

    /**
     * 异常模式定义
     *
     * 描述一种异常模式的完整定义，包括触发条件、异常指标、推荐响应和严重程度
     */
    public static class AnomalyPatternDefinition {

        /** 模式唯一标识 */
        private final String patternId;

        /** 模式类型（如 repeated_timeout, error_concentration, memory_leak） */
        private final String patternType;

        /** 触发条件描述 */
        private final String triggerCondition;

        /** 异常指标列表 */
        private final List<String> anomalyIndicators;

        /** 推荐响应措施 */
        private final String recommendedResponse;

        /** 严重程度 */
        private final Severity severity;

        /**
         * 构造函数
         *
         * @param patternId         模式唯一标识
         * @param patternType       模式类型
         * @param triggerCondition  触发条件描述
         * @param anomalyIndicators 异常指标列表
         * @param recommendedResponse 推荐响应
         * @param severity          严重程度
         */
        public AnomalyPatternDefinition(String patternId,
                                        String patternType,
                                        String triggerCondition,
                                        List<String> anomalyIndicators,
                                        String recommendedResponse,
                                        Severity severity) {
            this.patternId = patternId;
            this.patternType = patternType;
            this.triggerCondition = triggerCondition;
            this.anomalyIndicators = anomalyIndicators != null ? new ArrayList<>(anomalyIndicators) : new ArrayList<>();
            this.recommendedResponse = recommendedResponse;
            this.severity = severity;
        }

        public String getPatternId() {
            return patternId;
        }

        public String getPatternType() {
            return patternType;
        }

        public String getTriggerCondition() {
            return triggerCondition;
        }

        public List<String> getAnomalyIndicators() {
            return Collections.unmodifiableList(anomalyIndicators);
        }

        public String getRecommendedResponse() {
            return recommendedResponse;
        }

        public Severity getSeverity() {
            return severity;
        }
    }

    /**
     * 审查结果
     *
     * 执行后审查的完整结果，包含执行结论、学到的模式、经验教训和改进建议
     */
    public static class ReviewResult {

        /** 执行结论（SUCCESS, PARTIAL_SUCCESS, FAILURE） */
        private final String outcome;

        /** 学到的模式列表 */
        private final List<String> patternsLearned;

        /** 经验教训列表 */
        private final List<String> lessonsLearned;

        /** 改进建议列表 */
        private final List<String> improvementSuggestions;

        /**
         * 构造函数
         *
         * @param outcome               执行结论
         * @param patternsLearned       学到的模式
         * @param lessonsLearned        经验教训
         * @param improvementSuggestions 改进建议
         */
        public ReviewResult(String outcome,
                            List<String> patternsLearned,
                            List<String> lessonsLearned,
                            List<String> improvementSuggestions) {
            this.outcome = outcome;
            this.patternsLearned = patternsLearned != null ? new ArrayList<>(patternsLearned) : new ArrayList<>();
            this.lessonsLearned = lessonsLearned != null ? new ArrayList<>(lessonsLearned) : new ArrayList<>();
            this.improvementSuggestions = improvementSuggestions != null ? new ArrayList<>(improvementSuggestions) : new ArrayList<>();
        }

        /**
         * 创建空的审查结果
         *
         * @return 空的审查结果
         */
        public static ReviewResult empty() {
            return new ReviewResult("UNKNOWN", Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        }

        public String getOutcome() {
            return outcome;
        }

        public List<String> getPatternsLearned() {
            return Collections.unmodifiableList(patternsLearned);
        }

        public List<String> getLessonsLearned() {
            return Collections.unmodifiableList(lessonsLearned);
        }

        public List<String> getImprovementSuggestions() {
            return Collections.unmodifiableList(improvementSuggestions);
        }

        @Override
        public String toString() {
            return "ReviewResult{" +
                    "outcome='" + outcome + '\'' +
                    ", patternsLearned=" + patternsLearned.size() +
                    ", lessonsLearned=" + lessonsLearned.size() +
                    ", improvementSuggestions=" + improvementSuggestions.size() +
                    '}';
        }
    }
}
