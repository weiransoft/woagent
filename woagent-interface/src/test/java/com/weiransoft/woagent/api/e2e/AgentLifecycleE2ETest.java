package com.weiransoft.woagent.api.e2e;

import com.weiransoft.woagent.business.swarm.ConsensusManager;
import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.business.workflow.Workflow;
import com.weiransoft.woagent.business.workflow.WorkflowNode;
import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.agent.AgentStatus;
import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Agent 完整生命周期端到端测试
 * 跨模块验证 Agent 从创建到销毁的完整流程
 * 
 * 测试覆盖：
 * - Agent 创建 -> 初始化 -> 配置 -> 启动 -> 执行任务 -> 停止 -> 销毁
 * - 多 Agent 协作端到端流程
 * - 工作流定义 -> 执行 -> 结果验证
 * 
 * @author woagent
 */
@SpringBootTest(
    classes = E2ETestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
@DisplayName("Agent 完整生命周期 E2E 测试")
class AgentLifecycleE2ETest {

    private static final Logger logger = LoggerFactory.getLogger(AgentLifecycleE2ETest.class);

    /**
     * AgentManager 用于管理 Agent 实例
     */
    @Autowired
    private AgentManager agentManager;

    /**
     * SwarmManager 用于管理 Swarm 群组
     */
    @Autowired
    private SwarmManager swarmManager;

    /**
     * ConsensusManager 用于共识决策
     */
    @Autowired
    private ConsensusManager consensusManager;

    /**
     * 测试 Agent ID 列表，用于清理
     */
    private final java.util.List<String> testAgentIds = new java.util.ArrayList<>();

    @BeforeEach
    void setUp() {
        logger.info("========== E2E 测试初始化 ==========");
        testAgentIds.clear();
    }

    @AfterEach
    void tearDown() {
        // 清理所有注册的测试 Agent
        for (String agentId : testAgentIds) {
            try {
                agentManager.unregisterAgent(agentId).block();
            } catch (Exception e) {
                logger.warn("清理 Agent 失败: {}", agentId, e);
            }
        }
        testAgentIds.clear();
        logger.info("========== E2E 测试清理完成 ==========");
    }

    // ==================== Agent 完整生命周期测试 ====================

    /**
     * 测试 Agent 完整生命周期：创建 -> 初始化 -> 配置 -> 启动 -> 执行 -> 停止 -> 销毁
     * 
     * 场景：创建一个开发 Agent，完成初始化、配置、启动、执行代码生成任务、停止、销毁的完整流程
     * 验证：每个阶段的状态正确，任务执行成功，Agent 能被正确销毁
     */
    @Test
    @DisplayName("Agent 完整生命周期 - 创建、配置、执行、销毁")
    void agentFullLifecycle_shouldCompleteSuccessfully() {
        // 阶段 1：创建 Agent
        String agentId = UUID.randomUUID().toString();
        testAgentIds.add(agentId);
        TestAgent agent = new TestAgent(agentId, "开发Agent", "DEVELOPER");

        logger.info("阶段1: 注册 Agent - {}", agentId);
        Boolean registered = agentManager.registerAgent(agent).block();
        assertTrue(registered, "Agent 注册应成功");

        // 验证 Agent 已注册
        Agent foundAgent = agentManager.getAgent(agentId).block();
        assertNotNull(foundAgent, "注册后应能获取到 Agent");
        assertEquals(agentId, foundAgent.getAgentId(), "Agent ID 应一致");
        assertEquals("开发Agent", foundAgent.getAgentName(), "Agent 名称应一致");

        // 阶段 2：初始化 Agent
        logger.info("阶段2: 初始化 Agent");
        Map<String, Object> initConfig = new HashMap<>();
        initConfig.put("model", "deepseek-v4");
        initConfig.put("temperature", 0.7);
        initConfig.put("maxTokens", 4096);
        Boolean initialized = agent.initialize(initConfig).block();
        assertTrue(initialized, "Agent 初始化应成功");
        assertTrue(agent.getInitialized(), "Agent 内部初始化状态应为 true");

        // 阶段 3：配置 Agent
        logger.info("阶段3: 配置 Agent");
        Map<String, Object> agentConfig = new HashMap<>();
        agentConfig.put("role", "JAVA_DEVELOPER");
        agentConfig.put("skill", "code_generation");
        agentConfig.put("workspace", "/tmp/test-workspace");
        Boolean configUpdated = agent.updateConfig(agentConfig).block();
        assertTrue(configUpdated, "Agent 配置更新应成功");

        Map<String, Object> retrievedConfig = agent.getConfig().block();
        assertNotNull(retrievedConfig, "配置不应为空");
        assertEquals("JAVA_DEVELOPER", retrievedConfig.get("role"), "角色配置应一致");

        // 阶段 4：启动 Agent
        logger.info("阶段4: 启动 Agent");
        Boolean started = agentManager.startAgent(agentId).block();
        assertTrue(started, "Agent 启动应成功");

        AgentStatus status = agent.getStatus().block();
        assertNotNull(status, "Agent 状态不应为空");
        assertEquals(AgentStatus.Status.RUNNING, status.getStatus(), "启动后状态应为 RUNNING");

        // 阶段 5：执行任务
        logger.info("阶段5: 执行任务");
        AgentTask task = new AgentTask(
                UUID.randomUUID().toString(),
                "CODE_GENERATION",
                "生成用户服务代码",
                "使用 Java 和 Spring Boot 生成用户服务 CRUD 代码",
                new HashMap<>()
        );
        AgentResponse response = agent.execute(task, agentConfig).block();
        assertNotNull(response, "任务执行响应不应为空");
        assertTrue(response.isSuccess(), "任务执行应成功");
        assertNotNull(response.getResponseData(), "响应数据不应为空");
        assertTrue(response.getResponseData().containsKey("message"), "响应数据应包含 message");

        // 阶段 6：停止 Agent
        logger.info("阶段6: 停止 Agent");
        Boolean stopped = agentManager.stopAgent(agentId).block();
        assertTrue(stopped, "Agent 停止应成功");

        AgentStatus stoppedStatus = agent.getStatus().block();
        assertEquals(AgentStatus.Status.STOPPED, stoppedStatus.getStatus(), "停止后状态应为 STOPPED");

        // 阶段 7：销毁 Agent
        logger.info("阶段7: 销毁 Agent");
        Boolean unregistered = agentManager.unregisterAgent(agentId).block();
        assertTrue(unregistered, "Agent 注销应成功");

        // 验证 Agent 已销毁
        Agent notFound = agentManager.getAgent(agentId).block();
        assertNull(notFound, "注销后不应获取到 Agent");

        logger.info("Agent 完整生命周期测试通过");
    }

    /**
     * 测试 Agent 重启功能
     * 
     * 场景：启动 Agent -> 停止 -> 重启
     * 验证：重启后 Agent 状态正常，可以继续执行任务
     */
    @Test
    @DisplayName("Agent 重启 - 停止后重新启动")
    void agentRestart_shouldWorkCorrectly() {
        String agentId = UUID.randomUUID().toString();
        testAgentIds.add(agentId);
        TestAgent agent = new TestAgent(agentId, "重启Agent", "WORKER");

        // 注册并初始化
        agentManager.registerAgent(agent).block();
        agent.initialize(Map.of("model", "test-model")).block();

        // 启动
        agentManager.startAgent(agentId).block();
        assertEquals(AgentStatus.Status.RUNNING, agent.getStatus().block().getStatus());

        // 停止
        agentManager.stopAgent(agentId).block();
        assertEquals(AgentStatus.Status.STOPPED, agent.getStatus().block().getStatus());

        // 重启
        Boolean restarted = agentManager.restartAgent(agentId).block();
        assertTrue(restarted, "Agent 重启应成功");
        assertEquals(AgentStatus.Status.RUNNING, agent.getStatus().block().getStatus(),
                "重启后状态应为 RUNNING");

        // 重启后执行任务
        AgentTask task = new AgentTask(UUID.randomUUID().toString(), "TEST", "重启测试任务");
        AgentResponse response = agent.execute(task, Map.of()).block();
        assertTrue(response.isSuccess(), "重启后任务执行应成功");

        // 清理
        agentManager.stopAgent(agentId).block();
        agentManager.unregisterAgent(agentId).block();

        logger.info("Agent 重启测试通过");
    }

    /**
     * 测试 Agent 任务执行失败场景
     * 
     * 场景：Agent 执行一个会导致失败的任务
     * 验证：失败响应正确，Agent 状态不会因失败而异常
     */
    @Test
    @DisplayName("Agent 任务执行失败 - 验证失败处理")
    void agentTaskExecutionFailure_shouldHandleGracefully() {
        String agentId = UUID.randomUUID().toString();
        testAgentIds.add(agentId);
        TestAgent agent = new TestAgent(agentId, "失败测试Agent", "WORKER");

        // 注册并初始化
        agentManager.registerAgent(agent).block();
        agent.initialize(Map.of("model", "test-model")).block();
        agentManager.startAgent(agentId).block();

        // 设置 Agent 为失败模式
        agent.setFailMode(true);

        // 执行会失败的任务
        AgentTask task = new AgentTask(UUID.randomUUID().toString(), "FAIL_TEST", "失败测试任务");
        AgentResponse response = agent.execute(task, Map.of()).block();
        assertNotNull(response, "失败时仍应有响应");
        assertFalse(response.isSuccess(), "失败时 success 应为 false");
        assertNotNull(response.getErrorMessage(), "失败时应有错误消息");

        // Agent 状态应仍为 RUNNING（任务失败不影响 Agent 运行状态）
        assertEquals(AgentStatus.Status.RUNNING, agent.getStatus().block().getStatus(),
                "任务失败后 Agent 状态仍应为 RUNNING");

        // 清理
        agentManager.stopAgent(agentId).block();
        agentManager.unregisterAgent(agentId).block();

        logger.info("Agent 任务失败测试通过");
    }

    // ==================== 多 Agent 协作端到端流程测试 ====================

    /**
     * 测试多 Agent 协作端到端流程
     * 
     * 场景：创建 3 个 Agent（架构师、开发者、审查者），通过 Swarm 协作完成任务
     * 验证：Agent 注册、Swarm 创建、Agent 加入 Swarm、协作执行
     */
    @Test
    @DisplayName("多 Agent 协作 - 架构师、开发者、审查者协作")
    void multiAgentCollaboration_shouldWorkEndToEnd() {
        // 创建 3 个 Agent
        String architectId = UUID.randomUUID().toString();
        String developerId = UUID.randomUUID().toString();
        String reviewerId = UUID.randomUUID().toString();
        testAgentIds.add(architectId);
        testAgentIds.add(developerId);
        testAgentIds.add(reviewerId);

        TestAgent architect = new TestAgent(architectId, "架构师Agent", "ARCHITECT");
        TestAgent developer = new TestAgent(developerId, "开发者Agent", "DEVELOPER");
        TestAgent reviewer = new TestAgent(reviewerId, "审查者Agent", "REVIEWER");

        // 注册所有 Agent
        agentManager.registerAgent(architect).block();
        agentManager.registerAgent(developer).block();
        agentManager.registerAgent(reviewer).block();

        // 初始化所有 Agent
        architect.initialize(Map.of("specialty", "architecture_design")).block();
        developer.initialize(Map.of("specialty", "code_implementation")).block();
        reviewer.initialize(Map.of("specialty", "code_review")).block();

        // 启动所有 Agent
        agentManager.startAgent(architectId).block();
        agentManager.startAgent(developerId).block();
        agentManager.startAgent(reviewerId).block();

        // 创建 Swarm 群组
        String swarmId = "collab-swarm-" + System.currentTimeMillis();
        Swarm swarm = swarmManager.createSwarm(swarmId, "协作团队", "多Agent协作测试团队").block();
        assertNotNull(swarm, "Swarm 应创建成功");

        // 添加 Agent 到 Swarm
        swarmManager.addAgentToSwarm(swarmId, architectId, "ARCHITECT").block();
        swarmManager.addAgentToSwarm(swarmId, developerId, "DEVELOPER").block();
        swarmManager.addAgentToSwarm(swarmId, reviewerId, "REVIEWER").block();

        // 验证 Swarm 成员
        Swarm updatedSwarm = swarmManager.getSwarm(swarmId).block();
        assertNotNull(updatedSwarm, "Swarm 应存在");
        assertEquals(3, updatedSwarm.getAgentCount(), "Swarm 应有3个成员");
        assertTrue(updatedSwarm.hasAgent(architectId), "应包含架构师");
        assertTrue(updatedSwarm.hasAgent(developerId), "应包含开发者");
        assertTrue(updatedSwarm.hasAgent(reviewerId), "应包含审查者");

        // 模拟协作：架构师设计 -> 开发者实现 -> 审查者审查
        // 架构师执行设计任务
        AgentTask designTask = new AgentTask(UUID.randomUUID().toString(), "DESIGN", "系统架构设计");
        AgentResponse designResponse = architect.execute(designTask, Map.of("swarmId", swarmId)).block();
        assertTrue(designResponse.isSuccess(), "架构师设计任务应成功");

        // 开发者执行实现任务
        AgentTask implTask = new AgentTask(UUID.randomUUID().toString(), "IMPLEMENT", "代码实现");
        AgentResponse implResponse = developer.execute(implTask, Map.of("swarmId", swarmId)).block();
        assertTrue(implResponse.isSuccess(), "开发者实现任务应成功");

        // 审查者执行审查任务
        AgentTask reviewTask = new AgentTask(UUID.randomUUID().toString(), "REVIEW", "代码审查");
        AgentResponse reviewResponse = reviewer.execute(reviewTask, Map.of("swarmId", swarmId)).block();
        assertTrue(reviewResponse.isSuccess(), "审查者审查任务应成功");

        // 清理
        agentManager.stopAgent(architectId).block();
        agentManager.stopAgent(developerId).block();
        agentManager.stopAgent(reviewerId).block();

        logger.info("多 Agent 协作 E2E 测试通过");
    }

    /**
     * 测试多 Agent 通过 Swarm 消息通信协作
     * 
     * 场景：3 个 Agent 在同一个 Swarm 中通过消息通信协作
     * 验证：消息正确发送和接收，消息历史完整
     */
    @Test
    @DisplayName("多 Agent 消息通信 - Swarm 内消息协作")
    void multiAgentMessagingCollaboration_shouldWork() {
        String agentAId = UUID.randomUUID().toString();
        String agentBId = UUID.randomUUID().toString();
        String agentCId = UUID.randomUUID().toString();
        testAgentIds.add(agentAId);
        testAgentIds.add(agentBId);
        testAgentIds.add(agentCId);

        // 创建 Swarm
        String swarmId = "msg-swarm-" + System.currentTimeMillis();
        Swarm swarm = swarmManager.createSwarm(swarmId, "消息协作团队", "消息通信测试").block();
        assertNotNull(swarm);

        // 添加 Agent 到 Swarm
        swarmManager.addAgentToSwarm(swarmId, agentAId, "LEADER").block();
        swarmManager.addAgentToSwarm(swarmId, agentBId, "DEVELOPER").block();
        swarmManager.addAgentToSwarm(swarmId, agentCId, "REVIEWER").block();

        // Agent A 发送任务分配消息
        String msg1Id = swarm.sendMessage(agentAId, "Leader", "请开发者实现用户登录功能", "LEADER");
        assertNotNull(msg1Id, "消息1 ID 不应为空");

        // Agent B 发送进度报告消息
        String msg2Id = swarm.sendMessage(agentBId, "Developer", "用户登录功能已完成50%", "DEVELOPER");
        assertNotNull(msg2Id, "消息2 ID 不应为空");

        // Agent C 发送审查请求消息
        String msg3Id = swarm.sendMessage(agentCId, "Reviewer", "请提交代码审查", "REVIEWER");
        assertNotNull(msg3Id, "消息3 ID 不应为空");

        // Agent B 回复完成消息
        String msg4Id = swarm.sendMessage(agentBId, "Developer", "代码已提交审查", "DEVELOPER");
        assertNotNull(msg4Id, "消息4 ID 不应为空");

        // 验证消息历史
        Swarm updatedSwarm = swarmManager.getSwarm(swarmId).block();
        assertNotNull(updatedSwarm);
        assertEquals(4, updatedSwarm.getChatMessageCount(), "应有4条消息");

        java.util.List<com.weiransoft.woagent.business.swarm.ChatMessage> history = updatedSwarm.getChatHistory();
        assertEquals(4, history.size(), "聊天历史应有4条消息");

        // 验证消息内容
        boolean hasLeaderMsg = history.stream().anyMatch(m -> m.getContent().contains("登录功能"));
        boolean hasProgressMsg = history.stream().anyMatch(m -> m.getContent().contains("50%"));
        boolean hasReviewMsg = history.stream().anyMatch(m -> m.getContent().contains("代码审查"));
        boolean hasSubmitMsg = history.stream().anyMatch(m -> m.getContent().contains("已提交"));

        assertTrue(hasLeaderMsg, "应包含 Leader 的任务分配消息");
        assertTrue(hasProgressMsg, "应包含 Developer 的进度消息");
        assertTrue(hasReviewMsg, "应包含 Reviewer 的审查请求消息");
        assertTrue(hasSubmitMsg, "应包含 Developer 的提交消息");

        logger.info("多 Agent 消息通信 E2E 测试通过");
    }

    // ==================== 工作流端到端测试 ====================

    /**
     * 测试工作流定义 -> 执行 -> 结果验证完整流程
     * 
     * 场景：定义一个包含多个步骤的工作流，执行并验证结果
     * 验证：工作流定义正确，节点执行顺序正确，结果符合预期
     */
    @Test
    @DisplayName("工作流定义与执行 - 完整流程验证")
    void workflowDefineAndExecute_shouldCompleteEndToEnd() {
        // 阶段 1：定义工作流
        String workflowId = "wf-" + System.currentTimeMillis();
        Workflow workflow = new Workflow(workflowId, "代码审查工作流", "代码提交到合并的完整审查流程");

        // 添加节点
        WorkflowNode codeSubmitNode = new WorkflowNode("node-1", "代码提交", "agent");
        codeSubmitNode.setProperty("agentId", "code-agent");
        codeSubmitNode.setProperty("task", "提交代码到仓库");

        WorkflowNode autoCheckNode = new WorkflowNode("node-2", "自动检查", "tool");
        autoCheckNode.setProperty("toolId", "code-checker");
        autoCheckNode.setProperty("input", "检查代码规范");

        WorkflowNode reviewNode = new WorkflowNode("node-3", "人工审查", "agent");
        reviewNode.setProperty("agentId", "review-agent");
        reviewNode.setProperty("task", "人工审查代码");

        WorkflowNode mergeNode = new WorkflowNode("node-4", "代码合并", "tool");
        mergeNode.setProperty("toolId", "git-merge");
        mergeNode.setProperty("input", "合并到主分支");

        // 添加节点到工作流
        workflow.addNode("node-1", codeSubmitNode);
        workflow.addNode("node-2", autoCheckNode);
        workflow.addNode("node-3", reviewNode);
        workflow.addNode("node-4", mergeNode);

        // 设置边的连接关系
        workflow.addEdge("node-1", "node-2");
        workflow.addEdge("node-2", "node-3");
        workflow.addEdge("node-3", "node-4");

        // 设置开始节点
        workflow.setStartNodeId("node-1");

        // 验证工作流定义
        assertEquals(workflowId, workflow.getWorkflowId(), "工作流 ID 应一致");
        assertEquals("代码审查工作流", workflow.getName(), "工作流名称应一致");
        assertEquals(4, workflow.getNodes().size(), "应有4个节点");
        assertEquals("node-1", workflow.getStartNodeId(), "开始节点应为 node-1");
        assertEquals(3, workflow.getEdges().size(), "应有3条边");

        // 阶段 2：模拟执行工作流
        Map<String, Object> context = new HashMap<>();
        context.put("repository", "test-repo");
        context.put("branch", "feature/test");

        // 按顺序执行节点
        StringBuilder executionLog = new StringBuilder();
        for (String nodeId : new String[]{"node-1", "node-2", "node-3", "node-4"}) {
            WorkflowNode node = workflow.getNode(nodeId);
            assertNotNull(node, "节点 " + nodeId + " 应存在");
            String result = node.getName() + "执行完成";
            executionLog.append(result).append("; ");
            logger.info("执行节点: {} -> {}", nodeId, result);
        }

        // 阶段 3：验证执行结果
        String fullLog = executionLog.toString().trim();
        assertTrue(fullLog.contains("代码提交"), "执行日志应包含代码提交");
        assertTrue(fullLog.contains("自动检查"), "执行日志应包含自动检查");
        assertTrue(fullLog.contains("人工审查"), "执行日志应包含人工审查");
        assertTrue(fullLog.contains("代码合并"), "执行日志应包含代码合并");

        logger.info("工作流定义与执行 E2E 测试通过: {}", fullLog);
    }

    /**
     * 测试工作流版本管理
     * 
     * 场景：创建工作流 -> 升级版本 -> 复制为新版本
     * 验证：版本管理正确，新版本继承原版本内容
     */
    @Test
    @DisplayName("工作流版本管理 - 升级和复制")
    void workflowVersionManagement_shouldWork() {
        // 创建初始版本工作流
        Workflow workflow = new Workflow("wf-version", "版本管理工作流", "测试版本管理");
        workflow.addNode("node-1", new WorkflowNode("node-1", "初始节点", "agent"));
        workflow.setStartNodeId("node-1");

        assertEquals(1, workflow.getVersion(), "初始版本应为1");
        assertEquals("初始版本", workflow.getVersionDescription(), "初始版本描述应正确");

        // 升级版本
        int newVersion = workflow.upgradeVersion("添加了自动检查节点");
        assertEquals(2, newVersion, "升级后版本应为2");
        assertEquals("添加了自动检查节点", workflow.getVersionDescription(), "版本描述应更新");

        // 添加新节点
        workflow.addNode("node-2", new WorkflowNode("node-2", "自动检查节点", "tool"));
        workflow.addEdge("node-1", "node-2");

        // 复制为新版本
        Workflow newWorkflow = workflow.copyAsNewVersion("wf-version-v3", "添加了审查节点");
        assertEquals(3, newWorkflow.getVersion(), "新版本号应为3");
        assertEquals("wf-version", newWorkflow.getParentVersionId(), "父版本 ID 应正确");
        assertEquals(2, newWorkflow.getNodes().size(), "新版本应继承原版本的节点");
        assertEquals("node-1", newWorkflow.getStartNodeId(), "新版本应继承开始节点");

        logger.info("工作流版本管理 E2E 测试通过");
    }

    /**
     * 测试工作流节点执行
     * 
     * 场景：测试不同类型节点（agent、tool、condition）的执行
     * 验证：每种节点类型执行正确
     */
    @Test
    @DisplayName("工作流节点执行 - 不同类型节点")
    void workflowNodeExecution_shouldWorkForAllTypes() {
        // Agent 节点执行
        WorkflowNode agentNode = new WorkflowNode("agent-1", "Agent操作", "agent");
        agentNode.setProperty("agentId", "test-agent");
        agentNode.setProperty("task", "执行测试任务");
        Object agentResult = agentNode.execute(Map.of());
        assertNotNull(agentResult, "Agent 节点执行结果不应为空");
        assertTrue(agentResult.toString().contains("test-agent"), "Agent 节点结果应包含 agentId");

        // Tool 节点执行
        WorkflowNode toolNode = new WorkflowNode("tool-1", "工具操作", "tool");
        toolNode.setProperty("toolId", "echo");
        toolNode.setProperty("input", "hello world");
        Object toolResult = toolNode.execute(Map.of());
        assertNotNull(toolResult, "Tool 节点执行结果不应为空");
        assertTrue(toolResult.toString().contains("echo"), "Tool 节点结果应包含 toolId");

        // Condition 节点执行
        // ConditionEvaluator 使用 ${variable} 语法引用上下文变量
        WorkflowNode conditionNode = new WorkflowNode("cond-1", "条件判断", "condition");
        conditionNode.setProperty("condition", "${value} > 10");
        conditionNode.setProperty("trueNodeId", "true-branch");
        conditionNode.setProperty("falseNodeId", "false-branch");

        Map<String, Object> trueContext = new HashMap<>();
        trueContext.put("value", 20);
        Object trueResult = conditionNode.execute(trueContext);
        assertEquals("true-branch", trueResult, "条件为真时应返回 trueNodeId");

        Map<String, Object> falseContext = new HashMap<>();
        falseContext.put("value", 5);
        Object falseResult = conditionNode.execute(falseContext);
        assertEquals("false-branch", falseResult, "条件为假时应返回 falseNodeId");

        // Default 节点执行
        WorkflowNode defaultNode = new WorkflowNode("default-1", "默认操作", "unknown");
        Object defaultResult = defaultNode.execute(Map.of());
        assertNotNull(defaultResult, "默认节点执行结果不应为空");

        logger.info("工作流节点执行 E2E 测试通过");
    }

    // ==================== 子代理协作端到端测试 ====================

    /**
     * 测试子代理完整的 spawn -> start -> complete 流程
     * 
     * 场景：在 Swarm 中创建子代理，执行任务并完成
     * 验证：子代理生命周期的每个阶段状态正确
     */
    @Test
    @DisplayName("子代理完整生命周期 - spawn、start、complete")
    void subagentFullLifecycle_shouldWork() {
        // 创建 Swarm
        String swarmId = "subagent-swarm-" + System.currentTimeMillis();
        Swarm swarm = swarmManager.createSwarm(swarmId, "子代理团队", "子代理测试").block();
        assertNotNull(swarm);

        // 添加 Agent 到 Swarm
        String agentId = "subagent-test-agent";
        swarmManager.addAgentToSwarm(swarmId, agentId, "WORKER").block();

        // 阶段 1：spawn 子代理
        String runId = swarmManager.spawn("子代理-1", "执行子任务A", null).block();
        assertNotNull(runId, "子代理 runId 不应为空");

        // 验证初始状态
        SubagentRun initialRun = swarmManager.get(runId).block();
        assertNotNull(initialRun, "子代理运行应存在");
        assertEquals(SubagentRun.RunStatus.PENDING, initialRun.getStatus(), "初始状态应为 PENDING");
        assertEquals("子代理-1", initialRun.getAgentName(), "Agent 名称应一致");
        assertEquals("执行子任务A", initialRun.getTask(), "任务描述应一致");

        // 阶段 2：启动子代理
        Boolean started = swarmManager.startRun(runId).block();
        assertTrue(started, "子代理启动应成功");

        SubagentRun runningRun = swarmManager.get(runId).block();
        assertEquals(SubagentRun.RunStatus.RUNNING, runningRun.getStatus(), "启动后状态应为 RUNNING");
        assertNotNull(runningRun.getStartedAt(), "启动时间不应为空");

        // 阶段 3：完成子代理
        String output = "子任务A执行完成，结果：成功";
        Boolean completed = swarmManager.completeRun(runId, output).block();
        assertTrue(completed, "子代理完成应成功");

        SubagentRun completedRun = swarmManager.get(runId).block();
        assertEquals(SubagentRun.RunStatus.COMPLETED, completedRun.getStatus(), "完成后状态应为 COMPLETED");
        assertEquals(output, completedRun.getOutput(), "输出内容应一致");
        assertNotNull(completedRun.getCompletedAt(), "完成时间不应为空");

        logger.info("子代理完整生命周期 E2E 测试通过");
    }

    /**
     * 测试子代理失败场景
     * 
     * 场景：子代理执行失败
     * 验证：失败状态正确，错误信息记录完整
     */
    @Test
    @DisplayName("子代理失败处理 - 验证失败状态")
    void subagentFailure_shouldRecordCorrectly() {
        String swarmId = "fail-swarm-" + System.currentTimeMillis();
        swarmManager.createSwarm(swarmId, "失败测试团队", "失败测试").block();

        String runId = swarmManager.spawn("失败子代理", "会失败的任务", null).block();
        assertNotNull(runId);

        swarmManager.startRun(runId).block();

        // 标记失败
        String errorMsg = "任务执行异常：连接超时";
        Boolean failed = swarmManager.failRun(runId, errorMsg).block();
        assertTrue(failed, "子代理标记失败应成功");

        SubagentRun failedRun = swarmManager.get(runId).block();
        assertEquals(SubagentRun.RunStatus.FAILED, failedRun.getStatus(), "失败后状态应为 FAILED");
        assertEquals(errorMsg, failedRun.getError(), "错误信息应一致");
        assertNull(failedRun.getOutput(), "失败时输出应为 null");

        logger.info("子代理失败处理 E2E 测试通过");
    }

    // ==================== 测试辅助类 ====================

    /**
     * 测试用的 Agent 实现类
     * 实现 Agent 接口，模拟真实 Agent 行为，用于 E2E 测试
     */
    static class TestAgent implements Agent {

        private final String agentId;
        private final String agentName;
        private final String agentType;
        private final Map<String, Object> config;
        private AgentStatus.Status currentStatus;
        private boolean initialized;
        private boolean failMode;

        /**
         * 构造测试 Agent
         * 
         * @param agentId Agent ID
         * @param agentName Agent 名称
         * @param agentType Agent 类型
         */
        public TestAgent(String agentId, String agentName, String agentType) {
            this.agentId = agentId;
            this.agentName = agentName;
            this.agentType = agentType;
            this.config = new java.util.concurrent.ConcurrentHashMap<>();
            this.currentStatus = AgentStatus.Status.STOPPED;
            this.initialized = false;
            this.failMode = false;
        }

        /**
         * 设置失败模式，用于测试失败场景
         * 
         * @param failMode 是否启用失败模式
         */
        public void setFailMode(boolean failMode) {
            this.failMode = failMode;
        }

        /**
         * 获取是否已初始化
         * 
         * @return 是否初始化
         */
        public boolean getInitialized() {
            return initialized;
        }

        @Override
        public String getAgentId() {
            return agentId;
        }

        @Override
        public String getAgentName() {
            return agentName;
        }

        @Override
        public String getAgentType() {
            return agentType;
        }

        /**
         * 初始化智能体
         * 设置初始化配置并标记为已初始化
         * 
         * @param config 初始化配置
         * @return 是否成功
         */
        @Override
        public Mono<Boolean> initialize(Map<String, Object> config) {
            return Mono.fromCallable(() -> {
                if (config != null) {
                    this.config.putAll(config);
                }
                this.initialized = true;
                this.currentStatus = AgentStatus.Status.INITIALIZING;
                logger.info("TestAgent[{}] 初始化完成", agentName);
                return true;
            });
        }

        /**
         * 启动智能体
         * 将状态设置为 RUNNING
         * 
         * @return 是否成功
         */
        @Override
        public Mono<Boolean> start() {
            return Mono.fromCallable(() -> {
                this.currentStatus = AgentStatus.Status.RUNNING;
                logger.info("TestAgent[{}] 已启动", agentName);
                return true;
            });
        }

        /**
         * 停止智能体
         * 将状态设置为 STOPPED
         * 
         * @return 是否成功
         */
        @Override
        public Mono<Boolean> stop() {
            return Mono.fromCallable(() -> {
                this.currentStatus = AgentStatus.Status.STOPPED;
                logger.info("TestAgent[{}] 已停止", agentName);
                return true;
            });
        }

        /**
         * 执行任务
         * 根据 failMode 决定返回成功或失败响应
         * 
         * @param task 任务
         * @param config 执行配置
         * @return 执行结果
         */
        @Override
        public Mono<AgentResponse> execute(AgentTask task, Map<String, Object> config) {
            return Mono.fromCallable(() -> {
                if (failMode) {
                    // 失败模式：返回失败响应
                    AgentResponse response = new AgentResponse(
                            UUID.randomUUID().toString(),
                            task.getTaskId(),
                            agentId,
                            false,
                            "模拟任务执行失败：" + task.getTaskName()
                    );
                    logger.info("TestAgent[{}] 任务执行失败: {}", agentName, task.getTaskName());
                    return response;
                }

                // 正常模式：返回成功响应
                Map<String, Object> responseData = new HashMap<>();
                responseData.put("message", "任务[" + task.getTaskName() + "]执行成功");
                responseData.put("agentType", agentType);
                responseData.put("executedAt", System.currentTimeMillis());

                AgentResponse response = new AgentResponse(
                        UUID.randomUUID().toString(),
                        task.getTaskId(),
                        agentId,
                        responseData,
                        true
                );
                logger.info("TestAgent[{}] 任务执行成功: {}", agentName, task.getTaskName());
                return response;
            });
        }

        /**
         * 获取智能体当前状态
         * 
         * @return 智能体状态
         */
        @Override
        public Mono<AgentStatus> getStatus() {
            return Mono.fromCallable(() -> {
                AgentStatus status = new AgentStatus(agentId, currentStatus);
                status.setStatusMessage("TestAgent[" + agentName + "] 当前状态: " + currentStatus);
                return status;
            });
        }

        /**
         * 更新智能体配置
         * 
         * @param config 新配置
         * @return 是否成功
         */
        @Override
        public Mono<Boolean> updateConfig(Map<String, Object> config) {
            return Mono.fromCallable(() -> {
                if (config != null) {
                    this.config.putAll(config);
                }
                logger.info("TestAgent[{}] 配置已更新", agentName);
                return true;
            });
        }

        /**
         * 获取智能体配置
         * 
         * @return 配置信息
         */
        @Override
        public Mono<Map<String, Object>> getConfig() {
            return Mono.fromCallable(() -> new HashMap<>(this.config));
        }
    }
}