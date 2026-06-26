package com.weiransoft.woagent.business.cybernetics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GuardService 单元测试
 *
 * 对守护协调服务的三阶段守护机制进行严格测试：
 * 1. 执行前预验证（preValidate）：Karpathy原则验证 + 业务规则检查 + 补偿策略推荐
 * 2. 实时监控（detectAnomalies）：异常模式检测（重复超时/错误集中/内存泄漏）
 * 3. 执行后审查（postReview）：结果分析 + 经验教训提取
 *
 * 注意：本测试使用真实的 KarpathyValidator 实例而非 Mock，
 * 符合"不使用 mock/占位/简化实现"的代码规范要求，
 * 同时避免了 Java 25 + Mockito inline mock 的兼容性问题。
 *
 * @author WoAgent QA
 * @version 1.0.0
 * @since 2026-05-25
 */
@DisplayName("GuardService 单元测试")
public class GuardServiceUnitTest {

    /** Karpathy原则验证器（真实实例，非Mock） */
    private KarpathyValidator karpathyValidator;

    /** 控制论配置 */
    private CyberneticsConfig cyberneticsConfig;

    /** 被测守护服务实例 */
    private GuardService guardService;

    @BeforeEach
    void setUp() {
        karpathyValidator = new KarpathyValidator();
        cyberneticsConfig = new CyberneticsConfig();
        cyberneticsConfig.setMaxContentLength(100000);
        cyberneticsConfig.setTimeoutThresholdMs(300000);

        guardService = new GuardService(karpathyValidator, cyberneticsConfig);
    }

    // ==================== 执行前预验证测试 ====================

    /**
     * GS-001: 预验证通过
     *
     * 验证场景：内容完全合规，Karpathy验证无违规，业务规则检查无违规
     * 内容包含明确目标关键词（"目标"），长度适中，无占位符/投机性代码
     * 预期结果：
     * - 验证通过（passed = true）
     * - 违规列表为空
     * - 风险等级为 LOW
     * - 补偿策略列表为空
     */
    @Test
    @DisplayName("GS-001: 预验证通过")
    void testPreValidate_Pass() {
        String content = "本功能的目标是实现用户登录验证，通过校验用户名和密码完成身份认证。";

        GuardValidationResult result = guardService.preValidate(content).block();

        assertNotNull(result, "预验证结果不应为null");
        assertTrue(result.isPassed(), "合规内容应通过预验证");
        assertTrue(result.getViolations().isEmpty(), "合规内容不应有违规项");
        assertEquals(RiskLevel.LOW, result.getRiskLevel(), "合规内容风险等级应为LOW");
        assertTrue(result.getCompensations().isEmpty(), "合规内容不应有补偿策略");
    }

    /**
     * GS-002: 预验证失败 - 占位符违规
     *
     * 验证场景：内容包含占位符代码（"TODO"）
     * 由于使用真实 KarpathyValidator，"TODO" 会同时触发：
     * - Karpathy 占位符违规（rule_karpathy_no_placeholder，CRITICAL）
     * - 业务规则占位符违规（rule_placeholder_code，CRITICAL）
     * 预期结果：
     * - 验证不通过（passed = false）
     * - 存在占位符相关违规项
     * - 风险等级为 CRITICAL
     * - 推荐了补偿策略
     */
    @Test
    @DisplayName("GS-002: 预验证失败（占位符）")
    void testPreValidate_FailWithPlaceholder() {
        String content = "TODO: 后续实现完整功能，目标：完成开发。";

        GuardValidationResult result = guardService.preValidate(content).block();

        assertNotNull(result, "预验证结果不应为null");
        assertFalse(result.isPassed(), "包含占位符代码应未通过预验证");
        assertFalse(result.getViolations().isEmpty(), "应存在违规项");

        boolean hasPlaceholderViolation = result.getViolations().stream()
                .anyMatch(v -> v.getRuleId().contains("placeholder"));
        assertTrue(hasPlaceholderViolation, "应包含占位符相关违规");

        assertEquals(RiskLevel.CRITICAL, result.getRiskLevel(),
                "CRITICAL级别违规应导致CRITICAL风险等级");
        assertFalse(result.getCompensations().isEmpty(), "应推荐补偿策略");
    }

    /**
     * GS-003: 预验证失败 - 投机性代码违规
     *
     * 验证场景：内容包含投机性代码（"为未来预留"）
     * 由于使用真实 KarpathyValidator，"为未来预留" 会同时触发：
     * - Karpathy 投机性违规（rule_karpathy_no_speculative，ERROR）
     * - 业务规则投机性违规（rule_speculative_code，ERROR）
     * 预期结果：
     * - 验证不通过（passed = false）
     * - 存在投机性代码违规项
     * - 风险等级为 HIGH（ERROR级别对应HIGH风险等级）
     */
    @Test
    @DisplayName("GS-003: 预验证失败（投机性代码）")
    void testPreValidate_FailWithSpeculative() {
        String content = "为未来预留了扩展接口，目标：支持更多功能。";

        GuardValidationResult result = guardService.preValidate(content).block();

        assertNotNull(result, "预验证结果不应为null");
        assertFalse(result.isPassed(), "包含投机性代码应未通过预验证");
        assertFalse(result.getViolations().isEmpty(), "应存在违规项");

        boolean hasSpeculativeViolation = result.getViolations().stream()
                .anyMatch(v -> v.getRuleId().contains("speculative"));
        assertTrue(hasSpeculativeViolation, "应包含投机性代码相关违规");

        assertEquals(RiskLevel.HIGH, result.getRiskLevel(),
                "ERROR级别违规应导致HIGH风险等级");
    }

    /**
     * GS-004: 预验证 - 空内容处理
     *
     * 验证场景：传入空字符串
     * 预期结果：
     * - 验证不通过（passed = false）
     * - 存在内容为空的违规项（rule_content_empty）
     * - Karpathy验证器内部处理空内容时返回空列表（不额外产生违规）
     */
    @Test
    @DisplayName("GS-004: 预验证空内容处理")
    void testPreValidate_EmptyContent() {
        GuardValidationResult result = guardService.preValidate("").block();

        assertNotNull(result, "预验证结果不应为null");
        assertFalse(result.isPassed(), "空内容应未通过预验证");

        boolean hasEmptyViolation = result.getViolations().stream()
                .anyMatch(v -> v.getRuleId().equals("rule_content_empty"));
        assertTrue(hasEmptyViolation, "应包含内容为空违规项");
    }

    /**
     * GS-005: 预验证 - null内容处理
     *
     * 验证场景：传入 null
     * 预期结果：
     * - 验证不通过（passed = false）
     * - 存在内容为空的违规项（rule_content_empty）
     */
    @Test
    @DisplayName("GS-005: 预验证null内容处理")
    void testPreValidate_NullContent() {
        GuardValidationResult result = guardService.preValidate(null).block();

        assertNotNull(result, "预验证结果不应为null");
        assertFalse(result.isPassed(), "null内容应未通过预验证");

        boolean hasEmptyViolation = result.getViolations().stream()
                .anyMatch(v -> v.getRuleId().equals("rule_content_empty"));
        assertTrue(hasEmptyViolation, "应包含内容为空违规项");
    }

    // ==================== 异常模式检测测试 ====================

    /**
     * GS-006: 重复超时检测
     *
     * 验证场景：超时次数 >= 3，触发 repeated_timeout 异常模式
     * 预期结果：
     * - 检测到1个异常告警
     * - 告警模式类型为 "repeated_timeout"
     * - 告警严重程度为 HIGH
     * - 告警包含推荐操作
     * - 告警描述包含任务ID
     */
    @Test
    @DisplayName("GS-006: 重复超时检测")
    void testDetectAnomalies_RepeatedTimeout() {
        AnomalyContext context = new AnomalyContext("task-001", 5, 0.1, 0.05, 10000);

        List<AnomalyAlert> alerts = guardService.detectAnomalies(context).block();

        assertNotNull(alerts, "告警列表不应为null");
        assertFalse(alerts.isEmpty(), "超时次数>=3应检测到异常告警");

        AnomalyAlert timeoutAlert = alerts.stream()
                .filter(a -> "repeated_timeout".equals(a.getPatternType()))
                .findFirst()
                .orElse(null);
        assertNotNull(timeoutAlert, "应检测到重复超时告警");
        assertEquals(Severity.HIGH, timeoutAlert.getSeverity(),
                "重复超时告警严重程度应为HIGH");
        assertNotNull(timeoutAlert.getRecommendedAction(),
                "告警应包含推荐操作");
        assertTrue(timeoutAlert.getDescription().contains("task-001"),
                "告警描述应包含任务ID");
    }

    /**
     * GS-007: 错误集中检测
     *
     * 验证场景：错误率 > 30%，触发 error_concentration 异常模式
     * 预期结果：
     * - 检测到1个异常告警
     * - 告警模式类型为 "error_concentration"
     * - 告警严重程度为 CRITICAL
     */
    @Test
    @DisplayName("GS-007: 错误集中检测")
    void testDetectAnomalies_ErrorConcentration() {
        AnomalyContext context = new AnomalyContext("task-002", 1, 0.5, 0.02, 5000);

        List<AnomalyAlert> alerts = guardService.detectAnomalies(context).block();

        assertNotNull(alerts, "告警列表不应为null");
        assertFalse(alerts.isEmpty(), "错误率>30%应检测到异常告警");

        AnomalyAlert errorAlert = alerts.stream()
                .filter(a -> "error_concentration".equals(a.getPatternType()))
                .findFirst()
                .orElse(null);
        assertNotNull(errorAlert, "应检测到错误集中告警");
        assertEquals(Severity.CRITICAL, errorAlert.getSeverity(),
                "错误集中告警严重程度应为CRITICAL");
    }

    /**
     * GS-008: 无异常
     *
     * 验证场景：所有指标均在正常范围内
     * - 超时次数 < 3
     * - 错误率 <= 30%
     * - 内存趋势 <= 10%
     * 预期结果：告警列表为空
     */
    @Test
    @DisplayName("GS-008: 无异常")
    void testDetectAnomalies_NoAnomaly() {
        AnomalyContext context = new AnomalyContext("task-003", 1, 0.1, 0.05, 3000);

        List<AnomalyAlert> alerts = guardService.detectAnomalies(context).block();

        assertNotNull(alerts, "告警列表不应为null");
        assertTrue(alerts.isEmpty(), "正常指标不应产生异常告警");
    }

    /**
     * GS-009: 异常检测 - null上下文处理
     *
     * 验证场景：传入 null 上下文
     * 预期结果：返回空告警列表，不抛出异常
     */
    @Test
    @DisplayName("GS-009: 异常检测null上下文处理")
    void testDetectAnomalies_NullContext() {
        List<AnomalyAlert> alerts = guardService.detectAnomalies(null).block();

        assertNotNull(alerts, "null上下文应返回非null的空告警列表");
        assertTrue(alerts.isEmpty(), "null上下文应返回空告警列表");
    }

    /**
     * GS-010: 多种异常同时触发
     *
     * 验证场景：超时次数 >= 3 且 错误率 > 30%，同时触发两种异常模式
     * 预期结果：检测到2个异常告警
     */
    @Test
    @DisplayName("GS-010: 多种异常同时触发")
    void testDetectAnomalies_MultipleAnomalies() {
        AnomalyContext context = new AnomalyContext("task-004", 4, 0.5, 0.05, 20000);

        List<AnomalyAlert> alerts = guardService.detectAnomalies(context).block();

        assertNotNull(alerts, "告警列表不应为null");
        assertEquals(2, alerts.size(), "应同时检测到2种异常告警");

        boolean hasTimeoutAlert = alerts.stream()
                .anyMatch(a -> "repeated_timeout".equals(a.getPatternType()));
        boolean hasErrorAlert = alerts.stream()
                .anyMatch(a -> "error_concentration".equals(a.getPatternType()));

        assertTrue(hasTimeoutAlert, "应包含重复超时告警");
        assertTrue(hasErrorAlert, "应包含错误集中告警");
    }

    // ==================== 执行后审查测试 ====================

    /**
     * GS-011: 成功审查
     *
     * 验证场景：任务执行成功，无错误消息，执行时长在阈值内
     * 预期结果：
     * - 审查结果包含成功模式
     * - 经验教训包含"当前策略适用"
     * - 无错误相关的改进建议
     */
    @Test
    @DisplayName("GS-011: 成功审查")
    void testPostReview_Success() {
        ReviewContext context = new ReviewContext("task-005", "SUCCESS", 10000, Collections.emptyList());

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        assertEquals("SUCCESS", result.getOutcome(), "执行结论应为SUCCESS");
        assertFalse(result.getPatternsLearned().isEmpty(), "应包含学到的模式");
        assertTrue(result.getPatternsLearned().contains("任务成功完成"),
                "应包含'任务成功完成'模式");
        assertFalse(result.getLessonsLearned().isEmpty(), "应包含经验教训");
        assertTrue(result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("当前策略适用")),
                "经验教训应包含'当前策略适用'");
    }

    /**
     * GS-012: 有错误的审查
     *
     * 验证场景：任务执行失败，包含超时错误消息
     * 预期结果：
     * - 审查结果包含失败模式
     * - 经验教训包含错误类型分析（timeout）
     * - 改进建议包含补偿策略推荐
     */
    @Test
    @DisplayName("GS-012: 有错误的审查")
    void testPostReview_WithErrors() {
        ReviewContext context = new ReviewContext("task-006", "FAILURE", 500000,
                List.of("Connection timeout after 30s"));

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        assertEquals("FAILURE", result.getOutcome(), "执行结论应为FAILURE");
        assertTrue(result.getPatternsLearned().contains("任务失败"),
                "应包含'任务失败'模式");
        assertFalse(result.getLessonsLearned().isEmpty(), "应包含经验教训");

        boolean hasErrorAnalysis = result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("timeout") || l.contains("超时"));
        assertTrue(hasErrorAnalysis, "经验教训应包含超时错误分析");

        assertFalse(result.getImprovementSuggestions().isEmpty(), "应包含改进建议");
        boolean hasStrategySuggestion = result.getImprovementSuggestions().stream()
                .anyMatch(s -> s.contains("timeout") || s.contains("超时"));
        assertTrue(hasStrategySuggestion, "改进建议应包含超时补偿策略");
    }

    /**
     * GS-013: 部分成功的审查
     *
     * 验证场景：任务部分成功
     * 预期结果：
     * - 审查结果包含部分成功模式
     * - 经验教训包含"需关注失败部分"
     * - 改进建议包含优化策略
     */
    @Test
    @DisplayName("GS-013: 部分成功的审查")
    void testPostReview_PartialSuccess() {
        ReviewContext context = new ReviewContext("task-007", "PARTIAL_SUCCESS", 50000,
                Collections.emptyList());

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        assertTrue(result.getPatternsLearned().contains("任务部分成功"),
                "应包含'任务部分成功'模式");
        assertTrue(result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("部分完成")),
                "经验教训应提及部分完成");
        assertFalse(result.getImprovementSuggestions().isEmpty(),
                "部分成功应产生改进建议");
    }

    /**
     * GS-014: 审查 - null上下文处理
     *
     * 验证场景：传入 null 审查上下文
     * 预期结果：返回空的审查结果，不抛出异常
     */
    @Test
    @DisplayName("GS-014: 审查null上下文处理")
    void testPostReview_NullContext() {
        GuardService.ReviewResult result = guardService.postReview(null).block();

        assertNotNull(result, "null上下文应返回非null的空审查结果");
        assertEquals("UNKNOWN", result.getOutcome(), "空审查结果的结论应为UNKNOWN");
        assertTrue(result.getPatternsLearned().isEmpty(), "空审查结果不应有学到的模式");
        assertTrue(result.getLessonsLearned().isEmpty(), "空审查结果不应有经验教训");
        assertTrue(result.getImprovementSuggestions().isEmpty(), "空审查结果不应有改进建议");
    }

    // ==================== 补偿策略和异常模式管理测试 ====================

    /**
     * GS-015: 初始化时补偿策略数量
     *
     * 验证场景：GuardService 初始化后应包含5个默认补偿策略
     * （timeout, memory_error, syntax_error, network_error, unknown）
     * 预期结果：补偿策略数量为5
     */
    @Test
    @DisplayName("GS-015: 初始化时补偿策略数量")
    void testInitialCompensationStrategyCount() {
        assertEquals(5, guardService.getCompensationStrategyCount(),
                "初始化后应有5个默认补偿策略");
    }

    /**
     * GS-016: 初始化时异常模式数量
     *
     * 验证场景：GuardService 初始化后应包含3个默认异常模式
     * （repeated_timeout, error_concentration, memory_leak）
     * 预期结果：异常模式数量为3
     */
    @Test
    @DisplayName("GS-016: 初始化时异常模式数量")
    void testInitialAnomalyPatternCount() {
        assertEquals(3, guardService.getAnomalyPatternCount(),
                "初始化后应有3个默认异常模式");
    }

    /**
     * GS-017: 添加自定义补偿策略
     *
     * 验证场景：添加自定义补偿策略后，策略数量增加
     * 预期结果：策略数量从5变为6
     */
    @Test
    @DisplayName("GS-017: 添加自定义补偿策略")
    void testAddCompensationStrategy() {
        int initialCount = guardService.getCompensationStrategyCount();
        guardService.addCompensationStrategy("custom_error", CompensationStrategy.RETRY);
        assertEquals(initialCount + 1, guardService.getCompensationStrategyCount(),
                "添加自定义策略后数量应增加1");
    }

    /**
     * GS-018: 添加自定义异常模式
     *
     * 验证场景：添加自定义异常模式后，模式数量增加
     * 预期结果：模式数量从3变为4
     */
    @Test
    @DisplayName("GS-018: 添加自定义异常模式")
    void testAddAnomalyPattern() {
        int initialCount = guardService.getAnomalyPatternCount();
        GuardService.AnomalyPatternDefinition customPattern = new GuardService.AnomalyPatternDefinition(
                "pattern_custom",
                "custom_pattern",
                "自定义触发条件",
                List.of("自定义指标1", "自定义指标2"),
                "自定义推荐响应",
                Severity.MEDIUM
        );
        guardService.addAnomalyPattern("custom_pattern", customPattern);
        assertEquals(initialCount + 1, guardService.getAnomalyPatternCount(),
                "添加自定义模式后数量应增加1");
    }

    // ==================== 响应式验证测试 ====================

    /**
     * GS-019: 预验证响应式测试 - 使用 StepVerifier
     *
     * 验证场景：使用 StepVerifier 验证 preValidate 的 Mono 响应式行为
     * 预期结果：Mono 正常完成，结果符合预期
     */
    @Test
    @DisplayName("GS-019: 预验证响应式测试")
    void testPreValidate_Reactive() {
        String content = "本功能的目标是实现数据处理，确保系统稳定性。";

        StepVerifier.create(guardService.preValidate(content))
                .assertNext(result -> {
                    assertTrue(result.isPassed(), "合规内容应通过预验证");
                    assertEquals(RiskLevel.LOW, result.getRiskLevel(), "风险等级应为LOW");
                })
                .verifyComplete();
    }

    /**
     * GS-020: 异常检测响应式测试 - 使用 StepVerifier
     *
     * 验证场景：使用 StepVerifier 验证 detectAnomalies 的 Mono 响应式行为
     * 预期结果：Mono 正常完成，检测到重复超时告警
     */
    @Test
    @DisplayName("GS-020: 异常检测响应式测试")
    void testDetectAnomalies_Reactive() {
        AnomalyContext context = new AnomalyContext("task-reactive", 4, 0.1, 0.05, 10000);

        StepVerifier.create(guardService.detectAnomalies(context))
                .assertNext(alerts -> {
                    assertFalse(alerts.isEmpty(), "应检测到异常告警");
                    assertTrue(alerts.stream()
                            .anyMatch(a -> "repeated_timeout".equals(a.getPatternType())),
                            "应包含重复超时告警");
                })
                .verifyComplete();
    }

    // ==================== 兼容版本预验证测试 ====================

    /**
     * GS-021: 兼容版本预验证 - 通过
     *
     * 验证场景：使用兼容版本 preValidate(criteria, complexity, context) 方法
     * 预期结果：返回 Map 包含 passed=true，riskLevel="LOW"
     */
    @Test
    @DisplayName("GS-021: 兼容版本预验证通过")
    void testPreValidateCompatible_Pass() {
        String criteria = "本功能的目标是实现用户认证，确保安全性。";

        Map<String, Object> result = guardService.preValidate(criteria, 5, Map.of());

        assertNotNull(result, "兼容版本预验证结果不应为null");
        assertEquals(true, result.get("passed"), "合规内容应通过预验证");
        assertEquals("LOW", result.get("riskLevel"), "风险等级应为LOW");
    }

    /**
     * GS-022: 兼容版本预验证 - 失败
     *
     * 验证场景：使用兼容版本 preValidate 方法，内容包含占位符违规
     * 预期结果：返回 Map 包含 passed=false，riskLevel="CRITICAL"
     */
    @Test
    @DisplayName("GS-022: 兼容版本预验证失败")
    void testPreValidateCompatible_Fail() {
        String criteria = "TODO: 后续实现，目标：完成功能。";

        Map<String, Object> result = guardService.preValidate(criteria, 8, Map.of("isCritical", true));

        assertNotNull(result, "兼容版本预验证结果不应为null");
        assertEquals(false, result.get("passed"), "包含违规内容应未通过预验证");
        assertEquals("CRITICAL", result.get("riskLevel"), "风险等级应为CRITICAL");
    }

    // ==================== 执行时长分析测试 ====================

    /**
     * GS-023: 执行时长超过阈值
     *
     * 验证场景：执行时长超过配置的超时阈值（300000ms + 10000ms）
     * 预期结果：经验教训中包含执行时长超限信息
     */
    @Test
    @DisplayName("GS-023: 执行时长超过阈值")
    void testPostReview_ExecutionTimeExceedsThreshold() {
        long exceedTime = cyberneticsConfig.getTimeoutThresholdMs() + 10000;
        ReviewContext context = new ReviewContext("task-timeout", "SUCCESS", exceedTime,
                Collections.emptyList());

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        boolean hasTimeWarning = result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("超过阈值"));
        assertTrue(hasTimeWarning, "执行时长超过阈值应在经验教训中体现");

        boolean hasTimeSuggestion = result.getImprovementSuggestions().stream()
                .anyMatch(s -> s.contains("优化执行效率") || s.contains("超时时间"));
        assertTrue(hasTimeSuggestion, "改进建议应包含执行效率优化建议");
    }

    /**
     * GS-024: 执行时长接近阈值
     *
     * 验证场景：执行时长超过阈值的80%但未超过阈值
     * 预期结果：经验教训中包含执行时长接近阈值的警告
     */
    @Test
    @DisplayName("GS-024: 执行时长接近阈值")
    void testPostReview_ExecutionTimeNearThreshold() {
        long nearTime = (long) (cyberneticsConfig.getTimeoutThresholdMs() * 0.85);
        ReviewContext context = new ReviewContext("task-near", "SUCCESS", nearTime,
                Collections.emptyList());

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        boolean hasTimeWarning = result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("接近超时阈值"));
        assertTrue(hasTimeWarning, "执行时长接近阈值应在经验教训中体现");
    }

    // ==================== 错误类型识别测试 ====================

    /**
     * GS-025: 内存错误审查
     *
     * 验证场景：任务失败，包含内存错误消息（OutOfMemoryError）
     * 预期结果：经验教训中包含内存错误分析，改进建议包含内存补偿策略
     */
    @Test
    @DisplayName("GS-025: 内存错误审查")
    void testPostReview_MemoryError() {
        ReviewContext context = new ReviewContext("task-mem", "FAILURE", 30000,
                List.of("OutOfMemoryError: Java heap space"));

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        boolean hasMemoryAnalysis = result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("memory_error"));
        assertTrue(hasMemoryAnalysis, "经验教训应包含内存错误分析");

        boolean hasMemoryStrategy = result.getImprovementSuggestions().stream()
                .anyMatch(s -> s.contains("memory_error") || s.contains("减少并发"));
        assertTrue(hasMemoryStrategy, "改进建议应包含内存错误补偿策略");
    }

    /**
     * GS-026: 网络错误审查
     *
     * 验证场景：任务失败，包含网络连接错误消息
     * 预期结果：经验教训中包含网络错误分析，改进建议包含网络补偿策略
     */
    @Test
    @DisplayName("GS-026: 网络错误审查")
    void testPostReview_NetworkError() {
        ReviewContext context = new ReviewContext("task-net", "FAILURE", 20000,
                List.of("Connection refused: remote server unreachable"));

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        boolean hasNetworkAnalysis = result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("network_error"));
        assertTrue(hasNetworkAnalysis, "经验教训应包含网络错误分析");

        boolean hasNetworkStrategy = result.getImprovementSuggestions().stream()
                .anyMatch(s -> s.contains("network_error") || s.contains("重试连接"));
        assertTrue(hasNetworkStrategy, "改进建议应包含网络错误补偿策略");
    }

    // ==================== 内存泄漏检测测试 ====================

    /**
     * GS-027: 内存泄漏检测
     *
     * 验证场景：内存趋势 > 10%，触发 memory_leak 异常模式
     * 预期结果：检测到内存泄漏告警，严重程度为 HIGH
     */
    @Test
    @DisplayName("GS-027: 内存泄漏检测")
    void testDetectAnomalies_MemoryLeak() {
        AnomalyContext context = new AnomalyContext("task-mem-leak", 0, 0.05, 0.15, 5000);

        List<AnomalyAlert> alerts = guardService.detectAnomalies(context).block();

        assertNotNull(alerts, "告警列表不应为null");
        assertFalse(alerts.isEmpty(), "内存趋势>10%应检测到异常告警");

        AnomalyAlert memAlert = alerts.stream()
                .filter(a -> "memory_leak".equals(a.getPatternType()))
                .findFirst()
                .orElse(null);
        assertNotNull(memAlert, "应检测到内存泄漏告警");
        assertEquals(Severity.HIGH, memAlert.getSeverity(),
                "内存泄漏告警严重程度应为HIGH");
    }

    // ==================== 预验证内容过长测试 ====================

    /**
     * GS-028: 预验证 - 内容过长
     *
     * 验证场景：内容长度超过配置的最大长度限制（100000字符）
     * 预期结果：产生内容过长违规项（rule_content_too_long）
     */
    @Test
    @DisplayName("GS-028: 预验证内容过长")
    void testPreValidate_ContentTooLong() {
        String longContent = "目标：测试。".repeat(20000);

        GuardValidationResult result = guardService.preValidate(longContent).block();

        assertNotNull(result, "预验证结果不应为null");
        boolean hasTooLongViolation = result.getViolations().stream()
                .anyMatch(v -> v.getRuleId().equals("rule_content_too_long"));
        assertTrue(hasTooLongViolation, "内容过长应产生违规项");
    }

    // ==================== 预验证未验证假设测试 ====================

    /**
     * GS-029: 预验证失败 - 未验证假设
     *
     * 验证场景：内容包含未验证假设（"假设"）
     * Karpathy验证器会检测到 rule_karpathy_no_assumption 违规（WARNING级别）
     * 预期结果：
     * - 验证不通过（WARNING级别违规不通过，因为不全是LOW级别）
     * - 存在未验证假设违规项
     * - 风险等级为 MEDIUM（WARNING级别对应MEDIUM风险等级）
     */
    @Test
    @DisplayName("GS-029: 预验证失败（未验证假设）")
    void testPreValidate_FailWithAssumption() {
        String content = "假设用户已登录，目标：执行业务逻辑。";

        GuardValidationResult result = guardService.preValidate(content).block();

        assertNotNull(result, "预验证结果不应为null");
        assertFalse(result.isPassed(), "包含未验证假设应未通过预验证");
        assertFalse(result.getViolations().isEmpty(), "应存在违规项");

        boolean hasAssumptionViolation = result.getViolations().stream()
                .anyMatch(v -> v.getRuleId().contains("assumption"));
        assertTrue(hasAssumptionViolation, "应包含未验证假设相关违规");
    }

    // ==================== 补偿策略解析测试 ====================

    /**
     * GS-030: 预验证 - 违规项推荐补偿策略
     *
     * 验证场景：内容包含占位符代码，验证失败后应推荐对应的补偿策略
     * 占位符违规的 ruleId 不包含 timeout/memory/syntax/network 关键词，
     * 因此 resolveCompensationStrategy 会返回 unknown 策略
     * 预期结果：补偿策略列表不为空，包含 UNKNOWN 策略
     */
    @Test
    @DisplayName("GS-030: 违规项推荐补偿策略")
    void testPreValidate_CompensationStrategyResolution() {
        String content = "TODO: 后续实现，目标：完成功能。";

        GuardValidationResult result = guardService.preValidate(content).block();

        assertNotNull(result, "预验证结果不应为null");
        assertFalse(result.getCompensations().isEmpty(), "应推荐补偿策略");

        boolean hasUnknownStrategy = result.getCompensations().stream()
                .anyMatch(c -> c == CompensationStrategy.UNKNOWN);
        assertTrue(hasUnknownStrategy, "占位符违规应推荐UNKNOWN补偿策略");
    }

    // ==================== 审查结果完整性测试 ====================

    /**
     * GS-031: 审查 - 语法错误审查
     *
     * 验证场景：任务失败，包含语法解析错误消息
     * 预期结果：经验教训中包含语法错误分析，改进建议包含语法补偿策略
     */
    @Test
    @DisplayName("GS-031: 语法错误审查")
    void testPostReview_SyntaxError() {
        ReviewContext context = new ReviewContext("task-syntax", "FAILURE", 5000,
                List.of("Syntax error: unexpected token at line 42"));

        GuardService.ReviewResult result = guardService.postReview(context).block();

        assertNotNull(result, "审查结果不应为null");
        boolean hasSyntaxAnalysis = result.getLessonsLearned().stream()
                .anyMatch(l -> l.contains("syntax_error"));
        assertTrue(hasSyntaxAnalysis, "经验教训应包含语法错误分析");

        boolean hasSyntaxStrategy = result.getImprovementSuggestions().stream()
                .anyMatch(s -> s.contains("syntax_error") || s.contains("语法检查"));
        assertTrue(hasSyntaxStrategy, "改进建议应包含语法错误补偿策略");
    }

    // ==================== 三种异常模式全部触发测试 ====================

    /**
     * GS-032: 三种异常模式全部触发
     *
     * 验证场景：超时次数 >= 3、错误率 > 30%、内存趋势 > 10%
     * 预期结果：检测到3个异常告警（repeated_timeout + error_concentration + memory_leak）
     */
    @Test
    @DisplayName("GS-032: 三种异常模式全部触发")
    void testDetectAnomalies_AllAnomalies() {
        AnomalyContext context = new AnomalyContext("task-all", 5, 0.5, 0.2, 30000);

        List<AnomalyAlert> alerts = guardService.detectAnomalies(context).block();

        assertNotNull(alerts, "告警列表不应为null");
        assertEquals(3, alerts.size(), "应同时检测到3种异常告警");

        boolean hasTimeout = alerts.stream()
                .anyMatch(a -> "repeated_timeout".equals(a.getPatternType()));
        boolean hasError = alerts.stream()
                .anyMatch(a -> "error_concentration".equals(a.getPatternType()));
        boolean hasMemory = alerts.stream()
                .anyMatch(a -> "memory_leak".equals(a.getPatternType()));

        assertTrue(hasTimeout, "应包含重复超时告警");
        assertTrue(hasError, "应包含错误集中告警");
        assertTrue(hasMemory, "应包含内存泄漏告警");
    }

    // ==================== 审查响应式测试 ====================

    /**
     * GS-033: 审查响应式测试 - 使用 StepVerifier
     *
     * 验证场景：使用 StepVerifier 验证 postReview 的 Mono 响应式行为
     * 预期结果：Mono 正常完成，审查结果包含成功模式
     */
    @Test
    @DisplayName("GS-033: 审查响应式测试")
    void testPostReview_Reactive() {
        ReviewContext context = new ReviewContext("task-reactive-review", "SUCCESS", 5000,
                Collections.emptyList());

        StepVerifier.create(guardService.postReview(context))
                .assertNext(result -> {
                    assertEquals("SUCCESS", result.getOutcome(), "执行结论应为SUCCESS");
                    assertFalse(result.getPatternsLearned().isEmpty(), "应包含学到的模式");
                })
                .verifyComplete();
    }

    // ==================== 添加null策略/模式测试 ====================

    /**
     * GS-034: 添加null补偿策略不应增加数量
     *
     * 验证场景：传入 null 的 errorType 或 strategy
     * 预期结果：策略数量不变
     */
    @Test
    @DisplayName("GS-034: 添加null补偿策略不增加数量")
    void testAddCompensationStrategy_Null() {
        int initialCount = guardService.getCompensationStrategyCount();
        guardService.addCompensationStrategy(null, CompensationStrategy.RETRY);
        guardService.addCompensationStrategy("custom", null);
        guardService.addCompensationStrategy(null, null);
        assertEquals(initialCount, guardService.getCompensationStrategyCount(),
                "添加null策略不应增加数量");
    }

    /**
     * GS-035: 添加null异常模式不应增加数量
     *
     * 验证场景：传入 null 的 patternType 或 pattern
     * 预期结果：模式数量不变
     */
    @Test
    @DisplayName("GS-035: 添加null异常模式不增加数量")
    void testAddAnomalyPattern_Null() {
        int initialCount = guardService.getAnomalyPatternCount();
        GuardService.AnomalyPatternDefinition pattern = new GuardService.AnomalyPatternDefinition(
                "p1", "t1", "cond", List.of("ind"), "resp", Severity.LOW);
        guardService.addAnomalyPattern(null, pattern);
        guardService.addAnomalyPattern("custom", null);
        guardService.addAnomalyPattern(null, null);
        assertEquals(initialCount, guardService.getAnomalyPatternCount(),
                "添加null模式不应增加数量");
    }
}
