package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.TeamMemberConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 团队成员配置 Repository
 */
@Repository
public interface TeamMemberConfigRepository extends JpaRepository<TeamMemberConfig, String> {

    /**
     * 根据名称查找团队成员配置
     * @param name 成员名称
     * @return 团队成员配置
     */
    Optional<TeamMemberConfig> findByName(String name);

    /**
     * 根据角色查找团队成员配置
     * @param role 角色
     * @return 团队成员配置
     */
    Optional<TeamMemberConfig> findByRole(String role);

    /**
     * 查找所有启用的团队成员配置
     * @return 启用的团队成员配置列表
     */
    List<TeamMemberConfig> findByEnabledTrue();

    /**
     * 查找所有团队成员配置
     * @return 团队成员配置列表
     */
    List<TeamMemberConfig> findAllByOrderByRoleAsc();
}
