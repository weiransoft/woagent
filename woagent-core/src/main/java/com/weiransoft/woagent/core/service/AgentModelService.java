package com.weiransoft.woagent.core.service;

import com.weiransoft.woagent.core.config.WoAgentLLMProperties;
import com.weiransoft.woagent.core.entity.Agent;
import com.weiransoft.woagent.core.entity.TeamMemberConfig;
import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.provider.ModelInput;
import com.weiransoft.woagent.core.provider.ModelResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

/**
 * Agent 模型服务
 * 负责 Agent 使用指定供应商进行模型推理
 */
@Service
public class AgentModelService {

    /**
     * 模型供应商管理器
     */
    private final ModelProviderManager modelProviderManager;

    /**
     * LLM 配置属性
     */
    private final WoAgentLLMProperties WoAgentLLMProperties;

    /**
     * 团队成员配置服务
     */
    private final TeamMemberConfigService teamMemberConfigService;

    /**
     * 构造函数，通过构造器注入依赖
     * @param modelProviderManager 模型供应商管理器
     * @param WoAgentLLMProperties LLM配置属性
     * @param teamMemberConfigService 团队成员配置服务
     */
    public AgentModelService(ModelProviderManager modelProviderManager, 
                             WoAgentLLMProperties WoAgentLLMProperties,
                             TeamMemberConfigService teamMemberConfigService) {
        this.modelProviderManager = modelProviderManager;
        this.WoAgentLLMProperties = WoAgentLLMProperties;
        this.teamMemberConfigService = teamMemberConfigService;
    }

    /**
     * 使用 Agent 配置的供应商进行模型推理
     * @param agent Agent 实体
     * @param prompt 提示词
     * @return 模型响应
     */
    public Mono<ModelResponse> infer(Agent agent, String prompt) {
        // 获取 Agent 配置的供应商名称
        final String providerName;
        final String modelName;
        
        if (agent.getModelProvider() != null && !agent.getModelProvider().isEmpty()) {
            providerName = agent.getModelProvider();
            modelName = agent.getModelName();
        } else {
            providerName = WoAgentLLMProperties.getDefaultProvider();
            modelName = WoAgentLLMProperties.getDefaultModel();
        }
        
        // 获取模型供应商
        return modelProviderManager.getProvider(providerName)
                .switchIfEmpty(Mono.error(new IllegalStateException("Provider not found: " + providerName)))
                .flatMap(provider -> {
                    // 构建推理参数
                    Map<String, Object> config = buildInferenceConfig(agent);
                    
                    // 构建模型输入
                    ModelInput input = new ModelInput();
                    input.setPrompt(prompt);
                    
                    // 使用供应商进行推理
                    return provider.infer(modelName, input, config);
                });
    }

    /**
     * 使用团队成员配置进行模型推理
     * @param role 团队成员角色
     * @param prompt 提示词
     * @return 模型响应
     */
    public Mono<ModelResponse> inferByTeamMember(String role, String prompt) {
        // 根据角色获取团队成员配置
        return Mono.fromCallable(() -> teamMemberConfigService.findByRole(role))
                .flatMap(configOpt -> {
                    if (configOpt.isEmpty()) {
                        return Mono.error(new IllegalStateException("Team member config not found for role: " + role));
                    }
                    
                    TeamMemberConfig config = configOpt.get();
                    
                    // 获取供应商名称
                    final String providerName;
                    final String modelName;
                    
                    if (config.getModelProvider() != null && !config.getModelProvider().isEmpty()) {
                        providerName = config.getModelProvider();
                        modelName = config.getModelName();
                    } else {
                        providerName = WoAgentLLMProperties.getDefaultProvider();
                        modelName = WoAgentLLMProperties.getDefaultModel();
                    }
                    
                    // 获取模型供应商
                    return modelProviderManager.getProvider(providerName)
                            .switchIfEmpty(Mono.error(new IllegalStateException("Provider not found: " + providerName)))
                            .flatMap(provider -> {
                                // 构建推理参数
                                Map<String, Object> configMap = buildTeamMemberConfig(config);
                                
                                // 构建模型输入
                                ModelInput input = new ModelInput();
                                input.setPrompt(prompt);
                                
                                // 使用供应商进行推理
                                return provider.infer(modelName, input, configMap);
                            });
                });
    }

    /**
     * 使用团队成员名称进行模型推理
     * @param name 团队成员名称
     * @param prompt 提示词
     * @return 模型响应
     */
    public Mono<ModelResponse> inferByTeamMemberName(String name, String prompt) {
        // 根据名称获取团队成员配置
        return Mono.fromCallable(() -> teamMemberConfigService.findByName(name))
                .flatMap(configOpt -> {
                    if (configOpt.isEmpty()) {
                        return Mono.error(new IllegalStateException("Team member config not found for name: " + name));
                    }
                    
                    return inferByTeamMember(configOpt.get().getRole(), prompt);
                });
    }

    /**
     * 构建 Agent 推理配置
     * @param agent Agent 实体
     * @return 推理配置
     */
    private Map<String, Object> buildInferenceConfig(Agent agent) {
        Map<String, Object> config = new HashMap<>();
        
        // 添加温度参数
        if (agent.getTemperature() != null) {
            config.put("temperature", agent.getTemperature());
        } else {
            config.put("temperature", WoAgentLLMProperties.getDefaultTemperature());
        }
        
        // 添加最大 Token 数
        if (agent.getMaxTokens() != null) {
            config.put("max_tokens", agent.getMaxTokens());
        } else {
            config.put("max_tokens", 4096);
        }
        
        return config;
    }

    /**
     * 构建团队成员推理配置
     * @param config 团队成员配置
     * @return 推理配置
     */
    private Map<String, Object> buildTeamMemberConfig(TeamMemberConfig config) {
        Map<String, Object> configMap = new HashMap<>();
        
        // 添加温度参数
        if (config.getTemperature() != null) {
            configMap.put("temperature", config.getTemperature());
        } else {
            configMap.put("temperature", WoAgentLLMProperties.getDefaultTemperature());
        }
        
        // 添加最大 Token 数
        if (config.getMaxTokens() != null) {
            configMap.put("max_tokens", config.getMaxTokens());
        } else {
            configMap.put("max_tokens", 4096);
        }
        
        return configMap;
    }

    /**
     * 获取团队成员配置
     * @return 团队成员配置列表
     */
    public Mono<java.util.List<TeamMemberConfig>> getTeamMembers() {
        return Mono.fromCallable(() -> teamMemberConfigService.findAllEnabled());
    }

    /**
     * 根据角色获取团队成员配置
     * @param role 角色
     * @return 团队成员配置
     */
    public Mono<TeamMemberConfig> getTeamMemberByRole(String role) {
        return Mono.fromCallable(() -> teamMemberConfigService.findByRole(role))
                .flatMap(Mono::justOrEmpty);
    }

    /**
     * 根据名称获取团队成员配置
     * @param name 名称
     * @return 团队成员配置
     */
    public Mono<TeamMemberConfig> getTeamMemberByName(String name) {
        return Mono.fromCallable(() -> teamMemberConfigService.findByName(name))
                .flatMap(Mono::justOrEmpty);
    }
}
