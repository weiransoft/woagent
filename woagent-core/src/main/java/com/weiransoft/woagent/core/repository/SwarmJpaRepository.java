package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SwarmEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 智能体群组数据访问接口
 */
@Repository
public interface SwarmJpaRepository extends JpaRepository<SwarmEntity, String> {

    /**
     * 根据名称查询群组
     */
    List<SwarmEntity> findByName(String name);

    /**
     * 根据工作空间查询群组
     */
    List<SwarmEntity> findByWorkspaceId(String workspaceId);

    /**
     * 根据状态查询群组
     */
    List<SwarmEntity> findByStatus(String status);

    /**
     * 根据创建者查询群组
     */
    List<SwarmEntity> findByCreatedBy(String createdBy);

    /**
     * 查询激活的群组
     */
    List<SwarmEntity> findByStatusOrderByLastModifiedDesc(String status);

    /**
     * 统计工作空间中的群组数量
     */
    long countByWorkspaceId(String workspaceId);
}
