package com.weiransoft.woagent.core.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 响应式日志过滤器
 * 在请求开始时生成 Trace ID 并设置到 MDC 中，在请求结束时清除 MDC
 * 
 * 迁移说明：
 * - 从 Servlet Filter 迁移到 WebFlux WebFilter
 * - 使用 ServerWebExchange 替代 HttpServletRequest/HttpServletResponse
 * - 支持响应式流
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReactiveLogFilter implements WebFilter {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveLogFilter.class);

    private static final String TRACE_ID_HEADER = "X-Trace-Id";
    private static final String REQUEST_ID_HEADER = "X-Request-Id";
    private static final String USER_ID_HEADER = "X-User-Id";
    private static final String WORKSPACE_ID_HEADER = "X-Workspace-ID";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 记录请求开始时间
        long startTime = System.currentTimeMillis();

        ServerHttpRequest request = exchange.getRequest();
        ServerHttpResponse response = exchange.getResponse();

        // 从请求头中获取 Trace ID，如果没有则生成新的
        String traceId = request.getHeaders().getFirst(TRACE_ID_HEADER);
        if (traceId == null || traceId.isEmpty()) {
            traceId = LogContext.generateAndSetTraceId();
        } else {
            LogContext.setTraceId(traceId);
        }

        // 从请求头中获取 Request ID，如果没有则生成新的
        String requestId = request.getHeaders().getFirst(REQUEST_ID_HEADER);
        if (requestId == null || requestId.isEmpty()) {
            requestId = java.util.UUID.randomUUID().toString().replace("-", "");
        }
        LogContext.setRequestId(requestId);

        // 从请求头中获取 User ID
        String userId = request.getHeaders().getFirst(USER_ID_HEADER);
        if (userId != null && !userId.isEmpty()) {
            LogContext.setUserId(userId);
        }

        // 从请求头中获取工作空间 ID
        String workspaceId = request.getHeaders().getFirst(WORKSPACE_ID_HEADER);
        if (workspaceId != null && !workspaceId.isEmpty()) {
            LogContext.setWorkspaceId(workspaceId);
        }

        // 设置服务名称和实例
        LogContext.setServiceName("WoAgent");
        LogContext.setServiceInstance(System.getenv("HOSTNAME") != null ? System.getenv("HOSTNAME") : "localhost");

        // 将 Trace ID 和 Request ID 添加到响应头
        HttpHeaders responseHeaders = response.getHeaders();
        responseHeaders.set(TRACE_ID_HEADER, traceId);
        responseHeaders.set(REQUEST_ID_HEADER, requestId);

        // 获取用户代理
        String userAgent = request.getHeaders().getFirst(HttpHeaders.USER_AGENT);

        // 记录请求信息
        logger.info("请求开始: method={}, uri={}, remoteAddr={}, userAgent={}",
                request.getMethod(),
                request.getURI().getPath(),
                request.getRemoteAddress(),
                userAgent);

        // 执行过滤器链，并在完成时记录请求结束信息
        return chain.filter(exchange)
                .doFinally(signalType -> {
                    // 清除 MDC
                    LogContext.clear();
                    
                    // 记录请求结束信息
                    long duration = System.currentTimeMillis() - startTime;
                    logger.info("请求结束: method={}, uri={}, status={}, duration={}ms, signal={}",
                            request.getMethod(),
                            request.getURI().getPath(),
                            response.getStatusCode(),
                            duration,
                            signalType);
                });
    }
}
