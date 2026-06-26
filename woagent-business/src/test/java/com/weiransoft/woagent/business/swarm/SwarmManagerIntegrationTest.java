package com.weiransoft.woagent.business.swarm;

import com.weiransoft.woagent.business.config.BusinessTestConfiguration;
import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.business.swarm.ConsensusManager;
import com.weiransoft.woagent.business.swarm.TaskQueueItem;
import com.weiransoft.woagent.business.swarm.TaskScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SwarmManager 集成测试
 */
@DisplayName("SwarmManager 集成测试")
@Import(BusinessTestConfiguration.class)
public class SwarmManagerIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SwarmManager swarmManager;

    @Test
    @DisplayName("完整生命周期流程测试 - 创建、生成、完成")
    void testFullSwarmLifecycle() {
        // 1. 创建群组
        String swarmName = "IntegrationSwarm";
        Mono<Swarm> createMono = swarmManager.createSwarm(null, swarmName, "Integration Test");
        
        StepVerifier.create(createMono)
                .assertNext(swarm -> {
                    org.junit.jupiter.api.Assertions.assertNotNull(swarm.getSwarmId());
                    org.junit.jupiter.api.Assertions.assertEquals(swarmName, swarm.getName());
                })
                .verifyComplete();

        // 2. 生成子代理运行
        String agentName = "IntegrationAgent";
        String taskDescription = "Integration Task";
        Mono<String> spawnMono = swarmManager.spawn(agentName, taskDescription, null);

        String runId = spawnMono.block();
        org.junit.jupiter.api.Assertions.assertNotNull(runId);

        // 3. 启动运行
        Mono<Boolean> startMono = swarmManager.startRun(runId);
        StepVerifier.create(startMono)
                .expectNext(true)
                .verifyComplete();

        // 验证运行中
        SubagentRun run = swarmManager.get(runId).block();
        org.junit.jupiter.api.Assertions.assertEquals(SubagentRun.RunStatus.RUNNING, run.getStatus());

        // 4. 完成运行
        String output = "Integration Output";
        Mono<Boolean> completeMono = swarmManager.completeRun(runId, output);
        StepVerifier.create(completeMono)
                .expectNext(true)
                .verifyComplete();

        // 验证已完成
        SubagentRun completedRun = swarmManager.get(runId).block();
        org.junit.jupiter.api.Assertions.assertEquals(SubagentRun.RunStatus.COMPLETED, completedRun.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(output, completedRun.getOutput());
    }

    @Test
    @DisplayName("并发任务管理测试 - 同时生成多个任务并等待")
    void testConcurrentSwarmTasks() {
        int initialCount = swarmManager.getRunCount();
        int taskCount = 5;
        Mono<String>[] runIds = new Mono[taskCount];

        for (int i = 0; i < taskCount; i++) {
            runIds[i] = swarmManager.spawn("Agent-" + i, "Task-" + i, null);
        }

        // 获取所有 runId 并启动
        for (int i = 0; i < taskCount; i++) {
            String runId = runIds[i].block();
            swarmManager.startRun(runId).block();
            swarmManager.completeRun(runId, "Result-" + i).block();
        }

        // 验证运行数量
        org.junit.jupiter.api.Assertions.assertEquals(initialCount + taskCount, swarmManager.getRunCount());
        
        // 验证运行中的数量为 0
        org.junit.jupiter.api.Assertions.assertEquals(0, swarmManager.getRunningCount());
    }

    @Test
    @DisplayName("任务调整与监控测试 - 生成、调整、终止")
    void testSteerAndKillLifecycle() {
        String runId = swarmManager.spawn("SteerAgent", "Initial Task", null).block();
        swarmManager.startRun(runId).block();

        // 调整方向
        String steerMsg = "Change course";
        swarmManager.steer(runId, steerMsg).block();

        SubagentRun runWithSteer = swarmManager.get(runId).block();
        org.junit.jupiter.api.Assertions.assertTrue(runWithSteer.getSteerMessages().containsValue(steerMsg));

        // 终止运行
        swarmManager.kill(runId).block();

        SubagentRun killedRun = swarmManager.get(runId).block();
        org.junit.jupiter.api.Assertions.assertEquals(SubagentRun.RunStatus.CANCELLED, killedRun.getStatus());
    }

    @Test
    @DisplayName("任务优先级管理测试 - 提交不同优先级的任务")
    void testTaskPriorityManagement() {
        TaskScheduler taskScheduler = swarmManager.getTaskScheduler();

        // 调度不同优先级的任务
        String criticalTaskId = taskScheduler.scheduleTask(
                "Critical Task", "Emergency task", "test", TaskQueueItem.Priority.CRITICAL
        ).block();
        
        String highTaskId = taskScheduler.scheduleTask(
                "High Task", "Important task", "test", TaskQueueItem.Priority.HIGH
        ).block();
        
        String normalTaskId = taskScheduler.scheduleTask(
                "Normal Task", "Regular task", "test", TaskQueueItem.Priority.NORMAL
        ).block();
        
        String lowTaskId = taskScheduler.scheduleTask(
                "Low Task", "Less important task", "test", TaskQueueItem.Priority.LOW
        ).block();

        // 验证队列大小
        org.junit.jupiter.api.Assertions.assertEquals(4, taskScheduler.getQueueSize());

        // 获取任务并验证优先级顺序
        TaskQueueItem firstTask = taskScheduler.getNextTask().block();
        org.junit.jupiter.api.Assertions.assertEquals(TaskQueueItem.Priority.CRITICAL, firstTask.getPriority());

        TaskQueueItem secondTask = taskScheduler.getNextTask().block();
        org.junit.jupiter.api.Assertions.assertEquals(TaskQueueItem.Priority.HIGH, secondTask.getPriority());

        TaskQueueItem thirdTask = taskScheduler.getNextTask().block();
        org.junit.jupiter.api.Assertions.assertEquals(TaskQueueItem.Priority.NORMAL, thirdTask.getPriority());

        TaskQueueItem fourthTask = taskScheduler.getNextTask().block();
        org.junit.jupiter.api.Assertions.assertEquals(TaskQueueItem.Priority.LOW, fourthTask.getPriority());

        // 完成任务
        taskScheduler.completeTask(firstTask.getTaskId(), "Completed").block();
        taskScheduler.completeTask(secondTask.getTaskId(), "Completed").block();
        taskScheduler.completeTask(thirdTask.getTaskId(), "Completed").block();
        taskScheduler.completeTask(fourthTask.getTaskId(), "Completed").block();

        // 验证队列已清空
        org.junit.jupiter.api.Assertions.assertEquals(0, taskScheduler.getQueueSize());
    }

    @Test
    @DisplayName("共识机制测试 - 多代理决策场景")
    void testConsensusMechanism() {
        ConsensusManager consensusManager = swarmManager.getConsensusManager();

        // 创建提案
        String teamId = "test-team-1";
        ConsensusManager.Proposal proposal = consensusManager.createProposal(
                "测试提案", "这是一个测试共识决策的提案", "proposer-1", teamId
        ).block();
        
        org.junit.jupiter.api.Assertions.assertNotNull(proposal);
        org.junit.jupiter.api.Assertions.assertEquals("测试提案", proposal.getTitle());

        // 开始投票
        boolean votingStarted = consensusManager.startVoting(proposal.getProposalId()).block();
        org.junit.jupiter.api.Assertions.assertTrue(votingStarted);

        // 多个代理投票
        consensusManager.vote(proposal.getProposalId(), "agent-1", "developer", 
                ConsensusManager.VoteOption.AGREE, "支持该提案", 1.0).block();
        
        consensusManager.vote(proposal.getProposalId(), "agent-2", "manager", 
                ConsensusManager.VoteOption.AGREE, "同意该方案", 1.0).block();
        
        consensusManager.vote(proposal.getProposalId(), "agent-3", "reviewer", 
                ConsensusManager.VoteOption.DISAGREE, "有一些顾虑", 1.0).block();

        // 结束投票
        String result = consensusManager.endVoting(proposal.getProposalId()).block();
        org.junit.jupiter.api.Assertions.assertEquals("通过", result);

        // 验证投票统计
        ConsensusManager.VoteStats stats = consensusManager.getVoteStats(proposal.getProposalId()).block();
        org.junit.jupiter.api.Assertions.assertNotNull(stats);
        org.junit.jupiter.api.Assertions.assertEquals(3, stats.getTotalVotes());
    }
}
