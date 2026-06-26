package com.weiransoft.woagent.core.soul;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * BOSS 用户画像
 * 定义 BOSS 用户的特性配置，实现个性化服务
 * 
 * BOSS 用户画像是 Soul 模块的重要组成部分，
 * 用于支持企业环境中为管理者提供定制化的 AI 助手服务
 * 
 * 功能特性：
 * - 偏好配置：定义 BOSS 的沟通偏好和工作习惯
 * - 决策风格：影响智能体的响应策略和优先级判断
 * - 优先级设置：自定义任务和响应的优先级规则
 * - 多 BOSS 支持：支持多 BOSS 场景的切换
 */
public class BossProfile {

    /**
     * 决策风格枚举
     * 定义 BOSS 的决策偏好
     */
    public enum DecisionStyle {

        /**
         * 快速决策 - 偏好快速响应，注重效率
         */
        QUICK("快速决策", "偏好快速响应，注重效率，适合紧急场景"),

        /**
         * 深度分析 - 偏好深入分析，注重准确性
         */
        DEEP_ANALYSIS("深度分析", "偏好深入分析，注重准确性，适合重要决策"),

        /**
         * 团队协作 - 偏好团队讨论，注重共识
         */
        COLLABORATIVE("团队协作", "偏好团队讨论，注重共识，适合团队决策"),

        /**
         * 数据驱动 - 偏好数据支持，注重客观
         */
        DATA_DRIVEN("数据驱动", "偏好数据支持，注重客观，适合理性决策"),

        /**
         * 直觉导向 - 偏好直觉判断，注重创新
         */
        INTUITIVE("直觉导向", "偏好直觉判断，注重创新，适合创新场景");

        private final String displayName;
        private final String description;

        DecisionStyle(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        /**
         * 根据代码获取决策风格
         * 
         * @param code 决策风格代码
         * @return 决策风格枚举，如果不存在返回 null
         */
        public static DecisionStyle fromCode(String code) {
            if (code == null || code.isEmpty()) {
                return null;
            }
            for (DecisionStyle style : values()) {
                if (style.name().equalsIgnoreCase(code)) {
                    return style;
                }
            }
            return null;
        }
    }

    /**
     * BOSS 用户唯一标识
     */
    private final String bossId;

    /**
     * BOSS 用户名称
     */
    private String name;

    /**
     * 决策风格
     * 影响 AI 助手的响应策略和优先级判断
     */
    private DecisionStyle decisionStyle;

    /**
     * 沟通偏好列表
     * 定义 BOSS 偏好的沟通方式
     */
    private List<String> communicationPreferences;

    /**
     * 工作习惯列表
     * 定义 BOSS 的工作习惯和时间偏好
     */
    private List<String> workHabits;

    /**
     * 任务优先级规则
     * 键为任务类型，值为优先级（1-10，1 为最高优先级）
     */
    private Map<String, Integer> taskPriorities;

    /**
     * 响应时间期望
     * 键为任务类型，值为期望的响应时间（毫秒）
     */
    private Map<String, Long> responseTimeExpectations;

    /**
     * 禁忌话题列表
     * AI 助手应避免讨论的话题
     */
    private List<String> forbiddenTopics;

    /**
     * 偏好语言风格
     * 如：正式、随意、幽默等
     */
    private String preferredLanguageStyle;

    /**
     * 是否激活
     */
    private boolean active;

    /**
     * 默认构造方法
     */
    public BossProfile() {
        this.bossId = java.util.UUID.randomUUID().toString();
        this.decisionStyle = DecisionStyle.DATA_DRIVEN;
        this.communicationPreferences = new ArrayList<>();
        this.workHabits = new ArrayList<>();
        this.taskPriorities = new HashMap<>();
        this.responseTimeExpectations = new HashMap<>();
        this.forbiddenTopics = new ArrayList<>();
        this.active = true;
    }

    /**
     * 创建 BOSS 用户画像
     * 
     * @param name BOSS 用户名称
     * @param decisionStyle 决策风格
     * @return BOSS 用户画像实例
     */
    public static BossProfile create(String name, DecisionStyle decisionStyle) {
        BossProfile profile = new BossProfile();
        profile.setName(name);
        profile.setDecisionStyle(decisionStyle);
        return profile;
    }

    /**
     * 添加沟通偏好
     * 
     * @param preference 沟通偏好
     */
    public void addCommunicationPreference(String preference) {
        if (preference != null && !preference.trim().isEmpty() && !communicationPreferences.contains(preference)) {
            communicationPreferences.add(preference);
        }
    }

    /**
     * 移除沟通偏好
     * 
     * @param preference 沟通偏好
     */
    public void removeCommunicationPreference(String preference) {
        communicationPreferences.remove(preference);
    }

    /**
     * 添加工作习惯
     * 
     * @param habit 工作习惯
     */
    public void addWorkHabit(String habit) {
        if (habit != null && !habit.trim().isEmpty() && !workHabits.contains(habit)) {
            workHabits.add(habit);
        }
    }

    /**
     * 移除工作习惯
     * 
     * @param habit 工作习惯
     */
    public void removeWorkHabit(String habit) {
        workHabits.remove(habit);
    }

    /**
     * 设置任务优先级
     * 
     * @param taskType 任务类型
     * @param priority 优先级（1-10，1 为最高优先级）
     */
    public void setTaskPriority(String taskType, int priority) {
        if (taskType != null && !taskType.trim().isEmpty()) {
            int validPriority = Math.max(1, Math.min(10, priority));
            taskPriorities.put(taskType, validPriority);
        }
    }

    /**
     * 获取任务优先级
     * 
     * @param taskType 任务类型
     * @return 优先级，如果不存在返回默认值 5
     */
    public int getTaskPriority(String taskType) {
        return taskPriorities.getOrDefault(taskType, 5);
    }

    /**
     * 设置响应时间期望
     * 
     * @param taskType 任务类型
     * @param expectedTimeMs 期望的响应时间（毫秒）
     */
    public void setResponseTimeExpectation(String taskType, long expectedTimeMs) {
        if (taskType != null && !taskType.trim().isEmpty() && expectedTimeMs > 0) {
            responseTimeExpectations.put(taskType, expectedTimeMs);
        }
    }

    /**
     * 获取响应时间期望
     * 
     * @param taskType 任务类型
     * @return 期望的响应时间（毫秒），如果不存在返回默认值 5000ms
     */
    public long getResponseTimeExpectation(String taskType) {
        return responseTimeExpectations.getOrDefault(taskType, 5000L);
    }

    /**
     * 添加禁忌话题
     * 
     * @param topic 禁忌话题
     */
    public void addForbiddenTopic(String topic) {
        if (topic != null && !topic.trim().isEmpty() && !forbiddenTopics.contains(topic)) {
            forbiddenTopics.add(topic);
        }
    }

    /**
     * 移除禁忌话题
     * 
     * @param topic 禁忌话题
     */
    public void removeForbiddenTopic(String topic) {
        forbiddenTopics.remove(topic);
    }

    /**
     * 检查话题是否为禁忌话题
     * 
     * @param topic 话题
     * @return 是否为禁忌话题
     */
    public boolean isForbiddenTopic(String topic) {
        if (topic == null || topic.isEmpty()) {
            return false;
        }
        String lowerTopic = topic.toLowerCase();
        return forbiddenTopics.stream()
                .anyMatch(forbidden -> lowerTopic.contains(forbidden.toLowerCase()));
    }

    /**
     * 生成 BOSS 用户画像描述
     * 
     * @return BOSS 用户画像描述字符串
     */
    public String toDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== BOSS 用户画像 ===\n");
        sb.append("名称: ").append(name).append("\n");
        sb.append("决策风格: ").append(decisionStyle.getDisplayName());
        sb.append(" (").append(decisionStyle.getDescription()).append(")\n");

        if (!communicationPreferences.isEmpty()) {
            sb.append("\n沟通偏好:\n");
            for (String pref : communicationPreferences) {
                sb.append("- ").append(pref).append("\n");
            }
        }

        if (!workHabits.isEmpty()) {
            sb.append("\n工作习惯:\n");
            for (String habit : workHabits) {
                sb.append("- ").append(habit).append("\n");
            }
        }

        if (!taskPriorities.isEmpty()) {
            sb.append("\n任务优先级:\n");
            taskPriorities.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue())
                    .forEach(e -> sb.append(String.format("  %d. %s\n", e.getValue(), e.getKey())));
        }

        if (!forbiddenTopics.isEmpty()) {
            sb.append("\n禁忌话题: ").append(String.join(", ", forbiddenTopics)).append("\n");
        }

        if (preferredLanguageStyle != null) {
            sb.append("\n偏好语言风格: ").append(preferredLanguageStyle).append("\n");
        }

        sb.append("状态: ").append(active ? "激活" : "停用");

        return sb.toString();
    }

    /**
     * 生成用于系统提示的 BOSS 用户画像描述
     * 
     * @return 系统提示格式的 BOSS 用户画像描述
     */
    public String toSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== BOSS 用户画像 ===\n");
        sb.append("决策风格: ").append(decisionStyle.getDisplayName()).append("\n");
        sb.append("决策特点: ").append(decisionStyle.getDescription()).append("\n");

        if (!communicationPreferences.isEmpty()) {
            sb.append("\n沟通偏好:\n");
            for (String pref : communicationPreferences) {
                sb.append("- ").append(pref).append("\n");
            }
        }

        if (!taskPriorities.isEmpty()) {
            sb.append("\n任务优先级规则:\n");
            taskPriorities.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue())
                    .forEach(e -> sb.append(String.format("  %s: 优先级 %d\n", e.getKey(), e.getValue())));
        }

        if (!forbiddenTopics.isEmpty()) {
            sb.append("\n避免讨论的话题: ").append(String.join(", ", forbiddenTopics)).append("\n");
        }

        if (preferredLanguageStyle != null) {
            sb.append("\n语言风格: ").append(preferredLanguageStyle).append("\n");
        }

        return sb.toString();
    }

    /**
     * 设置 BOSS 用户名称
     * 
     * @param name BOSS 用户名称
     */
    public void setName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name;
        }
    }

    /**
     * 生成字符串表示
     * 
     * @return 字符串表示
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("BossProfile{name='").append(name).append("', ");
        sb.append("bossId='").append(bossId).append("', ");
        sb.append("decisionStyle='").append(decisionStyle).append("'}");
        return sb.toString();
    }

    /**
     * 设置决策风格
     * 
     * @param decisionStyle 决策风格
     */
    public void setDecisionStyle(DecisionStyle decisionStyle) {
        this.decisionStyle = decisionStyle != null ? decisionStyle : DecisionStyle.DATA_DRIVEN;
    }

    /**
     * 设置沟通偏好列表
     * 
     * @param communicationPreferences 沟通偏好列表
     */
    public void setCommunicationPreferences(List<String> communicationPreferences) {
        this.communicationPreferences = communicationPreferences != null ? new ArrayList<>(communicationPreferences) : new ArrayList<>();
    }

    /**
     * 设置工作习惯列表
     * 
     * @param workHabits 工作习惯列表
     */
    public void setWorkHabits(List<String> workHabits) {
        this.workHabits = workHabits != null ? new ArrayList<>(workHabits) : new ArrayList<>();
    }

    /**
     * 设置任务优先级规则
     * 
     * @param taskPriorities 任务优先级规则
     */
    public void setTaskPriorities(Map<String, Integer> taskPriorities) {
        this.taskPriorities = taskPriorities != null ? new HashMap<>(taskPriorities) : new HashMap<>();
    }

    /**
     * 设置响应时间期望
     * 
     * @param responseTimeExpectations 响应时间期望
     */
    public void setResponseTimeExpectations(Map<String, Long> responseTimeExpectations) {
        this.responseTimeExpectations = responseTimeExpectations != null ? new HashMap<>(responseTimeExpectations) : new HashMap<>();
    }

    /**
     * 设置禁忌话题列表
     * 
     * @param forbiddenTopics 禁忌话题列表
     */
    public void setForbiddenTopics(List<String> forbiddenTopics) {
        this.forbiddenTopics = forbiddenTopics != null ? new ArrayList<>(forbiddenTopics) : new ArrayList<>();
    }

    // Getter methods
    public boolean isActive() {
        return active;
    }

    public String getName() {
        return name;
    }

    public String getBossId() {
        return bossId;
    }

    public DecisionStyle getDecisionStyle() {
        return decisionStyle;
    }

    public List<String> getCommunicationPreferences() {
        return communicationPreferences;
    }

    public List<String> getWorkHabits() {
        return workHabits;
    }

    public Map<String, Integer> getTaskPriorities() {
        return taskPriorities;
    }

    public Map<String, Long> getResponseTimeExpectations() {
        return responseTimeExpectations;
    }

    public List<String> getForbiddenTopics() {
        return forbiddenTopics;
    }

    public String getPreferredLanguageStyle() {
        return preferredLanguageStyle;
    }

    // Setter methods
    public void setActive(boolean active) {
        this.active = active;
    }

    public void setPreferredLanguageStyle(String preferredLanguageStyle) {
        this.preferredLanguageStyle = preferredLanguageStyle;
    }
}
