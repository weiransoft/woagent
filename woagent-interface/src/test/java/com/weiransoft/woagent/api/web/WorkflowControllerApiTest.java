package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.workflow.Workflow;
import com.weiransoft.woagent.business.workflow.WorkflowExecution;
import com.weiransoft.woagent.business.workflow.WorkflowManager;
import com.weiransoft.woagent.business.workflow.WorkflowNode;
import com.weiransoft.woagent.business.workflow.template.WorkflowTemplateManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 工作流控制器 API 接口测试
 * 验证工作流相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 工作流 CRUD 操作
 * - 从模板创建工作流
 * - 工作流模板列表
 * - 工作流执行
 * - 工作流停止
 * - 工作流节点和边管理
 * 
 * @author woagent
 */
@WebFluxTest(WorkflowController.class)
@DisplayName("工作流 Controller API 测试")
class WorkflowControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private WorkflowManager workflowManager;

    @MockBean
    private WorkflowTemplateManager workflowTemplateManager;

    private Workflow mockWorkflow;
    private WorkflowExecution mockExecution;

    /**
     * 初始化 Mock 设置
     * 配置 WorkflowManager 和 WorkflowTemplateManager 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // 创建 Mock Workflow 实例
        mockWorkflow = new Workflow("wf-001", "测试工作流", "测试工作流描述");
        mockWorkflow.addNode("node-001", new WorkflowNode("node-001", "测试节点", "agent", Map.of()));
        mockWorkflow.addEdge("node-001", "node-002");

        // 创建 Mock WorkflowExecution 实例
        mockExecution = mock(WorkflowExecution.class);
        when(mockExecution.getExecutionId()).thenReturn("exec-001");
        when(mockExecution.getStatus()).thenReturn(WorkflowExecution.Status.RUNNING);
    }

    // ==================== 工作流 CRUD 测试 ====================

    /**
     * 获取所有工作流 - 正常返回200
     */
    @Test
    @DisplayName("获取所有工作流 - 正常返回200")
    void getAllWorkflows_shouldReturnOk() {
        Map<String, Workflow> workflows = new HashMap<>();
        workflows.put("wf-001", mockWorkflow);
        when(workflowManager.getAllWorkflows()).thenReturn(Mono.just(workflows));

        webTestClient.get()
                .uri("/api/workflows")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取工作流 - 正常流程返回200
     */
    @Test
    @DisplayName("获取工作流 - 存在的工作流返回200")
    void getWorkflow_shouldReturnOk() {
        when(workflowManager.getWorkflow("wf-001")).thenReturn(Mono.just(mockWorkflow));

        webTestClient.get()
                .uri("/api/workflows/wf-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取工作流 - 不存在的工作流返回错误
     */
    @Test
    @DisplayName("获取工作流 - 不存在的工作流返回错误")
    void getWorkflow_notFound_shouldReturnError() {
        when(workflowManager.getWorkflow("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/workflows/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 创建工作流 - 正常返回200
     */
    @Test
    @DisplayName("创建工作流 - 正常创建返回200")
    void createWorkflow_shouldReturnOk() {
        when(workflowManager.createWorkflow("wf-001", "测试工作流", "测试工作流描述"))
                .thenReturn(Mono.just(mockWorkflow));

        webTestClient.post()
                .uri("/api/workflows?workflowId=wf-001&name=测试工作流&description=测试工作流描述")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 更新工作流 - 正常流程返回200
     */
    @Test
    @DisplayName("更新工作流 - 存在的工作流更新返回200")
    void updateWorkflow_shouldReturnOk() {
        when(workflowManager.getWorkflow("wf-001")).thenReturn(Mono.just(mockWorkflow));
        when(workflowManager.updateWorkflow(any(Workflow.class))).thenReturn(Mono.just(true));

        webTestClient.put()
                .uri("/api/workflows/wf-001?name=更新后的工作流&description=更新后的描述")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 更新工作流 - 不存在的工作流返回错误
     */
    @Test
    @DisplayName("更新工作流 - 不存在的工作流返回错误")
    void updateWorkflow_notFound_shouldReturnError() {
        when(workflowManager.getWorkflow("non-existent")).thenReturn(Mono.empty());

        webTestClient.put()
                .uri("/api/workflows/non-existent?name=更新后的工作流")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 删除工作流 - 正常流程返回200
     */
    @Test
    @DisplayName("删除工作流 - 存在的工作流删除返回200")
    void deleteWorkflow_shouldReturnOk() {
        when(workflowManager.removeWorkflow("wf-001")).thenReturn(Mono.just(true));

        webTestClient.delete()
                .uri("/api/workflows/wf-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 删除工作流 - 不存在的工作流返回错误
     */
    @Test
    @DisplayName("删除工作流 - 不存在的工作流返回错误")
    void deleteWorkflow_notFound_shouldReturnError() {
        when(workflowManager.removeWorkflow("non-existent")).thenReturn(Mono.empty());

        webTestClient.delete()
                .uri("/api/workflows/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    // ==================== 工作流模板测试 ====================

    /**
     * 获取所有工作流模板 - 正常返回200
     */
    @Test
    @DisplayName("获取所有工作流模板 - 正常返回200")
    void getAllTemplates_shouldReturnOk() {
        when(workflowTemplateManager.getAllTemplates()).thenReturn(new java.util.ArrayList<>());

        webTestClient.get()
                .uri("/api/workflows/templates")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 从模板创建工作流 - 正常返回200
     */
    @Test
    @DisplayName("从模板创建工作流 - 正常创建返回200")
    void createWorkflowFromTemplate_shouldReturnOk() {
        Workflow templateWorkflow = new Workflow("wf-001", "模板工作流", "从模板创建");
        templateWorkflow.addNode("node-001", new WorkflowNode("node-001", "模板节点", "agent", Map.of()));
        when(workflowTemplateManager.createWorkflow(eq("template-001"), anyMap()))
                .thenReturn(templateWorkflow);
        when(workflowManager.createWorkflow(eq("wf-001"), anyString(), anyString()))
                .thenReturn(Mono.just(mockWorkflow));
        when(workflowManager.updateWorkflow(any(Workflow.class))).thenReturn(Mono.just(true));

        webTestClient.post()
                .uri("/api/workflows/from-template?templateId=template-001&workflowId=wf-001")
                .bodyValue(Map.of())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    // ==================== 工作流执行测试 ====================

    /**
     * 执行工作流 - 正常流程返回200
     */
    @Test
    @DisplayName("执行工作流 - 存在的工作流执行返回200")
    void executeWorkflow_shouldReturnOk() {
        when(workflowManager.executeWorkflow(eq("wf-001"), anyMap()))
                .thenReturn(Mono.just(mockExecution));

        webTestClient.post()
                .uri("/api/workflows/wf-001/execute")
                .bodyValue(Map.of("key", "value"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 执行工作流 - 不存在的工作流返回错误
     */
    @Test
    @DisplayName("执行工作流 - 不存在的工作流返回错误")
    void executeWorkflow_notFound_shouldReturnError() {
        when(workflowManager.executeWorkflow(eq("non-existent"), anyMap()))
                .thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/workflows/non-existent/execute")
                .bodyValue(Map.of("key", "value"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 停止工作流 - 正常流程返回200
     */
    @Test
    @DisplayName("停止工作流 - 正常停止返回200")
    void stopWorkflow_shouldReturnOk() {
        when(workflowManager.stopWorkflow("exec-001")).thenReturn(Mono.just(true));

        webTestClient.post()
                .uri("/api/workflows/stop?executionId=exec-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    // ==================== 工作流节点和边测试 ====================

    /**
     * 添加工作流节点 - 正常流程返回200
     */
    @Test
    @DisplayName("添加工作流节点 - 存在的工作流添加节点返回200")
    void addWorkflowNode_shouldReturnOk() {
        when(workflowManager.getWorkflow("wf-001")).thenReturn(Mono.just(mockWorkflow));
        when(workflowManager.updateWorkflow(any(Workflow.class))).thenReturn(Mono.just(true));

        WorkflowNode newNode = new WorkflowNode("node-003", "新节点", "agent", Map.of());

        webTestClient.post()
                .uri("/api/workflows/wf-001/nodes/node-003")
                .bodyValue(newNode)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 添加工作流节点 - 不存在的工作流返回错误
     */
    @Test
    @DisplayName("添加工作流节点 - 不存在的工作流返回错误")
    void addWorkflowNode_notFound_shouldReturnError() {
        when(workflowManager.getWorkflow("non-existent")).thenReturn(Mono.empty());

        WorkflowNode newNode = new WorkflowNode("node-003", "新节点", "agent", Map.of());

        webTestClient.post()
                .uri("/api/workflows/non-existent/nodes/node-003")
                .bodyValue(newNode)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 添加工作流边 - 正常流程返回200
     */
    @Test
    @DisplayName("添加工作流边 - 存在的工作流添加边返回200")
    void addWorkflowEdge_shouldReturnOk() {
        when(workflowManager.getWorkflow("wf-001")).thenReturn(Mono.just(mockWorkflow));
        when(workflowManager.updateWorkflow(any(Workflow.class))).thenReturn(Mono.just(true));

        webTestClient.post()
                .uri("/api/workflows/wf-001/edges?fromNodeId=node-001&toNodeId=node-003")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 添加工作流边 - 不存在的工作流返回错误
     */
    @Test
    @DisplayName("添加工作流边 - 不存在的工作流返回错误")
    void addWorkflowEdge_notFound_shouldReturnError() {
        when(workflowManager.getWorkflow("non-existent")).thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/workflows/non-existent/edges?fromNodeId=node-001&toNodeId=node-003")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }
}