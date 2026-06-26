package com.weiransoft.woagent.core.security.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 审批管理器
 * 负责管理工具执行的审批流程
 */
@Component("securityApprovalManager")
public class ApprovalManager {

    private static final Logger logger = LoggerFactory.getLogger(ApprovalManager.class);

    private final ApprovalRepository approvalRepository;

    /**
     * 构造方法
     * 
     * @param approvalRepository 审批请求仓储
     */
    public ApprovalManager(ApprovalRepository approvalRepository) {
        this.approvalRepository = approvalRepository;
    }

    /**
     * 创建审批请求
     * 
     * @param toolName 工具名称
     * @param userId 用户 ID
     * @param reason 请求原因
     * @param riskLevel 风险等级
     * @return 审批请求
     */
    public Mono<ApprovalRequest> createApprovalRequest(String toolName, String userId, 
                                                        String reason, RiskLevel riskLevel) {
        return Mono.fromCallable(() -> {
            logger.info("创建审批请求：toolName={}, userId={}, riskLevel={}", toolName, userId, riskLevel);
            
            ApprovalRequest request = new ApprovalRequest(toolName, userId, reason, riskLevel);
            return request;
        }).flatMap(approvalRepository::save);
    }

    /**
     * 检查是否有待审批的请求
     * 
     * @param userId 用户 ID
     * @param toolName 工具名称
     * @return 是否有待审批的请求
     */
    public Mono<Boolean> hasPendingRequest(String userId, String toolName) {
        return approvalRepository.hasPendingRequest(userId, toolName);
    }

    /**
     * 获取待审批请求
     * 
     * @param userId 用户 ID
     * @return 待审批请求列表
     */
    public Mono<List<ApprovalRequest>> getPendingRequests(String userId) {
        return approvalRepository.findPendingByUserId(userId);
    }

    /**
     * 批准请求
     * 
     * @param requestId 审批请求 ID
     * @param approverId 审批人 ID
     * @param comment 审批意见
     * @return 更新后的审批请求
     */
    public Mono<ApprovalRequest> approveRequest(String requestId, String approverId, String comment) {
        return approvalRepository.findById(requestId)
                .flatMap(request -> {
                    if (request == null) {
                        return Mono.error(new IllegalArgumentException("审批请求不存在：" + requestId));
                    }
                    
                    if (!request.isPending()) {
                        return Mono.error(new IllegalStateException("审批请求已处理：" + requestId));
                    }
                    
                    request.approve(approverId, comment);
                    logger.info("批准审批请求：requestId={}, approver={}", requestId, approverId);
                    
                    return approvalRepository.update(request);
                });
    }

    /**
     * 拒绝请求
     * 
     * @param requestId 审批请求 ID
     * @param approverId 审批人 ID
     * @param comment 拒绝原因
     * @return 更新后的审批请求
     */
    public Mono<ApprovalRequest> rejectRequest(String requestId, String approverId, String comment) {
        return approvalRepository.findById(requestId)
                .flatMap(request -> {
                    if (request == null) {
                        return Mono.error(new IllegalArgumentException("审批请求不存在：" + requestId));
                    }
                    
                    if (!request.isPending()) {
                        return Mono.error(new IllegalStateException("审批请求已处理：" + requestId));
                    }
                    
                    request.reject(approverId, comment);
                    logger.info("拒绝审批请求：requestId={}, approver={}", requestId, approverId);
                    
                    return approvalRepository.update(request);
                });
    }

    /**
     * 检查请求是否已批准
     * 
     * @param userId 用户 ID
     * @param toolName 工具名称
     * @return 是否已批准
     */
    public Mono<Boolean> isApproved(String userId, String toolName) {
        return approvalRepository.findByUserId(userId)
                .map(requests -> {
                    for (ApprovalRequest request : requests) {
                        if (request.getToolName().equals(toolName) && request.isApproved()) {
                            // 检查审批是否在有效期内（例如 24 小时）
                            if (request.getApprovedAt() != null) {
                                Duration sinceApproval = Duration.between(request.getApprovedAt(), Instant.now());
                                if (sinceApproval.toHours() < 24) {
                                    return true;
                                }
                            }
                        }
                    }
                    return false;
                });
    }

    /**
     * 获取所有待审批请求（管理员接口）
     * 
     * @return 待审批请求列表
     */
    public Mono<List<ApprovalRequest>> getAllPendingRequests() {
        return approvalRepository.findAllPending();
    }

    /**
     * 自动审批（仅用于测试或特定场景）
     * 
     * @param requestId 审批请求 ID
     * @return 更新后的审批请求
     */
    public Mono<ApprovalRequest> autoApprove(String requestId) {
        return approveRequest(requestId, "system", "自动审批");
    }
}
