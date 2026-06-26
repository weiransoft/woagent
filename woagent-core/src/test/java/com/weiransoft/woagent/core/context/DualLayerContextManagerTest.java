package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;

class DualLayerContextManagerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private DualLayerContextManager contextManager;

    @BeforeEach
    public void setUp() {
        super.setUp();
    }

    @Test
    @DisplayName("验证全局上下文的获取或创建")
    void testGetOrCreateGlobalContext() {
        String userId = "user-123";
        
        StepVerifier.create(contextManager.getOrCreateGlobalContext(userId))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertEquals(1, context.getVersion());
                    assertNotNull(context.getUserProfile());
                    assertEquals(userId, context.getUserProfile().getUserId());
                })
                .verifyComplete();
                
        // Verify same instance is returned
        StepVerifier.create(contextManager.getOrCreateGlobalContext(userId))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertEquals(userId, context.getUserProfile().getUserId());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证任务上下文的获取或创建")
    void testGetOrCreateTaskContext() {
        String taskId = "task-123";
        
        StepVerifier.create(contextManager.getOrCreateTaskContext(taskId))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertEquals(1, context.getVersion());
                    assertEquals(taskId, context.getTaskId());
                })
                .verifyComplete();
                
        // Verify same instance is returned
        StepVerifier.create(contextManager.getOrCreateTaskContext(taskId))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertEquals(taskId, context.getTaskId());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证全局上下文和任务上下文的同步")
    void testSyncContexts() {
        String userId = "user-sync";
        String taskId = "task-sync";
        
        GlobalContext globalContext = contextManager.getOrCreateGlobalContext(userId).block();
        TaskContext taskContext = contextManager.getOrCreateTaskContext(taskId).block();
        
        long initialGlobalVersion = globalContext.getVersion();
        long initialTaskVersion = taskContext.getVersion();
        
        StepVerifier.create(contextManager.syncContexts(globalContext, taskContext))
                .verifyComplete();
                
        assertEquals(initialGlobalVersion + 1, globalContext.getVersion());
        assertEquals(initialTaskVersion + 1, taskContext.getVersion());
    }

    @Test
    @DisplayName("验证完整上下文的构建")
    void testBuildCompleteContext() {
        GlobalContext globalContext = new GlobalContext();
        TaskContext taskContext = new TaskContext();
        taskContext.setTaskId("task-build");
        
        StepVerifier.create(contextManager.buildCompleteContext(globalContext, taskContext))
                .assertNext(completeContext -> {
                    assertNotNull(completeContext);
                    assertEquals(globalContext, completeContext.getGlobalContext());
                    assertEquals(taskContext, completeContext.getTaskContext());
                    assertNotNull(completeContext.getBuildTime());
                })
                .verifyComplete();
    }
}
