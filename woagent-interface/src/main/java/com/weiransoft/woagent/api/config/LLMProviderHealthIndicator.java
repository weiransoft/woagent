package com.weiransoft.woagent.api.config;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * LLM Provider 健康检查指示器
 * 集成到 Spring Boot Actuator /actuator/health 端点
 * 
 * 检查所有已注册的 LLM Provider 的可用性，包括：
 * - 服务是否已注册
 * - API Key 是否有效
 * - 模型列表是否可获取
 * 
 * 健康检查结果会暴露在 /actuator/health 端点中，
 * 格式为：
 * {
 *   "status": "UP",
 *   "components": {
 *     "llmProviders": {
 *       "status": "UP",
 *       "details": {
 *         "deepseek": "UP",
 *         "openai": "DOWN",
 *         ...
 *       }
 *     }
 *   }
 * }
 * 
 * @author woagent
 */
@Component
public class LLMProviderHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(LLMProviderHealthIndicator.class);

    private final LLMServiceManager llmServiceManager;

    /**
     * 上次健康检查结果缓存
     */
    private final Map<String, Boolean> lastHealthCheckCache = new ConcurrentHashMap<>();

    public LLMProviderHealthIndicator(LLMServiceManager llmServiceManager) {
        this.llmServiceManager = llmServiceManager;
    }

    @Override
    public Health health() {
        Health.Builder builder = new Health.Builder();
        Map<String, Object> providerDetails = new ConcurrentHashMap<>();

        boolean allHealthy = true;
        int totalProviders = 0;
        int healthyProviders = 0;

        // 检查所有注册的 LLM 服务
        for (LLMService service : llmServiceManager.getAllServices()) {
            String serviceName = service.getName();
            totalProviders++;

            try {
                // 使用响应式健康检查，阻塞等待结果（Actuator 端点允许同步调用）
                boolean isAvailable = service.isAvailable()
                        .block(java.time.Duration.ofSeconds(5));

                if (isAvailable) {
                    healthyProviders++;
                    providerDetails.put(serviceName, "UP");
                    lastHealthCheckCache.put(serviceName, true);
                } else {
                    allHealthy = false;
                    providerDetails.put(serviceName, "DOWN");
                    lastHealthCheckCache.put(serviceName, false);
                    log.warn("LLM Provider {} 健康检查失败：服务不可用", serviceName);
                }
            } catch (Exception e) {
                allHealthy = false;
                providerDetails.put(serviceName, "DOWN - " + e.getMessage());
                lastHealthCheckCache.put(serviceName, false);
                log.warn("LLM Provider {} 健康检查异常: {}", serviceName, e.getMessage());
            }
        }

        // 构建健康检查详情
        providerDetails.put("totalProviders", totalProviders);
        providerDetails.put("healthyProviders", healthyProviders);
        providerDetails.put("unhealthyProviders", totalProviders - healthyProviders);

        if (totalProviders == 0) {
            // 没有注册任何 Provider
            return builder
                    .withDetail("message", "没有注册任何 LLM Provider")
                    .withDetail("providers", providerDetails)
                    .unknown()
                    .build();
        }

        if (allHealthy) {
            return builder
                    .withDetail("providers", providerDetails)
                    .up()
                    .build();
        } else {
            return builder
                    .withDetail("providers", providerDetails)
                    .down()
                    .build();
        }
    }

    /**
     * 获取指定 Provider 的上次健康检查状态
     * 
     * @param providerName Provider 名称
     * @return true 表示上次检查通过，false 表示失败，null 表示未检查过
     */
    public Boolean getLastHealthStatus(String providerName) {
        return lastHealthCheckCache.get(providerName);
    }
}