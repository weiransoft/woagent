package com.weiransoft.woagent.business.memory;

import com.weiransoft.woagent.business.AbstractBusinessIntegrationTest;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.MemoryManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 记忆与上下文管理集成测试
 * 
 * 测试策略：
 * 1. 记忆存储与上下文管理集成
 * 2. 记忆检索与上下文更新
 * 3. 语义搜索与上下文相关度
 * 4. 工作记忆与长期记忆交互
 * 5. 记忆关联与上下文增强
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 使用 SQLite 数据库
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("记忆与上下文管理集成测试")
public class MemoryContextIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private MemoryManager memoryManager;

    private static final String AGENT_ID = "test-agent-1";

    /**
     * 测试前准备
     */
    @BeforeEach
    public void setUp() {
        super.setUp();
        // 清理工作记忆
        memoryManager.clearWorkingMemory(AGENT_ID).block();
    }

    /**
     * 测试：记忆存储与上下文管理集成
     */
    @Test
    @DisplayName("记忆存储与上下文管理集成 - 成功存储记忆并更新上下文")
    void testMemoryStorageWithContext() {
        // 存储情景记忆
        StepVerifier.create(memoryManager.storeEpisodic(AGENT_ID, "测试记忆 1", "这是第一个测试记忆"))
                .assertNext(stored -> {
                    assertNotNull(stored, "存储的记忆不应为空");
                    assertNotNull(stored.getId(), "记忆 ID 不应为空");
                })
                .verifyComplete();

        // 创建工作记忆
        Memory workingMemory = new Memory();
        workingMemory.setAgentId(AGENT_ID);
        workingMemory.setMemoryType("WORKING");
        workingMemory.setContent("工作记忆内容");
        workingMemory.setCreatedAt(Instant.now());

        // 添加到工作记忆
        StepVerifier.create(memoryManager.addToWorkingMemory(AGENT_ID, workingMemory))
                .expectNext(true)
                .verifyComplete();

        // 验证工作记忆
        StepVerifier.create(memoryManager.getWorkingMemory(AGENT_ID))
                .assertNext(memories -> {
                    assertNotNull(memories, "工作记忆不应为空");
                    assertFalse(memories.isEmpty(), "工作记忆不应为空列表");
                })
                .verifyComplete();
    }

    /**
     * 测试：记忆检索与上下文更新
     */
    @Test
    @DisplayName("记忆检索与上下文更新 - 成功检索记忆并更新上下文")
    void testMemoryRetrievalWithContext() {
        // 存储多个记忆
        for (int i = 0; i < 3; i++) {
            memoryManager.storeEpisodic(AGENT_ID, "测试记忆 " + i, "这是第 " + i + " 个测试记忆").block();
        }

        // 检索记忆
        StepVerifier.create(memoryManager.retrieveByAgent(AGENT_ID))
                .recordWith(ArrayList::new)
                .thenConsumeWhile(memory -> true)
                .consumeRecordedWith(memories -> {
                    assertTrue(memories.size() >= 3, "应返回至少 3 个记忆");
                })
                .verifyComplete();

        // 创建工作记忆
        Memory workingMemory = new Memory();
        workingMemory.setAgentId(AGENT_ID);
        workingMemory.setMemoryType("WORKING");
        workingMemory.setContent("最后检索时间: " + Instant.now());
        workingMemory.setCreatedAt(Instant.now());

        // 添加到工作记忆
        StepVerifier.create(memoryManager.addToWorkingMemory(AGENT_ID, workingMemory))
                .expectNext(true)
                .verifyComplete();
    }

    /**
     * 测试：语义搜索与上下文相关度
     */
    @Test
    @DisplayName("语义搜索与上下文相关度 - 成功进行语义搜索")
    void testSemanticSearchWithContext() {
        // 存储测试记忆
        memoryManager.storeEpisodic(AGENT_ID, "Java 是一种面向对象的编程语言", "技术记忆").block();
        memoryManager.storeEpisodic(AGENT_ID, "我们需要开发一个新的电子商务平台", "业务记忆").block();

        // 执行语义搜索
        StepVerifier.create(memoryManager.semanticSearch(AGENT_ID, "编程语言", 5))
                .assertNext(results -> {
                    assertNotNull(results, "搜索结果不应为空");
                })
                .verifyComplete();

        // 执行另一个语义搜索
        StepVerifier.create(memoryManager.semanticSearch(AGENT_ID, "电子商务", 5))
                .assertNext(results -> {
                    assertNotNull(results, "搜索结果不应为空");
                })
                .verifyComplete();
    }

    /**
     * 测试：工作记忆与长期记忆交互
     */
    @Test
    @DisplayName("工作记忆与长期记忆交互 - 成功在工作记忆和长期记忆之间交互")
    void testWorkingMemoryWithLongTermMemory() {
        // 创建工作记忆
        Memory workingMemory = new Memory();
        workingMemory.setAgentId(AGENT_ID);
        workingMemory.setMemoryType("WORKING");
        workingMemory.setContent("当前任务: 开发新功能, 截止日期: 2024-12-31");
        workingMemory.setCreatedAt(Instant.now());

        // 添加到工作记忆
        StepVerifier.create(memoryManager.addToWorkingMemory(AGENT_ID, workingMemory))
                .expectNext(true)
                .verifyComplete();

        // 获取工作记忆
        StepVerifier.create(memoryManager.getWorkingMemory(AGENT_ID))
                .assertNext(memories -> {
                    assertNotNull(memories, "工作记忆不应为空");
                    assertFalse(memories.isEmpty(), "工作记忆不应为空列表");
                })
                .verifyComplete();

        // 清理工作记忆
        StepVerifier.create(memoryManager.clearWorkingMemory(AGENT_ID))
                .expectNext(true)
                .verifyComplete();

        // 验证工作记忆已清理
        StepVerifier.create(memoryManager.getWorkingMemory(AGENT_ID))
                .assertNext(memories -> {
                    assertNotNull(memories, "工作记忆不应为空");
                    assertTrue(memories.isEmpty(), "工作记忆应为空列表");
                })
                .verifyComplete();
    }

    /**
     * 测试：记忆关联与上下文增强
     */
    @Test
    @DisplayName("记忆关联与上下文增强 - 成功创建记忆关联")
    void testMemoryAssociationWithContext() {
        // 存储两个记忆
        Memory stored1 = memoryManager.storeEpisodic(AGENT_ID, "记忆 1", "这是第一个记忆").block();
        Memory stored2 = memoryManager.storeEpisodic(AGENT_ID, "记忆 2", "这是第二个记忆").block();

        assertNotNull(stored1, "第一个记忆应存储成功");
        assertNotNull(stored2, "第二个记忆应存储成功");

        // 创建记忆关联
        StepVerifier.create(memoryManager.associate(stored1.getId(), stored2.getId()))
                .verifyComplete();

        // 执行记忆卫生
        MemoryManager.MemoryHygieneConfig config = new MemoryManager.MemoryHygieneConfig();
        StepVerifier.create(memoryManager.performMemoryHygiene(AGENT_ID, config))
                .assertNext(result -> {
                    assertNotNull(result, "记忆卫生结果不应为空");
                })
                .verifyComplete();
    }
}
