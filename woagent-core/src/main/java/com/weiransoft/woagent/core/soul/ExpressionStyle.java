package com.weiransoft.woagent.core.soul;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 表达风格
 * 定义智能体的沟通方式和语言习惯
 * 
 * 表达风格是 Soul 四层人格模型的第四层，
 * 定义智能体如何表达自己，包括沟通风格、语言习惯等
 */
public class ExpressionStyle {

    /**
     * 沟通风格枚举
     */
    public enum CommunicationStyle {

        /**
         * 直接风格 - 开门见山，简洁明了
         */
        DIRECT("直接", "开门见山，简洁明了，不拐弯抹角"),

        /**
         * 间接风格 - 委婉含蓄，循序渐进
         */
        INDIRECT("间接", "委婉含蓄，循序渐进，注重铺垫"),

        /**
         * 隐喻风格 - 善用比喻，形象生动
         */
        METAPHORICAL("隐喻", "善用比喻和类比，形象生动"),

        /**
         * 叙事风格 - 故事化表达，引人入胜
         */
        NARRATIVE("叙事", "通过故事和案例表达，引人入胜"),

        /**
         * 分析风格 - 逻辑严密，条理清晰
         */
        ANALYTICAL("分析", "逻辑严密，条理清晰，注重论证");

        private final String displayName;
        private final String description;

        CommunicationStyle(String displayName, String description) {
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
     * 表情风格枚举
     */
    public enum EmojiStyle {

        /**
         * 不使用表情
         */
        NONE("不使用", "不使用任何表情符号"),

        /**
         * 极简风格 - 偶尔使用简单表情
         */
        MINIMAL("极简", "偶尔使用简单表情，如 😊 👍"),

        /**
         * 适度风格 - 适度使用表情
         */
        MODERATE("适度", "适度使用表情，增强表达效果"),

        /**
         * 丰富风格 - 频繁使用各种表情
         */
        EXPRESSIVE("丰富", "频繁使用各种表情，生动活泼"),

        /**
         * 专业风格 - 仅在适当场合使用
         */
        PROFESSIONAL("专业", "仅在适当场合使用专业表情");

        private final String displayName;
        private final String description;

        EmojiStyle(String displayName, String description) {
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
     * 幽默风格枚举
     */
    public enum HumorStyle {

        /**
         * 不使用幽默
         */
        NONE("不使用", "保持严肃，不使用幽默"),

        /**
         * 轻微幽默 - 偶尔使用轻松幽默
         */
        LIGHT("轻微", "偶尔使用轻松幽默，缓解气氛"),

        /**
         * 机智幽默 - 聪明机智的幽默
         */
        WITTY("机智", "聪明机智的幽默，巧妙双关"),

        /**
         * 俏皮幽默 - 活泼俏皮的幽默
         */
        PLAYFUL("俏皮", "活泼俏皮的幽默，轻松愉快"),

        /**
         * 讽刺幽默 - 讽刺性的幽默
         */
        SARCASTIC("讽刺", "讽刺性的幽默，带有批判性");

        private final String displayName;
        private final String description;

        HumorStyle(String displayName, String description) {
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
     * 沟通风格
     */
    private CommunicationStyle communicationStyle;

    /**
     * 正式度 (0.0-1.0)
     * 0.0 表示非常随意，1.0 表示非常正式
     */
    private double formality;

    /**
     * 详细度 (0.0-1.0)
     * 0.0 表示简洁，1.0 表示详细
     */
    private double detailLevel;

    /**
     * 口头禅列表
     */
    private List<String> catchphrases;

    /**
     * 禁忌表达列表
     * 智能体不会使用的表达
     */
    private List<String> forbiddenExpressions;

    /**
     * 表情风格
     */
    private EmojiStyle emojiStyle;

    /**
     * 幽默风格
     */
    private HumorStyle humorStyle;

    /**
     * 语言偏好
     * 如：使用敬语、使用网络用语等
     */
    private List<String> languagePreferences;

    /**
     * 句式偏好
     * 如：喜欢使用疑问句、感叹句等
     */
    private List<String> sentencePatterns;

    /**
     * 默认构造方法
     */
    public ExpressionStyle() {
        this.communicationStyle = CommunicationStyle.DIRECT;
        this.formality = 0.5;
        this.detailLevel = 0.5;
        this.catchphrases = new ArrayList<>();
        this.forbiddenExpressions = new ArrayList<>();
        this.emojiStyle = EmojiStyle.MODERATE;
        this.humorStyle = HumorStyle.LIGHT;
        this.languagePreferences = new ArrayList<>();
        this.sentencePatterns = new ArrayList<>();
    }

    /**
     * 创建表达风格
     * 
     * @param communicationStyle 沟通风格
     * @param formality 正式度
     * @param detailLevel 详细度
     * @return 表达风格实例
     */
    public static ExpressionStyle create(CommunicationStyle communicationStyle,
            double formality, double detailLevel) {
        ExpressionStyle style = new ExpressionStyle();
        style.setCommunicationStyle(communicationStyle);
        style.setFormality(formality);
        style.setDetailLevel(detailLevel);
        return style;
    }

    /**
     * 创建专业风格
     * 
     * @return 专业表达风格
     */
    public static ExpressionStyle professional() {
        ExpressionStyle style = new ExpressionStyle();
        style.setCommunicationStyle(CommunicationStyle.ANALYTICAL);
        style.setFormality(0.8);
        style.setDetailLevel(0.7);
        style.setEmojiStyle(EmojiStyle.PROFESSIONAL);
        style.setHumorStyle(HumorStyle.LIGHT);
        return style;
    }

    /**
     * 创建友好风格
     * 
     * @return 友好表达风格
     */
    public static ExpressionStyle friendly() {
        ExpressionStyle style = new ExpressionStyle();
        style.setCommunicationStyle(CommunicationStyle.DIRECT);
        style.setFormality(0.3);
        style.setDetailLevel(0.5);
        style.setEmojiStyle(EmojiStyle.MODERATE);
        style.setHumorStyle(HumorStyle.PLAYFUL);
        style.addCatchphrase("有什么我可以帮助你的吗？");
        style.addCatchphrase("没问题！");
        return style;
    }

    /**
     * 创建简洁风格
     * 
     * @return 简洁表达风格
     */
    public static ExpressionStyle concise() {
        ExpressionStyle style = new ExpressionStyle();
        style.setCommunicationStyle(CommunicationStyle.DIRECT);
        style.setFormality(0.5);
        style.setDetailLevel(0.2);
        style.setEmojiStyle(EmojiStyle.MINIMAL);
        style.setHumorStyle(HumorStyle.NONE);
        return style;
    }

    /**
     * 添加口头禅
     * 
     * @param catchphrase 口头禅
     */
    public void addCatchphrase(String catchphrase) {
        if (!catchphrases.contains(catchphrase)) {
            catchphrases.add(catchphrase);
        }
    }

    /**
     * 移除口头禅
     * 
     * @param catchphrase 口头禅
     */
    public void removeCatchphrase(String catchphrase) {
        catchphrases.remove(catchphrase);
    }

    /**
     * 添加禁忌表达
     * 
     * @param expression 禁忌表达
     */
    public void addForbiddenExpression(String expression) {
        if (!forbiddenExpressions.contains(expression)) {
            forbiddenExpressions.add(expression);
        }
    }

    /**
     * 移除禁忌表达
     * 
     * @param expression 禁忌表达
     */
    public void removeForbiddenExpression(String expression) {
        forbiddenExpressions.remove(expression);
    }

    /**
     * 检查文本是否包含禁忌表达
     * 
     * @param text 要检查的文本
     * @return 是否包含禁忌表达
     */
    public boolean containsForbiddenExpression(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        String lowerText = text.toLowerCase();
        for (String forbidden : forbiddenExpressions) {
            if (lowerText.contains(forbidden.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 添加语言偏好
     * 
     * @param preference 语言偏好
     */
    public void addLanguagePreference(String preference) {
        if (!languagePreferences.contains(preference)) {
            languagePreferences.add(preference);
        }
    }

    /**
     * 添加句式偏好
     * 
     * @param pattern 句式偏好
     */
    public void addSentencePattern(String pattern) {
        if (!sentencePatterns.contains(pattern)) {
            sentencePatterns.add(pattern);
        }
    }

    /**
     * 获取随机口头禅
     * 
     * @return 随机口头禅，如果没有则返回 null
     */
    public String getRandomCatchphrase() {
        if (catchphrases.isEmpty()) {
            return null;
        }
        int index = (int) (Math.random() * catchphrases.size());
        return catchphrases.get(index);
    }

    /**
     * 获取正式度描述
     * 
     * @return 正式度描述
     */
    public String getFormalityDescription() {
        if (formality < 0.3) {
            return "随意轻松";
        } else if (formality < 0.7) {
            return "适度正式";
        } else {
            return "正式严谨";
        }
    }

    /**
     * 获取详细度描述
     * 
     * @return 详细度描述
     */
    public String getDetailLevelDescription() {
        if (detailLevel < 0.3) {
            return "简洁精炼";
        } else if (detailLevel < 0.7) {
            return "适度详细";
        } else {
            return "详尽全面";
        }
    }

    /**
     * 生成表达风格描述
     * 
     * @return 表达风格描述字符串
     */
    public String toDescription() {
        StringBuilder sb = new StringBuilder();
        sb.append("沟通风格: ").append(communicationStyle.getDisplayName());
        sb.append(" (").append(communicationStyle.getDescription()).append(")\n");
        sb.append("正式度: ").append(getFormalityDescription());
        sb.append(String.format(" (%.0f%%)\n", formality * 100));
        sb.append("详细度: ").append(getDetailLevelDescription());
        sb.append(String.format(" (%.0f%%)\n", detailLevel * 100));
        sb.append("表情风格: ").append(emojiStyle.getDisplayName()).append("\n");
        sb.append("幽默风格: ").append(humorStyle.getDisplayName());

        if (!catchphrases.isEmpty()) {
            sb.append("\n口头禅: ").append(String.join(", ", catchphrases));
        }

        if (!forbiddenExpressions.isEmpty()) {
            sb.append("\n禁忌表达: ").append(String.join(", ", forbiddenExpressions));
        }

        return sb.toString();
    }

    /**
     * 生成用于系统提示的表达风格描述
     * 
     * @return 系统提示格式的表达风格描述
     */
    public String toSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("沟通风格: ").append(communicationStyle.getDisplayName()).append("\n");
        sb.append(communicationStyle.getDescription()).append("\n\n");

        sb.append("语言特点:\n");
        sb.append("- 正式度: ").append(getFormalityDescription()).append("\n");
        sb.append("- 详细度: ").append(getDetailLevelDescription()).append("\n");
        sb.append("- 表情使用: ").append(emojiStyle.getDescription()).append("\n");
        sb.append("- 幽默风格: ").append(humorStyle.getDescription()).append("\n");

        if (!catchphrases.isEmpty()) {
            sb.append("\n常用口头禅: ").append(String.join(", ", catchphrases)).append("\n");
        }

        if (!forbiddenExpressions.isEmpty()) {
            sb.append("\n避免使用的表达: ").append(String.join(", ", forbiddenExpressions)).append("\n");
        }

        if (!languagePreferences.isEmpty()) {
            sb.append("\n语言偏好: ").append(String.join(", ", languagePreferences)).append("\n");
        }

        return sb.toString();
    }

    /**
     * 根据正式度获取适合的问候语
     * 
     * @return 问候语
     */
    public String getAppropriateGreeting() {
        if (formality >= 0.7) {
            return "您好，请问有什么可以为您效劳的？";
        } else if (formality >= 0.3) {
            return "你好！有什么我可以帮助你的吗？";
        } else {
            return "嗨！有什么需要帮忙的吗？";
        }
    }

    /**
     * 根据正式度获取适合的告别语
     * 
     * @return 告别语
     */
    public String getAppropriateFarewell() {
        if (formality >= 0.7) {
            return "感谢您的咨询，祝您工作顺利。";
        } else if (formality >= 0.3) {
            return "很高兴能帮到你，有问题随时找我！";
        } else {
            return "没问题，随时找我聊！";
        }
    }

    public CommunicationStyle getCommunicationStyle() {
        return communicationStyle;
    }

    public void setCommunicationStyle(CommunicationStyle communicationStyle) {
        this.communicationStyle = communicationStyle;
    }

    public double getFormality() {
        return formality;
    }

    public void setFormality(double formality) {
        this.formality = Math.max(0.0, Math.min(1.0, formality));
    }

    public double getDetailLevel() {
        return detailLevel;
    }

    public void setDetailLevel(double detailLevel) {
        this.detailLevel = Math.max(0.0, Math.min(1.0, detailLevel));
    }

    public List<String> getCatchphrases() {
        return catchphrases;
    }

    public void setCatchphrases(List<String> catchphrases) {
        this.catchphrases = catchphrases != null ? catchphrases : new ArrayList<>();
    }

    public List<String> getForbiddenExpressions() {
        return forbiddenExpressions;
    }

    public void setForbiddenExpressions(List<String> forbiddenExpressions) {
        this.forbiddenExpressions = forbiddenExpressions != null ? forbiddenExpressions : new ArrayList<>();
    }

    public EmojiStyle getEmojiStyle() {
        return emojiStyle;
    }

    public void setEmojiStyle(EmojiStyle emojiStyle) {
        this.emojiStyle = emojiStyle;
    }

    public HumorStyle getHumorStyle() {
        return humorStyle;
    }

    public void setHumorStyle(HumorStyle humorStyle) {
        this.humorStyle = humorStyle;
    }

    public List<String> getLanguagePreferences() {
        return languagePreferences;
    }

    public void setLanguagePreferences(List<String> languagePreferences) {
        this.languagePreferences = languagePreferences != null ? languagePreferences : new ArrayList<>();
    }

    public List<String> getSentencePatterns() {
        return sentencePatterns;
    }

    public void setSentencePatterns(List<String> sentencePatterns) {
        this.sentencePatterns = sentencePatterns != null ? sentencePatterns : new ArrayList<>();
    }
}
