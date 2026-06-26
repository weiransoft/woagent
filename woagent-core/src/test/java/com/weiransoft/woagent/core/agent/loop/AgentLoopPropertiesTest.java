package com.weiransoft.woagent.core.agent.loop;

import com.weiransoft.woagent.core.agent.loop.config.AgentLoopProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AgentLoopProperties 单元测试
 *
 * 测试Agent Loop配置属性的功能：
 * 1. 配置默认值
 * 2. 配置设置和获取
 * 3. 灰度发布配置
 * 4. 配置验证
 *
 * @author woagent
 * @since 2026-04-11
 */
@DisplayName("AgentLoopProperties 单元测试")
class AgentLoopPropertiesTest {

    // ==================== 默认值测试 ====================

    @Test
    @DisplayName("默认值正确设置")
    void testDefaultValues() {
        AgentLoopProperties properties = new AgentLoopProperties();

        assertEquals("mixed", properties.getEngineMode());
        assertEquals(50, properties.getMaxIterations());
        assertEquals(30, properties.getToolTimeoutSeconds());
        assertTrue(properties.isEnableCompression());
        assertEquals(20, properties.getCompressionThreshold());
        assertEquals(100, properties.getMaxHistorySize());
    }

    // ==================== 配置设置测试 ====================

    @Test
    @DisplayName("设置引擎模式")
    void testSetEngineMode() {
        AgentLoopProperties properties = new AgentLoopProperties();

        properties.setEngineMode("implicit");
        assertEquals("implicit", properties.getEngineMode());

        properties.setEngineMode("legacy");
        assertEquals("legacy", properties.getEngineMode());

        properties.setEngineMode("mixed");
        assertEquals("mixed", properties.getEngineMode());
    }

    @Test
    @DisplayName("设置最大迭代次数")
    void testSetMaxIterations() {
        AgentLoopProperties properties = new AgentLoopProperties();

        properties.setMaxIterations(100);
        assertEquals(100, properties.getMaxIterations());

        properties.setMaxIterations(0);
        assertEquals(0, properties.getMaxIterations());

        properties.setMaxIterations(-1);
        assertEquals(-1, properties.getMaxIterations());
    }

    @Test
    @DisplayName("设置工具超时时间")
    void testSetToolTimeoutSeconds() {
        AgentLoopProperties properties = new AgentLoopProperties();

        properties.setToolTimeoutSeconds(60);
        assertEquals(60, properties.getToolTimeoutSeconds());

        properties.setToolTimeoutSeconds(0);
        assertEquals(0, properties.getToolTimeoutSeconds());
    }

    @Test
    @DisplayName("设置消息压缩配置")
    void testSetCompressionConfig() {
        AgentLoopProperties properties = new AgentLoopProperties();

        properties.setEnableCompression(false);
        assertFalse(properties.isEnableCompression());

        properties.setCompressionThreshold(30);
        assertEquals(30, properties.getCompressionThreshold());
    }

    @Test
    @DisplayName("设置最大历史大小")
    void testSetMaxHistorySize() {
        AgentLoopProperties properties = new AgentLoopProperties();

        properties.setMaxHistorySize(200);
        assertEquals(200, properties.getMaxHistorySize());
    }

    // ==================== 灰度发布配置测试 ====================

    @Test
    @DisplayName("灰度发布配置默认值")
    void testRolloutConfigDefaults() {
        AgentLoopProperties properties = new AgentLoopProperties();

        AgentLoopProperties.RolloutConfig rollout = properties.getRollout();
        assertNotNull(rollout);
        assertEquals(0.1, rollout.getImplicitPercentage());
        assertNotNull(rollout.getRolloutSessions());
        assertTrue(rollout.getRolloutSessions().isEmpty());
    }

    @Test
    @DisplayName("设置灰度流量比例")
    void testSetImplicitPercentage() {
        AgentLoopProperties properties = new AgentLoopProperties();

        AgentLoopProperties.RolloutConfig rollout = properties.getRollout();

        rollout.setImplicitPercentage(0.5);
        assertEquals(0.5, rollout.getImplicitPercentage());

        rollout.setImplicitPercentage(1.0);
        assertEquals(1.0, rollout.getImplicitPercentage());

        rollout.setImplicitPercentage(0.0);
        assertEquals(0.0, rollout.getImplicitPercentage());
    }

    @Test
    @DisplayName("设置灰度会话列表")
    void testSetRolloutSessions() {
        AgentLoopProperties properties = new AgentLoopProperties();

        AgentLoopProperties.RolloutConfig rollout = properties.getRollout();

        List<String> sessions = new ArrayList<>();
        sessions.add("session-1");
        sessions.add("session-2");
        rollout.setRolloutSessions(sessions);

        assertEquals(2, rollout.getRolloutSessions().size());
        assertTrue(rollout.getRolloutSessions().contains("session-1"));
        assertTrue(rollout.getRolloutSessions().contains("session-2"));
    }

    @Test
    @DisplayName("灰度会话列表操作")
    void testRolloutSessionsOperations() {
        AgentLoopProperties properties = new AgentLoopProperties();
        AgentLoopProperties.RolloutConfig rollout = properties.getRollout();

        rollout.getRolloutSessions().add("test-session");

        assertEquals(1, rollout.getRolloutSessions().size());
        assertTrue(rollout.getRolloutSessions().contains("test-session"));
    }

    // ==================== 配置验证测试 ====================

    @Test
    @DisplayName("引擎模式有效性")
    void testEngineModeValidation() {
        AgentLoopProperties properties = new AgentLoopProperties();

        assertEquals("mixed", properties.getEngineMode());

        properties.setEngineMode("IMPLICIT");
        assertEquals("IMPLICIT", properties.getEngineMode());
    }

    @Test
    @DisplayName("负数迭代次数处理")
    void testNegativeMaxIterations() {
        AgentLoopProperties properties = new AgentLoopProperties();

        properties.setMaxIterations(-5);
        assertEquals(-5, properties.getMaxIterations());
    }

    // ==================== AgentLoopType测试 ====================

    @Test
    @DisplayName("AgentLoopType枚举值转换")
    void testAgentLoopTypeFromValue() {
        assertEquals(AgentLoopType.LEGACY, AgentLoopType.fromValue("legacy"));
        assertEquals(AgentLoopType.IMPLICIT, AgentLoopType.fromValue("implicit"));
        assertEquals(AgentLoopType.MIXED, AgentLoopType.fromValue("mixed"));
        assertEquals(AgentLoopType.LEGACY, AgentLoopType.fromValue("unknown"));
        assertEquals(AgentLoopType.LEGACY, AgentLoopType.fromValue(null));
    }

    @Test
    @DisplayName("AgentLoopType值获取")
    void testAgentLoopTypeValues() {
        assertEquals("legacy", AgentLoopType.LEGACY.getValue());
        assertEquals("implicit", AgentLoopType.IMPLICIT.getValue());
        assertEquals("mixed", AgentLoopType.MIXED.getValue());
    }

    @Test
    @DisplayName("AgentLoopType描述获取")
    void testAgentLoopTypeDescriptions() {
        assertNotNull(AgentLoopType.LEGACY.getDescription());
        assertNotNull(AgentLoopType.IMPLICIT.getDescription());
        assertNotNull(AgentLoopType.MIXED.getDescription());
        assertTrue(AgentLoopType.LEGACY.getDescription().contains("传统"));
        assertTrue(AgentLoopType.IMPLICIT.getDescription().contains("隐式"));
        assertTrue(AgentLoopType.MIXED.getDescription().contains("混合"));
    }

    @Test
    @DisplayName("AgentLoopType类型检查方法")
    void testAgentLoopTypeCheckMethods() {
        assertTrue(AgentLoopType.LEGACY.isLegacy());
        assertFalse(AgentLoopType.LEGACY.isImplicit());
        assertFalse(AgentLoopType.LEGACY.isMixed());

        assertTrue(AgentLoopType.IMPLICIT.isImplicit());
        assertFalse(AgentLoopType.IMPLICIT.isLegacy());
        assertFalse(AgentLoopType.IMPLICIT.isMixed());

        assertTrue(AgentLoopType.MIXED.isMixed());
        assertFalse(AgentLoopType.MIXED.isLegacy());
        assertFalse(AgentLoopType.MIXED.isImplicit());
    }

    @Test
    @DisplayName("AgentLoopType toString")
    void testAgentLoopTypeToString() {
        String str = AgentLoopType.LEGACY.toString();
        assertNotNull(str);
        assertTrue(str.contains("legacy"));
    }
}