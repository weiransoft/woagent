package com.weiransoft.woagent.cli.intent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ConversationManager 单元测试（纯源码测试）
 * 测试消息截断逻辑（无需外部依赖）
 */
@DisplayName("ConversationManager 消息截断测试")
class ConversationManagerTest {

    private final ConversationManager manager = new ConversationManager();

    @Test
    @DisplayName("null 输入返回空字符串")
    void shouldReturnEmptyForNull() {
        assertEquals("", manager.truncateMessage(null, 100));
    }

    @Test
    @DisplayName("短消息不截断")
    void shouldNotTruncateShortMessage() {
        assertEquals("短消息", manager.truncateMessage("短消息", 100));
    }

    @Test
    @DisplayName("刚好等于限制长度不截断")
    void shouldNotTruncateExactLength() {
        String msg = "1234567890";
        assertEquals("1234567890", manager.truncateMessage(msg, 10));
    }

    @Test
    @DisplayName("超长消息截断并添加省略号")
    void shouldTruncateLongMessage() {
        String msg = "12345678901234567890";
        String result = manager.truncateMessage(msg, 10);
        assertEquals(10, result.length());
        assertTrue(result.endsWith("..."));
    }

    @Test
    @DisplayName("中文超长消息截断")
    void shouldTruncateChineseMessage() {
        String msg = "这是一条非常长的中文测试消息";
        String result = manager.truncateMessage(msg, 10);
        assertTrue(result.length() <= 10);
        assertTrue(result.endsWith("..."));
    }

    @Test
    @DisplayName("刚好超过限制 1 个字符")
    void shouldTruncateJustOverLimit() {
        String msg = "12345678901";
        String result = manager.truncateMessage(msg, 10);
        assertEquals(10, result.length());
        assertTrue(result.endsWith("..."));
    }

    @Test
    @DisplayName("限制为 3 时返回省略号本身")
    void shouldReturnJustEllipsisAtMinLimit() {
        assertEquals("...", manager.truncateMessage("123456", 3));
    }
}
