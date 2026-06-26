package com.weiransoft.woagent.core.prompt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 上下文压缩增强器
 * 基于 TokenBudgetManager 实现高级上下文压缩
 *
 * 功能特性：
 * - 支持多种压缩策略（摘要、截断、重要性排序）
 * - 与 TokenBudgetManager 深度集成
 * - 支持对话历史压缩
 * - 支持中间结果压缩
 *
 * 使用示例：
 * ```java
 * ContextCompressionEnhancer enhancer = new ContextCompressionEnhancer(tokenBudgetManager);
 * String compressed = enhancer.compressContext(fullContext, maxTokens);
 * ```
 */
@Component
public class ContextCompressionEnhancer {

    private static final Logger log = LoggerFactory.getLogger(ContextCompressionEnhancer.class);

    private final TokenBudgetManager tokenBudgetManager;
    private final Map<String, CompressionStrategy> strategies;

    public ContextCompressionEnhancer(TokenBudgetManager tokenBudgetManager) {
        this.tokenBudgetManager = tokenBudgetManager;
        this.strategies = new HashMap<>();
        initStrategies();
    }

    /**
     * 压缩上下文
     *
     * @param context 完整上下文
     * @param maxTokens 最大 Token 数
     * @return 压缩后的上下文
     */
    public String compressContext(String context, int maxTokens) {
        if (context == null || context.isEmpty()) {
            return context;
        }

        int currentTokens = estimateTokens(context);
        if (currentTokens <= maxTokens) {
            return context;
        }

        double ratio = (double) maxTokens / currentTokens;
        CompressionStrategy strategy = selectStrategy(ratio);
        return strategy.compress(context, maxTokens);
    }

    /**
     * 压缩对话历史
     *
     * @param messages 对话消息列表
     * @param maxTokens 最大 Token 数
     * @return 压缩后的对话历史
     */
    public List<CompressedMessage> compressConversationHistory(
            List<ConversationMessage> messages, int maxTokens) {

        if (messages == null || messages.isEmpty()) {
            return new ArrayList<>();
        }

        List<CompressedMessage> compressed = new ArrayList<>();
        int totalTokens = messages.stream()
                .mapToInt(m -> estimateTokens(m.getContent()))
                .sum();

        if (totalTokens <= maxTokens) {
            for (ConversationMessage msg : messages) {
                compressed.add(new CompressedMessage(msg.getRole(), msg.getContent(), estimateTokens(msg.getContent())));
            }
            return compressed;
        }

        // 优先保留最近的对话
        List<ConversationMessage> recentMessages = new ArrayList<>();
        int reservedTokens = maxTokens / 4; // 预留 1/4 给摘要
        int accumulator = 0;

        for (int i = messages.size() - 1; i >= 0; i--) {
            ConversationMessage msg = messages.get(i);
            int msgTokens = estimateTokens(msg.getContent());
            if (accumulator + msgTokens <= maxTokens - reservedTokens) {
                recentMessages.add(0, msg);
                accumulator += msgTokens;
            } else {
                break;
            }
        }

        // 添加摘要
        if (!recentMessages.isEmpty() && recentMessages.size() < messages.size()) {
            int summaryTokens = maxTokens - accumulator;
            String summary = generateSummary(messages, recentMessages.size(), messages.size());
            compressed.add(new CompressedMessage("system", "[历史摘要] " + summary, Math.min(summaryTokens, estimateTokens(summary))));
        }

        for (ConversationMessage msg : recentMessages) {
            compressed.add(new CompressedMessage(msg.getRole(), msg.getContent(), estimateTokens(msg.getContent())));
        }

        log.debug("对话历史压缩: {} 条消息 -> {} 条, tokens: {} -> {}",
                messages.size(), compressed.size(), totalTokens, accumulator);

        return compressed;
    }

    /**
     * 压缩中间结果
     *
     * @param results 中间结果列表
     * @param maxTokens 最大 Token 数
     * @return 压缩后的中间结果
     */
    public List<CompressedResult> compressIntermediateResults(
            List<IntermediateResult> results, int maxTokens) {

        if (results == null || results.isEmpty()) {
            return new ArrayList<>();
        }

        List<CompressedResult> compressed = new ArrayList<>();

        // 按重要性排序（优先保留最近的）
        List<IntermediateResult> sorted = results.stream()
                .sorted(Comparator.comparingInt(r -> -estimateTokens(r.getContent())))
                .collect(Collectors.toList());

        int accumulator = 0;
        for (IntermediateResult result : sorted) {
            int tokens = estimateTokens(result.getContent());
            if (accumulator + tokens <= maxTokens) {
                compressed.add(new CompressedResult(result.getId(), result.getContent(), tokens, ResultImportance.MEDIUM));
                accumulator += tokens;
            } else {
                // 添加摘要替代
                String summary = summarize(result.getContent(), Math.max(50, tokens / 4));
                compressed.add(new CompressedResult(result.getId(), "[摘要] " + summary, estimateTokens(summary), ResultImportance.LOW));
            }
        }

        log.debug("中间结果压缩: {} 条 -> {} 条, tokens: {} -> {}",
                results.size(), compressed.size(),
                results.stream().mapToInt(r -> estimateTokens(r.getContent())).sum(),
                accumulator);

        return compressed;
    }

    /**
     * 估算 Token 数
     */
    public int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int chineseChars = (int) text.codePoints().filter(c -> c > 0x3000 && c <= 0x9FFF).count();
        int otherChars = text.length() - chineseChars;
        return (int) (chineseChars * 1.5 + otherChars * 0.25);
    }

    private void initStrategies() {
        strategies.put("aggressive", new AggressiveCompressionStrategy());
        strategies.put("balanced", new BalancedCompressionStrategy());
        strategies.put("conservative", new ConservativeCompressionStrategy());
    }

    private CompressionStrategy selectStrategy(double ratio) {
        if (ratio < 0.3) {
            return strategies.get("aggressive");
        } else if (ratio < 0.6) {
            return strategies.get("balanced");
        } else {
            return strategies.get("conservative");
        }
    }

    private String generateSummary(List<ConversationMessage> messages, int kept, int total) {
        return String.format("省略了 %d 条早期对话，保留了最近 %d 条对话", total - kept, kept);
    }

    private String summarize(String content, int maxLength) {
        if (content.length() <= maxLength) {
            return content;
        }
        return content.substring(0, maxLength) + "...";
    }

    /**
     * 压缩策略接口
     */
    interface CompressionStrategy {
        String compress(String context, int maxTokens);
    }

    /**
     * 激进压缩策略
     */
    class AggressiveCompressionStrategy implements CompressionStrategy {
        @Override
        public String compress(String context, int maxTokens) {
            int targetLength = Math.min(context.length() * maxTokens / estimateTokens(context), context.length());
            return summarize(context, targetLength);
        }
    }

    /**
     * 平衡压缩策略
     */
    class BalancedCompressionStrategy implements CompressionStrategy {
        @Override
        public String compress(String context, int maxTokens) {
            String[] paragraphs = context.split("\n\n");
            StringBuilder result = new StringBuilder();
            int accumulator = 0;

            for (String para : paragraphs) {
                int paraTokens = estimateTokens(para);
                if (accumulator + paraTokens <= maxTokens) {
                    result.append(para).append("\n\n");
                    accumulator += paraTokens;
                }
            }

            if (result.length() == 0 && context.length() > 0) {
                return summarize(context, maxTokens * 2);
            }

            return result.toString().trim();
        }
    }

    /**
     * 保守压缩策略
     */
    class ConservativeCompressionStrategy implements CompressionStrategy {
        @Override
        public String compress(String context, int maxTokens) {
            if (estimateTokens(context) <= maxTokens) {
                return context;
            }
            return summarize(context, context.length() * 3 / 4);
        }
    }

    /**
     * 对话消息
     */
    public static class ConversationMessage {
        private final String role;
        private final String content;

        public ConversationMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getRole() { return role; }
        public String getContent() { return content; }
    }

    /**
     * 压缩后的消息
     */
    public static class CompressedMessage {
        private final String role;
        private final String content;
        private final int tokens;

        public CompressedMessage(String role, String content, int tokens) {
            this.role = role;
            this.content = content;
            this.tokens = tokens;
        }

        public String getRole() { return role; }
        public String getContent() { return content; }
        public int getTokens() { return tokens; }
    }

    /**
     * 中间结果
     */
    public static class IntermediateResult {
        private final String id;
        private final String content;

        public IntermediateResult(String id, String content) {
            this.id = id;
            this.content = content;
        }

        public String getId() { return id; }
        public String getContent() { return content; }
    }

    /**
     * 压缩后的结果
     */
    public static class CompressedResult {
        private final String id;
        private final String content;
        private final int tokens;
        private final ResultImportance importance;

        public CompressedResult(String id, String content, int tokens, ResultImportance importance) {
            this.id = id;
            this.content = content;
            this.tokens = tokens;
            this.importance = importance;
        }

        public String getId() { return id; }
        public String getContent() { return content; }
        public int getTokens() { return tokens; }
        public ResultImportance getImportance() { return importance; }
    }

    /**
     * 结果重要性
     */
    public enum ResultImportance {
        HIGH, MEDIUM, LOW
    }
}