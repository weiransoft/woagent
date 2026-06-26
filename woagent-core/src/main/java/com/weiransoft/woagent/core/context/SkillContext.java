package com.weiransoft.woagent.core.context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 技能上下文
 * 任务的技能相关信息
 */
public class SkillContext {
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 相关技能列表
     */
    private List<SkillInfo> relatedSkills;
    
    /**
     * 技能执行记录
     */
    private List<SkillExecutionRecord> skillExecutionRecords;
    
    public String getTaskId() {
        return taskId;
    }
    
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    public List<SkillInfo> getRelatedSkills() {
        return relatedSkills;
    }
    
    public void setRelatedSkills(List<SkillInfo> relatedSkills) {
        this.relatedSkills = relatedSkills;
    }
    
    public List<SkillExecutionRecord> getSkillExecutionRecords() {
        return skillExecutionRecords;
    }
    
    public void setSkillExecutionRecords(List<SkillExecutionRecord> skillExecutionRecords) {
        this.skillExecutionRecords = skillExecutionRecords;
    }
    
    public void setRelevantSkills(List<SkillInfo> relevantSkills) {
        this.relatedSkills = relevantSkills;
    }
    
    public void setSkillParameters(Map<String, Object> skillParameters) {
        if (this.skillExecutionRecords == null) {
            this.skillExecutionRecords = new ArrayList<>();
        }
        // 为每个相关技能创建执行记录并设置参数
        if (this.relatedSkills != null && !this.relatedSkills.isEmpty()) {
            for (SkillInfo skillInfo : this.relatedSkills) {
                SkillExecutionRecord record = new SkillExecutionRecord();
                record.setSkillId(skillInfo.getSkillId());
                record.setParameters(skillParameters);
                record.setTimestamp(java.time.Instant.now());
                this.skillExecutionRecords.add(record);
            }
        } else {
            // 如果没有相关技能，创建一个通用执行记录
            SkillExecutionRecord record = new SkillExecutionRecord();
            record.setSkillId("unknown");
            record.setParameters(skillParameters);
            record.setTimestamp(java.time.Instant.now());
            this.skillExecutionRecords.add(record);
        }
    }
}
