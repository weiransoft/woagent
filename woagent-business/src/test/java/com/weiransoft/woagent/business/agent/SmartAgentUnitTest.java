package com.weiransoft.woagent.business.agent;

import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SmartAgent 单元测试（不依赖 Spring 容器）
 *
 * 测试策略：
 * 1. 纯 JUnit 测试，不使用 @SpringBootTest
 * 2. 手动创建 SmartAgent 实例，所有依赖为 null
 * 3. 测试核心功能：初始化、状态管理、配置管理、任务执行
 */
@DisplayName("SmartAgent 单元测试")
class SmartAgentUnitTest {

    private SmartAgent smartAgent;

    @BeforeEach
    void setUp() {
        /**
         * 使用 Builder 模式创建 SmartAgent 实例
         * 必填参数：agentId, agentName, agentType
         * 所有依赖均为 null，测试最小化场景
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
    @DisplayName("测试智能体启动和停止")
    void testAgentStartStop() {
        // 测试初始化
        StepVerifier.create(smartAgent.initialize(new HashMap<>()))
            .assertNext(result -> assertTrue(result))
            .verifyComplete();

        // 测试启动
        StepVerifier.create(smartAgent.start())
            .assertNext(result -> assertTrue(result))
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
    @DisplayName("测试智能体状态管理")
    void testAgentStatusManagement() {
        // 初始化并启动
        smartAgent.initialize(new HashMap<>()).block(Duration.ofSeconds(5));
        smartAgent.start().block(Duration.ofSeconds(5));

        // 测试获取状态
        StepVerifier.create(smartAgent.getStatus())
            .assertNext(status -> {
                assertNotNull(status);
                assertEquals("test-agent-001", status.getAgentId());
                assertNotNull(status.getStatus());
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试智能体配置管理")
    void testAgentConfigManagement() {
        // 初始化
        smartAgent.initialize(new HashMap<>()).block(Duration.ofSeconds(5));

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
        // 初始化并启动
        smartAgent.initialize(new HashMap<>()).block(Duration.ofSeconds(5));
        smartAgent.start().block(Duration.ofSeconds(5));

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
                assertEquals("task-001", response.getTaskId());
                assertEquals("test-agent-001", response.getAgentId());
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试带 swarmId 的任务执行")
    void testTaskExecutionWithSwarmId() {
        // 初始化并启动
        smartAgent.initialize(new HashMap<>()).block(Duration.ofSeconds(5));
        smartAgent.start().block(Duration.ofSeconds(5));

        // 准备测试任务
        AgentTask task = new AgentTask();
        task.setTaskId("task-002");
        task.setTaskDescription("测试任务：在团队中执行");

        Map<String, Object> config = new HashMap<>();
        config.put("swarmId", "test-swarm-002");

        // 执行任务
        StepVerifier.create(smartAgent.execute(task, config))
            .assertNext(response -> {
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertEquals("task-002", response.getTaskId());

                // 验证 swarmId 已设置
                assertEquals("test-swarm-002", smartAgent.getSwarmId());
            })
            .verifyComplete();
    }

    @Test
    @DisplayName("测试多次任务执行")
    void testMultipleTaskExecutions() {
        // 初始化并启动
        smartAgent.initialize(new HashMap<>()).block(Duration.ofSeconds(5));
        smartAgent.start().block(Duration.ofSeconds(5));

        // 执行多个任务
        for (int i = 1; i <= 3; i++) {
            final int taskNum = i;
            AgentTask task = new AgentTask();
            task.setTaskId("task-" + taskNum);
            task.setTaskDescription("测试任务 " + taskNum);

            StepVerifier.create(smartAgent.execute(task, new HashMap<>()))
                .assertNext(response -> {
                    assertNotNull(response);
                    assertTrue(response.isSuccess());
                    assertEquals("task-" + taskNum, response.getTaskId());
                })
                .verifyComplete();
        }
    }
}
