package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环 HookChain 单元测试
 *
 * 覆盖：
 * 1. Hook 注册 / 注销
 * 2. 按 phase 触发
 * 3. Hook 异常隔离
 * 4. Hook abort 短路
 * 5. 排序与配置联动
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class HookChainTest {

    private CyberneticsLoopConfig config;
    private CyberneticsMetrics metrics;
    private HookChain chain;

    @BeforeEach
    void setUp() {
        config = new CyberneticsLoopConfig();
        config.setEnabled(true);
        config.setMode("observe");
        metrics = new CyberneticsMetrics();
        chain = new HookChain(config, metrics);
    }

    @Test
    @DisplayName("新链应包含 7 个阶段且初始为空")
    void testInitialState() {
        assertEquals(7, chain.phaseStats().size());
        assertEquals(0, chain.size());
        for (HookPhase phase : HookPhase.values()) {
            assertEquals(0, chain.getHooks(phase).size());
        }
    }

    @Test
    @DisplayName("注册和注销 Hook")
    void testRegisterUnregister() {
        TestHook hook1 = new TestHook(HookPhase.PRE_TASK, "hook1", 100);
        TestHook hook2 = new TestHook(HookPhase.PRE_TASK, "hook2", 50);
        chain.register(hook1);
        chain.register(hook2);
        assertEquals(2, chain.getHooks(HookPhase.PRE_TASK).size());

        // 验证按 order 升序
        assertEquals(hook2, chain.getHooks(HookPhase.PRE_TASK).get(0));
        assertEquals(hook1, chain.getHooks(HookPhase.PRE_TASK).get(1));

        chain.unregister(hook1);
        assertEquals(1, chain.getHooks(HookPhase.PRE_TASK).size());
    }

    @Test
    @DisplayName("按阶段执行 Hook")
    void testExecutePhase() {
        AtomicInteger counter = new AtomicInteger(0);
        TestHook hook = new TestHook(HookPhase.PRE_TASK, "counter", 100) {
            @Override
            public HookOutcome execute(HookContext context) {
                counter.incrementAndGet();
                return HookOutcome.continueOk();
            }
        };
        chain.register(hook);

        AgentTask task = createTask();
        HookContext context = HookContext.start("agent-1", task, new HashMap<>());
        HookOutcome outcome = chain.executePhase(HookPhase.PRE_TASK, context);

        assertTrue(outcome.isSuccess());
        assertEquals(1, counter.get());
    }

    @Test
    @DisplayName("Hook 异常应被隔离")
    void testExceptionIsolation() {
        AtomicInteger secondExecuted = new AtomicInteger(0);
        TestHook brokenHook = new TestHook(HookPhase.PRE_TASK, "broken", 100) {
            @Override
            public HookOutcome execute(HookContext context) throws Exception {
                throw new RuntimeException("intentional");
            }
        };
        TestHook nextHook = new TestHook(HookPhase.PRE_TASK, "next", 200) {
            @Override
            public HookOutcome execute(HookContext context) {
                secondExecuted.incrementAndGet();
                return HookOutcome.continueOk();
            }
        };
        chain.register(brokenHook);
        chain.register(nextHook);

        HookContext context = HookContext.start("agent-1", createTask(), null);
        HookOutcome outcome = chain.executePhase(HookPhase.PRE_TASK, context);

        // 异常被隔离，next 仍应执行
        assertEquals(1, secondExecuted.get(),
                "下一个 Hook 应该被执行（异常隔离）");
    }

    @Test
    @DisplayName("Hook abort 应短路后续 Hook")
    void testAbortShortCircuit() {
        AtomicInteger secondExecuted = new AtomicInteger(0);
        TestHook abortHook = new TestHook(HookPhase.PRE_TASK, "abort", 100) {
            @Override
            public HookOutcome execute(HookContext context) {
                return HookOutcome.abort("测试 abort");
            }
        };
        TestHook secondHook = new TestHook(HookPhase.PRE_TASK, "second", 200) {
            @Override
            public HookOutcome execute(HookContext context) {
                secondExecuted.incrementAndGet();
                return HookOutcome.continueOk();
            }
        };
        chain.register(abortHook);
        chain.register(secondHook);

        HookContext context = HookContext.start("agent-1", createTask(), null);
        HookOutcome outcome = chain.executePhase(HookPhase.PRE_TASK, context);

        assertTrue(outcome.isAbort(), "应该返回 abort");
        assertEquals(0, secondExecuted.get(), "abort 后的 Hook 不应执行");
    }

    @Test
    @DisplayName("Hook isEnabled=false 时应被跳过")
    void testDisabledHookSkipped() {
        AtomicInteger counter = new AtomicInteger(0);
        TestHook hook = new TestHook(HookPhase.PRE_TASK, "test", 100) {
            @Override
            public boolean isEnabled() {
                return false;
            }

            @Override
            public HookOutcome execute(HookContext context) {
                counter.incrementAndGet();
                return HookOutcome.continueOk();
            }
        };
        chain.register(hook);

        HookContext context = HookContext.start("agent-1", createTask(), null);
        chain.executePhase(HookPhase.PRE_TASK, context);
        assertEquals(0, counter.get(), "禁用的 Hook 不应执行");
    }

    @Test
    @DisplayName("phase 被禁用时整组 Hook 不应执行")
    void testPhaseDisabled() {
        config.getHooks().put(HookPhase.PRE_TASK.getCode(), false);
        AtomicInteger counter = new AtomicInteger(0);
        TestHook hook = new TestHook(HookPhase.PRE_TASK, "test", 100) {
            @Override
            public HookOutcome execute(HookContext context) {
                counter.incrementAndGet();
                return HookOutcome.continueOk();
            }
        };
        chain.register(hook);

        HookContext context = HookContext.start("agent-1", createTask(), null);
        chain.executePhase(HookPhase.PRE_TASK, context);
        assertEquals(0, counter.get(), "phase 禁用时 Hook 不应执行");
    }

    @Test
    @DisplayName("Hook metrics 应被记录")
    void testMetricsRecorded() {
        TestHook hook = new TestHook(HookPhase.PRE_TASK, "metrics-test", 100);
        chain.register(hook);

        HookContext context = HookContext.start("agent-1", createTask(), null);
        chain.executePhase(HookPhase.PRE_TASK, context);

        long count = metrics.getHookExecutionCount(HookPhase.PRE_TASK, "metrics-test");
        assertEquals(1, count, "Hook 应被 metrics 记录");
    }

    @Test
    @DisplayName("空 context 不应抛异常")
    void testNullContext() {
        TestHook hook = new TestHook(HookPhase.PRE_TASK, "null-test", 100);
        chain.register(hook);

        HookOutcome outcome = chain.executePhase(HookPhase.PRE_TASK, null);
        assertNotNull(outcome);
        assertTrue(outcome.isSuccess());
    }

    @Test
    @DisplayName("Hook 排序应按 order 升序")
    void testHookOrdering() {
        TestHook h1 = new TestHook(HookPhase.PRE_TASK, "a", 100);
        TestHook h2 = new TestHook(HookPhase.PRE_TASK, "b", 50);
        TestHook h3 = new TestHook(HookPhase.PRE_TASK, "c", 200);
        // 注册顺序乱序
        chain.register(h1);
        chain.register(h2);
        chain.register(h3);

        var hooks = chain.getHooks(HookPhase.PRE_TASK);
        assertEquals(3, hooks.size());
        assertEquals("b", hooks.get(0).name());
        assertEquals("a", hooks.get(1).name());
        assertEquals("c", hooks.get(2).name());
    }

    private AgentTask createTask() {
        AgentTask task = new AgentTask();
        task.setTaskId(UUID.randomUUID().toString());
        task.setTaskDescription("test task");
        return task;
    }

    /**
     * 通用测试 Hook
     */
    private static class TestHook implements Hook {
        private final HookPhase phase;
        private final String name;
        private final int order;
        private boolean enabled = true;

        TestHook(HookPhase phase, String name, int order) {
            this.phase = phase;
            this.name = name;
            this.order = order;
        }

        @Override
        public HookPhase phase() { return phase; }

        @Override
        public String name() { return name; }

        @Override
        public int order() { return order; }

        @Override
        public boolean isEnabled() { return enabled; }

        @Override
        public HookOutcome execute(HookContext context) throws Exception {
            return HookOutcome.continueOk();
        }
    }
}
