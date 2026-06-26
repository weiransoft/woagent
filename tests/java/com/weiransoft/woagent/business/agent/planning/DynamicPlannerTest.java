package com.weiransoft.woagent.business.agent.planning;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DynamicPlanner 单元测试
 *
 * 测试动态规划器的核心功能：
 * 1. 启发式任务分解
 * 2. 任务类型识别
 * 3. 执行计划生成
 *
 * @author 架构师
 * @version 1.0.0
 * @since 2026-04-14
 */
class DynamicPlannerTest {

    private DynamicPlanner dynamicPlanner;
    private DynamicPlanner.PlanContext planContext;

    /**
     * 测试前置设置
     */
    @BeforeEach
    void setUp() {
        // 创建模拟的LLMServiceManager（为null时使用启发式规划）
        dynamicPlanner = new DynamicPlanner(null);

        // 创建规划上下文
        planContext = new DynamicPlanner.PlanContext();
        planContext.setAgentId("test-agent");
        planContext.setSwarmId("test-swarm");

        // 设置可用工具
        java.util.Map<String, String> availableTools = new java.util.HashMap<>();
        availableTools.put("web_search", "联网搜索工具");
        availableTools.put("file_reader", "文件读取工具");
        availableTools.put("code_generator", "代码生成工具");
        planContext.setAvailableTools(availableTools);

        // 设置可用组件
        java.util.List<String> components = new java.util.ArrayList<>();
        components.add("TaskListManager");
        components.add("SwarmService");
        components.add("SkillExecutor");
        components.add("LLM");
        planContext.setAvailableComponents(components);
    }

    /**
     * 测试搜索类任务的规划
     */
    @Test
    @DisplayName("搜索类任务应该生成正确的执行步骤")
    void testSearchTaskPlanning() {
        String userInput = "帮我搜索一下 mRNA 疫苗的研发过程";

        DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(userInput, planContext).block();

        assertNotNull(plan, "执行计划不应为空");
        assertNotNull(plan.getSteps(), "步骤列表不应为空");
        assertFalse(plan.getSteps().isEmpty(), "步骤列表不应为空");

        // 验证任务类型
        assertEquals("SEARCH", plan.getTaskType(), "任务类型应为SEARCH");

        // 验证包含搜索步骤
        boolean hasSearchStep = plan.getSteps().stream()
            .anyMatch(step -> step.getAction() != null && step.getAction().contains("搜索"));
        assertTrue(hasSearchStep, "应包含搜索步骤");

        System.out.println("搜索任务规划结果:");
        System.out.println("任务类型: " + plan.getTaskType());
        System.out.println("步骤数量: " + plan.getSteps().size());
        plan.getSteps().forEach(step -> {
            System.out.println(String.format("  步骤%d: %s [%s]",
                step.getOrder(), step.getAction(), step.getTool() != null ? step.getTool() : step.getComponent()));
        });
    }

    /**
     * 测试报告生成类任务的规划
     */
    @Test
    @DisplayName("报告生成类任务应该生成正确的执行步骤")
    void testReportTaskPlanning() {
        String userInput = "帮我总结 mRNA 疫苗的内容，并生成报告";

        DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(userInput, planContext).block();

        assertNotNull(plan, "执行计划不应为空");
        assertNotNull(plan.getSteps(), "步骤列表不应为空");
        assertFalse(plan.getSteps().isEmpty(), "步骤列表不应为空");

        // 验证包含分析或报告步骤
        boolean hasAnalysisOrReportStep = plan.getSteps().stream()
            .anyMatch(step -> (step.getAction() != null &&
                (step.getAction().contains("分析") || step.getAction().contains("报告"))));
        assertTrue(hasAnalysisOrReportStep, "应包含分析或报告步骤");

        System.out.println("报告生成任务规划结果:");
        System.out.println("任务类型: " + plan.getTaskType());
        System.out.println("步骤数量: " + plan.getSteps().size());
        plan.getSteps().forEach(step -> {
            System.out.println(String.format("  步骤%d: %s", step.getOrder(), step.getAction()));
        });
    }

    /**
     * 测试任务创建类任务的规划
     */
    @Test
    @DisplayName("任务创建类任务应该正确识别")
    void testTaskCreationPlanning() {
        String userInput = "帮我创建一个任务，标题是学习 Java 编程";

        DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(userInput, planContext).block();

        assertNotNull(plan, "执行计划不应为空");
        assertEquals("CREATION", plan.getTaskType(), "任务类型应为CREATION");

        System.out.println("任务创建规划结果:");
        System.out.println("任务类型: " + plan.getTaskType());
        plan.getSteps().forEach(step -> {
            System.out.println(String.format("  步骤%d: %s [组件: %s]",
                step.getOrder(), step.getAction(), step.getComponent()));
        });
    }

    /**
     * 测试团队协作类任务的规划
     */
    @Test
    @DisplayName("团队协作类任务应该识别并规划团队沟通")
    void testCollaborationPlanning() {
        String userInput = "通知团队成员关于项目进度的更新";

        DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(userInput, planContext).block();

        assertNotNull(plan, "执行计划不应为空");
        assertTrue(plan.isRequiresCollaboration(), "应标记为需要团队协作");

        // 验证包含团队通知步骤
        boolean hasCollabStep = plan.getSteps().stream()
            .anyMatch(step -> step.getComponent() != null &&
                step.getComponent().equalsIgnoreCase("SwarmService"));
        assertTrue(hasCollabStep, "应包含SwarmService组件调用");

        System.out.println("团队协作任务规划结果:");
        System.out.println("需要协作: " + plan.isRequiresCollaboration());
        plan.getSteps().forEach(step -> {
            System.out.println(String.format("  步骤%d: %s [组件: %s]",
                step.getOrder(), step.getAction(), step.getComponent()));
        });
    }

    /**
     * 测试复杂任务的规划
     */
    @Test
    @DisplayName("复杂任务应该生成多个执行步骤")
    void testComplexTaskPlanning() {
        String userInput = "帮我查一下 mRNA 疫苗的研发过程，然后总结成报告，最后通知团队";

        DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(userInput, planContext).block();

        assertNotNull(plan, "执行计划不应为空");
        assertTrue(plan.getSteps().size() >= 2, "复杂任务应生成多个步骤");
        assertTrue(plan.isRequiresCollaboration(), "涉及通知应该需要团队协作");

        System.out.println("复杂任务规划结果:");
        System.out.println("任务类型: " + plan.getTaskType());
        System.out.println("需要协作: " + plan.isRequiresCollaboration());
        System.out.println("预估时长: " + plan.getEstimatedDurationMs() + "ms");
        System.out.println("步骤数量: " + plan.getSteps().size());
        plan.getSteps().forEach(step -> {
            System.out.println(String.format("  步骤%d: %s [%s]",
                step.getOrder(),
                step.getAction(),
                step.getTool() != null ? "工具:" + step.getTool() :
                    (step.getComponent() != null ? "组件:" + step.getComponent() : "")));
        });
    }

    /**
     * 测试计划缓存机制
     */
    @Test
    @DisplayName("相同任务应该使用缓存的计划")
    void testPlanCaching() {
        String userInput = "搜索关于人工智能的最新进展";

        // 第一次规划
        DynamicPlanner.ExecutionPlan plan1 = dynamicPlanner.plan(userInput, planContext).block();

        // 第二次规划（应该使用缓存）
        DynamicPlanner.ExecutionPlan plan2 = dynamicPlanner.plan(userInput, planContext).block();

        assertNotNull(plan1, "第一次计划不应为空");
        assertNotNull(plan2, "第二次计划不应为空");
        assertEquals(plan1.getPlanId(), plan2.getPlanId(), "相同输入应生成相同计划ID（使用缓存）");
    }

    /**
     * 测试计划依赖关系生成
     */
    @Test
    @DisplayName("多步骤计划应该生成正确的依赖关系")
    void testDependencyGeneration() {
        String userInput = "搜索信息，分析内容，生成报告";

        DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(userInput, planContext).block();

        assertNotNull(plan, "执行计划不应为空");
        assertNotNull(plan.getDependencies(), "依赖关系不应为空");

        // 验证依赖关系不为空（除了第一个步骤）
        if (plan.getSteps().size() > 1) {
            assertFalse(plan.getDependencies().isEmpty(), "多步骤应有依赖关系");
        }

        System.out.println("依赖关系:");
        plan.getDependencies().forEach((stepId, deps) -> {
            System.out.println("  " + stepId + " -> " + deps);
        });
    }
}