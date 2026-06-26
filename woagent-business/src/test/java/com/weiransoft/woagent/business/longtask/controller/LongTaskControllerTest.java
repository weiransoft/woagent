package com.weiransoft.woagent.business.longtask.controller;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.longtask.config.LongTaskTestConfiguration;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.entity.LongTask;
import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.enums.LongTaskStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskPriority;
import com.weiransoft.woagent.business.longtask.manager.CheckpointManager;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.longtask.repository.CheckpointRepository;
import com.weiransoft.woagent.business.longtask.repository.LongTaskRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskItemRepository;
import com.weiransoft.woagent.business.longtask.repository.TaskListRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LongTaskController 单元测试
 *
 * 测试覆盖：
 * - LTC-001: Agent Loop 控制
 * - LTC-002: 任务完成检查
 * - LTC-003: 断点续传支持
 * - LTC-004: 进度跟踪
 * - LTC-005: 任务生命周期管理
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Import(LongTaskTestConfiguration.class)
@DisplayName("LongTaskController 单元测试")
public class LongTaskControllerTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private LongTaskRepository longTaskRepository;

    @Autowired
    private TaskListRepository taskListRepository;

    @Autowired
    private TaskItemRepository taskItemRepository;

    @Autowired
    private CheckpointRepository checkpointRepository;

    @Autowired
    private CheckpointManager checkpointManager;

    @Autowired
    private TaskListManager taskListManager;

    @Autowired
    private LongTaskController longTaskController;

    private static final String TEST_CREATOR = "test-creator-controller";
    private static final String TEST_AGENT_ID = "test-agent-controller";
    private static final String TEST_AGENT_ID_2 = "test-agent-controller-2";

    @BeforeEach
    public void setUp() {
        logger.info("清理测试数据");
        cleanupAllTestData();
    }

    @AfterEach
    public void tearDown() {
        logger.info("测试方法执行完成");
    }

    @AfterAll
    void tearDownClass() {
        cleanupAllTestData();
    }

    /**
     * 清理所有测试数据
     */
    private void cleanupAllTestData() {
        // 清理检查点
        List<Checkpoint> checkpoints = checkpointRepository.findAll();
        for (Checkpoint cp : checkpoints) {
            if (cp.getTaskId() != null && cp.getTaskId().contains("test-")) {
                checkpointRepository.delete(cp);
            }
        }
        // 清理任务项
        List<TaskList> taskLists = taskListRepository.findByCreatedBy(TEST_CREATOR);
        for (TaskList tl : taskLists) {
            taskItemRepository.deleteByTaskListId(tl.getTaskListId());
            taskListRepository.delete(tl);
        }
        // 清理长程任务
        List<LongTask> longTasks = longTaskRepository.findByCreatorId(TEST_CREATOR);
        for (LongTask lt : longTasks) {
            longTaskRepository.delete(lt);
        }
    }

    private String generateUniqueId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    /**
     * 创建测试用长程任务
     */
    private LongTask createTestLongTask(String title) {
        String taskId = "lt-" + generateUniqueId();

        // 创建任务清单
        TaskList taskList = taskListManager.createTaskList(
                "清单-" + generateUniqueId(),
                "测试清单",
                TEST_CREATOR
        );

        // 添加任务项
        taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "任务1",
                "测试任务1",
                TaskPriority.HIGH,
                TEST_CREATOR
        );
        taskListManager.addTaskItem(
                taskList.getTaskListId(),
                "任务2",
                "测试任务2",
                TaskPriority.MEDIUM,
                TEST_CREATOR
        );

        // 创建长程任务
        LongTask longTask = new LongTask(taskId, title);
        longTask.setDescription("测试长程任务");
        longTask.setStatus(LongTaskStatus.PLANNING);
        longTask.setTaskListId(taskList.getTaskListId());
        longTask.setCreatorId(TEST_CREATOR);
        longTask.setCurrentAgentId(TEST_AGENT_ID);
        longTask.updateProgress(0, 2);

        return longTaskRepository.save(longTask);
    }

    // ==================== LTC-001: Agent Loop 控制 ====================

    @Test
    @Order(1)
    @DisplayName("LTC-001-01: 启动任务")
    void testStartTask() {
        LongTask longTask = createTestLongTask("启动测试任务");

        LongTaskController.LoopProgress progress = longTaskController.startTask(
                longTask.getTaskId(),
                TEST_AGENT_ID
        );

        assertNotNull(progress, "循环进度不应为空");
        assertEquals(longTask.getTaskId(), progress.getTaskId(), "任务ID应匹配");
        assertEquals(TEST_AGENT_ID, progress.getAgentId(), "Agent ID应匹配");
        assertEquals(0, progress.getIterationCount(), "迭代计数应为0");
        assertFalse(progress.isPaused(), "不应处于暂停状态");
        assertFalse(progress.isCancelled(), "不应处于取消状态");

        // 验证任务状态已更新
        Optional<LongTask> updated = longTaskRepository.findById(longTask.getTaskId());
        assertTrue(updated.isPresent(), "任务应存在");
        assertEquals(LongTaskStatus.RUNNING, updated.get().getStatus(), "任务状态应为RUNNING");
        assertEquals(TEST_AGENT_ID, updated.get().getCurrentAgentId(), "Agent ID应匹配");

        logger.info("启动任务成功: {}", progress.toString());
    }

    @Test
    @Order(2)
    @DisplayName("LTC-001-02: 开始循环迭代")
    void testBeginLoopIteration() {
        LongTask longTask = createTestLongTask("循环迭代测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        boolean shouldContinue = longTaskController.beginLoopIteration(longTask.getTaskId());

        assertTrue(shouldContinue, "应该继续执行");
    }

    @Test
    @Order(3)
    @DisplayName("LTC-001-03: 记录步骤完成")
    void testRecordStepCompletion() {
        LongTask longTask = createTestLongTask("步骤完成测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        longTaskController.recordStepCompletion(
                longTask.getTaskId(),
                "step-1",
                "步骤1"
        );

        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());
        assertNotNull(progress, "进度不应为空");
        assertEquals(1, progress.getCompletedStepsInCurrentCheckpoint(), "已完成步骤数应为1");
    }

    @Test
    @Order(4)
    @DisplayName("LTC-001-04: 获取退出原因 - 初始为空")
    void testGetExitReason_Initial() {
        LongTask longTask = createTestLongTask("退出原因测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        String exitReason = longTaskController.getExitReason(longTask.getTaskId());

        assertNotNull(exitReason, "退出原因不应为空");
        assertEquals("", exitReason, "初始退出原因应为空");
    }

    // ==================== LTC-002: 任务完成检查 ====================

    @Test
    @Order(10)
    @DisplayName("LTC-002-01: 检查是否应该退出循环 - 未完成")
    void testShouldExitLoop_NotCompleted() {
        LongTask longTask = createTestLongTask("未完成检查测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        boolean shouldExit = longTaskController.shouldExitLoop(longTask.getTaskId());

        // 因为任务项还未完成，所以不应退出
        assertFalse(shouldExit, "任务未完成，不应退出");
    }

    @Test
    @Order(11)
    @DisplayName("LTC-002-02: 检查是否应该退出循环 - 全部完成")
    void testShouldExitLoop_AllCompleted() {
        LongTask longTask = createTestLongTask("全部完成检查测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        // 完成所有任务项
        List<TaskItem> items = taskListManager.getTaskItems(longTask.getTaskListId());
        for (TaskItem item : items) {
            taskListManager.completeTaskItem(item.getTaskId());
        }

        boolean shouldExit = longTaskController.shouldExitLoop(longTask.getTaskId());

        assertTrue(shouldExit, "任务全部完成，应该退出");
        assertEquals("所有任务完成", longTaskController.getExitReason(longTask.getTaskId()), "退出原因应为'所有任务完成'");
    }

    @Test
    @Order(12)
    @DisplayName("LTC-002-03: 检查是否应该退出循环 - 暂停")
    void testShouldExitLoop_Paused() {
        LongTask longTask = createTestLongTask("暂停检查测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);
        longTaskController.pauseTask(longTask.getTaskId(), false);

        boolean shouldExit = longTaskController.shouldExitLoop(longTask.getTaskId());

        assertTrue(shouldExit, "任务已暂停，应该退出");
    }

    @Test
    @Order(13)
    @DisplayName("LTC-002-04: 检查是否应该退出循环 - 取消")
    void testShouldExitLoop_Cancelled() {
        LongTask longTask = createTestLongTask("取消检查测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);
        longTaskController.cancelTask(longTask.getTaskId());

        boolean shouldExit = longTaskController.shouldExitLoop(longTask.getTaskId());

        assertTrue(shouldExit, "任务已取消，应该退出");
    }

    // ==================== LTC-003: 断点续传支持 ====================

    @Test
    @Order(20)
    @DisplayName("LTC-003-01: 保存检查点")
    void testSaveCheckpoint() {
        LongTask longTask = createTestLongTask("保存检查点测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());

        String checkpointId = longTaskController.saveCheckpointForTask(
                longTask.getTaskId(),
                progress,
                "测试保存"
        );

        assertNotNull(checkpointId, "检查点ID不应为空");

        // 验证检查点已创建
        Optional<Checkpoint> checkpoint = checkpointManager.loadCheckpoint(checkpointId);
        assertTrue(checkpoint.isPresent(), "检查点应存在");
        assertEquals(longTask.getTaskId(), checkpoint.get().getTaskId(), "任务ID应匹配");

        logger.info("保存检查点成功: {}", checkpointId);
    }

    @Test
    @Order(21)
    @DisplayName("LTC-003-02: 从检查点恢复")
    void testRestoreFromCheckpoint() {
        LongTask longTask = createTestLongTask("恢复检查点测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        // 完成第一个任务项
        List<TaskItem> items = taskListManager.getTaskItems(longTask.getTaskListId());
        if (!items.isEmpty()) {
            taskListManager.completeTaskItem(items.get(0).getTaskId());
        }

        // 保存检查点
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());
        String checkpointId = longTaskController.saveCheckpointForTask(
                longTask.getTaskId(),
                progress,
                "恢复前保存"
        );

        // 暂停任务
        longTaskController.pauseTask(longTask.getTaskId(), false);

        // 从检查点恢复
        LongTaskController.LoopProgress restoredProgress = longTaskController.restoreFromCheckpoint(
                longTask.getTaskId(),
                checkpointId,
                TEST_AGENT_ID_2
        );

        assertNotNull(restoredProgress, "恢复后的进度不应为空");
        assertEquals(checkpointId, restoredProgress.getLastCheckpointId(), "检查点ID应匹配");
        assertEquals(TEST_AGENT_ID_2, restoredProgress.getAgentId(), "新Agent ID应匹配");

        // 验证任务项状态已恢复
        Optional<LongTask> updatedTask = longTaskRepository.findById(longTask.getTaskId());
        assertTrue(updatedTask.isPresent(), "任务应存在");
        assertEquals(checkpointId, updatedTask.get().getCheckpointId(), "任务检查点ID应匹配");
        assertEquals(LongTaskStatus.RUNNING, updatedTask.get().getStatus(), "任务状态应为RUNNING");

        logger.info("从检查点恢复成功");
    }

    @Test
    @Order(22)
    @DisplayName("LTC-003-03: 从检查点恢复 - 无效检查点")
    void testRestoreFromCheckpoint_InvalidCheckpoint() {
        LongTask longTask = createTestLongTask("无效检查点测试任务");

        assertThrows(RuntimeException.class, () -> {
            longTaskController.restoreFromCheckpoint(
                    longTask.getTaskId(),
                    "non-existent-checkpoint",
                    TEST_AGENT_ID
            );
        }, "应该抛出异常");
    }

    // ==================== LTC-004: 进度跟踪 ====================

    @Test
    @Order(30)
    @DisplayName("LTC-004-01: 获取任务状态")
    void testGetTaskStatus() {
        LongTask longTask = createTestLongTask("状态查询测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        Map<String, Object> status = longTaskController.getTaskStatus(longTask.getTaskId());

        assertNotNull(status, "状态不应为空");
        assertEquals(longTask.getTaskId(), status.get("taskId"), "任务ID应匹配");
        assertEquals("状态查询测试任务", status.get("title"), "标题应匹配");
        assertEquals(TEST_AGENT_ID, status.get("currentAgentId"), "Agent ID应匹配");
        assertEquals(LongTaskStatus.RUNNING.name(), status.get("status").toString(), "状态应为RUNNING");
    }

    @Test
    @Order(31)
    @DisplayName("LTC-004-02: 检查任务是否在运行")
    void testIsTaskRunning() {
        LongTask longTask = createTestLongTask("运行检查测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        boolean isRunning = longTaskController.isTaskRunning(longTask.getTaskId());

        assertTrue(isRunning, "任务应该在运行");
    }

    @Test
    @Order(32)
    @DisplayName("LTC-004-03: 检查任务是否在运行 - 已暂停")
    void testIsTaskRunning_Paused() {
        LongTask longTask = createTestLongTask("暂停运行检查测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);
        longTaskController.pauseTask(longTask.getTaskId(), false);

        boolean isRunning = longTaskController.isTaskRunning(longTask.getTaskId());

        assertFalse(isRunning, "任务已暂停，不应在运行");
    }

    @Test
    @Order(33)
    @DisplayName("LTC-004-04: 获取活跃循环数量")
    void testGetActiveLoopCount() {
        LongTask longTask1 = createTestLongTask("活跃循环测试1");
        LongTask longTask2 = createTestLongTask("活跃循环测试2");

        longTaskController.startTask(longTask1.getTaskId(), TEST_AGENT_ID);
        longTaskController.startTask(longTask2.getTaskId(), TEST_AGENT_ID);

        int activeCount = longTaskController.getActiveLoopCount();

        assertTrue(activeCount >= 2, "活跃循环数量应至少为2");
    }

    // ==================== LTC-005: 任务生命周期管理 ====================

    @Test
    @Order(40)
    @DisplayName("LTC-005-01: 暂停任务")
    void testPauseTask() {
        LongTask longTask = createTestLongTask("暂停测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        boolean paused = longTaskController.pauseTask(longTask.getTaskId(), true);

        assertTrue(paused, "暂停应该成功");

        // 验证任务状态
        Optional<LongTask> updated = longTaskRepository.findById(longTask.getTaskId());
        assertTrue(updated.isPresent(), "任务应存在");
        assertEquals(LongTaskStatus.PAUSED, updated.get().getStatus(), "任务状态应为PAUSED");

        // 验证循环进度已移除
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());
        assertNull(progress, "循环进度应该已移除");
    }

    @Test
    @Order(41)
    @DisplayName("LTC-005-02: 暂停任务 - 不保存检查点")
    void testPauseTask_WithoutCheckpoint() {
        LongTask longTask = createTestLongTask("暂停不保存检查点测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        boolean paused = longTaskController.pauseTask(longTask.getTaskId(), false);

        assertTrue(paused, "暂停应该成功");

        // 验证没有新的检查点
        Optional<LongTask> updated = longTaskRepository.findById(longTask.getTaskId());
        assertTrue(updated.isPresent(), "任务应存在");
        assertNull(updated.get().getCheckpointId(), "检查点ID应该为空");
    }

    @Test
    @Order(42)
    @DisplayName("LTC-005-03: 恢复任务")
    void testResumeTask() {
        LongTask longTask = createTestLongTask("恢复测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        // 保存检查点
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());
        String checkpointId = longTaskController.saveCheckpointForTask(
                longTask.getTaskId(),
                progress,
                "恢复前保存"
        );

        // 暂停
        longTaskController.pauseTask(longTask.getTaskId(), false);

        // 恢复
        LongTaskController.LoopProgress resumedProgress = longTaskController.resumeTask(
                longTask.getTaskId(),
                TEST_AGENT_ID_2
        );

        assertNotNull(resumedProgress, "恢复后的进度不应为空");
        assertEquals(checkpointId, resumedProgress.getLastCheckpointId(), "检查点ID应匹配");
        assertEquals(TEST_AGENT_ID_2, resumedProgress.getAgentId(), "新Agent ID应匹配");

        // 验证任务状态
        Optional<LongTask> updated = longTaskRepository.findById(longTask.getTaskId());
        assertTrue(updated.isPresent(), "任务应存在");
        assertEquals(LongTaskStatus.RUNNING, updated.get().getStatus(), "任务状态应为RUNNING");
    }

    @Test
    @Order(43)
    @DisplayName("LTC-005-04: 恢复任务 - 无法恢复状态")
    void testResumeTask_CannotResume() {
        LongTask longTask = createTestLongTask("无法恢复测试任务");
        // 任务处于PLANNING状态，无法恢复

        assertThrows(RuntimeException.class, () -> {
            longTaskController.resumeTask(longTask.getTaskId(), TEST_AGENT_ID);
        }, "应该抛出异常");
    }

    @Test
    @Order(44)
    @DisplayName("LTC-005-05: 取消任务")
    void testCancelTask() {
        LongTask longTask = createTestLongTask("取消测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        longTaskController.cancelTask(longTask.getTaskId());

        // 验证任务状态
        Optional<LongTask> updated = longTaskRepository.findById(longTask.getTaskId());
        assertTrue(updated.isPresent(), "任务应存在");
        assertEquals(LongTaskStatus.CANCELLED, updated.get().getStatus(), "任务状态应为CANCELLED");

        // 验证循环进度已移除
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());
        assertNull(progress, "循环进度应该已移除");
    }

    @Test
    @Order(45)
    @DisplayName("LTC-005-06: 完成任务")
    void testCompleteTask() {
        LongTask longTask = createTestLongTask("完成测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        // 完成所有任务项
        List<TaskItem> items = taskListManager.getTaskItems(longTask.getTaskListId());
        for (TaskItem item : items) {
            taskListManager.completeTaskItem(item.getTaskId());
        }

        longTaskController.completeTask(longTask.getTaskId());

        // 验证任务状态
        Optional<LongTask> updated = longTaskRepository.findById(longTask.getTaskId());
        assertTrue(updated.isPresent(), "任务应存在");
        assertEquals(LongTaskStatus.COMPLETED, updated.get().getStatus(), "任务状态应为COMPLETED");
        assertNotNull(updated.get().getCompletedAt(), "完成时间不应为空");
    }

    // ==================== 循环进度内部类测试 ====================

    @Test
    @Order(50)
    @DisplayName("LTC-006-01: LoopProgress 迭代计数")
    void testLoopProgress_IterationCount() {
        LongTask longTask = createTestLongTask("迭代计数测试任务");
        LongTaskController.LoopProgress progress = longTaskController.startTask(
                longTask.getTaskId(),
                TEST_AGENT_ID
        );

        assertEquals(0, progress.getIterationCount(), "初始迭代计数为0");

        longTaskController.beginLoopIteration(longTask.getTaskId());
        assertEquals(1, progress.getIterationCount(), "迭代计数应为1");

        longTaskController.beginLoopIteration(longTask.getTaskId());
        assertEquals(2, progress.getIterationCount(), "迭代计数应为2");
    }

    @Test
    @Order(51)
    @DisplayName("LTC-006-02: LoopProgress 已完成步骤计数")
    void testLoopProgress_CompletedSteps() {
        LongTask longTask = createTestLongTask("已完成步骤测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());

        assertEquals(0, progress.getCompletedStepsInCurrentCheckpoint(), "初始已完成步骤为0");

        longTaskController.recordStepCompletion(longTask.getTaskId(), "step-1", "步骤1");
        assertEquals(1, progress.getCompletedStepsInCurrentCheckpoint(), "已完成步骤应为1");

        longTaskController.recordStepCompletion(longTask.getTaskId(), "step-2", "步骤2");
        assertEquals(2, progress.getCompletedStepsInCurrentCheckpoint(), "已完成步骤应为2");
    }

    @Test
    @Order(52)
    @DisplayName("LTC-006-03: LoopProgress 重置已完成步骤")
    void testLoopProgress_ResetCompletedSteps() {
        LongTask longTask = createTestLongTask("重置步骤测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        // 完成多个步骤
        longTaskController.recordStepCompletion(longTask.getTaskId(), "step-1", "步骤1");
        longTaskController.recordStepCompletion(longTask.getTaskId(), "step-2", "步骤2");

        // 获取进度并重置
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());
        progress.resetCompletedSteps();

        assertEquals(0, progress.getCompletedStepsInCurrentCheckpoint(), "已完成步骤应已重置");
    }

    @Test
    @Order(53)
    @DisplayName("LTC-006-04: LoopProgress 运行时间计算")
    void testLoopProgress_RunningMinutes() {
        LongTask longTask = createTestLongTask("运行时间测试任务");
        longTaskController.startTask(longTask.getTaskId(), TEST_AGENT_ID);

        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(longTask.getTaskId());

        // 等待一小段时间
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long runningMinutes = progress.getRunningMinutes();
        assertTrue(runningMinutes >= 0, "运行时间应该非负");
    }
}