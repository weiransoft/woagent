package com.weiransoft.woagent.business.swarm.store;

import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 内存存储实现
 * 使用内存存储数据（开发/测试用）
 * 
 * 生产环境应使用 SwarmSqliteStore 或 SwarmJdbcStore
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 和 CopyOnWriteArrayList 保证线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class InMemorySwarmStore implements SwarmStore {

    private static final Logger logger = LoggerFactory.getLogger(InMemorySwarmStore.class);

    /**
     * 运行存储
     */
    private final Map<String, SubagentRun> runs;

    /**
     * 运行元数据
     */
    private final Map<String, RunMetadata> runMetadata;

    /**
     * 事件存储
     */
    private final List<SwarmEvent> events;

    /**
     * 群组存储
     */
    private final Map<String, Swarm> swarms;

    /**
     * 聊天消息存储
     */
    private final List<ChatMessage> chatMessages;

    /**
     * 构造方法
     */
    public InMemorySwarmStore() {
        this.runs = new ConcurrentHashMap<>();
        this.runMetadata = new ConcurrentHashMap<>();
        this.events = new CopyOnWriteArrayList<>();
        this.swarms = new ConcurrentHashMap<>();
        this.chatMessages = new CopyOnWriteArrayList<>();
    }

    // ==================== 运行管理 ====================

    @Override
    public Mono<Void> upsertRun(SubagentRun run, String owner, Instant startedAt) {
        return Mono.fromRunnable(() -> {
            runs.put(run.getRunId(), run);
            
            RunMetadata metadata = runMetadata.computeIfAbsent(
                    run.getRunId(), k -> new RunMetadata());
            metadata.setOwner(owner);
            metadata.setStartedAt(startedAt);
            metadata.setUpdatedAt(Instant.now());

            logger.debug("存储运行: {}", run.getRunId());
        });
    }

    @Override
    public Mono<Optional<SubagentRun>> getRun(String runId) {
        return Mono.just(Optional.ofNullable(runs.get(runId)));
    }

    @Override
    public Mono<List<SubagentRun>> listRuns() {
        return Mono.just(new ArrayList<>(runs.values()));
    }

    @Override
    public Mono<Void> deleteRun(String runId) {
        return Mono.fromRunnable(() -> {
            runs.remove(runId);
            runMetadata.remove(runId);
            logger.debug("删除运行: {}", runId);
        });
    }

    @Override
    public Mono<Void> updateHeartbeat(String runId, Instant timestamp) {
        return Mono.fromRunnable(() -> {
            RunMetadata metadata = runMetadata.get(runId);
            if (metadata != null) {
                metadata.setHeartbeat(timestamp);
            }
        });
    }

    @Override
    public Mono<Void> updateChildren(String runId, List<String> children) {
        return Mono.fromRunnable(() -> {
            RunMetadata metadata = runMetadata.get(runId);
            if (metadata != null) {
                metadata.setChildren(children);
            }
        });
    }

    @Override
    public Mono<Integer> sweepStaleInflight(Duration timeout) {
        return Mono.fromCallable(() -> {
            Instant threshold = Instant.now().minus(timeout);
            int removed = 0;

            Iterator<Map.Entry<String, RunMetadata>> iterator = 
                    runMetadata.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, RunMetadata> entry = iterator.next();
                RunMetadata metadata = entry.getValue();

                if (metadata.getHeartbeat() != null && 
                    metadata.getHeartbeat().isBefore(threshold)) {
                    String runId = entry.getKey();
                    runs.remove(runId);
                    iterator.remove();
                    removed++;
                    logger.debug("清理过期运行: {}", runId);
                }
            }

            if (removed > 0) {
                logger.info("清理过期运行: {} 个", removed);
            }
            return removed;
        });
    }

    // ==================== 事件追踪 ====================

    @Override
    public Mono<Void> appendEvent(Instant timestamp, String runId, 
                                   String kind, Map<String, Object> payload) {
        return Mono.fromRunnable(() -> {
            SwarmEvent event = new SwarmEvent(runId, kind, payload);
            events.add(event);
            logger.debug("追加事件: {} ({})", kind, runId);
        });
    }

    @Override
    public Mono<List<SwarmEvent>> listEvents(String runId, int limit) {
        return Mono.fromCallable(() -> {
            List<SwarmEvent> result = new ArrayList<>();
            int count = 0;

            // 倒序遍历获取最新事件
            for (int i = events.size() - 1; i >= 0 && count < limit; i--) {
                SwarmEvent event = events.get(i);
                if (runId == null || runId.equals(event.getRunId())) {
                    result.add(event);
                    count++;
                }
            }

            Collections.reverse(result);
            return result;
        });
    }

    // ==================== 群组管理 ====================

    @Override
    public Mono<Void> upsertSwarm(Swarm swarm) {
        return Mono.fromRunnable(() -> {
            swarms.put(swarm.getSwarmId(), swarm);
            logger.debug("存储群组: {}", swarm.getSwarmId());
        });
    }

    @Override
    public Mono<Optional<Swarm>> getSwarm(String swarmId) {
        return Mono.just(Optional.ofNullable(swarms.get(swarmId)));
    }

    @Override
    public Mono<List<Swarm>> listSwarms() {
        return Mono.just(new ArrayList<>(swarms.values()));
    }

    @Override
    public Mono<Void> deleteSwarm(String swarmId) {
        return Mono.fromRunnable(() -> {
            swarms.remove(swarmId);
            logger.debug("删除群组: {}", swarmId);
        });
    }

    // ==================== 聊天消息 ====================

    @Override
    public Mono<Void> appendChatMessage(ChatMessage message) {
        return Mono.fromRunnable(() -> {
            chatMessages.add(message);
            logger.debug("追加聊天消息: {} ({})", 
                    message.getMessageType().getDisplayName(), message.getTaskId());
        });
    }

    @Override
    public Mono<List<ChatMessage>> listChatMessages(String runId, String taskId, int limit) {
        return Mono.fromCallable(() -> {
            List<ChatMessage> result = new ArrayList<>();
            int count = 0;

            // 倒序遍历获取最新消息
            for (int i = chatMessages.size() - 1; i >= 0 && count < limit; i--) {
                ChatMessage msg = chatMessages.get(i);

                boolean match = true;
                if (runId != null && !runId.equals(msg.getRunId())) {
                    match = false;
                }
                if (taskId != null && !taskId.equals(msg.getTaskId())) {
                    match = false;
                }

                if (match) {
                    result.add(msg);
                    count++;
                }
            }

            Collections.reverse(result);
            return result;
        });
    }

    /**
     * 获取存储统计
     * 
     * @return 统计信息
     */
    public StoreStats getStats() {
        StoreStats stats = new StoreStats();
        stats.setRunCount(runs.size());
        stats.setEventCount(events.size());
        stats.setSwarmCount(swarms.size());
        stats.setChatMessageCount(chatMessages.size());
        return stats;
    }

    /**
     * 清空所有数据
     */
    public void clear() {
        runs.clear();
        runMetadata.clear();
        events.clear();
        swarms.clear();
        chatMessages.clear();
        logger.info("清空所有存储数据");
    }

    /**
     * 运行元数据类
     */
    private static class RunMetadata {
        private Instant heartbeat;
        private List<String> children = new ArrayList<>();

        public void setOwner(String owner) { }
        public void setStartedAt(Instant startedAt) { }
        public void setUpdatedAt(Instant updatedAt) { }
        public Instant getHeartbeat() { return heartbeat; }
        public void setHeartbeat(Instant heartbeat) { this.heartbeat = heartbeat; }
        public void setChildren(List<String> children) { }
    }

    /**
     * 存储统计类
     */
    public static class StoreStats {
        private int runCount;
        private int eventCount;
        private int swarmCount;
        private int chatMessageCount;

        public int getRunCount() { return runCount; }
        public void setRunCount(int runCount) { this.runCount = runCount; }
        public int getEventCount() { return eventCount; }
        public void setEventCount(int eventCount) { this.eventCount = eventCount; }
        public int getSwarmCount() { return swarmCount; }
        public void setSwarmCount(int swarmCount) { this.swarmCount = swarmCount; }
        public int getChatMessageCount() { return chatMessageCount; }
        public void setChatMessageCount(int chatMessageCount) { this.chatMessageCount = chatMessageCount; }
    }
}
