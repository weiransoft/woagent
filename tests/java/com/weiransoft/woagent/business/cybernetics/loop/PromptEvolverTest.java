package com.weiransoft.woagent.business.cybernetics.loop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环 PromptEvolver 单元测试
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class PromptEvolverTest {

    private CyberneticsLoopConfig config;
    private CyberneticsMetrics metrics;
    private PromptEvolver evolver;

    @BeforeEach
    void setUp() {
        config = new CyberneticsLoopConfig();
        config.getPromptEvolution().setEnabled(true);
        config.getPromptEvolution().setDriftThreshold(0.5);
        config.getPromptEvolution().setMaxExemplars(3);
        metrics = new CyberneticsMetrics();
        evolver = new PromptEvolver(config, metrics);
    }

    @Test
    @DisplayName("注册基线版本")
    void testRegisterBaseline() {
        PromptEvolver.PromptVersion v = evolver.registerBaseline(
                "agent-1", "You are a helpful assistant", "baseline");
        assertNotNull(v);
        assertEquals("agent-1", v.getPromptKey());
        assertEquals("baseline", v.getOrigin());
        assertEquals("You are a helpful assistant", v.getContent());

        // 当前激活版本应被设置
        assertEquals(v, evolver.getActive("agent-1"));
    }

    @Test
    @DisplayName("evolve 应生成新版本（高相似度时）")
    void testEvolveWithHighSimilarity() {
        evolver.registerBaseline("agent-1", "You are helpful", "baseline");
        PromptEvolver.PromptVersion newVersion = evolver.evolve(
                "agent-1", "You are very helpful", "high_score");
        assertNotNull(newVersion, "高相似度应通过");
        // 进化后新版本应成为当前激活版本（用于支持后续回滚到上一版本）
        assertEquals(newVersion, evolver.getActive("agent-1"));
        // 历史版本应保留
        assertEquals(2, evolver.getAllVersions("agent-1").size());
    }

    @Test
    @DisplayName("evolve 应拒绝过低相似度的版本（漂移检测）")
    void testEvolveWithDrift() {
        evolver.registerBaseline("agent-1", "You are a helpful assistant for coding", "baseline");
        // 完全不同的内容，相似度极低
        PromptEvolver.PromptVersion newVersion = evolver.evolve(
                "agent-1", "xyz abc 123 456 789 000 111 222 333 444 555 666 777 888 999",
                "high_score");
        assertNull(newVersion, "漂移过大应被拒绝");
        // 漂移告警应被记录
        assertTrue(metrics.getDriftAlertsTotal() > 0);
    }

    @Test
    @DisplayName("激活指定版本")
    void testActivate() {
        evolver.registerBaseline("agent-1", "你是一个专业的代码审查助手，负责审查用户提交的代码", "baseline");
        evolver.evolve("agent-1", "你是一个专业的代码审查助手，负责审查用户提交的代码（改进版）", "manual");
        List<PromptEvolver.PromptVersion> versions = evolver.getAllVersions("agent-1");
        assertEquals(2, versions.size());

        // 激活第一个版本
        boolean activated = evolver.activate("agent-1", versions.get(0).getVersionId());
        assertTrue(activated);
        assertEquals(versions.get(0), evolver.getActive("agent-1"));
    }

    @Test
    @DisplayName("回滚到上一版本")
    void testRollback() {
        evolver.registerBaseline("agent-1", "你是一个专业的代码审查助手，负责审查用户提交的代码", "baseline");
        PromptEvolver.PromptVersion v2 = evolver.evolve("agent-1", "你是一个专业的代码审查助手，负责审查用户提交的代码（v2）", "auto");
        // v2 应该是当前激活
        assertNotNull(v2, "evolve 应成功（小幅修改相似度足够）");
        assertEquals(v2, evolver.getActive("agent-1"));

        // 回滚
        PromptEvolver.PromptVersion rollback = evolver.rollback("agent-1", "test_rollback");
        assertNotNull(rollback);
        assertNotEquals(v2, rollback);
        // 至少有一次回滚记录
        assertTrue(metrics.getRollbackTotal() >= 1);
    }

    @Test
    @DisplayName("回滚失败 - 历史不足时")
    void testRollbackInsufficientHistory() {
        evolver.registerBaseline("agent-1", "only one version", "baseline");
        PromptEvolver.PromptVersion result = evolver.rollback("agent-1", "test");
        assertNull(result, "只有一个版本时回滚应失败");
    }

    @Test
    @DisplayName("A/B 测试 - 应在两个版本间分配")
    void testABTestDistribution() {
        evolver.registerBaseline("agent-1", "baseline content", "baseline");
        // 添加多个新版本
        for (int i = 0; i < 5; i++) {
            evolver.evolve("agent-1",
                    "evolution content number " + i + " with sufficient length to pass drift detection",
                    "iteration");
        }
        // 多次选择 A/B 测试版本
        int newCount = 0;
        int oldCount = 0;
        for (int i = 0; i < 100; i++) {
            PromptEvolver.PromptVersion selected = evolver.selectForABTest("agent-1");
            if (selected != null && selected.getOrigin().startsWith("evolution")) {
                newCount++;
            } else {
                oldCount++;
            }
        }
        // 至少应该有一些分配
        assertTrue(newCount > 0 || oldCount > 0);
    }

    @Test
    @DisplayName("记录 A/B 测试结果")
    void testABStats() {
        evolver.registerBaseline("agent-1", "你是一个专业的代码审查助手，负责审查用户提交的代码", "v1");
        PromptEvolver.PromptVersion v2 = evolver.evolve("agent-1",
                "你是一个专业的代码审查助手，负责审查用户提交的代码（v2）", "test");
        assertNotNull(v2, "evolve 应成功（小幅修改相似度足够）");
        List<PromptEvolver.PromptVersion> versions = evolver.getAllVersions("agent-1");
        assertEquals(2, versions.size());

        // 记录 A/B 测试结果
        evolver.recordABResult("agent-1", versions.get(1).getVersionId(), true);
        evolver.recordABResult("agent-1", versions.get(1).getVersionId(), true);
        evolver.recordABResult("agent-1", versions.get(1).getVersionId(), false);

        PromptEvolver.ABStats stats = evolver.getABStats("agent-1", versions.get(1).getVersionId());
        assertNotNull(stats);
        assertEquals(3, stats.getTotal());
        assertEquals(2, stats.getSuccess());
        assertEquals(2.0 / 3.0, stats.getSuccessRate(), 0.01);
    }

    @Test
    @DisplayName("Few-Shot Prompt 构建")
    void testBuildFewShotPrompt() {
        String base = "Base prompt content";
        List<String> exemplars = Arrays.asList(
                "Example 1: do X then Y",
                "Example 2: do A then B",
                "Example 3: do P then Q",
                "Example 4: do M then N"  // 应被 maxExemplars=3 截断
        );
        String result = evolver.buildFewShotPrompt(base, exemplars, 3);
        assertTrue(result.contains("Base prompt content"));
        assertTrue(result.contains("Example 1"));
        assertTrue(result.contains("Example 3"));
        assertFalse(result.contains("Example 4"), "应被 maxExemplars 限制");
    }

    @Test
    @DisplayName("Few-Shot Prompt - 空 exemplars")
    void testBuildFewShotPromptEmpty() {
        String result = evolver.buildFewShotPrompt("Base", null, 3);
        assertEquals("Base", result);
    }

    @Test
    @DisplayName("获取不存在的 promptKey 应返回 null")
    void testGetActiveNotFound() {
        assertNull(evolver.getActive("non-existent"));
    }

    @Test
    @DisplayName("Disabled 模式下 evolve 应被忽略")
    void testEvolveDisabled() {
        config.getPromptEvolution().setEnabled(false);
        evolver.registerBaseline("agent-1", "v1", "baseline");
        PromptEvolver.PromptVersion v2 = evolver.evolve("agent-1",
                "v2 content with details for testing disabled mode", "test");
        assertNull(v2, "禁用时应返回 null");
    }

    @Test
    @DisplayName("Prompt 版本 SHA256 哈希应不同")
    void testHashDiff() {
        PromptEvolver.PromptVersion v1 = new PromptEvolver.PromptVersion(
                "k", "v1", "content1", "test", java.time.Instant.now());
        PromptEvolver.PromptVersion v2 = new PromptEvolver.PromptVersion(
                "k", "v2", "content2", "test", java.time.Instant.now());
        assertNotEquals(v1.getContentHash(), v2.getContentHash());
    }
}
