package com.weiransoft.woagent.business.swarm.comm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AgentMessage 单元测试
 *
 * @author Test
 * @since 2026-03-29
 */
class AgentMessageTest {

    @Test
    @DisplayName("测试 Builder 模式创建消息")
    void testBuilderPattern() {
        AgentMessage message = AgentMessage.builder()
            .messageId("msg-001")
            .sourceAgentId("agent-A")
            .targetAgentId("agent-B")
            .swarmId("swarm-1")
            .messageType(AgentMessage.MessageType.REQUEST)
            .content("测试内容")
            .taskId("task-001")
            .priority(AgentMessage.MessagePriority.HIGH)
            .persistent(true)
            .build();

        assertEquals("msg-001", message.getMessageId());
        assertEquals("agent-A", message.getSourceAgentId());
        assertEquals("agent-B", message.getTargetAgentId());
        assertEquals("swarm-1", message.getSwarmId());
        assertEquals(AgentMessage.MessageType.REQUEST, message.getMessageType());
        assertEquals("测试内容", message.getContent());
        assertEquals(AgentMessage.MessagePriority.HIGH, message.getPriority());
        assertTrue(message.isPersistent());
    }

    @Test
    @DisplayName("测试创建请求消息")
    void testCreateRequest() {
        AgentMessage message = AgentMessage.createRequest(
            "source", "target", "task-001", "请求内容"
        );

        assertNotNull(message.getMessageId());
        assertEquals("source", message.getSourceAgentId());
        assertEquals("target", message.getTargetAgentId());
        assertEquals(AgentMessage.MessageType.REQUEST, message.getMessageType());
        assertEquals("请求内容", message.getContent());
    }

    @Test
    @DisplayName("测试创建响应消息")
    void testCreateResponse() {
        AgentMessage message = AgentMessage.createResponse(
            "source", "target", "parent-msg-id", "响应内容"
        );

        assertEquals(AgentMessage.MessageType.RESPONSE, message.getMessageType());
        assertEquals("parent-msg-id", message.getParentMessageId());
    }

    @Test
    @DisplayName("测试创建进度消息")
    void testCreateProgress() {
        AgentMessage message = AgentMessage.createProgress(
            "source", "target", "task-001", 50
        );

        assertEquals(AgentMessage.MessageType.PROGRESS, message.getMessageType());
        assertEquals(50, message.getContent());
    }

    @Test
    @DisplayName("测试创建通知消息")
    void testCreateNotification() {
        AgentMessage message = AgentMessage.createNotification(
            "source", "swarm-1", "系统通知"
        );

        assertEquals(AgentMessage.MessageType.NOTIFICATION, message.getMessageType());
        assertTrue(message.isBroadcast());
    }

    @Test
    @DisplayName("测试消息过期检查")
    void testIsExpired() {
        // 未设置过期时间
        AgentMessage message1 = AgentMessage.createRequest(
            "source", "target", "task", "内容"
        );
        assertFalse(message1.isExpired());

        // 设置已过期的过期时间
        AgentMessage message2 = AgentMessage.builder()
            .messageType(AgentMessage.MessageType.REQUEST)
            .content("内容")
            .expiresAt(System.currentTimeMillis() - 1000) // 1秒前过期
            .build();
        assertTrue(message2.isExpired());

        // 设置未来的过期时间
        AgentMessage message3 = AgentMessage.builder()
            .messageType(AgentMessage.MessageType.REQUEST)
            .content("内容")
            .expiresAt(System.currentTimeMillis() + 60000) // 1分钟后过期
            .build();
        assertFalse(message3.isExpired());
    }

    @Test
    @DisplayName("测试广播消息判断")
    void testIsBroadcast() {
        AgentMessage broadcast = AgentMessage.createNotification("source", "swarm", "广播");
        assertTrue(broadcast.isBroadcast());

        AgentMessage unicast = AgentMessage.createRequest("source", "target", "task", "单播");
        assertFalse(unicast.isBroadcast());
    }

    @Test
    @DisplayName("测试紧急消息判断")
    void testIsUrgent() {
        AgentMessage urgent = AgentMessage.builder()
            .messageType(AgentMessage.MessageType.REQUEST)
            .priority(AgentMessage.MessagePriority.URGENT)
            .build();
        assertTrue(urgent.isUrgent());

        AgentMessage normal = AgentMessage.builder()
            .messageType(AgentMessage.MessageType.REQUEST)
            .priority(AgentMessage.MessagePriority.NORMAL)
            .build();
        assertFalse(normal.isUrgent());
    }

    @Test
    @DisplayName("测试消息年龄计算")
    void testGetAgeMs() {
        AgentMessage message = AgentMessage.createRequest(
            "source", "target", "task", "内容"
        );

        // 消息刚创建，年龄应该很小
        assertTrue(message.getAgeMs() < 100);
    }

    @Test
    @DisplayName("测试添加相关文件")
    void testAddRelatedFile() {
        AgentMessage message = AgentMessage.createRequest(
            "source", "target", "task", "内容"
        );

        message.addRelatedFile("/path/to/file1.java");
        message.addRelatedFile("/path/to/file2.java");

        assertEquals(2, message.getMetadata().getRelatedFiles().size());
    }

    @Test
    @DisplayName("测试添加相关工具")
    void testAddRelatedTool() {
        AgentMessage message = AgentMessage.createRequest(
            "source", "target", "task", "内容"
        );

        message.addRelatedTool("tool1");
        message.addRelatedTool("tool2");

        assertEquals(2, message.getMetadata().getRelatedTools().size());
    }

    @Test
    @DisplayName("测试消息类型枚举")
    void testMessageTypeEnum() {
        for (AgentMessage.MessageType type : AgentMessage.MessageType.values()) {
            assertNotNull(type.getDescription());
            assertTrue(type.getDescription().length() > 0);
        }
    }

    @Test
    @DisplayName("测试消息优先级枚举")
    void testMessagePriorityEnum() {
        for (AgentMessage.MessagePriority priority : AgentMessage.MessagePriority.values()) {
            assertTrue(priority.getLevel() > 0);
            assertNotNull(priority.getDescription());
        }
    }

    @Test
    @DisplayName("测试 toString 方法")
    void testToString() {
        AgentMessage message = AgentMessage.createRequest(
            "source", "target", "task", "内容"
        );

        String str = message.toString();
        assertNotNull(str);
        assertTrue(str.contains("source"));
        assertTrue(str.contains("REQUEST"));
    }
}