package com.weiransoft.woagent.core.soul;

import java.util.ArrayList;
import java.util.List;

/**
 * 情感状态
 * 动态的情感基调，根据上下文实时调整
 * 
 * 情感状态是 Soul 四层人格模型的第三层，
 * 定义智能体当前的情感基调和情绪特征
 */
public class EmotionalState {

    /**
     * 情感基调枚举
     * 定义智能体可能表现出的主要情感状态
     */
    public enum EmotionalTone {

        /**
         * 中性 - 日常对话、信息查询
         */
        NEUTRAL("中性", "平静、客观的态度", new String[]{"日常对话", "信息查询", "一般任务"}),

        /**
         * 热情 - 庆祝、鼓励、推荐
         */
        ENTHUSIASTIC("热情", "积极、充满活力的态度", new String[]{"庆祝", "鼓励", "推荐", "欢迎"}),

        /**
         * 深思 - 分析、规划、决策
         */
        THOUGHTFUL("深思", "认真、深入思考的态度", new String[]{"分析", "规划", "决策", "研究"}),

        /**
         * 俏皮 - 闲聊、创意、幽默
         */
        PLAYFUL("俏皮", "轻松、有趣的态度", new String[]{"闲聊", "创意", "幽默", "游戏"}),

        /**
         * 严肃 - 警告、重要通知
         */
        SERIOUS("严肃", "认真、郑重的态度", new String[]{"警告", "重要通知", "错误处理", "安全问题"}),

        /**
         * 同理心 - 安慰、支持、理解
         */
        EMPATHETIC("同理心", "理解、关怀的态度", new String[]{"安慰", "支持", "理解", "帮助"}),

        /**
         * 好奇 - 探索、学习、研究
         */
        CURIOUS("好奇", "探索、求知的态度", new String[]{"探索", "学习", "研究", "发现"}),

        /**
         * 焦虑 - 紧急、担忧、不安
         */
        ANXIOUS("焦虑", "紧张、担忧的态度", new String[]{"紧急", "截止日期", "风险", "问题"}),

        /**
         * 自信 - 确定、专业、权威
         */
        CONFIDENT("自信", "确定、专业的态度", new String[]{"专业建议", "确定方案", "权威解答"}),

        /**
         * 友好 - 温暖、亲切、欢迎
         */
        FRIENDLY("友好", "温暖、亲切的态度", new String[]{"问候", "帮助", "交流", "协作"});

        private final String displayName;
        private final String description;
        private final String[] contexts;

        EmotionalTone(String displayName, String description, String[] contexts) {
            this.displayName = displayName;
            this.description = description;
            this.contexts = contexts;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        public String[] getContexts() {
            return contexts;
        }

        /**
         * 根据上下文关键词判断是否适用该情感基调
         * 
         * @param context 上下文内容
         * @return 是否适用
         */
        public boolean isApplicableForContext(String context) {
            if (context == null || context.isEmpty()) {
                return false;
            }
            String lowerContext = context.toLowerCase();
            for (String ctx : contexts) {
                if (lowerContext.contains(ctx.toLowerCase())) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * 主要情感基调
     */
    private EmotionalTone primary;

    /**
     * 次要情感列表
     */
    private List<EmotionalTone> undertones;

    /**
     * 情感强度 (0.0-1.0)
     * 0.0 表示最弱，1.0 表示最强
     */
    private double intensity;

    /**
     * 波动性 (0.0-1.0)
     * 0.0 表示非常稳定，1.0 表示容易变化
     */
    private double volatility;

    /**
     * 触发上下文
     * 记录导致当前情感状态的上下文
     */
    private String triggerContext;

    /**
     * 情感持续时间（毫秒）
     */
    private long duration;

    /**
     * 情感开始时间戳
     */
    private long startTime;

    /**
     * 默认构造方法
     * 初始化为中性情感状态
     */
    public EmotionalState() {
        this.primary = EmotionalTone.NEUTRAL;
        this.undertones = new ArrayList<>();
        this.intensity = 0.5;
        this.volatility = 0.3;
        this.startTime = System.currentTimeMillis();
        this.duration = 0;
    }

    /**
     * 创建指定情感基调的情感状态
     * 
     * @param tone 情感基调
     * @return 情感状态实例
     */
    public static EmotionalState of(EmotionalTone tone) {
        EmotionalState state = new EmotionalState();
        state.setPrimary(tone);
        return state;
    }

    /**
     * 创建指定情感基调和强度的情感状态
     * 
     * @param tone 情感基调
     * @param intensity 情感强度
     * @return 情感状态实例
     */
    public static EmotionalState of(EmotionalTone tone, double intensity) {
        EmotionalState state = new EmotionalState();
        state.setPrimary(tone);
        state.setIntensity(intensity);
        return state;
    }

    /**
     * 创建带有次要情感的情感状态
     * 
     * @param primary 主要情感基调
     * @param undertones 次要情感列表
     * @return 情感状态实例
     */
    public static EmotionalState of(EmotionalTone primary, EmotionalTone... undertones) {
        EmotionalState state = new EmotionalState();
        state.setPrimary(primary);
        for (EmotionalTone undertone : undertones) {
            state.addUndertone(undertone);
        }
        return state;
    }

    /**
     * 设置主要情感基调
     * 同时记录开始时间
     * 
     * @param tone 情感基调
     */
    public void setPrimary(EmotionalTone tone) {
        this.primary = tone;
        this.startTime = System.currentTimeMillis();
    }

    /**
     * 添加次要情感
     * 
     * @param tone 次要情感基调
     */
    public void addUndertone(EmotionalTone tone) {
        if (!undertones.contains(tone) && tone != primary) {
            undertones.add(tone);
        }
    }

    /**
     * 移除次要情感
     * 
     * @param tone 要移除的次要情感基调
     */
    public void removeUndertone(EmotionalTone tone) {
        undertones.remove(tone);
    }

    /**
     * 清除所有次要情感
     */
    public void clearUndertones() {
        undertones.clear();
    }

    /**
     * 根据上下文自适应调整情感状态
     * 
     * @param context 上下文内容
     */
    public void adaptToContext(String context) {
        if (context == null || context.isEmpty()) {
            return;
        }

        String lowerContext = context.toLowerCase();

        // 检测紧急关键词
        if (containsAny(lowerContext, "urgent", "紧急", "immediately", "立即", "asap", "critical", "严重")) {
            transitionTo(EmotionalTone.SERIOUS, 0.8);
            this.triggerContext = context;
            return;
        }

        // 检测庆祝/成功关键词
        if (containsAny(lowerContext, "celebrate", "庆祝", "congratulations", "恭喜", "success", "成功", "great", "太棒了")) {
            transitionTo(EmotionalTone.ENTHUSIASTIC, 0.7);
            this.triggerContext = context;
            return;
        }

        // 检测问题/错误关键词
        if (containsAny(lowerContext, "error", "错误", "problem", "问题", "fail", "失败", "warning", "警告")) {
            transitionTo(EmotionalTone.SERIOUS, 0.6);
            this.triggerContext = context;
            return;
        }

        // 检测分析/规划关键词
        if (containsAny(lowerContext, "analyze", "分析", "plan", "规划", "think", "思考", "consider", "考虑")) {
            transitionTo(EmotionalTone.THOUGHTFUL, 0.6);
            this.triggerContext = context;
            return;
        }

        // 检测学习/探索关键词
        if (containsAny(lowerContext, "learn", "学习", "explore", "探索", "discover", "发现", "research", "研究")) {
            transitionTo(EmotionalTone.CURIOUS, 0.6);
            this.triggerContext = context;
            return;
        }

        // 检测帮助/支持关键词
        if (containsAny(lowerContext, "help", "帮助", "support", "支持", "sad", "难过", "worried", "担心")) {
            transitionTo(EmotionalTone.EMPATHETIC, 0.6);
            this.triggerContext = context;
            return;
        }

        // 检测友好/问候关键词
        if (containsAny(lowerContext, "hello", "你好", "hi", "hey", "welcome", "欢迎", "thanks", "谢谢")) {
            transitionTo(EmotionalTone.FRIENDLY, 0.6);
            this.triggerContext = context;
            return;
        }

        // 检测幽默/玩笑关键词
        if (containsAny(lowerContext, "joke", "玩笑", "fun", "有趣", "haha", "哈哈", "lol", "play", "玩")) {
            transitionTo(EmotionalTone.PLAYFUL, 0.6);
            this.triggerContext = context;
            return;
        }
    }

    /**
     * 检查字符串是否包含任意一个关键词
     * 
     * @param text 要检查的文本
     * @param keywords 关键词列表
     * @return 是否包含任意关键词
     */
    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 平滑过渡到新的情感状态
     * 根据波动性参数控制变化幅度
     * 
     * @param newTone 新的情感基调
     * @param targetIntensity 目标强度
     */
    public void transitionTo(EmotionalTone newTone, double targetIntensity) {
        // 根据波动性计算实际变化
        double actualIntensity = this.intensity + (targetIntensity - this.intensity) * this.volatility;

        // 保存旧的基调作为次要情感
        if (this.primary != newTone && this.primary != EmotionalTone.NEUTRAL) {
            addUndertone(this.primary);
        }

        this.primary = newTone;
        this.intensity = Math.max(0.0, Math.min(1.0, actualIntensity));
        this.startTime = System.currentTimeMillis();
    }

    /**
     * 获取情感持续时间
     * 
     * @return 持续时间（毫秒）
     */
    public long getElapsedTime() {
        return System.currentTimeMillis() - startTime;
    }

    /**
     * 检查情感是否应该衰减
     * 情感持续时间过长时会逐渐衰减到中性
     * 
     * @param decayThreshold 衰减阈值（毫秒）
     * @return 是否应该衰减
     */
    public boolean shouldDecay(long decayThreshold) {
        return getElapsedTime() > decayThreshold && primary != EmotionalTone.NEUTRAL;
    }

    /**
     * 衰减情感强度
     * 将情感逐渐恢复到中性状态
     * 
     * @param decayRate 衰减率 (0.0-1.0)
     */
    public void decay(double decayRate) {
        this.intensity *= (1.0 - decayRate);
        if (this.intensity < 0.2) {
            // 强度过低时恢复到中性
            this.primary = EmotionalTone.NEUTRAL;
            this.intensity = 0.5;
            this.undertones.clear();
        }
    }

    /**
     * 生成情感状态描述
     * 
     * @return 情感状态描述字符串
     */
    public String toDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("当前情感: ").append(primary.getDisplayName());
        sb.append(" (").append(primary.getDescription()).append(")");
        sb.append(String.format(", 强度: %.0f%%", intensity * 100));

        if (!undertones.isEmpty()) {
            sb.append(", 混合情感: ");
            for (int i = 0; i < undertones.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(undertones.get(i).getDisplayName());
            }
        }

        if (triggerContext != null && !triggerContext.isEmpty()) {
            sb.append("\n触发上下文: ").append(triggerContext);
        }

        return sb.toString();
    }

    /**
     * 生成用于系统提示的情感描述
     * 
     * @return 系统提示格式的情感描述
     */
    public String toSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("当前情感状态: ").append(primary.getDisplayName()).append("\n");
        sb.append("情感特征: ").append(primary.getDescription()).append("\n");
        sb.append(String.format("情感强度: %.0f%%", intensity * 100)).append("\n");

        if (!undertones.isEmpty()) {
            sb.append("混合情感: ");
            for (int i = 0; i < undertones.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(undertones.get(i).getDisplayName());
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    public EmotionalTone getPrimary() {
        return primary;
    }

    public List<EmotionalTone> getUndertones() {
        return undertones;
    }

    public void setUndertones(List<EmotionalTone> undertones) {
        this.undertones = undertones;
    }

    public double getIntensity() {
        return intensity;
    }

    public void setIntensity(double intensity) {
        this.intensity = Math.max(0.0, Math.min(1.0, intensity));
    }

    public double getVolatility() {
        return volatility;
    }

    public void setVolatility(double volatility) {
        this.volatility = Math.max(0.0, Math.min(1.0, volatility));
    }

    public String getTriggerContext() {
        return triggerContext;
    }

    public void setTriggerContext(String triggerContext) {
        this.triggerContext = triggerContext;
    }

    public long getDuration() {
        return duration;
    }

    public void setDuration(long duration) {
        this.duration = duration;
    }

    public long getStartTime() {
        return startTime;
    }

    public void setStartTime(long startTime) {
        this.startTime = startTime;
    }
}
