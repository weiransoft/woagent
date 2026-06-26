package com.weiransoft.woagent.core.reranker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;

/**
 * 重排序服务配置
 * 从配置文件读取reranker配置并初始化服务
 */
@Configuration
public class RerankerConfig {

    private static final Logger log = LoggerFactory.getLogger(RerankerConfig.class);

    private final Qwen3RerankerService qwen3RerankerService;

    @Value("${woagent.reranker.enabled:false}")
    private boolean enabled;

    @Value("${woagent.reranker.provider:aliyun}")
    private String provider;

    @Value("${woagent.reranker.model:qwen3-ranker}")
    private String model;

    @Value("${woagent.reranker.max-retries:3}")
    private int maxRetries;

    @Value("${woagent.reranker.timeout:30000}")
    private long timeout;

    public RerankerConfig(Qwen3RerankerService qwen3RerankerService) {
        this.qwen3RerankerService = qwen3RerankerService;
    }

    @PostConstruct
    public void init() {
        if (enabled) {
            log.info("初始化重排序服务配置: enabled={}, provider={}, model={}", 
                    enabled, provider, model);
            
            Map<String, Object> config = new HashMap<>();
            config.put("modelName", model);
            config.put("maxRetries", maxRetries);
            config.put("timeoutMs", timeout);
            
            qwen3RerankerService.initialize(config);
        } else {
            log.info("重排序服务未启用");
        }
    }
}
