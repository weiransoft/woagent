package com.weiransoft.woagent.core.repository.r2dbc;

import com.weiransoft.woagent.core.entity.r2dbc.KnowledgeItemR2dbc;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * 知识项响应式仓库
 * 与 JPA 版 {@link com.weiransoft.woagent.core.repository.KnowledgeItemRepository} 共存
 * 提供非阻塞访问能力
 */
@Repository
public interface ReactiveKnowledgeItemRepository extends R2dbcRepository<KnowledgeItemR2dbc, String> {

    /**
     * 根据工作空间 ID 查询知识项
     *
     * @param workspaceId 工作空间 ID
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findByWorkspaceId(@Param("workspaceId") String workspaceId);

    /**
     * 根据知识类型查询
     *
     * @param knowledgeType 知识类型
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findByKnowledgeType(@Param("knowledgeType") String knowledgeType);

    /**
     * 根据分类查询
     *
     * @param category 分类
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findByCategory(@Param("category") String category);

    /**
     * 根据来源查询
     *
     * @param source 来源
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findBySource(@Param("source") String source);

    /**
     * 根据来源 ID 查询
     *
     * @param sourceId 来源 ID
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findBySourceId(@Param("sourceId") String sourceId);

    /**
     * 根据工作空间 ID 和知识类型查询
     *
     * @param workspaceId   工作空间 ID
     * @param knowledgeType 知识类型
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findByWorkspaceIdAndKnowledgeType(
            @Param("workspaceId") String workspaceId,
            @Param("knowledgeType") String knowledgeType);

    /**
     * 根据工作空间 ID 和分类查询
     *
     * @param workspaceId 工作空间 ID
     * @param category    分类
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findByWorkspaceIdAndCategory(
            @Param("workspaceId") String workspaceId,
            @Param("category") String category);

    /**
     * 根据创建者查询
     *
     * @param createdBy 创建者
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findByCreatedBy(@Param("createdBy") String createdBy);

    /**
     * 根据用途查询
     *
     * @param purpose 用途
     * @return 知识项列表
     */
    Flux<KnowledgeItemR2dbc> findByPurpose(@Param("purpose") String purpose);

    /**
     * 按访问次数倒序查询全部
     *
     * @return 知识项列表
     */
    @Query("SELECT * FROM knowledge_items ORDER BY access_count DESC")
    Flux<KnowledgeItemR2dbc> findAllByOrderByAccessCountDesc();

    /**
     * 增加知识项访问次数
     * 使用 COALESCE 防护 access_count 为 NULL 的场景
     * 自定义 UPDATE 操作返回受影响行数，按 R2DBC 仓库约定使用 Mono<Long>
     *
     * @param id  知识项 ID
     * @param now 当前时间
     * @return 受影响行数
     */
    @Query("UPDATE knowledge_items SET access_count = COALESCE(access_count, 0) + 1, " +
           "last_accessed_at = :now, updated_at = :now WHERE id = :id")
    Mono<Long> incrementAccessById(@Param("id") String id, @Param("now") Instant now);

    /**
     * 清理过期的知识项
     * 仅删除 expires_at 不为空且早于 cutoffTime 的记录
     *
     * @param cutoffTime 截止时间
     * @return 受影响行数（Long 类型，与 Service 层 Long 返回值一致）
     */
    @Query("DELETE FROM knowledge_items WHERE expires_at IS NOT NULL AND expires_at < :cutoffTime")
    Mono<Long> deleteExpired(@Param("cutoffTime") Instant cutoffTime);

    /**
     * 根据 ID 删除并返回受影响行数
     * 用于在 Service 层区分"已删除"与"记录不存在"两种语义
     *
     * @param id 知识项 ID
     * @return 受影响行数（0 表示记录不存在，1 表示已删除）
     */
    @Query("DELETE FROM knowledge_items WHERE id = :id")
    Mono<Long> deleteByIdReturningCount(@Param("id") String id);

    /**
     * 统计指定工作空间的知识项数量
     *
     * @param workspaceId 工作空间 ID
     * @return 数量
     */
    Mono<Long> countByWorkspaceId(@Param("workspaceId") String workspaceId);
}
