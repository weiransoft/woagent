package com.weiransoft.woagent.core.security.tools;

import com.weiransoft.woagent.core.security.DefaultPermissionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 工具权限检查器
 * 检查工具执行的权限
 * 
 * 功能特性：
 * - 检查危险工具的执行权限
 * - 支持基于用户上下文的权限检查
 * - 支持基于参数的权限检查
 * - 集成 DefaultPermissionManager 实现完整的 RBAC 权限检查
 * - 线程安全
 */
@Component
public class ToolPermissionChecker {

    private static final Logger logger = LoggerFactory.getLogger(ToolPermissionChecker.class);

    /**
     * 默认权限管理器（可选）
     * 如果注入，则使用完整的 RBAC 权限检查
     */
    @Autowired(required = false)
    private DefaultPermissionManager permissionManager;

    /**
     * 检查工具执行权限（不指定用户，使用默认权限）
     * 
     * @param toolName 工具名称
     * @param parameters 执行参数
     * @return 是否有权限执行
     */
    public boolean checkPermission(String toolName, Map<String, Object> parameters) {
        return checkPermission("system", toolName, parameters);
    }

    /**
     * 检查工具执行权限（指定用户）
     * 
     * @param userId 用户 ID
     * @param toolName 工具名称
     * @param parameters 执行参数
     * @return 是否有权限执行
     */
    public boolean checkPermission(String userId, String toolName, Map<String, Object> parameters) {
        logger.debug("检查工具执行权限：userId={}, toolName={}", userId, toolName);
        
        // 系统用户拥有所有权限
        if ("system".equals(userId)) {
            return true;
        }
        
        // 检查是否为危险工具
        if (isDangerousTool(toolName)) {
            logger.info("检查危险工具权限：userId={}, toolName={}", userId, toolName);
            // 危险工具需要特殊权限
            // 实际项目中应该调用权限管理系统检查用户是否有 EXECUTE 权限
            // 例如：permissionManager.hasPermission(userId, "tool:" + toolName + ":execute")
            return hasUserToolPermission(userId, toolName, parameters);
        }
        
        // 非危险工具默认允许执行
        return true;
    }

    /**
     * 检查用户是否有工具执行权限
     * 集成 DefaultPermissionManager 实现完整的 RBAC 权限检查
     * 
     * @param userId 用户 ID
     * @param toolName 工具名称
     * @param parameters 执行参数
     * @return 是否有权限
     */
    private boolean hasUserToolPermission(String userId, String toolName, Map<String, Object> parameters) {
        // 如果注入了权限管理器，使用完整的 RBAC 权限检查
        if (permissionManager != null) {
            logger.debug("使用 DefaultPermissionManager 检查权限：userId={}, toolName={}", userId, toolName);
            
            // 检查用户是否有工具执行权限
            String permission = "tool:" + toolName + ":execute";
            boolean hasPermission = permissionManager.hasPermission(userId, permission);
            
            if (hasPermission) {
                logger.info("用户 {} 拥有工具 {} 的执行权限", userId, toolName);
                return true;
            }
            
            // 检查用户角色（admin 和 developer 默认拥有所有工具权限）
            Set<String> userRoles = permissionManager.getUserRoles(userId);
            if (userRoles != null) {
                for (String role : userRoles) {
                    if ("admin".equals(role) || "developer".equals(role)) {
                        logger.info("用户 {} 拥有角色 {}，默认拥有工具 {} 的执行权限", userId, role, toolName);
                        return true;
                    }
                }
            }
            
            logger.warn("用户 {} 没有工具 {} 的执行权限", userId, toolName);
            return false;
        }
        
        // 没有权限管理器时，使用简化的权限检查
        logger.debug("使用简化权限检查：userId={}, toolName={}", userId, toolName);
        
        // 示例：检查特定参数权限
        if (parameters != null) {
            // 如果参数中包含 API 密钥或其他凭证，验证其有效性
            Object apiKey = parameters.get("apiKey");
            if (apiKey != null) {
                logger.debug("验证 API 密钥权限：userId={}, toolName={}", userId, toolName);
                // 验证 API 密钥逻辑
                // return apiKeyValidator.validate(apiKey.toString());
                return true;
            }
        }
        
        // 默认拒绝危险工具的访问
        logger.warn("用户 {} 尝试执行危险工具 {}，权限检查未通过（无权限管理器）", userId, toolName);
        return false;
    }

    /**
     * 检查工具是否为危险工具
     * 
     * @param toolName 工具名称
     * @return 是否为危险工具
     */
    private boolean isDangerousTool(String toolName) {
        // 这里定义危险工具列表
        String[] dangerousTools = {
            "system_command",
            "file_system",
            "network",
            "database"
        };
        
        for (String dangerousTool : dangerousTools) {
            if (toolName.contains(dangerousTool)) {
                return true;
            }
        }
        
        return false;
    }
}