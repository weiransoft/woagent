package com.weiransoft.woagent.core.repository.r2dbc;

import com.weiransoft.woagent.core.entity.r2dbc.MemoryEntityR2dbc;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 记忆响应式仓库
 * 与 JPA 版 {@link com.weiransoft.woagent.core.repository.MemoryRepository} 共存
 * 提供非阻塞访问能力
 */
@Repository
public interface ReactiveMemoryRepository extends R2dbcRepository<MemoryEntityR2dbc, String> {

    /**
     * 根据智能体 ID 查询记忆
     *
     * @param agentId 智能体 ID
     * @return 记忆列表（Flux）
     */
    Flux<MemoryEntityR2dbc> findByAgentId(@Param("agentId") String agentId);

    /**
     * 根据工作空间 ID 查询记忆
     *
     * @param workspaceId 工作空间 ID
     * @return 记忆列表
     */
    Flux<MemoryEntityR2dbc> findByWorkspaceId(@Param("workspaceId") String workspaceId);

    /**
     * 根据记忆类型查询
     *
     * @param memoryType 记忆类型
     * @return 记忆列表
     */
    Flux<MemoryEntityR2dbc> findByMemoryType(@Param("memoryType") String memoryType);

    /**
     * 根据智能体 ID 和记忆类型查询
     *
     * @param agentId 智能体 ID
     * @param memoryType 记忆类型
     * @return 记忆列表
     */
    Flux<MemoryEntityR2dbc> findByAgentIdAndMemoryType(@Param("agentId") String agentId, @Param("memoryType") String memoryType);

    /**
     * 根据会话 ID 查询
     *
     * @param conversationId 会话 ID
     * @return 记忆列表
     */
    Flux<MemoryEntityR2dbc> findByConversationId(@Param("conversationId") String conversationId);

    /**
     * 根据来源查询
     *
     * @param source 来源
     * @return 记忆列表
     */
    Flux<MemoryEntityR2dbc> findBySource(@Param("source") String source);

    /**
     * 根据智能体 ID 按重要性倒序查询
     *
     * @param agentId 智能体 ID
     * @return 记忆列表
     */
    @Query("SELECT * FROM memories WHERE agent_id = :agentId ORDER BY importance DESC")
    Flux<MemoryEntityR2dbc> findByAgentIdOrderByImportanceDesc(@Param("agentId") String agentId);

    /**
     * 根据智能体 ID 按访问次数倒序查询
     *
     * @param agentId 智能体 ID
     * @return 记忆列表
     */
    @Query("SELECT * FROM memories WHERE agent_id = :agentId ORDER BY access_count DESC")
    Flux<MemoryEntityR2dbc> findByAgentIdOrderByAccessCountDesc(@Param("agentId") String agentId);

    /**
     * 增加访问次数
     * 自定义 UPDATE 操作返回受影响行数，按 R2DBC 仓库约定使用 Mono<Long>
     *
     * @param id 记忆 ID
     * @return 受影响行数
     */
    @Query("UPDATE memories SET access_count = COALESCE(access_count, 0) + 1, " +
           "last_accessed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = :id")
    Mono<Long> incrementAccessCount(@Param("id") String id);

    /**
     * 应用衰减
     * 使用 COALESCE 防护 decay_factor 为 NULL 的场景
     * 自定义 UPDATE 操作返回受影响行数，按 R2DBC 仓库约定使用 Mono<Long>
     *
     * @param id 记忆 ID
     * @param decayRate 衰减率
     * @return 受影响行数
     */
    @Query("UPDATE memories SET decay_factor = COALESCE(decay_factor, 1.0) * (1 - :decayRate), " +
           "updated_at = CURRENT_TIMESTAMP WHERE id = :id")
    Mono<Long> applyDecay(@Param("id") String id, @Param("decayRate") Double decayRate);

    /**
     * 根据智能体 ID 删除记忆
     *
     * @param agentId 智能体 ID
     * @return 受影响行数
     */
    @Query("DELETE FROM memories WHERE agent_id = :agentId")
    Mono<Long> deleteByAgentId(@Param("agentId") String agentId);

    /**
     * 根据 ID 删除记忆并返回受影响行数
     * 用于在 Service 层区分"已删除"与"记录不存在"两种语义
     *
     * @param id 记忆 ID
     * @return 受影响行数（0 表示记录不存在，1 表示已删除）
     */
    @Query("DELETE FROM memories WHERE id = :id")
    Mono<Long> deleteByIdReturningCount(@Param("id") String id);

    /**
     * 统计指定智能体的记忆数量
     *
     * @param agentId 智能体 ID
     * @return 数量
     */
    Mono<Long> countByAgentId(@Param("agentId") String agentId);
}