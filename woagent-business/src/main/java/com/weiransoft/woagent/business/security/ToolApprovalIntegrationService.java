package com.weiransoft.woagent.business.security;

import com.weiransoft.woagent.business.approval.ApprovalManager;
import com.weiransoft.woagent.core.security.tools.RiskLevel;
import com.weiransoft.woagent.core.security.tools.ToolRiskManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

@Component
public class ToolApprovalIntegrationService {
    
    private static final Logger logger = LoggerFactory.getLogger(ToolApprovalIntegrationService.class);
    
    private final ToolRiskManager toolRiskManager;
    private final ApprovalManager approvalManager;

    /**
     * 构造函数，通过构造器注入依赖
     * @param toolRiskManager 工具风险管理器
     * @param approvalManager 审批管理器
     */
    public ToolApprovalIntegrationService(ToolRiskManager toolRiskManager, 
                                         ApprovalManager approvalManager) {
        this.toolRiskManager = toolRiskManager;
        this.approvalManager = approvalManager;
    }
    
    public Mono<Boolean> requiresApproval(String toolId, Map<String, Object> parameters, String principalId) {
        return toolRiskManager.evaluateRisk(toolId, parameters, principalId)
                .map(assessment -> {
                    boolean needsApproval = assessment.requiresApproval();
                    logger.info("工具审批检查: toolId={}, needsApproval={}", toolId, needsApproval);
                    return needsApproval;
                });
    }
    
    public Mono<String> createToolApprovalRequest(
            String toolId,
            Map<String, Object> parameters,
            String principalId) {
        
        return toolRiskManager.evaluateRisk(toolId, parameters, principalId)
                .map(assessment -> {
                    Map<String, Object> details = new HashMap<>();
                    details.put("toolId", toolId);
                    details.put("parameters", parameters);
                    details.put("riskLevel", assessment.getRiskLevel().name());
                    
                    ApprovalManager.ApprovalRequest request = approvalManager.createApprovalRequest(
                            ApprovalManager.ApprovalCategory.TOOL,
                            ApprovalManager.ApprovalType.EXECUTE,
                            "工具执行审批: " + toolId,
                            "请求执行工具: " + toolId + ", 风险等级: " + assessment.getRiskLevel().getDisplayName(),
                            principalId,
                            ApprovalManager.ApproverRole.USER,
                            toolId,
                            toolId,
                            convertRiskLevel(assessment.getRiskLevel()),
                            details
                    );
                    
                    logger.info("创建工具审批请求成功: approvalId={}, toolId={}", request.getId(), toolId);
                    return request.getId();
                });
    }
    
    public Mono<ApprovalManager.ApprovalStatus> checkApprovalStatus(String approvalId) {
        return Mono.fromCallable(() -> {
            ApprovalManager.ApprovalRequest request = approvalManager.getApprovalRequest(approvalId);
            if (request == null) {
                throw new IllegalArgumentException("审批请求不存在: " + approvalId);
            }
            return request.getStatus();
        });
    }
    
    public Mono<Boolean> waitForApproval(String approvalId, long timeoutMillis) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            while (System.currentTimeMillis() - startTime < timeoutMillis) {
                ApprovalManager.ApprovalRequest request = approvalManager.getApprovalRequest(approvalId);
                if (request == null) {
                    throw new IllegalArgumentException("审批请求不存在: " + approvalId);
                }
                
                if (request.getStatus() == ApprovalManager.ApprovalStatus.APPROVED) {
                    logger.info("审批已通过: approvalId={}", approvalId);
                    return true;
                }
                
                if (request.getStatus() == ApprovalManager.ApprovalStatus.REJECTED) {
                    logger.info("审批已拒绝: approvalId={}", approvalId);
                    return false;
                }
                
                if (request.getStatus() == ApprovalManager.ApprovalStatus.CANCELLED) {
                    logger.info("审批已取消: approvalId={}", approvalId);
                    return false;
                }
                
                if (request.getStatus() == ApprovalManager.ApprovalStatus.EXPIRED) {
                    logger.info("审批已过期: approvalId={}", approvalId);
                    return false;
                }
                
                Thread.sleep(1000);
            }
            
            logger.warn("审批等待超时: approvalId={}", approvalId);
            return false;
        });
    }
    
    private ApprovalManager.RiskLevel convertRiskLevel(RiskLevel riskLevel) {
        switch (riskLevel) {
            case LOW:
                return ApprovalManager.RiskLevel.LOW;
            case MEDIUM:
                return ApprovalManager.RiskLevel.MEDIUM;
            case HIGH:
                return ApprovalManager.RiskLevel.HIGH;
            case CRITICAL:
                return ApprovalManager.RiskLevel.CRITICAL;
            default:
                return ApprovalManager.RiskLevel.MEDIUM;
        }
    }
}
