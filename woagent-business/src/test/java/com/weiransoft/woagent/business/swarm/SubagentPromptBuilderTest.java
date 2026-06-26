package com.weiransoft.woagent.business.swarm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SubagentPromptBuilder 单元测试
 *
 * 测试子代理 Prompt 构建器的功能：
 * - 角色模板获取
 * - 团队背景构建
 * - 任务指令构建
 * - 完整上下文构建
 *
 * @author Test
 * @since 2026-03-29
 */
class SubagentPromptBuilderTest {

    private SubagentPromptBuilder builder;

    @BeforeEach
    void setUp() {
        builder = new SubagentPromptBuilder();
    }

    @Test
    @DisplayName("测试构建完整子代理上下文")
    void testBuildCompleteSubagentContext() {
        Map<String, Object> sharedContext = new HashMap<>();
        sharedContext.put("teamName", "测试团队");
        sharedContext.put("teamDescription", "一个测试用的团队");

        SubagentContext context = builder.buildSubagentContext(
            "developer",
            "实现登录功能",
            "parent-123",
            "swarm-456",
            sharedContext
        );

        assertNotNull(context, "上下文不应为空");
        assertEquals("developer", context.getAgentName());
        assertEquals("实现登录功能", context.getTask());
        assertEquals("parent-123", context.getParentAgentId());
        assertEquals("swarm-456", context.getSwarmId());
    }

    @Test
    @DisplayName("测试开发者角色模板")
    void testDeveloperRoleTemplate() {
        SubagentContext context = builder.buildSubagentContext(
            "developer", "任务", null, null, null);

        assertNotNull(context.getRolePrompt(), "角色模板不应为空");
        assertTrue(context.getRolePrompt().contains("开发者") ||
                   context.getRolePrompt().contains("开发"),
            "应包含开发者角色信息");
    }

    @Test
    @DisplayName("测试协调者角色模板")
    void testCoordinatorRoleTemplate() {
        SubagentContext context = builder.buildSubagentContext(
            "coordinator", "任务", null, null, null);

        assertNotNull(context.getRolePrompt(), "角色模板不应为空");
        assertTrue(context.getRolePrompt().contains("协调") ||
                   context.getRolePrompt().contains("协调者"),
            "应包含协调者角色信息");
    }

    @Test
    @DisplayName("测试未知角色使用默认模板")
    void testUnknownRoleUsesDefault() {
        SubagentContext context = builder.buildSubagentContext(
            "unknownRole", "任务", null, null, null);

        assertNotNull(context.getRolePrompt(), "默认模板不应为空");
        assertTrue(context.getRolePrompt().contains("智能助手") ||
                   context.getRolePrompt().contains("助手"),
            "应使用默认助手模板");
    }

    @Test
    @DisplayName("测试 null agentType 使用默认模板")
    void testNullAgentTypeUsesDefault() {
        SubagentContext context = builder.buildSubagentContext(
            null, "任务", null, null, null);

        assertNotNull(context.getRolePrompt(), "默认模板不应为空");
    }

    @Test
    @DisplayName("测试团队背景构建 - 带团队信息")
    void testTeamBackgroundWithTeamInfo() {
        Map<String, Object> sharedContext = new HashMap<>();
        sharedContext.put("teamName", "测试团队");
        sharedContext.put("teamDescription", "一个测试用的团队");

        Map<String, String> agents = new HashMap<>();
        agents.put("agent1", "开发者");
        agents.put("agent2", "测试员");
        sharedContext.put("agents", agents);

        SubagentContext context = builder.buildSubagentContext(
            "developer", "任务", null, "swarm-123", sharedContext);

        assertNotNull(context.getTeamBackground(), "团队背景不应为空");
        assertTrue(context.getTeamBackground().contains("测试团队"), "应包含团队名称");
        assertTrue(context.getTeamBackground().contains("agent1"), "应包含团队成员");
    }

    @Test
    @DisplayName("测试团队背景构建 - 无团队信息")
    void testTeamBackgroundWithoutTeamInfo() {
        SubagentContext context = builder.buildSubagentContext(
            "developer", "任务", null, null, null);

        assertNotNull(context.getTeamBackground(), "团队背景不应为空");
        // 无团队信息时也应包含基本结构
        assertTrue(context.getTeamBackground().contains("团队信息"),
            "应包含团队信息标题");
    }

    @Test
    @DisplayName("测试任务指令构建 - 带约束和截止时间")
    void testTaskDirectiveWithConstraints() {
        Map<String, Object> sharedContext = new HashMap<>();
        sharedContext.put("constraints", "必须遵循代码规范");
        sharedContext.put("deadline", "2024-12-31");
        sharedContext.put("expectations", "输出完整的代码");

        SubagentContext context = builder.buildSubagentContext(
            "developer", "实现功能", null, null, sharedContext);

        assertNotNull(context.getTaskDirective(), "任务指令不应为空");
        assertTrue(context.getTaskDirective().contains("实现功能"), "应包含原始任务");
        assertTrue(context.getTaskDirective().contains("代码规范"), "应包含约束");
        assertTrue(context.getTaskDirective().contains("2024-12-31"), "应包含截止时间");
    }

    @Test
    @DisplayName("测试输出格式设置")
    void testOutputFormat() {
        SubagentContext context = builder.buildSubagentContext(
            "developer", "任务", null, null, null);

        assertNotNull(context.getOutputFormat(), "输出格式不应为空");
        assertTrue(context.getOutputFormat().contains("格式") ||
                   context.getOutputFormat().contains("Markdown"),
            "应包含格式要求");
    }

    @Test
    @DisplayName("测试 synthesizeSystemPrompt 输出")
    void testSynthesizeSystemPromptOutput() {
        SubagentContext context = builder.buildSubagentContext(
            "analyst", "分析数据", null, "swarm-1", null);

        String systemPrompt = context.synthesizeSystemPrompt();

        assertNotNull(systemPrompt, "System Prompt 不应为空");
        // 验证完整结构
        assertTrue(systemPrompt.contains("分析") || systemPrompt.contains("分析师"),
            "应包含角色信息");
    }

    @Test
    @DisplayName("测试空任务处理")
    void testEmptyTask() {
        SubagentContext context = builder.buildSubagentContext(
            "developer", "", null, null, null);

        assertNotNull(context, "上下文不应为空");
        assertEquals("", context.getTask(), "空任务应保持为空字符串");
    }

    @Test
    @DisplayName("测试 null 任务处理")
    void testNullTask() {
        SubagentContext context = builder.buildSubagentContext(
            "developer", null, null, null, null);

        assertNotNull(context, "上下文不应为空");
        // buildSubagentContext 内部会处理 null 任务
    }
}