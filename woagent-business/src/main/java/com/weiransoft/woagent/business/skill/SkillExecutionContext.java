package com.weiransoft.woagent.business.skill;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 技能执行上下文
 * 管理技能执行过程中的状态和数据
 */
public class SkillExecutionContext {

    /**
     * 执行 ID
     */
    private final String executionId;

    /**
     * 技能实例
     */
    private final Skill skill;

    /**
     * 输入参数
     */
    private final Map<String, Object> input;

    /**
     * 输出数据
     */
    private final Map<String, Object> output;

    /**
     * 执行变量
     */
    private final Map<String, Object> variables;

    /**
     * 当前步骤索引
     */
    private int currentStepIndex;

    /**
     * 开始时间
     */
    private final Instant startTime;

    /**
     * 构造方法
     * 
     * @param executionId 执行 ID
     * @param skill 技能实例
     * @param input 输入参数
     */
    public SkillExecutionContext(String executionId, Skill skill, Map<String, Object> input) {
        this.executionId = executionId;
        this.skill = skill;
        this.input = input != null ? new ConcurrentHashMap<>(input) : new ConcurrentHashMap<>();
        this.output = new ConcurrentHashMap<>();
        this.variables = new ConcurrentHashMap<>();
        this.currentStepIndex = 0;
        this.startTime = Instant.now();
    }

    /**
     * 获取输入参数
     * 
     * @param key 参数键
     * @return 参数值
     */
    public Object getInput(String key) {
        return input.get(key);
    }

    /**
     * 获取输入参数（带默认值）
     * 
     * @param key 参数键
     * @param defaultValue 默认值
     * @return 参数值
     */
    public Object getInput(String key, Object defaultValue) {
        return input.getOrDefault(key, defaultValue);
    }

    /**
     * 设置输出数据
     * 
     * @param key 输出键
     * @param value 输出值
     */
    public void setOutput(String key, Object value) {
        output.put(key, value);
    }

    /**
     * 获取输出数据
     * 
     * @param key 输出键
     * @return 输出值
     */
    public Object getOutput(String key) {
        return output.get(key);
    }

    /**
     * 设置变量
     * 
     * @param key 变量键
     * @param value 变量值
     */
    public void setVariable(String key, Object value) {
        variables.put(key, value);
    }

    /**
     * 获取变量
     * 
     * @param key 变量键
     * @return 变量值
     */
    public Object getVariable(String key) {
        return variables.get(key);
    }

    /**
     * 获取所有变量
     * 
     * @return 变量映射
     */
    public Map<String, Object> getVariables() {
        return variables;
    }

    /**
     * 前进到下一步骤
     */
    public void nextStep() {
        currentStepIndex++;
    }

    /**
     * 获取当前步骤索引
     * 
     * @return 当前步骤索引
     */
    public int getCurrentStepIndex() {
        return currentStepIndex;
    }

    /**
     * 检查是否还有更多步骤
     * 
     * @return 是否还有更多步骤
     */
    public boolean hasMoreSteps() {
        return currentStepIndex < skill.getSteps().size() - 1;
    }

    // Getters

    public String getExecutionId() {
        return executionId;
    }

    public Skill getSkill() {
        return skill;
    }

    public Map<String, Object> getInput() {
        return input;
    }

    public Map<String, Object> getOutput() {
        return output;
    }

    public Instant getStartTime() {
        return startTime;
    }
}
