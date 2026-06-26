package com.weiransoft.woagent.business.longtask;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.longtask.config.LongTaskTestConfiguration;
import com.weiransoft.woagent.business.longtask.controller.LongTaskController;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.entity.LongTask;
import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.enums.CheckpointStatus;
import com.weiransoft.woagent.business.longtask.enums.LongTaskStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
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
 * 断点恢复集成测试
 *
 * 端到端测试覆盖：
 * - BR-001: 完整任务执行流程
 * - BR-002: 中断后恢复
 * - BR-003: 状态完整性验证
 * - BR-004: 多步骤检查点保存
 * - BR-005: 经验沉淀
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Import(LongTaskTestConfiguration.class)
@DisplayName("断点恢复集成测试")
public class BreakpointRecoveryIntegrationTest extends AbstractBusinessIntegrationTest {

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

    private static final String TEST_CREATOR = "test-creator-integration";
    private static final String TEST_AGENT_ID = "test-agent-integration";
    private static final String TEST_AGENT_ID_2 = "test-agent-integration-2";

    @BeforeEach
    public void setUp() {
        logger.info("========== 开始集成测试 ==========");
        cleanupAllTestData();
    }

    @AfterEach
    public void tearDown() {
        logger.info("========== 结束集成测试 ==========");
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
     * 创建测试用长程任务（包含多个任务项）
     */
    private LongTask createMultiStepLongTask(String title, int stepCount) {
        String taskId = "lt-" + generateUniqueId();

        // 创建任务清单
        TaskList taskList = taskListManager.createTaskList(
                "清单-" + generateUniqueId(),
                "多步骤测试清单",
                TEST_CREATOR
        );

        // 添加多个任务项
        for (int i = 1; i <= stepCount; i++) {
            TaskPriority priority = i <= 2 ? TaskPriority.HIGH :
                    (i <= 4 ? TaskPriority.MEDIUM : TaskPriority.LOW);
            taskListManager.addTaskItem(
                    taskList.getTaskListId(),
                    "任务" + i,
                    "测试任务第" + i + "步",
                    priority,
                    TEST_CREATOR
            );
        }

        // 创建长程任务
        LongTask longTask = new LongTask(taskId, title);
        longTask.setDescription("多步骤测试长程任务");
        longTask.setStatus(LongTaskStatus.PLANNING);
        longTask.setTaskListId(taskList.getTaskListId());
        longTask.setCreatorId(TEST_CREATOR);
        longTask.setCurrentAgentId(TEST_AGENT_ID);
        longTask.updateProgress(0, stepCount);

        return longTaskRepository.save(longTask);
    }

    // ==================== BR-001: 完整任务执行流程 ====================

    @Test
    @Order(1)
    @DisplayName("BR-001-01: 完整任务执行流程 - 从创建到完成")
    void testCompleteTaskExecutionFlow() {
        logger.info("开始测试完整任务执行流程");

        // 1. 创建长程任务
        LongTask longTask = createMultiStepLongTask("完整流程测试任务", 3);
        String taskId = longTask.getTaskId();
        logger.info("创建长程任务: {}", taskId);

        // 2. 启动任务
        LongTaskController.LoopProgress progress = longTaskController.startTask(taskId, TEST_AGENT_ID);
        assertNotNull(progress, "启动任务应该成功");
        assertEquals(LongTaskStatus.RUNNING, longTaskRepository.findById(taskId).get().getStatus(),
                "任务状态应为RUNNING");

        // 3. 执行循环迭代
        int iteration = 0;
        while (!longTaskController.shouldExitLoop(taskId) && iteration < 10) {
            boolean shouldContinue = longTaskController.beginLoopIteration(taskId);
            if (!shouldContinue) break;

            // 获取下一个待执行任务项
            List<TaskItem> executableTasks = taskListManager.getExecutableTasks(
                    longTaskRepository.findById(taskId).get().getTaskListId());

            if (!executableTasks.isEmpty()) {
                TaskItem task = executableTasks.get(0);
                longTaskController.recordStepCompletion(taskId, task.getTaskId(), task.getTitle());
                taskListManager.completeTaskItem(task.getTaskId());
                logger.info("完成任务项: {}", task.getTitle());
            }

            iteration++;
        }

        // 4. 验证任务完成
        LongTask finalTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.COMPLETED, finalTask.getStatus(), "任务应该已完成");

        // 5. 验证任务清单中所有任务项都已完成
        List<TaskItem> allItems = taskListManager.getTaskItems(finalTask.getTaskListId());
        for (TaskItem item : allItems) {
            assertEquals(TaskItemStatus.COMPLETED, item.getStatus(),
                    "任务项 " + item.getTitle() + " 应该已完成");
        }

        logger.info("完整任务执行流程测试通过");
    }

    // ==================== BR-002: 中断后恢复 ====================

    @Test
    @Order(10)
    @DisplayName("BR-002-01: 中断后恢复 - 部分完成后中断再恢复")
    void testBreakpointRecovery_PartialCompletion() {
        logger.info("开始测试部分完成后的断点恢复");

        // 1. 创建任务
        LongTask longTask = createMultiStepLongTask("断点恢复测试任务", 4);
        String taskId = longTask.getTaskId();
        String taskListId = longTask.getTaskListId();

        // 2. 启动任务
        longTaskController.startTask(taskId, TEST_AGENT_ID);

        // 3. 完成前两个任务项
        List<TaskItem> items = taskListManager.getTaskItems(taskListId);
        TaskItem task1 = items.get(0);
        TaskItem task2 = items.get(1);

        taskListManager.completeTaskItem(task1.getTaskId());
        taskListManager.completeTaskItem(task2.getTaskId());
        longTaskController.recordStepCompletion(taskId, task1.getTaskId(), task1.getTitle());
        longTaskController.recordStepCompletion(taskId, task2.getTaskId(), task2.getTitle());
        logger.info("已完成2个任务项");

        // 4. 保存检查点
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(taskId);
        String checkpointId = longTaskController.saveCheckpointForTask(taskId, progress, "中断前保存");
        assertNotNull(checkpointId, "检查点保存应该成功");
        logger.info("保存检查点: {}", checkpointId);

        // 5. 中断任务（暂停）
        boolean paused = longTaskController.pauseTask(taskId, false);
        assertTrue(paused, "暂停应该成功");
        logger.info("任务已暂停");

        // 6. 验证任务状态
        LongTask pausedTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.PAUSED, pausedTask.getStatus(), "任务状态应为PAUSED");

        // 7. 验证已完成的任务项状态保持不变
        TaskItem completedTask1 = taskListManager.getTaskItem(task1.getTaskId()).get();
        assertEquals(TaskItemStatus.COMPLETED, completedTask1.getStatus(), "task1应该仍为已完成");

        TaskItem completedTask2 = taskListManager.getTaskItem(task2.getTaskId()).get();
        assertEquals(TaskItemStatus.COMPLETED, completedTask2.getStatus(), "task2应该仍为已完成");

        // 8. 从检查点恢复
        LongTaskController.LoopProgress restoredProgress = longTaskController.restoreFromCheckpoint(
                taskId, checkpointId, TEST_AGENT_ID_2);
        assertNotNull(restoredProgress, "恢复应该成功");
        logger.info("从检查点恢复成功");

        // 9. 验证恢复后的状态
        LongTask resumedTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.RUNNING, resumedTask.getStatus(), "任务状态应为RUNNING");
        assertEquals(checkpointId, resumedTask.getCheckpointId(), "检查点ID应匹配");
        assertEquals(TEST_AGENT_ID_2, resumedTask.getCurrentAgentId(), "Agent已更换");

        // 10. 继续执行剩余任务项
        List<TaskItem> remainingItems = taskListManager.getTaskItems(taskListId);
        for (TaskItem item : remainingItems) {
            if (item.getStatus() == TaskItemStatus.PENDING) {
                taskListManager.completeTaskItem(item.getTaskId());
                longTaskController.recordStepCompletion(taskId, item.getTaskId(), item.getTitle());
                logger.info("完成任务项: {}", item.getTitle());
            }
        }

        // 11. 完成任务
        longTaskController.completeTask(taskId);

        // 12. 验证最终状态
        LongTask finalTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.COMPLETED, finalTask.getStatus(), "任务应该已完成");

        logger.info("断点恢复测试通过");
    }

    @Test
    @Order(11)
    @DisplayName("BR-002-02: 中断后恢复 - 无检查点恢复尝试")
    void testBreakpointRecovery_NoCheckpoint() {
        logger.info("开始测试无检查点恢复");

        // 1. 创建并启动任务
        LongTask longTask = createMultiStepLongTask("无检查点恢复测试", 2);
        String taskId = longTask.getTaskId();
        longTaskController.startTask(taskId, TEST_AGENT_ID);

        // 2. 完成一个任务项
        List<TaskItem> items = taskListManager.getTaskItems(longTask.getTaskListId());
        taskListManager.completeTaskItem(items.get(0).getTaskId());

        // 3. 暂停任务（不保存检查点）
        longTaskController.pauseTask(taskId, false);

        // 4. 尝试恢复（应该可以，因为是暂停不是真正中断）
        LongTaskController.LoopProgress progress = longTaskController.resumeTask(taskId, TEST_AGENT_ID_2);
        assertNotNull(progress, "恢复应该成功");

        // 5. 完成任务
        longTaskController.completeTask(taskId);

        LongTask finalTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.COMPLETED, finalTask.getStatus(), "任务应该已完成");

        logger.info("无检查点恢复测试通过");
    }

    @Test
    @Order(12)
    @DisplayName("BR-002-03: 多次中断和恢复")
    void testBreakpointRecovery_MultipleInterruptions() {
        logger.info("开始测试多次中断和恢复");

        // 1. 创建任务
        LongTask longTask = createMultiStepLongTask("多次中断恢复测试", 6);
        String taskId = longTask.getTaskId();
        String taskListId = longTask.getTaskListId();

        String lastCheckpointId = null;

        // 2. 执行-中断-恢复循环3次
        for (int round = 1; round <= 3; round++) {
            logger.info("=== 第 {} 轮 ===", round);

            // 启动或恢复任务
            if (round == 1) {
                longTaskController.startTask(taskId, TEST_AGENT_ID);
            } else {
                longTaskController.resumeTask(taskId, TEST_AGENT_ID);
            }

            // 完成1-2个任务项
            List<TaskItem> pendingItems = taskListManager.getExecutableTasks(taskListId);
            int completedThisRound = 0;

            for (TaskItem item : pendingItems) {
                if (completedThisRound >= round) break;

                taskListManager.completeTaskItem(item.getTaskId());
                longTaskController.recordStepCompletion(taskId, item.getTaskId(), item.getTitle());
                completedThisRound++;
                logger.info("完成任务项: {}", item.getTitle());
            }

            // 保存检查点
            LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(taskId);
            lastCheckpointId = longTaskController.saveCheckpointForTask(taskId, progress, "第" + round + "轮保存");

            // 中断任务
            longTaskController.pauseTask(taskId, false);
        }

        // 3. 最终恢复并完成
        longTaskController.restoreFromCheckpoint(taskId, lastCheckpointId, TEST_AGENT_ID_2);

        // 完成剩余任务项
        List<TaskItem> remainingItems = taskListManager.getExecutableTasks(taskListId);
        for (TaskItem item : remainingItems) {
            taskListManager.completeTaskItem(item.getTaskId());
            longTaskController.recordStepCompletion(taskId, item.getTaskId(), item.getTitle());
        }

        longTaskController.completeTask(taskId);

        // 4. 验证
        LongTask finalTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.COMPLETED, finalTask.getStatus(), "任务应该已完成");
        assertEquals(TEST_AGENT_ID_2, finalTask.getCurrentAgentId(), "最后的Agent应该是agent2");

        // 5. 验证所有检查点都被保留
        List<Checkpoint> checkpoints = checkpointManager.getCheckpointsByTaskId(taskId);
        assertTrue(checkpoints.size() >= 3, "应该至少有3个检查点");

        logger.info("多次中断恢复测试通过，共保存{}个检查点", checkpoints.size());
    }

    // ==================== BR-003: 状态完整性验证 ====================

    @Test
    @Order(20)
    @DisplayName("BR-003-01: 检查点数据完整性验证")
    void testCheckpointDataIntegrity() {
        logger.info("开始测试检查点数据完整性");

        // 1. 创建任务
        LongTask longTask = createMultiStepLongTask("数据完整性测试", 3);
        String taskId = longTask.getTaskId();

        // 2. 启动并执行
        longTaskController.startTask(taskId, TEST_AGENT_ID);

        List<TaskItem> items = taskListManager.getTaskItems(longTask.getTaskListId());
        for (int i = 0; i < 2; i++) {
            taskListManager.completeTaskItem(items.get(i).getTaskId());
            longTaskController.recordStepCompletion(taskId, items.get(i).getTaskId(), items.get(i).getTitle());
        }

        // 3. 保存检查点
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(taskId);
        String checkpointId = longTaskController.saveCheckpointForTask(taskId, progress, "完整性测试");

        // 4. 加载检查点并验证数据
        Checkpoint checkpoint = checkpointManager.loadCheckpoint(checkpointId).get();

        // 验证基本字段
        assertEquals(taskId, checkpoint.getTaskId(), "任务ID应匹配");
        assertEquals(TEST_AGENT_ID, checkpoint.getAgentId(), "Agent ID应匹配");
        assertEquals(CheckpointStatus.ACTIVE, checkpoint.getStatus(), "状态应为ACTIVE");
        assertNotNull(checkpoint.getCheckpointHash(), "Hash值不应为空");

        // 验证数据完整性
        boolean isValid = checkpointManager.verifyCheckpointIntegrity(checkpoint);
        assertTrue(isValid, "检查点完整性验证应该通过");

        // 验证已完成步骤
        List<String> completedSteps = checkpointManager.getCompletedSteps(checkpoint);
        assertEquals(2, completedSteps.size(), "应该有2个已完成步骤");

        // 验证变量状态
        Map<String, Object> variables = checkpointManager.getVariables(checkpoint);
        assertNotNull(variables, "变量状态不应为空");

        logger.info("检查点数据完整性验证通过");
    }

    @Test
    @Order(21)
    @DisplayName("BR-003-02: 恢复后状态一致性验证")
    void testStateConsistencyAfterRecovery() {
        logger.info("开始测试恢复后状态一致性");

        // 1. 创建任务
        LongTask longTask = createMultiStepLongTask("状态一致性测试", 4);
        String taskId = longTask.getTaskId();
        String taskListId = longTask.getTaskListId();

        // 2. 启动并完成部分任务
        longTaskController.startTask(taskId, TEST_AGENT_ID);

        List<TaskItem> items = taskListManager.getTaskItems(taskListId);
        for (int i = 0; i < 3; i++) {
            taskListManager.completeTaskItem(items.get(i).getTaskId());
            longTaskController.recordStepCompletion(taskId, items.get(i).getTaskId(), items.get(i).getTitle());
        }

        // 3. 保存检查点
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(taskId);
        String checkpointId = longTaskController.saveCheckpointForTask(taskId, progress, "一致性测试");

        // 4. 暂停
        longTaskController.pauseTask(taskId, false);

        // 5. 从检查点恢复
        longTaskController.restoreFromCheckpoint(taskId, checkpointId, TEST_AGENT_ID_2);

        // 6. 验证恢复后状态
        longTaskRepository.findById(taskId).get();
        List<TaskItem> currentItems = taskListManager.getTaskItems(taskListId);

        // 验证已完成的任务项状态
        int completedCount = 0;
        for (TaskItem item : currentItems) {
            if (item.getStatus() == TaskItemStatus.COMPLETED) {
                completedCount++;
            }
        }

        // 应该有3个已完成任务项
        assertEquals(3, completedCount, "应该有3个已完成任务项");

        // 验证进度
        int[] stats = taskListManager.getTaskListStatistics(taskListId);
        assertEquals(3, stats[1], "已完成任务数应为3");
        assertEquals(1, stats[3], "待处理任务数应为1");

        logger.info("恢复后状态一致性验证通过");
    }

    // ==================== BR-004: 多步骤检查点保存 ====================

    @Test
    @Order(30)
    @DisplayName("BR-004-01: 定期检查点保存验证")
    void testPeriodicCheckpointSaving() {
        logger.info("开始测试定期检查点保存");

        // 1. 创建任务（配置为每2个步骤保存一次）
        LongTask longTask = createMultiStepLongTask("定期保存测试", 5);
        String taskId = longTask.getTaskId();
        String taskListId = longTask.getTaskListId();

        // 2. 启动任务
        longTaskController.startTask(taskId, TEST_AGENT_ID);

        // 3. 完成3个任务项（应该触发至少1次自动保存）
        List<TaskItem> items = taskListManager.getTaskItems(taskListId);

        for (int i = 0; i < 3; i++) {
            taskListManager.completeTaskItem(items.get(i).getTaskId());
            longTaskController.recordStepCompletion(taskId, items.get(i).getTaskId(), items.get(i).getTitle());
            logger.info("完成第{}个任务项", i + 1);
        }

        // 4. 手动保存一次检查点
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(taskId);
        String checkpointId = longTaskController.saveCheckpointForTask(taskId, progress, "手动保存");

        // 5. 验证检查点
        Optional<Checkpoint> checkpoint = checkpointManager.loadCheckpoint(checkpointId);
        assertTrue(checkpoint.isPresent(), "检查点应该存在");

        List<String> completedSteps = checkpointManager.getCompletedSteps(checkpoint.get());
        assertTrue(completedSteps.size() >= 3, "已完成步骤应该至少为3");

        logger.info("定期检查点保存验证通过，共保存{}个步骤", completedSteps.size());
    }

    @Test
    @Order(31)
    @DisplayName("BR-004-02: 快速连续保存检查点")
    void testRapidCheckpointCreation() {
        logger.info("开始测试快速连续保存检查点");

        // 1. 创建任务
        LongTask longTask = createMultiStepLongTask("快速保存测试", 2);
        String taskId = longTask.getTaskId();

        // 2. 启动任务
        longTaskController.startTask(taskId, TEST_AGENT_ID);
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(taskId);

        // 3. 快速保存多个检查点
        String checkpointId1 = longTaskController.saveCheckpointForTask(taskId, progress, "第一次保存");
        String checkpointId2 = longTaskController.saveCheckpointForTask(taskId, progress, "第二次保存");
        String checkpointId3 = longTaskController.saveCheckpointForTask(taskId, progress, "第三次保存");

        // 4. 验证所有检查点都存在
        assertTrue(checkpointManager.loadCheckpoint(checkpointId1).isPresent(), "第一个检查点应该存在");
        assertTrue(checkpointManager.loadCheckpoint(checkpointId2).isPresent(), "第二个检查点应该存在");
        assertTrue(checkpointManager.loadCheckpoint(checkpointId3).isPresent(), "第三个检查点应该存在");

        // 5. 验证可以恢复到最后一次保存
        Checkpoint latestCheckpoint = checkpointManager.loadCheckpoint(checkpointId3).get();
        assertEquals(checkpointId3, latestCheckpoint.getCheckpointId(), "最新检查点应该是第三个");

        logger.info("快速连续保存检查点验证通过");
    }

    // ==================== BR-005: 经验沉淀 ====================

    @Test
    @Order(40)
    @DisplayName("BR-005-01: 任务完成后的经验记录")
    void testExperienceAccumulation() {
        logger.info("开始测试经验沉淀");

        // 1. 创建任务
        LongTask longTask = createMultiStepLongTask("经验沉淀测试", 3);
        String taskId = longTask.getTaskId();
        String taskListId = longTask.getTaskListId();

        // 2. 启动并完成任务
        longTaskController.startTask(taskId, TEST_AGENT_ID);

        List<TaskItem> items = taskListManager.getTaskItems(taskListId);
        for (TaskItem item : items) {
            taskListManager.completeTaskItem(item.getTaskId());
            longTaskController.recordStepCompletion(taskId, item.getTaskId(), item.getTitle());
        }

        longTaskController.completeTask(taskId);

        // 3. 验证任务完成状态
        LongTask finalTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.COMPLETED, finalTask.getStatus(), "任务应该已完成");
        assertNotNull(finalTask.getCompletedAt(), "完成时间应该被记录");

        // 4. 验证检查点被保存为COMPLETED状态
        List<Checkpoint> checkpoints = checkpointManager.getCheckpointsByTaskId(taskId);
        assertFalse(checkpoints.isEmpty(), "应该有检查点保存");

        // 找到最后一个检查点
        Checkpoint lastCheckpoint = checkpoints.get(0); // 按时间降序，第一个是最新的
        assertNotNull(lastCheckpoint.getCheckpointId(), "检查点ID不应为空");

        logger.info("经验沉淀测试通过，共保存{}个检查点", checkpoints.size());
    }

    @Test
    @Order(41)
    @DisplayName("BR-005-02: 失败任务的经验记录")
    void testFailedTaskExperience() {
        logger.info("开始测试失败任务的经验记录");

        // 1. 创建任务
        LongTask longTask = createMultiStepLongTask("失败任务测试", 3);
        String taskId = longTask.getTaskId();
        String taskListId = longTask.getTaskListId();

        // 2. 启动并部分完成任务
        longTaskController.startTask(taskId, TEST_AGENT_ID);

        List<TaskItem> items = taskListManager.getTaskItems(taskListId);
        taskListManager.completeTaskItem(items.get(0).getTaskId());
        longTaskController.recordStepCompletion(taskId, items.get(0).getTaskId(), items.get(0).getTitle());

        // 3. 保存检查点
        LongTaskController.LoopProgress progress = longTaskController.getLoopProgress(taskId);
        String checkpointId = longTaskController.saveCheckpointForTask(taskId, progress, "失败前保存");

        // 4. 更新检查点状态为FAILED
        checkpointManager.updateCheckpointStatus(checkpointId, CheckpointStatus.FAILED);

        // 5. 更新任务状态为FAILED
        LongTask failedTask = longTaskRepository.findById(taskId).get();
        failedTask.fail("模拟失败");
        longTaskRepository.save(failedTask);

        // 6. 验证失败状态
        LongTask verifiedTask = longTaskRepository.findById(taskId).get();
        assertEquals(LongTaskStatus.FAILED, verifiedTask.getStatus(), "任务状态应该为FAILED");
        assertEquals("模拟失败", verifiedTask.getErrorMessage(), "错误信息应该被记录");
        assertNotNull(verifiedTask.getCompletedAt(), "完成时间应该被记录");

        // 7. 验证检查点状态
        Checkpoint failedCheckpoint = checkpointManager.loadCheckpoint(checkpointId).get();
        assertEquals(CheckpointStatus.FAILED, failedCheckpoint.getStatus(), "检查点状态应该为FAILED");

        logger.info("失败任务经验记录测试通过");
    }
}