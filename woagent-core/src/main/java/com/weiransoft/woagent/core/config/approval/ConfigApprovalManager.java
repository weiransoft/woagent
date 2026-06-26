package com.weiransoft.woagent.core.config.approval;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 配置安全审批管理器
 * 管理安全相关配置的审批流程
 *
 * 根据配置模块 PRD：
 * - 支持安全配置分类（Critical/High/Medium/Low）
 * - 支持审批流程管理
 * - 支持 BOSS 审批决策
 * - 支持审批历史记录
 */
public class ConfigApprovalManager {

    private static final Logger logger = LoggerFactory.getLogger(ConfigApprovalManager.class);

    /**
     * 安全级别
     */
    public enum SecurityLevel {
        /**
         * 严重 - 系统核心安全配置
         */
        CRITICAL("严重", "系统核心安全", 4),

        /**
         * 高 - 敏感信息配置
         */
        HIGH("高", "敏感信息", 3),

        /**
         * 中 - 访问控制配置
         */
        MEDIUM("中", "访问控制", 2),

        /**
         * 低 - 功能配置
         */
        LOW("低", "功能配置", 1);

        private final String displayName;
        private final String description;
        private final int level;

        SecurityLevel(String displayName, String description, int level) {
            this.displayName = displayName;
            this.description = description;
            this.level = level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        public int getLevel() {
            return level;
        }
    }

    /**
     * 审批状态
     */
    public enum ApprovalStatus {
        /**
         * 待审批
         */
        PENDING("待审批", "等待审批决策"),

        /**
         * 审批中
         */
        IN_REVIEW("审批中", "正在审批中"),

        /**
         * 已批准
         */
        APPROVED("已批准", "审批通过"),

        /**
         * 已拒绝
         */
        REJECTED("已拒绝", "审批被拒绝"),

        /**
         * 已取消
         */
        CANCELLED("已取消", "审批已取消"),

        /**
         * 已过期
         */
        EXPIRED("已过期", "审批已过期");

        private final String displayName;
        private final String description;

        ApprovalStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 审批请求
     */
    public static class ApprovalRequest implements Serializable {
        private final String requestId;
        private final String configKey;
        private final String oldValue;
        private final String newValue;
        private final String changeReason;
        private final String impactScope;
        private final SecurityLevel securityLevel;
        private final String requestedBy;
        private final Instant requestedAt;
        private ApprovalStatus status;
        private Instant reviewedAt;
        private String reviewedBy;
        private String reviewComment;
        private Duration approvalTimeout;

        public ApprovalRequest(String configKey, String oldValue, String newValue,
                            String changeReason, String impactScope,
                            SecurityLevel securityLevel, String requestedBy) {
            this.requestId = UUID.randomUUID().toString();
            this.configKey = configKey;
            this.oldValue = oldValue;
            this.newValue = newValue;
            this.changeReason = changeReason;
            this.impactScope = impactScope;
            this.securityLevel = securityLevel;
            this.requestedBy = requestedBy;
            this.requestedAt = Instant.now();
            this.status = ApprovalStatus.PENDING;
            this.approvalTimeout = Duration.ofDays(7);
        }

        public String getRequestId() {
            return requestId;
        }

        public String getConfigKey() {
            return configKey;
        }

        public String getOldValue() {
            return oldValue;
        }

        public String getNewValue() {
            return newValue;
        }

        public String getChangeReason() {
            return changeReason;
        }

        public String getImpactScope() {
            return impactScope;
        }

        public SecurityLevel getSecurityLevel() {
            return securityLevel;
        }

        public String getRequestedBy() {
            return requestedBy;
        }

        public Instant getRequestedAt() {
            return requestedAt;
        }

        public ApprovalStatus getStatus() {
            return status;
        }

        public void setStatus(ApprovalStatus status) {
            this.status = status;
        }

        public Instant getReviewedAt() {
            return reviewedAt;
        }

        public void setReviewedAt(Instant reviewedAt) {
            this.reviewedAt = reviewedAt;
        }

        public String getReviewedBy() {
            return reviewedBy;
        }

        public void setReviewedBy(String reviewedBy) {
            this.reviewedBy = reviewedBy;
        }

        public String getReviewComment() {
            return reviewComment;
        }

        public void setReviewComment(String reviewComment) {
            this.reviewComment = reviewComment;
        }

        public Duration getApprovalTimeout() {
            return approvalTimeout;
        }

        public void setApprovalTimeout(Duration approvalTimeout) {
            this.approvalTimeout = approvalTimeout;
        }

        public boolean isExpired() {
            return Instant.now().isAfter(requestedAt.plus(approvalTimeout));
        }

        public boolean requiresBossApproval() {
            return securityLevel.getLevel() >= SecurityLevel.HIGH.getLevel();
        }
    }

    /**
     * 审批决策
     */
    public static class ApprovalDecision implements Serializable {
        private final String decisionId;
        private final String requestId;
        private final ApprovalStatus status;
        private final String approver;
        private final String comment;
        private final Instant decisionTime;
        private final Map<String, Object> conditions;

        public ApprovalDecision(String requestId, ApprovalStatus status,
                              String approver, String comment) {
            this.decisionId = UUID.randomUUID().toString();
            this.requestId = requestId;
            this.status = status;
            this.approver = approver;
            this.comment = comment;
            this.decisionTime = Instant.now();
            this.conditions = new ConcurrentHashMap<>();
        }

        public String getDecisionId() {
            return decisionId;
        }

        public String getRequestId() {
            return requestId;
        }

        public ApprovalStatus getStatus() {
            return status;
        }

        public String getApprover() {
            return approver;
        }

        public String getComment() {
            return comment;
        }

        public Instant getDecisionTime() {
            return decisionTime;
        }

        public Map<String, Object> getConditions() {
            return conditions;
        }

        public void addCondition(String key, Object value) {
            conditions.put(key, value);
        }
    }

    /**
     * 安全配置映射
     */
    private final Map<String, SecurityLevel> securityConfigMap;

    /**
     * 审批请求映射
     */
    private final Map<String, ApprovalRequest> approvalRequests;

    /**
     * 审批决策映射
     */
    private final Map<String, ApprovalDecision> decisions;

    /**
     * 待审批队列
     */
    private final List<ApprovalRequest> pendingQueue;

    /**
     * 审批历史
     */
    private final List<ApprovalRequest> approvalHistory;

    /**
     * 审批统计
     */
    private final Map<ApprovalStatus, AtomicCounter> statusCounters;

    /**
     * 默认安全级别
     */
    private SecurityLevel defaultSecurityLevel = SecurityLevel.LOW;

    /**
     * 是否启用审批
     */
    private boolean approvalEnabled = true;

    /**
     * 原子计数器
     */
    private static class AtomicCounter {
        private int count = 0;

        public synchronized void increment() {
            count++;
        }

        public synchronized void decrement() {
            if (count > 0) count--;
        }

        public synchronized int get() {
            return count;
        }
    }

    /**
     * 构造方法
     */
    public ConfigApprovalManager() {
        this.securityConfigMap = new ConcurrentHashMap<>();
        this.approvalRequests = new ConcurrentHashMap<>();
        this.decisions = new ConcurrentHashMap<>();
        this.pendingQueue = new ArrayList<>();
        this.approvalHistory = new ArrayList<>();
        this.statusCounters = new ConcurrentHashMap<>();

        for (ApprovalStatus status : ApprovalStatus.values()) {
            statusCounters.put(status, new AtomicCounter());
        }

        initializeDefaultSecurityConfig();
    }

    /**
     * 初始化默认安全配置映射
     */
    private void initializeDefaultSecurityConfig() {
        securityConfigMap.put("security.auth.enabled", SecurityLevel.CRITICAL);
        securityConfigMap.put("security.auth.jwt.secret", SecurityLevel.CRITICAL);
        securityConfigMap.put("security.auth.jwt.expiration", SecurityLevel.HIGH);
        securityConfigMap.put("security.encryption.key", SecurityLevel.CRITICAL);
        securityConfigMap.put("security.encryption.algorithm", SecurityLevel.HIGH);
        securityConfigMap.put("security.sandbox.enabled", SecurityLevel.HIGH);
        securityConfigMap.put("security.audit.enabled", SecurityLevel.MEDIUM);
        securityConfigMap.put("security.audit.level", SecurityLevel.MEDIUM);

        securityConfigMap.put("security.key", SecurityLevel.CRITICAL);
        securityConfigMap.put("api.key", SecurityLevel.CRITICAL);
        securityConfigMap.put("database.password", SecurityLevel.CRITICAL);
        securityConfigMap.put("database.connection", SecurityLevel.HIGH);

        securityConfigMap.put("rate.limit.enabled", SecurityLevel.MEDIUM);
        securityConfigMap.put("rate.limit.requests", SecurityLevel.MEDIUM);
        securityConfigMap.put("ip.whitelist", SecurityLevel.HIGH);

        securityConfigMap.put("model.provider", SecurityLevel.LOW);
        securityConfigMap.put("model.temperature", SecurityLevel.LOW);
        securityConfigMap.put("logging.level", SecurityLevel.LOW);
    }

    /**
     * 注册安全配置
     *
     * @param configKey 配置键
     * @param securityLevel 安全级别
     * @return 当前管理器
     */
    public ConfigApprovalManager registerSecurityConfig(String configKey, SecurityLevel securityLevel) {
        securityConfigMap.put(configKey, securityLevel);
        logger.info("注册安全配置: {} -> {}", configKey, securityLevel.getDisplayName());
        return this;
    }

    /**
     * 获取配置的安全级别
     *
     * @param configKey 配置键
     * @return 安全级别
     */
    public SecurityLevel getSecurityLevel(String configKey) {
        return securityConfigMap.getOrDefault(configKey, defaultSecurityLevel);
    }

    /**
     * 检查是否需要审批
     *
     * @param configKey 配置键
     * @return 是否需要审批
     */
    public boolean requiresApproval(String configKey) {
        SecurityLevel level = getSecurityLevel(configKey);
        return level.getLevel() >= SecurityLevel.MEDIUM.getLevel();
    }

    /**
     * 创建审批请求
     *
     * @param configKey 配置键
     * @param oldValue 旧值
     * @param newValue 新值
     * @param changeReason 变更原因
     * @param impactScope 影响范围
     * @param requestedBy 请求者
     * @return 审批请求
     */
    public ApprovalRequest createApprovalRequest(String configKey, String oldValue, String newValue,
                                                 String changeReason, String impactScope, String requestedBy) {
        SecurityLevel securityLevel = getSecurityLevel(configKey);

        ApprovalRequest request = new ApprovalRequest(
                configKey, oldValue, newValue, changeReason, impactScope,
                securityLevel, requestedBy
        );

        approvalRequests.put(request.getRequestId(), request);
        statusCounters.get(ApprovalStatus.PENDING).increment();
        pendingQueue.add(request);

        approvalHistory.add(request);

        logger.info("创建审批请求: {} - {} (安全级别: {})",
                request.getRequestId(), configKey, securityLevel.getDisplayName());

        return request;
    }

    /**
     * 审批决策
     *
     * @param requestId 请求 ID
     * @param status 审批状态
     * @param approver 审批人
     * @param comment 审批意见
     * @return 审批决策，如果请求已被审批则返回 null
     */
    public ApprovalDecision decide(String requestId, ApprovalStatus status,
                                  String approver, String comment) {
        ApprovalRequest request = approvalRequests.get(requestId);
        if (request == null) {
            throw new IllegalArgumentException("审批请求不存在: " + requestId);
        }

        // 检查请求是否已被审批
        if (request.getStatus() != ApprovalStatus.PENDING) {
            logger.warn("审批请求已被处理: {} 当前状态: {}", requestId, request.getStatus().getDisplayName());
            return null;
        }

        ApprovalDecision decision = new ApprovalDecision(requestId, status, approver, comment);
        decisions.put(requestId, decision);

        request.setStatus(status);
        request.setReviewedAt(Instant.now());
        request.setReviewedBy(approver);
        request.setReviewComment(comment);

        statusCounters.get(request.getStatus()).decrement();
        statusCounters.get(status).increment();

        pendingQueue.removeIf(r -> r.getRequestId().equals(requestId));

        logger.info("审批决策: {} - {} by {}", requestId, status.getDisplayName(), approver);

        return decision;
    }

    /**
     * 批准请求
     *
     * @param requestId 请求 ID
     * @param approver 审批人
     * @param comment 审批意见
     * @return 审批决策
     */
    public ApprovalDecision approve(String requestId, String approver, String comment) {
        return decide(requestId, ApprovalStatus.APPROVED, approver, comment);
    }

    /**
     * 拒绝请求
     *
     * @param requestId 请求 ID
     * @param approver 审批人
     * @param comment 审批意见
     * @return 审批决策
     */
    public ApprovalDecision reject(String requestId, String approver, String comment) {
        return decide(requestId, ApprovalStatus.REJECTED, approver, comment);
    }

    /**
     * 取消请求
     *
     * @param requestId 请求 ID
     * @return 是否成功
     */
    public boolean cancel(String requestId) {
        ApprovalRequest request = approvalRequests.get(requestId);
        if (request == null) {
            return false;
        }

        if (request.getStatus() != ApprovalStatus.PENDING) {
            return false;
        }

        request.setStatus(ApprovalStatus.CANCELLED);
        statusCounters.get(ApprovalStatus.PENDING).decrement();
        statusCounters.get(ApprovalStatus.CANCELLED).increment();
        pendingQueue.removeIf(r -> r.getRequestId().equals(requestId));

        logger.info("取消审批请求: {}", requestId);
        return true;
    }

    /**
     * 获取待审批请求
     *
     * @return 待审批请求列表
     */
    public List<ApprovalRequest> getPendingRequests() {
        return new ArrayList<>(pendingQueue);
    }

    /**
     * 获取指定安全级别的待审批请求
     *
     * @param level 安全级别
     * @return 请求列表
     */
    public List<ApprovalRequest> getPendingRequestsByLevel(SecurityLevel level) {
        return pendingQueue.stream()
                .filter(r -> r.getSecurityLevel() == level)
                .toList();
    }

    /**
     * 获取审批请求
     *
     * @param requestId 请求 ID
     * @return 审批请求
     */
    public ApprovalRequest getRequest(String requestId) {
        return approvalRequests.get(requestId);
    }

    /**
     * 获取审批决策
     *
     * @param requestId 请求 ID
     * @return 审批决策
     */
    public ApprovalDecision getDecision(String requestId) {
        return decisions.get(requestId);
    }

    /**
     * 获取审批历史
     *
     * @param limit 限制数量
     * @return 历史列表
     */
    public List<ApprovalRequest> getHistory(int limit) {
        int size = approvalHistory.size();
        int fromIndex = Math.max(0, size - limit);
        return new ArrayList<>(approvalHistory.subList(fromIndex, size));
    }

    /**
     * 获取审批统计
     *
     * @return 统计映射
     */
    public Map<ApprovalStatus, Integer> getApprovalStatistics() {
        Map<ApprovalStatus, Integer> stats = new HashMap<>();
        statusCounters.forEach((status, counter) -> stats.put(status, counter.get()));
        return stats;
    }

    /**
     * 清理过期请求
     *
     * @return 清理数量
     */
    public int cleanupExpiredRequests() {
        int cleaned = 0;

        List<String> expiredIds = pendingQueue.stream()
                .filter(ApprovalRequest::isExpired)
                .map(ApprovalRequest::getRequestId)
                .toList();

        for (String requestId : expiredIds) {
            ApprovalRequest request = approvalRequests.get(requestId);
            if (request != null) {
                request.setStatus(ApprovalStatus.EXPIRED);
                statusCounters.get(ApprovalStatus.PENDING).decrement();
                statusCounters.get(ApprovalStatus.EXPIRED).increment();
                cleaned++;
            }
        }

        pendingQueue.removeIf(ApprovalRequest::isExpired);

        logger.info("清理过期审批请求: {}", cleaned);
        return cleaned;
    }

    /**
     * 检查权限
     *
     * @param userId 用户 ID
     * @param configKey 配置键
     * @param action 操作类型
     * @return 是否有权限
     */
    public boolean checkPermission(String userId, String configKey, String action) {
        SecurityLevel level = getSecurityLevel(configKey);

        if ("BOSS".equalsIgnoreCase(userId)) {
            return true;
        }

        if (level.getLevel() >= SecurityLevel.HIGH.getLevel() && !"read".equalsIgnoreCase(action)) {
            return false;
        }

        return true;
    }

    /**
     * 设置是否启用审批
     */
    public ConfigApprovalManager setApprovalEnabled(boolean enabled) {
        this.approvalEnabled = enabled;
        return this;
    }

    /**
     * 设置默认安全级别
     */
    public ConfigApprovalManager setDefaultSecurityLevel(SecurityLevel level) {
        this.defaultSecurityLevel = level;
        return this;
    }

    /**
     * 获取待审批数量
     */
    public int getPendingCount() {
        return pendingQueue.size();
    }

    /**
     * 获取总请求数量
     */
    public int getTotalRequestCount() {
        return approvalRequests.size();
    }

    // Getters

    public boolean isApprovalEnabled() {
        return approvalEnabled;
    }

    public SecurityLevel getDefaultSecurityLevel() {
        return defaultSecurityLevel;
    }
}
