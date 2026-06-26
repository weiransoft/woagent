package com.weiransoft.woagent.core.agent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;
import java.util.HashMap;

/**
 * 意图识别结果
 * 
 * 用于封装 LLM 意图识别的返回结果，包括意图类型、置信度、参数和回复
 * 
 * @since 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class IntentResult {

    /**
     * 意图类型
     */
    @JsonProperty("intentType")
    private String intentType;

    /**
     * 置信度 (0.0-1.0)
     */
    @JsonProperty("confidence")
    private double confidence;

    /**
     * 意图参数
     */
    @JsonProperty("parameters")
    private Map<String, Object> parameters;

    /**
     * 给用户的回复
     */
    @JsonProperty("reply")
    private String reply;

    /**
     * 默认构造函数
     */
    public IntentResult() {
        this.parameters = new HashMap<>();
    }

    /**
     * 完整构造函数
     * 
     * @param intentType 意图类型
     * @param confidence 置信度
     * @param parameters 参数
     * @param reply 回复
     */
    public IntentResult(String intentType, double confidence, Map<String, Object> parameters, String reply) {
        this.intentType = intentType;
        this.confidence = confidence;
        this.parameters = parameters != null ? parameters : new HashMap<>();
        this.reply = reply;
    }

    /**
     * 简单构造函数
     * 
     * @param intentType 意图类型
     * @param confidence 置信度
     */
    public IntentResult(String intentType, double confidence) {
        this(intentType, confidence, new HashMap<>(), null);
    }

    // Getters and Setters
    
    public String getIntentType() {
        return intentType;
    }

    public void setIntentType(String intentType) {
        this.intentType = intentType;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    /**
     * 获取参数值
     * 
     * @param key 参数名
     * @return 参数值
     */
    public Object getParameter(String key) {
        return parameters != null ? parameters.get(key) : null;
    }

    /**
     * 获取字符串参数
     * 
     * @param key 参数名
     * @return 字符串参数值
     */
    public String getStringParameter(String key) {
        Object value = getParameter(key);
        return value != null ? value.toString() : null;
    }

    /**
     * 获取整数参数
     * 
     * @param key 参数名
     * @return 整数参数值
     */
    public Integer getIntegerParameter(String key) {
        Object value = getParameter(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return value != null ? Integer.parseInt(value.toString()) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 添加参数
     * 
     * @param key 参数名
     * @param value 参数值
     * @return 当前对象
     */
    public IntentResult addParameter(String key, Object value) {
        if (parameters == null) {
            parameters = new HashMap<>();
        }
        parameters.put(key, value);
        return this;
    }

    /**
     * 判断是否为有效意图
     * 
     * @return 是否有效
     */
    public boolean isValid() {
        return intentType != null && !intentType.trim().isEmpty() && confidence >= 0.5;
    }

    /**
     * 判断是否为一般对话意图
     * 
     * @return 是否为一般对话
     */
    public boolean isGeneral() {
        return "GENERAL".equalsIgnoreCase(intentType);
    }

    @Override
    public String toString() {
        return "IntentResult{" +
               "intentType='" + intentType + '\'' +
               ", confidence=" + confidence +
               ", reply='" + reply + '\'' +
               ", parameters=" + (parameters != null ? parameters.size() : 0) + " items" +
               '}';
    }
}
