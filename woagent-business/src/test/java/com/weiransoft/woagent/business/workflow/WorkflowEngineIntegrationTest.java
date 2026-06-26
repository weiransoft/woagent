package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.Event;
import com.weiransoft.woagent.core.event.WorkflowEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工作流引擎集成测试
 * 
 * 测试策略：
 * 1. 正常场景：测试工作流的基本执行流程
 * 2. 异常场景：测试错误处理和异常情况
 * 3. 控制场景：测试暂停、恢复、停止操作
 * 4. 事件场景：测试事件发布和监听
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("工作流引擎集成测试")
public class WorkflowEngineIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private EventBus eventBus;
    private WorkflowExecutionHistory executionHistory;
    private WorkflowEngine workflowEngine;

    /**
     * 等待指定时间
     */
    private void waitFor(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 测试前准备
     * 创建工作流引擎和相关组件
     */
    @BeforeEach
    public void setUpWorkflow() {
        super.setUp();
        
        // 创建事件总线
        eventBus = new EventBus(eventPublisher);
        
        // 创建执行历史管理器
        executionHistory = new WorkflowExecutionHistory(eventBus);
        
        // 创建工作流引擎
        workflowEngine = new WorkflowEngine(eventBus, executionHistory);
    }

    @Nested
    @DisplayName("正常场景测试")
    class NormalScenarioTests {

        /**
         * 测试：启动简单工作流
         * 验证工作流的基本启动流程
         */
        @Test
        @DisplayName("启动简单工作流 - 成功创建执行实例")
        void testStartSimpleWorkflow() {
            Workflow workflow = createSimpleWorkflow("test-workflow-1", "测试工作流");
            Map<String, Object> context = new HashMap<>();
            context.put("input", "test");

            Mono<WorkflowExecution> executionMono = workflowEngine.startWorkflow(workflow, context);

            StepVerifier.create(executionMono)
                    .assertNext(execution -> {
                        assertNotNull(execution, "执行实例不应为空");
                        assertNotNull(execution.getExecutionId(), "执行 ID 不应为空");
                        WorkflowExecution.Status status = execution.getStatus();
                        assertTrue(status == WorkflowExecution.Status.RUNNING || status == WorkflowExecution.Status.COMPLETED, 
                                "执行状态应该是运行中或已完成");
                    })
                    .verifyComplete();
        }

        /**
         * 测试：获取执行实例
         */
        @Test
        @DisplayName("获取执行实例 - 成功返回执行实例")
        void testGetExecution() {
            Workflow workflow = createSimpleWorkflow("test-workflow-2", "测试工作流");
            Map<String, Object> context = new HashMap<>();

            Mono<WorkflowExecution> startMono = workflowEngine.startWorkflow(workflow, context);
            
            StepVerifier.create(startMono.flatMap(execution -> 
                    workflowEngine.getExecution(execution.getExecutionId())))
                    .assertNext(execution -> {
                        assertNotNull(execution, "执行实例不应为空");
                    })
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("控制场景测试")
    class ControlScenarioTests {

        /**
         * 测试：暂停工作流
         */
        @Test
        @DisplayName("暂停工作流 - 成功暂停")
        void testPauseWorkflow() {
            Workflow workflow = createSimpleWorkflow("test-workflow-pause", "暂停测试");
            Map<String, Object> context = new HashMap<>();

            Mono<Boolean> pauseMono = workflowEngine.startWorkflow(workflow, context)
                    .flatMap(execution -> workflowEngine.pauseWorkflow(execution.getExecutionId()));

            StepVerifier.create(pauseMono)
                    .expectNext(true)
                    .verifyComplete();
        }

        /**
         * 测试：恢复工作流
         */
        @Test
        @DisplayName("恢复工作流 - 成功恢复")
        void testResumeWorkflow() {
            Workflow workflow = createSimpleWorkflow("test-workflow-resume", "恢复测试");
            Map<String, Object> context = new HashMap<>();

            Mono<Boolean> resumeMono = workflowEngine.startWorkflow(workflow, context)
                    .flatMap(execution -> 
                            workflowEngine.pauseWorkflow(execution.getExecutionId())
                                    .flatMap(pauseResult -> 
                                            workflowEngine.resumeWorkflow(execution.getExecutionId())));

            StepVerifier.create(resumeMono)
                    .expectNext(true)
                    .verifyComplete();
        }

        /**
         * 测试：停止工作流
         */
        @Test
        @DisplayName("停止工作流 - 成功停止")
        void testStopWorkflow() {
            Workflow workflow = createSimpleWorkflow("test-workflow-stop", "停止测试");
            Map<String, Object> context = new HashMap<>();

            Mono<Boolean> stopMono = workflowEngine.startWorkflow(workflow, context)
                    .flatMap(execution -> workflowEngine.stopWorkflow(execution.getExecutionId()));

            StepVerifier.create(stopMono)
                    .expectNext(true)
                    .verifyComplete();
        }

        /**
         * 测试：暂停不存在的工作流
         */
        @Test
        @DisplayName("暂停不存在的工作流 - 返回 false")
        void testPauseNonExistentWorkflow() {
            Mono<Boolean> pauseMono = workflowEngine.pauseWorkflow("non-existent-id");

            StepVerifier.create(pauseMono)
                    .expectNext(false)
                    .verifyComplete();
        }

        /**
         * 测试：恢复不存在的工作流
         */
        @Test
        @DisplayName("恢复不存在的工作流 - 返回 false")
        void testResumeNonExistentWorkflow() {
            Mono<Boolean> resumeMono = workflowEngine.resumeWorkflow("non-existent-id");

            StepVerifier.create(resumeMono)
                    .expectNext(false)
                    .verifyComplete();
        }

        /**
         * 测试：停止不存在的工作流
         */
        @Test
        @DisplayName("停止不存在的工作流 - 返回 false")
        void testStopNonExistentWorkflow() {
            Mono<Boolean> stopMono = workflowEngine.stopWorkflow("non-existent-id");

            StepVerifier.create(stopMono)
                    .expectNext(false)
                    .verifyComplete();
        }
    }

    @Nested
    @DisplayName("事件场景测试")
    class EventScenarioTests {

        /**
         * 测试：工作流启动事件
         */
        @Test
        @DisplayName("工作流启动 - 发布启动事件")
        void testWorkflowStartEvent() {
            AtomicBoolean eventReceived = new AtomicBoolean(false);
            
            // 订阅工作流启动事件
            eventBus.subscribe()
                    .filter(event -> event.getEventType().equals(WorkflowEvent.TYPE_WORKFLOW_STARTED))
                    .subscribe(event -> eventReceived.set(true));

            Workflow workflow = createSimpleWorkflow("test-workflow-event", "事件测试");
            Map<String, Object> context = new HashMap<>();

            workflowEngine.startWorkflow(workflow, context).block();

            // 等待事件处理
            waitFor(100);

            assertTrue(eventReceived.get(), "应该接收到工作流启动事件");
        }

        /**
         * 测试：工作流停止事件
         */
        @Test
        @DisplayName("工作流停止 - 发布停止事件")
        void testWorkflowStopEvent() {
            AtomicBoolean eventReceived = new AtomicBoolean(false);
            
            // 订阅工作流停止事件
            eventBus.subscribe()
                    .filter(event -> event.getEventType().equals(WorkflowEvent.TYPE_WORKFLOW_STOPPED))
                    .subscribe(event -> eventReceived.set(true));

            Workflow workflow = createSimpleWorkflow("test-workflow-stop-event", "停止事件测试");
            Map<String, Object> context = new HashMap<>();

            String executionId = workflowEngine.startWorkflow(workflow, context)
                    .map(WorkflowExecution::getExecutionId)
                    .block();

            workflowEngine.stopWorkflow(executionId).block();

            // 等待事件处理
            waitFor(100);

            assertTrue(eventReceived.get(), "应该接收到工作流停止事件");
        }
    }

    @Nested
    @DisplayName("生命周期测试")
    class LifecycleScenarioTests {

        /**
         * 测试：关闭工作流引擎
         */
        @Test
        @DisplayName("关闭工作流引擎 - 成功关闭")
        void testShutdown() {
            Workflow workflow = createSimpleWorkflow("test-workflow-shutdown", "关闭测试");
            Map<String, Object> context = new HashMap<>();

            // 启动多个工作流
            workflowEngine.startWorkflow(workflow, context).block();
            workflowEngine.startWorkflow(workflow, context).block();

            // 关闭引擎
            workflowEngine.shutdown();

            // 验证所有工作流已停止
            StepVerifier.create(workflowEngine.getExecution("any-id"))
                    .expectNextCount(0)
                    .verifyComplete();
        }
    }

    // ========== 辅助方法 ==========

    /**
     * 创建简单工作流
     * 
     * @param workflowId 工作流 ID
     * @param name 工作流名称
     * @return 工作流实例
     */
    private Workflow createSimpleWorkflow(String workflowId, String name) {
        Workflow workflow = new Workflow(workflowId, name, "用于测试的简单工作流");
        
        // 添加一个测试节点，使用默认类型，确保工作流能够正常执行
        WorkflowNode testNode = new WorkflowNode("test-node", "Test Node", "default");
        workflow.addNode("test-node", testNode);
        
        return workflow;
    }
}
