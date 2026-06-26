package com.weiransoft.woagent.business.cybernetics.loop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环 CyberneticsLoopConfig 单元测试
 *
 * 覆盖：
 * 1. 默认值（disabled, observe, standard）
 * 2. 7 个阶段默认启用
 * 3. isPhaseEnabled 联动
 * 4. isTuningAllowed 模式联动
 * 5. requiresHumanApproval 联动
 * 6. 嵌套配置类的默认值
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class CyberneticsLoopConfigTest {

    private CyberneticsLoopConfig config;

    @BeforeEach
    void setUp() {
        config = new CyberneticsLoopConfig();
    }

    @Test
    @DisplayName("默认值正确")
    void testDefaults() {
        assertFalse(config.isEnabled(), "默认禁用");
        assertEquals("observe", config.getMode());
        assertEquals("standard", config.getSafetyTier());
        assertEquals(3, config.getValidators().size());
    }

    @Test
    @DisplayName("7 个阶段默认启用")
    void testDefaultHooks() {
        Map<String, Boolean> hooks = config.getHooks();
        assertEquals(7, hooks.size());
        for (HookPhase phase : HookPhase.values()) {
            assertTrue(hooks.containsKey(phase.getCode()), "缺少 phase 配置: " + phase);
            assertTrue(hooks.get(phase.getCode()), phase + " 应默认启用");
        }
    }

    @Test
    @DisplayName("isPhaseEnabled - 关闭总开关后所有阶段禁用")
    void testPhaseEnabledRequiresMasterSwitch() {
        config.setEnabled(false);
        for (HookPhase phase : HookPhase.values()) {
            assertFalse(config.isPhaseEnabled(phase),
                    "总开关关闭时所有 phase 都应禁用: " + phase);
        }
    }

    @Test
    @DisplayName("isPhaseEnabled - 单个 phase 禁用")
    void testPhaseEnabledSinglePhase() {
        config.setEnabled(true);
        config.getHooks().put(HookPhase.PRE_TASK.getCode(), false);
        assertFalse(config.isPhaseEnabled(HookPhase.PRE_TASK));
        assertTrue(config.isPhaseEnabled(HookPhase.PRE_DECISION));
    }

    @Test
    @DisplayName("isPhaseEnabled - 未配置的 phase 默认启用")
    void testPhaseEnabledUnknownPhase() {
        config.setEnabled(true);
        config.getHooks().remove("pre_task");
        assertTrue(config.isPhaseEnabled(HookPhase.PRE_TASK),
                "未配置的 phase 应默认为启用");
    }

    @Test
    @DisplayName("isTuningAllowed - 模式联动")
    void testTuningAllowed() {
        config.setMode("observe");
        assertFalse(config.isTuningAllowed());
        config.setMode("active");
        assertTrue(config.isTuningAllowed());
        config.setMode("autonomous");
        assertTrue(config.isTuningAllowed());
        config.setMode("OBSERVE"); // 大小写不敏感
        assertFalse(config.isTuningAllowed());
    }

    @Test
    @DisplayName("requiresHumanApproval - 仅 autonomous 模式需要")
    void testRequiresHumanApproval() {
        config.setMode("observe");
        config.getParameterTuning().setRequireHumanApproval(true);
        assertFalse(config.requiresHumanApproval());

        config.setMode("autonomous");
        assertTrue(config.requiresHumanApproval());

        config.setMode("autonomous");
        config.getParameterTuning().setRequireHumanApproval(false);
        assertFalse(config.requiresHumanApproval());
    }

    @Test
    @DisplayName("FeedbackLoop 默认值")
    void testFeedbackLoopDefaults() {
        CyberneticsLoopConfig.FeedbackLoop fl = config.getFeedbackLoop();
        assertTrue(fl.isEnabled());
        assertEquals(3, fl.getDefaultMaxIterations());
        assertEquals(80.0, fl.getDefaultQualityThreshold());
        assertEquals(2, fl.getConsecutiveNoImprovementThreshold());
    }

    @Test
    @DisplayName("Checkpoint 默认值")
    void testCheckpointDefaults() {
        CyberneticsLoopConfig.Checkpoint cp = config.getCheckpoint();
        assertTrue(cp.isEnabled());
        assertEquals(100, cp.getMaxHistory());
        assertTrue(cp.isAdaptiveHeartbeat());
    }

    @Test
    @DisplayName("ExperiencePool 默认值")
    void testExperiencePoolDefaults() {
        CyberneticsLoopConfig.ExperiencePool ep = config.getExperiencePool();
        assertTrue(ep.isEnabled());
        assertEquals(10000, ep.getMaxSize());
        assertEquals(90, ep.getRetentionDays());
        assertEquals(0.7, ep.getSimilarityThreshold());
    }

    @Test
    @DisplayName("PromptEvolution 默认值")
    void testPromptEvolutionDefaults() {
        CyberneticsLoopConfig.PromptEvolution pe = config.getPromptEvolution();
        assertFalse(pe.isEnabled());
        assertEquals(0.5, pe.getAbTestTrafficRatio());
        assertEquals(0.7, pe.getDriftThreshold());
        assertEquals(3, pe.getMaxExemplars());
    }

    @Test
    @DisplayName("ParameterTuning 默认值")
    void testParameterTuningDefaults() {
        CyberneticsLoopConfig.ParameterTuning pt = config.getParameterTuning();
        assertFalse(pt.isEnabled());
        assertEquals(0.1, pt.getMaxTemperatureDelta());
        assertEquals(512, pt.getMaxTokensDelta());
        assertTrue(pt.isRequireHumanApproval());
    }

    @Test
    @DisplayName("setter 全部可写")
    void testSetters() {
        config.setEnabled(true);
        config.setMode("active");
        config.setSafetyTier("strict");
        config.setValidators(java.util.Arrays.asList("a", "b"));
        config.setFeedbackLoop(new CyberneticsLoopConfig.FeedbackLoop());
        config.setCheckpoint(new CyberneticsLoopConfig.Checkpoint());
        config.setExperiencePool(new CyberneticsLoopConfig.ExperiencePool());
        config.setPromptEvolution(new CyberneticsLoopConfig.PromptEvolution());
        config.setParameterTuning(new CyberneticsLoopConfig.ParameterTuning());
        config.setHooks(new HashMap<>());

        assertTrue(config.isEnabled());
        assertEquals("active", config.getMode());
        assertEquals("strict", config.getSafetyTier());
        assertEquals(2, config.getValidators().size());
    }

    @Test
    @DisplayName("toString 不抛异常")
    void testToString() {
        String s = config.toString();
        assertNotNull(s);
        assertTrue(s.contains("CyberneticsLoopConfig"));
        assertTrue(s.contains("mode='observe'"));
    }
}
