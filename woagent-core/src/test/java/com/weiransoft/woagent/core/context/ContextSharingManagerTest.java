package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ContextSharingManagerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private ContextSharingManager sharingManager;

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
    @DisplayName("验证上下文共享")
    void testShareContext() {
        Map<String, Object> data = new HashMap<>();
        data.put("sharedKey", "sharedValue");
        
        sharingManager.shareContext(context1, context2, data);
        
        SharedContext shared = context2.getSharedContext();
        assertNotNull(shared);
        assertEquals("sharedValue", shared.getSharedData().get("sharedKey"));
        assertTrue(shared.getParticipants().contains("subtask-1"));
        assertTrue(shared.getParticipants().contains("subtask-2"));
        
        // Also verify retrieving by ID
        String expectedId = "subtask-1-subtask-2"; // Lexicographical order
        SharedContext retrieved = sharingManager.getSharedContext(expectedId);
        assertNotNull(retrieved);
        assertEquals(shared, retrieved);
    }

    @Test
    @DisplayName("验证订阅上下文变更")
    void testSubscribeToContextChanges() {
        String sharedId = "subtask-1-subtask-2";
        AtomicBoolean triggered = new AtomicBoolean(false);
        
        // First establish sharing to create the context
        Map<String, Object> initialData = new HashMap<>();
        initialData.put("init", "val");
        sharingManager.shareContext(context1, context2, initialData);
        
        sharingManager.subscribeToContextChanges(sharedId, context -> {
            if (context.getSharedData().containsKey("newKey")) {
                triggered.set(true);
            }
        });
        
        Map<String, Object> newData = new HashMap<>();
        newData.put("newKey", "newValue");
        sharingManager.manageSharedData(sharedId, newData);
        
        assertTrue(triggered.get());
    }
}
