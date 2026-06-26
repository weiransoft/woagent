package com.weiransoft.woagent.core.agent.loop.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Agent Loop配置属性
 *
 * 用于配置Agent Loop引擎的各种参数，包括：
 * - 引擎模式（legacy/implicit/mixed）
 * - 安全限制（最大迭代次数、超时时间）
 * - 消息压缩配置
 * - 灰度发布配置
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
@ConfigurationProperties(prefix = "woagent.agent.loop")
public class AgentLoopProperties {

    /**
     * 引擎模式
     * legacy: 使用现有ReActEngine/ToolDrivenAssistant
     * implicit: 使用新的ImplicitAgentLoop
     * mixed: 新旧混合，逐步迁移
     */
    private String engineMode = "mixed";

    /**
     * 最大迭代次数（安全边界）
     * 防止Agent Loop无限循环
     */
    private int maxIterations = 50;

    /**
     * 工具调用超时时间（秒）
     */
    private long toolTimeoutSeconds = 30;

    /**
     * 是否启用消息压缩
     * 当消息历史过长时，自动压缩
     */
    private boolean enableCompression = true;

    /**
     * 压缩阈值（消息数量）
     * 当消息数量超过此值时触发压缩
     */
    private int compressionThreshold = 20;

    /**
     * 最大历史消息数
     */
    private int maxHistorySize = 100;

    /**
     * 灰度发布配置
     */
    private RolloutConfig rollout = new RolloutConfig();

    // ==================== Getters and Setters ====================

    public String getEngineMode() {
        return engineMode;
    }

    public void setEngineMode(String engineMode) {
        this.engineMode = engineMode;
    }

    public int getMaxIterations() {
        return maxIterations;
    }

    public void setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
    }

    public long getToolTimeoutSeconds() {
        return toolTimeoutSeconds;
    }

    public void setToolTimeoutSeconds(long toolTimeoutSeconds) {
        this.toolTimeoutSeconds = toolTimeoutSeconds;
    }

    public boolean isEnableCompression() {
        return enableCompression;
    }

    public void setEnableCompression(boolean enableCompression) {
        this.enableCompression = enableCompression;
    }

    public int getCompressionThreshold() {
        return compressionThreshold;
    }

    public void setCompressionThreshold(int compressionThreshold) {
        this.compressionThreshold = compressionThreshold;
    }

    public int getMaxHistorySize() {
        return maxHistorySize;
    }

    public void setMaxHistorySize(int maxHistorySize) {
        this.maxHistorySize = maxHistorySize;
    }

    public RolloutConfig getRollout() {
        return rollout;
    }

    public void setRollout(RolloutConfig rollout) {
        this.rollout = rollout;
    }

    /**
     * 灰度发布配置
     */
    public static class RolloutConfig {

        /**
         * 隐式模式流量比例（0.0-1.0）
         * 0.1 表示10%的流量使用新模式
         */
        private double implicitPercentage = 0.1;

        /**
         * 灰度用户/会话ID列表
         * 这些会话ID会强制使用新模式
         */
        private List<String> rolloutSessions = new ArrayList<>();

        public double getImplicitPercentage() {
            return implicitPercentage;
        }

        public void setImplicitPercentage(double implicitPercentage) {
            this.implicitPercentage = implicitPercentage;
        }

        public List<String> getRolloutSessions() {
            return rolloutSessions;
        }

        public void setRolloutSessions(List<String> rolloutSessions) {
            this.rolloutSessions = rolloutSessions;
        }
    }
}