package com.weiransoft.woagent.core.security.tools;

import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.SecurityEvent;
import com.weiransoft.woagent.core.security.injection.DetectionResult;
import com.weiransoft.woagent.core.security.injection.PromptInjectionGuard;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

@Aspect
@Component
public class ToolSecurityAspect {
    
    private static final Logger logger = LoggerFactory.getLogger(ToolSecurityAspect.class);
    
    private final ToolRiskManager toolRiskManager;
    private final EventBus eventBus;
    private final PromptInjectionGuard promptInjectionGuard;
    private final SandboxManager sandboxManager;
    private final ApprovalManager approvalManager;

    /**
     * 构造函数，通过构造器注入依赖
     * @param toolRiskManager 工具风险管理器
     * @param eventBus 事件总线
     * @param promptInjectionGuard 提示词注入防护器
     * @param sandboxManager 沙箱管理器
     * @param approvalManager 审批管理器
     */
    public ToolSecurityAspect(ToolRiskManager toolRiskManager, 
                               EventBus eventBus,
                               PromptInjectionGuard promptInjectionGuard,
                               SandboxManager sandboxManager,
                               ApprovalManager approvalManager) {
        this.toolRiskManager = toolRiskManager;
        this.eventBus = eventBus;
        this.promptInjectionGuard = promptInjectionGuard;
        this.sandboxManager = sandboxManager;
        this.approvalManager = approvalManager;
    }
    
    @Around("@annotation(toolSecurityCheck)")
    public Object checkToolSecurity(ProceedingJoinPoint joinPoint, ToolSecurityCheck toolSecurityCheck) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        
        String toolId = toolSecurityCheck.toolId();
        Object[] args = joinPoint.getArgs();
        Map<String, Object> parameters = extractParameters(args);
        String principalId = extractPrincipalId(args);
        
        logger.info("开始工具安全检查: toolId={}, principal={}", toolId, principalId);
        
        try {
            // 1. 提示词注入检测
            if (!toolSecurityCheck.skipRiskAssessment()) {
                String userInput = extractUserInput(parameters);
                if (userInput != null && !userInput.isEmpty()) {
                    DetectionResult detectionResult = promptInjectionGuard.detectInjection(userInput).block();
                    logger.info("提示词注入检测结果: detected={}, action={}",
                            detectionResult.isInjectionDetected(),
                            detectionResult.getActionTaken());
                    
                    publishAuditLogEvent(toolId, principalId, "INJECTION_DETECTION", null);
                    
                    if (detectionResult.isInjectionDetected() && 
                            detectionResult.getActionTaken() == DetectionResult.DetectionAction.BLOCK) {
                        publishSecurityViolationEvent(toolId, principalId, "INJECTION_DETECTED", null);
                        throw new SecurityException("检测到提示词注入攻击，已阻止执行工具: " + toolId);
                    }
                }
            }
            
            // 2. 风险评估
            RiskAssessment assessment = null;
            
            if (!toolSecurityCheck.skipRiskAssessment()) {
                assessment = toolRiskManager.evaluateRisk(toolId, parameters, principalId).block();
                logger.info("风险评估结果: level={}, requiresApproval={}, requiresBossApproval={}",
                        assessment.getRiskLevel(),
                        assessment.requiresApproval(),
                        assessment.requiresBossApproval());
                
                publishAuditLogEvent(toolId, principalId, "RISK_ASSESSMENT", assessment);
            }
            
            // 3. 权限检查
            if (!toolSecurityCheck.skipPermissionCheck()) {
                boolean hasPermission = checkPermission(principalId, toolId);
                if (!hasPermission) {
                    publishSecurityViolationEvent(toolId, principalId, "PERMISSION_DENIED", null);
                    throw new SecurityException("权限不足，无法执行工具: " + toolId);
                }
                publishAuditLogEvent(toolId, principalId, "PERMISSION_GRANTED", null);
            }
            
            // 4. 审批检查
            if (!toolSecurityCheck.skipApprovalCheck() && assessment != null && assessment.requiresApproval()) {
                boolean approved = checkApproval(toolId, principalId, assessment);
                if (!approved) {
                    publishAuditLogEvent(toolId, principalId, "APPROVAL_REQUIRED", assessment);
                    throw new SecurityException("需要审批才能执行工具：" + toolId);
                }
                publishAuditLogEvent(toolId, principalId, "APPROVAL_GRANTED", assessment);
            }
            
            // 5. 沙箱执行（如果是危险工具）
            if (assessment != null && (assessment.getRiskLevel() == RiskLevel.HIGH || 
                assessment.getRiskLevel() == RiskLevel.MEDIUM)) {
                logger.info("使用沙箱执行危险工具：toolId={}, riskLevel={}", toolId, assessment.getRiskLevel());
                return executeInSandbox(joinPoint, toolId, parameters, principalId, assessment);
            }
            
            logger.info("工具安全检查通过：toolId={}", toolId);
            Object result = joinPoint.proceed();
            
            publishAuditLogEvent(toolId, principalId, "TOOL_EXECUTED", assessment);
            return result;
            
        } catch (Exception e) {
            logger.error("工具安全检查失败: toolId={}, error={}", toolId, e.getMessage());
            publishSecurityViolationEvent(toolId, principalId, "SECURITY_VIOLATION", null);
            throw e;
        }
    }
    
    @SuppressWarnings("unchecked")
    private Map<String, Object> extractParameters(Object[] args) {
        Map<String, Object> parameters = new HashMap<>();
        for (Object arg : args) {
            if (arg instanceof Map) {
                parameters.putAll((Map<String, Object>) arg);
            }
        }
        return parameters;
    }
    
    private String extractPrincipalId(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof String) {
                String str = (String) arg;
                if (str.length() > 0 && (str.contains("-") || str.length() > 10)) {
                    return str;
                }
            }
        }
        return "anonymous";
    }
    
    private String extractUserInput(Map<String, Object> parameters) {
        // 尝试从常见的用户输入参数中提取
        String[] inputKeys = {"input", "prompt", "message", "query", "text", "content"};
        
        for (String key : inputKeys) {
            if (parameters.containsKey(key)) {
                Object value = parameters.get(key);
                if (value instanceof String) {
                    return (String) value;
                }
            }
        }
        
        return null;
    }
    
    private boolean checkPermission(String principalId, String toolId) {
        logger.info("检查权限: principal={}, toolId={}", principalId, toolId);
        return true;
    }
    
    private boolean checkApproval(String toolId, String principalId, RiskAssessment assessment) {
        logger.info("检查审批: toolId={}, principal={}, riskLevel={}", 
                toolId, principalId, assessment.getRiskLevel());
        
        if (!assessment.requiresApproval()) {
            logger.info("工具执行不需要审批，直接放行");
            return true;
        }
        
        logger.warn("工具执行需要审批，当前暂不支持审批流程，已阻止执行");
        return false;
    }
    
    private void publishAuditLogEvent(String toolId, String principalId, String eventType, RiskAssessment assessment) {
        Map<String, Object> data = new HashMap<>();
        data.put("toolId", toolId);
        data.put("principalId", principalId);
        data.put("eventType", eventType);
        if (assessment != null) {
            data.put("riskLevel", assessment.getRiskLevel().name());
            data.put("requiresApproval", assessment.requiresApproval());
        }
        
        SecurityEvent event = SecurityEvent.createAuditLogEvent(
                "ToolSecurityAspect",
                principalId,
                data
        );
        
        eventBus.publish(event);
        logger.debug("发布审计日志事件: type={}, toolId={}", eventType, toolId);
    }
    
    private void publishSecurityViolationEvent(String toolId, String principalId, String eventType, RiskAssessment assessment) {
        Map<String, Object> data = new HashMap<>();
        data.put("toolId", toolId);
        data.put("principalId", principalId);
        data.put("eventType", eventType);
        if (assessment != null) {
            data.put("riskLevel", assessment.getRiskLevel().name());
            data.put("requiresApproval", assessment.requiresApproval());
        }
        
        SecurityEvent event = SecurityEvent.createSecurityViolationEvent(
                "ToolSecurityAspect",
                principalId,
                data
        );
        
        eventBus.publish(event);
        logger.debug("发布安全违规事件：type={}, toolId={}", eventType, toolId);
    }
    
    /**
     * 在沙箱中执行工具
     * 
     * @param joinPoint 切面连接点
     * @param toolId 工具 ID
     * @param parameters 参数
     * @param principalId 用户 ID
     * @param assessment 风险评估
     * @return 执行结果
     */
    private Object executeInSandbox(ProceedingJoinPoint joinPoint, String toolId, 
                                    Map<String, Object> parameters, String principalId, 
                                    RiskAssessment assessment) throws Throwable {
        logger.info("在沙箱中执行工具：toolId={}, userId={}", toolId, principalId);
        
        SandboxManager.SandboxExecutor executor = params -> {
            try {
                return joinPoint.proceed();
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        };
        
        SandboxManager.SandboxResult result = sandboxManager.executeInSandbox(
                toolId, parameters, principalId, executor).block();
        
        if (result != null && result.isSuccess()) {
            logger.info("沙箱执行成功：toolId={}, duration={}ms, memory={}MB", 
                    toolId, result.getDuration().toMillis(), result.getMemoryUsed());
            return result.getResult();
        } else {
            logger.error("沙箱执行失败：toolId={}, error={}", toolId, result != null ? result.getError() : "unknown");
            throw new SecurityException("沙箱执行失败：" + (result != null ? result.getError() : "未知错误"));
        }
    }
}
