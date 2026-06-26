package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.Experience;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 经验数据访问接口
 */
@Repository
public interface ExperienceRepository extends JpaRepository<Experience, String> {

    /**
     * 根据智能体ID查找经验
     */
    List<Experience> findByAgentId(String agentId);

    /**
     * 根据工作空间ID查找经验
     */
    List<Experience> findByWorkspaceId(String workspaceId);

    /**
     * 根据经验类型查找经验
     */
    List<Experience> findByExperienceType(String experienceType);

    /**
     * 根据分类查找经验
     */
    List<Experience> findByCategory(String category);

    /**
     * 根据智能体ID和类型查找经验
     */
    List<Experience> findByAgentIdAndExperienceType(String agentId, String experienceType);

    /**
     * 根据智能体ID和分类查找经验
     */
    List<Experience> findByAgentIdAndCategory(String agentId, String category);

    /**
     * 根据来源查找经验
     */
    List<Experience> findBySource(String source);

    /**
     * 根据重要性排序查找经验
     */
    List<Experience> findAllByOrderByImportanceDesc();

    /**
     * 根据使用次数排序查找经验
     */
    List<Experience> findAllByOrderByUsageCountDesc();
}
