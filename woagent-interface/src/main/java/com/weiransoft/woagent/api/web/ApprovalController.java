package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.api.service.ApiApprovalService;
import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.security.RequirePermission;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 审批控制器
 * 提供审批请求的查询、审批、拒绝等功能
 *
 * 安全控制:
 * - 所有写操作 (approve/reject) 需要 approval:write 权限
 * - 读操作需要 approval:read 权限
 * - 统计信息需要 approval:admin 权限
 */
@RestController
@RequestMapping("/api/v1/approvals")
public class ApprovalController {

    private final ApiApprovalService approvalService;

    /**
     * 构造方法
     * @param approvalService 审批服务
     */
    public ApprovalController(ApiApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    /**
     * 获取待审批请求
     * @return 待审批请求列表
     */
    @GetMapping("/pending")
    @RequirePermission("approval:read")
    public Mono<Response<List<Map<String, Object>>>> getPendingApprovals() {
        return Mono.fromCallable(() -> Response.success(approvalService.getPendingApprovals()));
    }

    /**
     * 获取所有审批请求
     * @return 审批请求列表
     */
    @GetMapping
    @RequirePermission("approval:read")
    public Mono<Response<List<Map<String, Object>>>> getAllApprovals() {
        return Mono.fromCallable(() -> Response.success(approvalService.getAllApprovals()));
    }

    /**
     * 审批请求
     * @param requestId 审批ID
     * @param request 审批数据
     * @return 是否成功
     */
    @PostMapping("/{requestId}/approve")
    @RequirePermission("approval:write")
    public Mono<Response<Map<String, Object>>> approveRequest(
            @PathVariable String requestId,
            @RequestBody Map<String, Object> request) {
        String approverId = (String) request.get("approverId");
        String approverRole = (String) request.get("approverRole");
        String comment = (String) request.get("comment");
        
        if (approverId == null || approverId.trim().isEmpty()) {
            return Mono.just(Response.error("Approver ID is required"));
        }
        if (approverRole == null || approverRole.trim().isEmpty()) {
            return Mono.just(Response.error("Approver role is required"));
        }
        
        Boolean result = approvalService.approveRequest(requestId, approverId, approverRole, true, comment);
        if (result) {
            return Mono.just(Response.success(Map.of("success", true)));
        } else {
            return Mono.just(Response.error("Failed to approve request"));
        }
    }

    /**
     * 拒绝审批请求
     * @param requestId 审批ID
     * @param request 拒绝数据
     * @return 是否成功
     */
    @PostMapping("/{requestId}/reject")
    @RequirePermission("approval:write")
    public Mono<Response<Map<String, Object>>> rejectRequest(
            @PathVariable String requestId,
            @RequestBody Map<String, Object> request) {
        String approverId = (String) request.get("approverId");
        String approverRole = (String) request.get("approverRole");
        String comment = (String) request.get("comment");
        
        if (approverId == null || approverId.trim().isEmpty()) {
            return Mono.just(Response.error("Approver ID is required"));
        }
        if (approverRole == null || approverRole.trim().isEmpty()) {
            return Mono.just(Response.error("Approver role is required"));
        }
        
        Boolean result = approvalService.rejectRequest(requestId, approverId, approverRole, comment);
        if (result) {
            return Mono.just(Response.success(Map.of("success", true)));
        } else {
            return Mono.just(Response.error("Failed to reject request"));
        }
    }

    /**
     * 获取审批统计信息
     * @return 统计数据
     */
    @GetMapping("/stats")
    @RequirePermission("approval:admin")
    public Mono<Response<Map<String, Object>>> getApprovalStats() {
        Map<String, Object> stats = approvalService.getApprovalStats();
        return Mono.just(Response.success(stats));
    }
}
