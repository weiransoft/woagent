package com.weiransoft.woagent.business.swarm.planning;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * LLM 驱动的动态规划服务
 *
 * 核心功能：
 * 1. 使用 LLM 进行任务分解
 * 2. 生成结构化的工作流
 * 3. 智能预测任务依赖关系
 * 4. 动态调整执行计划
 *
 * 设计原理：
 * - 使用 LLM 替代启发式规则进行任务分解
 * - 输出格式为结构化 JSON，便于解析
 * - 支持降级策略（LLM 不可用时回退到启发式）
 *
 * @author Architect
 * @since 2026-03-29
 */
@Service
public class LLMDrivenPlanningService {

    private static final Logger log = LoggerFactory.getLogger(LLMDrivenPlanningService.class);

    /**
     * LLM 服务接口
     */
    private final LLMPlanningClient llmClient;

    /**
     * 启发式规划器（降级使用）
     */
    private final FallbackHeuristicPlanner fallbackPlanner;

    /**
     * 规划缓存
     */
    private final Map<String, CachedPlanning> planningCache;

    /**
     * JSON 解析器
     */
    private final ObjectMapper objectMapper;

    /**
     * 最大重试次数
     */
    private static final int MAX_RETRIES = 2;

    /**
     * 缓存有效期（分钟）
     */
    private static final int CACHE_TTL_MINUTES = 30;

    /**
     * 构造函数
     */
    public LLMDrivenPlanningService(LLMPlanningClient llmClient) {
        this.llmClient = llmClient;
        this.fallbackPlanner = new FallbackHeuristicPlanner();
        this.planningCache = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 创建 LLM 驱动的任务分解
     *
     * @param taskDescription 任务描述
     * @param context 规划上下文
     * @return 任务分解结果
     */
    public Mono<LLMTaskDecomposition> decomposeTask(String taskDescription, PlanningContext context) {
        return Mono.fromCallable(() -> {
            log.info("开始 LLM 驱动的任务分解: {}", truncate(taskDescription, 50));

            // 检查缓存
            String cacheKey = generateCacheKey(taskDescription, context);
            CachedPlanning cached = planningCache.get(cacheKey);
            if (cached != null && !cached.isExpired()) {
                log.debug("使用缓存的规划结果");
                return cached.getDecomposition();
            }

            // 构建 LLM Prompt
            String prompt = buildDecompositionPrompt(taskDescription, context);

            // 调用 LLM
            String llmResponse = null;

            for (int retry = 0; retry < MAX_RETRIES; retry++) {
                try {
                    llmResponse = llmClient.generatePlanning(prompt);
                    break;
                } catch (Exception e) {
                    log.warn("LLM 调用失败 (尝试 {}/{}): {}", retry + 1, MAX_RETRIES, e.getMessage());
                }
            }

            // 解析 LLM 响应
            LLMTaskDecomposition decomposition;
            if (llmResponse != null) {
                decomposition = parseLLMResponse(llmResponse);
                if (decomposition != null) {
                    log.info("LLM 任务分解成功: {} 个子任务", decomposition.getSubTasks().size());
                    // 缓存结果
                    planningCache.put(cacheKey, new CachedPlanning(decomposition));
                    return decomposition;
                }
            }

            // LLM 失败或解析失败，使用降级策略
            log.warn("LLM 规划失败，使用启发式降级策略");
            decomposition = fallbackPlanner.decompose(taskDescription, context);
            return decomposition;

        });
    }

    /**
     * 生成工作流计划
     *
     * @param decomposition 任务分解
     * @param context 规划上下文
     * @return 工作流计划
     */
    public Mono<WorkflowPlan> generateWorkflowPlan(LLMTaskDecomposition decomposition, PlanningContext context) {
        return Mono.fromCallable(() -> {
            log.info("生成工作流计划: {} 个子任务", decomposition.getSubTasks().size());

            WorkflowPlan plan = new WorkflowPlan();
            plan.setTaskDescription(decomposition.getTaskDescription());
            plan.setGeneratedAt(Instant.now());

            // 构建工作流阶段
            List<WorkflowStage> stages = buildWorkflowStages(decomposition, context);
            plan.setStages(stages);

            // 分析依赖关系
            Map<String, List<String>> dependencies = analyzeDependencies(stages);
            plan.setDependencies(dependencies);

            // 估算执行时间
            long totalDuration = stages.stream()
                    .mapToLong(WorkflowStage::getEstimatedDurationMs)
                    .sum();
            plan.setEstimatedTotalDurationMs(totalDuration);

            // 生成执行策略
            plan.setExecutionStrategy(determineExecutionStrategy(decomposition));

            return plan;
        });
    }

    /**
     * 构建降级规划 Prompt
     */
    private String buildDecompositionPrompt(String taskDescription, PlanningContext context) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("你是一个任务分解专家。请将以下任务分解为可执行的子任务。\n\n");

        prompt.append("## 任务描述\n\n");
        prompt.append(taskDescription).append("\n\n");

        if (context != null) {
            if (context.getAvailableAgents() != null && !context.getAvailableAgents().isEmpty()) {
                prompt.append("## 可用智能体\n\n");
                for (String agent : context.getAvailableAgents()) {
                    prompt.append("- ").append(agent).append("\n");
                }
                prompt.append("\n");
            }

            if (context.getConstraints() != null) {
                prompt.append("## 约束条件\n\n");
                prompt.append(context.getConstraints()).append("\n\n");
            }

            if (context.getTimeLimit() != null) {
                prompt.append("## 时间限制\n\n");
                prompt.append(context.getTimeLimit()).append("\n\n");
            }
        }

        prompt.append("## 输出格式要求\n\n");
        prompt.append("请按以下 JSON 格式输出：\n\n");
        prompt.append("```json\n");
        prompt.append("{\n");
        prompt.append("  \"taskDescription\": \"任务描述\",\n");
        prompt.append("  \"subTasks\": [\n");
        prompt.append("    {\n");
        prompt.append("      \"id\": \"子任务ID\",\n");
        prompt.append("      \"title\": \"子任务标题\",\n");
        prompt.append("      \"description\": \"子任务详细描述\",\n");
        prompt.append("      \"agentType\": \"适合的智能体类型\",\n");
        prompt.append("      \"estimatedDurationMs\": 预估时长(毫秒),\n");
        prompt.append("      \"dependencies\": [\"依赖的子任务ID\"],\n");
        prompt.append("      \"expectedOutput\": \"期望输出\"\n");
        prompt.append("    }\n");
        prompt.append("  ],\n");
        prompt.append("  \"overallStrategy\": \"整体执行策略\"\n");
        prompt.append("}\n");
        prompt.append("```\n\n");
        prompt.append("注意：dependencies 数组中的 ID 应该是已定义的子任务 ID，表示执行顺序依赖。");

        return prompt.toString();
    }

    /**
     * 解析 LLM 响应
     */
    @SuppressWarnings("unchecked")
    private LLMTaskDecomposition parseLLMResponse(String response) {
        try {
            // 提取 JSON 部分
            String jsonStr = extractJson(response);

            // 解析 JSON
            Map<String, Object> parsed = objectMapper.readValue(jsonStr, Map.class);

            LLMTaskDecomposition decomposition = new LLMTaskDecomposition();
            decomposition.setTaskDescription((String) parsed.get("taskDescription"));
            decomposition.setOverallStrategy((String) parsed.get("overallStrategy"));

            // 解析子任务
            List<Map<String, Object>> subTaskMaps = (List<Map<String, Object>>) parsed.get("subTasks");
            List<LLMSubTask> subTasks = new ArrayList<>();

            if (subTaskMaps != null) {
                for (Map<String, Object> subTaskMap : subTaskMaps) {
                    LLMSubTask subTask = new LLMSubTask();
                    subTask.setId((String) subTaskMap.get("id"));
                    subTask.setTitle((String) subTaskMap.get("title"));
                    subTask.setDescription((String) subTaskMap.get("description"));
                    subTask.setAgentType((String) subTaskMap.get("agentType"));

                    Object duration = subTaskMap.get("estimatedDurationMs");
                    if (duration instanceof Number) {
                        subTask.setEstimatedDurationMs(((Number) duration).longValue());
                    }

                    @SuppressWarnings("unchecked")
                    List<String> deps = (List<String>) subTaskMap.get("dependencies");
                    subTask.setDependencies(deps != null ? deps : new ArrayList<>());

                    subTask.setExpectedOutput((String) subTaskMap.get("expectedOutput"));

                    subTasks.add(subTask);
                }
            }

            decomposition.setSubTasks(subTasks);
            decomposition.setGeneratedAt(Instant.now());

            return decomposition;

        } catch (Exception e) {
            log.error("解析 LLM 响应失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 提取 JSON 字符串
     */
    private String extractJson(String response) {
        // 尝试查找 JSON 块
        int startIdx = response.indexOf("```json");
        if (startIdx >= 0) {
            startIdx += 7;
        } else {
            startIdx = response.indexOf("{");
        }

        int endIdx = response.lastIndexOf("}");
        if (endIdx <= startIdx) {
            endIdx = response.length();
        }

        if (startIdx >= 0 && endIdx > startIdx) {
            return response.substring(startIdx, endIdx + 1).trim();
        }

        return response.trim();
    }

    /**
     * 构建工作流阶段
     */
    private List<WorkflowStage> buildWorkflowStages(LLMTaskDecomposition decomposition, PlanningContext context) {
        List<WorkflowStage> stages = new ArrayList<>();
        int order = 0;

        for (LLMSubTask subTask : decomposition.getSubTasks()) {
            WorkflowStage stage = new WorkflowStage();
            stage.setStageId(UUID.randomUUID().toString());
            stage.setTitle(subTask.getTitle());
            stage.setDescription(subTask.getDescription());
            stage.setOrder(order++);
            stage.setAssignedAgentType(subTask.getAgentType());
            stage.setEstimatedDurationMs(subTask.getEstimatedDurationMs());
            stage.setExpectedOutput(subTask.getExpectedOutput());

            // 设置依赖
            if (!subTask.getDependencies().isEmpty()) {
                List<String> stageDeps = new ArrayList<>();
                for (int i = 0; i < order - 1; i++) {
                    // 简化处理：按顺序依赖
                    stageDeps.add(stages.get(i).getStageId());
                }
                stage.setDependencies(stageDeps);
            }

            stages.add(stage);
        }

        return stages;
    }

    /**
     * 分析依赖关系
     */
    private Map<String, List<String>> analyzeDependencies(List<WorkflowStage> stages) {
        Map<String, List<String>> dependencies = new HashMap<>();

        for (WorkflowStage stage : stages) {
            if (!stage.getDependencies().isEmpty()) {
                dependencies.put(stage.getStageId(), stage.getDependencies());
            }
        }

        return dependencies;
    }

    /**
     * 确定执行策略
     */
    private String determineExecutionStrategy(LLMTaskDecomposition decomposition) {
        if (decomposition.getSubTasks().size() <= 1) {
            return "SEQUENTIAL";
        }

        // 检查是否有并行可能性
        long tasksWithNoDeps = decomposition.getSubTasks().stream()
                .filter(t -> t.getDependencies() == null || t.getDependencies().isEmpty())
                .count();

        if (tasksWithNoDeps >= 2) {
            return "PARALLEL_WITH_SEQUENTIAL_PHASES";
        }

        return "SEQUENTIAL";
    }

    /**
     * 生成缓存键
     */
    private String generateCacheKey(String taskDescription, PlanningContext context) {
        String key = taskDescription;
        if (context != null && context.getConstraints() != null) {
            key += context.getConstraints();
        }
        return Integer.toHexString(key.hashCode());
    }

    /**
     * 截断字符串
     */
    private String truncate(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }

    /**
     * LLM 规划客户端接口
     */
    public interface LLMPlanningClient {
        String generatePlanning(String prompt);
    }

    /**
     * 默认 LLM 规划客户端实现
     * 使用 Spring 注入的 LLMServiceManager 获取 LLM 服务
     */
    public static class DefaultLLMPlanningClient implements LLMPlanningClient {
        private final com.weiransoft.woagent.core.llm.LLMServiceManager llmServiceManager;

        public DefaultLLMPlanningClient(com.weiransoft.woagent.core.llm.LLMServiceManager llmServiceManager) {
            this.llmServiceManager = llmServiceManager;
        }

        @Override
        public String generatePlanning(String prompt) {
            return llmServiceManager.getDefaultService()
                    .map(service -> {
                        try {
                            Mono<com.weiransoft.woagent.core.llm.LLMService.LLMResponse> responseMono = service.chat(prompt);
                            com.weiransoft.woagent.core.llm.LLMService.LLMResponse response = responseMono.block();
                            return response != null ? response.content() : "";
                        } catch (Exception e) {
                            throw new RuntimeException("LLM 调用失败: " + e.getMessage(), e);
                        }
                    })
                    .orElseThrow(() -> new RuntimeException("没有可用的 LLM 服务"));
        }
    }

    // ==================== 内部类 ====================

    /**
     * LLM 任务分解结果
     */
    public static class LLMTaskDecomposition {
        private String taskDescription;
        private List<LLMSubTask> subTasks;
        private String overallStrategy;
        private Instant generatedAt;

        public String getTaskDescription() { return taskDescription; }
        public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
        public List<LLMSubTask> getSubTasks() { return subTasks; }
        public void setSubTasks(List<LLMSubTask> subTasks) { this.subTasks = subTasks; }
        public String getOverallStrategy() { return overallStrategy; }
        public void setOverallStrategy(String overallStrategy) { this.overallStrategy = overallStrategy; }
        public Instant getGeneratedAt() { return generatedAt; }
        public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
    }

    /**
     * LLM 子任务
     */
    public static class LLMSubTask {
        private String id;
        private String title;
        private String description;
        private String agentType;
        private long estimatedDurationMs;
        private List<String> dependencies;
        private String expectedOutput;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getAgentType() { return agentType; }
        public void setAgentType(String agentType) { this.agentType = agentType; }
        public long getEstimatedDurationMs() { return estimatedDurationMs; }
        public void setEstimatedDurationMs(long estimatedDurationMs) { this.estimatedDurationMs = estimatedDurationMs; }
        public List<String> getDependencies() { return dependencies; }
        public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
        public String getExpectedOutput() { return expectedOutput; }
        public void setExpectedOutput(String expectedOutput) { this.expectedOutput = expectedOutput; }
    }

    /**
     * 工作流计划
     */
    public static class WorkflowPlan {
        private String taskDescription;
        private List<WorkflowStage> stages;
        private Map<String, List<String>> dependencies;
        private String executionStrategy;
        private long estimatedTotalDurationMs;
        private Instant generatedAt;

        public String getTaskDescription() { return taskDescription; }
        public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
        public List<WorkflowStage> getStages() { return stages; }
        public void setStages(List<WorkflowStage> stages) { this.stages = stages; }
        public Map<String, List<String>> getDependencies() { return dependencies; }
        public void setDependencies(Map<String, List<String>> dependencies) { this.dependencies = dependencies; }
        public String getExecutionStrategy() { return executionStrategy; }
        public void setExecutionStrategy(String executionStrategy) { this.executionStrategy = executionStrategy; }
        public long getEstimatedTotalDurationMs() { return estimatedTotalDurationMs; }
        public void setEstimatedTotalDurationMs(long estimatedTotalDurationMs) { this.estimatedTotalDurationMs = estimatedTotalDurationMs; }
        public Instant getGeneratedAt() { return generatedAt; }
        public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
    }

    /**
     * 工作流阶段
     */
    public static class WorkflowStage {
        private String stageId;
        private String title;
        private String description;
        private int order;
        private String assignedAgentType;
        private long estimatedDurationMs;
        private List<String> dependencies;
        private String expectedOutput;

        public String getStageId() { return stageId; }
        public void setStageId(String stageId) { this.stageId = stageId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public int getOrder() { return order; }
        public void setOrder(int order) { this.order = order; }
        public String getAssignedAgentType() { return assignedAgentType; }
        public void setAssignedAgentType(String assignedAgentType) { this.assignedAgentType = assignedAgentType; }
        public long getEstimatedDurationMs() { return estimatedDurationMs; }
        public void setEstimatedDurationMs(long estimatedDurationMs) { this.estimatedDurationMs = estimatedDurationMs; }
        public List<String> getDependencies() { return dependencies; }
        public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
        public String getExpectedOutput() { return expectedOutput; }
        public void setExpectedOutput(String expectedOutput) { this.expectedOutput = expectedOutput; }
    }

    /**
     * 规划上下文
     */
    public static class PlanningContext {
        private List<String> availableAgents;
        private String constraints;
        private String timeLimit;
        private Map<String, Object> metadata;

        public List<String> getAvailableAgents() { return availableAgents; }
        public void setAvailableAgents(List<String> availableAgents) { this.availableAgents = availableAgents; }
        public String getConstraints() { return constraints; }
        public void setConstraints(String constraints) { this.constraints = constraints; }
        public String getTimeLimit() { return timeLimit; }
        public void setTimeLimit(String timeLimit) { this.timeLimit = timeLimit; }
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    }

    /**
     * 缓存的规划
     */
    private static class CachedPlanning {
        private final LLMTaskDecomposition decomposition;
        private final Instant expiresAt;

        CachedPlanning(LLMTaskDecomposition decomposition) {
            this.decomposition = decomposition;
            this.expiresAt = Instant.now().plusSeconds(CACHE_TTL_MINUTES * 60L);
        }

        boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }

        LLMTaskDecomposition getDecomposition() {
            return decomposition;
        }
    }

    /**
     * 降级启发式规划器
     */
    private static class FallbackHeuristicPlanner {
        /**
         * 执行降级规划
         */
        LLMTaskDecomposition decompose(String taskDescription, PlanningContext context) {
            LLMTaskDecomposition decomposition = new LLMTaskDecomposition();
            decomposition.setTaskDescription(taskDescription);
            decomposition.setOverallStrategy("HEURISTIC_FALLBACK");
            decomposition.setGeneratedAt(Instant.now());

            // 简单的启发式分解
            List<LLMSubTask> subTasks = new ArrayList<>();

            // 分析任务关键词
            if (taskDescription.contains("分析") || taskDescription.contains("数据")) {
                subTasks.add(createSubTask("1", "数据收集", "收集相关数据", "collector", 60000));
                subTasks.add(createSubTask("2", "数据分析", "执行数据分析", "analyst", 120000));
                subTasks.add(createSubTask("3", "结果呈现", "生成分析报告", "reporter", 60000));
            } else if (taskDescription.contains("开发") || taskDescription.contains("实现")) {
                subTasks.add(createSubTask("1", "需求分析", "分析需求", "analyst", 60000));
                subTasks.add(createSubTask("2", "代码实现", "编写代码", "developer", 180000));
                subTasks.add(createSubTask("3", "测试验证", "执行测试", "tester", 90000));
            } else {
                subTasks.add(createSubTask("1", "任务执行", "执行任务", "worker", 120000));
            }

            // 设置依赖关系
            for (int i = 1; i < subTasks.size(); i++) {
                subTasks.get(i).setDependencies(List.of(subTasks.get(i - 1).getId()));
            }

            decomposition.setSubTasks(subTasks);
            return decomposition;
        }

        private LLMSubTask createSubTask(String id, String title, String desc, String agentType, long duration) {
            LLMSubTask subTask = new LLMSubTask();
            subTask.setId(id);
            subTask.setTitle(title);
            subTask.setDescription(desc);
            subTask.setAgentType(agentType);
            subTask.setEstimatedDurationMs(duration);
            subTask.setDependencies(new ArrayList<>());
            return subTask;
        }
    }
}