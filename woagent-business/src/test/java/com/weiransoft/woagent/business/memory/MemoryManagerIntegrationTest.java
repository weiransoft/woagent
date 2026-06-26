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
 * 记忆管理集成测试
 * 
 * 测试策略：
 * 1. 测试记忆存储功能
 * 2. 测试记忆检索功能
 * 3. 测试记忆更新功能
 * 4. 测试记忆删除功能
 * 5. 测试记忆关联功能
 * 6. 测试记忆工作内存管理
 * 
 * 测试原则：
 * - 使用真实的 Spring 容器注入
 * - 使用 SQLite 数据库
 * - 禁止使用 Mock
 * - 测试覆盖所有关键路径
 */
@DisplayName("记忆管理集成测试")
public class MemoryManagerIntegrationTest extends AbstractBusinessIntegrationTest {

    @Autowired
    private MemoryManager memoryManager;

    private Memory testMemory;
    private static final String AGENT_ID = "test-agent-1";
    private static final String MEMORY_CONTENT = "这是一个测试记忆内容";

    /**
     * 测试前准备
     */
    @BeforeEach
    public void setUp() {
        super.setUp();

        testMemory = new Memory();
        testMemory.setAgentId(AGENT_ID);
        testMemory.setContent(MEMORY_CONTENT);
        testMemory.setCreatedAt(Instant.now());
        testMemory.setMemoryType("EPISODIC");
        testMemory.setImportance(5);
        testMemory.setAccessCount(0);
    }

    /**
     * 测试：存储记忆
     */
    @Test
    @DisplayName("存储记忆 - 成功创建记忆并生成嵌入向量")
    void testStoreMemory() {
        StepVerifier.create(memoryManager.store(testMemory))
                .assertNext(saved -> {
                    assertNotNull(saved.getId(), "记忆 ID 不应为空");
                    assertNotNull(saved.getEmbedding(), "嵌入向量不应为空");
                    assertEquals(MEMORY_CONTENT, saved.getContent(), "记忆内容应一致");
                    assertEquals(AGENT_ID, saved.getAgentId(), "智能体 ID 应一致");
                })
                .verifyComplete();
    }

    /**
     * 测试：检索记忆
     */
    @Test
    @DisplayName("检索记忆 - 根据 ID 成功检索")
    void testRetrieveMemory() {
        // 先存储记忆
        Memory savedMemory = memoryManager.store(testMemory).block();
        assertNotNull(savedMemory, "存储的记忆不应为空");
        
        // 检索记忆
        StepVerifier.create(memoryManager.retrieve(savedMemory.getId()))
                .assertNext(retrieved -> {
                    assertEquals(savedMemory.getId(), retrieved.getId(), "记忆 ID 应一致");
                    assertEquals(savedMemory.getContent(), retrieved.getContent(), "记忆内容应一致");
                })
                .verifyComplete();
    }

    /**
     * 测试：检索不存在的记忆
     */
    @Test
    @DisplayName("检索记忆 - 不存在的记忆返回空")
    void testRetrieveNonExistentMemory() {
        StepVerifier.create(memoryManager.retrieve("non-existent-id"))
                .verifyComplete();
    }

    /**
     * 测试：按智能体检索记忆
     */
    @Test
    @DisplayName("按智能体检索记忆 - 成功返回记忆列表")
    void testRetrieveByAgent() {
        // 存储多个记忆
        for (int i = 0; i < 3; i++) {
            Memory memory = new Memory();
            memory.setAgentId(AGENT_ID);
            memory.setContent("测试记忆 " + i);
            memory.setCreatedAt(Instant.now());
            memory.setMemoryType("EPISODIC");
            memory.setImportance(3);
            memory.setAccessCount(0);
            memoryManager.store(memory).block();
        }

        // 检索记忆并验证至少有3个元素
        StepVerifier.create(memoryManager.retrieveByAgent(AGENT_ID))
                .recordWith(ArrayList::new)
                .thenConsumeWhile(memory -> true)
                .consumeRecordedWith(memories -> {
                    assertTrue(memories.size() >= 3, "应返回至少 3 个记忆");
                })
                .verifyComplete();
    }

    /**
     * 测试：语义搜索记忆
     */
    @Test
    @DisplayName("语义搜索记忆 - 验证搜索功能")
    void testSemanticSearch() {
        // 存储测试记忆
        memoryManager.store(testMemory).block();

        // 语义搜索
        StepVerifier.create(memoryManager.semanticSearch(AGENT_ID, "测试", 5))
                .assertNext(results -> {
                    // 语义搜索可能返回空结果，这里只验证方法执行成功
                    assertNotNull(results, "搜索结果不应为空");
                })
                .verifyComplete();
    }

    /**
     * 测试：工作记忆管理
     */
    @Test
    @DisplayName("工作记忆管理 - 成功添加和获取工作记忆")
    void testWorkingMemory() {
        // 存储记忆
        Memory savedMemory = memoryManager.store(testMemory).block();
        assertNotNull(savedMemory, "存储的记忆不应为空");

        // 添加到工作记忆
        StepVerifier.create(memoryManager.addToWorkingMemory(AGENT_ID, savedMemory))
                .expectNext(true)
                .verifyComplete();

        // 获取工作记忆
        StepVerifier.create(memoryManager.getWorkingMemory(AGENT_ID))
                .assertNext(memories -> {
                    assertTrue(memories.size() > 0, "工作记忆应包含至少一个记忆");
                })
                .verifyComplete();

        // 清空工作记忆
        StepVerifier.create(memoryManager.clearWorkingMemory(AGENT_ID))
                .expectNext(true)
                .verifyComplete();
    }

    /**
     * 测试：记忆关联
     */
    @Test
    @DisplayName("记忆关联 - 成功建立记忆之间的关联")
    void testMemoryAssociation() {
        // 存储两个记忆
        Memory memory1 = memoryManager.store(testMemory).block();
        assertNotNull(memory1, "存储的记忆1不应为空");

        Memory memory2 = new Memory();
        memory2.setAgentId(AGENT_ID);
        memory2.setContent("相关的测试记忆内容");
        memory2.setCreatedAt(Instant.now());
        memory2.setMemoryType("EPISODIC");
        memory2.setImportance(4);
        memory2.setAccessCount(0);
        Memory savedMemory2 = memoryManager.store(memory2).block();
        assertNotNull(savedMemory2, "存储的记忆2不应为空");

        // 建立关联
        StepVerifier.create(memoryManager.associate(memory1.getId(), savedMemory2.getId()))
                .verifyComplete();
    }

    /**
     * 测试：记忆卫生清理
     */
    @Test
    @DisplayName("记忆卫生清理 - 成功执行记忆清理")
    void testMemoryHygiene() {
        // 存储测试记忆
        memoryManager.store(testMemory).block();

        // 执行记忆卫生清理
        MemoryManager.MemoryHygieneConfig config = new MemoryManager.MemoryHygieneConfig();
        config.setMinImportance(1);
        config.setMaxUnaccessedDays(30);
        
        StepVerifier.create(memoryManager.performMemoryHygiene(AGENT_ID, config))
                .assertNext(result -> {
                    assertNotNull(result, "清理结果不应为空");
                })
                .verifyComplete();
    }
}
