package com.weiransoft.woagent.core.tool;

import java.util.List;

/**
 * 工具参数定义
 *
 * 用于定义 Tool 的输入参数，包含参数名称、类型、描述、校验规则等信息
 *
 * @since 2.0.0
 */
public class ToolParameter {

    /**
     * 参数名称
     */
    private String name;

    /**
     * 参数类型
     * 支持类型: string, integer, boolean, object, array
     */
    private String type;

    /**
     * 参数描述
     * 用于帮助 LLM 理解参数的用途和含义
     */
    private String description;

    /**
     * 是否必填
     * true: 调用时必须提供此参数
     * false: 调用时可以省略此参数
     */
    private boolean required;

    /**
     * 默认值
     * 当参数可选且未提供时使用的默认值
     */
    private String defaultValue;

    /**
     * 允许的枚举值列表
     * 如果设置，则参数值必须是列表中的某一个
     * 示例: ["approved", "rejected", "pending"]
     */
    private List<String> allowedValues;

    /**
     * 正则校验规则
     * 用于验证参数值的格式
     * 示例: "\\d{4}-\\d{2}-\\d{2}" 匹配 "2024-01-15"
     *       "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$" 匹配邮箱
     */
    private String validationPattern;

    /**
     * 参数示例值
     * 帮助 LLM 理解参数的合法取值格式
     * 示例: "2024-01-15" (日期格式)
     *       "admin@example.com" (邮箱格式)
     *       "100-999" (数字范围)
     */
    private String example;

    /**
     * 无参构造函数
     */
    public ToolParameter() {
    }

    /**
     * 完整构造函数
     *
     * @param name 参数名称
     * @param type 参数类型
     * @param description 参数描述
     * @param required 是否必填
     */
    public ToolParameter(String name, String type, String description, boolean required) {
        this.name = name;
        this.type = type;
        this.description = description;
        this.required = required;
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建字符串类型参数
     *
     * @param name 参数名称
     * @param description 参数描述
     * @param required 是否必填
     * @return 字符串类型参数
     */
    public static ToolParameter string(String name, String description, boolean required) {
        return new ToolParameter(name, "string", description, required);
    }

    /**
     * 创建整数类型参数
     *
     * @param name 参数名称
     * @param description 参数描述
     * @param required 是否必填
     * @return 整数类型参数
     */
    public static ToolParameter integer(String name, String description, boolean required) {
        return new ToolParameter(name, "integer", description, required);
    }

    /**
     * 创建布尔类型参数
     *
     * @param name 参数名称
     * @param description 参数描述
     * @param required 是否必填
     * @return 布尔类型参数
     */
    public static ToolParameter bool(String name, String description, boolean required) {
        return new ToolParameter(name, "boolean", description, required);
    }

    /**
     * 创建对象类型参数
     *
     * @param name 参数名称
     * @param description 参数描述
     * @param required 是否必填
     * @return 对象类型参数
     */
    public static ToolParameter object(String name, String description, boolean required) {
        return new ToolParameter(name, "object", description, required);
    }

    /**
     * 创建数组类型参数
     *
     * @param name 参数名称
     * @param description 参数描述
     * @param required 是否必填
     * @return 数组类型参数
     */
    public static ToolParameter array(String name, String description, boolean required) {
        return new ToolParameter(name, "array", description, required);
    }

    // ==================== Builder 模式支持 ====================

    /**
     * 创建 Builder 实例
     *
     * @return Builder 实例
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * 参数构建器
     * 用于链式构建复杂的 ToolParameter
     */
    public static class Builder {
        private final ToolParameter parameter = new ToolParameter();

        public Builder name(String name) {
            parameter.name = name;
            return this;
        }

        public Builder type(String type) {
            parameter.type = type;
            return this;
        }

        public Builder description(String description) {
            parameter.description = description;
            return this;
        }

        public Builder required(boolean required) {
            parameter.required = required;
            return this;
        }

        public Builder defaultValue(String defaultValue) {
            parameter.defaultValue = defaultValue;
            return this;
        }

        public Builder allowedValues(List<String> allowedValues) {
            parameter.allowedValues = allowedValues;
            return this;
        }

        public Builder validationPattern(String validationPattern) {
            parameter.validationPattern = validationPattern;
            return this;
        }

        public Builder example(String example) {
            parameter.example = example;
            return this;
        }

        public ToolParameter build() {
            return parameter;
        }
    }

    // ==================== Getter/Setter ====================

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isRequired() {
        return required;
    }

    public void setRequired(boolean required) {
        this.required = required;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    public List<String> getAllowedValues() {
        return allowedValues;
    }

    public void setAllowedValues(List<String> allowedValues) {
        this.allowedValues = allowedValues;
    }

    public String getValidationPattern() {
        return validationPattern;
    }

    public void setValidationPattern(String validationPattern) {
        this.validationPattern = validationPattern;
    }

    public String getExample() {
        return example;
    }

    public void setExample(String example) {
        this.example = example;
    }

    // ==================== 参数校验 ====================

    /**
     * 验证参数值是否符合校验规则
     *
     * @param value 参数值
     * @return 验证结果，null 表示验证通过，错误信息表示验证失败
     */
    public String validate(Object value) {
        if (value == null) {
            if (required) {
                return String.format("参数 '%s' 是必填项", name);
            }
            return null;
        }

        String strValue = value.toString();

        // 校验枚举值
        if (allowedValues != null && !allowedValues.isEmpty()) {
            if (!allowedValues.contains(strValue)) {
                return String.format("参数 '%s' 的值 '%s' 不在允许的范围内: %s",
                    name, strValue, allowedValues);
            }
        }

        // 校验正则表达式
        if (validationPattern != null && !validationPattern.isEmpty()) {
            if (!strValue.matches(validationPattern)) {
                return String.format("参数 '%s' 的值 '%s' 不符合格式要求: %s",
                    name, strValue, validationPattern);
            }
        }

        return null;
    }

    /**
     * 构建参数描述用于 Prompt
     *
     * @return 参数描述字符串
     */
    public String buildDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("- ").append(name).append(" (").append(type).append("): ").append(description);

        if (required) {
            sb.append(" [必填]");
        }

        if (defaultValue != null && !defaultValue.isEmpty()) {
            sb.append(" [默认: ").append(defaultValue).append("]");
        }

        if (allowedValues != null && !allowedValues.isEmpty()) {
            sb.append(" [可选值: ").append(String.join(", ", allowedValues)).append("]");
        }

        if (validationPattern != null && !validationPattern.isEmpty()) {
            sb.append(" [格式: ").append(validationPattern).append("]");
        }

        if (example != null && !example.isEmpty()) {
            sb.append(" [示例: ").append(example).append("]");
        }

        return sb.toString();
    }

    @Override
    public String toString() {
        return "ToolParameter{" +
                "name='" + name + '\'' +
                ", type='" + type + '\'' +
                ", description='" + description + '\'' +
                ", required=" + required +
                ", defaultValue='" + defaultValue + '\'' +
                ", allowedValues=" + allowedValues +
                ", validationPattern='" + validationPattern + '\'' +
                ", example='" + example + '\'' +
                '}';
    }
}