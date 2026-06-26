package com.weiransoft.woagent.business.longtask.manager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.enums.CheckpointStatus;
import com.weiransoft.woagent.business.longtask.repository.CheckpointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * CheckpointManager 单元测试
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("CheckpointManager 单元测试")
public class CheckpointManagerUnitTest {

    @Mock
    private CheckpointRepository checkpointRepository;

    private ObjectMapper objectMapper;

    private CheckpointManager checkpointManager;

    private static final String TEST_TASK_ID = "test-task-001";
    private static final String TEST_AGENT_ID = "test-agent-001";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        checkpointManager = new CheckpointManager(checkpointRepository, objectMapper);

        ReflectionTestUtils.setField(checkpointManager, "maxCheckpointCount", 100);
        ReflectionTestUtils.setField(checkpointManager, "maxCheckpointAgeHours", 24);
        ReflectionTestUtils.setField(checkpointManager, "integrityCheckEnabled", true);
        ReflectionTestUtils.setField(checkpointManager, "maxRetryAttempts", 3);
        ReflectionTestUtils.setField(checkpointManager, "retryDelayMs", 100L);
    }

    @Test
    @DisplayName("CKP-001: 创建检查点")
    void testCreateCheckpoint() {
        Checkpoint savedCheckpoint = createMockCheckpoint("ckp-001");
        when(checkpointRepository.save(any(Checkpoint.class))).thenReturn(savedCheckpoint);
        when(checkpointRepository.findByTaskIdOrderByCreatedAtDesc(TEST_TASK_ID)).thenReturn(List.of());
        when(checkpointRepository.countByTaskId(TEST_TASK_ID)).thenReturn(0L);

        Checkpoint checkpoint = checkpointManager.createCheckpoint(
                TEST_TASK_ID,
                "step-1",
                "测试步骤",
                TEST_AGENT_ID,
                List.of("step-1"),
                List.of("step-2", "step-3"),
                java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(),
                "测试保存"
        );

        assertNotNull(checkpoint);
        assertEquals(TEST_TASK_ID, checkpoint.getTaskId());
        assertEquals(TEST_AGENT_ID, checkpoint.getAgentId());
    }

    @Test
    @DisplayName("CKP-002: 加载检查点")
    void testLoadCheckpoint() {
        Checkpoint mockCheckpoint = createMockCheckpoint("ckp-001");
        when(checkpointRepository.findById("ckp-001")).thenReturn(Optional.of(mockCheckpoint));

        Optional<Checkpoint> result = checkpointManager.loadCheckpoint("ckp-001");

        assertTrue(result.isPresent());
        assertEquals("ckp-001", result.get().getCheckpointId());
    }

    @Test
    @DisplayName("CKP-003: 加载不存在的检查点")
    void testLoadCheckpoint_NotFound() {
        when(checkpointRepository.findById("nonexistent")).thenReturn(Optional.empty());

        Optional<Checkpoint> result = checkpointManager.loadCheckpoint("nonexistent");

        assertFalse(result.isPresent());
    }

    @Test
    @DisplayName("CKP-004: 验证检查点完整性 - 无Hash返回false")
    void testVerifyCheckpointIntegrity_NoHash() {
        Checkpoint checkpoint = createMockCheckpoint("ckp-001");
        checkpoint.setCheckpointHash(null);

        boolean result = checkpointManager.verifyCheckpointIntegrity(checkpoint);

        assertFalse(result);
    }

    @Test
    @DisplayName("CKP-005: 获取任务的检查点列表")
    void testGetCheckpointsByTaskId() {
        Checkpoint cp1 = createMockCheckpoint("ckp-001");
        Checkpoint cp2 = createMockCheckpoint("ckp-002");
        when(checkpointRepository.findByTaskIdOrderByCreatedAtDesc(TEST_TASK_ID)).thenReturn(List.of(cp1, cp2));

        List<Checkpoint> checkpoints = checkpointManager.getCheckpointsByTaskId(TEST_TASK_ID);

        assertEquals(2, checkpoints.size());
    }

    @Test
    @DisplayName("CKP-006: 获取最新检查点")
    void testLoadLatestCheckpoint() {
        Checkpoint cp2 = createMockCheckpoint("ckp-002");
        cp2.setCreatedAt(Instant.now());
        when(checkpointRepository.findFirstByTaskIdOrderByCreatedAtDesc(TEST_TASK_ID)).thenReturn(Optional.of(cp2));

        Optional<Checkpoint> result = checkpointManager.loadLatestCheckpoint(TEST_TASK_ID);

        assertTrue(result.isPresent());
        assertEquals("ckp-002", result.get().getCheckpointId());
    }

    @Test
    @DisplayName("CKP-007: 更新检查点状态")
    void testUpdateCheckpointStatus() {
        Checkpoint checkpoint = createMockCheckpoint("ckp-001");
        when(checkpointRepository.findById("ckp-001")).thenReturn(Optional.of(checkpoint));
        when(checkpointRepository.save(any(Checkpoint.class))).thenReturn(checkpoint);

        checkpointManager.updateCheckpointStatus("ckp-001", CheckpointStatus.COMPLETED);

        verify(checkpointRepository).save(any(Checkpoint.class));
    }

    @Test
    @DisplayName("CKP-008: 删除检查点")
    void testDeleteCheckpoint() {
        doNothing().when(checkpointRepository).deleteById("ckp-001");

        checkpointManager.deleteCheckpoint("ckp-001");

        verify(checkpointRepository).deleteById("ckp-001");
    }

    @Test
    @DisplayName("CKP-009: 获取已完成步骤")
    void testGetCompletedSteps() {
        Checkpoint checkpoint = createMockCheckpoint("ckp-001");
        checkpoint.setCompletedStepsJson("[\"step-1\",\"step-2\"]");

        List<String> completedSteps = checkpointManager.getCompletedSteps(checkpoint);

        assertEquals(2, completedSteps.size());
        assertTrue(completedSteps.contains("step-1"));
        assertTrue(completedSteps.contains("step-2"));
    }

    @Test
    @DisplayName("CKP-010: 获取剩余步骤")
    void testGetRemainingSteps() {
        Checkpoint checkpoint = createMockCheckpoint("ckp-001");
        checkpoint.setRemainingStepsJson("[\"step-3\",\"step-4\"]");

        List<String> remainingSteps = checkpointManager.getRemainingSteps(checkpoint);

        assertEquals(2, remainingSteps.size());
        assertTrue(remainingSteps.contains("step-3"));
        assertTrue(remainingSteps.contains("step-4"));
    }

    @Test
    @DisplayName("CKP-011: 清理过期检查点")
    void testCleanupExpiredCheckpoints() {
        when(checkpointRepository.findExpiredCheckpoints(any(Instant.class))).thenReturn(List.of());

        int cleaned = checkpointManager.cleanupExpiredCheckpoints();

        assertEquals(0, cleaned);
    }

    private Checkpoint createMockCheckpoint(String id) {
        Checkpoint checkpoint = new Checkpoint(id, TEST_TASK_ID, TEST_AGENT_ID);
        checkpoint.setStatus(CheckpointStatus.ACTIVE);
        checkpoint.setCreatedAt(Instant.now());
        checkpoint.setUpdatedAt(Instant.now());
        checkpoint.setProgressPercentage(50.0);
        checkpoint.setCheckpointHash("validHash");
        return checkpoint;
    }
}
