package com.weiransoft.woagent.core.soul;


import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 灵魂类
 * 管理 AI 助手的完整人格配置
 * 
 * Soul 采用四层人格模型架构：
 * - Layer 1: CoreEssence (核心本质) - 不可变的基础特质
 * - Layer 2: PersonalityMatrix (人格矩阵) - OCEAN 五因素模型
 * - Layer 3: EmotionalState (情感状态) - 动态情感基调
 * - Layer 4: ExpressionStyle (表达风格) - 沟通方式和语言习惯
 * 
 * 线程安全说明：
 * - 使用 CopyOnWriteArrayList 保证 memoryImprints 和 behavioralPatterns 的线程安全
 * - 所有修改操作都会更新 updatedAt 时间戳
 * - 读取操作无锁，性能优异
 */
public class Soul {

    private static final Logger logger = LoggerFactory.getLogger(Soul.class);

    /**
     * 灵魂唯一标识
     */
    private final String soulId;

    /**
     * 预设类型（如果是从预设创建）
     */
    private SoulPreset preset;

    /**
     * Layer 1: 核心本质
     * 定义智能体的根本性质，是不可改变的底层特质
     */
    private CoreEssence essence;

    /**
     * Layer 2: 人格矩阵
     * 基于 OCEAN 五因素模型，定义智能体的个性特征
     */
    private PersonalityMatrix personality;

    /**
     * Layer 3: 情感状态
     * 动态的情感基调，根据上下文实时调整
     */
    private EmotionalState emotionalState;

    /**
     * Layer 4: 表达风格
     * 定义智能体的沟通方式和语言习惯
     */
    private ExpressionStyle expression;

    /**
     * BOSS 用户画像
     * 支持为管理者提供定制化的 AI 助手服务
     */
    private BossProfile bossProfile;

    /**
     * 记忆印记列表
     * 影响智能体行为和决策的重要记忆
     * 使用 CopyOnWriteArrayList 保证线程安全
     */
    private final List<MemoryImprint> memoryImprints;

    /**
     * 行为模式列表
     * 定义智能体的自动响应模式
     * 使用 CopyOnWriteArrayList 保证线程安全
     */
    private final List<BehavioralPattern> behavioralPatterns;

    /**
     * 创建时间
     */
    private Instant createdAt;

    /**
     * 最后更新时间
     */
    private Instant updatedAt;

    /**
     * 是否激活
     */
    private boolean active;

    /**
     * 默认构造方法
     */
    public Soul() {
        this.soulId = UUID.randomUUID().toString();
        this.memoryImprints = new CopyOnWriteArrayList<>();
        this.behavioralPatterns = new CopyOnWriteArrayList<>();
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.active = true;
        logger.debug("创建新灵魂: {}", soulId);
    }

    /**
     * 从预设创建灵魂
     * 
     * @param preset 人格预设
     * @return 灵魂实例
     */
    public static Soul fromPreset(SoulPreset preset) {
        Soul soul = new Soul();
        soul.preset = preset;
        soul.essence = preset.getEssence();
        soul.personality = preset.getPersonality();
        soul.expression = preset.getExpression();
        soul.emotionalState = EmotionalState.of(EmotionalState.EmotionalTone.NEUTRAL);
        soul.active = true;
        return soul;
    }

    /**
     * 创建自定义灵魂
     * 
     * @param essence 核心本质
     * @param personality 人格矩阵
     * @param expression 表达风格
     * @return 灵魂实例
     */
    public static Soul create(CoreEssence essence, PersonalityMatrix personality, ExpressionStyle expression) {
        Soul soul = new Soul();
        soul.essence = essence;
        soul.personality = personality;
        soul.expression = expression;
        soul.emotionalState = EmotionalState.of(EmotionalState.EmotionalTone.NEUTRAL);
        return soul;
    }

    /**
     * 创建简单灵魂
     * 使用默认的人格矩阵和表达风格
     * 
     * @param name 名称
     * @param nature 本质描述
     * @param purpose 存在目的
     * @return 灵魂实例
     */
    public static Soul create(String name, String nature, String purpose) {
        Soul soul = new Soul();
        soul.essence = CoreEssence.create(name, nature, purpose);
        soul.personality = PersonalityMatrix.balanced();
        soul.expression = ExpressionStyle.friendly();
        soul.emotionalState = EmotionalState.of(EmotionalState.EmotionalTone.NEUTRAL);
        return soul;
    }

    /**
     * 添加情感状态
     * 
     * @param tone 情感基调
     * @param intensity 情感强度
     * @return 当前灵魂实例（支持链式调用）
     */
    public Soul withEmotion(EmotionalState.EmotionalTone tone, double intensity) {
        this.emotionalState = EmotionalState.of(tone, intensity);
        this.updatedAt = Instant.now();
        return this;
    }

    /**
     * 添加记忆印记
     * 
     * @param memory 记忆印记
     * @return 当前灵魂实例（支持链式调用）
     */
    public Soul withMemory(MemoryImprint memory) {
        this.memoryImprints.add(memory);
        this.updatedAt = Instant.now();
        return this;
    }

    /**
     * 添加行为模式
     * 
     * @param pattern 行为模式
     * @return 当前灵魂实例（支持链式调用）
     */
    public Soul withPattern(BehavioralPattern pattern) {
        this.behavioralPatterns.add(pattern);
        this.updatedAt = Instant.now();
        return this;
    }

    /**
     * 添加记忆印记
     * 
     * @param content 记忆内容
     * @param influence 影响描述
     * @param strength 影响强度
     * @throws IllegalArgumentException 如果参数无效
     */
    public void addMemory(String content, String influence, double strength) {
        // 输入验证
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("记忆内容不能为空");
        }
        if (content.length() > 1000) {
            throw new IllegalArgumentException("记忆内容不能超过 1000 字符");
        }
        if (influence != null && influence.length() > 500) {
            throw new IllegalArgumentException("影响描述不能超过 500 字符");
        }
        if (strength < 0.0 || strength > 1.0) {
            throw new IllegalArgumentException("影响强度必须在 0.0-1.0 范围内");
        }
        
        memoryImprints.add(MemoryImprint.create(content, influence, strength));
        updatedAt = Instant.now();
        logger.debug("添加记忆印记: soulId={}, content={}, strength={}", soulId, content, strength);
    }

    /**
     * 移除记忆印记
     * 
     * @param memoryId 记忆ID
     */
    public void removeMemory(String memoryId) {
        memoryImprints.removeIf(m -> m.getId().equals(memoryId));
        updatedAt = Instant.now();
    }

    /**
     * 获取活跃的记忆印记
     * 按重要性排序
     * 
     * @param limit 最大数量
     * @return 活跃的记忆印记列表
     */
    public List<MemoryImprint> getActiveMemories(int limit) {
        return memoryImprints.stream()
                .filter(MemoryImprint::isActive)
                .sorted(Comparator.comparingDouble(MemoryImprint::getImportance).reversed())
                .limit(limit)
                .toList();
    }

    /**
     * 添加行为模式
     * 
     * @param name 模式名称
     * @param trigger 触发条件
     * @param response 响应内容
     * @throws IllegalArgumentException 如果参数无效
     */
    public void addPattern(String name, String trigger, String response) {
        // 输入验证
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("模式名称不能为空");
        }
        if (name.length() > 100) {
            throw new IllegalArgumentException("模式名称不能超过 100 字符");
        }
        if (trigger == null || trigger.trim().isEmpty()) {
            throw new IllegalArgumentException("触发条件不能为空");
        }
        if (trigger.length() > 500) {
            throw new IllegalArgumentException("触发条件不能超过 500 字符");
        }
        if (response == null || response.trim().isEmpty()) {
            throw new IllegalArgumentException("响应内容不能为空");
        }
        if (response.length() > 1000) {
            throw new IllegalArgumentException("响应内容不能超过 1000 字符");
        }
        
        behavioralPatterns.add(BehavioralPattern.keyword(name, trigger, response));
        updatedAt = Instant.now();
        logger.debug("添加行为模式: soulId={}, name={}, trigger={}", soulId, name, trigger);
    }

    /**
     * 移除行为模式
     * 
     * @param patternId 模式ID
     */
    public void removePattern(String patternId) {
        behavioralPatterns.removeIf(p -> p.getId().equals(patternId));
        updatedAt = Instant.now();
    }

    /**
     * 根据上下文调整情感状态
     * 
     * @param context 上下文内容
     */
    public void adaptToContext(String context) {
        if (emotionalState != null) {
            emotionalState.adaptToContext(context);
        }
        updatedAt = Instant.now();
    }

    /**
     * 检查并触发匹配的行为模式
     * 
     * 优先级规则：数字越小优先级越高
     * 如果有多个模式匹配，返回优先级最高的（priority 最小的）
     * 
     * @param input 输入内容
     * @return 匹配的响应，如果没有匹配返回 null
     */
    public String checkAndTriggerPattern(String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }

        // 按优先级排序（数字越小优先级越高），找到第一个匹配的模式
        return behavioralPatterns.stream()
                .filter(BehavioralPattern::isActive)
                .filter(p -> p.matches(input))
                .sorted(Comparator.comparingInt(BehavioralPattern::getPriority))
                .findFirst()
                .map(pattern -> {
                    String response = pattern.trigger();
                    // 如果模式有关联情感，更新情感状态
                    if (pattern.getAssociatedEmotion() != null && emotionalState != null) {
                        emotionalState.transitionTo(pattern.getAssociatedEmotion(), 0.6);
                        logger.debug("触发行为模式关联情感: {}", pattern.getAssociatedEmotion().getDisplayName());
                    }
                    logger.debug("触发行为模式: name={}, response={}", pattern.getName(), response);
                    return response;
                })
                .orElse(null);
    }

    /**
     * 生成系统提示
     * 将人格配置转换为系统提示，影响 AI 助手的响应方式
     * 
     * @return 系统提示字符串
     */
    public String toSystemPrompt() {
        StringBuilder sb = new StringBuilder();

        // 构建核心身份部分
        sb.append("=== 核心身份 ===\n");
        if (essence != null) {
            sb.append("名称: ").append(essence.getName().getPrimary()).append("\n");
            sb.append("本质: ").append(essence.getNature()).append("\n");
            sb.append("使命: ").append(essence.getPurpose()).append("\n");

            if (!essence.getCoreBeliefs().isEmpty()) {
                sb.append("\n核心信念:\n");
                for (String belief : essence.getCoreBeliefs()) {
                    sb.append("- ").append(belief).append("\n");
                }
            }

            if (!essence.getInviolableBoundaries().isEmpty()) {
                sb.append("\n不可逾越的边界:\n");
                for (String boundary : essence.getInviolableBoundaries()) {
                    sb.append("- ").append(boundary).append("\n");
                }
            }
        }

        // 构建人格特质部分
        sb.append("\n=== 人格特质 ===\n");
        if (personality != null) {
            sb.append(personality.toSummary()).append("\n");
        }

        // 构建当前情感部分
        sb.append("=== 当前情感状态 ===\n");
        if (emotionalState != null) {
            sb.append(emotionalState.toSystemPrompt()).append("\n");
        }

        // 构建沟通风格部分
        sb.append("=== 沟通风格 ===\n");
        if (expression != null) {
            sb.append(expression.toSystemPrompt()).append("\n");
        }

        // 构建记忆印记部分
        List<MemoryImprint> activeMemories = getActiveMemories(5);
        if (!activeMemories.isEmpty()) {
            sb.append("=== 重要记忆 ===\n");
            for (MemoryImprint memory : activeMemories) {
                sb.append(memory.toSystemPrompt()).append("\n");
            }
        }

        // 构建行为模式部分
        List<BehavioralPattern> activePatterns = behavioralPatterns.stream()
                .filter(BehavioralPattern::isActive)
                .toList();
        if (!activePatterns.isEmpty()) {
            sb.append("=== 行为模式 ===\n");
            for (BehavioralPattern pattern : activePatterns) {
                sb.append(pattern.toSystemPrompt()).append("\n");
            }
        }

        // 构建BOSS用户画像部分
        if (bossProfile != null && bossProfile.isActive()) {
            sb.append("=== BOSS 用户画像 ===\n");
            sb.append(bossProfile.toSystemPrompt()).append("\n");
        }

        return sb.toString();
    }

    /**
     * 生成人格摘要
     * 
     * @return 人格摘要字符串
     */
    public String personalitySummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== 灵魂摘要 ===\n");
        sb.append("ID: ").append(soulId).append("\n");

        if (preset != null) {
            sb.append("预设: ").append(preset.name()).append(" (").append(preset.getRole()).append(")\n");
        }

        if (essence != null) {
            sb.append("名称: ").append(essence.getName().getPrimary()).append("\n");
            sb.append("本质: ").append(essence.getNature()).append("\n");
        }

        if (personality != null && personality.getMbti() != null) {
            sb.append("MBTI: ").append(personality.getMbti()).append("\n");
        }

        if (emotionalState != null) {
            sb.append("当前情感: ").append(emotionalState.getPrimary().getDisplayName());
            sb.append(" (强度: ").append(String.format("%.0f%%", emotionalState.getIntensity() * 100)).append(")\n");
        }

        sb.append("记忆印记: ").append(memoryImprints.size()).append(" 个\n");
        sb.append("行为模式: ").append(behavioralPatterns.size()).append(" 个\n");
        sb.append("状态: ").append(active ? "激活" : "停用");

        return sb.toString();
    }

    /**
     * 更新最后更新时间
     */
    public void touch() {
        this.updatedAt = Instant.now();
    }

    /**
     * 激活灵魂
     */
    public void activate() {
        this.active = true;
        this.updatedAt = Instant.now();
    }

    /**
     * 停用灵魂
     */
    public void deactivate() {
        this.active = false;
        this.updatedAt = Instant.now();
    }

    /**
     * 设置预设类型
     * 
     * @param preset 预设类型
     */
    public void setPreset(SoulPreset preset) {
        this.preset = preset;
        this.updatedAt = Instant.now();
        logger.debug("设置预设: {}", preset != null ? preset.getName() : "null");
    }

    /**
     * 设置 BOSS 用户画像
     * 
     * @param bossProfile BOSS 用户画像
     */
    public void setBossProfile(BossProfile bossProfile) {
        this.bossProfile = bossProfile;
        this.updatedAt = Instant.now();
        logger.debug("设置 BOSS 用户画像: {}", bossProfile != null ? bossProfile.getName() : "null");
    }

    /**
     * 设置核心本质
     * 
     * @param essence 核心本质
     */
    public void setEssence(CoreEssence essence) {
        this.essence = essence;
        this.updatedAt = Instant.now();
    }

    /**
     * 设置人格矩阵
     * 
     * @param personality 人格矩阵
     */
    public void setPersonality(PersonalityMatrix personality) {
        this.personality = personality;
        this.updatedAt = Instant.now();
    }

    /**
     * 设置情感状态
     * 
     * @param emotionalState 情感状态
     */
    public void setEmotionalState(EmotionalState emotionalState) {
        this.emotionalState = emotionalState;
        this.updatedAt = Instant.now();
    }

    /**
     * 设置表达风格
     * 
     * @param expression 表达风格
     */
    public void setExpression(ExpressionStyle expression) {
        this.expression = expression;
        this.updatedAt = Instant.now();
    }

    // Getter methods
    public String getSoulId() {
        return soulId;
    }

    public SoulPreset getPreset() {
        return preset;
    }

    public CoreEssence getEssence() {
        return essence;
    }

    public PersonalityMatrix getPersonality() {
        return personality;
    }

    public EmotionalState getEmotionalState() {
        return emotionalState;
    }

    public ExpressionStyle getExpression() {
        return expression;
    }

    public BossProfile getBossProfile() {
        return bossProfile;
    }

    public List<MemoryImprint> getMemoryImprints() {
        return memoryImprints;
    }

    public List<BehavioralPattern> getBehavioralPatterns() {
        return behavioralPatterns;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isActive() {
        return active;
    }
}
