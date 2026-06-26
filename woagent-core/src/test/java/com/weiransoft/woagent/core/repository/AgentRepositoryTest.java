package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.TestApplication;
import com.weiransoft.woagent.core.entity.Agent;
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
@DisplayName("AgentRepository 集成测试")
class AgentRepositoryTest extends AbstractCoreIntegrationTest {

    @Autowired
    private AgentRepository agentRepository;

    private Agent activeAgent;
    private Agent stoppedAgent;
    private static final String WORKSPACE_ID = "workspace-001";
    private static final String USER_ID = "user-001";
    private static final String SOUL_ID = "soul-001";

    @BeforeEach
    public void setUp() {
        super.setUp();
        agentRepository.deleteAll();

        // 创建活跃智能体
        activeAgent = new Agent();
        activeAgent.setName("Active Agent");
        activeAgent.setAgentType("ASSISTANT");
        activeAgent.setWorkspaceId(WORKSPACE_ID);
        activeAgent.setStatus("RUNNING");
        activeAgent.setCreatedBy(USER_ID);
        activeAgent.setSoulId(SOUL_ID);
        activeAgent.setCreatedAt(Instant.now());
        agentRepository.save(activeAgent);

        // 创建停止的智能体
        stoppedAgent = new Agent();
        stoppedAgent.setName("Stopped Agent");
        stoppedAgent.setAgentType("RESEARCHER");
        stoppedAgent.setWorkspaceId(WORKSPACE_ID);
        stoppedAgent.setStatus("STOPPED");
        stoppedAgent.setCreatedBy(USER_ID);
        stoppedAgent.setCreatedAt(Instant.now());
        agentRepository.save(stoppedAgent);
    }

    @Test
    @DisplayName("根据工作空间ID查找智能体")
    void testFindByWorkspaceId() {
        List<Agent> agents = agentRepository.findByWorkspaceId(WORKSPACE_ID);
        assertThat(agents).hasSize(2);
    }

    @Test
    @DisplayName("根据状态查找智能体")
    void testFindByStatus() {
        List<Agent> runningAgents = agentRepository.findByStatus("RUNNING");
        assertThat(runningAgents).hasSize(1);
        assertThat(runningAgents.get(0).getName()).isEqualTo("Active Agent");
    }

    @Test
    @DisplayName("根据类型查找智能体")
    void testFindByAgentType() {
        List<Agent> assistants = agentRepository.findByAgentType("ASSISTANT");
        assertThat(assistants).hasSize(1);
        assertThat(assistants.get(0).getName()).isEqualTo("Active Agent");
    }

    @Test
    @DisplayName("根据工作空间ID和状态查找智能体")
    void testFindByWorkspaceIdAndStatus() {
        List<Agent> result = agentRepository.findByWorkspaceIdAndStatus(WORKSPACE_ID, "STOPPED");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Stopped Agent");
    }

    @Test
    @DisplayName("根据创建者查找智能体")
    void testFindByCreatedBy() {
        List<Agent> result = agentRepository.findByCreatedBy(USER_ID);
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("根据灵魂ID查找智能体")
    void testFindBySoulId() {
        List<Agent> result = agentRepository.findBySoulId(SOUL_ID);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Active Agent");
    }

    @Test
    @DisplayName("CRUD 操作测试")
    void testCrudOperations() {
        // Create
        Agent newAgent = new Agent();
        newAgent.setName("New Agent");
        newAgent.setAgentType("CODER");
        newAgent.setWorkspaceId("workspace-002");
        newAgent.setCreatedAt(Instant.now());
        
        Agent saved = agentRepository.save(newAgent);
        assertThat(saved.getId()).isNotNull();

        // Read
        Optional<Agent> retrieved = agentRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getName()).isEqualTo("New Agent");

        // Update
        retrieved.get().setStatus("RUNNING");
        agentRepository.save(retrieved.get());
        
        Optional<Agent> updated = agentRepository.findById(saved.getId());
        assertThat(updated.get().getStatus()).isEqualTo("RUNNING");

        // Delete
        agentRepository.deleteById(saved.getId());
        assertThat(agentRepository.findById(saved.getId())).isEmpty();
    }
}
