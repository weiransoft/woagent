package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.prompt.TokenBudgetManager;
import com.weiransoft.woagent.core.prompt.TaskType;
import org.junit.jupiter.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ProgressiveContextLoader 渐进式上下文加载器测试
 * 测试三层加载策略：Metadata（元数据层）、Instruction（指令层）、Resource（资源层）
 *
 * 测试覆盖：
 * - PCL-001: 三层上下文加载（基本功能）
 * - PCL-002: 元数据层加载
 * - PCL-003: 指令层加载
 * - PCL-004: 资源层加载
 * - PCL-005: Token预算限制
 * - PCL-006: 空上下文处理
 * - PCL-007: 复杂任务上下文加载
 * - PCL-008: 预算分配计算
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("ProgressiveContextLoader 渐进式上下文加载器测试")
public class ProgressiveContextLoaderTest {

    private static final Logger log = LoggerFactory.getLogger(ProgressiveContextLoaderTest.class);

    private ProgressiveContextLoader loader;
    private ContextFilter contextFilter;
    private TokenBudgetManager tokenBudgetManager;

    @BeforeAll
    void setUp() {
        contextFilter = new ContextFilter();
        tokenBudgetManager = new TokenBudgetManager();
        loader = new ProgressiveContextLoader(contextFilter, tokenBudgetManager);
    }

    @Test
    @Order(1)
    @DisplayName("PCL-001: 三层上下文加载（基本功能）")
    void testLoadLayers_BasicFunctionality() {
        TaskContext taskContext = createBasicTaskContext();
        TaskType taskType = TaskType.STANDARD;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(taskContext, taskType);

        assertNotNull(layers);
        assertNotNull(layers.getMetadata());
        assertNotNull(layers.getInstruction());
        assertNotNull(layers.getResource());
        assertEquals("STANDARD", layers.getTaskType());
        assertTrue(layers.getTotalBudget() > 0);

        log.info("三层上下文加载成功 - 总预算: {}, 元数据: {}, 指令: {}, 资源: {}",
                layers.getTotalBudget(),
                layers.getMetadata().getEstimatedTokens(),
                layers.getInstruction().getEstimatedTokens(),
                layers.getResource().getEstimatedTokens());
    }

    @Test
    @Order(2)
    @DisplayName("PCL-002: 元数据层加载")
    void testMetadataLayerLoading() {
        TaskContext taskContext = createBasicTaskContext();
        TaskType taskType = TaskType.STANDARD;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(taskContext, taskType);
        ProgressiveContextLoader.MetadataLayer metadata = layers.getMetadata();

        assertNotNull(metadata);
        assertNotNull(metadata.getEntries());
        assertTrue(metadata.getEstimatedTokens() >= 0);

        // 验证元数据条目
        for (ProgressiveContextLoader.MetadataEntry entry : metadata.getEntries()) {
            assertNotNull(entry.getKey());
            assertNotNull(entry.getValue());
            assertTrue(entry.getEstimatedTokens() >= 0);
            log.debug("元数据条目 - key: {}, value长度: {}, tokens: {}",
                    entry.getKey(), entry.getValue().length(), entry.getEstimatedTokens());
        }

        log.info("元数据层加载完成 - 条目数: {}, tokens: {}",
                metadata.getEntries().size(), metadata.getEstimatedTokens());
    }

    @Test
    @Order(3)
    @DisplayName("PCL-003: 指令层加载")
    void testInstructionLayerLoading() {
        TaskContext taskContext = createBasicTaskContext();
        TaskType taskType = TaskType.STANDARD;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(taskContext, taskType);
        ProgressiveContextLoader.InstructionLayer instruction = layers.getInstruction();

        assertNotNull(instruction);
        assertNotNull(instruction.getEntries());

        // 验证指令条目
        for (ProgressiveContextLoader.InstructionEntry entry : instruction.getEntries()) {
            assertNotNull(entry.getKey());
            assertNotNull(entry.getContent());
            assertTrue(entry.getEstimatedTokens() >= 0);
            log.debug("指令条目 - key: {}, content长度: {}, tokens: {}",
                    entry.getKey(), entry.getContent().length(), entry.getEstimatedTokens());
        }

        log.info("指令层加载完成 - 条目数: {}, tokens: {}",
                instruction.getEntries().size(), instruction.getEstimatedTokens());
    }

    @Test
    @Order(4)
    @DisplayName("PCL-004: 资源层加载")
    void testResourceLayerLoading() {
        TaskContext taskContext = createBasicTaskContext();
        TaskType taskType = TaskType.STANDARD;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(taskContext, taskType);
        ProgressiveContextLoader.ResourceLayer resource = layers.getResource();

        assertNotNull(resource);
        assertNotNull(resource.getEntries());

        // 验证资源条目
        for (ProgressiveContextLoader.ResourceEntry entry : resource.getEntries()) {
            assertNotNull(entry.getKey());
            assertNotNull(entry.getContent());
            assertTrue(entry.getEstimatedTokens() >= 0);
            log.debug("资源条目 - key: {}, content长度: {}, tokens: {}",
                    entry.getKey(), entry.getContent().length(), entry.getEstimatedTokens());
        }

        log.info("资源层加载完成 - 条目数: {}, tokens: {}",
                resource.getEntries().size(), resource.getEstimatedTokens());
    }

    @Test
    @Order(5)
    @DisplayName("PCL-005: Token预算限制")
    void testTokenBudgetLimitation() {
        TaskContext taskContext = createComplexTaskContext();
        TaskType taskType = TaskType.COMPLEX;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(taskContext, taskType);

        int totalTokens = layers.getTotalEstimatedTokens();
        int budget = layers.getTotalBudget();

        // 实际使用的token不应超过预算
        assertTrue(totalTokens <= budget,
                String.format("实际token数 %d 不应超过预算 %d", totalTokens, budget));

        // 元数据层Token估算
        int metadataTokens = layers.getMetadata().getEstimatedTokens();
        int instructionTokens = layers.getInstruction().getEstimatedTokens();
        int resourceTokens = layers.getResource().getEstimatedTokens();

        log.info("Token预算验证 - 总预算: {}, 实际使用: {}, 元数据: {}, 指令: {}, 资源: {}",
                budget, totalTokens, metadataTokens, instructionTokens, resourceTokens);
    }

    @Test
    @Order(6)
    @DisplayName("PCL-006: 空上下文处理")
    void testEmptyContextHandling() {
        TaskContext emptyContext = new TaskContext();
        TaskType taskType = TaskType.STANDARD;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(emptyContext, taskType);

        assertNotNull(layers);
        assertNotNull(layers.getMetadata());
        assertNotNull(layers.getInstruction());
        assertNotNull(layers.getResource());

        // 空上下文应该返回空层
        assertEquals(0, layers.getMetadata().getEntries().size());
        assertEquals(0, layers.getInstruction().getEntries().size());
        assertEquals(0, layers.getResource().getEntries().size());

        log.info("空上下文处理测试通过");
    }

    @Test
    @Order(7)
    @DisplayName("PCL-007: 复杂任务上下文加载")
    void testComplexTaskContextLoading() {
        TaskContext complexContext = createComplexTaskContext();
        TaskType taskType = TaskType.COMPLEX;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(complexContext, taskType);

        assertNotNull(layers);
        assertEquals("COMPLEX", layers.getTaskType());

        // 复杂任务应该有更多的内容
        assertTrue(layers.getMetadata().getEntries().size() > 0,
                "复杂任务应该有元数据条目");

        log.info("复杂任务上下文加载完成 - 元数据条目: {}, 指令条目: {}, 资源条目: {}",
                layers.getMetadata().getEntries().size(),
                layers.getInstruction().getEntries().size(),
                layers.getResource().getEntries().size());
    }

    @Test
    @Order(8)
    @DisplayName("PCL-008: 预算分配计算")
    void testBudgetAllocationCalculation() {
        TaskContext taskContext = createBasicTaskContext();
        TaskType taskType = TaskType.STANDARD;

        ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(taskContext, taskType);

        int totalBudget = layers.getTotalBudget();

        // 验证预算分配比例约为 10:40:50
        int metadataTokens = layers.getMetadata().getEstimatedTokens();
        int instructionTokens = layers.getInstruction().getEstimatedTokens();
        int resourceTokens = layers.getResource().getEstimatedTokens();

        double metadataRatio = (double) metadataTokens / totalBudget;
        double instructionRatio = (double) instructionTokens / totalBudget;
        double resourceRatio = (double) resourceTokens / totalBudget;

        log.info("预算分配比例 - 元数据: {}, 指令: {}, 资源: {}",
                String.format("%.2f", metadataRatio),
                String.format("%.2f", instructionRatio),
                String.format("%.2f", resourceRatio));

        // 元数据层占比应该在合理范围内（10%左右或更少）
        assertTrue(metadataRatio <= 0.20,
                String.format("元数据层占比 %.2f 超过 20%%", metadataRatio));

        log.info("预算分配计算测试通过");
    }

    @Test
    @Order(9)
    @DisplayName("PCL-009: 多任务类型支持")
    void testMultipleTaskTypes() {
        TaskContext taskContext = createBasicTaskContext();

        // 测试所有任务类型
        for (TaskType taskType : TaskType.values()) {
            ProgressiveContextLoader.ContextLayers layers = loader.loadLayers(taskContext, taskType);

            assertNotNull(layers);
            assertEquals(taskType.name(), layers.getTaskType());

            log.debug("任务类型 {} 加载成功，预算: {}",
                    taskType, layers.getTotalBudget());
        }

        log.info("多任务类型支持测试通过");
    }

    /**
     * 创建基本任务上下文
     */
    private TaskContext createBasicTaskContext() {
        TaskContext context = new TaskContext();

        TaskDefinition taskDef = new TaskDefinition();
        taskDef.setTaskId("test-task-001");
        taskDef.setTaskType(com.weiransoft.woagent.core.context.TaskType.STANDARD);
        taskDef.setGoal("这是一个测试任务");
        taskDef.setRequirements("测试要求内容");
        taskDef.setConstraints("测试约束内容");
        context.setTaskDefinition(taskDef);

        WorkingMemory workingMemory = new WorkingMemory();
        workingMemory.setTaskId("test-task-001");

        List<ThoughtRecord> thoughts = new ArrayList<>();
        ThoughtRecord thought1 = new ThoughtRecord();
        thought1.setInput("思考输入1");
        thought1.setOutput("思考输出1");
        thoughts.add(thought1);

        ThoughtRecord thought2 = new ThoughtRecord();
        thought2.setInput("思考输入2");
        thought2.setOutput("思考输出2");
        thoughts.add(thought2);

        workingMemory.setThoughtHistory(thoughts);

        List<IntermediateResult> results = new ArrayList<>();
        IntermediateResult result1 = new IntermediateResult();
        result1.setContent("中间结果1的内容");
        results.add(result1);

        IntermediateResult result2 = new IntermediateResult();
        result2.setContent("中间结果2的内容");
        results.add(result2);

        workingMemory.setIntermediateResults(results);

        context.setWorkingMemory(workingMemory);

        return context;
    }

    /**
     * 创建复杂任务上下文
     */
    private TaskContext createComplexTaskContext() {
        TaskContext context = new TaskContext();

        TaskDefinition taskDef = new TaskDefinition();
        taskDef.setTaskId("complex-task-001");
        taskDef.setTaskType(com.weiransoft.woagent.core.context.TaskType.COMPLEX);
        taskDef.setGoal("这是一个复杂的测试任务，需要更多的上下文来理解任务目标和约束条件");
        taskDef.setRequirements("这是详细的要求列表，包含多个需求的描述，每个需求都有具体的实现细节和验收标准");
        taskDef.setConstraints("这是详细的约束列表，包含时间约束、资源约束、质量约束等多个方面的限制条件");

        // 添加更长的内容
        StringBuilder longContent = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            longContent.append("这是补充的内容段落").append(i).append("。");
        }
        taskDef.setRequirements(taskDef.getRequirements() + "\n" + longContent);

        context.setTaskDefinition(taskDef);

        WorkingMemory workingMemory = new WorkingMemory();
        workingMemory.setTaskId("complex-task-001");

        // 添加多个思考记录
        List<ThoughtRecord> thoughts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ThoughtRecord thought = new ThoughtRecord();
            thought.setInput("复杂思考输入 " + i);
            thought.setOutput("复杂思考输出，包含详细的推理过程和中间结论 " + i);
            thoughts.add(thought);
        }
        workingMemory.setThoughtHistory(thoughts);

        // 添加多个中间结果
        List<IntermediateResult> results = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            IntermediateResult result = new IntermediateResult();
            result.setContent("复杂中间结果 " + i + "，包含详细的执行结果和数据分析");
            results.add(result);
        }
        workingMemory.setIntermediateResults(results);

        context.setWorkingMemory(workingMemory);

        return context;
    }
}