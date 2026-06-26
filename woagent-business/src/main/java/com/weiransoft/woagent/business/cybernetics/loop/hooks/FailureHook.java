package com.weiransoft.woagent.business.cybernetics.loop.hooks;

import com.weiransoft.woagent.business.cybernetics.CheckpointService;
import com.weiransoft.woagent.business.cybernetics.ExecutionCase;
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

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * FAILURE Hook
 *
 * 任务失败时执行，负责：
 * <ol>
 *   <li>捕获并记录失败原因到 HookContext.error</li>
 *   <li>将失败案例加入 CheckpointService 案例库（标记为 success=false）</li>
 *   <li>触发 metrics 记录闭环失败次数</li>
 *   <li>不阻塞主流程（failure 阶段的 Hook 失败不应再触发失败）</li>
 * </ol>
 *
 * 对应 Karpathy 原则：
 * <ul>
 *   <li>Understandability：失败原因被结构化记录</li>
 *   <li>Self-Improvement：失败案例归类为避坑数据</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class FailureHook implements Hook {

    private static final Logger logger = LoggerFactory.getLogger(FailureHook.class);

    private final CyberneticsLoopConfig config;
    private final CyberneticsMetrics metrics;
    private final CheckpointService checkpointService;

    @Autowired
    public FailureHook(CyberneticsLoopConfig config,
                       CyberneticsMetrics metrics,
                       @Autowired(required = false) CheckpointService checkpointService) {
        this.config = config;
        this.metrics = metrics;
        this.checkpointService = checkpointService;
        logger.info("FailureHook 初始化完成, checkpointService={}",
                checkpointService != null ? "可用" : "不可用");
    }

    @Override
    public HookPhase phase() {
        return HookPhase.FAILURE;
    }

    @Override
    public String name() {
        return "failure-hook";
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
            // 1. 提取失败信息
            Throwable error = context.getError();
            String errorMessage = error != null ? error.getMessage() : "未知错误";
            String errorType = error != null ? error.getClass().getSimpleName() : "UnknownError";

            // 2. 记录 metrics
            if (metrics != null) {
                metrics.recordCycleFailure();
            }

            // 3. 写入违规项
            context.addViolation(new ValidationViolation(
                    "rule_task_failure",
                    "任务失败",
                    "taskId=" + context.getTaskId() + ", error=" + errorMessage,
                    com.weiransoft.woagent.business.cybernetics.Severity.HIGH));

            // 4. 写入失败案例到 CheckpointService 案例库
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
                    ExecutionCase failureCase = new ExecutionCase(
                            "fail-" + context.getExecutionId(),
                            taskType,
                            complexity,
                            strategy,
                            false,
                            context.elapsedMs(),
                            Instant.now(),
                            errorType
                    );
                    checkpointService.recordExecutionCase(failureCase);
                    logger.info("失败案例已记录: caseId={}, type={}, errorType={}",
                            failureCase.getCaseId(), taskType, errorType);
                } catch (Exception e) {
                    logger.warn("记录失败案例异常: {}", e.getMessage());
                }
            }

            Map<String, Object> data = new HashMap<>();
            data.put("errorType", errorType);
            data.put("errorMessage", errorMessage);
            data.put("elapsedMs", context.elapsedMs());

            logger.warn("FAILURE Hook 完成: taskId={}, errorType={}, message='{}', elapsedMs={}",
                    context.getTaskId(), errorType, errorMessage, context.elapsedMs());

            return HookOutcome.continueWith(data);
        } catch (Exception e) {
            // FAILURE 阶段的 Hook 失败不应触发再次失败
            logger.error("FailureHook 执行异常（已隔离）: taskId={}, error={}",
                    context.getTaskId(), e.getMessage(), e);
            return HookOutcome.failure(e);
        }
    }
}
