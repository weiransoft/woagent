package com.weiransoft.woagent.business.cybernetics.loop.hooks;

import com.weiransoft.woagent.business.cybernetics.KarpathyValidator;
import com.weiransoft.woagent.business.cybernetics.ValidationViolation;
import com.weiransoft.woagent.business.cybernetics.loop.CyberneticsLoopConfig;
import com.weiransoft.woagent.business.cybernetics.loop.CyberneticsMetrics;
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
 * POST_ACTION Hook
 *
 * 动作后执行（在 SmartAgent.executePlanSteps 每个步骤执行完成后调用），负责：
 * <ol>
 *   <li>验证步骤执行结果（不空、长度合理、不包含明显错误标记）</li>
 *   <li>对结果进行 Karpathy 验证（防止 LLM 输出含占位符）</li>
 *   <li>累积步骤耗时、记录指标</li>
 * </ol>
 *
 * 对应 Karpathy 原则：
 * <ul>
 *   <li>Verifiability：每个步骤的输出都被验证</li>
 *   <li>Observability：记录每个步骤的耗时</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class PostActionHook implements Hook {

    private static final Logger logger = LoggerFactory.getLogger(PostActionHook.class);

    /** 步骤结果长度上限（防止 LLM 失控） */
    private static final int MAX_RESULT_LENGTH = 50000;

    /** 失败标记关键词 */
    private static final String[] FAILURE_MARKERS = {
            "失败", "错误", "不可用", "失败：", "Error:", "Exception:",
            "failed", "exception", "null pointer"
    };

    private final CyberneticsLoopConfig config;
    private final KarpathyValidator karpathyValidator;
    private final CyberneticsMetrics metrics;

    @Autowired
    public PostActionHook(CyberneticsLoopConfig config,
                          @Autowired(required = false) KarpathyValidator karpathyValidator,
                          CyberneticsMetrics metrics) {
        this.config = config;
        this.karpathyValidator = karpathyValidator;
        this.metrics = metrics;
        logger.info("PostActionHook 初始化完成, validator={}",
                karpathyValidator != null ? "可用" : "不可用");
    }

    @Override
    public HookPhase phase() {
        return HookPhase.POST_ACTION;
    }

    @Override
    public String name() {
        return "post-action-hook";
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
            String stepResult = context.getStepResult();
            if (stepResult == null) {
                logger.debug("POST_ACTION: 步骤结果为空 (taskId={})", context.getTaskId());
                Map<String, Object> data = new HashMap<>();
                data.put("resultLength", 0);
                data.put("hasFailureMarker", false);
                data.put("violationCount", 0);
                return HookOutcome.continueWith(data);
            }

            // 1. 长度检查
            if (stepResult.length() > MAX_RESULT_LENGTH) {
                String reason = "步骤结果过长: " + stepResult.length()
                        + " 字符 (上限 " + MAX_RESULT_LENGTH + ")";
                logger.warn("POST_ACTION: taskId={}, reason={}", context.getTaskId(), reason);
                context.addViolation(new ValidationViolation(
                        "rule_result_too_long", "结果过长", reason,
                        com.weiransoft.woagent.business.cybernetics.Severity.WARNING));
                // 不 abort，仅记录违规
            }

            // 2. 失败标记检测
            boolean hasFailureMarker = false;
            for (String marker : FAILURE_MARKERS) {
                if (stepResult.contains(marker)) {
                    hasFailureMarker = true;
                    break;
                }
            }

            // 3. Karpathy 验证
            int violationCount = 0;
            if (karpathyValidator != null) {
                List<ValidationViolation> violations = karpathyValidator.validate(stepResult);
                for (ValidationViolation v : violations) {
                    context.addViolation(v);
                    violationCount++;
                }
            }

            // 4. 更新指标
            if (metrics != null && hasFailureMarker) {
                metrics.recordTuningRejection("step_has_failure_marker");
            }

            Map<String, Object> data = new HashMap<>();
            data.put("resultLength", stepResult.length());
            data.put("hasFailureMarker", hasFailureMarker);
            data.put("violationCount", violationCount);

            if (hasFailureMarker) {
                logger.info("POST_ACTION 检测到失败标记: taskId={}, result='{}'",
                        context.getTaskId(), truncate(stepResult, 100));
            } else {
                logger.debug("POST_ACTION Hook 通过: taskId={}, resultLength={}, violations={}",
                        context.getTaskId(), stepResult.length(), violationCount);
            }

            return HookOutcome.continueWith(data);
        } catch (Exception e) {
            logger.error("PostActionHook 执行异常: taskId={}, error={}",
                    context.getTaskId(), e.getMessage(), e);
            return HookOutcome.failure(e);
        }
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
