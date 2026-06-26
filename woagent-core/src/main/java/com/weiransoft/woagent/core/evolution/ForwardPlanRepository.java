package com.weiransoft.woagent.core.evolution;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 前瞻性计划数据访问接口
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Repository
public interface ForwardPlanRepository extends JpaRepository<ForwardPlanEntity, String> {

    /**
     * 根据Agent ID查找所有计划
     */
    List<ForwardPlanEntity> findByAgentIdOrderByCreatedAtDesc(String agentId);

    /**
     * 根据Agent ID和状态查找计划
     */
    List<ForwardPlanEntity> findByAgentIdAndStatusOrderByPriorityAsc(String agentId, String status);

    /**
     * 根据Agent ID查找待执行计划
     */
    @Query("SELECT p FROM ForwardPlanEntity p WHERE p.agentId = :agentId AND p.status = 'PENDING' ORDER BY p.priority ASC")
    List<ForwardPlanEntity> findPendingPlans(@Param("agentId") String agentId);

    /**
     * 根据Agent ID查找执行中计划
     */
    @Query("SELECT p FROM ForwardPlanEntity p WHERE p.agentId = :agentId AND p.status = 'IN_PROGRESS' ORDER BY p.priority ASC")
    List<ForwardPlanEntity> findInProgressPlans(@Param("agentId") String agentId);

    /**
     * 查找某目标代数的计划
     */
    Optional<ForwardPlanEntity> findByAgentIdAndTargetGeneration(String agentId, Integer targetGeneration);

    /**
     * 根据类型查找计划
     */
    List<ForwardPlanEntity> findByAgentIdAndPlanType(String agentId, String planType);

    /**
     * 统计某Agent的计划数量
     */
    long countByAgentId(String agentId);

    /**
     * 统计某Agent某状态的计划数量
     */
    long countByAgentIdAndStatus(String agentId, String status);

    /**
     * 删除某Agent的所有计划
     */
    void deleteByAgentId(String agentId);

    /**
     * 查找高优先级计划
     */
    @Query("SELECT p FROM ForwardPlanEntity p WHERE p.agentId = :agentId AND p.priority <= 3 AND p.status = 'PENDING' ORDER BY p.priority ASC")
    List<ForwardPlanEntity> findHighPriorityPlans(@Param("agentId") String agentId);
}
