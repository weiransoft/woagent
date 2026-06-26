package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SubtaskContextTest extends AbstractCoreIntegrationTest {

    private SubtaskContext subtaskContext;

    @BeforeEach
    public void setUp() {
        super.setUp();
        subtaskContext = new SubtaskContext();
    }

    @Test
    @DisplayName("验证子任务上下文的创建")
    void testCreateSubtaskContext() {
        String subtaskId = "subtask-001";
        String parentTaskId = "task-001";
        
        subtaskContext.setSubtaskId(subtaskId);
        subtaskContext.setParentTaskId(parentTaskId);
        
        assertEquals(subtaskId, subtaskContext.getSubtaskId());
        assertEquals(parentTaskId, subtaskContext.getParentTaskId());
        assertEquals(1, subtaskContext.getVersion());
        assertNotNull(subtaskContext.getLastUpdatedAt());
    }

    @Test
    @DisplayName("验证上下文版本递增")
    void testIncrementVersion() {
        long initialVersion = subtaskContext.getVersion();
        Instant initialTime = subtaskContext.getLastUpdatedAt();
        
        // Wait a bit to ensure timestamp changes
        waitFor(10);
        
        subtaskContext.incrementVersion();
        
        assertEquals(initialVersion + 1, subtaskContext.getVersion());
        assertTrue(subtaskContext.getLastUpdatedAt().isAfter(initialTime));
    }
}
