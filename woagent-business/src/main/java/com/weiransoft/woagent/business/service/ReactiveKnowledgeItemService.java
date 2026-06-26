package com.weiransoft.woagent.business.service;

import com.weiransoft.woagent.core.entity.KnowledgeItem;
import com.weiransoft.woagent.core.entity.r2dbc.KnowledgeItemR2dbc;
import com.weiransoft.woagent.core.repository.r2dbc.ReactiveKnowledgeItemRepository;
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
 * 知识项响应式服务
 * 在高频写路径上提供非阻塞访问能力
 *
 * 设计原则：
 * 1. 阻塞操作全部通过 ReactiveKnowledgeItemRepository 的响应式 API 卸载
 * 2. 关键路径埋点日志，失败时记录错误
 * 3. 对外 API 保持与 JPA 版一致
 * 4. 使用 UUID 替代 JPA @GeneratedValue(UUID) 注入主键
 * 5. 入参对象在管道中防御性克隆，避免污染调用方对象
 */
@Service
@ConditionalOnBean(ReactiveKnowledgeItemRepository.class)
public class ReactiveKnowledgeItemService {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveKnowledgeItemService.class);

    /**
     * 知识项批量插入批次大小
     */
    private static final int KNOWLEDGE_BATCH_SIZE = 100;

    private final ReactiveKnowledgeItemRepository reactiveRepository;

    /**
     * 构造函数
     *
     * @param reactiveRepository R2DBC 仓库
     */
    public ReactiveKnowledgeItemService(ReactiveKnowledgeItemRepository reactiveRepository) {
        this.reactiveRepository = reactiveRepository;
    }

    /**
     * 保存知识项
     *
     * @param item 知识项实体
     * @return 保存后的实体
     */
    public Mono<KnowledgeItem> save(KnowledgeItem item) {
        if (item == null) {
            return Mono.error(new IllegalArgumentException("item must not be null"));
        }
        return Mono.fromCallable(() -> prepareForPersist(item))
                .map(KnowledgeItemR2dbc::fromJpa)
                .doOnNext(KnowledgeItemR2dbc::applyAuditTimestamps)
                .flatMap(reactiveRepository::save)
                .map(KnowledgeItemR2dbc::toJpa)
                .doOnSuccess(saved -> {
                    if (saved != null) {
                        logger.debug("保存知识项: id={}, title={}", saved.getId(), saved.getTitle());
                    }
                })
                .doOnError(error -> logger.error("保存知识项失败: {}", error.getMessage(), error));
    }

    /**
     * 批量保存知识项
     * 启用事务边界保证单批次原子性
     *
     * @param items 知识项列表
     * @return 已保存的实体 Flux
     */
    @Transactional
    public Flux<KnowledgeItem> saveAll(Iterable<KnowledgeItem> items) {
        if (items == null) {
            return Flux.error(new IllegalArgumentException("items must not be null"));
        }
        return Flux.fromIterable(items)
                .map(this::prepareForPersist)
                .map(KnowledgeItemR2dbc::fromJpa)
                .doOnNext(KnowledgeItemR2dbc::applyAuditTimestamps)
                .buffer(KNOWLEDGE_BATCH_SIZE)
                .flatMap(batch -> reactiveRepository.saveAll(batch))
                .map(KnowledgeItemR2dbc::toJpa)
                .doOnComplete(() -> logger.debug("批量保存知识项完成"))
                .doOnError(error -> logger.error("批量保存知识项失败: {}", error.getMessage(), error));
    }

    /**
     * 准备持久化实体（防御性克隆 + ID 注入）
     *
     * @param source 原始知识项实体
     * @return 准备写入数据库的实体副本
     */
    private KnowledgeItem prepareForPersist(KnowledgeItem source) {
        KnowledgeItem copy = cloneKnowledgeItem(source);
        if (copy.getId() == null || copy.getId().isEmpty()) {
            copy.setId(UUID.randomUUID().toString());
        }
        return copy;
    }

    /**
     * 深拷贝 KnowledgeItem 实体
     *
     * @param source 原始实体
     * @return 实体副本
     */
    private KnowledgeItem cloneKnowledgeItem(KnowledgeItem source) {
        KnowledgeItem copy = new KnowledgeItem();
        copy.setId(source.getId());
        copy.setWorkspaceId(source.getWorkspaceId());
        copy.setTitle(source.getTitle());
        copy.setContent(source.getContent());
        copy.setKnowledgeType(source.getKnowledgeType());
        copy.setCategory(source.getCategory());
        copy.setTags(source.getTags());
        copy.setSource(source.getSource());
        copy.setSourceUrl(source.getSourceUrl());
        copy.setSourceId(source.getSourceId());
        copy.setPurpose(source.getPurpose());
        copy.setEmbedding(source.getEmbedding());
        copy.setAccessCount(source.getAccessCount());
        copy.setLastAccessedAt(source.getLastAccessedAt());
        copy.setExpiresAt(source.getExpiresAt());
        copy.setMetadata(source.getMetadata());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    /**
     * 根据 ID 查询知识项
     *
     * @param id 知识项 ID
     * @return 知识项实体
     */
    public Mono<KnowledgeItem> findById(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.findById(id)
                .map(KnowledgeItemR2dbc::toJpa)
                .doOnNext(k -> logger.debug("查询知识项: id={}", id))
                .doOnError(error -> logger.error("查询知识项失败: id={}, error={}", id, error.getMessage()));
    }

    /**
     * 根据工作空间 ID 查询知识项
     *
     * @param workspaceId 工作空间 ID
     * @return 知识项 Flux
     */
    public Flux<KnowledgeItem> findByWorkspaceId(String workspaceId) {
        if (workspaceId == null || workspaceId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("workspaceId must not be null or empty"));
        }
        return reactiveRepository.findByWorkspaceId(workspaceId)
                .map(KnowledgeItemR2dbc::toJpa);
    }

    /**
     * 根据工作空间 ID 与知识类型查询
     *
     * @param workspaceId   工作空间 ID
     * @param knowledgeType 知识类型
     * @return 知识项 Flux
     */
    public Flux<KnowledgeItem> findByWorkspaceIdAndType(String workspaceId, String knowledgeType) {
        if (workspaceId == null || workspaceId.isEmpty() || knowledgeType == null) {
            return Flux.error(new IllegalArgumentException("workspaceId and knowledgeType must not be null or empty"));
        }
        return reactiveRepository.findByWorkspaceIdAndKnowledgeType(workspaceId, knowledgeType)
                .map(KnowledgeItemR2dbc::toJpa);
    }

    /**
     * 根据工作空间 ID 与分类查询
     *
     * @param workspaceId 工作空间 ID
     * @param category    分类
     * @return 知识项 Flux
     */
    public Flux<KnowledgeItem> findByWorkspaceIdAndCategory(String workspaceId, String category) {
        if (workspaceId == null || workspaceId.isEmpty() || category == null) {
            return Flux.error(new IllegalArgumentException("workspaceId and category must not be null or empty"));
        }
        return reactiveRepository.findByWorkspaceIdAndCategory(workspaceId, category)
                .map(KnowledgeItemR2dbc::toJpa);
    }

    /**
     * 根据来源 ID 查询
     *
     * @param sourceId 来源 ID
     * @return 知识项 Flux
     */
    public Flux<KnowledgeItem> findBySourceId(String sourceId) {
        if (sourceId == null || sourceId.isEmpty()) {
            return Flux.error(new IllegalArgumentException("sourceId must not be null or empty"));
        }
        return reactiveRepository.findBySourceId(sourceId)
                .map(KnowledgeItemR2dbc::toJpa);
    }

    /**
     * 按访问次数倒序查询全部
     *
     * @return 知识项 Flux
     */
    public Flux<KnowledgeItem> findAllByOrderByAccessCount() {
        return reactiveRepository.findAllByOrderByAccessCountDesc()
                .map(KnowledgeItemR2dbc::toJpa);
    }

    /**
     * 增加知识项访问次数
     *
     * @param id 知识项 ID
     * @return true 表示成功
     */
    public Mono<Boolean> recordAccess(String id) {
        if (id == null || id.isEmpty()) {
            return Mono.error(new IllegalArgumentException("id must not be null or empty"));
        }
        return reactiveRepository.incrementAccessById(id, Instant.now())
                .map(count -> count > 0)
                .doOnSuccess(success -> logger.debug("增加知识项访问次数: id={}, success={}", id, success));
    }

    /**
     * 清理过期知识项
     *
     * @param cutoffTime 截止时间
     * @return 删除数量
     */
    public Mono<Long> cleanupExpired(Instant cutoffTime) {
        if (cutoffTime == null) {
            return Mono.error(new IllegalArgumentException("cutoffTime must not be null"));
        }
        return reactiveRepository.deleteExpired(cutoffTime)
                .doOnSuccess(count -> logger.info("清理过期知识项: cutoffTime={}, count={}", cutoffTime, count));
    }

    /**
     * 删除知识项
     *
     * @param id 知识项 ID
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
                        logger.debug("删除知识项: id={}", id);
                    } else {
                        logger.warn("删除知识项无影响: id={} 可能不存在", id);
                    }
                })
                .doOnError(error -> logger.error("删除知识项失败: id={}, error={}", id, error.getMessage()));
    }

    /**
     * 统计工作空间的知识项数量
     *
     * @param workspaceId 工作空间 ID
     * @return 数量
     */
    public Mono<Long> countByWorkspaceId(String workspaceId) {
        if (workspaceId == null || workspaceId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("workspaceId must not be null or empty"));
        }
        return reactiveRepository.countByWorkspaceId(workspaceId);
    }

    /**
     * 创建知识项
     *
     * @param title         标题
     * @param content       内容
     * @param type          类型
     * @param category      分类
     * @return 保存的知识项
     */
    public Mono<KnowledgeItem> create(String title, String content, String type, String category) {
        return save(KnowledgeItem.create(title, content, type, category));
    }
}
