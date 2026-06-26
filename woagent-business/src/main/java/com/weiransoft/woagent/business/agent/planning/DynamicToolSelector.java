package com.weiransoft.woagent.business.agent.planning;

import com.weiransoft.woagent.business.tools.ToolRegistry;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 动态工具选择器
 * 根据任务需求动态选择最合适的工具
 *
 * 核心功能：
 * 1. 工具匹配 - 根据任务描述匹配合适的工具
 * 2. 工具排序 - 根据相关性对工具进行排序
 * 3. 参数推断 - 推断工具的最佳参数
 * 4. 执行规划 - 规划工具的执行顺序
 * 5. 结果聚合 - 聚合多个工具的执行结果
 * 6. LLM 语义推理 - 使用 LLM 进行智能工具选择
 *
 * @author 架构师
 * @version 1.0.0
 * @since 2026-04-14
 */
@Component
public class DynamicToolSelector {

    private static final Logger log = LoggerFactory.getLogger(DynamicToolSelector.class);

    /**
     * 工具注册表
     */
    private final ToolRegistry toolRegistry;

    /**
     * LLM 服务管理器（用于语义推理）
     */
    private final LLMServiceManager llmServiceManager;

    /**
     * 工具选择缓存
     */
    private final Map<String, CachedToolSelection> selectionCache;

    /**
     * 缓存有效期（分钟）
     */
    private static final int CACHE_TTL_MINUTES = 15;

    /**
     * 最小匹配分数阈值
     */
    private static final double MIN_MATCH_SCORE = 0.3;

    /**
     * 构造方法
     *
     * @param toolRegistry 工具注册表
     * @param llmServiceManager LLM 服务管理器
     */
    public DynamicToolSelector(ToolRegistry toolRegistry, LLMServiceManager llmServiceManager) {
        this.toolRegistry = toolRegistry;
        this.llmServiceManager = llmServiceManager;
        this.selectionCache = new ConcurrentHashMap<>();
    }

    /**
     * 根据任务描述选择最合适的工具
     * 使用关键词匹配 + LLM 语义推理的混合策略
     *
     * @param taskDescription 任务描述
     * @param parameters 执行参数
     * @return 工具选择结果 Mono
     */
    public Mono<ToolSelectionResult> selectTools(String taskDescription, Map<String, Object> parameters) {
        log.info("为任务选择工具: {}", truncate(taskDescription, 50));

        // 1. 检查缓存
        String cacheKey = generateCacheKey(taskDescription);
        CachedToolSelection cached = selectionCache.get(cacheKey);
        if (cached != null && !cached.isExpired()) {
            log.debug("使用缓存的工具选择结果");
            return Mono.just(cached.getSelectionResult());
        }

        // 2. 响应式获取所有可用工具
        return toolRegistry.getAllTools().collectList()
            .flatMap(allTools -> {
                if (allTools == null || allTools.isEmpty()) {
                    log.warn("没有可用的工具");
                    return Mono.just(createEmptySelectionResult(taskDescription));
                }

                // 3. 先进行关键词匹配
                List<ToolMatch> keywordMatches = calculateToolMatches(taskDescription, parameters, allTools);
                List<ToolMatch> rankedMatches = keywordMatches.stream()
                    .filter(m -> m.getScore() >= MIN_MATCH_SCORE)
                    .sorted((a, b) -> Double.compare(b.getScore(), a.getScore()))
                    .collect(Collectors.toList());

                // 4. 如果关键词匹配结果不佳，使用 LLM 语义推理增强
                if (rankedMatches.isEmpty() || rankedMatches.get(0).getScore() < 0.5) {
                    log.info("关键词匹配结果不理想，使用 LLM 语义推理增强工具选择");
                    return selectToolsWithLLMReasoning(taskDescription, parameters, allTools, rankedMatches);
                }

                // 5. 关键词匹配结果足够好，直接使用
                ToolSelectionResult result = createSelectionResult(taskDescription, rankedMatches);
                selectionCache.put(cacheKey, new CachedToolSelection(result, Duration.ofMinutes(CACHE_TTL_MINUTES)));
                log.info("工具选择完成（关键词匹配），匹配到{}个合适工具", rankedMatches.size());
                return Mono.just(result);
            })
            .onErrorResume(e -> {
                log.error("工具选择失败: {}", e.getMessage());
                return Mono.just(createEmptySelectionResult(taskDescription));
            });
    }

    /**
     * 使用 LLM 语义推理进行工具选择
     * 当关键词匹配结果不理想时，调用 LLM 分析任务需求与工具的语义相关性
     *
     * @param taskDescription 任务描述
     * @param parameters 执行参数
     * @param allTools 所有可用工具
     * @param fallbackMatches 关键词匹配的备选结果
     * @return 工具选择结果 Mono
     */
    private Mono<ToolSelectionResult> selectToolsWithLLMReasoning(
            String taskDescription, Map<String, Object> parameters,
            List<Tool> allTools, List<ToolMatch> fallbackMatches) {

        // 构建工具描述列表供 LLM 分析
        StringBuilder toolListBuilder = new StringBuilder();
        for (int i = 0; i < allTools.size(); i++) {
            Tool tool = allTools.get(i);
            toolListBuilder.append(String.format("%d. 工具名: %s, 描述: %s, 类别: %s\n",
                    i + 1,
                    tool.getName(),
                    tool.getDescription() != null ? tool.getDescription() : "无描述",
                    tool.getCategory() != null ? tool.getCategory() : "未分类"));
        }

        String systemPrompt = """
            你是一个智能工具选择助手。请根据用户的任务描述，从可用工具列表中选择最合适的工具。
            
            ## 可用工具列表
            """ + toolListBuilder.toString() + """
            
            ## 输出要求
            返回 JSON 格式：
            {
              "selectedTools": [{"index": 工具序号, "reason": "选择原因", "confidence": 0.0-1.0}],
              "reasoning": "整体推理过程"
            }
            
            只返回 JSON，不要其他内容。选择 1-3 个最相关的工具。
            """;

        List<org.springframework.ai.chat.messages.Message> messages = List.of(
                new SystemMessage(systemPrompt),
                new UserMessage("任务描述: " + taskDescription)
        );

        return llmServiceManager.getDefaultServiceReactive()
                .flatMap(llmService -> llmService.chat(messages))
                .flatMap(response -> {
                    if (response != null && response.success() && response.content() != null) {
                        try {
                            List<ToolMatch> llmMatches = parseLLMToolSelection(response.content(), allTools, parameters);
                            if (!llmMatches.isEmpty()) {
                                ToolSelectionResult result = createSelectionResult(taskDescription, llmMatches);
                                String cacheKey = generateCacheKey(taskDescription);
                                selectionCache.put(cacheKey, new CachedToolSelection(result, Duration.ofMinutes(CACHE_TTL_MINUTES)));
                                log.info("工具选择完成（LLM 语义推理），匹配到{}个合适工具", llmMatches.size());
                                return Mono.just(result);
                            }
                        } catch (Exception e) {
                            log.warn("LLM 工具选择结果解析失败，回退到关键词匹配: {}", e.getMessage());
                        }
                    }
                    // LLM 调用失败或解析失败，使用关键词匹配结果
                    ToolSelectionResult result = !fallbackMatches.isEmpty()
                            ? createSelectionResult(taskDescription, fallbackMatches)
                            : createEmptySelectionResult(taskDescription);
                    return Mono.just(result);
                })
                .onErrorResume(e -> {
                    log.warn("LLM 工具推理失败，回退到关键词匹配: {}", e.getMessage());
                    ToolSelectionResult result = !fallbackMatches.isEmpty()
                            ? createSelectionResult(taskDescription, fallbackMatches)
                            : createEmptySelectionResult(taskDescription);
                    return Mono.just(result);
                });
    }

    /**
     * 解析 LLM 返回的工具选择结果
     *
     * @param llmResponse LLM 响应内容
     * @param allTools 所有可用工具
     * @param parameters 执行参数
     * @return 工具匹配列表
     */
    @SuppressWarnings("unchecked")
    private List<ToolMatch> parseLLMToolSelection(String llmResponse, List<Tool> allTools, Map<String, Object> parameters) {
        List<ToolMatch> matches = new ArrayList<>();

        try {
            // 清理 Markdown 格式
            String json = llmResponse.trim();
            if (json.startsWith("```json")) {
                json = json.substring(7);
            }
            if (json.startsWith("```")) {
                json = json.substring(3);
            }
            if (json.endsWith("```")) {
                json = json.substring(0, json.length() - 3);
            }
            json = json.trim();

            com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
            Map<String, Object> data = objectMapper.readValue(json, Map.class);

            List<Map<String, Object>> selectedTools = (List<Map<String, Object>>) data.get("selectedTools");
            if (selectedTools == null) {
                return matches;
            }

            for (Map<String, Object> selection : selectedTools) {
                int index = ((Number) selection.getOrDefault("index", 0)).intValue();
                String reason = (String) selection.getOrDefault("reason", "");
                double confidence = ((Number) selection.getOrDefault("confidence", 0.5)).doubleValue();

                if (index > 0 && index <= allTools.size()) {
                    Tool tool = allTools.get(index - 1);
                    ToolMatch match = new ToolMatch();
                    match.setToolName(tool.getName());
                    match.setToolDescription(tool.getDescription());
                    match.setScore(Math.min(confidence, 1.0));
                    match.setMatchReasons(List.of("LLM 语义推理: " + reason));
                    match.setSuggestedParameters(suggestParameters(tool, parameters));
                    matches.add(match);
                }
            }

            // 按分数排序
            matches.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));

        } catch (Exception e) {
            log.warn("解析 LLM 工具选择结果失败: {}", e.getMessage());
        }

        return matches;
    }

    /**
     * 批量选择工具（用于多步骤任务）
     * 完全响应式实现，避免 .block() 调用
     *
     * @param steps 执行步骤列表
     * @return 批量选择结果 Mono
     */
    public Mono<Map<String, ToolSelectionResult>> selectToolsForSteps(List<DynamicPlanner.ExecutionStep> steps) {
        // 使用 Flux 响应式处理每个步骤的工具选择
        return Flux.fromIterable(steps)
            .flatMap(step -> {
                if (step.getTool() != null && !step.getTool().isEmpty()) {
                    // 指定的工具
                    ToolSelectionResult result = selectSpecifiedTool(step.getTool(), step.getAction());
                    return Mono.just(Map.entry(step.getStepId(), result));
                } else {
                    // 需要动态选择（响应式调用）
                    Map<String, Object> params = step.getParameters() != null ? step.getParameters() : new HashMap<>();
                    String description = step.getAction() + " " + step.getExpectedOutput();
                    return selectTools(description, params)
                        .map(result -> Map.entry(step.getStepId(), result));
                }
            })
            .collectMap(Map.Entry::getKey, Map.Entry::getValue);
    }

    /**
     * 选择指定的工具
     *
     * @param toolName 工具名称
     * @param actionDescription 动作描述
     * @return 工具选择结果
     */
    private ToolSelectionResult selectSpecifiedTool(String toolName, String actionDescription) {
        ToolSelectionResult result = new ToolSelectionResult();
        result.setTaskDescription(actionDescription);
        result.setSelectionTime(Instant.now());

        ToolMatch match = new ToolMatch();
        match.setToolName(toolName);
        match.setScore(1.0); // 指定工具的分数为满分
        match.setMatchReasons(List.of("用户指定工具"));

        result.setSelectedTools(List.of(match));
        result.setHasValidSelection(true);

        return result;
    }

    /**
     * 计算工具匹配分数
     *
     * @param taskDescription 任务描述
     * @param parameters 执行参数
     * @param tools 可用工具列表
     * @return 工具匹配列表
     */
    private List<ToolMatch> calculateToolMatches(String taskDescription, Map<String, Object> parameters,
                                                 List<Tool> tools) {
        List<ToolMatch> matches = new ArrayList<>();
        String lowerTask = taskDescription.toLowerCase();

        for (Tool tool : tools) {
            double score = calculateMatchScore(lowerTask, tool, parameters);
            if (score > 0) {
                ToolMatch match = new ToolMatch();
                match.setToolName(tool.getName());
                match.setToolDescription(tool.getDescription());
                match.setScore(score);
                match.setMatchReasons(generateMatchReasons(lowerTask, tool));
                match.setSuggestedParameters(suggestParameters(tool, parameters));
                matches.add(match);
            }
        }

        return matches;
    }

    /**
     * 计算单个工具的匹配分数
     *
     * @param taskDescription 任务描述（小写）
     * @param tool 工具
     * @param parameters 执行参数
     * @return 匹配分数
     */
    private double calculateMatchScore(String taskDescription, Tool tool, Map<String, Object> parameters) {
        double score = 0.0;

        // 1. 工具名称匹配（高权重）
        String toolName = tool.getName().toLowerCase();
        if (taskDescription.contains(toolName)) {
            score += 0.4;
        }

        // 2. 工具描述关键词匹配
        String toolDesc = tool.getDescription() != null ? tool.getDescription().toLowerCase() : "";
        if (containsKeywordMatch(taskDescription, toolDesc)) {
            score += 0.3;
        }

        // 3. 任务类型与工具类别匹配
        if (matchesTaskCategory(taskDescription, tool.getCategory())) {
            score += 0.2;
        }

        // 4. 参数适配度
        if (parameters != null && !parameters.isEmpty() && tool.getParameters() != null) {
            double paramScore = calculateParameterFitness(parameters, tool.getParameters());
            score += paramScore * 0.1;
        }

        return Math.min(score, 1.0);
    }

    /**
     * 检查关键词匹配
     */
    private boolean containsKeywordMatch(String task, String description) {
        // 搜索相关关键词
        String[] searchKeywords = {"搜索", "查询", "查找", "search", "find"};
        String[] webKeywords = {"网页", "网站", "web", "browser"};
        String[] fileKeywords = {"文件", "读写", "file"};
        String[] codeKeywords = {"代码", "编译", "code", "build"};

        if (anyMatch(task, searchKeywords) && anyMatch(description, webKeywords)) {
            return true;
        }
        if (anyMatch(task, fileKeywords) && anyMatch(description, fileKeywords)) {
            return true;
        }
        if (anyMatch(task, codeKeywords) && anyMatch(description, codeKeywords)) {
            return true;
        }

        return false;
    }

    /**
     * 检查是否任意关键词匹配
     */
    private boolean anyMatch(String text, String[] keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 匹配任务类别
     */
    private boolean matchesTaskCategory(String taskDescription, String toolCategory) {
        if (toolCategory == null) {
            return false;
        }

        String lowerTask = taskDescription.toLowerCase();
        String lowerCategory = toolCategory.toLowerCase();

        // 搜索类别
        if (lowerCategory.contains("search") || lowerCategory.contains("web")) {
            return anyMatch(lowerTask, new String[]{"搜索", "查询", "浏览", "网页"});
        }
        // 文件类别
        if (lowerCategory.contains("file") || lowerCategory.contains("io")) {
            return anyMatch(lowerTask, new String[]{"文件", "读写", "保存"});
        }
        // 代码类别
        if (lowerCategory.contains("code") || lowerCategory.contains("dev")) {
            return anyMatch(lowerTask, new String[]{"代码", "编译", "开发"});
        }
        // 系统类别
        if (lowerCategory.contains("system") || lowerCategory.contains("os")) {
            return anyMatch(lowerTask, new String[]{"系统", "进程", "操作"});
        }

        return false;
    }

    /**
     * 计算参数适配度
     * 
     * @param provided 提供的参数
     * @param required 需要的参数列表
     * @return 适配度分数（0.0-1.0）
     */
    private double calculateParameterFitness(Map<String, Object> provided, List<?> required) {
        if (required == null || required.isEmpty()) {
            return 1.0;
        }

        long matchCount = required.stream()
            .filter(p -> provided.containsKey(p.toString()))
            .count();

        return (double) matchCount / required.size();
    }

    /**
     * 生成匹配原因
     */
    private List<String> generateMatchReasons(String taskDescription, Tool tool) {
        List<String> reasons = new ArrayList<>();

        String toolName = tool.getName().toLowerCase();
        String toolDesc = tool.getDescription() != null ? tool.getDescription().toLowerCase() : "";

        // 根据匹配类型添加原因
        if (taskDescription.contains(toolName)) {
            reasons.add("工具名称与任务相关");
        }
        if (anyMatch(taskDescription, new String[]{"搜索", "查询"}) &&
            anyMatch(toolDesc, new String[]{"search", "web", "browse"})) {
            reasons.add("适合搜索类任务");
        }
        if (anyMatch(taskDescription, new String[]{"文件", "保存"}) &&
            anyMatch(toolDesc, new String[]{"file", "storage"})) {
            reasons.add("适合文件操作任务");
        }
        if (tool.getCategory() != null) {
            reasons.add("类别匹配: " + tool.getCategory());
        }

        return reasons;
    }

    /**
     * 建议工具参数
     */
    private Map<String, Object> suggestParameters(Tool tool, Map<String, Object> taskParams) {
        Map<String, Object> suggestions = new HashMap<>();

        // 如果任务参数中有值，直接使用
        if (taskParams != null) {
            suggestions.putAll(taskParams);
        }

        // 添加工具默认参数
        if (tool.getParameters() != null) {
            for (Object param : tool.getParameters()) {
                if (param instanceof com.weiransoft.woagent.core.tool.ToolParameter) {
                    com.weiransoft.woagent.core.tool.ToolParameter toolParam =
                        (com.weiransoft.woagent.core.tool.ToolParameter) param;
                    if (!suggestions.containsKey(toolParam.getName())
                        && toolParam.getDefaultValue() != null) {
                        suggestions.put(toolParam.getName(), toolParam.getDefaultValue());
                    }
                }
            }
        }

        return suggestions;
    }

    /**
     * 创建选择结果
     */
    private ToolSelectionResult createSelectionResult(String taskDescription, List<ToolMatch> rankedMatches) {
        ToolSelectionResult result = new ToolSelectionResult();
        result.setTaskDescription(taskDescription);
        result.setSelectionTime(Instant.now());
        result.setSelectedTools(rankedMatches);
        result.setHasValidSelection(!rankedMatches.isEmpty());

        if (!rankedMatches.isEmpty()) {
            result.setPrimaryTool(rankedMatches.get(0).getToolName());
        }

        return result;
    }

    /**
     * 创建空选择结果
     */
    private ToolSelectionResult createEmptySelectionResult(String taskDescription) {
        ToolSelectionResult result = new ToolSelectionResult();
        result.setTaskDescription(taskDescription);
        result.setSelectionTime(Instant.now());
        result.setSelectedTools(new ArrayList<>());
        result.setHasValidSelection(false);
        return result;
    }

    /**
     * 生成缓存键
     */
    private String generateCacheKey(String taskDescription) {
        return Integer.toHexString(taskDescription.hashCode());
    }

    /**
     * 截断字符串
     */
    private String truncate(String str, int maxLength) {
        if (str == null) return "";
        if (str.length() <= maxLength) return str;
        return str.substring(0, maxLength) + "...";
    }

    // ==================== 内部类定义 ====================

    /**
     * 工具选择结果
     */
    public static class ToolSelectionResult {
        private String taskDescription;
        private List<ToolMatch> selectedTools;
        private String primaryTool;
        private boolean hasValidSelection;
        private Instant selectionTime;

        // Getters and Setters
        public String getTaskDescription() { return taskDescription; }
        public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
        public List<ToolMatch> getSelectedTools() { return selectedTools; }
        public void setSelectedTools(List<ToolMatch> selectedTools) { this.selectedTools = selectedTools; }
        public String getPrimaryTool() { return primaryTool; }
        public void setPrimaryTool(String primaryTool) { this.primaryTool = primaryTool; }
        public boolean isHasValidSelection() { return hasValidSelection; }
        public void setHasValidSelection(boolean hasValidSelection) { this.hasValidSelection = hasValidSelection; }
        public Instant getSelectionTime() { return selectionTime; }
        public void setSelectionTime(Instant selectionTime) { this.selectionTime = selectionTime; }
    }

    /**
     * 工具匹配信息
     */
    public static class ToolMatch {
        private String toolName;
        private String toolDescription;
        private double score;
        private List<String> matchReasons;
        private Map<String, Object> suggestedParameters;

        // Getters and Setters
        public String getToolName() { return toolName; }
        public void setToolName(String toolName) { this.toolName = toolName; }
        public String getToolDescription() { return toolDescription; }
        public void setToolDescription(String toolDescription) { this.toolDescription = toolDescription; }
        public double getScore() { return score; }
        public void setScore(double score) { this.score = score; }
        public List<String> getMatchReasons() { return matchReasons; }
        public void setMatchReasons(List<String> matchReasons) { this.matchReasons = matchReasons; }
        public Map<String, Object> getSuggestedParameters() { return suggestedParameters; }
        public void setSuggestedParameters(Map<String, Object> suggestedParameters) { this.suggestedParameters = suggestedParameters; }
    }

    /**
     * 缓存的工具选择结果
     */
    private static class CachedToolSelection {
        private final ToolSelectionResult result;
        private final Instant expiresAt;

        CachedToolSelection(ToolSelectionResult result, Duration ttl) {
            this.result = result;
            this.expiresAt = Instant.now().plus(ttl);
        }

        boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }

        ToolSelectionResult getSelectionResult() {
            return result;
        }
    }
}