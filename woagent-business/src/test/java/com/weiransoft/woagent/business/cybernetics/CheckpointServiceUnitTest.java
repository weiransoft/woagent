package com.weiransoft.woagent.business.cybernetics;

import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CheckpointService 单元测试
 *
 * 测试检查点服务的核心功能：
 * - 自适应心跳间隔（简单/中等/复杂任务）
 * - 执行案例记录与检索
 * - 冷启动返回空列表
 * - 检查点保存（CheckpointManager不可用时返回null）
 * - 案例库统计信息
 * - 案例库大小限制
 *
 * 注意：由于 Java 25 的模块系统限制，Mockito 无法 mock 具体类，
 * 因此本测试使用真实实例 + null 依赖注入的方式替代 @Mock。
 *
 * @author WoAgent QA
 * @version 1.0.0
 * @since 2026-05-25
 */
@DisplayName("CheckpointService 单元测试")
public class CheckpointServiceUnitTest {

    /** 真实 CyberneticsConfig 实例 */
    private CyberneticsConfig cyberneticsConfig;

    /** 被测服务（不依赖 CheckpointManager 和 HandoffManager） */
    private CheckpointService checkpointService;

    private static final String TEST_TASK_ID = "test-task-001";
    private static final String TEST_STEP_ID = "step-001";

    @BeforeEach
    void setUp() {
        // 创建真实 CyberneticsConfig 实例
        cyberneticsConfig = new CyberneticsConfig();

        // 创建被测服务实例（CheckpointManager 和 HandoffManager 为 null）
        checkpointService = new CheckpointService(null, null, cyberneticsConfig);
    }

    /**
     * CKPSVC-001: 简单任务心跳间隔60秒
     *
     * 验证：当任务复杂度 ≤ 3 时，
     * 自适应心跳间隔应为基础间隔（60秒）。
     */
    @Test
    @DisplayName("CKPSVC-001: 简单任务心跳间隔60秒")
    void testGetAdaptiveHeartbeatInterval_Simple() {
        // 复杂度1：最简单的任务
        int interval1 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(1);
        assertEquals(60, interval1, "复杂度1时心跳间隔应为60秒");

        // 复杂度3：简单任务的上限
        int interval3 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(3);
        assertEquals(60, interval3, "复杂度3时心跳间隔应为60秒");

        // 复杂度2：中间值
        int interval2 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(2);
        assertEquals(60, interval2, "复杂度2时心跳间隔应为60秒");
    }

    /**
     * CKPSVC-002: 中等任务心跳间隔120秒
     *
     * 验证：当任务复杂度在 4-7 范围时，
     * 自适应心跳间隔应为基础间隔的2倍（120秒）。
     */
    @Test
    @DisplayName("CKPSVC-002: 中等任务心跳间隔120秒")
    void testGetAdaptiveHeartbeatInterval_Medium() {
        // 复杂度4：中等任务的下限
        int interval4 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(4);
        assertEquals(120, interval4, "复杂度4时心跳间隔应为120秒");

        // 复杂度5：中等复杂度
        int interval5 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(5);
        assertEquals(120, interval5, "复杂度5时心跳间隔应为120秒");

        // 复杂度7：中等任务的上限
        int interval7 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(7);
        assertEquals(120, interval7, "复杂度7时心跳间隔应为120秒");
    }

    /**
     * CKPSVC-003: 复杂任务心跳间隔300秒
     *
     * 验证：当任务复杂度 > 7 时，
     * 自适应心跳间隔应为基础间隔的5倍（300秒）。
     */
    @Test
    @DisplayName("CKPSVC-003: 复杂任务心跳间隔300秒")
    void testGetAdaptiveHeartbeatInterval_Complex() {
        // 复杂度8：复杂任务
        int interval8 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(8);
        assertEquals(300, interval8, "复杂度8时心跳间隔应为300秒");

        // 复杂度9：高复杂度
        int interval9 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(9);
        assertEquals(300, interval9, "复杂度9时心跳间隔应为300秒");

        // 复杂度10：最高复杂度
        int interval10 = checkpointService.getAdaptiveHeartbeatIntervalSeconds(10);
        assertEquals(300, interval10, "复杂度10时心跳间隔应为300秒");
    }

    /**
     * CKPSVC-004: 记录执行案例
     *
     * 验证：recordExecutionCase 能正确将案例添加到案例库，
     * 并可通过 retrieveSimilarCases 检索到。
     */
    @Test
    @DisplayName("CKPSVC-004: 记录执行案例")
    void testRecordExecutionCase() {
        ExecutionCase executionCase = new ExecutionCase(
                "case-test-001", "code_generation", 5, "balanced",
                true, 10000, Instant.now(), null
        );

        // 记录案例
        checkpointService.recordExecutionCase(executionCase);

        // 检索相似案例，应能找到刚记录的案例
        List<ExecutionCase> similarCases = checkpointService.retrieveSimilarCases("code_generation", 5, 10);
        assertFalse(similarCases.isEmpty(), "案例库应包含刚记录的案例");
        assertTrue(similarCases.stream().anyMatch(c -> "case-test-001".equals(c.getCaseId())),
                "案例库应包含指定ID的案例");

        // 验证案例库统计信息（totalCases 是 Integer 类型，successCount 是 Long 类型）
        Map<String, Object> stats = checkpointService.getCaseLibraryStatistics();
        int totalCases = (int) stats.get("totalCases");
        long successCount = (long) stats.get("successCount");
        assertTrue(totalCases > 0, "案例库总数应大于0");
        assertTrue(successCount > 0, "成功案例数应大于0");
    }

    /**
     * CKPSVC-005: 检索相似案例
     *
     * 验证：retrieveSimilarCases 能正确按任务类型和复杂度检索相似案例，
     * 相似条件为任务类型相同且复杂度差异不超过2。
     */
    @Test
    @DisplayName("CKPSVC-005: 检索相似案例")
    void testRetrieveSimilarCases() {
        // 记录多个不同类型的案例
        ExecutionCase case1 = new ExecutionCase("case-1", "code_generation", 5, "balanced", true, 10000, Instant.now(), null);
        ExecutionCase case2 = new ExecutionCase("case-2", "code_generation", 6, "conservative", true, 15000, Instant.now(), null);
        ExecutionCase case3 = new ExecutionCase("case-3", "code_generation", 8, "conservative", true, 20000, Instant.now(), null);
        ExecutionCase case4 = new ExecutionCase("case-4", "code_review", 5, "aggressive", true, 5000, Instant.now(), null);

        checkpointService.recordExecutionCase(case1);
        checkpointService.recordExecutionCase(case2);
        checkpointService.recordExecutionCase(case3);
        checkpointService.recordExecutionCase(case4);

        // 检索 code_generation 类型、复杂度5的相似案例
        // 复杂度5与5差异0、与6差异1、与8差异3 → case1和case2符合条件
        List<ExecutionCase> similarCases = checkpointService.retrieveSimilarCases("code_generation", 5, 10);
        assertFalse(similarCases.isEmpty(), "应检索到相似案例");
        assertTrue(similarCases.size() >= 2,
                "复杂度5应匹配复杂度5和6的案例，实际: " + similarCases.size());

        // 验证不包含不同类型的案例
        assertTrue(similarCases.stream().noneMatch(c -> "code_review".equals(c.getTaskType())),
                "相似案例不应包含不同类型的案例");

        // 验证 limit 参数生效
        List<ExecutionCase> limitedCases = checkpointService.retrieveSimilarCases("code_generation", 5, 1);
        assertTrue(limitedCases.size() <= 1, "limit=1时最多返回1条案例");
    }

    /**
     * CKPSVC-006: 冷启动返回空列表
     *
     * 验证：当案例库中不存在指定类型的案例时，
     * retrieveSimilarCases 应返回空列表而非null。
     */
    @Test
    @DisplayName("CKPSVC-006: 冷启动返回空列表")
    void testRetrieveSimilarCases_ColdStart() {
        // 检索一个完全不存在于案例库中的类型
        List<ExecutionCase> similarCases = checkpointService.retrieveSimilarCases("nonexistent_type", 5, 10);

        assertNotNull(similarCases, "冷启动时应返回空列表而非null");
        assertTrue(similarCases.isEmpty(), "冷启动时相似案例列表应为空");
    }

    /**
     * CKPSVC-007: CheckpointManager不可用时保存返回null
     *
     * 验证：当 CheckpointManager 为 null 时，
     * saveCheckpoint 应返回null而不抛出异常。
     */
    @Test
    @DisplayName("CKPSVC-007: CheckpointManager不可用时保存返回null")
    void testSaveCheckpoint_CheckpointManagerUnavailable() {
        Map<String, Object> contextSnapshot = Map.of("iteration", 1);
        Map<String, Object> variables = Map.of("status", "running");

        Checkpoint result = checkpointService.saveCheckpoint(TEST_TASK_ID, TEST_STEP_ID, contextSnapshot, variables);

        assertNull(result, "CheckpointManager不可用时应返回null");
    }

    /**
     * CKPSVC-008: 步骤级心跳上报
     *
     * 验证：reportStepHeartbeat 能正确记录心跳，
     * 首次上报应成功，短时间内重复上报应返回false。
     */
    @Test
    @DisplayName("CKPSVC-008: 步骤级心跳上报")
    void testReportStepHeartbeat() {
        // 首次上报应成功
        boolean firstReport = checkpointService.reportStepHeartbeat(TEST_TASK_ID, TEST_STEP_ID, 5);
        assertTrue(firstReport, "首次心跳上报应成功");

        // 紧接着再次上报（间隔未到），应返回false
        boolean secondReport = checkpointService.reportStepHeartbeat(TEST_TASK_ID, TEST_STEP_ID, 5);
        assertFalse(secondReport, "间隔未到时心跳上报应返回false");
    }

    /**
     * CKPSVC-009: 案例库大小限制
     *
     * 验证：当案例库大小超过 maxCaseLibrarySize 时，
     * 最旧的案例应被移除。
     */
    @Test
    @DisplayName("CKPSVC-009: 案例库大小限制")
    void testCaseLibrarySizeLimit() {
        // 设置较小的案例库大小限制
        ReflectionTestUtils.setField(cyberneticsConfig, "maxCaseLibrarySize", 5);

        // 重新创建服务实例以应用新的配置
        CheckpointService limitedService = new CheckpointService(null, null, cyberneticsConfig);

        // 记录超过限制数量的案例
        for (int i = 0; i < 8; i++) {
            limitedService.recordExecutionCase(new ExecutionCase(
                    "case-limit-" + i, "code_generation", 5, "balanced",
                    true, 10000, Instant.now(), null
            ));
        }

        // 验证案例库大小不超过限制（totalCases 是 Integer 类型）
        Map<String, Object> stats = limitedService.getCaseLibraryStatistics();
        int totalCases = (int) stats.get("totalCases");
        assertTrue(totalCases <= 5,
                "案例库大小不应超过限制5，实际: " + totalCases);
    }

    /**
     * CKPSVC-010: 记录null案例应被忽略
     *
     * 验证：recordExecutionCase(null) 不应抛出异常，
     * 也不应影响案例库。
     */
    @Test
    @DisplayName("CKPSVC-010: 记录null案例应被忽略")
    void testRecordExecutionCase_Null() {
        Map<String, Object> statsBefore = checkpointService.getCaseLibraryStatistics();
        int totalBefore = (int) statsBefore.get("totalCases");

        // 记录null案例
        checkpointService.recordExecutionCase(null);

        // 案例库大小不应变化
        Map<String, Object> statsAfter = checkpointService.getCaseLibraryStatistics();
        int totalAfter = (int) statsAfter.get("totalCases");
        assertEquals(totalBefore, totalAfter, "记录null案例不应改变案例库大小");
    }

    /**
     * CKPSVC-011: 案例库统计信息
     *
     * 验证：getCaseLibraryStatistics 返回的统计信息
     * 应包含 totalCases、successCount、failureCount 等字段。
     */
    @Test
    @DisplayName("CKPSVC-011: 案例库统计信息")
    void testGetCaseLibraryStatistics() {
        // 记录成功和失败的案例
        checkpointService.recordExecutionCase(new ExecutionCase(
                "case-stat-1", "code_generation", 5, "balanced", true, 10000, Instant.now(), null));
        checkpointService.recordExecutionCase(new ExecutionCase(
                "case-stat-2", "code_generation", 6, "conservative", false, 20000, Instant.now(), "timeout"));

        Map<String, Object> stats = checkpointService.getCaseLibraryStatistics();

        assertTrue(stats.containsKey("totalCases"), "统计信息应包含totalCases");
        assertTrue(stats.containsKey("successCount"), "统计信息应包含successCount");
        assertTrue(stats.containsKey("failureCount"), "统计信息应包含failureCount");
        assertTrue(stats.containsKey("maxSize"), "统计信息应包含maxSize");

        long totalCases = ((Number) stats.get("totalCases")).longValue();
        long successCount = ((Number) stats.get("successCount")).longValue();
        long failureCount = ((Number) stats.get("failureCount")).longValue();

        assertTrue(totalCases >= 2, "总案例数应 >= 2");
        assertTrue(successCount >= 1, "成功案例数应 >= 1");
        assertTrue(failureCount >= 1, "失败案例数应 >= 1");
    }
}
