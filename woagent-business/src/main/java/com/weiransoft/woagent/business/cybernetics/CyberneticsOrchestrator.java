package com.weiransoft.woagent.business.cybernetics;

import com.weiransoft.woagent.business.agent.planning.DynamicPlanner;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 工程控制论三环编排器
 *
 * 负责编排战略→战术→执行的执行顺序，
 * 管理环间通信（事件驱动），处理环间异常传播。
 *
 * 三环控制模型：
 * - 战略控制环（外环）：DynamicPlanner 规划 + 复杂度评估 + 执行路径选择
 *   根据任务复杂度选择快速模式或标准模式，决定整体执行策略
 * - 战术控制环（中环）：GuardService 预验证 + 异常检测 + 补偿策略
 *   在执行前进行守护验证，检测异常模式，推荐补偿策略
 * - 执行控制环（内环）：FeedbackControlService 反馈闭环 + 检查点保存
 *   通过迭代反馈改进内容质量，保存检查点用于恢复
 *
 * 执行路径：
 * - 快速模式（复杂度≤3）：直接执行 + 基础Guard验证
 *   适用于简单任务，跳过完整的反馈闭环，仅做基础守护验证
 * - 标准模式（复杂度>3）：Guard预验证 → FeedbackControlService反馈闭环 → 检查点保存
 *   适用于复杂任务，执行完整的战术守护和反馈闭环流程
 *
 * 环间异常传播：
 * - 战术环检测到异常时，通过 Mono.onErrorResume() 传播到战略环
 * - 战略环捕获异常后，记录错误信息并返回失败结果
 *
 * 基于 trae-multi-agent 的 CyberneticsIntegration 机制，
 * 适配 WoAgent 的 Reactive 架构。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
@Service
public class CyberneticsOrchestrator {

    private static final Logger logger = LoggerFactory.getLogger(CyberneticsOrchestrator.class);

    /** 快速模式复杂度阈值：≤3 走快速路径 */
    private static final int FAST_PATH_COMPLEXITY_THRESHOLD = 3;

    /** 复杂度评分下限 */
    private static final int COMPLEXITY_MIN = 1;

    /** 复杂度评分上限 */
    private static final int COMPLEXITY_MAX = 10;

    /** 守护服务（战术控制环核心组件） */
    private final GuardService guardService;

    /** 反馈控制服务（执行控制环核心组件） */
    private final FeedbackControlService feedbackControlService;

    /** 检查点服务（执行控制环辅助组件） */
    private final CheckpointService checkpointService;

    /** 控制论配置 */
    private final CyberneticsConfig cyberneticsConfig;

    /** 策略池配置 */
    private final StrategyPoolConfig strategyPoolConfig;

    /** 模型动态选择策略（根据复杂度在 flash/pro 模型间切换） */
    private final ModelSelectionStrategy modelSelectionStrategy;

    /**
     * 复杂度评估关键词权重映射
     *
     * Key: 关键词模式（正则表达式）
     * Value: 匹配时增加的复杂度权重
     *
     * 权重设计原则：
     * - 架构/系统设计类任务复杂度最高（+3）
     * - API/接口/重构/部署类任务复杂度中等（+2）
     * - bug修复/测试类任务复杂度较低（+1）
     */
    private static final Map<Pattern, Integer> COMPLEXITY_KEYWORDS = new HashMap<>();

    static {
        // 架构/系统设计 → +3
        COMPLEXITY_KEYWORDS.put(Pattern.compile("架构|系统设计|architecture|system design", Pattern.CASE_INSENSITIVE), 3);
        // API/接口 → +2
        COMPLEXITY_KEYWORDS.put(Pattern.compile("api|接口|interface", Pattern.CASE_INSENSITIVE), 2);
        // 重构 → +2
        COMPLEXITY_KEYWORDS.put(Pattern.compile("重构|refactor|refactoring", Pattern.CASE_INSENSITIVE), 2);
        // 部署 → +2
        COMPLEXITY_KEYWORDS.put(Pattern.compile("部署|deploy|deployment|发布", Pattern.CASE_INSENSITIVE), 2);
        // bug修复 → +1
        COMPLEXITY_KEYWORDS.put(Pattern.compile("bug|修复|fix|bugfix|缺陷", Pattern.CASE_INSENSITIVE), 1);
        // 测试 → +1
        COMPLEXITY_KEYWORDS.put(Pattern.compile("测试|test|testing", Pattern.CASE_INSENSITIVE), 1);
    }

    /**
     * 构造函数 - 通过Spring依赖注入初始化
     *
     * 注意：DynamicPlanner 不通过Spring Bean注入，
     * 而是通过方法参数传入，因为它由 SmartAgent 手动实例化。
     *
     * @param guardService            守护服务
     * @param feedbackControlService  反馈控制服务
     * @param checkpointService       检查点服务
     * @param cyberneticsConfig       控制论配置
     * @param strategyPoolConfig      策略池配置
     */
    @Autowired
    public CyberneticsOrchestrator(GuardService guardService,
                                   FeedbackControlService feedbackControlService,
                                   CheckpointService checkpointService,
                                   CyberneticsConfig cyberneticsConfig,
                                   StrategyPoolConfig strategyPoolConfig,
                                   ModelSelectionStrategy modelSelectionStrategy) {
        this.guardService = guardService;
        this.feedbackControlService = feedbackControlService;
        this.checkpointService = checkpointService;
        this.cyberneticsConfig = cyberneticsConfig;
        this.strategyPoolConfig = strategyPoolConfig;
        this.modelSelectionStrategy = modelSelectionStrategy;

        logger.info("CyberneticsOrchestrator 初始化完成，快速模式阈值: {}", FAST_PATH_COMPLEXITY_THRESHOLD);
    }

    /**
     * 带控制论编排的执行方法
     *
     * 完整的三环控制编排流程：
     * 1. 参数验证：检查请求参数的有效性
     * 2. 战略环：评估复杂度 → 选择执行路径（快速/标准）
     * 3. 快速模式（复杂度≤3）：直接执行 + 基础Guard验证
     * 4. 标准模式（复杂度>3）：Guard预验证 → FeedbackControlService反馈闭环 → 检查点保存
     * 5. 返回 CyberneticsResult
     *
     * @param request        编排请求
     * @param dynamicPlanner 动态规划器（非Spring Bean，由调用方传入）
     * @return 编排结果 Mono
     */
    public Mono<CyberneticsResult> executeWithCybernetics(CyberneticsRequest request,
                                                          DynamicPlanner dynamicPlanner) {
        // 参数验证
        if (request == null || !request.isValid()) {
            return Mono.just(CyberneticsResult.failure(
                    request != null ? request.getTaskId() : "unknown",
                    "请求参数无效"));
        }

        String taskId = request.getTaskId();
        Instant startTime = Instant.now();

        logger.info("控制论三环编排启动: taskId={}, taskDescription={}, maxIterations={}, complexity={}",
                taskId, request.getTaskDescription(), request.getMaxIterations(), request.getComplexity());

        // ===== 战略控制环（外环）：评估复杂度 + 选择执行路径 =====
        int complexity = resolveComplexity(request);
        String executionPath = selectExecutionPath(complexity);
        String strategyName = strategyPoolConfig.recommendStrategy(complexity);
        // 根据复杂度动态选择模型：快速路径用 flash，标准路径用 pro
        String selectedModel = modelSelectionStrategy.selectModelByComplexity(complexity);

        logger.info("战略环决策: taskId={}, complexity={}, executionPath={}, strategy={}, model={}",
                taskId, complexity, executionPath, strategyName, selectedModel);

        // 根据执行路径选择编排流程
        if ("fast".equals(executionPath)) {
            // ===== 快速模式：直接执行 + 基础Guard验证 =====
            return executeFastPath(request, complexity, strategyName, selectedModel, startTime);
        } else {
            // ===== 标准模式：Guard预验证 → 反馈闭环 → 检查点保存 =====
            return executeStandardPath(request, complexity, strategyName, selectedModel, dynamicPlanner, startTime);
        }
    }

    /**
     * 评估任务复杂度
     *
     * 基于任务描述中的关键词评估任务复杂度（1-10）。
     * 使用预定义的关键词权重映射，匹配到的关键词累加权重，
     * 最终结果限制在1-10范围内。
     *
     * 评估逻辑：
     * 1. 基础复杂度 = 1（最低复杂度）
     * 2. 遍历关键词权重映射，匹配到关键词则累加权重
     * 3. 限制结果在 [COMPLEXITY_MIN, COMPLEXITY_MAX] 范围内
     *
     * 关键词权重：
     * - 架构/系统设计 → +3
     * - API/接口 → +2
     * - 重构 → +2
     * - 部署 → +2
     * - bug修复 → +1
     * - 测试 → +1
     *
     * @param taskDescription 任务描述文本
     * @return 任务复杂度评分（1-10）
     */
    public int assessComplexity(String taskDescription) {
        if (taskDescription == null || taskDescription.trim().isEmpty()) {
            logger.debug("任务描述为空，返回默认复杂度: {}", COMPLEXITY_MIN);
            return COMPLEXITY_MIN;
        }

        int score = COMPLEXITY_MIN;

        // 遍历关键词权重映射，匹配则累加权重
        for (Map.Entry<Pattern, Integer> entry : COMPLEXITY_KEYWORDS.entrySet()) {
            if (entry.getKey().matcher(taskDescription).find()) {
                score += entry.getValue();
                logger.debug("匹配到复杂度关键词，权重+{}，当前累计: {}", entry.getValue(), score);
            }
        }

        // 限制在 [COMPLEXITY_MIN, COMPLEXITY_MAX] 范围内
        int result = Math.max(COMPLEXITY_MIN, Math.min(COMPLEXITY_MAX, score));
        logger.debug("任务复杂度评估完成: description='{}', complexity={}", taskDescription, result);
        return result;
    }

    /**
     * 选择执行路径
     *
     * 根据任务复杂度选择执行路径：
     * - 复杂度 ≤ 3：快速路径（fast），直接执行 + 基础Guard验证
     * - 复杂度 > 3：标准路径（standard），Guard预验证 → 反馈闭环 → 检查点保存
     *
     * @param complexity 任务复杂度评分（1-10）
     * @return 执行路径标识（"fast" 或 "standard"）
     */
    public String selectExecutionPath(int complexity) {
        if (complexity <= FAST_PATH_COMPLEXITY_THRESHOLD) {
            logger.debug("复杂度 {} ≤ {}，选择快速路径", complexity, FAST_PATH_COMPLEXITY_THRESHOLD);
            return "fast";
        } else {
            logger.debug("复杂度 {} > {}，选择标准路径", complexity, FAST_PATH_COMPLEXITY_THRESHOLD);
            return "standard";
        }
    }

    /**
     * 快速模式执行
     *
     * 适用于简单任务（复杂度≤3），执行流程：
     * 1. 基础Guard验证：调用 GuardService.preValidate() 进行预验证
     * 2. 如果验证通过：直接返回成功结果
     * 3. 如果验证不通过：记录违规信息，返回带警告的结果
     *
     * 快速模式不执行完整的反馈闭环，仅做基础守护验证，
     * 以减少简单任务的执行开销。
     *
     * @param request      编排请求
     * @param complexity   任务复杂度
     * @param strategyName 使用的策略名称
     * @param startTime    开始时间
     * @return 编排结果 Mono
     */
    private Mono<CyberneticsResult> executeFastPath(CyberneticsRequest request,
                                                    int complexity,
                                                    String strategyName,
                                                    String selectedModel,
                                                    Instant startTime) {
        String taskId = request.getTaskId();

        logger.info("快速模式执行开始: taskId={}, complexity={}, strategy={}, model={}", taskId, complexity, strategyName, selectedModel);

        // 基础Guard验证
        return guardService.preValidate(request.getContent())
                .map(guardResult -> {
                    CyberneticsResult result = new CyberneticsResult();
                    result.setTaskId(taskId);
                    result.setExecutionPath("fast");
                    result.setComplexity(complexity);
                    result.setStrategyUsed(strategyName);
                    result.setSelectedModel(selectedModel);
                    result.setIterationCount(0);
                    result.setTotalExecutionTimeMs(Duration.between(startTime, Instant.now()).toMillis());

                    if (guardResult.isPassed()) {
                        // 验证通过：返回成功结果
                        result.setSuccess(true);
                        result.setVerdict(Verdict.APPROVED);
                        result.setFinalScore(100.0);
                        result.setExitReason("快速模式：Guard验证通过");
                        logger.info("快速模式执行成功: taskId={}, guard验证通过", taskId);
                    } else if (guardResult.hasSevereViolations()) {
                        // 存在严重违规：返回失败结果
                        result.setSuccess(false);
                        result.setVerdict(Verdict.REJECTED);
                        result.setFinalScore(0.0);
                        result.setExitReason("快速模式：Guard验证发现严重违规 - "
                                + guardResult.getViolationCount() + "个违规项");
                        logger.warn("快速模式Guard验证发现严重违规: taskId={}, violations={}",
                                taskId, guardResult.getViolationCount());
                    } else {
                        // 存在非严重违规：返回需要改进的结果
                        result.setSuccess(true);
                        result.setVerdict(Verdict.NEEDS_IMPROVEMENT);
                        result.setFinalScore(60.0);
                        result.setExitReason("快速模式：Guard验证发现轻微违规 - "
                                + guardResult.getViolationCount() + "个违规项");
                        logger.info("快速模式Guard验证发现轻微违规: taskId={}, violations={}",
                                taskId, guardResult.getViolationCount());
                    }

                    return result;
                })
                .onErrorResume(e -> {
                    // 战术环异常传播到战略环
                    logger.error("快速模式执行异常: taskId={}, error={}", taskId, e.getMessage(), e);
                    CyberneticsResult errorResult = new CyberneticsResult();
                    errorResult.setTaskId(taskId);
                    errorResult.setSuccess(false);
                    errorResult.setExecutionPath("fast");
                    errorResult.setComplexity(complexity);
                    errorResult.setStrategyUsed(strategyName);
                    errorResult.setSelectedModel(selectedModel);
                    errorResult.setVerdict(Verdict.REJECTED);
                    errorResult.setFinalScore(0.0);
                    errorResult.setIterationCount(0);
                    errorResult.setExitReason("快速模式执行异常: " + e.getMessage());
                    errorResult.setTotalExecutionTimeMs(Duration.between(startTime, Instant.now()).toMillis());
                    return Mono.just(errorResult);
                });
    }

    /**
     * 标准模式执行
     *
     * 适用于复杂任务（复杂度>3），执行完整的三环控制流程：
     * 1. 战术环 - Guard预验证：调用 GuardService.preValidate() 进行守护验证
     * 2. 执行环 - 反馈闭环：调用 FeedbackControlService.executeWithFeedback() 执行反馈闭环
     * 3. 执行环 - 检查点保存：调用 CheckpointService.saveCheckpoint() 保存检查点
     * 4. 战略环 - 结果汇总：汇总反馈闭环结果，生成最终编排结果
     *
     * 环间异常传播：
     * - 战术环（Guard预验证）检测到严重异常时，通过 Mono.onErrorResume() 传播到战略环
     * - 执行环（反馈闭环）异常时，同样传播到战略环处理
     *
     * @param request        编排请求
     * @param complexity     任务复杂度
     * @param strategyName   使用的策略名称
     * @param dynamicPlanner 动态规划器
     * @param startTime      开始时间
     * @return 编排结果 Mono
     */
    private Mono<CyberneticsResult> executeStandardPath(CyberneticsRequest request,
                                                        int complexity,
                                                        String strategyName,
                                                        String selectedModel,
                                                        DynamicPlanner dynamicPlanner,
                                                        Instant startTime) {
        String taskId = request.getTaskId();

        logger.info("标准模式执行开始: taskId={}, complexity={}, strategy={}, model={}", taskId, complexity, strategyName, selectedModel);

        // ===== 战术控制环（中环）：Guard预验证 =====
        return guardService.preValidate(request.getContent())
                .flatMap(guardResult -> {
                    if (guardResult.hasSevereViolations()) {
                        // 战术环检测到严重违规，传播异常到战略环
                        String errorMsg = String.format("Guard预验证发现严重违规: %d个违规项, 风险等级: %s",
                                guardResult.getViolationCount(), guardResult.getRiskLevel());
                        logger.warn("战术环拦截: taskId={}, {}", taskId, errorMsg);
                        return Mono.error(new CyberneticsException(errorMsg, guardResult));
                    }

                    logger.info("战术环Guard预验证通过: taskId={}, riskLevel={}", taskId, guardResult.getRiskLevel());

                    // ===== 执行控制环（内环）：反馈闭环 =====
                    FeedbackLoopRequest feedbackRequest = buildFeedbackLoopRequest(request, complexity);

                    return feedbackControlService.executeWithFeedback(feedbackRequest)
                            .map(feedbackResult -> {
                                // ===== 执行控制环（内环）：检查点保存 =====
                                String checkpointId = saveCheckpointAfterFeedback(
                                        taskId, feedbackResult, complexity, strategyName);

                                // ===== 战略环（外环）：结果汇总 =====
                                CyberneticsResult result = buildStandardResult(
                                        taskId, complexity, strategyName, selectedModel, feedbackResult,
                                        checkpointId, startTime);

                                logger.info("标准模式执行完成: taskId={}, success={}, score={}, verdict={}, iterations={}, time={}ms",
                                        taskId, result.isSuccess(), result.getFinalScore(),
                                        result.getVerdict(), result.getIterationCount(),
                                        result.getTotalExecutionTimeMs());

                                return result;
                            });
                })
                .onErrorResume(e -> {
                    // 环间异常传播：战术环/执行环异常传播到战略环
                    logger.error("标准模式执行异常: taskId={}, error={}", taskId, e.getMessage(), e);

                    CyberneticsResult errorResult = new CyberneticsResult();
                    errorResult.setTaskId(taskId);
                    errorResult.setSuccess(false);
                    errorResult.setExecutionPath("standard");
                    errorResult.setComplexity(complexity);
                    errorResult.setStrategyUsed(strategyName);
                    errorResult.setSelectedModel(selectedModel);
                    errorResult.setVerdict(Verdict.REJECTED);
                    errorResult.setFinalScore(0.0);
                    errorResult.setIterationCount(0);
                    errorResult.setExitReason("标准模式执行异常: " + e.getMessage());
                    errorResult.setTotalExecutionTimeMs(Duration.between(startTime, Instant.now()).toMillis());
                    return Mono.just(errorResult);
                });
    }

    /**
     * 解析任务复杂度
     *
     * 如果请求中已指定复杂度则直接使用，
     * 否则调用 assessComplexity() 自动评估。
     *
     * @param request 编排请求
     * @return 任务复杂度评分（1-10）
     */
    private int resolveComplexity(CyberneticsRequest request) {
        if (request.getComplexity() != null) {
            int complexity = Math.max(COMPLEXITY_MIN, Math.min(COMPLEXITY_MAX, request.getComplexity()));
            logger.debug("使用请求指定的复杂度: {}", complexity);
            return complexity;
        }

        // 自动评估：优先使用任务描述，其次使用内容
        String description = request.getTaskDescription();
        if (description == null || description.trim().isEmpty()) {
            description = request.getContent();
        }
        return assessComplexity(description);
    }

    /**
     * 构建反馈循环请求
     *
     * 将 CyberneticsRequest 转换为 FeedbackControlService 所需的 FeedbackLoopRequest，
     * 保留任务ID、内容、评估标准，并设置迭代限制和复杂度。
     *
     * @param request     编排请求
     * @param complexity  任务复杂度
     * @return 反馈循环请求
     */
    private FeedbackLoopRequest buildFeedbackLoopRequest(CyberneticsRequest request, int complexity) {
        return new FeedbackLoopRequest(
                request.getTaskId(),
                request.getContent(),
                request.getCriteria() != null ? request.getCriteria() : "default",
                request.getMaxIterations(),
                cyberneticsConfig.getDefaultMaxTimeMinutes(),
                cyberneticsConfig.getDefaultQualityThreshold(),
                complexity
        );
    }

    /**
     * 反馈闭环后保存检查点
     *
     * 将反馈闭环的执行结果保存为检查点，用于后续恢复和审计。
     * 检查点包含迭代次数、评分、判定结果和策略信息。
     *
     * @param taskId          任务ID
     * @param feedbackResult  反馈闭环结果
     * @param complexity      任务复杂度
     * @param strategyName    使用的策略名称
     * @return 检查点ID，保存失败返回null
     */
    private String saveCheckpointAfterFeedback(String taskId,
                                               FeedbackLoopResult feedbackResult,
                                               int complexity,
                                               String strategyName) {
        try {
            Map<String, Object> contextSnapshot = new HashMap<>();
            contextSnapshot.put("iterationCount", feedbackResult.getIterationCount());
            contextSnapshot.put("finalScore", feedbackResult.getFinalScore());
            contextSnapshot.put("verdict", feedbackResult.getVerdict() != null
                    ? feedbackResult.getVerdict().name() : "UNKNOWN");
            contextSnapshot.put("strategy", strategyName);
            contextSnapshot.put("complexity", complexity);
            contextSnapshot.put("exitReason", feedbackResult.getExitReason());

            Map<String, Object> variables = new HashMap<>();
            variables.put("executionPath", "standard");
            variables.put("strategyUsed", feedbackResult.getStrategyUsed());
            variables.put("totalExecutionTimeMs", feedbackResult.getTotalExecutionTimeMs());

            Checkpoint checkpoint = checkpointService.saveCheckpoint(
                    taskId,
                    "cybernetics-feedback-complete",
                    contextSnapshot,
                    variables
            );

            String checkpointId = checkpoint != null ? checkpoint.getCheckpointId() : null;
            logger.info("检查点保存完成: taskId={}, checkpointId={}", taskId, checkpointId);
            return checkpointId;
        } catch (Exception e) {
            logger.error("检查点保存失败: taskId={}, error={}", taskId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 构建标准模式编排结果
     *
     * 将反馈闭环的结果转换为 CyberneticsResult，
     * 汇总执行路径、复杂度、策略、评分、判定、迭代次数等信息。
     *
     * @param taskId          任务ID
     * @param complexity      任务复杂度
     * @param strategyName    使用的策略名称
     * @param feedbackResult  反馈闭环结果
     * @param checkpointId    检查点ID（可选）
     * @param startTime       开始时间
     * @return 编排结果
     */
    private CyberneticsResult buildStandardResult(String taskId,
                                                  int complexity,
                                                  String strategyName,
                                                  String selectedModel,
                                                  FeedbackLoopResult feedbackResult,
                                                  String checkpointId,
                                                  Instant startTime) {
        CyberneticsResult result = new CyberneticsResult();
        result.setTaskId(taskId);
        result.setExecutionPath("standard");
        result.setComplexity(complexity);
        result.setSelectedModel(selectedModel);
        result.setStrategyUsed(feedbackResult.getStrategyUsed() != null
                ? feedbackResult.getStrategyUsed() : strategyName);
        result.setFinalScore(feedbackResult.getFinalScore());
        result.setVerdict(feedbackResult.getVerdict());
        result.setIterationCount(feedbackResult.getIterationCount());
        result.setFeedbackHistory(feedbackResult.getFeedbackHistory());
        result.setCheckpointId(checkpointId);
        result.setExitReason(feedbackResult.getExitReason());
        result.setTotalExecutionTimeMs(Duration.between(startTime, Instant.now()).toMillis());

        // 判定成功条件：反馈闭环的判定为通过
        result.setSuccess(feedbackResult.getVerdict() != null
                && feedbackResult.getVerdict().isPassing());

        return result;
    }

    /**
     * 控制论异常
     *
     * 用于环间异常传播，当战术环（Guard预验证）检测到严重违规时抛出，
     * 携带 GuardValidationResult 供战略环进行异常处理决策。
     */
    public static class CyberneticsException extends RuntimeException {

        /** Guard验证结果（可选，战术环异常时携带） */
        private final GuardValidationResult guardResult;

        /**
         * 构造函数
         *
         * @param message     异常消息
         * @param guardResult Guard验证结果
         */
        public CyberneticsException(String message, GuardValidationResult guardResult) {
            super(message);
            this.guardResult = guardResult;
        }

        /**
         * 构造函数
         *
         * @param message 异常消息
         */
        public CyberneticsException(String message) {
            super(message);
            this.guardResult = null;
        }

        /**
         * 获取Guard验证结果
         *
         * @return Guard验证结果，可能为null
         */
        public GuardValidationResult getGuardResult() {
            return guardResult;
        }
    }
}
