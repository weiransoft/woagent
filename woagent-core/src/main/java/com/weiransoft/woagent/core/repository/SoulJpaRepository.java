package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SoulEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 灵魂数据访问接口
 * 提供灵魂实体的数据库持久化操作
 * 
 * 功能特性：
 * - CRUD 操作：创建、读取、更新、删除
 * - 查询操作：按预设名称、激活状态、工作空间等条件查询
 * - 继承 JpaRepository，支持 Spring Data JPA 的所有特性
 */
@Repository
public interface SoulJpaRepository extends JpaRepository<SoulEntity, String> {

    /**
     * 根据预设名称查询灵魂
     * 
     * @param presetName 预设名称
     * @return 灵魂列表
     */
    List<SoulEntity> findByPresetName(String presetName);

    /**
     * 根据预设名称和预设角色查询灵魂
     * 
     * @param presetName 预设名称
     * @param presetRole 预设角色
     * @return 灵魂列表
     */
    List<SoulEntity> findByPresetNameAndPresetRole(String presetName, String presetRole);

    /**
     * 查询所有激活的灵魂
     * 
     * @return 激活的灵魂列表
     */
    List<SoulEntity> findByActiveTrue();

    /**
     * 查询所有未激活的灵魂
     * 
     * @return 未激活的灵魂列表
     */
    List<SoulEntity> findByActiveFalse();

    /**
     * 根据工作空间 ID 查询灵魂
     * 
     * @param workspaceId 工作空间 ID
     * @return 灵魂列表
     */
    List<SoulEntity> findByWorkspaceId(String workspaceId);

    /**
     * 根据工作空间 ID 和激活状态查询灵魂
     * 
     * @param workspaceId 工作空间 ID
     * @param active 激活状态
     * @return 灵魂列表
     */
    List<SoulEntity> findByWorkspaceIdAndActive(String workspaceId, boolean active);

    /**
     * 根据创建者查询灵魂
     * 
     * @param createdBy 创建者 ID
     * @return 灵魂列表
     */
    List<SoulEntity> findByCreatedBy(String createdBy);

    /**
     * 根据灵魂 ID 和激活状态查询
     * 
     * @param soulId 灵魂 ID
     * @param active 激活状态
     * @return 灵魂实体
     */
    Optional<SoulEntity> findBySoulIdAndActive(String soulId, boolean active);

    /**
     * 检查灵魂 ID 是否存在
     * 
     * @param soulId 灵魂 ID
     * @return 是否存在
     */
    boolean existsBySoulId(String soulId);

    /**
     * 统计工作空间中的灵魂数量
     * 
     * @param workspaceId 工作空间 ID
     * @return 灵魂数量
     */
    long countByWorkspaceId(String workspaceId);

    /**
     * 统计激活的灵魂数量
     * 
     * @return 激活的灵魂数量
     */
    long countByActiveTrue();
}
