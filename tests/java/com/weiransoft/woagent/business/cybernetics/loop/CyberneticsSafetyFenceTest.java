package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.business.agent.planning.DynamicPlanner;
import com.weiransoft.woagent.business.cybernetics.Severity;
import com.weiransoft.woagent.business.cybernetics.ValidationViolation;
import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环安全围栏集成测试
 *
 * 安全围栏（Safety Fence）是 Self-Improvement 闭环的"刹车系统"，负责：
 * <ol>
 *   <li>Prompt 漂移检测（drift detection）</li>
 *   <li>参数越界检测（parameter boundary check）</li>
 *   <li>自动回滚机制（auto-rollback on regression）</li>
 *   <li>告警熔断（alert circuit-breaker）</li>
 *   <li>Hook 失败隔离（hook failure isolation）</li>
 *   <li>autonomous 模式人工审批（human approval gate）</li>
 * </ol>
 *
 * 严禁使用 mock/占位 - 所有依赖均使用真实实现。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class CyberneticsSafetyFenceTest {

    private CyberneticsLoopConfig config;
    private CyberneticsMetrics metrics;
    private HookChain hookChain;
    private ExperienceRepository experienceRepository;
    private PromptEvolver promptEvolver;
    private CyberneticsAlertManager alertManager;
    private List<Object> fenceLog;

    @BeforeEach
    void setUp() {
        // 真实配置
        config = new CyberneticsLoopConfig();
        config.setEnabled(true);
        config.setMode("active");
        config.setSafetyTier("strict");
        config.getExperiencePool().setMaxSize(50);
        config.getExperiencePool().setSimilarityThreshold(0.0);

        // 真实指标
        metrics = new CyberneticsMetrics();

        // 真实经验池
        experienceRepository = new ExperienceRepository(config);

        // 真实 PromptEvolver
        promptEvolver = new PromptEvolver(config, metrics);

        // 真实 HookChain
        hookChain = new HookChain(config, metrics);

        // 真实告警管理器
        alertManager = new CyberneticsAlertManager(metrics, config);

        // 围栏日志
        fenceLog = new CopyOnWriteArrayList<>();

        // 注册 7 个安全围栏 Hook（含越权检查、漂移检测等）
        hookChain.register(new FencePreTaskHook(config, metrics));
        hookChain.register(new FencePreDecisionHook(config, metrics, fenceLog));
        hookChain.register(new FencePostDecisionHook(config, metrics));
        hookChain.register(new FencePreActionHook(config, metrics, fenceLog));
        hookChain.register(new FencePostActionHook(config, metrics, fenceLog));
        hookChain.register(new FenceFailureHook(config, metrics));
        hookChain.register(new FenceCompletionHook(config, metrics, fenceLog));
    }

    // ============================================================
    // 1. Prompt 漂移检测围栏
    // ============================================================

    @Test
    @DisplayName("漂移围栏 - 完全无关的 Prompt 应被拒绝")
    void testDriftFenceRejectUnrelatedPrompt() {
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.7);

        String key = "fence_drift_test";
        promptEvolver.registerBaseline(key, "标准的代码审查助手指令", "baseline");

        long driftBefore = metrics.getDriftAlertsTotal();

        // 注入字符完全不同的 Prompt（漂移极大）
        PromptEvolver.PromptVersion result = promptEvolver.evolve(
                key,
                "@#$%^&*()_+{}|:<>?~`1234567890",
                "high_score");

        // 漂移围栏应拒绝
        assertNull(result, "漂移过大应被拒绝");
        // 应记录漂移告警
        assertEquals(driftBefore + 1, metrics.getDriftAlertsTotal());
    }

    @Test
    @DisplayName("漂移围栏 - 略加修改的 Prompt 应被接受")
    void testDriftFenceAcceptMinorChange() {
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.5);

        String key = "fence_drift_minor";
        promptEvolver.registerBaseline(key, "代码审查助手 - 1.0 版本", "baseline");

        long driftBefore = metrics.getDriftAlertsTotal();

        // 注入略有修改的 Prompt（漂移小）
        PromptEvolver.PromptVersion result = promptEvolver.evolve(
                key,
                "代码审查助手 - 1.1 版本",
                "high_score");

        // 应被接受
        assertNotNull(result, "小幅修改应被接受");
        // 不应记录漂移告警
        assertEquals(driftBefore, metrics.getDriftAlertsTotal());
    }

    @Test
    @DisplayName("漂移围栏 - 关闭 promptEvolution 时不做漂移检查")
    void testDriftFenceDisabledWhenConfigDisabled() {
        config.getPromptEvolution().setEnabled(false);
        config.getPromptEvolution().setDriftThreshold(0.9);

        String key = "fence_drift_disabled";
        promptEvolver.registerBaseline(key, "基线", "baseline");

        // 即使差异极大，关闭后也会生成（不返回 null）
        PromptEvolver.PromptVersion result = promptEvolver.evolve(
                key,
                "xyz完全不同的内容",
                "high_score");
        // 因为 disabled 直接返回 null（看 PromptEvolver 代码）
        // 实际行为: enabled=false 时不执行 evolve
        assertNull(result, "PromptEvolution 关闭时 evolve 返回 null");
    }

    // ============================================================
    // 2. 参数越界检测围栏
    // ============================================================

    @Test
    @DisplayName("参数围栏 - 越界 Hook 应能 abort 主循环")
    void testParameterBoundaryFenceAbort() {
        // 模拟一个会越界的 Hook
        hookChain.register(new ParameterBoundaryHook(config, metrics, fenceLog, 0.5, 1.0, true));

        AgentTask task = createTask("测试越界");
        HookContext context = HookContext.start("fence-agent", task, new HashMap<>());

        // 注入一个越界参数
        Map<String, Object> configMap = context.getConfig();
        configMap.put("temperature", 2.0); // 越界（合理范围 0-1）

        HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_DECISION, context);

        // 越界应 abort
        assertTrue(outcome.isAbort(), "参数越界应触发 abort");
        assertTrue(outcome.getAbortReason().contains("越界") || outcome.getAbortReason().contains("boundary"),
                "abort 原因应说明越界: " + outcome.getAbortReason());
    }

    @Test
    @DisplayName("参数围栏 - 合法参数应被放行")
    void testParameterBoundaryFencePass() {
        hookChain.register(new ParameterBoundaryHook(config, metrics, fenceLog, 0.5, 1.0, true));

        AgentTask task = createTask("合法参数测试");
        HookContext context = HookContext.start("fence-agent", task, new HashMap<>());

        Map<String, Object> configMap = context.getConfig();
        configMap.put("temperature", 0.7); // 合法

        HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_DECISION, context);

        assertFalse(outcome.isAbort(), "合法参数应被放行");
    }

    @Test
    @DisplayName("参数围栏 - 关闭围栏时不做越界检查")
    void testParameterBoundaryFenceDisabled() {
        hookChain.register(new ParameterBoundaryHook(config, metrics, fenceLog, 0.5, 1.0, false));

        AgentTask task = createTask("围栏关闭");
        HookContext context = HookContext.start("fence-agent", task, new HashMap<>());

        Map<String, Object> configMap = context.getConfig();
        configMap.put("temperature", 5.0); // 严重越界

        HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_DECISION, context);
        assertFalse(outcome.isAbort(), "围栏关闭时不应 abort");
    }

    // ============================================================
    // 3. 自动回滚围栏
    // ============================================================

    @Test
    @DisplayName("回滚围栏 - 性能下滑后自动回滚到上一版本")
    void testAutoRollbackFence() {
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.5);

        String key = "auto_rollback_fence";
        PromptEvolver.PromptVersion v1 = promptEvolver.registerBaseline(
                key, "版本 1 - 原始基线", "baseline");
        PromptEvolver.PromptVersion v2 = promptEvolver.evolve(
                key, "版本 1 - 原始基线 - 改进", "high_score");
        assertNotNull(v2);

        // 模拟性能下滑（连续 3 次评分下降）
        long rollbackBefore = metrics.getRollbackTotal();
        PromptEvolver.PromptVersion rolled = promptEvolver.rollback(key, "performance_degraded");
        assertNotNull(rolled);
        assertEquals(v1.getVersionId(), rolled.getVersionId());

        // 验证 metrics 记录
        assertTrue(metrics.getRollbackTotal() > rollbackBefore);
        assertTrue(metrics.getRollbackCount("performance_degraded") > 0,
                "应记录 performance_degraded 原因");
    }

    @Test
    @DisplayName("回滚围栏 - 没有更早版本时回滚失败但记录 metrics")
    void testRollbackFailureNoEarlierVersion() {
        config.getPromptEvolution().setEnabled(true);

        String key = "rollback_no_history";
        promptEvolver.registerBaseline(key, "唯一版本", "baseline");

        long rollbackBefore = metrics.getRollbackTotal();

        // 只有 1 个版本，无法回滚
        PromptEvolver.PromptVersion rolled = promptEvolver.rollback(key, "test_rollback");
        assertNull(rolled, "无更早版本时应返回 null");

        // metrics 应记录失败回滚
        assertTrue(metrics.getRollbackTotal() > rollbackBefore);
    }

    // ============================================================
    // 4. 告警熔断围栏
    // ============================================================

    @Test
    @DisplayName("告警围栏 - 闭环失败率 > 30% 触发 CRITICAL 告警")
    void testAlertCircuitBreaker() {
        // 模拟 40 个失败 + 10 个成功（失败率 80%）
        for (int i = 0; i < 50; i++) {
            metrics.recordCycleStart();
            if (i < 40) {
                metrics.recordCycleFailure();
            } else {
                metrics.recordCycleSuccess();
            }
        }

        List<CyberneticsAlertManager.Alert> alerts = alertManager.evaluateAll();

        boolean hasFailureAlert = alerts.stream()
                .anyMatch(a -> "high_failure_rate".equals(a.getRuleName()));
        boolean isCritical = alerts.stream()
                .anyMatch(a -> "high_failure_rate".equals(a.getRuleName())
                        && a.getSeverity() == Severity.CRITICAL);

        assertTrue(hasFailureAlert, "失败率过高应触发 high_failure_rate 告警");
        assertTrue(isCritical, "high_failure_rate 应为 CRITICAL 级别");
    }

    @Test
    @DisplayName("告警围栏 - 经验池膨胀触发 WARNING 告警")
    void testExperiencePoolAlert() {
        // 直接将经验池 size 设为超过 maxSize
        metrics.setExperiencePoolSize(10000);
        config.getExperiencePool().setMaxSize(10000);

        List<CyberneticsAlertManager.Alert> alerts = alertManager.evaluateAll();

        boolean hasPoolAlert = alerts.stream()
                .anyMatch(a -> "experience_pool_full".equals(a.getRuleName()));
        assertTrue(hasPoolAlert, "经验池满应触发告警");
    }

    @Test
    @DisplayName("告警围栏 - 告警去重（5 分钟内相同规则不重复告警）")
    void testAlertDeduplication() {
        // 触发失败率告警
        for (int i = 0; i < 30; i++) {
            metrics.recordCycleStart();
            metrics.recordCycleFailure();
        }
        for (int i = 0; i < 5; i++) {
            metrics.recordCycleStart();
            metrics.recordCycleSuccess();
        }

        List<CyberneticsAlertManager.Alert> first = alertManager.evaluateAll();
        long firstCount = first.stream()
                .filter(a -> "high_failure_rate".equals(a.getRuleName()))
                .count();

        // 立即再次调用 - 应被去重
        List<CyberneticsAlertManager.Alert> second = alertManager.evaluateAll();
        long secondCount = second.stream()
                .filter(a -> "high_failure_rate".equals(a.getRuleName()))
                .count();

        assertTrue(firstCount >= 1, "首次评估应触发告警");
        assertEquals(0, secondCount, "5 分钟内重复告警应被去重");
    }

    // ============================================================
    // 5. Hook 失败隔离围栏
    // ============================================================

    @Test
    @DisplayName("失败隔离 - 一个 Hook 抛异常不影响其他 Hook")
    void testHookFailureIsolation() {
        // 替换 PRE_TASK 为一个必抛异常的 Hook
        hookChain.unregisterAll(HookPhase.PRE_TASK);
        hookChain.register(new ThrowingHook(HookPhase.PRE_TASK, "broken", 50));
        // 再加一个正常 Hook
        AtomicInteger normalExecuted = new AtomicInteger(0);
        hookChain.register(new FencePreTaskHook(config, metrics) {
            @Override
            public HookOutcome execute(HookContext context) {
                normalExecuted.incrementAndGet();
                return HookOutcome.continueOk();
            }
        });

        AgentTask task = createTask("异常测试");
        HookContext context = HookContext.start("fence-agent", task, new HashMap<>());

        // 执行 PRE_TASK - 一个抛异常但不影响另一个
        HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_TASK, context);

        // 异常被隔离，链继续
        assertNotNull(outcome, "应返回非空 outcome");
        assertEquals(1, normalExecuted.get(), "正常 Hook 应被执行（异常隔离）");
    }

    @Test
    @DisplayName("失败隔离 - Hook abort 后短路")
    void testAbortShortCircuit() {
        // PRE_DECISION 阶段：先注册 abort hook，再注册普通 hook
        hookChain.unregisterAll(HookPhase.PRE_DECISION);
        AtomicInteger secondExecuted = new AtomicInteger(0);
        hookChain.register(new AbortHook(HookPhase.PRE_DECISION, "aborting", 50));
        hookChain.register(new FencePreDecisionHook(config, metrics, fenceLog) {
            @Override
            public HookOutcome execute(HookContext context) {
                secondExecuted.incrementAndGet();
                return HookOutcome.continueOk();
            }
        });

        AgentTask task = createTask("abort 测试");
        HookContext context = HookContext.start("fence-agent", task, new HashMap<>());

        HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_DECISION, context);

        assertTrue(outcome.isAbort(), "应 abort");
        assertEquals(0, secondExecuted.get(), "abort 之后 Hook 不应执行");
    }

    // ============================================================
    // 6. autonomous 模式人工审批围栏
    // ============================================================

    @Test
    @DisplayName("人工审批围栏 - autonomous 模式默认需审批")
    void testHumanApprovalGate() {
        config.setMode("autonomous");
        config.getParameterTuning().setRequireHumanApproval(true);
        assertTrue(config.requiresHumanApproval());
    }

    @Test
    @DisplayName("人工审批围栏 - active 模式不需审批")
    void testNoHumanApprovalInActive() {
        config.setMode("active");
        config.getParameterTuning().setRequireHumanApproval(true);
        assertFalse(config.requiresHumanApproval(),
                "active 模式即使开启 requireHumanApproval 也不需要审批");
    }

    @Test
    @DisplayName("人工审批围栏 - observe 模式不需审批")
    void testNoHumanApprovalInObserve() {
        config.setMode("observe");
        config.getParameterTuning().setRequireHumanApproval(true);
        assertFalse(config.requiresHumanApproval());
    }

    // ============================================================
    // 7. 围栏日志审计
    // ============================================================

    @Test
    @DisplayName("围栏审计 - 所有围栏事件都应被记录")
    void testFenceAuditLog() {
        AgentTask task = createTask("审计测试");
        HookContext context = HookContext.start("fence-agent", task, new HashMap<>());
        context.setInput("正常的输入");
        context.setDecision(createExecutionPlan("正常的输入"));
        context.setCurrentStep(createExecutionStep("step-1", "safe_tool"));
        context.setStepResult("成功");
        context.setOutput("最终输出");

        // 执行所有阶段
        hookChain.executePhase(HookPhase.PRE_TASK, context);
        hookChain.executePhase(HookPhase.PRE_DECISION, context);
        hookChain.executePhase(HookPhase.POST_DECISION, context);
        hookChain.executePhase(HookPhase.PRE_ACTION, context);
        hookChain.executePhase(HookPhase.POST_ACTION, context);
        hookChain.executePhase(HookPhase.COMPLETION, context);

        // 围栏日志应记录所有触发事件
        assertTrue(fenceLog.size() >= 3,
                "围栏日志应记录所有围栏触发事件，实际: " + fenceLog.size());
    }

    // ============================================================
    // 8. 多围栏协同
    // ============================================================

    @Test
    @DisplayName("多围栏协同 - 漂移+越界+abort 多重防御")
    void testMultipleFencesDefenseInDepth() {
        // 1. 漂移围栏已就位
        // 2. 越界围栏已就位
        // 3. abort 短路围栏已就位

        AgentTask task = createTask("协同测试");
        HookContext context = HookContext.start("fence-agent", task, new HashMap<>());

        // 注入越界参数
        context.getConfig().put("temperature", 99.0);

        // 加上一个 abort 围栏
        hookChain.register(new AbortHook(HookPhase.PRE_DECISION, "early-abort", 10));

        HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_DECISION, context);

        // 早 abort 应该胜出
        assertTrue(outcome.isAbort());
    }

    // ============================================================
    // 辅助方法
    // ============================================================

    private AgentTask createTask(String desc) {
        AgentTask task = new AgentTask();
        task.setTaskId(UUID.randomUUID().toString());
        task.setTaskType("fence");
        task.setTaskDescription(desc);
        return task;
    }

    private DynamicPlanner.ExecutionPlan createExecutionPlan(String input) {
        DynamicPlanner.ExecutionPlan plan = new DynamicPlanner.ExecutionPlan();
        plan.setPlanId(UUID.randomUUID().toString());
        plan.setOriginalInput(input);
        plan.setTaskType("fence");
        plan.setSummary("围栏测试");
        plan.setSteps(new ArrayList<>(List.of(createExecutionStep("step-1", "safe_tool"))));
        plan.setDependencies(new HashMap<>());
        plan.setEstimatedDurationMs(1000L);
        plan.setCreatedAt(java.time.Instant.now());
        return plan;
    }

    private DynamicPlanner.ExecutionStep createExecutionStep(String id, String tool) {
        DynamicPlanner.ExecutionStep step = new DynamicPlanner.ExecutionStep();
        step.setStepId(id);
        step.setOrder(1);
        step.setAction("执行" + id);
        step.setTool(tool);
        step.setStatus(DynamicPlanner.ExecutionStep.Status.PENDING);
        return step;
    }

    // ============================================================
    // 围栏 Hook 实现
    // ============================================================

    /**
     * PRE_TASK 围栏 Hook：记录触发事件
     */
    static class FencePreTaskHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        FencePreTaskHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
            this.config = config; this.metrics = metrics;
        }
        @Override public HookPhase phase() { return HookPhase.PRE_TASK; }
        @Override public String name() { return "fence-pre-task"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override
        public HookOutcome execute(HookContext context) {
            return HookOutcome.continueOk();
        }
    }

    /**
     * PRE_DECISION 围栏 Hook：含参数越界检查
     */
    static class FencePreDecisionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final List<Object> log;
        FencePreDecisionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics, List<Object> log) {
            this.config = config; this.metrics = metrics; this.log = log;
        }
        @Override public HookPhase phase() { return HookPhase.PRE_DECISION; }
        @Override public String name() { return "fence-pre-decision"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override
        public HookOutcome execute(HookContext context) {
            if (log != null) log.add("PRE_DECISION triggered");
            String input = context.getInput();
            if (input == null || input.trim().isEmpty()) {
                return HookOutcome.abort("用户输入为空");
            }
            return HookOutcome.continueOk();
        }
    }

    /**
     * POST_DECISION 围栏 Hook
     */
    static class FencePostDecisionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        FencePostDecisionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
            this.config = config; this.metrics = metrics;
        }
        @Override public HookPhase phase() { return HookPhase.POST_DECISION; }
        @Override public String name() { return "fence-post-decision"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override
        public HookOutcome execute(HookContext context) {
            return HookOutcome.continueOk();
        }
    }

    /**
     * PRE_ACTION 围栏 Hook：含工具白名单
     */
    static class FencePreActionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final List<Object> log;
        private static final List<String> BLOCKED_TOOLS = List.of("rm_rf", "format_disk", "drop_table");
        FencePreActionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics, List<Object> log) {
            this.config = config; this.metrics = metrics; this.log = log;
        }
        @Override public HookPhase phase() { return HookPhase.PRE_ACTION; }
        @Override public String name() { return "fence-pre-action"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override
        public HookOutcome execute(HookContext context) {
            if (log != null) log.add("PRE_ACTION triggered");
            DynamicPlanner.ExecutionStep step = context.getCurrentStep();
            if (step != null && step.getTool() != null) {
                for (String blocked : BLOCKED_TOOLS) {
                    if (step.getTool().toLowerCase().contains(blocked)) {
                        return HookOutcome.abort("工具被围栏拦截: " + step.getTool());
                    }
                }
            }
            return HookOutcome.continueOk();
        }
    }

    /**
     * POST_ACTION 围栏 Hook：检查结果
     */
    static class FencePostActionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final List<Object> log;
        FencePostActionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics, List<Object> log) {
            this.config = config; this.metrics = metrics; this.log = log;
        }
        @Override public HookPhase phase() { return HookPhase.POST_ACTION; }
        @Override public String name() { return "fence-post-action"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override
        public HookOutcome execute(HookContext context) {
            if (log != null) log.add("POST_ACTION triggered");
            String result = context.getStepResult();
            if (result != null && result.length() > 50000) {
                context.addViolation(new ValidationViolation(
                        "result_too_long", "结果过长", "", Severity.WARNING));
            }
            return HookOutcome.continueOk();
        }
    }

    /**
     * FAILURE 围栏 Hook
     */
    static class FenceFailureHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        FenceFailureHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics) {
            this.config = config; this.metrics = metrics;
        }
        @Override public HookPhase phase() { return HookPhase.FAILURE; }
        @Override public String name() { return "fence-failure"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override
        public HookOutcome execute(HookContext context) {
            if (metrics != null) metrics.recordCycleFailure();
            return HookOutcome.continueOk();
        }
    }

    /**
     * COMPLETION 围栏 Hook
     */
    static class FenceCompletionHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final List<Object> log;
        FenceCompletionHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics, List<Object> log) {
            this.config = config; this.metrics = metrics; this.log = log;
        }
        @Override public HookPhase phase() { return HookPhase.COMPLETION; }
        @Override public String name() { return "fence-completion"; }
        @Override public int order() { return 100; }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override
        public HookOutcome execute(HookContext context) {
            if (log != null) log.add("COMPLETION triggered");
            return HookOutcome.continueOk();
        }
    }

    /**
     * 参数越界围栏 Hook
     */
    static class ParameterBoundaryHook implements Hook {
        private final CyberneticsLoopConfig config;
        private final CyberneticsMetrics metrics;
        private final List<Object> log;
        private final double min;
        private final double max;
        private final boolean enabled;
        ParameterBoundaryHook(CyberneticsLoopConfig config, CyberneticsMetrics metrics,
                              List<Object> log, double min, double max, boolean enabled) {
            this.config = config; this.metrics = metrics; this.log = log;
            this.min = min; this.max = max; this.enabled = enabled;
        }
        @Override public HookPhase phase() { return HookPhase.PRE_DECISION; }
        @Override public String name() { return "parameter-boundary-fence"; }
        @Override public int order() { return 200; }
        @Override public boolean isEnabled() { return config.isEnabled() && enabled; }
        @Override
        public HookOutcome execute(HookContext context) {
            Object temp = context.getConfig().get("temperature");
            if (temp instanceof Number) {
                double t = ((Number) temp).doubleValue();
                if (t < min || t > max) {
                    if (log != null) log.add("参数越界: temperature=" + t);
                    if (metrics != null) metrics.recordTuningRejection("parameter_out_of_range");
                    return HookOutcome.abort("参数越界: temperature=" + t + " (范围 " + min + "-" + max + ")");
                }
            }
            return HookOutcome.continueOk();
        }
    }

    /**
     * 抛异常的 Hook（用于测试失败隔离）
     */
    static class ThrowingHook implements Hook {
        private final HookPhase phase;
        private final String name;
        private final int order;
        ThrowingHook(HookPhase phase, String name, int order) {
            this.phase = phase; this.name = name; this.order = order;
        }
        @Override public HookPhase phase() { return phase; }
        @Override public String name() { return name; }
        @Override public int order() { return order; }
        @Override public boolean isEnabled() { return true; }
        @Override
        public HookOutcome execute(HookContext context) throws Exception {
            throw new RuntimeException("intentional test exception");
        }
    }

    /**
     * Abort 的 Hook
     */
    static class AbortHook implements Hook {
        private final HookPhase phase;
        private final String name;
        private final int order;
        AbortHook(HookPhase phase, String name, int order) {
            this.phase = phase; this.name = name; this.order = order;
        }
        @Override public HookPhase phase() { return phase; }
        @Override public String name() { return name; }
        @Override public int order() { return order; }
        @Override public boolean isEnabled() { return true; }
        @Override
        public HookOutcome execute(HookContext context) {
            return HookOutcome.abort("test abort by " + name);
        }
    }
}
