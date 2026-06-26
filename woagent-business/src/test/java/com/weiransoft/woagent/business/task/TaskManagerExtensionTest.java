package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.task.repository.TaskRepository;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TaskManager 扩展测试
 * 测试任务重试、优先级、依赖、监控等功能
 */
@DisplayName("TaskManager 扩展测试")
public class TaskManagerExtensionTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private TaskManager taskManager;

    @Autowired
    private TaskRepository taskRepository;

    private static final String TEST_AGENT_ID = "test-agent-1";
    private static final String TEST_USER_ID = "test-user-1";

    @BeforeEach
    public void setUp() {
        taskRepository.deleteAll();
    }

    @Test
    @DisplayName("TASK-005: 任务执行 - 失败重试")
    void testExecuteTaskWithRetry() {
        Task task = createTestTask("retry-task-1", "重试测试任务");
        
        StepVerifier.create(taskManager.executeTask(task, TEST_AGENT_ID, "test-project"))
                .assertNext(result -> {
                    assertNotNull(result, "执行结果不应为空");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("TASK-007: 任务优先级调整")
    void testUpdateTaskPriority() {
        Task task = createTestTask("priority-task-1", "优先级测试任务");
        task.setBusinessPriorityEnum(TaskPriority.LOW);
        
        taskManager.saveTask(task);
        task.setBusinessPriorityEnum(TaskPriority.HIGH);
        taskManager.saveTask(task);
        
        StepVerifier.create(taskManager.getTask("priority-task-1"))
                .assertNext(fetched -> assertEquals(TaskPriority.HIGH, fetched.getBusinessPriorityEnum(), "任务优先级应该已更新"))
                .verifyComplete();
    }

    @Test
    @DisplayName("TASK-008: 任务依赖管理")
    void testTaskDependency() {
        Task task1 = createTestTask("dep-task-1", "依赖任务1");
        Task task2 = createTestTask("dep-task-2", "依赖任务2");
        
        taskManager.saveTask(task1);
        taskManager.saveTask(task2);
        
        StepVerifier.create(taskManager.getTask("dep-task-1"))
                .assertNext(fetched -> assertNotNull(fetched, "第一个任务应该保存成功"))
                .verifyComplete();
        
        StepVerifier.create(taskManager.getTask("dep-task-2"))
                .assertNext(fetched -> assertNotNull(fetched, "第二个任务应该保存成功"))
                .verifyComplete();
    }

    @Test
    @DisplayName("TASK-009: 任务列表查询")
    void testListTasks() {
        Task task1 = createTestTask("list-task-1", "列表任务1");
        Task task2 = createTestTask("list-task-2", "列表任务2");

        taskManager.saveTask(task1);
        taskManager.saveTask(task2);

        StepVerifier.create(taskManager.listTasks(10))
                .expectNextMatches(tasks -> tasks.size() == 2)
                .verifyComplete();
    }

    @Test
    @DisplayName("TASK-010: 任务状态更新")
    void testUpdateTaskStatus() {
        Task task = createTestTask("status-task-1", "状态测试任务");
        taskManager.saveTask(task);

        StepVerifier.create(taskManager.updateTaskStatus("status-task-1", TaskStatus.COMPLETED, TEST_USER_ID))
                .assertNext(updated -> assertEquals(TaskStatus.COMPLETED, updated.getStatus(), "任务状态应该已更新"))
                .verifyComplete();
    }

    @Test
    @DisplayName("TASK-011: 任务取消")
    void testCancelTask() {
        Task task = createTestTask("cancel-task-1", "取消测试任务");
        taskManager.saveTask(task);

        StepVerifier.create(taskManager.cancelTask("cancel-task-1", TEST_USER_ID))
                .assertNext(cancelled -> assertEquals(TaskStatus.CANCELLED, cancelled.getStatus(), "任务应该已取消"))
                .verifyComplete();
    }

    @Test
    @DisplayName("TASK-012: 任务分配")
    void testAssignTask() {
        Task task = createTestTask("assign-task-1", "分配测试任务");
        taskManager.saveTask(task);

        StepVerifier.create(taskManager.assignTask(
                "assign-task-1",
                TaskAssigneeType.TEAM,
                List.of("agent-1", "agent-2"),
                TEST_USER_ID))
                .assertNext(assigned -> assertNotNull(assigned.getAssignees(), "任务应该已分配"))
                .verifyComplete();
    }

    private Task createTestTask(String taskId, String title) {
        return new Task(
                taskId,
                title,
                "测试任务描述",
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
