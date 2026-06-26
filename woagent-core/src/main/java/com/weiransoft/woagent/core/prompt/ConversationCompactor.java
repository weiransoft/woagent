package com.weiransoft.woagent.core.prompt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话压缩器
 * 负责压缩对话历史，减少 Token 使用
 * 
 * 压缩策略：
 * - Minimal: 保留完整内容，不做压缩
 * - Light: 精简描述，保留核心特质
 * - Moderate: 简化描述，仅必要参数
 * - Aggressive: 仅保留核心标识
 */
@Component
public class ConversationCompactor {

    private static final Logger log = LoggerFactory.getLogger(ConversationCompactor.class);

    /**
     * 压缩对话历史
     * @param messages 原始消息列表
     * @param targetTokens 目标 Token 数
     * @param compressionLevel 压缩级别
     * @return 压缩后的消息列表
     */
    public List<Message> compactHistory(List<Message> messages, int targetTokens, 
                                        TaskType.CompressionLevel compressionLevel) {
        if (messages == null || messages.isEmpty()) {
            return messages;
        }

        int currentTokens = estimateTotalTokens(messages);
        if (currentTokens <= targetTokens) {
            return messages;
        }

        log.debug("开始压缩对话历史: 当前tokens={}, 目标tokens={}, 压缩级别={}", 
                currentTokens, targetTokens, compressionLevel);

        List<Message> compactedMessages;
        switch (compressionLevel) {
            case MINIMAL:
                compactedMessages = minimalCompact(messages, targetTokens);
                break;
            case LIGHT:
                compactedMessages = lightCompact(messages, targetTokens);
                break;
            case MODERATE:
                compactedMessages = moderateCompact(messages, targetTokens);
                break;
            case AGGRESSIVE:
                compactedMessages = aggressiveCompact(messages, targetTokens);
                break;
            default:
                compactedMessages = minimalCompact(messages, targetTokens);
        }

        int newTokens = estimateTotalTokens(compactedMessages);
        log.info("对话历史压缩完成: 原始tokens={}, 压缩后tokens={}, 节省={}%", 
                currentTokens, newTokens, (100 * (currentTokens - newTokens) / currentTokens));

        return compactedMessages;
    }

    /**
     * 最小压缩策略
     * 保留完整内容，仅移除最早的消息
     */
    private List<Message> minimalCompact(List<Message> messages, int targetTokens) {
        List<Message> result = new ArrayList<>();
        int totalTokens = 0;

        // 从最新消息开始保留
        for (int i = messages.size() - 1; i >= 0; i--) {
            Message message = messages.get(i);
            int messageTokens = estimateTokens(message.getContent());
            
            if (totalTokens + messageTokens <= targetTokens) {
                result.add(0, message);
                totalTokens += messageTokens;
            } else {
                break;
            }
        }

        return result;
    }

    /**
     * 轻度压缩策略
     * 精简描述，保留核心特质
     */
    private List<Message> lightCompact(List<Message> messages, int targetTokens) {
        List<Message> result = new ArrayList<>();
        int totalTokens = 0;

        // 保留第一条和最后几条消息的完整内容
        // 中间消息进行精简
        int keepFullCount = Math.min(3, messages.size() / 2);

        for (int i = 0; i < messages.size(); i++) {
            Message message = messages.get(i);
            Message processedMessage;

            // 保留开头和结尾的完整消息
            if (i < keepFullCount || i >= messages.size() - keepFullCount) {
                processedMessage = message;
            } else {
                // 中间消息进行精简
                processedMessage = simplifyMessage(message, 0.7);
            }

            int messageTokens = estimateTokens(message.getContent());
            if (totalTokens + messageTokens <= targetTokens) {
                result.add(processedMessage);
                totalTokens += messageTokens;
            }
        }

        return result;
    }

    /**
     * 适度压缩策略
     * 简化描述，仅保留必要参数
     */
    private List<Message> moderateCompact(List<Message> messages, int targetTokens) {
        List<Message> result = new ArrayList<>();
        int totalTokens = 0;

        // 保留第一条和最后一条消息
        // 中间消息进行摘要
        for (int i = 0; i < messages.size(); i++) {
            Message message = messages.get(i);
            Message processedMessage;

            if (i == 0 || i == messages.size() - 1) {
                processedMessage = message;
            } else {
                // 中间消息进行摘要
                processedMessage = summarizeMessage(message, 0.5);
            }

            int messageTokens = estimateTokens(message.getContent());
            if (totalTokens + messageTokens <= targetTokens) {
                result.add(processedMessage);
                totalTokens += messageTokens;
            }
        }

        return result;
    }

    /**
     * 激进压缩策略
     * 仅保留核心标识
     */
    private List<Message> aggressiveCompact(List<Message> messages, int targetTokens) {
        List<Message> result = new ArrayList<>();
        int totalTokens = 0;

        // 仅保留最后一条消息和关键摘要
        if (!messages.isEmpty()) {
            // 创建摘要消息
            String summary = createSummary(messages);
            Message summaryMessage = createSummaryMessage(summary, messages.get(0));
            
            int summaryTokens = estimateTokens(summaryMessage.getContent());
            if (summaryTokens <= targetTokens * 0.5) {
                result.add(summaryMessage);
                totalTokens += summaryTokens;
            }

            // 保留最后一条消息
            Message lastMessage = messages.get(messages.size() - 1);
            int lastTokens = estimateTokens(lastMessage.getContent());
            if (totalTokens + lastTokens <= targetTokens) {
                result.add(lastMessage);
            }
        }

        return result;
    }

    /**
     * 简化消息内容
     */
    private Message simplifyMessage(Message message, double keepRatio) {
        String content = message.getContent();
        if (content == null || content.isEmpty()) {
            return message;
        }

        int targetLength = (int) (content.length() * keepRatio);
        String simplified = truncatePreservingStructure(content, targetLength);
        
        return createMessageWithContent(message, simplified);
    }

    /**
     * 摘要消息内容
     */
    private Message summarizeMessage(Message message, double keepRatio) {
        String content = message.getContent();
        if (content == null || content.isEmpty()) {
            return message;
        }

        int targetLength = (int) (content.length() * keepRatio);
        String summarized = extractKeySentences(content, targetLength);
        
        return createMessageWithContent(message, summarized);
    }

    /**
     * 创建对话摘要
     */
    private String createSummary(List<Message> messages) {
        StringBuilder summary = new StringBuilder("[对话摘要] ");
        
        int userCount = 0;
        int assistantCount = 0;
        List<String> keyTopics = new ArrayList<>();

        for (Message message : messages) {
            String content = message.getContent();
            if (content == null) continue;

            if (message instanceof org.springframework.ai.chat.messages.UserMessage) {
                userCount++;
                // 提取关键词
                String[] words = content.split("\\s+");
                for (String word : words) {
                    if (word.length() > 3 && keyTopics.size() < 5) {
                        keyTopics.add(word);
                    }
                }
            } else if (message instanceof org.springframework.ai.chat.messages.AssistantMessage) {
                assistantCount++;
            }
        }

        summary.append("用户提问 ").append(userCount).append(" 次，")
               .append("助手回复 ").append(assistantCount).append(" 次");
        
        if (!keyTopics.isEmpty()) {
            summary.append("。主要话题：").append(String.join("、", keyTopics.subList(0, Math.min(3, keyTopics.size()))));
        }

        return summary.toString();
    }

    /**
     * 创建摘要消息
     */
    private Message createSummaryMessage(String summary, Message originalMessage) {
        return new org.springframework.ai.chat.messages.SystemMessage(summary);
    }

    /**
     * 截断文本但保留结构
     */
    private String truncatePreservingStructure(String text, int targetLength) {
        if (text.length() <= targetLength) {
            return text;
        }

        int lastPeriod = text.lastIndexOf('。', targetLength);
        int lastDot = text.lastIndexOf('.', targetLength);
        int cutPoint = Math.max(lastPeriod, lastDot);
        
        if (cutPoint > targetLength * 0.7) {
            return text.substring(0, cutPoint + 1) + "...";
        }

        return text.substring(0, targetLength) + "...";
    }

    /**
     * 提取关键句子
     */
    private String extractKeySentences(String text, int targetLength) {
        String[] sentences = text.split("[。！？.!?]");
        if (sentences.length <= 2) {
            return truncatePreservingStructure(text, targetLength);
        }

        StringBuilder result = new StringBuilder();
        int currentLength = 0;

        // 保留首尾句子
        for (int i = 0; i < sentences.length; i++) {
            String sentence = sentences[i].trim();
            if (i == 0 || i == sentences.length - 1) {
                if (currentLength + sentence.length() + 1 <= targetLength) {
                    if (result.length() > 0) {
                        result.append("。");
                    }
                    result.append(sentence);
                    currentLength += sentence.length() + 1;
                }
            }
        }

        return result.toString();
    }

    /**
     * 创建具有新内容的消息
     */
    private Message createMessageWithContent(Message original, String newContent) {
        if (original instanceof org.springframework.ai.chat.messages.UserMessage) {
            return new org.springframework.ai.chat.messages.UserMessage(newContent);
        } else if (original instanceof org.springframework.ai.chat.messages.AssistantMessage) {
            return new org.springframework.ai.chat.messages.AssistantMessage(newContent);
        } else if (original instanceof org.springframework.ai.chat.messages.SystemMessage) {
            return new org.springframework.ai.chat.messages.SystemMessage(newContent);
        }
        return original;
    }

    /**
     * 估算消息列表的总 Token 数
     */
    private int estimateTotalTokens(List<Message> messages) {
        int total = 0;
        for (Message message : messages) {
            total += estimateTokens(message.getContent());
        }
        return total;
    }

    /**
     * 估算 Token 数量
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
}
