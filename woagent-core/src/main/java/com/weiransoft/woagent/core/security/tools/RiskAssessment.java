package com.weiransoft.woagent.core.security.tools;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RiskAssessment {
    
    private final String toolId;
    private final RiskLevel riskLevel;
    private final String riskReason;
    private final List<String> riskMitigations;
    private final boolean requiresApproval;
    private final boolean requiresBossApproval;
    private final Instant assessmentTime;
    private final Map<String, Object> metadata;
    
    private RiskAssessment(Builder builder) {
        this.toolId = builder.toolId;
        this.riskLevel = builder.riskLevel;
        this.riskReason = builder.riskReason;
        this.riskMitigations = builder.riskMitigations;
        this.requiresApproval = builder.requiresApproval;
        this.requiresBossApproval = builder.requiresBossApproval;
        this.assessmentTime = builder.assessmentTime;
        this.metadata = builder.metadata;
    }
    
    public String getToolId() {
        return toolId;
    }
    
    public RiskLevel getRiskLevel() {
        return riskLevel;
    }
    
    public String getRiskReason() {
        return riskReason;
    }
    
    public List<String> getRiskMitigations() {
        return new ArrayList<>(riskMitigations);
    }
    
    public boolean requiresApproval() {
        return requiresApproval;
    }
    
    public boolean requiresBossApproval() {
        return requiresBossApproval;
    }
    
    public Instant getAssessmentTime() {
        return assessmentTime;
    }
    
    public Map<String, Object> getMetadata() {
        return new HashMap<>(metadata);
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private String toolId;
        private RiskLevel riskLevel = RiskLevel.LOW;
        private String riskReason = "";
        private List<String> riskMitigations = new ArrayList<>();
        private boolean requiresApproval = false;
        private boolean requiresBossApproval = false;
        private Instant assessmentTime = Instant.now();
        private Map<String, Object> metadata = new HashMap<>();
        
        public Builder toolId(String toolId) {
            this.toolId = toolId;
            return this;
        }
        
        public Builder riskLevel(RiskLevel riskLevel) {
            this.riskLevel = riskLevel;
            return this;
        }
        
        public Builder riskReason(String riskReason) {
            this.riskReason = riskReason;
            return this;
        }
        
        public Builder riskMitigations(List<String> riskMitigations) {
            this.riskMitigations = new ArrayList<>(riskMitigations);
            return this;
        }
        
        public Builder addRiskMitigation(String mitigation) {
            this.riskMitigations.add(mitigation);
            return this;
        }
        
        public Builder requiresApproval(boolean requiresApproval) {
            this.requiresApproval = requiresApproval;
            return this;
        }
        
        public Builder requiresBossApproval(boolean requiresBossApproval) {
            this.requiresBossApproval = requiresBossApproval;
            return this;
        }
        
        public Builder assessmentTime(Instant assessmentTime) {
            this.assessmentTime = assessmentTime;
            return this;
        }
        
        public Builder metadata(Map<String, Object> metadata) {
            this.metadata = new HashMap<>(metadata);
            return this;
        }
        
        public Builder addMetadata(String key, Object value) {
            this.metadata.put(key, value);
            return this;
        }
        
        public RiskAssessment build() {
            return new RiskAssessment(this);
        }
    }
}
