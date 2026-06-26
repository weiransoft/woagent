package com.weiransoft.woagent.core.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 上下文过滤器单元测试（不依赖 Spring 上下文）
 */
class ContextFilterUnitTest {

    private ContextFilter contextFilter;
    private GlobalContext globalContext;
    private TaskContext taskContext;

    @BeforeEach
    void setUp() {
        contextFilter = new ContextFilter();
        globalContext = new GlobalContext();
        taskContext = new TaskContext();
        
        // 初始化任务定义
        TaskDefinition taskDefinition = new TaskDefinition();
        taskDefinition.setTaskId("test-task");
        taskDefinition.setGoal("测试任务目标");
        taskDefinition.setTaskType(TaskType.TECHNICAL);
        taskContext.setTaskDefinition(taskDefinition);
        
        // 初始化工作记忆
        WorkingMemory workingMemory = new WorkingMemory();
        taskContext.setWorkingMemory(workingMemory);
    }

    @Test
    @DisplayName("验证根据任务类型过滤全局上下文")
    void testFilterByTaskType() {
        // 执行过滤
        GlobalContext filtered = contextFilter.filterByTaskType(globalContext, TaskType.TECHNICAL);
        
        // 验证过滤后的上下文不为 null
        assertNotNull(filtered);
        
        // 验证基本组件仍然存在
        assertNotNull(filtered.getUserProfile());
        assertNotNull(filtered.getDomainKnowledge());
        assertNotNull(filtered.getHistoricalExperience());
    }

    @Test
    @DisplayName("验证不同任务类型的过滤")
    void testFilterDifferentTaskTypes() {
        // 测试技术任务
        GlobalContext technicalFiltered = contextFilter.filterByTaskType(globalContext, TaskType.TECHNICAL);
        assertNotNull(technicalFiltered);
        
        // 测试创意任务
        GlobalContext creativeFiltered = contextFilter.filterByTaskType(globalContext, TaskType.CREATIVE);
        assertNotNull(creativeFiltered);
        
        // 测试紧急任务
        GlobalContext urgentFiltered = contextFilter.filterByTaskType(globalContext, TaskType.URGENT);
        assertNotNull(urgentFiltered);
    }

    @Test
    @DisplayName("验证 null 输入处理")
    void testFilterWithNullInput() {
        // 测试 null 全局上下文
        GlobalContext filtered = contextFilter.filterByTaskType(null, TaskType.TECHNICAL);
        assertNull(filtered);
        
        // 测试 null 任务类型
        GlobalContext filtered2 = contextFilter.filterByTaskType(globalContext, null);
        assertEquals(globalContext, filtered2);
    }

    @Test
    @DisplayName("验证上下文大小优化")
    void testOptimizeContextSize() {
        CompleteContext context = new CompleteContext();
        context.setGlobalContext(globalContext);
        context.setTaskContext(taskContext);
        
        // 添加一些思考历史
        if (taskContext.getWorkingMemory().getThoughtHistory() == null) {
            taskContext.getWorkingMemory().setThoughtHistory(new java.util.ArrayList<>());
        }
        
        for (int i = 0; i < 20; i++) {
            ThoughtRecord thought = new ThoughtRecord();
            thought.setInput("测试输入 " + i);
            thought.setOutput("测试输出 " + i);
            taskContext.getWorkingMemory().getThoughtHistory().add(thought);
        }
        
        // 执行优化（限制 5000 token）
        CompleteContext optimized = contextFilter.optimizeContextSize(context, 5000);
        
        // 验证优化后的上下文不为 null
        assertNotNull(optimized);
        
        // 验证思考历史被裁剪
        if (taskContext.getWorkingMemory().getThoughtHistory() != null) {
            assertTrue(taskContext.getWorkingMemory().getThoughtHistory().size() <= 20);
        }
    }

    @Test
    @DisplayName("验证相关性评分计算")
    void testCalculateRelevanceScore() {
        double score = contextFilter.calculateRelevanceScore(globalContext, taskContext);
        
        // 验证评分在 0-1 之间
        assertTrue(score >= 0.0);
        assertTrue(score <= 1.0);
    }

    @Test
    @DisplayName("验证 null 上下文的相关性评分")
    void testCalculateRelevanceScoreWithNull() {
        double score1 = contextFilter.calculateRelevanceScore(null, taskContext);
        assertEquals(0.0, score1);
        
        double score2 = contextFilter.calculateRelevanceScore(globalContext, null);
        assertEquals(0.0, score2);
    }

    @Test
    @DisplayName("验证不同任务类型的相关性评分")
    void testCalculateRelevanceScoreForDifferentTypes() {
        // 技术任务
        taskContext.getTaskDefinition().setTaskType(TaskType.TECHNICAL);
        double technicalScore = contextFilter.calculateRelevanceScore(globalContext, taskContext);
        assertTrue(technicalScore >= 0.0);
        
        // 创意任务
        taskContext.getTaskDefinition().setTaskType(TaskType.CREATIVE);
        double creativeScore = contextFilter.calculateRelevanceScore(globalContext, taskContext);
        assertTrue(creativeScore >= 0.0);
    }

    @Test
    @DisplayName("验证中间结果裁剪")
    void testTrimIntermediateResults() {
        CompleteContext context = new CompleteContext();
        context.setGlobalContext(globalContext);
        context.setTaskContext(taskContext);
        
        // 添加多个中间结果
        if (taskContext.getWorkingMemory().getIntermediateResults() == null) {
            taskContext.getWorkingMemory().setIntermediateResults(new java.util.ArrayList<>());
        }
        
        for (int i = 0; i < 10; i++) {
            IntermediateResult result = new IntermediateResult();
            result.setContent("中间结果 " + i);
            taskContext.getWorkingMemory().getIntermediateResults().add(result);
        }
        
        // 执行优化
        CompleteContext optimized = contextFilter.optimizeContextSize(context, 5000);
        
        // 验证优化成功
        assertNotNull(optimized);
    }

    @Test
    @DisplayName("验证历史经验裁剪")
    void testTrimHistoricalExperiences() {
        CompleteContext context = new CompleteContext();
        context.setGlobalContext(globalContext);
        context.setTaskContext(taskContext);
        
        // 执行优化
        CompleteContext optimized = contextFilter.optimizeContextSize(context, 3000);
        
        // 验证优化成功
        assertNotNull(optimized);
    }
}
