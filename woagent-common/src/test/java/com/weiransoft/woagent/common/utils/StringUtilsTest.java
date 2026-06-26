package com.weiransoft.woagent.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StringUtilsTest {

    @Test
    @DisplayName("验证字符串判空")
    void testIsEmpty() {
        assertTrue(StringUtils.isEmpty(null));
        assertTrue(StringUtils.isEmpty(""));
        assertTrue(StringUtils.isEmpty("  "));
        assertFalse(StringUtils.isEmpty("a"));
    }

    @Test
    @DisplayName("验证字符串非空")
    void testIsNotEmpty() {
        assertFalse(StringUtils.isNotEmpty(null));
        assertFalse(StringUtils.isNotEmpty(""));
        assertFalse(StringUtils.isNotEmpty("  "));
        assertTrue(StringUtils.isNotEmpty("a"));
    }

    @Test
    @DisplayName("验证字符串空白")
    void testIsBlank() {
        assertTrue(StringUtils.isBlank(null));
        assertTrue(StringUtils.isBlank(""));
        assertTrue(StringUtils.isBlank("  "));
        assertFalse(StringUtils.isBlank("a"));
    }

    @Test
    @DisplayName("验证字符串非空白")
    void testIsNotBlank() {
        assertFalse(StringUtils.isNotBlank(null));
        assertFalse(StringUtils.isNotBlank(""));
        assertFalse(StringUtils.isNotBlank("  "));
        assertTrue(StringUtils.isNotBlank("a"));
    }

    @Test
    @DisplayName("验证安全获取")
    void testSafeGet() {
        assertEquals("", StringUtils.safeGet(null));
        assertEquals("", StringUtils.safeGet(""));
        assertEquals("abc", StringUtils.safeGet("abc"));
    }

    @Test
    @DisplayName("验证字符串截断")
    void testTruncate() {
        assertNull(StringUtils.truncate(null, 5));
        assertEquals("abc", StringUtils.truncate("abc", 5));
        assertEquals("abc...", StringUtils.truncate("abcdef", 3));
    }

    @Test
    @DisplayName("验证字符串格式化")
    void testFormat() {
        assertNull(StringUtils.format(null));
        assertEquals("abc", StringUtils.format("abc"));
        assertEquals("hello world", StringUtils.format("hello %s", "world"));
    }
}
