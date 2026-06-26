package com.weiransoft.woagent.core.memory.memory;

import com.weiransoft.woagent.core.TestApplication;
import com.weiransoft.woagent.core.cache.CacheService;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.memory.EmbeddingService;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.core.memory.associator.MemoryAssociator;
import com.weiransoft.woagent.core.memory.chunking.MemoryChunker;
import com.weiransoft.woagent.core.memory.classification.KnowledgeClassifier;
import com.weiransoft.woagent.core.memory.source.SourceTracker;
import com.weiransoft.woagent.core.memory.tag.TagManager;
import com.weiransoft.woagent.core.memory.hygiene.MemoryHygieneManager;
import com.weiransoft.woagent.core.memory.retriever.MemoryRetriever;
import com.weiransoft.woagent.core.memory.store.MemoryStore;
import com.weiransoft.woagent.core.memory.working.WorkingMemoryManager;
import com.weiransoft.woagent.core.reranker.RerankerManager;
import com.weiransoft.woagent.core.reranker.Qwen3RerankerService;
import com.weiransoft.woagent.core.reranker.RerankerService.RerankResult;
import com.weiransoft.woagent.core.reranker.RerankerService.RerankOptions;
import com.weiransoft.woagent.core.repository.MemoryRepository;
import com.weiransoft.woagent.core.repository.TagRepository;
import com.weiransoft.woagent.core.repository.MemoryTagRepository;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
@DisplayName("MemoryManager 集成测试")
public class MemoryManagerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private MemoryManager memoryManager;

    @Autowired
    private MemoryRepository memoryRepository;

    private Memory testMemory;
    private static final String AGENT_ID = "test-agent-1";
    private static final String MEMORY_CONTENT = "这是一个测试记忆内容";

    @BeforeEach
    public void setUp() {
        super.setUp();
        memoryRepository.deleteAll();

        testMemory = new Memory();
        // ID is generated
        testMemory.setAgentId(AGENT_ID);
        testMemory.setContent(MEMORY_CONTENT);
        testMemory.setCreatedAt(Instant.now());
        testMemory.setMemoryType("EPISODIC");
        testMemory.setImportance(5);
        testMemory.setAccessCount(0);
    }

    @Test
    @DisplayName("存储记忆 - 成功")
    void testStore_Success() {
        StepVerifier.create(memoryManager.store(testMemory))
                .assertNext(saved -> {
                    assertNotNull(saved.getId());
                    assertNotNull(saved.getEmbedding());
                    // LocalEmbeddingService 使用 384 维嵌入向量
                    assertEquals(384 * 4, saved.getEmbedding().length); // 384 floats * 4 bytes
                    assertTrue(memoryRepository.existsById(saved.getId()));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("检索记忆 - 存在")
    void testRetrieve_Exists() {
        Memory saved = memoryRepository.saveAndFlush(testMemory);
        String savedId = saved.getId();

        StepVerifier.create(memoryManager.retrieve(savedId))
                .assertNext(m -> assertEquals(savedId, m.getId()))
                .verifyComplete();
    }

    @Test
    @DisplayName("检索记忆 - 不存在")
    void testRetrieve_NotExists() {
        StepVerifier.create(memoryManager.retrieve("non-existent"))
                .verifyComplete();
    }


}
