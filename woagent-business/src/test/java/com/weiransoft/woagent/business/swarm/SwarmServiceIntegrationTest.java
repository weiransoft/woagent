package com.weiransoft.woagent.business.swarm;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.config.BusinessTestConfiguration;
import com.weiransoft.woagent.business.swarm.consensus.VotingConsensus;
import com.weiransoft.woagent.business.swarm.consensus.VotingConsensus.VotingSession;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.swarm.workflow.Deliverable;
import com.weiransoft.woagent.business.swarm.workflow.Workflow;
import com.weiransoft.woagent.business.swarm.workflow.WorkflowEngine.PhaseTransition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SwarmService 集成测试
 * 测试 Swarm 服务的完整功能，包括群组管理、智能体管理、通信、共识决策等
 */
@DisplayName("SwarmService 集成测试")
@Import(BusinessTestConfiguration.class)
public class SwarmServiceIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SwarmService swarmService;

    @Test
    @DisplayName("创建智能体群组 - 基本流程")
    void testCreateSwarm() {
        String swarmId = "test-swarm-001";
        String name = "测试群组";
        String description = "集成测试群组";
        String workspaceId = "workspace-001";
        String createdBy = "user-001";

        Mono<Swarm> createMono = swarmService.createSwarm(
            swarmId, name, description, workspaceId, createdBy
        );

        StepVerifier.create(createMono)
                .assertNext(swarm -> {
                    assertNotNull(swarm.getSwarmId(), "群组 ID 不应为空");
                    assertEquals(swarmId, swarm.getSwarmId(), "群组 ID 应该匹配");
                    assertEquals(name, swarm.getName(), "群组名称应该匹配");
                    assertEquals(description, swarm.getDescription(), "群组描述应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("获取智能体群组 - 基本流程")
    void testGetSwarm() {
        String swarmId = "test-swarm-002";
        String name = "测试群组 2";
        String description = "集成测试群组 2";
        String workspaceId = "workspace-002";
        String createdBy = "user-002";

        // 先创建群组
        swarmService.createSwarm(swarmId, name, description, workspaceId, createdBy)
                .block(Duration.ofSeconds(5));

        // 然后获取群组
        Mono<Swarm> getMono = swarmService.getSwarm(swarmId);

        StepVerifier.create(getMono)
                .assertNext(swarm -> {
                    assertNotNull(swarm.getSwarmId(), "群组 ID 不应为空");
                    assertEquals(swarmId, swarm.getSwarmId(), "群组 ID 应该匹配");
                    assertEquals(name, swarm.getName(), "群组名称应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("添加智能体到群组 - 基本流程")
    void testAddAgentToSwarm() {
        String swarmId = "test-swarm-003";
        String agentId = "agent-001";
        String role = "developer";

        // 先创建群组
        swarmService.createSwarm(swarmId, "测试群组 3", "测试", "workspace-003", "user-003")
                .block(Duration.ofSeconds(5));

        // 添加智能体
        Mono<Boolean> addMono = swarmService.addAgentToSwarm(swarmId, agentId, role);

        StepVerifier.create(addMono)
                .expectNext(true)
                .verifyComplete();

        // 验证智能体已添加
        Mono<Map<String, String>> getAgentsMono = swarmService.getSwarmAgents(swarmId);

        StepVerifier.create(getAgentsMono)
                .assertNext(agents -> {
                    assertNotNull(agents, "智能体列表不应为空");
                    assertTrue(agents.containsKey(agentId), "应该包含添加的智能体");
                    assertEquals(role, agents.get(agentId), "角色应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("从群组移除智能体 - 基本流程")
    void testRemoveAgentFromSwarm() {
        String swarmId = "test-swarm-004";
        String agentId = "agent-002";
        String role = "tester";

        // 先创建群组并添加智能体
        swarmService.createSwarm(swarmId, "测试群组 4", "测试", "workspace-004", "user-004")
                .block(Duration.ofSeconds(5));
        swarmService.addAgentToSwarm(swarmId, agentId, role)
                .block(Duration.ofSeconds(5));

        // 移除智能体
        Mono<Boolean> removeMono = swarmService.removeAgentFromSwarm(swarmId, agentId);

        StepVerifier.create(removeMono)
                .expectNext(true)
                .verifyComplete();

        // 验证智能体已移除
        Mono<Map<String, String>> getAgentsMono = swarmService.getSwarmAgents(swarmId);

        StepVerifier.create(getAgentsMono)
                .assertNext(agents -> {
                    assertNotNull(agents, "智能体列表不应为空");
                    assertFalse(agents.containsKey(agentId), "不应该包含已移除的智能体");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("发送群组消息 - 基本流程")
    void testSendMessage() {
        String swarmId = "test-swarm-005";
        String senderId = "agent-003";
        String senderName = "测试智能体";
        String content = "测试消息内容";
        String agentRole = "developer";

        // 先创建群组
        swarmService.createSwarm(swarmId, "测试群组 5", "测试", "workspace-005", "user-005")
                .block(Duration.ofSeconds(5));

        // 发送消息
        Mono<String> sendMono = swarmService.sendMessage(swarmId, senderId, senderName, content, agentRole);

        StepVerifier.create(sendMono)
                .assertNext(messageId -> {
                    assertNotNull(messageId, "消息 ID 不应为空");
                    logger.info("发送消息成功，消息 ID: {}", messageId);
                })
                .verifyComplete();

        // 获取聊天历史
        Mono<List<com.weiransoft.woagent.business.swarm.ChatMessage>> getHistoryMono = 
            swarmService.getChatHistory(swarmId);

        StepVerifier.create(getHistoryMono)
                .assertNext(messages -> {
                    assertNotNull(messages, "消息列表不应为空");
                    assertTrue(!messages.isEmpty(), "应该至少有一条消息");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("发起投票共识 - 基本流程")
    void testProposeVote() {
        String swarmId = "test-swarm-006";
        String topic = "测试投票主题";
        String description = "测试投票描述";
        List<String> options = Arrays.asList("选项 A", "选项 B", "选项 C");
        VotingConsensus.VotingStrategy strategy = VotingConsensus.VotingStrategy.MAJORITY;
        Long timeoutSeconds = 300L;

        // 先创建群组
        swarmService.createSwarm(swarmId, "测试群组 6", "测试", "workspace-006", "user-006")
                .block(Duration.ofSeconds(5));

        // 发起投票
        Mono<VotingSession> proposeMono = swarmService.proposeVote(
            swarmId, topic, description, options, strategy, timeoutSeconds
        );

        StepVerifier.create(proposeMono)
                .assertNext(session -> {
                    assertNotNull(session.getSessionId(), "投票会话 ID 不应为空");
                    assertEquals(topic, session.getTopic(), "投票主题应该匹配");
                    assertEquals(options.size(), session.getOptions().size(), "候选项数量应该匹配");
                    assertEquals(strategy, session.getStrategy(), "投票策略应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("投票表决 - 基本流程")
    void testCastVote() {
        String swarmId = "test-swarm-007";
        String topic = "测试投票主题 2";
        String description = "测试投票描述 2";
        List<String> options = Arrays.asList("选项 A", "选项 B");
        VotingConsensus.VotingStrategy strategy = VotingConsensus.VotingStrategy.MAJORITY;
        Long timeoutSeconds = 300L;

        // 先创建群组并发起投票
        swarmService.createSwarm(swarmId, "测试群组 7", "测试", "workspace-007", "user-007")
                .block(Duration.ofSeconds(5));

        VotingSession session = swarmService.proposeVote(
            swarmId, topic, description, options, strategy, timeoutSeconds
        ).block(Duration.ofSeconds(5));

        assertNotNull(session, "投票会话不应为空");
        String sessionId = session.getSessionId();
        String agentId = "agent-004";
        String candidate = "选项 A";
        String reason = "测试投票原因";
        Double weight = 1.0;

        // 投票
        Mono<Boolean> castMono = swarmService.castVote(sessionId, agentId, candidate, reason, weight);

        StepVerifier.create(castMono)
                .expectNext(true)
                .verifyComplete();

        // 获取投票结果
        Mono<VotingSession> resultMono = swarmService.getVoteResult(sessionId);

        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertNotNull(result, "投票结果不应为空");
                    assertTrue(result.getVotes().containsKey(agentId), "应该包含该智能体的投票");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("生成子代理 - 基本流程")
    void testSpawnSubagent() {
        String agentName = "测试子代理";
        String task = "测试任务";
        String parentId = "parent-001";

        // 生成子代理
        Mono<String> spawnMono = swarmService.spawnSubagent(agentName, task, parentId);

        StepVerifier.create(spawnMono)
                .assertNext(runId -> {
                    assertNotNull(runId, "运行 ID 不应为空");
                    logger.info("生成子代理成功，运行 ID: {}", runId);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("获取子代理运行状态 - 基本流程")
    void testGetSubagentRun() {
        String agentName = "测试子代理 2";
        String task = "测试任务 2";
        String parentId = "parent-002";

        // 先生成子代理
        String runId = swarmService.spawnSubagent(agentName, task, parentId)
                .block(Duration.ofSeconds(5));

        assertNotNull(runId, "运行 ID 不应为空");

        // 获取运行状态
        Mono<SubagentRun> getMono = swarmService.getSubagentRun(runId);

        StepVerifier.create(getMono)
                .assertNext(run -> {
                    assertNotNull(run, "子代理运行不应为空");
                    assertEquals(runId, run.getRunId(), "运行 ID 应该匹配");
                    assertEquals(agentName, run.getAgentName(), "智能体名称应该匹配");
                    assertEquals(task, run.getTask(), "任务应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("等待子代理完成 - 基本流程")
    void testWaitSubagent() {
        String agentName = "测试子代理 3";
        String task = "测试任务 3";
        String parentId = "parent-003";

        // 先生成并启动子代理
        String runId = swarmService.spawnSubagent(agentName, task, parentId)
                .block(Duration.ofSeconds(5));

        assertNotNull(runId, "运行 ID 不应为空");
        swarmService.getSubagentRun(runId)
                .flatMap(run -> {
                    // 模拟子代理运行
                    return swarmService.spawnSubagent(agentName, task, parentId)
                            .thenReturn(true);
                })
                .block(Duration.ofSeconds(5));

        // 等待子代理完成
        Mono<SubagentRun> waitMono = swarmService.waitSubagent(runId, Duration.ofSeconds(10));

        StepVerifier.create(waitMono)
                .assertNext(run -> {
                    assertNotNull(run, "子代理运行不应为空");
                    assertEquals(runId, run.getRunId(), "运行 ID 应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("终止子代理 - 基本流程")
    void testKillSubagent() {
        String agentName = "测试子代理 4";
        String task = "测试任务 4";
        String parentId = "parent-004";

        // 先生成子代理
        String runId = swarmService.spawnSubagent(agentName, task, parentId)
                .block(Duration.ofSeconds(5));

        assertNotNull(runId, "运行 ID 不应为空");

        // 终止子代理
        Mono<Boolean> killMono = swarmService.killSubagent(runId);

        StepVerifier.create(killMono)
                .expectNext(true)
                .verifyComplete();

        // 验证子代理已终止
        Mono<SubagentRun> getMono = swarmService.getSubagentRun(runId);

        StepVerifier.create(getMono)
                .assertNext(run -> {
                    assertNotNull(run, "子代理运行不应为空");
                    assertEquals(SubagentRun.RunStatus.CANCELLED, run.getStatus(), "状态应该为已取消");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("获取所有智能体群组 - 基本流程")
    void testGetAllSwarms() {
        // 先创建几个群组
        swarmService.createSwarm("all-swarm-001", "群组 1", "测试 1", "workspace-all-001", "user-all-001")
                .block(Duration.ofSeconds(5));
        swarmService.createSwarm("all-swarm-002", "群组 2", "测试 2", "workspace-all-002", "user-all-002")
                .block(Duration.ofSeconds(5));

        // 获取所有群组
        var getAllMono = swarmService.getAllSwarms();

        StepVerifier.create(getAllMono.collectList())
                .assertNext(swarms -> {
                    assertNotNull(swarms, "群组列表不应为空");
                    assertTrue(swarms.size() >= 2, "应该至少有两个群组");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("更新智能体群组 - 基本流程")
    void testUpdateSwarm() {
        String swarmId = "test-swarm-update";
        String name = "更新前名称";
        String description = "更新前描述";
        String workspaceId = "workspace-update";
        String createdBy = "user-update";

        // 先创建群组
        swarmService.createSwarm(swarmId, name, description, workspaceId, createdBy)
                .block(Duration.ofSeconds(5));

        // 更新群组
        Swarm updatedSwarm = new Swarm(
            swarmId,
            "更新后名称",
            "更新后描述"
        );
        // 手动添加智能体来模拟更新
        updatedSwarm.addAgent("agent-001", "developer");

        Mono<Boolean> updateMono = swarmService.updateSwarm(updatedSwarm);

        StepVerifier.create(updateMono)
                .expectNext(true)
                .verifyComplete();

        // 验证更新后的群组
        Mono<Swarm> getMono = swarmService.getSwarm(swarmId);

        StepVerifier.create(getMono)
                .assertNext(swarm -> {
                    assertNotNull(swarm, "群组不应为空");
                    assertEquals("更新后名称", swarm.getName(), "名称应该已更新");
                    assertEquals("更新后描述", swarm.getDescription(), "描述应该已更新");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("删除智能体群组 - 基本流程")
    void testDeleteSwarm() {
        String swarmId = "test-swarm-delete";
        String name = "待删除群组";
        String description = "测试删除";
        String workspaceId = "workspace-delete";
        String createdBy = "user-delete";

        // 先创建群组
        swarmService.createSwarm(swarmId, name, description, workspaceId, createdBy)
                .block(Duration.ofSeconds(5));

        // 删除群组
        Mono<Boolean> deleteMono = swarmService.deleteSwarm(swarmId);

        StepVerifier.create(deleteMono)
                .expectNext(true)
                .verifyComplete();

        // 验证群组已删除
        Mono<Swarm> getMono = swarmService.getSwarm(swarmId);

        StepVerifier.create(getMono)
                .verifyComplete(); // 应该不发出任何元素
    }

    @Test
    @DisplayName("工作流状态查询 - 基本流程")
    void testGetWorkflowStatus() {
        // 注意：这个测试需要工作流已经存在
        // 这里只是验证方法调用不会出错
        String workflowId = "non-existent-workflow";

        Mono<Workflow> getMono = swarmService.getWorkflowStatus(workflowId);

        StepVerifier.create(getMono)
                .verifyComplete(); // 应该不发出任何元素（工作流不存在）
    }

    @Test
    @DisplayName("工作流推进 - 基本流程")
    void testAdvanceWorkflow() {
        // 注意：这个测试需要工作流已经存在
        // 这里只是验证方法调用不会出错
        String workflowId = "non-existent-workflow";
        List<Deliverable> deliverables = Arrays.asList(
            new Deliverable("phase-1", "交付物 1", "描述 1", Deliverable.DeliverableType.DOCUMENT)
        );

        Mono<PhaseTransition> advanceMono = swarmService.advanceWorkflow(workflowId, deliverables);

        StepVerifier.create(advanceMono)
                .verifyComplete(); // 应该不发出任何元素（工作流不存在）
    }
}
