package com.weiransoft.woagent.core.security.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 工具风险管理器
 * 评估工具执行的风险级别
 */
@Component
public class ToolRiskManager {
    
    private static final Logger logger = LoggerFactory.getLogger(ToolRiskManager.class);
    
    private final Map<String, RiskLevel> toolRiskOverrides;
    private final List<String> dangerousCommands;
    
    public ToolRiskManager() {
        this.toolRiskOverrides = new HashMap<>();
        this.dangerousCommands = new ArrayList<>();
        initializeDefaults();
    }
    
    private void initializeDefaults() {
        toolRiskOverrides.put("shell", RiskLevel.HIGH);
        toolRiskOverrides.put("file.write", RiskLevel.MEDIUM);
        toolRiskOverrides.put("file.delete", RiskLevel.MEDIUM);
        toolRiskOverrides.put("network.post", RiskLevel.MEDIUM);
        toolRiskOverrides.put("process.kill", RiskLevel.HIGH);
        toolRiskOverrides.put("system.config", RiskLevel.HIGH);
        
        dangerousCommands.add("rm -rf");
        dangerousCommands.add("mkfs");
        dangerousCommands.add("dd if=");
        dangerousCommands.add(":(){ :|:& };");
        dangerousCommands.add("chmod 777");
        dangerousCommands.add("chown root:root");
    }
    
    public Mono<RiskAssessment> evaluateRisk(
            String toolId,
            Map<String, Object> parameters,
            String principalId) {
        
        return Mono.fromCallable(() -> {
            logger.info("Evaluating risk for tool: {}, principal: {}", toolId, principalId);
            
            RiskLevel riskLevel = determineRiskLevel(toolId, parameters);
            String riskReason = buildRiskReason(toolId, parameters, riskLevel);
            List<String> mitigations = buildMitigations(riskLevel);
            
            RiskAssessment assessment = RiskAssessment.builder()
                .toolId(toolId)
                .riskLevel(riskLevel)
                .riskReason(riskReason)
                .riskMitigations(mitigations)
                .requiresApproval(riskLevel.requiresApproval())
                .requiresBossApproval(riskLevel.requiresBossApproval())
                .addMetadata("principalId", principalId)
                .build();
            
            logger.info("Risk assessment completed for tool: {}, level: {}", toolId, riskLevel);
            return assessment;
        });
    }
    
    private RiskLevel determineRiskLevel(String toolId, Map<String, Object> parameters) {
        if (toolRiskOverrides.containsKey(toolId)) {
            RiskLevel baseLevel = toolRiskOverrides.get(toolId);
            return checkForDangerousParameters(parameters, baseLevel);
        }
        return RiskLevel.LOW;
    }
    
    private RiskLevel checkForDangerousParameters(Map<String, Object> parameters, RiskLevel baseLevel) {
        if (parameters != null && parameters.containsKey("command")) {
            String command = String.valueOf(parameters.get("command"));
            for (String dangerousCmd : dangerousCommands) {
                if (command.contains(dangerousCmd)) {
                    logger.warn("Detected dangerous command: {}", dangerousCmd);
                    return RiskLevel.CRITICAL;
                }
            }
        }
        return baseLevel;
    }
    
    private String buildRiskReason(String toolId, Map<String, Object> parameters, RiskLevel riskLevel) {
        switch (riskLevel) {
            case LOW:
                return "Low risk tool, safe to execute";
            case MEDIUM:
                return "Medium risk tool, user confirmation recommended";
            case HIGH:
                return "High risk tool, approval required";
            case CRITICAL:
                return "Critical risk tool, BOSS approval mandatory";
            default:
                return "Unknown risk level";
        }
    }
    
    private List<String> buildMitigations(RiskLevel riskLevel) {
        List<String> mitigations = new ArrayList<>();
        switch (riskLevel) {
            case MEDIUM:
                mitigations.add("Review parameters before execution");
                break;
            case HIGH:
                mitigations.add("Execute in sandbox environment");
                mitigations.add("Get approval before execution");
                break;
            case CRITICAL:
                mitigations.add("Execute in isolated sandbox");
                mitigations.add("Get BOSS approval");
                mitigations.add("Backup data before execution");
                break;
            default:
                break;
        }
        return mitigations;
    }
    
    public boolean requiresApproval(RiskAssessment assessment) {
        return assessment.getRiskLevel().requiresApproval();
    }
    
    public boolean requiresBossApproval(RiskAssessment assessment) {
        return assessment.getRiskLevel().requiresBossApproval();
    }
    
    public void registerToolRiskOverride(String toolId, RiskLevel riskLevel) {
        toolRiskOverrides.put(toolId, riskLevel);
        logger.info("Registered risk override for tool: {} -> {}", toolId, riskLevel);
    }
    
    public void registerDangerousCommand(String command) {
        dangerousCommands.add(command);
        logger.info("Registered dangerous command: {}", command);
    }
}
