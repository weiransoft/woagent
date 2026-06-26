package com.weiransoft.woagent.core.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 配置权限管理器
 * 实现配置的权限控制和审批流程
 * 
 * 权限矩阵：
 * - BOSS：所有配置的完全控制权限
 * - 管理员：应用层和用户层配置的管理权限
 * - 用户：用户层配置的修改权限
 * - 智能体：任务层配置的修改权限
 */
@Component
public class ConfigPermissionManager {

    private static final Logger log = LoggerFactory.getLogger(ConfigPermissionManager.class);

    /**
     * 角色枚举
     */
    public enum Role {
        BOSS("BOSS", 100),
        ADMIN("管理员", 80),
        USER("用户", 50),
        AGENT("智能体", 30);

        private final String displayName;
        private final int level;

        Role(String displayName, int level) {
            this.displayName = displayName;
            this.level = level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public int getLevel() {
            return level;
        }
    }

    /**
     * 安全级别枚举
     */
    public enum SecurityLevel {
        CRITICAL("关键", 4),
        HIGH("高", 3),
        MEDIUM("中", 2),
        LOW("低", 1);

        private final String displayName;
        private final int level;

        SecurityLevel(String displayName, int level) {
            this.displayName = displayName;
            this.level = level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public int getLevel() {
            return level;
        }
    }

    /**
     * 配置权限规则
     */
    private final Map<String, PermissionRule> permissionRules = new ConcurrentHashMap<>();

    /**
     * 审批请求队列
     */
    private final Map<String, ApprovalRequest> approvalQueue = new ConcurrentHashMap<>();

    /**
     * 初始化默认权限规则
     */
    public ConfigPermissionManager() {
        initDefaultRules();
    }

    /**
     * 初始化默认权限规则
     */
    private void initDefaultRules() {
        // 系统关键配置
        addPermissionRule("system.*", SecurityLevel.CRITICAL, Role.BOSS);
        addPermissionRule("security.*", SecurityLevel.CRITICAL, Role.BOSS);
        addPermissionRule("database.*", SecurityLevel.HIGH, Role.ADMIN);
        addPermissionRule("llm.api_key", SecurityLevel.CRITICAL, Role.BOSS);
        addPermissionRule("llm.*", SecurityLevel.MEDIUM, Role.ADMIN);
        addPermissionRule("agent.*", SecurityLevel.MEDIUM, Role.ADMIN);
        addPermissionRule("user.*", SecurityLevel.LOW, Role.USER);
        addPermissionRule("task.*", SecurityLevel.LOW, Role.AGENT);
        
        log.info("配置权限规则初始化完成");
    }

    /**
     * 添加权限规则
     */
    public void addPermissionRule(String keyPattern, SecurityLevel securityLevel, Role minRole) {
        PermissionRule rule = new PermissionRule(keyPattern, securityLevel, minRole);
        permissionRules.put(keyPattern, rule);
        log.debug("添加权限规则: {} -> security={}, minRole={}", keyPattern, securityLevel, minRole);
    }

    /**
     * 检查权限
     * @param role 用户角色
     * @param key 配置键
     * @param action 操作类型（read/write/delete）
     * @return 是否有权限
     */
    public boolean hasPermission(Role role, String key, String action) {
        PermissionRule rule = findMatchingRule(key);
        if (rule == null) {
            // 默认规则：用户层及以上可以读写
            return role.getLevel() >= Role.USER.getLevel();
        }

        // 读取权限：所有角色都可以
        if ("read".equals(action)) {
            return true;
        }

        // 写入和删除权限：需要满足最小角色要求
        return role.getLevel() >= rule.getMinRole().getLevel();
    }

    /**
     * 检查是否需要审批
     */
    public boolean requiresApproval(Role role, String key) {
        PermissionRule rule = findMatchingRule(key);
        if (rule == null) {
            return false;
        }

        // 关键和高安全级别配置需要审批
        if (rule.getSecurityLevel().getLevel() >= SecurityLevel.HIGH.getLevel()) {
            return role != Role.BOSS;
        }

        return false;
    }

    /**
     * 提交审批请求
     */
    public ApprovalRequest submitApprovalRequest(String key, String currentValue, 
                                                  String newValue, String requesterId, Role requesterRole) {
        ApprovalRequest request = new ApprovalRequest(
            generateRequestId(),
            key,
            currentValue,
            newValue,
            requesterId,
            requesterRole
        );
        
        approvalQueue.put(request.getId(), request);
        log.info("提交配置审批请求: id={}, key={}, requester={}", request.getId(), key, requesterId);
        
        return request;
    }

    /**
     * 审批配置变更
     */
    public boolean approveConfigChange(String requestId, String approverId, boolean approved, String comment) {
        ApprovalRequest request = approvalQueue.get(requestId);
        if (request == null) {
            log.warn("审批请求不存在: {}", requestId);
            return false;
        }

        if (approved) {
            request.approve(approverId, comment);
            log.info("配置变更已批准: id={}, key={}, approver={}", requestId, request.getKey(), approverId);
        } else {
            request.reject(approverId, comment);
            log.info("配置变更已拒绝: id={}, key={}, approver={}", requestId, request.getKey(), approverId);
        }

        return true;
    }

    /**
     * 获取待审批请求列表
     */
    public java.util.List<ApprovalRequest> getPendingApprovals() {
        return approvalQueue.values().stream()
                .filter(r -> r.getStatus() == ApprovalRequest.Status.PENDING)
                .toList();
    }

    /**
     * 获取审批请求
     */
    public ApprovalRequest getApprovalRequest(String requestId) {
        return approvalQueue.get(requestId);
    }

    /**
     * 查找匹配的权限规则
     */
    private PermissionRule findMatchingRule(String key) {
        // 精确匹配
        if (permissionRules.containsKey(key)) {
            return permissionRules.get(key);
        }

        // 通配符匹配
        for (Map.Entry<String, PermissionRule> entry : permissionRules.entrySet()) {
            String pattern = entry.getKey();
            if (matchesPattern(key, pattern)) {
                return entry.getValue();
            }
        }

        return null;
    }

    /**
     * 检查键是否匹配模式
     */
    private boolean matchesPattern(String key, String pattern) {
        if (pattern.endsWith("*")) {
            String prefix = pattern.substring(0, pattern.length() - 1);
            return key.startsWith(prefix);
        }
        return key.equals(pattern);
    }

    /**
     * 生成请求ID
     */
    private String generateRequestId() {
        return "APR-" + System.currentTimeMillis() + "-" + (int)(Math.random() * 10000);
    }

    /**
     * 权限规则
     */
    public static class PermissionRule {
        private final String keyPattern;
        private final SecurityLevel securityLevel;
        private final Role minRole;
        private final Set<String> allowedActions;

        public PermissionRule(String keyPattern, SecurityLevel securityLevel, Role minRole) {
            this.keyPattern = keyPattern;
            this.securityLevel = securityLevel;
            this.minRole = minRole;
            this.allowedActions = new HashSet<>(Arrays.asList("read", "write", "delete"));
        }

        public String getKeyPattern() {
            return keyPattern;
        }

        public SecurityLevel getSecurityLevel() {
            return securityLevel;
        }

        public Role getMinRole() {
            return minRole;
        }

        public Set<String> getAllowedActions() {
            return allowedActions;
        }
    }

    /**
     * 审批请求
     */
    public static class ApprovalRequest {
        public enum Status {
            PENDING("待审批"),
            APPROVED("已批准"),
            REJECTED("已拒绝");

            private final String displayName;

            Status(String displayName) {
                this.displayName = displayName;
            }

            public String getDisplayName() {
                return displayName;
            }
        }

        private final String id;
        private final String key;
        private final String currentValue;
        private final String newValue;
        private final String requesterId;
        private final Role requesterRole;
        private final long createdAt;
        private Status status;
        private String approverId;
        private String comment;
        private long processedAt;

        public ApprovalRequest(String id, String key, String currentValue, String newValue,
                              String requesterId, Role requesterRole) {
            this.id = id;
            this.key = key;
            this.currentValue = currentValue;
            this.newValue = newValue;
            this.requesterId = requesterId;
            this.requesterRole = requesterRole;
            this.createdAt = System.currentTimeMillis();
            this.status = Status.PENDING;
        }

        public void approve(String approverId, String comment) {
            this.status = Status.APPROVED;
            this.approverId = approverId;
            this.comment = comment;
            this.processedAt = System.currentTimeMillis();
        }

        public void reject(String approverId, String comment) {
            this.status = Status.REJECTED;
            this.approverId = approverId;
            this.comment = comment;
            this.processedAt = System.currentTimeMillis();
        }

        public String getId() {
            return id;
        }

        public String getKey() {
            return key;
        }

        public String getCurrentValue() {
            return currentValue;
        }

        public String getNewValue() {
            return newValue;
        }

        public String getRequesterId() {
            return requesterId;
        }

        public Role getRequesterRole() {
            return requesterRole;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public Status getStatus() {
            return status;
        }

        public String getApproverId() {
            return approverId;
        }

        public String getComment() {
            return comment;
        }

        public long getProcessedAt() {
            return processedAt;
        }
    }
}
