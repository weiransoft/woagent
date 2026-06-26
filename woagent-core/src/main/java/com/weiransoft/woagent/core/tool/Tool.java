package com.weiransoft.woagent.core.tool;

import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 工具接口
 * 定义工具的基本行为和属性
 */
public interface Tool {

    /**
     * 获取工具ID
     * @return 工具ID
     */
    default String getToolId() {
        return getName();
    }

    /**
     * 获取工具名称
     * @return 工具名称
     */
    String getName();

    /**
     * 获取工具描述
     * @return 工具描述
     */
    String getDescription();

    /**
     * 获取工具版本
     * @return 工具版本
     */
    default String getVersion() {
        return "1.0.0";
    }

    /**
     * 获取工具类别
     * @return 工具类别
     */
    default String getCategory() {
        return "General";
    }

    /**
     * 获取工具类型
     * @return 工具类型
     */
    default String getType() {
        return getCategory();
    }

    /**
     * 是否是危险工具
     * @return 是否危险
     */
    default boolean isDangerous() {
        return false;
    }

    /**
     * 获取超时时间（毫秒）
     * @return 超时时间
     */
    default long getTimeoutMs() {
        return 30000;
    }

    /**
     * 获取使用示例
     * @return 使用示例
     */
    default String getExample() {
        return "";
    }

    /**
     * 获取工具参数定义
     * @return 参数列表
     */
    List<ToolParameter> getParameters();

    /**
     * 验证参数
     * @param parameters 参数
     * @return 错误信息，验证通过返回 null
     */
    default String validateParameters(Map<String, Object> parameters) {
        return null;
    }

    /**
     * 检查工具是否可用
     * @return 是否可用
     */
    default boolean isAvailable() {
        return true;
    }

    /**
     * 执行工具
     * @param context 执行上下文
     * @return 执行结果
     */
    Mono<ToolResult> execute(ToolExecutionContext context);

    /**
     * 构建工具描述用于 Prompt
     *
     * 生成人类可读的工具描述，包含：
     * - 工具名称和描述
     * - 参数详情（名称、类型、描述、约束）
     *
     * @return 工具描述字符串
     */
    default String buildDescriptionForPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("**工具名称**: ").append(getName()).append("\n\n");
        sb.append("**工具描述**: ").append(getDescription()).append("\n\n");

        List<ToolParameter> params = getParameters();
        if (params != null && !params.isEmpty()) {
            sb.append("**参数**:\n");
            for (ToolParameter param : params) {
                sb.append("  ").append(param.buildDescription()).append("\n");
            }
        }

        return sb.toString();
    }

    /**
     * 构建带使用示例的工具描述
     *
     * 在基本描述基础上增加：
     * - 使用示例
     *
     * @return 带示例的工具描述字符串
     */
    default String buildDescriptionWithExample() {
        StringBuilder sb = new StringBuilder();
        sb.append(buildDescriptionForPrompt());

        String example = getExample();
        if (example != null && !example.isEmpty()) {
            sb.append("\n**使用示例**:\n").append(example);
        }

        return sb.toString();
    }
}
