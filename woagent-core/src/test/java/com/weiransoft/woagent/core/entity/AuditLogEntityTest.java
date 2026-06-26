package com.weiransoft.woagent.core.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 审计日志实体单元测试
 */
@DisplayName("审计日志实体测试")
class AuditLogEntityTest {

    @Test
    @DisplayName("测试创建审计日志")
    void testCreate() {
        AuditLogEntity log = AuditLogEntity.create("user-123", "CREATE", "/api/tasks", true);

        assertNotNull(log);
        assertEquals("user-123", log.getUserId());
        assertEquals("CREATE", log.getAction());
        assertEquals("/api/tasks", log.getResource());
        assertTrue(log.isGranted());
        assertNotNull(log.getTimestamp());
    }

    @Test
    @DisplayName("测试创建授权成功的审计日志")
    void testGranted() {
        AuditLogEntity log = AuditLogEntity.granted("user-123", "UPDATE", "/api/tasks/123");

        assertNotNull(log);
        assertEquals("user-123", log.getUserId());
        assertEquals("UPDATE", log.getAction());
        assertTrue(log.isGranted());
    }

    @Test
    @DisplayName("测试创建授权失败的审计日志")
    void testDenied() {
        AuditLogEntity log = AuditLogEntity.denied("user-123", "DELETE", "/api/tasks/123", "Permission denied");

        assertNotNull(log);
        assertEquals("user-123", log.getUserId());
        assertEquals("DELETE", log.getAction());
        assertFalse(log.isGranted());
        assertEquals("Permission denied", log.getReason());
        assertEquals("MEDIUM", log.getRiskLevel());
    }

    @Test
    @DisplayName("测试创建用户操作审计日志")
    void testUserOperation() {
        AuditLogEntity log = AuditLogEntity.userOperation("user-123", "CREATE", "/api/tasks", "workspace-1");

        assertNotNull(log);
        assertEquals("USER_OPERATION", log.getEventType());
        assertEquals("user-123", log.getUserId());
        assertEquals("workspace-1", log.getWorkspaceId());
        assertTrue(log.isGranted());
    }

    @Test
    @DisplayName("测试创建系统事件审计日志")
    void testSystemEvent() {
        AuditLogEntity log = AuditLogEntity.systemEvent("LLM_CALL", "/api/llm/qwen", "LLM_SERVICE");

        assertNotNull(log);
        assertEquals("SYSTEM_EVENT", log.getEventType());
        assertEquals("LLM_SERVICE", log.getSourceSystem());
        assertTrue(log.isGranted());
    }

    @Test
    @DisplayName("测试创建业务操作审计日志")
    void testBusinessOperation() {
        AuditLogEntity log = AuditLogEntity.businessOperation(
            "user-123", "CREATE", "TASK", "task-123", "workspace-1"
        );

        assertNotNull(log);
        assertEquals("BUSINESS_OPERATION", log.getEventType());
        assertEquals("TASK", log.getObjectType());
        assertEquals("task-123", log.getObjectId());
        assertEquals("TASK/task-123", log.getResource());
    }

    @Test
    @DisplayName("测试创建错误事件审计日志")
    void testErrorEvent() {
        AuditLogEntity log = AuditLogEntity.errorEvent(
            "user-123", "EXECUTE", "/api/tasks/123", "Execution failed"
        );

        assertNotNull(log);
        assertEquals("SYSTEM_EVENT", log.getEventType());
        assertEquals("HIGH", log.getRiskLevel());
        assertEquals("ERROR", log.getStatusCode());
        assertEquals("Execution failed", log.getErrorMessage());
        assertFalse(log.isGranted());
    }

    @Test
    @DisplayName("测试设置高风险等级")
    void testSetHighRisk() {
        AuditLogEntity log = new AuditLogEntity();
        log.setHighRisk();

        assertEquals("HIGH", log.getRiskLevel());
    }

    @Test
    @DisplayName("测试设置关键风险等级")
    void testSetCriticalRisk() {
        AuditLogEntity log = new AuditLogEntity();
        log.setCriticalRisk();

        assertEquals("CRITICAL", log.getRiskLevel());
    }

    @Test
    @DisplayName("测试标记为已读")
    void testMarkAsRead() {
        AuditLogEntity log = new AuditLogEntity();
        log.setIsRead(false);

        log.markAsRead();

        assertTrue(log.getIsRead());
    }

    @Test
    @DisplayName("测试添加标签")
    void testAddTag() {
        AuditLogEntity log = new AuditLogEntity();

        // 测试添加第一个标签
        log.addTag("IMPORTANT");
        assertEquals("IMPORTANT", log.getTags());

        // 测试添加第二个标签
        log.addTag("URGENT");
        assertEquals("IMPORTANT,URGENT", log.getTags());

        // 测试添加重复标签
        log.addTag("IMPORTANT");
        assertEquals("IMPORTANT,URGENT", log.getTags());
    }

    @Test
    @DisplayName("测试设置和获取所有字段")
    void testAllFields() {
        AuditLogEntity log = new AuditLogEntity();

        Instant now = Instant.now();
        log.setLogId("log-123");
        log.setUserId("user-123");
        log.setAction("CREATE");
        log.setResource("/api/tasks");
        log.setGranted(true);
        log.setReason("Test reason");
        log.setTimestamp(now);
        log.setIpAddress("192.168.1.1");
        log.setUserAgent("Mozilla/5.0");
        log.setWorkspaceId("workspace-1");
        log.setSessionId("session-123");
        log.setRequestId("request-123");
        log.setDetails("{\"key\":\"value\"}");
        log.setRiskLevel("LOW");
        log.setSourceSystem("TEST_SYSTEM");
        log.setEventType("USER_OPERATION");
        log.setObjectType("TASK");
        log.setObjectId("task-123");
        log.setBeforeData("{\"title\":\"old\"}");
        log.setAfterData("{\"title\":\"new\"}");
        log.setDurationMs(1000L);
        log.setStatusCode("SUCCESS");
        log.setErrorMessage(null);
        log.setClientInfo("{\"browser\":\"Chrome\"}");
        log.setLocation("Beijing, China");
        log.setDeviceFingerprint("fp-123");
        log.setIsRead(true);
        log.setTags("TAG1,TAG2");
        log.setExtraData("{\"extra\":\"data\"}");

        assertEquals("log-123", log.getLogId());
        assertEquals("user-123", log.getUserId());
        assertEquals("CREATE", log.getAction());
        assertEquals("/api/tasks", log.getResource());
        assertTrue(log.isGranted());
        assertEquals("Test reason", log.getReason());
        assertEquals(now, log.getTimestamp());
        assertEquals("192.168.1.1", log.getIpAddress());
        assertEquals("Mozilla/5.0", log.getUserAgent());
        assertEquals("workspace-1", log.getWorkspaceId());
        assertEquals("session-123", log.getSessionId());
        assertEquals("request-123", log.getRequestId());
        assertEquals("{\"key\":\"value\"}", log.getDetails());
        assertEquals("LOW", log.getRiskLevel());
        assertEquals("TEST_SYSTEM", log.getSourceSystem());
        assertEquals("USER_OPERATION", log.getEventType());
        assertEquals("TASK", log.getObjectType());
        assertEquals("task-123", log.getObjectId());
        assertEquals("{\"title\":\"old\"}", log.getBeforeData());
        assertEquals("{\"title\":\"new\"}", log.getAfterData());
        assertEquals(1000L, log.getDurationMs());
        assertEquals("SUCCESS", log.getStatusCode());
        assertNull(log.getErrorMessage());
        assertEquals("{\"browser\":\"Chrome\"}", log.getClientInfo());
        assertEquals("Beijing, China", log.getLocation());
        assertEquals("fp-123", log.getDeviceFingerprint());
        assertTrue(log.getIsRead());
        assertEquals("TAG1,TAG2", log.getTags());
        assertEquals("{\"extra\":\"data\"}", log.getExtraData());
    }

    @Test
    @DisplayName("测试 PrePersist 回调")
    void testPrePersist() {
        AuditLogEntity log = new AuditLogEntity();
        // 构造方法中已经设置了 timestamp
        assertNotNull(log.getTimestamp());
    }
}
