package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.Agent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 智能体数据访问接口
 */
@Repository
public interface AgentRepository extends JpaRepository<Agent, String> {

    /**
     * 根据工作空间ID查找智能体
     */
    List<Agent> findByWorkspaceId(String workspaceId);

    /**
     * 根据状态查找智能体
     */
    List<Agent> findByStatus(String status);

    /**
     * 根据类型查找智能体
     */
    List<Agent> findByAgentType(String agentType);

    /**
     * 根据工作空间ID和状态查找智能体
     */
    List<Agent> findByWorkspaceIdAndStatus(String workspaceId, String status);

    /**
     * 根据创建者查找智能体
     */
    List<Agent> findByCreatedBy(String createdBy);

    /**
     * 根据灵魂ID查找智能体
     */
    List<Agent> findBySoulId(String soulId);
}
