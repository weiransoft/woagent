package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ContextIsolatorTest extends AbstractCoreIntegrationTest {

    @Autowired
    private ContextIsolator isolator;

    private SubtaskContext context1;
    private SubtaskContext context2;

    @BeforeEach
    public void setUp() {
        super.setUp();
        context1 = new SubtaskContext();
        context1.setSubtaskId("subtask-1");
        
        context2 = new SubtaskContext();
        context2.setSubtaskId("subtask-2");
    }

    @Test
    @DisplayName("验证创建隔离上下文")
    void testCreateIsolatedContext() {
        LocalContext local = isolator.createIsolatedContext("subtask-1");
        assertNotNull(local);
        assertNotNull(local.getWorkingMemory());
        assertNotNull(local.getLocalData());
    }

    @Test
    @DisplayName("验证上下文隔离性")
    void testVerifyIsolation() {
        // Create distinct local contexts
        context1.setLocalContext(isolator.createIsolatedContext("subtask-1"));
        context2.setLocalContext(isolator.createIsolatedContext("subtask-2"));
        
        assertTrue(isolator.verifyIsolation(context1, context2));
        
        // Test same context (not isolated)
        context2.setLocalContext(context1.getLocalContext());
        assertFalse(isolator.verifyIsolation(context1, context2));
    }

    @Test
    @DisplayName("验证上下文边界管理")
    void testManageContextBoundary() {
        Map<String, Object> boundaryData = new HashMap<>();
        boundaryData.put("key", "value");
        
        isolator.manageContextBoundary(context1, boundaryData);
        
        assertNotNull(context1.getLocalContext());
        assertEquals("value", context1.getLocalContext().getLocalData().get("key"));
    }

    @Test
    @DisplayName("验证上下文防泄露")
    void testPreventContextLeak() {
        isolator.preventContextLeak(context1, Collections.emptyList());
        
        assertNotNull(context1.getOutputContext());
        assertTrue((Boolean) context1.getOutputContext().getMetadata().get("sensitiveDataFiltered"));
    }
}
