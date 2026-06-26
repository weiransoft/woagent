package com.weiransoft.woagent.core.context;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GlobalContextTest extends AbstractCoreIntegrationTest {

    private GlobalContext globalContext;

    @BeforeEach
    public void setUp() {
        super.setUp();
        globalContext = new GlobalContext();
    }

    @Test
    @DisplayName("验证全局上下文的创建")
    void testCreateGlobalContext() {
        assertNotNull(globalContext);
        assertEquals(1, globalContext.getVersion());
        assertNotNull(globalContext.getLastUpdatedAt());
        // 初始状态下 userProfile 已经在构造函数中初始化
        assertNotNull(globalContext.getUserProfile());
        assertNotNull(globalContext.getDomainKnowledge());
        assertNotNull(globalContext.getHistoricalExperience());
        assertNotNull(globalContext.getCollaborationNetwork());
        assertNotNull(globalContext.getCapabilityModel());
    }

    @Test
    @DisplayName("验证全局上下文的更新")
    void testUpdateGlobalContext() {
        long initialVersion = globalContext.getVersion();
        
        // 更新 userProfile (mock or stub if UserProfile is complex)
        UserProfile userProfile = new UserProfile(); // Assuming default constructor exists
        globalContext.setUserProfile(userProfile);
        
        // 显式递增版本
        globalContext.incrementVersion();
        
        assertEquals(initialVersion + 1, globalContext.getVersion());
        assertNotNull(globalContext.getLastUpdatedAt());
        assertEquals(userProfile, globalContext.getUserProfile());
    }

    @Test
    @DisplayName("验证全局上下文的序列化和反序列化")
    void testGlobalContextSerialization() throws Exception {
        UserProfile userProfile = new UserProfile();
        // 设置一些属性如果需要
        globalContext.setUserProfile(userProfile);
        
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        
        // 序列化
        String json = objectMapper.writeValueAsString(globalContext);
        assertNotNull(json);
        
        // 反序列化
        GlobalContext deserializedContext = objectMapper.readValue(json, GlobalContext.class);
        
        assertNotNull(deserializedContext);
        assertEquals(globalContext.getVersion(), deserializedContext.getVersion());
        // 比较内容
        // 注意：这取决于 UserProfile 的 equals 方法
    }
}
