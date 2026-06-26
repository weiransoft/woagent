package com.weiransoft.woagent.core.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 双层上下文管理器增强测试
 * 测试智能构建和按需构建功能
 */
@SpringBootTest
@ActiveProfiles("test")
class DualLayerContextManagerEnhancedTest {

    @Autowired
    private DualLayerContextManager contextManager;

    @Autowired
    private ContextFilter contextFilter;

    private GlobalContext globalContext;
    private TaskContext taskContext;

    @BeforeEach
    void setUp() {
        globalContext = new GlobalContext();
        taskContext = new TaskContext();
        
        // 初始化任务定义
        TaskDefinition taskDefinition = new TaskDefinition();
        taskDefinition.setTaskId("test-task");
        taskDefinition.setGoal("测试任务目标");
        taskDefinition.setTaskType(TaskType.TECHNICAL);
        taskContext.setTaskDefinition(taskDefinition);
    }

    @Test
    @DisplayName("验证智能构建完整上下文")
    void testBuildOptimizedContext() {
        StepVerifier.create(contextManager.buildOptimizedContext(globalContext, taskContext))
                .assertNext(completeContext -> {
                    assertNotNull(completeContext);
                    assertNotNull(completeContext.getGlobalContext());
                    assertNotNull(completeContext.getTaskContext());
                    assertNotNull(completeContext.getBuildTime());
                    
                    // 验证相关性评分已计算
                    assertTrue(completeContext.getRelevanceScore() >= 0.0);
                    assertTrue(completeContext.getRelevanceScore() <= 1.0);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证不同任务类型的智能构建")
    void testBuildOptimizedContextForDifferentTaskTypes() {
        // 测试技术任务
        taskContext.getTaskDefinition().setTaskType(TaskType.TECHNICAL);
        StepVerifier.create(contextManager.buildOptimizedContext(globalContext, taskContext))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertTrue(context.getRelevanceScore() >= 0.0);
                })
                .verifyComplete();
        
        // 测试创意任务
        taskContext.getTaskDefinition().setTaskType(TaskType.CREATIVE);
        StepVerifier.create(contextManager.buildOptimizedContext(globalContext, taskContext))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertTrue(context.getRelevanceScore() >= 0.0);
                })
                .verifyComplete();
        
        // 测试紧急任务
        taskContext.getTaskDefinition().setTaskType(TaskType.URGENT);
        StepVerifier.create(contextManager.buildOptimizedContext(globalContext, taskContext))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertTrue(context.getRelevanceScore() >= 0.0);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证标准任务类型的默认处理")
    void testBuildOptimizedContextWithNullTaskType() {
        // 设置任务类型为 null
        taskContext.setTaskDefinition(null);
        
        StepVerifier.create(contextManager.buildOptimizedContext(globalContext, taskContext))
                .assertNext(completeContext -> {
                    assertNotNull(completeContext);
                    // 验证使用默认任务类型 STANDARD
                    assertTrue(completeContext.getRelevanceScore() >= 0.0);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证传统构建方法仍然可用")
    void testBuildCompleteContext() {
        StepVerifier.create(contextManager.buildCompleteContext(globalContext, taskContext))
                .assertNext(completeContext -> {
                    assertNotNull(completeContext);
                    assertNotNull(completeContext.getGlobalContext());
                    assertNotNull(completeContext.getTaskContext());
                    assertNotNull(completeContext.getBuildTime());
                    // 传统方法不计算相关性评分
                    assertEquals(0.0, completeContext.getRelevanceScore());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证上下文过滤器的注入")
    void testContextFilterInjection() {
        assertNotNull(contextFilter);
    }

    @Test
    @DisplayName("验证智能构建不会修改原始上下文")
    void testBuildOptimizedContextDoesNotModifyOriginal() {
        GlobalContext originalGlobal = new GlobalContext();
        TaskContext originalTask = new TaskContext();
        
        TaskDefinition taskDefinition = new TaskDefinition();
        taskDefinition.setTaskType(TaskType.COMPLEX);
        originalTask.setTaskDefinition(taskDefinition);
        
        StepVerifier.create(contextManager.buildOptimizedContext(originalGlobal, originalTask))
                .assertNext(completeContext -> {
                    assertNotNull(completeContext);
                    
                    // 验证返回的是新的上下文对象
                    assertNotSame(originalGlobal, completeContext.getGlobalContext());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证相关性评分的合理性")
    void testRelevanceScoreReasonableness() {
        // 创建简单的上下文
        GlobalContext simpleGlobal = new GlobalContext();
        TaskContext simpleTask = new TaskContext();
        
        TaskDefinition taskDefinition = new TaskDefinition();
        taskDefinition.setTaskType(TaskType.SIMPLE);
        simpleTask.setTaskDefinition(taskDefinition);
        
        StepVerifier.create(contextManager.buildOptimizedContext(simpleGlobal, simpleTask))
                .assertNext(context -> {
                    // 验证相关性评分在合理范围内
                    assertTrue(context.getRelevanceScore() >= 0.0);
                    assertTrue(context.getRelevanceScore() <= 1.0);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证完整上下文的 getter 和 setter")
    void testCompleteContextGettersSetters() {
        CompleteContext context = new CompleteContext();
        
        GlobalContext global = new GlobalContext();
        TaskContext task = new TaskContext();
        
        context.setGlobalContext(global);
        context.setTaskContext(task);
        context.setBuildTime(java.time.Instant.now());
        context.setRelevanceScore(0.85);
        
        assertEquals(global, context.getGlobalContext());
        assertEquals(task, context.getTaskContext());
        assertNotNull(context.getBuildTime());
        assertEquals(0.85, context.getRelevanceScore(), 0.01);
    }

    @Test
    @DisplayName("验证上下文管理器创建全局上下文")
    void testGetOrCreateGlobalContext() {
        String userId = "test-user-" + System.currentTimeMillis();
        
        StepVerifier.create(contextManager.getOrCreateGlobalContext(userId))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertNotNull(context.getUserProfile());
                    assertEquals(userId, context.getUserProfile().getUserId());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证上下文管理器创建任务上下文")
    void testGetOrCreateTaskContext() {
        String taskId = "test-task-" + System.currentTimeMillis();
        
        StepVerifier.create(contextManager.getOrCreateTaskContext(taskId))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertEquals(taskId, context.getTaskId());
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证上下文同步")
    void testSyncContexts() {
        String userId = "user-sync-test";
        String taskId = "task-sync-test";
        
        GlobalContext global = contextManager.getOrCreateGlobalContext(userId).block();
        TaskContext task = contextManager.getOrCreateTaskContext(taskId).block();
        
        long initialGlobalVersion = global.getVersion();
        long initialTaskVersion = task.getVersion();
        
        StepVerifier.create(contextManager.syncContexts(global, task))
                .verifyComplete();
        
        // 验证版本号递增
        assertEquals(initialGlobalVersion + 1, global.getVersion());
        assertEquals(initialTaskVersion + 1, task.getVersion());
    }

    @Test
    @DisplayName("验证上下文更新")
    void testUpdateGlobalContext() {
        String userId = "user-update-test";
        
        StepVerifier.create(contextManager.updateGlobalContext(userId, context -> {
            context.getUserProfile().setBasicInfo(new BasicInfo());
        }))
                .assertNext(context -> {
                    assertNotNull(context);
                    assertEquals(2, context.getVersion()); // 初始版本 1 + 更新 1
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("验证上下文删除")
    void testDeleteGlobalContext() {
        String userId = "user-delete-test";
        
        // 先创建上下文
        contextManager.getOrCreateGlobalContext(userId).block();
        
        // 验证创建成功
        assertNotNull(contextManager.getOrCreateGlobalContext(userId).block());
        
        // 删除上下文
        StepVerifier.create(contextManager.deleteGlobalContext(userId))
                .verifyComplete();
    }

    @Test
    @DisplayName("验证上下文删除任务上下文")
    void testDeleteTaskContext() {
        String taskId = "task-delete-test";
        
        // 先创建上下文
        contextManager.getOrCreateTaskContext(taskId).block();
        
        // 删除上下文
        StepVerifier.create(contextManager.deleteTaskContext(taskId))
                .verifyComplete();
    }
}
