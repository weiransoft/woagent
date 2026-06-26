package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 审批JPA Repository接口
 * 继承Spring Data JPA的JpaRepository，提供基础的CRUD操作
 */
@Repository
public interface ApprovalJpaRepository extends JpaRepository<ApprovalEntity, String> {

    /**
     * 根据状态查询审批列表
     * @param status 状态
     * @return 审批列表
     */
    List<ApprovalEntity> findByStatus(String status);

    /**
     * 根据请求者ID查询审批列表
     * @param requesterId 请求者ID
     * @return 审批列表
     */
    List<ApprovalEntity> findByRequesterId(String requesterId);

    /**
     * 根据分类查询审批列表
     * @param category 分类
     * @return 审批列表
     */
    List<ApprovalEntity> findByCategory(String category);

    /**
     * 根据目标ID查询审批列表
     * @param targetId 目标ID
     * @return 审批列表
     */
    List<ApprovalEntity> findByTargetId(String targetId);

    /**
     * 根据状态统计审批数量
     * @param status 状态
     * @return 数量
     */
    long countByStatus(String status);

    /**
     * 根据分类统计审批数量
     * @param category 分类
     * @return 数量
     */
    long countByCategory(String category);

    /**
     * 根据风险等级统计审批数量
     * @param riskLevel 风险等级
     * @return 数量
     */
    long countByRiskLevel(String riskLevel);
}
