package com.weiransoft.woagent.business.skill;

/**
 * 技能参数定义
 * 定义技能的输入或输出参数
 */
public class SkillParameter {

    /**
     * 参数名称
     */
    private final String name;

    /**
     * 参数描述
     */
    private final String description;

    /**
     * 参数类型
     */
    private final String type;

    /**
     * 是否必需
     */
    private final boolean required;

    /**
     * 默认值
     */
    private final Object defaultValue;

    /**
     * 验证规则
     */
    private String validationRule;

    /**
     * 参数来源
     */
    private ParameterSource source;

    /**
     * 参数来源枚举
     */
    public enum ParameterSource {
        INPUT("输入", "用户提供的输入参数"),
        OUTPUT("输出", "技能执行产生的输出"),
        CONTEXT("上下文", "从执行上下文获取"),
        PREVIOUS_STEP("前一步骤", "从前一步骤的输出获取");

        private final String displayName;
        private final String description;

        ParameterSource(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 构造方法
     * 
     * @param name 参数名称
     * @param description 参数描述
     * @param type 参数类型
     * @param required 是否必需
     */
    public SkillParameter(String name, String description, String type, boolean required) {
        this(name, description, type, required, null);
    }

    /**
     * 构造方法
     * 
     * @param name 参数名称
     * @param description 参数描述
     * @param type 参数类型
     * @param required 是否必需
     * @param defaultValue 默认值
     */
    public SkillParameter(String name, String description, String type, boolean required, Object defaultValue) {
        this.name = name;
        this.description = description;
        this.type = type;
        this.required = required;
        this.defaultValue = defaultValue;
        this.source = ParameterSource.INPUT;
    }

    /**
     * 创建字符串参数
     */
    public static SkillParameter string(String name, String description, boolean required) {
        return new SkillParameter(name, description, "string", required);
    }

    /**
     * 创建整数参数
     */
    public static SkillParameter integer(String name, String description, boolean required) {
        return new SkillParameter(name, description, "integer", required);
    }

    /**
     * 创建布尔参数
     */
    public static SkillParameter bool(String name, String description, boolean required) {
        return new SkillParameter(name, description, "boolean", required);
    }

    /**
     * 创建对象参数
     */
    public static SkillParameter object(String name, String description, boolean required) {
        return new SkillParameter(name, description, "object", required);
    }

    /**
     * 创建数组参数
     */
    public static SkillParameter array(String name, String description, boolean required) {
        return new SkillParameter(name, description, "array", required);
    }

    /**
     * 设置为输出参数
     */
    public SkillParameter asOutput() {
        this.source = ParameterSource.OUTPUT;
        return this;
    }

    /**
     * 设置为上下文参数
     */
    public SkillParameter asContext() {
        this.source = ParameterSource.CONTEXT;
        return this;
    }

    /**
     * 设置验证规则
     */
    public SkillParameter withValidation(String rule) {
        this.validationRule = rule;
        return this;
    }

    // Getters

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getType() {
        return type;
    }

    public boolean isRequired() {
        return required;
    }

    public Object getDefaultValue() {
        return defaultValue;
    }

    public String getValidationRule() {
        return validationRule;
    }

    public ParameterSource getSource() {
        return source;
    }
}
