package com.weiransoft.woagent.core.config;

import com.weiransoft.woagent.core.connector.ModelConnector;
import com.weiransoft.woagent.core.connector.ModelConnectorManager;
import com.weiransoft.woagent.core.connector.OpenAIConnector;
import com.weiransoft.woagent.core.connector.OllamaConnector;
import com.weiransoft.woagent.core.connector.VLLMConnector;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Map;

/**
 * WoAgent LLM 配置
 */
@Component
public class WoAgentLLMConfig {

    /**
     * LLM 配置属性
     */
    private final WoAgentLLMProperties WoAgentLLMProperties;

    /**
     * 模型供应商管理器
     */
    private final ModelProviderManager modelProviderManager;

    /**
     * 模型对接方式管理器
     */
    private final ModelConnectorManager modelConnectorManager;

    /**
     * 构造函数，通过构造器注入依赖
     * @param WoAgentLLMProperties LLM配置属性
     * @param modelProviderManager 模型供应商管理器
     * @param modelConnectorManager 模型对接方式管理器
     */
    public WoAgentLLMConfig(WoAgentLLMProperties WoAgentLLMProperties, 
                          ModelProviderManager modelProviderManager,
                          ModelConnectorManager modelConnectorManager) {
        this.WoAgentLLMProperties = WoAgentLLMProperties;
        this.modelProviderManager = modelProviderManager;
        this.modelConnectorManager = modelConnectorManager;
    }

    /**
     * 初始化时注册模型供应商和对接方式
     */
    @PostConstruct
    public void registerProviders() {
        // 注册模型对接方式
        registerConnectors();
        
        // 注意：模型供应商现在通过 ProviderService 从数据库动态加载
        // 不再通过配置文件静态注册
    }

    /**
     * 注册模型对接方式
     */
    private void registerConnectors() {
        Map<String, WoAgentLLMProperties.ConnectorConfig> connectorConfigs = WoAgentLLMProperties.getConnectors();
        
        // 注册 OpenAI 对接方式
        if (connectorConfigs.containsKey("openai") && connectorConfigs.get("openai").isEnabled()) {
            OpenAIConnector openAIConnector = new OpenAIConnector();
            modelConnectorManager.registerConnector(openAIConnector).block();
        }
        
        // 注册 Ollama 对接方式
        if (connectorConfigs.containsKey("ollama") && connectorConfigs.get("ollama").isEnabled()) {
            OllamaConnector ollamaConnector = new OllamaConnector();
            modelConnectorManager.registerConnector(ollamaConnector).block();
        }
        
        // 注册 vLLM 对接方式
        if (connectorConfigs.containsKey("vllm") && connectorConfigs.get("vllm").isEnabled()) {
            VLLMConnector vllmConnector = new VLLMConnector();
            modelConnectorManager.registerConnector(vllmConnector).block();
        }
    }
}
