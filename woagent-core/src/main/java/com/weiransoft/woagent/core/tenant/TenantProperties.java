package com.weiransoft.woagent.core.tenant;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 多租户配置属性
 * 
 * 从 application.yml 中读取 woagent.tenant 配置段，
 * 支持通过配置文件或环境变量动态控制多租户行为。
 * 
 * 配置示例：
 * <pre>
 * woagent:
 *   tenant:
 *     enabled: true
 *     header-name: X-Tenant-Id
 *     default-tenant: default
 * </pre>
 * 
 * @author woagent
 */
@Component
@ConfigurationProperties(prefix = "woagent.tenant")
public class TenantProperties {

    /**
     * 是否启用多租户功能
     * 
     * 默认值为 false，表示不启用多租户隔离。
     * 当设置为 true 时，系统将根据请求头中的租户ID进行数据隔离。
     */
    private boolean enabled = false;

    /**
     * 租户ID的HTTP请求头名称
     * 
     * 客户端通过此请求头传递租户标识。
     * 默认值为 "X-Tenant-Id"。
     */
    private String headerName = "X-Tenant-Id";

    /**
     * 默认租户ID
     * 
     * 当请求未携带租户信息时使用的降级租户标识。
     * 默认值为 "default"。
     */
    private String defaultTenant = "default";

    /**
     * 获取是否启用多租户功能
     * 
     * @return true 表示启用多租户，false 表示不启用
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用多租户功能
     * 
     * @param enabled 是否启用多租户
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取租户ID的HTTP请求头名称
     * 
     * @return 请求头名称
     */
    public String getHeaderName() {
        return headerName;
    }

    /**
     * 设置租户ID的HTTP请求头名称
     * 
     * @param headerName 请求头名称
     */
    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }

    /**
     * 获取默认租户ID
     * 
     * @return 默认租户ID
     */
    public String getDefaultTenant() {
        return defaultTenant;
    }

    /**
     * 设置默认租户ID
     * 
     * @param defaultTenant 默认租户ID
     */
    public void setDefaultTenant(String defaultTenant) {
        this.defaultTenant = defaultTenant;
    }

    @Override
    public String toString() {
        return "TenantProperties{" +
                "enabled=" + enabled +
                ", headerName='" + headerName + '\'' +
                ", defaultTenant='" + defaultTenant + '\'' +
                '}';
    }
}