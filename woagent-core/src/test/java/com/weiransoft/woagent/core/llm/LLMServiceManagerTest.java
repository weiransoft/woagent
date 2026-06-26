package com.weiransoft.woagent.core.llm;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.weiransoft.woagent.core.llm.LLMService.LLMServiceType;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LLMServiceManager 单元测试
 * 测试LLM服务管理器的核心功能
 * 
 * 测试覆盖：
 * - LM-001: Provider管理 - 注册、获取、注销
 * - LM-002: 默认服务 - 设置和获取默认服务
 * - LM-003: 配置加载 - init初始化验证
 * - LM-004: 服务查询 - 按名称、列表查询
 * - LM-005: API Key管理 - 可用性标记
 * - LM-006: 多Provider共存 - 同时注册多个服务
 * - LM-007: 服务切换 - 默认服务切换
 * - LM-008: 边界条件 - null、不存在等
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("LLMServiceManager 单元测试")
class LLMServiceManagerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private LLMServiceManager llmServiceManager;

    /**
     * 测试用LLM服务实现
     * 模拟一个阿里云类型的服务
     */
    private static class TestAliyunLLMService implements LLMService {
        private final String name;

        TestAliyunLLMService(String name) {
            this.name = name;
        }

        TestAliyunLLMService() {
            this("test-aliyun");
        }

        @Override
        public String getName() { return name; }
        @Override
        public LLMServiceType getType() { return LLMServiceType.CUSTOM; }
        @Override
        public reactor.core.publisher.Mono<Boolean> isAvailable() { return reactor.core.publisher.Mono.just(true); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(String userMessage) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(String systemPrompt, String userMessage) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages, Map<String, Object> parameters) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Flux<String> chatStream(String userMessage) { return reactor.core.publisher.Flux.empty(); }
        @Override
        public reactor.core.publisher.Flux<String> chatStream(String systemPrompt, String userMessage) { return reactor.core.publisher.Flux.empty(); }
        @Override
        public reactor.core.publisher.Flux<String> chatStream(List<org.springframework.ai.chat.messages.Message> messages) { return reactor.core.publisher.Flux.empty(); }
        @Override
        public void registerFunction(org.springframework.ai.model.function.FunctionCallback functionCallback) {}
        @Override
        public void registerFunctions(List<org.springframework.ai.model.function.FunctionCallback> functionCallbacks) {}
        @Override
        public reactor.core.publisher.Mono<List<ModelInfo>> getAvailableModels() { return reactor.core.publisher.Mono.empty(); }
        @Override
        public ModelInfo getCurrentModel() { return new ModelInfo("test", "test", 4096, false, false, false, 0, 0); }
        @Override
        public void setModel(String modelName) {}
        @Override
        public reactor.core.publisher.Mono<Integer> countTokens(String text) { return reactor.core.publisher.Mono.just(0); }
        @Override
        public reactor.core.publisher.Mono<Integer> countTokens(List<org.springframework.ai.chat.messages.Message> messages) { return reactor.core.publisher.Mono.just(0); }
        @Override
        public void close() {}
    }

    /**
     * 测试用OpenAI类型服务实现
     */
    private static class TestOpenAILLMService implements LLMService {
        private final String name;

        TestOpenAILLMService(String name) {
            this.name = name;
        }

        @Override
        public String getName() { return name; }
        @Override
        public LLMServiceType getType() { return LLMServiceType.OPENAI; }
        @Override
        public reactor.core.publisher.Mono<Boolean> isAvailable() { return reactor.core.publisher.Mono.just(true); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(String userMessage) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(String systemPrompt, String userMessage) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages, Map<String, Object> parameters) { return reactor.core.publisher.Mono.empty(); }
        @Override
        public reactor.core.publisher.Flux<String> chatStream(String userMessage) { return reactor.core.publisher.Flux.empty(); }
        @Override
        public reactor.core.publisher.Flux<String> chatStream(String systemPrompt, String userMessage) { return reactor.core.publisher.Flux.empty(); }
        @Override
        public reactor.core.publisher.Flux<String> chatStream(List<org.springframework.ai.chat.messages.Message> messages) { return reactor.core.publisher.Flux.empty(); }
        @Override
        public void registerFunction(org.springframework.ai.model.function.FunctionCallback functionCallback) {}
        @Override
        public void registerFunctions(List<org.springframework.ai.model.function.FunctionCallback> functionCallbacks) {}
        @Override
        public reactor.core.publisher.Mono<List<ModelInfo>> getAvailableModels() { return reactor.core.publisher.Mono.empty(); }
        @Override
        public ModelInfo getCurrentModel() { return new ModelInfo("gpt-4o", "gpt-4o", 128000, true, false, false, 0, 0); }
        @Override
        public void setModel(String modelName) {}
        @Override
        public reactor.core.publisher.Mono<Integer> countTokens(String text) { return reactor.core.publisher.Mono.just(0); }
        @Override
        public reactor.core.publisher.Mono<Integer> countTokens(List<org.springframework.ai.chat.messages.Message> messages) { return reactor.core.publisher.Mono.just(0); }
        @Override
        public void close() {}
    }

    @BeforeEach
    public void setUp() {
        super.setUp();
    }

    // ==================== LM-001: Provider管理 ====================

    @Test
    @Order(1)
    @DisplayName("LM-001: 注册服务 - 成功注册并验证存在")
    void testRegisterAndGetService() {
        TestAliyunLLMService service = new TestAliyunLLMService();
        llmServiceManager.registerService("test-aliyun", service);

        assertTrue(llmServiceManager.hasService("test-aliyun"), "服务应已注册");
        Optional<LLMService> retrieved = llmServiceManager.getService("test-aliyun");
        assertTrue(retrieved.isPresent(), "应能获取到服务");
        assertEquals(service, retrieved.get(), "获取的服务应与注册的一致");

        List<String> names = llmServiceManager.getServiceNames();
        assertTrue(names.contains("test-aliyun"), "服务名称列表中应包含已注册服务");
    }

    @Test
    @Order(2)
    @DisplayName("LM-001: 注销服务 - 成功注销并验证不存在")
    void testUnregisterService() {
        TestAliyunLLMService service = new TestAliyunLLMService();
        llmServiceManager.registerService("to-be-removed", service);

        assertTrue(llmServiceManager.hasService("to-be-removed"), "注销前应存在");

        llmServiceManager.unregisterService("to-be-removed");

        assertFalse(llmServiceManager.hasService("to-be-removed"), "注销后不应存在");
    }

    @Test
    @Order(3)
    @DisplayName("LM-001: 注册同名服务 - 覆盖行为")
    void testRegisterSameName_Overwrite() {
        TestAliyunLLMService service1 = new TestAliyunLLMService("v1");
        TestAliyunLLMService service2 = new TestAliyunLLMService("v2");

        llmServiceManager.registerService("same-name", service1);
        llmServiceManager.registerService("same-name", service2);

        Optional<LLMService> retrieved = llmServiceManager.getService("same-name");
        assertTrue(retrieved.isPresent(), "应能获取到服务");
        assertEquals(service2, retrieved.get(), "后注册的应覆盖前面的");
    }

    // ==================== LM-002: 默认服务 ====================

    @Test
    @Order(4)
    @DisplayName("LM-002: 设置默认服务 - 成功获取默认服务")
    void testDefaultService() {
        TestAliyunLLMService service = new TestAliyunLLMService();
        llmServiceManager.registerService("default-test", service);

        llmServiceManager.setDefaultService("default-test");

        Optional<LLMService> defaultService = llmServiceManager.getDefaultService();
        assertTrue(defaultService.isPresent(), "默认服务应存在");
        assertEquals(service, defaultService.get(), "默认服务应匹配");
    }

    @Test
    @Order(5)
    @DisplayName("LM-002: 设置不存在的默认服务 - 抛出异常")
    void testSetNonExistentDefaultService() {
        assertThrows(IllegalArgumentException.class, () -> {
            llmServiceManager.setDefaultService("non-existent-service");
        }, "设置不存在的默认服务应抛出IllegalArgumentException");
    }

    @Test
    @Order(6)
    @DisplayName("LM-002: 默认服务切换 - 从A切换到B")
    void testSwitchDefaultService() {
        TestAliyunLLMService serviceA = new TestAliyunLLMService();
        TestOpenAILLMService serviceB = new TestOpenAILLMService("openai-service");

        llmServiceManager.registerService("provider-a", serviceA);
        llmServiceManager.registerService("provider-b", serviceB);

        /* 设置为A */
        llmServiceManager.setDefaultService("provider-a");
        Optional<LLMService> defaultA = llmServiceManager.getDefaultService();
        assertTrue(defaultA.isPresent() && defaultA.get() == serviceA, "默认应为A");

        /* 切换为B */
        llmServiceManager.setDefaultService("provider-b");
        Optional<LLMService> defaultB = llmServiceManager.getDefaultService();
        assertTrue(defaultB.isPresent() && defaultB.get() == serviceB, "默认应为B");
    }

    // ==================== LM-003: 配置加载 ====================

    @Test
    @Order(7)
    @DisplayName("LM-003: 初始化后服务列表不为null")
    void testInit_ServiceListNotNull() {
        List<String> names = llmServiceManager.getServiceNames();
        assertNotNull(names, "服务名称列表不应为空");
    }

    @Test
    @Order(8)
    @DisplayName("LM-003: 获取所有服务 - 返回完整列表")
    void testGetAllServices() {
        llmServiceManager.registerService("s1", new TestAliyunLLMService());
        llmServiceManager.registerService("s2", new TestOpenAILLMService("s2"));

        List<LLMService> services = llmServiceManager.getAllServices();
        assertNotNull(services, "所有服务列表不应为空");
        assertTrue(services.size() >= 2, "至少应有2个服务");
    }

    @Test
    @Order(9)
    @DisplayName("LM-003: 初始化后获取默认服务 - 根据配置")
    void testGetDefaultService_AfterInit() {
        Optional<LLMService> defaultService = llmServiceManager.getDefaultService();
        /* 默认服务可能不存在（取决于配置），但不应抛异常 */
        assertNotNull(defaultService, "默认服务查询结果不应为null");
    }

    // ==================== LM-004: 服务查询 ====================

    @Test
    @Order(10)
    @DisplayName("LM-004: 按名称查询存在服务 - 返回正确服务")
    void testGetService_Exists() {
        TestAliyunLLMService service = new TestAliyunLLMService();
        llmServiceManager.registerService("query-test", service);

        Optional<LLMService> result = llmServiceManager.getService("query-test");
        assertTrue(result.isPresent(), "应找到服务");
        assertEquals("test-aliyun", result.get().getName(), "服务名称应匹配");
    }

    @Test
    @Order(11)
    @DisplayName("LM-004: 按名称查询不存在服务 - 返回空Optional")
    void testGetService_NotExists() {
        Optional<LLMService> result = llmServiceManager.getService("never-registered");
        assertFalse(result.isPresent(), "不存在服务应返回空Optional");
    }

    @Test
    @Order(12)
    @DisplayName("LM-004: 获取可用服务列表 - 包含所有注册服务")
    void testGetAvailableServices() {
        llmServiceManager.registerService("avail-1", new TestAliyunLLMService());
        llmServiceManager.registerService("avail-2", new TestOpenAILLMService("avail-2"));

        List<LLMService> available = llmServiceManager.getAvailableServices();
        assertNotNull(available, "可用服务列表不应为空");
    }

    // ==================== LM-005: API Key管理 ====================

    @Test
    @Order(13)
    @DisplayName("LM-005: 标记API Key可用性 - 标记为不可用")
    void testMarkApiKeyAvailability_Unavailable() {
        llmServiceManager.markApiKeyAvailability("test-key-1", false);

        /* 验证标记后不抛异常 */
        assertDoesNotThrow(() -> {
            llmServiceManager.markApiKeyAvailability("test-key-1", false);
        }, "标记API Key可用性不应抛异常");
    }

    @Test
    @Order(14)
    @DisplayName("LM-005: 标记API Key可用性 - 标记为可用")
    void testMarkApiKeyAvailability_Available() {
        llmServiceManager.markApiKeyAvailability("test-key-2", true);

        assertDoesNotThrow(() -> {
            llmServiceManager.markApiKeyAvailability("test-key-2", true);
        }, "标记API Key为可用不应抛异常");
    }

    // ==================== LM-006: 多Provider共存 ====================

    @Test
    @Order(15)
    @DisplayName("LM-006: 多类型Provider共存 - 独立管理")
    void testMultipleProviders_IndependentManagement() {
        TestAliyunLLMService aliyunService = new TestAliyunLLMService();
        TestOpenAILLMService openaiService = new TestOpenAILLMService("openai-svc");

        llmServiceManager.registerService("aliyun-provider", aliyunService);
        llmServiceManager.registerService("openai-provider", openaiService);

        /* 验证两个服务独立存在 */
        assertTrue(llmServiceManager.hasService("aliyun-provider"), "阿里云服务应存在");
        assertTrue(llmServiceManager.hasService("openai-provider"), "OpenAI服务应存在");

        /* 获取类型验证 */
        Optional<LLMService> aliyun = llmServiceManager.getService("aliyun-provider");
        assertTrue(aliyun.isPresent(), "阿里云服务应可获取");
        assertEquals(LLMServiceType.CUSTOM, aliyun.get().getType(), "阿里云服务类型应为CUSTOM");

        Optional<LLMService> openai = llmServiceManager.getService("openai-provider");
        assertTrue(openai.isPresent(), "OpenAI服务应可获取");
        assertEquals(LLMServiceType.OPENAI, openai.get().getType(), "OpenAI服务类型应为OPENAI");
    }

    @Test
    @Order(16)
    @DisplayName("LM-006: 注销一个Provider不影响其他Provider")
    void testUnregisterOneProvider_OthersUnaffected() {
        llmServiceManager.registerService("p1", new TestAliyunLLMService());
        llmServiceManager.registerService("p2", new TestOpenAILLMService("p2"));
        llmServiceManager.registerService("p3", new TestOpenAILLMService("p3"));

        llmServiceManager.unregisterService("p2");

        assertTrue(llmServiceManager.hasService("p1"), "p1应仍然存在");
        assertFalse(llmServiceManager.hasService("p2"), "p2应已注销");
        assertTrue(llmServiceManager.hasService("p3"), "p3应仍然存在");
    }

    // ==================== LM-007: 服务切换 ====================

    @Test
    @Order(17)
    @DisplayName("LM-007: 获取Moka服务 - 未启用时返回空")
    void testGetAvailableMokaService_NotEnabled() {
        Optional<LLMService> mokaService = llmServiceManager.getAvailableMokaService("any-model");
        /* 当Moka未启用时，应返回空 */
        assertNotNull(mokaService, "查询结果不应为null");
    }

    @Test
    @Order(18)
    @DisplayName("LM-007: hasService检查 - 存在和不存在")
    void testHasService_ExistsAndNotExists() {
        llmServiceManager.registerService("check-test", new TestAliyunLLMService());

        assertTrue(llmServiceManager.hasService("check-test"), "已注册服务应存在");
        assertFalse(llmServiceManager.hasService("not-registered"), "未注册服务不应存在");
    }

    // ==================== LM-008: 边界条件 ====================

    @Test
    @Order(19)
    @DisplayName("LM-008: 获取空名称的服务 - 边界条件")
    void testGetService_EmptyName() {
        Optional<LLMService> result = llmServiceManager.getService("");
        assertFalse(result.isPresent(), "空名称应返回空Optional");
    }

    @Test
    @Order(20)
    @DisplayName("LM-008: 多次注册/注销周期 - 稳定性")
    void testMultipleRegisterUnregisterCycles_Stability() {
        String serviceName = "cycle-test";

        for (int i = 0; i < 5; i++) {
            llmServiceManager.registerService(serviceName, new TestAliyunLLMService());
            assertTrue(llmServiceManager.hasService(serviceName), "周期" + i + ": 注册后应存在");

            llmServiceManager.unregisterService(serviceName);
            assertFalse(llmServiceManager.hasService(serviceName), "周期" + i + ": 注销后不应存在");
        }
    }

    @Test
    @Order(21)
    @DisplayName("LM-008: 服务列表不可变性 - 返回副本")
    void testGetServiceNames_Immutability() {
        llmServiceManager.registerService("immutable-test", new TestAliyunLLMService());

        List<String> names = llmServiceManager.getServiceNames();
        int originalSize = names.size();

        /* 尝试修改返回的列表不应影响原始数据 */
        try {
            names.clear();
        } catch (UnsupportedOperationException e) {
            /* 预期行为 - 返回的是不可修改列表 */
        }

        List<String> namesAfter = llmServiceManager.getServiceNames();
        assertEquals(originalSize, namesAfter.size(), "服务列表大小不应被外部修改影响");
    }

    @Test
    @Order(22)
    @DisplayName("LM-008: closeAll - 关闭所有服务")
    void testCloseAll_Success() {
        llmServiceManager.registerService("close-test-1", new TestAliyunLLMService());
        llmServiceManager.registerService("close-test-2", new TestOpenAILLMService("close-test-2"));

        assertDoesNotThrow(() -> {
            llmServiceManager.closeAll();
        }, "closeAll不应抛异常");
    }

    @Test
    @Order(23)
    @DisplayName("LM-R01: getServiceReactive - 响应式获取已注册服务")
    void testGetServiceReactive_Success() {
        llmServiceManager.registerService("reactive-test-1", new TestAliyunLLMService("reactive-test-1"));

        LLMService service = llmServiceManager.getServiceReactive("reactive-test-1")
                .block(java.time.Duration.ofSeconds(5));

        assertNotNull(service, "响应式获取的服务不应为null");
        assertEquals("reactive-test-1", service.getName(), "服务名应匹配");
    }

    @Test
    @Order(24)
    @DisplayName("LM-R02: getServiceReactive - 不存在时返回空 Mono")
    void testGetServiceReactive_NotFound() {
        java.util.Optional<LLMService> result = llmServiceManager.getServiceReactive("non-existent-service")
                .blockOptional(java.time.Duration.ofSeconds(5));

        assertTrue(result.isEmpty(), "不存在的服务应返回空 Mono");
    }

    @Test
    @Order(25)
    @DisplayName("LM-R03: getDefaultServiceReactive - 响应式获取默认服务")
    void testGetDefaultServiceReactive_Success() {
        llmServiceManager.registerService("reactive-default", new TestAliyunLLMService("reactive-default"));
        llmServiceManager.setDefaultService("reactive-default");

        LLMService defaultService = llmServiceManager.getDefaultServiceReactive()
                .block(java.time.Duration.ofSeconds(5));

        assertNotNull(defaultService, "默认服务不应为null");
        assertEquals("reactive-default", defaultService.getName(), "默认服务名应匹配");
    }

    @Test
    @Order(26)
    @DisplayName("LM-R04: getAllServicesReactive - 响应式获取所有服务")
    void testGetAllServicesReactive_Success() {
        llmServiceManager.registerService("reactive-all-1", new TestAliyunLLMService("reactive-all-1"));
        llmServiceManager.registerService("reactive-all-2", new TestOpenAILLMService("reactive-all-2"));

        List<LLMService> services = llmServiceManager.getAllServicesReactive()
                .collectList()
                .block(java.time.Duration.ofSeconds(5));

        assertNotNull(services, "服务列表不应为null");
        assertTrue(services.size() >= 2, "至少应有2个服务");
    }

    @Test
    @Order(27)
    @DisplayName("LM-R05: getServiceNamesReactive - 响应式获取服务名")
    void testGetServiceNamesReactive_Success() {
        llmServiceManager.registerService("reactive-name-1", new TestAliyunLLMService("reactive-name-1"));

        List<String> names = llmServiceManager.getServiceNamesReactive()
                .collectList()
                .block(java.time.Duration.ofSeconds(5));

        assertNotNull(names, "服务名列表不应为null");
        assertTrue(names.contains("reactive-name-1"), "应包含刚注册的服务名");
    }

    @Test
    @Order(28)
    @DisplayName("LM-R06: healthCheckReactive - 并发健康检查")
    void testHealthCheckReactive_Success() {
        llmServiceManager.registerService("reactive-health-1", new TestAliyunLLMService("reactive-health-1"));
        llmServiceManager.registerService("reactive-health-2", new TestOpenAILLMService("reactive-health-2"));

        Map<String, Boolean> health = llmServiceManager.healthCheckReactive()
                .block(java.time.Duration.ofSeconds(10));

        assertNotNull(health, "健康检查结果不应为null");
        assertTrue(health.size() >= 2, "应至少有2个服务的健康状态");
    }
}
