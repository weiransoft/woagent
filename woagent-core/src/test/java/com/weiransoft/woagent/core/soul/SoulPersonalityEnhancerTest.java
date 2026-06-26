package com.weiransoft.woagent.core.soul;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.DisplayName;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SoulPersonalityEnhancer 单元测试
 * 测试 Soul 人格增强器的核心功能
 *
 * 测试覆盖：
 * - ENH-001: 提示词增强 - 基本功能
 * - ENH-002: 提示词增强 - 空 Soul
 * - ENH-003: 人格上下文获取
 * - ENH-004: 人格上下文缓存
 * - ENH-005: 人格驱动指令生成
 * - ENH-006: 人格更新检查
 * - ENH-007: 缓存清除
 * - ENH-008: 正式度修饰
 * - ENH-009: 非正式度修饰
 * - ENH-010: 详细度修饰
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("SoulPersonalityEnhancer 单元测试")
public class SoulPersonalityEnhancerTest {

    private SoulPersonalityEnhancer enhancer;
    private Soul testSoul;

    @BeforeEach
    void setUp() {
        enhancer = new SoulPersonalityEnhancer();
        testSoul = Soul.fromPreset(SoulPreset.CLARA);
    }

    @AfterEach
    void tearDown() {
        enhancer.clearAllContextCache();
    }

    @Test
    @Order(1)
    @DisplayName("ENH-001: 提示词增强 - 基本功能")
    void testEnhancePrompt_Success() {
        String basePrompt = "请帮我分析这段代码";

        String enhanced = enhancer.enhancePrompt(testSoul, basePrompt);

        assertNotNull(enhanced);
        assertTrue(enhanced.contains(basePrompt));
        assertTrue(enhanced.contains("核心身份") || enhanced.contains("灵魂"));
    }

    @Test
    @Order(2)
    @DisplayName("ENH-002: 提示词增强 - 空 Soul")
    void testEnhancePrompt_NullSoul() {
        String basePrompt = "测试提示词";

        String enhanced = enhancer.enhancePrompt(null, basePrompt);

        assertEquals(basePrompt, enhanced);
    }

    @Test
    @Order(3)
    @DisplayName("ENH-002: 提示词增强 - 空基础提示词")
    void testEnhancePrompt_EmptyBasePrompt() {
        String enhanced = enhancer.enhancePrompt(testSoul, "");

        assertNotNull(enhanced);
        assertTrue(enhanced.length() > 0);
    }

    @Test
    @Order(3)
    @DisplayName("ENH-003: 人格上下文获取 - 成功")
    void testGetPersonalityContext_Success() {
        Map<String, Object> context = enhancer.getPersonalityContext(testSoul);

        assertNotNull(context);
        assertTrue(context.containsKey("soulId"));
        assertTrue(context.containsKey("personalitySummary"));
    }

    @Test
    @Order(4)
    @DisplayName("ENH-003: 人格上下文获取 - 空 Soul")
    void testGetPersonalityContext_NullSoul() {
        Map<String, Object> context = enhancer.getPersonalityContext(null);

        assertNotNull(context);
        assertTrue(context.isEmpty());
    }

    @Test
    @Order(5)
    @DisplayName("ENH-004: 人格上下文缓存 - 验证缓存")
    void testGetPersonalityContext_Caching() {
        Map<String, Object> context1 = enhancer.getPersonalityContext(testSoul);
        Map<String, Object> context2 = enhancer.getPersonalityContext(testSoul);

        assertSame(context1, context2);
    }

    @Test
    @Order(6)
    @DisplayName("ENH-005: 人格驱动指令生成 - 基本功能")
    void testGeneratePersonalityDrivenInstruction_Success() {
        String instruction = "分析这个需求";

        String modified = enhancer.generatePersonalityDrivenInstruction(testSoul, instruction);

        assertNotNull(modified);
        assertTrue(modified.contains(instruction));
    }

    @Test
    @Order(7)
    @DisplayName("ENH-005: 人格驱动指令生成 - 空 Soul")
    void testGeneratePersonalityDrivenInstruction_NullSoul() {
        String instruction = "测试指令";

        String modified = enhancer.generatePersonalityDrivenInstruction(null, instruction);

        assertEquals(instruction, modified);
    }

    @Test
    @Order(8)
    @DisplayName("ENH-006: 人格更新检查 - 需要更新")
    void testNeedsUpdate_NoCache() {
        boolean needs = enhancer.needsUpdate(testSoul);

        assertTrue(needs);
    }

    @Test
    @Order(9)
    @DisplayName("ENH-006: 人格更新检查 - 缓存存在")
    void testNeedsUpdate_Cached() {
        enhancer.getPersonalityContext(testSoul);

        boolean needs = enhancer.needsUpdate(testSoul);

        assertFalse(needs);
    }

    @Test
    @Order(10)
    @DisplayName("ENH-006: 人格更新检查 - 空 Soul")
    void testNeedsUpdate_NullSoul() {
        boolean needs = enhancer.needsUpdate(null);

        assertFalse(needs);
    }

    @Test
    @Order(11)
    @DisplayName("ENH-007: 缓存清除 - 单个 Soul")
    void testClearContextCache_SingleSoul() {
        enhancer.getPersonalityContext(testSoul);

        enhancer.clearContextCache(testSoul.getSoulId());

        assertTrue(enhancer.needsUpdate(testSoul));
    }

    @Test
    @Order(12)
    @DisplayName("ENH-007: 缓存清除 - 全部清除")
    void testClearAllContextCache() {
        enhancer.getPersonalityContext(testSoul);

        enhancer.clearAllContextCache();

        assertTrue(enhancer.needsUpdate(testSoul));
    }

    @Test
    @Order(13)
    @DisplayName("ENH-008: 正式度修饰 - 高正式度")
    void testFormalStyleDecoration() {
        Soul formalSoul = Soul.fromPreset(SoulPreset.CLARA);
        ExpressionStyle formalStyle = ExpressionStyle.professional();
        formalSoul.setExpression(formalStyle);

        String modified = enhancer.generatePersonalityDrivenInstruction(formalSoul, "汇报工作");

        assertTrue(modified.startsWith("请以正式的方式"));
    }

    @Test
    @Order(14)
    @DisplayName("ENH-009: 非正式度修饰 - 中等正式度")
    void testCasualStyleDecoration() {
        Soul casualSoul = Soul.fromPreset(SoulPreset.CLARA);
        ExpressionStyle casualStyle = ExpressionStyle.friendly();
        casualSoul.setExpression(casualStyle);

        String modified = enhancer.generatePersonalityDrivenInstruction(casualSoul, "聊聊天");

        assertTrue(modified.startsWith("请以专业且友好的方式"));
    }

    @Test
    @Order(15)
    @DisplayName("ENH-010: 详细度修饰 - 高详细度")
    void testDetailedInstruction() {
        Soul detailedSoul = Soul.fromPreset(SoulPreset.CLARA);
        ExpressionStyle detailedStyle = ExpressionStyle.create(
            com.weiransoft.woagent.core.soul.ExpressionStyle.CommunicationStyle.ANALYTICAL,
            0.5, 0.9
        );
        detailedSoul.setExpression(detailedStyle);

        String modified = enhancer.generatePersonalityDrivenInstruction(detailedSoul, "说明情况");

        assertTrue(modified.endsWith("，请详细说明"));
    }

    @Test
    @Order(16)
    @DisplayName("ENH-010: 详细度修饰 - 低详细度")
    void testConciseInstruction() {
        Soul conciseSoul = Soul.fromPreset(SoulPreset.CLARA);
        ExpressionStyle conciseStyle = ExpressionStyle.concise();
        conciseSoul.setExpression(conciseStyle);

        String modified = enhancer.generatePersonalityDrivenInstruction(conciseSoul, "说明情况");

        assertTrue(modified.endsWith("，请简洁明了"));
    }

    @Test
    @Order(17)
    @DisplayName("ENH-010: 情感状态包含 - 验证情感信息")
    void testEmotionalStateInContext() {
        testSoul.withEmotion(EmotionalState.EmotionalTone.ENTHUSIASTIC, 0.8);

        Map<String, Object> context = enhancer.getPersonalityContext(testSoul);

        assertTrue(context.containsKey("emotion"));
        @SuppressWarnings("unchecked")
        Map<String, Object> emotion = (Map<String, Object>) context.get("emotion");
        assertEquals("ENTHUSIASTIC", emotion.get("primary"));
    }

    @Test
    @Order(18)
    @DisplayName("ENH-010: 表达风格包含 - 验证表达信息")
    void testExpressionStyleInContext() {
        Map<String, Object> context = enhancer.getPersonalityContext(testSoul);

        assertTrue(context.containsKey("expression"));
        @SuppressWarnings("unchecked")
        Map<String, Object> expression = (Map<String, Object>) context.get("expression");
        assertTrue(expression.containsKey("formality"));
        assertTrue(expression.containsKey("detailLevel"));
    }
}