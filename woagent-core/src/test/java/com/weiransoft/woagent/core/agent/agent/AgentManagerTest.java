package com.weiransoft.woagent.core.agent.agent;

import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.agent.AgentStatus;
import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AgentManager 单元测试")
class AgentManagerTest {

    private AgentManager agentManager;
    private StubAgent mockAgent;

    private static final String AGENT_ID = "test-agent-1";

    @BeforeEach
    void setUp() {
        agentManager = new AgentManager();
        mockAgent = new StubAgent(AGENT_ID, "Test Agent");
    }

    @Test
    @DisplayName("注册智能体 - 成功")
    void testRegisterAgent_Success() {
        StepVerifier.create(agentManager.registerAgent(mockAgent))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(agentManager.exists(AGENT_ID))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("获取智能体 - 存在")
    void testGetAgent_Exists() {
        agentManager.registerAgent(mockAgent).block();

        StepVerifier.create(agentManager.getAgent(AGENT_ID))
                .expectNext(mockAgent)
                .verifyComplete();
    }

    @Test
    @DisplayName("获取智能体 - 不存在")
    void testGetAgent_NotExists() {
        StepVerifier.create(agentManager.getAgent("non-existent"))
                .verifyComplete();
    }

    @Test
    @DisplayName("注销智能体 - 成功")
    void testUnregisterAgent_Success() {
        agentManager.registerAgent(mockAgent).block();

        StepVerifier.create(agentManager.unregisterAgent(AGENT_ID))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(agentManager.exists(AGENT_ID))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    @DisplayName("获取所有智能体")
    void testGetAllAgents() {
        agentManager.registerAgent(mockAgent).block();

        StepVerifier.create(agentManager.getAllAgents())
                .assertNext(agents -> {
                    assertEquals(1, agents.size());
                    assertTrue(agents.containsKey(AGENT_ID));
                    assertEquals(mockAgent, agents.get(AGENT_ID));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("启动智能体 - 成功")
    void testStartAgent_Success() {
        agentManager.registerAgent(mockAgent).block();

        StepVerifier.create(agentManager.startAgent(AGENT_ID))
                .expectNext(true)
                .verifyComplete();
        
        assertTrue(mockAgent.isStarted());
    }

    @Test
    @DisplayName("启动智能体 - 智能体不存在")
    void testStartAgent_AgentNotFound() {
        StepVerifier.create(agentManager.startAgent("non-existent"))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    @DisplayName("停止智能体 - 成功")
    void testStopAgent_Success() {
        agentManager.registerAgent(mockAgent).block();

        StepVerifier.create(agentManager.stopAgent(AGENT_ID))
                .expectNext(true)
                .verifyComplete();
        
        assertTrue(mockAgent.isStopped());
    }

    @Test
    @DisplayName("重启智能体 - 成功")
    void testRestartAgent_Success() {
        agentManager.registerAgent(mockAgent).block();

        StepVerifier.create(agentManager.restartAgent(AGENT_ID))
                .expectNext(true)
                .verifyComplete();
        
        assertTrue(mockAgent.isStopped());
        assertTrue(mockAgent.isStarted());
    }

    // Stub Agent implementation
    static class StubAgent implements Agent {
        private final String id;
        private final String name;
        private boolean started = false;
        private boolean stopped = false;

        public StubAgent(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public boolean isStarted() {
            return started;
        }

        public boolean isStopped() {
            return stopped;
        }

        @Override
        public String getAgentId() {
            return id;
        }

        @Override
        public String getAgentName() {
            return name;
        }

        @Override
        public String getAgentType() {
            return "STUB";
        }

        @Override
        public Mono<Boolean> initialize(Map<String, Object> config) {
            return Mono.just(true);
        }

        @Override
        public Mono<Boolean> start() {
            this.started = true;
            return Mono.just(true);
        }

        @Override
        public Mono<Boolean> stop() {
            this.stopped = true;
            return Mono.just(true);
        }

        @Override
        public Mono<AgentResponse> execute(AgentTask task, Map<String, Object> config) {
            return Mono.empty();
        }

        @Override
        public Mono<AgentStatus> getStatus() {
            return Mono.empty();
        }

        @Override
        public Mono<Boolean> updateConfig(Map<String, Object> config) {
            return Mono.just(true);
        }

        @Override
        public Mono<Map<String, Object>> getConfig() {
            return Mono.empty();
        }
    }
}
