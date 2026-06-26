package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.AgentTemplateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 智能体模板数据访问接口
 *
 * 提供智能体模板的数据库操作方法
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@Repository
public interface AgentTemplateRepository extends JpaRepository<AgentTemplateEntity, String> {

    /**
     * 根据模板类型查找
     * @param type 模板类型
     * @return 模板列表
     */
    List<AgentTemplateEntity> findByType(String type);

    /**
     * 根据模板分类查找
     * @param category 模板分类
     * @return 模板列表
     */
    List<AgentTemplateEntity> findByCategory(String category);

    /**
     * 根据状态查找
     * @param status 状态
     * @return 模板列表
     */
    List<AgentTemplateEntity> findByStatus(Boolean status);

    /**
     * 根据是否内置模板查找
     * @param isBuiltin 是否内置
     * @return 模板列表
     */
    List<AgentTemplateEntity> findByIsBuiltin(Boolean isBuiltin);

    /**
     * 根据模板分类和状态查找
     * @param category 模板分类
     * @param status 状态
     * @return 模板列表
     */
    List<AgentTemplateEntity> findByCategoryAndStatus(String category, Boolean status);

    /**
     * 根据角色名称查找
     * @param role 角色名称
     * @return 模板
     */
    Optional<AgentTemplateEntity> findByRole(String role);

    /**
     * 根据模板名称查找
     * @param name 模板名称
     * @return 模板
     */
    Optional<AgentTemplateEntity> findByName(String name);

    /**
     * 根据类型查找已启用的模板
     * @param type 模板类型
     * @param status 状态
     * @return 模板列表
     */
    List<AgentTemplateEntity> findByTypeAndStatus(String type, Boolean status);

    /**
     * 查找内置模板
     * @param isBuiltin 是否内置
     * @param status 状态
     * @return 模板列表
     */
    List<AgentTemplateEntity> findByIsBuiltinAndStatus(Boolean isBuiltin, Boolean status);

    /**
     * 根据专业领域查找
     * @param specialty 专业领域
     * @return 模板列表
     */
    List<AgentTemplateEntity> findBySpecialty(String specialty);

    /**
     * 根据标签查找
     * @param tag 标签
     * @return 模板列表
     */
    @Query(value = "SELECT * FROM agent_template WHERE tags LIKE %:tag%", nativeQuery = true)
    List<AgentTemplateEntity> findByTag(@Param("tag") String tag);

    /**
     * 查找使用次数最多的模板
     * @param limit 返回数量
     * @return 模板列表
     */
    @Query(value = "SELECT * FROM agent_template WHERE status = 1 ORDER BY usage_count DESC LIMIT :limit", nativeQuery = true)
    List<AgentTemplateEntity> findTopByUsageCount(@Param("limit") int limit);

    /**
     * 查找评分最高的模板
     * @param limit 返回数量
     * @return 模板列表
     */
    @Query(value = "SELECT * FROM agent_template WHERE status = 1 AND rating IS NOT NULL ORDER BY rating DESC LIMIT :limit", nativeQuery = true)
    List<AgentTemplateEntity> findTopByRating(@Param("limit") int limit);

    /**
     * 根据关键词搜索模板
     * @param keyword 关键词
     * @return 模板列表
     */
    @Query(value = "SELECT * FROM agent_template WHERE status = 1 AND (name LIKE %:keyword% OR description LIKE %:keyword% OR role LIKE %:keyword%)", nativeQuery = true)
    List<AgentTemplateEntity> searchByKeyword(@Param("keyword") String keyword);

    /**
     * 根据类型统计模板数量
     * @param type 模板类型
     * @return 数量
     */
    long countByType(String type);

    /**
     * 根据分类统计模板数量
     * @param category 模板分类
     * @return 数量
     */
    long countByCategory(String category);

    /**
     * 检查模板是否存在
     * @param type 模板类型
     * @param role 角色名称
     * @return 是否存在
     */
    boolean existsByTypeAndRole(String type, String role);

    /**
     * 删除指定类型的模板
     * @param type 模板类型
     */
    void deleteByType(String type);
}
