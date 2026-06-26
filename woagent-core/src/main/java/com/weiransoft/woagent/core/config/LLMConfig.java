package com.weiransoft.woagent.core.config;

import com.weiransoft.woagent.core.llm.AliyunLLMService;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.llm.OllamaLLMService;
import com.weiransoft.woagent.core.llm.OpenAILLMService;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;

import java.util.Optional;

/**
 * LLM 服务配置类
 * 配置 LLM 服务的 bean 定义
 *
 * 注意：这些 Bean 使用 @Lazy 延迟初始化
 * 这是因为 LLMServiceManager 的初始化（@PostConstruct）发生在 Bean 创建阶段
 * 如果不延迟初始化，会导致 LLMServiceManager.getDefaultService() 返回空
 * 因为 @PostConstruct 还没执行
 */
@Configuration
public class LLMConfig {

    /**
     * 定义 LLMService bean（延迟初始化）
     * 从 LLMServiceManager 获取默认服务
     *
     * @param llmServiceManager LLM 服务管理器
     * @return LLMService 实例
     */
    @Bean
    @Lazy
    public LLMService llmService(@Autowired LLMServiceManager llmServiceManager) {
        Optional<LLMService> defaultService = llmServiceManager.getDefaultService();

        if (defaultService.isEmpty()) {
            throw new IllegalStateException("没有可用的 LLM 服务，请检查配置");
        }

        return defaultService.get();
    }

    /**
     * 定义 ChatModel bean（延迟初始化）
     * 根据配置的 default-provider 选择对应的 ChatModel 实现
     *
     * @param llmServiceManager LLM 服务管理器
     * @return ChatModel 实例
     */
    @Bean
    @Primary
    @Lazy
    public ChatModel chatModel(@Autowired LLMServiceManager llmServiceManager) {
        Optional<LLMService> defaultService = llmServiceManager.getDefaultService();

        if (defaultService.isEmpty()) {
            throw new IllegalStateException("没有可用的 LLM 服务，请检查配置");
        }

        LLMService service = defaultService.get();

        if (service instanceof OpenAILLMService openaiService) {
            return openaiService.getChatModel();
        } else if (service instanceof OllamaLLMService ollamaService) {
            return ollamaService.getChatModel();
        } else if (service instanceof AliyunLLMService aliyunService) {
            return aliyunService.getChatModel();
        }

        throw new IllegalStateException("不支持的 LLM 服务类型: " + service.getClass().getName());
    }
}