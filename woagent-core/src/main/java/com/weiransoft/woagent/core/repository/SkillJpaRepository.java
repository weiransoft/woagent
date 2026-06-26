package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SkillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 技能JPA Repository接口
 * 继承Spring Data JPA的JpaRepository，提供基础的CRUD操作
 */
@Repository
public interface SkillJpaRepository extends JpaRepository<SkillEntity, String> {

    /**
     * 根据技能ID查询技能
     * @param skillId 技能ID
     * @return 技能实体
     */
    Optional<SkillEntity> findBySkillId(String skillId);

    /**
     * 根据状态查询技能列表
     * @param status 状态
     * @return 技能列表
     */
    List<SkillEntity> findByStatus(String status);

    /**
     * 根据风险等级查询技能列表
     * @param riskLevel 风险等级
     * @return 技能列表
     */
    List<SkillEntity> findByRiskLevel(String riskLevel);

    /**
     * 根据技能ID删除技能
     * @param skillId 技能ID
     */
    void deleteBySkillId(String skillId);

    /**
     * 检查技能ID是否存在
     * @param skillId 技能ID
     * @return 是否存在
     */
    boolean existsBySkillId(String skillId);
}
