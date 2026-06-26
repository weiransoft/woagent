package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.business.cybernetics.ExecutionCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环 ExperienceRepository 单元测试
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class ExperienceRepositoryTest {

    private CyberneticsLoopConfig config;
    private ExperienceRepository repository;

    @BeforeEach
    void setUp() {
        config = new CyberneticsLoopConfig();
        config.getExperiencePool().setMaxSize(100);
        config.getExperiencePool().setRetentionDays(30);
        config.getExperiencePool().setSimilarityThreshold(0.0); // 测试时关闭相似度阈值
        repository = new ExperienceRepository(config);
    }

    @Test
    @DisplayName("添加和获取案例")
    void testAddAndGet() {
        ExecutionCase case1 = createCase("code_generation", 5, "balanced", true);
        ExecutionCase case2 = createCase("code_review", 3, "aggressive", true);
        repository.addCase(case1);
        repository.addCase(case2);

        assertEquals(2, repository.size());
    }

    @Test
    @DisplayName("容量限制 - 超出 maxSize 时应淘汰最旧案例")
    void testCapacityLimit() {
        config.getExperiencePool().setMaxSize(3);
        for (int i = 0; i < 5; i++) {
            repository.addCase(createCase("code_generation", i + 1, "balanced", true));
        }
        assertEquals(3, repository.size(), "应保持 maxSize 容量");
    }

    @Test
    @DisplayName("类型索引 - findSimilar 应按类型过滤")
    void testFindSimilarByType() {
        repository.addCase(createCase("code_generation", 5, "balanced", true));
        repository.addCase(createCase("code_generation", 6, "balanced", true));
        repository.addCase(createCase("refactoring", 5, "conservative", true));

        List<ExecutionCase> codeCases = repository.findSimilar("code_generation", 5, 10);
        assertEquals(2, codeCases.size());
        for (ExecutionCase c : codeCases) {
            assertEquals("code_generation", c.getTaskType());
        }
    }

    @Test
    @DisplayName("相似度排序 - 完全匹配应在前面")
    void testSimilarityRanking() {
        repository.addCase(createCase("code_generation", 3, "balanced", true));
        repository.addCase(createCase("code_generation", 7, "balanced", true));
        repository.addCase(createCase("code_generation", 5, "balanced", true));

        // 查找复杂度 5 附近的案例
        config.getExperiencePool().setSimilarityThreshold(0.0);
        List<ExecutionCase> cases = repository.findSimilar("code_generation", 5, 10);
        assertEquals(3, cases.size());
        // 复杂度 5 的案例应该在最前
        assertEquals(5, cases.get(0).getComplexity());
    }

    @Test
    @DisplayName("相似度阈值 - 低于阈值的结果应被过滤")
    void testSimilarityThreshold() {
        config.getExperiencePool().setSimilarityThreshold(0.9);
        repository.addCase(createCase("code_generation", 5, "balanced", true));
        repository.addCase(createCase("refactoring", 9, "balanced", true));

        // 查找不同类型，类型不匹配，相似度低
        List<ExecutionCase> cases = repository.findSimilar("code_review", 5, 10);
        assertEquals(0, cases.size());
    }

    @Test
    @DisplayName("按成功状态过滤")
    void testFindBySuccess() {
        repository.addCase(createCase("code_generation", 5, "balanced", true));
        repository.addCase(createCase("code_generation", 5, "aggressive", false));
        repository.addCase(createCase("code_generation", 5, "conservative", true));

        List<ExecutionCase> successCases = repository.findBySuccess("code_generation", true, 10);
        assertEquals(2, successCases.size());

        List<ExecutionCase> failureCases = repository.findBySuccess("code_generation", false, 10);
        assertEquals(1, failureCases.size());
    }

    @Test
    @DisplayName("全局成功率")
    void testGlobalSuccessRate() {
        repository.addCase(createCase("type1", 5, "balanced", true));
        repository.addCase(createCase("type1", 5, "balanced", true));
        repository.addCase(createCase("type2", 5, "balanced", false));
        repository.addCase(createCase("type2", 5, "balanced", false));

        assertEquals(0.5, repository.getGlobalSuccessRate(), 0.01);
    }

    @Test
    @DisplayName("类型统计")
    void testStatisticsByType() {
        repository.addCase(createCase("type1", 5, "balanced", true));
        repository.addCase(createCase("type1", 5, "balanced", true));
        repository.addCase(createCase("type2", 5, "balanced", true));

        var stats = repository.getStatisticsByType();
        assertEquals(2, stats.get("type1"));
        assertEquals(1, stats.get("type2"));
    }

    @Test
    @DisplayName("清空经验池")
    void testClear() {
        repository.addCase(createCase("type1", 5, "balanced", true));
        assertEquals(1, repository.size());

        repository.clear();
        assertEquals(0, repository.size());
    }

    @Test
    @DisplayName("null 案例应被拒绝")
    void testNullCase() {
        boolean added = repository.addCase(null);
        assertFalse(added);
        assertEquals(0, repository.size());
    }

    @Test
    @DisplayName("经验池禁用时不应接受案例")
    void testDisabledPool() {
        config.getExperiencePool().setEnabled(false);
        boolean added = repository.addCase(createCase("type1", 5, "balanced", true));
        assertFalse(added);
        assertEquals(0, repository.size());
    }

    private ExecutionCase createCase(String type, int complexity, String strategy, boolean success) {
        return new ExecutionCase(
                UUID.randomUUID().toString(),
                type,
                complexity,
                strategy,
                success,
                1000L,
                Instant.now(),
                success ? null : "test_error"
        );
    }
}
