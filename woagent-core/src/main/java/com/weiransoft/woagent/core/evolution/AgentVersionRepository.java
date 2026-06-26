package com.weiransoft.woagent.core.evolution;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Agent版本数据访问接口
 *
 * 提供Agent版本历史的数据库操作方法。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Repository
public interface AgentVersionRepository extends JpaRepository<AgentVersionEntity, String> {

    /**
     * 根据Agent ID查找所有版本
     *
     * @param agentId Agent ID
     * @return 版本列表（按创建时间倒序）
     */
    List<AgentVersionEntity> findByAgentIdOrderByCreatedAtDesc(String agentId);

    /**
     * 根据种群ID查找所有版本
     *
     * @param populationId 种群ID
     * @return 版本列表
     */
    List<AgentVersionEntity> findByPopulationIdOrderByCreatedAtDesc(String populationId);

    /**
     * 根据Agent ID查找活跃版本
     *
     * @param agentId Agent ID
     * @return 活跃版本
     */
    Optional<AgentVersionEntity> findByAgentIdAndIsActiveTrue(String agentId);

    /**
     * 根据代数查找版本
     *
     * @param agentId Agent ID
     * @param generation 代数
     * @return 版本列表
     */
    List<AgentVersionEntity> findByAgentIdAndGeneration(String agentId, Integer generation);

    /**
     * 查找某一代中性能最优的版本
     *
     * @param populationId 种群ID
     * @param generation 代数
     * @return 最优版本
     */
    Optional<AgentVersionEntity> findTopByPopulationIdAndGenerationOrderByPerformanceScoreDesc(
            String populationId, Integer generation);

    /**
     * 查找某Agent性能最优的版本
     *
     * @param agentId Agent ID
     * @return 最优版本
     */
    Optional<AgentVersionEntity> findTopByAgentIdOrderByPerformanceScoreDesc(String agentId);

    /**
     * 根据组件类型查找版本
     *
     * @param agentId Agent ID
     * @param componentType 组件类型
     * @return 版本列表
     */
    List<AgentVersionEntity> findByAgentIdAndComponentType(String agentId, String componentType);

    /**
     * 查找未归档的版本
     *
     * @param populationId 种群ID
     * @return 未归档版本列表
     */
    List<AgentVersionEntity> findByPopulationIdAndIsArchivedFalse(String populationId);

    /**
     * 统计某Agent的版本数量
     *
     * @param agentId Agent ID
     * @return 版本数量
     */
    long countByAgentId(String agentId);

    /**
     * 统计某代数的版本数量
     *
     * @param populationId 种群ID
     * @param generation 代数
     * @return 版本数量
     */
    long countByPopulationIdAndGeneration(String populationId, Integer generation);

    /**
     * 查找最近的N个版本
     *
     * @param agentId Agent ID
     * @param limit 数量限制
     * @return 版本列表
     */
    @Query("SELECT v FROM AgentVersionEntity v WHERE v.agentId = :agentId ORDER BY v.createdAt DESC LIMIT :limit")
    List<AgentVersionEntity> findRecentVersions(@Param("agentId") String agentId, @Param("limit") int limit);

    /**
     * 查找某Agent的最高代数
     *
     * @param agentId Agent ID
     * @return 最高代数
     */
    @Query("SELECT MAX(v.generation) FROM AgentVersionEntity v WHERE v.agentId = :agentId")
    Optional<Integer> findMaxGenerationByAgentId(@Param("agentId") String agentId);

    /**
     * 根据父版本ID查找子版本
     *
     * @param parentVersionId 父版本ID
     * @return 子版本列表
     */
    List<AgentVersionEntity> findByParentVersionId(String parentVersionId);
}
