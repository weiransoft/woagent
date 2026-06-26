package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.Experience;
import com.weiransoft.woagent.core.entity.r2dbc.ExperienceR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveExperienceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * 经验响应式服务
 * 在高频写路径上提供非阻塞访问能力
 *
 * 设计原则：
 * 1. 阻塞操作全部通过 ReactiveExperienceRepository 的响应式 API 卸载
 * 2. 关键路径埋点日志，失败时记录错误
 * 3. 对外 API 保持与 JPA 版一致
 * 4. 使用 UUID 替代 JPA @GeneratedValue(UUID) 注入主键
 * 5. 入参对象在管道中防御性克隆，避免污染调用方对象
 */
@Service
@ConditionalOnBean(ReactiveExperienceRepository.class)
public class ReactiveExperienceService {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveExperienceService.class);

    /**
     * 经验批量插入批次大小
     */
    private static final int EXPERIENCE_BATCH_SIZE = 100;

    private final ReactiveExperienceRepository reactiveRepository;

    /**
     * 构造函数
     *
     * @param reactiveRepository R2DBC 仓库
     */
    public ReactiveExperienceService(ReactiveExperienceRepository reactiveRepository) {
        this.reactiveRepository = reactiveRepository;
    }

    /**
     * 保存经验
     *
     * @param experience 经验实体
     * @return 保存后的实体
     */
    public Mono<Experience> save(Experience experience) {
        if (experience == null) {
            return Mono.error(new IllegalArgumentException("experience must not be null"));
        }
        return Mono.fromCallable(() -> prepareForPersist(experience))
                .map(ExperienceR2dbc::fromJpa)
                .doOnNext(ExperienceR2dbc::applyAuditTimestamps)
                .flatMap(reactiveRepository::save)
                .map(ExperienceR2dbc::toJpa)
                .doOnSuccess(saved -> {
                    if (saved != null) {
                        logger.debug("保存经验: id={}, agentId={}", saved.getId(), saved.getAgentId());
                    }
                })
                .doOnError(error -> logger.error("保存经验失败: {}", error.getMessage(), error));
    }

    /**
     * 批量保存经验
     * 启用事务边界保证单批次原子性
     *
     * @param experiences 经验列表
     * @return 已保存的实体 Flux
     */
    @Transactional
    public Flux<Experience> saveAll(Iterable<Experience> experiences) {
        if (experiences == null) {
            return Flux.error(new IllegalArgumentException("experiences must not be null"));
        }
        return Flux.fromIterable(experiences)
                .map(this::prepareForPersist)
                .map(ExperienceR2dbc::fromJpa)
                .doOnNext(ExperienceR2dbc::applyAuditTimestamps)
                .buffer(EXPERIENCE_BATCH_SIZE)
                .flatMap(batch -> reactiveRepository.saveAll(batch))
                .map(ExperienceR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("批量保存经验完成"))
                .doOnError(error -> logger.error("批量保存经验失败: {}", error.getMessage(), error));
    }

    /**
     * 准备持久化实体（防御性克隆 + ID 注入）
     *
     * @param source 原始经验实体
     * @return 准备写入数据库的实体副本
     */
    private Experience prepareForPersist(Experience source) {
        Experience copy = cloneExperience(source);
        if (copy.getId() == null || copy.getId().isEmpty()) {
            copy.setId(UUID.randomUUID().toString());
        }
        return copy;
    }

    /**
     * 深拷贝 Experience 实体
     *
     * @param source 原始实体
     * @return 实体副本
     */
    private Experience cloneExperience(Experience source) {
        Experience copy = new Experience();
        copy.setId(source.getId());
        copy.setAgentId(source.getAgentId());
        copy.setWorkspaceId(source.getWorkspaceId());
        copy.setExperienceType(source.getExperienceType());
        copy.setCategory(source.getCategory());
        copy.setTitle(source.getTitle());
        copy.setDescription(source.getDescription());
        copy.setContent(source.getContent());
        copy.setContext(source.getContext());
        copy.setSolution(source.getSolution());
        copy.setTags(source.getTags());
        copy.setImportance(source.getImportance());
        copy.setUsageCount(source.getUsageCount());
        copy.setLastUsedAt(source.getLastUsedAt());
        copy.setEmbedding(source.getEmbedding());
        copy.setSource(source.getSource());
        copy.setSourceId(source.getSourceId());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    /**
     * 根据 ID 查询经验
     *
     * @param id 经验 ID
     * @return 经验实体
     */
    public Mono<Experience> findById(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.findById(id)
                .map(ExperienceR2dbc::toJpa)
                .doOnNext(e -> logger.debug("查询经验: id={}", id))
                .doOnError(error -> logger.error("查询经验失败: id={}, error={}", id, error.getMessage()));
    }

    /**
     * 根据智能体 ID 查询经验
     *
     * @param agentId 智能体 ID
     * @return 经验 Flux
     */
    public Flux<Experience> findByAgentId(String agentId) {
        if (agentId == null || agentId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("agentId must not be null or empty"));
        }
        return reactiveRepository.findByAgentId(agentId)
                .map(ExperienceR2dbc::toJpa);
    }

    /**
     * 根据智能体 ID 和经验类型查询
     *
     * @param agentId        智能体 ID
     * @param experienceType 经验类型
     * @return 经验 Flux
     */
    public Flux<Experience> findByAgentIdAndType(String agentId, String experienceType) {
        if (agentId == null || agentId.isEmpty() || experienceType == null) {
            return Flux.error(new IllegalArgumentException("agentId and experienceType must not be null or empty"));
        }
        return reactiveRepository.findByAgentIdAndExperienceType(agentId, experienceType)
                .map(ExperienceR2dbc::toJpa);
    }

    /**
     * 根据智能体 ID 和分类查询
     *
     * @param agentId  智能体 ID
     * @param category 分类
     * @return 经验 Flux
     */
    public Flux<Experience> findByAgentIdAndCategory(String agentId, String category) {
        if (agentId == null || agentId.isEmpty() || category == null) {
            return Flux.error(new IllegalArgumentException("agentId and category must not be null or empty"));
        }
        return reactiveRepository.findByAgentIdAndCategory(agentId, category)
                .map(ExperienceR2dbc::toJpa);
    }

    /**
     * 按重要性倒序查询全部
     *
     * @return 经验 Flux
     */
    public Flux<Experience> findAllByOrderByImportance() {
        return reactiveRepository.findAllByOrderByImportanceDesc()
                .map(ExperienceR2dbc::toJpa);
    }

    /**
     * 按使用次数倒序查询全部
     *
     * @return 经验 Flux
     */
    public Flux<Experience> findAllByOrderByUsageCount() {
        return reactiveRepository.findAllByOrderByUsageCountDesc()
                .map(ExperienceR2dbc::toJpa);
    }

    /**
     * 增加经验使用次数
     *
     * @param id 经验 ID
     * @return true 表示成功
     */
    public Mono<Boolean> recordUsage(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.incrementUsageById(id, Instant.now())
                .map(count -> count > 0)
                .doOnSuccess(success -> logger.debug("增加经验使用次数: id={}, success={}", id, success));
    }

    /**
     * 删除经验
     *
     * @param id 经验 ID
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
                        logger.debug("删除经验: id={}", id);
                    } else {
                        logger.warn("删除经验无影响: id={} 可能不存在", id);
                    }
                })
                .doOnError(error -> logger.error("删除经验失败: id={}, error={}", id, error.getMessage()));
    }

    /**
     * 统计智能体的经验数量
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
     * 创建成功经验
     *
     * @param agentId     智能体 ID
     * @param title       标题
     * @param description 描述
     * @param solution    解决方案
     * @return 保存的经验
     */
    public Mono<Experience> createSuccess(String agentId, String title, String description, String solution) {
        return save(Experience.createSuccess(agentId, title, description, solution));
    }

    /**
     * 创建失败经验
     *
     * @param agentId     智能体 ID
     * @param title       标题
     * @param description 描述
     * @param context     上下文
     * @return 保存的经验
     */
    public Mono<Experience> createFailure(String agentId, String title, String description, String context) {
        return save(Experience.createFailure(agentId, title, description, context));
    }
}
