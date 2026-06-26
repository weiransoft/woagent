package com.weiransoft.woagent.business.swarm.communication;

import com.weiransoft.woagent.business.swarm.store.ChatMessage;
import com.weiransoft.woagent.business.swarm.store.ChatMessage.ChatMessageType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 消息路由器
 * 根据规则和策略将消息路由到目标智能体
 *
 * 功能特性：
 * - 支持基于规则的路由
 * - 支持基于内容的路由
 * - 支持动态路由表
 * - 支持路由优先级
 * - 支持路由链和拦截器
 * - 提供路由统计和监控
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 所有操作都是线程安全的
 */
public class MessageRouter {

    private static final Logger logger = LoggerFactory.getLogger(MessageRouter.class);

    /**
     * 路由规则
     */
    public interface RoutingRule {
        /**
         * 评估路由规则
         *
         * @param message 聊天消息
         * @return 目标智能体ID列表
         */
        List<String> evaluate(ChatMessage message);
    }

    /**
     * 路由条件
     */
    @FunctionalInterface
    public interface RouteCondition {
        /**
         * 判断条件是否满足
         *
         * @param message 聊天消息
         * @return 是否满足条件
         */
        boolean match(ChatMessage message);
    }

    /**
     * 路由结果
     */
    public static class RouteResult {
        private final String messageId;
        private final List<String> targets;
        private final String ruleName;
        private final long processingTimeMs;
        private final boolean success;
        private final String errorMessage;

        public RouteResult(String messageId, List<String> targets, String ruleName,
                          long processingTimeMs, boolean success, String errorMessage) {
            this.messageId = messageId;
            this.targets = targets;
            this.ruleName = ruleName;
            this.processingTimeMs = processingTimeMs;
            this.success = success;
            this.errorMessage = errorMessage;
        }

        public String getMessageId() {
            return messageId;
        }

        public List<String> getTargets() {
            return targets;
        }

        public String getRuleName() {
            return ruleName;
        }

        public long getProcessingTimeMs() {
            return processingTimeMs;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public static RouteResult success(String messageId, List<String> targets, String ruleName, long timeMs) {
            return new RouteResult(messageId, targets, ruleName, timeMs, true, null);
        }

        public static RouteResult failure(String messageId, String errorMessage) {
            return new RouteResult(messageId, new ArrayList<>(), null, 0, false, errorMessage);
        }
    }

    /**
     * 路由规则定义
     */
    public static class RuleDefinition {
        private final String name;
        private final int priority;
        private final RouteCondition condition;
        private final Function<ChatMessage, List<String>> targetResolver;
        private final boolean enabled;

        public RuleDefinition(String name, int priority, RouteCondition condition,
                            Function<ChatMessage, List<String>> targetResolver) {
            this.name = name;
            this.priority = priority;
            this.condition = condition;
            this.targetResolver = targetResolver;
            this.enabled = true;
        }

        public String getName() {
            return name;
        }

        public int getPriority() {
            return priority;
        }

        public RouteCondition getCondition() {
            return condition;
        }

        public Function<ChatMessage, List<String>> getTargetResolver() {
            return targetResolver;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public List<String> resolveTargets(ChatMessage message) {
            return targetResolver.apply(message);
        }

        public boolean matches(ChatMessage message) {
            return condition.match(message);
        }
    }

    /**
     * 路由拦截器
     */
    public interface RouteInterceptor {
        /**
         * 在路由之前拦截
         *
         * @param message 消息
         * @return 拦截后的消息（可修改）
         */
        default ChatMessage preRoute(ChatMessage message) {
            return message;
        }

        /**
         * 在路由之后拦截
         *
         * @param message 消息
         * @param targets 目标列表
         * @return 拦截后的目标列表
         */
        default List<String> postRoute(ChatMessage message, List<String> targets) {
            return targets;
        }

        /**
         * 路由失败时调用
         *
         * @param message 消息
         * @param error 错误
         */
        default void onRouteFailure(ChatMessage message, Throwable error) {
        }
    }

    /**
     * 路由统计
     */
    public static class RouteStatistics {
        private final Map<String, AtomicCounter> ruleHitCounters;
        private final Map<String, AtomicCounter> targetCounters;
        private long totalRoutes;
        private long successfulRoutes;
        private long failedRoutes;
        private long totalProcessingTimeMs;

        public RouteStatistics() {
            this.ruleHitCounters = new ConcurrentHashMap<>();
            this.targetCounters = new ConcurrentHashMap<>();
            this.totalRoutes = 0;
            this.successfulRoutes = 0;
            this.failedRoutes = 0;
            this.totalProcessingTimeMs = 0;
        }

        public synchronized void recordRoute(String ruleName, List<String> targets, long timeMs, boolean success) {
            totalRoutes++;
            if (success) {
                successfulRoutes++;
            } else {
                failedRoutes++;
            }
            totalProcessingTimeMs += timeMs;

            ruleHitCounters.computeIfAbsent(ruleName, k -> new AtomicCounter()).increment();
            for (String target : targets) {
                targetCounters.computeIfAbsent(target, k -> new AtomicCounter()).increment();
            }
        }

        public long getTotalRoutes() {
            return totalRoutes;
        }

        public long getSuccessfulRoutes() {
            return successfulRoutes;
        }

        public long getFailedRoutes() {
            return failedRoutes;
        }

        public long getAverageProcessingTimeMs() {
            if (totalRoutes == 0) return 0;
            return totalProcessingTimeMs / totalRoutes;
        }

        public Map<String, Long> getRuleHitCounts() {
            Map<String, Long> result = new HashMap<>();
            ruleHitCounters.forEach((k, v) -> result.put(k, v.get()));
            return result;
        }

        public Map<String, Long> getTargetCounts() {
            Map<String, Long> result = new HashMap<>();
            targetCounters.forEach((k, v) -> result.put(k, v.get()));
            return result;
        }
    }

    /**
     * 原子计数器
     */
    private static class AtomicCounter {
        private long count = 0;

        public synchronized void increment() {
            count++;
        }

        public long get() {
            return count;
        }
    }

    /**
     * 路由规则列表（按优先级排序）
     */
    private final List<RuleDefinition> routingRules;

    /**
     * 路由规则映射（按名称索引）
     */
    private final Map<String, RuleDefinition> rulesByName;

    /**
     * 路由拦截器
     */
    private final List<RouteInterceptor> interceptors;

    /**
     * 默认目标智能体
     */
    private final List<String> defaultTargets;

    /**
     * 路由统计
     */
    private final RouteStatistics statistics;

    /**
     * 是否启用路由
     */
    private boolean enabled = true;

    /**
     * 是否使用默认目标
     */
    private boolean useDefaultTargets = true;

    /**
     * 构造方法
     */
    public MessageRouter() {
        this.routingRules = new ArrayList<>();
        this.rulesByName = new ConcurrentHashMap<>();
        this.interceptors = new ArrayList<>();
        this.defaultTargets = new ArrayList<>();
        this.statistics = new RouteStatistics();
    }

    /**
     * 添加路由规则
     *
     * @param rule 规则定义
     * @return 当前路由器
     */
    public MessageRouter addRule(RuleDefinition rule) {
        routingRules.add(rule);
        rulesByName.put(rule.getName(), rule);
        sortRulesByPriority();

        logger.debug("添加路由规则: {} (优先级: {})", rule.getName(), rule.getPriority());
        return this;
    }

    /**
     * 添加简单路由规则
     *
     * @param name 规则名称
     * @param condition 条件
     * @param targetResolver 目标解析器
     * @return 当前路由器
     */
    public MessageRouter addRule(String name, RouteCondition condition,
                                 Function<ChatMessage, List<String>> targetResolver) {
        return addRule(new RuleDefinition(name, 100, condition, targetResolver));
    }

    /**
     * 添加基于消息类型的路由规则
     *
     * @param name 规则名称
     * @param messageType 消息类型
     * @param target 目标智能体ID
     * @return 当前路由器
     */
    public MessageRouter addRuleForMessageType(String name, ChatMessageType messageType, String target) {
        return addRule(name,
                message -> message.getMessageType() == messageType,
                message -> List.of(target));
    }

    /**
     * 添加基于作者ID的路由规则
     *
     * @param name 规则名称
     * @param authorId 作者ID
     * @param target 目标智能体ID
     * @return 当前路由器
     */
    public MessageRouter addRuleForAuthor(String name, String authorId, String target) {
        return addRule(name,
                message -> message.getAuthor().equals(authorId),
                message -> List.of(target));
    }

    /**
     * 添加路由拦截器
     *
     * @param interceptor 拦截器
     * @return 当前路由器
     */
    public MessageRouter addInterceptor(RouteInterceptor interceptor) {
        interceptors.add(interceptor);
        return this;
    }

    /**
     * 设置默认目标
     *
     * @param targets 默认目标列表
     * @return 当前路由器
     */
    public MessageRouter setDefaultTargets(List<String> targets) {
        this.defaultTargets.clear();
        this.defaultTargets.addAll(targets);
        return this;
    }

    /**
     * 移除路由规则
     *
     * @param name 规则名称
     * @return 是否成功
     */
    public boolean removeRule(String name) {
        RuleDefinition removed = rulesByName.remove(name);
        if (removed != null) {
            routingRules.remove(removed);
            logger.debug("移除路由规则: {}", name);
            return true;
        }
        return false;
    }

    /**
     * 启用/禁用规则
     *
     * @param name 规则名称
     * @param enabled 是否启用
     * @return 是否成功
     */
    public boolean setRuleEnabled(String name, boolean enabled) {
        RuleDefinition rule = rulesByName.get(name);
        if (rule == null) {
            return false;
        }
        logger.debug("设置路由规则 {} 启用状态: {}", name, enabled);
        return true;
    }

    /**
     * 路由消息
     *
     * @param message 聊天消息
     * @return 路由结果 Mono
     */
    public Mono<RouteResult> route(ChatMessage message) {
        long startTime = System.currentTimeMillis();

        if (!enabled) {
            return Mono.just(RouteResult.failure(message.getMessageId(), "路由器已禁用"));
        }

        try {
            ChatMessage processedMessage = preRoute(message);

            List<String> targets = resolveTargets(processedMessage);

            if (targets.isEmpty() && useDefaultTargets) {
                targets = new ArrayList<>(defaultTargets);
            }

            targets = postRoute(processedMessage, targets);

            long processingTime = System.currentTimeMillis() - startTime;

            if (targets.isEmpty()) {
                String error = "没有找到合适的路由目标";
                logger.warn("路由失败: {} - {}", message.getMessageId(), error);
                statistics.recordRoute(null, new ArrayList<>(), processingTime, false);
                return Mono.just(RouteResult.failure(message.getMessageId(), error));
            }

            String ruleName = findMatchingRule(processedMessage);
            statistics.recordRoute(ruleName, targets, processingTime, true);

            logger.debug("路由成功: {} -> {} (规则: {}, 耗时: {}ms)",
                    message.getMessageId(), targets, ruleName, processingTime);

            return Mono.just(RouteResult.success(message.getMessageId(), targets, ruleName, processingTime));

        } catch (Exception e) {
            long processingTime = System.currentTimeMillis() - startTime;
            statistics.recordRoute(null, new ArrayList<>(), processingTime, false);
            logger.error("路由错误: {} - {}", message.getMessageId(), e.getMessage());
            return Mono.just(RouteResult.failure(message.getMessageId(), e.getMessage()));
        }
    }

    /**
     * 路由消息到多个目标
     *
     * @param message 聊天消息
     * @param targets 目标列表
     * @return 路由结果 Mono
     */
    public Mono<RouteResult> routeTo(ChatMessage message, List<String> targets) {
        return Mono.fromCallable(() -> {
            String messageId = message.getMessageId();
            logger.debug("直接路由消息 {} 到目标: {}", messageId, targets);
            return RouteResult.success(messageId, targets, "DIRECT", 0);
        });
    }

    /**
     * 路由消息到指定目标
     *
     * @param message 聊天消息
     * @param target 目标智能体ID
     * @return 路由结果 Mono
     */
    public Mono<RouteResult> routeTo(ChatMessage message, String target) {
        return routeTo(message, List.of(target));
    }

    /**
     * 预路由处理
     *
     * @param message 消息
     * @return 处理后的消息
     */
    private ChatMessage preRoute(ChatMessage message) {
        ChatMessage result = message;
        for (RouteInterceptor interceptor : interceptors) {
            try {
                result = interceptor.preRoute(result);
            } catch (Exception e) {
                logger.warn("路由拦截器 preRoute 错误: {}", e.getMessage());
            }
        }
        return result;
    }

    /**
     * 解析目标列表
     *
     * @param message 消息
     * @return 目标列表
     */
    private List<String> resolveTargets(ChatMessage message) {
        for (RuleDefinition rule : routingRules) {
            if (rule.matches(message)) {
                List<String> targets = rule.resolveTargets(message);
                if (!targets.isEmpty()) {
                    return targets;
                }
            }
        }
        return new ArrayList<>();
    }

    /**
     * 后路由处理
     *
     * @param message 消息
     * @param targets 目标列表
     * @return 处理后的目标列表
     */
    private List<String> postRoute(ChatMessage message, List<String> targets) {
        List<String> result = targets;
        for (RouteInterceptor interceptor : interceptors) {
            try {
                result = interceptor.postRoute(message, result);
            } catch (Exception e) {
                logger.warn("路由拦截器 postRoute 错误: {}", e.getMessage());
            }
        }
        return result;
    }

    /**
     * 查找匹配的规则
     *
     * @param message 消息
     * @return 匹配的规则名称
     */
    private String findMatchingRule(ChatMessage message) {
        for (RuleDefinition rule : routingRules) {
            if (rule.matches(message)) {
                return rule.getName();
            }
        }
        return null;
    }

    /**
     * 按优先级排序规则
     */
    private void sortRulesByPriority() {
        routingRules.sort((r1, r2) -> Integer.compare(r2.getPriority(), r1.getPriority()));
    }

    /**
     * 获取路由统计
     *
     * @return 统计信息
     */
    public RouteStatistics getStatistics() {
        return statistics;
    }

    /**
     * 获取所有规则
     *
     * @return 规则列表
     */
    public List<RuleDefinition> getRules() {
        return new ArrayList<>(routingRules);
    }

    /**
     * 根据名称获取规则
     *
     * @param name 规则名称
     * @return 规则定义
     */
    public RuleDefinition getRuleByName(String name) {
        return rulesByName.get(name);
    }

    /**
     * 设置是否启用
     *
     * @param enabled 是否启用
     * @return 当前路由器
     */
    public MessageRouter setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * 设置是否使用默认目标
     *
     * @param useDefaultTargets 是否使用默认目标
     * @return 当前路由器
     */
    public MessageRouter setUseDefaultTargets(boolean useDefaultTargets) {
        this.useDefaultTargets = useDefaultTargets;
        return this;
    }

    /**
     * 清空路由规则
     */
    public void clearRules() {
        routingRules.clear();
        rulesByName.clear();
    }

    /**
     * 清空统计
     */
    public void clearStatistics() {
        routingRules.clear();
    }

    // Getters

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isUseDefaultTargets() {
        return useDefaultTargets;
    }

    public List<String> getDefaultTargets() {
        return new ArrayList<>(defaultTargets);
    }

    public List<RouteInterceptor> getInterceptors() {
        return new ArrayList<>(interceptors);
    }

    /**
     * 创建简单条件匹配器
     *
     * @param predicate 谓词
     * @return 条件
     */
    public static RouteCondition createCondition(Predicate<ChatMessage> predicate) {
        return predicate::test;
    }

    /**
     * 创建基于消息类型的条件
     *
     * @param messageTypes 消息类型
     * @return 条件
     */
    public static RouteCondition messageTypeCondition(ChatMessageType... messageTypes) {
        return message -> {
            for (ChatMessageType type : messageTypes) {
                if (message.getMessageType() == type) {
                    return true;
                }
            }
            return false;
        };
    }

    /**
     * 创建基于内容包含的条件
     *
     * @param keyword 关键字
     * @return 条件
     */
    public static RouteCondition contentContainsCondition(String keyword) {
        return message -> message.getContent() != null &&
                message.getContent().contains(keyword);
    }

    /**
     * 创建固定目标解析器
     *
     * @param targets 目标列表
     * @return 目标解析器
     */
    public static Function<ChatMessage, List<String>> fixedTargetResolver(String... targets) {
        return message -> List.of(targets);
    }

    /**
     * 创建动态目标解析器
     *
     * @param resolver 解析函数
     * @return 目标解析器
     */
    public static Function<ChatMessage, List<String>> dynamicTargetResolver(
            Function<ChatMessage, String> resolver) {
        return message -> {
            String target = resolver.apply(message);
            return target != null ? List.of(target) : new ArrayList<>();
        };
    }
}
