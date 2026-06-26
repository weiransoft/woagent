package com.weiransoft.woagent.business.observability.analysis.repository;

import com.weiransoft.woagent.business.observability.analysis.entity.ExecutionTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 执行任务仓储接口
 */
@Repository
public interface ExecutionTaskRepository extends JpaRepository<ExecutionTaskEntity, String> {
    
    /**
     * 根据审批请求 ID 查找执行任务列表
     * 
     * @param approvalRequestId 审批请求 ID
     * @return 执行任务列表
     */
    List<ExecutionTaskEntity> findByApprovalRequestId(String approvalRequestId);
    
    /**
     * 根据执行人 ID 查找执行任务列表
     * 
     * @param executorId 执行人 ID
     * @return 执行任务列表
     */
    List<ExecutionTaskEntity> findByExecutorId(String executorId);
    
    /**
     * 根据状态查找执行任务列表
     * 
     * @param status 状态
     * @return 执行任务列表
     */
    List<ExecutionTaskEntity> findByStatus(String status);
    
    /**
     * 根据执行人 ID 和状态查找执行任务列表
     * 
     * @param executorId 执行人 ID
     * @param status 状态
     * @return 执行任务列表
     */
    List<ExecutionTaskEntity> findByExecutorIdAndStatus(String executorId, String status);
}
