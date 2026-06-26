package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.TestApplication;
import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
@Import(TestApplication.class)
@DisplayName("MemoryRepository 集成测试")
class MemoryRepositoryTest extends AbstractCoreIntegrationTest {

    @Autowired
    private MemoryRepository memoryRepository;

    private Memory episodicMemory;
    private Memory semanticMemory;
    private static final String AGENT_ID = "agent-001";
    private static final String WORKSPACE_ID = "workspace-001";

    @BeforeEach
    public void setUp() {
        super.setUp();
        memoryRepository.deleteAll();

        // 创建情景记忆
        episodicMemory = new Memory();
        episodicMemory.setAgentId(AGENT_ID);
        episodicMemory.setWorkspaceId(WORKSPACE_ID);
        episodicMemory.setMemoryType("EPISODIC");
        episodicMemory.setContent("User asked about weather.");
        episodicMemory.setImportance(5);
        episodicMemory.setAccessCount(1);
        episodicMemory.setCreatedAt(Instant.now());
        memoryRepository.save(episodicMemory);

        // 创建语义记忆
        semanticMemory = new Memory();
        semanticMemory.setAgentId(AGENT_ID);
        semanticMemory.setWorkspaceId(WORKSPACE_ID);
        semanticMemory.setMemoryType("SEMANTIC");
        semanticMemory.setContent("Weather is the state of the atmosphere.");
        semanticMemory.setImportance(8);
        semanticMemory.setAccessCount(5);
        semanticMemory.setCreatedAt(Instant.now());
        memoryRepository.save(semanticMemory);
    }

    @Test
    @DisplayName("根据智能体ID查找记忆")
    void testFindByAgentId() {
        List<Memory> memories = memoryRepository.findByAgentId(AGENT_ID);
        assertThat(memories).hasSize(2);
    }

    @Test
    @DisplayName("根据记忆类型查找记忆")
    void testFindByMemoryType() {
        List<Memory> episodicMemories = memoryRepository.findByMemoryType("EPISODIC");
        assertThat(episodicMemories).hasSize(1);
        assertThat(episodicMemories.get(0).getContent()).isEqualTo("User asked about weather.");
    }

    @Test
    @DisplayName("根据智能体ID和类型查找记忆")
    void testFindByAgentIdAndMemoryType() {
        List<Memory> result = memoryRepository.findByAgentIdAndMemoryType(AGENT_ID, "SEMANTIC");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getContent()).contains("atmosphere");
    }

    @Test
    @DisplayName("根据重要性排序查找")
    void testFindByAgentIdOrderByImportanceDesc() {
        List<Memory> memories = memoryRepository.findByAgentIdOrderByImportanceDesc(AGENT_ID);
        assertThat(memories).hasSize(2);
        assertThat(memories.get(0).getImportance()).isEqualTo(8); // Semantic first
        assertThat(memories.get(1).getImportance()).isEqualTo(5);
    }

    @Test
    @DisplayName("CRUD 操作测试")
    void testCrudOperations() {
        // Create
        Memory newMemory = new Memory();
        newMemory.setAgentId("agent-002");
        newMemory.setMemoryType("WORKING");
        newMemory.setContent("Temporary task info");
        newMemory.setCreatedAt(Instant.now());
        
        Memory saved = memoryRepository.save(newMemory);
        assertThat(saved.getId()).isNotNull();

        // Read
        Optional<Memory> retrieved = memoryRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getContent()).isEqualTo("Temporary task info");

        // Update
        retrieved.get().setContent("Updated content");
        memoryRepository.save(retrieved.get());
        
        Optional<Memory> updated = memoryRepository.findById(saved.getId());
        assertThat(updated.get().getContent()).isEqualTo("Updated content");

        // Delete
        memoryRepository.deleteById(saved.getId());
        assertThat(memoryRepository.findById(saved.getId())).isEmpty();
    }
}
