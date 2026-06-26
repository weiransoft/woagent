package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.entity.SessionMessageEntity;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.repository.SessionMessageRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 上下文管理器
 * 负责对话历史管理和上下文构建
 * 
 * 核心功能：
 * 1. 对话历史管理 - 存储和管理多轮对话
 * 2. 上下文构建 - 构建完整的对话上下文
 * 3. 历史压缩 - 自动压缩过长的对话历史
 * 4. 会话隔离 - 支持多会话并行
 * 5. 数据库持久化 - 内存缓存(L1) + 数据库持久化(L2)
 */
@Component
public class ContextManager {

    private static final Logger log = LoggerFactory.getLogger(ContextManager.class);

    /**
     * 默认最大历史消息数
     */
    private static final int DEFAULT_MAX_HISTORY = 50;

    /**
     * 默认最大 Token 数
     */
    private static final int DEFAULT_MAX_TOKENS = 8000;

    /**
     * 消息角色类型常量
     */
    private static final String ROLE_USER = "USER";
    private static final String ROLE_ASSISTANT = "ASSISTANT";

    /**
     * 会话历史存储（一级缓存：内存）
     */
    private final Map<String, List<Message>> sessionHistories = new ConcurrentHashMap<>();

    /**
     * 会话元数据
     */
    private final Map<String, SessionMetadata> sessionMetadata = new ConcurrentHashMap<>();

    /**
     * 数据库持久化仓储
     */
    private final SessionMessageRepository sessionMessageRepository;

    /**
     * 异步持久化线程池
     * 使用守护线程，避免阻塞主线程
     */
    private final ExecutorService persistenceExecutor;

    /**
     * 最大历史消息数
     */
    private int maxHistory = DEFAULT_MAX_HISTORY;

    /**
     * 最大 Token 数
     */
    private int maxTokens = DEFAULT_MAX_TOKENS;

    /**
     * 构造方法，通过构造器注入依赖
     * 
     * @param sessionMessageRepository 会话消息仓储
     */
    public ContextManager(SessionMessageRepository sessionMessageRepository) {
        this.sessionMessageRepository = sessionMessageRepository;
        this.persistenceExecutor = Executors.newFixedThreadPool(2, new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(1);

            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "context-persistence-" + counter.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    /**
     * 添加用户消息到历史
     * @param sessionId 会话ID
     * @param content 消息内容
     */
    public void addUserMessage(String sessionId, String content) {
        addMessage(sessionId, new UserMessage(content), ROLE_USER);
    }

    /**
     * 响应式添加用户消息（异步不阻塞）
     *
     * @param sessionId 会话ID
     * @param content 消息内容
     * @return 完成的 Mono
     */
    public Mono<Void> addUserMessageReactive(String sessionId, String content) {
        return Mono.fromRunnable(() -> addUserMessage(sessionId, content))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    /**
     * 响应式添加助手消息（异步不阻塞）
     *
     * @param sessionId 会话ID
     * @param content 消息内容
     * @return 完成的 Mono
     */
    public Mono<Void> addAssistantMessageReactive(String sessionId, String content) {
        return Mono.fromRunnable(() -> addAssistantMessage(sessionId, content))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    /**
     * 响应式获取历史记录（异步不阻塞）
     *
     * @param sessionId 会话ID
     * @return 消息列表的 Mono
     */
    public Mono<List<Message>> getHistoryReactive(String sessionId) {
        return Mono.fromCallable(() -> getHistory(sessionId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 响应式获取最近历史记录
     *
     * @param sessionId 会话ID
     * @param n 条数
     * @return 消息列表的 Mono
     */
    public Mono<List<Message>> getRecentHistoryReactive(String sessionId, int n) {
        return Mono.fromCallable(() -> getRecentHistory(sessionId, n))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 响应式清空历史
     *
     * @param sessionId 会话ID
     * @return 完成的 Mono
     */
    public Mono<Void> clearHistoryReactive(String sessionId) {
        return Mono.fromRunnable(() -> clearHistory(sessionId))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    /**
     * 响应式压缩历史
     *
     * @param sessionId 会话ID
     * @return 完成的 Mono
     */
    public Mono<Void> compactHistoryReactive(String sessionId) {
        return Mono.fromRunnable(() -> compactHistory(sessionId))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    /**
     * 添加助手消息到历史
     * @param sessionId 会话ID
     * @param content 消息内容
     */
    public void addAssistantMessage(String sessionId, String content) {
        addMessage(sessionId, new AssistantMessage(content), ROLE_ASSISTANT);
    }

    /**
     * 添加消息到历史（内部方法，指定角色类型）
     *
     * @param sessionId 会话ID
     * @param message 消息
     * @param roleType 角色类型
     */
    private void addMessage(String sessionId, Message message, String roleType) {
        addMessageInternal(sessionId, message);

        // 异步持久化到数据库
        persistMessageAsync(sessionId, roleType, message.getContent());
    }

    /**
     * 添加消息到历史
     *
     * @param sessionId 会话ID
     * @param message 消息
     */
    @Observe(
            eventType = ObserverEvent.EventType.CONTEXT_ADD,
            message = "添加上下文消息: sessionId=#sessionId",
            recordParameters = true,
            recordDuration = false,
            source = "context-manager"
    )
    public void addMessage(String sessionId, Message message) {
        // 判断消息类型
        String roleType = (message instanceof UserMessage) ? ROLE_USER : ROLE_ASSISTANT;
        addMessageInternal(sessionId, message);

        // 异步持久化到数据库
        persistMessageAsync(sessionId, roleType, message.getContent());
    }

    /**
     * 添加消息到内存缓存（内部核心方法）
     *
     * @param sessionId 会话ID
     * @param message 消息
     */
    private void addMessageInternal(String sessionId, Message message) {
        List<Message> history = sessionHistories.computeIfAbsent(sessionId, k -> new ArrayList<>());
        history.add(message);

        // 更新元数据
        SessionMetadata metadata = sessionMetadata.computeIfAbsent(sessionId, k -> new SessionMetadata());
        metadata.incrementMessageCount();
        metadata.updateLastAccessTime();

        // 检查是否需要压缩
        if (history.size() > maxHistory) {
            compactHistory(sessionId);
        }

        log.debug("添加消息到会话 {}: 当前历史长度={}", sessionId, history.size());
    }

    /**
     * 获取会话历史
     * @param sessionId 会话ID
     * @return 消息列表
     */
    public List<Message> getHistory(String sessionId) {
        List<Message> history = sessionHistories.get(sessionId);
        return history != null ? Collections.unmodifiableList(history) : Collections.emptyList();
    }

    /**
     * 获取最近的 N 条消息
     * @param sessionId 会话ID
     * @param n 消息数量
     * @return 消息列表
     */
    public List<Message> getRecentHistory(String sessionId, int n) {
        List<Message> history = sessionHistories.get(sessionId);
        if (history == null || history.isEmpty()) {
            return Collections.emptyList();
        }
        
        int start = Math.max(0, history.size() - n);
        return new ArrayList<>(history.subList(start, history.size()));
    }

    /**
     * 构建上下文
     *
     * @param sessionId 会话ID
     * @param maxTokens 最大 Token 数
     * @return 构建的上下文
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "构建上下文: sessionId=#sessionId, maxTokens=#maxTokens",
            recordParameters = true,
            recordDuration = true,
            source = "context-manager"
    )
    public Mono<BuildContext> buildContext(String sessionId, int maxTokens) {
        return Mono.fromCallable(() -> {
            List<Message> history = getHistory(sessionId);
            List<Message> selectedMessages = new ArrayList<>();
            int totalTokens = 0;
            
            // 从最新的消息开始选择，直到达到 Token 限制
            for (int i = history.size() - 1; i >= 0; i--) {
                Message message = history.get(i);
                int messageTokens = estimateTokens(message.getContent());
                
                if (totalTokens + messageTokens <= maxTokens) {
                    selectedMessages.add(0, message);
                    totalTokens += messageTokens;
                } else {
                    break;
                }
            }
            
            BuildContext context = new BuildContext();
            context.setMessages(selectedMessages);
            context.setTotalTokens(totalTokens);
            context.setSessionId(sessionId);
            
            log.debug("构建上下文: sessionId={}, 消息数={}, tokens={}", 
                    sessionId, selectedMessages.size(), totalTokens);
            
            return context;
        });
    }

    /**
     * 压缩历史
     * @param sessionId 会话ID
     */
    public void compactHistory(String sessionId) {
        List<Message> history = sessionHistories.get(sessionId);
        if (history == null || history.size() <= maxHistory) {
            return;
        }
        
        // 保留最近的 maxHistory 条消息
        int removeCount = history.size() - maxHistory;
        List<Message> newHistory = new ArrayList<>(history.subList(removeCount, history.size()));
        sessionHistories.put(sessionId, newHistory);
        
        // 更新元数据
        SessionMetadata metadata = sessionMetadata.get(sessionId);
        if (metadata != null) {
            metadata.setCompactionCount(metadata.getCompactionCount() + 1);
        }
        
        log.info("压缩历史: sessionId={}, 移除消息数={}", sessionId, removeCount);
    }

    /**
     * 清除会话历史
     *
     * @param sessionId 会话ID
     */
    @Observe(
            eventType = ObserverEvent.EventType.CONTEXT_CLEAR,
            message = "清除会话历史: sessionId=#sessionId",
            recordParameters = true,
            recordDuration = false,
            source = "context-manager"
    )
    public void clearHistory(String sessionId) {
        sessionHistories.remove(sessionId);
        sessionMetadata.remove(sessionId);
        // 异步清除数据库中的会话数据
        CompletableFuture.runAsync(() -> {
            try {
                sessionMessageRepository.deleteBySessionId(sessionId);
                log.info("数据库会话历史已清除: sessionId={}", sessionId);
            } catch (Exception e) {
                log.error("清除数据库会话历史失败: sessionId={}, error={}", sessionId, e.getMessage());
            }
        }, persistenceExecutor);
        log.info("清除会话历史: sessionId={}", sessionId);
    }

    /**
     * 异步持久化单条消息到数据库
     * 
     * @param sessionId 会话ID
     * @param roleType 角色类型
     * @param content 消息内容
     */
    private void persistMessageAsync(String sessionId, String roleType, String content) {
        CompletableFuture.runAsync(() -> {
            try {
                int nextSequence = sessionMessageRepository.findMaxSequenceBySessionId(sessionId) + 1;
                SessionMessageEntity entity = SessionMessageEntity.create(sessionId, nextSequence, roleType, content);
                sessionMessageRepository.save(entity);
                log.debug("消息已持久化: sessionId={}, sequence={}, roleType={}", sessionId, nextSequence, roleType);
            } catch (Exception e) {
                log.error("异步持久化消息失败: sessionId={}, roleType={}, error={}", sessionId, roleType, e.getMessage());
            }
        }, persistenceExecutor);
    }

    /**
     * 保存整个会话到数据库
     * 将会话内存中的所有消息批量持久化
     *
     * @param sessionId 会话ID
     * @return 保存的消息数量
     */
    @Transactional
    public int saveSession(String sessionId) {
        List<Message> history = sessionHistories.get(sessionId);
        if (history == null || history.isEmpty()) {
            log.warn("会话 {} 无历史消息，跳过保存", sessionId);
            return 0;
        }

        int savedCount = 0;
        try {
            for (int i = 0; i < history.size(); i++) {
                Message message = history.get(i);
                String roleType = (message instanceof UserMessage) ? ROLE_USER : ROLE_ASSISTANT;
                SessionMessageEntity entity = SessionMessageEntity.create(sessionId, i + 1, roleType, message.getContent());
                sessionMessageRepository.save(entity);
                savedCount++;
            }
            log.info("会话 {} 已保存到数据库: {} 条消息", sessionId, savedCount);
        } catch (Exception e) {
            log.error("保存会话到数据库失败: sessionId={}, error={}", sessionId, e.getMessage(), e);
            throw new RuntimeException("保存会话失败: " + sessionId, e);
        }

        return savedCount;
    }

    /**
     * 从数据库加载会话历史到内存
     * 如果内存中已存在，则先清除再加载
     *
     * @param sessionId 会话ID
     * @return 加载的消息数量，如果会话不存在则返回0
     */
    public int loadSession(String sessionId) {
        try {
            List<SessionMessageEntity> entities = sessionMessageRepository.findBySessionIdOrderBySequence(sessionId);
            if (entities.isEmpty()) {
                log.debug("会话 {} 在数据库中没有消息记录", sessionId);
                return 0;
            }

            // 清除内存中的旧数据
            sessionHistories.remove(sessionId);
            sessionMetadata.remove(sessionId);

            List<Message> history = new ArrayList<>();
            SessionMetadata metadata = new SessionMetadata();
            metadata.incrementMessageCount();

            for (SessionMessageEntity entity : entities) {
                Message message;
                if (ROLE_USER.equals(entity.getRoleType())) {
                    message = new UserMessage(entity.getContent());
                } else {
                    message = new AssistantMessage(entity.getContent());
                }
                history.add(message);
            }

            metadata.setMessageCount(entities.size());
            metadata.updateLastAccessTime();

            sessionHistories.put(sessionId, history);
            sessionMetadata.put(sessionId, metadata);

            log.info("从数据库加载会话 {}: {} 条消息", sessionId, entities.size());
            return entities.size();
        } catch (Exception e) {
            log.error("从数据库加载会话失败: sessionId={}, error={}", sessionId, e.getMessage(), e);
            return 0;
        }
    }

    /**
     * 应用启动时加载所有历史会话
     * 通过 @PostConstruct 注解自动调用
     */
    @PostConstruct
    public void loadHistoricalSessions() {
        try {
            List<String> sessionIds = sessionMessageRepository.findDistinctSessionIds();
            if (sessionIds.isEmpty()) {
                log.info("数据库中没有历史会话记录");
                return;
            }

            int totalLoaded = 0;
            for (String sessionId : sessionIds) {
                int loaded = loadSession(sessionId);
                totalLoaded += loaded;
            }

            log.info("历史会话加载完成: {} 个会话, 共 {} 条消息", sessionIds.size(), totalLoaded);
        } catch (Exception e) {
            log.error("加载历史会话失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取会话数量
     * @return 会话数量
     */
    public int getSessionCount() {
        return sessionHistories.size();
    }

    /**
     * 获取会话元数据
     * @param sessionId 会话ID
     * @return 元数据
     */
    public SessionMetadata getMetadata(String sessionId) {
        return sessionMetadata.get(sessionId);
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

    /**
     * 设置最大历史消息数
     */
    public void setMaxHistory(int maxHistory) {
        this.maxHistory = maxHistory;
    }

    /**
     * 设置最大 Token 数
     */
    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    /**
     * 构建的上下文
     */
    public static class BuildContext {
        private String sessionId;
        private List<Message> messages;
        private int totalTokens;

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public List<Message> getMessages() {
            return messages;
        }

        public void setMessages(List<Message> messages) {
            this.messages = messages;
        }

        public int getTotalTokens() {
            return totalTokens;
        }

        public void setTotalTokens(int totalTokens) {
            this.totalTokens = totalTokens;
        }
    }

    /**
     * 会话元数据
     */
    public static class SessionMetadata {
        private long createdAt = System.currentTimeMillis();
        private long lastAccessTime = System.currentTimeMillis();
        private int messageCount = 0;
        private int compactionCount = 0;

        public long getCreatedAt() {
            return createdAt;
        }

        public long getLastAccessTime() {
            return lastAccessTime;
        }

        public void updateLastAccessTime() {
            this.lastAccessTime = System.currentTimeMillis();
        }

        public int getMessageCount() {
            return messageCount;
        }

        public void incrementMessageCount() {
            this.messageCount++;
        }

        public void setMessageCount(int messageCount) {
            this.messageCount = messageCount;
        }

        public int getCompactionCount() {
            return compactionCount;
        }

        public void setCompactionCount(int compactionCount) {
            this.compactionCount = compactionCount;
        }
    }
}
