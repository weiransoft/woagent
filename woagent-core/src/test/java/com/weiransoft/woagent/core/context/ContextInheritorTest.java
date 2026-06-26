package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ContextInheritorTest extends AbstractCoreIntegrationTest {

    @Autowired
    private ContextInheritor contextInheritor;

    private TaskContext parentTaskContext;
    private SubtaskContext subtaskContext;

    @BeforeEach
    public void setUp() {
        super.setUp();
        parentTaskContext = new TaskContext();
        parentTaskContext.setTaskId("task-001");
        
        TaskDefinition taskDef = new TaskDefinition();
        taskDef.setUserId("user-001");
        parentTaskContext.setTaskDefinition(taskDef);
        
        WorkingMemory memory = new WorkingMemory();
        memory.setIntermediateResults(new ArrayList<>());
        memory.setTemporaryData(new HashMap<>());
        parentTaskContext.setWorkingMemory(memory);
        
        subtaskContext = new SubtaskContext();
        subtaskContext.setSubtaskId("subtask-001");
        subtaskContext.setParentTaskId("task-001");
        
        SubtaskDefinition subtaskDef = new SubtaskDefinition();
        subtaskDef.setRequirements(Arrays.asList("keyword1", "keyword2"));
        subtaskContext.setSubtaskDefinition(subtaskDef);
    }

    @Test
    @DisplayName("验证上下文继承")
    void testInheritContext() {
        // Prepare data
        IntermediateResult result1 = new IntermediateResult();
        result1.setContent("Contains keyword1");
        parentTaskContext.addIntermediateResult(result1);
        
        IntermediateResult result2 = new IntermediateResult();
        result2.setContent("Irrelevant content");
        parentTaskContext.addIntermediateResult(result2);
        
        Map<String, Object> sharedData = new HashMap<>();
        sharedData.put("key", "value");
        parentTaskContext.getWorkingMemory().setTemporaryData(sharedData);
        
        // Execute inheritance
        contextInheritor.inheritContext(parentTaskContext, subtaskContext);
        
        // Verify
        InheritedContext inherited = subtaskContext.getInheritedContext();
        assertNotNull(inherited);
        
        // Verify GlobalContext inheritance
        assertNotNull(inherited.getGlobalContext());
        assertNotNull(inherited.getGlobalContext().getUserProfile());
        assertEquals("user-001", inherited.getGlobalContext().getUserProfile().getUserId());
        
        // Verify TaskDefinition inheritance
        assertNotNull(inherited.getTaskDefinition());
        assertEquals("user-001", inherited.getTaskDefinition().getUserId());
        
        // Verify IntermediateResult filtering
        List<IntermediateResult> results = inherited.getRelevantIntermediateResults();
        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("Contains keyword1", results.get(0).getContent());
        
        // Verify SharedData inheritance
        assertNotNull(inherited.getSharedData());
        assertEquals("value", inherited.getSharedData().get("key"));
    }
}
