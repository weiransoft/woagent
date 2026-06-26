package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SubagentRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 子代理运行数据访问接口
 */
@Repository
public interface SubagentRunJpaRepository extends JpaRepository<SubagentRunEntity, String> {

    /**
     * 根据状态查询运行
     */
    List<SubagentRunEntity> findByStatus(String status);

    /**
     * 根据父运行 ID 查询子运行
     */
    List<SubagentRunEntity> findByParentId(String parentId);

    /**
     * 根据所有者查询运行
     */
    List<SubagentRunEntity> findByOwner(String owner);

    /**
     * 根据代理名称查询运行
     */
    List<SubagentRunEntity> findByAgentName(String agentName);

    /**
     * 查询运行中的运行
     */
    @Query("SELECT r FROM SubagentRunEntity r WHERE r.status = 'RUNNING'")
    List<SubagentRunEntity> findRunningRuns();

    /**
     * 查询过期的运行
     */
    @Query("SELECT r FROM SubagentRunEntity r WHERE r.status = 'RUNNING' AND r.heartbeat < :threshold")
    List<SubagentRunEntity> findStaleRuns(@Param("threshold") Instant threshold);

    /**
     * 根据工作空间查询运行
     */
    List<SubagentRunEntity> findByWorkspaceId(String workspaceId);

    /**
     * 统计指定状态的运行数量
     */
    long countByStatus(String status);
}
