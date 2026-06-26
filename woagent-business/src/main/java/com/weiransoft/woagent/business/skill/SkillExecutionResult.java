package com.weiransoft.woagent.business.skill;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 技能执行结果
 * 封装技能执行的结果信息
 */
public class SkillExecutionResult {

    /**
     * 执行 ID
     */
    private String executionId;

    /**
     * 技能 ID
     */
    private String skillId;

    /**
     * 技能名称
     */
    private String skillName;

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 输出数据
     */
    private Map<String, Object> output;

    /**
     * 错误信息
     */
    private String error;

    /**
     * 开始时间
     */
    private Instant startTime;

    /**
     * 结束时间
     */
    private Instant endTime;

    /**
     * 执行时长（毫秒）
     */
    private long durationMs;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 构造方法
     */
    public SkillExecutionResult() {
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 创建成功结果
     * 
     * @param executionId 执行 ID
     * @param skillId 技能 ID
     * @param output 输出数据
     * @return 执行结果
     */
    public static SkillExecutionResult success(String executionId, String skillId, Map<String, Object> output) {
        SkillExecutionResult result = new SkillExecutionResult();
        result.setExecutionId(executionId);
        result.setSkillId(skillId);
        result.setSuccess(true);
        result.setOutput(output);
        return result;
    }

    /**
     * 创建失败结果
     * 
     * @param executionId 执行 ID
     * @param skillId 技能 ID
     * @param error 错误信息
     * @return 执行结果
     */
    public static SkillExecutionResult failure(String executionId, String skillId, String error) {
        SkillExecutionResult result = new SkillExecutionResult();
        result.setExecutionId(executionId);
        result.setSkillId(skillId);
        result.setSuccess(false);
        result.setError(error);
        return result;
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    /**
     * 获取元数据
     * 
     * @param key 键
     * @return 值
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    // Getters and Setters

    public String getExecutionId() {
        return executionId;
    }

    public void setExecutionId(String executionId) {
        this.executionId = executionId;
    }

    public String getSkillId() {
        return skillId;
    }

    public void setSkillId(String skillId) {
        this.skillId = skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public Map<String, Object> getOutput() {
        return output;
    }

    public void setOutput(Map<String, Object> output) {
        this.output = output;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public void setStartTime(Instant startTime) {
        this.startTime = startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public void setEndTime(Instant endTime) {
        this.endTime = endTime;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    @Override
    public String toString() {
        return String.format("SkillExecutionResult{executionId='%s', skillName='%s', success=%s, durationMs=%d}", 
                executionId, skillName, success, durationMs);
    }
}
