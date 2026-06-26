package com.weiransoft.woagent.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CollectionUtilsTest {

    @Test
    @DisplayName("验证集合判空")
    void testCollectionIsEmpty() {
        assertTrue(CollectionUtils.isEmpty((List<?>) null));
        assertTrue(CollectionUtils.isEmpty(Collections.emptyList()));
        assertFalse(CollectionUtils.isEmpty(Arrays.asList("a")));
    }

    @Test
    @DisplayName("验证集合非空")
    void testCollectionIsNotEmpty() {
        assertFalse(CollectionUtils.isNotEmpty((List<?>) null));
        assertFalse(CollectionUtils.isNotEmpty(Collections.emptyList()));
        assertTrue(CollectionUtils.isNotEmpty(Arrays.asList("a")));
    }

    @Test
    @DisplayName("验证Map判空")
    void testMapIsEmpty() {
        assertTrue(CollectionUtils.isEmpty((Map<?, ?>) null));
        assertTrue(CollectionUtils.isEmpty(Collections.emptyMap()));
        Map<String, String> map = new HashMap<>();
        map.put("key", "value");
        assertFalse(CollectionUtils.isEmpty(map));
    }

    @Test
    @DisplayName("验证Map非空")
    void testMapIsNotEmpty() {
        assertFalse(CollectionUtils.isNotEmpty((Map<?, ?>) null));
        assertFalse(CollectionUtils.isNotEmpty(Collections.emptyMap()));
        Map<String, String> map = new HashMap<>();
        map.put("key", "value");
        assertTrue(CollectionUtils.isNotEmpty(map));
    }

    @Test
    @DisplayName("验证集合大小获取")
    void testCollectionSize() {
        assertEquals(0, CollectionUtils.size((List<?>) null));
        assertEquals(0, CollectionUtils.size(Collections.emptyList()));
        assertEquals(1, CollectionUtils.size(Arrays.asList("a")));
    }

    @Test
    @DisplayName("验证Map大小获取")
    void testMapSize() {
        assertEquals(0, CollectionUtils.size((Map<?, ?>) null));
        assertEquals(0, CollectionUtils.size(Collections.emptyMap()));
        Map<String, String> map = new HashMap<>();
        map.put("key", "value");
        assertEquals(1, CollectionUtils.size(map));
    }
}
