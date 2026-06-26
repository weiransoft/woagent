package com.weiransoft.woagent.business.tools.smart;

/**
 * 工具命令参数
 * 描述工具调用所需的参数信息
 */
public class ToolCommandParameter {

    /**
     * 参数名称
     */
    private String name;

    /**
     * 参数类型
     */
    private String type;

    /**
     * 是否必填
     */
    private boolean required;

    /**
     * 参数描述
     */
    private String description;

    /**
     * 默认值
     */
    private Object defaultValue;

    /**
     * 获取参数名称
     * @return 参数名称
     */
    public String getName() {
        return name;
    }

    /**
     * 设置参数名称
     * @param name 参数名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取参数类型
     * @return 参数类型
     */
    public String getType() {
        return type;
    }

    /**
     * 设置参数类型
     * @param type 参数类型
     */
    public void setType(String type) {
        this.type = type;
    }

    /**
     * 是否必填
     * @return 是否必填
     */
    public boolean isRequired() {
        return required;
    }

    /**
     * 设置是否必填
     * @param required 是否必填
     */
    public void setRequired(boolean required) {
        this.required = required;
    }

    /**
     * 获取参数描述
     * @return 参数描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置参数描述
     * @param description 参数描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取默认值
     * @return 默认值
     */
    public Object getDefaultValue() {
        return defaultValue;
    }

    /**
     * 设置默认值
     * @param defaultValue 默认值
     */
    public void setDefaultValue(Object defaultValue) {
        this.defaultValue = defaultValue;
    }
}
