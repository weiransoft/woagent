package com.weiransoft.woagent.business.swarm.workflow;

import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 工作流引擎接口
 * 定义工作流管理的核心操作
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public interface IWorkflowEngine {

    /**
     * 创建工作流
     * 
     * @param name 工作流名称
     * @param description 工作流描述
     * @param phaseDefinitions 阶段定义列表
     * @return 工作流 Mono
     */
    Mono<Workflow> createWorkflow(String name, String description, List<PhaseDefinition> phaseDefinitions);

    /**
     * 启动工作流
     * 
     * @param workflowId 工作流 ID
     * @return 阶段转换 Mono
     */
    Mono<PhaseTransition> startWorkflow(String workflowId);

    /**
     * 推进阶段
     * 
     * @param workflowId 工作流 ID
     * @param deliverableList 交付物列表
     * @return 阶段转换 Mono
     */
    Mono<PhaseTransition> advancePhase(String workflowId, List<Deliverable> deliverableList);

    /**
     * 检查阶段完成状态
     * 
     * @param workflowId 工作流 ID
     * @param phaseId 阶段 ID
     * @return 完成状态 Mono
     */
    Mono<CompletionStatus> checkPhaseCompletion(String workflowId, String phaseId);

    /**
     * 暂停工作流
     * 
     * @param workflowId 工作流 ID
     * @return 是否成功 Mono
     */
    Mono<Boolean> pauseWorkflow(String workflowId);

    /**
     * 恢复工作流
     * 
     * @param workflowId 工作流 ID
     * @return 是否成功 Mono
     */
    Mono<Boolean> resumeWorkflow(String workflowId);

    /**
     * 取消工作流
     * 
     * @param workflowId 工作流 ID
     * @param reason 取消原因
     * @return 是否成功 Mono
     */
    Mono<Boolean> cancelWorkflow(String workflowId, String reason);

    /**
     * 获取工作流状态报告
     * 
     * @param workflowId 工作流 ID
     * @return 状态报告 Mono
     */
    Mono<WorkflowStatusReport> getWorkflowStatus(String workflowId);

    /**
     * 请求阶段审批
     * 
     * @param workflowId 工作流 ID
     * @param phaseId 阶段 ID
     * @param approverId 审批者 ID
     * @param reason 审批原因
     * @return 是否成功 Mono
     */
    Mono<Boolean> requestPhaseApproval(String workflowId, String phaseId, String approverId, String reason);

    /**
     * 提供审批
     * 
     * @param workflowId 工作流 ID
     * @param phaseId 阶段 ID
     * @param approverId 审批者 ID
     * @param approved 是否批准
     * @param comment 审批意见
     * @return 是否成功 Mono
     */
    Mono<Boolean> provideApproval(String workflowId, String phaseId, String approverId, boolean approved, String comment);

    /**
     * 获取工作流
     * 
     * @param workflowId 工作流 ID
     * @return 工作流 Mono
     */
    Mono<Workflow> getWorkflow(String workflowId);

    /**
     * 获取阶段
     * 
     * @param phaseId 阶段 ID
     * @return 阶段 Mono
     */
    Mono<WorkflowPhase> getPhase(String phaseId);
}
