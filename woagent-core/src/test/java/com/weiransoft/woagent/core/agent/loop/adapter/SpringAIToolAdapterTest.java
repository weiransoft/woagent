package com.weiransoft.woagent.core.agent.loop.adapter;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * SpringAIToolAdapter 单元测试
 *
 * 测试工具适配器的核心功能：
 * 1. 工具适配功能
 * 2. 工具元数据创建
 * 3. 参数验证功能
 * 4. 工具名称管理
 *
 * @author woagent
 * @since 2026-04-11
 */
@DisplayName("SpringAIToolAdapter 单元测试")
class SpringAIToolAdapterTest {

    private SpringAIToolAdapterImpl toolAdapter;

    @BeforeEach
    void setUp() {
        toolAdapter = new SpringAIToolAdapterImpl();
    }

    // ==================== 工具适配测试 ====================

    @Test
    @DisplayName("创建工具FunctionDefinition")
    void testAdaptTool() {
        Tool tool = createMockTool("get_weather", "获取天气信息");
        SpringAIToolAdapter.FunctionDefinition functionDef = toolAdapter.adapt(tool);

        assertNotNull(functionDef);
        assertEquals("get_weather", functionDef.name());
        assertEquals("获取天气信息", functionDef.description());
        assertNotNull(functionDef.parameters());
    }

    @Test
    @DisplayName("缓存FunctionDefinition")
    void testFunctionDefinitionCaching() {
        Tool tool = createMockTool("test_tool", "测试工具");

        SpringAIToolAdapter.FunctionDefinition def1 = toolAdapter.adapt(tool);
        SpringAIToolAdapter.FunctionDefinition def2 = toolAdapter.adapt(tool);

        assertSame(def1, def2);
    }

    @Test
    @DisplayName("批量适配工具")
    void testAdaptAll() {
        List<Tool> tools = new ArrayList<>();
        tools.add(createMockTool("tool1", "工具1"));
        tools.add(createMockTool("tool2", "工具2"));
        tools.add(createMockTool("tool3", "工具3"));

        List<SpringAIToolAdapter.FunctionDefinition> functionDefs = toolAdapter.adaptAll(tools);

        assertEquals(3, functionDefs.size());
    }

    // ==================== 工具元数据测试 ====================

    @Test
    @DisplayName("创建函数元数据")
    void testCreateFunctionMetadata() {
        Tool tool = createMockTool("search", "搜索工具");

        SpringAIToolAdapter.FunctionMetadata metadata = toolAdapter.createFunctionMetadata(tool);

        assertNotNull(metadata);
        assertEquals("search", metadata.name());
        assertEquals("搜索工具", metadata.description());
        assertFalse(metadata.isDangerous());
        assertNotNull(metadata.parameters());
    }

    @Test
    @DisplayName("元数据包含参数信息")
    void testFunctionMetadataWithParameters() {
        Tool tool = createMockToolWithParams("query_tool", "查询工具",
                List.of(
                        createMockParam("query", "string", "查询内容", true, null),
                        createMockParam("limit", "integer", "返回数量", false, "10")
                ));

        SpringAIToolAdapter.FunctionMetadata metadata = toolAdapter.createFunctionMetadata(tool);

        assertEquals(2, metadata.parameters().size());
        assertTrue(metadata.parameters().containsKey("query"));
        assertTrue(metadata.parameters().containsKey("limit"));

        SpringAIToolAdapter.ParameterDefinition queryParam = metadata.parameters().get("query");
        assertEquals("query", queryParam.name());
        assertEquals("string", queryParam.type());
        assertTrue(queryParam.required());

        SpringAIToolAdapter.ParameterDefinition limitParam = metadata.parameters().get("limit");
        assertEquals("limit", limitParam.name());
        assertFalse(limitParam.required());
        // defaultValue 从 ToolParameter.getDefaultValue() 获取，类型为 String
        assertEquals("10", limitParam.defaultValue());
    }

    // ==================== 参数验证测试 ====================

    @Test
    @DisplayName("验证有效参数")
    void testValidateParametersValid() {
        Tool tool = createMockTool("test_tool", "测试工具");
        toolAdapter.adapt(tool);

        Map<String, Object> params = new HashMap<>();
        params.put("input", "test value");

        assertTrue(toolAdapter.validateParameters("test_tool", params));
    }

    @Test
    @DisplayName("验证缺失必需参数")
    void testValidateParametersMissingRequired() {
        Tool tool = createMockToolWithParams("required_tool", "必需参数工具",
                List.of(createMockParam("required_field", "string", "必需字段", true, null)));

        toolAdapter.adapt(tool);

        Map<String, Object> params = new HashMap<>();

        assertFalse(toolAdapter.validateParameters("required_tool", params));
    }

    @Test
    @DisplayName("验证不存在的工具")
    void testValidateParametersNonExistentTool() {
        Map<String, Object> params = new HashMap<>();
        params.put("input", "test");

        assertTrue(toolAdapter.validateParameters("non_existent_tool", params));
    }

    // ==================== 工具名称管理测试 ====================

    @Test
    @DisplayName("获取支持的工具名称列表")
    void testGetSupportedToolNames() {
        toolAdapter.adapt(createMockTool("tool1", "工具1"));
        toolAdapter.adapt(createMockTool("tool2", "工具2"));

        List<String> toolNames = toolAdapter.getSupportedToolNames();

        assertEquals(2, toolNames.size());
        assertTrue(toolNames.contains("tool1"));
        assertTrue(toolNames.contains("tool2"));
    }

    @Test
    @DisplayName("检查工具是否支持")
    void testIsToolSupported() {
        toolAdapter.adapt(createMockTool("supported_tool", "支持的工具"));

        assertTrue(toolAdapter.isToolSupported("supported_tool"));
        assertFalse(toolAdapter.isToolSupported("unsupported_tool"));
    }

    // ==================== 执行工具测试 ====================

    @Test
    @DisplayName("执行工具返回错误（工具未注册）")
    void testExecuteToolNotRegistered() {
        String result = toolAdapter.executeTool("non_existent_tool", new HashMap<>());

        assertNotNull(result);
        assertTrue(result.startsWith("Error:"));
    }

    // ==================== 辅助方法 ====================

    /**
     * 创建模拟Tool对象
     */
    private Tool createMockTool(String name, String description) {
        Tool tool = Mockito.mock(Tool.class);
        when(tool.getName()).thenReturn(name);
        when(tool.getDescription()).thenReturn(description);
        when(tool.getParameters()).thenReturn(new ArrayList<>());
        when(tool.isDangerous()).thenReturn(false);
        when(tool.getCategory()).thenReturn("General");
        return tool;
    }

    /**
     * 创建带参数的模拟Tool对象
     */
    private Tool createMockToolWithParams(String name, String description, List<ToolParameter> params) {
        Tool tool = Mockito.mock(Tool.class);
        when(tool.getName()).thenReturn(name);
        when(tool.getDescription()).thenReturn(description);
        when(tool.getParameters()).thenReturn(params);
        when(tool.isDangerous()).thenReturn(false);
        when(tool.getCategory()).thenReturn("General");
        return tool;
    }

    /**
     * 创建 ToolParameter 对象
     * 使用真实对象代替 Mockito mock，避免 Java 25 字节码兼容性问题
     */
    private ToolParameter createMockParam(String name, String type, String description,
                                          boolean required, String defaultValue) {
        ToolParameter param = new ToolParameter();
        param.setName(name);
        param.setType(type);
        param.setDescription(description);
        param.setRequired(required);
        param.setDefaultValue(defaultValue);
        return param;
    }
}