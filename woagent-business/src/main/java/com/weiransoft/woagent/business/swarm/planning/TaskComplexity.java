package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.Map;

/**
 * 任务复杂度
 * 表示任务的复杂程度
 */
public class TaskComplexity {

    /**
     * 复杂度级别枚举
     */
    public enum ComplexityLevel {
        LOW("低", "简单任务，可直接执行"),
        MEDIUM("中", "中等复杂度，需要分解"),
        HIGH("高", "复杂任务，需要详细规划"),
        VERY_HIGH("极高", "非常复杂，需要多阶段协作");

        private final String displayName;
        private final String description;

        ComplexityLevel(String displayName, String description) {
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

    /**
     * 复杂度级别
     */
    private ComplexityLevel level;

    /**
     * 复杂度分数
     */
    private int score;

    /**
     * 复杂度因素
     */
    private Map<String, Object> factors;

    /**
     * 分析时间
     */
    private Instant analyzedAt;

    public TaskComplexity() {
        this.level = ComplexityLevel.MEDIUM;
        this.factors = new java.util.HashMap<>();
        this.analyzedAt = Instant.now();
    }

    // Getters and Setters
    public ComplexityLevel getLevel() { return level; }
    public void setLevel(ComplexityLevel level) { this.level = level; }
    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
    public Map<String, Object> getFactors() { return factors; }
    public void setFactors(Map<String, Object> factors) { this.factors = factors; }
    public Instant getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(Instant analyzedAt) { this.analyzedAt = analyzedAt; }
}
