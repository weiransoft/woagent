package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity;
import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity.TemplateType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Agent Prompt 模板 Repository 接口
 * 提供 Prompt 模板的 CRUD 操作和查询功能
 */
@Repository
public interface AgentPromptTemplateRepository extends JpaRepository<AgentPromptTemplateEntity, String> {

    /**
     * 根据角色类型查找所有模板
     *
     * @param roleType 角色类型
     * @return 模板列表
     */
    List<AgentPromptTemplateEntity> findByRoleTypeOrderByVersionDesc(String roleType);

    /**
     * 根据角色类型和激活状态查找模板
     *
     * @param roleType 角色类型
     * @param isActive 是否激活
     * @return 模板列表
     */
    List<AgentPromptTemplateEntity> findByRoleTypeAndIsActiveOrderByVersionDesc(String roleType, boolean isActive);

    /**
     * 查找角色的激活模板
     *
     * @param roleType 角色类型
     * @return 激活的模板
     */
    @Query("SELECT t FROM AgentPromptTemplateEntity t WHERE t.roleType = :roleType AND t.isActive = true ORDER BY t.version DESC LIMIT 1")
    Optional<AgentPromptTemplateEntity> findActiveByRoleType(@Param("roleType") String roleType);

    /**
     * 根据角色类型和模板类型查找
     *
     * @param roleType 角色类型
     * @param templateType 模板类型
     * @return 模板列表
     */
    List<AgentPromptTemplateEntity> findByRoleTypeAndTemplateTypeOrderByVersionDesc(String roleType, TemplateType templateType);

    /**
     * 根据角色类型和版本号查找
     *
     * @param roleType 角色类型
     * @param version 版本号
     * @return 模板
     */
    Optional<AgentPromptTemplateEntity> findByRoleTypeAndVersion(String roleType, String version);

    /**
     * 根据创建者查找模板
     *
     * @param createdBy 创建者 ID
     * @return 模板列表
     */
    List<AgentPromptTemplateEntity> findByCreatedByOrderByCreatedAtDesc(String createdBy);

    /**
     * 查找所有激活的系统模板
     *
     * @return 系统模板列表
     */
    List<AgentPromptTemplateEntity> findByTemplateTypeAndIsActiveOrderByRoleType(TemplateType templateType, boolean isActive);

    /**
     * 根据任务需求查找相关模板
     *
     * @param taskRequirement 任务需求（模糊匹配）
     * @return 模板列表
     */
    @Query("SELECT t FROM AgentPromptTemplateEntity t WHERE t.taskRequirement LIKE %:taskRequirement% ORDER BY t.createdAt DESC")
    List<AgentPromptTemplateEntity> findByTaskRequirementContaining(@Param("taskRequirement") String taskRequirement);

    /**
     * 停用角色的所有模板
     *
     * @param roleType 角色类型
     */
    @Modifying
    @Query("UPDATE AgentPromptTemplateEntity t SET t.isActive = false WHERE t.roleType = :roleType")
    void deactivateAllByRoleType(@Param("roleType") String roleType);

    /**
     * 检查角色是否存在激活的模板
     *
     * @param roleType 角色类型
     * @return 是否存在
     */
    boolean existsByRoleTypeAndIsActive(String roleType, boolean isActive);

    /**
     * 统计角色的模板数量
     *
     * @param roleType 角色类型
     * @return 模板数量
     */
    long countByRoleType(String roleType);

    /**
     * 搜索模板（支持多条件）
     *
     * @param roleType 角色类型（可选）
     * @param templateType 模板类型（可选）
     * @param isActive 是否激活（可选）
     * @return 模板列表
     */
    @Query("SELECT t FROM AgentPromptTemplateEntity t WHERE " +
           "(:roleType IS NULL OR t.roleType = :roleType) AND " +
           "(:templateType IS NULL OR t.templateType = :templateType) AND " +
           "(:isActive IS NULL OR t.isActive = :isActive) " +
           "ORDER BY t.createdAt DESC")
    List<AgentPromptTemplateEntity> searchTemplates(
        @Param("roleType") String roleType,
        @Param("templateType") TemplateType templateType,
        @Param("isActive") Boolean isActive
    );
}
