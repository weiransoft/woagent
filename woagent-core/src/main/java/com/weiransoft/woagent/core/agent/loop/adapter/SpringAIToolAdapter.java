package com.weiransoft.woagent.core.agent.loop.adapter;

import com.weiransoft.woagent.core.tool.Tool;
import org.springframework.ai.chat.messages.Message;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Spring AI Tool 适配器接口
 *
 * 核心职责：将WoAgent的Tool系统适配到Spring AI的ToolCallback体系
 *
 * 设计职责：
 * 1. 类型转换：将WoAgent Tool转换为Spring AI可执行的格式
 * 2. 参数映射：将JSON参数映射到方法参数
 * 3. 结果转换：将执行结果转换为ChatMemory可接受的格式
 * 4. 错误处理：统一的工具执行异常处理
 *
 * @author woagent
 * @since 2026-04-11
 */
public interface SpringAIToolAdapter {

    /**
     * 转换WoAgent工具为可执行函数
     *
     * @param tool WoAgent工具
     * @return 函数定义
     */
    FunctionDefinition adapt(Tool tool);

    /**
     * 批量转换工具
     *
     * @param tools WoAgent工具列表
     * @return 函数定义列表
     */
    List<FunctionDefinition> adaptAll(List<Tool> tools);

    /**
     * 执行工具调用
     *
     * @param functionName 函数名称
     * @param parameters 参数
     * @return 工具执行结果
     */
    String executeTool(String functionName, Map<String, Object> parameters);

    /**
     * 创建工具注册的元数据
     *
     * @param tool WoAgent工具
     * @return 函数元数据
     */
    FunctionMetadata createFunctionMetadata(Tool tool);

    /**
     * 验证工具参数
     *
     * @param functionName 函数名称
     * @param parameters 参数
     * @return 验证是否通过
     */
    boolean validateParameters(String functionName, Map<String, Object> parameters);

    /**
     * 获取支持的工具列表
     *
     * @return 工具名称列表
     */
    List<String> getSupportedToolNames();

    /**
     * 检查工具是否支持
     *
     * @param toolName 工具名称
     * @return 是否支持
     */
    boolean isToolSupported(String toolName);

    /**
     * 函数定义
     * 用于Spring AI的工具调用
     */
    record FunctionDefinition(
        String name,
        String description,
        Map<String, ParameterDefinition> parameters,
        Function<Map<String, Object>, String> executor
    ) {}

    /**
     * 参数定义
     */
    record ParameterDefinition(
        String name,
        String type,
        String description,
        boolean required,
        Object defaultValue
    ) {}

    /**
     * 函数元数据
     * 用于工具注册和信息展示
     */
    record FunctionMetadata(
        String name,
        String description,
        Map<String, ParameterDefinition> parameters,
        boolean isDangerous,
        String category
    ) {}
}