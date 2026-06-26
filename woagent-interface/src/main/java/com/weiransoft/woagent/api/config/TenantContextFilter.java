package com.weiransoft.woagent.api.config;

import com.weiransoft.woagent.core.tenant.TenantContext;
import com.weiransoft.woagent.core.tenant.TenantProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 租户上下文 WebFilter
 * 
 * 在 WebFlux 请求处理链的最前端拦截请求，从 HTTP 请求头中提取租户ID，
 * 并通过 Reactor Context 机制在响应式链中传递租户信息。
 * 
 * 处理流程：
 * 1. 从请求头中提取租户ID（头名称由 TenantProperties 配置）
 * 2. 判断多租户功能是否启用：
 *    - 启用：使用请求头中的租户ID，如果为空则使用默认租户
 *    - 未启用：始终使用默认租户
 * 3. 将租户ID写入 Reactor Context，供下游处理器使用
 * 4. 同时设置到 TenantContext 的 ThreadLocal，支持同步代码路径
 * 5. 请求处理完成后自动清理 ThreadLocal（通过 doFinally 回调）
 * 
 * 安全考虑：
 * - 对租户ID进行空值校验和空白字符串校验
 * - 使用默认租户作为降级策略，避免空指针异常
 * - 请求完成后确保清理 ThreadLocal，防止内存泄漏
 * 
 * @author woagent
 */
@Component
@Order(-100) // 高优先级，确保在其他过滤器之前执行
public class TenantContextFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger(TenantContextFilter.class);

    /**
     * 多租户配置属性
     */
    private final TenantProperties tenantProperties;

    /**
     * 构造函数，注入 TenantProperties 配置
     * 
     * @param tenantProperties 多租户配置属性
     */
    public TenantContextFilter(TenantProperties tenantProperties) {
        this.tenantProperties = tenantProperties;
        log.info("租户上下文过滤器已初始化: enabled={}, headerName={}, defaultTenant={}",
                tenantProperties.isEnabled(),
                tenantProperties.getHeaderName(),
                tenantProperties.getDefaultTenant());
    }

    /**
     * 过滤请求，提取租户ID并写入 Reactor Context
     * 
     * 使用 doFinally 回调确保在请求处理完成后清理 ThreadLocal，
     * 无论请求处理成功还是失败。
     * 
     * @param exchange 当前请求的 ServerWebExchange
     * @param chain    过滤器链
     * @return 处理后的 Mono
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 步骤1：从请求头中提取租户ID
        String tenantId = extractTenantId(exchange);

        // 步骤2：解析有效的租户ID
        String resolvedTenant = resolveTenant(tenantId);

        // 步骤3：设置到 ThreadLocal（支持同步代码路径）
        TenantContext.setCurrentTenant(resolvedTenant);

        log.debug("租户上下文已设置: tenantId={}, path={}",
                resolvedTenant, exchange.getRequest().getURI().getPath());

        // 步骤4：将租户ID写入 Reactor Context，并确保请求完成后清理
        return chain.filter(exchange)
                .contextWrite(ctx -> ctx.put(TenantContext.TENANT_CONTEXT_KEY, resolvedTenant))
                .doFinally(signalType -> {
                    // 请求处理完成后清理 ThreadLocal
                    TenantContext.clear();
                    log.trace("租户上下文已清理: signalType={}, path={}",
                            signalType, exchange.getRequest().getURI().getPath());
                });
    }

    /**
     * 从 HTTP 请求头中提取租户ID
     * 
     * 优先从配置的请求头名称中获取，如果不存在则返回 null。
     * 
     * @param exchange 当前请求的 ServerWebExchange
     * @return 租户ID，如果请求头中不存在则返回 null
     */
    private String extractTenantId(ServerWebExchange exchange) {
        String headerName = tenantProperties.getHeaderName();
        String tenantId = exchange.getRequest().getHeaders().getFirst(headerName);
        if (tenantId != null) {
            log.debug("从请求头中提取租户ID: header={}, value={}", headerName, tenantId);
        }
        return tenantId;
    }

    /**
     * 解析有效的租户ID
     * 
     * 解析策略：
     * 1. 如果多租户功能未启用，直接返回默认租户
     * 2. 如果多租户功能已启用，且请求头中包含有效的租户ID，则使用该值
     * 3. 如果多租户功能已启用，但请求头中不包含或包含无效的租户ID，则使用默认租户
     * 
     * @param tenantId 从请求头中提取的租户ID（可能为 null 或空字符串）
     * @return 解析后的有效租户ID
     */
    private String resolveTenant(String tenantId) {
        // 多租户未启用时，始终使用默认租户
        if (!tenantProperties.isEnabled()) {
            return tenantProperties.getDefaultTenant();
        }

        // 多租户已启用时，验证请求头中的租户ID
        if (tenantId != null && !tenantId.isBlank()) {
            return tenantId.trim();
        }

        // 降级策略：使用默认租户
        log.debug("多租户已启用但请求未携带有效租户ID，使用默认租户: {}",
                tenantProperties.getDefaultTenant());
        return tenantProperties.getDefaultTenant();
    }
}