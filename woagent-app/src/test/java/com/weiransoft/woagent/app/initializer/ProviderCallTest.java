package com.weiransoft.woagent.app.initializer;

import com.weiransoft.woagent.app.TestApplication;
import com.weiransoft.woagent.core.provider.ModelInput;
import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.service.ProviderService;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 供应商调用测试
 * 直接使用 WoAgent.db 数据库中的 provider 配置，测试与 LLM 对话
 * 
 * 功能：
 * - 从数据库加载所有启用的供应商
 * - 测试每个供应商与 LLM 的对话能力
 */
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.yaml")
class ProviderCallTest {

    private static final Logger logger = LoggerFactory.getLogger(ProviderCallTest.class);

    @Autowired
    private ProviderService providerService;

    @Autowired
    private ModelProviderManager modelProviderManager;

    @Test
    void testAllProvidersCallLLM() {
        logger.info("========== 测试开始 ==========");
        
        // 1. 从数据库加载所有启用的供应商
        logger.info("步骤 1: 从数据库加载供应商...");
        providerService.loadProvidersFromDatabase();
        
        // 2. 获取所有已加载的供应商
        logger.info("步骤 2: 获取已加载的供应商列表...");
        Map<String, ModelProvider> providers = modelProviderManager.getAllProviders().block();
        assertNotNull(providers, "应该能获取到所有供应商");
        logger.info("加载的供应商数量：{}", providers.size());
        
        if (providers.size() == 0) {
            logger.warn("没有加载到任何供应商，跳过测试");
            return;
        }
        
        // 3. 测试每个供应商与 LLM 对话
        logger.info("步骤 3: 测试每个供应商与 LLM 对话...");
        for (Map.Entry<String, ModelProvider> entry : providers.entrySet()) {
            String providerName = entry.getKey();
            ModelProvider provider = entry.getValue();
            
            logger.info("----------------------------------------");
            logger.info("测试供应商：{}", providerName);
            logger.info("供应商类型：{}", provider.getProviderType());
            logger.info("默认对接方式：{}", provider.getDefaultConnector());
            
            // 测试与 LLM 对话
            logger.info("发送消息：你好，你是谁？");
            String response = provider.infer("glm-5", new ModelInput("你好，你是谁？"), null).block().getOutput();
            
            logger.info("{} 响应：{}", providerName, response);
            
            // 验证响应
            assertNotNull(response, providerName + " 应该返回响应");
            assertFalse(response.isEmpty(), providerName + " 的响应不应该为空");
            logger.info("{} 测试通过 ✓", providerName);
        }
        
        logger.info("========== 测试完成 ==========");
    }
}
