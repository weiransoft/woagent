package com.weiransoft.woagent.core.tenant;

/**
 * 租户感知接口
 * 
 * 需要支持多租户数据隔离的 JPA 实体类应实现此接口。
 * 配合 {@link TenantEntityListener} 使用，在实体持久化前自动注入租户ID。
 * 
 * 使用示例：
 * <pre>{@code
 * @Entity
 * @EntityListeners(TenantEntityListener.class)
 * public class MyEntity implements TenantAware {
 *     private String tenantId;
 * 
 *     @Override
 *     public String getTenantId() { return tenantId; }
 * 
 *     @Override
 *     public void setTenantId(String tenantId) { this.tenantId = tenantId; }
 * }
 * }</pre>
 * 
 * @author woagent
 */
public interface TenantAware {

    /**
     * 获取实体的租户ID
     * 
     * @return 租户ID
     */
    String getTenantId();

    /**
     * 设置实体的租户ID
     * 
     * @param tenantId 租户ID
     */
    void setTenantId(String tenantId);
}