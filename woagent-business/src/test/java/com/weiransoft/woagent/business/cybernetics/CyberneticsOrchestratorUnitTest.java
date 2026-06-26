package com.weiransoft.woagent.business.cybernetics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CyberneticsOrchestrator 单元测试
 *
 * 测试工程控制论三环编排器的核心功能：
 * - 任务复杂度评估（基于关键词权重）
 * - 执行路径选择（快速/标准）
 * - 快速模式执行（直接执行 + 基础Guard验证）
 * - 标准模式执行（Guard预验证 → 反馈闭环 → 检查点保存）
 * - 无效请求参数处理
 *
 * 注意：由于 Java 25 的模块系统限制，Mockito 无法 mock 具体类，
 * 因此本测试使用真实实例 + Stub 子类的方式替代 @Mock。
 *
 * @author WoAgent QA
 * @version 1.0.0
 * @since 2026-05-25
 */
@DisplayName("CyberneticsOrchestrator 单元测试")
public class CyberneticsOrchestratorUnitTest {

    /** 可控返回值的 GuardService Stub */
    private CyberneticsTestStubs.StubGuardService guardService;

    /** 可控返回值的 FeedbackControlService Stub */
    private CyberneticsTestStubs.StubFeedbackControlService feedbackControlService;

    /** 真实 CheckpointService 实例 */
    private CheckpointService checkpointService;

    /** 真实 CyberneticsConfig 实例 */
    private CyberneticsConfig cyberneticsConfig;

    /** 真实 StrategyPoolConfig 实例 */
    private StrategyPoolConfig strategyPoolConfig;

    /** 被测编排器 */
    private CyberneticsOrchestrator orchestrator;

    private static final String TEST_TASK_ID = "test-task-001";
    private static final String TEST_CONTENT = "// 测试代码\npublic class TestService {\n    public String process(String input) {\n        if (input == null) return null;\n        return input.trim();\n    }\n}";

    @BeforeEach
    void setUp() {
        // 创建真实 CyberneticsConfig 实例
        cyberneticsConfig = new CyberneticsConfig();

        // 创建 Stub KarpathyValidator
        CyberneticsTestStubs.StubKarpathyValidator stubKv = new CyberneticsTestStubs.StubKarpathyValidator();

        // 创建 Stub GuardService
        guardService = new CyberneticsTestStubs.StubGuardService(stubKv, cyberneticsConfig);
        guardService.setResultToReturn(createPassedGuardResult());

        // 创建 Stub EvaluatorService（FeedbackControlService 构造需要）
        CyberneticsTestStubs.StubEvaluatorService stubEvaluator =
                CyberneticsTestStubs.StubEvaluatorService.createWithDefaults(stubKv);

        // 创建真实 CheckpointService
        checkpointService = new CheckpointService(null, null, cyberneticsConfig);

        // 创建真实 StrategyPoolConfig
        strategyPoolConfig = new StrategyPoolConfig();

        // 创建 Stub FeedbackControlService
        feedbackControlService = new CyberneticsTestStubs.StubFeedbackControlService(
                stubEvaluator, guardService, checkpointService,
                strategyPoolConfig, cyberneticsConfig
        );

        // 创建被测编排器实例（新增 ModelSelectionStrategy 参数）
        orchestrator = new CyberneticsOrchestrator(
                guardService, feedbackControlService, checkpointService,
                cyberneticsConfig, strategyPoolConfig, new ModelSelectionStrategy()
        );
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
     * 创建Guard验证失败结果（存在严重违规）
     *
     * @return Guard验证结果
     */
    private GuardValidationResult createSevereViolationGuardResult() {
        List<ValidationViolation> violations = List.of(
                new ValidationViolation("rule_placeholder_code", "包含占位符代码",
                        "内容包含 TODO/FIXME/mock 等占位符标记", Severity.CRITICAL)
        );
        return new GuardValidationResult(false, violations, new ArrayList<>(), RiskLevel.CRITICAL);
    }

    /**
     * 创建Guard验证存在轻微违规的结果
     *
     * @return Guard验证结果
     */
    private GuardValidationResult createMinorViolationGuardResult() {
        List<ValidationViolation> violations = List.of(
                new ValidationViolation("rule_content_too_long", "内容过长",
                        "内容长度超过限制", Severity.WARNING)
        );
        return new GuardValidationResult(false, violations, new ArrayList<>(), RiskLevel.MEDIUM);
    }

    /**
     * 创建反馈循环结果
     *
     * @param score 最终评分
     * @param verdict 判定结果
     * @param iterationCount 迭代次数
     * @return 反馈循环结果
     */
    private FeedbackLoopResult createFeedbackLoopResult(double score, Verdict verdict, int iterationCount) {
        FeedbackLoopResult result = new FeedbackLoopResult();
        result.setTaskId(TEST_TASK_ID);
        result.setFinalContent(TEST_CONTENT);
        result.setFinalScore(score);
        result.setVerdict(verdict);
        result.setIterationCount(iterationCount);
        result.setStrategyUsed("balanced");
        result.setFeedbackHistory(new ArrayList<>());
        result.setExitReason("质量达标");
        result.setTotalExecutionTimeMs(1000);
        result.setCompletedAt(Instant.now());
        return result;
    }

    /**
     * CYBO-001: 简单任务复杂度评估
     *
     * 验证：不包含复杂度关键词的简单任务描述，
     * assessComplexity 应返回最低复杂度 1。
     */
    @Test
    @DisplayName("CYBO-001: 简单任务复杂度评估")
    void testAssessComplexity_Simple() {
        // 不包含任何关键词的简单描述
        int complexity = orchestrator.assessComplexity("修改一个变量的名称");
        assertEquals(1, complexity, "简单任务复杂度应为1");

        // 空描述应返回默认复杂度1
        int emptyComplexity = orchestrator.assessComplexity("");
        assertEquals(1, emptyComplexity, "空描述复杂度应为1");

        // null描述应返回默认复杂度1
        int nullComplexity = orchestrator.assessComplexity(null);
        assertEquals(1, nullComplexity, "null描述复杂度应为1");
    }

    /**
     * CYBO-002: 复杂任务复杂度评估
     *
     * 验证：包含多个复杂度关键词的描述，
     * assessComplexity 应累加关键词权重，
     * 结果限制在 [1, 10] 范围内。
     *
     * 关键词权重：
     * - 架构/系统设计 → +3
     * - API/接口 → +2
     * - 重构 → +2
     * - 部署 → +2
     * - bug修复 → +1
     * - 测试 → +1
     */
    @Test
    @DisplayName("CYBO-002: 复杂任务复杂度评估")
    void testAssessComplexity_Complex() {
        // 包含"架构"关键词 → 1 + 3 = 4
        int archComplexity = orchestrator.assessComplexity("设计系统架构方案");
        assertEquals(4, archComplexity, "包含'架构'关键词复杂度应为4");

        // 包含"API"关键词 → 1 + 2 = 3
        int apiComplexity = orchestrator.assessComplexity("开发API接口");
        assertEquals(3, apiComplexity, "包含'API'关键词复杂度应为3");

        // 包含"架构" + "API" → 1 + 3 + 2 = 6
        int archApiComplexity = orchestrator.assessComplexity("设计系统架构并开发API接口");
        assertEquals(6, archApiComplexity, "包含'架构'+'API'复杂度应为6");

        // 包含"架构" + "API" + "重构" + "部署" → 1 + 3 + 2 + 2 + 2 = 10（上限）
        int maxComplexity = orchestrator.assessComplexity("系统架构重构，开发API接口，完成部署发布");
        assertEquals(10, maxComplexity, "多关键词组合复杂度应不超过10");

        // 包含"bug修复" → 1 + 1 = 2
        int bugComplexity = orchestrator.assessComplexity("修复登录bug");
        assertEquals(2, bugComplexity, "包含'bug'关键词复杂度应为2");

        // 包含"测试" → 1 + 1 = 2
        int testComplexity = orchestrator.assessComplexity("编写单元测试");
        assertEquals(2, testComplexity, "包含'测试'关键词复杂度应为2");

        // 包含"重构" + "测试" → 1 + 2 + 1 = 4
        int refTestComplexity = orchestrator.assessComplexity("重构代码并编写测试");
        assertEquals(4, refTestComplexity, "包含'重构'+'测试'复杂度应为4");
    }

    /**
     * CYBO-003: 快速路径选择
     *
     * 验证：当复杂度 ≤ 3 时，
     * selectExecutionPath 应返回 "fast"。
     */
    @Test
    @DisplayName("CYBO-003: 快速路径选择")
    void testSelectExecutionPath_Fast() {
        assertEquals("fast", orchestrator.selectExecutionPath(1), "复杂度1应选择快速路径");
        assertEquals("fast", orchestrator.selectExecutionPath(2), "复杂度2应选择快速路径");
        assertEquals("fast", orchestrator.selectExecutionPath(3), "复杂度3应选择快速路径");
    }

    /**
     * CYBO-004: 标准路径选择
     *
     * 验证：当复杂度 > 3 时，
     * selectExecutionPath 应返回 "standard"。
     */
    @Test
    @DisplayName("CYBO-004: 标准路径选择")
    void testSelectExecutionPath_Standard() {
        assertEquals("standard", orchestrator.selectExecutionPath(4), "复杂度4应选择标准路径");
        assertEquals("standard", orchestrator.selectExecutionPath(7), "复杂度7应选择标准路径");
        assertEquals("standard", orchestrator.selectExecutionPath(10), "复杂度10应选择标准路径");
    }

    /**
     * CYBO-005: 快速模式执行
     *
     * 验证：当任务复杂度 ≤ 3 时，走快速路径，
     * Guard验证通过后直接返回成功结果。
     */
    @Test
    @DisplayName("CYBO-005: 快速模式执行")
    void testExecuteWithCybernetics_FastPath() {
        CyberneticsRequest request = new CyberneticsRequest(
                TEST_TASK_ID, "简单任务", TEST_CONTENT, "默认标准", 3, 2
        );

        // Guard验证通过
        guardService.setResultToReturn(createPassedGuardResult());

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(request, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "编排结果不应为null");
                    assertEquals(TEST_TASK_ID, result.getTaskId(), "任务ID应匹配");
                    assertEquals("fast", result.getExecutionPath(), "应走快速路径");
                    assertTrue(result.isSuccess(), "Guard验证通过时应成功");
                    assertEquals(Verdict.APPROVED, result.getVerdict(), "Guard验证通过时应为APPROVED");
                    assertEquals(0, result.getIterationCount(), "快速模式不应有迭代");
                    assertTrue(result.getExitReason().contains("快速模式"),
                            "退出原因应包含'快速模式'，实际: " + result.getExitReason());
                })
                .verifyComplete();
    }

    /**
     * CYBO-006: 标准模式执行
     *
     * 验证：当任务复杂度 > 3 时，走标准路径，
     * 执行 Guard预验证 → 反馈闭环 → 检查点保存 的完整流程。
     */
    @Test
    @DisplayName("CYBO-006: 标准模式执行")
    void testExecuteWithCybernetics_StandardPath() {
        CyberneticsRequest request = new CyberneticsRequest(
                TEST_TASK_ID, "系统架构重构任务", TEST_CONTENT, "默认标准", 3, 6
        );

        // Guard验证通过
        guardService.setResultToReturn(createPassedGuardResult());

        // 反馈闭环返回成功结果
        FeedbackLoopResult feedbackResult = createFeedbackLoopResult(85.0, Verdict.APPROVED, 2);
        feedbackControlService.setResultToReturn(feedbackResult);

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(request, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "编排结果不应为null");
                    assertEquals(TEST_TASK_ID, result.getTaskId(), "任务ID应匹配");
                    assertEquals("standard", result.getExecutionPath(), "应走标准路径");
                    assertTrue(result.isSuccess(), "标准模式执行成功");
                    assertEquals(6, result.getComplexity(), "复杂度应为6");
                    assertEquals(2, result.getIterationCount(), "迭代次数应为2");
                    assertNotNull(result.getExitReason(), "退出原因不应为null");
                })
                .verifyComplete();
    }

    /**
     * CYBO-007: 快速模式Guard验证发现严重违规
     *
     * 验证：快速模式下，当Guard验证发现严重违规时，
     * 应返回失败结果，判定为 REJECTED。
     */
    @Test
    @DisplayName("CYBO-007: 快速模式Guard验证发现严重违规")
    void testExecuteWithCybernetics_FastPath_SevereViolation() {
        CyberneticsRequest request = new CyberneticsRequest(
                TEST_TASK_ID, "简单任务", TEST_CONTENT, "默认标准", 3, 2
        );

        // Guard验证发现严重违规
        guardService.setResultToReturn(createSevereViolationGuardResult());

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(request, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "编排结果不应为null");
                    assertEquals("fast", result.getExecutionPath(), "应走快速路径");
                    assertFalse(result.isSuccess(), "Guard验证发现严重违规时应失败");
                    assertEquals(Verdict.REJECTED, result.getVerdict(), "严重违规时应为REJECTED");
                    assertTrue(result.getExitReason().contains("严重违规"),
                            "退出原因应包含'严重违规'，实际: " + result.getExitReason());
                })
                .verifyComplete();
    }

    /**
     * CYBO-008: 快速模式Guard验证发现轻微违规
     *
     * 验证：快速模式下，当Guard验证发现非严重违规时，
     * 应返回成功但需要改进的结果，判定为 NEEDS_IMPROVEMENT。
     */
    @Test
    @DisplayName("CYBO-008: 快速模式Guard验证发现轻微违规")
    void testExecuteWithCybernetics_FastPath_MinorViolation() {
        CyberneticsRequest request = new CyberneticsRequest(
                TEST_TASK_ID, "简单任务", TEST_CONTENT, "默认标准", 3, 2
        );

        // Guard验证发现轻微违规
        guardService.setResultToReturn(createMinorViolationGuardResult());

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(request, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "编排结果不应为null");
                    assertEquals("fast", result.getExecutionPath(), "应走快速路径");
                    assertTrue(result.isSuccess(), "轻微违规时仍应成功");
                    assertEquals(Verdict.NEEDS_IMPROVEMENT, result.getVerdict(),
                            "轻微违规时应为NEEDS_IMPROVEMENT");
                    assertTrue(result.getExitReason().contains("轻微违规"),
                            "退出原因应包含'轻微违规'，实际: " + result.getExitReason());
                })
                .verifyComplete();
    }

    /**
     * CYBO-009: 无效请求参数
     *
     * 验证：当请求参数无效（taskId为空或content为空）时，
     * executeWithCybernetics 应返回失败结果。
     */
    @Test
    @DisplayName("CYBO-009: 无效请求参数")
    void testExecuteWithCybernetics_InvalidRequest() {
        // taskId为空
        CyberneticsRequest emptyIdRequest = new CyberneticsRequest();
        emptyIdRequest.setTaskId("");
        emptyIdRequest.setContent("test");

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(emptyIdRequest, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertFalse(result.isSuccess(), "无效请求应返回失败结果");
                    assertTrue(result.getExitReason().contains("无效"),
                            "退出原因应包含'无效'");
                })
                .verifyComplete();

        // content为空
        CyberneticsRequest emptyContentRequest = new CyberneticsRequest();
        emptyContentRequest.setTaskId("task-001");
        emptyContentRequest.setContent("");

        Mono<CyberneticsResult> resultMono2 = orchestrator.executeWithCybernetics(emptyContentRequest, null);

        StepVerifier.create(resultMono2)
                .assertNext(result -> {
                    assertFalse(result.isSuccess(), "content为空应返回失败结果");
                })
                .verifyComplete();
    }

    /**
     * CYBO-010: 标准模式Guard预验证发现严重违规
     *
     * 验证：标准模式下，当Guard预验证发现严重违规时，
     * 应抛出 CyberneticsException，被 onErrorResume 捕获后返回失败结果。
     */
    @Test
    @DisplayName("CYBO-010: 标准模式Guard预验证发现严重违规")
    void testExecuteWithCybernetics_StandardPath_GuardSevereViolation() {
        CyberneticsRequest request = new CyberneticsRequest(
                TEST_TASK_ID, "系统架构重构", TEST_CONTENT, "默认标准", 3, 6
        );

        // Guard预验证发现严重违规
        guardService.setResultToReturn(createSevereViolationGuardResult());

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(request, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "编排结果不应为null");
                    assertFalse(result.isSuccess(), "Guard发现严重违规时应失败");
                    assertEquals("standard", result.getExecutionPath(), "应走标准路径");
                    assertEquals(Verdict.REJECTED, result.getVerdict(), "严重违规时应为REJECTED");
                    assertTrue(result.getExitReason().contains("异常"),
                            "退出原因应包含'异常'，实际: " + result.getExitReason());
                })
                .verifyComplete();
    }

    /**
     * CYBO-011: 自动评估复杂度（未指定complexity时）
     *
     * 验证：当请求中未指定 complexity 时，
     * 编排器应自动通过 assessComplexity 评估复杂度。
     */
    @Test
    @DisplayName("CYBO-011: 自动评估复杂度")
    void testExecuteWithCybernetics_AutoAssessComplexity() {
        // 不指定复杂度，描述包含"bug修复" → 复杂度2 → 快速路径
        CyberneticsRequest request = new CyberneticsRequest(
                TEST_TASK_ID, "修复登录bug", TEST_CONTENT, "默认标准"
        );

        guardService.setResultToReturn(createPassedGuardResult());

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(request, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "编排结果不应为null");
                    assertEquals("fast", result.getExecutionPath(),
                            "bug修复任务（复杂度2）应走快速路径");
                    assertTrue(result.getComplexity() <= 3,
                            "自动评估复杂度应 <= 3，实际: " + result.getComplexity());
                })
                .verifyComplete();
    }

    /**
     * CYBO-012: 标准模式反馈闭环异常处理
     *
     * 验证：标准模式下，当反馈闭环执行异常时，
     * 应被 onErrorResume 捕获，返回失败结果。
     */
    @Test
    @DisplayName("CYBO-012: 标准模式反馈闭环异常处理")
    void testExecuteWithCybernetics_StandardPath_FeedbackError() {
        CyberneticsRequest request = new CyberneticsRequest(
                TEST_TASK_ID, "系统架构重构", TEST_CONTENT, "默认标准", 3, 6
        );

        // Guard验证通过
        guardService.setResultToReturn(createPassedGuardResult());

        // 反馈闭环抛出异常
        feedbackControlService.setShouldThrow(true);

        Mono<CyberneticsResult> resultMono = orchestrator.executeWithCybernetics(request, null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "编排结果不应为null");
                    assertFalse(result.isSuccess(), "反馈闭环异常时应失败");
                    assertEquals("standard", result.getExecutionPath(), "应走标准路径");
                    assertEquals(Verdict.REJECTED, result.getVerdict(), "异常时应为REJECTED");
                    assertTrue(result.getExitReason().contains("异常"),
                            "退出原因应包含'异常'");
                })
                .verifyComplete();
    }
}
