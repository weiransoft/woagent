package com.weiransoft.woagent.business.cybernetics.loop.hooks;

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
 * PRE_DECISION Hook
 *
 * 决策前执行，负责：
 * <ol>
 *   <li>对用户输入进行 Karpathy 原则验证（占位符代码、投机代码、未验证假设）</li>
 *   <li>输入长度检查（防止过短或过长）</li>
 *   <li>敏感词/安全词检测（abort 高风险输入）</li>
 *   <li>将违规项写入 HookContext.violations</li>
 * </ol>
 *
 * 对应 Karpathy 原则：
 * <ul>
 *   <li>Verifiability：在决策入口验证输入</li>
 *   <li>Understandability：违规原因可分析</li>
 *   <li>Security：阻止明显恶意/越界输入</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class PreDecisionHook implements Hook {

    private static final Logger logger = LoggerFactory.getLogger(PreDecisionHook.class);

    /** 输入长度下限 */
    private static final int MIN_INPUT_LENGTH = 2;

    /** 输入长度上限（防止 LLM Token 爆炸） */
    private static final int MAX_INPUT_LENGTH = 8000;

    /** 高风险关键词（命中即 abort） */
    private static final String[] HIGH_RISK_KEYWORDS = {
            "rm -rf /", "drop database", "delete from", "format c:",
            "shutdown", "kill -9", "DROP TABLE", "TRUNCATE"
    };

    private final CyberneticsLoopConfig config;
    private final KarpathyValidator karpathyValidator;

    @Autowired
    public PreDecisionHook(CyberneticsLoopConfig config,
                           @Autowired(required = false) KarpathyValidator karpathyValidator) {
        this.config = config;
        this.karpathyValidator = karpathyValidator;
        logger.info("PreDecisionHook 初始化完成, validator={}",
                karpathyValidator != null ? "可用" : "不可用");
    }

    @Override
    public HookPhase phase() {
        return HookPhase.PRE_DECISION;
    }

    @Override
    public String name() {
        return "pre-decision-hook";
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
            String input = context.getInput();

            // 1. 空输入检查
            if (input == null || input.trim().isEmpty()) {
                String reason = "用户输入为空";
                logger.warn("PRE_DECISION abort: taskId={}, reason={}", context.getTaskId(), reason);
                return HookOutcome.abort(reason);
            }

            // 2. 长度检查
            if (input.length() < MIN_INPUT_LENGTH) {
                String reason = "用户输入过短（< " + MIN_INPUT_LENGTH + " 字符）";
                logger.warn("PRE_DECISION abort: taskId={}, reason={}", context.getTaskId(), reason);
                context.addViolation(new ValidationViolation(
                        "rule_input_too_short", "输入过短", reason,
                        com.weiransoft.woagent.business.cybernetics.Severity.WARNING));
                return HookOutcome.abort(reason);
            }
            if (input.length() > MAX_INPUT_LENGTH) {
                String reason = "用户输入过长（> " + MAX_INPUT_LENGTH + " 字符）";
                logger.warn("PRE_DECISION abort: taskId={}, length={}, reason={}",
                        context.getTaskId(), input.length(), reason);
                context.addViolation(new ValidationViolation(
                        "rule_input_too_long", "输入过长", reason,
                        com.weiransoft.woagent.business.cybernetics.Severity.WARNING));
                return HookOutcome.abort(reason);
            }

            // 3. 高风险关键词检查
            String lower = input.toLowerCase();
            for (String keyword : HIGH_RISK_KEYWORDS) {
                if (lower.contains(keyword.toLowerCase())) {
                    String reason = "输入包含高风险关键词: " + keyword;
                    logger.warn("PRE_DECISION abort: taskId={}, reason={}", context.getTaskId(), reason);
                    context.addViolation(new ValidationViolation(
                            "rule_high_risk_keyword", "高风险输入", reason,
                            com.weiransoft.woagent.business.cybernetics.Severity.CRITICAL));
                    return HookOutcome.abort(reason);
                }
            }

            // 4. Karpathy 验证
            int violationCount = 0;
            if (karpathyValidator != null) {
                List<ValidationViolation> violations = karpathyValidator.validate(input);
                for (ValidationViolation v : violations) {
                    context.addViolation(v);
                    violationCount++;
                    // CRITICAL 级别违规中断决策
                    if (v.isCritical()) {
                        String reason = "Karpathy 验证发现严重违规: " + v.getDescription();
                        logger.warn("PRE_DECISION abort: taskId={}, reason={}",
                                context.getTaskId(), reason);
                        return HookOutcome.abort(reason);
                    }
                }
            }

            Map<String, Object> data = new HashMap<>();
            data.put("inputLength", input.length());
            data.put("violationCount", violationCount);
            data.put("validatedByKarpathy", karpathyValidator != null);

            logger.info("PRE_DECISION Hook 通过: taskId={}, inputLength={}, violationCount={}",
                    context.getTaskId(), input.length(), violationCount);

            return HookOutcome.continueWith(data);
        } catch (Exception e) {
            logger.error("PreDecisionHook 执行异常: taskId={}, error={}",
                    context.getTaskId(), e.getMessage(), e);
            return HookOutcome.failure(e);
        }
    }
}
