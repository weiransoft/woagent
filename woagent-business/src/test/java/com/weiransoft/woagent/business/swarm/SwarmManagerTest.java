package com.weiransoft.woagent.business.swarm;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SwarmManager 单元测试
 * 测试智能体群组管理器的核心功能
 * 
 * 测试覆盖：
 * - SWARM-001: 创建群组
 * - SWARM-002: 获取群组
 * - SWARM-003: 删除群组
 * - SWARM-004: 更新群组
 * - SWARM-005: 添加/移除智能体
 * - SWARM-006: 生成子代理
 * - SWARM-007: 管理子代理运行
 * - SWARM-008: 任务优先级管理（待实现）
 * - SWARM-009: 调整任务方向
 * - SWARM-010: 共识机制测试（待实现）
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("SwarmManager 单元测试")
public class SwarmManagerTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SwarmManager swarmManager;

    private static final String TEST_SWARM_ID = "test-swarm-1";
    private static final String TEST_SWARM_NAME = "测试群组";
    private static final String TEST_SWARM_DESCRIPTION = "用于测试群组管理功能";

    @BeforeAll
    public void setUpClass() {
        swarmManager.removeSwarm(TEST_SWARM_ID).block();
        cleanupAllRuns();
    }

    @AfterAll
    public void tearDownClass() {
        swarmManager.removeSwarm(TEST_SWARM_ID).block();
        cleanupAllRuns();
    }

    private void cleanupAllRuns() {
        swarmManager.list().collectList().block().forEach(run -> 
            swarmManager.kill(run.getRunId()).block()
        );
    }

    @BeforeEach
    public void setUp() {
        logger.info("开始执行测试方法");
    }

    @AfterEach
    public void tearDown() {
        logger.info("测试方法执行完成");
    }

    @Test
    @Order(1)
    @DisplayName("SWARM-001: 创建群组 - 成功")
    void testCreateSwarm_Success() {
        StepVerifier.create(swarmManager.createSwarm(TEST_SWARM_ID, TEST_SWARM_NAME, TEST_SWARM_DESCRIPTION))
                .assertNext(swarm -> {
                    assertNotNull(swarm, "群组不应为空");
                    assertEquals(TEST_SWARM_ID, swarm.getSwarmId(), "群组ID应匹配");
                    assertEquals(TEST_SWARM_NAME, swarm.getName(), "群组名称应匹配");
                    assertEquals(TEST_SWARM_DESCRIPTION, swarm.getDescription(), "群组描述应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(2)
    @DisplayName("SWARM-001: 创建群组 - 参数验证失败")
    void testCreateSwarm_ValidationFailed() {
        StepVerifier.create(swarmManager.createSwarm(null, null, TEST_SWARM_DESCRIPTION))
                .verifyError(IllegalArgumentException.class);

        StepVerifier.create(swarmManager.createSwarm(null, "", TEST_SWARM_DESCRIPTION))
                .verifyError(IllegalArgumentException.class);
    }

    @Test
    @Order(3)
    @DisplayName("SWARM-002: 获取群组 - 存在")
    void testGetSwarm_Exists() {
        String swarmId = swarmManager.createSwarm(TEST_SWARM_ID, TEST_SWARM_NAME, TEST_SWARM_DESCRIPTION).block().getSwarmId();
        
        StepVerifier.create(swarmManager.getSwarm(swarmId))
                .assertNext(swarm -> assertEquals(swarmId, swarm.getSwarmId(), "群组ID应匹配"))
                .verifyComplete();
    }

    @Test
    @Order(4)
    @DisplayName("SWARM-002: 获取群组 - 不存在")
    void testGetSwarm_NotExists() {
        StepVerifier.create(swarmManager.getSwarm("non-existent"))
                .verifyComplete();
    }

    @Test
    @Order(5)
    @DisplayName("SWARM-003: 删除群组 - 成功")
    void testRemoveSwarm_Success() {
        String swarmId = swarmManager.createSwarm(TEST_SWARM_ID, TEST_SWARM_NAME, TEST_SWARM_DESCRIPTION).block().getSwarmId();
        
        StepVerifier.create(swarmManager.removeSwarm(swarmId))
                .assertNext(success -> assertTrue(success, "删除应成功"))
                .verifyComplete();

        StepVerifier.create(swarmManager.getSwarm(swarmId))
                .verifyComplete();
    }

    @Test
    @Order(6)
    @DisplayName("SWARM-003: 删除群组 - 群组不存在")
    void testRemoveSwarm_NotExists() {
        StepVerifier.create(swarmManager.removeSwarm("non-existent"))
                .assertNext(success -> assertFalse(success, "删除应失败"))
                .verifyComplete();
    }

    @Test
    @Order(7)
    @DisplayName("SWARM-004: 更新群组 - 成功")
    void testUpdateSwarm_Success() {
        String swarmId = swarmManager.createSwarm(TEST_SWARM_ID, TEST_SWARM_NAME, TEST_SWARM_DESCRIPTION).block().getSwarmId();
        Swarm updatedSwarm = new Swarm(swarmId, TEST_SWARM_NAME, "更新后的描述");
        
        StepVerifier.create(swarmManager.updateSwarm(updatedSwarm))
                .assertNext(success -> assertTrue(success, "更新应成功"))
                .verifyComplete();
        
        StepVerifier.create(swarmManager.getSwarm(swarmId))
                .assertNext(s -> assertEquals("更新后的描述", s.getDescription(), "群组描述应匹配"))
                .verifyComplete();
    }

    @Test
    @Order(8)
    @DisplayName("SWARM-004: 更新群组 - 群组不存在")
    void testUpdateSwarm_NotExists() {
        Swarm nonExistentSwarm = new Swarm("non-existent", "Test Swarm", "描述");
        
        StepVerifier.create(swarmManager.updateSwarm(nonExistentSwarm))
                .assertNext(success -> assertFalse(success, "更新应失败"))
                .verifyComplete();
    }

    @Test
    @Order(9)
    @DisplayName("SWARM-005: 添加智能体到群组 - 成功")
    void testAddAgentToSwarm_Success() {
        String swarmId = swarmManager.createSwarm(TEST_SWARM_ID, TEST_SWARM_NAME, TEST_SWARM_DESCRIPTION).block().getSwarmId();
        
        StepVerifier.create(swarmManager.addAgentToSwarm(swarmId, "agent-1", "worker"))
                .assertNext(success -> assertTrue(success, "添加应成功"))
                .verifyComplete();

        StepVerifier.create(swarmManager.getSwarm(swarmId))
                .assertNext(swarm -> assertTrue(swarm.getAgents().containsKey("agent-1"), "智能体应存在"))
                .verifyComplete();
    }

    @Test
    @Order(10)
    @DisplayName("SWARM-005: 添加智能体到群组 - 群组不存在")
    void testAddAgentToSwarm_SwarmNotExists() {
        StepVerifier.create(swarmManager.addAgentToSwarm("non-existent", "agent-1", "worker"))
                .assertNext(success -> assertFalse(success, "添加应失败"))
                .verifyComplete();
    }

    @Test
    @Order(11)
    @DisplayName("SWARM-005: 从群组移除智能体 - 成功")
    void testRemoveAgentFromSwarm_Success() {
        String swarmId = swarmManager.createSwarm(TEST_SWARM_ID, TEST_SWARM_NAME, TEST_SWARM_DESCRIPTION).block().getSwarmId();
        swarmManager.addAgentToSwarm(swarmId, "agent-1", "worker").block();
        
        StepVerifier.create(swarmManager.removeAgentFromSwarm(swarmId, "agent-1"))
                .assertNext(success -> assertTrue(success, "移除应成功"))
                .verifyComplete();

        StepVerifier.create(swarmManager.getSwarm(swarmId))
                .assertNext(swarm -> assertFalse(swarm.getAgents().containsKey("agent-1"), "智能体不应存在"))
                .verifyComplete();
    }

    @Test
    @Order(12)
    @DisplayName("SWARM-005: 从群组移除智能体 - 群组不存在")
    void testRemoveAgentFromSwarm_SwarmNotExists() {
        StepVerifier.create(swarmManager.removeAgentFromSwarm("non-existent", "agent-1"))
                .assertNext(success -> assertFalse(success, "移除应失败"))
                .verifyComplete();
    }

    @Test
    @Order(13)
    @DisplayName("SWARM-006: 生成子代理 - 成功")
    void testSpawn_Success() {
        StepVerifier.create(swarmManager.spawn("TestAgent", "Test Task", null))
                .assertNext(runId -> {
                    assertNotNull(runId, "运行ID不应为空");
                    assertTrue(runId.length() > 0, "运行ID应不为空");
                })
                .verifyComplete();
    }

    @Test
    @Order(14)
    @DisplayName("SWARM-006: 生成子代理 - 参数验证失败")
    void testSpawn_ValidationFailed() {
        StepVerifier.create(swarmManager.spawn(null, "Test Task", null))
                .verifyError(IllegalArgumentException.class);

        StepVerifier.create(swarmManager.spawn("TestAgent", null, null))
                .verifyError(IllegalArgumentException.class);
    }

    @Test
    @Order(15)
    @DisplayName("SWARM-006: 生成子代理 - 带父运行ID")
    void testSpawn_WithParentId() {
        String parentId = swarmManager.spawn("ParentAgent", "Parent Task", null).block();
        String childId = swarmManager.spawn("ChildAgent", "Child Task", parentId).block();
        
        StepVerifier.create(swarmManager.get(childId))
                .assertNext(run -> assertEquals(parentId, run.getParentId(), "父运行ID应匹配"))
                .verifyComplete();
    }

    @Test
    @Order(16)
    @DisplayName("SWARM-007: 获取子代理运行 - 存在")
    void testGetRun_Exists() {
        String runId = swarmManager.spawn("TestAgent", "Test Task", null).block();
        
        StepVerifier.create(swarmManager.get(runId))
                .assertNext(run -> assertEquals(runId, run.getRunId(), "运行ID应匹配"))
                .verifyComplete();
    }

    @Test
    @Order(17)
    @DisplayName("SWARM-007: 获取子代理运行 - 不存在")
    void testGetRun_NotExists() {
        StepVerifier.create(swarmManager.get("non-existent"))
                .verifyComplete();
    }

    @Test
    @Order(18)
    @DisplayName("SWARM-007: 启动代理运行 - 成功")
    void testStartRun_Success() {
        String runId = swarmManager.spawn("TestAgent", "Test Task", null).block();
        
        StepVerifier.create(swarmManager.startRun(runId))
                .assertNext(success -> assertTrue(success, "启动应成功"))
                .verifyComplete();

        StepVerifier.create(swarmManager.get(runId))
                .assertNext(run -> assertEquals(SubagentRun.RunStatus.RUNNING, run.getStatus(), "运行状态应为RUNNING"))
                .verifyComplete();
    }

    @Test
    @Order(19)
    @DisplayName("SWARM-007: 完成代理运行 - 成功")
    void testCompleteRun_Success() {
        String runId = swarmManager.spawn("TestAgent", "Test Task", null).block();
        swarmManager.startRun(runId).block();
        
        String output = "Test Output";
        StepVerifier.create(swarmManager.completeRun(runId, output))
                .assertNext(success -> assertTrue(success, "完成应成功"))
                .verifyComplete();

        StepVerifier.create(swarmManager.get(runId))
                .assertNext(run -> {
                    assertEquals(SubagentRun.RunStatus.COMPLETED, run.getStatus(), "运行状态应为COMPLETED");
                    assertEquals(output, run.getOutput(), "输出应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(20)
    @DisplayName("SWARM-007: 代理运行失败 - 成功")
    void testFailRun_Success() {
        String runId = swarmManager.spawn("TestAgent", "Test Task", null).block();
        swarmManager.startRun(runId).block();
        
        String error = "Test Error";
        StepVerifier.create(swarmManager.failRun(runId, error))
                .assertNext(success -> assertTrue(success, "失败标记应成功"))
                .verifyComplete();

        StepVerifier.create(swarmManager.get(runId))
                .assertNext(run -> {
                    assertEquals(SubagentRun.RunStatus.FAILED, run.getStatus(), "运行状态应为FAILED");
                    assertEquals(error, run.getError(), "错误信息应匹配");
                })
                .verifyComplete();
    }

    @Test
    @Order(21)
    @DisplayName("SWARM-007: 终止代理运行 - 成功")
    void testKill_Success() {
        String runId = swarmManager.spawn("TestAgent", "Test Task", null).block();
        swarmManager.startRun(runId).block();
        
        StepVerifier.create(swarmManager.kill(runId))
                .assertNext(success -> assertTrue(success, "终止应成功"))
                .verifyComplete();

        StepVerifier.create(swarmManager.get(runId))
                .assertNext(run -> assertEquals(SubagentRun.RunStatus.CANCELLED, run.getStatus(), "运行状态应为CANCELLED"))
                .verifyComplete();
    }

    @Test
    @Order(22)
    @DisplayName("SWARM-007: 调整任务方向 - 成功")
    void testSteer_Success() {
        String runId = swarmManager.spawn("TestAgent", "Test Task", null).block();
        
        String message = "Change direction";
        StepVerifier.create(swarmManager.steer(runId, message))
                .assertNext(messageId -> {
                    assertNotNull(messageId, "消息ID不应为空");
                    assertTrue(messageId.length() > 0, "消息ID应不为空");
                })
                .verifyComplete();

        StepVerifier.create(swarmManager.get(runId))
                .assertNext(run -> assertTrue(run.getSteerMessages().containsValue(message), "调整消息应存在"))
                .verifyComplete();
    }

    @Test
    @Order(23)
    @DisplayName("SWARM-007: 调整任务方向 - 运行不存在")
    void testSteer_RunNotExists() {
        StepVerifier.create(swarmManager.steer("non-existent", "message"))
                .verifyError(IllegalArgumentException.class);
    }

    @Test
    @Order(24)
    @DisplayName("SWARM-007: 等待代理任务完成 - 成功")
    void testWait_Success() {
        String runId = swarmManager.spawn("TestAgent", "Test Task", null).block();
        swarmManager.startRun(runId).block();
        swarmManager.completeRun(runId, "Output").block();
        
        StepVerifier.create(swarmManager.wait(runId, Duration.ofSeconds(5)))
                .assertNext(run -> assertEquals(SubagentRun.RunStatus.COMPLETED, run.getStatus(), "运行状态应为COMPLETED"))
                .verifyComplete();
    }

    @Test
    @Order(25)
    @DisplayName("SWARM-007: 获取所有运行 - 成功")
    void testList_Success() {
        swarmManager.spawn("Agent1", "Task1", null).block();
        swarmManager.spawn("Agent2", "Task2", null).block();
        
        StepVerifier.create(swarmManager.list())
                .expectNextCount(swarmManager.getRunCount())
                .verifyComplete();
    }

    @Test
    @Order(26)
    @DisplayName("SWARM-007: 获取运行数量 - 成功")
    void testGetRunCount_Success() {
        int initialCount = swarmManager.getRunCount();
        
        swarmManager.spawn("Agent1", "Task1", null).block();
        
        StepVerifier.create(Mono.fromCallable(() -> swarmManager.getRunCount()))
                .assertNext(count -> assertEquals(initialCount + 1, count, "运行数量应增加"))
                .verifyComplete();
    }

    @Test
    @Order(27)
    @DisplayName("SWARM-007: 获取运行中数量 - 成功")
    void testGetRunningCount_Success() {
        String runId1 = swarmManager.spawn("Agent1", "Task1", null).block();
        String runId2 = swarmManager.spawn("Agent2", "Task2", null).block();
        
        long countBeforeStart = swarmManager.getRunningCount();
        swarmManager.startRun(runId1).block();
        long countAfterStart = swarmManager.getRunningCount();
        
        assertTrue(countAfterStart > countBeforeStart, "启动后运行中数量应增加");
    }

    @Test
    @Order(28)
    @DisplayName("SWARM-007: 清理已完成运行 - 成功")
    void testCleanupCompletedRuns_Success() {
        String runId = swarmManager.spawn("Agent1", "Task1", null).block();
        swarmManager.startRun(runId).block();
        swarmManager.completeRun(runId, "Output").block();
        
        StepVerifier.create(swarmManager.cleanupCompletedRuns(0))
                .assertNext(count -> assertTrue(count >= 1, "清理数量应至少为1"))
                .verifyComplete();
    }

    @Test
    @Order(29)
    @DisplayName("SWARM-007: 获取所有群组 - 成功")
    void testGetAllSwarms_Success() {
        StepVerifier.create(swarmManager.getAllSwarms())
                .assertNext(swarms -> assertTrue(swarms.size() >= 0, "群组数量应非负"))
                .verifyComplete();
    }

    @Test
    @Order(30)
    @DisplayName("SWARM-007: 获取所有群组列表 - 成功")
    void testGetAllSwarmsAsList_Success() {
        StepVerifier.create(swarmManager.getAllSwarmsAsList())
                .expectNextCount(swarmManager.getAllSwarms().block().size())
                .verifyComplete();
    }

    @Test
    @Order(31)
    @DisplayName("SWARM-007: 检查群组是否存在 - 存在")
    void testExists_Exists() {
        String swarmId = swarmManager.createSwarm(TEST_SWARM_ID, TEST_SWARM_NAME, TEST_SWARM_DESCRIPTION).block().getSwarmId();
        
        StepVerifier.create(swarmManager.exists(swarmId))
                .assertNext(exists -> assertTrue(exists, "群组应存在"))
                .verifyComplete();
    }

    @Test
    @Order(32)
    @DisplayName("SWARM-007: 检查群组是否存在 - 不存在")
    void testExists_NotExists() {
        StepVerifier.create(swarmManager.exists("non-existent"))
                .assertNext(exists -> assertFalse(exists, "群组不应存在"))
                .verifyComplete();
    }

    @Test
    @Order(33)
    @DisplayName("SWARM-007: 获取群组数量 - 成功")
    void testGetSwarmCount_Success() {
        StepVerifier.create(Mono.fromCallable(() -> swarmManager.getSwarmCount()))
                .assertNext(count -> assertTrue(count >= 0, "群组数量应非负"))
                .verifyComplete();
    }

    @Test
    @Order(34)
    @DisplayName("SWARM-007: 获取任务调度器 - 成功")
    void testGetTaskScheduler_Success() {
        StepVerifier.create(Mono.fromCallable(() -> swarmManager.getTaskScheduler()))
                .assertNext(scheduler -> assertNotNull(scheduler, "任务调度器不应为空"))
                .verifyComplete();
    }

    @Test
    @Order(35)
    @DisplayName("SWARM-007: 获取共识管理器 - 成功")
    void testGetConsensusManager_Success() {
        StepVerifier.create(Mono.fromCallable(() -> swarmManager.getConsensusManager()))
                .assertNext(consensusManager -> assertNotNull(consensusManager, "共识管理器不应为空"))
                .verifyComplete();
    }

    @Test
    @Order(36)
    @DisplayName("SWARM-008: 任务优先级管理 - 高优先级任务先执行")
    void testTaskPriorityManagement() {
        TaskScheduler scheduler = swarmManager.getTaskScheduler();
        
        // 清理之前的任务
        scheduler.getQueuedTasks().collectList().block().forEach(task -> {
            scheduler.cancelTask(task.getTaskId()).block();
        });
        
        // 创建不同优先级的任务
        String lowPriorityTaskId = scheduler.scheduleTask("低优先级任务", "低优先级任务描述", "test", TaskQueueItem.Priority.LOW).block();
        String normalPriorityTaskId = scheduler.scheduleTask("普通优先级任务", "普通优先级任务描述", "test", TaskQueueItem.Priority.NORMAL).block();
        String highPriorityTaskId = scheduler.scheduleTask("高优先级任务", "高优先级任务描述", "test", TaskQueueItem.Priority.HIGH).block();
        String criticalPriorityTaskId = scheduler.scheduleTask("紧急优先级任务", "紧急优先级任务描述", "test", TaskQueueItem.Priority.CRITICAL).block();
        
        // 验证队列大小
        assertEquals(4, scheduler.getQueueSize(), "队列大小应为4");
        
        // 按顺序获取任务，验证优先级顺序
        TaskQueueItem task1 = scheduler.getNextTask().block();
        assertNotNull(task1, "任务1不应为空");
        assertEquals(TaskQueueItem.Priority.CRITICAL, task1.getPriority(), "第一个任务应为紧急优先级");
        
        TaskQueueItem task2 = scheduler.getNextTask().block();
        assertNotNull(task2, "任务2不应为空");
        assertEquals(TaskQueueItem.Priority.HIGH, task2.getPriority(), "第二个任务应为高优先级");
        
        TaskQueueItem task3 = scheduler.getNextTask().block();
        assertNotNull(task3, "任务3不应为空");
        assertEquals(TaskQueueItem.Priority.NORMAL, task3.getPriority(), "第三个任务应为普通优先级");
        
        TaskQueueItem task4 = scheduler.getNextTask().block();
        assertNotNull(task4, "任务4不应为空");
        assertEquals(TaskQueueItem.Priority.LOW, task4.getPriority(), "第四个任务应为低优先级");
        
        // 验证队列已空
        assertEquals(0, scheduler.getQueueSize(), "队列大小应为0");
    }

    @Test
    @Order(37)
    @DisplayName("SWARM-010: 共识机制测试 - 提案投票决策")
    void testConsensusMechanism() {
        ConsensusManager consensusManager = swarmManager.getConsensusManager();
        
        // 创建提案
        String proposalId = consensusManager.createProposal("测试提案", "测试提案描述", "proposer-1", "team-1").block().getProposalId();
        
        // 开始投票
        StepVerifier.create(consensusManager.startVoting(proposalId))
                .assertNext(success -> assertTrue(success, "开始投票应成功"))
                .verifyComplete();
        
        // 进行投票
        StepVerifier.create(consensusManager.vote(proposalId, "voter-1", "manager", ConsensusManager.VoteOption.AGREE, "支持该提案", 1.0))
                .assertNext(success -> assertTrue(success, "投票应成功"))
                .verifyComplete();
        
        StepVerifier.create(consensusManager.vote(proposalId, "voter-2", "developer", ConsensusManager.VoteOption.AGREE, "支持该提案", 1.0))
                .assertNext(success -> assertTrue(success, "投票应成功"))
                .verifyComplete();
        
        StepVerifier.create(consensusManager.vote(proposalId, "voter-3", "tester", ConsensusManager.VoteOption.DISAGREE, "反对该提案", 1.0))
                .assertNext(success -> assertTrue(success, "投票应成功"))
                .verifyComplete();
        
        // 结束投票
        StepVerifier.create(consensusManager.endVoting(proposalId))
                .assertNext(result -> assertEquals("通过", result, "提案应通过"))
                .verifyComplete();
        
        // 获取投票统计
        StepVerifier.create(consensusManager.getVoteStats(proposalId))
                .assertNext(stats -> {
                    assertEquals(3, stats.getTotalVotes(), "总投票数应为3");
                    assertEquals(2.0, stats.getAgreeWeight(), "同意权重应为2.0");
                    assertEquals(1.0, stats.getDisagreeWeight(), "反对权重应为1.0");
                    assertEquals(0.0, stats.getAbstainWeight(), "弃权权重应为0.0");
                })
                .verifyComplete();
    }
}
