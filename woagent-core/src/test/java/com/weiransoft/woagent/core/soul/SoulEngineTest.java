package com.weiransoft.woagent.core.soul;

import org.junit.jupiter.api.*;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SoulEngine 单元测试
 * 测试人格引擎的核心功能
 * 
 * 测试覆盖：
 * - SOUL-001: 情感自适应
 * - SOUL-002: 行为模式触发
 * - SOUL-003: 记忆印记激活
 * - SOUL-004: 情感衰减
 * - SOUL-005: 系统提示生成
 * - SOUL-006: 上下文系统提示生成
 * - SOUL-007: 专注模式切换（待实现）
 * - SOUL-008: 记忆印记添加
 * - SOUL-009: 行为模式添加
 * - SOUL-010: 人格摘要获取
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("SoulEngine 单元测试")
public class SoulEngineTest {

    private SoulEngine soulEngine;
    private Soul testSoul;

    @BeforeAll
    void setUp() {
        soulEngine = new SoulEngine();
    }

    @BeforeEach
    void initTestSoul() {
        testSoul = Soul.fromPreset(SoulPreset.CLARA);
    }

    @Test
    @Order(1)
    @DisplayName("SOUL-001: 情感自适应 - 成功")
    void testAdaptEmotionToContext_Success() {
        String context = "这是一个紧急情况";
        
        soulEngine.adaptEmotionToContext(context, testSoul);
        
        assertNotNull(testSoul.getEmotionalState());
        assertNotEquals(EmotionalState.EmotionalTone.NEUTRAL, testSoul.getEmotionalState().getPrimary());
    }

    @Test
    @Order(2)
    @DisplayName("SOUL-001: 情感自适应 - 空上下文")
    void testAdaptEmotionToContext_EmptyContext() {
        soulEngine.adaptEmotionToContext("", testSoul);
        
        assertNotNull(testSoul.getEmotionalState());
    }

    @Test
    @Order(3)
    @DisplayName("SOUL-001: 情感自适应 - 空灵魂")
    void testAdaptEmotionToContext_NullSoul() {
        assertDoesNotThrow(() -> soulEngine.adaptEmotionToContext("test", null));
    }

    @Test
    @Order(4)
    @DisplayName("SOUL-002: 行为模式触发 - 成功")
    void testCheckAndTriggerPattern_Success() {
        testSoul.addPattern("测试模式", "测试触发", "测试响应");
        
        String response = soulEngine.checkAndTriggerPattern(testSoul, "测试触发");
        
        assertNotNull(response);
        assertEquals("测试响应", response);
    }

    @Test
    @Order(5)
    @DisplayName("SOUL-002: 行为模式触发 - 无匹配")
    void testCheckAndTriggerPattern_NoMatch() {
        String response = soulEngine.checkAndTriggerPattern(testSoul, "无匹配内容");
        
        assertNull(response);
    }

    @Test
    @Order(6)
    @DisplayName("SOUL-002: 行为模式触发 - 空输入")
    void testCheckAndTriggerPattern_NullInput() {
        String response = soulEngine.checkAndTriggerPattern(testSoul, null);
        
        assertNull(response);
    }

    @Test
    @Order(7)
    @DisplayName("SOUL-002: 行为模式触发 - 空灵魂")
    void testCheckAndTriggerPattern_NullSoul() {
        String response = soulEngine.checkAndTriggerPattern(null, "test");
        
        assertNull(response);
    }

    @Test
    @Order(8)
    @DisplayName("SOUL-003: 记忆印记激活 - 成功")
    void testActivateRelevantMemories_Success() {
        testSoul.addMemory("测试记忆内容", "测试影响", 0.8);
        
        soulEngine.activateRelevantMemories("测试记忆内容", testSoul);
        
        assertFalse(testSoul.getMemoryImprints().isEmpty());
    }

    @Test
    @Order(9)
    @DisplayName("SOUL-003: 记忆印记激活 - 无匹配")
    void testActivateRelevantMemories_NoMatch() {
        testSoul.addMemory("测试记忆内容", "测试影响", 0.8);
        
        soulEngine.activateRelevantMemories("无关内容", testSoul);
        
        assertFalse(testSoul.getMemoryImprints().isEmpty());
    }

    @Test
    @Order(10)
    @DisplayName("SOUL-003: 记忆印记激活 - 空上下文")
    void testActivateRelevantMemories_EmptyContext() {
        assertDoesNotThrow(() -> soulEngine.activateRelevantMemories("", testSoul));
    }

    @Test
    @Order(11)
    @DisplayName("SOUL-003: 记忆印记激活 - 空灵魂")
    void testActivateRelevantMemories_NullSoul() {
        assertDoesNotThrow(() -> soulEngine.activateRelevantMemories("test", null));
    }

    @Test
    @Order(12)
    @DisplayName("SOUL-004: 情感衰减 - 成功")
    void testApplyEmotionDecay_Success() {
        testSoul.withEmotion(EmotionalState.EmotionalTone.ENTHUSIASTIC, 0.9);
        
        boolean decayed = soulEngine.applyEmotionDecay(testSoul);
        
        assertTrue(decayed);
        assertTrue(testSoul.getEmotionalState().getIntensity() < 0.9);
    }

    @Test
    @Order(13)
    @DisplayName("SOUL-004: 情感衰减 - 低强度")
    void testApplyEmotionDecay_LowIntensity() {
        testSoul.withEmotion(EmotionalState.EmotionalTone.ENTHUSIASTIC, 0.2);
        
        boolean decayed = soulEngine.applyEmotionDecay(testSoul);
        
        assertFalse(decayed);
    }

    @Test
    @Order(14)
    @DisplayName("SOUL-004: 情感衰减 - 空灵魂")
    void testApplyEmotionDecay_NullSoul() {
        assertFalse(soulEngine.applyEmotionDecay(null));
    }

    @Test
    @Order(15)
    @DisplayName("SOUL-005: 系统提示生成 - 成功")
    void testGenerateSystemPrompt_Success() {
        String prompt = soulEngine.generateSystemPrompt(testSoul);
        
        assertNotNull(prompt);
        assertTrue(prompt.contains("核心身份"));
    }

    @Test
    @Order(16)
    @DisplayName("SOUL-005: 系统提示生成 - 空灵魂")
    void testGenerateSystemPrompt_NullSoul() {
        String prompt = soulEngine.generateSystemPrompt(null);
        
        assertEquals("", prompt);
    }

    @Test
    @Order(17)
    @DisplayName("SOUL-006: 上下文系统提示生成 - 成功")
    void testGenerateSystemPromptWithContext_Success() {
        String context = "当前上下文信息";
        String prompt = soulEngine.generateSystemPromptWithContext(testSoul, context);
        
        assertNotNull(prompt);
        assertTrue(prompt.contains("核心身份"));
        assertTrue(prompt.contains("当前上下文"));
    }

    @Test
    @Order(18)
    @DisplayName("SOUL-006: 上下文系统提示生成 - 空上下文")
    void testGenerateSystemPromptWithContext_EmptyContext() {
        String prompt = soulEngine.generateSystemPromptWithContext(testSoul, "");
        
        assertNotNull(prompt);
        assertTrue(prompt.contains("核心身份"));
    }

    @Test
    @Order(19)
    @DisplayName("SOUL-006: 上下文系统提示生成 - 空灵魂")
    void testGenerateSystemPromptWithContext_NullSoul() {
        String prompt = soulEngine.generateSystemPromptWithContext(null, "test");
        
        assertEquals("", prompt);
    }

    @Test
    @Order(20)
    @DisplayName("SOUL-008: 记忆印记添加 - 成功")
    void testAddMemory_Success() {
        boolean result = soulEngine.addMemory(testSoul, "测试记忆", "测试影响", 0.8);
        
        assertTrue(result);
        assertEquals(1, testSoul.getMemoryImprints().size());
    }

    @Test
    @Order(21)
    @DisplayName("SOUL-008: 记忆印记添加 - 空灵魂")
    void testAddMemory_NullSoul() {
        boolean result = soulEngine.addMemory(null, "测试记忆", "测试影响", 0.8);
        
        assertFalse(result);
    }

    @Test
    @Order(22)
    @DisplayName("SOUL-009: 行为模式添加 - 成功")
    void testAddPattern_Success() {
        boolean result = soulEngine.addPattern(testSoul, "测试模式", "测试触发", "测试响应");
        
        assertTrue(result);
        assertEquals(1, testSoul.getBehavioralPatterns().size());
    }

    @Test
    @Order(23)
    @DisplayName("SOUL-009: 行为模式添加 - 空灵魂")
    void testAddPattern_NullSoul() {
        boolean result = soulEngine.addPattern(null, "测试模式", "测试触发", "测试响应");
        
        assertFalse(result);
    }

    @Test
    @Order(24)
    @DisplayName("SOUL-010: 人格摘要获取 - 成功")
    void testGetPersonalitySummary_Success() {
        String summary = soulEngine.getPersonalitySummary(testSoul);
        
        assertNotNull(summary);
        assertTrue(summary.contains("灵魂摘要"));
    }

    @Test
    @Order(25)
    @DisplayName("SOUL-010: 人格摘要获取 - 空灵魂")
    void testGetPersonalitySummary_NullSoul() {
        String summary = soulEngine.getPersonalitySummary(null);
        
        assertEquals("未找到指定的灵魂", summary);
    }

    @Test
    @Order(26)
    @DisplayName("SOUL-010: 处理用户输入 - 成功")
    void testProcessInput_Success() {
        Soul soul = Soul.fromPreset(SoulPreset.CLARA);
        String input = "这是一个测试输入";
        
        SoulEngine.ProcessResult result = soulEngine.processInput(input, soul);
        
        assertNotNull(result);
        assertNotNull(result.getTimestamp());
    }

    @Test
    @Order(27)
    @DisplayName("SOUL-010: 处理用户输入 - 空输入")
    void testProcessInput_EmptyInput() {
        Soul soul = Soul.fromPreset(SoulPreset.CLARA);
        
        SoulEngine.ProcessResult result = soulEngine.processInput("", soul);
        
        assertNotNull(result);
        assertFalse(result.hasAutoResponse());
    }

    @Test
    @Order(28)
    @DisplayName("SOUL-010: 处理用户输入 - 空灵魂")
    void testProcessInput_NullSoul() {
        SoulEngine.ProcessResult result = soulEngine.processInput("test", null);
        
        assertNotNull(result);
        assertFalse(result.hasAutoResponse());
    }

    @Test
    @Order(29)
    @DisplayName("SOUL-010: 创建默认人格提示 - 成功")
    void testCreateDefaultPersonalityPrompt_Success() {
        String prompt = soulEngine.createDefaultPersonalityPrompt();
        
        assertNotNull(prompt);
        assertTrue(prompt.contains("核心身份"));
    }

    @Test
    @Order(30)
    @DisplayName("SOUL-010: 从预设创建灵魂 - 成功")
    void testCreateSoulFromPreset_Success() {
        Soul soul = soulEngine.createSoulFromPreset("CLARA");
        
        assertNotNull(soul);
        assertEquals(SoulPreset.CLARA, soul.getPreset());
    }

    @Test
    @Order(31)
    @DisplayName("SOUL-010: 从预设创建灵魂 - 预设不存在")
    void testCreateSoulFromPreset_NotExists() {
        assertThrows(IllegalArgumentException.class, () -> {
            soulEngine.createSoulFromPreset("NON_EXISTENT");
        });
    }

    @Test
    @Order(32)
    @DisplayName("SOUL-010: 获取可用预设 - 成功")
    void testGetAvailablePresets_Success() {
        java.util.List<String> presets = soulEngine.getAvailablePresets();
        
        assertNotNull(presets);
        assertTrue(presets.size() > 0);
    }

    @Test
    @Order(33)
    @DisplayName("SOUL-010: 处理结果 - 自动响应")
    void testProcessResult_AutoResponse() {
        SoulEngine.ProcessResult result = new SoulEngine.ProcessResult();
        result.setAutoResponse("测试响应");
        result.setPatternTriggered(true);
        result.setEmotionChange("情感变化");
        
        assertTrue(result.hasAutoResponse());
        assertEquals("测试响应", result.getAutoResponse());
        assertTrue(result.isPatternTriggered());
        assertEquals("情感变化", result.getEmotionChange());
        assertNotNull(result.getTimestamp());
    }
}
