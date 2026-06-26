package com.weiransoft.woagent.core.security;

/**
 * 权限拒绝异常
 * 当权限检查失败时抛出此异常
 * 
 * 使用场景：
 * - 用户尝试访问没有权限的资源
 * - 用户尝试执行没有权限的操作
 * - 权限检查切面检测到权限不足
 * 
 * 示例：
 * <pre>
 * if (!permissionManager.hasPermission(userId, "soul:write")) {
 *     throw new PermissionDeniedException("您没有权限修改灵魂配置");
 * }
 * </pre>
 */
public class PermissionDeniedException extends RuntimeException {

    /**
     * 构造权限拒绝异常
     * 
     * @param message 错误消息
     */
    public PermissionDeniedException(String message) {
        super(message);
    }

    /**
     * 构造权限拒绝异常
     * 
     * @param message 错误消息
     * @param cause 原因
     */
    public PermissionDeniedException(String message, Throwable cause) {
        super(message, cause);
    }
}
