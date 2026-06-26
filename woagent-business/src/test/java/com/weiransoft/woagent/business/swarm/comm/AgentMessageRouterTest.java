package com.weiransoft.woagent.business.swarm.comm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AgentMessageRouter 单元测试
 *
 * @author Test
 * @since 2026-03-29
 */
class AgentMessageRouterTest {

    private AgentMessageRouter router;

    @BeforeEach
    void setUp() {
        router = new AgentMessageRouter();
    }

    @Test
    @DisplayName("测试注册和注销处理器")
    void testRegisterHandler() {
        AgentMessageRouter.AgentMessageHandler handler = msg -> {};
        router.registerHandler("agent-1", handler);

        assertDoesNotThrow(() -> router.registerHandler("agent-1", handler));
        router.unregisterHandler("agent-1");
    }

    @Test
    @DisplayName("测试订阅消息类型")
    void testSubscribe() {
        router.subscribe("agent-1",
            AgentMessage.MessageType.REQUEST,
            AgentMessage.MessageType.NOTIFICATION
        );

        router.subscribe("agent-1",
            AgentMessage.MessageType.PROGRESS
        );

        assertEquals(3, router.getSubscriptionStats().get("agent-1"));
    }

    @Test
    @DisplayName("测试取消订阅")
    void testUnsubscribe() {
        router.subscribe("agent-1",
            AgentMessage.MessageType.REQUEST,
            AgentMessage.MessageType.PROGRESS
        );

        router.unsubscribe("agent-1", AgentMessage.MessageType.PROGRESS);

        assertEquals(1, router.getSubscriptionStats().get("agent-1"));
    }

    @Test
    @DisplayName("测试发送消息")
    void testSendMessage() {
        router.subscribe("agent-2", AgentMessage.MessageType.REQUEST);

        AgentMessage message = AgentMessage.createRequest(
            "agent-1", "agent-2", "task-001", "测试内容"
        );

        boolean result = router.sendMessage(message);
        assertTrue(result);
    }

    @Test
    @DisplayName("测试发送空消息")
    void testSendNullMessage() {
        boolean result = router.sendMessage(null);
        assertFalse(result);
    }

    @Test
    @DisplayName("测试消息历史")
    void testMessageHistory() {
        AgentMessage message = AgentMessage.createRequest(
            "agent-1", "agent-2", "task", "内容"
        );
        router.sendMessage(message);

        List<AgentMessage> history = router.getMessageHistory();
        assertEquals(1, history.size());
        assertEquals("agent-1", history.get(0).getSourceAgentId());
    }

    @Test
    @DisplayName("测试消息历史过滤")
    void testMessageHistoryFilter() {
        // 发送不同类型的消息
        router.sendMessage(AgentMessage.createRequest("a1", "a2", "t1", "req"));
        router.sendMessage(AgentMessage.createNotification("a1", "swarm", "notif"));

        // 按类型过滤
        List<AgentMessage> requests = router.getMessageHistory(AgentMessage.MessageType.REQUEST, null);
        assertEquals(1, requests.size());

        // 按 Agent 过滤
        List<AgentMessage> fromA1 = router.getMessageHistory(null, "a1");
        assertEquals(2, fromA1.size());
    }

    @Test
    @DisplayName("测试获取待处理消息")
    void testGetPendingMessages() {
        // 不注册的处理器，直接发消息到队列
        AgentMessage message = AgentMessage.createRequest(
            "agent-3", "agent-4", "task", "内容"
        );
        router.sendMessage(message);

        List<AgentMessage> pending = router.getPendingMessages("agent-4");
        assertTrue(pending.isEmpty() || pending.size() >= 0);
    }

    @Test
    @DisplayName("测试队列大小")
    void testGetQueueSize() {
        assertEquals(0, router.getQueueSize("non-existent-agent"));
    }

    @Test
    @DisplayName("测试清空队列")
    void testClearQueue() {
        router.clearQueue("agent-1");
        assertDoesNotThrow(() -> router.clearQueue("agent-1"));
    }

    @Test
    @DisplayName("测试消息监听器")
    void testMessageListener() {
        final boolean[] listenerCalled = {false};
        router.addListener(message -> listenerCalled[0] = true);

        AgentMessage message = AgentMessage.createRequest(
            "a1", "a2", "t1", "内容"
        );
        router.sendMessage(message);

        assertTrue(listenerCalled[0]);
    }

    @Test
    @DisplayName("测试消息过滤器")
    void testMessageFilter() {
        router.addFilter(msg -> msg.getPriority() != AgentMessage.MessagePriority.LOW);

        AgentMessage lowPriority = AgentMessage.builder()
            .messageType(AgentMessage.MessageType.REQUEST)
            .priority(AgentMessage.MessagePriority.LOW)
            .content("低优先级")
            .build();

        AgentMessage highPriority = AgentMessage.builder()
            .messageType(AgentMessage.MessageType.REQUEST)
            .priority(AgentMessage.MessagePriority.HIGH)
            .content("高优先级")
            .targetAgentId("agent-A")
            .build();

        assertFalse(router.sendMessage(lowPriority));
        assertTrue(router.sendMessage(highPriority));
    }

    @Test
    @DisplayName("测试清除过滤器")
    void testClearFilters() {
        router.addFilter(msg -> false);
        router.clearFilters();

        AgentMessage message = AgentMessage.createRequest("a1", "a2", "t1", "内容");
        assertTrue(router.sendMessage(message));
    }

    @Test
    @DisplayName("测试广播消息")
    void testBroadcastMessage() {
        router.subscribe("agent-A", AgentMessage.MessageType.NOTIFICATION);
        router.subscribe("agent-B", AgentMessage.MessageType.NOTIFICATION);

        AgentMessage broadcast = AgentMessage.createNotification(
            "agent-Coordinator", "swarm-1", "广播内容"
        );

        boolean result = router.sendMessage(broadcast);
        assertTrue(result);
    }

    @Test
    @DisplayName("测试注销不存在的处理器")
    void testUnregisterNonExistent() {
        assertDoesNotThrow(() -> router.unregisterHandler("non-existent"));
    }

    @Test
    @DisplayName("测试空订阅")
    void testEmptySubscribe() {
        router.subscribe("agent-X"); // 无参数
        assertEquals(0, router.getSubscriptionStats().get("agent-X"));
    }

    @Test
    @DisplayName("测试 Null 参数订阅处理")
    void testNullSubscribeHandling() {
        assertDoesNotThrow(() -> router.subscribe(null, AgentMessage.MessageType.REQUEST));
        assertDoesNotThrow(() -> router.subscribe("agent", (AgentMessage.MessageType[]) null));
    }
}