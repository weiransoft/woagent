package com.weiransoft.woagent.business.cybernetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 控制论模块配置
 *
 * 提供守护服务、评估服务和反馈控制环的可配置参数，
 * 通过 Spring Boot 配置属性绑定机制加载配置。
 *
 * 配置前缀：woagent.cybernetics
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
@Component
@ConfigurationProperties(prefix = "woagent.cybernetics")
public class CyberneticsConfig {

    /** 最大内容长度，默认100000 */
    private int maxContentLength = 100000;

    /** 超时阈值（毫秒），默认300000ms（5分钟） */
    private long timeoutThresholdMs = 300000;

    /** 重复超时触发阈值，默认3 */
    private int repeatedTimeoutThreshold = 3;

    /** 错误集中触发阈值，默认0.3（30%） */
    private double errorConcentrationThreshold = 0.3;

    /** 内存泄漏触发阈值，默认0.1（10%） */
    private double memoryLeakThreshold = 0.1;

    /** 是否启用守护服务 */
    private boolean guardEnabled = true;

    /** 是否启用评估服务 */
    private boolean evaluatorEnabled = true;

    /** 是否启用反馈控制环 */
    private boolean feedbackLoopEnabled = true;

    /** 反馈控制环默认最大迭代次数 */
    private int defaultMaxIterations = 3;

    /** 反馈控制环默认最大执行时间（分钟） */
    private int defaultMaxTimeMinutes = 30;

    /** 反馈控制环默认质量阈值（0-100） */
    private double defaultQualityThreshold = 80.0;

    /** 连续无改进退出阈值 */
    private int consecutiveNoImprovementThreshold = 2;

    /** 案例库最大容量 */
    private int maxCaseLibrarySize = 1000;

    /** 心跳上报基础间隔（秒） */
    private int heartbeatBaseIntervalSeconds = 60;

    // ==================== Getters and Setters ====================

    public int getMaxContentLength() {
        return maxContentLength;
    }

    public void setMaxContentLength(int maxContentLength) {
        this.maxContentLength = maxContentLength;
    }

    public long getTimeoutThresholdMs() {
        return timeoutThresholdMs;
    }

    public void setTimeoutThresholdMs(long timeoutThresholdMs) {
        this.timeoutThresholdMs = timeoutThresholdMs;
    }

    public int getRepeatedTimeoutThreshold() {
        return repeatedTimeoutThreshold;
    }

    public void setRepeatedTimeoutThreshold(int repeatedTimeoutThreshold) {
        this.repeatedTimeoutThreshold = repeatedTimeoutThreshold;
    }

    public double getErrorConcentrationThreshold() {
        return errorConcentrationThreshold;
    }

    public void setErrorConcentrationThreshold(double errorConcentrationThreshold) {
        this.errorConcentrationThreshold = errorConcentrationThreshold;
    }

    public double getMemoryLeakThreshold() {
        return memoryLeakThreshold;
    }

    public void setMemoryLeakThreshold(double memoryLeakThreshold) {
        this.memoryLeakThreshold = memoryLeakThreshold;
    }

    public boolean isGuardEnabled() {
        return guardEnabled;
    }

    public void setGuardEnabled(boolean guardEnabled) {
        this.guardEnabled = guardEnabled;
    }

    public boolean isEvaluatorEnabled() {
        return evaluatorEnabled;
    }

    public void setEvaluatorEnabled(boolean evaluatorEnabled) {
        this.evaluatorEnabled = evaluatorEnabled;
    }

    public boolean isFeedbackLoopEnabled() {
        return feedbackLoopEnabled;
    }

    public void setFeedbackLoopEnabled(boolean feedbackLoopEnabled) {
        this.feedbackLoopEnabled = feedbackLoopEnabled;
    }

    public int getDefaultMaxIterations() {
        return defaultMaxIterations;
    }

    public void setDefaultMaxIterations(int defaultMaxIterations) {
        this.defaultMaxIterations = defaultMaxIterations;
    }

    public int getDefaultMaxTimeMinutes() {
        return defaultMaxTimeMinutes;
    }

    public void setDefaultMaxTimeMinutes(int defaultMaxTimeMinutes) {
        this.defaultMaxTimeMinutes = defaultMaxTimeMinutes;
    }

    public double getDefaultQualityThreshold() {
        return defaultQualityThreshold;
    }

    public void setDefaultQualityThreshold(double defaultQualityThreshold) {
        this.defaultQualityThreshold = defaultQualityThreshold;
    }

    public int getConsecutiveNoImprovementThreshold() {
        return consecutiveNoImprovementThreshold;
    }

    public void setConsecutiveNoImprovementThreshold(int consecutiveNoImprovementThreshold) {
        this.consecutiveNoImprovementThreshold = consecutiveNoImprovementThreshold;
    }

    public int getMaxCaseLibrarySize() {
        return maxCaseLibrarySize;
    }

    public void setMaxCaseLibrarySize(int maxCaseLibrarySize) {
        this.maxCaseLibrarySize = maxCaseLibrarySize;
    }

    public int getHeartbeatBaseIntervalSeconds() {
        return heartbeatBaseIntervalSeconds;
    }

    public void setHeartbeatBaseIntervalSeconds(int heartbeatBaseIntervalSeconds) {
        this.heartbeatBaseIntervalSeconds = heartbeatBaseIntervalSeconds;
    }

    @Override
    public String toString() {
        return "CyberneticsConfig{" +
                "maxContentLength=" + maxContentLength +
                ", timeoutThresholdMs=" + timeoutThresholdMs +
                ", feedbackLoopEnabled=" + feedbackLoopEnabled +
                ", defaultMaxIterations=" + defaultMaxIterations +
                ", defaultQualityThreshold=" + defaultQualityThreshold +
                ", heartbeatBaseIntervalSeconds=" + heartbeatBaseIntervalSeconds +
                '}';
    }
}
