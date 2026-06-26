package com.weiransoft.woagent.core.cache;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import reactor.test.StepVerifier;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class CacheServiceTest extends AbstractCoreIntegrationTest {

    @Autowired
    private CacheService cacheService;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    public void setUp() {
        super.setUp();
        // 清空缓存 - 确保Mono被订阅执行
        cacheService.clear().block();
    }

    @Test
    @DisplayName("同步 Put 和 Get 测试")
    void testPutAndGet() {
        System.out.println("=== 注入的 CacheService 类型: " + cacheService.getClass().getName() + " ===");
        System.out.println("=== CacheService 是否是 Stub: " + cacheService.getClass().getSimpleName().contains("Stub") + " ===");
        
        String cacheName = "testCache";
        String key = "key1";
        String value = "value1";

        cacheService.put(cacheName, key, value);

        Object retrieved = cacheService.get(cacheName, key);
        System.out.println("缓存值: " + retrieved + ", 类型: " + (retrieved != null ? retrieved.getClass().getName() : "null"));
        assertEquals(value, retrieved);
    }

    @Test
    @DisplayName("过期时间测试")
    void testExpiration() throws InterruptedException {
        String cacheName = "testCache";
        String key = "key_expire";
        String value = "value_expire";
        
        // 设置极短的过期时间：100ms
        cacheService.put(cacheName, key, value, Duration.ofMillis(100));

        // 立即获取应该存在
        assertEquals(value, cacheService.get(cacheName, key));

        // 等待过期
        Thread.sleep(150);

        // 再次获取应该为 null
        assertNull(cacheService.get(cacheName, key));
    }

    @Test
    @DisplayName("删除缓存")
    void testEvict() {
        String cacheName = "testCache";
        String key = "key_evict";
        String value = "value_evict";

        cacheService.put(cacheName, key, value);
        assertTrue(cacheService.evict(cacheName, key));

        assertNull(cacheService.get(cacheName, key));
    }

    @Test
    @DisplayName("清空缓存")
    void testClear() {
        String cacheName = "testCache";
        cacheService.put(cacheName, "k1", "v1");
        cacheService.put(cacheName, "k2", "v2");

        assertTrue(cacheService.clear(cacheName));

        assertNull(cacheService.get(cacheName, "k1"));
        assertNull(cacheService.get(cacheName, "k2"));
    }

    @Test
    @DisplayName("响应式 Set 和 Get 测试")
    void testReactiveSetAndGet() {
        String key = "react_key";
        String value = "react_value";

        StepVerifier.create(cacheService.set(key, value, Duration.ofMinutes(1)))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(cacheService.get(key))
                .expectNext(value)
                .verifyComplete();
    }

    @Test
    @DisplayName("响应式 Exists 测试")
    void testReactiveExists() {
        String key = "exist_key";
        String value = "exist_value";

        StepVerifier.create(cacheService.exists(key))
                .expectNext(false)
                .verifyComplete();

        cacheService.set(key, value, Duration.ofMinutes(1)).block();

        StepVerifier.create(cacheService.exists(key))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("响应式 Delete 测试")
    void testReactiveDelete() {
        String key = "del_key";
        String value = "del_value";

        cacheService.set(key, value, Duration.ofMinutes(1)).block();

        StepVerifier.create(cacheService.delete(key))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(cacheService.exists(key))
                .expectNext(false)
                .verifyComplete();
    }
    
    @Test
    @DisplayName("类型转换测试")
    void testTypeConversion() {
        // 测试数字转换
        // 注意：CacheService 内部的 convertToString 和 convertFromString 实现比较简单
        // convertFromString 尝试解析 Long 然后 Double，否则返回 String
        
        String cacheName = "testCache";
        String key = "num_key";
        Long value = 12345L;
        
        cacheService.put(cacheName, key, value);
        
        // 取回时应该是 Long
        Object retrieved = cacheService.get(cacheName, key);
        assertEquals(value, retrieved);
        
        // Double 测试
        String doubleKey = "double_key";
        Double doubleVal = 123.45;
        cacheService.put(cacheName, doubleKey, doubleVal);
        
        Object retrievedDouble = cacheService.get(cacheName, doubleKey);
        assertEquals(doubleVal, retrievedDouble);
    }
}
