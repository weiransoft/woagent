package com.weiransoft.woagent.business.audit.aspect;

import com.weiransoft.woagent.business.audit.AuditLogService;
import com.weiransoft.woagent.core.entity.AuditLogEntity;
import com.weiransoft.woagent.core.logging.LogContext;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * 审计日志切面
 * 通过 AOP 自动记录关键业务操作的审计日志
 * 
 * 功能特性：
 * - 自动记录用户操作
 * - 记录业务对象变更
 * - 记录异常事件
 * - 支持自定义审计注解
 */
@Aspect
@Order(1) // 确保在其他切面之前执行
@Component
public class AuditLogAspect {

    private static final Logger logger = LoggerFactory.getLogger(AuditLogAspect.class);

    @Autowired
    private AuditLogService auditLogService;

    /**
     * 定义切点：任务管理相关操作
     */
    @Pointcut("execution(* com.weiransoft.woagent.business.task.TaskManager.*(..))")
    public void taskOperation() {}

    /**
     * 定义切点：团队协作相关操作
     */
    @Pointcut("execution(* com.weiransoft.woagent.business.swarm..*.*(..))")
    public void swarmOperation() {}

    /**
     * 定义切点：LLM 调用相关操作
     */
    @Pointcut("execution(* com.weiransoft.woagent.core.llm..*.*(..))")
    public void llmOperation() {}

    /**
     * 定义切点：技能执行相关操作
     */
    @Pointcut("execution(* com.weiransoft.woagent.business.skill..*.*(..))")
    public void skillOperation() {}

    /**
     * 前置通知：记录操作开始
     */
    @Before("taskOperation() || swarmOperation() || skillOperation()")
    public void beforeOperation(JoinPoint joinPoint) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            String className = joinPoint.getTarget().getClass().getName();
            String methodName = method.getName();
            
            // 获取当前用户 ID（从请求或安全上下文）
            String userId = getCurrentUserId();
            String action = getActionFromMethod(methodName);
            String resource = className + "." + methodName;
            String workspaceId = getWorkspaceId();
            
            // 异步记录操作开始日志
            AuditLogEntity log = AuditLogEntity.userOperation(userId, "START_" + action, resource, workspaceId);
            log.setObjectType(getObjectTypeFromClassName(className));
            auditLogService.logAsync(log);
            
            logger.debug("记录操作开始日志：userId={}, action={}, resource={}", userId, action, resource);
            
        } catch (Exception e) {
            logger.warn("记录操作开始日志失败：{}", e.getMessage());
        }
    }

    /**
     * 后置通知：记录操作成功
     */
    @AfterReturning(pointcut = "taskOperation() || swarmOperation() || skillOperation()", returning = "result")
    public void afterSuccess(JoinPoint joinPoint, Object result) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            String className = joinPoint.getTarget().getClass().getName();
            String methodName = method.getName();
            
            String userId = getCurrentUserId();
            String action = getActionFromMethod(methodName);
            String resource = className + "." + methodName;
            String workspaceId = getWorkspaceId();
            
            // 异步记录操作成功日志
            AuditLogEntity log = AuditLogEntity.userOperation(userId, "SUCCESS_" + action, resource, workspaceId);
            log.setObjectType(getObjectTypeFromClassName(className));
            log.setStatusCode("SUCCESS");
            
            // 如果返回结果包含 ID，记录下来
            if (result instanceof Map) {
                Map<?, ?> resultMap = (Map<?, ?>) result;
                if (resultMap.containsKey("id")) {
                    log.setObjectId(resultMap.get("id").toString());
                }
            }
            
            auditLogService.logAsync(log);
            
            logger.debug("记录操作成功日志：userId={}, action={}, resource={}", userId, action, resource);
            
        } catch (Exception e) {
            logger.warn("记录操作成功日志失败：{}", e.getMessage());
        }
    }

    /**
     * 异常通知：记录操作失败
     */
    @AfterThrowing(pointcut = "taskOperation() || swarmOperation() || skillOperation() || llmOperation()", throwing = "exception")
    public void afterThrowing(JoinPoint joinPoint, Throwable exception) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            String className = joinPoint.getTarget().getClass().getName();
            String methodName = method.getName();
            
            String userId = getCurrentUserId();
            String action = getActionFromMethod(methodName);
            String resource = className + "." + methodName;
            
            // 异步记录错误日志
            AuditLogEntity log = AuditLogEntity.errorEvent(
                userId, 
                "ERROR_" + action, 
                resource,
                exception.getMessage()
            );
            log.setObjectType(getObjectTypeFromClassName(className));
            log.setStatusCode("ERROR");
            
            // 记录异常堆栈
            log.setErrorMessage(exception.getClass().getName() + ": " + exception.getMessage());
            
            auditLogService.logAsync(log);
            
            logger.warn("记录异常日志：userId={}, action={}, resource={}, error={}", 
                userId, action, resource, exception.getMessage());
            
        } catch (Exception e) {
            logger.warn("记录异常日志失败：{}", e.getMessage());
        }
    }

    /**
     * 获取当前用户 ID
     * 从 LogContext 中获取（由 ReactiveLogFilter 在请求时设置）
     */
    private String getCurrentUserId() {
        try {
            String userId = LogContext.getUserId();
            if (userId == null || userId.isEmpty()) {
                return "system";
            }
            return userId;
        } catch (Exception e) {
            logger.debug("获取用户 ID 失败，使用默认值：{}", e.getMessage());
        }
        return "system";
    }

    /**
     * 获取工作空间 ID
     * 从 LogContext 中获取（由 ReactiveLogFilter 在请求时设置）
     */
    private String getWorkspaceId() {
        try {
            String workspaceId = LogContext.getWorkspaceId();
            if (workspaceId == null || workspaceId.isEmpty()) {
                return "default";
            }
            return workspaceId;
        } catch (Exception e) {
            logger.debug("获取工作空间 ID 失败：{}", e.getMessage());
        }
        return "default";
    }

    /**
     * 从方法名获取操作类型
     */
    private String getActionFromMethod(String methodName) {
        if (methodName.startsWith("create")) {
            return "CREATE";
        } else if (methodName.startsWith("update")) {
            return "UPDATE";
        } else if (methodName.startsWith("delete")) {
            return "DELETE";
        } else if (methodName.startsWith("get") || methodName.startsWith("find") || methodName.startsWith("query")) {
            return "READ";
        } else if (methodName.startsWith("execute")) {
            return "EXECUTE";
        } else if (methodName.startsWith("process")) {
            return "PROCESS";
        }
        return methodName.toUpperCase();
    }

    /**
     * 从类名获取对象类型
     */
    private String getObjectTypeFromClassName(String className) {
        if (className.contains(".task.")) {
            return "TASK";
        } else if (className.contains(".swarm.")) {
            return "SWARM";
        } else if (className.contains(".skill.")) {
            return "SKILL";
        } else if (className.contains(".workflow.")) {
            return "WORKFLOW";
        } else if (className.contains(".agent.")) {
            return "AGENT";
        } else if (className.contains(".llm.")) {
            return "LLM";
        } else if (className.contains(".memory.")) {
            return "MEMORY";
        } else if (className.contains(".rule.")) {
            return "RULE";
        }
        return "UNKNOWN";
    }
}
