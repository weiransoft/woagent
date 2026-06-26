package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.business.agent.planning.DynamicPlanner;
import com.weiransoft.woagent.core.agent.AgentTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cybernetics 闭环 Hook 共享上下文
 *
 * 贯穿 SmartAgent 主循环的不可变快照式上下文，
 * 供 7 个标准 Hook 读写使用。上下文设计遵循：
 * <ul>
 *   <li>任务开始时构造，结束时落库</li>
 *   <li>各 Hook 只能修改自己负责的字段</li>
 *   <li>关键字段（task、config、input、output）只能设置一次</li>
 *   <li>中间数据（decision、stepResult、error）可多次覆盖</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
public class HookContext {

    /** 任务执行唯一标识 */
    private final String executionId;

    /** Agent 标识 */
    private final String agentId;

    /** 任务标识 */
    private final String taskId;

    /** 原始任务 */
    private final AgentTask task;

    /** 配置（可变，Hook 可补充） */
    private Map<String, Object> config;

    /** 用户输入 */
    private String input;

    /** 决策结果（ExecutionPlan 或 IntentResult） */
    private Object decision;

    /** 当前执行步骤 */
    private DynamicPlanner.ExecutionStep currentStep;

    /** 当前步骤执行结果 */
    private String stepResult;

    /** 最终输出 */
    private String output;

    /** 异常（仅 FAILURE 阶段使用） */
    private Throwable error;

    /** 任务复杂度（-1 表示未评估） */
    private int complexity = -1;

    /** 当前策略（conservative/balanced/aggressive/none） */
    private String strategy = "none";

    /** 参数调整（PID 输出） */
    private final Map<String, Object> parameterAdjustments = new HashMap<>();

    /** 累计违规项 */
    private final List<Object> violations = new ArrayList<>();

    /** 评估报告（COMPLETION 阶段填充） */
    private Object evaluation;

    /** 经验（COMPLETION 阶段填充） */
    private Object experience;

    /** Prompt 版本 */
    private String promptVersion;

    /** 开始纳秒 */
    private final long startNanos;

    /** 结束纳秒 */
    private long endNanos;

    /** 阶段时间记录 */
    private final Map<HookPhase, Long> phaseStartNanos = new HashMap<>();

    /** Hook 阶段执行次数 */
    private final Map<HookPhase, Integer> phaseInvocationCount = new HashMap<>();

    /** 自由扩展字段（供自定义 Hook 使用） */
    private final Map<String, Object> attributes = new HashMap<>();

    /**
     * 构造上下文
     *
     * @param agentId Agent 标识
     * @param task    原始任务
     * @param config  任务配置
     */
    public HookContext(String agentId, AgentTask task, Map<String, Object> config) {
        this.executionId = UUID.randomUUID().toString();
        this.agentId = agentId;
        this.taskId = task != null ? task.getTaskId() : "unknown";
        this.task = task;
        this.config = config != null ? new HashMap<>(config) : new HashMap<>();
        this.input = task != null ? task.getTaskDescription() : null;
        this.startNanos = System.nanoTime();
    }

    /**
     * 静态工厂方法
     */
    public static HookContext start(String agentId, AgentTask task, Map<String, Object> config) {
        return new HookContext(agentId, task, config);
    }

    /**
     * 标记完成（记录结束时间）
     */
    public void markCompleted() {
        this.endNanos = System.nanoTime();
    }

    /**
     * 记录阶段开始时间
     */
    public void markPhaseStart(HookPhase phase) {
        phaseStartNanos.put(phase, System.nanoTime());
        phaseInvocationCount.merge(phase, 1, Integer::sum);
    }

    /**
     * 获取已执行毫秒数
     */
    public long elapsedMs() {
        long end = endNanos > 0 ? endNanos : System.nanoTime();
        return (end - startNanos) / 1_000_000L;
    }

    /**
     * 设置属性（供自定义 Hook 通信）
     */
    public HookContext setAttribute(String key, Object value) {
        attributes.put(key, value);
        return this;
    }

    /**
     * 获取属性
     */
    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key) {
        return (T) attributes.get(key);
    }

    // ==================== Getter / Setter ====================

    public String getExecutionId() {
        return executionId;
    }

    public String getAgentId() {
        return agentId;
    }

    public String getTaskId() {
        return taskId;
    }

    public AgentTask getTask() {
        return task;
    }

    public Map<String, Object> getConfig() {
        return config;
    }

    public void setConfig(Map<String, Object> config) {
        this.config = config;
    }

    public String getInput() {
        return input;
    }

    public void setInput(String input) {
        this.input = input;
    }

    public Object getDecision() {
        return decision;
    }

    public void setDecision(Object decision) {
        this.decision = decision;
    }

    public DynamicPlanner.ExecutionStep getCurrentStep() {
        return currentStep;
    }

    public void setCurrentStep(DynamicPlanner.ExecutionStep currentStep) {
        this.currentStep = currentStep;
    }

    public String getStepResult() {
        return stepResult;
    }

    public void setStepResult(String stepResult) {
        this.stepResult = stepResult;
    }

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    public Throwable getError() {
        return error;
    }

    public void setError(Throwable error) {
        this.error = error;
    }

    public int getComplexity() {
        return complexity;
    }

    public void setComplexity(int complexity) {
        this.complexity = Math.max(1, Math.min(10, complexity));
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public Map<String, Object> getParameterAdjustments() {
        return parameterAdjustments;
    }

    public List<Object> getViolations() {
        return violations;
    }

    public void addViolation(Object violation) {
        if (violation != null) {
            this.violations.add(violation);
        }
    }

    public Object getEvaluation() {
        return evaluation;
    }

    public void setEvaluation(Object evaluation) {
        this.evaluation = evaluation;
    }

    public Object getExperience() {
        return experience;
    }

    public void setExperience(Object experience) {
        this.experience = experience;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public void setPromptVersion(String promptVersion) {
        this.promptVersion = promptVersion;
    }

    public long getStartNanos() {
        return startNanos;
    }

    public long getEndNanos() {
        return endNanos;
    }

    public Map<HookPhase, Long> getPhaseStartNanos() {
        return phaseStartNanos;
    }

    public Map<HookPhase, Integer> getPhaseInvocationCount() {
        return phaseInvocationCount;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public String toString() {
        return "HookContext{" +
                "executionId='" + executionId + '\'' +
                ", agentId='" + agentId + '\'' +
                ", taskId='" + taskId + '\'' +
                ", complexity=" + complexity +
                ", strategy='" + strategy + '\'' +
                ", promptVersion='" + promptVersion + '\'' +
                ", elapsedMs=" + elapsedMs() +
                ", phaseInvocations=" + phaseInvocationCount +
                '}';
    }
}
