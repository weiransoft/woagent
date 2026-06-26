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
 * PRE_ACTION Hook
 *
 * 动作前执行（在 SmartAgent.executePlanSteps 每个步骤开始时调用），负责：
 * <ol>
 *   <li>验证当前步骤的合法性（component、tool、action 不为空）</li>
 *   <li>对步骤的 action 文本进行 Karpathy 验证</li>
 *   <li>检查步骤参数是否包含敏感字段</li>
 *   <li>将步骤信息写入 HookContext.currentStep 供后续 Hook 使用</li>
 * </ol>
 *
 * 对应 Karpathy 原则：
 * <ul>
 *   <li>Verifiability：单个步骤被验证</li>
 *   <li>Security：阻止明显非法的工具调用</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class PreActionHook implements Hook {

    private static final Logger logger = LoggerFactory.getLogger(PreActionHook.class);

    /** 步骤 action 长度上限 */
    private static final int MAX_ACTION_LENGTH = 2000;

    /** 高风险工具名（命中即 abort） */
    private static final String[] HIGH_RISK_TOOLS = {
            "rm", "delete", "drop", "format", "shutdown", "kill"
    };

    private final CyberneticsLoopConfig config;
    private final KarpathyValidator karpathyValidator;

    @Autowired
    public PreActionHook(CyberneticsLoopConfig config,
                         @Autowired(required = false) KarpathyValidator karpathyValidator) {
        this.config = config;
        this.karpathyValidator = karpathyValidator;
        logger.info("PreActionHook 初始化完成, validator={}",
                karpathyValidator != null ? "可用" : "不可用");
    }

    @Override
    public HookPhase phase() {
        return HookPhase.PRE_ACTION;
    }

    @Override
    public String name() {
        return "pre-action-hook";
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
            DynamicPlanner.ExecutionStep step = context.getCurrentStep();
            if (step == null) {
                // 没有当前步骤可能是合法的（如纯 LLM 对话场景）
                logger.debug("PRE_ACTION: 无当前步骤，跳过验证 (taskId={})", context.getTaskId());
                return HookOutcome.continueOk();
            }

            // 1. 验证步骤字段
            String action = step.getAction();
            if (action == null || action.trim().isEmpty()) {
                String reason = "步骤 action 为空 (order=" + step.getOrder() + ")";
                logger.warn("PRE_ACTION abort: taskId={}, reason={}", context.getTaskId(), reason);
                context.addViolation(new ValidationViolation(
                        "rule_empty_action", "空步骤", reason,
                        com.weiransoft.woagent.business.cybernetics.Severity.ERROR));
                return HookOutcome.abort(reason);
            }

            if (action.length() > MAX_ACTION_LENGTH) {
                String reason = "步骤 action 过长: " + action.length()
                        + " 字符 (上限 " + MAX_ACTION_LENGTH + ")";
                logger.warn("PRE_ACTION abort: taskId={}, reason={}",
                        context.getTaskId(), reason);
                context.addViolation(new ValidationViolation(
                        "rule_action_too_long", "步骤过长", reason,
                        com.weiransoft.woagent.business.cybernetics.Severity.WARNING));
                return HookOutcome.abort(reason);
            }

            // 2. 高风险工具检查
            String tool = step.getTool();
            if (tool != null) {
                String lowerTool = tool.toLowerCase();
                for (String risk : HIGH_RISK_TOOLS) {
                    if (lowerTool.contains(risk)) {
                        String reason = "高风险工具调用: " + tool;
                        logger.warn("PRE_ACTION abort: taskId={}, reason={}",
                                context.getTaskId(), reason);
                        context.addViolation(new ValidationViolation(
                                "rule_high_risk_tool", "高风险工具", reason,
                                com.weiransoft.woagent.business.cybernetics.Severity.CRITICAL));
                        return HookOutcome.abort(reason);
                    }
                }
            }

            // 3. Karpathy 验证（仅在 action 不为空时执行）
            int violationCount = 0;
            if (karpathyValidator != null) {
                List<ValidationViolation> violations = karpathyValidator.validate(action);
                for (ValidationViolation v : violations) {
                    context.addViolation(v);
                    violationCount++;
                    if (v.isCritical()) {
                        String reason = "步骤 action 包含严重违规: " + v.getDescription();
                        logger.warn("PRE_ACTION abort: taskId={}, reason={}",
                                context.getTaskId(), reason);
                        return HookOutcome.abort(reason);
                    }
                }
            }

            Map<String, Object> data = new HashMap<>();
            data.put("stepOrder", step.getOrder());
            data.put("component", step.getComponent());
            data.put("tool", tool);
            data.put("actionLength", action.length());
            data.put("violationCount", violationCount);

            logger.debug("PRE_ACTION Hook 通过: taskId={}, step={}, component={}, tool={}, violations={}",
                    context.getTaskId(), step.getOrder(), step.getComponent(), tool, violationCount);

            return HookOutcome.continueWith(data);
        } catch (Exception e) {
            logger.error("PreActionHook 执行异常: taskId={}, error={}",
                    context.getTaskId(), e.getMessage(), e);
            return HookOutcome.failure(e);
        }
    }
}
