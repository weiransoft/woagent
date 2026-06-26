package com.weiransoft.woagent.business.swarm.planning;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 工作流约束
 * 定义工作流的约束条件
 */
public class WorkflowConstraints {

    /**
     * 最大执行时间
     */
    private Duration maxDuration;

    /**
     * 截止时间
     */
    private Instant deadline;

    /**
     * 最大并行度
     */
    private int maxParallelism;

    /**
     * 可用的智能体类型
     */
    private List<String> availableAgentTypes;

    /**
     * 资源限制
     */
    private ResourceLimits resourceLimits;

    /**
     * 质量要求
     */
    private QualityRequirements qualityRequirements;

    /**
     * 是否允许动态调整
     */
    private boolean allowDynamicAdjustment;

    /**
     * 优先级
     */
    private int priority;

    public WorkflowConstraints() {
        this.maxDuration = Duration.ofHours(1);
        this.maxParallelism = 5;
        this.allowDynamicAdjustment = true;
        this.priority = 3;
    }

    // Getters and Setters
    public Duration getMaxDuration() { return maxDuration; }
    public void setMaxDuration(Duration maxDuration) { this.maxDuration = maxDuration; }
    public Instant getDeadline() { return deadline; }
    public void setDeadline(Instant deadline) { this.deadline = deadline; }
    public int getMaxParallelism() { return maxParallelism; }
    public void setMaxParallelism(int maxParallelism) { this.maxParallelism = maxParallelism; }
    public List<String> getAvailableAgentTypes() { return availableAgentTypes; }
    public void setAvailableAgentTypes(List<String> availableAgentTypes) { this.availableAgentTypes = availableAgentTypes; }
    public ResourceLimits getResourceLimits() { return resourceLimits; }
    public void setResourceLimits(ResourceLimits resourceLimits) { this.resourceLimits = resourceLimits; }
    public QualityRequirements getQualityRequirements() { return qualityRequirements; }
    public void setQualityRequirements(QualityRequirements qualityRequirements) { this.qualityRequirements = qualityRequirements; }
    public boolean isAllowDynamicAdjustment() { return allowDynamicAdjustment; }
    public void setAllowDynamicAdjustment(boolean allowDynamicAdjustment) { this.allowDynamicAdjustment = allowDynamicAdjustment; }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }

    /**
     * 资源限制类
     */
    public static class ResourceLimits {
        private int maxCpuCores;
        private long maxMemoryMb;
        private long maxStorageMb;

        public int getMaxCpuCores() { return maxCpuCores; }
        public void setMaxCpuCores(int maxCpuCores) { this.maxCpuCores = maxCpuCores; }
        public long getMaxMemoryMb() { return maxMemoryMb; }
        public void setMaxMemoryMb(long maxMemoryMb) { this.maxMemoryMb = maxMemoryMb; }
        public long getMaxStorageMb() { return maxStorageMb; }
        public void setMaxStorageMb(long maxStorageMb) { this.maxStorageMb = maxStorageMb; }
    }

    /**
     * 质量要求类
     */
    public static class QualityRequirements {
        private double minAccuracy;
        private double minCoverage;
        private boolean requireReview;

        public double getMinAccuracy() { return minAccuracy; }
        public void setMinAccuracy(double minAccuracy) { this.minAccuracy = minAccuracy; }
        public double getMinCoverage() { return minCoverage; }
        public void setMinCoverage(double minCoverage) { this.minCoverage = minCoverage; }
        public boolean isRequireReview() { return requireReview; }
        public void setRequireReview(boolean requireReview) { this.requireReview = requireReview; }
    }
}
