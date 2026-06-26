package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ContextSynthesizerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private ContextSynthesizer synthesizer;

    private TaskContext parentTask;
    private List<SubtaskContext> subtasks;

    @BeforeEach
    public void setUp() {
        super.setUp();
        parentTask = new TaskContext();
        parentTask.setTaskId("parent-1");
        
        subtasks = new ArrayList<>();
        
        SubtaskContext sub1 = new SubtaskContext();
        sub1.setSubtaskId("sub-1");
        OutputContext out1 = new OutputContext();
        out1.setStatus("COMPLETED");
        IntermediateResult res1 = new IntermediateResult();
        res1.setResultId("res-1");
        res1.setContent("Result 1");
        out1.setIntermediateResults(Arrays.asList(res1));
        sub1.setOutputContext(out1);
        subtasks.add(sub1);
        
        SubtaskContext sub2 = new SubtaskContext();
        sub2.setSubtaskId("sub-2");
        OutputContext out2 = new OutputContext();
        out2.setStatus("COMPLETED");
        IntermediateResult res2 = new IntermediateResult();
        res2.setResultId("res-2");
        res2.setContent("Result 2");
        out2.setIntermediateResults(Arrays.asList(res2));
        sub2.setOutputContext(out2);
        subtasks.add(sub2);
    }

    @Test
    @DisplayName("验证子任务上下文合成")
    void testSynthesizeSubtaskContexts() {
        synthesizer.synthesizeSubtaskContexts(parentTask, subtasks);
        
        // Check intermediate results
        assertNotNull(parentTask.getWorkingMemory());
        List<IntermediateResult> results = parentTask.getWorkingMemory().getIntermediateResults();
        assertEquals(2, results.size());
        
        // Check task state
        TaskState state = parentTask.getTaskState();
        assertNotNull(state);
        assertEquals(100, state.getProgress());
        assertEquals(TaskStatus.COMPLETED, state.getStatus());
        
        // Check subtask statuses
        assertEquals(2, state.getSubtaskStatuses().size());
    }
}
