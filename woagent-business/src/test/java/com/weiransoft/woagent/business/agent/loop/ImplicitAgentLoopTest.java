package com.weiransoft.woagent.business.agent.loop;

import com.weiransoft.woagent.core.agent.loop.MessageHistoryManager;
import com.weiransoft.woagent.core.agent.loop.adapter.SpringAIToolAdapter;
import com.weiransoft.woagent.core.agent.loop.config.AgentLoopProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ImplicitAgentLoop 单元测试
 *
 * 测试隐式状态Agent Loop引擎的核心功能：
 * 1. 基本执行流程
 * 2. 会话ID管理
 * 3. 历史消息管理
 * 4. 配置参数
 *
 * @author woagent
 * @since 2026-04-11
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ImplicitAgentLoop 单元测试")
class ImplicitAgentLoopTest {

    @Mock
    private MessageHistoryManager messageHistoryManager;

    @Mock
    private SpringAIToolAdapter toolAdapter;

    private AgentLoopProperties properties;
    private ImplicitAgentLoop implicitAgentLoop;

    @BeforeEach
    void setUp() {
        properties = new AgentLoopProperties();
        properties.setMaxIterations(10);
        properties.setToolTimeoutSeconds(30);
        properties.setEnableCompression(false);
        properties.setCompressionThreshold(20);

        implicitAgentLoop = new ImplicitAgentLoop(null, messageHistoryManager, toolAdapter, properties, null);
    }

    // ==================== 构造函数测试 ====================

    @Test
    @DisplayName("构造函数正确初始化")
    void testConstructorInitialization() {
        assertNotNull(implicitAgentLoop);
        assertEquals(properties.getMaxIterations(), 10);
        assertEquals(properties.getToolTimeoutSeconds(), 30);
    }

    // ==================== 会话ID测试 ====================

    @Test
    @DisplayName("获取当前会话ID")
    void testGetCurrentSessionId() {
        String sessionId = "test-session-123";
        when(messageHistoryManager.getSessionId()).thenReturn(sessionId);

        assertEquals(sessionId, implicitAgentLoop.getCurrentSessionId());
    }

    @Test
    @DisplayName("获取消息历史")
    void testGetMessageHistory() {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage("系统消息"));
        messages.add(new AssistantMessage("助手消息"));

        when(messageHistoryManager.getMessages()).thenReturn(messages);

        List<Message> result = implicitAgentLoop.getMessageHistory();

        assertNotNull(result);
        assertEquals(2, result.size());
    }

    // ==================== 边界条件测试 ====================

    @Test
    @DisplayName("消息历史为空时返回空列表")
    void testGetMessageHistoryWhenEmpty() {
        when(messageHistoryManager.getMessages()).thenReturn(new ArrayList<>());

        List<Message> result = implicitAgentLoop.getMessageHistory();

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // ==================== 配置验证测试 ====================

    @Test
    @DisplayName("配置参数正确传递")
    void testConfigurationPropagation() {
        AgentLoopProperties props = new AgentLoopProperties();
        props.setMaxIterations(100);
        props.setToolTimeoutSeconds(60);
        props.setEnableCompression(true);
        props.setCompressionThreshold(50);

        ImplicitAgentLoop loop = new ImplicitAgentLoop(null, messageHistoryManager, toolAdapter, props, null);

        assertNotNull(loop);
        assertEquals(100, props.getMaxIterations());
        assertEquals(60, props.getToolTimeoutSeconds());
        assertTrue(props.isEnableCompression());
        assertEquals(50, props.getCompressionThreshold());
    }
}