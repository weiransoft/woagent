package com.weiransoft.woagent.core.connector;

import java.util.Map;

/**
 * 对接方式输入类
 * 定义了对接方式执行推理时的输入参数
 */
public class ConnectorInput {

    private String prompt;
    private Map<String, Object> parameters;

    public ConnectorInput() {
    }

    public ConnectorInput(String prompt, Map<String, Object> parameters) {
        this.prompt = prompt;
        this.parameters = parameters;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }
}
