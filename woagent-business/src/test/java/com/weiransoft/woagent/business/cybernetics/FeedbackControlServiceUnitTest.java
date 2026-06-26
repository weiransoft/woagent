package com.weiransoft.woagent.business.cybernetics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FeedbackControlService 单元测试
 *
 * 测试反馈控制服务的核心功能：
 * - 反馈闭环执行（质量达标退出、迭代超限退出、连续无改进退出）
 * - 基于案例的策略选择（保守/平衡/激进）
 * - 冷启动降级处理
 * - 反馈循环禁用时的行为
 *
 * 注意：由于 Java 25 的模块系统限制，Mockito 无法 mock 具体类，
 * 因此本测试使用真实实例 + Stub 子类的方式替代 @Mock。
 *
 * @author WoAgent QA
 * @version 1.0.0
 * @since 2026-05-25
 */
@DisplayName("FeedbackControlService 单元测试")
public class FeedbackControlServiceUnitTest {

    /** 可控返回值的 EvaluatorService Stub */
    private CyberneticsTestStubs.StubEvaluatorService evaluatorService;

    /** 可控返回值的 GuardService Stub */
    private CyberneticsTestStubs.StubGuardService guardService;

    /** 真实 CheckpointService 实例 */
    private CheckpointService checkpointService;

    /** 真实 StrategyPoolConfig 实例 */
    private StrategyPoolConfig strategyPoolConfig;

    /** 真实 CyberneticsConfig 实例 */
    private CyberneticsConfig cyberneticsConfig;

    /** 被测服务 */
    private FeedbackControlService feedbackControlService;

    private static final String TEST_TASK_ID = "test-task-001";
    private static final String TEST_CONTENT = "// 测试代码\npublic class TestService {\n    // 输入参数\n    public String process(String input) {\n        if (input == null) return null;\n        return input.trim();\n    }\n}";
    private static final String TEST_CRITERIA = "code_generation";

    @BeforeEach
    void setUp() {
        // 创建真实 CyberneticsConfig 实例
        cyberneticsConfig = new CyberneticsConfig();

        // 创建 Stub KarpathyValidator
        CyberneticsTestStubs.StubKarpathyValidator stubKv = new CyberneticsTestStubs.StubKarpathyValidator();

        // 创建 Stub EvaluatorService
        evaluatorService = CyberneticsTestStubs.StubEvaluatorService.createWithDefaults(stubKv);

        // 创建 Stub GuardService
        guardService = new CyberneticsTestStubs.StubGuardService(stubKv, cyberneticsConfig);
        guardService.setResultToReturn(createPassedGuardResult());

        // 创建真实 CheckpointService（不依赖 CheckpointManager 和 HandoffManager）
        checkpointService = new CheckpointService(null, null, cyberneticsConfig);

        // 创建真实 StrategyPoolConfig
        strategyPoolConfig = new StrategyPoolConfig();

        // 创建被测服务实例
        feedbackControlService = new FeedbackControlService(
                evaluatorService, guardService, checkpointService,
                strategyPoolConfig, cyberneticsConfig
        );
    }

    /**
     * 创建默认的反馈循环请求
     *
     * @return 反馈循环请求
     */
    private FeedbackLoopRequest createDefaultRequest() {
        return new FeedbackLoopRequest(
                TEST_TASK_ID, TEST_CONTENT, TEST_CRITERIA,
                3, 30, 80.0, 5
        );
    }

    /**
     * 创建评估报告
     *
     * @param score 综合评分
     * @param verdict 判定结果
     * @return 评估报告
     */
    private EvaluationReport createEvaluationReport(double score, Verdict verdict) {
        EvaluationReport report = new EvaluationReport();
        report.setOverallScore(score);
        report.setVerdict(verdict);
        report.setDimensionScores(Map.of(
                "functional", score, "quality", score,
                "security", score, "performance", score,
                "karpathy", score
        ));
        report.setViolations(new ArrayList<>());
        report.setSuggestions(new ArrayList<>());
        report.setEvaluatedAt(Instant.now());
        return report;
    }

    /**
     * 创建Guard验证通过结果
     *
     * @return Guard验证结果
     */
    private GuardValidationResult createPassedGuardResult() {
        return new GuardValidationResult(true, new ArrayList<>(), new ArrayList<>(), RiskLevel.LOW);
    }

    /**
     * FBCTL-001: 质量达标退出
     *
     * 验证：当第一次迭代评估评分就达到质量阈值时，
     * 反馈控制环应立即退出，退出原因包含"质量达标"。
     */
    @Test
    @DisplayName("FBCTL-001: 质量达标退出")
    void testExecuteWithFeedback_QualityMet() {
        FeedbackLoopRequest request = createDefaultRequest();

        // 第一次迭代就达标
        EvaluationReport approvedReport = createEvaluationReport(85.0, Verdict.APPROVED);
        evaluatorService.setReportToReturn(approvedReport);

        Mono<FeedbackLoopResult> resultMono = feedbackControlService.executeWithFeedback(request);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "反馈循环结果不应为null");
                    assertEquals(TEST_TASK_ID, result.getTaskId(), "任务ID应匹配");
                    assertTrue(result.getFinalScore() >= 80.0,
                            "最终评分应达到质量阈值，实际: " + result.getFinalScore());
                    assertTrue(result.getExitReason().contains("质量达标"),
                            "退出原因应包含'质量达标'，实际: " + result.getExitReason());
                    assertEquals(1, result.getIterationCount(),
                            "质量达标时应只迭代1次");
                })
                .verifyComplete();
    }

    /**
     * FBCTL-002: 迭代超限退出
     *
     * 验证：当迭代次数达到最大限制时，
     * 反馈控制环应退出，退出原因包含"迭代次数超限"。
     */
    @Test
    @DisplayName("FBCTL-002: 迭代超限退出")
    void testExecuteWithFeedback_MaxIterations() {
        FeedbackLoopRequest request = new FeedbackLoopRequest(
                TEST_TASK_ID, TEST_CONTENT, TEST_CRITERIA,
                2, 30, 80.0, 5
        );

        // 每次迭代评分都不达标（50分，低于80阈值）
        EvaluationReport needsImprovementReport = createEvaluationReport(50.0, Verdict.NEEDS_IMPROVEMENT);
        evaluatorService.setReportToReturn(needsImprovementReport);

        Mono<FeedbackLoopResult> resultMono = feedbackControlService.executeWithFeedback(request);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "反馈循环结果不应为null");
                    assertTrue(result.getExitReason().contains("迭代次数超限"),
                            "退出原因应包含'迭代次数超限'，实际: " + result.getExitReason());
                    assertEquals(2, result.getIterationCount(),
                            "迭代次数应等于最大限制2");
                })
                .verifyComplete();
    }

    /**
     * FBCTL-003: 连续无改进退出
     *
     * 验证：当连续多次迭代评分没有提升时，
     * 反馈控制环应退出，退出原因包含"连续"和"无改进"。
     */
    @Test
    @DisplayName("FBCTL-003: 连续无改进退出")
    void testExecuteWithFeedback_ConsecutiveNoImprovement() {
        FeedbackLoopRequest request = new FeedbackLoopRequest(
                TEST_TASK_ID, TEST_CONTENT, TEST_CRITERIA,
                5, 30, 80.0, 5
        );

        // 每次迭代评分都一样（50分），无改进
        EvaluationReport noImprovementReport = createEvaluationReport(50.0, Verdict.NEEDS_IMPROVEMENT);
        evaluatorService.setReportToReturn(noImprovementReport);

        Mono<FeedbackLoopResult> resultMono = feedbackControlService.executeWithFeedback(request);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "反馈循环结果不应为null");
                    assertTrue(result.getExitReason().contains("连续") && result.getExitReason().contains("无改进"),
                            "退出原因应包含连续无改进，实际: " + result.getExitReason());
                })
                .verifyComplete();
    }

    /**
     * FBCTL-004: 复杂度高选保守策略
     *
     * 验证：当任务复杂度高（>7）时，
     * selectStrategyFromCases 应回退到 StrategyPoolConfig 推荐保守策略。
     * 注意：FeedbackControlService 初始化时会注入种子数据，
     * 种子数据中 code_generation 复杂度8 对应 conservative 策略。
     */
    @Test
    @DisplayName("FBCTL-004: 复杂度高选保守策略")
    void testSelectStrategyFromCases_Conservative() {
        String strategy = feedbackControlService.selectStrategyFromCases("code_generation", 9);

        assertEquals("conservative", strategy,
                "复杂度9时应选择保守策略，实际: " + strategy);
    }

    /**
     * FBCTL-005: 复杂度中选平衡策略
     *
     * 验证：当任务复杂度中等（4-7）时，
     * selectStrategyFromCases 应选择平衡策略。
     * 注意：种子数据中 code_generation 复杂度5 对应 balanced，
     * 但复杂度3的 aggressive 也会被检索到（差异 <= 2），
     * 因此需要额外添加 balanced 案例确保投票结果。
     */
    @Test
    @DisplayName("FBCTL-005: 复杂度中选平衡策略")
    void testSelectStrategyFromCases_Balanced() {
        // 添加额外的 balanced 案例确保投票结果为 balanced
        // 种子数据中 code_generation 复杂度5 有1个 balanced，复杂度3 有1个 aggressive
        // 再添加2个 balanced 案例确保 balanced 胜出
        checkpointService.recordExecutionCase(new ExecutionCase(
                "case-bal-1", "code_generation", 5, "balanced", true, 12000, Instant.now(), null));
        checkpointService.recordExecutionCase(new ExecutionCase(
                "case-bal-2", "code_generation", 6, "balanced", true, 14000, Instant.now(), null));

        String strategy = feedbackControlService.selectStrategyFromCases("code_generation", 5);

        assertEquals("balanced", strategy,
                "复杂度5时应选择平衡策略，实际: " + strategy);
    }

    /**
     * FBCTL-006: 冷启动降级
     *
     * 验证：当案例库为空（冷启动）时，
     * selectStrategyFromCases 应回退到 StrategyPoolConfig 推荐默认策略，
     * 不会返回null或抛出异常。
     */
    @Test
    @DisplayName("FBCTL-006: 冷启动降级")
    void testSelectStrategyFromCases_ColdStart() {
        // 各种复杂度都应能返回有效策略
        String strategyLow = feedbackControlService.selectStrategyFromCases("unknown_type", 2);
        String strategyMid = feedbackControlService.selectStrategyFromCases("unknown_type", 5);
        String strategyHigh = feedbackControlService.selectStrategyFromCases("unknown_type", 9);

        assertNotNull(strategyLow, "冷启动时低复杂度策略不应为null");
        assertNotNull(strategyMid, "冷启动时中复杂度策略不应为null");
        assertNotNull(strategyHigh, "冷启动时高复杂度策略不应为null");

        assertTrue(List.of("conservative", "balanced", "aggressive").contains(strategyLow),
                "冷启动策略应为三种预定义策略之一，实际: " + strategyLow);
    }

    /**
     * FBCTL-007: 反馈循环禁用时返回禁用结果
     *
     * 验证：当 CyberneticsConfig.feedbackLoopEnabled = false 时，
     * executeWithFeedback 应立即返回禁用状态的结果。
     */
    @Test
    @DisplayName("FBCTL-007: 反馈循环禁用时返回禁用结果")
    void testExecuteWithFeedback_Disabled() {
        // 通过反射设置 feedbackLoopEnabled = false
        ReflectionTestUtils.setField(cyberneticsConfig, "feedbackLoopEnabled", false);

        FeedbackLoopRequest request = createDefaultRequest();
        Mono<FeedbackLoopResult> resultMono = feedbackControlService.executeWithFeedback(request);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "禁用状态结果不应为null");
                    assertEquals(TEST_TASK_ID, result.getTaskId(), "任务ID应匹配");
                    assertEquals(0, result.getIterationCount(), "禁用时迭代次数应为0");
                    assertEquals("none", result.getStrategyUsed(), "禁用时策略应为none");
                    assertTrue(result.getExitReason().contains("禁用"),
                            "退出原因应包含'禁用'，实际: " + result.getExitReason());
                })
                .verifyComplete();
    }

    /**
     * FBCTL-008: 无效请求参数时返回错误
     *
     * 验证：当请求参数无效（如 taskId 为空）时，
     * executeWithFeedback 应返回错误 Mono。
     */
    @Test
    @DisplayName("FBCTL-008: 无效请求参数时返回错误")
    void testExecuteWithFeedback_InvalidRequest() {
        FeedbackLoopRequest invalidRequest = new FeedbackLoopRequest();
        invalidRequest.setTaskId("");
        invalidRequest.setContent("");

        Mono<FeedbackLoopResult> resultMono = feedbackControlService.executeWithFeedback(invalidRequest);

        StepVerifier.create(resultMono)
                .expectErrorMatches(throwable -> throwable instanceof IllegalArgumentException
                        && throwable.getMessage().contains("参数无效"))
                .verify();
    }

    /**
     * FBCTL-009: 基于成功案例投票选择策略
     *
     * 验证：当案例库中有多个成功案例时，
     * selectStrategyFromCases 应选择成功次数最多的策略。
     */
    @Test
    @DisplayName("FBCTL-009: 基于成功案例投票选择策略")
    void testSelectStrategyFromCases_VotingFromCases() {
        // 构造案例库中的成功案例：3个conservative成功 + 1个aggressive成功
        List<ExecutionCase> similarCases = new ArrayList<>();
        similarCases.add(new ExecutionCase("case-1", "code_generation", 5, "conservative", true, 10000, Instant.now(), null));
        similarCases.add(new ExecutionCase("case-2", "code_generation", 5, "conservative", true, 12000, Instant.now(), null));
        similarCases.add(new ExecutionCase("case-3", "code_generation", 5, "conservative", true, 8000, Instant.now(), null));
        similarCases.add(new ExecutionCase("case-4", "code_generation", 5, "aggressive", true, 5000, Instant.now(), null));

        // 将案例记录到 CheckpointService 的案例库中
        for (ExecutionCase ec : similarCases) {
            checkpointService.recordExecutionCase(ec);
        }

        String strategy = feedbackControlService.selectStrategyFromCases("code_generation", 5);

        assertEquals("conservative", strategy,
                "应选择成功次数最多的保守策略（3次成功 > 1次成功），实际: " + strategy);
    }
}
