package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.core.security.SecurityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 安全管理桥接器
 * CLI 通过此组件访问安全管理功能，直接对接 SecurityManager 真实 API
 *
 * 功能：
 * - 权限管理：列出权限、授予权限、撤销权限、检查权限
 * - 角色管理：列出角色、创建角色、删除角色、分配角色、撤销角色
 * - 安全审计：查看审计日志
 * - 用户管理：查看用户权限、查看用户角色
 *
 * @since 1.0.0
 */
public class SecurityBridge {

    private static final Logger logger = LoggerFactory.getLogger(SecurityBridge.class);

    private final SecurityManager securityManager;

    /**
     * 构造函数
     *
     * @param securityManager 安全管理器
     */
    public SecurityBridge(SecurityManager securityManager) {
        this.securityManager = securityManager;
    }

    /**
     * CLI: 列出所有权限
     *
     * @return 权限列表 Mono
     */
    public Mono<String> listPermissions() {
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.listPermissions()
            .map(permissions -> {
                StringBuilder sb = new StringBuilder();
                sb.append("系统权限：\n");
                for (String perm : permissions) {
                    sb.append("  - ").append(perm).append("\n");
                }
                return sb.toString();
            })
            .onErrorResume(e -> {
                logger.error("获取权限列表失败", e);
                return Mono.just("获取权限列表失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 查看用户权限（含角色继承的权限）
     *
     * @param userId 用户 ID
     * @return 用户权限列表 Mono
     */
    public Mono<String> getUserPermissions(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            return Mono.just("错误：用户 ID 不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.getUserPermissions(userId)
            .map(permissions -> {
                StringBuilder sb = new StringBuilder();
                sb.append("用户 ").append(userId).append(" 的权限：\n");
                if (permissions.isEmpty()) {
                    sb.append("  （无权限）\n");
                } else {
                    for (String perm : permissions) {
                        sb.append("  - ").append(perm).append("\n");
                    }
                }
                return sb.toString();
            })
            .onErrorResume(e -> {
                logger.error("获取用户权限失败: userId={}", userId, e);
                return Mono.just("获取用户权限失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 检查用户是否拥有指定权限
     *
     * @param userId 用户 ID
     * @param permissionName 权限名称
     * @return 权限检查结果 Mono
     */
    public Mono<String> checkPermission(String userId, String permissionName) {
        if (userId == null || userId.trim().isEmpty()) {
            return Mono.just("错误：用户 ID 不能为空");
        }
        if (permissionName == null || permissionName.trim().isEmpty()) {
            return Mono.just("错误：权限名称不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.hasPermission(userId, permissionName)
            .map(hasPerm -> {
                if (hasPerm) {
                    return "用户 " + userId + " 拥有权限：" + permissionName;
                } else {
                    return "用户 " + userId + " 不拥有权限：" + permissionName;
                }
            })
            .onErrorResume(e -> {
                logger.error("检查权限失败: userId={}, permission={}", userId, permissionName, e);
                return Mono.just("检查权限失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 授予用户权限
     *
     * @param userId 用户 ID
     * @param permissionName 权限名称
     * @return 操作结果 Mono
     */
    public Mono<String> grantPermission(String userId, String permissionName) {
        if (userId == null || userId.trim().isEmpty()) {
            return Mono.just("错误：用户 ID 不能为空");
        }
        if (permissionName == null || permissionName.trim().isEmpty()) {
            return Mono.just("错误：权限名称不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.grantPermission(userId, permissionName)
            .map(result -> {
                if (result) {
                    return "已授予用户 " + userId + " 权限：" + permissionName;
                }
                return "授予权限失败";
            })
            .onErrorResume(e -> {
                logger.error("授予权限失败: userId={}, permission={}", userId, permissionName, e);
                return Mono.just("授予权限失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 撤销用户权限
     *
     * @param userId 用户 ID
     * @param permissionName 权限名称
     * @return 操作结果 Mono
     */
    public Mono<String> revokePermission(String userId, String permissionName) {
        if (userId == null || userId.trim().isEmpty()) {
            return Mono.just("错误：用户 ID 不能为空");
        }
        if (permissionName == null || permissionName.trim().isEmpty()) {
            return Mono.just("错误：权限名称不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.revokePermission(userId, permissionName)
            .map(result -> {
                if (result) {
                    return "已撤销用户 " + userId + " 权限：" + permissionName;
                }
                return "撤销权限失败";
            })
            .onErrorResume(e -> {
                logger.error("撤销权限失败: userId={}, permission={}", userId, permissionName, e);
                return Mono.just("撤销权限失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 列出所有角色
     *
     * @return 角色列表 Mono
     */
    public Mono<String> listRoles() {
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.listRoles()
            .map(roles -> {
                StringBuilder sb = new StringBuilder();
                sb.append("系统角色：\n");
                if (roles.isEmpty()) {
                    sb.append("  （无角色）\n");
                } else {
                    for (SecurityManager.RoleDefinition role : roles) {
                        sb.append("  - ").append(role.getName())
                            .append(" (").append(role.getDescription()).append(")\n");
                        sb.append("    权限：").append(String.join(", ", role.getPermissions())).append("\n");
                    }
                }
                return sb.toString();
            })
            .onErrorResume(e -> {
                logger.error("获取角色列表失败", e);
                return Mono.just("获取角色列表失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 创建角色
     *
     * @param roleName 角色名称
     * @param description 角色描述
     * @param permissions 权限列表
     * @return 操作结果 Mono
     */
    public Mono<String> createRole(String roleName, String description, List<String> permissions) {
        if (roleName == null || roleName.trim().isEmpty()) {
            return Mono.just("错误：角色名称不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.createRole(roleName, description, permissions)
            .map(result -> {
                if (result) {
                    return "角色已创建：" + roleName + " - " + description;
                }
                return "创建角色失败";
            })
            .onErrorResume(e -> {
                logger.error("创建角色失败: roleName={}", roleName, e);
                return Mono.just("创建角色失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 不带权限列表创建角色（使用空权限列表）
     *
     * @param roleName 角色名称
     * @param description 角色描述
     * @return 操作结果 Mono
     */
    public Mono<String> createRole(String roleName, String description) {
        return createRole(roleName, description, List.of());
    }

    /**
     * CLI: 删除角色
     *
     * @param roleName 角色名称
     * @return 操作结果 Mono
     */
    public Mono<String> deleteRole(String roleName) {
        if (roleName == null || roleName.trim().isEmpty()) {
            return Mono.just("错误：角色名称不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.deleteRole(roleName)
            .map(result -> {
                if (result) {
                    return "角色已删除：" + roleName;
                }
                return "删除角色失败";
            })
            .onErrorResume(e -> {
                logger.error("删除角色失败: roleName={}", roleName, e);
                return Mono.just("删除角色失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 分配角色给用户
     *
     * @param userId 用户 ID
     * @param roleName 角色名称
     * @return 操作结果 Mono
     */
    public Mono<String> assignRole(String userId, String roleName) {
        if (userId == null || userId.trim().isEmpty()) {
            return Mono.just("错误：用户 ID 不能为空");
        }
        if (roleName == null || roleName.trim().isEmpty()) {
            return Mono.just("错误：角色名称不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.assignRole(userId, roleName)
            .map(result -> {
                if (result) {
                    return "已为用户 " + userId + " 分配角色：" + roleName;
                }
                return "分配角色失败";
            })
            .onErrorResume(e -> {
                logger.error("分配角色失败: userId={}, roleName={}", userId, roleName, e);
                return Mono.just("分配角色失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 撤销用户角色
     *
     * @param userId 用户 ID
     * @param roleName 角色名称
     * @return 操作结果 Mono
     */
    public Mono<String> revokeRole(String userId, String roleName) {
        if (userId == null || userId.trim().isEmpty()) {
            return Mono.just("错误：用户 ID 不能为空");
        }
        if (roleName == null || roleName.trim().isEmpty()) {
            return Mono.just("错误：角色名称不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.revokeRole(userId, roleName)
            .map(result -> {
                if (result) {
                    return "已撤销用户 " + userId + " 角色：" + roleName;
                }
                return "撤销角色失败";
            })
            .onErrorResume(e -> {
                logger.error("撤销角色失败: userId={}, roleName={}", userId, roleName, e);
                return Mono.just("撤销角色失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 获取用户的角色列表
     *
     * @param userId 用户 ID
     * @return 用户角色列表 Mono
     */
    public Mono<String> getRole(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            return Mono.just("错误：用户 ID 不能为空");
        }
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.getUserRoles(userId)
            .map(roles -> {
                StringBuilder sb = new StringBuilder();
                sb.append("用户 ").append(userId).append(" 的角色：\n");
                if (roles.isEmpty()) {
                    sb.append("  （无角色）\n");
                } else {
                    for (String role : roles) {
                        sb.append("  - ").append(role).append("\n");
                    }
                }
                return sb.toString();
            })
            .onErrorResume(e -> {
                logger.error("获取用户角色失败: userId={}", userId, e);
                return Mono.just("获取用户角色失败：" + e.getMessage());
            });
    }

    /**
     * CLI: 查看审计日志
     *
     * @param limit 限制数量
     * @return 审计日志 Mono
     */
    public Mono<String> getAuditLog(int limit) {
        if (securityManager == null) {
            return Mono.just("错误：安全管理器未初始化");
        }
        return securityManager.getAuditLogs(limit)
            .map(logs -> {
                StringBuilder sb = new StringBuilder();
                sb.append("安全审计日志（最近 ").append(limit).append(" 条）：\n");
                if (logs.isEmpty()) {
                    sb.append("  （无审计记录）\n");
                } else {
                    for (SecurityManager.AuditLogEntry entry : logs) {
                        sb.append("  ").append(entry.toString()).append("\n");
                    }
                }
                return sb.toString();
            })
            .onErrorResume(e -> {
                logger.error("获取审计日志失败", e);
                return Mono.just("获取审计日志失败：" + e.getMessage());
            });
    }

    /**
     * 获取 SecurityManager 实例
     *
     * @return SecurityManager 实例
     */
    public SecurityManager getSecurityManager() {
        return securityManager;
    }
}