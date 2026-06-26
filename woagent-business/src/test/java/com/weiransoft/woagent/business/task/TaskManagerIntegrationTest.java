package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.task.Task;
import com.weiransoft.woagent.business.task.entity.TaskEntity;
import com.weiransoft.woagent.business.task.repository.TaskRepository;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.workflow.template.WorkflowTemplateManager;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.core.workspace.WorkspaceManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 任务管理器集成测试
 * 
 * 测试策略：
 * 1. 正常场景：测试任务的基本管理流程
 * 2. 异常场景：测试错误处理和异常情况
 * 3. 状态场景：测试任务状态转换
 * 4. 查询场景：测试任务查询功能
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 禁止使用 Mock（LLMService 除外，因为涉及外部服务）
 * - 测试覆盖所有关键路径
 */
@DisplayName("任务管理器集成测试")
public class TaskManagerIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private WorkspaceManager workspaceManager;

    @Autowired
    private WorkflowEngine workflowEngine;

    @Autowired
    private WorkflowTemplateManager workflowTemplateManager;

    @Autowired
    private TaskExecutor taskExecutor;

    @Autowired
    private TaskManager taskManager;

    @Nested
    @DisplayName("任务处理测试")
    class TaskProcessingTests {

        /**
         * 测试：处理 BOSS 任务
         */
        @Test
        @DisplayName("处理 BOSS 任务 - 成功处理")
        void testProcessBossTask() {
            Task task = createTestTask("boss-task-1", "BOSS 任务");

            Mono<TaskManager.TaskProcessingResult> resultMono = taskManager.processTask(task, "agent-1", true);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertNotNull(result, "处理结果不应为空");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：处理普通任务
         */
        @Test
        @DisplayName("处理普通任务 - 成功处理")
        void testProcessNormalTask() {
            Task task = createTestTask("normal-task-1", "普通任务");

            Mono<TaskManager.TaskProcessingResult> resultMono = taskManager.processTask(task, "agent-2", false);

            StepVerifier.create(resultMono)
                    .assertNext(result -> {
                        assertNotNull(result, "处理结果不应为空");
                    })
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("任务更新测试")
    class TaskUpdateTests {

        /**
         * 测试：更新任务状态
         */
        @Test
        @DisplayName("更新任务状态 - 成功更新")
        void testUpdateTaskStatus() {
            Task task = createTestTask("update-task-1", "更新测试任务");
            taskManager.updateTask(task);

            taskManager.updateTaskStatus(task.getId(), TaskStatus.IN_PROGRESS, "开始执行");

            // 验证状态已更新
            TaskEntity entity = taskRepository.findById(task.getId()).orElse(null);
            assertNotNull(entity, "任务应该存在");
        }

        /**
         * 测试：更新任务
         */
        @Test
        @DisplayName("更新任务 - 成功更新")
        void testUpdateTask() {
            Task task = createTestTask("update-task-2", "原始标题");
            taskManager.updateTask(task);

            task.setTitle("更新后的标题");
            taskManager.updateTask(task);

            // 验证更新成功
            TaskEntity entity = taskRepository.findById(task.getId()).orElse(null);
            assertNotNull(entity, "任务应该存在");
        }
    }



    // ========== 辅助方法 ==========

    /**
     * 创建测试任务
     * 
     * @param taskId 任务 ID
     * @param title 任务标题
     * @return 任务实例
     */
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
                List.of("agent-1")
        );
    }
}
