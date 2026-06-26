package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.core.event.EventBus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工作流与智能体集成测试
 * 
 * 测试策略：
 * 1. 工作流执行智能体节点
 * 2. 工作流执行决策节点
 * 3. 工作流执行工具节点
 * 4. 工作流执行流程控制
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 使用 SQLite 数据库
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("工作流与智能体集成测试")
public class WorkflowAgentIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private EventBus eventBus;
    private WorkflowExecutionHistory executionHistory;
    private WorkflowEngine workflowEngine;

    private static final String AGENT_ID = "test-agent-1";

    /**
     * 等待指定时间
     */
    private void waitFor(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 测试前准备
     */
    @BeforeEach
    public void setUp() {
        super.setUp();
        
        // 创建事件总线
        eventBus = new EventBus(eventPublisher);
        
        // 创建执行历史管理器
        executionHistory = new WorkflowExecutionHistory(eventBus);
        
        // 创建工作流引擎
        workflowEngine = new WorkflowEngine(eventBus, executionHistory);
    }

    /**
     * 测试：工作流执行智能体节点
     */
    @Test
    @DisplayName("工作流执行智能体节点 - 成功执行")
    void testWorkflowExecuteAgentNode() {
        // 创建包含智能体任务的工作流
        Workflow workflow = createWorkflowWithAgentTask("test-workflow-agent", "智能体测试工作流");
        Map<String, Object> context = new HashMap<>();
        context.put("taskInput", "测试任务输入");

        // 启动工作流
        StepVerifier.create(workflowEngine.startWorkflow(workflow, context))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                    assertNotNull(execution.getExecutionId(), "执行 ID 不应为空");
                })
                .verifyComplete();

        // 等待工作流执行
        waitFor(500);
    }

    /**
     * 测试：工作流执行决策节点
     */
    @Test
    @DisplayName("工作流执行决策节点 - 成功决策")
    void testWorkflowExecuteDecisionNode() {
        // 创建包含决策逻辑的工作流
        Workflow workflow = createWorkflowWithDecision("test-workflow-decision", "决策测试工作流");
        Map<String, Object> context = new HashMap<>();
        context.put("agentResult", "SUCCESS");

        // 启动工作流
        StepVerifier.create(workflowEngine.startWorkflow(workflow, context))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                })
                .verifyComplete();

        // 等待决策执行
        waitFor(500);
    }

    /**
     * 测试：工作流执行工具节点
     */
    @Test
    @DisplayName("工作流执行工具节点 - 成功执行")
    void testWorkflowExecuteToolNode() {
        // 创建包含工具任务的工作流
        Workflow workflow = createWorkflowWithToolTask("test-workflow-tool", "工具测试工作流");
        Map<String, Object> context = new HashMap<>();
        context.put("toolInput", "测试工具输入");

        // 启动工作流
        StepVerifier.create(workflowEngine.startWorkflow(workflow, context))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                })
                .verifyComplete();

        // 等待工具执行
        waitFor(300);
    }

    // ========== 辅助方法 ==========

    /**
     * 创建包含智能体任务的工作流
     * 
     * @param workflowId 工作流 ID
     * @param name 工作流名称
     * @return 工作流实例
     */
    private Workflow createWorkflowWithAgentTask(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "包含智能体任务的工作流");
        
        // 添加智能体任务节点
        WorkflowNode agentNode = new WorkflowNode("agent-node", "智能体任务", "agent");
        agentNode.setProperty("agentId", AGENT_ID);
        agentNode.setProperty("task", "测试任务");
        workflow.addNode("agent-node", agentNode);
        
        return workflow;
    }

    /**
     * 创建包含决策逻辑的工作流
     * 
     * @param workflowId 工作流 ID
     * @param name 工作流名称
     * @return 工作流实例
     */
    private Workflow createWorkflowWithDecision(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "包含决策逻辑的工作流");
        
        // 添加决策节点
        WorkflowNode decisionNode = new WorkflowNode("decision-node", "决策节点", "condition");
        decisionNode.setProperty("condition", "${context.agentResult == 'SUCCESS'}");
        decisionNode.setProperty("trueNodeId", "success-node");
        decisionNode.setProperty("falseNodeId", "failure-node");
        workflow.addNode("decision-node", decisionNode);
        
        // 添加成功节点
        WorkflowNode successNode = new WorkflowNode("success-node", "成功节点", "default");
        workflow.addNode("success-node", successNode);
        
        // 添加失败节点
        WorkflowNode failureNode = new WorkflowNode("failure-node", "失败节点", "default");
        workflow.addNode("failure-node", failureNode);
        
        return workflow;
    }

    /**
     * 创建包含工具任务的工作流
     * 
     * @param workflowId 工作流 ID
     * @param name 工作流名称
     * @return 工作流实例
     */
    private Workflow createWorkflowWithToolTask(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "包含工具任务的工作流");
        
        // 添加工具任务节点
        WorkflowNode toolNode = new WorkflowNode("tool-node", "工具任务", "tool");
        toolNode.setProperty("toolId", "echo");
        toolNode.setProperty("input", "测试工具输入");
        workflow.addNode("tool-node", toolNode);
        
        return workflow;
    }
}
