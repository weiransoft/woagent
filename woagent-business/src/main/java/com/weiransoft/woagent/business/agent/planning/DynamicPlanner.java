package com.weiransoft.woagent.business.agent.planning;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 动态任务规划器
 * 使用 LLM 驱动的智能任务分解和工作流生成
 *
 * 核心功能：
 * 1. 智能任务分解 - 分析用户输入，LLM驱动的多步骤任务分解
 * 2. 工作流生成 - 根据任务需求动态生成执行步骤
 * 3. 依赖分析 - 分析任务间的依赖关系
 * 4. 工具选择推理 - 推理每个步骤需要的工具
 * 5. 组件协同规划 - 规划需要调用的系统组件
 *
 * 注意：此类通过 SmartAgent 手动实例化（而非 Spring 管理），
 * 以避免与 AOP 代理和相关注解（如 @Observe）的兼容性问题。
 *
 * @author 架构师
 * @version 1.0.0
 * @since 2026-04-14
 */
public class DynamicPlanner {

    private static final Logger log = LoggerFactory.getLogger(DynamicPlanner.class);

    /**
     * LLM服务管理器
     */
    private final LLMServiceManager llmServiceManager;

    /**
     * JSON对象映射器
     */
    private final ObjectMapper objectMapper;

    /**
     * 规划缓存（避免重复规划相同任务）
     */
    private final Map<String, CachedPlan> planningCache;

    /**
     * 规划超时时间（毫秒）
     */
    private static final long PLANNING_TIMEOUT_MS = 30000;

    /**
     * 缓存有效期（分钟）
     */
    private static final int CACHE_TTL_MINUTES = 30;

    /**
     * 构造方法
     *
     * @param llmServiceManager LLM服务管理器
     */
    public DynamicPlanner(LLMServiceManager llmServiceManager) {
        this.llmServiceManager = llmServiceManager;
        this.objectMapper = new ObjectMapper();
        this.planningCache = new ConcurrentHashMap<>();
    }

    /**
     * 执行动态任务规划
     * 使用LLM分析用户输入，生成执行计划
     *
     * @param userInput 用户输入
     * @param context 规划上下文（包含可用的工具、组件等信息）
     * @return 动态生成的执行计划 Mono
     */
    @Observe(
        eventType = ObserverEvent.EventType.WORKFLOW_START,
        message = "动态任务规划: #userInput",
        recordParameters = true,
        recordDuration = true,
        recordReturnValue = true,
        source = "dynamic-planner"
    )
    public Mono<ExecutionPlan> plan(String userInput, PlanContext context) {
        log.info("开始动态任务规划，输入: {}", truncate(userInput, 100));

        // 1. 检查缓存（同步操作）
        String cacheKey = generateCacheKey(userInput, context);
        CachedPlan cached = planningCache.get(cacheKey);
        if (cached != null && !cached.isExpired()) {
            log.debug("使用缓存的规划结果");
            return Mono.just(cached.getPlan());
        }

        // 2. 响应式获取 LLM 服务并调用
        return llmServiceManager.getDefaultServiceReactive()
            .flatMap(llmService -> generatePlanWithLLMReactive(userInput, context, llmService))
            .switchIfEmpty(Mono.fromCallable(() -> {
                log.warn("LLM服务不可用，使用启发式规划");
                return createHeuristicPlan(userInput, context);
            }))
            .doOnNext(plan -> {
                // 3. 缓存结果
                planningCache.put(cacheKey, new CachedPlan(plan, Duration.ofMinutes(CACHE_TTL_MINUTES)));
                log.info("动态任务规划完成，生成{}个执行步骤", plan.getSteps().size());
            })
            .timeout(Duration.ofMillis(PLANNING_TIMEOUT_MS))
            .onErrorResume(e -> {
                log.error("动态任务规划失败: {}", e.getMessage());
                return Mono.just(createHeuristicPlan(userInput, context));
            });
    }

    /**
     * 响应式使用LLM生成执行计划
     * 避免使用 .block() 阻塞调用，完全使用响应式链
     *
     * @param userInput 用户输入
     * @param context 规划上下文
     * @param llmService LLM服务
     * @return 执行计划 Mono
     */
    private Mono<ExecutionPlan> generatePlanWithLLMReactive(String userInput, PlanContext context, LLMService llmService) {
        log.info("使用LLM生成执行计划（响应式）");

        // 1. 构建规划提示词
        String planningPrompt = buildPlanningPrompt(userInput, context);

        // 2. 构建消息列表
        List<org.springframework.ai.chat.messages.Message> messages = Arrays.asList(
            new org.springframework.ai.chat.messages.SystemMessage(buildPlanningSystemPrompt()),
            new org.springframework.ai.chat.messages.UserMessage(planningPrompt)
        );

        // 3. 响应式调用 LLM 并解析响应
        return llmService.chat(messages)
            .flatMap(response -> {
                if (response == null || !response.success() || response.content() == null) {
                    log.warn("LLM响应无效，使用启发式规划");
                    return Mono.just(createHeuristicPlan(userInput, context));
                }
                // 解析LLM响应
                return Mono.just(parseLLMResponse(response.content(), userInput, context));
            })
            .onErrorResume(e -> {
                log.warn("LLM调用失败，使用启发式规划: {}", e.getMessage());
                return Mono.just(createHeuristicPlan(userInput, context));
            });
    }

    /**
     * 构建规划提示词
     *
     * @param userInput 用户输入
     * @param context 规划上下文
     * @return 提示词字符串
     */
    private String buildPlanningPrompt(String userInput, PlanContext context) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("用户请求: ").append(userInput).append("\n\n");

        // 添加可用工具信息
        if (context.getAvailableTools() != null && !context.getAvailableTools().isEmpty()) {
            prompt.append("可用工具:\n");
            for (Map.Entry<String, String> tool : context.getAvailableTools().entrySet()) {
                prompt.append(String.format("- %s: %s\n", tool.getKey(), tool.getValue()));
            }
            prompt.append("\n");
        }

        // 添加可用组件信息
        if (context.getAvailableComponents() != null && !context.getAvailableComponents().isEmpty()) {
            prompt.append("可用系统组件:\n");
            for (String component : context.getAvailableComponents()) {
                prompt.append(String.format("- %s\n", component));
            }
            prompt.append("\n");
        }

        prompt.append("请分析用户请求，生成执行计划。\n");
        prompt.append("返回JSON格式的执行计划，包含步骤、工具选择、组件调用等信息。");

        return prompt.toString();
    }

    /**
     * 构建规划系统提示词
     *
     * @return 系统提示词
     */
    private String buildPlanningSystemPrompt() {
        return """
            你是一个智能任务规划助手。请分析用户请求，生成详细的执行计划。

            ## 任务类型识别
            - GENERAL: 通用对话/聊天任务（如问好、自我介绍、闲聊等）
            - SEARCH: 搜索/联网查询任务
            - ANALYSIS: 分析/研究任务
            - CREATION: 创作/生成任务
            - ORCHESTRATION: 编排/协调任务
            - EXECUTION: 执行/操作任务

            ## 判断规则
            - 如果用户只是在聊天、问好、询问身份等，使用 GENERAL 类型
            - 如果用户要求执行具体操作（创建任务、查询列表等），使用对应类型
            - GENERAL 类型的任务只需要调用 LLM 进行对话，不需要其他组件

            ## 执行计划格式
            返回JSON格式：
            {
              "planId": "计划唯一标识",
              "taskType": "任务类型",
              "summary": "计划摘要",
              "steps": [
                {
                  "stepId": "步骤1",
                  "order": 1,
                  "action": "执行动作",
                  "tool": "使用的工具（可选）",
                  "component": "调用的组件（可选）",
                  "parameters": {"参数名": "参数值"},
                  "expectedOutput": "预期输出",
                  "reasoning": "选择这个步骤的原因"
                }
              ],
              "estimatedDurationMs": 预计总时长,
              "requiresCollaboration": 是否需要团队协作
            }

            ## 示例
            用户："帮我查一下mRNA疫苗的研发过程，然后总结成报告"
            返回：
            {
              "planId": "plan-xxx",
              "taskType": "ANALYSIS",
              "summary": "搜索mRNA疫苗研发信息并生成总结报告",
              "steps": [
                {"stepId": "1", "order": 1, "action": "联网搜索", "tool": "web_search", "parameters": {"query": "mRNA疫苗研发过程"}},
                {"stepId": "2", "order": 2, "action": "分析搜索结果", "tool": null, "component": "LLM", "parameters": {"data": "${step1.output}"}},
                {"stepId": "3", "order": 3, "action": "生成报告", "tool": null, "component": "SkillExecutor", "parameters": {"skill": "report-generation"}}
              ],
              "estimatedDurationMs": 60000,
              "requiresCollaboration": false
            }

            ## GENERAL 类型示例
            用户："你是谁"
            返回：
            {
              "planId": "plan-xxx",
              "taskType": "GENERAL",
              "summary": "回答用户关于身份的基本询问",
              "steps": [
                {"stepId": "1", "order": 1, "action": "生成自我介绍回复", "tool": null, "component": "LLM", "expectedOutput": "一段简洁友好的自我介绍文本"}
              ],
              "estimatedDurationMs": 5000,
              "requiresCollaboration": false
            }

            现在请分析用户请求并生成执行计划：
            """;
    }

    /**
     * 解析LLM响应
     *
     * @param llmResponse LLM响应内容
     * @param userInput 用户输入
     * @param context 规划上下文
     * @return 执行计划
     */
    @SuppressWarnings("unchecked")
    private ExecutionPlan parseLLMResponse(String llmResponse, String userInput, PlanContext context) {
        try {
            // 清理Markdown格式
            String json = cleanJsonResponse(llmResponse);

            // 解析JSON
            Map<String, Object> planData = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});

            ExecutionPlan plan = new ExecutionPlan();
            plan.setPlanId(UUID.randomUUID().toString());
            plan.setOriginalInput(userInput);
            plan.setTaskType((String) planData.getOrDefault("taskType", "GENERAL"));
            plan.setSummary((String) planData.getOrDefault("summary", "执行计划"));
            plan.setEstimatedDurationMs(getLongValue(planData, "estimatedDurationMs", 60000L));
            plan.setRequiresCollaboration(getBooleanValue(planData, "requiresCollaboration", false));
            plan.setCreatedAt(Instant.now());

            // 解析执行步骤
            List<Map<String, Object>> stepsData = (List<Map<String, Object>>) planData.get("steps");
            if (stepsData != null) {
                List<ExecutionStep> steps = new ArrayList<>();
                int order = 1;
                for (Map<String, Object> stepData : stepsData) {
                    ExecutionStep step = parseExecutionStep(stepData, order++);
                    steps.add(step);
                }
                plan.setSteps(steps);
            }

            // 生成依赖关系
            plan.setDependencies(generateStepDependencies(plan.getSteps()));

            log.info("LLM规划解析成功，生成{}个步骤", plan.getSteps().size());
            return plan;

        } catch (Exception e) {
            log.error("LLM响应解析失败: {}", e.getMessage());
            return createHeuristicPlan(userInput, context);
        }
    }

    /**
     * 解析执行步骤
     *
     * @param stepData 步骤数据
     * @param order 步骤顺序
     * @return 执行步骤
     */
    private ExecutionStep parseExecutionStep(Map<String, Object> stepData, int order) {
        ExecutionStep step = new ExecutionStep();
        step.setStepId((String) stepData.getOrDefault("stepId", "step-" + order));
        step.setOrder(order);
        step.setAction((String) stepData.getOrDefault("action", "unknown"));
        step.setTool((String) stepData.get("tool"));
        step.setComponent((String) stepData.get("component"));

        // 解析参数
        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) stepData.get("parameters");
        step.setParameters(params != null ? params : new HashMap<>());

        step.setExpectedOutput((String) stepData.get("expectedOutput"));
        step.setReasoning((String) stepData.getOrDefault("reasoning", ""));
        step.setStatus(ExecutionStep.Status.PENDING);

        return step;
    }

    /**
     * 生成步骤依赖关系（支持并行执行识别）
     * 通过分析步骤间的输入输出关系，识别可以并行执行的步骤
     *
     * @param steps 执行步骤列表
     * @return 依赖关系映射
     */
    private Map<String, List<String>> generateStepDependencies(List<ExecutionStep> steps) {
        Map<String, List<String>> dependencies = new HashMap<>();
        
        if (steps == null || steps.isEmpty()) {
            return dependencies;
        }

        // 构建步骤索引映射
        Map<String, ExecutionStep> stepMap = new HashMap<>();
        for (ExecutionStep step : steps) {
            stepMap.put(step.getStepId(), step);
        }

        // 分析每个步骤的依赖关系
        for (int i = 0; i < steps.size(); i++) {
            ExecutionStep currentStep = steps.get(i);
            List<String> stepDependencies = new ArrayList<>();

            // 检查当前步骤是否依赖前面步骤的输出
            // 通过分析参数中的 ${stepX.output} 模式识别数据依赖
            Map<String, Object> params = currentStep.getParameters();
            if (params != null) {
                for (Object value : params.values()) {
                    if (value instanceof String strValue) {
                        // 查找 ${stepX.output} 或 ${stepX.xxx} 模式的引用
                        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\$\\{(\\w+)\\.");
                        java.util.regex.Matcher matcher = pattern.matcher(strValue);
                        while (matcher.find()) {
                            String referencedStepId = matcher.group(1);
                            // 只添加实际存在的步骤作为依赖
                            if (stepMap.containsKey(referencedStepId) && !referencedStepId.equals(currentStep.getStepId())) {
                                if (!stepDependencies.contains(referencedStepId)) {
                                    stepDependencies.add(referencedStepId);
                                }
                            }
                        }
                    }
                }
            }

            // 如果没有显式的数据依赖，检查是否有工具/组件的隐式依赖
            // 例如：某些工具可能需要前一个步骤的状态
            if (stepDependencies.isEmpty() && i > 0) {
                // 检查是否有顺序依赖（如：先搜索后分析）
                ExecutionStep prevStep = steps.get(i - 1);
                if (hasImplicitDependency(currentStep, prevStep)) {
                    stepDependencies.add(prevStep.getStepId());
                }
            }

            // 如果有依赖，添加到映射中
            if (!stepDependencies.isEmpty()) {
                dependencies.put(currentStep.getStepId(), stepDependencies);
            }
        }

        return dependencies;
    }

    /**
     * 检查两个步骤之间是否存在隐式依赖
     * 基于步骤类型和动作的启发式规则
     *
     * @param currentStep 当前步骤
     * @param previousStep 前一个步骤
     * @return 是否存在依赖
     */
    private boolean hasImplicitDependency(ExecutionStep currentStep, ExecutionStep previousStep) {
        String currentAction = currentStep.getAction();
        String previousAction = previousStep.getAction();
        
        if (currentAction == null || previousAction == null) {
            return false;
        }

        // 分析类步骤通常依赖搜索类步骤的输出
        if (currentAction.contains("分析") || currentAction.contains("分析")) {
            if (previousAction.contains("搜索") || previousAction.contains("查询")) {
                return true;
            }
        }

        // 报告生成类步骤通常依赖分析类步骤
        if (currentAction.contains("报告") || currentAction.contains("总结")) {
            if (previousAction.contains("分析") || previousAction.contains("处理")) {
                return true;
            }
        }

        // 执行类步骤通常依赖创建类步骤
        if (currentAction.contains("执行") || currentAction.contains("运行")) {
            if (previousAction.contains("创建") || previousAction.contains("准备")) {
                return true;
            }
        }

        return false;
    }

    /**
     * 创建启发式执行计划（当LLM不可用时）
     *
     * @param userInput 用户输入
     * @param context 规划上下文
     * @return 启发式执行计划
     */
    private ExecutionPlan createHeuristicPlan(String userInput, PlanContext context) {
        log.info("创建启发式执行计划");

        ExecutionPlan plan = new ExecutionPlan();
        plan.setPlanId(UUID.randomUUID().toString());
        plan.setOriginalInput(userInput);
        plan.setCreatedAt(Instant.now());

        // 根据关键词识别任务类型并生成步骤
        List<ExecutionStep> steps = new ArrayList<>();

        // 检测搜索类任务
        if (containsAny(userInput, "搜索", "查询", "查找", "搜", "search")) {
            steps.add(createSearchStep(1, userInput));
            steps.add(createAnalysisStep(2));
        }
        // 检测总结/报告类任务
        else if (containsAny(userInput, "总结", "报告", "汇总", "整理")) {
            steps.add(createAnalysisStep(1));
            steps.add(createReportStep(2, userInput));
        }
        // 检测任务创建类任务
        else if (containsAny(userInput, "创建", "新建", "添加")) {
            steps.add(createTaskCreationStep(1, userInput));
        }
        // 检测团队协作类任务
        else if (containsAny(userInput, "团队", "协作", "通知", "讨论")) {
            steps.add(createCollaborationStep(1, userInput));
        }
        // 默认通用对话
        else {
            steps.add(createGeneralChatStep(1, userInput));
        }

        plan.setSteps(steps);
        plan.setTaskType(detectTaskType(userInput));
        plan.setSummary("执行" + plan.getTaskType() + "类型任务");
        plan.setEstimatedDurationMs(calculateEstimatedDuration(steps));
        plan.setRequiresCollaboration(containsAny(userInput, "团队", "协作", "通知"));
        plan.setDependencies(generateStepDependencies(steps));

        return plan;
    }

    /**
     * 创建搜索步骤
     */
    private ExecutionStep createSearchStep(int order, String userInput) {
        ExecutionStep step = new ExecutionStep();
        step.setStepId("search-" + order);
        step.setOrder(order);
        step.setAction("联网搜索");
        step.setTool("web_search");
        step.setParameters(Map.of("query", extractSearchQuery(userInput)));
        step.setExpectedOutput("搜索结果列表");
        step.setReasoning("用户请求包含搜索意图，需要使用搜索工具获取信息");
        step.setStatus(ExecutionStep.Status.PENDING);
        return step;
    }

    /**
     * 创建分析步骤
     */
    private ExecutionStep createAnalysisStep(int order) {
        ExecutionStep step = new ExecutionStep();
        step.setStepId("analysis-" + order);
        step.setOrder(order);
        step.setAction("信息分析");
        step.setComponent("LLM");
        step.setParameters(Map.of("task", "analyze"));
        step.setExpectedOutput("分析结果");
        step.setReasoning("需要对信息进行理解和分析，使用LLM进行处理");
        step.setStatus(ExecutionStep.Status.PENDING);
        return step;
    }

    /**
     * 创建报告生成步骤
     */
    private ExecutionStep createReportStep(int order, String userInput) {
        ExecutionStep step = new ExecutionStep();
        step.setStepId("report-" + order);
        step.setOrder(order);
        step.setAction("生成报告");
        step.setComponent("SkillExecutor");
        step.setParameters(Map.of("task", "generate_report", "input", userInput));
        step.setExpectedOutput("格式化报告");
        step.setReasoning("用户请求生成报告，使用SkillExecutor执行报告生成技能");
        step.setStatus(ExecutionStep.Status.PENDING);
        return step;
    }

    /**
     * 创建任务创建步骤
     */
    private ExecutionStep createTaskCreationStep(int order, String userInput) {
        ExecutionStep step = new ExecutionStep();
        step.setStepId("task-" + order);
        step.setOrder(order);
        step.setAction("创建任务");
        step.setComponent("TaskListManager");
        step.setParameters(Map.of("task", extractTaskTitle(userInput)));
        step.setExpectedOutput("创建的任务项");
        step.setReasoning("用户请求创建任务，使用TaskListManager管理任务");
        step.setStatus(ExecutionStep.Status.PENDING);
        return step;
    }

    /**
     * 创建团队协作步骤
     */
    private ExecutionStep createCollaborationStep(int order, String userInput) {
        ExecutionStep step = new ExecutionStep();
        step.setStepId("collab-" + order);
        step.setOrder(order);
        step.setAction("团队通知");
        step.setComponent("SwarmService");
        step.setParameters(Map.of("message", userInput));
        step.setExpectedOutput("消息已发送");
        step.setReasoning("用户请求涉及团队协作，使用SwarmService进行团队沟通");
        step.setStatus(ExecutionStep.Status.PENDING);
        return step;
    }

    /**
     * 创建通用对话步骤
     */
    private ExecutionStep createGeneralChatStep(int order, String userInput) {
        ExecutionStep step = new ExecutionStep();
        step.setStepId("chat-" + order);
        step.setOrder(order);
        step.setAction("智能对话");
        step.setComponent("LLM");
        step.setParameters(Map.of("input", userInput));
        step.setExpectedOutput("对话回复");
        step.setReasoning("用户进行一般性对话，使用LLM进行智能回复");
        step.setStatus(ExecutionStep.Status.PENDING);
        return step;
    }

    /**
     * 检测任务类型
     */
    private String detectTaskType(String userInput) {
        if (containsAny(userInput, "搜索", "查询", "查找")) {
            return "SEARCH";
        } else if (containsAny(userInput, "分析", "研究", "评估")) {
            return "ANALYSIS";
        } else if (containsAny(userInput, "创建", "新建", "添加")) {
            return "CREATION";
        } else if (containsAny(userInput, "团队", "协作", "通知")) {
            return "ORCHESTRATION";
        } else if (containsAny(userInput, "执行", "运行", "操作")) {
            return "EXECUTION";
        }
        return "GENERAL";
    }

    /**
     * 提取搜索查询词
     */
    private String extractSearchQuery(String input) {
        String query = input.trim();
        String[] prefixes = {"搜索", "查询", "查找", "搜"};
        for (String prefix : prefixes) {
            int index = query.indexOf(prefix);
            if (index >= 0) {
                query = query.substring(index + prefix.length()).trim();
            }
        }
        return query.isEmpty() ? input : query;
    }

    /**
     * 提取任务标题
     */
    private String extractTaskTitle(String input) {
        String title = input.trim();
        String[] prefixes = {"创建", "新建", "添加"};
        for (String prefix : prefixes) {
            int index = title.indexOf(prefix);
            if (index >= 0) {
                title = title.substring(index + prefix.length()).trim();
            }
        }
        return title.isEmpty() ? input : title;
    }

    /**
     * 计算预估执行时长
     */
    private long calculateEstimatedDuration(List<ExecutionStep> steps) {
        // 每个步骤预估30秒
        return steps.size() * 30000L;
    }

    /**
     * 检查是否包含任意关键词
     */
    private boolean containsAny(String text, String... keywords) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        String lowerText = text.toLowerCase();
        for (String keyword : keywords) {
            if (lowerText.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 清理JSON响应
     */
    private String cleanJsonResponse(String response) {
        String json = response.trim();
        if (json.startsWith("```json")) {
            json = json.substring(7);
        }
        if (json.startsWith("```")) {
            json = json.substring(3);
        }
        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }
        return json.trim();
    }

    /**
     * 生成缓存键（使用 SHA-256 避免哈希冲突）
     * 
     * @param userInput 用户输入
     * @param context 规划上下文
     * @return SHA-256 哈希的缓存键
     */
    private String generateCacheKey(String userInput, PlanContext context) {
        String key = userInput + "|";
        if (context.getAvailableTools() != null) {
            key += context.getAvailableTools().keySet().stream().sorted().collect(Collectors.joining(","));
        }
        
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            // 如果 SHA-256 不可用，回退到 hashCode（理论上不会发生）
            log.warn("SHA-256 算法不可用，使用 hashCode 作为缓存键");
            return Integer.toHexString(key.hashCode());
        }
    }

    /**
     * 获取Long类型值
     */
    private long getLongValue(Map<String, Object> map, String key, long defaultValue) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return defaultValue;
    }

    /**
     * 获取Boolean类型值
     */
    private boolean getBooleanValue(Map<String, Object> map, String key, boolean defaultValue) {
        Object value = map.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return defaultValue;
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
     * 执行计划
     */
    public static class ExecutionPlan {
        private String planId;
        private String originalInput;
        private String taskType;
        private String summary;
        private List<ExecutionStep> steps;
        private Map<String, List<String>> dependencies;
        private long estimatedDurationMs;
        private boolean requiresCollaboration;
        private Instant createdAt;

        // Getters and Setters
        public String getPlanId() { return planId; }
        public void setPlanId(String planId) { this.planId = planId; }
        public String getOriginalInput() { return originalInput; }
        public void setOriginalInput(String originalInput) { this.originalInput = originalInput; }
        public String getTaskType() { return taskType; }
        public void setTaskType(String taskType) { this.taskType = taskType; }
        public String getSummary() { return summary; }
        public void setSummary(String summary) { this.summary = summary; }
        public List<ExecutionStep> getSteps() { return steps; }
        public void setSteps(List<ExecutionStep> steps) { this.steps = steps; }
        public Map<String, List<String>> getDependencies() { return dependencies; }
        public void setDependencies(Map<String, List<String>> dependencies) { this.dependencies = dependencies; }
        public long getEstimatedDurationMs() { return estimatedDurationMs; }
        public void setEstimatedDurationMs(long estimatedDurationMs) { this.estimatedDurationMs = estimatedDurationMs; }
        public boolean isRequiresCollaboration() { return requiresCollaboration; }
        public void setRequiresCollaboration(boolean requiresCollaboration) { this.requiresCollaboration = requiresCollaboration; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    }

    /**
     * 执行步骤
     */
    public static class ExecutionStep {
        private String stepId;
        private int order;
        private String action;
        private String tool;
        private String component;
        private Map<String, Object> parameters;
        private String expectedOutput;
        private String reasoning;
        private Status status;

        public enum Status {
            PENDING,    // 待执行
            RUNNING,    // 执行中
            COMPLETED,  // 已完成
            FAILED,     // 失败
            SKIPPED     // 跳过
        }

        // Getters and Setters
        public String getStepId() { return stepId; }
        public void setStepId(String stepId) { this.stepId = stepId; }
        public int getOrder() { return order; }
        public void setOrder(int order) { this.order = order; }
        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }
        public String getTool() { return tool; }
        public void setTool(String tool) { this.tool = tool; }
        public String getComponent() { return component; }
        public void setComponent(String component) { this.component = component; }
        public Map<String, Object> getParameters() { return parameters; }
        public void setParameters(Map<String, Object> parameters) { this.parameters = parameters; }
        public String getExpectedOutput() { return expectedOutput; }
        public void setExpectedOutput(String expectedOutput) { this.expectedOutput = expectedOutput; }
        public String getReasoning() { return reasoning; }
        public void setReasoning(String reasoning) { this.reasoning = reasoning; }
        public Status getStatus() { return status; }
        public void setStatus(Status status) { this.status = status; }
    }

    /**
     * 规划上下文
     */
    public static class PlanContext {
        private Map<String, String> availableTools;
        private List<String> availableComponents;
        private String swarmId;
        private String agentId;

        public Map<String, String> getAvailableTools() { return availableTools; }
        public void setAvailableTools(Map<String, String> availableTools) { this.availableTools = availableTools; }
        public List<String> getAvailableComponents() { return availableComponents; }
        public void setAvailableComponents(List<String> availableComponents) { this.availableComponents = availableComponents; }
        public String getSwarmId() { return swarmId; }
        public void setSwarmId(String swarmId) { this.swarmId = swarmId; }
        public String getAgentId() { return agentId; }
        public void setAgentId(String agentId) { this.agentId = agentId; }
    }

    /**
     * 缓存计划
     */
    private static class CachedPlan {
        private final ExecutionPlan plan;
        private final Instant expiresAt;

        CachedPlan(ExecutionPlan plan, Duration ttl) {
            this.plan = plan;
            this.expiresAt = Instant.now().plus(ttl);
        }

        boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }

        ExecutionPlan getPlan() {
            return plan;
        }
    }
}