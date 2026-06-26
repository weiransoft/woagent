package com.weiransoft.woagent.core.connector;

import java.util.Map;

/**
 * 对接方式响应类
 * 定义了对接方式执行推理时的输出结果
 */
public class ConnectorResponse {

    private String content;
    private Map<String, Object> usage;
    private Map<String, Object> metadata;

    public ConnectorResponse() {
    }

    public ConnectorResponse(String content, Map<String, Object> usage, Map<String, Object> metadata) {
        this.content = content;
        this.usage = usage;
        this.metadata = metadata;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Map<String, Object> getUsage() {
        return usage;
    }

    public void setUsage(Map<String, Object> usage) {
        this.usage = usage;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
    
    /**
     * 获取文本内容
     * @return 文本内容
     */
    public String getText() {
        return content;
    }
}
