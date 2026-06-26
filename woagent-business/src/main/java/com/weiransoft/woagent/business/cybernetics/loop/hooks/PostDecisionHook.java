package com.weiransoft.woagent.business.cybernetics.loop.hooks;

import com.weiransoft.woagent.business.agent.planning.DynamicPlanner;
import com.weiransoft.woagent.business.cybernetics.KarpathyValidator;
import com.weiransoft.woagent.business.cybernetics.ValidationViolation;
import com.weiransoft.woagent.business.cybernetics.loop.CyberneticsLoopConfig;
import com.weiransoft.woagent.business.cybernetics.loop.Hook;
import com.weiransoft.woagent.business.cybernetics.loop.HookContext;
import com.weiransoft.woagent.business.cybernetics.loop.HookOutcome;
import com.weiransoft.woagent.business.cybernetics.loop.HookPhase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * POST_DECISION Hook
 *
 * 决策后执行，负责：
 * <ol>
 *   <li>验证 LLM 生成的执行计划（decision 对象）</li>
 *   <li>检查计划是否包含步骤、步骤数是否合理（1-20）</li>
 *   <li>对决策结果进行 Karpathy 验证（占位符、投机代码）</li>
 *   <li>将决策写入 HookContext.decision 供后续 Hook 使用</li>
 * </ol>
 *
 * 对应 Karpathy 原则：
 * <ul>
 *   <li>Verifiability：每个决策都被验证</li>
 *   <li>Understandability：决策可解释（违规原因）</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class PostDecisionHook implements Hook {

    private static final Logger logger = LoggerFactory.getLogger(PostDecisionHook.class);

    /** 计划步骤数下限 */
    private static final int MIN_STEP_COUNT = 1;

    /** 计划步骤数上限（防止 LLM 生成无限循环的计划） */
    private static final int MAX_STEP_COUNT = 20;

    private final CyberneticsLoopConfig config;
    private final KarpathyValidator karpathyValidator;

    @Autowired
    public PostDecisionHook(CyberneticsLoopConfig config,
                            @Autowired(required = false) KarpathyValidator karpathyValidator) {
        this.config = config;
        this.karpathyValidator = karpathyValidator;
        logger.info("PostDecisionHook 初始化完成, validator={}",
                karpathyValidator != null ? "可用" : "不可用");
    }

    @Override
    public HookPhase phase() {
        return HookPhase.POST_DECISION;
    }

    @Override
    public String name() {
        return "post-decision-hook";
    }

    @Override
    public int order() {
        return 100;
    }

    @Override
    public boolean isEnabled() {
        return config.isEnabled();
    }

    @Override
    public HookOutcome execute(HookContext context) {
        if (context == null) {
            return HookOutcome.continueOk();
        }

        try {
            Object decision = context.getDecision();
            if (decision == null) {
                String reason = "决策结果为空";
                logger.warn("POST_DECISION abort: taskId={}, reason={}", context.getTaskId(), reason);
                return HookOutcome.abort(reason);
            }

            // 1. 验证决策类型
            int stepCount = 0;
            String decisionType = decision.getClass().getSimpleName();
            String serializedDecision = null;

            if (decision instanceof DynamicPlanner.ExecutionPlan) {
                DynamicPlanner.ExecutionPlan plan = (DynamicPlanner.ExecutionPlan) decision;
                if (plan.getSteps() == null || plan.getSteps().isEmpty()) {
                    String reason = "执行计划不包含任何步骤";
                    logger.warn("POST_DECISION abort: taskId={}, reason={}",
                            context.getTaskId(), reason);
                    context.addViolation(new ValidationViolation(
                            "rule_empty_plan", "空执行计划", reason,
                            com.weiransoft.woagent.business.cybernetics.Severity.ERROR));
                    return HookOutcome.abort(reason);
                }
                stepCount = plan.getSteps().size();
                if (stepCount > MAX_STEP_COUNT) {
                    String reason = "执行计划步骤过多: " + stepCount + " (上限 " + MAX_STEP_COUNT + ")";
                    logger.warn("POST_DECISION abort: taskId={}, reason={}",
                            context.getTaskId(), reason);
                    context.addViolation(new ValidationViolation(
                            "rule_plan_too_many_steps", "步骤过多", reason,
                            com.weiransoft.woagent.business.cybernetics.Severity.WARNING));
                    return HookOutcome.abort(reason);
                }
                if (stepCount < MIN_STEP_COUNT) {
                    String reason = "执行计划步骤数异常: " + stepCount;
                    logger.warn("POST_DECISION abort: taskId={}, reason={}",
                            context.getTaskId(), reason);
                    return HookOutcome.abort(reason);
                }
                // 序列化决策用于 Karpathy 验证
                serializedDecision = serializePlan(plan);
            } else {
                // 其他类型决策（IntentResult、String 等）
                serializedDecision = decision.toString();
                stepCount = 1;
            }

            // 2. Karpathy 验证
            int violationCount = 0;
            if (karpathyValidator != null && serializedDecision != null) {
                List<ValidationViolation> violations = karpathyValidator.validate(serializedDecision);
                for (ValidationViolation v : violations) {
                    context.addViolation(v);
                    violationCount++;
                    if (v.isCritical()) {
                        String reason = "决策结果包含严重违规: " + v.getDescription();
                        logger.warn("POST_DECISION abort: taskId={}, reason={}",
                                context.getTaskId(), reason);
                        return HookOutcome.abort(reason);
                    }
                }
            }

            // 3. 写入上下文
            context.setAttribute("decisionType", decisionType);
            context.setAttribute("decisionStepCount", stepCount);
            context.setAttribute("decisionViolations", violationCount);

            Map<String, Object> data = new HashMap<>();
            data.put("decisionType", decisionType);
            data.put("stepCount", stepCount);
            data.put("violationCount", violationCount);

            logger.info("POST_DECISION Hook 通过: taskId={}, decisionType={}, stepCount={}, violationCount={}",
                    context.getTaskId(), decisionType, stepCount, violationCount);

            return HookOutcome.continueWith(data);
        } catch (Exception e) {
            logger.error("PostDecisionHook 执行异常: taskId={}, error={}",
                    context.getTaskId(), e.getMessage(), e);
            return HookOutcome.failure(e);
        }
    }

    /**
     * 序列化执行计划为可读文本（供 KarpathyValidator 验证）
     */
    private String serializePlan(DynamicPlanner.ExecutionPlan plan) {
        if (plan == null || plan.getSteps() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("TaskType: ").append(plan.getTaskType()).append("\n");
        for (DynamicPlanner.ExecutionStep step : plan.getSteps()) {
            sb.append("Step ").append(step.getOrder()).append(": ")
                    .append(step.getAction()).append(" (")
                    .append(step.getComponent()).append(")\n");
        }
        return sb.toString();
    }
}
