package com.weiransoft.woagent.business.cybernetics.loop.hooks;

import com.weiransoft.woagent.business.cybernetics.CheckpointService;
import com.weiransoft.woagent.business.cybernetics.EvaluationReport;
import com.weiransoft.woagent.business.cybernetics.EvaluatorService;
import com.weiransoft.woagent.business.cybernetics.ExecutionCase;
import com.weiransoft.woagent.business.cybernetics.ValidationViolation;
import com.weiransoft.woagent.business.cybernetics.Verdict;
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

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * COMPLETION Hook
 *
 * 任务完成时执行，负责：
 * <ol>
 *   <li>调用 EvaluatorService 五维评估产出物</li>
 *   <li>将成功/失败案例写入 CheckpointService 案例库</li>
 *   <li>触发 metrics 记录闭环成功/失败计数</li>
 *   <li>记录最终耗时、Token 消耗、决策步骤数</li>
 * </ol>
 *
 * 对应 Karpathy 原则：
 * <ul>
 *   <li>Verifiability：产出物被五维评估</li>
 *   <li>Self-Improvement：成功/失败案例归类为训练数据</li>
 *   <li>Observability：完整指标被记录</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class CompletionHook implements Hook {

    private static final Logger logger = LoggerFactory.getLogger(CompletionHook.class);

    /** Prompt 进化触发阈值：连续 N 次评估通过触发 Prompt 提升 */
    private static final int PROMPT_EVOLUTION_MIN_SCORE = 85;

    private final CyberneticsLoopConfig config;
    private final CyberneticsMetrics metrics;
    private final EvaluatorService evaluatorService;
    private final CheckpointService checkpointService;

    @Autowired
    public CompletionHook(CyberneticsLoopConfig config,
                          CyberneticsMetrics metrics,
                          @Autowired(required = false) EvaluatorService evaluatorService,
                          @Autowired(required = false) CheckpointService checkpointService) {
        this.config = config;
        this.metrics = metrics;
        this.evaluatorService = evaluatorService;
        this.checkpointService = checkpointService;
        logger.info("CompletionHook 初始化完成, evaluator={}, checkpointService={}",
                evaluatorService != null ? "可用" : "不可用",
                checkpointService != null ? "可用" : "不可用");
    }

    @Override
    public HookPhase phase() {
        return HookPhase.COMPLETION;
    }

    @Override
    public String name() {
        return "completion-hook";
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
            // 1. 标记完成
            context.markCompleted();

            String output = context.getOutput();
            long elapsedMs = context.elapsedMs();

            // 2. 调用 EvaluatorService 进行五维评估
            EvaluationReport report = null;
            if (evaluatorService != null && output != null && !output.isEmpty()) {
                try {
                    String criteria = buildCriteria(context);
                    report = evaluatorService.evaluate(output, criteria, null);
                    context.setEvaluation(report);
                } catch (Exception e) {
                    logger.warn("COMPLETION: 评估异常（不影响主流程）: taskId={}, error={}",
                            context.getTaskId(), e.getMessage());
                }
            }

            double overallScore = report != null ? report.getOverallScore() : 0.0;
            Verdict verdict = report != null ? report.getVerdict() : null;
            boolean passing = report != null && report.isPassing();

            // 3. 记录成功/失败 metrics
            if (metrics != null) {
                if (passing) {
                    metrics.recordCycleSuccess();
                } else if (output != null && !output.isEmpty()) {
                    metrics.recordCycleFailure();
                }
            }

            // 4. 写入经验库
            if (checkpointService != null) {
                try {
                    String taskType = context.getAttribute("taskType");
                    if (taskType == null) {
                        taskType = "general";
                    }
                    int complexity = context.getComplexity() > 0 ? context.getComplexity() : 5;
                    String strategy = context.getStrategy();
                    if (strategy == null || "none".equals(strategy)) {
                        strategy = "balanced";
                    }
                    ExecutionCase caseRecord = new ExecutionCase(
                            "ok-" + context.getExecutionId(),
                            taskType,
                            complexity,
                            strategy,
                            passing,
                            elapsedMs,
                            Instant.now(),
                            passing ? null : "verdict_not_passing"
                    );
                    checkpointService.recordExecutionCase(caseRecord);

                    // 5. Prompt 进化提示（仅当模式=active 且评分高时）
                    if (passing && overallScore >= PROMPT_EVOLUTION_MIN_SCORE
                            && metrics != null
                            && config.isTuningAllowed()) {
                        metrics.recordPromptUpdate("completion_high_score");
                    }
                } catch (Exception e) {
                    logger.warn("COMPLETION: 写入经验库异常: taskId={}, error={}",
                            context.getTaskId(), e.getMessage());
                }
            }

            // 6. 累积违规项
            if (report != null && report.getViolations() != null) {
                for (ValidationViolation v : report.getViolations()) {
                    context.addViolation(v);
                }
            }

            Map<String, Object> data = new HashMap<>();
            data.put("elapsedMs", elapsedMs);
            data.put("outputLength", output != null ? output.length() : 0);
            data.put("overallScore", overallScore);
            data.put("verdict", verdict != null ? verdict.name() : "N/A");
            data.put("passing", passing);
            data.put("violationCount", context.getViolations().size());
            data.put("strategy", context.getStrategy());
            data.put("complexity", context.getComplexity());

            logger.info("COMPLETION Hook 完成: taskId={}, elapsedMs={}, outputLength={}, score={}, verdict={}, violations={}",
                    context.getTaskId(), elapsedMs,
                    output != null ? output.length() : 0,
                    overallScore, verdict,
                    context.getViolations().size());

            return HookOutcome.continueWith(data);
        } catch (Exception e) {
            // COMPLETION 失败不阻塞主流程
            logger.error("CompletionHook 执行异常: taskId={}, error={}",
                    context.getTaskId(), e.getMessage(), e);
            if (metrics != null) {
                metrics.recordCycleFailure();
            }
            return HookOutcome.failure(e);
        }
    }

    /**
     * 构建评估标准描述
     * 根据任务类型、复杂度、策略生成有针对性的评估标准
     */
    private String buildCriteria(HookContext context) {
        StringBuilder sb = new StringBuilder();
        sb.append("任务类型: ").append(context.getAttribute("taskType") != null
                ? context.getAttribute("taskType") : "general");
        sb.append(", 复杂度: ").append(context.getComplexity());
        sb.append(", 策略: ").append(context.getStrategy());
        sb.append(", 任务ID: ").append(context.getTaskId());
        return sb.toString();
    }
}
