package com.weiransoft.woagent.business.cybernetics.loop;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Cybernetics 闭环配置
 *
 * 通过 Spring Boot `@ConfigurationProperties` 绑定 `woagent.cybernetics.loop.*` 配置，
 * 控制 Hook 链、反馈环、经验池、Prompt 进化、参数调优的开关和参数。
 *
 * 三种模式语义：
 * <ul>
 *   <li>observe：仅观察不调优（默认）</li>
 *   <li>active：白名单内自动调优</li>
 *   <li>autonomous：全自动调优（需人工审批）</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
@ConfigurationProperties(prefix = "woagent.cybernetics.loop")
public class CyberneticsLoopConfig {

    /** 主开关 */
    private boolean enabled = false;

    /** 运行模式 */
    private String mode = "observe";

    /** 安全等级：strict/standard/relaxed */
    private String safetyTier = "standard";

    /** 验证器白名单 */
    private java.util.List<String> validators = new java.util.ArrayList<>(java.util.List.of(
            "karpathy-validator", "guard-validator", "evaluator-validator"));

    /** 反馈环配置 */
    private FeedbackLoop feedbackLoop = new FeedbackLoop();

    /** 检查点配置 */
    private Checkpoint checkpoint = new Checkpoint();

    /** 经验池配置 */
    private ExperiencePool experiencePool = new ExperiencePool();

    /** Prompt 进化配置 */
    private PromptEvolution promptEvolution = new PromptEvolution();

    /** 参数调优配置 */
    private ParameterTuning parameterTuning = new ParameterTuning();

    /** Hook 启用开关 */
    private Map<String, Boolean> hooks = new HashMap<>();

    public CyberneticsLoopConfig() {
        // 默认 7 个 Hook 全部启用
        // 注意：key 必须与 HookPhase.getCode() 保持一致（下划线分隔）
        // 见 HookPhase：PRE_TASK("pre_task", ...)、PRE_DECISION("pre_decision", ...) 等
        hooks.put("pre_task", true);
        hooks.put("pre_decision", true);
        hooks.put("post_decision", true);
        hooks.put("pre_action", true);
        hooks.put("post_action", true);
        hooks.put("failure", true);
        hooks.put("completion", true);
    }

    /**
     * 判断指定阶段是否启用
     */
    public boolean isPhaseEnabled(HookPhase phase) {
        if (!enabled) {
            return false;
        }
        Boolean flag = hooks.get(phase.getCode());
        return flag == null || flag;
    }

    /**
     * 判断模式是否允许调优（active / autonomous）
     */
    public boolean isTuningAllowed() {
        return "active".equalsIgnoreCase(mode) || "autonomous".equalsIgnoreCase(mode);
    }

    /**
     * 判断是否需要人工审批（仅 autonomous 模式）
     */
    public boolean requiresHumanApproval() {
        return "autonomous".equalsIgnoreCase(mode) && parameterTuning.isRequireHumanApproval();
    }

    // ==================== 嵌套配置类 ====================

    public static class FeedbackLoop {
        private boolean enabled = true;
        private int defaultMaxIterations = 3;
        private double defaultQualityThreshold = 80.0;
        private int consecutiveNoImprovementThreshold = 2;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getDefaultMaxIterations() { return defaultMaxIterations; }
        public void setDefaultMaxIterations(int defaultMaxIterations) { this.defaultMaxIterations = defaultMaxIterations; }
        public double getDefaultQualityThreshold() { return defaultQualityThreshold; }
        public void setDefaultQualityThreshold(double defaultQualityThreshold) { this.defaultQualityThreshold = defaultQualityThreshold; }
        public int getConsecutiveNoImprovementThreshold() { return consecutiveNoImprovementThreshold; }
        public void setConsecutiveNoImprovementThreshold(int consecutiveNoImprovementThreshold) { this.consecutiveNoImprovementThreshold = consecutiveNoImprovementThreshold; }
    }

    public static class Checkpoint {
        private boolean enabled = true;
        private int maxHistory = 100;
        private boolean adaptiveHeartbeat = true;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getMaxHistory() { return maxHistory; }
        public void setMaxHistory(int maxHistory) { this.maxHistory = maxHistory; }
        public boolean isAdaptiveHeartbeat() { return adaptiveHeartbeat; }
        public void setAdaptiveHeartbeat(boolean adaptiveHeartbeat) { this.adaptiveHeartbeat = adaptiveHeartbeat; }
    }

    public static class ExperiencePool {
        private boolean enabled = true;
        private int maxSize = 10000;
        private int retentionDays = 90;
        private double similarityThreshold = 0.7;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getMaxSize() { return maxSize; }
        public void setMaxSize(int maxSize) { this.maxSize = maxSize; }
        public int getRetentionDays() { return retentionDays; }
        public void setRetentionDays(int retentionDays) { this.retentionDays = retentionDays; }
        public double getSimilarityThreshold() { return similarityThreshold; }
        public void setSimilarityThreshold(double similarityThreshold) { this.similarityThreshold = similarityThreshold; }
    }

    public static class PromptEvolution {
        private boolean enabled = false;
        private double abTestTrafficRatio = 0.5;
        private double driftThreshold = 0.7;
        private int maxExemplars = 3;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public double getAbTestTrafficRatio() { return abTestTrafficRatio; }
        public void setAbTestTrafficRatio(double abTestTrafficRatio) { this.abTestTrafficRatio = abTestTrafficRatio; }
        public double getDriftThreshold() { return driftThreshold; }
        public void setDriftThreshold(double driftThreshold) { this.driftThreshold = driftThreshold; }
        public int getMaxExemplars() { return maxExemplars; }
        public void setMaxExemplars(int maxExemplars) { this.maxExemplars = maxExemplars; }
    }

    public static class ParameterTuning {
        private boolean enabled = false;
        private double maxTemperatureDelta = 0.1;
        private int maxTokensDelta = 512;
        private boolean requireHumanApproval = true;
        private java.util.List<String> allowList = new java.util.ArrayList<>();

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public double getMaxTemperatureDelta() { return maxTemperatureDelta; }
        public void setMaxTemperatureDelta(double maxTemperatureDelta) { this.maxTemperatureDelta = maxTemperatureDelta; }
        public int getMaxTokensDelta() { return maxTokensDelta; }
        public void setMaxTokensDelta(int maxTokensDelta) { this.maxTokensDelta = maxTokensDelta; }
        public boolean isRequireHumanApproval() { return requireHumanApproval; }
        public void setRequireHumanApproval(boolean requireHumanApproval) { this.requireHumanApproval = requireHumanApproval; }
        public java.util.List<String> getAllowList() { return allowList; }
        public void setAllowList(java.util.List<String> allowList) { this.allowList = allowList; }
    }

    // ==================== Getter / Setter ====================

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }

    public String getSafetyTier() { return safetyTier; }
    public void setSafetyTier(String safetyTier) { this.safetyTier = safetyTier; }

    public java.util.List<String> getValidators() { return validators; }
    public void setValidators(java.util.List<String> validators) { this.validators = validators; }

    public FeedbackLoop getFeedbackLoop() { return feedbackLoop; }
    public void setFeedbackLoop(FeedbackLoop feedbackLoop) { this.feedbackLoop = feedbackLoop; }

    public Checkpoint getCheckpoint() { return checkpoint; }
    public void setCheckpoint(Checkpoint checkpoint) { this.checkpoint = checkpoint; }

    public ExperiencePool getExperiencePool() { return experiencePool; }
    public void setExperiencePool(ExperiencePool experiencePool) { this.experiencePool = experiencePool; }

    public PromptEvolution getPromptEvolution() { return promptEvolution; }
    public void setPromptEvolution(PromptEvolution promptEvolution) { this.promptEvolution = promptEvolution; }

    public ParameterTuning getParameterTuning() { return parameterTuning; }
    public void setParameterTuning(ParameterTuning parameterTuning) { this.parameterTuning = parameterTuning; }

    public Map<String, Boolean> getHooks() { return hooks; }
    public void setHooks(Map<String, Boolean> hooks) { this.hooks = hooks; }

    @Override
    public String toString() {
        return "CyberneticsLoopConfig{" +
                "enabled=" + enabled +
                ", mode='" + mode + '\'' +
                ", safetyTier='" + safetyTier + '\'' +
                ", validators=" + validators +
                ", feedbackLoop=" + feedbackLoop +
                ", checkpoint=" + checkpoint +
                ", experiencePool=" + experiencePool +
                ", promptEvolution=" + promptEvolution +
                ", parameterTuning=" + parameterTuning +
                ", hooks=" + hooks +
                '}';
    }
}
