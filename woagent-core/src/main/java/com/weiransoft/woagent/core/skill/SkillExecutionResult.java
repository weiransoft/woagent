package com.weiransoft.woagent.core.skill;

/**
 * 技能执行结果
 * 表示技能执行的结果状态和输出
 */
public class SkillExecutionResult {

    /**
     * 是否执行成功
     */
    private boolean success;

    /**
     * 执行输出
     */
    private String output;

    /**
     * 错误信息
     */
    private String error;

    /**
     * 执行时间（毫秒）
     */
    private long executionTime;

    /**
     * 默认构造函数
     */
    public SkillExecutionResult() {
    }

    /**
     * 带参数的构造函数
     * @param success 是否执行成功
     * @param output 执行输出
     */
    public SkillExecutionResult(boolean success, String output) {
        this.success = success;
        this.output = output;
    }

    /**
     * 创建成功结果
     * @param output 执行输出
     * @return 成功结果对象
     */
    public static SkillExecutionResult success(String output) {
        return new SkillExecutionResult(true, output);
    }

    /**
     * 创建失败结果
     * @param error 错误信息
     * @return 失败结果对象
     */
    public static SkillExecutionResult failure(String error) {
        SkillExecutionResult result = new SkillExecutionResult();
        result.success = false;
        result.error = error;
        return result;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public long getExecutionTime() {
        return executionTime;
    }

    public void setExecutionTime(long executionTime) {
        this.executionTime = executionTime;
    }
}
