package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.SkillEntity;
import com.weiransoft.woagent.core.entity.SkillApprovalEntity;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 技能仓库接口，用于数据库操作
 */
public interface SkillRepository {
    
    /**
     * 保存技能到数据库
     * @param skill 技能实体
     * @return 保存后的技能实体
     */
    Mono<SkillEntity> save(SkillEntity skill);
    
    /**
     * 根据技能ID查询技能
     * @param skillId 技能ID
     * @return 技能实体
     */
    Mono<SkillEntity> findBySkillId(String skillId);
    
    /**
     * 根据ID查询技能
     * @param id 数据库ID
     * @return 技能实体
     */
    Mono<SkillEntity> findById(String id);
    
    /**
     * 查询所有技能
     * @return 技能列表
     */
    Flux<SkillEntity> findAll();
    
    /**
     * 根据状态查询技能
     * @param status 状态
     * @return 技能列表
     */
    Flux<SkillEntity> findByStatus(String status);
    
    /**
     * 根据风险等级查询技能
     * @param riskLevel 风险等级
     * @return 技能列表
     */
    Flux<SkillEntity> findByRiskLevel(String riskLevel);
    
    /**
     * 更新技能
     * @param skill 技能实体
     * @return 更新后的技能实体
     */
    Mono<SkillEntity> update(SkillEntity skill);
    
    /**
     * 删除技能
     * @param skillId 技能ID
     * @return 删除结果
     */
    Mono<Boolean> deleteBySkillId(String skillId);
    
    /**
     * 保存技能审批记录
     * @param approval 审批实体
     * @return 保存后的审批实体
     */
    Mono<SkillApprovalEntity> saveApproval(SkillApprovalEntity approval);
    
    /**
     * 根据技能ID查询审批记录
     * @param skillId 技能ID
     * @return 审批实体
     */
    Mono<SkillApprovalEntity> findApprovalBySkillId(String skillId);
    
    /**
     * 根据状态查询审批记录
     * @param status 状态
     * @return 审批列表
     */
    Flux<SkillApprovalEntity> findApprovalsByStatus(String status);
    
    /**
     * 更新审批记录
     * @param approval 审批实体
     * @return 更新后的审批实体
     */
    Mono<SkillApprovalEntity> updateApproval(SkillApprovalEntity approval);
}
