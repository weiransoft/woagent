package com.weiransoft.woagent.core.service;

import com.weiransoft.woagent.core.entity.TeamMemberConfig;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import com.weiransoft.woagent.core.repository.TeamMemberConfigRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 团队成员配置服务
 */
@Service
@Transactional
@ReactiveJpaOperation
public class TeamMemberConfigService {

    /**
     * 团队成员配置 Repository
     */
    private final TeamMemberConfigRepository teamMemberConfigRepository;

    /**
     * 构造函数，通过构造器注入依赖
     * @param teamMemberConfigRepository 团队成员配置仓储
     */
    public TeamMemberConfigService(TeamMemberConfigRepository teamMemberConfigRepository) {
        this.teamMemberConfigRepository = teamMemberConfigRepository;
    }

    /**
     * 创建团队成员配置
     * @param name 成员名称
     * @param role 角色
     * @return 团队成员配置
     */
    public TeamMemberConfig create(String name, String role) {
        TeamMemberConfig config = TeamMemberConfig.create(name, role);
        return teamMemberConfigRepository.save(config);
    }

    /**
     * 根据 ID 查找团队成员配置
     * @param id 配置 ID
     * @return 团队成员配置
     */
    @Cacheable(value = "teamMemberConfig", key = "'id:' + #id")
    public Optional<TeamMemberConfig> findById(String id) {
        return teamMemberConfigRepository.findById(id);
    }

    /**
     * 根据名称查找团队成员配置
     * @param name 成员名称
     * @return 团队成员配置
     */
    @Cacheable(value = "teamMemberConfig", key = "'name:' + #name")
    public Optional<TeamMemberConfig> findByName(String name) {
        return teamMemberConfigRepository.findByName(name);
    }

    /**
     * 根据角色查找团队成员配置
     * @param role 角色
     * @return 团队成员配置
     */
    @Cacheable(value = "teamMemberConfig", key = "'role:' + #role")
    public Optional<TeamMemberConfig> findByRole(String role) {
        return teamMemberConfigRepository.findByRole(role);
    }

    /**
     * 查找所有启用的团队成员配置
     * @return 启用的团队成员配置列表
     */
    @Cacheable(value = "teamMemberConfig", key = "'all:enabled'")
    public List<TeamMemberConfig> findAllEnabled() {
        return teamMemberConfigRepository.findByEnabledTrue();
    }

    /**
     * 查找所有团队成员配置
     * @return 团队成员配置列表
     */
    @Cacheable(value = "teamMemberConfig", key = "'all'")
    public List<TeamMemberConfig> findAll() {
        return teamMemberConfigRepository.findAllByOrderByRoleAsc();
    }

    /**
     * 更新团队成员配置
     * @param config 团队成员配置
     * @return 更新后的团队成员配置
     */
    @Caching(
        put = {
            @CachePut(value = "teamMemberConfig", key = "'id:' + #config.getId()")
        },
        evict = {
            @CacheEvict(value = "teamMemberConfig", key = "'name:' + #config.getName()"),
            @CacheEvict(value = "teamMemberConfig", key = "'role:' + #config.getRole()"),
            @CacheEvict(value = "teamMemberConfig", key = "'all:enabled'"),
            @CacheEvict(value = "teamMemberConfig", key = "'all'")
        }
    )
    public TeamMemberConfig update(TeamMemberConfig config) {
        return teamMemberConfigRepository.save(config);
    }

    /**
     * 删除团队成员配置
     * @param id 配置 ID
     */
    @Caching(
        evict = {
            @CacheEvict(value = "teamMemberConfig", key = "'id:' + #id"),
            @CacheEvict(value = "teamMemberConfig", key = "'all:enabled'"),
            @CacheEvict(value = "teamMemberConfig", key = "'all'")
        }
    )
    public void delete(String id) {
        teamMemberConfigRepository.deleteById(id);
    }

    /**
     * 根据名称删除团队成员配置
     * @param name 成员名称
     */
    @Caching(
        evict = {
            @CacheEvict(value = "teamMemberConfig", key = "'name:' + #name"),
            @CacheEvict(value = "teamMemberConfig", key = "'all:enabled'"),
            @CacheEvict(value = "teamMemberConfig", key = "'all'")
        }
    )
    public void deleteByName(String name) {
        teamMemberConfigRepository.findByName(name).ifPresent(teamMemberConfigRepository::delete);
    }

    /**
     * 检查是否存在指定名称的团队成员配置
     * @param name 成员名称
     * @return 是否存在
     */
    public boolean existsByName(String name) {
        return teamMemberConfigRepository.findByName(name).isPresent();
    }

    /**
     * 检查是否存在指定角色的团队成员配置
     * @param role 角色
     * @return 是否存在
     */
    public boolean existsByRole(String role) {
        return teamMemberConfigRepository.findByRole(role).isPresent();
    }
}
