package com.weiransoft.woagent.business.swarm.planning;

import com.weiransoft.woagent.core.llm.LLMServiceManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swarm Planning 配置类
 * 提供 LLMPlanningClient 的默认实现
 */
@Configuration
public class SwarmPlanningConfig {

    @Bean
    public LLMDrivenPlanningService.LLMPlanningClient llmPlanningClient(LLMServiceManager llmServiceManager) {
        return new LLMDrivenPlanningService.DefaultLLMPlanningClient(llmServiceManager);
    }
}
