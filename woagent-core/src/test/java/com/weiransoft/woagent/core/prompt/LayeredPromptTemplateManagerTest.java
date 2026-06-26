package com.weiransoft.woagent.core.prompt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LayeredPromptTemplateManager 单元测试
 *
 * 测试分层 Prompt 模板管理器的功能：
 * - 分层 Prompt 生成
 * - 角色层模板
 * - 任务层模板
 * - 自定义模板注册
 *
 * @author Test
 * @since 2026-03-29
 */
class LayeredPromptTemplateManagerTest {

    private LayeredPromptTemplateManager manager;
    private AgentCapabilityRegistry capabilityRegistry;

    @BeforeEach
    void setUp() {
        capabilityRegistry = new AgentCapabilityRegistry();
        manager = new LayeredPromptTemplateManager(capabilityRegistry);
    }

    @Test
    @DisplayName("测试生成分层 Prompt - coder 角色")
    void testGetLayeredPromptForCoder() {
        String prompt = manager.getLayeredPrompt("coder", TaskType.TECHNICAL);

        assertNotNull(prompt, "Prompt 不应为空");
        assertTrue(prompt.contains("软件工程师"), "应包含角色信息");
        assertTrue(prompt.contains("约束"), "应包含约束层");
        assertTrue(prompt.contains("格式"), "应包含格式要求");
    }

    @Test
    @DisplayName("测试生成分层 Prompt - analyst 角色")
    void testGetLayeredPromptForAnalyst() {
        String prompt = manager.getLayeredPrompt("analyst", TaskType.COMPLEX);

        assertNotNull(prompt, "Prompt 不应为空");
        assertTrue(prompt.contains("分析师"), "应包含角色信息");
        assertTrue(prompt.contains("数据"), "应包含分析师相关描述");
    }

    @Test
    @DisplayName("测试未知角色使用默认角色")
    void testUnknownRoleUsesDefault() {
        String prompt = manager.getLayeredPrompt("unknownRole", TaskType.QUICK);

        assertNotNull(prompt, "Prompt 不应为空");
        assertTrue(prompt.contains("智能助手"), "应使用默认角色模板");
    }

    @Test
    @DisplayName("测试带能力详情的分层 Prompt")
    void testGetLayeredPromptWithCapabilities() {
        String prompt = manager.getLayeredPrompt("coder", TaskType.TECHNICAL, true);

        assertNotNull(prompt, "Prompt 不应为空");
        // coder 角色模板包含 "代码编写" 等技能描述
        assertTrue(prompt.contains("代码") || prompt.contains("技能"),
            "应包含技能相关信息");
    }

    @Test
    @DisplayName("测试注册自定义角色模板")
    void testRegisterCustomRoleTemplate() {
        String customTemplate = "你是一个测试专家。";
        manager.registerRoleTemplate("tester", customTemplate);

        String prompt = manager.getLayeredPrompt("tester", TaskType.QUICK);
        assertTrue(prompt.contains("测试专家"), "应使用自定义模板");
    }

    @Test
    @DisplayName("测试注册自定义任务模板")
    void testRegisterCustomTaskTemplate() {
        String customTemplate = "这是一个自定义测试任务。";
        manager.registerTaskTemplate(TaskType.QUICK, customTemplate);

        String prompt = manager.getLayeredPrompt("general", TaskType.QUICK);
        assertTrue(prompt.contains("自定义测试任务"), "应使用自定义任务模板");
    }

    @Test
    @DisplayName("测试检查角色模板是否存在")
    void testHasRoleTemplate() {
        assertTrue(manager.hasRoleTemplate("coder"), "coder 模板应存在");
        assertTrue(manager.hasRoleTemplate("analyst"), "analyst 模板应存在");
        assertFalse(manager.hasRoleTemplate("unknown"), "未知角色模板不应存在");
    }

    @Test
    @DisplayName("测试检查任务模板是否存在")
    void testHasTaskTemplate() {
        assertTrue(manager.hasTaskTemplate(TaskType.QUICK), "QUICK 模板应存在");
        assertTrue(manager.hasTaskTemplate(TaskType.TECHNICAL), "TECHNICAL 模板应存在");
    }

    @Test
    @DisplayName("测试所有任务类型都能生成 Prompt")
    void testAllTaskTypes() {
        for (TaskType taskType : TaskType.values()) {
            String prompt = manager.getLayeredPrompt("general", taskType);
            assertNotNull(prompt, taskType + " 类型的 Prompt 不应为空");
            assertFalse(prompt.isEmpty(), taskType + " 类型的 Prompt 不应为空字符串");
        }
    }

    @Test
    @DisplayName("测试分层结构完整性")
    void testLayeredStructureCompleteness() {
        String prompt = manager.getLayeredPrompt("coder", TaskType.COMPLEX);

        // 验证分层结构
        assertNotNull(prompt, "Prompt 不应为空");
        // coder 角色模板包含 "专业" 和 "工程师"
        assertTrue(prompt.contains("专业") || prompt.contains("工程师"),
            "应包含角色层内容");
        assertTrue(prompt.contains("约束") || prompt.contains("安全"),
            "应包含约束层内容");
        assertTrue(prompt.contains("格式") || prompt.contains("输出"),
            "应包含格式层内容");
        assertTrue(prompt.contains("复杂任务") || prompt.contains("要求"),
            "应包含任务层内容");
    }
}