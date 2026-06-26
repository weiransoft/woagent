package com.weiransoft.woagent.core.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 日志过滤器
 * 在请求开始时生成 Trace ID 并设置到 MDC 中，在请求结束时清除 MDC
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnClass(name = "jakarta.servlet.Filter")
public class LogFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(LogFilter.class);

    private static final String TRACE_ID_HEADER = "X-Trace-Id";
    private static final String REQUEST_ID_HEADER = "X-Request-Id";
    private static final String USER_ID_HEADER = "X-User-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // 记录请求开始时间
        long startTime = System.currentTimeMillis();

        try {
            // 从请求头中获取 Trace ID，如果没有则生成新的
            String traceId = request.getHeader(TRACE_ID_HEADER);
            if (traceId == null || traceId.isEmpty()) {
                traceId = LogContext.generateAndSetTraceId();
            } else {
                LogContext.setTraceId(traceId);
            }

            // 从请求头中获取 Request ID，如果没有则生成新的
            String requestId = request.getHeader(REQUEST_ID_HEADER);
            if (requestId == null || requestId.isEmpty()) {
                requestId = java.util.UUID.randomUUID().toString().replace("-", "");
            }
            LogContext.setRequestId(requestId);

            // 从请求头中获取 User ID
            String userId = request.getHeader(USER_ID_HEADER);
            if (userId != null && !userId.isEmpty()) {
                LogContext.setUserId(userId);
            }

            // 设置服务名称和实例
            LogContext.setServiceName("WoAgent");
            LogContext.setServiceInstance(System.getenv("HOSTNAME") != null ? System.getenv("HOSTNAME") : "localhost");

            // 将 Trace ID 和 Request ID 添加到响应头
            response.setHeader(TRACE_ID_HEADER, traceId);
            response.setHeader(REQUEST_ID_HEADER, requestId);

            // 记录请求信息
            logger.info("请求开始: method={}, uri={}, remoteAddr={}, userAgent={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    request.getRemoteAddr(),
                    request.getHeader("User-Agent"));

            // 执行过滤器链
            filterChain.doFilter(request, response);

            // 记录请求结束信息
            long duration = System.currentTimeMillis() - startTime;
            logger.info("请求结束: method={}, uri={}, status={}, duration={}ms",
                    request.getMethod(),
                    request.getRequestURI(),
                    response.getStatus(),
                    duration);

        } finally {
            // 清除 MDC
            LogContext.clear();
        }
    }
}
