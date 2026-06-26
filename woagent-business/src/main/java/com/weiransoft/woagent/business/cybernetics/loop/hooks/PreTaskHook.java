package com.weiransoft.woagent.business.cybernetics.loop.hooks;

import com.weiransoft.woagent.business.cybernetics.CheckpointService;
import com.weiransoft.woagent.business.cybernetics.ExecutionCase;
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
 * PRE_TASK Hook
 *
 * 任务开始前执行，负责：
 * <ol>
 *   <li>评估任务复杂度（基于关键词启发式，1-10 评分）</li>
 *   <li>从 CheckpointService 检索相似历史案例</li>
 *   <li>根据历史案例的成功率推荐执行策略（conservative/balanced/aggressive）</li>
 *   <li>将策略、复杂度、相似案例数写入 HookContext</li>
 *   <li>记录任务开始 metrics（cycles_total +1）</li>
 * </ol>
 *
 * 对应 Karpathy 原则：
 * <ul>
 *   <li>Observability：记录任务起始 Span 指标</li>
 *   <li>Tunability：依据历史推荐策略</li>
 *   <li>Verifiability：复杂度评估有据可查（关键词 + 历史案例数）</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class PreTaskHook implements Hook {

    private static final Logger logger = LoggerFactory.getLogger(PreTaskHook.class);

    /** 复杂度评估关键词权重（与 CyberneticsOrchestrator 对齐） */
    private static final Map<String, Integer> COMPLEXITY_KEYWORDS = new HashMap<>();
    static {
        // 架构/系统设计 → +3
        COMPLEXITY_KEYWORDS.put("架构", 3);
        COMPLEXITY_KEYWORDS.put("系统设计", 3);
        COMPLEXITY_KEYWORDS.put("architecture", 3);
        COMPLEXITY_KEYWORDS.put("system design", 3);
        // API/接口 → +2
        COMPLEXITY_KEYWORDS.put("api", 2);
        COMPLEXITY_KEYWORDS.put("接口", 2);
        COMPLEXITY_KEYWORDS.put("interface", 2);
        // 重构 → +2
        COMPLEXITY_KEYWORDS.put("重构", 2);
        COMPLEXITY_KEYWORDS.put("refactor", 2);
        // 部署 → +2
        COMPLEXITY_KEYWORDS.put("部署", 2);
        COMPLEXITY_KEYWORDS.put("deploy", 2);
        // 简单任务 → +1
        COMPLEXITY_KEYWORDS.put("修复", 1);
        COMPLEXITY_KEYWORDS.put("bug", 1);
        COMPLEXITY_KEYWORDS.put("test", 1);
        COMPLEXITY_KEYWORDS.put("测试", 1);
    }

    private final CyberneticsLoopConfig config;
    private final CyberneticsMetrics metrics;
    private final CheckpointService checkpointService;

    @Autowired
    public PreTaskHook(CyberneticsLoopConfig config,
                       CyberneticsMetrics metrics,
                       @Autowired(required = false) CheckpointService checkpointService) {
        this.config = config;
        this.metrics = metrics;
        this.checkpointService = checkpointService;
        logger.info("PreTaskHook 初始化完成, checkpointService={}",
                checkpointService != null ? "可用" : "不可用");
    }

    @Override
    public HookPhase phase() {
        return HookPhase.PRE_TASK;
    }

    @Override
    public String name() {
        return "pre-task-hook";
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
            // 1. 记录闭环开始
            if (metrics != null) {
                metrics.recordCycleStart();
            }

            // 2. 评估任务复杂度
            int complexity = evaluateComplexity(context.getInput());
            context.setComplexity(complexity);
            logger.info("任务复杂度评估: taskId={}, complexity={}, input='{}'",
                    context.getTaskId(), complexity,
                    context.getInput() != null ? truncate(context.getInput(), 100) : "");

            // 3. 从案例库检索相似案例
            int similarCount = 0;
            String strategy = "balanced";
            String taskType = "general";
            if (context.getInput() != null) {
                taskType = inferTaskType(context.getInput());
            }
            if (checkpointService != null) {
                try {
                    List<ExecutionCase> cases = checkpointService.retrieveSimilarCases(taskType, complexity, 5);
                    similarCount = cases.size();
                    if (!cases.isEmpty()) {
                        strategy = recommendStrategy(cases);
                    }
                } catch (Exception e) {
                    logger.debug("检索相似案例失败（不影响主流程）: {}", e.getMessage());
                }
            }
            context.setStrategy(strategy);

            // 4. 写入上下文属性
            context.setAttribute("similarCaseCount", similarCount);
            context.setAttribute("taskType", taskType);
            context.setAttribute("preTaskEvaluatedAt", System.currentTimeMillis());

            Map<String, Object> data = new HashMap<>();
            data.put("complexity", complexity);
            data.put("strategy", strategy);
            data.put("similarCaseCount", similarCount);
            data.put("taskType", taskType);

            logger.info("PRE_TASK Hook 完成: taskId={}, complexity={}, strategy={}, similarCount={}",
                    context.getTaskId(), complexity, strategy, similarCount);

            return HookOutcome.continueWith(data);
        } catch (Exception e) {
            // 失败隔离：PRE_TASK 失败不阻塞主流程
            logger.error("PreTaskHook 执行异常: taskId={}, error={}", context.getTaskId(), e.getMessage(), e);
            return HookOutcome.failure(e);
        }
    }

    /**
     * 基于关键词启发式评估任务复杂度（1-10）
     * 基础分 1，每匹配一个关键词累加对应权重，最高 10
     */
    private int evaluateComplexity(String input) {
        if (input == null || input.isEmpty()) {
            return 1;
        }
        String lower = input.toLowerCase();
        int score = 1;
        for (Map.Entry<String, Integer> e : COMPLEXITY_KEYWORDS.entrySet()) {
            if (lower.contains(e.getKey().toLowerCase())) {
                score += e.getValue();
            }
        }
        // 输入长度加成（长输入通常意味着复杂任务）
        if (input.length() > 200) {
            score += 1;
        }
        if (input.length() > 500) {
            score += 1;
        }
        return Math.max(1, Math.min(10, score));
    }

    /**
     * 从历史案例的成功率推断最佳策略
     * 成功率 >= 80% 选 aggressive；>= 50% 选 balanced；< 50% 选 conservative
     */
    private String recommendStrategy(List<ExecutionCase> cases) {
        if (cases == null || cases.isEmpty()) {
            return "balanced";
        }
        long successCount = cases.stream().filter(ExecutionCase::isSuccess).count();
        double successRate = (double) successCount / cases.size();
        if (successRate >= 0.8) {
            return "aggressive";
        } else if (successRate >= 0.5) {
            return "balanced";
        } else {
            return "conservative";
        }
    }

    /**
     * 推断任务类型
     */
    private String inferTaskType(String input) {
        if (input == null) {
            return "general";
        }
        String lower = input.toLowerCase();
        if (lower.contains("代码") || lower.contains("code") || lower.contains("function") || lower.contains("class")) {
            return "code_generation";
        }
        if (lower.contains("review") || lower.contains("审核") || lower.contains("检查")) {
            return "code_review";
        }
        if (lower.contains("重构") || lower.contains("refactor")) {
            return "refactoring";
        }
        if (lower.contains("测试") || lower.contains("test")) {
            return "testing";
        }
        if (lower.contains("搜索") || lower.contains("search") || lower.contains("查询")) {
            return "search";
        }
        return "general";
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
