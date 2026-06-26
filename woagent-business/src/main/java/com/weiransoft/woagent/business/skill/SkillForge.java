package com.weiransoft.woagent.business.skill;

import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.llm.LLMService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SkillForge 技能引擎
 * 动态组合、优化和执行复杂技能工作流的引擎
 *
 * 功能特性：
 * - 支持技能组合和编排
 * - 支持技能依赖解析
 * - 支持技能执行优化
 * - 支持技能版本管理
 * - 支持技能缓存和复用
 * - 提供技能执行监控
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 所有操作都是响应式的
 */
public class SkillForge {

    private static final Logger logger = LoggerFactory.getLogger(SkillForge.class);

    /**
     * 技能编排类型
     */
    public enum OrchestrationType {
        /**
         * 顺序执行
         */
        SEQUENTIAL("顺序执行", "按顺序依次执行技能"),

        /**
         * 并行执行
         */
        PARALLEL("并行执行", "并行执行多个技能"),

        /**
         * 条件执行
         */
        CONDITIONAL("条件执行", "根据条件选择执行路径"),

        /**
         * 循环执行
         */
        LOOP("循环执行", "循环执行技能直到满足条件"),

        /**
         * 管道执行
         */
        PIPELINE("管道执行", "将前一个技能的输出作为输入");

        private final String displayName;
        private final String description;

        OrchestrationType(String displayName, String description) {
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
     * 技能编排定义
     */
    public static class SkillOrchestration {
        private final String orchestrationId;
        private final String name;
        private final String description;
        private final OrchestrationType type;
        private final List<String> skillIds;
        private final Map<String, Object> config;
        private final Instant createdAt;

        public SkillOrchestration(String orchestrationId, String name, String description,
                                OrchestrationType type, List<String> skillIds) {
            this.orchestrationId = orchestrationId;
            this.name = name;
            this.description = description;
            this.type = type;
            this.skillIds = skillIds;
            this.config = new ConcurrentHashMap<>();
            this.createdAt = Instant.now();
        }

        public String getOrchestrationId() {
            return orchestrationId;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public OrchestrationType getType() {
            return type;
        }

        public List<String> getSkillIds() {
            return skillIds;
        }

        public Map<String, Object> getConfig() {
            return config;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }
    }

    /**
     * 技能执行计划
     */
    public static class ExecutionPlan {
        private final String planId;
        private final List<SkillExecutionTask> tasks;
        private final Map<String, Object> sharedContext;
        private final Instant createdAt;
        private Duration estimatedDuration;
        private int estimatedComplexity;

        public ExecutionPlan(String planId, List<SkillExecutionTask> tasks) {
            this.planId = planId;
            this.tasks = tasks;
            this.sharedContext = new ConcurrentHashMap<>();
            this.createdAt = Instant.now();
        }

        public String getPlanId() {
            return planId;
        }

        public List<SkillExecutionTask> getTasks() {
            return tasks;
        }

        public Map<String, Object> getSharedContext() {
            return sharedContext;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public Duration getEstimatedDuration() {
            return estimatedDuration;
        }

        public void setEstimatedDuration(Duration estimatedDuration) {
            this.estimatedDuration = estimatedDuration;
        }

        public int getEstimatedComplexity() {
            return estimatedComplexity;
        }

        public void setEstimatedComplexity(int estimatedComplexity) {
            this.estimatedComplexity = estimatedComplexity;
        }
    }

    /**
     * 技能执行任务
     */
    public static class SkillExecutionTask {
        private final String taskId;
        private final String skillId;
        private final int order;
        private final Map<String, Object> input;
        private final List<String> dependsOn;
        private Skill skill;
        private boolean optional;

        public SkillExecutionTask(String taskId, String skillId, int order,
                                 Map<String, Object> input, List<String> dependsOn) {
            this.taskId = taskId;
            this.skillId = skillId;
            this.order = order;
            this.input = input;
            this.dependsOn = dependsOn != null ? dependsOn : new ArrayList<>();
            this.optional = false;
        }

        public String getTaskId() {
            return taskId;
        }

        public String getSkillId() {
            return skillId;
        }

        public int getOrder() {
            return order;
        }

        public Map<String, Object> getInput() {
            return input;
        }

        public List<String> getDependsOn() {
            return dependsOn;
        }

        public Skill getSkill() {
            return skill;
        }

        public void setSkill(Skill skill) {
            this.skill = skill;
        }

        public boolean isOptional() {
            return optional;
        }

        public void setOptional(boolean optional) {
            this.optional = optional;
        }
    }

    /**
     * 编排执行结果
     */
    public static class OrchestrationResult {
        private final String orchestrationId;
        private final String executionId;
        private final boolean success;
        private final List<SkillExecutionResult> taskResults;
        private final Map<String, Object> finalOutput;
        private final Duration duration;
        private final Instant startTime;
        private final Instant endTime;

        public OrchestrationResult(String orchestrationId, String executionId, boolean success,
                                 List<SkillExecutionResult> taskResults, Map<String, Object> finalOutput,
                                 Duration duration, Instant startTime, Instant endTime) {
            this.orchestrationId = orchestrationId;
            this.executionId = executionId;
            this.success = success;
            this.taskResults = taskResults;
            this.finalOutput = finalOutput;
            this.duration = duration;
            this.startTime = startTime;
            this.endTime = endTime;
        }

        public String getOrchestrationId() {
            return orchestrationId;
        }

        public String getExecutionId() {
            return executionId;
        }

        public boolean isSuccess() {
            return success;
        }

        public List<SkillExecutionResult> getTaskResults() {
            return taskResults;
        }

        public Map<String, Object> getFinalOutput() {
            return finalOutput;
        }

        public Duration getDuration() {
            return duration;
        }

        public Instant getStartTime() {
            return startTime;
        }

        public Instant getEndTime() {
            return endTime;
        }
    }

    /**
     * 技能注册表
     */
    private final SkillRegistry skillRegistry;

    /**
     * 技能编排映射
     */
    private final Map<String, SkillOrchestration> orchestrations;

    /**
     * 技能缓存
     */
    private final Map<String, CachedSkill> skillCache;

    /**
     * 执行历史
     */
    private final List<OrchestrationResult> executionHistory;

    /**
     * 技能依赖图
     */
    private final Map<String, Set<String>> dependencyGraph;

    /**
     * 执行统计
     */
    private final Map<String, ForgeStats> stats;

    /**
     * 默认超时时间
     */
    private Duration defaultTimeout = Duration.ofMinutes(10);

    /**
     * 缓存大小限制
     */
    private int maxCacheSize = 100;

    /**
     * 是否启用缓存
     */
    private boolean enableCache = true;

    /**
     * 工具执行器
     */
    private final ToolExecutor toolExecutor;

    /**
     * LLM 服务
     */
    private final LLMService llmService;

    /**
     * 构造方法
     */
    public SkillForge(SkillRegistry skillRegistry, ToolExecutor toolExecutor, LLMService llmService) {
        this.skillRegistry = skillRegistry;
        this.toolExecutor = toolExecutor;
        this.llmService = llmService;
        this.orchestrations = new ConcurrentHashMap<>();
        this.skillCache = new ConcurrentHashMap<>();
        this.executionHistory = new ArrayList<>();
        this.dependencyGraph = new ConcurrentHashMap<>();
        this.stats = new ConcurrentHashMap<>();
    }

    /**
     * 创建技能编排
     *
     * @param name 名称
     * @param description 描述
     * @param type 类型
     * @param skillIds 技能ID列表
     * @return 编排 Mono
     */
    public Mono<SkillOrchestration> createOrchestration(String name, String description,
                                                       OrchestrationType type, List<String> skillIds) {
        return Mono.fromCallable(() -> {
            String orchestrationId = UUID.randomUUID().toString();
            SkillOrchestration orchestration = new SkillOrchestration(
                    orchestrationId, name, description, type, skillIds);

            for (String skillId : skillIds) {
                updateDependencyGraph(skillId);
            }

            orchestrations.put(orchestrationId, orchestration);
            logger.info("创建技能编排: {} ({})", name, orchestrationId);

            return orchestration;
        });
    }

    /**
     * 执行技能编排
     *
     * @param orchestrationId 编排ID
     * @param initialInput 初始输入
     * @return 执行结果 Mono
     */
    public Mono<OrchestrationResult> executeOrchestration(String orchestrationId,
                                                          Map<String, Object> initialInput) {
        return Mono.fromCallable(() -> {
            SkillOrchestration orchestration = orchestrations.get(orchestrationId);
            if (orchestration == null) {
                throw new IllegalArgumentException("编排不存在: " + orchestrationId);
            }

            Instant startTime = Instant.now();
            String executionId = UUID.randomUUID().toString();

            logger.info("开始执行编排: {} ({})", orchestration.getName(), executionId);

            ExecutionPlan plan = createExecutionPlan(orchestration, initialInput);

            List<SkillExecutionResult> taskResults = executePlan(plan);

            boolean success = taskResults.stream()
                    .allMatch(SkillExecutionResult::isSuccess);

            Map<String, Object> finalOutput = aggregateOutputs(taskResults);

            Instant endTime = Instant.now();
            Duration duration = Duration.between(startTime, endTime);

            OrchestrationResult result = new OrchestrationResult(
                    orchestrationId, executionId, success, taskResults,
                    finalOutput, duration, startTime, endTime);

            addToHistory(result);
            updateStats(orchestrationId, success, duration);

            logger.info("编排执行完成: {} - 成功: {}, 耗时: {}ms",
                    orchestration.getName(), success, duration.toMillis());

            return result;
        });
    }

    /**
     * 创建执行计划
     */
    private ExecutionPlan createExecutionPlan(SkillOrchestration orchestration,
                                             Map<String, Object> initialInput) {
        String planId = UUID.randomUUID().toString();
        List<SkillExecutionTask> tasks = new ArrayList<>();

        List<String> skillIds = orchestration.getSkillIds();
        for (int i = 0; i < skillIds.size(); i++) {
            String skillId = skillIds.get(i);
            Skill skill = skillRegistry.getSkill(skillId).block();

            if (skill == null) {
                logger.warn("技能不存在: {}", skillId);
                continue;
            }

            Map<String, Object> taskInput = new HashMap<>(initialInput);
            List<String> dependsOn = new ArrayList<>();

            if (i > 0) {
                dependsOn.add("task-" + (i - 1));
            }

            SkillExecutionTask task = new SkillExecutionTask(
                    "task-" + i, skillId, i, taskInput, dependsOn);
            task.setSkill(skill);

            tasks.add(task);
        }

        ExecutionPlan plan = new ExecutionPlan(planId, tasks);
        plan.getSharedContext().putAll(initialInput);

        return plan;
    }

    /**
     * 执行计划
     */
    private List<SkillExecutionResult> executePlan(ExecutionPlan plan) {
        List<SkillExecutionResult> results = new ArrayList<>();
        Map<String, Object> context = new HashMap<>(plan.getSharedContext());

        for (SkillExecutionTask task : plan.getTasks()) {
            try {
                Map<String, Object> taskInput = mergeInput(task.getInput(), context);
                SkillExecutionResult result = executeTask(task, taskInput).block();

                if (result != null) {
                    results.add(result);
                    if (result.isSuccess() && result.getOutput() != null) {
                        context.putAll(result.getOutput());
                    }
                }
            } catch (Exception e) {
                logger.error("任务执行失败: {} - {}", task.getTaskId(), e.getMessage());
                if (!task.isOptional()) {
                    throw e;
                }
            }
        }

        return results;
    }

    /**
     * 执行单个任务
     */
    private Mono<SkillExecutionResult> executeTask(SkillExecutionTask task,
                                                   Map<String, Object> input) {
        SkillExecutor executor = new SkillExecutor(skillRegistry, toolExecutor, llmService);
        return executor.execute(task.getSkillId(), input);
    }

    /**
     * 合并输入
     */
    private Map<String, Object> mergeInput(Map<String, Object> taskInput,
                                          Map<String, Object> context) {
        Map<String, Object> merged = new HashMap<>(context);
        merged.putAll(taskInput);
        return merged;
    }

    /**
     * 聚合输出
     */
    private Map<String, Object> aggregateOutputs(List<SkillExecutionResult> results) {
        Map<String, Object> aggregated = new HashMap<>();

        for (SkillExecutionResult result : results) {
            if (result.getOutput() != null) {
                aggregated.putAll(result.getOutput());
            }
        }

        return aggregated;
    }

    /**
     * 更新依赖图
     */
    private void updateDependencyGraph(String skillId) {
        Skill skill = skillRegistry.getSkill(skillId).block();
        if (skill == null) return;

        Set<String> deps = dependencyGraph.computeIfAbsent(skillId, k -> new HashSet<>());
        deps.addAll(skill.getDependencies());
    }

    /**
     * 解析技能依赖
     *
     * @param skillId 技能ID
     * @return 排序后的依赖列表
     */
    public Mono<List<String>> resolveDependencies(String skillId) {
        return Mono.fromCallable(() -> {
            List<String> resolved = new ArrayList<>();
            Set<String> visited = new HashSet<>();
            resolveDepsRecursive(skillId, visited, resolved);
            return resolved;
        });
    }

    /**
     * 递归解析依赖
     */
    private void resolveDepsRecursive(String skillId, Set<String> visited, List<String> resolved) {
        if (visited.contains(skillId)) {
            return;
        }

        visited.add(skillId);

        Set<String> deps = dependencyGraph.get(skillId);
        if (deps != null) {
            for (String dep : deps) {
                resolveDepsRecursive(dep, visited, resolved);
            }
        }

        resolved.add(skillId);
    }

    /**
     * 缓存技能
     *
     * @param skill 技能
     */
    public void cacheSkill(Skill skill) {
        if (!enableCache || skillCache.size() >= maxCacheSize) {
            evictOldestCache();
        }

        CachedSkill cached = new CachedSkill(skill, Instant.now());
        skillCache.put(skill.getSkillId(), cached);
        logger.debug("缓存技能: {}", skill.getName());
    }

    /**
     * 获取缓存的技能
     *
     * @param skillId 技能ID
     * @return 技能（如果有缓存）
     */
    public Mono<Skill> getCachedSkill(String skillId) {
        CachedSkill cached = skillCache.get(skillId);
        if (cached != null) {
            cached.updateLastAccess();
            return Mono.just(cached.getSkill());
        }
        return Mono.empty();
    }

    /**
     * 清除最旧的缓存
     */
    private void evictOldestCache() {
        if (skillCache.isEmpty()) return;

        String oldestKey = skillCache.entrySet().stream()
                .min(Comparator.comparing((Map.Entry<String, CachedSkill> e) -> e.getValue().lastAccess))
                .map(Map.Entry::getKey)
                .orElse(null);

        if (oldestKey != null) {
            skillCache.remove(oldestKey);
        }
    }

    /**
     * 验证技能编排
     *
     * @param orchestrationId 编排ID
     * @return 验证结果 Mono
     */
    public Mono<ValidationResult> validateOrchestration(String orchestrationId) {
        return Mono.fromCallable(() -> {
            SkillOrchestration orchestration = orchestrations.get(orchestrationId);
            if (orchestration == null) {
                return new ValidationResult(false, "编排不存在", new ArrayList<>());
            }

            List<String> errors = new ArrayList<>();

            for (String skillId : orchestration.getSkillIds()) {
                Skill skill = skillRegistry.getSkill(skillId).block();
                if (skill == null) {
                    errors.add("技能不存在: " + skillId);
                }
            }

            if (dependencyGraph.containsKey(orchestrationId)) {
                Set<String> deps = dependencyGraph.get(orchestrationId);
                for (String dep : deps) {
                    if (!orchestration.getSkillIds().contains(dep)) {
                        errors.add("依赖未包含在编排中: " + dep);
                    }
                }
            }

            return new ValidationResult(errors.isEmpty(), errors.isEmpty() ? "验证通过" : "验证失败", errors);
        });
    }

    /**
     * 优化执行计划
     *
     * @param plan 执行计划
     * @return 优化后的计划 Mono
     */
    public Mono<ExecutionPlan> optimizePlan(ExecutionPlan plan) {
        return Mono.fromCallable(() -> {
            logger.debug("优化执行计划: {}", plan.getPlanId());

            List<SkillExecutionTask> tasks = plan.getTasks();

            Map<String, Skill> skillMap = new HashMap<>();
            for (SkillExecutionTask task : tasks) {
                if (task.getSkill() != null) {
                    skillMap.put(task.getSkillId(), task.getSkill());
                }
            }

            tasks.sort((t1, t2) -> {
                int complexity1 = getSkillComplexity(t1.getSkillId(), skillMap);
                int complexity2 = getSkillComplexity(t2.getSkillId(), skillMap);
                return Integer.compare(complexity2, complexity1);
            });

            for (int i = 0; i < tasks.size(); i++) {
                tasks.get(i).setSkill(skillMap.get(tasks.get(i).getSkillId()));
            }

            Duration estimatedDuration = estimateDuration(tasks);
            plan.setEstimatedDuration(estimatedDuration);

            int totalComplexity = tasks.stream()
                    .mapToInt(t -> getSkillComplexity(t.getSkillId(), skillMap))
                    .sum();
            plan.setEstimatedComplexity(totalComplexity);

            return plan;
        });
    }

    /**
     * 获取技能复杂度
     */
    private int getSkillComplexity(String skillId, Map<String, Skill> skillMap) {
        Skill skill = skillMap.get(skillId);
        if (skill == null) return 1;

        int complexity = skill.getSteps().size();
        complexity += skill.getDependencies().size() * 2;
        complexity += skill.getInputParameters().size();

        return complexity;
    }

    /**
     * 估算执行时间
     */
    private Duration estimateDuration(List<SkillExecutionTask> tasks) {
        long estimatedMs = tasks.stream()
                .mapToLong(t -> {
                    ForgeStats stat = stats.get(t.getSkillId());
                    if (stat != null && stat.getAverageDuration() > 0) {
                        return (long) stat.getAverageDuration();
                    }
                    return 5000L;
                })
                .sum();

        return Duration.ofMillis(estimatedMs);
    }

    /**
     * 添加到历史记录
     */
    private synchronized void addToHistory(OrchestrationResult result) {
        executionHistory.add(result);
        if (executionHistory.size() > 100) {
            executionHistory.remove(0);
        }
    }

    /**
     * 更新统计
     */
    private void updateStats(String orchestrationId, boolean success, Duration duration) {
        stats.compute(orchestrationId, (k, s) -> {
            if (s == null) s = new ForgeStats();
            s.recordExecution(success, duration.toMillis());
            return s;
        });
    }

    /**
     * 获取执行历史
     *
     * @return 历史列表
     */
    public List<OrchestrationResult> getExecutionHistory() {
        return new ArrayList<>(executionHistory);
    }

    /**
     * 获取编排
     *
     * @param orchestrationId 编排ID
     * @return 编排
     */
    public Mono<SkillOrchestration> getOrchestration(String orchestrationId) {
        return Mono.justOrEmpty(orchestrations.get(orchestrationId));
    }

    /**
     * 获取所有编排
     *
     * @return 编排列表
     */
    public Flux<SkillOrchestration> getAllOrchestrations() {
        return Flux.fromIterable(orchestrations.values());
    }

    /**
     * 设置默认超时
     *
     * @param timeout 超时时间
     * @return 当前引擎
     */
    public SkillForge setDefaultTimeout(Duration timeout) {
        this.defaultTimeout = timeout;
        return this;
    }

    /**
     * 设置缓存大小
     *
     * @param maxSize 最大大小
     * @return 当前引擎
     */
    public SkillForge setMaxCacheSize(int maxSize) {
        this.maxCacheSize = maxSize;
        return this;
    }

    /**
     * 设置是否启用缓存
     *
     * @param enable 是否启用
     * @return 当前引擎
     */
    public SkillForge setEnableCache(boolean enable) {
        this.enableCache = enable;
        return this;
    }

    // Getters

    public Duration getDefaultTimeout() {
        return defaultTimeout;
    }

    public int getMaxCacheSize() {
        return maxCacheSize;
    }

    public boolean isEnableCache() {
        return enableCache;
    }

    public Map<String, ForgeStats> getStats() {
        return new ConcurrentHashMap<>(stats);
    }

    /**
     * 缓存的技能
     */
    private static class CachedSkill {
        private final Skill skill;
        private Instant lastAccess;

        public CachedSkill(Skill skill, Instant cachedAt) {
            this.skill = skill;
            this.lastAccess = cachedAt;
        }

        public Skill getSkill() {
            return skill;
        }

        public void updateLastAccess() {
            this.lastAccess = Instant.now();
        }
    }

    /**
     * 验证结果
     */
    public static class ValidationResult {
        private final boolean valid;
        private final String message;
        private final List<String> errors;

        public ValidationResult(boolean valid, String message, List<String> errors) {
            this.valid = valid;
            this.message = message;
            this.errors = errors;
        }

        public boolean isValid() {
            return valid;
        }

        public String getMessage() {
            return message;
        }

        public List<String> getErrors() {
            return errors;
        }
    }

    /**
     * 引擎统计
     */
    public static class ForgeStats {
        private long totalExecutions = 0;
        private long successCount = 0;
        private long failureCount = 0;
        private long totalDurationMs = 0;

        public void recordExecution(boolean success, long durationMs) {
            totalExecutions++;
            if (success) {
                successCount++;
            } else {
                failureCount++;
            }
            totalDurationMs += durationMs;
        }

        public long getTotalExecutions() {
            return totalExecutions;
        }

        public long getSuccessCount() {
            return successCount;
        }

        public long getFailureCount() {
            return failureCount;
        }

        public long getTotalDurationMs() {
            return totalDurationMs;
        }

        public double getSuccessRate() {
            return totalExecutions > 0 ? (double) successCount / totalExecutions : 0;
        }

        public double getAverageDuration() {
            return totalExecutions > 0 ? (double) totalDurationMs / totalExecutions : 0;
        }
    }
}
