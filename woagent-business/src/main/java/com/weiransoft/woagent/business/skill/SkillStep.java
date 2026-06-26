package com.weiransoft.woagent.business.skill;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 技能步骤
 * 定义技能执行的一个步骤
 * 
 * 根据技能模块 PRD，SkillStep 用于：
 * - 定义技能执行的原子操作
 * - 支持条件执行
 * - 支持错误处理
 */
public class SkillStep {

    /**
     * 步骤 ID
     */
    private final String stepId;

    /**
     * 步骤名称
     */
    private final String name;

    /**
     * 步骤描述
     */
    private String description;

    /**
     * 步骤类型
     */
    private final StepType type;

    /**
     * 执行顺序
     */
    private int order;

    /**
     * 要执行的动作
     */
    private String action;

    /**
     * 动作参数
     */
    private final Map<String, Object> actionParams;

    /**
     * 执行条件
     */
    private String condition;

    /**
     * 超时时间
     */
    private Duration timeout;

    /**
     * 重试次数
     */
    private int retryCount;

    /**
     * 重试间隔
     */
    private Duration retryInterval;

    /**
     * 错误处理策略
     */
    private ErrorHandling errorHandling;

    /**
     * 下一步骤（成功时）
     */
    private String nextStepOnSuccess;

    /**
     * 下一步骤（失败时）
     */
    private String nextStepOnFailure;

    /**
     * 步骤类型枚举
     */
    public enum StepType {
        TOOL_CALL("工具调用", "调用外部工具"),
        LLM_CALL("LLM调用", "调用大语言模型"),
        SKILL_CALL("技能调用", "调用其他技能"),
        CONDITION("条件判断", "根据条件执行不同分支"),
        LOOP("循环", "重复执行"),
        TRANSFORM("数据转换", "转换数据格式"),
        WAIT("等待", "等待指定时间"),
        PARALLEL("并行执行", "并行执行多个步骤");

        private final String displayName;
        private final String description;

        StepType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 错误处理策略枚举
     */
    public enum ErrorHandling {
        STOP("停止", "遇到错误立即停止执行"),
        CONTINUE("继续", "忽略错误继续执行"),
        RETRY("重试", "重试执行"),
        FALLBACK("回退", "执行备用步骤");

        private final String displayName;
        private final String description;

        ErrorHandling(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 构造方法
     * 
     * @param name 步骤名称
     * @param type 步骤类型
     */
    public SkillStep(String name, StepType type) {
        this.stepId = java.util.UUID.randomUUID().toString();
        this.name = name;
        this.description = "";
        this.type = type;
        this.actionParams = new ConcurrentHashMap<>();
        this.retryCount = 0;
        this.errorHandling = ErrorHandling.STOP;
    }

    /**
     * 创建工具调用步骤
     * 
     * @param name 步骤名称
     * @param toolName 工具名称
     * @return 步骤实例
     */
    public static SkillStep toolCall(String name, String toolName) {
        SkillStep step = new SkillStep(name, StepType.TOOL_CALL);
        step.setAction(toolName);
        return step;
    }

    /**
     * 创建 LLM 调用步骤
     * 
     * @param name 步骤名称
     * @param prompt 提示词
     * @return 步骤实例
     */
    public static SkillStep llmCall(String name, String prompt) {
        SkillStep step = new SkillStep(name, StepType.LLM_CALL);
        step.setAction(prompt);
        return step;
    }

    /**
     * 创建条件判断步骤
     * 
     * @param name 步骤名称
     * @param condition 条件表达式
     * @return 步骤实例
     */
    public static SkillStep condition(String name, String condition) {
        SkillStep step = new SkillStep(name, StepType.CONDITION);
        step.withCondition(condition);
        return step;
    }

    /**
     * 设置动作
     */
    public SkillStep setAction(String action) {
        this.action = action;
        return this;
    }

    /**
     * 设置参数
     */
    public SkillStep setParam(String key, Object value) {
        actionParams.put(key, value);
        return this;
    }

    /**
     * 设置顺序
     */
    public SkillStep withOrder(int order) {
        this.order = order;
        return this;
    }

    /**
     * 设置条件
     */
    public SkillStep withCondition(String condition) {
        this.condition = condition;
        return this;
    }

    /**
     * 设置超时
     */
    public SkillStep withTimeout(Duration timeout) {
        this.timeout = timeout;
        return this;
    }

    /**
     * 设置重试
     */
    public SkillStep withRetry(int count, Duration interval) {
        this.retryCount = count;
        this.retryInterval = interval;
        this.errorHandling = ErrorHandling.RETRY;
        return this;
    }

    /**
     * 设置错误处理
     */
    public SkillStep withErrorHandling(ErrorHandling handling) {
        this.errorHandling = handling;
        return this;
    }

    /**
     * 设置下一步
     */
    public SkillStep withNextStep(String successStep, String failureStep) {
        this.nextStepOnSuccess = successStep;
        this.nextStepOnFailure = failureStep;
        return this;
    }

    // Getters

    public String getStepId() {
        return stepId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public StepType getType() {
        return type;
    }

    public int getOrder() {
        return order;
    }

    public String getAction() {
        return action;
    }

    public Map<String, Object> getActionParams() {
        return actionParams;
    }

    public String getCondition() {
        return condition;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public Duration getRetryInterval() {
        return retryInterval;
    }

    public ErrorHandling getErrorHandling() {
        return errorHandling;
    }

    public String getNextStepOnSuccess() {
        return nextStepOnSuccess;
    }

    public String getNextStepOnFailure() {
        return nextStepOnFailure;
    }
}
