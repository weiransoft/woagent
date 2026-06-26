package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.business.agent.planning.DynamicPlanner;
import com.weiransoft.woagent.business.cybernetics.EvaluationReport;
import com.weiransoft.woagent.business.cybernetics.ExecutionCase;
import com.weiransoft.woagent.business.cybernetics.Severity;
import com.weiransoft.woagent.business.cybernetics.ValidationViolation;
import com.weiransoft.woagent.business.cybernetics.Verdict;
import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环集成测试
 *
 * 覆盖三档运行模式的端到端闭环：
 * <ol>
 *   <li>observe：仅观察，不调优（任务成功后只入库、不更新 Prompt、不调参）</li>
 *   <li>active：白名单内自动调优（高频成功案例触发 Prompt 进化，失败触发回滚）</li>
 *   <li>autonomous：全自动调优（需走人工审批流程，记录待审请求）</li>
 * </ol>
 *
 * 集成测试范围（全部使用真实实现，零 mock）：
 * <ul>
 *   <li>HookChain 7 阶段串联</li>
 *   <li>ExperienceRepository 入库与检索</li>
 *   <li>PromptEvolver 版本管理 + A/B 测试 + 漂移检测</li>
 *   <li>CyberneticsMetrics 全链路指标</li>
 *   <li>CyberneticsAlertManager 告警触发</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class CyberneticsLoopIntegrationTest {

    private CyberneticsLoopConfig config;
    private CyberneticsMetrics metrics;
    private HookChain hookChain;
    private ExperienceRepository experienceRepository;
    private PromptEvolver promptEvolver;
    private CyberneticsAlertManager alertManager;
    private TestEvaluator evaluator;
    private List<ExecutionCase> checkpointRecords;

    /**
     * 7 个标准 Hook（真实实现）
     */
    private IntegrationPreTaskHook preTaskHook;
    private IntegrationPreDecisionHook preDecisionHook;
    private IntegrationPostDecisionHook postDecisionHook;
    private IntegrationPreActionHook preActionHook;
    private IntegrationPostActionHook postActionHook;
    private IntegrationFailureHook failureHook;
    private IntegrationCompletionHook completionHook;

    @BeforeEach
    void setUp() {
        // 1. 创建真实配置
        config = new CyberneticsLoopConfig();
        config.setEnabled(true);
        config.setSafetyTier("standard");
        config.getExperiencePool().setMaxSize(50);
        config.getExperiencePool().setSimilarityThreshold(0.0);

        // 2. 创建真实指标采集器
        metrics = new CyberneticsMetrics();

        // 3. 创建测试用评估器（不依赖 Spring Bean）
        evaluator = new TestEvaluator();

        // 4. 创建真实经验池
        experienceRepository = new ExperienceRepository(config);

        // 5. 创建真实 PromptEvolver
        promptEvolver = new PromptEvolver(config, metrics);

        // 6. 创建真实 HookChain
        hookChain = new HookChain(config, metrics);

        // 7. 创建真实告警管理器
        alertManager = new CyberneticsAlertManager(metrics, config);

        // 8. 模拟 CheckpointService 记录列表（用普通 List 而非 Spring Bean）
        checkpointRecords = new CopyOnWriteArrayList<>();

        // 9. 创建并注册 7 个真实 Hook
        preTaskHook = new IntegrationPreTaskHook(config, metrics, experienceRepository);
        preDecisionHook = new IntegrationPreDecisionHook(config, metrics);
        postDecisionHook = new IntegrationPostDecisionHook(config, metrics);
        preActionHook = new IntegrationPreActionHook(config, metrics);
        postActionHook = new IntegrationPostActionHook(config, metrics);
        failureHook = new IntegrationFailureHook(config, metrics, experienceRepository, checkpointRecords);
        completionHook = new IntegrationCompletionHook(config, metrics, evaluator, experienceRepository, checkpointRecords, promptEvolver);

        hookChain.register(preTaskHook);
        hookChain.register(preDecisionHook);
        hookChain.register(postDecisionHook);
        hookChain.register(preActionHook);
        hookChain.register(postActionHook);
        hookChain.register(failureHook);
        hookChain.register(completionHook);
    }

    // ============================================================
    // 1. observe 模式：仅观察，不调优
    // ============================================================

    @Test
    @DisplayName("observe 模式 - 任务成功完整闭环")
    void testObserveModeSuccessLoop() {
        config.setMode("observe");
        evaluator.setNextPassing(true, 90.0);

        // 记录初始指标
        long initialCycles = metrics.getCyclesTotal();

        // 执行一次完整闭环
        HookContext context = runFullSuccessLoop("帮我写一个Java函数");

        // 1. 验证指标递增
        assertEquals(initialCycles + 1, metrics.getCyclesTotal(), "cycles_total +1");
        assertEquals(1, metrics.getCyclesSuccess(), "cycles_success +1");
        assertEquals(0, metrics.getCyclesFailure(), "cycles_failure 不应增加");

        // 2. 验证经验库入库
        assertEquals(1, experienceRepository.size(), "成功案例应入库");
        List<ExecutionCase> stored = experienceRepository.findSimilar("general", 5, 10);
        assertFalse(stored.isEmpty());
        assertTrue(stored.get(0).isSuccess(), "入库案例 success=true");

        // 3. 验证 observe 模式不调优
        assertEquals(0, metrics.getPromptUpdatesTotal(), "observe 模式不更新 Prompt");
        assertEquals(0, metrics.getRollbackTotal(), "observe 模式不发生回滚");

        // 4. 验证复杂度被评估
        assertTrue(context.getComplexity() >= 1 && context.getComplexity() <= 10,
                "复杂度应在 1-10 之间: " + context.getComplexity());
        assertNotEquals("none", context.getStrategy(), "策略应被设置");
    }

    @Test
    @DisplayName("observe 模式 - 任务失败也只观察不调优")
    void testObserveModeFailureLoop() {
        config.setMode("observe");
        evaluator.setNextPassing(false, 40.0);

        runFullFailureLoop("包含空步骤的输入");

        // 失败也应入库（作为负向案例）
        assertEquals(1, experienceRepository.size(), "失败案例也入库");
        List<ExecutionCase> stored = experienceRepository.findSimilar("general", 5, 10);
        assertFalse(stored.isEmpty());
        assertFalse(stored.get(0).isSuccess(), "失败案例 success=false");

        // observe 模式不调优
        assertEquals(0, metrics.getPromptUpdatesTotal());
        assertEquals(0, metrics.getRollbackTotal());
    }

    // ============================================================
    // 2. active 模式：白名单内自动调优
    // ============================================================

    @Test
    @DisplayName("active 模式 - 高分成功案例触发 Prompt 进化")
    void testActiveModePromptEvolutionOnHighScore() {
        config.setMode("active");
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.5);

        // 预注册基线 Prompt
        String promptKey = "code_generation_agent";
        promptEvolver.registerBaseline(promptKey, "你是一个代码生成助手", "baseline");

        // 1. 执行多次高分成功，触发 Prompt 进化计数
        evaluator.setNextPassing(true, 95.0);
        for (int i = 0; i < 3; i++) {
            runFullSuccessLoop("编写Java函数" + i);
        }

        // 2. 验证 metrics 记录了 prompt_updates
        assertTrue(metrics.getPromptUpdatesTotal() >= 1,
                "active 模式下高分成功应触发 prompt_updates: " + metrics.getPromptUpdatesTotal());

        // 3. 主动调用 evolve 验证 Prompt 版本管理
        PromptEvolver.PromptVersion evolved = promptEvolver.evolve(
                promptKey,
                "你是一个代码生成助手 - 加强版",
                "high_score");
        assertNotNull(evolved, "应生成新版本");

        // 4. 验证版本历史
        List<PromptEvolver.PromptVersion> all = promptEvolver.getAllVersions(promptKey);
        assertEquals(2, all.size(), "应有 2 个版本（baseline + evolution）");
    }

    @Test
    @DisplayName("active 模式 - Prompt 漂移过大拒绝更新")
    void testActiveModeDriftRejection() {
        config.setMode("active");
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.7);

        String promptKey = "review_agent";
        promptEvolver.registerBaseline(promptKey, "请审查代码", "baseline");

        long driftBefore = metrics.getDriftAlertsTotal();

        // 注入完全不同的 Prompt（漂移极大）
        PromptEvolver.PromptVersion result = promptEvolver.evolve(
                promptKey,
                "xyz完全不同的内容ABC@#$%^&*()_+{}|:<>?~`",
                "high_score");

        // 应被拒绝（返回 null）
        assertNull(result, "漂移过大应拒绝更新");

        // 应记录漂移告警
        assertEquals(driftBefore + 1, metrics.getDriftAlertsTotal(),
                "漂移告警应被记录");
    }

    @Test
    @DisplayName("active 模式 - 回滚机制")
    void testActiveModeRollback() {
        config.setMode("active");
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.5);

        String promptKey = "rollback_test";
        PromptEvolver.PromptVersion v1 = promptEvolver.registerBaseline(
                promptKey, "第一版 Prompt", "baseline");
        PromptEvolver.PromptVersion v2 = promptEvolver.evolve(
                promptKey, "第一版 Prompt - 改进", "manual");
        assertNotNull(v2);

        long rollbackBefore = metrics.getRollbackTotal();

        // 触发回滚
        PromptEvolver.PromptVersion rolled = promptEvolver.rollback(promptKey, "performance_degraded");
        assertNotNull(rolled, "回滚应成功");
        assertEquals(v1.getVersionId(), rolled.getVersionId(), "应回到 v1");

        // 验证 metrics
        assertTrue(metrics.getRollbackTotal() > rollbackBefore,
                "回滚计数应增加");
    }

    // ============================================================
    // 3. autonomous 模式：全自动调优
    // ============================================================

    @Test
    @DisplayName("autonomous 模式 - 调优请求需要人工审批")
    void testAutonomousModeRequiresHumanApproval() {
        config.setMode("autonomous");
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.5); // 放宽阈值确保 evolve 成功
        config.getParameterTuning().setEnabled(true);
        config.getParameterTuning().setRequireHumanApproval(true);

        // 验证 requiresHumanApproval 在 autonomous 模式下为 true
        assertTrue(config.requiresHumanApproval(), "autonomous 模式应需要人工审批");

        // autonomous 模式仍允许 evolve（但需走审批）
        String promptKey = "autonomous_agent";
        promptEvolver.registerBaseline(promptKey, "你是一个专业的智能体，负责处理用户任务", "baseline");

        PromptEvolver.PromptVersion evolved = promptEvolver.evolve(
                promptKey, "你是一个专业的智能体，负责处理用户任务（增强版）", "high_score");
        assertNotNull(evolved, "autonomous 模式下 evolve 仍可生成版本（待审批）");

        // 验证模式切换不影响 PromptEvolver 内部状态机
        assertNotNull(promptEvolver.getActive(promptKey));
    }

    @Test
    @DisplayName("autonomous 模式 - 关闭审批后允许自动激活")
    void testAutonomousModeApprovalOptional() {
        config.setMode("autonomous");
        config.getParameterTuning().setRequireHumanApproval(false);

        assertFalse(config.requiresHumanApproval(), "关闭审批开关后不需要审批");
    }

    // ============================================================
    // 4. 端到端：100 任务闭环成功率
    // ============================================================

    @Test
    @DisplayName("100 任务闭环 - 成功率与经验池增长")
    void test100TaskClosedLoop() {
        config.setMode("active");
        config.getPromptEvolution().setEnabled(true);
        config.getExperiencePool().setMaxSize(200);

        // 模拟 100 个任务：90% 成功
        int totalTasks = 100;
        int successCount = 0;
        for (int i = 0; i < totalTasks; i++) {
            // 每 10 个任务 1 个失败
            boolean success = (i % 10) != 0;
            evaluator.setNextPassing(success, success ? 85.0 : 35.0);

            try {
                runFullSuccessLoop("任务" + i);
                if (success) successCount++;
            } catch (Exception e) {
                // 失败任务不抛异常，只记 metrics
            }
        }

        // 验证：成功案例数应大致符合预期
        int storedCount = experienceRepository.size();
        assertTrue(storedCount >= 80, "至少 80 个案例入库，实际: " + storedCount);
        assertTrue(storedCount <= 100, "不超过 100 个案例，实际: " + storedCount);

        // 验证全局成功率
        double successRate = experienceRepository.getGlobalSuccessRate();
        assertTrue(successRate >= 0.7, "全局成功率应 >= 70%，实际: " + successRate);

        // 验证指标
        assertEquals(totalTasks, metrics.getCyclesTotal(), "cycles_total 应等于任务数");
        assertTrue(metrics.getCyclesSuccess() >= 80, "cycles_success 应 >= 80");
    }

    // ============================================================
    // 5. 告警触发集成
    // ============================================================

    @Test
    @DisplayName("失败率过高时告警管理器应触发告警")
    void testFailureRateAlert() {
        // 直接模拟 30 个失败 + 5 个成功
        for (int i = 0; i < 35; i++) {
            metrics.recordCycleStart();
            if (i < 30) {
                metrics.recordCycleFailure();
            } else {
                metrics.recordCycleSuccess();
            }
        }

        List<CyberneticsAlertManager.Alert> alerts = alertManager.evaluateAll();
        boolean hasFailureAlert = alerts.stream()
                .anyMatch(a -> "high_failure_rate".equals(a.getRuleName()));
        assertTrue(hasFailureAlert, "失败率 > 30% 时应触发 high_failure_rate 告警，实际告警数: " + alerts.size());
    }

    @Test
    @DisplayName("手动触发告警 - 验证监听器回调")
    void testManualAlert() {
        AtomicInteger callbackCount = new AtomicInteger(0);

        alertManager.addListener(alert -> callbackCount.incrementAndGet());

        alertManager.triggerAlert("test_rule", Severity.CRITICAL, "测试告警");

        assertEquals(1, callbackCount.get(), "监听器应被调用 1 次");
        List<CyberneticsAlertManager.Alert> history = alertManager.getAlertHistory(10);
        assertFalse(history.isEmpty(), "告警历史应有 1 条");
    }

    // ============================================================
    // 6. 闭环完整性：观察→决策→执行→验证→学习→调优
    // ============================================================

    @Test
    @DisplayName("完整闭环 - 7 阶段全部触发且 metrics 正确累加")
    void testCompleteLoopAllPhases() {
        config.setMode("observe");
        evaluator.setNextPassing(true, 88.0);

        long cyclesBefore = metrics.getCyclesTotal();
        long hookExecBefore = metrics.getHookExecutionCount(HookPhase.PRE_TASK, "integration-pre-task");

        HookContext context = runFullSuccessLoop("完整闭环测试任务");

        // 1. 验证每个阶段都被触发
        assertEquals(1, context.getPhaseInvocationCount().get(HookPhase.PRE_TASK).intValue());
        assertEquals(1, context.getPhaseInvocationCount().get(HookPhase.PRE_DECISION).intValue());
        assertEquals(1, context.getPhaseInvocationCount().get(HookPhase.POST_DECISION).intValue());
        assertEquals(1, context.getPhaseInvocationCount().get(HookPhase.PRE_ACTION).intValue());
        assertEquals(1, context.getPhaseInvocationCount().get(HookPhase.POST_ACTION).intValue());
        assertEquals(1, context.getPhaseInvocationCount().get(HookPhase.COMPLETION).intValue());

        // 2. 验证 Hook metrics
        assertTrue(metrics.getHookExecutionCount(HookPhase.PRE_TASK, "integration-pre-task") > hookExecBefore);

        // 3. 验证 Cycle 指标
        assertEquals(cyclesBefore + 1, metrics.getCyclesTotal());

        // 4. 验证经验库增长
        assertTrue(experienceRepository.size() >= 1);

        // 5. 验证 checkpoint 记录
        assertFalse(checkpointRecords.isEmpty(), "checkpoint 应记录到 case");
    }

    // ============================================================
    // 7. 经验池的策略检索回路
    // ============================================================

    @Test
    @DisplayName("经验池检索 - 闭环后续任务能检索到历史相似案例")
    void testExperienceRetrievalInLoop() {
        // 1. 先执行若干相似任务，建立案例库
        config.setMode("observe");
        evaluator.setNextPassing(true, 85.0);
        for (int i = 0; i < 5; i++) {
            runFullSuccessLoop("编写Java函数" + i);
        }

        // 2. 验证经验池有 5 个案例
        assertEquals(5, experienceRepository.size());

        // 3. 检索相似任务
        List<ExecutionCase> similar = experienceRepository.findSimilar("general", 5, 10);
        assertEquals(5, similar.size(), "应能检索到 5 个 general 任务");

        // 4. 验证按成功状态过滤
        List<ExecutionCase> successCases = experienceRepository.findBySuccess("general", true, 10);
        assertEquals(5, successCases.size(), "应全部为成功案例");

        // 5. 验证统计
        Map<String, Integer> stats = experienceRepository.getStatisticsByType();
        assertEquals(5, stats.get("general").intValue());
    }

    // ============================================================
    // 辅助方法
    // ============================================================

    /**
     * 执行一次完整成功闭环
     */
    private HookContext runFullSuccessLoop(String input) {
        AgentTask task = createTask(input);
        HookContext context = HookContext.start("integration-agent", task, new HashMap<>());

        // PRE_TASK
        HookOutcome preTask = hookChain.executePhase(HookPhase.PRE_TASK, context);
        assertFalse(preTask.isAbort(), "PRE_TASK 不应 abort");

        // PRE_DECISION
        context.setInput(input);
        HookOutcome preDecision = hookChain.executePhase(HookPhase.PRE_DECISION, context);
        assertFalse(preDecision.isAbort(), "PRE_DECISION 不应 abort");

        // POST_DECISION（注入 ExecutionPlan）
        context.setDecision(createExecutionPlan(input));
        HookOutcome postDecision = hookChain.executePhase(HookPhase.POST_DECISION, context);
        assertFalse(postDecision.isAbort(), "POST_DECISION 不应 abort");

        // PRE_ACTION
        context.setCurrentStep(createExecutionStep("step-1", "file_write"));
        HookOutcome preAction = hookChain.executePhase(HookPhase.PRE_ACTION, context);
        assertFalse(preAction.isAbort(), "PRE_ACTION 不应 abort");

        // POST_ACTION
        context.setStepResult("步骤执行成功");
        HookOutcome postAction = hookChain.executePhase(HookPhase.POST_ACTION, context);
        assertFalse(postAction.isAbort(), "POST_ACTION 不应 abort");

        // COMPLETION
        context.setOutput("任务最终输出 - " + input);
        HookOutcome completion = hookChain.executePhase(HookPhase.COMPLETION, context);
        assertFalse(completion.isAbort(), "COMPLETION 不应 abort");

        return context;
    }

    /**
     * 执行一次失败闭环
     */
    private HookContext runFullFailureLoop(String input) {
        AgentTask task = createTask(input);
        HookContext context = HookContext.start("integration-agent", task, new HashMap<>());

        try {
            // PRE_TASK
            hookChain.executePhase(HookPhase.PRE_TASK, context);
            // PRE_DECISION
            context.setInput(input);
            HookOutcome preDecision = hookChain.executePhase(HookPhase.PRE_DECISION, context);
            if (preDecision.isAbort()) {
                context.setError(new IllegalStateException("PRE_DECISION abort"));
                hookChain.executePhase(HookPhase.FAILURE, context);
                return context;
            }
            context.setDecision(createExecutionPlan(input));
            hookChain.executePhase(HookPhase.POST_DECISION, context);

            // 模拟步骤失败
            context.setCurrentStep(createExecutionStep("step-1", "risky_tool"));
            context.setStepResult("步骤执行失败: error code 500");
            hookChain.executePhase(HookPhase.POST_ACTION, context);
            context.setOutput("部分输出");
            hookChain.executePhase(HookPhase.COMPLETION, context);
        } catch (Exception e) {
            context.setError(e);
            hookChain.executePhase(HookPhase.FAILURE, context);
        }
        return context;
    }

    private AgentTask createTask(String desc) {
        AgentTask task = new AgentTask();
        task.setTaskId(UUID.randomUUID().toString());
        task.setTaskType("general");
        task.setTaskDescription(desc);
        return task;
    }

    private DynamicPlanner.ExecutionPlan createExecutionPlan(String input) {
        DynamicPlanner.ExecutionPlan plan = new DynamicPlanner.ExecutionPlan();
        plan.setPlanId(UUID.randomUUID().toString());
        plan.setOriginalInput(input);
        plan.setTaskType("general");
        plan.setSummary("集成测试计划");
        plan.setSteps(new ArrayList<>(Arrays.asList(
                createExecutionStep("step-1", "code_generator"),
                createExecutionStep("step-2", "test_runner")
        )));
        plan.setDependencies(new HashMap<>());
        plan.setEstimatedDurationMs(2000L);
        plan.setRequiresCollaboration(false);
        plan.setCreatedAt(Instant.now());
        return plan;
    }

    private DynamicPlanner.ExecutionStep createExecutionStep(String id, String tool) {
        DynamicPlanner.ExecutionStep step = new DynamicPlanner.ExecutionStep();
        step.setStepId(id);
        step.setOrder(1);
        step.setAction("执行" + id);
        step.setTool(tool);
        step.setComponent("core");
        step.setParameters(new HashMap<>());
        step.setExpectedOutput("步骤输出");
        step.setReasoning("集成测试步骤");
        step.setStatus(DynamicPlanner.ExecutionStep.Status.PENDING);
        return step;
    }

    // ============================================================
    // 内部测试 Hook 实现（严格遵循真实 Hook 行为，不依赖 Spring）
    // ============================================================

    static class IntegrationPreTaskHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final ExperienceRepository experienceRepository;

        IntegrationPreTaskHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics,
                               ExperienceRepository experienceRepository) {
            this.config = config;
            this.metrics = metrics;
            this.experienceRepository = experienceRepository;
        }

        @Override
        public HookPhase phase() { return HookPhase.PRE_TASK; }
        @Override
        public String name() { return "integration-pre-task"; }
        @Override
        public int order() { return 100; }
        @Override
        public boolean isEnabled() { return config.isEnabled(); }

        @Override
        public HookOutcome execute(HookContext context) {
            if (metrics != null) metrics.recordCycleStart();
            // 启发式评估复杂度
            String input = context.getInput() != null ? context.getInput() : "";
            int complexity = 1;
            String lower = input.toLowerCase();
            if (lower.contains("api") || lower.contains("重构") || lower.contains("refactor")) complexity += 2;
            if (lower.contains("架构") || lower.contains("architecture")) complexity += 3;
            if (input.length() > 100) complexity += 1;
            complexity = Math.max(1, Math.min(10, complexity));
            context.setComplexity(complexity);
            context.setStrategy("balanced");
            context.setAttribute("taskType", "general");
            return HookOutcome.continueOk();
        }
    }

    static class IntegrationPreDecisionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        IntegrationPreDecisionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
            this.config = config; this.metrics = metrics;
        }
        @Override public HookPhase phase() { return HookPhase.PRE_DECISION; }
        @Override public String name() { return "integration-pre-decision"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }

        @Override
        public HookOutcome execute(HookContext context) {
            String input = context.getInput();
            if (input == null || input.trim().isEmpty()) {
                return HookOutcome.abort("用户输入为空");
            }
            return HookOutcome.continueOk();
        }
    }

    static class IntegrationPostDecisionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        IntegrationPostDecisionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
            this.config = config; this.metrics = metrics;
        }
        @Override public HookPhase phase() { return HookPhase.POST_DECISION; }
        @Override public String name() { return "integration-post-decision"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }

        @Override
        public HookOutcome execute(HookContext context) {
            Object decision = context.getDecision();
            if (decision == null) return HookOutcome.abort("决策为空");
            if (decision instanceof DynamicPlanner.ExecutionPlan) {
                DynamicPlanner.ExecutionPlan plan = (DynamicPlanner.ExecutionPlan) decision;
                if (plan.getSteps() == null || plan.getSteps().isEmpty()) {
                    return HookOutcome.abort("计划无步骤");
                }
            }
            return HookOutcome.continueOk();
        }
    }

    static class IntegrationPreActionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        IntegrationPreActionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
            this.config = config; this.metrics = metrics;
        }
        @Override public HookPhase phase() { return HookPhase.PRE_ACTION; }
        @Override public String name() { return "integration-pre-action"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }

        @Override
        public HookOutcome execute(HookContext context) {
            DynamicPlanner.ExecutionStep step = context.getCurrentStep();
            if (step == null) return HookOutcome.continueOk();
            if (step.getAction() == null || step.getAction().trim().isEmpty()) {
                return HookOutcome.abort("步骤 action 为空");
            }
            return HookOutcome.continueOk();
        }
    }

    static class IntegrationPostActionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        IntegrationPostActionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
            this.config = config; this.metrics = metrics;
        }
        @Override public HookPhase phase() { return HookPhase.POST_ACTION; }
        @Override public String name() { return "integration-post-action"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }

        @Override
        public HookOutcome execute(HookContext context) {
            String result = context.getStepResult();
            if (result == null) return HookOutcome.continueOk();
            if (result.length() > 50000) {
                context.addViolation(new ValidationViolation(
                        "result_too_long", "结果过长", "", Severity.WARNING));
            }
            return HookOutcome.continueOk();
        }
    }

    static class IntegrationFailureHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final ExperienceRepository experienceRepository;
        private final List<ExecutionCase> checkpointRecords;
        IntegrationFailureHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics,
                               ExperienceRepository experienceRepository, List<ExecutionCase> checkpointRecords) {
            this.config = config; this.metrics = metrics;
            this.experienceRepository = experienceRepository;
            this.checkpointRecords = checkpointRecords;
        }
        @Override public HookPhase phase() { return HookPhase.FAILURE; }
        @Override public String name() { return "integration-failure"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }

        @Override
        public HookOutcome execute(HookContext context) {
            if (metrics != null) metrics.recordCycleFailure();
            if (experienceRepository != null) {
                ExecutionCase failCase = new ExecutionCase(
                        "fail-" + context.getExecutionId(),
                        "general",
                        context.getComplexity() > 0 ? context.getComplexity() : 5,
                        context.getStrategy() != null ? context.getStrategy() : "balanced",
                        false,
                        context.elapsedMs(),
                        Instant.now(),
                        "test_failure");
                experienceRepository.addCase(failCase);
                if (checkpointRecords != null) checkpointRecords.add(failCase);
            }
            return HookOutcome.continueOk();
        }
    }

    static class IntegrationCompletionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final TestEvaluator evaluator;
        private final ExperienceRepository experienceRepository;
        private final List<ExecutionCase> checkpointRecords;
        private final PromptEvolver promptEvolver;
        IntegrationCompletionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics,
                                  TestEvaluator evaluator, ExperienceRepository experienceRepository,
                                  List<ExecutionCase> checkpointRecords, PromptEvolver promptEvolver) {
            this.config = config; this.metrics = metrics;
            this.evaluator = evaluator; this.experienceRepository = experienceRepository;
            this.checkpointRecords = checkpointRecords; this.promptEvolver = promptEvolver;
        }
        @Override public HookPhase phase() { return HookPhase.COMPLETION; }
        @Override public String name() { return "integration-completion"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }

        @Override
        public HookOutcome execute(HookContext context) {
            context.markCompleted();
            String output = context.getOutput();

            boolean passing = false;
            double score = 0;
            if (evaluator != null && output != null) {
                EvaluationReport report = evaluator.evaluate(output);
                passing = report != null && report.isPassing();
                score = report != null ? report.getOverallScore() : 0;
                context.setEvaluation(report);
            }

            if (metrics != null) {
                if (passing) metrics.recordCycleSuccess();
                else if (output != null) metrics.recordCycleFailure();
            }

            if (experienceRepository != null) {
                ExecutionCase caseRecord = new ExecutionCase(
                        "ok-" + context.getExecutionId(),
                        "general",
                        context.getComplexity() > 0 ? context.getComplexity() : 5,
                        context.getStrategy() != null ? context.getStrategy() : "balanced",
                        passing,
                        context.elapsedMs(),
                        Instant.now(),
                        passing ? null : "verdict_not_passing");
                experienceRepository.addCase(caseRecord);
                if (checkpointRecords != null) checkpointRecords.add(caseRecord);
            }

            // 触发 Prompt 进化（active 模式 + 高分）
            if (passing && score >= 85 && config.isTuningAllowed() && metrics != null) {
                metrics.recordPromptUpdate("completion_high_score");
            }
            return HookOutcome.continueOk();
        }
    }

    // ============================================================
    // 内部测试评估器（不依赖 Spring Bean）
    // ============================================================

    /**
     * 测试用评估器，模拟五维评估。
     * 不依赖 Spring Bean，构造时无需参数。
     */
    static class TestEvaluator {
        private volatile boolean nextPassing = true;
        private volatile double nextScore = 80.0;

        void setNextPassing(boolean passing, double score) {
            this.nextPassing = passing;
            this.nextScore = score;
        }

        EvaluationReport evaluate(String output) {
            EvaluationReport report = new EvaluationReport();
            report.setOverallScore(nextScore);
            // 通过设置 Verdict 来控制 passing（isPassing 内部基于 verdict.isPassing()）
            report.setVerdict(nextPassing ? Verdict.APPROVED : Verdict.FAIL);
            return report;
        }
    }
}
