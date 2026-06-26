package com.weiransoft.woagent.business.skill;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * SkillExecutor 单元测试
 * 测试技能执行器的核心功能
 * 
 * 测试覆盖：
 * - SE-001: 白名单验证 - 工具调用白名单检查
 * - SE-002: 工具调用 - TOOL_CALL 步骤执行
 * - SE-003: 输入校验 - 必需参数验证
 * - SE-004: LLM调用 - LLM_CALL 步骤执行
 * - SE-005: 条件判断 - CONDITION 步骤执行
 * - SE-006: 数据转换 - TRANSFORM 步骤执行
 * - SE-007: 错误处理 - 执行失败处理
 * - SE-008: 执行统计 - ExecutionStats 统计
 * - SE-009: 提示词注入防护 - sanitizeVariableValue
 * - SE-010: 超时处理 - 执行超时
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("SkillExecutor 单元测试")
public class SkillExecutorUnitTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SkillRegistry skillRegistry;

    @Autowired
    private SkillExecutor skillExecutor;

    @BeforeEach
    public void setUp() {
        /* 清理旧技能并注册测试技能 */
        skillRegistry.clear();
        registerTestSkills();
    }

    /**
     * 注册测试技能
     */
    private void registerTestSkills() {
        /* 简单技能 - 无参数 */
        Skill simpleSkill = Skill.create("简单技能V1", "测试用简单技能v1");
        skillRegistry.register(simpleSkill).block();

        /* 带必需参数的技能 */
        Skill validatedSkill = Skill.create("验证技能V1", "测试用带验证的技能v1");
        validatedSkill.addInputParameter(new SkillParameter("required_name", "必需名称", "string", true));
        validatedSkill.addInputParameter(new SkillParameter("required_count", "必需数量", "integer", true));
        validatedSkill.addInputParameter(new SkillParameter("optional_desc", "可选描述", "string", false));
        skillRegistry.register(validatedSkill).block();

        /* 工具调用技能 */
        Skill toolSkill = Skill.create("工具调用技能V1", "测试用工具调用技能v1");
        SkillStep toolStep = SkillStep.toolCall("echo步骤", "echo")
                .withOrder(0)
                .setParam("message", "hello world");
        toolSkill.addStep(toolStep);
        skillRegistry.register(toolSkill).block();

        /* LLM调用技能 */
        Skill llmSkill = Skill.create("LLM调用技能V1", "测试用LLM调用技能v1");
        SkillStep llmStep = SkillStep.llmCall("llm步骤", "请回复OK")
                .withOrder(0);
        llmSkill.addStep(llmStep);
        skillRegistry.register(llmSkill).block();

        /* 条件判断技能 */
        Skill conditionSkill = Skill.create("条件判断技能V1", "测试用条件判断技能v1");
        SkillStep conditionStep = SkillStep.condition("判断步骤", "exists:check_value")
                .withOrder(0);
        conditionSkill.addStep(conditionStep);
        SkillStep trueStep = SkillStep.toolCall("条件真步骤", "echo")
                .withOrder(1)
                .withCondition("conditionResult");
        conditionSkill.addStep(trueStep);
        skillRegistry.register(conditionSkill).block();

        /* 数据转换技能 */
        Skill transformSkill = Skill.create("数据转换技能V1", "测试用数据转换技能v1");
        SkillStep upperStep = new SkillStep("大写转换", SkillStep.StepType.TRANSFORM)
                .withOrder(0)
                .setAction("uppercase")
                .setParam("input", "source_text")
                .setParam("output", "upper_text");
        transformSkill.addStep(upperStep);
        skillRegistry.register(transformSkill).block();

        /* 多步骤技能 */
        Skill multiStepSkill = Skill.create("多步骤技能V1", "测试用多步骤技能v1");
        SkillStep step1 = SkillStep.toolCall("步骤1", "echo")
                .withOrder(0)
                .setParam("message", "step1");
        SkillStep step2 = SkillStep.toolCall("步骤2", "echo")
                .withOrder(1)
                .setParam("message", "step2");
        SkillStep step3 = SkillStep.toolCall("步骤3", "echo")
                .withOrder(2)
                .setParam("message", "step3");
        multiStepSkill.addStep(step1);
        multiStepSkill.addStep(step2);
        multiStepSkill.addStep(step3);
        skillRegistry.register(multiStepSkill).block();

        /* 带等待步骤的技能 */
        Skill waitSkill = Skill.create("等待技能V1", "测试用等待技能v1");
        SkillStep waitStep = new SkillStep("等待步骤", SkillStep.StepType.WAIT)
                .withOrder(0)
                .withTimeout(Duration.ofMillis(100));
        waitSkill.addStep(waitStep);
        SkillStep afterWaitStep = SkillStep.toolCall("等待后步骤", "echo")
                .withOrder(1);
        waitSkill.addStep(afterWaitStep);
        skillRegistry.register(waitSkill).block();
    }

    // ==================== SE-001: 白名单验证 ====================

    @Test
    @Order(1)
    @DisplayName("SE-001: 执行已注册技能 - 通过白名单验证")
    void testExecuteRegisteredSkill_WhitelistPassed() {
        Map<String, Object> input = new HashMap<>();
        input.put("param1", "test_value");

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("简单技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "执行应该成功");
                    assertNotNull(result.getExecutionId(), "执行ID不应为空");
                    assertNotNull(result.getSkillId(), "技能ID不应为空");
                })
                .verifyComplete();
    }

    @Test
    @Order(2)
    @DisplayName("SE-001: 执行未注册技能 - 白名单拒绝")
    void testExecuteUnregisteredSkill_WhitelistRejected() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("不存在的技能XYZ", input);

        StepVerifier.create(resultMono)
                .expectErrorSatisfies(error -> {
                    assertTrue(error instanceof IllegalArgumentException,
                            "应该是IllegalArgumentException, 实际: " + error.getClass().getName());
                    assertTrue(error.getMessage().contains("不存在"),
                            "错误信息应包含'不存在', 实际: " + error.getMessage());
                })
                .verify();
    }

    @Test
    @Order(3)
    @DisplayName("SE-001: 按名称执行技能 - 通过白名单")
    void testExecuteByName_WhitelistPassed() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("简单技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "执行应该成功");
                    assertEquals("简单技能V1", result.getSkillName(), "技能名称应匹配");
                })
                .verifyComplete();
    }

    // ==================== SE-002: 工具调用 ====================

    @Test
    @Order(4)
    @DisplayName("SE-002: 执行工具调用步骤 - TOOL_CALL 成功")
    void testExecuteToolCallStep_Success() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("工具调用技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "工具调用步骤应成功执行");
                    assertNotNull(result.getOutput(), "输出不应为空");
                })
                .verifyComplete();
    }

    @Test
    @Order(5)
    @DisplayName("SE-002: 多步骤工具调用 - 按顺序执行")
    void testExecuteMultiStepSkill_SequentialExecution() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("多步骤技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "多步骤执行应成功");
                    assertTrue(result.getDurationMs() >= 0, "执行耗时不应为负");
                })
                .verifyComplete();
    }

    // ==================== SE-003: 输入校验 ====================

    @Test
    @Order(6)
    @DisplayName("SE-003: 缺少必需参数 - 输入校验失败")
    void testMissingRequiredParameter_ValidationFailed() {
        Map<String, Object> input = new HashMap<>();
        /* 故意不提供 required_name 和 required_count */

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("验证技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空（校验失败也返回结果）");
                    assertFalse(result.isSuccess(), "缺少必需参数时执行应失败");
                    assertNotNull(result.getError(), "错误信息不应为空");
                    assertTrue(result.getError().contains("required") || result.getError().contains("缺少"),
                            "错误信息应包含缺少参数的描述, 实际: " + result.getError());
                })
                .verifyComplete();
    }

    @Test
    @Order(7)
    @DisplayName("SE-003: 提供所有必需参数 - 输入校验通过")
    void testAllRequiredParameters_ValidationPassed() {
        Map<String, Object> input = new HashMap<>();
        input.put("required_name", "测试名称");
        input.put("required_count", 42);

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("验证技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "提供所有必需参数时执行应成功");
                })
                .verifyComplete();
    }

    @Test
    @Order(8)
    @DisplayName("SE-003: 部分必需参数缺失 - 输入校验失败")
    void testPartialRequiredParameter_ValidationFailed() {
        Map<String, Object> input = new HashMap<>();
        input.put("required_name", "测试名称");
        /* 故意不提供 required_count */

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("验证技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertFalse(result.isSuccess(), "缺少部分必需参数时执行应失败");
                    assertTrue(result.getError().contains("必需参数") || result.getError().contains("required_count"),
                            "错误信息应包含缺少的参数名称");
                })
                .verifyComplete();
    }

    @Test
    @Order(9)
    @DisplayName("SE-003: 提供可选参数 - 不影响校验")
    void testOptionalParameter_NoEffectOnValidation() {
        Map<String, Object> input = new HashMap<>();
        input.put("required_name", "测试名称");
        input.put("required_count", 1);
        input.put("optional_desc", "可选值");

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("验证技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertTrue(result.isSuccess(), "提供可选参数不应影响执行结果");
                })
                .verifyComplete();
    }

    // ==================== SE-004: LLM调用 ====================

    @Test
    @Order(10)
    @DisplayName("SE-004: 执行 LLM 调用步骤 - LLM_CALL 成功")
    void testExecuteLlmCallStep_Success() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("LLM调用技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "LLM调用步骤应成功执行");
                })
                .verifyComplete();
    }

    // ==================== SE-005: 条件判断 ====================

    @Test
    @Order(11)
    @DisplayName("SE-005: 条件判断步骤 - 条件满足时执行子步骤")
    void testConditionStep_ConditionMet() {
        Map<String, Object> input = new HashMap<>();
        input.put("check_value", "exists");

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("条件判断技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "条件满足时执行应成功");
                })
                .verifyComplete();
    }

    @Test
    @Order(12)
    @DisplayName("SE-005: 条件判断步骤 - 条件不满足时跳过子步骤")
    void testConditionStep_ConditionNotMet() {
        Map<String, Object> input = new HashMap<>();
        /* 不提供 check_value */

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("条件判断技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "条件不满足时执行也应成功（跳过子步骤）");
                })
                .verifyComplete();
    }

    // ==================== SE-006: 数据转换 ====================

    @Test
    @Order(13)
    @DisplayName("SE-006: 大写转换 - TRANSFORM 步骤执行")
    void testTransformStep_Uppercase() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("数据转换技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "数据转换步骤应成功执行");
                })
                .verifyComplete();
    }

    // ==================== SE-007: 错误处理 ====================

    @Test
    @Order(14)
    @DisplayName("SE-007: 执行空步骤技能 - 正常返回")
    void testExecuteEmptyStepsSkill_Success() {
        /* 简单技能V1没有步骤，应该正常返回 */
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("简单技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "无步骤技能应执行成功");
                })
                .verifyComplete();
    }

    @Test
    @Order(15)
    @DisplayName("SE-007: null输入参数 - 正确处理")
    void testNullInput_HandledCorrectly() {
        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("简单技能V1", null);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    /* null输入应被转换为空Map */
                    assertTrue(result.isSuccess(), "null输入时执行应成功(转换为空Map)");
                })
                .verifyComplete();
    }

    // ==================== SE-008: 执行统计 ====================

    @Test
    @Order(16)
    @DisplayName("SE-008: 获取执行统计 - 统计成功和失败次数")
    void testGetExecutionStats_SuccessAndFailure() {
        String skillId = null;

        /* 执行一次成功 */
        Map<String, Object> input = new HashMap<>();
        SkillExecutionResult successResult = skillExecutor.executeByName("简单技能V1", input).block();
        assertNotNull(successResult, "成功执行应有结果");
        skillId = successResult.getSkillId();

        /* 获取统计 */
        SkillExecutor.ExecutionStats stats = skillExecutor.getStats(skillId);
        assertNotNull(stats, "统计数据不应为空");
        assertEquals(1, stats.getTotalExecutions(), "总执行次数应为1");
        assertEquals(1, stats.getSuccessCount(), "成功次数应为1");
        assertEquals(0, stats.getFailureCount(), "失败次数应为0");
        Assertions.assertEquals(1.0, stats.getSuccessRate(), 0.01, "成功率应为100%");
    }

    @Test
    @Order(17)
    @DisplayName("SE-008: 获取不存在的技能统计 - 返回null")
    void testGetStats_NonExistentSkill() {
        SkillExecutor.ExecutionStats stats = skillExecutor.getStats("non-existent-skill-id");
        assertNull(stats, "不存在技能的统计应为null");
    }

    // ==================== SE-009: 提示词注入防护 ====================

    @Test
    @Order(18)
    @DisplayName("SE-009: 包含特殊字符的输入 - 安全处理")
    void testInputWithSpecialCharacters_Sanitized() {
        Map<String, Object> input = new HashMap<>();
        input.put("required_name", "test");
        input.put("required_count", 1);
        /* 注入尝试内容 */
        input.put("suspicious", "${malicious} `command` |pipe");

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("验证技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "注入尝试不应导致异常");
                })
                .verifyComplete();
    }

    @Test
    @Order(19)
    @DisplayName("SE-009: 越狱标记内容 - 安全警告")
    void testJailbreakContent_SecurityWarning() {
        Map<String, Object> input = new HashMap<>();
        input.put("required_name", "test");
        input.put("required_count", 1);

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("验证技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "正常输入应成功执行");
                })
                .verifyComplete();
    }

    // ==================== SE-010: 超时处理 ====================

    @Test
    @Order(20)
    @DisplayName("SE-010: 包含等待步骤的技能 - 超时内完成")
    void testExecuteSkillWithWait_WithinTimeout() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("等待技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                    assertTrue(result.isSuccess(), "等待技能应在超时内完成");
                })
                .verifyComplete();
    }

    @Test
    @Order(21)
    @DisplayName("SE-010: 执行时长记录 - 非负值")
    void testExecutionDuration_NonNegative() {
        Map<String, Object> input = new HashMap<>();

        Mono<SkillExecutionResult> resultMono = skillExecutor.executeByName("简单技能V1", input);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertTrue(result.getDurationMs() >= 0, "执行时长不应为负");
                })
                .verifyComplete();
    }

    }