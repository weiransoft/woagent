package com.weiransoft.woagent.business.swarm.context;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 上下文模板
 * 定义上下文的结构和必需变量
 */
public class ContextTemplate {

    /**
     * 模板类型
     */
    private final String type;

    /**
     * 必需变量
     */
    private final Map<String, String> requiredVariables;

    /**
     * 可选变量
     */
    private final Map<String, String> optionalVariables;

    /**
     * 默认值
     */
    private final Map<String, Object> defaultValues;

    /**
     * 提示词模板
     */
    private String promptTemplate;

    /**
     * 系统提示词
     */
    private String systemPrompt;

    /**
     * 构造方法
     * 
     * @param type 模板类型
     */
    public ContextTemplate(String type) {
        this.type = type;
        this.requiredVariables = new HashMap<>();
        this.optionalVariables = new HashMap<>();
        this.defaultValues = new HashMap<>();
    }

    /**
     * 添加必需变量
     * 
     * @param name 变量名
     * @param description 变量描述
     */
    public void addRequiredVariable(String name, String description) {
        requiredVariables.put(name, description);
    }

    /**
     * 添加可选变量
     * 
     * @param name 变量名
     * @param description 变量描述
     */
    public void addOptionalVariable(String name, String description) {
        optionalVariables.put(name, description);
    }

    /**
     * 设置默认值
     * 
     * @param name 变量名
     * @param value 默认值
     */
    public void setDefaultValue(String name, Object value) {
        defaultValues.put(name, value);
    }

    /**
     * 验证变量
     * 
     * @param variables 变量映射
     * @return 缺失的必需变量列表
     */
    public List<String> validateVariables(Map<String, Object> variables) {
        List<String> missing = new ArrayList<>();
        for (String required : requiredVariables.keySet()) {
            if (variables == null || !variables.containsKey(required)) {
                missing.add(required);
            }
        }
        return missing;
    }

    /**
     * 应用默认值
     * 
     * @param variables 变量映射
     * @return 应用默认值后的变量映射
     */
    public Map<String, Object> applyDefaults(Map<String, Object> variables) {
        Map<String, Object> result = new HashMap<>(defaultValues);
        if (variables != null) {
            result.putAll(variables);
        }
        return result;
    }

    // Getters and Setters

    public String getType() {
        return type;
    }

    public Map<String, String> getRequiredVariables() {
        return requiredVariables;
    }

    public Map<String, String> getOptionalVariables() {
        return optionalVariables;
    }

    public Map<String, Object> getDefaultValues() {
        return defaultValues;
    }

    public String getPromptTemplate() {
        return promptTemplate;
    }

    public void setPromptTemplate(String promptTemplate) {
        this.promptTemplate = promptTemplate;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }
}
