package com.weiransoft.woagent.business.swarm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SubagentContext 单元测试
 *
 * 测试子代理上下文的功能：
 * - 上下文构建
 * - System Prompt 合成
 * - 完整性检查
 *
 * @author Test
 * @since 2026-03-29
 */
class SubagentContextTest {

    @Test
    @DisplayName("测试 Builder 模式创建上下文")
    void testBuilderPattern() {
        Map<String, Object> sharedContext = new HashMap<>();
        sharedContext.put("teamName", "测试团队");

        SubagentContext context = SubagentContext.builder()
            .agentName("testAgent")
            .task("测试任务")
            .parentAgentId("parent-123")
            .swarmId("swarm-456")
            .rolePrompt("你是一个测试代理")
            .teamBackground("## 团队信息\n测试团队")
            .taskDirective("## 任务\n执行测试")
            .outputFormat("## 输出\nJSON格式")
            .sharedContext(sharedContext)
            .build();

        assertEquals("testAgent", context.getAgentName());
        assertEquals("测试任务", context.getTask());
        assertEquals("parent-123", context.getParentAgentId());
        assertEquals("swarm-456", context.getSwarmId());
        assertNotNull(context.getSharedContext());
        assertEquals("测试团队", context.getSharedContext().get("teamName"));
    }

    @Test
    @DisplayName("测试 synthesizeSystemPrompt 方法")
    void testSynthesizeSystemPrompt() {
        SubagentContext context = SubagentContext.builder()
            .agentName("coder")
            .rolePrompt("你是一个专业开发者")
            .teamBackground("团队成员：你、测试员")
            .taskDirective("实现登录功能")
            .outputFormat("使用 JSON 输出")
            .build();

        String prompt = context.synthesizeSystemPrompt();

        assertNotNull(prompt, "System Prompt 不应为空");
        assertTrue(prompt.contains("专业开发者"), "应包含角色模板");
        assertTrue(prompt.contains("团队成员"), "应包含团队背景");
        assertTrue(prompt.contains("登录功能"), "应包含任务指令");
        assertTrue(prompt.contains("JSON"), "应包含输出格式");
    }

    @Test
    @DisplayName("测试 synthesizeSystemPrompt 处理空值")
    void testSynthesizeSystemPromptWithNulls() {
        SubagentContext context = new SubagentContext();
        context.setAgentName("test");

        String prompt = context.synthesizeSystemPrompt();

        // 验证空值不会导致异常
        assertNotNull(prompt, "System Prompt 不应为空");
    }

    @Test
    @DisplayName("测试 buildSimplePrompt 方法")
    void testBuildSimplePrompt() {
        SubagentContext context = new SubagentContext();
        context.setAgentName("simpleAgent");
        context.setTask("简单任务");

        String prompt = context.buildSimplePrompt();

        assertNotNull(prompt, "Simple Prompt 不应为空");
        assertTrue(prompt.contains("simpleAgent"), "应包含代理名称");
        assertTrue(prompt.contains("简单任务"), "应包含任务描述");
    }

    @Test
    @DisplayName("测试 isComplete 方法")
    void testIsComplete() {
        // 不完整上下文
        SubagentContext incomplete = new SubagentContext();
        incomplete.setAgentName("agent");
        assertFalse(incomplete.isComplete(), "缺少 task 应不完整");

        incomplete.setTask("task");
        assertFalse(incomplete.isComplete(), "缺少 rolePrompt 应不完整");

        incomplete.setRolePrompt("role");
        assertTrue(incomplete.isComplete(), "具备必需字段应完整");
    }

    @Test
    @DisplayName("测试全参数构造函数")
    void testFullConstructor() {
        Map<String, Object> sharedContext = new HashMap<>();
        sharedContext.put("key", "value");

        SubagentContext context = new SubagentContext(
            "agent1",
            "任务描述",
            "parent1",
            "swarm1",
            "角色模板",
            "团队背景",
            "任务指令",
            "输出格式",
            sharedContext
        );

        assertEquals("agent1", context.getAgentName());
        assertEquals("任务描述", context.getTask());
        assertEquals("parent1", context.getParentAgentId());
        assertEquals("swarm1", context.getSwarmId());
        assertEquals("角色模板", context.getRolePrompt());
        assertEquals("团队背景", context.getTeamBackground());
        assertEquals("任务指令", context.getTaskDirective());
        assertEquals("输出格式", context.getOutputFormat());
        assertEquals("value", context.getSharedContext().get("key"));
    }

    @Test
    @DisplayName("测试 toString 方法")
    void testToString() {
        SubagentContext context = SubagentContext.builder()
            .agentName("test")
            .task("短任务")
            .build();

        String str = context.toString();

        assertNotNull(str, "toString 不应返回空");
        assertTrue(str.contains("test"), "应包含 agentName");
        assertTrue(str.contains("短任务"), "应包含任务描述");
        assertTrue(str.contains("SubagentContext"), "应包含类名");
    }
}