package com.weiransoft.woagent.core.context;

import java.time.Instant;
import java.util.Map;

/**
 * 技能执行记录
 */
public class SkillExecutionRecord {
    
    /**
     * 记录ID
     */
    private String recordId;
    
    /**
     * 技能ID
     */
    private String skillId;
    
    /**
     * 执行结果
     */
    private String result;
    
    /**
     * 执行时间
     */
    private Instant timestamp;
    
    /**
     * 技能参数
     */
    private Map<String, Object> parameters;

    public String getRecordId() {
        return recordId;
    }

    public void setRecordId(String recordId) {
        this.recordId = recordId;
    }

    public String getSkillId() {
        return skillId;
    }

    public void setSkillId(String skillId) {
        this.skillId = skillId;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }
}
