package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.swarm.ChatMessage;
import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.consensus.VotingConsensus;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.swarm.workflow.Workflow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 智能体群组控制器 API 接口测试
 * 验证 Swarm 相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 群组 CRUD 操作
 * - 智能体加入/离开群组
 * - 群组通信（发送消息、获取聊天历史）
 * - 共识决策（发起投票、投票、获取投票结果）
 * - 子代理管理（生成、获取状态、列表、终止）
 * - 工作流状态查询
 * 
 * @author woagent
 */
@WebFluxTest(SwarmController.class)
@DisplayName("智能体群组 Controller API 测试")
class SwarmControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private SwarmService swarmService;

    private Swarm mockSwarm;
    private SubagentRun mockSubagentRun;
    private VotingConsensus.VotingSession mockVotingSession;

    /**
     * 初始化 Mock 设置
     * 配置 SwarmService 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // 创建 Mock Swarm 实例
        mockSwarm = new Swarm("swarm-001", "测试群组", "测试群组描述");
        mockSwarm.addAgent("agent-001", "coordinator");

        // 创建 Mock SubagentRun 实例
        mockSubagentRun = mock(SubagentRun.class);
        when(mockSubagentRun.getRunId()).thenReturn("run-001");
        when(mockSubagentRun.getAgentName()).thenReturn("子代理1");
        when(mockSubagentRun.getTask()).thenReturn("测试任务");
        when(mockSubagentRun.getStatus()).thenReturn(SubagentRun.RunStatus.COMPLETED);
        when(mockSubagentRun.getOutput()).thenReturn("任务执行完成");
        when(mockSubagentRun.getError()).thenReturn(null);

        // 创建 Mock VotingSession 实例
        mockVotingSession = mock(VotingConsensus.VotingSession.class);
        when(mockVotingSession.getSessionId()).thenReturn("vote-001");
        when(mockVotingSession.getTopic()).thenReturn("测试投票");
        when(mockVotingSession.getStatus()).thenReturn(VotingConsensus.VoteStatus.PASSED);
        when(mockVotingSession.getVoteCount()).thenReturn(5);
        when(mockVotingSession.getVoterCount()).thenReturn(5);
        when(mockVotingSession.getParticipationRate()).thenReturn(1.0);
    }

    // ==================== 群组管理测试 ====================

    /**
     * 获取所有群组 - 正常返回200
     */
    @Test
    @DisplayName("获取所有群组 - 正常返回200")
    void getAllSwarms_shouldReturnOk() {
        when(swarmService.getAllSwarms()).thenReturn(Flux.just(mockSwarm));

        webTestClient.get()
                .uri("/api/swarms")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取群组详情 - 正常流程返回200
     */
    @Test
    @DisplayName("获取群组详情 - 存在的群组返回200")
    void getSwarm_shouldReturnOk() {
        when(swarmService.getSwarm("swarm-001")).thenReturn(Mono.just(mockSwarm));

        webTestClient.get()
                .uri("/api/swarms/swarm-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取群组详情 - 不存在的群组返回错误
     */
    @Test
    @DisplayName("获取群组详情 - 不存在的群组返回错误")
    void getSwarm_notFound_shouldReturnError() {
        when(swarmService.getSwarm("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/swarms/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 创建群组 - 正常返回200
     */
    @Test
    @DisplayName("创建群组 - 正常创建返回200")
    void createSwarm_shouldReturnOk() {
        when(swarmService.createSwarm(
                anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(Mono.just(mockSwarm));

        Map<String, String> request = new HashMap<>();
        request.put("id", "swarm-001");
        request.put("name", "测试群组");
        request.put("description", "测试群组描述");
        request.put("workspaceId", "workspace-001");
        request.put("createdBy", "admin");

        webTestClient.post()
                .uri("/api/swarms")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 更新群组 - 正常流程返回200
     */
    @Test
    @DisplayName("更新群组 - 存在的群组更新返回200")
    void updateSwarm_shouldReturnOk() {
        when(swarmService.getSwarm("swarm-001")).thenReturn(Mono.just(mockSwarm));
        when(swarmService.updateSwarm(any(Swarm.class))).thenReturn(Mono.just(true));

        Map<String, String> request = new HashMap<>();
        request.put("name", "更新后的群组");
        request.put("description", "更新后的描述");

        webTestClient.put()
                .uri("/api/swarms/swarm-001")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 更新群组 - 不存在的群组返回错误
     */
    @Test
    @DisplayName("更新群组 - 不存在的群组返回错误")
    void updateSwarm_notFound_shouldReturnError() {
        when(swarmService.getSwarm("non-existent")).thenReturn(Mono.empty());

        Map<String, String> request = new HashMap<>();
        request.put("name", "更新后的群组");

        webTestClient.put()
                .uri("/api/swarms/non-existent")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 删除群组 - 正常返回200
     */
    @Test
    @DisplayName("删除群组 - 正常删除返回200")
    void deleteSwarm_shouldReturnOk() {
        when(swarmService.deleteSwarm("swarm-001")).thenReturn(Mono.just(true));

        webTestClient.delete()
                .uri("/api/swarms/swarm-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    // ==================== 智能体管理测试 ====================

    /**
     * 添加智能体到群组 - 正常返回200
     */
    @Test
    @DisplayName("添加智能体到群组 - 正常添加返回200")
    void addAgentToSwarm_shouldReturnOk() {
        when(swarmService.addAgentToSwarm("swarm-001", "agent-002", "developer"))
                .thenReturn(Mono.just(true));

        Map<String, String> request = new HashMap<>();
        request.put("agentId", "agent-002");
        request.put("role", "developer");

        webTestClient.post()
                .uri("/api/swarms/swarm-001/agents")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 从群组移除智能体 - 正常返回200
     */
    @Test
    @DisplayName("从群组移除智能体 - 正常移除返回200")
    void removeAgentFromSwarm_shouldReturnOk() {
        when(swarmService.removeAgentFromSwarm("swarm-001", "agent-002"))
                .thenReturn(Mono.just(true));

        webTestClient.delete()
                .uri("/api/swarms/swarm-001/agents/agent-002")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取群组智能体列表 - 正常返回200
     */
    @Test
    @DisplayName("获取群组智能体列表 - 正常返回200")
    void getSwarmAgents_shouldReturnOk() {
        Map<String, String> agents = new HashMap<>();
        agents.put("agent-001", "coordinator");
        when(swarmService.getSwarmAgents("swarm-001")).thenReturn(Mono.just(agents));

        webTestClient.get()
                .uri("/api/swarms/swarm-001/agents")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    // ==================== 通信测试 ====================

    /**
     * 发送群组消息 - 正常返回200
     */
    @Test
    @DisplayName("发送群组消息 - 正常发送返回200")
    void sendMessage_shouldReturnOk() {
        when(swarmService.sendMessage(
                eq("swarm-001"), eq("agent-001"), eq("智能体1"), eq("你好"), eq("coordinator")))
                .thenReturn(Mono.just("msg-001"));

        Map<String, String> request = new HashMap<>();
        request.put("senderId", "agent-001");
        request.put("senderName", "智能体1");
        request.put("content", "你好");
        request.put("agentRole", "coordinator");

        webTestClient.post()
                .uri("/api/swarms/swarm-001/messages")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取聊天历史 - 正常返回200
     */
    @Test
    @DisplayName("获取聊天历史 - 正常返回200")
    void getChatHistory_shouldReturnOk() {
        ChatMessage mockMessage = ChatMessage.create("agent-001", "智能体1", "你好", "coordinator");
        when(swarmService.getChatHistory("swarm-001")).thenReturn(Mono.just(List.of(mockMessage)));

        webTestClient.get()
                .uri("/api/swarms/swarm-001/messages")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    // ==================== 共识决策测试 ====================

    /**
     * 发起投票 - 正常返回200
     */
    @Test
    @DisplayName("发起投票 - 正常发起返回200")
    void proposeVote_shouldReturnOk() {
        when(swarmService.proposeVote(
                anyString(), anyString(), anyString(), anyList(), any(), anyLong()))
                .thenReturn(Mono.just(mockVotingSession));

        Map<String, Object> request = new HashMap<>();
        request.put("topic", "测试投票");
        request.put("description", "投票描述");
        request.put("options", List.of("选项A", "选项B"));
        request.put("strategy", "MAJORITY");
        request.put("timeoutSeconds", 60);

        webTestClient.post()
                .uri("/api/swarms/swarm-001/votes")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 投票 - 正常返回200
     */
    @Test
    @DisplayName("投票 - 正常投票返回200")
    void castVote_shouldReturnOk() {
        when(swarmService.castVote(
                eq("vote-001"), eq("agent-001"), eq("选项A"), anyString(), anyDouble()))
                .thenReturn(Mono.just(true));

        Map<String, Object> request = new HashMap<>();
        request.put("agentId", "agent-001");
        request.put("candidate", "选项A");
        request.put("reason", "这是最好的选择");

        webTestClient.post()
                .uri("/api/swarms/votes/vote-001")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取投票结果 - 正常流程返回200
     */
    @Test
    @DisplayName("获取投票结果 - 存在的投票会话返回200")
    void getVoteResult_shouldReturnOk() {
        when(swarmService.getVoteResult("vote-001")).thenReturn(Mono.just(mockVotingSession));

        webTestClient.get()
                .uri("/api/swarms/votes/vote-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取投票结果 - 不存在的会话返回错误
     */
    @Test
    @DisplayName("获取投票结果 - 不存在的投票会话返回错误")
    void getVoteResult_notFound_shouldReturnError() {
        when(swarmService.getVoteResult("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/swarms/votes/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    // ==================== 子代理管理测试 ====================

    /**
     * 生成子代理 - 正常返回200
     */
    @Test
    @DisplayName("生成子代理 - 正常生成返回200")
    void spawnSubagent_shouldReturnOk() {
        when(swarmService.spawnSubagent("子代理1", "测试任务", null))
                .thenReturn(Mono.just("run-001"));

        Map<String, String> request = new HashMap<>();
        request.put("agentName", "子代理1");
        request.put("task", "测试任务");

        webTestClient.post()
                .uri("/api/swarms/subagents")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取子代理运行状态 - 正常流程返回200
     */
    @Test
    @DisplayName("获取子代理运行状态 - 存在的运行返回200")
    void getSubagentRun_shouldReturnOk() {
        when(swarmService.getSubagentRun("run-001")).thenReturn(Mono.just(mockSubagentRun));

        webTestClient.get()
                .uri("/api/swarms/subagents/run-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取子代理运行状态 - 不存在的运行返回错误
     */
    @Test
    @DisplayName("获取子代理运行状态 - 不存在的运行返回错误")
    void getSubagentRun_notFound_shouldReturnError() {
        when(swarmService.getSubagentRun("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/swarms/subagents/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 列出所有子代理运行 - 正常返回200
     */
    @Test
    @DisplayName("列出所有子代理运行 - 正常返回200")
    void listSubagentRuns_shouldReturnOk() {
        when(swarmService.listSubagentRuns()).thenReturn(Flux.just(mockSubagentRun));

        webTestClient.get()
                .uri("/api/swarms/subagents")
                .exchange()
                .expectStatus().isOk();
    }

    /**
     * 终止子代理 - 正常返回200
     */
    @Test
    @DisplayName("终止子代理 - 正常终止返回200")
    void killSubagent_shouldReturnOk() {
        when(swarmService.killSubagent("run-001")).thenReturn(Mono.just(true));

        webTestClient.delete()
                .uri("/api/swarms/subagents/run-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    // ==================== 工作流测试 ====================

    /**
     * 获取工作流状态 - 正常流程返回200
     */
    @Test
    @DisplayName("获取工作流状态 - 存在的工作流返回200")
    void getWorkflowStatus_shouldReturnOk() {
        Workflow mockWorkflow = mock(Workflow.class);
        when(mockWorkflow.getWorkflowId()).thenReturn("wf-001");
        when(mockWorkflow.getName()).thenReturn("测试工作流");
        when(mockWorkflow.getStatus()).thenReturn(Workflow.WorkflowStatus.RUNNING);
        when(mockWorkflow.getProgress()).thenReturn(0.5);
        when(swarmService.getWorkflowStatus("wf-001")).thenReturn(Mono.just(mockWorkflow));

        webTestClient.get()
                .uri("/api/swarms/workflows/wf-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取工作流状态 - 不存在的工作流返回错误
     */
    @Test
    @DisplayName("获取工作流状态 - 不存在的工作流返回错误")
    void getWorkflowStatus_notFound_shouldReturnError() {
        when(swarmService.getWorkflowStatus("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/swarms/workflows/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }
}