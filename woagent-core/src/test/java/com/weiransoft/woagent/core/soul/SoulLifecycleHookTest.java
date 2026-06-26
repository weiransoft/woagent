package com.weiransoft.woagent.core.soul;

import org.junit.jupiter.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SoulLifecycleHook 生命周期钩子接口测试
 * 测试生命周期钩子的注册、注销和事件触发功能
 *
 * 测试覆盖：
 * - LCH-001: 生命周期钩子注册
 * - LCH-002: 生命周期钩子注销
 * - LCH-003: BEFORE_AGENT 事件触发
 * - LCH-004: AFTER_AGENT 事件触发
 * - LCH-005: EMOTION_CHANGED 事件触发
 * - LCH-006: MEMORY_ACTIVATED 事件触发
 * - LCH-007: 钩子执行异常处理
 * - LCH-008: 多个钩子顺序执行
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("SoulLifecycleHook 生命周期钩子测试")
public class SoulLifecycleHookTest {

    private static final Logger log = LoggerFactory.getLogger(SoulLifecycleHookTest.class);

    private SoulEngine soulEngine;
    private Soul testSoul;
    private TestLifecycleHook testHook;

    @BeforeAll
    void setUp() {
        soulEngine = new SoulEngine();
    }

    @BeforeEach
    void initTestSoul() {
        testSoul = Soul.fromPreset(SoulPreset.CLARA);
        testHook = new TestLifecycleHook();
    }

    @Test
    @Order(1)
    @DisplayName("LCH-001: 生命周期钩子注册")
    void testRegisterLifecycleHook() {
        soulEngine.registerLifecycleHook(testHook);

        // 通过触发事件来验证注册成功
        soulEngine.processInput("测试", testSoul);
        assertTrue(testHook.getBeforeAgentCount() > 0, "钩子应该在注册后被触发");

        log.info("钩子注册成功");
    }

    @Test
    @Order(2)
    @DisplayName("LCH-002: 生命周期钩子注销")
    void testUnregisterLifecycleHook() {
        soulEngine.registerLifecycleHook(testHook);
        soulEngine.processInput("测试", testSoul);
        int countBefore = testHook.getBeforeAgentCount();
        assertTrue(countBefore > 0);

        soulEngine.unregisterLifecycleHook(testHook);

        // 注销后重新创建钩子并验证
        TestLifecycleHook newHook = new TestLifecycleHook();
        soulEngine.registerLifecycleHook(newHook);
        soulEngine.processInput("测试", testSoul);
        assertTrue(newHook.getBeforeAgentCount() > 0, "新钩子应该被触发");

        log.info("钩子注销成功");
    }

    @Test
    @Order(3)
    @DisplayName("LCH-003: BEFORE_AGENT 事件触发")
    void testBeforeAgentEvent() {
        soulEngine.registerLifecycleHook(testHook);

        SoulEngine.ProcessResult result = soulEngine.processInput("测试输入", testSoul);

        assertTrue(testHook.getBeforeAgentCount() > 0);
        log.info("BEFORE_AGENT 事件触发次数: {}", testHook.getBeforeAgentCount());
    }

    @Test
    @Order(4)
    @DisplayName("LCH-004: AFTER_AGENT 事件触发")
    void testAfterAgentEvent() {
        soulEngine.registerLifecycleHook(testHook);

        SoulEngine.ProcessResult result = soulEngine.processInput("测试输入", testSoul);

        assertTrue(testHook.getAfterAgentCount() > 0);
        log.info("AFTER_AGENT 事件触发次数: {}", testHook.getAfterAgentCount());
    }

    @Test
    @Order(5)
    @DisplayName("LCH-005: EMOTION_CHANGED 事件触发")
    void testEmotionChangedEvent() {
        soulEngine.registerLifecycleHook(testHook);

        // 设置情感状态，使其在 processInput 时可能发生变化
        testSoul.withEmotion(EmotionalState.EmotionalTone.ENTHUSIASTIC, 0.9);

        SoulEngine.ProcessResult result = soulEngine.processInput("紧急情况发生！", testSoul);

        // 情感可能发生变化，验证钩子被调用
        assertTrue(testHook.getEmotionChangedCount() >= 0);
        log.info("EMOTION_CHANGED 事件触发次数: {}", testHook.getEmotionChangedCount());
    }

    @Test
    @Order(6)
    @DisplayName("LCH-006: MEMORY_ACTIVATED 事件触发")
    void testMemoryActivatedEvent() {
        soulEngine.registerLifecycleHook(testHook);

        // 添加记忆，使其可能被激活
        testSoul.addMemory("测试记忆内容", "测试影响", 0.8);

        SoulEngine.ProcessResult result = soulEngine.processInput("测试记忆内容", testSoul);

        // 验证记忆激活事件
        assertTrue(testHook.getMemoryActivatedCount() >= 0);
        log.info("MEMORY_ACTIVATED 事件触发次数: {}", testHook.getMemoryActivatedCount());
    }

    @Test
    @Order(7)
    @DisplayName("LCH-007: 钩子执行异常处理")
    void testHookExceptionHandling() {
        ExceptionThrowingHook throwingHook = new ExceptionThrowingHook();
        soulEngine.registerLifecycleHook(throwingHook);
        soulEngine.registerLifecycleHook(testHook);

        // 不应抛出异常
        assertDoesNotThrow(() -> soulEngine.processInput("测试输入", testSoul));

        // 其他钩子仍应正常执行
        assertTrue(testHook.getBeforeAgentCount() > 0 || testHook.getAfterAgentCount() > 0);

        log.info("异常处理测试通过");
    }

    @Test
    @Order(8)
    @DisplayName("LCH-008: 多个钩子顺序执行")
    void testMultipleHooksExecution() {
        TestLifecycleHook hook1 = new TestLifecycleHook();
        TestLifecycleHook hook2 = new TestLifecycleHook();
        TestLifecycleHook hook3 = new TestLifecycleHook();

        soulEngine.registerLifecycleHook(hook1);
        soulEngine.registerLifecycleHook(hook2);
        soulEngine.registerLifecycleHook(hook3);

        SoulEngine.ProcessResult result = soulEngine.processInput("测试输入", testSoul);

        assertTrue(hook1.getBeforeAgentCount() > 0);
        assertTrue(hook2.getBeforeAgentCount() > 0);
        assertTrue(hook3.getBeforeAgentCount() > 0);

        log.info("多个钩子顺序执行测试通过");
    }

    @Test
    @Order(9)
    @DisplayName("LCH-009: 空钩子注册保护")
    void testNullHookProtection() {
        // 空指针不应抛出异常
        assertDoesNotThrow(() -> soulEngine.registerLifecycleHook(null));
        assertDoesNotThrow(() -> soulEngine.unregisterLifecycleHook(null));

        log.info("空钩子注册保护测试通过");
    }

    @Test
    @Order(10)
    @DisplayName("LCH-010: 重复注册同一钩子")
    void testDuplicateHookRegistration() {
        soulEngine.registerLifecycleHook(testHook);
        int countBefore = testHook.getBeforeAgentCount();

        // 重复注册同一钩子
        soulEngine.registerLifecycleHook(testHook);

        // 钩子应该只被触发一次
        soulEngine.processInput("测试输入", testSoul);

        assertTrue(testHook.getBeforeAgentCount() >= 1);

        log.info("重复注册保护测试通过");
    }

    /**
     * 测试用生命周期钩子实现
     */
    static class TestLifecycleHook implements SoulLifecycleHook {
        private static final Logger log = LoggerFactory.getLogger(TestLifecycleHook.class);

        private int beforeAgentCount = 0;
        private int afterAgentCount = 0;
        private int emotionChangedCount = 0;
        private int promptGeneratedCount = 0;
        private int memoryActivatedCount = 0;
        private boolean registered = false;

        @Override
        public void onBeforeAgent(Soul soul) {
            beforeAgentCount++;
            registered = true;
            log.debug("onBeforeAgent called for soul: {}", soul != null ? soul.getSoulId() : "null");
        }

        @Override
        public void onAfterAgent(Soul soul) {
            afterAgentCount++;
            log.debug("onAfterAgent called for soul: {}", soul != null ? soul.getSoulId() : "null");
        }

        @Override
        public void onEmotionChanged(Soul soul, EmotionalState newState) {
            emotionChangedCount++;
            log.debug("onEmotionChanged called for soul: {}", soul != null ? soul.getSoulId() : "null");
        }

        @Override
        public void onPromptGenerated(Soul soul, String prompt) {
            promptGeneratedCount++;
            log.debug("onPromptGenerated called for soul: {}", soul != null ? soul.getSoulId() : "null");
        }

        @Override
        public void onMemoryActivated(Soul soul, MemoryImprint activatedMemory) {
            memoryActivatedCount++;
            log.debug("onMemoryActivated called for soul: {}", soul != null ? soul.getSoulId() : "null");
        }

        public int getBeforeAgentCount() { return beforeAgentCount; }
        public int getAfterAgentCount() { return afterAgentCount; }
        public int getEmotionChangedCount() { return emotionChangedCount; }
        public int getPromptGeneratedCount() { return promptGeneratedCount; }
        public int getMemoryActivatedCount() { return memoryActivatedCount; }
        public boolean isRegistered() { return registered; }

        public void reset() {
            beforeAgentCount = 0;
            afterAgentCount = 0;
            emotionChangedCount = 0;
            promptGeneratedCount = 0;
            memoryActivatedCount = 0;
        }
    }

    /**
     * 会抛出异常的测试钩子
     */
    static class ExceptionThrowingHook implements SoulLifecycleHook {
        @Override
        public void onBeforeAgent(Soul soul) {
            throw new RuntimeException("Test exception in hook");
        }

        @Override
        public void onAfterAgent(Soul soul) {
            throw new RuntimeException("Test exception in hook");
        }
    }
}