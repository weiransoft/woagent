package com.weiransoft.woagent.core.evolution;

import java.util.Map;
import java.util.UUID;

/**
 * 工具组件
 *
 * 封装Agent可使用的工具定义，
 * 包括工具名称、描述、参数配置等。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
public class ToolComponent implements AgentCodeComponent {

    private final String componentId;
    private String content;
    private String version;
    private String description;

    /**
     * 工具名称
     */
    private String toolName;

    /**
     * 工具描述
     */
    private String toolDescription;

    /**
     * 工具参数模式 (JSON Schema)
     */
    private String parameterSchema;

    /**
     * 工具配置
     */
    private Map<String, Object> configuration;

    /**
     * 工具类型
     */
    private ToolType toolType;

    /**
     * 工具类型枚举
     */
    public enum ToolType {
        /**
         * 搜索工具
         */
        SEARCH,
        /**
         * 计算工具
         */
        CALCULATION,
        /**
         * 文件工具
         */
        FILE,
        /**
         * API调用工具
         */
        API,
        /**
         * 代码执行工具
         */
        CODE_EXECUTION,
        /**
         * 自定义工具
         */
        CUSTOM
    }

    /**
     * 构造函数
     */
    public ToolComponent() {
        this.componentId = UUID.randomUUID().toString();
        this.version = "1.0.0";
    }

    /**
     * 构造函数
     *
     * @param toolName 工具名称
     * @param toolDescription 工具描述
     */
    public ToolComponent(String toolName, String toolDescription) {
        this();
        this.toolName = toolName;
        this.toolDescription = toolDescription;
        this.content = toolName + ": " + toolDescription;
    }

    @Override
    public String getComponentId() {
        return componentId;
    }

    @Override
    public ComponentType getComponentType() {
        return ComponentType.TOOL;
    }

    @Override
    public String getContent() {
        return content;
    }

    @Override
    public void setContent(String content) {
        this.content = content;
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public AgentCodeComponent deepCopy() {
        ToolComponent copy = new ToolComponent();
        copy.content = this.content;
        copy.version = incrementVersion(this.version);
        copy.description = this.description;
        copy.toolName = this.toolName;
        copy.toolDescription = this.toolDescription;
        copy.parameterSchema = this.parameterSchema;
        copy.configuration = this.configuration != null ? Map.copyOf(this.configuration) : null;
        copy.toolType = this.toolType;
        return copy;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
        this.content = toolName + ": " + (toolDescription != null ? toolDescription : "");
    }

    public String getToolDescription() {
        return toolDescription;
    }

    public void setToolDescription(String toolDescription) {
        this.toolDescription = toolDescription;
        this.content = (toolName != null ? toolName : "") + ": " + toolDescription;
    }

    public String getParameterSchema() {
        return parameterSchema;
    }

    public void setParameterSchema(String parameterSchema) {
        this.parameterSchema = parameterSchema;
    }

    public Map<String, Object> getConfiguration() {
        return configuration;
    }

    public void setConfiguration(Map<String, Object> configuration) {
        this.configuration = configuration;
    }

    public ToolType getToolType() {
        return toolType;
    }

    public void setToolType(ToolType toolType) {
        this.toolType = toolType;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    private String incrementVersion(String version) {
        String[] parts = version.split("\\.");
        if (parts.length == 3) {
            int patch = Integer.parseInt(parts[2]) + 1;
            return parts[0] + "." + parts[1] + "." + patch;
        }
        return version + ".1";
    }
}
