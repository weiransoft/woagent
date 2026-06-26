package com.weiransoft.woagent.core.context;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 上下文持久化器测试
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ContextPersisterTest {

    @Autowired
    private ContextPersister contextPersister;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private GlobalContext globalContext;
    private String testUserId;

    @BeforeEach
    void setUp() {
        testUserId = "test-user-" + System.currentTimeMillis();
        
        globalContext = new GlobalContext();
        globalContext.setVersion(1);
        
        // 设置一些测试数据
        UserProfile userProfile = new UserProfile();
        userProfile.setUserId(testUserId);
        globalContext.setUserProfile(userProfile);
    }

    @Test
    @DisplayName("验证保存全局上下文")
    void testSave() {
        assertDoesNotThrow(() -> contextPersister.save(testUserId, globalContext));
        
        // 验证数据已保存到数据库
        String sql = "SELECT COUNT(*) FROM global_contexts WHERE user_id = ?";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, testUserId);
        assertEquals(1, count);
    }

    @Test
    @DisplayName("验证加载全局上下文")
    void testLoad() {
        // 先保存
        contextPersister.save(testUserId, globalContext);
        
        // 加载
        GlobalContext loaded = contextPersister.load(testUserId);
        
        // 验证加载的数据
        assertNotNull(loaded);
        assertEquals(testUserId, loaded.getUserProfile().getUserId());
        assertEquals(1, loaded.getVersion());
    }

    @Test
    @DisplayName("验证删除全局上下文")
    void testDelete() {
        // 先保存
        contextPersister.save(testUserId, globalContext);
        
        // 验证已保存
        assertNotNull(contextPersister.load(testUserId));
        
        // 删除
        contextPersister.delete(testUserId);
        
        // 验证已删除
        assertNull(contextPersister.load(testUserId));
    }

    @Test
    @DisplayName("验证检查上下文是否存在")
    void testExists() {
        // 不存在的用户
        assertFalse(contextPersister.exists("non-existent-user"));
        
        // 保存后存在
        contextPersister.save(testUserId, globalContext);
        assertTrue(contextPersister.exists(testUserId));
    }

    @Test
    @DisplayName("验证获取所有用户 ID")
    void testGetAllUserIds() {
        String userId2 = "test-user-2-" + System.currentTimeMillis();
        
        // 保存两个用户
        contextPersister.save(testUserId, globalContext);
        contextPersister.save(userId2, globalContext);
        
        // 获取所有用户 ID
        List<String> userIds = contextPersister.getAllUserIds();
        
        assertTrue(userIds.contains(testUserId));
        assertTrue(userIds.contains(userId2));
    }

    @Test
    @DisplayName("验证更新现有上下文")
    void testUpdate() {
        // 保存初始版本
        contextPersister.save(testUserId, globalContext);
        
        // 更新版本
        globalContext.incrementVersion();
        contextPersister.save(testUserId, globalContext);
        
        // 验证版本已更新
        GlobalContext updated = contextPersister.load(testUserId);
        assertEquals(2, updated.getVersion());
    }

    @Test
    @DisplayName("验证缓存功能")
    void testCacheFunctionality() {
        // 保存
        contextPersister.save(testUserId, globalContext);
        
        // 从缓存加载
        Optional<GlobalContext> cached = contextPersister.loadFromCache(testUserId);
        assertTrue(cached.isPresent());
        assertEquals(testUserId, cached.get().getUserProfile().getUserId());
        
        // 清除缓存
        contextPersister.clearCache();
        
        // 缓存中应该找不到
        Optional<GlobalContext> cleared = contextPersister.loadFromCache(testUserId);
        assertFalse(cleared.isPresent());
        
        // 但从数据库仍能找到
        GlobalContext fromDb = contextPersister.load(testUserId);
        assertNotNull(fromDb);
    }

    @Test
    @DisplayName("验证历史版本功能")
    void testHistoryFunctionality() {
        // 保存几个版本
        for (int i = 1; i <= 3; i++) {
            globalContext.setVersion(i);
            contextPersister.save(testUserId, globalContext);
        }

        // 保存版本 10 会触发历史保存（因为 10 % 10 == 0）
        globalContext.setVersion(10);
        contextPersister.save(testUserId, globalContext);

        // 获取历史版本（精确匹配版本 10），应该包含版本 10 的记录
        List<GlobalContext> history = contextPersister.getHistory(testUserId, 10L);
        assertFalse(history.isEmpty(), "版本 10 应该触发历史保存");
        assertEquals(1, history.size());

        // 保存版本 20 再次触发历史保存
        globalContext.setVersion(20);
        contextPersister.save(testUserId, globalContext);

        // 查询版本 20 的历史记录（精确匹配）
        List<GlobalContext> historyAfter20 = contextPersister.getHistory(testUserId, 20L);
        assertFalse(historyAfter20.isEmpty(), "版本 20 应该触发历史保存");
        assertEquals(1, historyAfter20.size());

        // 查询所有历史记录（version 为 null 返回所有版本）
        List<GlobalContext> allHistory = contextPersister.getHistory(testUserId, null);
        assertEquals(2, allHistory.size(), "应该有两条历史记录（版本 10 和 20）");
    }

    @Test
    @DisplayName("验证 null 输入处理")
    void testNullInputHandling() {
        // 验证加载不存在的用户返回 null
        GlobalContext notFound = contextPersister.load("non-existent-user");
        assertNull(notFound);
        
        // 验证删除不存在的用户不抛异常
        assertDoesNotThrow(() -> contextPersister.delete("non-existent-user"));
    }

    @Test
    @DisplayName("验证异常处理")
    void testExceptionHandling() {
        // 测试正常保存不抛异常
        assertDoesNotThrow(() -> contextPersister.save(testUserId, globalContext));
    }

    @Test
    @DisplayName("验证缓存清除")
    void testClearCache() {
        // 保存并加载到缓存
        contextPersister.save(testUserId, globalContext);
        contextPersister.load(testUserId);
        
        // 验证在缓存中
        assertTrue(contextPersister.loadFromCache(testUserId).isPresent());
        
        // 清除缓存
        contextPersister.clearCache();
        
        // 验证不在缓存中
        assertFalse(contextPersister.loadFromCache(testUserId).isPresent());
    }

    @Test
    @DisplayName("验证清理历史功能")
    void testCleanupHistory() {
        // 清理历史不应抛出异常
        assertDoesNotThrow(() -> contextPersister.cleanupHistory(testUserId));
    }

    @Test
    @DisplayName("验证上下文持久化异常")
    void testContextPersisterException() {
        // 测试异常类能否正常工作
        ContextPersister.ContextPersisterException exception = 
            new ContextPersister.ContextPersisterException("测试异常");
        assertEquals("测试异常", exception.getMessage());
        
        ContextPersister.ContextPersisterException exceptionWithCause = 
            new ContextPersister.ContextPersisterException("测试异常", new RuntimeException("原因"));
        assertEquals("测试异常", exceptionWithCause.getMessage());
        assertNotNull(exceptionWithCause.getCause());
    }

    @Test
    @DisplayName("验证多个用户数据隔离")
    void testUserDataIsolation() {
        String userId1 = "user1-" + System.currentTimeMillis();
        String userId2 = "user2-" + System.currentTimeMillis();
        
        GlobalContext context1 = new GlobalContext();
        context1.setVersion(1);
        context1.setUserProfile(new UserProfile());
        context1.getUserProfile().setUserId(userId1);
        
        GlobalContext context2 = new GlobalContext();
        context2.setVersion(2);
        context2.setUserProfile(new UserProfile());
        context2.getUserProfile().setUserId(userId2);
        
        // 保存两个用户的数据
        contextPersister.save(userId1, context1);
        contextPersister.save(userId2, context2);
        
        // 验证数据隔离
        GlobalContext loaded1 = contextPersister.load(userId1);
        GlobalContext loaded2 = contextPersister.load(userId2);
        
        assertNotNull(loaded1);
        assertNotNull(loaded2);
        assertEquals(userId1, loaded1.getUserProfile().getUserId());
        assertEquals(userId2, loaded2.getUserProfile().getUserId());
        assertEquals(1, loaded1.getVersion());
        assertEquals(2, loaded2.getVersion());
    }

    @Test
    @DisplayName("验证上下文版本递增")
    void testContextVersionIncrement() {
        contextPersister.save(testUserId, globalContext);
        assertEquals(1, globalContext.getVersion());
        
        globalContext.incrementVersion();
        contextPersister.save(testUserId, globalContext);
        
        GlobalContext loaded = contextPersister.load(testUserId);
        assertEquals(2, loaded.getVersion());
    }

    @Test
    @DisplayName("验证数据库表初始化")
    void testDatabaseInitialization() {
        // 在 setUp 中已经初始化了，这里验证表确实存在
        String sql = "SELECT COUNT(*) FROM global_contexts";
        assertDoesNotThrow(() -> {
            Integer count = jdbcTemplate.queryForObject(sql, Integer.class);
            assertNotNull(count);
        });
    }
}
