package com.weiransoft.woagent.core.cache;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 缓存配置类
 * 配置 Caffeine 或 Redis 缓存
 * 
 * 根据 spring.cache.type 配置选择使用 Caffeine 还是 Redis
 * 默认使用 Caffeine 内存缓存
 * 
 * 注意：CacheManager 由 Spring Boot 自动配置，
 * 不需要手动定义，只需在 application.yaml 中配置 spring.cache.type
 */
@Configuration
@EnableCaching
public class CacheConfig {
}
