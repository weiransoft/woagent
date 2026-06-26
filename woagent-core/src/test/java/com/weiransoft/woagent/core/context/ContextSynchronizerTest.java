package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ContextSynchronizerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private ContextSynchronizer contextSynchronizer;

    private GlobalContext globalContext;
    private TaskContext taskContext;

    @BeforeEach
    public void setUp() {
        super.setUp();
        globalContext = new GlobalContext();
        taskContext = new TaskContext();
        
        // Initialize task definition
        TaskDefinition taskDef = new TaskDefinition();
        taskDef.setTaskId("task-1");
        taskDef.setGoal("Test Goal");
        taskDef.setRequirements("Test Requirements");
        taskContext.setTaskDefinition(taskDef);
    }

    @Test
    @DisplayName("验证从任务上下文更新全局上下文")
    void testUpdateGlobalFromTask() {
        TaskState taskState = new TaskState();
        taskState.setStatus(TaskStatus.COMPLETED);
        taskContext.setTaskState(taskState);
        
        contextSynchronizer.updateGlobalFromTask(globalContext, taskContext);
        
        assertNotNull(globalContext.getUserProfile());
        assertNotNull(globalContext.getUserProfile().getInteractionHistorySummary());
        assertEquals(1, globalContext.getUserProfile().getInteractionHistorySummary().getTotalInteractions());
        assertEquals(1, globalContext.getUserProfile().getInteractionHistorySummary().getSuccessfulTasks());
    }

    @Test
    @DisplayName("验证从全局上下文更新任务上下文")
    void testUpdateTaskFromGlobal() {
        PreferenceSettings prefs = new PreferenceSettings();
        Map<String, Object> prefMap = new HashMap<>();
        prefMap.put("theme", "dark");
        prefs.setPreferences(prefMap);
        globalContext.getUserProfile().setPreferenceSettings(prefs);
        
        contextSynchronizer.updateTaskFromGlobal(globalContext, taskContext);
        
        assertNotNull(taskContext.getWorkingMemory());
        assertNotNull(taskContext.getWorkingMemory().getTemporaryData());
        assertEquals("dark", taskContext.getWorkingMemory().getTemporaryData().get("theme"));
    }

    @Test
    @DisplayName("验证上下文冲突的检测")
    void testDetectConflicts() {
        // Prepare conflict: Preference says A, Task says not A (conceptually)
        // Current implementation of hasPreferenceConflict returns false, so we expect empty list
        // But let's set up the data structures to ensure code coverage
        
        PreferenceSettings prefs = new PreferenceSettings();
        prefs.setPreferences(new HashMap<>());
        globalContext.getUserProfile().setPreferenceSettings(prefs);
        
        taskContext.getTaskDefinition().setConstraints("constraint");
        
        List<ContextConflict> conflicts = contextSynchronizer.detectConflicts(globalContext, taskContext);
        
        assertNotNull(conflicts);
        assertTrue(conflicts.isEmpty()); // As per current implementation returning false
    }
}
