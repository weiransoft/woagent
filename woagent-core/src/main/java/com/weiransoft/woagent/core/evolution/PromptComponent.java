package com.weiransoft.woagent.core.evolution;

import java.util.UUID;

/**
 * 提示词组件
 *
 * 封装Agent的提示词（Prompt）配置，
 * 包含系统提示、用户提示模板等。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
public class PromptComponent implements AgentCodeComponent {

    private final String componentId;
    private String content;
    private String version;
    private String description;

    /**
     * 系统提示词
     */
    private String systemPrompt;

    /**
     * 用户提示词模板
     */
    private String userPromptTemplate;

    /**
     * 思考步骤提示
     */
    private String reasoningPrompt;

    /**
     * 构造函数
     */
    public PromptComponent() {
        this.componentId = UUID.randomUUID().toString();
        this.version = "1.0.0";
    }

    /**
     * 构造函数
     *
     * @param systemPrompt 系统提示词
     */
    public PromptComponent(String systemPrompt) {
        this();
        this.systemPrompt = systemPrompt;
        this.content = systemPrompt;
    }

    @Override
    public String getComponentId() {
        return componentId;
    }

    @Override
    public ComponentType getComponentType() {
        return ComponentType.PROMPT;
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
        PromptComponent copy = new PromptComponent();
        copy.content = this.content;
        copy.version = incrementVersion(this.version);
        copy.description = this.description;
        copy.systemPrompt = this.systemPrompt;
        copy.userPromptTemplate = this.userPromptTemplate;
        copy.reasoningPrompt = this.reasoningPrompt;
        return copy;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
        this.content = systemPrompt;
    }

    public String getUserPromptTemplate() {
        return userPromptTemplate;
    }

    public void setUserPromptTemplate(String userPromptTemplate) {
        this.userPromptTemplate = userPromptTemplate;
    }

    public String getReasoningPrompt() {
        return reasoningPrompt;
    }

    public void setReasoningPrompt(String reasoningPrompt) {
        this.reasoningPrompt = reasoningPrompt;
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
