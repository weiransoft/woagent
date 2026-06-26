package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * 自动摘要中间件
 * 负责监控对话历史的 token 数量，当达到阈值时自动摘要旧消息
 */
@Component
public class SummarizationMiddleware {

    private static final Logger log = LoggerFactory.getLogger(SummarizationMiddleware.class);

    /**
     * 默认 token 阈值
     */
    private static final int DEFAULT_TOKEN_THRESHOLD = 15564;

    /**
     * 默认保留消息数
     */
    private static final int DEFAULT_KEEP_MESSAGES = 10;

    /**
     * token 阈值
     */
    private int tokenThreshold = DEFAULT_TOKEN_THRESHOLD;

    /**
     * 保留消息数
     */
    private int keepMessages = DEFAULT_KEEP_MESSAGES;

    /**
     * 上下文管理器
     */
    @Resource
    private ContextManager contextManager;

    /**
     * 处理消息，检查是否需要摘要
     * @param sessionId 会话 ID
     * @param message 消息对象
     * @return 处理后的消息
     */
    public Mono<Message> processMessage(String sessionId, Message message) {
        return Mono.fromCallable(() -> {
            contextManager.addMessage(sessionId, message);
            
            // 检查是否需要摘要
            if (shouldSummarize(sessionId)) {
                summarize(sessionId);
            }
            
            return message;
        });
    }

    /**
     * 检查是否需要摘要
     * @param sessionId 会话 ID
     * @return 是否需要摘要
     */
    private boolean shouldSummarize(String sessionId) {
        List<Message> history = contextManager.getHistory(sessionId);
        int totalTokens = estimateTotalTokens(history);
        return totalTokens > tokenThreshold;
    }

    /**
     * 执行摘要
     * @param sessionId 会话 ID
     */
    private void summarize(String sessionId) {
        List<Message> history = contextManager.getHistory(sessionId);
        
        // 保留最近的 keepMessages 条消息
        int startIndex = Math.max(0, history.size() - keepMessages);
        List<Message> recentMessages = history.subList(startIndex, history.size());
        List<Message> oldMessages = history.subList(0, startIndex);
        
        // 生成旧消息的摘要
        String summary = generateSummary(oldMessages);
        
        // 构建摘要消息
        Message summaryMessage = new SystemMessage("对话摘要: " + summary);
        
        // 重建对话历史
        List<Message> newHistory = new ArrayList<>();
        newHistory.add(summaryMessage);
        newHistory.addAll(recentMessages);
        
        // 更新对话历史（使用现有 ContextManager 的方法）
        contextManager.clearHistory(sessionId);
        for (Message message : newHistory) {
            contextManager.addMessage(sessionId, message);
        }
        
        log.info("执行对话摘要: sessionId={}, 摘要前消息数={}, 摘要后消息数={}", 
                sessionId, history.size(), newHistory.size());
    }

    /**
     * 生成消息摘要
     * @param messages 消息列表
     * @return 摘要内容
     */
    private String generateSummary(List<Message> messages) {
        // 构建摘要请求
        StringBuilder prompt = new StringBuilder();
        prompt.append("请对以下对话进行摘要，保留关键信息和决策点:\n\n");
        
        for (Message message : messages) {
            prompt.append(message.getContent()).append("\n\n");
        }
        
        // 这里应该调用 LLM 生成摘要
        // 暂时返回简单的摘要，实际实现中需要集成 LLM
        return "对话内容包括：" + messages.size() + " 条消息，涵盖了多个主题的讨论。";
    }

    /**
     * 估算总 token 数
     * @param messages 消息列表
     * @return 总 token 数
     */
    private int estimateTotalTokens(List<Message> messages) {
        int total = 0;
        for (Message message : messages) {
            total += estimateTokens(message.getContent());
        }
        return total;
    }

    /**
     * 估算单个文本的 token 数
     * @param text 文本内容
     * @return token 数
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

    // getter 和 setter 方法

    public int getTokenThreshold() {
        return tokenThreshold;
    }

    public void setTokenThreshold(int tokenThreshold) {
        this.tokenThreshold = tokenThreshold;
    }

    public int getKeepMessages() {
        return keepMessages;
    }

    public void setKeepMessages(int keepMessages) {
        this.keepMessages = keepMessages;
    }
}
