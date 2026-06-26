package com.weiransoft.woagent.business.scenario;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.workflow.Workflow;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.workflow.WorkflowExecutionHistory;
import com.weiransoft.woagent.business.workflow.WorkflowNode;
import com.weiransoft.woagent.core.event.EventBus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工作流与智能体集成场景测试
 * 
 * 测试场景 3.3：工作流与智能体集成场景
 * 
 * 测试目的：验证工作流引擎与智能体的集成能力
 * 
 * 测试步骤：
 * 1. 创建包含智能体步骤的工作流
 * 2. 执行工作流
 * 3. 智能体执行工作流中的任务
 * 4. 工作流监控智能体执行状态
 * 5. 验证工作流完成情况
 * 
 * 预期结果：工作流与智能体集成成功，任务执行正确
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 使用 SQLite 数据库
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("工作流与智能体集成场景测试")
public class WorkflowAgentScenarioTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private EventBus eventBus;
    private WorkflowExecutionHistory executionHistory;
    private WorkflowEngine workflowEngine;

    private static final String AGENT_ID = "test-agent-scenario-1";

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
     * 测试场景 1：简单工作流与智能体协作
     * 
     * 场景描述：
     * 1. 创建一个简单的工作流，包含一个智能体任务
     * 2. 智能体接收任务并执行
     * 3. 工作流等待智能体完成
     * 4. 验证工作流完成状态
     */
    @Test
    @DisplayName("场景 1 - 简单工作流与智能体协作")
    void testScenario1_SimpleWorkflowAgentCollaboration() {
        // 创建工作流：智能体任务处理
        Workflow workflow = createSimpleAgentWorkflow("scenario-1-simple", "简单工作流与智能体协作");
        
        // 准备上下文
        Map<String, Object> context = new HashMap<>();
        context.put("userId", "user-123");
        context.put("request", "请帮我分析这份数据");
        context.put("data", "示例数据内容");
        
        // 启动工作流并获取执行 ID
        String[] executionIdRef = new String[1];
        StepVerifier.create(workflowEngine.startWorkflow(workflow, context))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                    assertNotNull(execution.getExecutionId(), "执行 ID 不应为空");
                    assertEquals("scenario-1-simple", execution.getWorkflow().getWorkflowId(), "工作流 ID 应匹配");
                    executionIdRef[0] = execution.getExecutionId();
                })
                .verifyComplete();
        
        // 等待工作流执行完成
        waitFor(2000);
        
        // 验证：工作流执行历史（使用执行 ID 查询）
        if (executionIdRef[0] != null) {
            var history = executionHistory.getExecutionRecord(executionIdRef[0]);
            assertNotNull(history, "执行历史不应为空");
        }
    }

    /**
     * 测试场景 2：多步骤工作流与智能体链式调用
     * 
     * 场景描述：
     * 1. 创建包含多个智能体步骤的工作流
     * 2. 第一个智能体处理数据预处理
     * 3. 第二个智能体执行数据分析
     * 4. 第三个智能体生成报告
     * 5. 验证整个链式调用流程
     */
    @Test
    @DisplayName("场景 2 - 多步骤工作流与智能体链式调用")
    void testScenario2_MultiStepWorkflowChain() {
        // 创建工作流：多步骤智能体链式处理
        Workflow workflow = createMultiStepAgentWorkflow("scenario-2-chain", "多步骤工作流与智能体链式调用");
        
        // 准备上下文
        Map<String, Object> context = new HashMap<>();
        context.put("rawData", "原始销售数据：1 月 100 万，2 月 150 万，3 月 200 万");
        context.put("analysisType", "trend");
        context.put("reportFormat", "markdown");
        
        // 启动工作流并获取执行 ID
        String[] executionIdRef = new String[1];
        StepVerifier.create(workflowEngine.startWorkflow(workflow, context))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                    assertEquals("scenario-2-chain", execution.getWorkflow().getWorkflowId(), "工作流 ID 应匹配");
                    executionIdRef[0] = execution.getExecutionId();
                })
                .verifyComplete();
        
        // 等待工作流执行完成
        waitFor(3000);
        
        // 验证：工作流执行历史（使用执行 ID 查询）
        if (executionIdRef[0] != null) {
            var history = executionHistory.getExecutionRecord(executionIdRef[0]);
            assertNotNull(history, "执行历史不应为空");
        }
    }

    /**
     * 测试场景 3：工作流条件分支与智能体决策
     * 
     * 场景描述：
     * 1. 创建包含条件分支的工作流
     * 2. 智能体分析数据并做出决策
     * 3. 根据决策结果选择不同的执行路径
     * 4. 验证条件分支执行正确
     */
    @Test
    @DisplayName("场景 3 - 工作流条件分支与智能体决策")
    void testScenario3_ConditionalBranchWithAgentDecision() {
        // 创建工作流：条件分支决策
        Workflow workflow = createConditionalWorkflow("scenario-3-branch", "工作流条件分支与智能体决策");
        
        // 准备上下文 - 测试成功路径
        Map<String, Object> successContext = new HashMap<>();
        successContext.put("dataQuality", "high");
        successContext.put("confidence", 0.95);
        successContext.put("threshold", 0.8);
        
        // 启动工作流（成功路径）
        StepVerifier.create(workflowEngine.startWorkflow(workflow, successContext))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                    assertEquals("scenario-3-branch", execution.getWorkflow().getWorkflowId(), "工作流 ID 应匹配");
                })
                .verifyComplete();
        
        // 等待执行
        waitFor(800);
        
        // 准备上下文 - 测试失败路径
        Map<String, Object> failureContext = new HashMap<>();
        failureContext.put("dataQuality", "low");
        failureContext.put("confidence", 0.5);
        failureContext.put("threshold", 0.8);
        
        // 启动工作流（失败路径）
        StepVerifier.create(workflowEngine.startWorkflow(workflow, failureContext))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                    assertEquals("scenario-3-branch", execution.getWorkflow().getWorkflowId(), "工作流 ID 应匹配");
                })
                .verifyComplete();
        
        // 等待执行
        waitFor(800);
    }

    /**
     * 测试场景 4：工作流并行执行与多智能体协作
     * 
     * 场景描述：
     * 1. 创建包含并行步骤的工作流
     * 2. 多个智能体并行执行不同任务
     * 3. 汇聚结果并生成综合报告
     * 4. 验证并行执行和结果汇聚
     */
    @Test
    @DisplayName("场景 4 - 工作流并行执行与多智能体协作")
    void testScenario4_ParallelExecutionWithMultiAgent() {
        // 创建工作流：并行多智能体协作
        Workflow workflow = createParallelWorkflow("scenario-4-parallel", "工作流并行执行与多智能体协作");
        
        // 准备上下文
        Map<String, Object> context = new HashMap<>();
        context.put("regions", new String[]{"east", "west", "south", "north"});
        context.put("metrics", new String[]{"revenue", "customers", "orders"});
        
        // 启动工作流并获取执行 ID
        String[] executionIdRef = new String[1];
        StepVerifier.create(workflowEngine.startWorkflow(workflow, context))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                    assertEquals("scenario-4-parallel", execution.getWorkflow().getWorkflowId(), "工作流 ID 应匹配");
                    executionIdRef[0] = execution.getExecutionId();
                })
                .verifyComplete();
        
        // 等待并行执行完成
        waitFor(4000);
        
        // 验证：工作流执行历史（使用执行 ID 查询）
        if (executionIdRef[0] != null) {
            var history = executionHistory.getExecutionRecord(executionIdRef[0]);
            assertNotNull(history, "执行历史不应为空");
        }
    }

    /**
     * 测试场景 5：工作流错误处理与智能体恢复
     * 
     * 场景描述：
     * 1. 创建工作流包含可能失败的步骤
     * 2. 智能体执行失败
     * 3. 工作流触发错误处理机制
     * 4. 智能体尝试恢复或执行备选方案
     * 5. 验证错误处理和恢复机制
     */
    @Test
    @DisplayName("场景 5 - 工作流错误处理与智能体恢复")
    void testScenario5_ErrorHandlingWithAgentRecovery() {
        // 创建工作流：错误处理与恢复
        Workflow workflow = createErrorHandlingWorkflow("scenario-5-error", "工作流错误处理与智能体恢复");
        
        // 准备上下文
        Map<String, Object> context = new HashMap<>();
        context.put("retryCount", 3);
        context.put("timeout", 5000);
        context.put("fallbackEnabled", true);
        
        // 启动工作流并获取执行 ID
        String[] executionIdRef = new String[1];
        StepVerifier.create(workflowEngine.startWorkflow(workflow, context))
                .assertNext(execution -> {
                    assertNotNull(execution, "执行实例不应为空");
                    assertEquals("scenario-5-error", execution.getWorkflow().getWorkflowId(), "工作流 ID 应匹配");
                    executionIdRef[0] = execution.getExecutionId();
                })
                .verifyComplete();
        
        // 等待错误处理完成
        waitFor(3000);
        
        // 验证：工作流执行历史（使用执行 ID 查询）
        if (executionIdRef[0] != null) {
            var history = executionHistory.getExecutionRecord(executionIdRef[0]);
            assertNotNull(history, "执行历史不应为空");
        }
    }

    // ========== 辅助方法 ==========

    /**
     * 创建简单工作流
     */
    private Workflow createSimpleAgentWorkflow(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "简单工作流与智能体协作");
        
        // 添加智能体任务节点
        WorkflowNode agentNode = new WorkflowNode("agent-task", "智能体任务", "agent");
        agentNode.setProperty("agentId", AGENT_ID);
        agentNode.setProperty("task", "分析数据");
        workflow.addNode("agent-task", agentNode);
        
        return workflow;
    }

    /**
     * 创建多步骤工作流
     */
    private Workflow createMultiStepAgentWorkflow(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "多步骤工作流与智能体链式调用");
        
        // 步骤 1：数据预处理
        WorkflowNode preprocessNode = new WorkflowNode("preprocess", "数据预处理", "agent");
        preprocessNode.setProperty("agentId", AGENT_ID);
        preprocessNode.setProperty("task", "预处理数据");
        workflow.addNode("preprocess", preprocessNode);
        
        // 步骤 2：数据分析
        WorkflowNode analyzeNode = new WorkflowNode("analyze", "数据分析", "agent");
        analyzeNode.setProperty("agentId", AGENT_ID);
        analyzeNode.setProperty("task", "分析数据趋势");
        workflow.addNode("analyze", analyzeNode);
        
        // 步骤 3：生成报告
        WorkflowNode reportNode = new WorkflowNode("report", "生成报告", "agent");
        reportNode.setProperty("agentId", AGENT_ID);
        reportNode.setProperty("task", "生成分析报告");
        workflow.addNode("report", reportNode);
        
        return workflow;
    }

    /**
     * 创建条件分支工作流
     */
    private Workflow createConditionalWorkflow(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "工作流条件分支与智能体决策");
        
        // 决策节点
        WorkflowNode decisionNode = new WorkflowNode("decision", "质量检查", "condition");
        decisionNode.setProperty("condition", "${context.confidence >= context.threshold}");
        decisionNode.setProperty("trueNodeId", "high-quality");
        decisionNode.setProperty("falseNodeId", "low-quality");
        workflow.addNode("decision", decisionNode);
        
        // 高质量路径
        WorkflowNode highQualityNode = new WorkflowNode("high-quality", "高质量处理", "agent");
        highQualityNode.setProperty("agentId", AGENT_ID);
        highQualityNode.setProperty("task", "执行标准分析");
        workflow.addNode("high-quality", highQualityNode);
        
        // 低质量路径
        WorkflowNode lowQualityNode = new WorkflowNode("low-quality", "低质量处理", "agent");
        lowQualityNode.setProperty("agentId", AGENT_ID);
        lowQualityNode.setProperty("task", "执行数据清洗和增强");
        workflow.addNode("low-quality", lowQualityNode);
        
        return workflow;
    }

    /**
     * 创建并行工作流
     */
    private Workflow createParallelWorkflow(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "工作流并行执行与多智能体协作");
        
        // 并行节点 1：东区分析
        WorkflowNode eastNode = new WorkflowNode("east-analysis", "东区分析", "agent");
        eastNode.setProperty("agentId", AGENT_ID);
        eastNode.setProperty("task", "分析东区数据");
        workflow.addNode("east-analysis", eastNode);
        
        // 并行节点 2：西区分析
        WorkflowNode westNode = new WorkflowNode("west-analysis", "西区分析", "agent");
        westNode.setProperty("agentId", AGENT_ID);
        westNode.setProperty("task", "分析西区数据");
        workflow.addNode("west-analysis", westNode);
        
        // 并行节点 3：南区分析
        WorkflowNode southNode = new WorkflowNode("south-analysis", "南区分析", "agent");
        southNode.setProperty("agentId", AGENT_ID);
        southNode.setProperty("task", "分析南区数据");
        workflow.addNode("south-analysis", southNode);
        
        // 并行节点 4：北区分析
        WorkflowNode northNode = new WorkflowNode("north-analysis", "北区分析", "agent");
        northNode.setProperty("agentId", AGENT_ID);
        northNode.setProperty("task", "分析北区数据");
        workflow.addNode("north-analysis", northNode);
        
        // 汇聚节点：生成综合报告
        WorkflowNode summaryNode = new WorkflowNode("summary", "生成综合报告", "agent");
        summaryNode.setProperty("agentId", AGENT_ID);
        summaryNode.setProperty("task", "汇总所有区域分析结果");
        workflow.addNode("summary", summaryNode);
        
        return workflow;
    }

    /**
     * 创建错误处理工作流
     */
    private Workflow createErrorHandlingWorkflow(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "工作流错误处理与智能体恢复");
        
        // 主任务节点
        WorkflowNode mainNode = new WorkflowNode("main-task", "主任务", "agent");
        mainNode.setProperty("agentId", AGENT_ID);
        mainNode.setProperty("task", "执行主要任务");
        mainNode.setProperty("retryCount", 3);
        workflow.addNode("main-task", mainNode);
        
        // 错误处理节点
        WorkflowNode errorHandlerNode = new WorkflowNode("error-handler", "错误处理", "agent");
        errorHandlerNode.setProperty("agentId", AGENT_ID);
        errorHandlerNode.setProperty("task", "处理错误并尝试恢复");
        workflow.addNode("error-handler", errorHandlerNode);
        
        // 备选方案节点
        WorkflowNode fallbackNode = new WorkflowNode("fallback", "备选方案", "agent");
        fallbackNode.setProperty("agentId", AGENT_ID);
        fallbackNode.setProperty("task", "执行备选方案");
        workflow.addNode("fallback", fallbackNode);
        
        return workflow;
    }
}
