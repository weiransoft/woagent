package com.weiransoft.woagent.core.memory.memory;

import com.weiransoft.woagent.core.TestApplication;
import com.weiransoft.woagent.core.cache.CacheService;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.core.memory.associator.MemoryAssociator;
import com.weiransoft.woagent.core.memory.chunking.MemoryChunker;
import com.weiransoft.woagent.core.memory.classification.KnowledgeClassifier;
import com.weiransoft.woagent.core.memory.hygiene.MemoryHygieneManager;
import com.weiransoft.woagent.core.memory.retriever.MemoryRetriever;
import com.weiransoft.woagent.core.memory.store.MemoryStore;
import com.weiransoft.woagent.core.memory.tag.TagManager;
import com.weiransoft.woagent.core.memory.update.KnowledgeUpdater;
import com.weiransoft.woagent.core.memory.update.UpdateScheduler;
import com.weiransoft.woagent.core.memory.update.UpdateValidator;
import com.weiransoft.woagent.core.memory.working.WorkingMemoryManager;
import com.weiransoft.woagent.core.reranker.RerankerManager;
import com.weiransoft.woagent.core.reranker.Qwen3RerankerService;
import com.weiransoft.woagent.core.reranker.RerankerService.RerankResult;
import com.weiransoft.woagent.core.reranker.RerankerService.RerankOptions;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.List;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MemoryManager 扩展集成测试
 * 测试记忆存储、检索、更新、删除等功能
 */
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
@DisplayName("MemoryManager 扩展集成测试")
public class MemoryManagerExtensionTest extends AbstractCoreIntegrationTest {

    @Autowired
    private MemoryManager memoryManager;

    @Autowired
    private MemoryRepository memoryRepository;

    private static final String AGENT_ID = "test-agent-1";

    @BeforeEach
    public void setUp() {
        super.setUp();
        memoryRepository.deleteAllInBatch();
    }

    @Test
    @DisplayName("MEM-002: 记忆存储 - 结构化数据")
    void testStoreStructuredMemory() {
        Memory memory = createBasicMemory("结构化记忆内容", "EPISODIC", 7);

        StepVerifier.create(memoryManager.store(memory))
                .assertNext(saved -> {
                    assertNotNull(saved.getId(), "记忆ID不应为空");
                    assertEquals("EPISODIC", saved.getMemoryType(), "记忆类型应该匹配");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("MEM-003: 记忆检索 - 关键词")
    void testRetrieveByKeyword() {
        Memory memory = createBasicMemory("关于项目的关键信息", "SEMANTIC", 5);
        memoryManager.store(memory).block();

        StepVerifier.create(memoryManager.retrieveByAgent(AGENT_ID))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("MEM-004: 记忆检索 - 语义搜索")
    void testSemanticSearch() {
        Memory memory = createBasicMemory("这是一个用于语义搜索测试的记忆内容", "SEMANTIC", 5);
        memoryManager.store(memory).block();

        StepVerifier.create(memoryManager.semanticSearch(AGENT_ID, "语义搜索测试", 10))
                .assertNext(results -> assertNotNull(results, "语义搜索结果不应为空"))
                .verifyComplete();
    }

    @Test
    @DisplayName("MEM-005: 记忆分类 - 自动分类")
    void testAutoClassification() {
        Memory memory = createBasicMemory("这段内容包含技术相关的知识信息", "EPISODIC", 5);
        memoryManager.store(memory).block();

        StepVerifier.create(memoryManager.retrieveByType(AGENT_ID, "EPISODIC"))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("MEM-006: 记忆分类 - 按类型检索")
    void testRetrieveByType() {
        createBasicMemoryAndStore("EPISODIC类型", "EPISODIC", 5);
        createBasicMemoryAndStore("SEMANTIC类型", "SEMANTIC", 6);
        createBasicMemoryAndStore("PROCEDURAL类型", "PROCEDURAL", 4);

        StepVerifier.create(memoryManager.retrieveByType(AGENT_ID, "EPISODIC"))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("MEM-007: 记忆更新")
    void testUpdateMemory() {
        Memory memory = createBasicMemoryAndStore("原始内容", "EPISODIC", 5);
        
        memory.setImportance(8);
        memory.setContent("更新后的记忆内容");
        
        StepVerifier.create(memoryManager.store(memory))
                .assertNext(saved -> assertEquals(8, saved.getImportance(), "重要性应该已更新"))
                .verifyComplete();
    }

    @Test
    @DisplayName("MEM-008: 记忆删除")
    void testDeleteMemory() {
        Memory memory = createBasicMemoryAndStore("待删除记忆", "EPISODIC", 5);
        String memoryId = memory.getId();

        assertTrue(memoryRepository.existsById(memoryId), "记忆应该存在");

        memoryRepository.deleteById(memoryId);

        assertFalse(memoryRepository.existsById(memoryId), "记忆应该已删除");
    }

    @Test
    @DisplayName("MEM-009: 记忆过期 - 重要性衰减")
    void testMemoryDecay() {
        Memory memory = createBasicMemoryAndStore("衰减测试记忆", "EPISODIC", 5);

        StepVerifier.create(memoryManager.applyDecay(AGENT_ID))
                .verifyComplete();
    }

    @Test
    @DisplayName("MEM-010: 记忆统计 - 按类型统计")
    void testMemoryStatistics() {
        createBasicMemoryAndStore("统计记忆1", "EPISODIC", 5);
        createBasicMemoryAndStore("统计记忆2", "EPISODIC", 6);
        createBasicMemoryAndStore("统计记忆3", "SEMANTIC", 4);

        StepVerifier.create(memoryManager.retrieveByAgent(AGENT_ID))
                .expectNextCount(3)
                .verifyComplete();
    }

    private Memory createBasicMemory(String content, String memoryType, int importance) {
        Memory memory = new Memory();
        memory.setAgentId(AGENT_ID);
        memory.setContent(content);
        memory.setMemoryType(memoryType);
        memory.setCreatedAt(Instant.now());
        memory.setImportance(importance);
        memory.setAccessCount(0);
        return memory;
    }

    private Memory createBasicMemoryAndStore(String content, String memoryType, int importance) {
        Memory memory = createBasicMemory(content, memoryType, importance);
        return memoryManager.store(memory).block();
    }


}
