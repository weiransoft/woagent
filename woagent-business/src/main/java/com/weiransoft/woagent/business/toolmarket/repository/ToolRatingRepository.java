package com.weiransoft.woagent.business.toolmarket.repository;

import com.weiransoft.woagent.business.toolmarket.entity.ToolRatingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 工具评分数据访问接口
 */
@Repository
public interface ToolRatingRepository extends JpaRepository<ToolRatingEntity, Long> {

    /**
     * 根据工具ID查找评分
     * 
     * @param toolId 工具ID
     * @return 评分实体
     */
    Optional<ToolRatingEntity> findByToolId(String toolId);

    /**
     * 根据工具ID删除评分
     * 
     * @param toolId 工具ID
     */
    void deleteByToolId(String toolId);
}
