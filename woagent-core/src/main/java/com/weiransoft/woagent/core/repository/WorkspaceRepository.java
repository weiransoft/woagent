package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 工作空间数据访问接口
 */
@Repository
public interface WorkspaceRepository extends JpaRepository<Workspace, String> {

    /**
     * 根据所有者ID查找工作空间
     */
    List<Workspace> findByOwnerId(String ownerId);

    /**
     * 根据状态查找工作空间
     */
    List<Workspace> findByStatus(String status);

    /**
     * 根据所有者ID和状态查找工作空间
     */
    List<Workspace> findByOwnerIdAndStatus(String ownerId, String status);

    /**
     * 根据类型查找工作空间
     */
    List<Workspace> findByWorkspaceType(String workspaceType);
}
