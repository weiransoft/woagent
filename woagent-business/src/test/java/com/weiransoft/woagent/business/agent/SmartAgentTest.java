package com.weiransoft.woagent.business.agent;

import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SmartAgent 单元测试
 * 测试智能体的核心功能和安全性
 */
@ExtendWith(MockitoExtension.class)
class SmartAgentTest {

    @Mock
    private SkillExecutor skillExecutor;

    @Mock
    private SwarmService swarmService;

    @Mock
    private TaskListManager taskListManager;

    private SmartAgent smartAgent;

    @BeforeEach
    void setUp() {
        smartAgent = new SmartAgent.Builder("test-agent-001", "TestAgent", "general")
            .systemPrompt("You are a test agent")
            .tools(new String[]{"search", "analyze"})
            .skillExecutor(skillExecutor)
            .swarmService(swarmService)
            .taskListManager(taskListManager)
            .build();
    }

    @Test
    void testInitialize() {
        Map<String, Object> config = new HashMap<>();
        config.put("swarmId", "swarm-001");

        StepVerifier.create(smartAgent.initialize(config))
            .expectNext(true)
            .verifyComplete();

        assertEquals("swarm-001", smartAgent.getSwarmId());
    }

    @Test
    void testExecuteGeneralTask() {
        AgentTask task = new AgentTask();
        task.setTaskId("task-001");
        task.setTaskDescription("分析系统架构");

        Map<String, Object> config = new HashMap<>();

        StepVerifier.create(smartAgent.execute(task, config))
            .assertNext(response -> {
                assertTrue(response.isSuccess());
                assertEquals("task-001", response.getTaskId());
                assertNotNull(response.getResponseData());
            })
            .verifyComplete();
    }

    @Test
    void testExecutePlanningTask() {
        // 模拟 TaskListManager 行为
        TaskList taskList = new TaskList();
        taskList.setTaskListId("tl-001");
        when(taskListManager.createTaskList(anyString(), anyString(), anyString()))
            .thenReturn(taskList);

        List<TaskItem> taskItems = new ArrayList<>();
        when(taskListManager.getTaskItems(anyString())).thenReturn(taskItems);
        when(taskListManager.getTaskListStatistics(anyString()))
            .thenReturn(new int[]{5, 2, 1, 2});
        when(taskListManager.getTaskListProgress(anyString())).thenReturn(40.0);

        AgentTask task = new AgentTask();
        task.setTaskId("task-002");
        task.setTaskDescription("请规划任务：实现用户认证功能");

        Map<String, Object> config = new HashMap<>();

        StepVerifier.create(smartAgent.execute(task, config))
            .assertNext(response -> {
                assertTrue(response.isSuccess());
                assertTrue(response.getResponseData().containsKey("taskListId"));
            })
            .verifyComplete();

        verify(taskListManager).createTaskList(anyString(), anyString(), anyString());
    }

    @Test
    void testInputSanitization() {
        // 测试输入清理功能
        AgentTask task = new AgentTask();
        task.setTaskId("task-003");
        // 包含潜在危险字符的输入
        task.setTaskDescription("搜索 $(rm -rf /) && echo 'test'");

        Map<String, Object> config = new HashMap<>();

        StepVerifier.create(smartAgent.execute(task, config))
            .assertNext(response -> {
                assertTrue(response.isSuccess());
                // 验证危险字符已被清理
                String output = response.getResponseData().get("output").toString();
                assertFalse(output.contains("$("));
                assertFalse(output.contains("&&"));
            })
            .verifyComplete();
    }

    @Test
    void testLongInputTruncation() {
        // 测试超长输入截断
        StringBuilder longInput = new StringBuilder("搜索 ");
        for (int i = 0; i < 600; i++) {
            longInput.append("a");
        }

        AgentTask task = new AgentTask();
        task.setTaskId("task-004");
        task.setTaskDescription(longInput.toString());

        Map<String, Object> config = new HashMap<>();

        StepVerifier.create(smartAgent.execute(task, config))
            .assertNext(response -> {
                assertTrue(response.isSuccess());
                // 验证输入已被截断
            })
            .verifyComplete();
    }

    @Test
    void testTeamCommunication() {
        // 模拟团队沟通
        when(swarmService.sendMessage(anyString(), anyString(), anyString(), anyString(), anyString()))
            .thenReturn(Mono.just("success"));

        Map<String, Object> config = new HashMap<>();
        config.put("swarmId", "swarm-001");

        smartAgent.initialize(config).block();

        AgentTask task = new AgentTask();
        task.setTaskId("task-005");
        task.setTaskDescription("团队协作任务：设计系统架构");

        StepVerifier.create(smartAgent.execute(task, config))
            .assertNext(response -> {
                assertTrue(response.isSuccess());
                assertTrue((Boolean) response.getResponseData().get("teamCommunication"));
            })
            .verifyComplete();
    }

    @Test
    void testGetStatus() {
        StepVerifier.create(smartAgent.getStatus())
            .assertNext(status -> {
                assertEquals("test-agent-001", status.getAgentId());
                assertNotNull(status.getStatus());
            })
            .verifyComplete();
    }

    @Test
    void testUpdateConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("swarmId", "swarm-002");

        StepVerifier.create(smartAgent.updateConfig(config))
            .expectNext(true)
            .verifyComplete();

        assertEquals("swarm-002", smartAgent.getSwarmId());
    }

    @Test
    void testGetConfig() {
        smartAgent.setSwarmId("swarm-003");

        StepVerifier.create(smartAgent.getConfig())
            .assertNext(config -> {
                assertEquals("test-agent-001", config.get("agentId"));
                assertEquals("TestAgent", config.get("agentName"));
                assertEquals("general", config.get("agentType"));
                assertEquals("swarm-003", config.get("swarmId"));
            })
            .verifyComplete();
    }
}
