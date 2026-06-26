package com.weiransoft.woagent.api.service;

import com.weiransoft.woagent.business.approval.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * API 审批服务
 * 处理审批相关的业务逻辑
 */
@Service("apiApprovalService")
public class ApiApprovalService {

    private final ApprovalManager approvalManager;

    /**
     * 构造方法
     * @param approvalManager 审批管理器
     */
    public ApiApprovalService(ApprovalManager approvalManager) {
        this.approvalManager = approvalManager;
    }

    /**
     * 获取待审批请求
     * @return 待审批请求列表
     */
    public List<Map<String, Object>> getPendingApprovals() {
        return approvalManager.getPendingApprovals().stream()
                .map(this::convertToMap)
                .collect(Collectors.toList());
    }

    /**
     * 获取所有审批请求
     * @return 审批请求列表
     */
    public List<Map<String, Object>> getAllApprovals() {
        return approvalManager.getApprovalHistory(null, null, Integer.MAX_VALUE).stream()
                .map(this::convertToMap)
                .collect(Collectors.toList());
    }

    /**
     * 审批请求
     * @param requestId 审批 ID
     * @param approverId 审批人 ID
     * @param approverRole 审批人角色
     * @param approved 是否批准
     * @param comment 审批意见
     * @return 是否成功
     */
    public Boolean approveRequest(String requestId, String approverId, String approverRole, 
                                  boolean approved, String comment) {
        ApprovalManager.ApproverRole role = ApprovalManager.ApproverRole.valueOf(approverRole);
        return approvalManager.makeDecision(requestId, approverId, role, approved, comment);
    }

    /**
     * 拒绝审批请求
     * @param requestId 审批 ID
     * @param approverId 审批人 ID
     * @param approverRole 审批人角色
     * @param comment 拒绝意见
     * @return 是否成功
     */
    public Boolean rejectRequest(String requestId, String approverId, String approverRole, 
                                 String comment) {
        ApprovalManager.ApproverRole role = ApprovalManager.ApproverRole.valueOf(approverRole);
        return approvalManager.makeDecision(requestId, approverId, role, false, comment);
    }

    /**
     * 获取审批统计信息
     * @return 统计数据
     */
    public Map<String, Object> getApprovalStats() {
        return approvalManager.getStats();
    }

    /**
     * 将审批请求转换为 Map
     * @param request 审批请求
     * @return Map
     */
    private Map<String, Object> convertToMap(ApprovalManager.ApprovalRequest request) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", request.getId());
        map.put("title", request.getTitle());
        map.put("description", request.getDescription());
        map.put("category", request.getCategory().name());
        map.put("type", request.getType().name());
        map.put("riskLevel", request.getRiskLevel().name());
        map.put("requesterId", request.getRequesterId());
        map.put("requesterRole", request.getRequesterRole().name());
        map.put("targetId", request.getTargetId());
        map.put("targetName", request.getTargetName());
        map.put("status", request.getStatus().name());
        map.put("approverId", request.getApproverId());
        map.put("approvalComment", request.getApprovalComment());
        map.put("requestTime", request.getRequestTime());
        map.put("approvalTime", request.getApprovalTime());
        map.put("expiryTime", request.getExpiryTime());
        map.put("details", request.getDetails());
        map.put("history", request.getHistory().stream()
                .map(h -> {
                    Map<String, Object> historyMap = new java.util.HashMap<>();
                    historyMap.put("action", h.getAction());
                    historyMap.put("operatorId", h.getOperatorId());
                    historyMap.put("operatorRole", h.getOperatorRole().name());
                    historyMap.put("timestamp", h.getTimestamp());
                    historyMap.put("comment", h.getComment());
                    return historyMap;
                })
                .collect(Collectors.toList()));
        return map;
    }
}
