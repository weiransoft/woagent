package com.weiransoft.woagent.business.tools.smart;

import java.util.List;

/**
 * 工具指令
 * 描述工具的调用方式和参数信息
 */
public class ToolCommand {

    /**
     * 工具名称
     */
    private String name;

    /**
     * 工具描述
     */
    private String description;

    /**
     * 工具版本
     */
    private String version;

    /**
     * 工具类别
     */
    private String category;

    /**
     * 是否危险工具
     */
    private boolean dangerous;

    /**
     * 超时时间（毫秒）
     */
    private long timeoutMs;

    /**
     * 优先级
     */
    private int priority;

    /**
     * 工具参数列表
     */
    private List<ToolCommandParameter> parameters;

    /**
     * 工具调用示例
     */
    private String example;

    /**
     * 获取工具名称
     * @return 工具名称
     */
    public String getName() {
        return name;
    }

    /**
     * 设置工具名称
     * @param name 工具名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取工具描述
     * @return 工具描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置工具描述
     * @param description 工具描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取工具版本
     * @return 工具版本
     */
    public String getVersion() {
        return version;
    }

    /**
     * 设置工具版本
     * @param version 工具版本
     */
    public void setVersion(String version) {
        this.version = version;
    }

    /**
     * 获取工具类别
     * @return 工具类别
     */
    public String getCategory() {
        return category;
    }

    /**
     * 设置工具类别
     * @param category 工具类别
     */
    public void setCategory(String category) {
        this.category = category;
    }

    /**
     * 是否危险工具
     * @return 是否危险
     */
    public boolean isDangerous() {
        return dangerous;
    }

    /**
     * 设置是否危险工具
     * @param dangerous 是否危险
     */
    public void setDangerous(boolean dangerous) {
        this.dangerous = dangerous;
    }

    /**
     * 获取超时时间
     * @return 超时时间（毫秒）
     */
    public long getTimeoutMs() {
        return timeoutMs;
    }

    /**
     * 设置超时时间
     * @param timeoutMs 超时时间（毫秒）
     */
    public void setTimeoutMs(long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    /**
     * 获取优先级
     * @return 优先级
     */
    public int getPriority() {
        return priority;
    }

    /**
     * 设置优先级
     * @param priority 优先级
     */
    public void setPriority(int priority) {
        this.priority = priority;
    }

    /**
     * 获取工具参数列表
     * @return 工具参数列表
     */
    public List<ToolCommandParameter> getParameters() {
        return parameters;
    }

    /**
     * 设置工具参数列表
     * @param parameters 工具参数列表
     */
    public void setParameters(List<ToolCommandParameter> parameters) {
        this.parameters = parameters;
    }

    /**
     * 获取工具调用示例
     * @return 工具调用示例
     */
    public String getExample() {
        return example;
    }

    /**
     * 设置工具调用示例
     * @param example 工具调用示例
     */
    public void setExample(String example) {
        this.example = example;
    }
}
