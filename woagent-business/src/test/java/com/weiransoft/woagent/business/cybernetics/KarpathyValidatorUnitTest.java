package com.weiransoft.woagent.business.cybernetics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * KarpathyValidator 单元测试
 *
 * 基于 Karpathy 四大核心原则对验证器进行严格测试：
 * 1. Think Before Coding（三思而后行）- 禁止未验证假设
 * 2. Simplicity First（简单优先）- 禁止投机性代码
 * 3. Surgical Changes（精准修改）- 禁止占位符代码
 * 4. Goal-Driven（目标驱动）- 要求明确目标定义
 *
 * @author WoAgent QA
 * @version 1.0.0
 * @since 2026-05-25
 */
@DisplayName("KarpathyValidator 单元测试")
public class KarpathyValidatorUnitTest {

    /** 被测验证器实例 */
    private KarpathyValidator validator;

    @BeforeEach
    void setUp() {
        validator = new KarpathyValidator();
    }

    /**
     * KPV-001: 干净代码无违规
     *
     * 验证场景：内容完全符合 Karpathy 四大核心原则，
     * 不包含任何占位符、投机性代码、未验证假设，且目标明确。
     * 预期结果：返回空违规列表
     */
    @Test
    @DisplayName("KPV-001: 干净代码无违规")
    void testValidate_NoViolations() {
        String content = "本功能的目标是实现用户登录验证，" +
                "通过校验用户名和密码完成身份认证，" +
                "确保系统安全性。";

        List<ValidationViolation> violations = validator.validate(content);

        assertTrue(violations.isEmpty(),
                "干净代码不应产生任何违规项，实际违规数: " + violations.size());
    }

    /**
     * KPV-002: 检测 pass 占位符
     *
     * 验证场景：内容包含 "pass" 关键词
     * 注意：当前 KarpathyValidator 的占位符检测规则中
     * "pass" 不在检测关键词列表中（todo/fixme/mock/stub/简化实现/模拟实现/占位实现/placeholder），
     * 因此 "pass" 不会触发占位符违规。
     * 此测试验证 "placeholder" 关键词的检测。
     */
    @Test
    @DisplayName("KPV-002: 检测 placeholder 占位符")
    void testValidate_PlaceholderPass() {
        String content = "这个函数使用了placeholder实现，目标：完成数据处理。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含 placeholder 应产生违规项");
        boolean hasPlaceholderViolation = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"));
        assertTrue(hasPlaceholderViolation, "应检测到占位符违规（rule_karpathy_no_placeholder）");
    }

    /**
     * KPV-003: 检测 TODO 占位符
     *
     * 验证场景：内容包含 "TODO" 关键词
     * 对应原则：Surgical Changes（精准修改）
     * 预期结果：产生占位符违规，严重程度为 CRITICAL
     */
    @Test
    @DisplayName("KPV-003: 检测 TODO 占位符")
    void testValidate_PlaceholderTodo() {
        String content = "TODO: 后续需要实现完整的错误处理逻辑，目标：完成功能开发。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含 TODO 应产生违规项");
        ValidationViolation placeholderViolation = violations.stream()
                .filter(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"))
                .findFirst()
                .orElse(null);
        assertNotNull(placeholderViolation, "应检测到占位符违规");
        assertEquals(Severity.CRITICAL, placeholderViolation.getSeverity(),
                "占位符违规应为 CRITICAL 级别");
        assertTrue(placeholderViolation.getDescription().contains("Surgical Changes"),
                "违规描述应提及 Surgical Changes 原则");
    }

    /**
     * KPV-004: 检测 FIXME 占位符
     *
     * 验证场景：内容包含 "FIXME" 关键词
     * 对应原则：Surgical Changes（精准修改）
     * 预期结果：产生占位符违规，严重程度为 CRITICAL
     */
    @Test
    @DisplayName("KPV-004: 检测 FIXME 占位符")
    void testValidate_PlaceholderFixme() {
        String content = "FIXME: 这里的逻辑需要修正，目标：确保数据一致性。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含 FIXME 应产生违规项");
        ValidationViolation placeholderViolation = violations.stream()
                .filter(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"))
                .findFirst()
                .orElse(null);
        assertNotNull(placeholderViolation, "应检测到 FIXME 占位符违规");
        assertEquals(Severity.CRITICAL, placeholderViolation.getSeverity(),
                "FIXME 占位符违规应为 CRITICAL 级别");
    }

    /**
     * KPV-005: 检测 mock 占位符
     *
     * 验证场景：内容包含 "mock" 关键词
     * 对应原则：Surgical Changes（精准修改）
     * 预期结果：产生占位符违规，严重程度为 CRITICAL
     */
    @Test
    @DisplayName("KPV-005: 检测 mock 占位符")
    void testValidate_PlaceholderMock() {
        String content = "使用mock数据代替真实接口，目标：完成集成测试。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含 mock 应产生违规项");
        ValidationViolation placeholderViolation = violations.stream()
                .filter(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"))
                .findFirst()
                .orElse(null);
        assertNotNull(placeholderViolation, "应检测到 mock 占位符违规");
        assertEquals(Severity.CRITICAL, placeholderViolation.getSeverity(),
                "mock 占位符违规应为 CRITICAL 级别");
    }

    /**
     * KPV-006: 检测投机性代码
     *
     * 验证场景：内容包含 "为未来预留" 的投机性代码
     * 对应原则：Simplicity First（简单优先）
     * 预期结果：产生投机性代码违规，严重程度为 ERROR
     */
    @Test
    @DisplayName("KPV-006: 检测投机性代码")
    void testValidate_SpeculativeCode() {
        String content = "为未来预留了扩展接口，目标：支持更多功能。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含投机性代码应产生违规项");
        ValidationViolation speculativeViolation = violations.stream()
                .filter(v -> v.getRuleId().equals("rule_karpathy_no_speculative"))
                .findFirst()
                .orElse(null);
        assertNotNull(speculativeViolation, "应检测到投机性代码违规");
        assertEquals(Severity.ERROR, speculativeViolation.getSeverity(),
                "投机性代码违规应为 ERROR 级别");
        assertTrue(speculativeViolation.getDescription().contains("Simplicity First"),
                "违规描述应提及 Simplicity First 原则");
    }

    /**
     * KPV-007: 检测未验证假设
     *
     * 验证场景：内容包含 "假设" 关键词
     * 对应原则：Think Before Coding（三思而后行）
     * 预期结果：产生未验证假设违规，严重程度为 WARNING
     */
    @Test
    @DisplayName("KPV-007: 检测未验证假设")
    void testValidate_UnverifiedAssumption() {
        String content = "假设用户已经完成注册，目标：实现登录功能。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含未验证假设应产生违规项");
        ValidationViolation assumptionViolation = violations.stream()
                .filter(v -> v.getRuleId().equals("rule_karpathy_no_assumption"))
                .findFirst()
                .orElse(null);
        assertNotNull(assumptionViolation, "应检测到未验证假设违规");
        assertEquals(Severity.WARNING, assumptionViolation.getSeverity(),
                "未验证假设违规应为 WARNING 级别");
        assertTrue(assumptionViolation.getDescription().contains("Think Before Coding"),
                "违规描述应提及 Think Before Coding 原则");
    }

    /**
     * KPV-008: 检测目标不明确
     *
     * 验证场景：内容既不包含目标关键词（goal/目标/目的/objective），
     * 且内容长度 <= 10 个字符
     * 对应原则：Goal-Driven（目标驱动）
     * 预期结果：产生目标不明确违规，严重程度为 WARNING
     */
    @Test
    @DisplayName("KPV-008: 检测目标不明确")
    void testValidate_GoalNotDefined() {
        String content = "代码";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "缺少明确目标应产生违规项");
        ValidationViolation goalViolation = violations.stream()
                .filter(v -> v.getRuleId().equals("rule_karpathy_goal_defined"))
                .findFirst()
                .orElse(null);
        assertNotNull(goalViolation, "应检测到目标不明确违规");
        assertEquals(Severity.WARNING, goalViolation.getSeverity(),
                "目标不明确违规应为 WARNING 级别");
        assertTrue(goalViolation.getDescription().contains("Goal-Driven"),
                "违规描述应提及 Goal-Driven 原则");
    }

    /**
     * KPV-009: 多种违规同时存在
     *
     * 验证场景：内容同时包含多种违规标记
     * - "TODO" → 占位符违规（CRITICAL）
     * - "假设" → 未验证假设违规（WARNING）
     * - "为未来预留" → 投机性代码违规（ERROR）
     * 预期结果：产生3个违规项，分别对应三种不同的违规类型
     */
    @Test
    @DisplayName("KPV-009: 多种违规同时存在")
    void testValidate_MultipleViolations() {
        String content = "TODO: 后续实现完整功能，假设数据格式正确，为未来预留扩展接口。";

        List<ValidationViolation> violations = validator.validate(content);

        assertEquals(3, violations.size(),
                "应检测到3种违规（占位符+未验证假设+投机性代码），实际: " + violations.size());

        boolean hasPlaceholder = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"));
        boolean hasAssumption = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_assumption"));
        boolean hasSpeculative = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_speculative"));

        assertTrue(hasPlaceholder, "应包含占位符违规");
        assertTrue(hasAssumption, "应包含未验证假设违规");
        assertTrue(hasSpeculative, "应包含投机性代码违规");
    }

    /**
     * KPV-010: 空内容处理
     *
     * 验证场景：传入空字符串
     * 预期结果：返回空违规列表，不抛出异常
     */
    @Test
    @DisplayName("KPV-010: 空内容处理")
    void testValidate_EmptyContent() {
        List<ValidationViolation> violations = validator.validate("");

        assertNotNull(violations, "空内容应返回非null的违规列表");
        assertTrue(violations.isEmpty(), "空内容应返回空违规列表");
    }

    /**
     * KPV-011: null内容处理
     *
     * 验证场景：传入 null
     * 预期结果：返回空违规列表，不抛出 NullPointerException
     */
    @Test
    @DisplayName("KPV-011: null内容处理")
    void testValidate_NullContent() {
        List<ValidationViolation> violations = validator.validate(null);

        assertNotNull(violations, "null内容应返回非null的违规列表");
        assertTrue(violations.isEmpty(), "null内容应返回空违规列表");
    }

    /**
     * KPV-012: 响应式验证 - 通过 StepVerifier 验证 Mono 包装
     *
     * 验证场景：将 validate 方法包装为 Mono 进行响应式调用
     * 预期结果：Mono 正常完成，结果与同步调用一致
     */
    @Test
    @DisplayName("KPV-012: 响应式验证")
    void testValidateReactive() {
        String content = "TODO: 需要实现完整功能";

        reactor.core.publisher.Mono<List<ValidationViolation>> resultMono =
                reactor.core.publisher.Mono.fromCallable(() -> validator.validate(content));

        StepVerifier.create(resultMono)
                .assertNext(violations -> {
                    assertFalse(violations.isEmpty(), "响应式验证应检测到违规项");
                    assertTrue(violations.stream()
                            .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_placeholder")),
                            "应检测到占位符违规");
                })
                .verifyComplete();
    }

    /**
     * KPV-013: 占位符违规为 CRITICAL 级别
     *
     * 验证场景：内容包含占位符标记（如 "stub"）
     * 对应原则：Surgical Changes（精准修改）
     * 预期结果：占位符违规的严重程度为 CRITICAL
     */
    @Test
    @DisplayName("KPV-013: 占位符违规为CRITICAL级别")
    void testValidate_SurgicalChangesCritical() {
        String content = "使用stub代替真实实现，目标：完成功能。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含 stub 应产生违规项");
        ValidationViolation placeholderViolation = violations.stream()
                .filter(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"))
                .findFirst()
                .orElse(null);
        assertNotNull(placeholderViolation, "应检测到占位符违规");
        assertEquals(Severity.CRITICAL, placeholderViolation.getSeverity(),
                "Surgical Changes 原则违规应为 CRITICAL 级别");
    }

    /**
     * KPV-014: 检测英文 assume 关键词
     *
     * 验证场景：内容包含英文 "assume" 关键词
     * 对应原则：Think Before Coding（三思而后行）
     * 预期结果：产生未验证假设违规
     */
    @Test
    @DisplayName("KPV-014: 检测英文 assume 关键词")
    void testValidate_EnglishAssume() {
        String content = "We assume the input is valid, goal: process data correctly.";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含 assume 应产生违规项");
        boolean hasAssumptionViolation = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_assumption"));
        assertTrue(hasAssumptionViolation, "应检测到未验证假设违规");
    }

    /**
     * KPV-015: 检测 "简化实现" 占位符
     *
     * 验证场景：内容包含 "简化实现" 关键词
     * 对应原则：Surgical Changes（精准修改）
     * 预期结果：产生占位符违规，严重程度为 CRITICAL
     */
    @Test
    @DisplayName("KPV-015: 检测简化实现占位符")
    void testValidate_SimplifiedImplementation() {
        String content = "此处使用简化实现，目标：快速验证功能。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含简化实现应产生违规项");
        boolean hasPlaceholderViolation = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"));
        assertTrue(hasPlaceholderViolation, "应检测到占位符违规");
    }

    /**
     * KPV-016: 检测 "future" 投机性代码
     *
     * 验证场景：内容包含英文 "future" 关键词
     * 对应原则：Simplicity First（简单优先）
     * 预期结果：产生投机性代码违规
     */
    @Test
    @DisplayName("KPV-016: 检测 future 投机性代码")
    void testValidate_FutureSpeculative() {
        String content = "Added this method for future use, goal: extensibility.";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含 future 应产生违规项");
        boolean hasSpeculativeViolation = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_speculative"));
        assertTrue(hasSpeculativeViolation, "应检测到投机性代码违规");
    }

    /**
     * KPV-017: 内容长度 > 10 但无目标关键词不应触发目标违规
     *
     * 验证场景：内容长度超过10个字符，但不包含目标关键词（goal/目标/目的/objective）
     * 根据代码逻辑：hasDescription = content.length() > 10，
     * 当 hasDescription 为 true 时，即使 hasGoals 为 false，也不会触发目标违规
     * 预期结果：不产生目标不明确违规
     */
    @Test
    @DisplayName("KPV-017: 内容长度>10但无目标关键词不触发目标违规")
    void testValidate_LongContentNoGoalKeyword() {
        String content = "这是一段足够长的内容描述，但没有包含任何目标关键词。";

        List<ValidationViolation> violations = validator.validate(content);

        boolean hasGoalViolation = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_goal_defined"));
        assertFalse(hasGoalViolation,
                "内容长度>10时应视为有描述信息，不触发目标不明确违规");
    }

    /**
     * KPV-018: 检测 "模拟实现" 占位符
     *
     * 验证场景：内容包含 "模拟实现" 关键词
     * 对应原则：Surgical Changes（精准修改）
     * 预期结果：产生占位符违规
     */
    @Test
    @DisplayName("KPV-018: 检测模拟实现占位符")
    void testValidate_SimulatedImplementation() {
        String content = "此处使用模拟实现代替真实逻辑，目标：完成测试。";

        List<ValidationViolation> violations = validator.validate(content);

        assertFalse(violations.isEmpty(), "包含模拟实现应产生违规项");
        boolean hasPlaceholderViolation = violations.stream()
                .anyMatch(v -> v.getRuleId().equals("rule_karpathy_no_placeholder"));
        assertTrue(hasPlaceholderViolation, "应检测到占位符违规");
    }
}
