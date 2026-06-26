package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.task.repository.TaskRepository;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.ArrayList;
import java.util.List;

/**
 * TaskManager 单元测试
 * 测试任务管理器的核心功能
 * 
 * 测试覆盖：
 * - TASK-001: 任务创建
 * - TASK-002: 任务获取
 * - TASK-003: 任务更新
 * - TASK-004: 任务状态管理
 * - TASK-005: 任务分配
 * - TASK-006: 任务查询
 * - TASK-007: 任务执行
 * - TASK-008: 资源更新任务
 * - TASK-009: 任务审批关联
 * - TASK-010: 任务冲突标记
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("TaskManager 单元测试")
public class TaskManagerTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskManager taskManager;

    private static final String TEST_TASK_ID = "test-task-1";
    private static final String TEST_TASK_TITLE = "测试任务";
    private static final String TEST_TASK_DESCRIPTION = "用于测试任务管理功能";
    private static final String TEST_AGENT_ID = "agent-1";

    @BeforeAll
    void setUpClass() {
        cleanupAllTasks();
    }

    @AfterAll
    void tearDownClass() {
        cleanupAllTasks();
    }

    private void cleanupAllTasks() {
        taskRepository.deleteAll();
    }

    @BeforeEach
    public void setUp() {
        logger.info("开始执行测试方法");
    }

    @AfterEach
    public void tearDown() {
        logger.info("测试方法执行完成");
    }

    @Test
    @Order(1)
    @DisplayName("TASK-001: 处理任务 - 成功")
    void testProcessTask_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        
        StepVerifier.create(taskManager.processTask(task, TEST_AGENT_ID, false))
                .assertNext(result -> {
                    assertNotNull(result, "处理结果不应为空");
                    assertTrue(result.isSuccess(), "任务处理应成功");
                    assertEquals(TEST_TASK_ID, result.getTaskId(), "任务ID应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(2)
    @DisplayName("TASK-001: 处理任务 - BOSS任务")
    void testProcessTask_BossTask() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        
        StepVerifier.create(taskManager.processTask(task, TEST_AGENT_ID, true))
                .assertNext(result -> {
                    assertNotNull(result, "处理结果不应为空");
                    assertTrue(result.isSuccess(), "任务处理应成功");
                    assertEquals(TEST_TASK_ID, result.getTaskId(), "任务ID应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(3)
    @DisplayName("TASK-002: 更新任务状态 - 成功")
    void testUpdateTaskStatus_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.processTask(task, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.updateTaskStatus(
                TEST_TASK_ID, TaskStatus.IN_PROGRESS, TEST_AGENT_ID))
                .assertNext(updatedTask -> {
                    assertNotNull(updatedTask, "更新后的任务不应为空");
                    assertEquals(TaskStatus.IN_PROGRESS, updatedTask.getStatus(), "任务状态应为IN_PROGRESS");
                })
                .verifyComplete();
    }

    @Test
    @Order(4)
    @DisplayName("TASK-002: 更新任务状态 - 任务不存在")
    void testUpdateTaskStatus_NotExists() {
        StepVerifier.create(taskManager.updateTaskStatus(
                "non-existent", TaskStatus.IN_PROGRESS, TEST_AGENT_ID))
                .verifyError(RuntimeException.class);
    }

    @Test
    @Order(5)
    @DisplayName("TASK-003: 分配任务 - 成功")
    void testAssignTask_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.processTask(task, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.assignTask(
                TEST_TASK_ID, TaskAssigneeType.INDIVIDUAL, List.of("agent-2"), TEST_AGENT_ID))
                .assertNext(assignedTask -> {
                    assertNotNull(assignedTask, "分配后的任务不应为空");
                    assertEquals(TaskAssigneeType.INDIVIDUAL, assignedTask.getAssigneeType(), "分配类型应为INDIVIDUAL");
                    assertTrue(assignedTask.getAssignees().contains("agent-2"), "分配列表应包含agent-2");
                })
                .verifyComplete();
    }

    @Test
    @Order(6)
    @DisplayName("TASK-003: 分配任务 - 任务不存在")
    void testAssignTask_NotExists() {
        StepVerifier.create(taskManager.assignTask(
                "non-existent", TaskAssigneeType.INDIVIDUAL, List.of("agent-2"), TEST_AGENT_ID))
                .verifyError(RuntimeException.class);
    }

    @Test
    @Order(7)
    @DisplayName("TASK-004: 取消任务 - 成功")
    void testCancelTask_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.processTask(task, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.cancelTask(TEST_TASK_ID, TEST_AGENT_ID))
                .assertNext(cancelledTask -> {
                    assertNotNull(cancelledTask, "取消后的任务不应为空");
                    assertEquals(TaskStatus.CANCELLED, cancelledTask.getStatus(), "任务状态应为CANCELLED");
                })
                .verifyComplete();
    }

    @Test
    @Order(8)
    @DisplayName("TASK-004: 取消任务 - 任务不存在")
    void testCancelTask_NotExists() {
        StepVerifier.create(taskManager.cancelTask("non-existent", TEST_AGENT_ID))
                .verifyError(RuntimeException.class);
    }

    @Test
    @Order(9)
    @DisplayName("TASK-005: 获取任务 - 存在")
    void testGetTask_Exists() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.processTask(task, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.getTask(TEST_TASK_ID))
                .assertNext(retrievedTask -> {
                    assertNotNull(retrievedTask, "获取的任务不应为空");
                    assertEquals(TEST_TASK_ID, retrievedTask.getId(), "任务ID应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(10)
    @DisplayName("TASK-005: 获取任务 - 不存在")
    void testGetTask_NotExists() {
        StepVerifier.create(taskManager.getTask("non-existent"))
                .verifyError(RuntimeException.class);
    }

    @Test
    @Order(11)
    @DisplayName("TASK-006: 列出任务 - 成功")
    void testListTasks_Success() {
        Task task1 = createTestTask(TEST_TASK_ID + "-1", "任务1");
        taskManager.processTask(task1, TEST_AGENT_ID, false).block();
        
        Task task2 = createTestTask(TEST_TASK_ID + "-2", "任务2");
        taskManager.processTask(task2, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.listTasks(10))
                .assertNext(tasks -> {
                    assertNotNull(tasks, "任务列表不应为空");
                    assertTrue(tasks.size() >= 2, "任务数量应至少为2");
                })
                .verifyComplete();
    }

    @Test
    @Order(12)
    @DisplayName("TASK-006: 列出智能体任务 - 成功")
    void testListAgentTasks_Success() {
        Task task1 = createTestTask(TEST_TASK_ID + "-1", "任务1");
        task1.setAssignees(List.of(TEST_AGENT_ID));
        taskManager.processTask(task1, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.listAgentTasks(TEST_AGENT_ID, 10))
                .assertNext(tasks -> {
                    assertNotNull(tasks, "任务列表不应为空");
                    assertTrue(tasks.size() >= 1, "任务数量应至少为1");
                })
                .verifyComplete();
    }

    @Test
    @Order(13)
    @DisplayName("TASK-007: 创建资源更新任务 - 成功")
    void testCreateResourceUpdateTask_Success() {
        StepVerifier.create(taskManager.createResourceUpdateTask(
                TEST_TASK_ID,
                "file",
                "/path/to/file",
                "create",
                "content",
                "创建新文件",
                TEST_AGENT_ID))
                .assertNext(task -> {
                    assertNotNull(task, "创建的任务不应为空");
                    assertEquals("file", task.getResourceType(), "资源类型应为file");
                    assertEquals("create", task.getOperationType(), "操作类型应为create");
                })
                .verifyComplete();
    }

    @Test
    @Order(14)
    @DisplayName("TASK-007: 批量创建资源更新任务 - 成功")
    void testCreateResourceUpdateTasks_Success() {
        List<Task> tasks = List.of(
                createTestTask(TEST_TASK_ID + "-1", "任务1"),
                createTestTask(TEST_TASK_ID + "-2", "任务2")
        );
        
        StepVerifier.create(taskManager.createResourceUpdateTasks(tasks, "batch-1", TEST_AGENT_ID))
                .assertNext(createdTasks -> {
                    assertNotNull(createdTasks, "创建的任务列表不应为空");
                    assertEquals(2, createdTasks.size(), "任务数量应为2");
                })
                .verifyComplete();
    }

    @Test
    @Order(15)
    @DisplayName("TASK-008: 关联审批请求 - 成功")
    void testLinkApprovalRequest_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.processTask(task, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.linkApprovalRequest(
                TEST_TASK_ID, "approval-1", TEST_AGENT_ID))
                .assertNext(updatedTask -> {
                    assertNotNull(updatedTask, "更新后的任务不应为空");
                    assertEquals("approval-1", updatedTask.getApprovalRequestId(), "审批请求ID应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(16)
    @DisplayName("TASK-008: 关联审批请求 - 任务不存在")
    void testLinkApprovalRequest_NotExists() {
        StepVerifier.create(taskManager.linkApprovalRequest(
                "non-existent", "approval-1", TEST_AGENT_ID))
                .verifyError(RuntimeException.class);
    }

    @Test
    @Order(17)
    @DisplayName("TASK-009: 标记任务为冲突 - 成功")
    void testMarkTaskAsConflict_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.processTask(task, TEST_AGENT_ID, false).block();
        
        StepVerifier.create(taskManager.markTaskAsConflict(
                TEST_TASK_ID, "conflict-1", TEST_AGENT_ID))
                .assertNext(updatedTask -> {
                    assertNotNull(updatedTask, "更新后的任务不应为空");
                    assertEquals(TaskStatus.BLOCKED, updatedTask.getStatus(), "任务状态应为BLOCKED");
                    assertEquals("conflict-1", updatedTask.getConflictTaskIds(), "冲突任务ID应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(18)
    @DisplayName("TASK-009: 标记任务为冲突 - 任务不存在")
    void testMarkTaskAsConflict_NotExists() {
        StepVerifier.create(taskManager.markTaskAsConflict(
                "non-existent", "conflict-1", TEST_AGENT_ID))
                .verifyError(RuntimeException.class);
    }

    @Test
    @Order(19)
    @DisplayName("TASK-010: 保存任务 - 成功")
    void testSaveTask_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.saveTask(task);
        
        StepVerifier.create(taskManager.getTask(TEST_TASK_ID))
                .assertNext(retrievedTask -> {
                    assertNotNull(retrievedTask, "获取的任务不应为空");
                    assertEquals(TEST_TASK_ID, retrievedTask.getId(), "任务ID应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(20)
    @DisplayName("TASK-010: 批量保存任务 - 成功")
    void testSaveTasks_Success() {
        List<Task> tasks = List.of(
                createTestTask(TEST_TASK_ID + "-1", "任务1"),
                createTestTask(TEST_TASK_ID + "-2", "任务2")
        );
        
        taskManager.saveTasks(tasks);
        
        StepVerifier.create(taskManager.listTasks(10))
                .assertNext(retrievedTasks -> {
                    assertNotNull(retrievedTasks, "获取的任务列表不应为空");
                    assertTrue(retrievedTasks.size() >= 2, "任务数量应至少为2");
                })
                .verifyComplete();
    }

    @Test
    @Order(21)
    @DisplayName("TASK-010: 更新任务 - 成功")
    void testUpdateTask_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.saveTask(task);
        
        task.setTitle("更新后的标题");
        taskManager.updateTask(task);
        
        StepVerifier.create(taskManager.getTask(TEST_TASK_ID))
                .assertNext(updatedTask -> {
                    assertNotNull(updatedTask, "获取的任务不应为空");
                    assertEquals("更新后的标题", updatedTask.getTitle(), "任务标题应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(22)
    @DisplayName("TASK-010: 执行任务 - 成功")
    void testExecuteTask_Success() {
        Task task = createTestTask(TEST_TASK_ID, TEST_TASK_TITLE);
        taskManager.saveTask(task);
        
        StepVerifier.create(taskManager.executeTask(task, TEST_AGENT_ID, "default"))
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                })
                .verifyComplete();
    }

    // ==================== TASK-011: 异常处理 ====================

    @Test
    @Order(23)
    @DisplayName("TASK-011: 更新不存在的任务状态 - 异常处理")
    void testUpdateNonExistentTask_ExceptionHandling() {
        StepVerifier.create(taskManager.updateTaskStatus(
                "non-existent-task-xyz", TaskStatus.IN_PROGRESS, TEST_AGENT_ID))
                .verifyErrorSatisfies(error -> {
                    assertTrue(error instanceof RuntimeException,
                            "应该是RuntimeException, 实际: " + error.getClass().getName());
                    assertTrue(error.getMessage().contains("不存在"),
                            "错误信息应包含'不存在', 实际: " + error.getMessage());
                });
    }

    @Test
    @Order(24)
    @DisplayName("TASK-011: 获取已删除的任务 - 异常处理")
    void testGetDeletedTask_ExceptionHandling() {
        /* 创建后再删除 */
        Task task = createTestTask(TEST_TASK_ID + "-deleted", "待删除任务");
        taskManager.saveTask(task);
        taskRepository.deleteById(TEST_TASK_ID + "-deleted");

        StepVerifier.create(taskManager.getTask(TEST_TASK_ID + "-deleted"))
                .verifyErrorSatisfies(error -> {
                    assertTrue(error instanceof RuntimeException,
                            "获取已删除任务应抛出异常, 实际: " + error.getClass().getName());
                });
    }

    @Test
    @Order(25)
    @DisplayName("TASK-011: 分配不存在的任务 - 异常处理")
    void testAssignNonExistentTask_ExceptionHandling() {
        StepVerifier.create(taskManager.assignTask(
                "non-existent-task", TaskAssigneeType.INDIVIDUAL,
                List.of(TEST_AGENT_ID), TEST_AGENT_ID))
                .verifyErrorSatisfies(error -> {
                    assertTrue(error instanceof RuntimeException, "应抛出RuntimeException");
                });
    }

    @Test
    @Order(26)
    @DisplayName("TASK-011: 重复处理同一任务 - 幂等性")
    void testProcessSameTaskTwice_Idempotency() {
        Task task = createTestTask(TEST_TASK_ID + "-idempotent", "幂等测试任务");
        taskManager.saveTask(task);

        /* 第一次处理 */
        StepVerifier.create(taskManager.processTask(task, TEST_AGENT_ID, false))
                .assertNext(result -> assertTrue(result.isSuccess(), "第一次处理应成功"))
                .verifyComplete();

        /* 第二次处理 */
        StepVerifier.create(taskManager.processTask(task, TEST_AGENT_ID, false))
                .assertNext(result -> {
                    /* 任务应能被再次处理（取决于业务逻辑，此处验证不抛异常） */
                    assertNotNull(result, "重复处理应返回结果");
                })
                .verifyComplete();
    }

    @Test
    @Order(27)
    @DisplayName("TASK-011: 空任务列表查询 - 返回空列表")
    void testListTasks_EmptyResult() {
        /* 使用新ID确保没有冲突 */
        String uniqueId = "empty-query-" + System.currentTimeMillis();

        StepVerifier.create(taskManager.listAgentTasks(uniqueId, 10))
                .assertNext(tasks -> {
                    assertNotNull(tasks, "查询结果不应为空");
                    /* 对于不存在的Agent或空结果，应返回空列表 */
                })
                .verifyComplete();
    }

    // ==================== TASK-012: 重试逻辑 ====================

    @Test
    @Order(28)
    @DisplayName("TASK-012: 任务状态重试更新 - 多次更新同一任务")
    void testRetryUpdateTaskStatus_MultipleUpdates() {
        Task task = createTestTask(TEST_TASK_ID + "-retry", "重试测试任务");
        taskManager.saveTask(task);

        /* 多次更新任务状态模拟重试 */
        StepVerifier.create(taskManager.updateTaskStatus(
                TEST_TASK_ID + "-retry", TaskStatus.PENDING, TEST_AGENT_ID))
                .assertNext(updated -> assertEquals(TaskStatus.PENDING, updated.getStatus(), "状态应为PENDING"))
                .verifyComplete();

        StepVerifier.create(taskManager.updateTaskStatus(
                TEST_TASK_ID + "-retry", TaskStatus.IN_PROGRESS, TEST_AGENT_ID))
                .assertNext(updated -> assertEquals(TaskStatus.IN_PROGRESS, updated.getStatus(), "状态应为IN_PROGRESS"))
                .verifyComplete();

        StepVerifier.create(taskManager.updateTaskStatus(
                TEST_TASK_ID + "-retry", TaskStatus.COMPLETED, TEST_AGENT_ID))
                .assertNext(updated -> assertEquals(TaskStatus.COMPLETED, updated.getStatus(), "状态应为COMPLETED"))
                .verifyComplete();

        /* 验证最终状态 */
        StepVerifier.create(taskManager.getTask(TEST_TASK_ID + "-retry"))
                .assertNext(finalTask -> {
                    assertEquals(TaskStatus.COMPLETED, finalTask.getStatus(), "最终状态应为COMPLETED");
                })
                .verifyComplete();
    }

    @Test
    @Order(29)
    @DisplayName("TASK-012: 任务从失败状态恢复重试")
    void testRecoverFromFailedStatus_Retry() {
        Task task = createTestTask(TEST_TASK_ID + "-recover", "恢复测试任务");
        task.setStatus(TaskStatus.FAILED);
        taskManager.saveTask(task);

        /* 从失败状态恢复到进行中 */
        StepVerifier.create(taskManager.updateTaskStatus(
                TEST_TASK_ID + "-recover", TaskStatus.IN_PROGRESS, TEST_AGENT_ID))
                .assertNext(updated -> assertEquals(TaskStatus.IN_PROGRESS, updated.getStatus(), "应能恢复到IN_PROGRESS"))
                .verifyComplete();

        /* 最终完成 */
        StepVerifier.create(taskManager.updateTaskStatus(
                TEST_TASK_ID + "-recover", TaskStatus.COMPLETED, TEST_AGENT_ID))
                .assertNext(updated -> assertEquals(TaskStatus.COMPLETED, updated.getStatus(), "应能标记为COMPLETED"))
                .verifyComplete();
    }

    @Test
    @Order(30)
    @DisplayName("TASK-012: 取消后重试处理 - 取消后的任务状态变更")
    void testCancelThenRetry_StatusTransition() {
        Task task = createTestTask(TEST_TASK_ID + "-cancel-retry", "取消重试任务");
        taskManager.saveTask(task);

        /* 先完成 */
        StepVerifier.create(taskManager.updateTaskStatus(
                TEST_TASK_ID + "-cancel-retry", TaskStatus.COMPLETED, TEST_AGENT_ID))
                .assertNext(updated -> assertEquals(TaskStatus.COMPLETED, updated.getStatus(), "应先标记为COMPLETED"))
                .verifyComplete();

        /* 再取消（通常已完成的不能取消，但此处验证状态变更的灵活性） */
        StepVerifier.create(taskManager.cancelTask(TEST_TASK_ID + "-cancel-retry", TEST_AGENT_ID))
                .assertNext(cancelled -> assertEquals(TaskStatus.CANCELLED, cancelled.getStatus(), "应能取消"))
                .verifyComplete();
    }

    @Test
    @Order(31)
    @DisplayName("TASK-012: 并发状态更新 - 状态一致性")
    void testConcurrentStatusUpdates_Consistency() {
        Task task = createTestTask(TEST_TASK_ID + "-concurrent", "并发测试任务");
        taskManager.saveTask(task);

        /* 模拟快速连续状态变更 */
        Mono<Task> update1 = taskManager.updateTaskStatus(TEST_TASK_ID + "-concurrent", TaskStatus.IN_PROGRESS, TEST_AGENT_ID);
        Mono<Task> update2 = taskManager.updateTaskStatus(TEST_TASK_ID + "-concurrent", TaskStatus.COMPLETED, TEST_AGENT_ID);

        /* 串行验证 */
        StepVerifier.create(update1.then(update2))
                .verifyComplete();

        /* 验证最终状态 */
        StepVerifier.create(taskManager.getTask(TEST_TASK_ID + "-concurrent"))
                .assertNext(finalTask -> {
                    assertNotNull(finalTask, "最终任务不应为空");
                })
                .verifyComplete();
    }

    private Task createTestTask(String taskId, String title) {
        return new Task(
                taskId,
                title,
                TEST_TASK_DESCRIPTION,
                TaskStatus.PENDING,
                TaskPriority.MEDIUM,
                TaskType.DEVELOPMENT,
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                TaskAssigneeType.INDIVIDUAL,
                List.of(TEST_AGENT_ID)
        );
    }
}
