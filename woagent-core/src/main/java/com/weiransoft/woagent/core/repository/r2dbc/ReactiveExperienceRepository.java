package com.weiransoft.woagent.core.repository.r2dbc;

import com.weiransoft.woagent.core.entity.r2dbc.ExperienceR2dbc;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * 经验响应式仓库
 * 与 JPA 版 {@link com.weiransoft.woagent.core.repository.ExperienceRepository} 共存
 * 提供非阻塞访问能力
 */
@Repository
public interface ReactiveExperienceRepository extends R2dbcRepository<ExperienceR2dbc, String> {

    /**
     * 根据智能体 ID 查询经验
     *
     * @param agentId 智能体 ID
     * @return 经验列表
     */
    Flux<ExperienceR2dbc> findByAgentId(@Param("agentId") String agentId);

    /**
     * 根据工作空间 ID 查询经验
     *
     * @param workspaceId 工作空间 ID
     * @return 经验列表
     */
    Flux<ExperienceR2dbc> findByWorkspaceId(@Param("workspaceId") String workspaceId);

    /**
     * 根据经验类型查询
     *
     * @param experienceType 经验类型
     * @return 经验列表
     */
    Flux<ExperienceR2dbc> findByExperienceType(@Param("experienceType") String experienceType);

    /**
     * 根据分类查询
     *
     * @param category 分类
     * @return 经验列表
     */
    Flux<ExperienceR2dbc> findByCategory(@Param("category") String category);

    /**
     * 根据智能体 ID 和经验类型查询
     *
     * @param agentId        智能体 ID
     * @param experienceType 经验类型
     * @return 经验列表
     */
    Flux<ExperienceR2dbc> findByAgentIdAndExperienceType(
            @Param("agentId") String agentId,
            @Param("experienceType") String experienceType);

    /**
     * 根据智能体 ID 和分类查询
     *
     * @param agentId  智能体 ID
     * @param category 分类
     * @return 经验列表
     */
    Flux<ExperienceR2dbc> findByAgentIdAndCategory(
            @Param("agentId") String agentId,
            @Param("category") String category);

    /**
     * 根据来源查询
     *
     * @param source 来源
     * @return 经验列表
     */
    Flux<ExperienceR2dbc> findBySource(@Param("source") String source);

    /**
     * 按重要性倒序查询全部
     *
     * @return 经验列表
     */
    @Query("SELECT * FROM experiences ORDER BY importance DESC")
    Flux<ExperienceR2dbc> findAllByOrderByImportanceDesc();

    /**
     * 按使用次数倒序查询全部
     *
     * @return 经验列表
     */
    @Query("SELECT * FROM experiences ORDER BY usage_count DESC")
    Flux<ExperienceR2dbc> findAllByOrderByUsageCountDesc();

    /**
     * 增加经验使用次数
     * 使用 COALESCE 防护 usage_count 为 NULL 的场景
     * 自定义 UPDATE 操作返回受影响行数，按 R2DBC 仓库约定使用 Mono<Long>
     *
     * @param id  经验 ID
     * @param now 当前时间
     * @return 受影响行数
     */
    @Query("UPDATE experiences SET usage_count = COALESCE(usage_count, 0) + 1, " +
           "last_used_at = :now, updated_at = :now WHERE id = :id")
    Mono<Long> incrementUsageById(@Param("id") String id, @Param("now") Instant now);

    /**
     * 根据 ID 删除并返回受影响行数
     * 用于在 Service 层区分"已删除"与"记录不存在"两种语义
     *
     * @param id 经验 ID
     * @return 受影响行数（0 表示记录不存在，1 表示已删除）
     */
    @Query("DELETE FROM experiences WHERE id = :id")
    Mono<Long> deleteByIdReturningCount(@Param("id") String id);

    /**
     * 统计指定智能体的经验数量
     *
     * @param agentId 智能体 ID
     * @return 数量
     */
    Mono<Long> countByAgentId(@Param("agentId") String agentId);
}
