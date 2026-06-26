package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.agent.AgentTask;
import com.weiransoft.woagent.core.service.AgentService;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 智能体控制器 API 接口测试
 * 验证智能体相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 获取所有智能体
 * - 获取单个智能体（正常流程）
 * 智能体不存在）
 * - 执行智能体任务（正常流程）
 * 智能体不存在）
 * - 启动/停止/重启智能体（正常流程和异常流程）
 * 
 * @author woagent
 */
@WebFluxTest(AgentController.class)
@DisplayName("智能体 Controller API 测试")
class AgentControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private AgentService agentService;

    @MockBean
    private AgentManager agentManager;

    private Agent mockAgent;

    /**
     * 初始化 Mock 设置
     * 配置 AgentService 和 AgentManager 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // 创建 Mock Agent 实例
        mockAgent = mock(Agent.class);
        when(mockAgent.getAgentId()).thenReturn("agent-001");
        when(mockAgent.getAgentName()).thenReturn("测试智能体");
        when(mockAgent.getAgentType()).thenReturn("general");
        when(mockAgent.getConfig()).thenReturn(Mono.just(Map.of()));

        // 模拟 Agent 执行任务
        AgentResponse mockResponse = new AgentResponse("resp-001", "task-001", "agent-001", true);
        when(mockAgent.execute(any(AgentTask.class), anyMap())).thenReturn(Mono.just(mockResponse));

        // 模拟 Agent 生命周期
        when(mockAgent.start()).thenReturn(Mono.just(true));
        when(mockAgent.stop()).thenReturn(Mono.just(true));
    }

    /**
     * 获取所有智能体 - 正常返回200
     */
    @Test
    @DisplayName("获取所有智能体 - 正常返回200")
    void getAllAgents_shouldReturnOk() {
        Map<String, com.weiransoft.woagent.core.entity.Agent> agentsMap = new HashMap<>();
        when(agentService.getAllAgentsReactive()).thenReturn(Mono.just(agentsMap));

        webTestClient.get()
                .uri("/api/agents")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取单个智能体 - 正常流程返回200
     */
    @Test
    @DisplayName("获取单个智能体 - 存在的智能体返回200")
    void getAgent_shouldReturnOk() {
        com.weiransoft.woagent.core.entity.Agent entityAgent = new com.weiransoft.woagent.core.entity.Agent();
        when(agentService.getAgentReactive("agent-001")).thenReturn(Mono.just(entityAgent));

        webTestClient.get()
                .uri("/api/agents/agent-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取单个智能体 - 不存在的智能体返回错误信息
     */
    @Test
    @DisplayName("获取单个智能体 - 不存在的智能体返回错误信息")
    void getAgent_notFound_shouldReturnError() {
        when(agentService.getAgentReactive("non-existent")).thenReturn(Mono.empty());

        webTestClient.get()
                .uri("/api/agents/non-existent")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 执行智能体任务 - 正常流程返回200
     */
    @Test
    @DisplayName("执行智能体任务 - 正常执行返回200")
    void executeAgent_shouldReturnOk() {
        when(agentManager.getAgent("agent-001")).thenReturn(Mono.just(mockAgent));

        webTestClient.post()
                .uri("/api/agents/agent-001/execute")
                .bodyValue(new AgentTask("task-001", "analysis", "分析任务"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 执行智能体任务 - 不存在的智能体返回错误
     */
    @Test
    @DisplayName("执行智能体任务 - 不存在的智能体返回错误")
    void executeAgent_notFound_shouldReturnError() {
        when(agentManager.getAgent("non-existent")).thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/agents/non-existent/execute")
                .bodyValue(new AgentTask("task-001", "analysis", "分析任务"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 启动智能体 - 正常流程返回200
     */
    @Test
    @DisplayName("启动智能体 - 正常启动返回200")
    void startAgent_shouldReturnOk() {
        when(agentManager.startAgent("agent-001")).thenReturn(Mono.just(true));

        webTestClient.post()
                .uri("/api/agents/agent-001/start")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 启动智能体 - 不存在的智能体返回错误
     */
    @Test
    @DisplayName("启动智能体 - 不存在的智能体返回错误")
    void startAgent_notFound_shouldReturnError() {
        when(agentManager.startAgent("non-existent")).thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/agents/non-existent/start")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 停止智能体 - 正常流程返回200
     */
    @Test
    @DisplayName("停止智能体 - 正常停止返回200")
    void stopAgent_shouldReturnOk() {
        when(agentManager.stopAgent("agent-001")).thenReturn(Mono.just(true));

        webTestClient.post()
                .uri("/api/agents/agent-001/stop")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 停止智能体 - 不存在的智能体返回错误
     */
    @Test
    @DisplayName("停止智能体 - 不存在的智能体返回错误")
    void stopAgent_notFound_shouldReturnError() {
        when(agentManager.stopAgent("non-existent")).thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/agents/non-existent/stop")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 重启智能体 - 正常流程返回200
     */
    @Test
    @DisplayName("重启智能体 - 正常重启返回200")
    void restartAgent_shouldReturnOk() {
        when(agentManager.restartAgent("agent-001")).thenReturn(Mono.just(true));

        webTestClient.post()
                .uri("/api/agents/agent-001/restart")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 重启智能体 - 不存在的智能体返回错误
     */
    @Test
    @DisplayName("重启智能体 - 不存在的智能体返回错误")
    void restartAgent_notFound_shouldReturnError() {
        when(agentManager.restartAgent("non-existent")).thenReturn(Mono.empty());

        webTestClient.post()
                .uri("/api/agents/non-existent/restart")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }
}