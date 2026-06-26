package com.weiransoft.woagent.business.swarm.store;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.core.entity.ChatMessageEntity;
import com.weiransoft.woagent.core.entity.SubagentRunEntity;
import com.weiransoft.woagent.core.entity.SwarmEntity;
import com.weiransoft.woagent.core.entity.SwarmEventEntity;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import com.weiransoft.woagent.core.repository.ChatMessageJpaRepository;
import com.weiransoft.woagent.core.repository.SubagentRunJpaRepository;
import com.weiransoft.woagent.core.repository.SwarmEventJpaRepository;
import com.weiransoft.woagent.core.repository.SwarmJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * JPA 数据库存储实现
 * 使用关系型数据库存储 Swarm 数据
 * 
 * 功能特性：
 * - 持久化存储：数据存储在数据库中，支持重启恢复
 * - 事务支持：支持 Spring 事务管理
 * - 响应式支持：使用 Reactor 实现异步操作
 * 
 * 线程安全说明：
 * - 依赖 Spring Data JPA 的事务管理
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
@ReactiveJpaOperation
@SuppressWarnings("null")
public class JpaSwarmStore implements SwarmStore {

    private static final Logger logger = LoggerFactory.getLogger(JpaSwarmStore.class);

    private final SubagentRunJpaRepository runRepository;
    private final SwarmEventJpaRepository eventRepository;
    private final SwarmJpaRepository swarmRepository;
    private final ChatMessageJpaRepository chatMessageRepository;
    private final ObjectMapper objectMapper;

    /**
     * 构造方法
     * 
     * @param runRepository 运行 Repository
     * @param eventRepository 事件 Repository
     * @param swarmRepository 群组 Repository
     * @param chatMessageRepository 聊天消息 Repository
     */
    public JpaSwarmStore(
            SubagentRunJpaRepository runRepository,
            SwarmEventJpaRepository eventRepository,
            SwarmJpaRepository swarmRepository,
            ChatMessageJpaRepository chatMessageRepository) {
        this.runRepository = runRepository;
        this.eventRepository = eventRepository;
        this.swarmRepository = swarmRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.findAndRegisterModules();
    }

    // ==================== 运行管理 ====================

    @Override
    public Mono<Void> upsertRun(SubagentRun run, String owner, Instant startedAt) {
        return Mono.fromRunnable(() -> {
            SubagentRunEntity entity = toRunEntity(run);
            entity.setOwner(owner);
            if (startedAt != null) {
                entity.setStartedAt(startedAt);
            }
            runRepository.save(entity);
            logger.debug("存储运行: {}", run.getRunId());
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Optional<SubagentRun>> getRun(String runId) {
        return Mono.fromCallable(() -> {
            Optional<SubagentRunEntity> entity = runRepository.findById(runId);
            return entity.map(this::toSubagentRun);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<List<SubagentRun>> listRuns() {
        return Mono.fromCallable(() -> {
            List<SubagentRunEntity> entities = runRepository.findAll();
            return entities.stream().map(this::toSubagentRun).toList();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Void> deleteRun(String runId) {
        return Mono.fromRunnable(() -> {
            runRepository.deleteById(runId);
            eventRepository.deleteByRunId(runId);
            logger.debug("删除运行: {}", runId);
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Void> updateHeartbeat(String runId, Instant timestamp) {
        return Mono.fromRunnable(() -> {
            runRepository.findById(runId).ifPresent(entity -> {
                entity.setHeartbeat(timestamp);
                runRepository.save(entity);
            });
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Void> updateChildren(String runId, List<String> children) {
        return Mono.fromRunnable(() -> {
            runRepository.findById(runId).ifPresent(entity -> {
                try {
                    entity.setChildren(objectMapper.writeValueAsString(children));
                    runRepository.save(entity);
                } catch (JsonProcessingException e) {
                    logger.error("序列化子运行列表失败", e);
                }
            });
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Integer> sweepStaleInflight(Duration timeout) {
        return Mono.fromCallable(() -> {
            Instant threshold = Instant.now().minus(timeout);
            List<SubagentRunEntity> staleRuns = runRepository.findStaleRuns(threshold);
            int removed = staleRuns.size();
            
            for (SubagentRunEntity entity : staleRuns) {
                runRepository.deleteById(entity.getRunId());
                logger.debug("清理过期运行: {}", entity.getRunId());
            }
            
            if (removed > 0) {
                logger.info("清理过期运行: {} 个", removed);
            }
            return removed;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // ==================== 事件追踪 ====================

    @Override
    public Mono<Void> appendEvent(Instant timestamp, String runId, String kind, Map<String, Object> payload) {
        return Mono.fromRunnable(() -> {
            try {
                SwarmEventEntity entity = new SwarmEventEntity();
                entity.setRunId(runId);
                entity.setKind(kind);
                entity.setPayload(objectMapper.writeValueAsString(payload));
                entity.setTimestamp(timestamp != null ? timestamp : Instant.now());
                eventRepository.save(entity);
                logger.debug("追加事件: {} ({})", kind, runId);
            } catch (JsonProcessingException e) {
                logger.error("序列化事件数据失败", e);
            }
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<List<SwarmEvent>> listEvents(String runId, int limit) {
        return Mono.fromCallable(() -> {
            List<SwarmEventEntity> entities;
            if (runId != null) {
                entities = eventRepository.findByRunIdOrderByTimestamp(runId);
            } else {
                entities = eventRepository.findRecentEvents(limit);
            }
            
            return entities.stream()
                    .limit(limit)
                    .map(this::toSwarmEvent)
                    .toList();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // ==================== 群组管理 ====================

    @Override
    public Mono<Void> upsertSwarm(Swarm swarm) {
        return Mono.fromRunnable(() -> {
            SwarmEntity entity = toSwarmEntity(swarm);
            swarmRepository.save(entity);
            logger.debug("存储群组: {}", swarm.getSwarmId());
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<Optional<Swarm>> getSwarm(String swarmId) {
        return Mono.fromCallable(() -> {
            Optional<SwarmEntity> entity = swarmRepository.findById(swarmId);
            return entity.map(this::toSwarm);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<List<Swarm>> listSwarms() {
        return Mono.fromCallable(() -> {
            List<SwarmEntity> entities = swarmRepository.findAll();
            return entities.stream().map(this::toSwarm).toList();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Void> deleteSwarm(String swarmId) {
        return Mono.fromRunnable(() -> {
            swarmRepository.deleteById(swarmId);
            logger.debug("删除群组: {}", swarmId);
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    // ==================== 聊天消息 ====================

    @Override
    public Mono<Void> appendChatMessage(ChatMessage message) {
        return Mono.fromRunnable(() -> {
            ChatMessageEntity entity = toChatMessageEntity(message);
            chatMessageRepository.save(entity);
            logger.debug("追加聊天消息: {} ({})", 
                    message.getMessageType().getDisplayName(), message.getTaskId());
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    @Override
    public Mono<List<ChatMessage>> listChatMessages(String runId, String taskId, int limit) {
        return Mono.fromCallable(() -> {
            List<ChatMessageEntity> entities;
            
            if (runId != null && taskId != null) {
                entities = chatMessageRepository.findByRunIdAndTaskId(runId, taskId);
            } else if (runId != null) {
                entities = chatMessageRepository.findByRunIdOrderByTimestamp(runId);
            } else if (taskId != null) {
                entities = chatMessageRepository.findByTaskId(taskId);
            } else {
                entities = chatMessageRepository.findRecentMessages(limit);
            }
            
            return entities.stream()
                    .limit(limit)
                    .map(this::toChatMessage)
                    .toList();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // ==================== 转换方法 ====================

    /**
     * 将 SubagentRun 转换为 SubagentRunEntity
     */
    private SubagentRunEntity toRunEntity(SubagentRun run) {
        SubagentRunEntity entity = SubagentRunEntity.create(
                run.getRunId(), run.getAgentName(), run.getTask());
        
        entity.setParentId(run.getParentId());
        entity.setStatus(run.getStatus().name());
        entity.setOutput(run.getOutput());
        entity.setError(run.getError());
        entity.setCreatedAt(run.getCreatedAt());
        entity.setStartedAt(run.getStartedAt());
        entity.setCompletedAt(run.getCompletedAt());
        
        try {
            if (!run.getMetadata().isEmpty()) {
                entity.setMetadata(objectMapper.writeValueAsString(run.getMetadata()));
            }
            if (!run.getSteerMessages().isEmpty()) {
                entity.setSteerMessages(objectMapper.writeValueAsString(run.getSteerMessages()));
            }
        } catch (JsonProcessingException e) {
            logger.error("序列化运行数据失败", e);
        }
        
        return entity;
    }

    /**
     * 将 SubagentRunEntity 转换为 SubagentRun
     */
    private SubagentRun toSubagentRun(SubagentRunEntity entity) {
        SubagentRun run = new SubagentRun(entity.getAgentName(), entity.getTask(), entity.getParentId());
        
        // 设置状态
        switch (entity.getStatus()) {
            case "RUNNING":
                run.start();
                break;
            case "COMPLETED":
                run.complete(entity.getOutput());
                break;
            case "FAILED":
                run.fail(entity.getError());
                break;
            case "CANCELLED":
                run.cancel();
                break;
            default:
                // PENDING 状态
                break;
        }
        
        // 反序列化元数据
        try {
            if (entity.getMetadata() != null) {
                Map<String, Object> metadata = objectMapper.readValue(
                        entity.getMetadata(), new TypeReference<Map<String, Object>>() {});
                metadata.forEach(run::setMetadata);
            }
            if (entity.getSteerMessages() != null) {
                Map<String, String> steerMessages = objectMapper.readValue(
                        entity.getSteerMessages(), new TypeReference<Map<String, String>>() {});
                steerMessages.forEach(run::addSteerMessage);
            }
        } catch (JsonProcessingException e) {
            logger.error("反序列化运行数据失败", e);
        }
        
        return run;
    }

    /**
     * 将 Swarm 转换为 SwarmEntity
     */
    private SwarmEntity toSwarmEntity(Swarm swarm) {
        SwarmEntity entity = SwarmEntity.create(swarm.getSwarmId(), swarm.getName(), swarm.getDescription());
        
        try {
            if (!swarm.getAgents().isEmpty()) {
                entity.setAgents(objectMapper.writeValueAsString(swarm.getAgents()));
            }
            if (!swarm.getAttributes().isEmpty()) {
                entity.setAttributes(objectMapper.writeValueAsString(swarm.getAttributes()));
            }
            // 序列化聊天记录
            List<com.weiransoft.woagent.business.swarm.ChatMessage> chatHistory = swarm.getChatHistory();
            if (chatHistory != null && !chatHistory.isEmpty()) {
                List<Map<String, Object>> chatHistoryList = chatHistory.stream()
                        .map(msg -> {
                            Map<String, Object> msgMap = new HashMap<>();
                            msgMap.put("messageId", msg.getMessageId());
                            msgMap.put("senderId", msg.getSenderId());
                            msgMap.put("senderName", msg.getSenderName());
                            msgMap.put("content", msg.getContent());
                            msgMap.put("timestamp", msg.getTimestamp().toString());
                            msgMap.put("agentRole", msg.getAgentRole());
                            return msgMap;
                        })
                        .toList();
                entity.setChatHistory(objectMapper.writeValueAsString(chatHistoryList));
            }
        } catch (JsonProcessingException e) {
            logger.error("序列化群组数据失败", e);
        }
        
        return entity;
    }

    /**
     * 将 SwarmEntity 转换为 Swarm
     */
    private Swarm toSwarm(SwarmEntity entity) {
        Swarm swarm = new Swarm(entity.getSwarmId(), entity.getName(), entity.getDescription());
        
        try {
            if (entity.getAgents() != null) {
                Map<String, String> agents = objectMapper.readValue(
                        entity.getAgents(), new TypeReference<Map<String, String>>() {});
                agents.forEach(swarm::addAgent);
            }
            if (entity.getAttributes() != null) {
                Map<String, Object> attributes = objectMapper.readValue(
                        entity.getAttributes(), new TypeReference<Map<String, Object>>() {});
                attributes.forEach(swarm::setAttribute);
            }
            // 反序列化聊天记录
            if (entity.getChatHistory() != null) {
                List<Map<String, Object>> chatHistoryList = objectMapper.readValue(
                        entity.getChatHistory(), new TypeReference<List<Map<String, Object>>>() {});
                chatHistoryList.forEach(msgMap -> {
                    String senderId = (String) msgMap.get("senderId");
                    String senderName = (String) msgMap.get("senderName");
                    String content = (String) msgMap.get("content");
                    String agentRole = (String) msgMap.get("agentRole");
                    swarm.sendMessage(senderId, senderName, content, agentRole);
                });
            }
        } catch (JsonProcessingException e) {
            logger.error("反序列化群组数据失败", e);
        }
        
        return swarm;
    }

    /**
     * 将 SwarmEventEntity 转换为 SwarmEvent
     */
    private SwarmEvent toSwarmEvent(SwarmEventEntity entity) {
        Map<String, Object> payload = new HashMap<>();
        try {
            if (entity.getPayload() != null) {
                payload = objectMapper.readValue(
                        entity.getPayload(), new TypeReference<Map<String, Object>>() {});
            }
        } catch (JsonProcessingException e) {
            logger.error("反序列化事件数据失败", e);
        }
        
        return new SwarmEvent(entity.getRunId(), entity.getKind(), payload);
    }

    /**
     * 将 ChatMessage 转换为 ChatMessageEntity
     */
    private ChatMessageEntity toChatMessageEntity(ChatMessage message) {
        ChatMessageEntity entity = ChatMessageEntity.create(
                message.getMessageType().name(), message.getContent());
        
        entity.setRunId(message.getRunId());
        entity.setTaskId(message.getTaskId());
        entity.setSenderId(message.getAuthor());
        entity.setSenderName(message.getAuthor());
        entity.setTimestamp(message.getTimestamp());
        entity.setParentMessageId(message.getParentId());
        
        try {
            if (message.getMetadata() != null && !message.getMetadata().isEmpty()) {
                entity.setMetadata(objectMapper.writeValueAsString(message.getMetadata()));
            }
        } catch (JsonProcessingException e) {
            logger.error("序列化消息数据失败", e);
        }
        
        return entity;
    }

    /**
     * 将 ChatMessageEntity 转换为 ChatMessage
     */
    private ChatMessage toChatMessage(ChatMessageEntity entity) {
        ChatMessage message = new ChatMessage(
                entity.getRunId(),
                entity.getTaskId(),
                entity.getSenderId(),
                "agent",
                ChatMessage.ChatMessageType.valueOf(entity.getMessageType()),
                entity.getContent(),
                "en",
                entity.getParentMessageId());
        
        try {
            if (entity.getMetadata() != null) {
                Map<String, Object> metadata = objectMapper.readValue(
                        entity.getMetadata(), new TypeReference<Map<String, Object>>() {});
                metadata.forEach(message::setMetadata);
            }
        } catch (JsonProcessingException e) {
            logger.error("反序列化消息数据失败", e);
        }
        
        return message;
    }
}
