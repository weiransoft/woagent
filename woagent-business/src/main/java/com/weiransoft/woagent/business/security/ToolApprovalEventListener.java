package com.weiransoft.woagent.business.security;

import com.weiransoft.woagent.business.approval.ApprovalManager;
import com.weiransoft.woagent.core.event.Event;
import com.weiransoft.woagent.core.event.EventBus;
import com.weiransoft.woagent.core.event.EventListener;
import com.weiransoft.woagent.core.event.SecurityEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;

@Component
public class ToolApprovalEventListener {
    
    private static final Logger logger = LoggerFactory.getLogger(ToolApprovalEventListener.class);
    
    private final EventBus eventBus;
    private final ApprovalManager approvalManager;

    /**
     * 构造函数，通过构造器注入依赖
     * @param eventBus 事件总线
     * @param approvalManager 审批管理器
     */
    public ToolApprovalEventListener(EventBus eventBus, ApprovalManager approvalManager) {
        this.eventBus = eventBus;
        this.approvalManager = approvalManager;
        init();
    }
    
    @PostConstruct
    public void init() {
        EventListener listener = new EventListener(
                "tool-approval-listener",
                "SECURITY_EVENT",
                event -> event instanceof SecurityEvent,
                this::handleToolApprovalRequest
        );
        eventBus.addListener(listener).subscribe(
                result -> logger.info("工具审批事件监听器注册成功: {}", result),
                error -> logger.error("工具审批事件监听器注册失败: {}", error.getMessage())
        );
        logger.info("ToolApprovalEventListener initialized");
    }
    
    private Mono<Boolean> handleToolApprovalRequest(Event event) {
        if (!(event instanceof SecurityEvent)) {
            return Mono.just(false);
        }
        
        SecurityEvent securityEvent = (SecurityEvent) event;
        
        if (!"TOOL_APPROVAL_REQUEST".equals(securityEvent.getType())) {
            return Mono.just(false);
        }
        
        logger.info("收到工具审批请求事件: {}", securityEvent);
        
        Map<String, Object> data = securityEvent.getData();
        if (data == null) {
            logger.warn("审批请求事件数据为空");
            return Mono.just(false);
        }
        
        try {
            String toolId = (String) data.get("toolId");
            String principalId = (String) data.get("principalId");
            String riskLevelStr = (String) data.get("riskLevel");
            @SuppressWarnings("unchecked")
            Map<String, Object> parameters = (Map<String, Object>) data.get("parameters");
            
            logger.info("处理工具审批: toolId={}, principalId={}, riskLevel={}", 
                    toolId, principalId, riskLevelStr);
            
            ApprovalManager.RiskLevel riskLevel = convertRiskLevel(riskLevelStr);
            
            Map<String, Object> details = new HashMap<>();
            details.put("toolId", toolId);
            details.put("parameters", parameters);
            details.put("riskLevel", riskLevelStr);
            
            ApprovalManager.ApprovalRequest request = approvalManager.createApprovalRequest(
                    ApprovalManager.ApprovalCategory.TOOL,
                    ApprovalManager.ApprovalType.EXECUTE,
                    "工具执行审批: " + toolId,
                    "请求执行工具: " + toolId + ", 风险等级: " + riskLevelStr,
                    principalId,
                    ApprovalManager.ApproverRole.USER,
                    toolId,
                    toolId,
                    riskLevel,
                    details
            );
            
            logger.info("创建工具审批请求成功: approvalId={}", request.getId());
            return Mono.just(true);
            
        } catch (Exception e) {
            logger.error("处理工具审批请求失败: {}", e.getMessage(), e);
            return Mono.just(false);
        }
    }
    
    private ApprovalManager.RiskLevel convertRiskLevel(String riskLevelStr) {
        if (riskLevelStr == null) {
            return ApprovalManager.RiskLevel.MEDIUM;
        }
        
        try {
            return ApprovalManager.RiskLevel.valueOf(riskLevelStr);
        } catch (IllegalArgumentException e) {
            logger.warn("未知的风险等级: {}, 使用默认值MEDIUM", riskLevelStr);
            return ApprovalManager.RiskLevel.MEDIUM;
        }
    }
}
