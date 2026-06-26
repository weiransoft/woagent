package com.weiransoft.woagent.core.provider;

import java.util.Map;

/**
 * 模型响应
 */
public class ModelResponse {

    private String output;
    private Map<String, Object> metadata;
    private boolean success;
    private String errorMessage;

    /**
     * 构造方法
     */
    public ModelResponse() {
    }

    /**
     * 构造方法
     * @param output 输出
     * @param success 是否成功
     */
    public ModelResponse(String output, boolean success) {
        this.output = output;
        this.success = success;
    }

    /**
     * 构造方法
     * @param output 输出
     * @param metadata 元数据
     * @param success 是否成功
     */
    public ModelResponse(String output, Map<String, Object> metadata, boolean success) {
        this.output = output;
        this.metadata = metadata;
        this.success = success;
    }

    /**
     * 构造方法
     * @param success 是否成功
     * @param errorMessage 错误消息
     */
    public ModelResponse(boolean success, String errorMessage) {
        this.success = success;
        this.errorMessage = errorMessage;
    }

    /**
     * 获取输出
     * @return 输出
     */
    public String getOutput() {
        return output;
    }

    /**
     * 设置输出
     * @param output 输出
     */
    public void setOutput(String output) {
        this.output = output;
    }

    /**
     * 获取元数据
     * @return 元数据
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }

    /**
     * 设置元数据
     * @param metadata 元数据
     */
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    /**
     * 是否成功
     * @return 是否成功
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * 设置是否成功
     * @param success 是否成功
     */
    public void setSuccess(boolean success) {
        this.success = success;
    }

    /**
     * 获取错误消息
     * @return 错误消息
     */
    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * 设置错误消息
     * @param errorMessage 错误消息
     */
    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
