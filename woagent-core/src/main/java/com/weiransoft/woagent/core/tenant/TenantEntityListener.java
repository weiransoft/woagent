package com.weiransoft.woagent.core.tenant;

import jakarta.persistence.PrePersist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JPA 实体持久化监听器 - 租户感知
 * 
 * 在实体持久化（INSERT）前自动注入当前租户上下文中的租户ID。
 * 仅对实现了 {@link TenantAware} 接口的实体生效。
 * 
 * 使用方式：
 * 在实体类上添加 {@code @EntityListeners(TenantEntityListener.class)} 注解，
 * 并实现 {@link TenantAware} 接口。
 * 
 * 数据流：
 * 1. HTTP 请求进入 → TenantContextFilter 提取租户ID → 设置到 TenantContext
 * 2. 业务逻辑处理 → 实体对象创建
 * 3. JPA 持久化 → @PrePersist 触发 → TenantEntityListener 自动注入租户ID
 * 4. 请求完成 → TenantContextFilter 清理租户上下文
 * 
 * 安全考虑：
 * - 仅当实体的 tenantId 字段为空时才自动注入，避免覆盖已有值
 * - 使用 TenantContext.getCurrentTenant() 获取租户ID，未设置时自动降级为 "default"
 * 
 * @author woagent
 */
public class TenantEntityListener {

    private static final Logger log = LoggerFactory.getLogger(TenantEntityListener.class);

    /**
     * 实体持久化前的回调方法
     * 
     * 检查实体是否实现了 TenantAware 接口，如果实现了且 tenantId 未设置，
     * 则从当前租户上下文中获取租户ID并自动注入。
     * 
     * @param entity 即将持久化的实体对象
     */
    @PrePersist
    public void prePersist(Object entity) {
        if (entity instanceof TenantAware tenantAware) {
            // 仅当租户ID未设置时才自动注入，避免覆盖显式设置的值
            String existingTenantId = tenantAware.getTenantId();
            if (existingTenantId == null || existingTenantId.isBlank()) {
                String currentTenant = TenantContext.getCurrentTenant();
                tenantAware.setTenantId(currentTenant);
                log.debug("实体持久化前自动注入租户ID: entity={}, tenantId={}",
                        entity.getClass().getSimpleName(), currentTenant);
            }
        }
    }
}