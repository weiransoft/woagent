package com.weiransoft.woagent.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.config.WebFluxConfigurer;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * API 版本化路由配置
 * 将 /api/v1/ 路径映射到 /api/ 处理器，实现 API 版本化
 * 
 * 策略：
 * - 现有 Controller 仍使用 /api/ 路径（保持向后兼容）
 * - 通过路径重写过滤器，将 /api/v1/ 请求转发到 /api/ 处理器
 * - 未来新增 Controller 可直接使用 /api/v1/ 路径
 * 
 * 迁移路径：
 * 1. 当前阶段：同时支持 /api/ 和 /api/v1/ 路径
 * 2. 过渡阶段：新增 API 使用 /api/v1/，旧 API 标记 @Deprecated
 * 3. 最终阶段：移除 /api/ 路径，仅保留 /api/v1/
 * 
 * @author woagent
 */
@Configuration
public class ApiVersioningConfig implements WebFluxConfigurer {

    private static final Logger log = LoggerFactory.getLogger(ApiVersioningConfig.class);

    /**
     * API 版本化路径重写过滤器
     * 将 /api/v1/ 请求路径重写为 /api/，使现有 Controller 能够处理 v1 请求
     * 
     * @return 路径重写 WebFilter
     */
    @Bean
    public WebFilter apiVersioningFilter() {
        log.info("API 版本化已启用：/api/v1/ 路径将映射到 /api/ 处理器");

        return (ServerWebExchange exchange, WebFilterChain chain) -> {
            String path = exchange.getRequest().getURI().getPath();

            // 将 /api/v1/ 路径重写为 /api/
            if (path.startsWith("/api/v1/")) {
                String rewrittenPath = path.replaceFirst("/api/v1/", "/api/");
                log.debug("API 版本化路径重写: {} -> {}", path, rewrittenPath);

                ServerWebExchange mutatedExchange = exchange.mutate()
                        .request(request -> request.path(rewrittenPath))
                        .build();

                return chain.filter(mutatedExchange);
            }

            return chain.filter(exchange);
        };
    }
}