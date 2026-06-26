package com.weiransoft.woagent.business.toolmarket.repository;

import com.weiransoft.woagent.business.toolmarket.entity.ToolReviewEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户评价数据访问接口
 */
@Repository
public interface ToolReviewRepository extends JpaRepository<ToolReviewEntity, Long> {

    /**
     * 根据工具ID查找所有评价
     * 
     * @param toolId 工具ID
     * @return 评价列表
     */
    List<ToolReviewEntity> findByToolIdOrderByCreatedAtDesc(String toolId);

    /**
     * 根据工具ID和限制数量查找评价
     * 
     * @param toolId 工具ID
     * @param limit 限制数量
     * @return 评价列表
     */
    List<ToolReviewEntity> findTopNByToolIdOrderByCreatedAtDesc(String toolId, int limit);

    /**
     * 根据评价ID查找评价
     * 
     * @param reviewId 评价ID
     * @return 评价实体
     */
    java.util.Optional<ToolReviewEntity> findByReviewId(String reviewId);

    /**
     * 根据工具ID删除所有评价
     * 
     * @param toolId 工具ID
     */
    void deleteByToolId(String toolId);
}
