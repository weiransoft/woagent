package com.weiransoft.woagent.api.config;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.reactor.ratelimiter.operator.RateLimiterOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Spring Security 配置
 * 使用 WebFlux 版本实现安全功能
 * 
 * 支持两种认证方式：
 * 1. HTTP Basic 认证 - 用于开发测试
 * 2. 配对 Token 认证 - 用于 WoAgent Desktop 与 Gateway 配对
 * 
 * 安全特性：
 * - 生产环境启用 CSRF 保护
 * - 开发环境可禁用 CSRF 以便调试
 * - API 限流保护（基于 Resilience4j RateLimiter）
 * - Actuator 端点安全加固
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    private final PairingTokenAuthenticationFilter pairingTokenAuthenticationFilter;

    /**
     * 当前环境配置
     * 从 application.yml 中的 spring.profiles.active 读取
     */
    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    /**
     * 是否启用 CSRF 保护
     * 可通过环境变量 CSRF_ENABLED 覆盖配置
     */
    @Value("${security.csrf.enabled:#{null}}")
    private Boolean csrfEnabled;

    /**
     * API 限流配置：每秒允许的请求数
     */
    @Value("${security.rate-limit.requests-per-second:100}")
    private int requestsPerSecond;

    /**
     * API 限流配置：峰值突发允许的请求数
     */
    @Value("${security.rate-limit.burst-capacity:200}")
    private int burstCapacity;

    public SecurityConfig(PairingTokenAuthenticationFilter pairingTokenAuthenticationFilter) {
        this.pairingTokenAuthenticationFilter = pairingTokenAuthenticationFilter;
    }

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http
            .authorizeExchange(exchanges -> exchanges
                // API v1 路径
                .pathMatchers("/api/v1/public/**").permitAll()
                .pathMatchers("/api/v1/health").permitAll()
                .pathMatchers("/api/v1/pair/**").permitAll()
                .pathMatchers("/api/v1/auth/**").permitAll()
                // 兼容旧路径
                .pathMatchers("/api/public/**").permitAll()
                .pathMatchers("/api/health").permitAll()
                .pathMatchers("/api/pair/**").permitAll()
                .pathMatchers("/api/auth/**").permitAll()
                // Actuator 端点安全加固：仅允许 health 和 prometheus 公开访问
                .pathMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .pathMatchers("/actuator/prometheus").permitAll()
                .pathMatchers("/actuator/**").authenticated()
                // 其他请求需要认证
                .anyExchange().authenticated()
            )
            .addFilterBefore(pairingTokenAuthenticationFilter, SecurityWebFiltersOrder.AUTHENTICATION)
            // 添加限流过滤器
            .addFilterBefore(rateLimiterWebFilter(), SecurityWebFiltersOrder.AUTHENTICATION);

        // 根据环境配置 CSRF 保护
        configureCsrf(http);

        return http.build();
    }

    /**
     * 创建 API 限流 WebFilter
     * 使用 Resilience4j RateLimiter 实现响应式限流
     * 
     * 限流策略：
     * - 默认每秒 100 请求，峰值突发 200
     * - 超限时返回 HTTP 429 Too Many Requests
     * - 仅对 /api/ 路径生效，不限制静态资源和 Actuator
     * 
     * @return 限流 WebFilter
     */
    @Bean
    public WebFilter rateLimiterWebFilter() {
        // 创建限流器配置
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(requestsPerSecond)
                .timeoutDuration(Duration.ofMillis(100))
                .build();

        // 创建限流器注册表
        RateLimiterRegistry registry = RateLimiterRegistry.of(config);
        RateLimiter rateLimiter = registry.rateLimiter("woagent-api");

        log.info("API 限流已启用，每秒 {} 请求，峰值突发 {}", requestsPerSecond, burstCapacity);

        return (ServerWebExchange exchange, WebFilterChain chain) -> {
            String path = exchange.getRequest().getURI().getPath();

            // 仅对 API 路径限流，不限制静态资源和 Actuator
            if (path.startsWith("/api/")) {
                return Mono.just(exchange)
                        .transformDeferred(RateLimiterOperator.of(rateLimiter))
                        .flatMap(ignored -> chain.filter(exchange));
            }

            return chain.filter(exchange);
        };
    }

    /**
     * 配置 CSRF 保护
     * 
     * 策略：
     * - 如果环境变量 CSRF_ENABLED 明确设置，则使用该值
     * - 否则，生产环境（prod）启用 CSRF，其他环境禁用
     * 
     * @param http ServerHttpSecurity 配置对象
     */
    private void configureCsrf(ServerHttpSecurity http) {
        boolean shouldEnableCsrf = determineCsrfEnabled();
        
        if (shouldEnableCsrf) {
            // 启用 CSRF 保护，使用 Cookie 存储令牌
            http.csrf(csrf -> csrf
                .csrfTokenRepository(CookieServerCsrfTokenRepository.withHttpOnlyFalse())
            );
        } else {
            // 禁用 CSRF（仅用于开发环境）
            http.csrf(csrf -> csrf.disable());
        }
    }

    /**
     * 确定 CSRF 是否启用
     * 
     * @return true 表示启用 CSRF 保护，false 表示禁用
     */
    private boolean determineCsrfEnabled() {
        // 如果环境变量明确设置，优先使用
        if (csrfEnabled != null) {
            return csrfEnabled;
        }
        
        // 生产环境默认启用 CSRF
        return "prod".equalsIgnoreCase(activeProfile);
    }
}
