package com.weiransoft.woagent.core.security;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 权限检查切面
 * 使用 AOP 实现权限检查，拦截带有 @RequirePermission 注解的方法
 * 
 * 功能特性：
 * - 自动拦截带有 @RequirePermission 注解的方法
 * - 支持方法级和类级权限检查
 * - 支持 AND 和 OR 逻辑的权限检查
 * - 权限检查失败时抛出 PermissionDeniedException
 * 
 * 使用场景：
 * - SoulManager 的敏感操作方法
 * - SoulEngine 的资源访问方法
 * - 任何需要权限控制的服务方法
 * 
 * 示例：
 * <pre>
 * @Aspect
 * @Component
 * public class PermissionCheckAspect {
 *     @Around("@annotation(requirePermission)")
 *     public Object checkPermission(ProceedingJoinPoint joinPoint, RequirePermission requirePermission) throws Throwable {
 *         // 权限检查逻辑
 *     }
 * }
 * </pre>
 */
@Aspect
@Component
public class PermissionCheckAspect {

    private static final Logger logger = LoggerFactory.getLogger(PermissionCheckAspect.class);

    private final PermissionManager permissionManager;

    public PermissionCheckAspect(PermissionManager permissionManager) {
        this.permissionManager = permissionManager;
    }

    /**
     * 拦截带有 @RequirePermission 注解的方法
     * 
     * @param joinPoint 连接点
     * @param requirePermission 权限注解
     * @return 方法执行结果
     * @throws Throwable 方法执行异常
     */
    @Around("@annotation(requirePermission)")
    public Object checkPermission(ProceedingJoinPoint joinPoint, RequirePermission requirePermission) throws Throwable {
        String[] permissions = requirePermission.value();
        RequirePermission.Logical logical = requirePermission.logical();
        String message = requirePermission.message();

        // 从方法参数中获取用户 ID
        String userId = extractUserId(joinPoint);
        if (userId == null) {
            logger.warn("无法从方法参数中提取用户 ID，拒绝访问");
            throw new PermissionDeniedException("无法识别用户身份");
        }

        // 执行权限检查
        boolean hasPermission;
        if (logical == RequirePermission.Logical.AND) {
            hasPermission = permissionManager.hasAllPermissions(userId, permissions);
        } else {
            hasPermission = permissionManager.hasAnyPermission(userId, permissions);
        }

        if (!hasPermission) {
            logger.warn("权限检查失败: userId={}, requiredPermissions={}, logical={}", userId, permissions, logical);
            throw new PermissionDeniedException(message);
        }

        logger.debug("权限检查通过: userId={}, requiredPermissions={}, logical={}", userId, permissions, logical);

        // 权限检查通过，执行目标方法
        return joinPoint.proceed();
    }

    /**
     * 从方法参数中提取用户 ID
     * 
     * @param joinPoint 连接点
     * @return 用户 ID，如果无法提取返回 null
     */
    private String extractUserId(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String[] parameterNames = signature.getParameterNames();
        Object[] args = joinPoint.getArgs();

        if (parameterNames == null || args == null) {
            return null;
        }

        // 查找名为 userId 或 user 的参数
        for (int i = 0; i < parameterNames.length; i++) {
            if ("userId".equalsIgnoreCase(parameterNames[i]) || "user".equalsIgnoreCase(parameterNames[i])) {
                if (args[i] instanceof String) {
                    return (String) args[i];
                }
            }
        }

        // 如果第一个参数是 String 类型，假设它是用户 ID
        if (args.length > 0 && args[0] instanceof String) {
            return (String) args[0];
        }

        return null;
    }
}
