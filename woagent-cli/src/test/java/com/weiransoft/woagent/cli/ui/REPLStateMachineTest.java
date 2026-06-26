package com.weiransoft.woagent.cli.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * REPLStateMachine 单元测试（纯源码测试）
 * 测试 REPL 状态机的状态转换逻辑
 */
@DisplayName("REPLStateMachine 状态机测试")
class REPLStateMachineTest {

    private REPLStateMachine stateMachine;

    @BeforeEach
    void setUp() {
        stateMachine = new REPLStateMachine();
    }

    @Test
    @DisplayName("初始状态为 NORMAL")
    void shouldStartInNormalState() {
        assertEquals(REPLStateMachine.REPLState.NORMAL, stateMachine.getCurrentState());
    }

    @Test
    @DisplayName("初始提示符为 'woagent> '")
    void shouldHaveNormalPrompt() {
        assertEquals("woagent> ", stateMachine.getPrompt());
    }

    @Nested
    @DisplayName("Swarm 对话模式")
    class SwarmChatMode {

        @Test
        @DisplayName("进入 Swarm 对话模式后状态正确")
        void shouldEnterSwarmChatMode() {
            stateMachine.enterSwarmChat("swarm-001");

            assertEquals(REPLStateMachine.REPLState.SWARM_CHAT,
                stateMachine.getCurrentState());
            assertTrue(stateMachine.isInSwarmChat());
            assertFalse(stateMachine.isInConfirmation());
        }

        @Test
        @DisplayName("Swarm 模式的提示符包含 Swarm ID")
        void shouldShowSwarmIdInPrompt() {
            stateMachine.enterSwarmChat("swarm-xyz-123");

            String prompt = stateMachine.getPrompt();
            assertTrue(prompt.contains("Swarm"));
            assertTrue(prompt.contains("swarm-xyz-123"));
        }

        @Test
        @DisplayName("getCurrentSwarmId 在 Swarm 模式返回正确的 ID")
        void shouldReturnSwarmIdInSwarmMode() {
            stateMachine.enterSwarmChat("my-team-42");

            assertTrue(stateMachine.getCurrentSwarmId().isPresent());
            assertEquals("my-team-42", stateMachine.getCurrentSwarmId().get());
        }

        @Test
        @DisplayName("getCurrentSwarmId 在非 Swarm 模式返回 empty")
        void shouldReturnEmptySwarmIdOutsideSwarmMode() {
            assertTrue(stateMachine.getCurrentSwarmId().isEmpty());
        }

        @Test
        @DisplayName("退出 Swarm 模式返回 NORMAL")
        void shouldReturnToNormalAfterExitingSwarmChat() {
            stateMachine.enterSwarmChat("swarm-001");
            REPLStateMachine.REPLState previous = stateMachine.exitCurrentMode();

            assertEquals(REPLStateMachine.REPLState.SWARM_CHAT, previous);
            assertEquals(REPLStateMachine.REPLState.NORMAL, stateMachine.getCurrentState());
            assertFalse(stateMachine.isInSwarmChat());
            assertTrue(stateMachine.getCurrentSwarmId().isEmpty());
        }

        @Test
        @DisplayName("Swarm 模式的聊天历史初始为空")
        void shouldStartWithEmptyChatHistory() {
            stateMachine.enterSwarmChat("swarm-001");

            List<Object> history = stateMachine.getChatHistory();
            assertNotNull(history);
            assertTrue(history.isEmpty());
        }

        @Test
        @DisplayName("添加聊天消息后历史正确增长")
        void shouldAccumulateChatHistory() {
            stateMachine.enterSwarmChat("swarm-001");

            stateMachine.addChatHistory("消息1");
            stateMachine.addChatHistory("消息2");
            stateMachine.addChatHistory("消息3");

            assertEquals(3, stateMachine.getChatHistory().size());
        }

        @Test
        @DisplayName("getChatHistory 返回副本不影响原始数据")
        void shouldReturnCopyOfChatHistory() {
            stateMachine.enterSwarmChat("swarm-001");
            stateMachine.addChatHistory("原始消息");

            List<Object> copy = stateMachine.getChatHistory();
            copy.add("修改");

            // 原始数据不受影响
            assertEquals(1, stateMachine.getChatHistory().size());
        }
    }

    @Nested
    @DisplayName("确认模式")
    class ConfirmationMode {

        @Test
        @DisplayName("进入确认模式后状态正确")
        void shouldEnterConfirmationMode() {
            stateMachine.enterConfirmationMode("删除所有任务");

            assertEquals(REPLStateMachine.REPLState.CONFIRMATION,
                stateMachine.getCurrentState());
            assertTrue(stateMachine.isInConfirmation());
            assertFalse(stateMachine.isInSwarmChat());
        }

        @Test
        @DisplayName("确认模式的提示符为 '[确认] '")
        void shouldShowConfirmationPrompt() {
            stateMachine.enterConfirmationMode("某操作");

            assertEquals("[确认] ", stateMachine.getPrompt());
        }

        @Test
        @DisplayName("getPendingIntent 在确认模式返回待确认意图")
        void shouldReturnPendingIntentInConfirmationMode() {
            stateMachine.enterConfirmationMode("CreateSwarmIntent");

            assertTrue(stateMachine.getPendingIntent().isPresent());
            assertEquals("CreateSwarmIntent", stateMachine.getPendingIntent().get());
        }

        @Test
        @DisplayName("退出确认模式清除意图")
        void shouldClearPendingIntentAfterExitingConfirmation() {
            stateMachine.enterConfirmationMode("某意图");
            stateMachine.exitConfirmationMode();

            assertEquals(REPLStateMachine.REPLState.NORMAL, stateMachine.getCurrentState());
            assertFalse(stateMachine.isInConfirmation());
            assertTrue(stateMachine.getPendingIntent().isEmpty());
        }
    }

    @Nested
    @DisplayName("状态上下文管理")
    class ContextManagement {

        @Test
        @DisplayName("切换 Swarm 对话时会清除之前的 Swarm 上下文")
        void shouldClearPreviousSwarmContextOnNewSwarm() {
            stateMachine.enterSwarmChat("swarm-001");
            stateMachine.addChatHistory("消息1");

            // 切换到新 Swarm
            stateMachine.enterSwarmChat("swarm-002");

            assertEquals("swarm-002", stateMachine.getCurrentSwarmId().get());
            assertTrue(stateMachine.getChatHistory().isEmpty());
        }

        @Test
        @DisplayName("退出 Swarm 后进入确认模式互不干扰")
        void shouldNotInterfereBetweenModes() {
            stateMachine.enterSwarmChat("swarm-001");
            stateMachine.exitCurrentMode();
            stateMachine.enterConfirmationMode("task");

            assertTrue(stateMachine.isInConfirmation());
            assertFalse(stateMachine.isInSwarmChat());
            assertTrue(stateMachine.getCurrentSwarmId().isEmpty());
        }
    }
}
