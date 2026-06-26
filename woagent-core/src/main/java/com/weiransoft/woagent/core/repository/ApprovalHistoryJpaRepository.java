package com.weiransoft.woagent.core.repository;

import com.weiransoft.woagent.core.entity.ApprovalHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 审批历史JPA Repository接口
 * 继承Spring Data JPA的JpaRepository，提供基础的CRUD操作
 */
@Repository
public interface ApprovalHistoryJpaRepository extends JpaRepository<ApprovalHistoryEntity, Long> {

    /**
     * 根据审批ID查询审批历史列表
     * @param approvalId 审批ID
     * @return 审批历史列表
     */
    List<ApprovalHistoryEntity> findByApprovalIdOrderByTimestampDesc(String approvalId);
}
