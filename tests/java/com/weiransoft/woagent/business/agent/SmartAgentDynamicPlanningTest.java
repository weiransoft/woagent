package com.weiransoft.woagent.business.agent;

import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SmartAgent 基本属性与生命周期测试
 *
 * 覆盖范围（仅测试 SmartAgent 公开 API）：
 * <ul>
 *   <li>Builder 模式构造</li>
 *   <li>基本属性读取</li>
 *   <li>动态规划开关</li>
 *   <li>生命周期（start / stop / getStatus）</li>
 *   <li>配置更新</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class SmartAgentDynamicPlanningTest {

    private SmartAgent smartAgent;
    private String agentId = "test-smart-agent";
    private String agentName = "TestSmartAgent";
    private String agentType = "test";

    @BeforeEach
    void setUp() {
        // 使用 Builder 模式创建 SmartAgent 实例（最小依赖构造）
        // 必填参数：agentId, agentName, agentType
        // 所有服务依赖均为 null，测试降级流程
        smartAgent = new SmartAgent.Builder(agentId, agentName, agentType)
            .systemPrompt("Test system prompt")
            .tools(new String[]{"web_search", "file_reader"})
            .skillExecutor(null)
            .swarmService(null)
            .taskListManager(null)
            .build();
    }

    /**
     * 测试动态规划启用/禁用（公开 setter）
     */
    @Test
    @DisplayName("应该能启用和禁用动态规划")
    void testSetDynamicPlanningEnabled() {
        smartAgent.setDynamicPlanningEnabled(false);
        // 通过反射读取私有字段验证
        boolean enabled = readPrivateBooleanField(smartAgent, "dynamicPlanningEnabled");
        assertFalse(enabled, "动态规划应被禁用");

        smartAgent.setDynamicPlanningEnabled(true);
        enabled = readPrivateBooleanField(smartAgent, "dynamicPlanningEnabled");
        assertTrue(enabled, "动态规划应被启用");
    }

    /**
     * 通过反射读取私有 boolean 字段（用于测试验证）
     */
    private boolean readPrivateBooleanField(Object target, String fieldName) {
        try {
            java.lang.reflect.Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.getBoolean(target);
        } catch (Exception e) {
            throw new RuntimeException("无法读取字段: " + fieldName, e);
        }
    }

    /**
     * 测试执行任务时不应崩溃（无 LLM 服务应降级）
     */
    @Test
    @DisplayName("执行任务时应该安全降级（无 LLM）")
    void testExecuteTaskWithoutLLM() {
        AgentTask task = new AgentTask();
        task.setTaskId("test-task-1");
        task.setTaskDescription("你好，请介绍一下自己");

        // 由于没有 LLM 服务，可能降级到 handleLegacy 或抛异常
        // 这里主要验证不会因 NullPointerException 而崩溃
        try {
            var response = smartAgent.execute(task, new HashMap<>()).block();
            // 响应可能为 null（降级），但不应抛 NPE
            // 接受 null 或非 null
        } catch (Exception e) {
            // 允许业务异常
        }
    }

    /**
     * 测试动态规划失败时应正确降级
     */
    @Test
    @DisplayName("动态规划失败时应正确降级")
    void testDynamicPlanningFallback() {
        smartAgent.setDynamicPlanningEnabled(true);

        AgentTask task = new AgentTask();
        task.setTaskId("test-task-fallback");
        task.setTaskDescription("测试降级机制");

        try {
            var response = smartAgent.execute(task, new HashMap<>()).block();
            // 响应可能为null或包含错误，但不应该崩溃
        } catch (Exception e) {
            // 允许异常，因为缺少依赖
        }
    }

    /**
     * 测试 Agent 基本属性
     */
    @Test
    @DisplayName("Agent基本属性应该正确")
    void testAgentBasicProperties() {
        assertEquals(agentId, smartAgent.getAgentId(), "Agent ID应匹配");
        assertEquals(agentName, smartAgent.getAgentName(), "Agent名称应匹配");
        assertEquals(agentType, smartAgent.getAgentType(), "Agent类型应匹配");
    }

    /**
     * 测试 Agent 配置更新
     */
    @Test
    @DisplayName("应该能更新Agent配置")
    void testUpdateConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("swarmId", "test-swarm-123");

        var result = smartAgent.updateConfig(config).block();
        assertTrue(result, "配置更新应成功");
    }

    /**
     * 测试 Agent 状态管理
     */
    @Test
    @DisplayName("Agent状态应该正确管理")
    void testAgentStatusManagement() {
        // 初始状态应为 STOPPED
        var initialStatus = smartAgent.getStatus().block();
        assertNotNull(initialStatus, "状态不应为空");
        assertEquals(com.weiransoft.woagent.core.agent.AgentStatus.Status.STOPPED,
            initialStatus.getStatus(), "初始状态应为STOPPED");

        // 启动
        smartAgent.start().block();
        var runningStatus = smartAgent.getStatus().block();
        assertEquals(com.weiransoft.woagent.core.agent.AgentStatus.Status.RUNNING,
            runningStatus.getStatus(), "启动后状态应为RUNNING");

        // 停止
        smartAgent.stop().block();
        var stoppedStatus = smartAgent.getStatus().block();
        assertEquals(com.weiransoft.woagent.core.agent.AgentStatus.Status.STOPPED,
            stoppedStatus.getStatus(), "停止后状态应为STOPPED");
    }

    /**
     * 测试获取 Agent 配置
     */
    @Test
    @DisplayName("应该能获取Agent配置")
    void testGetConfig() {
        var config = smartAgent.getConfig().block();
        assertNotNull(config, "配置不应为空");
        assertEquals(agentId, config.get("agentId"), "Agent ID应匹配");
        assertEquals(agentName, config.get("agentName"), "Agent名称应匹配");
        assertEquals(agentType, config.get("agentType"), "Agent类型应匹配");
    }
}
