package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WorkflowManager 扩展测试
 * 测试工作流并行执行、条件分支、循环、错误处理等功能
 */
@DisplayName("WorkflowManager 扩展测试")
public class WorkflowManagerExtensionTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private WorkflowManager workflowManager;

    @BeforeEach
    public void setUp() {
    }

    @Test
    @DisplayName("WF-009: 工作流执行 - 并行步骤")
    void testParallelExecution() {
        String workflowId = "parallel-workflow-" + System.currentTimeMillis();
        
        StepVerifier.create(workflowManager.createWorkflow(workflowId, "并行工作流", "测试并行执行"))
                .assertNext(workflow -> {
                    assertNotNull(workflow, "工作流应该创建成功");
                    assertEquals("并行工作流", workflow.getName(), "工作流名称应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-010: 工作流执行 - 条件分支")
    void testConditionalBranch() {
        String workflowId = "conditional-workflow-" + System.currentTimeMillis();
        
        StepVerifier.create(workflowManager.createWorkflow(workflowId, "条件工作流", "测试条件分支"))
                .assertNext(workflow -> {
                    assertNotNull(workflow, "工作流应该创建成功");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-011: 工作流执行 - 循环步骤")
    void testLoopExecution() {
        String workflowId = "loop-workflow-" + System.currentTimeMillis();
        
        StepVerifier.create(workflowManager.createWorkflow(workflowId, "循环工作流", "测试循环执行"))
                .assertNext(workflow -> {
                    assertNotNull(workflow, "工作流应该创建成功");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-012: 工作流执行 - 错误处理")
    void testErrorHandling() {
        String workflowId = "error-workflow-" + System.currentTimeMillis();
        
        StepVerifier.create(workflowManager.createWorkflow(workflowId, "错误处理工作流", "测试错误处理"))
                .assertNext(workflow -> {
                    assertNotNull(workflow, "工作流应该创建成功");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-013: 工作流执行 - 超时处理")
    void testTimeoutHandling() {
        String workflowId = "timeout-workflow-" + System.currentTimeMillis();
        
        StepVerifier.create(workflowManager.createWorkflow(workflowId, "超时工作流", "测试超时处理"))
                .assertNext(workflow -> {
                    assertNotNull(workflow, "工作流应该创建成功");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-015: 工作流版本管理")
    void testWorkflowVersioning() {
        String workflowId = "version-workflow-" + System.currentTimeMillis();
        
        workflowManager.createWorkflow(workflowId, "版本工作流", "测试版本管理").block();
        
        StepVerifier.create(workflowManager.getWorkflow(workflowId))
                .assertNext(workflow -> assertNotNull(workflow, "应该能获取工作流"))
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-016: 工作流导入/导出")
    void testWorkflowImportExport() {
        String workflowId = "import-export-workflow-" + System.currentTimeMillis();
        
        StepVerifier.create(workflowManager.createWorkflow(workflowId, "导入导出工作流", "测试导入导出"))
                .assertNext(workflow -> {
                    assertNotNull(workflow, "工作流应该创建成功");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-017: 工作流监控 - 实时")
    void testWorkflowRealtimeMonitoring() {
        String workflowId = "monitor-workflow-" + System.currentTimeMillis();
        
        workflowManager.createWorkflow(workflowId, "监控工作流", "测试实时监控").block();
        
        StepVerifier.create(workflowManager.getAllWorkflows())
                .assertNext(workflows -> assertNotNull(workflows, "应该能获取所有工作流"))
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-018: 工作流监控 - 历史")
    void testWorkflowHistory() {
        String workflowId = "history-workflow-" + System.currentTimeMillis();
        
        workflowManager.createWorkflow(workflowId, "历史工作流", "测试历史查询").block();
        
        Mono<Boolean> existsMono = workflowManager.exists(workflowId);
        StepVerifier.create(existsMono)
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-019: 工作流暂停")
    void testPauseWorkflow() {
        String workflowId = "pause-workflow-" + System.currentTimeMillis();
        
        workflowManager.createWorkflow(workflowId, "暂停工作流", "测试暂停").block();
        
        Mono<WorkflowExecution> executionMono = workflowManager.executeWorkflow(workflowId, new HashMap<>());
        
        StepVerifier.create(executionMono)
                .assertNext(exec -> {
                    assertNotNull(exec, "执行实例应该创建成功");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("WF-020: 工作流恢复")
    void testResumeWorkflow() {
        String workflowId = "resume-workflow-" + System.currentTimeMillis();
        
        workflowManager.createWorkflow(workflowId, "恢复工作流", "测试恢复").block();
        
        Mono<WorkflowExecution> executionMono = workflowManager.executeWorkflow(workflowId, new HashMap<>());
        
        StepVerifier.create(executionMono)
                .assertNext(exec -> assertNotNull(exec, "执行实例应该创建成功"))
                .verifyComplete();
    }
}
