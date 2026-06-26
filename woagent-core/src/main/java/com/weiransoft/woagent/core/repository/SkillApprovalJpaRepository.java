package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SkillApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 技能审批JPA Repository接口
 * 继承Spring Data JPA的JpaRepository，提供基础的CRUD操作
 */
@Repository
public interface SkillApprovalJpaRepository extends JpaRepository<SkillApprovalEntity, String> {

    /**
     * 根据技能ID查询审批记录
     * @param skillId 技能ID
     * @return 审批实体
     */
    Optional<SkillApprovalEntity> findBySkillId(String skillId);

    /**
     * 根据状态查询审批记录列表
     * @param status 状态
     * @return 审批列表
     */
    List<SkillApprovalEntity> findByStatus(String status);

    /**
     * 根据请求者查询审批记录列表
     * @param requestedBy 请求者
     * @return 审批列表
     */
    List<SkillApprovalEntity> findByRequestedBy(String requestedBy);
}
