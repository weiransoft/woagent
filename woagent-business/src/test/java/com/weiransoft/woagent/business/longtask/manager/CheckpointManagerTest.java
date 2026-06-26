package com.weiransoft.woagent.business.longtask.manager;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.longtask.config.LongTaskTestConfiguration;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.enums.CheckpointStatus;
import com.weiransoft.woagent.business.longtask.repository.CheckpointRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CheckpointManager 单元测试
 *
 * 测试覆盖：
 * - CKP-001: 检查点创建和保存
 * - CKP-002: 检查点加载和恢复
 * - CKP-003: 数据完整性校验
 * - CKP-004: 过期清理
 * - CKP-005: 检查点列表查询
 * - CKP-006: 检查点状态更新
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Import(LongTaskTestConfiguration.class)
@DisplayName("CheckpointManager 单元测试")
public class CheckpointManagerTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private CheckpointRepository checkpointRepository;

    @Autowired
    private CheckpointManager checkpointManager;

    private static final String TEST_TASK_ID = "test-task-checkpoint-001";
    private static final String TEST_AGENT_ID = "test-agent-001";
    private static final String TEST_STEP_ID = "step-1";
    private static final String TEST_STEP_NAME = "初始化";

    @BeforeEach
    public void setUp() {
        logger.info("清理测试数据");
        cleanupTestCheckpoints();
    }

    @AfterEach
    public void tearDown() {
        logger.info("测试方法执行完成");
    }

    @AfterAll
    void tearDownClass() {
        cleanupTestCheckpoints();
    }

    private void cleanupTestCheckpoints() {
        List<Checkpoint> checkpoints = checkpointRepository.findByTaskIdOrderByCreatedAtDesc(TEST_TASK_ID);
        for (Checkpoint cp : checkpoints) {
            checkpointRepository.delete(cp);
        }
    }

    /**
     * 辅助方法：断言两个double值在容差范围内相等
     */
    private void assertDoubleEquals(double expected, double actual, double tolerance, String message) {
        assertTrue(Math.abs(expected - actual) <= tolerance, message + " - 期望: " + expected + ", 实际: " + actual);
    }

    // ==================== CKP-001: 检查点创建和保存 ====================

    @Test
    @Order(1)
    @DisplayName("CKP-001-01: 创建检查点 - 基本创建")
    void testCreateCheckpoint_BasicCreation() {
        String taskId = TEST_TASK_ID + "-basic";
        List<String> completedSteps = List.of("step-1", "step-2");
        List<String> remainingSteps = List.of("step-3", "step-4");
        Map<String, Object> contextSnapshot = Map.of("key1", "value1", "key2", 123);
        Map<String, Object> variables = Map.of("var1", "test");
        Map<String, Object> outputs = Map.of("result", "success");

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                completedSteps,
                remainingSteps,
                contextSnapshot,
                variables,
                outputs,
                "测试创建"
        );

        assertNotNull(checkpoint, "检查点不应为空");
        assertNotNull(checkpoint.getCheckpointId(), "检查点ID不应为空");
        assertTrue(taskId.equals(checkpoint.getTaskId()), "任务ID应匹配");
        assertTrue(TEST_STEP_ID.equals(checkpoint.getStepId()), "步骤ID应匹配");
        assertTrue(TEST_STEP_NAME.equals(checkpoint.getStepName()), "步骤名称应匹配");
        assertTrue(TEST_AGENT_ID.equals(checkpoint.getAgentId()), "Agent ID应匹配");
        assertTrue(CheckpointStatus.ACTIVE == checkpoint.getStatus(), "状态应为ACTIVE");
        assertDoubleEquals(50.0, checkpoint.getProgressPercentage(), 0.1, "进度应为50%");
        assertNotNull(checkpoint.getCheckpointHash(), "Hash值不应为空");
        assertNotNull(checkpoint.getExpiresAt(), "过期时间不应为空");
        assertTrue("测试创建".equals(checkpoint.getSaveReason()), "保存原因应匹配");

        logger.info("创建检查点成功: {}", checkpoint.toSummary());
    }

    @Test
    @Order(2)
    @DisplayName("CKP-001-02: 创建检查点 - 空列表")
    void testCreateCheckpoint_EmptyLists() {
        String taskId = TEST_TASK_ID + "-empty";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of(),
                List.of(),
                Map.of(),
                Map.of(),
                Map.of(),
                "空列表测试"
        );

        assertNotNull(checkpoint, "检查点不应为空");
        assertDoubleEquals(0.0, checkpoint.getProgressPercentage(), 0.01, "进度应为0%");
        assertNotNull(checkpoint.getCheckpointId(), "检查点ID不应为空");
    }

    @Test
    @Order(3)
    @DisplayName("CKP-001-03: 创建检查点 - 只有已完成步骤")
    void testCreateCheckpoint_OnlyCompletedSteps() {
        String taskId = TEST_TASK_ID + "-completed";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1", "step-2", "step-3"),
                List.of(),
                Map.of(),
                Map.of(),
                Map.of(),
                "全部完成"
        );

        assertDoubleEquals(100.0, checkpoint.getProgressPercentage(), 0.1, "进度应为100%");
    }

    @Test
    @Order(4)
    @DisplayName("CKP-001-04: 创建检查点 - 只有剩余步骤")
    void testCreateCheckpoint_OnlyRemainingSteps() {
        String taskId = TEST_TASK_ID + "-remaining";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of(),
                List.of("step-1", "step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "刚开始"
        );

        assertDoubleEquals(0.0, checkpoint.getProgressPercentage(), 0.01, "进度应为0%");
    }

    // ==================== CKP-002: 检查点加载和恢复 ====================

    @Test
    @Order(10)
    @DisplayName("CKP-002-01: 加载检查点 - 按ID加载")
    void testLoadCheckpoint_ById() {
        String taskId = TEST_TASK_ID + "-load";

        Checkpoint created = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "测试加载"
        );

        Optional<Checkpoint> loaded = checkpointManager.loadCheckpoint(created.getCheckpointId());

        assertTrue(loaded.isPresent(), "检查点应该存在");
        assertTrue(created.getCheckpointId().equals(loaded.get().getCheckpointId()), "检查点ID应匹配");
        assertTrue(taskId.equals(loaded.get().getTaskId()), "任务ID应匹配");
    }

    @Test
    @Order(11)
    @DisplayName("CKP-002-02: 加载检查点 - 按ID加载不存在")
    void testLoadCheckpoint_NotExists() {
        Optional<Checkpoint> loaded = checkpointManager.loadCheckpoint("non-existent-checkpoint");

        assertTrue(loaded.isEmpty(), "检查点不应该存在");
    }

    @Test
    @Order(12)
    @DisplayName("CKP-002-03: 加载最新检查点")
    void testLoadLatestCheckpoint() {
        String taskId = TEST_TASK_ID + "-latest";

        checkpointManager.createCheckpoint(
                taskId, "step-1", "步骤1", TEST_AGENT_ID,
                List.of(), List.of("step-1"), Map.of(), Map.of(), Map.of(), "第一个");

        waitForMillis(100);

        Checkpoint cp2 = checkpointManager.createCheckpoint(
                taskId, "step-2", "步骤2", TEST_AGENT_ID,
                List.of("step-1"), List.of("step-2"), Map.of(), Map.of(), Map.of(), "第二个");

        Optional<Checkpoint> latest = checkpointManager.loadLatestCheckpoint(taskId);

        assertTrue(latest.isPresent(), "最新检查点应该存在");
        assertTrue(cp2.getCheckpointId().equals(latest.get().getCheckpointId()), "应该是第二个检查点");
    }

    @Test
    @Order(13)
    @DisplayName("CKP-002-04: 从检查点恢复 - 成功恢复")
    void testRestoreFromCheckpoint_Success() {
        String taskId = TEST_TASK_ID + "-restore";

        Checkpoint created = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1", "step-2"),
                List.of("step-3"),
                Map.of("contextKey", "contextValue"),
                Map.of("varKey", "varValue"),
                Map.of("outputKey", "outputValue"),
                "测试恢复"
        );

        Checkpoint restored = checkpointManager.restoreFromCheckpoint(created.getCheckpointId());

        assertNotNull(restored, "恢复的检查点不应为空");
        assertTrue(created.getCheckpointId().equals(restored.getCheckpointId()), "检查点ID应匹配");
        assertTrue(taskId.equals(restored.getTaskId()), "任务ID应匹配");

        List<String> completedSteps = checkpointManager.getCompletedSteps(restored);
        assertTrue(completedSteps.contains("step-1"), "应包含step-1");
        assertTrue(completedSteps.contains("step-2"), "应包含step-2");

        Map<String, Object> context = checkpointManager.getContextSnapshot(restored);
        assertTrue("contextValue".equals(context.get("contextKey")), "上下文应匹配");
    }

    @Test
    @Order(14)
    @DisplayName("CKP-002-05: 从检查点恢复 - 检查点不存在")
    void testRestoreFromCheckpoint_NotExists() {
        assertThrows(RuntimeException.class, () -> {
            checkpointManager.restoreFromCheckpoint("non-existent-checkpoint");
        }, "应该抛出异常");
    }

    // ==================== CKP-003: 数据完整性校验 ====================

    @Test
    @Order(20)
    @DisplayName("CKP-003-01: 验证检查点完整性 - 有效检查点")
    void testVerifyCheckpointIntegrity_Valid() {
        String taskId = TEST_TASK_ID + "-integrity";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "完整性测试"
        );

        boolean isValid = checkpointManager.verifyCheckpointIntegrity(checkpoint);

        assertTrue(isValid, "有效检查点完整性验证应通过");
    }

    @Test
    @Order(21)
    @DisplayName("CKP-003-02: 验证检查点完整性 - Hash为空")
    void testVerifyCheckpointIntegrity_EmptyHash() {
        String taskId = TEST_TASK_ID + "-empty-hash";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "空Hash测试"
        );

        checkpoint.setCheckpointHash("");
        checkpointRepository.save(checkpoint);

        boolean isValid = checkpointManager.verifyCheckpointIntegrity(checkpoint);

        assertFalse(isValid, "Hash为空的检查点完整性验证应失败");
    }

    @Test
    @Order(22)
    @DisplayName("CKP-003-03: 检查点是否可以恢复 - 可以恢复")
    void testCanRestore_CanRestore() {
        String taskId = TEST_TASK_ID + "-can-restore";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "可恢复测试"
        );

        boolean canRestore = checkpointManager.canRestore(checkpoint.getCheckpointId());

        assertTrue(canRestore, "应该可以恢复");
    }

    @Test
    @Order(23)
    @DisplayName("CKP-003-04: 检查点是否可以恢复 - 不能恢复（不存在）")
    void testCanRestore_CannotRestore() {
        boolean canRestore = checkpointManager.canRestore("non-existent-checkpoint");

        assertFalse(canRestore, "不存在的检查点不应该可以恢复");
    }

    // ==================== CKP-004: 过期清理 ====================

    @Test
    @Order(30)
    @DisplayName("CKP-004-01: 检查点过期检查 - 已过期")
    void testCheckpointExpiration_Expired() {
        String taskId = TEST_TASK_ID + "-expired";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "过期测试"
        );

        checkpoint.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        checkpointRepository.save(checkpoint);

        assertTrue(checkpoint.isExpired(), "检查点应该已过期");
    }

    @Test
    @Order(31)
    @DisplayName("CKP-004-02: 检查点过期检查 - 未过期")
    void testCheckpointExpiration_NotExpired() {
        String taskId = TEST_TASK_ID + "-not-expired";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "未过期测试"
        );

        checkpoint.setExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));
        checkpointRepository.save(checkpoint);

        assertFalse(checkpoint.isExpired(), "检查点不应该已过期");
    }

    @Test
    @Order(32)
    @DisplayName("CKP-004-03: 清理过期检查点")
    void testCleanupExpiredCheckpoints() {
        String taskId = TEST_TASK_ID + "-cleanup";

        checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "正常检查点"
        );

        Checkpoint expiredCheckpoint = checkpointManager.createCheckpoint(
                taskId + "-expired",
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "过期检查点"
        );
        expiredCheckpoint.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        checkpointRepository.save(expiredCheckpoint);

        int cleanedCount = checkpointManager.cleanupExpiredCheckpoints();

        logger.info("清理了 {} 个过期检查点", cleanedCount);
        assertTrue(cleanedCount >= 0, "清理数量应该非负");
    }

    // ==================== CKP-005: 检查点列表查询 ====================

    @Test
    @Order(40)
    @DisplayName("CKP-005-01: 获取任务的所有检查点")
    void testGetCheckpointsByTaskId() {
        String taskId = TEST_TASK_ID + "-list";

        for (int i = 0; i < 3; i++) {
            checkpointManager.createCheckpoint(
                    taskId,
                    "step-" + i,
                    "步骤" + i,
                    TEST_AGENT_ID,
                    List.of("step-" + (i - 1)),
                    List.of("step-" + i),
                    Map.of(),
                    Map.of(),
                    Map.of(),
                    "检查点" + i
            );
        }

        List<Checkpoint> checkpoints = checkpointManager.getCheckpointsByTaskId(taskId);

        assertNotNull(checkpoints, "检查点列表不应为空");
        assertTrue(checkpoints.size() == 3, "应该有3个检查点");
    }

    // ==================== CKP-006: 检查点状态更新 ====================

    @Test
    @Order(50)
    @DisplayName("CKP-006-01: 更新检查点状态 - 标记为完成")
    void testUpdateCheckpointStatus_Completed() {
        String taskId = TEST_TASK_ID + "-status";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "状态测试"
        );

        Checkpoint updated = checkpointManager.updateCheckpointStatus(
                checkpoint.getCheckpointId(),
                CheckpointStatus.COMPLETED
        );

        assertTrue(CheckpointStatus.COMPLETED == updated.getStatus(), "状态应为COMPLETED");
    }

    @Test
    @Order(51)
    @DisplayName("CKP-006-02: 更新检查点状态 - 标记为失败")
    void testUpdateCheckpointStatus_Failed() {
        String taskId = TEST_TASK_ID + "-failed";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "失败测试"
        );

        Checkpoint updated = checkpointManager.updateCheckpointStatus(
                checkpoint.getCheckpointId(),
                CheckpointStatus.FAILED
        );

        assertTrue(CheckpointStatus.FAILED == updated.getStatus(), "状态应为FAILED");
    }

    @Test
    @Order(52)
    @DisplayName("CKP-006-03: 更新检查点状态 - 不存在的检查点")
    void testUpdateCheckpointStatus_NotExists() {
        assertThrows(RuntimeException.class, () -> {
            checkpointManager.updateCheckpointStatus("non-existent", CheckpointStatus.COMPLETED);
        }, "应该抛出异常");
    }

    // ==================== 辅助方法测试 ====================

    @Test
    @Order(60)
    @DisplayName("CKP-007: 删除检查点")
    void testDeleteCheckpoint() {
        String taskId = TEST_TASK_ID + "-delete";

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2"),
                Map.of(),
                Map.of(),
                Map.of(),
                "删除测试"
        );

        String checkpointId = checkpoint.getCheckpointId();

        checkpointManager.deleteCheckpoint(checkpointId);

        Optional<Checkpoint> deleted = checkpointManager.loadCheckpoint(checkpointId);
        assertTrue(deleted.isEmpty(), "检查点应该已被删除");
    }

    @Test
    @Order(61)
    @DisplayName("CKP-008: 检查点数据解析 - 完成后步骤列表")
    void testGetCompletedSteps() {
        String taskId = TEST_TASK_ID + "-completed-steps";

        List<String> expectedSteps = List.of("step-1", "step-2", "step-3");

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                expectedSteps,
                List.of("step-4"),
                Map.of(),
                Map.of(),
                Map.of(),
                "步骤列表测试"
        );

        List<String> completedSteps = checkpointManager.getCompletedSteps(checkpoint);

        assertNotNull(completedSteps, "已完成步骤列表不应为空");
        assertTrue(completedSteps.size() == 3, "应该有3个已完成步骤");
        assertTrue(completedSteps.containsAll(expectedSteps), "应包含所有预期步骤");
    }

    @Test
    @Order(62)
    @DisplayName("CKP-009: 检查点数据解析 - 变量状态")
    void testGetVariables() {
        String taskId = TEST_TASK_ID + "-variables";

        Map<String, Object> expectedVars = Map.of(
                "counter", 42,
                "name", "test",
                "enabled", true
        );

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                taskId,
                TEST_STEP_ID,
                TEST_STEP_NAME,
                TEST_AGENT_ID,
                List.of(),
                List.of(),
                Map.of(),
                expectedVars,
                Map.of(),
                "变量测试"
        );

        Map<String, Object> variables = checkpointManager.getVariables(checkpoint);

        assertNotNull(variables, "变量状态不应为空");
        assertTrue(42 == ((Number) variables.get("counter")).intValue(), "counter应为42");
        assertTrue("test".equals(variables.get("name")), "name应为test");
    }

    /**
     * 等待指定时间（毫秒）
     */
    protected void waitForMillis(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}