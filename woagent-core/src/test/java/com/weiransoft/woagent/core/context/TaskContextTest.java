package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaskContextTest extends AbstractCoreIntegrationTest {

    private TaskContext taskContext;

    @BeforeEach
    public void setUp() {
        super.setUp();
        taskContext = new TaskContext();
    }

    @Test
    @DisplayName("验证任务上下文的创建")
    void testCreateTaskContext() {
        String taskId = "task-123";
        taskContext.setTaskId(taskId);
        
        assertEquals(taskId, taskContext.getTaskId());
        assertEquals(1, taskContext.getVersion());
        assertNotNull(taskContext.getLastUpdatedAt());
        assertNull(taskContext.getTaskState());
    }

    @Test
    @DisplayName("验证任务上下文的更新")
    void testUpdateTaskContext() {
        long initialVersion = taskContext.getVersion();
        
        TaskState taskState = new TaskState();
        taskState.setStatus(TaskStatus.IN_PROGRESS);
        taskContext.setTaskState(taskState);
        
        taskContext.incrementVersion();
        
        assertEquals(initialVersion + 1, taskContext.getVersion());
        assertEquals(taskState, taskContext.getTaskState());
        assertEquals(TaskStatus.IN_PROGRESS, taskContext.getTaskState().getStatus());
    }

    @Test
    @DisplayName("验证中间结果的添加")
    void testAddIntermediateResult() {
        IntermediateResult result1 = new IntermediateResult();
        result1.setResultId("res-1");
        result1.setContent("Result 1");
        
        IntermediateResult result2 = new IntermediateResult();
        result2.setResultId("res-2");
        result2.setContent("Result 2");
        
        taskContext.addIntermediateResult(result1);
        taskContext.addIntermediateResult(result2);
        
        WorkingMemory memory = taskContext.getWorkingMemory();
        assertNotNull(memory);
        List<IntermediateResult> results = memory.getIntermediateResults();
        assertNotNull(results);
        assertEquals(2, results.size());
        assertEquals("res-1", results.get(0).getResultId());
        assertEquals("res-2", results.get(1).getResultId());
    }

    @Test
    @DisplayName("验证任务进度的更新")
    void testUpdateTaskProgress() {
        taskContext.updateTaskProgress(50);
        
        TaskState state = taskContext.getTaskState();
        assertNotNull(state);
        assertEquals(50, state.getProgress());
        
        taskContext.updateTaskProgress(100);
        assertEquals(100, state.getProgress());
    }
}
