package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * WorkflowManager 集成测试
 */
@DisplayName("WorkflowManager 集成测试")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class WorkflowManagerTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private WorkflowManager workflowManager;

    @Test
    @DisplayName("创建工作流 - 成功场景")
    void testCreateWorkflow() {
        String workflowId = "workflow-1";
        String name = "Test Workflow";
        String description = "Test Description";

        Mono<Workflow> workflowMono = workflowManager.createWorkflow(workflowId, name, description);

        StepVerifier.create(workflowMono)
                .assertNext(workflow -> {
                    org.junit.jupiter.api.Assertions.assertEquals(workflowId, workflow.getWorkflowId());
                    org.junit.jupiter.api.Assertions.assertEquals(name, workflow.getName());
                    org.junit.jupiter.api.Assertions.assertEquals(description, workflow.getDescription());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("获取工作流 - 从内存获取")
    void testGetWorkflowFromMemory() {
        String workflowId = "workflow-1";
        String name = "Test Workflow";
        String description = "Test Description";

        // 先创建
        workflowManager.createWorkflow(workflowId, name, description).block();

        Mono<Workflow> workflowMono = workflowManager.getWorkflow(workflowId);

        StepVerifier.create(workflowMono)
                .assertNext(workflow -> {
                    org.junit.jupiter.api.Assertions.assertEquals(workflowId, workflow.getWorkflowId());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("删除工作流 - 成功场景")
    void testRemoveWorkflow() {
        String workflowId = "workflow-to-remove";
        String name = "Remove Workflow";
        String description = "Remove Description";

        // 先创建
        workflowManager.createWorkflow(workflowId, name, description).block();

        Mono<Boolean> removeMono = workflowManager.removeWorkflow(workflowId);

        StepVerifier.create(removeMono)
                .expectNext(true)
                .verifyComplete();

        // 确认已删除
        Mono<Workflow> getMono = workflowManager.getWorkflow(workflowId);
        StepVerifier.create(getMono)
                .expectNextCount(0)
                .verifyComplete();
    }

    @Test
    @DisplayName("执行工作流 - 成功场景")
    void testExecuteWorkflow() {
        String workflowId = "workflow-exec";
        String name = "Exec Workflow";
        String description = "Exec Description";

        // 先创建工作流
        workflowManager.createWorkflow(workflowId, name, description).block();

        Mono<WorkflowExecution> resultMono = workflowManager.executeWorkflow(workflowId, new HashMap<>());

        StepVerifier.create(resultMono)
                .assertNext(execution -> {
                    org.junit.jupiter.api.Assertions.assertNotNull(execution);
                    org.junit.jupiter.api.Assertions.assertNotNull(execution.getExecutionId());
                })
                .verifyComplete();
    }
}
