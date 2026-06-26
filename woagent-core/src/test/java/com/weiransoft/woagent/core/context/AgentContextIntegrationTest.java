package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.prompt.ContextCompressionEnhancer;
import com.weiransoft.woagent.core.prompt.TaskType;
import com.weiransoft.woagent.core.prompt.TokenBudgetManager;
import com.weiransoft.woagent.core.soul.Soul;
import com.weiransoft.woagent.core.soul.SoulPersonalityEnhancer;
import com.weiransoft.woagent.core.soul.SoulPreset;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AgentContextIntegration 单元测试
 * 测试 Agent 上下文集成的核心功能
 *
 * 测试覆盖：
 * - INT-001: 构建集成上下文 - 基本功能
 * - INT-002: 构建集成上下文 - 空 Soul
 * - INT-003: Token 估算 - 基本功能
 * - INT-004: Token 估算 - 空上下文
 * - INT-005: 压缩检查 - 需要压缩
 * - INT-006: 压缩检查 - 不需要压缩
 * - INT-007: 上下文压缩 - 基本功能
 * - INT-008: 上下文压缩 - 无需压缩
 * - INT-009: 集成上下文摘要
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("AgentContextIntegration 单元测试")
public class AgentContextIntegrationTest {

    private AgentContextIntegration integration;
    private SoulPersonalityEnhancer soulPersonalityEnhancer;
    private ProgressiveContextLoader progressiveContextLoader;
    private ContextCompressionEnhancer contextCompressionEnhancer;
    private TokenBudgetManager tokenBudgetManager;
    private Soul testSoul;
    private TaskContext testTaskContext;

    @BeforeEach
    void setUp() {
        soulPersonalityEnhancer = new SoulPersonalityEnhancer();
        tokenBudgetManager = new TokenBudgetManager();
        progressiveContextLoader = new ProgressiveContextLoader(new ContextFilter(), tokenBudgetManager);
        contextCompressionEnhancer = new ContextCompressionEnhancer(tokenBudgetManager);

        integration = new AgentContextIntegration(
                soulPersonalityEnhancer,
                progressiveContextLoader,
                contextCompressionEnhancer,
                tokenBudgetManager
        );

        testSoul = Soul.fromPreset(SoulPreset.CLARA);

        testTaskContext = new TaskContext();
        testTaskContext.setTaskId("test-task-001");
    }

    @Test
    @Order(1)
    @DisplayName("INT-001: 构建集成上下文 - 基本功能")
    void testBuildIntegratedContext_Success() {
        AgentContextIntegration.IntegratedContext context =
                integration.buildIntegratedContext(testSoul, testTaskContext);

        assertNotNull(context);
        assertNotNull(context.getPersonalityContext());
        assertNotNull(context.getEnhancedSystemPrompt());
        assertTrue(context.getTotalBudget() > 0);
    }

    @Test
    @Order(2)
    @DisplayName("INT-002: 构建集成上下文 - 空 Soul")
    void testBuildIntegratedContext_NullSoul() {
        AgentContextIntegration.IntegratedContext context =
                integration.buildIntegratedContext(null, testTaskContext);

        assertNotNull(context);
        assertNull(context.getPersonalityContext());
        assertNull(context.getEnhancedSystemPrompt());
        assertTrue(context.getTotalBudget() > 0);
    }

    @Test
    @Order(3)
    @DisplayName("INT-002: 构建集成上下文 - 不同任务类型")
    void testBuildIntegratedContext_DifferentTaskTypes() {
        AgentContextIntegration.IntegratedContext contextStandard =
                integration.buildIntegratedContext(testSoul, testTaskContext, TaskType.STANDARD);

        AgentContextIntegration.IntegratedContext contextComplex =
                integration.buildIntegratedContext(testSoul, testTaskContext, TaskType.COMPLEX);

        assertNotNull(contextStandard);
        assertNotNull(contextComplex);
    }

    @Test
    @Order(4)
    @DisplayName("INT-003: Token 估算 - 基本功能")
    void testEstimateContextTokens_Success() {
        AgentContextIntegration.IntegratedContext context =
                integration.buildIntegratedContext(testSoul, testTaskContext);

        int tokens = integration.estimateContextTokens(context);

        assertTrue(tokens >= 0);
    }

    @Test
    @Order(5)
    @DisplayName("INT-004: Token 估算 - 空上下文")
    void testEstimateContextTokens_EmptyContext() {
        AgentContextIntegration.IntegratedContext context = new AgentContextIntegration.IntegratedContext();

        int tokens = integration.estimateContextTokens(context);

        assertEquals(0, tokens);
    }

    @Test
    @Order(6)
    @DisplayName("INT-005: 压缩检查 - 需要压缩")
    void testNeedsCompression_True() {
        AgentContextIntegration.IntegratedContext context = new AgentContextIntegration.IntegratedContext();
        context.setTotalBudget(100);
        context.setMetadataTokens(30);
        context.setInstructionTokens(40);
        context.setResourceTokens(50);

        boolean needs = integration.needsCompression(context);

        assertTrue(needs);
    }

    @Test
    @Order(7)
    @DisplayName("INT-006: 压缩检查 - 不需要压缩")
    void testNeedsCompression_False() {
        AgentContextIntegration.IntegratedContext context = new AgentContextIntegration.IntegratedContext();
        context.setTotalBudget(1000);
        context.setMetadataTokens(30);
        context.setInstructionTokens(40);
        context.setResourceTokens(50);

        boolean needs = integration.needsCompression(context);

        assertFalse(needs);
    }

    @Test
    @Order(8)
    @DisplayName("INT-007: 上下文压缩 - 基本功能")
    void testCompressToBudget_Success() {
        AgentContextIntegration.IntegratedContext context = new AgentContextIntegration.IntegratedContext();
        context.setTotalBudget(100);
        context.setMetadataTokens(30);
        context.setInstructionTokens(40);
        context.setResourceTokens(50);
        context.setEnhancedSystemPrompt("系统提示词");

        AgentContextIntegration.IntegratedContext compressed = integration.compressToBudget(context);

        assertNotNull(compressed);
        assertTrue(compressed.getTotalUsedTokens() <= context.getTotalBudget());
    }

    @Test
    @Order(9)
    @DisplayName("INT-008: 上下文压缩 - 无需压缩")
    void testCompressToBudget_NoCompressionNeeded() {
        AgentContextIntegration.IntegratedContext context = new AgentContextIntegration.IntegratedContext();
        context.setTotalBudget(1000);
        context.setMetadataTokens(30);
        context.setInstructionTokens(40);
        context.setResourceTokens(50);

        AgentContextIntegration.IntegratedContext compressed = integration.compressToBudget(context);

        assertNotNull(compressed);
        assertEquals(context.getMetadataTokens(), compressed.getMetadataTokens());
        assertEquals(context.getInstructionTokens(), compressed.getInstructionTokens());
    }

    @Test
    @Order(10)
    @DisplayName("INT-009: 集成上下文摘要")
    void testIntegratedContext_ToSummary() {
        AgentContextIntegration.IntegratedContext context = new AgentContextIntegration.IntegratedContext();
        context.setTotalBudget(100);
        context.setMetadataTokens(10);
        context.setInstructionTokens(20);
        context.setResourceTokens(30);

        String summary = context.toSummary();

        assertNotNull(summary);
        assertTrue(summary.contains("IntegratedContext"));
        assertTrue(summary.contains("100"));
    }

    @Test
    @Order(11)
    @DisplayName("INT-009: 集成上下文总 Token 计算")
    void testIntegratedContext_GetTotalUsedTokens() {
        AgentContextIntegration.IntegratedContext context = new AgentContextIntegration.IntegratedContext();
        context.setMetadataTokens(10);
        context.setInstructionTokens(20);
        context.setResourceTokens(30);

        int total = context.getTotalUsedTokens();

        assertEquals(60, total);
    }

    @Test
    @Order(12)
    @DisplayName("INT-009: 三层加载验证")
    void testThreeLayerLoading() {
        AgentContextIntegration.IntegratedContext context =
                integration.buildIntegratedContext(testSoul, testTaskContext, TaskType.STANDARD);

        assertNotNull(context.getMetadataLayer());
        assertNotNull(context.getInstructionLayer());
        assertNotNull(context.getResourceLayer());
    }
}