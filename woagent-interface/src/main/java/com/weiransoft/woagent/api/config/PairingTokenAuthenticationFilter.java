package com.weiransoft.woagent.api.config;

import com.weiransoft.woagent.core.security.PairingGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.List;

/**
 * 配对 Token 认证过滤器
 * 支持通过 X-Pairing-Token 头部或 Authorization: Bearer <token> 进行认证
 *
 * 根据 zeroclaw 的逻辑实现以下功能：
 * - 从请求头中提取配对 token
 * - 使用 PairingGuard 验证 token 的有效性
 * - 设置认证上下文
 */
@Component
public class PairingTokenAuthenticationFilter implements WebFilter {

    private static final Logger logger = LoggerFactory.getLogger(PairingTokenAuthenticationFilter.class);

    private final PairingGuard pairingGuard;

    /**
     * 构造方法
     *
     * @param pairingGuard 配对守卫
     */
    public PairingTokenAuthenticationFilter(PairingGuard pairingGuard) {
        this.pairingGuard = pairingGuard;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // 尝试从请求头中获取 token
        String token = extractToken(request);

        if (token != null && !token.isEmpty()) {
            try {
                // 验证 token
                if (pairingGuard.isAuthenticated(token)) {
                    // 创建认证对象
                    List<SimpleGrantedAuthority> authorities = Collections.singletonList(
                            new SimpleGrantedAuthority("ROLE_USER")
                    );

                    Authentication authentication = new UsernamePasswordAuthenticationToken(
                            "WoAgent-user", null, authorities);

                    // 设置安全上下文
                    SecurityContextImpl securityContext = new SecurityContextImpl();
                    securityContext.setAuthentication(authentication);

                    logger.debug("配对 Token 认证成功（token 长度：{}）", token.length());

                    return chain.filter(exchange)
                            .contextWrite(ReactiveSecurityContextHolder.withSecurityContext(Mono.just(securityContext)));
                } else {
                    logger.warn("无效的配对 Token");
                }
            } catch (Exception e) {
                logger.error("配对 Token 验证失败: {}", e.getMessage());
            }
        }

        // 如果没有 token 或验证失败，继续过滤器链
        return chain.filter(exchange);
    }

    /**
     * 从请求中提取 token
     *
     * @param request HTTP 请求
     * @return token 字符串，如果没有找到则返回 null
     */
    private String extractToken(ServerHttpRequest request) {
        // 1. 首先尝试从 X-Pairing-Token 头部获取
        String pairingToken = request.getHeaders().getFirst("X-Pairing-Token");
        if (pairingToken != null && !pairingToken.isEmpty()) {
            logger.debug("从 X-Pairing-Token 头部获取到 token（长度：{}）", pairingToken.length());
            return pairingToken;
        }

        // 2. 尝试从 Authorization 头部获取 Bearer token
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            logger.debug("从 Authorization 头部获取到 Bearer token（长度：{}）", token.length());
            return token;
        }

        return null;
    }
}
