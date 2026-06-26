package com.weiransoft.woagent.business.longtask.config;

import com.weiransoft.woagent.core.soul.Soul;
import com.weiransoft.woagent.core.soul.SoulEngine;
import com.weiransoft.woagent.core.soul.EmotionalState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 长程任务人格配置
 *
 * 核心功能：
 * 1. 根据任务类型获取适配的情感基调配置
 * 2. 在任务规划、执行、完成阶段调整Soul情感状态
 * 3. 支持任务类型到情感基调的映射
 *
 * 架构改进（根据架构评审报告）：
 * - 具体化Soul集成，为不同任务类型提供不同的情感配置
 *
 * @author 架构评审改进
 * @version 1.0.0
 * @since 2026-03-30
 */
@Component
public class LongTaskSoulConfig {

    private static final Logger logger = LoggerFactory.getLogger(LongTaskSoulConfig.class);

    /** Soul引擎 */
    private final SoulEngine soulEngine;

    /**
     * 任务类型枚举
     */
    public enum TaskType {
        /** 架构设计类任务 */
        ARCHITECTURE,
        /** 开发实现类任务 */
        DEVELOPMENT,
        /** 测试验证类任务 */
        TESTING,
        /** 需求分析类任务 */
        REQUIREMENT,
        /** 代码审查类任务 */
        CODE_REVIEW,
        /** 性能优化类任务 */
        OPTIMIZATION,
        /** 通用任务 */
        GENERAL
    }

    /**
     * 长程任务Soul配置
     */
    public static class SoulConfig {
        /** 情感基调 */
        private EmotionalState.EmotionalTone emotionalTone;
        /** 详细配置 */
        private Map<String, Object> config;

        public SoulConfig() {
        }

        public SoulConfig(EmotionalState.EmotionalTone emotionalTone) {
            this.emotionalTone = emotionalTone;
        }

        public EmotionalState.EmotionalTone getEmotionalTone() {
            return emotionalTone;
        }

        public void setEmotionalTone(EmotionalState.EmotionalTone emotionalTone) {
            this.emotionalTone = emotionalTone;
        }

        public Map<String, Object> getConfig() {
            return config;
        }

        public void setConfig(Map<String, Object> config) {
            this.config = config;
        }

        public static Builder builder() {
            return new Builder();
        }

        public static class Builder {
            private EmotionalState.EmotionalTone emotionalTone;
            private Map<String, Object> config = new HashMap<>();

            public Builder emotionalTone(EmotionalState.EmotionalTone emotionalTone) {
                this.emotionalTone = emotionalTone;
                return this;
            }

            public Builder config(String key, Object value) {
                this.config.put(key, value);
                return this;
            }

            public SoulConfig build() {
                SoulConfig soulConfig = new SoulConfig(emotionalTone);
                soulConfig.setConfig(config);
                return soulConfig;
            }
        }
    }

    /**
     * 构造函数
     * SoulEngine 可选，测试时可以传入 null
     *
     * @param soulEngine Soul引擎（可选）
     */
    @Autowired(required = false)
    public LongTaskSoulConfig(SoulEngine soulEngine) {
        this.soulEngine = soulEngine;
    }

    /**
     * 根据任务类型获取适配的情感配置
     *
     * @param taskType 任务类型
     * @return Soul配置
     */
    public SoulConfig getSoulConfigForTaskType(TaskType taskType) {
        switch (taskType) {
            case ARCHITECTURE:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.THOUGHTFUL)
                        .config("analysis_depth", "comprehensive")
                        .config("risk_awareness", "high")
                        .build();

            case DEVELOPMENT:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.FRIENDLY)
                        .config("code_style", "clean")
                        .config("documentation_level", "detailed")
                        .build();

            case TESTING:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.SERIOUS)
                        .config("thoroughness", "high")
                        .config("edge_case_focus", true)
                        .build();

            case REQUIREMENT:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.EMPATHETIC)
                        .config("user_focus", true)
                        .config("clarity_level", "high")
                        .build();

            case CODE_REVIEW:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.THOUGHTFUL)
                        .config("critique_depth", "detailed")
                        .config("suggestion_level", "constructive")
                        .build();

            case OPTIMIZATION:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.THOUGHTFUL)
                        .config("performance_focus", true)
                        .config("benchmarking", true)
                        .build();

            case GENERAL:
            default:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.NEUTRAL)
                        .build();
        }
    }

    /**
     * 根据任务描述自动识别任务类型
     *
     * @param taskDescription 任务描述
     * @return 识别的任务类型
     */
    public TaskType identifyTaskType(String taskDescription) {
        if (taskDescription == null || taskDescription.isEmpty()) {
            return TaskType.GENERAL;
        }

        String desc = taskDescription.toLowerCase();

        if (containsAny(desc, "架构", "架构设计", "system design", "architecture")) {
            return TaskType.ARCHITECTURE;
        }
        if (containsAny(desc, "开发", "实现", "implement", "开发功能")) {
            return TaskType.DEVELOPMENT;
        }
        if (containsAny(desc, "测试", "test", "验证", "测试用例")) {
            return TaskType.TESTING;
        }
        if (containsAny(desc, "需求", "requirement", "需求分析", "用户故事")) {
            return TaskType.REQUIREMENT;
        }
        if (containsAny(desc, "审查", "review", "代码审查", "评审")) {
            return TaskType.CODE_REVIEW;
        }
        if (containsAny(desc, "优化", "optimization", "性能", "performance")) {
            return TaskType.OPTIMIZATION;
        }

        return TaskType.GENERAL;
    }

    /**
     * 检查字符串是否包含任意一个关键词
     */
    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 为长程任务准备Soul配置
     *
     * @param taskId 任务ID
     * @param taskDescription 任务描述
     * @return Soul配置
     */
    public SoulConfig prepareSoulConfigForTask(String taskId, String taskDescription) {
        TaskType taskType = identifyTaskType(taskDescription);
        SoulConfig config = getSoulConfigForTaskType(taskType);

        logger.info("为长程任务准备Soul配置: taskId={}, taskType={}, emotionalTone={}",
                taskId, taskType, config.getEmotionalTone());

        return config;
    }

    /**
     * 根据任务上下文自动调整Soul情感状态
     *
     * @param soul Soul实例
     * @param taskDescription 任务描述
     */
    public void adaptSoulForTask(Soul soul, String taskDescription) {
        if (soulEngine == null || soul == null) {
            logger.warn("SoulEngine或Soul未初始化，无法调整情感");
            return;
        }

        try {
            TaskType taskType = identifyTaskType(taskDescription);
            SoulConfig config = getSoulConfigForTaskType(taskType);

            String context = buildContextFromConfig(taskDescription, config);
            soulEngine.adaptEmotionToContext(context, soul);

            logger.info("成功根据任务类型调整Soul情感: taskType={}, emotionalTone={}",
                    taskType, config.getEmotionalTone());
        } catch (Exception e) {
            logger.error("调整Soul情感失败", e);
        }
    }

    /**
     * 根据配置构建上下文字符串
     */
    private String buildContextFromConfig(String taskDescription, SoulConfig config) {
        StringBuilder context = new StringBuilder(taskDescription);

        if (config.getEmotionalTone() != null) {
            context.append(" ").append(config.getEmotionalTone().getDisplayName());
        }

        if (config.getConfig() != null) {
            for (Map.Entry<String, Object> entry : config.getConfig().entrySet()) {
                context.append(" ").append(entry.getKey()).append(" ").append(entry.getValue());
            }
        }

        return context.toString();
    }

    /**
     * 获取可用的预设列表
     *
     * @return 预设名称列表
     */
    public List<String> getAvailablePresets() {
        if (soulEngine == null) {
            return List.of();
        }
        return soulEngine.getAvailablePresets();
    }

    /**
     * 从预设创建Soul
     *
     * @param presetName 预设名称
     * @return 创建的Soul实例
     */
    public Soul createSoulFromPreset(String presetName) {
        if (soulEngine == null) {
            logger.warn("SoulEngine未初始化，无法创建Soul");
            return null;
        }
        return soulEngine.createSoulFromPreset(presetName);
    }
}
