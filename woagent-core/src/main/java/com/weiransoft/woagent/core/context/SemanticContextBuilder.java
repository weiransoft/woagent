package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.memory.EmbeddingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 语义感知上下文构建器
 *
 * 核心功能：
 * 1. 基于语义相似度选择上下文消息
 * 2. 综合考虑位置权重（越近的消息权重越高）
 * 3. 综合考虑时间权重（最近访问的记忆权重越高）
 * 4. 支持 Token 数量限制
 *
 * 设计原理：
 * - 使用 EmbeddingService 计算消息的语义相似度
 * - 使用指数衰减的位置权重，越近的消息影响越大
 * - 支持与当前查询语义相关的历史消息优先保留
 *
 * @author Architect
 * @since 2026-03-29
 */
public class SemanticContextBuilder {

    private static final Logger log = LoggerFactory.getLogger(SemanticContextBuilder.class);

    /**
     * 默认位置衰减系数
     * 公式: weight = exp(-position * decayFactor)
     */
    private static final double DEFAULT_POSITION_DECAY = 0.1;

    /**
     * 默认时间衰减系数
     * 公式: weight = exp(-days * decayFactor)
     */
    private static final double DEFAULT_TIME_DECAY = 0.05;

    /**
     * 语义相似度权重
     */
    private static final double SEMANTIC_WEIGHT = 0.6;

    /**
     * 位置权重
     */
    private static final double POSITION_WEIGHT = 0.25;

    /**
     * 时间权重
     */
    private static final double TIME_WEIGHT = 0.15;

    /**
     * 嵌入服务
     */
    private final EmbeddingService embeddingService;

    /**
     * 位置衰减系数
     */
    private double positionDecay = DEFAULT_POSITION_DECAY;

    /**
     * 时间衰减系数
     */
    private double timeDecay = DEFAULT_TIME_DECAY;

    /**
     * 构造函数
     *
     * @param embeddingService 嵌入服务
     */
    public SemanticContextBuilder(EmbeddingService embeddingService) {
        if (embeddingService == null) {
            throw new IllegalArgumentException("EmbeddingService 不能为空");
        }
        this.embeddingService = embeddingService;
    }

    /**
     * 构建语义感知上下文
     *
     * @param query 当前查询
     * @param history 历史消息列表
     * @param maxTokens 最大 Token 限制
     * @return 筛选后的上下文消息列表
     */
    public List<Message> buildContext(String query, List<Message> history, int maxTokens) {
        if (history == null || history.isEmpty()) {
            log.debug("历史消息为空，返回空上下文");
            return Collections.emptyList();
        }

        if (query == null || query.isEmpty()) {
            log.debug("查询为空，返回基于位置的历史消息");
            return selectByPosition(history, maxTokens);
        }

        // 生成查询嵌入
        float[] queryEmbedding = embeddingService.generateEmbedding(query);
        if (queryEmbedding == null) {
            log.warn("无法生成查询嵌入，回退到基于位置的选择");
            return selectByPosition(history, maxTokens);
        }

        // 计算每条消息的综合得分
        List<ScoredMessage> scoredMessages = new ArrayList<>();
        int currentTokens = 0;

        for (int i = 0; i < history.size(); i++) {
            Message message = history.get(i);
            String content = message.getContent();

            if (content == null || content.isEmpty()) {
                continue;
            }

            int messageTokens = estimateTokens(content);

            // 计算语义相似度
            double semanticScore = calculateSemanticScore(content, queryEmbedding);

            // 计算位置权重（指数衰减）
            double positionScore = calculatePositionWeight(i, history.size());

            // 计算时间权重（假设越早的消息访问时间越早）
            double timeScore = calculateTimeWeight(history.size() - 1 - i);

            // 综合得分
            double totalScore = semanticScore * SEMANTIC_WEIGHT
                    + positionScore * POSITION_WEIGHT
                    + timeScore * TIME_WEIGHT;

            scoredMessages.add(new ScoredMessage(message, totalScore, messageTokens));

            currentTokens += messageTokens;
        }

        // 按得分降序排序
        scoredMessages.sort((a, b) -> Double.compare(b.score, a.score));

        // 选择消息直到达到 Token 限制
        List<Message> selectedMessages = new ArrayList<>();
        int totalTokens = 0;

        for (ScoredMessage sm : scoredMessages) {
            if (totalTokens + sm.tokens > maxTokens) {
                // 如果单个消息就超过限制，跳过
                if (selectedMessages.isEmpty()) {
                    log.debug("消息 {} 超过 Token 限制，跳过", sm.message.getContent().substring(0, Math.min(20, sm.message.getContent().length())));
                    continue;
                }
                break;
            }

            selectedMessages.add(sm.message);
            totalTokens += sm.tokens;
        }

        // 按原始顺序排序
        selectedMessages.sort((a, b) -> {
            int indexA = history.indexOf(a);
            int indexB = history.indexOf(b);
            return Integer.compare(indexA, indexB);
        });

        log.debug("语义上下文构建完成: 原始消息数={}, 选择消息数={}, tokens={}",
                history.size(), selectedMessages.size(), totalTokens);

        return selectedMessages;
    }

    /**
     * 基于位置选择消息（回退方案）
     */
    private List<Message> selectByPosition(List<Message> history, int maxTokens) {
        List<Message> selected = new ArrayList<>();
        int totalTokens = 0;

        // 从最新到最旧选择
        for (int i = history.size() - 1; i >= 0; i--) {
            Message message = history.get(i);
            String content = message.getContent();

            if (content == null || content.isEmpty()) {
                continue;
            }

            int messageTokens = estimateTokens(content);

            if (totalTokens + messageTokens > maxTokens) {
                break;
            }

            selected.add(0, message); // 保持原始顺序
            totalTokens += messageTokens;
        }

        return selected;
    }

    /**
     * 计算语义相似度
     */
    private double calculateSemanticScore(String content, float[] queryEmbedding) {
        try {
            float[] contentEmbedding = embeddingService.generateEmbedding(content);
            if (contentEmbedding == null) {
                return 0.0;
            }
            return embeddingService.similarity(queryEmbedding, contentEmbedding);
        } catch (Exception e) {
            log.warn("计算语义相似度失败: {}", e.getMessage());
            return 0.0;
        }
    }

    /**
     * 计算位置权重（指数衰减）
     *
     * 越近的消息权重越高，使用指数衰减：
     * weight = exp(-position * decayFactor)
     *
     * @param position 当前位置（0 表示最旧）
     * @param total 总消息数
     * @return 位置权重 (0-1)
     */
    private double calculatePositionWeight(int position, int total) {
        // 将位置归一化到 0-1 范围，position/total 越小表示越近
        double normalizedPosition = 1.0 - (double) position / total;
        // 使用指数衰减
        return Math.exp(-(1.0 - normalizedPosition) * positionDecay);
    }

    /**
     * 计算时间权重（指数衰减）
     *
     * 越早的消息权重越低：
     * weight = exp(-days * decayFactor)
     *
     * @param daysAgo 多少天前
     * @return 时间权重 (0-1)
     */
    private double calculateTimeWeight(int daysAgo) {
        return Math.exp(-daysAgo * timeDecay);
    }

    /**
     * 估算 Token 数量
     * 中文按 2 字符 = 1 Token，英文按 4 字符 = 1 Token
     */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int charCount = text.length();
        int chineseCount = (int) text.chars()
                .filter(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)
                .count();
        int englishCount = charCount - chineseCount;
        return (int) Math.ceil(englishCount / 4.0 + chineseCount / 2.0);
    }

    /**
     * 设置位置衰减系数
     *
     * @param decay 衰减系数，值越大衰减越快
     */
    public void setPositionDecay(double decay) {
        if (decay > 0) {
            this.positionDecay = decay;
        }
    }

    /**
     * 设置时间衰减系数
     *
     * @param decay 衰减系数，值越大衰减越快
     */
    public void setTimeDecay(double decay) {
        if (decay > 0) {
            this.timeDecay = decay;
        }
    }

    /**
     * 获取语义权重
     */
    public double getSemanticWeight() {
        return SEMANTIC_WEIGHT;
    }

    /**
     * 获取位置权重
     */
    public double getPositionWeight() {
        return POSITION_WEIGHT;
    }

    /**
     * 获取时间权重
     */
    public double getTimeWeight() {
        return TIME_WEIGHT;
    }

    /**
     * 得分消息包装类
     */
    private static class ScoredMessage {
        final Message message;
        final double score;
        final int tokens;

        ScoredMessage(Message message, double score, int tokens) {
            this.message = message;
            this.score = score;
            this.tokens = tokens;
        }
    }

    /**
     * 构建器模式
     */
    public static class Builder {
        private EmbeddingService embeddingService;
        private double positionDecay = DEFAULT_POSITION_DECAY;
        private double timeDecay = DEFAULT_TIME_DECAY;

        public Builder embeddingService(EmbeddingService embeddingService) {
            this.embeddingService = embeddingService;
            return this;
        }

        public Builder positionDecay(double decay) {
            this.positionDecay = decay;
            return this;
        }

        public Builder timeDecay(double decay) {
            this.timeDecay = decay;
            return this;
        }

        public SemanticContextBuilder build() {
            if (embeddingService == null) {
                throw new IllegalArgumentException("EmbeddingService 不能为空");
            }
            SemanticContextBuilder builder = new SemanticContextBuilder(embeddingService);
            builder.setPositionDecay(positionDecay);
            builder.setTimeDecay(timeDecay);
            return builder;
        }
    }

    /**
     * 创建构建器
     */
    public static Builder builder() {
        return new Builder();
    }
}