package com.weiransoft.woagent.business.observability.analysis.repository;

import com.weiransoft.woagent.business.observability.analysis.entity.ApprovalRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 审批请求仓储接口
 */
@Repository
public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequestEntity, String> {
    
    /**
     * 根据报告 ID 查找审批请求
     * 
     * @param reportId 报告 ID
     * @return 审批请求
     */
    Optional<ApprovalRequestEntity> findByReportId(String reportId);
    
    /**
     * 根据提交人 ID 查找审批请求列表
     * 
     * @param submitterId 提交人 ID
     * @return 审批请求列表
     */
    List<ApprovalRequestEntity> findBySubmitterId(String submitterId);
    
    /**
     * 根据审批人 ID 查找审批请求列表
     * 
     * @param approverId 审批人 ID
     * @return 审批请求列表
     */
    List<ApprovalRequestEntity> findByApproverId(String approverId);
    
    /**
     * 根据状态查找审批请求列表
     * 
     * @param status 状态
     * @return 审批请求列表
     */
    List<ApprovalRequestEntity> findByStatus(String status);
    
    /**
     * 根据提交人 ID 和状态查找审批请求列表
     * 
     * @param submitterId 提交人 ID
     * @param status 状态
     * @return 审批请求列表
     */
    List<ApprovalRequestEntity> findBySubmitterIdAndStatus(String submitterId, String status);
}
