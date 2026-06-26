package com.weiransoft.woagent.core.repository.r2dbc;

import com.weiransoft.woagent.core.entity.r2dbc.AgentPromptTemplateEntityR2dbc;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * Agent Prompt 模板响应式仓库
 * 与 JPA 版 {@link com.weiransoft.woagent.core.repository.AgentPromptTemplateRepository} 共存
 * 提供非阻塞访问能力
 *
 * 关键场景：
 * - findActiveByRoleType：高频读路径，每次 Agent 创建时调用
 * - activateNewVersion：事务性版本切换（在 Service 层标注 @Transactional）
 */
@Repository
public interface ReactiveAgentPromptTemplateRepository extends R2dbcRepository<AgentPromptTemplateEntityR2dbc, String> {

    /**
     * 根据角色类型按版本倒序查询
     *
     * @param roleType 角色类型
     * @return 模板列表
     */
    Flux<AgentPromptTemplateEntityR2dbc> findByRoleTypeOrderByVersionDesc(@Param("roleType") String roleType);

    /**
     * 根据角色类型与激活状态按版本倒序查询
     *
     * @param roleType 角色类型
     * @param isActive 是否激活
     * @return 模板列表
     */
    Flux<AgentPromptTemplateEntityR2dbc> findByRoleTypeAndIsActiveOrderByVersionDesc(
            @Param("roleType") String roleType,
            @Param("isActive") boolean isActive);

    /**
     * 查询指定角色类型当前激活的最新版本
     *
     * @param roleType 角色类型
     * @return 激活的模板（可能为空）
     */
    Mono<AgentPromptTemplateEntityR2dbc> findFirstByRoleTypeAndIsActiveTrueOrderByVersionDesc(
            @Param("roleType") String roleType);

    /**
     * 根据角色类型与模板类型按版本倒序查询
     *
     * @param roleType     角色类型
     * @param templateType 模板类型
     * @return 模板列表
     */
    Flux<AgentPromptTemplateEntityR2dbc> findByRoleTypeAndTemplateTypeOrderByVersionDesc(
            @Param("roleType") String roleType,
            @Param("templateType") String templateType);

    /**
     * 根据角色类型与版本号查询指定版本
     *
     * @param roleType 角色类型
     * @param version  版本号
     * @return 模板（可能为空）
     */
    Mono<AgentPromptTemplateEntityR2dbc> findByRoleTypeAndVersion(
            @Param("roleType") String roleType,
            @Param("version") String version);

    /**
     * 根据创建者按创建时间倒序查询
     *
     * @param createdBy 创建者
     * @return 模板列表
     */
    Flux<AgentPromptTemplateEntityR2dbc> findByCreatedByOrderByCreatedAtDesc(@Param("createdBy") String createdBy);

    /**
     * 停用指定角色类型下的所有激活模板
     * 用于版本切换：先停用全部旧版本，再激活新版本
     *
     * @param roleType 角色类型
     * @param now      当前时间（用于 updated_at）
     * @return 受影响行数（Long 类型）
     */
    @Query("UPDATE agent_prompt_templates SET is_active = false, updated_at = :now WHERE role_type = :roleType AND is_active = true")
    Mono<Long> deactivateAllByRoleType(@Param("roleType") String roleType, @Param("now") Instant now);

    /**
     * 激活指定 ID 的模板
     *
     * @param id  模板 ID
     * @param now 当前时间（用于 updated_at）
     * @return 受影响行数（Long 类型）
     */
    @Query("UPDATE agent_prompt_templates SET is_active = true, updated_at = :now WHERE id = :id")
    Mono<Long> activateById(@Param("id") String id, @Param("now") Instant now);

    /**
     * 多条件搜索模板
     * 支持 roleType / templateType / isActive 任一为空（视为不过滤）
     *
     * @param roleType     角色类型（可空）
     * @param templateType 模板类型（可空）
     * @param isActive     是否激活（可空）
     * @param limit        每页条数
     * @param offset       偏移量
     * @return 模板列表
     */
    @Query("SELECT t.* FROM agent_prompt_templates t WHERE " +
           "(:roleType IS NULL OR t.role_type = :roleType) AND " +
           "(:templateType IS NULL OR t.template_type = :templateType) AND " +
           "(:isActive IS NULL OR t.is_active = :isActive) " +
           "ORDER BY t.created_at DESC LIMIT :limit OFFSET :offset")
    Flux<AgentPromptTemplateEntityR2dbc> searchTemplates(
            @Param("roleType") String roleType,
            @Param("templateType") String templateType,
            @Param("isActive") Boolean isActive,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * 判断指定角色类型下是否存在某种激活状态的模板
     *
     * @param roleType 角色类型
     * @param isActive 是否激活
     * @return 是否存在
     */
    boolean existsByRoleTypeAndIsActive(@Param("roleType") String roleType, @Param("isActive") boolean isActive);

    /**
     * 统计指定角色类型下的模板数量
     *
     * @param roleType 角色类型
     * @return 数量
     */
    Mono<Long> countByRoleType(@Param("roleType") String roleType);
}
