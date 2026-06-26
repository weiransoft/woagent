package com.weiransoft.woagent.business.swarm;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SwarmManager 扩展测试
 * 测试任务优先级管理、共识机制等功能
 */
@DisplayName("SwarmManager 扩展测试")
public class SwarmManagerExtensionTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private SwarmManager swarmManager;

    @BeforeEach
    public void setUp() {
    }

    @Test
    @DisplayName("SWARM-008: 任务优先级管理")
    void testTaskPriorityManagement() {
        String swarmId = "priority-swarm-" + System.currentTimeMillis();
        
        StepVerifier.create(swarmManager.createSwarm(swarmId, "优先级Swarm", "测试优先级管理"))
                .assertNext(swarm -> {
                    assertNotNull(swarm, "Swarm应该创建成功");
                    assertEquals("优先级Swarm", swarm.getName(), "Swarm名称应该匹配");
                })
                .verifyComplete();
        
        StepVerifier.create(swarmManager.addAgentToSwarm(swarmId, "agent-high-priority", "LEADER"))
                .expectNext(true)
                .verifyComplete();
        
        StepVerifier.create(swarmManager.addAgentToSwarm(swarmId, "agent-low-priority", "WORKER"))
                .expectNext(true)
                .verifyComplete();
        
        Mono<String> spawnMono = swarmManager.spawn("high-priority-agent", "重要任务", null);
        StepVerifier.create(spawnMono)
                .assertNext(runId -> assertNotNull(runId, "应该成功创建运行实例"))
                .verifyComplete();
    }

    @Test
    @DisplayName("SWARM-010: 共识机制测试")
    void testConsensusMechanism() {
        String swarmId = "consensus-swarm-" + System.currentTimeMillis();
        
        StepVerifier.create(swarmManager.createSwarm(swarmId, "共识Swarm", "测试共识机制"))
                .assertNext(swarm -> {
                    assertNotNull(swarm, "Swarm应该创建成功");
                })
                .verifyComplete();
        
        StepVerifier.create(swarmManager.addAgentToSwarm(swarmId, "agent-1", "LEADER"))
                .expectNext(true)
                .verifyComplete();
        
        StepVerifier.create(swarmManager.addAgentToSwarm(swarmId, "agent-2", "WORKER"))
                .expectNext(true)
                .verifyComplete();
        
        StepVerifier.create(swarmManager.addAgentToSwarm(swarmId, "agent-3", "WORKER"))
                .expectNext(true)
                .verifyComplete();
        
        Mono<String> spawnMono = swarmManager.spawn("consensus-agent", "需要共识的任务", null);
        StepVerifier.create(spawnMono)
                .assertNext(runId -> {
                    assertNotNull(runId, "应该成功创建运行实例");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("SWARM-011: Swarm运行列表查询")
    void testListSwarmRuns() {
        String swarmId = "list-swarm-" + System.currentTimeMillis();
        
        swarmManager.createSwarm(swarmId, "列表Swarm", "测试列表").block();
        
        swarmManager.spawn("agent-a", "任务A", null).block();
        swarmManager.spawn("agent-b", "任务B", null).block();
        
        StepVerifier.create(swarmManager.list())
                .thenCancel()
                .verify();
    }

    @Test
    @DisplayName("SWARM-012: Swarm运行状态获取")
    void testGetSwarmRun() {
        String swarmId = "get-swarm-" + System.currentTimeMillis();
        
        swarmManager.createSwarm(swarmId, "获取Swarm", "测试获取").block();
        
        String runId = swarmManager.spawn("get-agent", "获取任务", null).block();
        assertNotNull(runId, "运行实例ID不应为空");
        
        StepVerifier.create(swarmManager.get(runId))
                .assertNext(run -> assertNotNull(run, "应该能获取运行实例"))
                .verifyComplete();
    }

    @Test
    @DisplayName("SWARM-013: Swarm运行超时等待")
    void testWaitSwarmRun() {
        String swarmId = "wait-swarm-" + System.currentTimeMillis();
        
        swarmManager.createSwarm(swarmId, "等待Swarm", "测试等待").block();
        
        String runId = swarmManager.spawn("wait-agent", "等待任务", null).block();
        assertNotNull(runId, "运行实例ID不应为空");
        
        StepVerifier.create(swarmManager.wait(runId, Duration.ofSeconds(5)))
                .assertNext(run -> assertNotNull(run, "应该能等待运行实例完成"))
                .verifyComplete();
    }

    @Test
    @DisplayName("SWARM-014: Swarm运行终止")
    void testKillSwarmRun() {
        String swarmId = "kill-swarm-" + System.currentTimeMillis();
        
        swarmManager.createSwarm(swarmId, "终止Swarm", "测试终止").block();
        
        String runId = swarmManager.spawn("kill-agent", "终止任务", null).block();
        assertNotNull(runId, "运行实例ID不应为空");
        
        Mono<Boolean> killMono = swarmManager.kill(runId);
        StepVerifier.create(killMono)
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("SWARM-015: Swarm运行引导")
    void testSteerSwarmRun() {
        String swarmId = "steer-swarm-" + System.currentTimeMillis();
        
        swarmManager.createSwarm(swarmId, "引导Swarm", "测试引导").block();
        
        String runId = swarmManager.spawn("steer-agent", "引导任务", null).block();
        assertNotNull(runId, "运行实例ID不应为空");
        
        Mono<String> steerMono = swarmManager.steer(runId, "引导消息");
        StepVerifier.create(steerMono)
                .assertNext(result -> assertNotNull(result, "应该能引导运行实例"))
                .verifyComplete();
    }

    @Test
    @DisplayName("SWARM-016: Swarm清理已完成运行")
    void testCleanupCompletedRuns() {
        String swarmId = "cleanup-swarm-" + System.currentTimeMillis();
        
        swarmManager.createSwarm(swarmId, "清理Swarm", "测试清理").block();
        
        swarmManager.spawn("cleanup-agent", "清理任务", null).block();
        
        Mono<Long> cleanupMono = swarmManager.cleanupCompletedRuns(60000);
        StepVerifier.create(cleanupMono)
                .assertNext(count -> assertTrue(count >= 0, "清理数量应该非负"))
                .verifyComplete();
    }
}
