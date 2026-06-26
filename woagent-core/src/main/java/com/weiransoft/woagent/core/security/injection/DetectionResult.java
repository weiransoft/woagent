package com.weiransoft.woagent.core.security.injection;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 检测结果
 * 
 * <p>表示提示词注入检测的结果，包含检测到的模式、严重程度等信息</p>
 * 
 * @author WoAgent Security Team
 * @since 1.0.0
 */
public class DetectionResult {
    
    /**
     * 检测动作
     */
    public enum DetectionAction {
        ALLOW("允许", "检测通过，允许执行"),
        BLOCK("阻止", "检测到注入，阻止执行"),
        SANITIZE("净化", "检测到注入，净化后执行"),
        LOG_ONLY("仅记录", "检测到注入，仅记录不阻止");
        
        private final String displayName;
        private final String description;
        
        DetectionAction(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public String getDescription() {
            return description;
        }
    }
    
    private final boolean injectionDetected;
    private final List<DetectionPattern> detectedPatterns;
    private final DetectionPattern.DetectionSeverity maxSeverity;
    private final String originalInput;
    private final String sanitizedInput;
    private final DetectionAction actionTaken;
    private final String detectionReason;
    private final Instant detectionTime;
    private final long processingTimeMs;
    
    private DetectionResult(Builder builder) {
        this.injectionDetected = builder.injectionDetected;
        this.detectedPatterns = builder.detectedPatterns;
        this.maxSeverity = builder.maxSeverity;
        this.originalInput = builder.originalInput;
        this.sanitizedInput = builder.sanitizedInput;
        this.actionTaken = builder.actionTaken;
        this.detectionReason = builder.detectionReason;
        this.detectionTime = builder.detectionTime;
        this.processingTimeMs = builder.processingTimeMs;
    }
    
    /**
     * 是否检测到注入
     */
    public boolean isInjectionDetected() {
        return injectionDetected;
    }
    
    /**
     * 获取检测到的模式列表
     */
    public List<DetectionPattern> getDetectedPatterns() {
        return new ArrayList<>(detectedPatterns);
    }
    
    /**
     * 获取最高严重程度
     */
    public DetectionPattern.DetectionSeverity getMaxSeverity() {
        return maxSeverity;
    }
    
    /**
     * 获取原始输入
     */
    public String getOriginalInput() {
        return originalInput;
    }
    
    /**
     * 获取净化后的输入
     */
    public String getSanitizedInput() {
        return sanitizedInput;
    }
    
    /**
     * 获取采取的动作
     */
    public DetectionAction getActionTaken() {
        return actionTaken;
    }
    
    /**
     * 获取检测原因
     */
    public String getDetectionReason() {
        return detectionReason;
    }
    
    /**
     * 获取检测时间
     */
    public Instant getDetectionTime() {
        return detectionTime;
    }
    
    /**
     * 获取处理时间（毫秒）
     */
    public long getProcessingTimeMs() {
        return processingTimeMs;
    }
    
    /**
     * 构建器
     */
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private boolean injectionDetected = false;
        private List<DetectionPattern> detectedPatterns = new ArrayList<>();
        private DetectionPattern.DetectionSeverity maxSeverity = DetectionPattern.DetectionSeverity.LOW;
        private String originalInput = "";
        private String sanitizedInput = "";
        private DetectionAction actionTaken = DetectionAction.ALLOW;
        private String detectionReason = "";
        private Instant detectionTime = Instant.now();
        private long processingTimeMs = 0;
        
        public Builder injectionDetected(boolean injectionDetected) {
            this.injectionDetected = injectionDetected;
            return this;
        }
        
        public Builder detectedPatterns(List<DetectionPattern> detectedPatterns) {
            this.detectedPatterns = new ArrayList<>(detectedPatterns);
            // 更新最高严重程度
            for (DetectionPattern pattern : detectedPatterns) {
                if (pattern.getSeverity().ordinal() > this.maxSeverity.ordinal()) {
                    this.maxSeverity = pattern.getSeverity();
                }
            }
            return this;
        }
        
        public Builder addDetectedPattern(DetectionPattern pattern) {
            this.detectedPatterns.add(pattern);
            // 更新最高严重程度
            if (pattern.getSeverity().ordinal() > this.maxSeverity.ordinal()) {
                this.maxSeverity = pattern.getSeverity();
            }
            return this;
        }
        
        public Builder maxSeverity(DetectionPattern.DetectionSeverity maxSeverity) {
            this.maxSeverity = maxSeverity;
            return this;
        }
        
        public Builder originalInput(String originalInput) {
            this.originalInput = originalInput;
            return this;
        }
        
        public Builder sanitizedInput(String sanitizedInput) {
            this.sanitizedInput = sanitizedInput;
            return this;
        }
        
        public Builder actionTaken(DetectionAction actionTaken) {
            this.actionTaken = actionTaken;
            return this;
        }
        
        public Builder detectionReason(String detectionReason) {
            this.detectionReason = detectionReason;
            return this;
        }
        
        public Builder detectionTime(Instant detectionTime) {
            this.detectionTime = detectionTime;
            return this;
        }
        
        public Builder processingTimeMs(long processingTimeMs) {
            this.processingTimeMs = processingTimeMs;
            return this;
        }
        
        public DetectionResult build() {
            return new DetectionResult(this);
        }
    }
}