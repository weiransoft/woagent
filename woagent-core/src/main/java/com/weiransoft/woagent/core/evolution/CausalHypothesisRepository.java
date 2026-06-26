package com.weiransoft.woagent.core.evolution;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 因果假设数据访问接口
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Repository
public interface CausalHypothesisRepository extends JpaRepository<CausalHypothesisEntity, String> {

    /**
     * 根据Agent ID查找所有假设
     */
    List<CausalHypothesisEntity> findByAgentIdOrderByCreatedAtDesc(String agentId);

    /**
     * 根据任务ID查找假设
     */
    List<CausalHypothesisEntity> findByTaskIdOrderByCreatedAtDesc(String taskId);

    /**
     * 根据Agent ID和状态查找假设
     */
    List<CausalHypothesisEntity> findByAgentIdAndStatus(String agentId, String status);

    /**
     * 根据变异ID查找假设
     */
    Optional<CausalHypothesisEntity> findByMutationId(String mutationId);

    /**
     * 查找待验证的假设
     */
    @Query("SELECT h FROM CausalHypothesisEntity h WHERE h.agentId = :agentId AND h.status = 'PENDING' ORDER BY h.createdAt DESC")
    List<CausalHypothesisEntity> findPendingHypotheses(@Param("agentId") String agentId);

    /**
     * 查找已确认的假设
     */
    @Query("SELECT h FROM CausalHypothesisEntity h WHERE h.agentId = :agentId AND h.status = 'CONFIRMED' ORDER BY h.confidence DESC")
    List<CausalHypothesisEntity> findConfirmedHypotheses(@Param("agentId") String agentId);

    /**
     * 统计某Agent的假设数量
     */
    long countByAgentId(String agentId);

    /**
     * 统计某Agent某状态的假设数量
     */
    long countByAgentIdAndStatus(String agentId, String status);

    /**
     * 删除某Agent的所有假设
     */
    void deleteByAgentId(String agentId);
}
