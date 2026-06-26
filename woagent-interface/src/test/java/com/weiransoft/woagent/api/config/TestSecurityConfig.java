package com.weiransoft.woagent.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * 测试环境安全配置
 * 为 @WebFluxTest 提供宽松的安全策略，允许所有请求通过
 * 
 * 使用 @Primary 注解覆盖 Spring Boot 自动配置中的默认 SecurityWebFilterChain，
 * 确保测试中不需要认证即可访问所有 API 端点
 * 
 * @author woagent
 */
@Configuration
public class TestSecurityConfig {

    /**
     * 创建测试用的安全过滤器链
     * 允许所有请求通过，禁用 CSRF 保护
     * 
     * @param http Spring Security ServerHttpSecurity 配置对象
     * @return 安全过滤器链
     */
    @Bean
    @Primary
    public SecurityWebFilterChain testSecurityWebFilterChain(ServerHttpSecurity http) {
        return http
                .authorizeExchange(exchanges -> exchanges
                        .anyExchange().permitAll()
                )
                .csrf(csrf -> csrf.disable())
                .build();
    }
}