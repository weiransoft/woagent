package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.RuleExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 规则执行仓储
 * 访问和操作规则执行数据
 */
@Repository
public interface RuleExecutionRepository extends JpaRepository<RuleExecutionEntity, String> {

    /**
     * 根据规则ID查找执行记录
     * 
     * @param ruleId 规则ID
     * @return 执行记录列表
     */
    List<RuleExecutionEntity> findByRuleId(String ruleId);

    /**
     * 根据执行状态查找执行记录
     * 
     * @param executionStatus 执行状态
     * @return 执行记录列表
     */
    List<RuleExecutionEntity> findByExecutionStatus(String executionStatus);

    /**
     * 根据规则ID和执行状态查找执行记录
     * 
     * @param ruleId 规则ID
     * @param executionStatus 执行状态
     * @return 执行记录列表
     */
    List<RuleExecutionEntity> findByRuleIdAndExecutionStatus(String ruleId, String executionStatus);
}
