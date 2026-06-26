package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.Memory;
import com.weiransoft.woagent.core.entity.r2dbc.MemoryEntityR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveMemoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 记忆响应式服务
 * 在高频写路径上提供非阻塞访问能力
 *
 * 设计原则：
 * 1. 阻塞操作全部通过 ReactiveMemoryRepository 的响应式 API 卸载
 * 2. 关键路径埋点日志，失败时记录错误
 * 3. 对外 API 保持与 JPA 版一致
 * 4. 使用 UUID 替代 JPA @GeneratedValue(UUID) 注入主键
 * 5. 入参对象在管道中通过 Mono.fromCallable 防御性克隆，避免污染调用方对象（C-2）
 */
@Service
@ConditionalOnBean(ReactiveMemoryRepository.class)
public class ReactiveMemoryService {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveMemoryService.class);

    /**
     * 记忆批量插入批次大小
     * 与连接池 max-size 对齐，避免单批次超过连接数
     */
    private static final int MEMORY_BATCH_SIZE = 100;

    private final ReactiveMemoryRepository reactiveRepository;

    /**
     * 构造函数
     *
     * @param reactiveRepository R2DBC 仓库
     */
    public ReactiveMemoryService(ReactiveMemoryRepository reactiveRepository) {
        this.reactiveRepository = reactiveRepository;
    }

    /**
     * 保存记忆
     * 使用 Mono.fromCallable 包装同步副作用（ID 注入、克隆），避免污染入参对象
     *
     * @param memory 记忆实体
     * @return 保存后的实体（包含 ID 和时间戳）
     */
    public Mono<Memory> save(Memory memory) {
        if (memory == null) {
            return Mono.error(new IllegalArgumentException("memory must not be null"));
        }
        return Mono.fromCallable(() -> prepareForPersist(memory))
                .map(MemoryEntityR2dbc::fromJpa)
                .doOnNext(MemoryEntityR2dbc::applyAuditTimestamps)
                .flatMap(reactiveRepository::save)
                .map(MemoryEntityR2dbc::toJpa)
                .doOnSuccess(saved -> {
                    if (saved != null) {
                        logger.debug("保存记忆: id={}, agentId={}", saved.getId(), saved.getAgentId());
                    }
                })
                .doOnError(error -> logger.error("保存记忆失败: {}", error.getMessage(), error));
    }

    /**
     * 批量保存记忆
     * 使用 Flux.buffer 实现批量插入优化，避免 OOM
     * 与基线 ReactiveChatMessageService.saveAll 行为对齐
     * 启用事务边界保证单批次原子性（M-5）
     *
     * @param memories 记忆列表
     * @return 已保存的实体 Flux
     */
    @Transactional
    public Flux<Memory> saveAll(Iterable<Memory> memories) {
        if (memories == null) {
            return Flux.error(new IllegalArgumentException("memories must not be null"));
        }
        return Flux.fromIterable(memories)
                .map(this::prepareForPersist)
                .map(MemoryEntityR2dbc::fromJpa)
                .doOnNext(MemoryEntityR2dbc::applyAuditTimestamps)
                .buffer(MEMORY_BATCH_SIZE)
                .flatMap(batch -> reactiveRepository.saveAll(batch))
                .map(MemoryEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("批量保存记忆完成"))
                .doOnError(error -> logger.error("批量保存记忆失败: {}", error.getMessage(), error));
    }

    /**
     * 准备持久化实体（防御性克隆 + ID 注入）
     * 提取为独立方法，便于测试和复用
     * 
     * 设计原则：返回的实体是入参的深拷贝，对返回实体的所有修改不会影响入参对象
     * 保证响应式管道中的副作用隔离
     *
     * @param source 原始记忆实体
     * @return 准备写入数据库的实体副本
     */
    private Memory prepareForPersist(Memory source) {
        Memory copy = cloneMemory(source);
        if (copy.getId() == null || copy.getId().isEmpty()) {
            copy.setId(UUID.randomUUID().toString());
        }
        return copy;
    }

    /**
     * 深拷贝 Memory 实体
     * Memory 的所有字段都是基本类型/String/byte[]/包装类型，直接通过 getter/setter 复制即可
     *
     * @param source 原始实体
     * @return 实体副本
     */
    private Memory cloneMemory(Memory source) {
        Memory copy = new Memory();
        copy.setId(source.getId());
        copy.setAgentId(source.getAgentId());
        copy.setWorkspaceId(source.getWorkspaceId());
        copy.setConversationId(source.getConversationId());
        copy.setMemoryType(source.getMemoryType());
        copy.setContent(source.getContent());
        copy.setSummary(source.getSummary());
        copy.setContext(source.getContext());
        copy.setKeywords(source.getKeywords());
        copy.setEmotion(source.getEmotion());
        copy.setImportance(source.getImportance());
        copy.setAccessCount(source.getAccessCount());
        copy.setLastAccessedAt(source.getLastAccessedAt());
        copy.setDecayFactor(source.getDecayFactor());
        copy.setEmbedding(source.getEmbedding());
        copy.setSource(source.getSource());
        copy.setSourceId(source.getSourceId());
        copy.setRelatedMemories(source.getRelatedMemories());
        copy.setMetadata(source.getMetadata());
        copy.setClassification(source.getClassification());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    /**
     * 根据 ID 查询记忆
     *
     * @param id 记忆 ID
     * @return 记忆实体
     */
    public Mono<Memory> findById(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.findById(id)
                .map(MemoryEntityR2dbc::toJpa)
                .doOnNext(m -> logger.debug("查询记忆: id={}", id))
                .doOnError(error -> logger.error("查询记忆失败: id={}, error={}", id, error.getMessage()));
    }

    /**
     * 根据智能体 ID 查询所有记忆
     *
     * @param agentId 智能体 ID
     * @return 记忆 Flux
     */
    public Flux<Memory> findByAgentId(String agentId) {
        if (agentId == null || agentId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("agentId must not be null or empty"));
        }
        return reactiveRepository.findByAgentId(agentId)
                .map(MemoryEntityR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("查询智能体记忆: agentId={}", agentId));
    }

    /**
     * 根据智能体 ID 和记忆类型查询
     *
     * @param agentId 智能体 ID
     * @param memoryType 记忆类型
     * @return 记忆 Flux
     */
    public Flux<Memory> findByAgentIdAndType(String agentId, String memoryType) {
        if (agentId == null || agentId.isEmpty() || memoryType == null) {
            return Flux.error(new IllegalArgumentException("agentId and memoryType must not be null or empty"));
        }
        return reactiveRepository.findByAgentIdAndMemoryType(agentId, memoryType)
                .map(MemoryEntityR2dbc::toJpa);
    }

    /**
     * 根据会话 ID 查询
     *
     * @param conversationId 会话 ID
     * @return 记忆 Flux
     */
    public Flux<Memory> findByConversationId(String conversationId) {
        if (conversationId == null || conversationId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("conversationId must not be null or empty"));
        }
        return reactiveRepository.findByConversationId(conversationId)
                .map(MemoryEntityR2dbc::toJpa);
    }

    /**
     * 查询智能体按重要性排序的记忆
     *
     * @param agentId 智能体 ID
     * @return 记忆 Flux
     */
    public Flux<Memory> findByAgentIdOrderByImportance(String agentId) {
        if (agentId == null || agentId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("agentId must not be null or empty"));
        }
        return reactiveRepository.findByAgentIdOrderByImportanceDesc(agentId)
                .map(MemoryEntityR2dbc::toJpa);
    }

    /**
     * 查询智能体按访问次数排序的记忆
     *
     * @param agentId 智能体 ID
     * @return 记忆 Flux
     */
    public Flux<Memory> findByAgentIdOrderByAccessCount(String agentId) {
        if (agentId == null || agentId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("agentId must not be null or empty"));
        }
        return reactiveRepository.findByAgentIdOrderByAccessCountDesc(agentId)
                .map(MemoryEntityR2dbc::toJpa);
    }

    /**
     * 增加访问次数
     *
     * @param id 记忆 ID
     * @return 操作结果
     */
    public Mono<Boolean> incrementAccess(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.incrementAccessCount(id)
                .map(count -> count > 0)
                .doOnSuccess(success -> logger.debug("增加访问次数: id={}, success={}", id, success));
    }

    /**
     * 应用衰减
     *
     * @param id 记忆 ID
     * @param decayRate 衰减率
     * @return 操作结果
     */
    public Mono<Boolean> applyDecay(String id, double decayRate) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.applyDecay(id, decayRate)
                .map(count -> count > 0)
                .doOnSuccess(success -> logger.debug("应用记忆衰减: id={}, success={}", id, success));
    }

    /**
     * 删除记忆
     * 使用 deleteByIdReturningCount 区分"已删除"与"记录不存在"两种语义（C-3）
     *
     * @param id 记忆 ID
     * @return true 表示已删除，false 表示记录不存在
     */
    public Mono<Boolean> deleteById(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.deleteByIdReturningCount(id)
                .map(count -> count > 0)
                .doOnSuccess(deleted -> {
                    if (Boolean.TRUE.equals(deleted)) {
                        logger.debug("删除记忆: id={}", id);
                    } else {
                        logger.warn("删除记忆无影响: id={} 可能不存在", id);
                    }
                })
                .doOnError(error -> logger.error("删除记忆失败: id={}, error={}", id, error.getMessage()));
    }

    /**
     * 删除智能体的所有记忆
     *
     * @param agentId 智能体 ID
     * @return 删除数量
     */
    public Mono<Long> deleteByAgentId(String agentId) {
        if (agentId == null || agentId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("agentId must not be null or empty"));
        }
        return reactiveRepository.deleteByAgentId(agentId)
                .doOnSuccess(count -> logger.info("删除智能体所有记忆: agentId={}, count={}", agentId, count));
    }

    /**
     * 统计智能体的记忆数量
     *
     * @param agentId 智能体 ID
     * @return 数量
     */
    public Mono<Long> countByAgentId(String agentId) {
        if (agentId == null || agentId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("agentId must not be null or empty"));
        }
        return reactiveRepository.countByAgentId(agentId);
    }

    /**
     * 创建情景记忆
     *
     * @param agentId 智能体 ID
     * @param content 内容
     * @param context 上下文
     * @return 保存的记忆
     */
    public Mono<Memory> createEpisodic(String agentId, String content, String context) {
        return save(Memory.createEpisodic(agentId, content, context));
    }

    /**
     * 创建语义记忆
     *
     * @param agentId 智能体 ID
     * @param content 内容
     * @param keywords 关键词
     * @return 保存的记忆
     */
    public Mono<Memory> createSemantic(String agentId, String content, String keywords) {
        return save(Memory.createSemantic(agentId, content, keywords));
    }

    /**
     * 创建程序记忆
     *
     * @param agentId 智能体 ID
     * @param content 内容
     * @param summary 摘要
     * @return 保存的记忆
     */
    public Mono<Memory> createProcedural(String agentId, String content, String summary) {
        return save(Memory.createProcedural(agentId, content, summary));
    }
}
