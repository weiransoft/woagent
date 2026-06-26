package com.weiransoft.woagent.business.longtask.handoff;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HandoffManager 单元测试")
public class HandoffManagerUnitTest {

    private ObjectMapper objectMapper;

    private HandoffManager handoffManager;

    private static final String TEST_TASK_ID = "task-001";
    private static final String TEST_FROM_AGENT = "agent-001";
    private static final String TEST_TO_AGENT = "agent-002";

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        handoffManager = new HandoffManager(null, objectMapper);
    }

    @Test
    @DisplayName("HM-001: 创建基本交接文档")
    void testCreateBasicHandoff() {
        HandoffManager.HandoffDocument result = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("完成步骤1", "完成步骤2"),
                Map.of("currentStep", "步骤3", "progress", 60),
                List.of("继续步骤3", "完成步骤4"),
                List.of("资源限制"),
                List.of("注意资源配置")
        );

        assertNotNull(result);
        assertNotNull(result.getHandoffId());
        assertEquals(TEST_TASK_ID, result.getTaskId());
        assertEquals(TEST_FROM_AGENT, result.getFromAgent());
        assertEquals(TEST_TO_AGENT, result.getToAgent());
        assertEquals(2, result.getCompletedWork().size());
        assertEquals(2, result.getNextSteps().size());
        assertEquals(1, result.getPendingIssues().size());
        assertEquals(1.0, result.getConfidence());
    }

    @Test
    @DisplayName("HM-002: 获取交接文档")
    void testGetHandoff() {
        HandoffManager.HandoffDocument created = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.USER_REQUEST,
                List.of("工作1"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        HandoffManager.HandoffDocument result = handoffManager.getHandoff(created.getHandoffId());

        assertNotNull(result);
        assertEquals(created.getHandoffId(), result.getHandoffId());
    }

    @Test
    @DisplayName("HM-003: 获取不存在的交接文档")
    void testGetHandoff_NotFound() {
        HandoffManager.HandoffDocument result = handoffManager.getHandoff("nonexistent-id");

        assertNull(result);
    }

    @Test
    @DisplayName("HM-004: 获取任务的所有交接文档")
    void testGetHandoffsByTaskId() {
        handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作1"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );
        handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_TO_AGENT,
                TEST_FROM_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作2"),
                new HashMap<>(),
                List.of("更多工作"),
                null,
                null
        );

        List<HandoffManager.HandoffDocument> results = handoffManager.getHandoffsByTaskId(TEST_TASK_ID);

        assertEquals(2, results.size());
    }

    @Test
    @DisplayName("HM-005: 获取Agent的交接历史")
    void testGetHandoffHistory() {
        handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作1"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        List<HandoffManager.HandoffDocument> results = handoffManager.getHandoffHistory(TEST_FROM_AGENT);

        assertEquals(1, results.size());
        assertTrue(results.get(0).getFromAgent().equals(TEST_FROM_AGENT) ||
                   results.get(0).getToAgent().equals(TEST_FROM_AGENT));
    }

    @Test
    @DisplayName("HM-006: 添加已完成工作到交接文档")
    void testAddCompletedWork() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("初始工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        handoffManager.addCompletedWork(doc.getHandoffId(), List.of("新工作1", "新工作2"));

        HandoffManager.HandoffDocument updated = handoffManager.getHandoff(doc.getHandoffId());
        assertEquals(3, updated.getCompletedWork().size());
        assertTrue(updated.getCompletedWork().contains("新工作1"));
        assertTrue(updated.getCompletedWork().contains("新工作2"));
    }

    @Test
    @DisplayName("HM-007: 添加待处理问题到交接文档")
    void testAddPendingIssues() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        handoffManager.addPendingIssues(doc.getHandoffId(), List.of("问题1", "问题2"));

        HandoffManager.HandoffDocument updated = handoffManager.getHandoff(doc.getHandoffId());
        assertEquals(2, updated.getPendingIssues().size());
    }

    @Test
    @DisplayName("HM-008: 添加重要注意事项到交接文档")
    void testAddImportantNotes() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        handoffManager.addImportantNotes(doc.getHandoffId(), List.of("注意A", "注意B"));

        HandoffManager.HandoffDocument updated = handoffManager.getHandoff(doc.getHandoffId());
        assertEquals(2, updated.getImportantNotes().size());
    }

    @Test
    @DisplayName("HM-009: 更新交接信心度")
    void testUpdateConfidence() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        handoffManager.updateConfidence(doc.getHandoffId(), 0.75);

        HandoffManager.HandoffDocument updated = handoffManager.getHandoff(doc.getHandoffId());
        assertEquals(0.75, updated.getConfidence());
    }

    @Test
    @DisplayName("HM-010: 信心度边界值测试")
    void testUpdateConfidence_BoundaryValues() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        handoffManager.updateConfidence(doc.getHandoffId(), 1.5);
        assertEquals(1.0, handoffManager.getHandoff(doc.getHandoffId()).getConfidence());

        handoffManager.updateConfidence(doc.getHandoffId(), -0.5);
        assertEquals(0.0, handoffManager.getHandoff(doc.getHandoffId()).getConfidence());
    }

    @Test
    @DisplayName("HM-011: 添加积累的知识")
    void testAddAccumulatedKnowledge() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        Map<String, Object> knowledge = new HashMap<>();
        knowledge.put("key1", "value1");
        knowledge.put("key2", 100);
        handoffManager.addAccumulatedKnowledge(doc.getHandoffId(), knowledge);

        HandoffManager.HandoffDocument updated = handoffManager.getHandoff(doc.getHandoffId());
        assertEquals(2, updated.getAccumulatedKnowledge().size());
        assertEquals("value1", updated.getAccumulatedKnowledge().get("key1"));
    }

    @Test
    @DisplayName("HM-012: 验证交接文档完整性 - 有效文档")
    void testValidateHandoff_Valid() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        boolean result = handoffManager.validateHandoff(doc.getHandoffId());

        assertTrue(result);
    }

    @Test
    @DisplayName("HM-013: 验证交接文档完整性 - 无效文档ID")
    void testValidateHandoff_InvalidId() {
        boolean result = handoffManager.validateHandoff("nonexistent-id");

        assertFalse(result);
    }

    @Test
    @DisplayName("HM-014: 获取交接统计信息")
    void testGetHandoffStatistics() {
        handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作1"),
                new HashMap<>(),
                List.of("下一步"),
                List.of("问题1"),
                null
        );
        handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_TO_AGENT,
                TEST_FROM_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作2"),
                new HashMap<>(),
                List.of("下一步2"),
                List.of("问题2", "问题3"),
                null
        );

        Map<String, Object> stats = handoffManager.getHandoffStatistics(TEST_TASK_ID);

        assertEquals(2, stats.get("totalHandoffs"));
        assertNotNull(stats.get("averageConfidence"));
        assertEquals(3, stats.get("totalPendingIssues"));
    }

    @Test
    @DisplayName("HM-015: 交接文档生成可读格式")
    void testToReadableFormat() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("完成工作1", "完成工作2"),
                Map.of("状态", "运行中"),
                List.of("下一步工作"),
                List.of("待处理问题"),
                List.of("重要注意事项")
        );

        String readable = doc.toReadableFormat();

        assertNotNull(readable);
        assertTrue(readable.contains("交接文档"));
        assertTrue(readable.contains(TEST_TASK_ID));
        assertTrue(readable.contains(TEST_FROM_AGENT));
        assertTrue(readable.contains(TEST_TO_AGENT));
        assertTrue(readable.contains("完成工作1"));
        assertTrue(readable.contains("下一步工作"));
    }

    @Test
    @DisplayName("HM-016: 使用不同交接原因创建交接文档")
    void testCreateHandoff_WithDifferentReasons() {
        for (HandoffManager.HandoffReason reason : HandoffManager.HandoffReason.values()) {
            HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                    TEST_TASK_ID + "-" + reason.name(),
                    TEST_FROM_AGENT,
                    TEST_TO_AGENT,
                    reason,
                    List.of("工作"),
                    new HashMap<>(),
                    List.of("下一步"),
                    null,
                    null
            );

            assertNotNull(doc);
            assertEquals(reason.getDescription(), doc.getHandoffReason());
        }
    }

    @Test
    @DisplayName("HM-017: 使用null参数创建交接文档")
    void testCreateHandoff_WithNullParameters() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.OTHER,
                null,
                null,
                null,
                null,
                null
        );

        assertNotNull(doc);
        assertEquals(0, doc.getCompletedWork().size());
        assertEquals(0, doc.getNextSteps().size());
        assertEquals(0, doc.getPendingIssues().size());
        assertEquals(0, doc.getImportantNotes().size());
    }

    @Test
    @DisplayName("HM-018: 交接文档摘要格式")
    void testToSummary() {
        HandoffManager.HandoffDocument doc = handoffManager.createHandoff(
                TEST_TASK_ID,
                TEST_FROM_AGENT,
                TEST_TO_AGENT,
                HandoffManager.HandoffReason.SHIFT_END,
                List.of("工作"),
                new HashMap<>(),
                List.of("下一步"),
                null,
                null
        );

        String summary = doc.toSummary();

        assertNotNull(summary);
        assertTrue(summary.contains("Handoff[id="));
        assertTrue(summary.contains(TEST_TASK_ID));
        assertTrue(summary.contains(TEST_FROM_AGENT));
        assertTrue(summary.contains(TEST_TO_AGENT));
    }
}