package com.weiransoft.woagent.business.approval;

import com.weiransoft.woagent.core.entity.ApprovalEntity;
import com.weiransoft.woagent.core.entity.ApprovalHistoryEntity;
import com.weiransoft.woagent.core.repository.ApprovalRepository;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 审批管理器
 * 为整个 WoAgent 系统提供统一的审批机制
 * 支持配置审批、技能审批、工具审批、工作流审批等多种类型
 */
@Component("businessApprovalManager")
public class ApprovalManager {

    private static final Logger logger = LoggerFactory.getLogger(ApprovalManager.class);

    private final ApprovalRepository approvalRepository;
    private final Map<String, ApprovalRequest> approvalRequests = new ConcurrentHashMap<>();
    private final Map<ApprovalCategory, ApprovalPolicy> approvalPolicies = new ConcurrentHashMap<>();

    public ApprovalManager(ApprovalRepository approvalRepository) {
        this.approvalRepository = approvalRepository;
        initializeDefaultPolicies();
        loadFromDatabase();
    }

    /**
     * 从数据库加载审批请求
     */
    private void loadFromDatabase() {
        try {
            // 加载所有审批策略
            approvalRepository.findAllPolicies().subscribe(policyEntity -> {
                try {
                    ApprovalCategory category = ApprovalCategory.valueOf(policyEntity.getCategory());
                    ApprovalPolicy policy = ApprovalPolicy.builder()
                            .category(category)
                            .requireBossApproval(RiskLevel.valueOf(policyEntity.getRequireBossApproval()))
                            .requireAdminApproval(RiskLevel.valueOf(policyEntity.getRequireAdminApproval()))
                            .requireUserApproval(RiskLevel.valueOf(policyEntity.getRequireUserApproval()))
                            .maxApprovalLevel(ApproverRole.valueOf(policyEntity.getMaxApprovalLevel()))
                            .approvalTimeoutHours(policyEntity.getApprovalTimeoutHours())
                            .allowSelfApproval(policyEntity.getAllowSelfApproval())
                            .build();
                    approvalPolicies.put(category, policy);
                } catch (Exception e) {
                    logger.warn("加载审批策略失败: {}", e.getMessage());
                }
            });

            // 加载所有审批请求
            approvalRepository.findByStatus(ApprovalStatus.PENDING.name())
                    .concatWith(approvalRepository.findByStatus(ApprovalStatus.APPROVED.name()))
                    .concatWith(approvalRepository.findByStatus(ApprovalStatus.REJECTED.name()))
                    .concatWith(approvalRepository.findByStatus(ApprovalStatus.CANCELLED.name()))
                    .concatWith(approvalRepository.findByStatus(ApprovalStatus.EXPIRED.name()))
                    .subscribe(approvalEntity -> {
                        try {
                            ApprovalRequest request = new ApprovalRequest();
                            request.setId(approvalEntity.getId());
                            request.setTitle(approvalEntity.getTitle());
                            request.setDescription(approvalEntity.getDescription());
                            request.setCategory(ApprovalCategory.valueOf(approvalEntity.getCategory()));
                            request.setType(ApprovalType.valueOf(approvalEntity.getType()));
                            request.setRiskLevel(RiskLevel.valueOf(approvalEntity.getRiskLevel()));
                            request.setRequesterId(approvalEntity.getRequesterId());
                            request.setRequesterRole(ApproverRole.valueOf(approvalEntity.getRequesterRole()));
                            request.setTargetId(approvalEntity.getTargetId());
                            request.setTargetName(approvalEntity.getTargetName());
                            request.setStatus(ApprovalStatus.valueOf(approvalEntity.getStatus()));
                            request.setApproverId(approvalEntity.getApproverId());
                            request.setApprovalComment(approvalEntity.getApprovalComment());
                            
                            if (approvalEntity.getRequestTime() != null) {
                                request.setRequestTime(approvalEntity.getRequestTime().atZone(java.time.ZoneId.systemDefault()).toInstant());
                            }
                            if (approvalEntity.getExpiryTime() != null) {
                                request.setExpiryTime(approvalEntity.getExpiryTime().atZone(java.time.ZoneId.systemDefault()).toInstant());
                            }
                            if (approvalEntity.getApprovalTime() != null) {
                                request.setApprovalTime(approvalEntity.getApprovalTime().atZone(java.time.ZoneId.systemDefault()).toInstant());
                            }

                            // 加载审批历史
                            approvalRepository.findHistoryByApprovalId(approvalEntity.getId())
                                    .subscribe(historyEntity -> {
                                        ApprovalHistory history = new ApprovalHistory(
                                                historyEntity.getAction(),
                                                historyEntity.getOperatorId(),
                                                ApproverRole.valueOf(historyEntity.getOperatorRole())
                                        );
                                        history.setComment(historyEntity.getComment());
                                        history.setTimestamp(historyEntity.getTimestamp().atZone(java.time.ZoneId.systemDefault()).toInstant());
                                        request.getHistory().add(history);
                                    });

                            approvalRequests.put(request.getId(), request);
                        } catch (Exception e) {
                            logger.warn("加载审批请求失败: {}", e.getMessage());
                        }
                    });

            logger.info("从数据库加载审批数据完成");
        } catch (Exception e) {
            logger.error("加载数据库数据失败: {}", e.getMessage());
        }
    }

    private void initializeDefaultPolicies() {
        registerPolicy(ApprovalCategory.CONFIG, ApprovalPolicy.builder()
                .category(ApprovalCategory.CONFIG)
                .requireBossApproval(RiskLevel.CRITICAL)
                .requireAdminApproval(RiskLevel.HIGH)
                .requireUserApproval(RiskLevel.MEDIUM)
                .maxApprovalLevel(ApproverRole.BOSS)
                .build());

        registerPolicy(ApprovalCategory.SKILL, ApprovalPolicy.builder()
                .category(ApprovalCategory.SKILL)
                .requireBossApproval(RiskLevel.HIGH)
                .requireAdminApproval(RiskLevel.MEDIUM)
                .requireUserApproval(RiskLevel.LOW)
                .maxApprovalLevel(ApproverRole.BOSS)
                .build());

        registerPolicy(ApprovalCategory.TOOL, ApprovalPolicy.builder()
                .category(ApprovalCategory.TOOL)
                .requireBossApproval(RiskLevel.HIGH)
                .requireAdminApproval(RiskLevel.MEDIUM)
                .requireUserApproval(RiskLevel.LOW)
                .maxApprovalLevel(ApproverRole.BOSS)
                .build());

        registerPolicy(ApprovalCategory.WORKFLOW, ApprovalPolicy.builder()
                .category(ApprovalCategory.WORKFLOW)
                .requireBossApproval(RiskLevel.CRITICAL)
                .requireAdminApproval(RiskLevel.HIGH)
                .requireUserApproval(RiskLevel.MEDIUM)
                .maxApprovalLevel(ApproverRole.BOSS)
                .build());

        registerPolicy(ApprovalCategory.SWARM, ApprovalPolicy.builder()
                .category(ApprovalCategory.SWARM)
                .requireBossApproval(RiskLevel.HIGH)
                .requireAdminApproval(RiskLevel.MEDIUM)
                .requireUserApproval(RiskLevel.LOW)
                .maxApprovalLevel(ApproverRole.BOSS)
                .build());
    }

    /**
     * 审批类别
     */
    public enum ApprovalCategory {
        CONFIG("配置审批", "系统配置修改审批"),
        SKILL("技能审批", "技能安装执行审批"),
        TOOL("工具审批", "工具安装执行审批"),
        WORKFLOW("工作流审批", "工作流创建执行审批"),
        SWARM("智能体集群审批", "智能体集群操作审批"),
        MEMORY("记忆审批", "敏感记忆访问审批"),
        CUSTOM("自定义审批", "自定义业务审批");

        private final String displayName;
        private final String description;

        ApprovalCategory(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() { return displayName; }
        public String getDescription() { return description; }
    }

    /**
     * 审批类型
     */
    public enum ApprovalType {
        CREATE("创建"),
        UPDATE("更新"),
        DELETE("删除"),
        EXECUTE("执行"),
        INSTALL("安装"),
        UNINSTALL("卸载"),
        ENABLE("启用"),
        DISABLE("禁用"),
        EXPORT("导出"),
        IMPORT("导入");

        private final String displayName;

        ApprovalType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() { return displayName; }
    }

    /**
     * 风险等级
     */
    public enum RiskLevel {
        LOW("低风险", 1, false),
        MEDIUM("中风险", 2, false),
        HIGH("高风险", 3, true),
        CRITICAL("极高风险", 4, true);

        private final String displayName;
        private final int level;
        private final boolean requiresApproval;

        RiskLevel(String displayName, int level, boolean requiresApproval) {
            this.displayName = displayName;
            this.level = level;
            this.requiresApproval = requiresApproval;
        }

        public String getDisplayName() { return displayName; }
        public int getLevel() { return level; }
        public boolean requiresApproval() { return requiresApproval; }
    }

    /**
     * 审批状态
     */
    public enum ApprovalStatus {
        PENDING("待审批", "等待审批决策"),
        APPROVED("已批准", "已通过审批"),
        REJECTED("已拒绝", "审批被拒绝"),
        CANCELLED("已取消", "审批请求已取消"),
        EXPIRED("已过期", "审批请求已过期");

        private final String displayName;
        private final String description;

        ApprovalStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() { return displayName; }
        public String getDescription() { return description; }
    }

    /**
     * 审批角色
     */
    public enum ApproverRole {
        USER("用户", 1),
        DEVELOPER("开发者", 2),
        ADMIN("管理员", 3),
        BOSS("BOSS", 4);

        private final String displayName;
        private final int level;

        ApproverRole(String displayName, int level) {
            this.displayName = displayName;
            this.level = level;
        }

        public String getDisplayName() { return displayName; }
        public int getLevel() { return level; }

        public boolean canApprove(RiskLevel riskLevel, ApproverRole requiredRole) {
            if (this.level >= requiredRole.level) return true;
            if (riskLevel == RiskLevel.CRITICAL && this != BOSS) return false;
            return this.level >= requiredRole.level;
        }
    }

    /**
     * 审批策略
     */
    public static class ApprovalPolicy {
        private ApprovalCategory category;
        private RiskLevel requireBossApproval;
        private RiskLevel requireAdminApproval;
        private RiskLevel requireUserApproval;
        private ApproverRole maxApprovalLevel;
        private int approvalTimeoutHours = 24;
        private boolean allowSelfApproval = false;

        public static Builder builder() {
            return new Builder();
        }

        public static class Builder {
            private final ApprovalPolicy policy = new ApprovalPolicy();

            public Builder category(ApprovalCategory category) {
                policy.category = category;
                return this;
            }

            public Builder requireBossApproval(RiskLevel level) {
                policy.requireBossApproval = level;
                return this;
            }

            public Builder requireAdminApproval(RiskLevel level) {
                policy.requireAdminApproval = level;
                return this;
            }

            public Builder requireUserApproval(RiskLevel level) {
                policy.requireUserApproval = level;
                return this;
            }

            public Builder maxApprovalLevel(ApproverRole role) {
                policy.maxApprovalLevel = role;
                return this;
            }

            public Builder approvalTimeoutHours(int hours) {
                policy.approvalTimeoutHours = hours;
                return this;
            }

            public Builder allowSelfApproval(boolean allow) {
                policy.allowSelfApproval = allow;
                return this;
            }

            public ApprovalPolicy build() {
                return policy;
            }
        }

        public ApprovalCategory getCategory() { return category; }
        public RiskLevel getRequireBossApproval() { return requireBossApproval; }
        public RiskLevel getRequireAdminApproval() { return requireAdminApproval; }
        public RiskLevel getRequireUserApproval() { return requireUserApproval; }
        public ApproverRole getMaxApprovalLevel() { return maxApprovalLevel; }
        public int getApprovalTimeoutHours() { return approvalTimeoutHours; }
        public boolean isAllowSelfApproval() { return allowSelfApproval; }
    }

    /**
     * 审批请求
     */
    public static class ApprovalRequest {
        private String id;
        private String title;
        private String description;
        private ApprovalCategory category;
        private ApprovalType type;
        private RiskLevel riskLevel;
        private String requesterId;
        private ApproverRole requesterRole;
        private String targetId;
        private String targetName;
        private Map<String, Object> details;
        private ApprovalStatus status;
        private Instant requestTime;
        private Instant expiryTime;
        private String approverId;
        private Instant approvalTime;
        private String approvalComment;
        private List<ApprovalHistory> history;

        public ApprovalRequest() {
            this.id = "APPROVAL_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            this.status = ApprovalStatus.PENDING;
            this.requestTime = Instant.now();
            this.history = new ArrayList<>();
        }

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public ApprovalCategory getCategory() { return category; }
        public void setCategory(ApprovalCategory category) { this.category = category; }
        public ApprovalType getType() { return type; }
        public void setType(ApprovalType type) { this.type = type; }
        public RiskLevel getRiskLevel() { return riskLevel; }
        public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
        public String getRequesterId() { return requesterId; }
        public void setRequesterId(String requesterId) { this.requesterId = requesterId; }
        public ApproverRole getRequesterRole() { return requesterRole; }
        public void setRequesterRole(ApproverRole requesterRole) { this.requesterRole = requesterRole; }
        public String getTargetId() { return targetId; }
        public void setTargetId(String targetId) { this.targetId = targetId; }
        public String getTargetName() { return targetName; }
        public void setTargetName(String targetName) { this.targetName = targetName; }
        public Map<String, Object> getDetails() { return details; }
        public void setDetails(Map<String, Object> details) { this.details = details; }
        public ApprovalStatus getStatus() { return status; }
        public void setStatus(ApprovalStatus status) { this.status = status; }
        public Instant getRequestTime() { return requestTime; }
        public void setRequestTime(Instant requestTime) { this.requestTime = requestTime; }
        public Instant getExpiryTime() { return expiryTime; }
        public void setExpiryTime(Instant expiryTime) { this.expiryTime = expiryTime; }
        public String getApproverId() { return approverId; }
        public void setApproverId(String approverId) { this.approverId = approverId; }
        public Instant getApprovalTime() { return approvalTime; }
        public void setApprovalTime(Instant approvalTime) { this.approvalTime = approvalTime; }
        public String getApprovalComment() { return approvalComment; }
        public void setApprovalComment(String approvalComment) { this.approvalComment = approvalComment; }
        public List<ApprovalHistory> getHistory() { return history; }
        public void setHistory(List<ApprovalHistory> history) { this.history = history; }
    }

    /**
     * 审批历史记录
     */
    public static class ApprovalHistory {
        private String action;
        private String operatorId;
        private ApproverRole operatorRole;
        private Instant timestamp;
        private String comment;

        public ApprovalHistory(String action, String operatorId, ApproverRole operatorRole) {
            this.action = action;
            this.operatorId = operatorId;
            this.operatorRole = operatorRole;
            this.timestamp = Instant.now();
        }

        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }
        public String getOperatorId() { return operatorId; }
        public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
        public ApproverRole getOperatorRole() { return operatorRole; }
        public void setOperatorRole(ApproverRole operatorRole) { this.operatorRole = operatorRole; }
        public Instant getTimestamp() { return timestamp; }
        public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
        public String getComment() { return comment; }
        public void setComment(String comment) { this.comment = comment; }
    }

    /**
     * 注册审批策略
     */
    public void registerPolicy(ApprovalCategory category, ApprovalPolicy policy) {
        approvalPolicies.put(category, policy);
        logger.info("注册审批策略: {}", category.getDisplayName());
    }

    /**
     * 获取审批策略
     */
    public ApprovalPolicy getPolicy(ApprovalCategory category) {
        return approvalPolicies.get(category);
    }

    /**
     * 检查是否需要审批
     */
    public boolean requiresApproval(ApprovalCategory category, RiskLevel riskLevel, ApproverRole requesterRole) {
        ApprovalPolicy policy = approvalPolicies.get(category);
        if (policy == null) {
            return riskLevel.requiresApproval();
        }

        if (requesterRole.level >= policy.getMaxApprovalLevel().level) {
            return false;
        }

        if (riskLevel.level >= policy.getRequireBossApproval().level) {
            return true;
        }

        if (riskLevel.level >= policy.getRequireAdminApproval().level && requesterRole.level < ApproverRole.ADMIN.level) {
            return true;
        }

        if (riskLevel.level >= policy.getRequireUserApproval().level && requesterRole.level < ApproverRole.DEVELOPER.level) {
            return true;
        }

        return false;
    }

    /**
     * 获取所需审批角色
     */
    public ApproverRole getRequiredApproverRole(ApprovalCategory category, RiskLevel riskLevel) {
        ApprovalPolicy policy = approvalPolicies.get(category);
        if (policy == null) {
            return ApproverRole.ADMIN;
        }

        if (riskLevel.level >= policy.getRequireBossApproval().level) {
            return ApproverRole.BOSS;
        }

        if (riskLevel.level >= policy.getRequireAdminApproval().level) {
            return ApproverRole.ADMIN;
        }

        return ApproverRole.USER;
    }

    /**
     * 创建审批请求
     */
    @Observe(
            eventType = ObserverEvent.EventType.APPROVAL_REQUEST,
            message = "创建审批请求: title=#title, category=#category, riskLevel=#riskLevel",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "approval-manager"
    )
    public ApprovalRequest createApprovalRequest(
            ApprovalCategory category,
            ApprovalType type,
            String title,
            String description,
            String requesterId,
            ApproverRole requesterRole,
            String targetId,
            String targetName,
            RiskLevel riskLevel,
            Map<String, Object> details) {

        ApprovalRequest request = new ApprovalRequest();
        request.setCategory(category);
        request.setType(type);
        request.setTitle(title);
        request.setDescription(description);
        request.setRequesterId(requesterId);
        request.setRequesterRole(requesterRole);
        request.setTargetId(targetId);
        request.setTargetName(targetName);
        request.setRiskLevel(riskLevel);
        request.setDetails(details);

        ApprovalPolicy policy = approvalPolicies.get(category);
        if (policy != null) {
            request.setExpiryTime(request.getRequestTime().plusSeconds(policy.getApprovalTimeoutHours() * 3600L));
        }

        // 保存到数据库
        try {
            ApprovalEntity entity = new ApprovalEntity();
            entity.setId(request.getId());
            entity.setTitle(request.getTitle());
            entity.setDescription(request.getDescription());
            entity.setCategory(request.getCategory().name());
            entity.setType(request.getType().name());
            entity.setRiskLevel(request.getRiskLevel().name());
            entity.setRequesterId(request.getRequesterId());
            entity.setRequesterRole(request.getRequesterRole().name());
            entity.setTargetId(request.getTargetId());
            entity.setTargetName(request.getTargetName());
            entity.setDetails(request.getDetails() != null ? request.getDetails().toString() : null);
            entity.setStatus(request.getStatus().name());
            entity.setRequestTime(request.getRequestTime() != null ? java.time.LocalDateTime.ofInstant(request.getRequestTime(), java.time.ZoneId.systemDefault()) : null);
            entity.setExpiryTime(request.getExpiryTime() != null ? java.time.LocalDateTime.ofInstant(request.getExpiryTime(), java.time.ZoneId.systemDefault()) : null);

            approvalRepository.save(entity).subscribe(
                savedEntity -> logger.debug("保存审批请求成功: {}", savedEntity.getId()),
                error -> logger.error("保存审批请求到数据库失败: {}", error.getMessage())
            );

            // 保存创建历史
            ApprovalHistoryEntity historyEntity = new ApprovalHistoryEntity();
            historyEntity.setApprovalId(request.getId());
            historyEntity.setAction("CREATED");
            historyEntity.setOperatorId(requesterId);
            historyEntity.setOperatorRole(requesterRole.name());
            historyEntity.setTimestamp(java.time.LocalDateTime.ofInstant(Instant.now(), java.time.ZoneId.systemDefault()));
            approvalRepository.saveHistory(historyEntity).subscribe(
                savedHistory -> logger.debug("保存审批历史成功: {}", savedHistory.getId()),
                error -> logger.error("保存审批历史到数据库失败: {}", error.getMessage())
            );
        } catch (Exception e) {
            logger.error("保存审批请求到数据库失败: {}", e.getMessage());
        }

        approvalRequests.put(request.getId(), request);

        logger.info("创建审批请求: {} - 类别: {}, 类型: {}, 风险: {}, 请求人: {}", 
                request.getId(), category.getDisplayName(), type.getDisplayName(), 
                riskLevel.getDisplayName(), requesterId);

        return request;
    }

    /**
     * 审批决策
     */
    public boolean makeDecision(String approvalId, String approverId, ApproverRole approverRole, 
                               boolean approved, String comment) {
        ApprovalRequest request = approvalRequests.get(approvalId);
        if (request == null) {
            logger.warn("审批请求不存在: {}", approvalId);
            return false;
        }

        ApproverRole requiredRole = getRequiredApproverRole(request.getCategory(), request.getRiskLevel());
        if (!approverRole.canApprove(request.getRiskLevel(), requiredRole)) {
            logger.warn("审批权限不足: {} 需要 {} 角色", approvalId, requiredRole.getDisplayName());
            return false;
        }

        if (approved) {
            request.setStatus(ApprovalStatus.APPROVED);
        } else {
            request.setStatus(ApprovalStatus.REJECTED);
        }

        request.setApproverId(approverId);
        request.setApprovalTime(Instant.now());
        request.setApprovalComment(comment);

        ApprovalHistory history = new ApprovalHistory(
                approved ? "APPROVED" : "REJECTED", 
                approverId, 
                approverRole
        );
        history.setComment(comment);
        request.getHistory().add(history);

        // 更新数据库
        try {
            ApprovalEntity entity = new ApprovalEntity();
            entity.setId(request.getId());
            entity.setTitle(request.getTitle());
            entity.setDescription(request.getDescription());
            entity.setCategory(request.getCategory().name());
            entity.setType(request.getType().name());
            entity.setRiskLevel(request.getRiskLevel().name());
            entity.setRequesterId(request.getRequesterId());
            entity.setRequesterRole(request.getRequesterRole().name());
            entity.setTargetId(request.getTargetId());
            entity.setTargetName(request.getTargetName());
            entity.setDetails(request.getDetails() != null ? request.getDetails().toString() : null);
            entity.setStatus(request.getStatus().name());
            entity.setApproverId(request.getApproverId());
            entity.setApprovalComment(request.getApprovalComment());
            entity.setRequestTime(request.getRequestTime() != null ? java.time.LocalDateTime.ofInstant(request.getRequestTime(), java.time.ZoneId.systemDefault()) : null);
            entity.setExpiryTime(request.getExpiryTime() != null ? java.time.LocalDateTime.ofInstant(request.getExpiryTime(), java.time.ZoneId.systemDefault()) : null);
            entity.setApprovalTime(request.getApprovalTime() != null ? java.time.LocalDateTime.ofInstant(request.getApprovalTime(), java.time.ZoneId.systemDefault()) : null);

            approvalRepository.update(entity).subscribe(
                updatedEntity -> logger.debug("更新审批请求成功: {}, 更新结果: {}", entity.getId(), updatedEntity),
                error -> logger.error("更新审批请求到数据库失败: {}", error.getMessage())
            );

            // 保存审批历史
            ApprovalHistoryEntity historyEntity = new ApprovalHistoryEntity();
            historyEntity.setApprovalId(request.getId());
            historyEntity.setAction(approved ? "APPROVED" : "REJECTED");
            historyEntity.setOperatorId(approverId);
            historyEntity.setOperatorRole(approverRole.name());
            historyEntity.setComment(comment);
            historyEntity.setTimestamp(java.time.LocalDateTime.ofInstant(Instant.now(), java.time.ZoneId.systemDefault()));
            approvalRepository.saveHistory(historyEntity).subscribe(
                savedHistory -> logger.debug("保存审批历史成功: {}", savedHistory.getId()),
                error -> logger.error("保存审批历史到数据库失败: {}", error.getMessage())
            );
        } catch (Exception e) {
            logger.error("更新审批请求到数据库失败: {}", e.getMessage());
        }

        logger.info("审批决策: {} - 结果: {}, 审批人: {}", 
                approvalId, request.getStatus().getDisplayName(), approverId);

        return true;
    }

    /**
     * 批准请求
     */
    @Observe(
            eventType = ObserverEvent.EventType.APPROVAL_GRANT,
            message = "批准审批请求: approvalId=#approvalId, approverId=#approverId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "approval-manager"
    )
    public boolean approve(String approvalId, String approverId, ApproverRole approverRole, String comment) {
        return makeDecision(approvalId, approverId, approverRole, true, comment);
    }

    /**
     * 拒绝请求
     */
    @Observe(
            eventType = ObserverEvent.EventType.APPROVAL_REJECT,
            message = "拒绝审批请求: approvalId=#approvalId, approverId=#approverId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "approval-manager"
    )
    public boolean reject(String approvalId, String approverId, ApproverRole approverRole, String comment) {
        return makeDecision(approvalId, approverId, approverRole, false, comment);
    }

    /**
     * 取消请求
     */
    public boolean cancel(String approvalId, String requesterId) {
        ApprovalRequest request = approvalRequests.get(approvalId);
        if (request == null) {
            return false;
        }

        if (!request.getRequesterId().equals(requesterId)) {
            logger.warn("只能取消自己创建的审批请求: {}", approvalId);
            return false;
        }

        request.setStatus(ApprovalStatus.CANCELLED);
        
        ApprovalHistory history = new ApprovalHistory("CANCELLED", requesterId, request.getRequesterRole());
        request.getHistory().add(history);

        // 更新数据库
        try {
            ApprovalEntity entity = new ApprovalEntity();
            entity.setId(request.getId());
            entity.setTitle(request.getTitle());
            entity.setDescription(request.getDescription());
            entity.setCategory(request.getCategory().name());
            entity.setType(request.getType().name());
            entity.setRiskLevel(request.getRiskLevel().name());
            entity.setRequesterId(request.getRequesterId());
            entity.setRequesterRole(request.getRequesterRole().name());
            entity.setTargetId(request.getTargetId());
            entity.setTargetName(request.getTargetName());
            entity.setDetails(request.getDetails() != null ? request.getDetails().toString() : null);
            entity.setStatus(request.getStatus().name());
            entity.setRequestTime(request.getRequestTime() != null ? java.time.LocalDateTime.ofInstant(request.getRequestTime(), java.time.ZoneId.systemDefault()) : null);
            entity.setExpiryTime(request.getExpiryTime() != null ? java.time.LocalDateTime.ofInstant(request.getExpiryTime(), java.time.ZoneId.systemDefault()) : null);

            approvalRepository.update(entity).subscribe(
                updatedEntity -> logger.debug("更新审批请求成功: {}, 更新结果: {}", entity.getId(), updatedEntity),
                error -> logger.error("更新审批请求到数据库失败: {}", error.getMessage())
            );

            // 保存取消历史
            ApprovalHistoryEntity historyEntity = new ApprovalHistoryEntity();
            historyEntity.setApprovalId(request.getId());
            historyEntity.setAction("CANCELLED");
            historyEntity.setOperatorId(requesterId);
            historyEntity.setOperatorRole(request.getRequesterRole().name());
            historyEntity.setTimestamp(java.time.LocalDateTime.ofInstant(Instant.now(), java.time.ZoneId.systemDefault()));
            approvalRepository.saveHistory(historyEntity).subscribe(
                savedHistory -> logger.debug("保存审批历史成功: {}", savedHistory.getId()),
                error -> logger.error("保存审批历史到数据库失败: {}", error.getMessage())
            );
        } catch (Exception e) {
            logger.error("更新审批请求到数据库失败: {}", e.getMessage());
        }

        logger.info("取消审批请求: {}", approvalId);
        return true;
    }

    /**
     * 获取待审批列表
     */
    public List<ApprovalRequest> getPendingApprovals() {
        return approvalRequests.values().stream()
                .filter(r -> r.getStatus() == ApprovalStatus.PENDING)
                .filter(r -> r.getExpiryTime() == null || r.getExpiryTime().isAfter(Instant.now()))
                .sorted((a, b) -> b.getRequestTime().compareTo(a.getRequestTime()))
                .collect(Collectors.toList());
    }

    /**
     * 获取待审批列表（按角色过滤）
     */
    public List<ApprovalRequest> getPendingApprovals(ApproverRole approverRole) {
        return getPendingApprovals().stream()
                .filter(r -> {
                    ApproverRole required = getRequiredApproverRole(r.getCategory(), r.getRiskLevel());
                    return approverRole.canApprove(r.getRiskLevel(), required);
                })
                .collect(Collectors.toList());
    }

    /**
     * 获取用户的审批请求
     */
    public List<ApprovalRequest> getUserApprovalRequests(String requesterId) {
        return approvalRequests.values().stream()
                .filter(r -> r.getRequesterId().equals(requesterId))
                .sorted((a, b) -> b.getRequestTime().compareTo(a.getRequestTime()))
                .collect(Collectors.toList());
    }

    /**
     * 获取审批请求
     */
    public ApprovalRequest getApprovalRequest(String approvalId) {
        return approvalRequests.get(approvalId);
    }

    /**
     * 获取审批历史
     */
    public List<ApprovalRequest> getApprovalHistory(ApprovalCategory category, String targetId, int limit) {
        return approvalRequests.values().stream()
                .filter(r -> category == null || r.getCategory() == category)
                .filter(r -> targetId == null || r.getTargetId().equals(targetId))
                .sorted((a, b) -> b.getRequestTime().compareTo(a.getRequestTime()))
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * 获取统计信息
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        
        stats.put("total", approvalRequests.size());
        stats.put("pending", approvalRequests.values().stream()
                .filter(r -> r.getStatus() == ApprovalStatus.PENDING).count());
        stats.put("approved", approvalRequests.values().stream()
                .filter(r -> r.getStatus() == ApprovalStatus.APPROVED).count());
        stats.put("rejected", approvalRequests.values().stream()
                .filter(r -> r.getStatus() == ApprovalStatus.REJECTED).count());
        
        Map<ApprovalCategory, Long> byCategory = new HashMap<>();
        for (ApprovalCategory category : ApprovalCategory.values()) {
            byCategory.put(category, approvalRequests.values().stream()
                    .filter(r -> r.getCategory() == category).count());
        }
        stats.put("byCategory", byCategory);
        
        return stats;
    }

    /**
     * 清理过期请求
     */
    public int cleanupExpiredRequests() {
        Instant now = Instant.now();
        int count = 0;
        
        for (ApprovalRequest request : approvalRequests.values()) {
            if (request.getStatus() == ApprovalStatus.PENDING && 
                request.getExpiryTime() != null && 
                request.getExpiryTime().isBefore(now)) {
                request.setStatus(ApprovalStatus.EXPIRED);
                count++;

                // 更新数据库
                try {
                    ApprovalEntity entity = new ApprovalEntity();
                    entity.setId(request.getId());
                    entity.setTitle(request.getTitle());
                    entity.setDescription(request.getDescription());
                    entity.setCategory(request.getCategory().name());
                    entity.setType(request.getType().name());
                    entity.setRiskLevel(request.getRiskLevel().name());
                    entity.setRequesterId(request.getRequesterId());
                    entity.setRequesterRole(request.getRequesterRole().name());
                    entity.setTargetId(request.getTargetId());
                    entity.setTargetName(request.getTargetName());
                    entity.setDetails(request.getDetails() != null ? request.getDetails().toString() : null);
                    entity.setStatus(request.getStatus().name());
                    entity.setRequestTime(request.getRequestTime() != null ? java.time.LocalDateTime.ofInstant(request.getRequestTime(), java.time.ZoneId.systemDefault()) : null);
                    entity.setExpiryTime(request.getExpiryTime() != null ? java.time.LocalDateTime.ofInstant(request.getExpiryTime(), java.time.ZoneId.systemDefault()) : null);

                    approvalRepository.update(entity).subscribe(
                        updatedEntity -> logger.debug("更新过期审批请求成功: {}, 更新结果: {}", entity.getId(), updatedEntity),
                        error -> logger.error("更新过期审批请求到数据库失败: {}", error.getMessage())
                    );

                    // 保存过期历史
                    ApprovalHistoryEntity historyEntity = new ApprovalHistoryEntity();
                    historyEntity.setApprovalId(request.getId());
                    historyEntity.setAction("EXPIRED");
                    historyEntity.setOperatorId("SYSTEM");
                    historyEntity.setOperatorRole(ApproverRole.ADMIN.name());
                    historyEntity.setTimestamp(java.time.LocalDateTime.ofInstant(Instant.now(), java.time.ZoneId.systemDefault()));
                    approvalRepository.saveHistory(historyEntity).subscribe(
                        savedHistory -> logger.debug("保存过期审批历史成功: {}", savedHistory.getId()),
                        error -> logger.error("保存过期审批历史到数据库失败: {}", error.getMessage())
                    );
                } catch (Exception e) {
                    logger.error("更新过期审批请求到数据库失败: {}", e.getMessage());
                }
            }
        }
        
        if (count > 0) {
            logger.info("清理过期审批请求: {} 个", count);
        }
        
        return count;
    }
}
