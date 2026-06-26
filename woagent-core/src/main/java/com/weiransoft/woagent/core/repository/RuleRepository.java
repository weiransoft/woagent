package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.RuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 规则仓储
 * 访问和操作规则数据
 */
@Repository
public interface RuleRepository extends JpaRepository<RuleEntity, String> {

    /**
     * 根据规则类型查找规则列表
     * 
     * @param ruleType 规则类型
     * @return 规则列表
     */
    List<RuleEntity> findByRuleType(String ruleType);

    /**
     * 根据规则分类查找规则列表
     * 
     * @param ruleCategory 规则分类
     * @return 规则列表
     */
    List<RuleEntity> findByRuleCategory(String ruleCategory);

    /**
     * 根据启用状态查找规则列表
     * 
     * @param enabled 启用状态
     * @return 规则列表
     */
    List<RuleEntity> findByEnabled(Boolean enabled);

    /**
     * 根据触发类型查找规则列表
     * 
     * @param triggerType 触发类型
     * @return 规则列表
     */
    List<RuleEntity> findByTriggerType(String triggerType);

    /**
     * 根据优先级查找规则列表（按优先级排序）
     * 
     * @return 规则列表
     */
    List<RuleEntity> findAllByOrderByPriorityAsc();

    /**
     * 根据知识库ID查找关联规则
     * 
     * @param knowledgeBaseId 知识库ID
     * @return 规则列表
     */
    List<RuleEntity> findByKnowledgeBaseIdsContaining(String knowledgeBaseId);

    /**
     * 根据经验类型查找关联规则
     * 
     * @param experienceType 经验类型
     * @return 规则列表
     */
    List<RuleEntity> findByExperienceTypesContaining(String experienceType);
}
