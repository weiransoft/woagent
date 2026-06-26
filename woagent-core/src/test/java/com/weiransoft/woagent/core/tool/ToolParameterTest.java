package com.weiransoft.woagent.core.tool;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ToolParameter 单元测试
 *
 * 测试工具参数增强功能：
 * - 新增字段（validationPattern, example）
 * - Builder 模式
 * - 参数校验
 * - 描述生成
 *
 * @author Test
 * @since 2026-03-29
 */
class ToolParameterTest {

    @Test
    @DisplayName("测试 Builder 模式创建参数")
    void testBuilderPattern() {
        ToolParameter param = ToolParameter.builder()
            .name("command")
            .type("string")
            .description("要执行的命令")
            .required(true)
            .defaultValue("ls")
            .allowedValues(Arrays.asList("ls", "pwd", "echo"))
            .validationPattern("^[a-zA-Z]+$")
            .example("ls -la")
            .build();

        assertEquals("command", param.getName());
        assertEquals("string", param.getType());
        assertTrue(param.isRequired());
        assertEquals("ls", param.getDefaultValue());
        assertEquals(3, param.getAllowedValues().size());
        assertEquals("^[a-zA-Z]+$", param.getValidationPattern());
        assertEquals("ls -la", param.getExample());
    }

    @Test
    @DisplayName("测试静态工厂方法")
    void testStaticFactoryMethods() {
        ToolParameter stringParam = ToolParameter.string("name", "名称", true);
        assertEquals("string", stringParam.getType());
        assertEquals("name", stringParam.getName());
        assertTrue(stringParam.isRequired());

        ToolParameter intParam = ToolParameter.integer("count", "数量", false);
        assertEquals("integer", intParam.getType());

        ToolParameter boolParam = ToolParameter.bool("verbose", "详细模式", false);
        assertEquals("boolean", boolParam.getType());
    }

    @Test
    @DisplayName("测试参数校验 - 必填校验")
    void testRequiredValidation() {
        ToolParameter param = ToolParameter.builder()
            .name("command")
            .type("string")
            .required(true)
            .build();

        // 测试 null 值
        String result1 = param.validate(null);
        assertNotNull(result1, "必填参数验证应失败");
        assertTrue(result1.contains("必填项"), "应提示必填");

        // 测试有效值
        String result2 = param.validate("ls");
        assertNull(result2, "有效值验证应通过");
    }

    @Test
    @DisplayName("测试参数校验 - 枚举值校验")
    void testAllowedValuesValidation() {
        ToolParameter param = ToolParameter.builder()
            .name("status")
            .type("string")
            .required(false)
            .allowedValues(Arrays.asList("approved", "rejected", "pending"))
            .build();

        // 测试有效枚举值
        assertNull(param.validate("approved"), "approved 应验证通过");

        // 测试无效枚举值
        String result = param.validate("unknown");
        assertNotNull(result, "无效枚举值应验证失败");
        assertTrue(result.contains("不在允许的范围内"), "应提示不在范围内");
    }

    @Test
    @DisplayName("测试参数校验 - 正则表达式校验")
    void testPatternValidation() {
        ToolParameter param = ToolParameter.builder()
            .name("email")
            .type("string")
            .required(true)
            .validationPattern("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")
            .build();

        // 测试有效格式
        assertNull(param.validate("test@example.com"), "有效邮箱应验证通过");

        // 测试无效格式
        String result = param.validate("invalid-email");
        assertNotNull(result, "无效邮箱应验证失败");
        assertTrue(result.contains("不符合格式要求"), "应提示格式错误");
    }

    @Test
    @DisplayName("测试 buildDescription 方法")
    void testBuildDescription() {
        ToolParameter param = ToolParameter.builder()
            .name("command")
            .type("string")
            .description("要执行的Shell命令")
            .required(true)
            .defaultValue("ls")
            .allowedValues(Arrays.asList("ls", "pwd"))
            .validationPattern("^[a-zA-Z ]+$")
            .example("ls -la")
            .build();

        String description = param.buildDescription();

        assertTrue(description.contains("- command (string): 要执行的Shell命令"), "应包含基本描述");
        assertTrue(description.contains("[必填]"), "应标注必填");
        assertTrue(description.contains("[默认: ls]"), "应包含默认值");
        assertTrue(description.contains("[可选值: ls, pwd]"), "应包含枚举值");
        assertTrue(description.contains("[示例: ls -la]"), "应包含示例");
    }

    @Test
    @DisplayName("测试 toString 方法")
    void testToString() {
        ToolParameter param = ToolParameter.string("test", "测试参数", false);
        String str = param.toString();

        assertTrue(str.contains("ToolParameter"), "应包含类名");
        assertTrue(str.contains("test"), "应包含参数名");
        assertTrue(str.contains("测试参数"), "应包含描述");
    }

    @Test
    @DisplayName("测试可选参数的校验")
    void testOptionalParameterValidation() {
        ToolParameter param = ToolParameter.builder()
            .name("optional")
            .type("string")
            .required(false)
            .build();

        // 可选参数 null 值应通过
        assertNull(param.validate(null), "可选参数 null 应验证通过");

        // 有值时正常校验
        param.setValidationPattern("^\\d+$");
        assertNull(param.validate("123"), "有效值应验证通过");
        assertNotNull(param.validate("abc"), "无效格式应验证失败");
    }
}