package com.weiransoft.woagent.business.agent.loop;

import com.weiransoft.woagent.core.agent.loop.AgentLoopType;
import com.weiransoft.woagent.core.agent.loop.config.AgentLoopProperties;
import com.weiransoft.woagent.business.assistant.tools.ToolDrivenAssistant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Agent Loop工厂
 *
 * 核心职责：根据配置选择合适的Agent Loop引擎
 *
 * 配置驱动的引擎选择：
 * - legacy: 使用现有ToolDrivenAssistant
 * - implicit: 使用新的ImplicitAgentLoop
 * - mixed: 根据会话ID或流量比例决定
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class AgentLoopFactory {

    private static final Logger log = LoggerFactory.getLogger(AgentLoopFactory.class);

    /**
     * Agent Loop配置属性
     */
    @Autowired
    private AgentLoopProperties properties;

    /**
     * 隐式Agent Loop引擎
     */
    @Autowired
    private ImplicitAgentLoop implicitAgentLoop;

    /**
     * 传统Agent助手（ToolDrivenAssistant）
     */
    @Autowired(required = false)
    private ToolDrivenAssistant legacyAssistant;

    /**
     * 获取合适的Agent Loop引擎
     *
     * @return Agent Loop引擎实例
     */
    public Object getAgentLoop() {
        return getAgentLoop(null);
    }

    /**
     * 根据会话ID获取合适的Agent Loop引擎
     *
     * @param sessionId 会话ID（用于灰度发布判断）
     * @return Agent Loop引擎实例
     */
    public Object getAgentLoop(String sessionId) {
        AgentLoopType type = AgentLoopType.fromValue(properties.getEngineMode());

        log.debug("获取Agent Loop引擎: configuredType={}, sessionId={}", type, sessionId);

        switch (type) {
            case IMPLICIT:
                log.info("使用隐式Agent Loop引擎");
                return implicitAgentLoop;

            case MIXED:
                return selectMixedMode(sessionId);

            case LEGACY:
            default:
                return selectLegacyMode();
        }
    }

    /**
     * 获取隐式Agent Loop引擎
     *
     * @return ImplicitAgentLoop实例
     */
    public ImplicitAgentLoop getImplicitAgentLoop() {
        return implicitAgentLoop;
    }

    /**
     * 获取传统Agent助手
     *
     * @return ToolDrivenAssistant实例
     */
    public ToolDrivenAssistant getLegacyAssistant() {
        return legacyAssistant;
    }

    /**
     * 选择混合模式
     */
    private Object selectMixedMode(String sessionId) {
        if (sessionId != null && shouldUseImplicit(sessionId)) {
            log.info("混合模式: 使用隐式Agent Loop引擎, sessionId={}", sessionId);
            return implicitAgentLoop;
        }

        log.info("混合模式: 使用传统Agent引擎, sessionId={}", sessionId);
        return selectLegacyMode();
    }

    /**
     * 选择传统模式
     */
    private Object selectLegacyMode() {
        if (legacyAssistant != null) {
            log.info("使用传统Agent引擎: ToolDrivenAssistant");
            return legacyAssistant;
        }

        log.warn("传统Agent引擎不可用，降级到隐式Agent Loop引擎");
        return implicitAgentLoop;
    }

    /**
     * 判断是否应该使用隐式模式
     *
     * @param sessionId 会话ID
     * @return 是否使用隐式模式
     */
    private boolean shouldUseImplicit(String sessionId) {
        if (sessionId == null) {
            return false;
        }

        // 检查是否在灰度会话列表中
        if (properties.getRollout() != null &&
            properties.getRollout().getRolloutSessions() != null &&
            properties.getRollout().getRolloutSessions().contains(sessionId)) {
            return true;
        }

        // 根据流量比例决定
        double percentage = properties.getRollout() != null ?
                properties.getRollout().getImplicitPercentage() : 0.1;

        int hash = sessionId.hashCode();
        double bucket = Math.abs(hash % 10000) / 10000.0;

        return bucket < percentage;
    }

    /**
     * 获取当前的引擎类型
     *
     * @return 引擎类型
     */
    public AgentLoopType getCurrentType() {
        return AgentLoopType.fromValue(properties.getEngineMode());
    }

    /**
     * 检查是否使用隐式模式
     *
     * @return 是否使用隐式模式
     */
    public boolean isImplicitMode() {
        return getCurrentType() == AgentLoopType.IMPLICIT ||
               (getCurrentType() == AgentLoopType.MIXED && shouldUseImplicit(null));
    }
}