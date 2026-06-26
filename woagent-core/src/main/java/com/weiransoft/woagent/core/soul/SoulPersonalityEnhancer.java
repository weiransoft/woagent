package com.weiransoft.woagent.core.soul;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Soul 人格增强器
 * 增强 Soul 人格系统与 Agent Loop 的集成
 *
 * 功能特性：
 * - 提供人格驱动的上下文注入
 * - 支持情感状态感知的提示词生成
 * - 支持行为模式激活的状态同步
 *
 * 使用示例：
 * ```java
 * SoulPersonalityEnhancer enhancer = new SoulPersonalityEnhancer();
 * String enhancedPrompt = enhancer.enhancePrompt(soul, basePrompt);
 * Map<String, Object> context = enhancer.getPersonalityContext(soul);
 * ```
 */
@Component
public class SoulPersonalityEnhancer {

    private static final Logger log = LoggerFactory.getLogger(SoulPersonalityEnhancer.class);

    private final Map<String, PersonalityContext> contextCache;

    public SoulPersonalityEnhancer() {
        this.contextCache = new ConcurrentHashMap<>();
    }

    /**
     * 增强提示词
     * 将 Soul 人格特征注入到基础提示词
     *
     * @param soul 灵魂实例
     * @param basePrompt 基础提示词
     * @return 增强后的提示词
     */
    public String enhancePrompt(Soul soul, String basePrompt) {
        if (soul == null) {
            return basePrompt;
        }

        StringBuilder enhanced = new StringBuilder();

        // 添加人格摘要前缀
        String personalitySummary = soul.personalitySummary();
        if (personalitySummary != null && !personalitySummary.isEmpty()) {
            enhanced.append(personalitySummary).append("\n\n");
        }

        // 添加基础提示词
        enhanced.append(basePrompt);

        // 添加情感状态后缀
        String emotionSuffix = generateEmotionSuffix(soul);
        if (!emotionSuffix.isEmpty()) {
            enhanced.append("\n\n").append(emotionSuffix);
        }

        log.debug("提示词增强完成，Soul: {}, 增强长度: {} -> {}",
                soul.getSoulId(), basePrompt.length(), enhanced.length());

        return enhanced.toString();
    }

    /**
     * 获取人格上下文
     * 用于 Agent Loop 感知当前人格状态
     *
     * @param soul 灵魂实例
     * @return 人格上下文映射
     */
    public Map<String, Object> getPersonalityContext(Soul soul) {
        if (soul == null) {
            return Map.of();
        }

        PersonalityContext cached = contextCache.get(soul.getSoulId());
        if (cached != null && !cached.isExpired()) {
            return cached.getContext();
        }

        PersonalityContext context = buildPersonalityContext(soul);
        contextCache.put(soul.getSoulId(), context);

        return context.getContext();
    }

    /**
     * 生成人格驱动的指令
     * 根据当前人格状态生成适合的指令修饰
     *
     * @param soul 灵魂实例
     * @param instruction 原始指令
     * @return 修饰后的指令
     */
    public String generatePersonalityDrivenInstruction(Soul soul, String instruction) {
        if (soul == null) {
            return instruction;
        }

        StringBuilder modified = new StringBuilder(instruction);

        // 根据表达风格添加修饰
        ExpressionStyle style = soul.getExpression();
        if (style != null) {
            double formality = style.getFormality();
            if (formality > 0.7) {
                modified.insert(0, "请以正式的方式 ");
            } else if (formality < 0.3) {
                modified.insert(0, "请以轻松的方式 ");
            } else {
                modified.insert(0, "请以专业且友好的方式 ");
            }

            double detailLevel = style.getDetailLevel();
            if (detailLevel > 0.7) {
                modified.append("，请详细说明");
            } else if (detailLevel < 0.3) {
                modified.append("，请简洁明了");
            }
        }

        return modified.toString();
    }

    /**
     * 检查人格是否需要更新
     * 用于确定是否需要刷新人格上下文
     *
     * @param soul 灵魂实例
     * @return 是否需要更新
     */
    public boolean needsUpdate(Soul soul) {
        if (soul == null) {
            return false;
        }

        PersonalityContext cached = contextCache.get(soul.getSoulId());
        if (cached == null) {
            return true;
        }

        return cached.isExpired();
    }

    /**
     * 清除人格上下文缓存
     *
     * @param soulId 灵魂ID
     */
    public void clearContextCache(String soulId) {
        contextCache.remove(soulId);
        log.debug("清除人格上下文缓存: {}", soulId);
    }

    /**
     * 清除所有人格上下文缓存
     */
    public void clearAllContextCache() {
        contextCache.clear();
        log.info("清除所有人格上下文缓存");
    }

    private String generateEmotionSuffix(Soul soul) {
        StringBuilder suffix = new StringBuilder();

        // 添加当前情感状态
        EmotionalState state = soul.getEmotionalState();
        if (state != null) {
            suffix.append("# 当前状态\n");
            suffix.append("情感基调: ").append(state.getPrimary().getDisplayName());

            double intensity = state.getIntensity();
            if (intensity > 0.7) {
                suffix.append(" (强烈)");
            } else if (intensity > 0.4) {
                suffix.append(" (中等)");
            } else {
                suffix.append(" (微弱)");
            }
        }

        return suffix.toString();
    }

    private PersonalityContext buildPersonalityContext(Soul soul) {
        Map<String, Object> context = new ConcurrentHashMap<>();

        context.put("soulId", soul.getSoulId());
        context.put("personalitySummary", soul.personalitySummary());

        EmotionalState emotionalState = soul.getEmotionalState();
        if (emotionalState != null) {
            context.put("emotion", Map.of(
                    "primary", emotionalState.getPrimary().name(),
                    "intensity", emotionalState.getIntensity(),
                    "volatility", emotionalState.getVolatility()
            ));
        }

        ExpressionStyle expressionStyle = soul.getExpression();
        if (expressionStyle != null) {
            context.put("expression", Map.of(
                    "formality", expressionStyle.getFormality(),
                    "detailLevel", expressionStyle.getDetailLevel(),
                    "communicationStyle", expressionStyle.getCommunicationStyle().name()
            ));
        }

        return new PersonalityContext(context);
    }

    /**
     * 人格上下文封装
     */
    private static class PersonalityContext {
        private final Map<String, Object> context;
        private final long timestamp;

        PersonalityContext(Map<String, Object> context) {
            this.context = context;
            this.timestamp = System.currentTimeMillis();
        }

        Map<String, Object> getContext() {
            return context;
        }

        boolean isExpired() {
            return System.currentTimeMillis() - timestamp > 60000; // 1分钟过期
        }
    }
}