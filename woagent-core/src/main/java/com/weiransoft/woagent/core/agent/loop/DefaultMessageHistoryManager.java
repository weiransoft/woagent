package com.weiransoft.woagent.core.agent.loop;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 消息历史管理器默认实现
 *
 * 核心职责：管理对话历史，作为Agent Loop的唯一可信状态源
 *
 * 设计特点：
 * 1. 线程安全：使用CopyOnWriteArrayList
 * 2. 可压缩：支持LLM摘要压缩
 * 3. 可持久化：支持导入导出
 * 4. 可订阅：支持消息变化事件
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class DefaultMessageHistoryManager implements MessageHistoryManager {

    /**
     * 消息列表
     * 使用CopyOnWriteArrayList保证线程安全
     */
    private final List<Message> messages = new CopyOnWriteArrayList<>();

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 消息变化观察者列表
     */
    private final List<MessageObserver> observers = new CopyOnWriteArrayList<>();

    /**
     * ToolCall信息缓存
     * 用于追踪ToolCall和ToolResult的关联
     */
    private final Map<String, ToolCallInfo> toolCallInfoMap = new ConcurrentHashMap<>();

    /**
     * 构造函数
     */
    public DefaultMessageHistoryManager() {
        this.sessionId = UUID.randomUUID().toString();
    }

    @Override
    public void addUserMessage(String content) {
        UserMessage message = new UserMessage(content);
        messages.add(message);
        notifyObservers(message);
    }

    @Override
    public void addAssistantMessage(String content) {
        AssistantMessage message = new AssistantMessage(content);
        messages.add(message);
        notifyObservers(message);
    }

    @Override
    public void addToolMessage(String toolName, String result, String toolCallId) {
        String content = formatToolResult(toolName, result);
        AssistantMessage message = new AssistantMessage(content);
        messages.add(message);
        notifyObservers(message);
    }

    /**
     * 格式化工具结果为字符串
     */
    private String formatToolResult(String toolName, String result) {
        return String.format("[Tool: %s] %s", toolName, result);
    }

    @Override
    public void addSystemMessage(String content) {
        SystemMessage message = new SystemMessage(content);
        int insertIndex = findLastSystemMessageIndex() + 1;
        if (insertIndex >= messages.size()) {
            messages.add(message);
        } else {
            messages.add(insertIndex, message);
        }
        notifyObservers(message);
    }

    /**
     * 查找最后一个系统消息的索引
     */
    private int findLastSystemMessageIndex() {
        int lastIndex = -1;
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i) instanceof SystemMessage) {
                lastIndex = i;
            }
        }
        return lastIndex;
    }

    @Override
    public List<Message> getMessages() {
        return new ArrayList<>(messages);
    }

    @Override
    public List<Message> getRecentMessages(int count) {
        int size = messages.size();
        if (count >= size) {
            return new ArrayList<>(messages);
        }
        return new ArrayList<>(messages.subList(size - count, size));
    }

    @Override
    public String getSessionId() {
        return sessionId;
    }

    @Override
    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    @Override
    public String compress(String summaryPrompt) {
        if (messages.isEmpty()) {
            return "";
        }

        List<Message> messagesToSummarize = messages.stream()
                .filter(m -> !(m instanceof SystemMessage))
                .toList();

        if (messagesToSummarize.isEmpty()) {
            return "";
        }

        StringBuilder summary = new StringBuilder();
        summary.append("[历史摘要 - ").append(sessionId).append("]\n");

        for (Message msg : messagesToSummarize) {
            if (msg instanceof UserMessage um) {
                summary.append("用户: ").append(um.getContent()).append("\n");
            } else if (msg instanceof AssistantMessage am) {
                summary.append("助手: ").append(am.getContent()).append("\n");
            }
        }

        messages.clear();

        for (Message msg : messagesToSummarize) {
            if (msg instanceof SystemMessage) {
                messages.add(msg);
            }
        }

        SystemMessage summaryMessage = new SystemMessage(summary.toString());
        messages.add(summaryMessage);

        return summary.toString();
    }

    @Override
    public void clear() {
        messages.clear();
        toolCallInfoMap.clear();
    }

    @Override
    public int size() {
        return messages.size();
    }

    @Override
    public boolean isEmpty() {
        return messages.isEmpty();
    }

    @Override
    public Consumer<Boolean> subscribeToChanges(Consumer<Message> consumer) {
        MessageObserver observer = new MessageObserver(consumer);
        observers.add(observer);
        return subscribed -> observer.unsubscribe();
    }

    @Override
    public List<Message> export() {
        return new ArrayList<>(messages);
    }

    @Override
    public void importHistory(List<Message> importedMessages) {
        if (importedMessages != null && !importedMessages.isEmpty()) {
            messages.clear();
            messages.addAll(importedMessages);
        }
    }

    @Override
    public ToolCallInfo getToolCallInfo(String toolCallId) {
        return toolCallInfoMap.get(toolCallId);
    }

    @Override
    public void recordToolCall(String toolCallId, String toolName, String arguments) {
        ToolCallInfo info = new ToolCallInfo(toolCallId, toolName, arguments, System.currentTimeMillis());
        toolCallInfoMap.put(toolCallId, info);
    }

    /**
     * 通知观察者
     */
    private void notifyObservers(Message message) {
        for (MessageObserver observer : observers) {
            observer.onMessage(message);
        }
    }

    /**
     * 消息观察者
     */
    private static class MessageObserver {
        private final Consumer<Message> consumer;
        private boolean subscribed = true;

        MessageObserver(Consumer<Message> consumer) {
            this.consumer = consumer;
        }

        void onMessage(Message message) {
            if (subscribed) {
                consumer.accept(message);
            }
        }

        void unsubscribe() {
            this.subscribed = false;
        }
    }

    @Override
    public String toString() {
        return String.format("DefaultMessageHistoryManager{sessionId='%s', messageCount=%d}",
                sessionId, messages.size());
    }
}