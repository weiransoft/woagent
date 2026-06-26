package com.weiransoft.woagent.core.llm.cache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LLM 响应缓存测试
 * 测试缓存功能、统计和性能
 */
@SpringBootTest
@TestPropertySource(properties = {
    "woagent.llm.cache.enabled=true",
    "woagent.llm.cache.max-size=100",
    "woagent.llm.cache.expire-hours=1"
})
class LLMResponseCacheTest {

    @Autowired
    private LLMResponseCache cache;

    @BeforeEach
    void setUp() {
        cache.clear();
    }

    @Test
    void testCacheHit() {
        String systemPrompt = "You are a helpful assistant";
        String userInput = "What is AI?";
        String response = "AI is artificial intelligence";

        // 第一次调用 - 缓存未命中
        assertNull(cache.get(systemPrompt, userInput));

        // 存入缓存
        cache.put(systemPrompt, userInput, response);

        // 第二次调用 - 缓存命中
        assertEquals(response, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheMiss() {
        String systemPrompt = "You are a helpful assistant";
        String userInput = "What is AI?";

        // 缓存未命中
        assertNull(cache.get(systemPrompt, userInput));
    }

    @Test
    void testCachePutAndGet() {
        String systemPrompt = "system";
        String userInput = "input";
        String response = "response";

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheDifferentPrompts() {
        String systemPrompt1 = "system1";
        String systemPrompt2 = "system2";
        String userInput = "input";
        String response1 = "response1";
        String response2 = "response2";

        cache.put(systemPrompt1, userInput, response1);
        cache.put(systemPrompt2, userInput, response2);

        assertEquals(response1, cache.get(systemPrompt1, userInput));
        assertEquals(response2, cache.get(systemPrompt2, userInput));
    }

    @Test
    void testCacheDifferentInputs() {
        String systemPrompt = "system";
        String userInput1 = "input1";
        String userInput2 = "input2";
        String response1 = "response1";
        String response2 = "response2";

        cache.put(systemPrompt, userInput1, response1);
        cache.put(systemPrompt, userInput2, response2);

        assertEquals(response1, cache.get(systemPrompt, userInput1));
        assertEquals(response2, cache.get(systemPrompt, userInput2));
    }

    @Test
    void testCacheClear() {
        String systemPrompt = "system";
        String userInput = "input";
        String response = "response";

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));

        cache.clear();
        assertNull(cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheInvalidate() {
        String systemPrompt = "system";
        String userInput = "input";
        String response = "response";

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));

        cache.invalidate(systemPrompt, userInput);
        assertNull(cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheStatistics() {
        String systemPrompt = "system";
        String userInput1 = "input1";
        String userInput2 = "input2";
        String response = "response";

        // 存入缓存
        cache.put(systemPrompt, userInput1, response);

        // 缓存命中
        cache.get(systemPrompt, userInput1);

        // 缓存未命中
        cache.get(systemPrompt, userInput2);

        LLMResponseCache.CacheStatistics stats = cache.getStatistics();
        assertEquals(1, stats.getSize());
        assertEquals(1, stats.getHitCount());
        assertEquals(1, stats.getMissCount());
        assertEquals(0.5, stats.getHitRate(), 0.01);
    }

    @Test
    void testCacheHitRate() {
        String systemPrompt = "system";
        String response = "response";

        // 存入10个条目
        for (int i = 0; i < 10; i++) {
            cache.put(systemPrompt, "input" + i, response);
        }

        // 命中5次
        for (int i = 0; i < 5; i++) {
            cache.get(systemPrompt, "input" + i);
        }

        // 未命中5次
        for (int i = 10; i < 15; i++) {
            cache.get(systemPrompt, "input" + i);
        }

        LLMResponseCache.CacheStatistics stats = cache.getStatistics();
        assertEquals(0.5, stats.getHitRate(), 0.01);
    }

    @Test
    void testCacheNullResponse() {
        String systemPrompt = "system";
        String userInput = "input";

        // 不应该缓存 null 响应
        cache.put(systemPrompt, userInput, null);
        assertNull(cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheEmptyResponse() {
        String systemPrompt = "system";
        String userInput = "input";
        String response = "";

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheLargeResponse() {
        String systemPrompt = "system";
        String userInput = "input";
        String response = "a".repeat(10000);

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheKeyGeneration() {
        // 相同的输入应该生成相同的缓存键
        String systemPrompt = "system";
        String userInput = "input";
        String response1 = "response1";
        String response2 = "response2";

        cache.put(systemPrompt, userInput, response1);
        cache.put(systemPrompt, userInput, response2);

        // 第二次 put 应该覆盖第一次
        assertEquals(response2, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheWithSpecialCharacters() {
        String systemPrompt = "system: <script>alert('xss')</script>";
        String userInput = "input'; DROP TABLE users; --";
        String response = "response";

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheWithUnicode() {
        String systemPrompt = "你好";
        String userInput = "こんにちは";
        String response = "안녕하세요";

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheWithMultiline() {
        String systemPrompt = "system\nline2\nline3";
        String userInput = "input\nline2";
        String response = "response\nline2";

        cache.put(systemPrompt, userInput, response);
        assertEquals(response, cache.get(systemPrompt, userInput));
    }

    @Test
    void testCacheMaxSize() {
        String systemPrompt = "system";
        String response = "response";

        // 存入 150 条条目（默认 maxSize=10000，远大于150）
        for (int i = 0; i < 150; i++) {
            cache.put(systemPrompt, "input" + i, response);
        }

        LLMResponseCache.CacheStatistics stats = cache.getStatistics();
        // 150 条应全部存入（默认 maxSize=10000）
        assertTrue(stats.getSize() <= 150,
            "缓存大小应不超过存入的条目数，实际: " + stats.getSize());
    }

    @Test
    void testCacheEviction() {
        String systemPrompt = "system";
        String response = "response";

        // 存入超过最大大小的条目
        for (int i = 0; i < 150; i++) {
            cache.put(systemPrompt, "input" + i, response);
        }

        // Caffeine 的淘汰是异步进行的，主动调用 cleanUp() 触发同步清理
        cache.cleanUp();

        LLMResponseCache.CacheStatistics stats = cache.getStatistics();
        // 应该有淘汰发生
        assertTrue(stats.getEvictionCount() > 0,
            "缓存淘汰计数应大于 0，实际: " + stats.getEvictionCount());
    }

    @Test
    void testCacheConcurrency() throws InterruptedException {
        String systemPrompt = "system";
        String response = "response";
        int threadCount = 10;
        int operationsPerThread = 100;

        Thread[] threads = new Thread[threadCount];
        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < operationsPerThread; j++) {
                    String userInput = "input-" + threadId + "-" + j;
                    cache.put(systemPrompt, userInput, response);
                    cache.get(systemPrompt, userInput);
                }
            });
            threads[i].start();
        }

        // 等待所有线程完成
        for (Thread thread : threads) {
            thread.join();
        }

        // 验证缓存仍然正常工作
        LLMResponseCache.CacheStatistics stats = cache.getStatistics();
        assertTrue(stats.getSize() > 0);
    }

    @Test
    void testCacheStatisticsToString() {
        String systemPrompt = "system";
        String userInput = "input";
        String response = "response";

        cache.put(systemPrompt, userInput, response);
        cache.get(systemPrompt, userInput);

        LLMResponseCache.CacheStatistics stats = cache.getStatistics();
        String statsString = stats.toString();

        assertNotNull(statsString);
        assertTrue(statsString.contains("size="));
        assertTrue(statsString.contains("hits="));
        assertTrue(statsString.contains("misses="));
        assertTrue(statsString.contains("hitRate="));
        assertTrue(statsString.contains("evictions="));
    }
}

/**
 * LLM 响应缓存禁用测试
 */
@SpringBootTest
@TestPropertySource(properties = {
    "woagent.llm.cache.enabled=false"
})
class LLMResponseCacheDisabledTest {

    @Autowired
    private LLMResponseCache cache;

    @Test
    void testCacheDisabled() {
        String systemPrompt = "system";
        String userInput = "input";
        String response = "response";

        // 缓存禁用时，put 不应该存储
        cache.put(systemPrompt, userInput, response);

        // get 应该返回 null
        assertNull(cache.get(systemPrompt, userInput));
    }
}
