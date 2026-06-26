package com.weiransoft.woagent.core.provider;

import java.util.Map;

/**
 * 模型输入
 */
public class ModelInput {

    private String prompt;
    private Map<String, Object> parameters;

    /**
     * 构造方法
     */
    public ModelInput() {
    }

    /**
     * 构造方法
     * @param prompt 提示词
     */
    public ModelInput(String prompt) {
        this.prompt = prompt;
    }

    /**
     * 构造方法
     * @param prompt 提示词
     * @param parameters 参数
     */
    public ModelInput(String prompt, Map<String, Object> parameters) {
        this.prompt = prompt;
        this.parameters = parameters;
    }

    /**
     * 获取提示词
     * @return 提示词
     */
    public String getPrompt() {
        return prompt;
    }

    /**
     * 设置提示词
     * @param prompt 提示词
     */
    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    /**
     * 获取参数
     * @return 参数
     */
    public Map<String, Object> getParameters() {
        return parameters;
    }

    /**
     * 设置参数
     * @param parameters 参数
     */
    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }
}
