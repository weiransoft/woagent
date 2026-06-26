package com.weiransoft.woagent.business.agent;

import com.weiransoft.woagent.business.MinimalTestConfig;
import com.weiransoft.woagent.core.agent.AgentTask;
import com.weiransoft.woagent.core.llm.LLMService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SmartAgent 集成测试（最小化版本）
 *
 * 测试策略：
 * 1. 使用最小化配置，不加载完整 Spring 容器
 * 2. 手动创建 SmartAgent 实例和必要的依赖
 * 3. 使用简化的 LLMService（不调用外部 API）
 * 4. 测试核心功能流程
 */
@SpringBootTest(classes = MinimalTestConfig.class)
@ActiveProfiles("test")
@DisplayName("SmartAgent 集成测试")
class SmartAgentIntegrationTest {

    @Autowired(required = false)
    private LLMService llmService;

    private SmartAgent smartAgent;

    @BeforeEach
    void setUp() {
        /**
         * 使用 Builder 模式创建 SmartAgent 实例
         * 必填参数：agentId, agentName, agentType
         * 所有依赖均为 null，测试最小化集成场景
         */
        smartAgent = new SmartAgent.Builder("test-agent-001", "TestAgent", "test")
            .systemPrompt("你是一个测试智能体，用于验证核心功能")
            .tools(new String[]{"web_search", "file_operation"})
            .skillExecutor(null)
            .toolExecutor(null)
            .swarmService(null)
            .taskListManager(null)
            .agentLoopFactory(null)
            .llmServiceManager(null)
            .intentManager(null)
            .build();

        // 初始化智能体
        smartAgent.initialize(new HashMap<>()).block(Duration.ofSeconds(5));
        smartAgent.start().block(Duration.ofSeconds(5));
    }

    @Test
    @DisplayName("测试智能体初始化")
    void testAgentInitialization() {
        assertNotNull(smartAgent);
        assertEquals("test-agent-001", smartAgent.getAgentId());
        assertEquals("TestAgent", smartAgent.getAgentName());
        assertEquals("test", smartAgent.getAgentType());
    }

    @Test
    @DisplayName("测试智能体状态管理")
    void testAgentStatusManagement() {
        // 测试获取状态
        StepVerifier.create(smartAgent.getStatus())
            .assertNext(status -> {
                assertNotNull(status);
                assertEquals("test-agent-001", status.getAgentId());
                assertNotNull(status.getStatus());
            })
            .verifyComplete();

        // 测试停止
        StepVerifier.create(smartAgent.stop())
            .assertNext(result -> assertTrue(result))
            .verifyComplete();

        // 测试重新启动
        StepVerifier.create(smartAgent.start())
            .assertNext(result -> assertTrue(result))
            .verifyComplete();
    }

    @Test
    @DisplayName("测试智能体配置管理")
    void testAgentConfigManagement() {
        // 测试获取配置
        StepVerifier.create(smartAgent.getConfig())
            .assertNext(config -> {
                assertNotNull(config);
                assertEquals("test-agent-001", config.get("agentId"));
                assertEquals("TestAgent", config.get("agentName"));
                assertEquals("test", config.get("agentType"));
            })
            .verifyComplete();

        // 测试更新配置
        Map<String, Object> newConfig = new HashMap<>();
        newConfig.put("swarmId", "test-swarm-001");

        StepVerifier.create(smartAgent.updateConfig(newConfig))
            .assertNext(result -> assertTrue(result))
            .verifyComplete();

        // 验证配置已更新
        assertEquals("test-swarm-001", smartAgent.getSwarmId());
    }

    @Test
    @DisplayName("测试简单任务执行")
    void testSimpleTaskExecution() {
        // 准备测试任务
        AgentTask task = new AgentTask();
        task.setTaskId("task-001");
        task.setTaskDescription("测试任务：返回一个简单的响应");

        Map<String, Object> config = new HashMap<>();

        // 执行任务
        StepVerifier.create(smartAgent.execute(task, config))
            .assertNext(response -> {
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertNotNull(response.getResponseData());
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试 LLMService 可用性")
    void testLLMServiceAvailability() {
        if (llmService != null) {
            StepVerifier.create(llmService.isAvailable())
                .assertNext(available -> assertTrue(available))
                .verifyComplete();

            StepVerifier.create(llmService.chat("测试消息"))
                .assertNext(response -> {
                    assertNotNull(response);
                    assertTrue(response.success());
                    assertNotNull(response.content());
                })
                .verifyComplete();
        }
    }
}
