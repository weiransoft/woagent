package com.weiransoft.woagent.core.tenant;

import reactor.util.context.Context;

/**
 * 租户上下文
 * 
 * 提供多租户隔离的上下文管理机制，采用双重策略：
 * 1. ThreadLocal：用于同步代码路径（如定时任务、CLI 模式等非 WebFlux 场景）
 * 2. Reactor Context：用于 WebFlux 响应式代码路径，通过 Reactor 的 Context
 *    机制在响应式链中传递租户信息，确保线程安全
 * 
 * 设计原则：
 * - 默认租户 "default" 作为降级策略，确保未启用多租户时系统正常运行
 * - 每个请求处理完成后必须清理 ThreadLocal，避免内存泄漏
 * - Reactor Context 由框架自动管理生命周期，无需手动清理
 * 
 * @author woagent
 */
public final class TenantContext {

    /**
     * Reactor Context 中存储租户ID的键
     * 用于在 WebFlux 响应式链中传递租户信息
     */
    public static final String TENANT_CONTEXT_KEY = "woagent-tenant-id";

    /**
     * 默认租户ID，当多租户未启用或请求未携带租户信息时使用
     */
    public static final String DEFAULT_TENANT = "default";

    /**
     * ThreadLocal 存储当前线程的租户ID
     * 使用 InheritableThreadLocal 以支持子线程继承父线程的租户上下文
     */
    private static final ThreadLocal<String> CURRENT_TENANT = new InheritableThreadLocal<>();

    /**
     * 私有构造函数，防止实例化工具类
     */
    private TenantContext() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 设置当前线程的租户ID
     * 
     * 适用于同步代码路径，在请求处理开始时调用。
     * 注意：在 WebFlux 响应式环境中，此方法仅影响当前线程，
     * 应优先使用 Reactor Context 机制传递租户信息。
     * 
     * @param tenantId 租户唯一标识，不能为 null 或空字符串
     * @throws IllegalArgumentException 如果 tenantId 为 null 或空字符串
     */
    public static void setCurrentTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("租户ID不能为null或空字符串");
        }
        CURRENT_TENANT.set(tenantId);
    }

    /**
     * 获取当前线程的租户ID
     * 
     * 获取优先级：
     * 1. ThreadLocal 中存储的租户ID
     * 2. 如果 ThreadLocal 为空，返回默认租户 "default"
     * 
     * 在 WebFlux 环境中，推荐使用 {@link #getTenantFromContext(Context)} 方法
     * 从 Reactor Context 中获取租户ID，以确保响应式链中的正确性。
     * 
     * @return 当前租户ID，如果未设置则返回默认租户 "default"
     */
    public static String getCurrentTenant() {
        String tenant = CURRENT_TENANT.get();
        return (tenant != null && !tenant.isBlank()) ? tenant : DEFAULT_TENANT;
    }

    /**
     * 清除当前线程的租户ID
     * 
     * 必须在每个请求处理完成后调用，防止内存泄漏和上下文污染。
     * 建议在 finally 块中调用以确保清理。
     */
    public static void clear() {
        CURRENT_TENANT.remove();
    }

    /**
     * 获取默认租户ID
     * 
     * @return 默认租户ID "default"
     */
    public static String getDefaultTenant() {
        return DEFAULT_TENANT;
    }

    /**
     * 从 Reactor Context 中安全地获取租户ID
     * 
     * 用于 WebFlux 响应式代码路径中，从 Reactor Context 提取租户信息。
     * 如果 Context 中不存在租户ID，则返回默认租户。
     * 
     * 使用示例：
     * <pre>{@code
     * Mono.deferContextual(ctx -> {
     *     String tenantId = TenantContext.getTenantFromContext(ctx);
     *     // 使用 tenantId 执行业务逻辑
     *     return someService.doSomething(tenantId);
     * });
     * }</pre>
     * 
     * @param ctx Reactor Context 对象
     * @return 租户ID，如果 Context 中不存在则返回默认租户 "default"
     */
    public static String getTenantFromContext(Context ctx) {
        return ctx.getOrDefault(TENANT_CONTEXT_KEY, DEFAULT_TENANT);
    }

    /**
     * 检查当前是否设置了明确的租户ID（非默认租户）
     * 
     * @return 如果 ThreadLocal 中存在非空租户ID，返回 true
     */
    public static boolean hasCurrentTenant() {
        String tenant = CURRENT_TENANT.get();
        return tenant != null && !tenant.isBlank();
    }

    /**
     * 在当前租户上下文中执行指定的操作
     * 
     * 适用于需要在特定租户上下文中执行代码块的场景，如定时任务、异步处理等。
     * 执行完成后自动恢复原始租户上下文。
     * 
     * @param tenantId 执行操作时使用的租户ID
     * @param action   要执行的操作
     * @throws IllegalArgumentException 如果 tenantId 为 null 或空字符串
     */
    public static void executeWithTenant(String tenantId, Runnable action) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("租户ID不能为null或空字符串");
        }
        String originalTenant = CURRENT_TENANT.get();
        try {
            CURRENT_TENANT.set(tenantId);
            action.run();
        } finally {
            if (originalTenant != null) {
                CURRENT_TENANT.set(originalTenant);
            } else {
                CURRENT_TENANT.remove();
            }
        }
    }
}