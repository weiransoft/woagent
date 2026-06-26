package com.weiransoft.woagent.core.reranker;

import com.weiransoft.woagent.core.TestApplication;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
@Import(RerankerManagerTest.TestConfig.class)
@DisplayName("RerankerManager 单元测试")
class RerankerManagerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private RerankerManager rerankerManager;

    @TestConfiguration
    static class TestConfig {
        @Bean
        @Primary
        public Qwen3RerankerService qwen3RerankerService() {
            return new StubQwen3RerankerService();
        }
    }

    static class StubQwen3RerankerService extends Qwen3RerankerService {
        public StubQwen3RerankerService() {
            super(null); // Pass null as we override methods
        }

        @Override
        public List<RerankResult> rerank(String query, List<String> documents) {
            return Collections.emptyList();
        }

        @Override
        public boolean healthCheck() {
            return true;
        }
        
        @Override
        public boolean isAvailable() {
            return true;
        }
    }
    
    static class AnotherRerankerService implements RerankerService {
        @Override
        public List<RerankResult> rerank(String query, List<String> documents) {
            return Collections.emptyList();
        }

        @Override
        public List<RerankResult> rerank(String query, List<String> documents, RerankOptions options) {
            return Collections.emptyList();
        }

        @Override
        public String getModelName() {
            return "another";
        }

        @Override
        public String getServiceType() {
            return "another";
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public boolean initialize(Map<String, Object> config) {
            return true;
        }

        @Override
        public boolean healthCheck() {
            return true;
        }

        @Override
        public void close() {
        }
    }

    @BeforeEach
    public void setUp() {
        super.setUp();
        // 确保 qwen3 服务已注册
        if (!rerankerManager.getAvailableServices().containsKey("qwen3")) {
            rerankerManager.registerRerankerService("qwen3", new StubQwen3RerankerService());
        }
        rerankerManager.setActiveService("qwen3");
    }

    @Test
    @DisplayName("初始化测试")
    void testInitialization() {
        assertNotNull(rerankerManager.getActiveReranker());
        assertEquals("qwen3", rerankerManager.getActiveServiceType());
        assertTrue(rerankerManager.getAvailableServices().containsKey("qwen3"));
    }

    @Test
    @DisplayName("注册并切换服务")
    void testRegisterAndSwitchService() {
        String newType = "another";
        RerankerService anotherService = new AnotherRerankerService();
        rerankerManager.registerRerankerService(newType, anotherService);
        
        assertTrue(rerankerManager.getAvailableServices().containsKey(newType));
        
        rerankerManager.setActiveService(newType);
        assertEquals(newType, rerankerManager.getActiveServiceType());
        assertEquals(anotherService, rerankerManager.getActiveReranker());
    }

    @Test
    @DisplayName("切换不存在的服务")
    void testSwitchToNonExistentService() {
        String currentType = rerankerManager.getActiveServiceType();
        rerankerManager.setActiveService("non_existent");
        
        // 应该保持原来的服务类型
        assertEquals(currentType, rerankerManager.getActiveServiceType());
    }

    @Test
    @DisplayName("默认重排序")
    void testRerank_Default() {
        String query = "query";
        List<String> docs = Arrays.asList("doc1", "doc2");
        
        // Ensure active service is qwen3
        rerankerManager.setActiveService("qwen3");
        
        List<RerankerService.RerankResult> results = rerankerManager.rerank(query, docs);
        
        assertNotNull(results);
        assertTrue(results.isEmpty()); // Stub returns empty list
    }

    @Test
    @DisplayName("指定服务重排序")
    void testRerank_Specific() {
        String type = "another_specific";
        RerankerService anotherService = new AnotherRerankerService();
        rerankerManager.registerRerankerService(type, anotherService);
        
        String query = "query";
        List<String> docs = Arrays.asList("doc1", "doc2");
        
        // 使用 RerankerManager.rerank(type, query, docs)
        List<RerankerService.RerankResult> results = rerankerManager.rerank(type, query, docs);
        
        assertNotNull(results);
        assertTrue(results.isEmpty());
    }
    
    @Test
    @DisplayName("指定不存在的服务回退到默认")
    void testRerank_Fallback() {
        String query = "query";
        List<String> docs = Arrays.asList("doc1", "doc2");
        
        // Ensure active service is qwen3
        rerankerManager.setActiveService("qwen3");
        
        // 指定一个不存在的类型
        List<RerankerService.RerankResult> results = rerankerManager.rerank("missing_service", query, docs);
        
        assertNotNull(results);
        // 应该调用默认的 qwen3 服务 (stubbed to return empty)
        assertTrue(results.isEmpty());
    }

    @Test
    @DisplayName("健康检查")
    void testHealthCheck() {
        rerankerManager.healthCheckAll();
        // Just verifying no exception is thrown
    }
}
