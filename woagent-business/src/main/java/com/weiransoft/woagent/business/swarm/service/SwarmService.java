package com.weiransoft.woagent.business.swarm.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.business.swarm.consensus.VotingConsensus;
import com.weiransoft.woagent.core.entity.ChatMessageEntity;
import com.weiransoft.woagent.core.repository.ChatMessageJpaRepository;
import com.weiransoft.woagent.business.swarm.workflow.Workflow;
import com.weiransoft.woagent.business.swarm.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.swarm.workflow.WorkflowEngine.PhaseTransition;
import com.weiransoft.woagent.core.entity.SwarmEntity;
import com.weiransoft.woagent.core.repository.SwarmJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 智能体群组服务
 * 集成 SwarmManager、WorkflowEngine、ConsensusManager、AgentCommunication
 * 提供完整的 Swarm 业务逻辑
 */
@Service
public class SwarmService {

    private static final Logger logger = LoggerFactory.getLogger(SwarmService.class);

    /**
     * 智能体群组管理器
     */
    private final SwarmManager swarmManager;

    /**
     * 工作流引擎
     */
    private final WorkflowEngine swarmWorkflowEngine;

    /**
     * 投票共识管理器
     */
    private final VotingConsensus votingConsensus;

    /**
     * 群组数据仓库
     */
    private final SwarmJpaRepository swarmRepository;

    /**
     * Swarm 数据存储
     */
    private final ChatMessageJpaRepository chatMessageRepository;

    /**
     * 群组缓存最大容量
     */
    private static final long SWARM_CACHE_MAX_SIZE = 1000;

    /**
     * 群组缓存过期时间（分钟）
     */
    private static final long SWARM_CACHE_EXPIRE_MINUTES = 10;

    /**
     * JSON 对象映射器（线程安全，全局复用）
     */
    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 群组缓存（使用 Caffeine 实现，带最大容量和过期时间限制）
     */
    private final Cache<String, Swarm> swarmCache;

    /**
     * 构造方法
     */
    public SwarmService(
            SwarmManager swarmManager,
            @org.springframework.beans.factory.annotation.Qualifier("swarmWorkflowEngine") WorkflowEngine swarmWorkflowEngine,
            VotingConsensus votingConsensus,
            SwarmJpaRepository swarmRepository,
            ChatMessageJpaRepository chatMessageRepository) {
        this.swarmManager = swarmManager;
        this.swarmWorkflowEngine = swarmWorkflowEngine;
        this.votingConsensus = votingConsensus;
        this.swarmRepository = swarmRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.swarmCache = Caffeine.newBuilder()
                .maximumSize(SWARM_CACHE_MAX_SIZE)
                .expireAfterAccess(SWARM_CACHE_EXPIRE_MINUTES, TimeUnit.MINUTES)
                .build();
    }

    // ==================== 群组管理 ====================

    /**
     * 创建智能体群组
     * 
     * @param swarmId 群组 ID（可选，为空则自动生成）
     * @param name 群组名称
     * @param description 群组描述
     * @param workspaceId 工作空间 ID
     * @param createdBy 创建者 ID
     * @return 智能体群组 Mono
     */
    @Transactional
    public Mono<Swarm> createSwarm(
            String swarmId,
            String name,
            String description,
            String workspaceId,
            String createdBy) {
        return Mono.fromCallable(() -> {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("群组名称不能为空");
            }
            if (workspaceId == null || workspaceId.trim().isEmpty()) {
                throw new IllegalArgumentException("工作空间ID不能为空");
            }

            String finalSwarmId = (swarmId != null && !swarmId.trim().isEmpty()) ? swarmId : UUID.randomUUID().toString();

            // 创建领域模型
            Swarm swarm = new Swarm(finalSwarmId, name, description);

            // 保存到数据库
            SwarmEntity entity = toEntity(swarm);
            entity.setWorkspaceId(workspaceId);
            entity.setCreatedBy(createdBy);
            entity = swarmRepository.save(entity);

            // 添加到缓存和管理器
            swarmCache.put(finalSwarmId, swarm);

            logger.info("创建智能体群组：{} ({})", name, finalSwarmId);
            return swarm;
        });
    }

    /**
     * 获取智能体群组
     * 
     * @param swarmId 群组 ID
     * @return 智能体群组 Mono
     */
    public Mono<Swarm> getSwarm(String swarmId) {
        return Mono.justOrEmpty(swarmCache.getIfPresent(swarmId))
                .switchIfEmpty(
                    Mono.fromCallable(() -> {
                        Swarm swarm = swarmRepository.findById(swarmId)
                                .map(this::toDomain)
                                .orElse(null);
                        if (swarm != null) {
                            swarmCache.put(swarmId, swarm);
                        }
                        return swarm;
                    })
                );
    }

    /**
     * 获取所有智能体群组
     * 
     * @return 智能体群组列表 Flux
     */
    public Flux<Swarm> getAllSwarms() {
        return Flux.fromIterable(swarmCache.asMap().values())
                .concatWith(
                    Flux.fromStream(
                        swarmRepository.findAll().stream()
                                .filter(e -> !swarmCache.asMap().containsKey(e.getSwarmId()))
                                .map(this::toDomain)
                    )
                );
    }

    /**
     * 更新智能体群组
     * 
     * @param swarm 智能体群组
     * @return 是否成功 Mono
     */
    @Transactional
    public Mono<Boolean> updateSwarm(Swarm swarm) {
        return Mono.fromCallable(() -> {
            if (swarm == null || swarm.getSwarmId() == null) {
                return false;
            }

            // 更新数据库
            SwarmEntity entity = toEntity(swarm);
            entity.touch();
            swarmRepository.save(entity);

            // 更新缓存
            swarmCache.put(swarm.getSwarmId(), swarm);

            logger.debug("更新智能体群组：{}", swarm.getSwarmId());
            return true;
        });
    }

    /**
     * 删除智能体群组
     * 
     * @param swarmId 群组 ID
     * @return 是否成功 Mono
     */
    @Transactional
    public Mono<Boolean> deleteSwarm(String swarmId) {
        return Mono.fromCallable(() -> {
            swarmCache.invalidate(swarmId);

            // 从数据库删除
            swarmRepository.deleteById(swarmId);

            logger.info("删除智能体群组：{}", swarmId);
            return true;
        });
    }

    // ==================== 智能体管理 ====================

    /**
     * 向群组添加智能体
     * 
     * @param swarmId 群组 ID
     * @param agentId 智能体 ID
     * @param role 角色
     * @return 是否成功 Mono
     */
    @Transactional
    public Mono<Boolean> addAgentToSwarm(String swarmId, String agentId, String role) {
        return getSwarm(swarmId)
                .flatMap(swarm -> {
                    swarm.addAgent(agentId, role);
                    
                    // 同步到数据库
                    SwarmEntity entity = toEntity(swarm);
                    entity.touch();
                    swarmRepository.save(entity);
                    
                    logger.info("添加智能体到群组：{} -> {} (角色：{})", 
                            agentId, swarm.getName(), role);
                    return Mono.just(true);
                })
                .defaultIfEmpty(false);
    }

    /**
     * 从群组移除智能体
     * 
     * @param swarmId 群组 ID
     * @param agentId 智能体 ID
     * @return 是否成功 Mono
     */
    @Transactional
    public Mono<Boolean> removeAgentFromSwarm(String swarmId, String agentId) {
        return getSwarm(swarmId)
                .flatMap(swarm -> {
                    swarm.removeAgent(agentId);
                    
                    // 同步到数据库
                    SwarmEntity entity = toEntity(swarm);
                    entity.touch();
                    swarmRepository.save(entity);
                    
                    logger.info("从群组移除智能体：{} <- {}", swarm.getName(), agentId);
                    return Mono.just(true);
                })
                .defaultIfEmpty(false);
    }

    /**
     * 获取群组中的智能体列表
     * 
     * @param swarmId 群组 ID
     * @return 智能体角色映射 Mono
     */
    public Mono<Map<String, String>> getSwarmAgents(String swarmId) {
        return getSwarm(swarmId)
                .map(Swarm::getAgents)
                .defaultIfEmpty(new HashMap<>());
    }

    // ==================== 工作流管理 ====================

    /**
     * 获取工作流状态
     * 
     * @param workflowId 工作流 ID
     * @return 工作流 Mono
     */
    public Mono<Workflow> getWorkflowStatus(String workflowId) {
        return swarmWorkflowEngine.getWorkflow(workflowId);
    }

    /**
     * 推进工作流到下一阶段
     * 
     * @param workflowId 工作流 ID
     * @param deliverableList 交付物列表
     * @return 阶段转换 Mono
     */
    public Mono<PhaseTransition> advanceWorkflow(String workflowId, List<com.weiransoft.woagent.business.swarm.workflow.Deliverable> deliverableList) {
        return swarmWorkflowEngine.advancePhase(workflowId, deliverableList);
    }

    // ==================== 通信机制 ====================

    /**
     * 在群组中发送消息
     * 
     * @param swarmId 群组 ID
     * @param senderId 发送者 ID
     * @param senderName 发送者名称
     * @param content 消息内容
     * @param agentRole 发送者角色
     * @return 消息 ID Mono
     */
    public Mono<String> sendMessage(
            String swarmId,
            String senderId,
            String senderName,
            String content,
            String agentRole) {
        logger.debug("SwarmService.sendMessage 开始执行: swarmId={}, senderId={}", swarmId, senderId);

        if (swarmId == null || swarmId.trim().isEmpty()) {
            return Mono.error(new IllegalArgumentException("群组ID不能为空"));
        }
        if (content == null || content.trim().isEmpty()) {
            return Mono.error(new IllegalArgumentException("消息内容不能为空"));
        }

        Swarm swarm = swarmCache.getIfPresent(swarmId);
        if (swarm == null) {
            logger.debug("SwarmService.sendMessage: 缓存未命中，尝试从数据库加载: {}", swarmId);
            SwarmEntity entity = swarmRepository.findById(swarmId).orElse(null);
            if (entity != null) {
                swarm = toDomain(entity);
                swarmCache.put(swarmId, swarm);
            }
        }

        if (swarm == null) {
            logger.warn("SwarmService.sendMessage: 群组不存在: {}", swarmId);
            return Mono.error(new IllegalArgumentException("群组不存在: " + swarmId));
        }

        String messageId = swarm.sendMessage(senderId, senderName, content, agentRole);
        logger.debug("SwarmService.sendMessage: 消息已创建于Swarm, messageId={}", messageId);

        try {
            ChatMessageEntity entity = ChatMessageEntity.create("AGENT_MESSAGE", content);
            entity.setSenderId(senderId);
            entity.setSenderName(senderName);
            entity.setRunId(swarmId);

            ChatMessageEntity saved = chatMessageRepository.save(entity);
            logger.debug("SwarmService.sendMessage: 消息已持久化到数据库, dbId={}", saved.getMessageId());
        } catch (Exception e) {
            logger.error("SwarmService.sendMessage: 保存消息到数据库失败: {}", e.getMessage(), e);
            return Mono.error(new RuntimeException("消息持久化失败", e));
        }

        return Mono.just(messageId);
    }

    /**
     * 获取群组聊天历史
     * 优先从数据库读取，确保重启后历史记录可恢复
     *
     * @param swarmId 群组 ID
     * @return 聊天消息列表 Mono
     */
    public Mono<List<com.weiransoft.woagent.business.swarm.ChatMessage>> getChatHistory(String swarmId) {
        if (swarmId == null || swarmId.trim().isEmpty()) {
            return Mono.just(Collections.emptyList());
        }
        return Mono.fromCallable(() -> {
            List<ChatMessageEntity> entities = chatMessageRepository.findByRunIdOrderByTimestamp(swarmId);
            if (entities == null || entities.isEmpty()) {
                return Collections.emptyList();
            }
            return entities.stream()
                    .filter(Objects::nonNull)
                    .map(entity -> new com.weiransoft.woagent.business.swarm.ChatMessage(
                        entity.getMessageId(),
                        entity.getSenderId(),
                        entity.getSenderName(),
                        entity.getContent(),
                        entity.getTimestamp(),
                        entity.getMessageType()
                    ))
                    .collect(Collectors.toList());
        });
    }

    // ==================== 共识决策 ====================

    /**
     * 发起投票
     * 
     * @param swarmId 群组 ID
     * @param topic 投票主题
     * @param description 投票描述
     * @param options 选项列表
     * @param strategy 投票策略
     * @param timeoutSeconds 超时时间（秒）
     * @return 投票会话 Mono
     */
    public Mono<VotingConsensus.VotingSession> proposeVote(
            String swarmId,
            String topic,
            String description,
            List<String> options,
            VotingConsensus.VotingStrategy strategy,
            Long timeoutSeconds) {
        return getSwarm(swarmId)
                .flatMap(swarm -> {
                    List<String> voters = new ArrayList<>(swarm.getAgents().keySet());
                    
                    // 创建投票会话
                    String sessionId = UUID.randomUUID().toString();
                    return votingConsensus.createSession(sessionId, topic, options, voters, strategy, 0.5)
                            .doOnNext(session -> 
                                logger.info("发起投票：{} (群组：{})", topic, swarmId)
                            );
                });
    }

    /**
     * 投票
     * 
     * @param sessionId 投票会话 ID
     * @param agentId 智能体 ID
     * @param candidate 候选选项
     * @param reason 投票理由
     * @param weight 权重（可选）
     * @return 是否成功 Mono
     */
    public Mono<Boolean> castVote(
            String sessionId,
            String agentId,
            String candidate,
            String reason,
            Double weight) {
        return votingConsensus.castVote(sessionId, agentId, candidate, reason != null ? reason : "")
                .map(vote -> {
                    logger.info("智能体 {} 投票：{} (会话：{})", 
                            agentId, candidate, sessionId);
                    return true;
                });
    }

    /**
     * 获取投票结果
     * 
     * @param sessionId 投票会话 ID
     * @return 投票会话 Mono
     */
    public Mono<VotingConsensus.VotingSession> getVoteResult(String sessionId) {
        return votingConsensus.getSession(sessionId);
    }

    // ==================== 子代理管理 ====================

    /**
     * 生成子代理
     * 
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父运行 ID
     * @return 运行 ID Mono
     */
    @SuppressWarnings("deprecation")
    public Mono<String> spawnSubagent(
            String agentName,
            String task,
            String parentId) {
        return swarmManager.spawn(agentName, task, parentId);
    }

    /**
     * 获取子代理运行状态
     * 
     * @param runId 运行 ID
     * @return 子代理运行 Mono
     */
    public Mono<SubagentRun> getSubagentRun(String runId) {
        return swarmManager.get(runId);
    }

    /**
     * 列出所有子代理运行
     * 
     * @return 子代理运行列表 Flux
     */
    public Flux<SubagentRun> listSubagentRuns() {
        return swarmManager.list();
    }

    /**
     * 等待子代理完成
     * 
     * @param runId 运行 ID
     * @param timeout 超时时间
     * @return 子代理运行 Mono
     */
    public Mono<SubagentRun> waitSubagent(String runId, Duration timeout) {
        return swarmManager.wait(runId, timeout);
    }

    /**
     * 终止子代理
     * 
     * @param runId 运行 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> killSubagent(String runId) {
        return swarmManager.kill(runId);
    }

    // ==================== 数据转换 ====================

    /**
     * 将领域模型转换为实体
     */
    private SwarmEntity toEntity(Swarm swarm) {
        SwarmEntity entity = SwarmEntity.create(
                swarm.getSwarmId(),
                swarm.getName(),
                swarm.getDescription()
        );
        
        try {
            // 使用 JSON 序列化 Map
            entity.setAgents(objectMapper.writeValueAsString(swarm.getAgents()));
            entity.setAttributes(objectMapper.writeValueAsString(swarm.getAttributes()));
            
            // 转换聊天历史为 JSON
            List<Map<String, Object>> chatHistoryList = swarm.getChatHistory().stream()
                    .map(this::chatMessageToMap)
                    .collect(Collectors.toList());
            entity.setChatHistory(objectMapper.writeValueAsString(chatHistoryList));
        } catch (Exception e) {
            logger.error("序列化 Swarm 数据失败", e);
            throw new RuntimeException("序列化失败", e);
        }
        
        entity.setStatus("ACTIVE");
        
        return entity;
    }

    /**
     * 将实体转换为领域模型
     */
    private Swarm toDomain(SwarmEntity entity) {
        Swarm swarm = new Swarm(
                entity.getSwarmId(),
                entity.getName(),
                entity.getDescription()
        );
        
        try {
            // 反序列化 JSON
            if (entity.getAgents() != null) {
                Map<String, String> agents = objectMapper.readValue(
                        entity.getAgents(),
                        new TypeReference<Map<String, String>>() {}
                );
                if (agents != null) {
                    agents.forEach(swarm::addAgent);
                }
            }
            
            if (entity.getAttributes() != null) {
                Map<String, Object> attributes = objectMapper.readValue(
                        entity.getAttributes(),
                        new TypeReference<Map<String, Object>>() {}
                );
                if (attributes != null) {
                    attributes.forEach(swarm::setAttribute);
                }
            }
            
            // 恢复聊天历史
            if (entity.getChatHistory() != null) {
                List<Map<String, Object>> chatHistoryList = objectMapper.readValue(
                        entity.getChatHistory(),
                        new TypeReference<List<Map<String, Object>>>() {}
                );
                if (chatHistoryList != null) {
                    for (Map<String, Object> msgData : chatHistoryList) {
                        // 恢复聊天历史消息
                        String messageId = (String) msgData.get("messageId");
                        String senderId = (String) msgData.get("senderId");
                        String senderName = (String) msgData.get("senderName");
                        String content = (String) msgData.get("content");
                        Long timestamp = (Long) msgData.get("timestamp");
                        String agentRole = (String) msgData.get("agentRole");
                        
                        if (messageId != null && senderId != null && content != null && timestamp != null) {
                            swarm.restoreChatMessage(messageId, senderId, senderName, content, timestamp, agentRole);
                        }
                    }
                    logger.debug("恢复聊天历史消息：{} 条", chatHistoryList.size());
                }
            }
        } catch (Exception e) {
            logger.error("反序列化 Swarm 数据失败", e);
            throw new RuntimeException("反序列化失败", e);
        }
        
        return swarm;
    }

    /**
     * 将 ChatMessage 转换为 Map
     */
    private Map<String, Object> chatMessageToMap(com.weiransoft.woagent.business.swarm.ChatMessage message) {
        Map<String, Object> map = new HashMap<>();
        map.put("messageId", message.getMessageId());
        map.put("senderId", message.getSenderId());
        map.put("senderName", message.getSenderName());
        map.put("content", message.getContent());
        map.put("timestamp", message.getTimestamp());
        map.put("agentRole", message.getAgentRole());
        return map;
    }
}
