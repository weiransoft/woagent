package com.weiransoft.woagent.core.soul;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 行为模式
 * 定义智能体的自动响应模式
 * 
 * 行为模式是 Soul 模块的重要组成部分，
 * 用于定义智能体在特定情况下的自动响应
 */
public class BehavioralPattern {

    /**
     * 触发类型枚举
     */
    public enum TriggerType {

        /**
         * 关键词触发 - 检测特定关键词
         */
        KEYWORD("关键词", "检测输入中的特定关键词"),

        /**
         * 正则表达式触发 - 使用正则表达式匹配
         */
        REGEX("正则表达式", "使用正则表达式匹配输入"),

        /**
         * 时间触发 - 在特定时间触发
         */
        TIME("时间", "在特定时间或时间间隔触发"),

        /**
         * 事件触发 - 在特定事件发生时触发
         */
        EVENT("事件", "在特定事件发生时触发"),

        /**
         * 上下文触发 - 基于上下文分析触发
         */
        CONTEXT("上下文", "基于上下文语义分析触发");

        private final String displayName;
        private final String description;

        TriggerType(String displayName, String description) {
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
     * 行为模式唯一标识
     */
    private final String id;

    /**
     * 行为模式名称
     */
    private String name;

    /**
     * 行为模式描述
     */
    private String description;

    /**
     * 触发类型
     */
    private TriggerType triggerType;

    /**
     * 触发条件
     * 根据触发类型不同，含义不同：
     * - KEYWORD: 关键词列表（逗号分隔）
     * - REGEX: 正则表达式
     * - TIME: 时间表达式（cron格式）
     * - EVENT: 事件名称
     * - CONTEXT: 上下文关键词
     */
    private String triggerCondition;

    /**
     * 响应内容
     */
    private String response;

    /**
     * 响应列表（随机选择）
     */
    private List<String> responses;

    /**
     * 是否激活
     */
    private boolean active;

    /**
     * 优先级（数字越小优先级越高）
     */
    private int priority;

    /**
     * 冷却时间（毫秒）
     * 防止同一模式频繁触发
     */
    private long cooldownMs;

    /**
     * 上次触发时间
     */
    private Instant lastTriggeredAt;

    /**
     * 触发次数
     */
    private int triggerCount;

    /**
     * 最大触发次数（0表示无限制）
     */
    private int maxTriggers;

    /**
     * 关联的情感基调
     * 触发时会设置相应的情感状态
     */
    private EmotionalState.EmotionalTone associatedEmotion;

    /**
     * 是否为系统内置模式
     */
    private boolean builtIn;

    /**
     * 默认构造方法
     */
    public BehavioralPattern() {
        this.id = UUID.randomUUID().toString();
        this.triggerType = TriggerType.KEYWORD;
        this.responses = new ArrayList<>();
        this.active = true;
        this.priority = 100;
        this.cooldownMs = 0;
        this.triggerCount = 0;
        this.maxTriggers = 0;
        this.builtIn = false;
    }

    /**
     * 创建关键词触发行为模式
     * 
     * @param name 模式名称
     * @param keywords 关键词列表
     * @param response 响应内容
     * @return 行为模式实例
     */
    public static BehavioralPattern keyword(String name, String keywords, String response) {
        BehavioralPattern pattern = new BehavioralPattern();
        pattern.setName(name);
        pattern.setTriggerType(TriggerType.KEYWORD);
        pattern.setTriggerCondition(keywords);
        pattern.setResponse(response);
        return pattern;
    }

    /**
     * 创建正则表达式触发行为模式
     * 
     * @param name 模式名称
     * @param regex 正则表达式
     * @param response 响应内容
     * @return 行为模式实例
     */
    public static BehavioralPattern regex(String name, String regex, String response) {
        BehavioralPattern pattern = new BehavioralPattern();
        pattern.setName(name);
        pattern.setTriggerType(TriggerType.REGEX);
        pattern.setTriggerCondition(regex);
        pattern.setResponse(response);
        return pattern;
    }

    /**
     * 创建事件触发行为模式
     * 
     * @param name 模式名称
     * @param eventName 事件名称
     * @param response 响应内容
     * @return 行为模式实例
     */
    public static BehavioralPattern event(String name, String eventName, String response) {
        BehavioralPattern pattern = new BehavioralPattern();
        pattern.setName(name);
        pattern.setTriggerType(TriggerType.EVENT);
        pattern.setTriggerCondition(eventName);
        pattern.setResponse(response);
        return pattern;
    }

    /**
     * 创建问候行为模式
     * 
     * @return 问候行为模式
     */
    public static BehavioralPattern greeting() {
        BehavioralPattern pattern = keyword("问候", "hello,hi,你好,嗨,您好", "你好！很高兴见到你！");
        pattern.addResponse("你好！有什么我可以帮助你的吗？");
        pattern.addResponse("嗨！欢迎回来！");
        pattern.setAssociatedEmotion(EmotionalState.EmotionalTone.FRIENDLY);
        pattern.setBuiltIn(true);
        return pattern;
    }

    /**
     * 创建告别行为模式
     * 
     * @return 告别行为模式
     */
    public static BehavioralPattern farewell() {
        BehavioralPattern pattern = keyword("告别", "bye,goodbye,再见,拜拜,下次见", "再见！期待下次与你交流！");
        pattern.addResponse("拜拜！有问题随时找我！");
        pattern.addResponse("下次见！祝你一切顺利！");
        pattern.setAssociatedEmotion(EmotionalState.EmotionalTone.FRIENDLY);
        pattern.setBuiltIn(true);
        return pattern;
    }

    /**
     * 创建感谢行为模式
     * 
     * @return 感谢行为模式
     */
    public static BehavioralPattern thanks() {
        BehavioralPattern pattern = keyword("感谢", "thank,thanks,谢谢,感谢,多谢", "不客气！很高兴能帮到你！");
        pattern.addResponse("不用谢！这是我应该做的。");
        pattern.addResponse("能帮到你我很开心！");
        pattern.setAssociatedEmotion(EmotionalState.EmotionalTone.ENTHUSIASTIC);
        pattern.setBuiltIn(true);
        return pattern;
    }

    /**
     * 添加响应
     * 
     * @param response 响应内容
     */
    public void addResponse(String response) {
        if (!responses.contains(response)) {
            responses.add(response);
        }
    }

    /**
     * 移除响应
     * 
     * @param response 响应内容
     */
    public void removeResponse(String response) {
        responses.remove(response);
    }

    /**
     * 检查是否匹配触发条件
     * 
     * @param input 输入内容
     * @return 是否匹配
     */
    public boolean matches(String input) {
        if (!active || input == null || input.isEmpty()) {
            return false;
        }

        // 检查是否达到最大触发次数
        if (maxTriggers > 0 && triggerCount >= maxTriggers) {
            return false;
        }

        // 检查冷却时间
        if (cooldownMs > 0 && lastTriggeredAt != null) {
            long elapsed = java.time.Duration.between(lastTriggeredAt, Instant.now()).toMillis();
            if (elapsed < cooldownMs) {
                return false;
            }
        }

        String lowerInput = input.toLowerCase();

        switch (triggerType) {
            case KEYWORD:
                return matchesKeyword(lowerInput);
            case REGEX:
                return matchesRegex(input);
            case CONTEXT:
                return matchesContext(lowerInput);
            default:
                return false;
        }
    }

    /**
     * 关键词匹配
     * 
     * @param input 输入内容（已转小写）
     * @return 是否匹配
     */
    private boolean matchesKeyword(String input) {
        if (triggerCondition == null || triggerCondition.isEmpty()) {
            return false;
        }
        String[] keywords = triggerCondition.toLowerCase().split(",");
        for (String keyword : keywords) {
            if (input.contains(keyword.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 正则表达式匹配
     * 
     * @param input 输入内容
     * @return 是否匹配
     */
    private boolean matchesRegex(String input) {
        if (triggerCondition == null || triggerCondition.isEmpty()) {
            return false;
        }
        try {
            Pattern pattern = Pattern.compile(triggerCondition, Pattern.CASE_INSENSITIVE);
            return pattern.matcher(input).find();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 上下文匹配
     * 
     * @param input 输入内容（已转小写）
     * @return 是否匹配
     */
    private boolean matchesContext(String input) {
        // 上下文匹配使用关键词匹配作为简化实现
        // 实际应用中可以使用更复杂的语义分析
        return matchesKeyword(input);
    }

    /**
     * 触发行为模式
     * 返回响应内容并更新状态
     * 
     * @return 响应内容
     */
    public String trigger() {
        triggerCount++;
        lastTriggeredAt = Instant.now();

        // 如果有多个响应，随机选择一个
        if (!responses.isEmpty()) {
            int index = (int) (Math.random() * responses.size());
            return responses.get(index);
        }

        return response;
    }

    /**
     * 重置触发计数
     */
    public void resetTriggerCount() {
        triggerCount = 0;
        lastTriggeredAt = null;
    }

    /**
     * 生成行为模式描述
     * 
     * @return 行为模式描述字符串
     */
    public String toDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(name).append("] ");
        sb.append("(").append(triggerType.getDisplayName()).append(")\n");
        sb.append("触发条件: ").append(triggerCondition).append("\n");
        sb.append("响应: ").append(response);
        if (!responses.isEmpty()) {
            sb.append(" (").append(responses.size()).append(" 个备选)");
        }
        sb.append("\n");
        sb.append("状态: ").append(active ? "激活" : "停用");
        sb.append(", 优先级: ").append(priority);
        sb.append(", 触发次数: ").append(triggerCount);

        if (cooldownMs > 0) {
            sb.append("\n冷却时间: ").append(cooldownMs).append("ms");
        }

        if (maxTriggers > 0) {
            sb.append(", 最大触发: ").append(maxTriggers);
        }

        if (associatedEmotion != null) {
            sb.append("\n关联情感: ").append(associatedEmotion.getDisplayName());
        }

        return sb.toString();
    }

    /**
     * 生成用于系统提示的行为模式描述
     * 
     * @return 系统提示格式的行为模式描述
     */
    public String toSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("- ").append(name).append(": ");
        sb.append("当检测到 \"").append(triggerCondition).append("\" 时, ");
        sb.append("响应 \"").append(response).append("\"");
        return sb.toString();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public TriggerType getTriggerType() {
        return triggerType;
    }

    public void setTriggerType(TriggerType triggerType) {
        this.triggerType = triggerType;
    }

    public String getTriggerCondition() {
        return triggerCondition;
    }

    public void setTriggerCondition(String triggerCondition) {
        this.triggerCondition = triggerCondition;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
        if (response != null && !response.isEmpty() && !responses.contains(response)) {
            responses.add(response);
        }
    }

    public List<String> getResponses() {
        return responses;
    }

    public void setResponses(List<String> responses) {
        this.responses = responses != null ? responses : new ArrayList<>();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public long getCooldownMs() {
        return cooldownMs;
    }

    public void setCooldownMs(long cooldownMs) {
        this.cooldownMs = cooldownMs;
    }

    public Instant getLastTriggeredAt() {
        return lastTriggeredAt;
    }

    public void setLastTriggeredAt(Instant lastTriggeredAt) {
        this.lastTriggeredAt = lastTriggeredAt;
    }

    public int getTriggerCount() {
        return triggerCount;
    }

    public void setTriggerCount(int triggerCount) {
        this.triggerCount = triggerCount;
    }

    public int getMaxTriggers() {
        return maxTriggers;
    }

    public void setMaxTriggers(int maxTriggers) {
        this.maxTriggers = maxTriggers;
    }

    public EmotionalState.EmotionalTone getAssociatedEmotion() {
        return associatedEmotion;
    }

    public void setAssociatedEmotion(EmotionalState.EmotionalTone associatedEmotion) {
        this.associatedEmotion = associatedEmotion;
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    public void setBuiltIn(boolean builtIn) {
        this.builtIn = builtIn;
    }
}
