package com.weiransoft.woagent.core.security.policy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 安全策略引擎
 * 管理安全策略的定义、评估和执行
 *
 * 根据安全模块 PRD：
 * - 支持策略定义和存储
 * - 支持策略评估
 * - 支持策略优先级
 * - 支持策略组合
 * - 支持策略动态更新
 */
public class PolicyEngine {

    private static final Logger logger = LoggerFactory.getLogger(PolicyEngine.class);

    /**
     * 策略类型
     */
    public enum PolicyType {
        /**
         * 访问控制策略
         */
        ACCESS_CONTROL("访问控制", "控制资源访问权限"),

        /**
         * 数据安全策略
         */
        DATA_SECURITY("数据安全", "保护数据安全"),

        /**
         * 网络安全策略
         */
        NETWORK_SECURITY("网络安全", "控制网络访问"),

        /**
         * 执行安全策略
         */
        EXECUTION_SECURITY("执行安全", "控制代码执行"),

        /**
         * 审计策略
         */
        AUDIT("审计", "定义审计规则");

        private final String displayName;
        private final String description;

        PolicyType(String displayName, String description) {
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
     * 策略动作
     */
    public enum PolicyAction {
        /**
         * 允许
         */
        ALLOW("允许", "允许操作"),

        /**
         * 拒绝
         */
        DENY("拒绝", "拒绝操作"),

        /**
         * 审计
         */
        AUDIT("审计", "记录审计日志"),

        /**
         * 警告
         */
        WARN("警告", "发出警告"),

        /**
         * 限制
         */
        RATE_LIMIT("限制", "限制操作频率");

        private final String displayName;
        private final String description;

        PolicyAction(String displayName, String description) {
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
     * 安全策略
     * <p>policyId/createdAt/name/description/type/defaultAction 为不可变字段，构造后不可变；
     * resourcePattern/subjectPattern/conditions/priority/enabled 为可变字段，
     * 通过 setter 调整时自动更新 updatedAt</p>
     */
    public static class Policy implements Serializable {
        private final String policyId;
        private final String name;
        private final String description;
        private final PolicyType type;
        private final PolicyAction defaultAction;
        private String resourcePattern;
        private String subjectPattern;
        private final Map<String, String> conditions;
        private int priority;
        private boolean enabled;
        private final Instant createdAt;
        private volatile Instant updatedAt;

        public Policy(String name, String description, PolicyType type, PolicyAction defaultAction) {
            this.policyId = UUID.randomUUID().toString();
            this.name = name;
            this.description = description;
            this.type = type;
            this.defaultAction = defaultAction;
            this.resourcePattern = ".*";
            this.subjectPattern = ".*";
            this.conditions = new ConcurrentHashMap<>();
            this.priority = 100;
            this.enabled = true;
            this.createdAt = Instant.now();
            this.updatedAt = this.createdAt;
        }

        // Setters

        /**
         * 设置资源匹配模式（正则表达式）
         * 修改后自动刷新 updatedAt
         *
         * @param pattern 正则表达式，例如 {@code .*\.txt} 匹配所有 txt 文件
         * @return 当前 Policy 实例，支持链式调用
         */
        public Policy setResourcePattern(String pattern) {
            this.resourcePattern = pattern == null ? ".*" : pattern;
            this.updatedAt = Instant.now();
            return this;
        }

        /**
         * 设置主体匹配模式（正则表达式）
         * 修改后自动刷新 updatedAt
         *
         * @param pattern 正则表达式
         * @return 当前 Policy 实例，支持链式调用
         */
        public Policy setSubjectPattern(String pattern) {
            this.subjectPattern = pattern == null ? ".*" : pattern;
            this.updatedAt = Instant.now();
            return this;
        }

        /**
         * 添加条件键值对
         * 条件用于精确匹配上下文中 attribute 的取值
         *
         * @param key   条件键
         * @param value 条件值
         * @return 当前 Policy 实例
         */
        public Policy addCondition(String key, String value) {
            conditions.put(key, value);
            this.updatedAt = Instant.now();
            return this;
        }

        /**
         * 设置策略优先级
         * 数值越大越优先匹配
         *
         * @param priority 优先级
         * @return 当前 Policy 实例
         */
        public Policy setPriority(int priority) {
            this.priority = priority;
            this.updatedAt = Instant.now();
            return this;
        }

        /**
         * 设置策略是否启用
         * 禁用的策略不会参与评估
         *
         * @param enabled true 启用，false 禁用
         * @return 当前 Policy 实例
         */
        public Policy setEnabled(boolean enabled) {
            this.enabled = enabled;
            this.updatedAt = Instant.now();
            return this;
        }

        // Getters

        public String getPolicyId() {
            return policyId;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public PolicyType getType() {
            return type;
        }

        public PolicyAction getDefaultAction() {
            return defaultAction;
        }

        public String getResourcePattern() {
            return resourcePattern;
        }

        public String getSubjectPattern() {
            return subjectPattern;
        }

        public Map<String, String> getConditions() {
            return conditions;
        }

        public int getPriority() {
            return priority;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public Instant getUpdatedAt() {
            return updatedAt;
        }
    }

    /**
     * 策略评估上下文
     */
    public static class PolicyContext implements Serializable {
        private final String subject;
        private final String resource;
        private final String action;
        private final Map<String, Object> attributes;
        private final Map<String, Object> environment;

        public PolicyContext(String subject, String resource, String action) {
            this.subject = subject;
            this.resource = resource;
            this.action = action;
            this.attributes = new ConcurrentHashMap<>();
            this.environment = new ConcurrentHashMap<>();
        }

        public PolicyContext addAttribute(String key, Object value) {
            attributes.put(key, value);
            return this;
        }

        public PolicyContext addEnvironment(String key, Object value) {
            environment.put(key, value);
            return this;
        }

        public String getSubject() {
            return subject;
        }

        public String getResource() {
            return resource;
        }

        public String getAction() {
            return action;
        }

        public Map<String, Object> getAttributes() {
            return attributes;
        }

        public Map<String, Object> getEnvironment() {
            return environment;
        }
    }

    /**
     * 策略评估结果
     */
    public static class PolicyResult implements Serializable {
        private final String policyId;
        private final PolicyAction action;
        private final boolean allowed;
        private final String reason;
        private final Map<String, Object> metadata;

        public PolicyResult(String policyId, PolicyAction action, boolean allowed, String reason) {
            this.policyId = policyId;
            this.action = action;
            this.allowed = allowed;
            this.reason = reason;
            this.metadata = new ConcurrentHashMap<>();
        }

        public String getPolicyId() {
            return policyId;
        }

        public PolicyAction getAction() {
            return action;
        }

        public boolean isAllowed() {
            return allowed;
        }

        public String getReason() {
            return reason;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void addMetadata(String key, Object value) {
            metadata.put(key, value);
        }
    }

    /**
     * 策略评估器
     */
    @FunctionalInterface
    public interface PolicyEvaluator {
        /**
         * 评估策略
         *
         * @param policy 策略
         * @param context 上下文
         * @return 评估结果
         */
        PolicyResult evaluate(Policy policy, PolicyContext context);
    }

    /**
     * 策略存储
     */
    private final Map<String, Policy> policyStore;

    /**
     * 策略评估器映射
     */
    private final Map<PolicyType, PolicyEvaluator> evaluators;

    /**
     * 默认策略
     */
    private Policy defaultPolicy;

    /**
     * 是否启用策略执行
     */
    private boolean enforcementEnabled = true;

    /**
     * 策略缓存
     */
    private final Map<String, CachedResult> evaluationCache;

    /**
     * 缓存过期时间（毫秒）
     */
    private long cacheTtlMs = 60000;

    /**
     * 缓存的最大条目数
     */
    private int maxCacheSize = 1000;

    /**
     * 构造方法
     */
    public PolicyEngine() {
        this.policyStore = new ConcurrentHashMap<>();
        this.evaluators = new ConcurrentHashMap<>();
        this.evaluationCache = new ConcurrentHashMap<>();

        initializeDefaultPolicy();
        initializeDefaultEvaluators();
    }

    /**
     * 初始化默认策略
     */
    private void initializeDefaultPolicy() {
        defaultPolicy = new Policy("默认拒绝策略", "默认拒绝所有未明确允许的操作",
                PolicyType.ACCESS_CONTROL, PolicyAction.DENY);
        defaultPolicy.setPriority(0);
    }

    /**
     * 初始化默认评估器
     */
    private void initializeDefaultEvaluators() {
        addEvaluator(PolicyType.ACCESS_CONTROL, this::evaluateAccessControl);
        addEvaluator(PolicyType.DATA_SECURITY, this::evaluateDataSecurity);
        addEvaluator(PolicyType.NETWORK_SECURITY, this::evaluateNetworkSecurity);
        addEvaluator(PolicyType.EXECUTION_SECURITY, this::evaluateExecutionSecurity);
        addEvaluator(PolicyType.AUDIT, this::evaluateAudit);
    }

    /**
     * 添加策略
     *
     * @param policy 策略
     * @return 策略引擎
     */
    public PolicyEngine addPolicy(Policy policy) {
        policyStore.put(policy.getPolicyId(), policy);
        clearCache();
        logger.info("添加策略: {} ({})", policy.getName(), policy.getType().getDisplayName());
        return this;
    }

    /**
     * 移除策略
     *
     * @param policyId 策略 ID
     * @return 是否成功
     */
    public boolean removePolicy(String policyId) {
        boolean removed = policyStore.remove(policyId) != null;
        if (removed) {
            clearCache();
            logger.info("移除策略: {}", policyId);
        }
        return removed;
    }

    /**
     * 添加评估器
     *
     * @param type 策略类型
     * @param evaluator 评估器
     * @return 策略引擎
     */
    public PolicyEngine addEvaluator(PolicyType type, PolicyEvaluator evaluator) {
        evaluators.put(type, evaluator);
        return this;
    }

    /**
     * 评估策略
     *
     * @param context 上下文
     * @return 评估结果
     */
    public PolicyResult evaluate(PolicyContext context) {
        String cacheKey = buildCacheKey(context);

        if (evaluationCache.containsKey(cacheKey)) {
            CachedResult cached = evaluationCache.get(cacheKey);
            if (!cached.isExpired()) {
                return cached.result;
            }
        }

        List<Policy> applicablePolicies = findApplicablePolicies(context);

        if (applicablePolicies.isEmpty()) {
            return createDefaultResult();
        }

        PolicyResult result = evaluatePolicies(applicablePolicies, context);

        if (enforcementEnabled) {
            cacheResult(cacheKey, result);
        }

        return result;
    }

    /**
     * 批量评估策略
     *
     * @param contexts 上下文列表
     * @return 评估结果列表
     */
    public List<PolicyResult> evaluateBatch(List<PolicyContext> contexts) {
        List<PolicyResult> results = new ArrayList<>();
        for (PolicyContext context : contexts) {
            results.add(evaluate(context));
        }
        return results;
    }

    /**
     * 查找适用的策略
     */
    private List<Policy> findApplicablePolicies(PolicyContext context) {
        List<Policy> applicable = new ArrayList<>();

        for (Policy policy : policyStore.values()) {
            if (!policy.isEnabled()) {
                continue;
            }

            if (matchesPolicy(policy, context)) {
                applicable.add(policy);
            }
        }

        applicable.sort(Comparator.comparingInt(Policy::getPriority).reversed());

        return applicable;
    }

    /**
     * 检查策略是否匹配上下文
     */
    private boolean matchesPolicy(Policy policy, PolicyContext context) {
        if (!matchesPattern(policy.getSubjectPattern(), context.getSubject())) {
            return false;
        }

        if (!matchesPattern(policy.getResourcePattern(), context.getResource())) {
            return false;
        }

        for (Map.Entry<String, String> condition : policy.getConditions().entrySet()) {
            Object attrValue = context.getAttributes().get(condition.getKey());
            if (attrValue == null || !attrValue.toString().equals(condition.getValue())) {
                return false;
            }
        }

        return true;
    }

    /**
     * 匹配模式
     */
    private boolean matchesPattern(String pattern, String value) {
        if (pattern == null || pattern.isEmpty() || pattern.equals(".*")) {
            return true;
        }
        if (value == null) {
            return false;
        }
        return value.matches(pattern);
    }

    /**
     * 评估策略列表
     */
    private PolicyResult evaluatePolicies(List<Policy> policies, PolicyContext context) {
        for (Policy policy : policies) {
            PolicyEvaluator evaluator = evaluators.get(policy.getType());
            if (evaluator != null) {
                PolicyResult result = evaluator.evaluate(policy, context);
                if (result != null) {
                    return result;
                }
            }
        }

        return createDefaultResult();
    }

    /**
     * 创建默认结果
     */
    private PolicyResult createDefaultResult() {
        return new PolicyResult(
                defaultPolicy.getPolicyId(),
                defaultPolicy.getDefaultAction(),
                defaultPolicy.getDefaultAction() == PolicyAction.ALLOW,
                "使用默认策略"
        );
    }

    // 默认评估器实现

    private PolicyResult evaluateAccessControl(Policy policy, PolicyContext context) {
        String action = context.getAction();

        if ("read".equalsIgnoreCase(action)) {
            return new PolicyResult(policy.getPolicyId(), PolicyAction.ALLOW, true,
                    "读操作被允许");
        }

        if ("write".equalsIgnoreCase(action)) {
            Object attr = context.getAttributes().get("authenticated");
            if (Boolean.TRUE.equals(attr)) {
                return new PolicyResult(policy.getPolicyId(), PolicyAction.ALLOW, true,
                        "已认证用户写操作被允许");
            }
        }

        return new PolicyResult(policy.getPolicyId(), policy.getDefaultAction(),
                policy.getDefaultAction() == PolicyAction.ALLOW, "访问控制策略评估");
    }

    private PolicyResult evaluateDataSecurity(Policy policy, PolicyContext context) {
        Object encryption = context.getAttributes().get("encrypted");
        if (Boolean.FALSE.equals(encryption)) {
            return new PolicyResult(policy.getPolicyId(), PolicyAction.DENY, false,
                    "数据未加密，拒绝操作");
        }

        return new PolicyResult(policy.getPolicyId(), PolicyAction.ALLOW, true,
                "数据安全策略评估通过");
    }

    private PolicyResult evaluateNetworkSecurity(Policy policy, PolicyContext context) {
        String sourceIp = (String) context.getEnvironment().get("sourceIp");

        if (sourceIp != null && sourceIp.startsWith("192.168.")) {
            return new PolicyResult(policy.getPolicyId(), PolicyAction.ALLOW, true,
                    "内网访问被允许");
        }

        return new PolicyResult(policy.getPolicyId(), PolicyAction.ALLOW, true,
                "网络安全策略评估通过");
    }

    private PolicyResult evaluateExecutionSecurity(Policy policy, PolicyContext context) {
        Object sandboxed = context.getAttributes().get("sandboxed");

        if (Boolean.FALSE.equals(sandboxed)) {
            return new PolicyResult(policy.getPolicyId(), PolicyAction.DENY, false,
                    "非沙箱环境拒绝执行");
        }

        return new PolicyResult(policy.getPolicyId(), PolicyAction.ALLOW, true,
                "执行安全策略评估通过");
    }

    private PolicyResult evaluateAudit(Policy policy, PolicyContext context) {
        return new PolicyResult(policy.getPolicyId(), PolicyAction.AUDIT, true,
                "审计策略评估");
    }

    /**
     * 构建缓存键
     */
    private String buildCacheKey(PolicyContext context) {
        return context.getSubject() + ":" + context.getResource() + ":" + context.getAction();
    }

    /**
     * 缓存结果
     */
    private void cacheResult(String key, PolicyResult result) {
        if (evaluationCache.size() >= maxCacheSize) {
            evictOldestCache();
        }
        evaluationCache.put(key, new CachedResult(result, System.currentTimeMillis() + cacheTtlMs));
    }

    /**
     * 清除最旧的缓存
     */
    private void evictOldestCache() {
        if (!evaluationCache.isEmpty()) {
            String oldestKey = evaluationCache.keySet().iterator().next();
            evaluationCache.remove(oldestKey);
        }
    }

    /**
     * 清空缓存
     */
    public void clearCache() {
        evaluationCache.clear();
    }

    /**
     * 设置是否启用策略执行
     */
    public PolicyEngine setEnforcementEnabled(boolean enabled) {
        this.enforcementEnabled = enabled;
        if (!enabled) {
            clearCache();
        }
        return this;
    }

    /**
     * 设置缓存过期时间
     */
    public PolicyEngine setCacheTtlMs(long ttlMs) {
        this.cacheTtlMs = ttlMs;
        return this;
    }

    /**
     * 获取所有策略
     */
    public Collection<Policy> getAllPolicies() {
        return new ArrayList<>(policyStore.values());
    }

    /**
     * 获取策略数量
     */
    public int getPolicyCount() {
        return policyStore.size();
    }

    /**
     * 缓存结果类
     */
    private static class CachedResult {
        final PolicyResult result;
        final long expiresAt;

        CachedResult(PolicyResult result, long expiresAt) {
            this.result = result;
            this.expiresAt = expiresAt;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}
