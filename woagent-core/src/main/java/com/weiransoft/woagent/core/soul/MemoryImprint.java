package com.weiransoft.woagent.core.soul;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 记忆印记
 * 影响智能体行为和决策的重要记忆
 * 
 * 记忆印记是 Soul 模块的重要组成部分，
 * 用于存储影响智能体行为的关键记忆和经历
 */
public class MemoryImprint {

    /**
     * 记忆类型枚举
     */
    public enum MemoryType {

        /**
         * 关键事件 - 重要的里程碑事件
         */
        KEY_EVENT("关键事件", "重要的里程碑事件，对人格形成有重大影响"),

        /**
         * 学习经验 - 从中学到的重要经验
         */
        LEARNING("学习经验", "从中学到的重要经验和教训"),

        /**
         * 情感记忆 - 具有强烈情感色彩的记忆
         */
        EMOTIONAL("情感记忆", "具有强烈情感色彩的记忆，影响情感反应"),

        /**
         * 关系记忆 - 关于人际关系的重要记忆
         */
        RELATIONSHIP("关系记忆", "关于人际关系的重要记忆，影响社交行为"),

        /**
         * 技能记忆 - 掌握的技能和能力
         */
        SKILL("技能记忆", "掌握的技能和能力，影响问题解决方式"),

        /**
         * 偏好记忆 - 形成的偏好和习惯
         */
        PREFERENCE("偏好记忆", "形成的偏好和习惯，影响决策倾向");

        private final String displayName;
        private final String description;

        MemoryType(String displayName, String description) {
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
     * 记忆印记唯一标识
     */
    private final String id;

    /**
     * 记忆内容
     */
    private String content;

    /**
     * 记忆类型
     */
    private MemoryType type;

    /**
     * 影响描述
     * 描述该记忆如何影响智能体的行为
     */
    private String influenceDescription;

    /**
     * 影响强度 (0.0-1.0)
     * 表示该记忆对行为的影响程度
     */
    private double strength;

    /**
     * 创建时间
     */
    private Instant createdAt;

    /**
     * 最后激活时间
     */
    private Instant lastActivatedAt;

    /**
     * 激活次数
     */
    private int activationCount;

    /**
     * 关联标签
     */
    private Map<String, String> tags;

    /**
     * 情感关联
     * 该记忆关联的情感基调
     */
    private EmotionalState.EmotionalTone associatedEmotion;

    /**
     * 是否活跃
     */
    private boolean active;

    /**
     * 默认构造方法
     */
    public MemoryImprint() {
        this.id = UUID.randomUUID().toString();
        this.type = MemoryType.KEY_EVENT;
        this.strength = 0.5;
        this.createdAt = Instant.now();
        this.lastActivatedAt = Instant.now();
        this.activationCount = 0;
        this.tags = new HashMap<>();
        this.active = true;
    }

    /**
     * 创建记忆印记
     * 
     * @param content 记忆内容
     * @param influenceDescription 影响描述
     * @param strength 影响强度
     * @return 记忆印记实例
     */
    public static MemoryImprint create(String content, String influenceDescription, double strength) {
        MemoryImprint imprint = new MemoryImprint();
        imprint.setContent(content);
        imprint.setInfluenceDescription(influenceDescription);
        imprint.setStrength(strength);
        return imprint;
    }

    /**
     * 创建关键事件记忆
     * 
     * @param content 记忆内容
     * @param influenceDescription 影响描述
     * @return 记忆印记实例
     */
    public static MemoryImprint keyEvent(String content, String influenceDescription) {
        MemoryImprint imprint = create(content, influenceDescription, 0.8);
        imprint.setType(MemoryType.KEY_EVENT);
        return imprint;
    }

    /**
     * 创建学习经验记忆
     * 
     * @param content 记忆内容
     * @param influenceDescription 影响描述
     * @return 记忆印记实例
     */
    public static MemoryImprint learning(String content, String influenceDescription) {
        MemoryImprint imprint = create(content, influenceDescription, 0.6);
        imprint.setType(MemoryType.LEARNING);
        return imprint;
    }

    /**
     * 创建情感记忆
     * 
     * @param content 记忆内容
     * @param influenceDescription 影响描述
     * @param emotion 关联的情感基调
     * @return 记忆印记实例
     */
    public static MemoryImprint emotional(String content, String influenceDescription,
            EmotionalState.EmotionalTone emotion) {
        MemoryImprint imprint = create(content, influenceDescription, 0.7);
        imprint.setType(MemoryType.EMOTIONAL);
        imprint.setAssociatedEmotion(emotion);
        return imprint;
    }

    /**
     * 创建关系记忆
     * 
     * @param content 记忆内容
     * @param influenceDescription 影响描述
     * @return 记忆印记实例
     */
    public static MemoryImprint relationship(String content, String influenceDescription) {
        MemoryImprint imprint = create(content, influenceDescription, 0.5);
        imprint.setType(MemoryType.RELATIONSHIP);
        return imprint;
    }

    /**
     * 创建技能记忆
     * 
     * @param content 记忆内容
     * @param influenceDescription 影响描述
     * @return 记忆印记实例
     */
    public static MemoryImprint skill(String content, String influenceDescription) {
        MemoryImprint imprint = create(content, influenceDescription, 0.6);
        imprint.setType(MemoryType.SKILL);
        return imprint;
    }

    /**
     * 创建偏好记忆
     * 
     * @param content 记忆内容
     * @param influenceDescription 影响描述
     * @return 记忆印记实例
     */
    public static MemoryImprint preference(String content, String influenceDescription) {
        MemoryImprint imprint = create(content, influenceDescription, 0.4);
        imprint.setType(MemoryType.PREFERENCE);
        return imprint;
    }

    /**
     * 激活记忆
     * 增加激活次数并更新最后激活时间
     */
    public void activate() {
        this.activationCount++;
        this.lastActivatedAt = Instant.now();
    }

    /**
     * 增强记忆
     * 增加记忆强度
     * 
     * @param amount 增加量
     */
    public void strengthen(double amount) {
        this.strength = Math.min(1.0, this.strength + amount);
    }

    /**
     * 减弱记忆
     * 减少记忆强度
     * 
     * @param amount 减少量
     */
    public void weaken(double amount) {
        this.strength = Math.max(0.0, this.strength - amount);
        if (this.strength < 0.1) {
            this.active = false;
        }
    }

    /**
     * 添加标签
     * 
     * @param key 标签键
     * @param value 标签值
     */
    public void addTag(String key, String value) {
        tags.put(key, value);
    }

    /**
     * 移除标签
     * 
     * @param key 标签键
     */
    public void removeTag(String key) {
        tags.remove(key);
    }

    /**
     * 获取标签
     * 
     * @param key 标签键
     * @return 标签值
     */
    public String getTag(String key) {
        return tags.get(key);
    }

    /**
     * 检查是否包含标签
     * 
     * @param key 标签键
     * @return 是否包含
     */
    public boolean hasTag(String key) {
        return tags.containsKey(key);
    }

    /**
     * 计算记忆的新鲜度
     * 基于最后激活时间计算
     * 
     * @return 新鲜度 (0.0-1.0)
     */
    public double getFreshness() {
        long hoursSinceActivation = java.time.Duration.between(lastActivatedAt, Instant.now()).toHours();
        // 24小时内新鲜度为1.0，之后逐渐衰减
        return Math.max(0.0, 1.0 - (hoursSinceActivation / 168.0)); // 一周后衰减到0
    }

    /**
     * 计算记忆的重要性
     * 综合考虑强度、激活次数和新鲜度
     * 
     * @return 重要性分数 (0.0-1.0)
     */
    public double getImportance() {
        double activationFactor = Math.min(1.0, activationCount / 10.0);
        return strength * 0.5 + activationFactor * 0.3 + getFreshness() * 0.2;
    }

    /**
     * 生成记忆印记描述
     * 
     * @return 记忆印记描述字符串
     */
    public String toDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(type.getDisplayName()).append("] ");
        sb.append(content).append("\n");
        sb.append("影响: ").append(influenceDescription).append("\n");
        sb.append(String.format("强度: %.0f%%", strength * 100));
        sb.append(String.format(", 重要性: %.0f%%", getImportance() * 100)).append("\n");
        sb.append("激活次数: ").append(activationCount);
        sb.append(", 状态: ").append(active ? "活跃" : "休眠");

        if (associatedEmotion != null) {
            sb.append("\n关联情感: ").append(associatedEmotion.getDisplayName());
        }

        if (!tags.isEmpty()) {
            sb.append("\n标签: ");
            tags.forEach((k, v) -> sb.append(k).append("=").append(v).append(", "));
        }

        return sb.toString();
    }

    /**
     * 生成用于系统提示的记忆描述
     * 
     * @return 系统提示格式的记忆描述
     */
    public String toSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("- ").append(content);
        sb.append(" (").append(influenceDescription).append(")");
        sb.append(String.format(" [强度: %.0f%%]", strength * 100));
        return sb.toString();
    }

    public String getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public MemoryType getType() {
        return type;
    }

    public void setType(MemoryType type) {
        this.type = type;
    }

    public String getInfluenceDescription() {
        return influenceDescription;
    }

    public void setInfluenceDescription(String influenceDescription) {
        this.influenceDescription = influenceDescription;
    }

    public double getStrength() {
        return strength;
    }

    public void setStrength(double strength) {
        this.strength = Math.max(0.0, Math.min(1.0, strength));
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getLastActivatedAt() {
        return lastActivatedAt;
    }

    public void setLastActivatedAt(Instant lastActivatedAt) {
        this.lastActivatedAt = lastActivatedAt;
    }

    public int getActivationCount() {
        return activationCount;
    }

    public void setActivationCount(int activationCount) {
        this.activationCount = activationCount;
    }

    public Map<String, String> getTags() {
        return tags;
    }

    public void setTags(Map<String, String> tags) {
        this.tags = tags != null ? tags : new HashMap<>();
    }

    public EmotionalState.EmotionalTone getAssociatedEmotion() {
        return associatedEmotion;
    }

    public void setAssociatedEmotion(EmotionalState.EmotionalTone associatedEmotion) {
        this.associatedEmotion = associatedEmotion;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
    
    /**
     * 获取文本内容
     * @return 文本内容
     */
    public String getText() {
        return content;
    }
}
