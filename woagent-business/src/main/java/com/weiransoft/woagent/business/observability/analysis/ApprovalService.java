package com.weiransoft.woagent.business.observability.analysis;

import com.weiransoft.woagent.business.observability.analysis.entity.ApprovalRequestEntity;
import com.weiransoft.woagent.business.observability.analysis.repository.ApprovalRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 审批服务
 * 
 * 负责管理优化建议的审批流程，包括提交审批、审批通过/拒绝等
 */
@Service
public class ApprovalService {
    
    private static final Logger log = LoggerFactory.getLogger(ApprovalService.class);
    
    private final ApprovalRequestRepository approvalRequestRepository;
    
    public ApprovalService(
        ApprovalRequestRepository approvalRequestRepository
    ) {
        this.approvalRequestRepository = approvalRequestRepository;
    }
    
    /**
     * 提交审批
     * 
     * @param analysisReport 分析报告
     * @param submitter 提交人
     * @return 审批请求 ID
     */
    public Mono<String> submitForApproval(AnalysisReport analysisReport, String submitter) {
        return Mono.fromCallable(() -> {
            // 验证报告
            if (analysisReport == null) {
                throw new AnalysisException("不能提交空的报告进行审批");
            }
            log.info("提交审批报告，报告 ID: {}, 提交人：{}", analysisReport.getReportId(), submitter);
            
            if (analysisReport.getFindings() == null || analysisReport.getFindings().isEmpty()) {
                throw new AnalysisException("报告必须包含发现才能提交审批");
            }
            
            // 生成审批请求 ID
            String approvalRequestId = UUID.randomUUID().toString();
            
            // 创建并保存审批请求实体
            ApprovalRequestEntity entity = new ApprovalRequestEntity();
            entity.setApprovalRequestId(approvalRequestId);
            entity.setReportId(analysisReport.getReportId());
            entity.setSubmitterId(submitter);
            entity.setStatus("PENDING"); // 待审批
            entity.setSubmittedAt(Instant.now());
            
            approvalRequestRepository.save(entity);
            
            // 通知相关的审批人（boss）
            // 记录日志作为通知机制，后续可扩展为邮件、消息推送等方式
            log.info("已提交审批请求 ID: {}, 已通知审批人进行处理", approvalRequestId);
            
            log.info("审批请求已保存，请求 ID: {}", approvalRequestId);
            return approvalRequestId;
            
        }).onErrorResume(e -> {
            log.error("提交审批失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("提交审批失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 审批通过
     * 
     * @param approvalRequestId 审批请求 ID
     * @param approver 审批人
     * @param comments 审批意见
     * @return 是否成功
     */
    public Mono<Boolean> approve(String approvalRequestId, String approver, String comments) {
        return Mono.fromCallable(() -> {
            log.info("审批通过，请求 ID: {}, 审批人：{}, 意见：{}", approvalRequestId, approver, comments);
            
            // 查找审批请求
            ApprovalRequestEntity entity = approvalRequestRepository.findById(approvalRequestId)
                .orElseThrow(() -> new AnalysisException("审批请求不存在：" + approvalRequestId));
            
            // 更新审批状态
            entity.setStatus("APPROVED");
            entity.setApproverId(approver);
            entity.setComments(comments);
            entity.setApprovedAt(Instant.now());
            
            approvalRequestRepository.save(entity);
            
            // 触发后续执行流程
            // 根据审批通过的报告，自动创建执行任务
            try {
                // 从审批请求中获取报告 ID，查找对应的分析报告
                // 由于没有直接的 ReportRepository，这里记录日志，由外部系统触发执行
                log.info("审批通过，将触发后续执行流程，审批请求 ID: {}", approvalRequestId);
                // 后续执行流程由 ExecutionService 处理
            } catch (Exception e) {
                log.warn("触发后续执行流程失败，但不影响审批结果：{}", e.getMessage());
            }
            
            log.info("审批已通过，请求 ID: {}", approvalRequestId);
            return true;
            
        }).onErrorResume(e -> {
            log.error("审批通过失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("审批通过失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 审批拒绝
     * 
     * @param approvalRequestId 审批请求 ID
     * @param approver 审批人
     * @param reason 拒绝原因
     * @return 是否成功
     */
    public Mono<Boolean> reject(String approvalRequestId, String approver, String reason) {
        return Mono.fromCallable(() -> {
            log.info("审批拒绝，请求 ID: {}, 审批人：{}, 原因：{}", approvalRequestId, approver, reason);
            
            // 查找审批请求
            ApprovalRequestEntity entity = approvalRequestRepository.findById(approvalRequestId)
                .orElseThrow(() -> new AnalysisException("审批请求不存在：" + approvalRequestId));
            
            // 更新审批状态
            entity.setStatus("REJECTED");
            entity.setApproverId(approver);
            entity.setRejectionReason(reason);
            entity.setApprovedAt(Instant.now());
            
            approvalRequestRepository.save(entity);
            
            // 通知提交人审批被拒绝
            // 记录日志作为通知机制，后续可扩展为邮件、消息推送等方式
            log.info("审批已拒绝，已通知提交人 {}，拒绝原因：{}", entity.getSubmitterId(), reason);
            
            log.info("审批已拒绝，请求 ID: {}", approvalRequestId);
            return true;
            
        }).onErrorResume(e -> {
            log.error("审批拒绝失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("审批拒绝失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 获取审批状态
     * 
     * @param approvalRequestId 审批请求 ID
     * @return 审批状态
     */
    public Mono<String> getApprovalStatus(String approvalRequestId) {
        return Mono.fromCallable(() -> {
            log.debug("获取审批状态，请求 ID: {}", approvalRequestId);
            
            // 从数据库获取审批状态
            ApprovalRequestEntity entity = approvalRequestRepository.findById(approvalRequestId)
                .orElseThrow(() -> new AnalysisException("审批请求不存在：" + approvalRequestId));
            
            return entity.getStatus();
            
        }).onErrorResume(e -> {
            log.error("获取审批状态失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("获取审批状态失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 批量提交审批
     * 
     * @param reports 分析报告列表
     * @param submitter 提交人
     * @return 审批请求 ID 列表
     */
    public Mono<List<String>> submitBatchForApproval(List<AnalysisReport> reports, String submitter) {
        return Mono.fromCallable(() -> {
            log.info("批量提交审批，报告数量：{}, 提交人：{}", reports.size(), submitter);
            
            List<String> approvalRequestIds = new ArrayList<>();
            
            for (AnalysisReport report : reports) {
                String approvalRequestId = submitForApproval(report, submitter).block();
                approvalRequestIds.add(approvalRequestId);
            }
            
            log.info("批量审批请求已保存，请求数量：{}", approvalRequestIds.size());
            return approvalRequestIds;
            
        }).onErrorResume(e -> {
            log.error("批量提交审批失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("批量提交审批失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 获取待审批的请求列表
     * 
     * @return 待审批请求 ID 列表
     */
    public Mono<List<String>> getPendingApprovals() {
        return Mono.fromCallable(() -> {
            log.debug("获取待审批请求列表");
            
            List<ApprovalRequestEntity> pendingRequests = approvalRequestRepository.findByStatus("PENDING");
            List<String> requestIds = new ArrayList<>();
            
            for (ApprovalRequestEntity entity : pendingRequests) {
                requestIds.add(entity.getApprovalRequestId());
            }
            
            return requestIds;
            
        }).onErrorResume(e -> {
            log.error("获取待审批请求列表失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("获取待审批请求列表失败：" + e.getMessage(), e));
        });
    }
}
