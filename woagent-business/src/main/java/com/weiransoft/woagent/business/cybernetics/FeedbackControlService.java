package com.weiransoft.woagent.business.cybernetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import reactor.core.publisher.Mono;

/**
 * 反馈控制服务
 *
 * 基于 trae-multi-agent 的 FeedbackControlLoop 机制，
 * 实现感知→决策→执行→反馈的完整闭环。
 *
 * 核心设计：
 * - 基于案例的策略选择（非PID控制），适配认知任务
 * - 策略池：保守/平衡/激进三种策略（委托 StrategyPoolConfig）
 * - 冷启动优雅降级 + 种子数据
 * - 使用 Reactive 编程模型（Mono.expand），避免阻塞
 *
 * 反馈闭环流程：
 * 1. 感知阶段：使用 EvaluatorService 评估当前内容质量
 * 2. 决策阶段：基于案例库选择最优策略
 * 3. 执行阶段：按策略执行改进（带补偿机制）
 * 4. 反馈阶段：收集评估反馈，记录到案例库
 * 5. 适应阶段：检查退出条件，决定是否继续迭代
 *
 * 退出条件（满足任一即退出）：
 * 1. 质量达标（overallScore >= threshold）
 * 2. 迭代次数超限（iteration >= maxIterations）
 * 3. 时间超限（elapsed > maxTime）
 * 4. 连续无改进（consecutiveNoImprovement >= 2）
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
@Service
public class FeedbackControlService {

    private static final Logger logger = LoggerFactory.getLogger(FeedbackControlService.class);

    /**
     * 内容最大长度限制（约50KB）
     * 反馈循环中改进后的内容可能无限增长，超过此限制时截断并记录警告，
     * 防止内存溢出和LLM调用成本失控
     */
    private static final int MAX_CONTENT_LENGTH = 50000;

    /** 评估器服务 */
    private final EvaluatorService evaluatorService;

    /** Guard 守护服务 */
    private final GuardService guardService;

    /** 检查点服务 */
    private final CheckpointService checkpointService;

    /** 策略池配置 */
    private final StrategyPoolConfig strategyPoolConfig;

    /** 工程控制论配置 */
    private final CyberneticsConfig cyberneticsConfig;

    /**
     * 冷启动种子数据
     *
     * 当案例库为空时，使用种子数据提供初始策略选择依据。
     * 种子数据基于经验值设定，覆盖常见任务类型。
     */
    private static final List<ExecutionCase> SEED_CASES = List.of(
            new ExecutionCase("seed-001", "code_generation", 3, "aggressive", true, 5000, Instant.now(), null),
            new ExecutionCase("seed-002", "code_generation", 5, "balanced", true, 15000, Instant.now(), null),
            new ExecutionCase("seed-003", "code_generation", 8, "conservative", true, 60000, Instant.now(), null),
            new ExecutionCase("seed-004", "code_review", 3, "aggressive", true, 3000, Instant.now(), null),
            new ExecutionCase("seed-005", "code_review", 6, "balanced", true, 10000, Instant.now(), null),
            new ExecutionCase("seed-006", "code_review", 9, "conservative", true, 45000, Instant.now(), null),
            new ExecutionCase("seed-007", "refactoring", 5, "balanced", true, 20000, Instant.now(), null),
            new ExecutionCase("seed-008", "refactoring", 8, "conservative", true, 90000, Instant.now(), null),
            new ExecutionCase("seed-009", "testing", 3, "aggressive", true, 4000, Instant.now(), null),
            new ExecutionCase("seed-010", "testing", 7, "balanced", true, 25000, Instant.now(), null)
    );

    /**
     * 构造函数
     *
     * @param evaluatorService 评估器服务
     * @param guardService Guard 守护服务
     * @param checkpointService 检查点服务
     * @param strategyPoolConfig 策略池配置
     * @param cyberneticsConfig 工程控制论配置
     */
    public FeedbackControlService(
            EvaluatorService evaluatorService,
            GuardService guardService,
            CheckpointService checkpointService,
            StrategyPoolConfig strategyPoolConfig,
            CyberneticsConfig cyberneticsConfig) {
        this.evaluatorService = evaluatorService;
        this.guardService = guardService;
        this.checkpointService = checkpointService;
        this.strategyPoolConfig = strategyPoolConfig;
        this.cyberneticsConfig = cyberneticsConfig;

        // 初始化种子数据到案例库
        initializeSeedData();

        logger.info("FeedbackControlService 初始化完成，种子数据: {} 条", SEED_CASES.size());
    }

    /**
     * 初始化种子数据
     *
     * 将预定义的种子案例注入到 CheckpointService 的案例库中，
     * 解决冷启动问题，确保首次执行时也能进行策略选择。
     */
    private void initializeSeedData() {
        for (ExecutionCase seedCase : SEED_CASES) {
            checkpointService.recordExecutionCase(seedCase);
        }
        logger.info("种子数据初始化完成: {} 条案例已注入", SEED_CASES.size());
    }

    /**
     * 带反馈的执行方法
     *
     * 使用 Mono.expand() 实现响应式迭代，每次迭代执行完整的
     * 感知→决策→执行→反馈→适应闭环。
     *
     * 使用 .takeUntil() 安全退出，防止无限循环。
     *
     * @param request 反馈循环请求
     * @return 反馈循环结果
     */
    public Mono<FeedbackLoopResult> executeWithFeedback(FeedbackLoopRequest request) {
        if (!request.isValid()) {
            return Mono.error(new IllegalArgumentException("反馈循环请求参数无效: " + request.getTaskId()));
        }

        if (!cyberneticsConfig.isFeedbackLoopEnabled()) {
            return Mono.just(buildDisabledResult(request));
        }

        Instant startTime = Instant.now();
        FeedbackContext ctx = new FeedbackContext(request, startTime);

        logger.info("反馈控制循环启动: taskId={}, maxIterations={}, qualityThreshold={}, complexity={}",
                request.getTaskId(), request.getMaxIterations(),
                request.getQualityThreshold(), request.getComplexity());

        // 使用 Mono.expand 实现响应式迭代
        // expand 接收 Function<FeedbackContext, Publisher<FeedbackContext>>
        // 返回 Mono.empty() 时停止迭代
        return Mono.just(ctx)
                .expand(context -> performIteration(context)
                        .flatMap(updatedCtx -> {
                            if (shouldExit(updatedCtx)) {
                                return Mono.<FeedbackContext>empty();
                            }
                            return Mono.just(updatedCtx);
                        }))
                .takeUntil(this::isTerminalState)
                .last()
                .map(this::buildResult)
                .doOnSuccess(result -> logger.info(
                        "反馈控制循环完成: taskId={}, iterations={}, score={}, verdict={}, exitReason={}, time={}ms",
                        result.getTaskId(), result.getIterationCount(), result.getFinalScore(),
                        result.getVerdict(), result.getExitReason(), result.getTotalExecutionTimeMs()))
                .doOnError(e -> logger.error(
                        "反馈控制循环异常: taskId={}, error={}", request.getTaskId(), e.getMessage(), e))
                .onErrorResume(e -> Mono.just(buildErrorResult(request, e, startTime)));
    }

    /**
     * 执行单次迭代
     *
     * 完整的感知→决策→执行→反馈→适应闭环：
     * 1. 感知：评估当前内容质量（委托 EvaluatorService）
     * 2. 决策：基于案例选择策略
     * 3. 执行：按策略执行改进（带补偿，委托 GuardService）
     * 4. 反馈：收集评估反馈
     * 5. 适应：更新迭代状态，记录案例
     *
     * @param ctx 当前反馈上下文
     * @return 更新后的反馈上下文
     */
    private Mono<FeedbackContext> performIteration(FeedbackContext ctx) {
        ctx.incrementIteration();
        int iteration = ctx.getIterationCount();

        logger.debug("开始第 {} 次迭代: taskId={}", iteration, ctx.getRequest().getTaskId());

        // ===== 阶段1: 感知 - 评估当前内容质量 =====
        // EvaluatorService.evaluate() 返回 Mono<EvaluationReport>
        return evaluatorService.evaluate(ctx.getCurrentContent(), ctx.getRequest().getCriteria())
                .flatMap(evaluation -> {
                    // ===== 阶段2: 决策 - 基于案例选择策略 =====
                    String selectedStrategy = selectStrategyFromCases(
                            ctx.getRequest().getCriteria(),
                            ctx.getRequest().getComplexity()
                    );

                    // ===== 阶段3: 执行 - 按策略执行改进（带补偿） =====
                    // GuardService.preValidate() 返回 Mono<GuardValidationResult>
                    return guardService.preValidate(ctx.getCurrentContent())
                            .map(guardResult -> {
                                // 根据Guard验证结果调整策略
                                String effectiveStrategy = selectedStrategy;
                                if (!guardResult.isPassed() && guardResult.hasSevereViolations()) {
                                    effectiveStrategy = "conservative";
                                    logger.warn("Guard预验证发现严重违规，策略降级为保守策略: taskId={}",
                                            ctx.getRequest().getTaskId());
                                }

                                // 执行内容改进
                                String improvedContent = applyStrategyImprovement(
                                        ctx.getCurrentContent(), effectiveStrategy, evaluation);

                                // ===== 阶段4: 反馈 - 收集评估反馈 =====
                                FeedbackRecord feedbackRecord = new FeedbackRecord(
                                        iteration,
                                        evaluation.getOverallScore(),
                                        evaluation.getVerdict(),
                                        selectedStrategy,
                                        evaluation.getViolations(),
                                        evaluation.getSuggestions(),
                                        Instant.now()
                                );
                                ctx.addFeedbackRecord(feedbackRecord);

                                // ===== 阶段5: 适应 - 更新迭代状态 =====
                                ctx.updateContent(improvedContent);
                                ctx.setCurrentScore(evaluation.getOverallScore());
                                ctx.setCurrentVerdict(evaluation.getVerdict());
                                ctx.setCurrentStrategy(selectedStrategy);

                                // 更新连续无改进计数
                                if (evaluation.getOverallScore() <= ctx.getPreviousScore()) {
                                    ctx.incrementConsecutiveNoImprovement();
                                } else {
                                    ctx.resetConsecutiveNoImprovement();
                                }
                                ctx.setPreviousScore(evaluation.getOverallScore());

                                // 记录执行案例到案例库
                                ExecutionCase executionCase = new ExecutionCase(
                                        "case-" + ctx.getRequest().getTaskId() + "-" + iteration,
                                        ctx.getRequest().getCriteria(),
                                        ctx.getRequest().getComplexity(),
                                        selectedStrategy,
                                        evaluation.getVerdict().isPassing(),
                                        Duration.between(ctx.getStartTime(), Instant.now()).toMillis(),
                                        Instant.now(),
                                        evaluation.getVerdict().isPassing() ? null : evaluation.getVerdict().name()
                                );
                                checkpointService.recordExecutionCase(executionCase);

                                // 保存检查点
                                Map<String, Object> contextSnapshot = new HashMap<>();
                                contextSnapshot.put("iteration", iteration);
                                contextSnapshot.put("score", evaluation.getOverallScore());
                                contextSnapshot.put("verdict", evaluation.getVerdict().name());
                                contextSnapshot.put("strategy", selectedStrategy);

                                Map<String, Object> variables = new HashMap<>();
                                variables.put("consecutiveNoImprovement", ctx.getConsecutiveNoImprovement());
                                variables.put("previousScore", ctx.getPreviousScore());

                                checkpointService.saveCheckpoint(
                                        ctx.getRequest().getTaskId(),
                                        "iteration-" + iteration,
                                        contextSnapshot,
                                        variables
                                );

                                logger.debug("第 {} 次迭代完成: score={}, verdict={}, strategy={}",
                                        iteration, evaluation.getOverallScore(), evaluation.getVerdict(), selectedStrategy);

                                return ctx;
                            });
                });
    }

    /**
     * 基于案例选择策略
     *
     * 核心逻辑：
     * 1. 从案例库检索相似案例
     * 2. 从成功案例中投票选择最常用的策略
     * 3. 如果没有相似案例，回退到 StrategyPoolConfig 基于复杂度的默认策略
     *
     * 冷启动处理：
     * - 种子数据已在初始化时注入，确保始终有案例可参考
     * - 如果案例库仍为空（极端情况），使用 StrategyPoolConfig 推荐
     *
     * @param taskType 任务类型（使用 criteria 作为类型标识）
     * @param complexity 任务复杂度
     * @return 选择的策略名称
     */
    public String selectStrategyFromCases(String taskType, int complexity) {
        // 从案例库检索相似案例
        List<ExecutionCase> similarCases = checkpointService.retrieveSimilarCases(taskType, complexity, 10);

        if (!similarCases.isEmpty()) {
            // 从成功案例中投票选择策略
            Map<String, Long> strategyVotes = similarCases.stream()
                    .filter(ExecutionCase::isSuccess)
                    .collect(Collectors.groupingBy(ExecutionCase::getStrategyName, Collectors.counting()));

            if (!strategyVotes.isEmpty()) {
                String bestStrategy = strategyVotes.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey)
                        .orElse("balanced");

                logger.debug("基于案例选择策略: taskType={}, complexity={}, cases={}, selected={}",
                        taskType, complexity, similarCases.size(), bestStrategy);
                return bestStrategy;
            }
        }

        // 回退到 StrategyPoolConfig 基于复杂度的默认策略
        StrategyPoolConfig.Strategy defaultStrategy = strategyPoolConfig.selectStrategy(complexity);
        String fallbackStrategy = defaultStrategy.getName();
        logger.debug("回退到默认策略: taskType={}, complexity={}, selected={}",
                taskType, complexity, fallbackStrategy);
        return fallbackStrategy;
    }

    /**
     * 根据策略执行内容改进
     *
     * 不同策略的改进方式：
     * - 保守策略：逐条处理违规项，每次只修复最严重的问题
     * - 平衡策略：按优先级批量处理违规项
     * - 激进策略：一次性处理所有违规项
     *
     * @param content 当前内容
     * @param strategy 执行策略名称
     * @param evaluation 评估报告
     * @return 改进后的内容
     */
    private String applyStrategyImprovement(String content, String strategy, EvaluationReport evaluation) {
        if (content == null || content.isEmpty()) {
            return content;
        }

        List<ValidationViolation> violations = evaluation.getViolations();
        if (violations.isEmpty()) {
            return content;
        }

        // 按严重级别排序（最严重的在前）
        List<ValidationViolation> sortedViolations = new ArrayList<>(violations);
        sortedViolations.sort((a, b) -> {
            int levelA = a.getSeverity() != null ? a.getSeverity().getLevel() : 0;
            int levelB = b.getSeverity() != null ? b.getSeverity().getLevel() : 0;
            return levelB - levelA;
        });

        // 根据策略确定处理的违规项数量
        int violationsToProcess;
        switch (strategy) {
            case "conservative":
                violationsToProcess = Math.min(1, sortedViolations.size());
                break;
            case "balanced":
                violationsToProcess = Math.min(3, sortedViolations.size());
                break;
            case "aggressive":
                violationsToProcess = sortedViolations.size();
                break;
            default:
                violationsToProcess = Math.min(2, sortedViolations.size());
                break;
        }

        // 关键改进：对原始内容执行真实的内容修复（非仅追加摘要）
        // 跟踪每次修复动作，便于在摘要中报告
        List<String> appliedActions = new ArrayList<>();
        String improved = content;
        for (int i = 0; i < violationsToProcess; i++) {
            ValidationViolation v = sortedViolations.get(i);
            FixResult fixResult = applyContentFix(improved, v, strategy);
            improved = fixResult.content;
            if (!fixResult.skipped) {
                appliedActions.add(String.format("已修复: [%s] %s",
                        v.getSeverity(), v.getTitle()));
            } else {
                appliedActions.add(String.format("仅记录: [%s] %s（自动修复风险高，需人工）",
                        v.getSeverity(), v.getTitle()));
            }
        }

        // 附加改进摘要
        StringBuilder summary = new StringBuilder(improved);
        summary.append("\n\n--- 改进记录 ---\n");
        summary.append(String.format("策略: %s, 处理违规项: %d/%d, 真实修复 %d 项\n",
                strategy, violationsToProcess, sortedViolations.size(), countRealFixes(appliedActions)));

        // 列出已应用动作
        summary.append("\n本轮动作:\n");
        for (String action : appliedActions) {
            summary.append("- ").append(action).append("\n");
        }

        // 附加改进建议
        List<String> suggestions = evaluation.getSuggestions();
        if (!suggestions.isEmpty()) {
            summary.append("\n后续建议:\n");
            for (String suggestion : suggestions) {
                summary.append("- ").append(suggestion).append("\n");
            }
        }

        return summary.toString();
    }

    /**
     * 对单条违规项执行内容修复
     * <p>根据 ruleId/principle 匹配违规类型，应用对应的内容转换：
     * <ul>
     *   <li>sensitive_* / pii_*：脱敏处理（手机号、身份证、银行卡替换为 ***）</li>
     *   <li>format_* / style_*：格式标准化（去除连续空白、统一引号）</li>
     *   <li>length_short / empty：补全或截断内容</li>
     *   <li>原则类违规（SimplicityFirst/ThinkBeforeCoding）：仅记录，不自动修改以免破坏意图</li>
     *   <li>其他：仅记录，由下游 LLM 调用或人工处理</li>
     * </ul>
     *
     * @param content   当前内容
     * @param violation 单条违规
     * @param strategy   策略（影响是否激进修改）
     * @return 修复结果：包含新内容 + 是否跳过的标记
     */
    private FixResult applyContentFix(String content, ValidationViolation violation, String strategy) {
        String rule = (violation.getRuleId() != null ? violation.getRuleId() : "")
                + "|" + (violation.getPrinciple() != null ? violation.getPrinciple() : "");
        String lowerRule = rule.toLowerCase();
        String result = content;

        if (lowerRule.contains("sensitive") || lowerRule.contains("pii")) {
            // 脱敏：手机号、身份证、银行卡
            result = result.replaceAll("1[3-9]\\d{9}", "1**********");
            result = result.replaceAll("\\d{17}[\\dXx]", "*****************");
            result = result.replaceAll("\\d{16,19}", "****************");
            return new FixResult(result, false);
        }
        if (lowerRule.contains("format") || lowerRule.contains("style")) {
            // 格式：合并连续空白与连续空行
            result = result.replaceAll("[ \\t]{2,}", " ");
            result = result.replaceAll("(\\r?\\n){3,}", "\n\n");
            // 统一中英文引号
            result = result.replaceAll("[“”]", "\"").replaceAll("[‘’]", "'");
            return new FixResult(result, false);
        }
        if (lowerRule.contains("length") && lowerRule.contains("short")) {
            if ("conservative".equals(strategy)) {
                return new FixResult(content, true);
            }
            String suffix = "\n[内容过短，已按 " + strategy + " 策略标记为待补全]";
            return new FixResult(content + suffix, false);
        }
        if (lowerRule.contains("empty")) {
            if ("conservative".equals(strategy)) {
                return new FixResult(content, true);
            }
            return new FixResult(content + "\n[空内容已标记]", false);
        }
        if (lowerRule.contains("simplicity") || lowerRule.contains("think")
                || lowerRule.contains("surgical") || lowerRule.contains("goal")) {
            // Karpathy 原则类违规：仅记录，避免自动修改破坏用户意图
            return new FixResult(content, true);
        }
        // 未识别的违规：仅记录
        return new FixResult(content, true);
    }

    /**
     * 计数真实修复（不包含仅记录）
     *
     * @param actions 动作列表（"已修复:" 开头为真实修复）
     * @return 真实修复数
     */
    private int countRealFixes(List<String> actions) {
        int count = 0;
        for (String a : actions) {
            if (a.startsWith("已修复")) {
                count++;
            }
        }
        return count;
    }

    /**
     * 内容修复结果
     */
    private static class FixResult {
        final String content;
        final boolean skipped;

        FixResult(String content, boolean skipped) {
            this.content = content;
            this.skipped = skipped;
        }
    }

    /**
     * 判断是否应该退出循环
     *
     * 退出条件（满足任一即退出）：
     * 1. 质量达标（overallScore >= threshold）
     * 2. 迭代次数超限（iteration >= maxIterations）
     * 3. 时间超限（elapsed > maxTime）
     * 4. 连续无改进（consecutiveNoImprovement >= threshold）
     *
     * @param ctx 反馈上下文
     * @return 如果应该退出返回 true
     */
    private boolean shouldExit(FeedbackContext ctx) {
        FeedbackLoopRequest request = ctx.getRequest();

        // 条件1: 质量达标
        if (ctx.getCurrentScore() >= request.getQualityThreshold()) {
            ctx.setExitReason(String.format("质量达标(%.1f >= %.1f)", ctx.getCurrentScore(), request.getQualityThreshold()));
            return true;
        }

        // 条件2: 迭代次数超限
        if (ctx.getIterationCount() >= request.getMaxIterations()) {
            ctx.setExitReason(String.format("迭代次数超限(%d >= %d)", ctx.getIterationCount(), request.getMaxIterations()));
            return true;
        }

        // 条件3: 时间超限
        long elapsedMinutes = Duration.between(ctx.getStartTime(), Instant.now()).toMinutes();
        if (elapsedMinutes >= request.getMaxTimeMinutes()) {
            ctx.setExitReason(String.format("时间超限(%d >= %d分钟)", elapsedMinutes, request.getMaxTimeMinutes()));
            return true;
        }

        // 条件4: 连续无改进
        if (ctx.getConsecutiveNoImprovement() >= cyberneticsConfig.getConsecutiveNoImprovementThreshold()) {
            ctx.setExitReason(String.format("连续%d次无改进", ctx.getConsecutiveNoImprovement()));
            return true;
        }

        return false;
    }

    /**
     * 判断是否为终止状态（用于 takeUntil）
     *
     * @param ctx 反馈上下文
     * @return 如果为终止状态返回 true
     */
    private boolean isTerminalState(FeedbackContext ctx) {
        return ctx.getExitReason() != null;
    }

    /**
     * 构建反馈循环结果
     *
     * @param ctx 反馈上下文
     * @return 反馈循环结果
     */
    private FeedbackLoopResult buildResult(FeedbackContext ctx) {
        FeedbackLoopResult result = new FeedbackLoopResult();
        result.setTaskId(ctx.getRequest().getTaskId());
        result.setFinalContent(ctx.getCurrentContent());
        result.setFinalScore(ctx.getCurrentScore());
        result.setVerdict(ctx.getCurrentVerdict() != null ? ctx.getCurrentVerdict() : Verdict.REJECTED);
        result.setIterationCount(ctx.getIterationCount());
        result.setStrategyUsed(ctx.getCurrentStrategy());
        result.setFeedbackHistory(ctx.getFeedbackHistory());
        result.setExitReason(ctx.getExitReason() != null ? ctx.getExitReason() : "未知原因");
        result.setTotalExecutionTimeMs(Duration.between(ctx.getStartTime(), Instant.now()).toMillis());
        result.setCompletedAt(Instant.now());
        return result;
    }

    /**
     * 构建禁用状态的结果
     *
     * 当反馈控制环被禁用时返回
     *
     * @param request 反馈循环请求
     * @return 禁用状态的结果
     */
    private FeedbackLoopResult buildDisabledResult(FeedbackLoopRequest request) {
        FeedbackLoopResult result = new FeedbackLoopResult();
        result.setTaskId(request.getTaskId());
        result.setFinalContent(request.getContent());
        result.setFinalScore(0.0);
        result.setVerdict(Verdict.REJECTED);
        result.setIterationCount(0);
        result.setStrategyUsed("none");
        result.setExitReason("反馈控制环已禁用");
        result.setTotalExecutionTimeMs(0);
        return result;
    }

    /**
     * 构建异常状态的结果
     *
     * @param request 反馈循环请求
     * @param e 异常
     * @param startTime 开始时间
     * @return 异常状态的结果
     */
    private FeedbackLoopResult buildErrorResult(FeedbackLoopRequest request, Throwable e, Instant startTime) {
        FeedbackLoopResult result = new FeedbackLoopResult();
        result.setTaskId(request.getTaskId());
        result.setFinalContent(request.getContent());
        result.setFinalScore(0.0);
        result.setVerdict(Verdict.REJECTED);
        result.setIterationCount(0);
        result.setStrategyUsed("none");
        result.setExitReason("执行异常: " + e.getMessage());
        result.setTotalExecutionTimeMs(Duration.between(startTime, Instant.now()).toMillis());
        return result;
    }

    /**
     * 反馈上下文内部类
     *
     * 跟踪反馈控制环的迭代状态，包括当前内容、评分、
     * 迭代次数、连续无改进计数等。
     */
    public static class FeedbackContext {

        /** 反馈循环请求 */
        private final FeedbackLoopRequest request;

        /** 循环开始时间 */
        private final Instant startTime;

        /** 当前内容（随迭代改进） */
        private String currentContent;

        /** 当前评分 */
        private double currentScore;

        /** 前一次评分（用于检测改进） */
        private double previousScore;

        /** 当前判定 */
        private Verdict currentVerdict;

        /** 当前使用的策略 */
        private String currentStrategy;

        /** 迭代计数 */
        private final AtomicInteger iterationCount = new AtomicInteger(0);

        /** 连续无改进计数 */
        private final AtomicInteger consecutiveNoImprovement = new AtomicInteger(0);

        /** 反馈历史记录 */
        private final List<FeedbackRecord> feedbackHistory = Collections.synchronizedList(new ArrayList<>());

        /** 退出原因 */
        private String exitReason;

        /**
         * 构造函数
         *
         * @param request 反馈循环请求
         * @param startTime 开始时间
         */
        public FeedbackContext(FeedbackLoopRequest request, Instant startTime) {
            this.request = request;
            this.startTime = startTime;
            this.currentContent = request.getContent();
            this.currentScore = 0.0;
            this.previousScore = 0.0;
        }

        /**
         * 递增迭代计数
         *
         * @return 递增后的迭代计数
         */
        public int incrementIteration() {
            return iterationCount.incrementAndGet();
        }

        /**
         * 递增连续无改进计数
         *
         * @return 递增后的连续无改进计数
         */
        public int incrementConsecutiveNoImprovement() {
            return consecutiveNoImprovement.incrementAndGet();
        }

        /**
         * 重置连续无改进计数
         */
        public void resetConsecutiveNoImprovement() {
            consecutiveNoImprovement.set(0);
        }

        /**
         * 添加反馈记录
         *
         * @param record 反馈记录
         */
        public void addFeedbackRecord(FeedbackRecord record) {
            feedbackHistory.add(record);
        }

        // ==================== Getters and Setters ====================

        public FeedbackLoopRequest getRequest() {
            return request;
        }

        public Instant getStartTime() {
            return startTime;
        }

        public String getCurrentContent() {
            return currentContent;
        }

        public void setCurrentContent(String currentContent) {
            this.currentContent = currentContent;
        }

        /**
         * 更新当前内容（带长度安全检查）
         *
         * 当改进后的内容超过 MAX_CONTENT_LENGTH 时，截断内容并记录警告日志，
         * 防止反馈循环中内容无限增长导致内存溢出和LLM调用成本失控。
         *
         * @param content 改进后的内容
         */
        public void updateContent(String content) {
            if (content == null) {
                this.currentContent = null;
                return;
            }

            if (content.length() > MAX_CONTENT_LENGTH) {
                // 截断内容至最大长度，保留开头部分（包含核心改进内容）
                this.currentContent = content.substring(0, MAX_CONTENT_LENGTH)
                        + "\n\n[内容已截断：原始长度=" + content.length()
                        + "，超过上限=" + MAX_CONTENT_LENGTH + "]";
                logger.warn("反馈循环内容超过最大长度限制，已截断: 原始长度={}, 上限={}, taskId={}",
                        content.length(), MAX_CONTENT_LENGTH, request.getTaskId());
            } else {
                this.currentContent = content;
            }
        }

        public double getCurrentScore() {
            return currentScore;
        }

        public void setCurrentScore(double currentScore) {
            this.currentScore = currentScore;
        }

        public double getPreviousScore() {
            return previousScore;
        }

        public void setPreviousScore(double previousScore) {
            this.previousScore = previousScore;
        }

        public Verdict getCurrentVerdict() {
            return currentVerdict;
        }

        public void setCurrentVerdict(Verdict currentVerdict) {
            this.currentVerdict = currentVerdict;
        }

        public String getCurrentStrategy() {
            return currentStrategy;
        }

        public void setCurrentStrategy(String currentStrategy) {
            this.currentStrategy = currentStrategy;
        }

        public int getIterationCount() {
            return iterationCount.get();
        }

        public int getConsecutiveNoImprovement() {
            return consecutiveNoImprovement.get();
        }

        public List<FeedbackRecord> getFeedbackHistory() {
            return new ArrayList<>(feedbackHistory);
        }

        public String getExitReason() {
            return exitReason;
        }

        public void setExitReason(String exitReason) {
            this.exitReason = exitReason;
        }
    }
}
