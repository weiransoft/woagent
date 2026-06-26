package com.weiransoft.woagent.business.skill;

import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.llm.LLMService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 技能执行器
 * 执行技能并管理执行上下文
 * 
 * 根据技能模块 PRD，SkillExecutor 负责：
 * - 执行技能步骤
 * - 管理执行上下文
 * - 处理错误和重试
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证执行上下文的线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class SkillExecutor {

    private static final Logger logger = LoggerFactory.getLogger(SkillExecutor.class);

    /**
     * 默认超时时间
     */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(5);

    /**
     * 技能注册表
     */
    private final SkillRegistry registry;

    /**
     * 工具执行器
     */
    private final ToolExecutor toolExecutor;

    /**
     * LLM 服务
     */
    private final LLMService llmService;

    /**
     * 执行统计
     */
    private final Map<String, ExecutionStats> executionStats;

    /**
     * 构造方法
     * 
     * @param registry 技能注册表
     * @param toolExecutor 工具执行器
     * @param llmService LLM 服务
     */
    public SkillExecutor(SkillRegistry registry, ToolExecutor toolExecutor, LLMService llmService) {
        this.registry = registry;
        this.toolExecutor = toolExecutor;
        this.llmService = llmService;
        this.executionStats = new ConcurrentHashMap<>();
    }

    public SkillRegistry getRegistry() {
        return registry;
    }

    /**
     * 执行技能
     * 
     * @param skillId 技能 ID
     * @param input 输入参数
     * @return 执行结果 Mono
     */
    public Mono<SkillExecutionResult> execute(String skillId, Map<String, Object> input) {
        return registry.getSkill(skillId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("技能不存在: " + skillId)))
                .flatMap(skill -> executeSkill(skill, input));
    }

    /**
     * 按名称执行技能
     * 
     * @param skillName 技能名称
     * @param input 输入参数
     * @return 执行结果 Mono
     */
    public Mono<SkillExecutionResult> executeByName(String skillName, Map<String, Object> input) {
        Mono<SkillExecutionResult> byName = registry.getSkillByName(skillName)
                .flatMap(skill -> executeSkill(skill, input));
        Mono<SkillExecutionResult> byId = registry.getSkill(skillName)
                .flatMap(skill -> executeSkill(skill, input));
        return byName.switchIfEmpty(byId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("技能不存在: " + skillName)));
    }

    /**
     * 执行技能
     */
    private Mono<SkillExecutionResult> executeSkill(Skill skill, Map<String, Object> input) {
        Instant startTime = Instant.now();
        String executionId = UUID.randomUUID().toString();

        logger.info("开始执行技能: {} ({})", skill.getName(), executionId);

        // 创建执行上下文
        SkillExecutionContext context = new SkillExecutionContext(executionId, skill, input);

        // 验证输入参数
        String validationError = validateInput(skill, input);
        if (validationError != null) {
            return Mono.just(createFailureResult(executionId, skill, validationError, startTime));
        }

        // 按顺序执行步骤
        return executeSteps(skill, context)
                .timeout(DEFAULT_TIMEOUT)
                .map(output -> createSuccessResult(executionId, skill, output, startTime))
                .onErrorResume(e -> {
                    logger.error("技能执行失败: {} - {}", skill.getName(), e.getMessage());
                    return Mono.just(createFailureResult(executionId, skill, e.getMessage(), startTime));
                })
                .doOnNext(result -> updateStats(skill.getSkillId(), result));
    }

    /**
     * 执行技能步骤
     */
    private Mono<Map<String, Object>> executeSteps(Skill skill, SkillExecutionContext context) {
        List<SkillStep> steps = skill.getSteps();
        if (steps.isEmpty()) {
            return Mono.just(context.getOutput());
        }

        // 按顺序排序
        steps.sort(Comparator.comparingInt(SkillStep::getOrder));

        // 依次执行步骤
        Mono<Map<String, Object>> result = Mono.just(context.getOutput());
        for (SkillStep step : steps) {
            result = result.flatMap(output -> executeStep(step, context));
        }

        return result;
    }

    /**
     * 执行单个步骤
     */
    private Mono<Map<String, Object>> executeStep(SkillStep step, SkillExecutionContext context) {
        logger.debug("执行步骤: {} ({})", step.getName(), step.getType().getDisplayName());

        // 检查条件
        if (step.getCondition() != null && !evaluateCondition(step.getCondition(), context)) {
            logger.debug("跳过步骤（条件不满足）: {}", step.getName());
            return Mono.just(context.getOutput());
        }

        // 根据步骤类型执行
        switch (step.getType()) {
            case TOOL_CALL:
                return executeToolCall(step, context);
            case LLM_CALL:
                return executeLlmCall(step, context);
            case CONDITION:
                return executeCondition(step, context);
            case TRANSFORM:
                return executeTransform(step, context);
            case WAIT:
                return executeWait(step, context);
            default:
                logger.warn("未实现的步骤类型: {}", step.getType());
                return Mono.just(context.getOutput());
        }
    }

    /**
     * 工具调用白名单（基础系统工具，不受 SkillRegistry 限制）
     * 这些是内置的基础工具，不需要注册为技能即可使用
     */
    private static final Set<String> BASE_SYSTEM_TOOLS = Set.of(
        "file_operation",
        "database_query",
        "system_command",
        "http_request",
        "web_search"
    );

    /**
     * 执行工具调用
     * 增加白名单安全验证：只允许调用已注册的技能或基础系统工具
     */
    private Mono<Map<String, Object>> executeToolCall(SkillStep step, SkillExecutionContext context) {
        String toolName = step.getAction();

        // 白名单安全检查：验证工具名称是否在许可列表中
        if (!isToolWhitelisted(toolName)) {
            String errorMsg = String.format("安全拦截：工具 '%s' 不在白名单中，拒绝执行", toolName);
            logger.error("【安全告警】{} - 执行ID: {}, 技能: {}",
                errorMsg, context.getExecutionId(), context.getSkill().getName());
            context.setOutput("toolError", errorMsg);
            return Mono.just(context.getOutput());
        }

        Map<String, Object> parameters = step.getActionParams();

        // 解析参数，替换上下文中的变量
        Map<String, Object> resolvedParams = resolveParameters(parameters, context);
        // 对解析后的参数进行白名单安全验证
        sanitizeResolvedParameters(resolvedParams);

        logger.debug("调用工具: {}, 参数: {}", toolName, resolvedParams);

        return toolExecutor.execute(toolName, resolvedParams)
                .map(toolResult -> {
                    if (toolResult.isSuccess()) {
                        context.setOutput("toolResult", toolResult.getOutput());
                        context.setOutput(toolName + "_result", toolResult.getOutput());
                        logger.debug("工具调用成功: {}, 结果: {}", toolName, toolResult.getOutput());
                    } else {
                        context.setOutput("toolError", toolResult.getError());
                        context.setOutput(toolName + "_error", toolResult.getError());
                        logger.warn("工具调用失败: {}, 错误: {}", toolName, toolResult.getError());
                    }
                    return context.getOutput();
                })
                .onErrorResume(e -> {
                    logger.error("工具执行异常: {} - {}", toolName, e.getMessage());
                    context.setOutput("toolError", e.getMessage());
                    context.setOutput(toolName + "_error", e.getMessage());
                    return Mono.just(context.getOutput());
                });
    }

    /**
     * 检查工具名称是否在白名单中
     * 白名单来源：
     * 1. SkillRegistry 中已注册的技能名称
     * 2. 内置基础系统工具（BASE_SYSTEM_TOOLS）
     *
     * @param toolName 要验证的工具名称
     * @return 如果在白名单中返回 true，否则返回 false
     */
    private boolean isToolWhitelisted(String toolName) {
        if (toolName == null || toolName.trim().isEmpty()) {
            return false;
        }

        // 检查是否在基础系统工具白名单中
        if (BASE_SYSTEM_TOOLS.contains(toolName)) {
            return true;
        }

        // 检查是否在 SkillRegistry 中已注册
        if (registry != null && registry.isSkillRegistered(toolName)) {
            return true;
        }

        return false;
    }

    /**
     * 对解析后的参数进行白名单安全验证
     * 检查参数值中是否包含未授权的工具名称引用
     *
     * @param resolvedParams 解析后的参数映射
     */
    private void sanitizeResolvedParameters(Map<String, Object> resolvedParams) {
        if (resolvedParams == null || resolvedParams.isEmpty()) {
            return;
        }

        for (Map.Entry<String, Object> entry : resolvedParams.entrySet()) {
            if (entry.getValue() instanceof String) {
                String safeValue = sanitizeVariableValue((String) entry.getValue());
                entry.setValue(safeValue);
            }
        }
    }

    /**
     * 执行 LLM 调用
     */
    private Mono<Map<String, Object>> executeLlmCall(SkillStep step, SkillExecutionContext context) {
        String prompt = step.getAction();
        
        // 解析提示词，替换上下文中的变量
        String resolvedPrompt = resolvePrompt(prompt, context);
        
        logger.debug("调用 LLM, 提示词长度: {}", resolvedPrompt.length());
        
        return llmService.chat(resolvedPrompt)
                .map(llmResponse -> {
                    // 假设 LLMResponse 是一个简单的对象，直接使用其内容
                    context.setOutput("llmResult", llmResponse);
                    context.setOutput("llm_full_response", llmResponse);
                    logger.debug("LLM 调用成功");
                    return context.getOutput();
                })
                .onErrorResume(e -> {
                    logger.error("LLM 执行异常: {}", e.getMessage());
                    context.setOutput("llmError", e.getMessage());
                    return Mono.just(context.getOutput());
                });
    }

    /**
     * 解析参数，替换上下文中的变量
     */
    private Map<String, Object> resolveParameters(Map<String, Object> parameters, SkillExecutionContext context) {
        Map<String, Object> resolved = new HashMap<>();
        
        if (parameters == null) {
            return resolved;
        }
        
        for (Map.Entry<String, Object> entry : parameters.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            
            if (value instanceof String) {
                resolved.put(key, resolvePrompt((String) value, context));
            } else {
                resolved.put(key, value);
            }
        }
        
        return resolved;
    }

    /**
     * 解析提示词，替换上下文中的变量
     * 
     * 安全措施：
     * 1. 对用户输入进行转义，防止提示词注入攻击
     * 2. 限制变量值的最大长度，防止 DoS 攻击
     * 3. 移除或转义特殊字符
     */
    private String resolvePrompt(String prompt, SkillExecutionContext context) {
        if (prompt == null || prompt.isEmpty()) {
            return prompt;
        }
        
        String resolved = prompt;
        
        // 替换输入变量
        for (Map.Entry<String, Object> entry : context.getInput().entrySet()) {
            String placeholder = "${input." + entry.getKey() + "}";
            if (resolved.contains(placeholder)) {
                String safeValue = sanitizeVariableValue(String.valueOf(entry.getValue()));
                resolved = resolved.replace(placeholder, safeValue);
            }
        }
        
        // 替换输出变量
        for (Map.Entry<String, Object> entry : context.getOutput().entrySet()) {
            String placeholder = "${output." + entry.getKey() + "}";
            if (resolved.contains(placeholder)) {
                String safeValue = sanitizeVariableValue(String.valueOf(entry.getValue()));
                resolved = resolved.replace(placeholder, safeValue);
            }
        }
        
        return resolved;
    }

    /**
     * 清理变量值，防止提示词注入攻击
     * 增加白名单验证：检查变量值中是否包含未授权的工具名称引用
     *
     * @param value 原始变量值
     * @return 清理后的安全值
     */
    private String sanitizeVariableValue(String value) {
        if (value == null) {
            return "";
        }

        // 限制最大长度，防止 DoS 攻击
        int maxLength = 10000;
        if (value.length() > maxLength) {
            value = value.substring(0, maxLength) + "... [内容已截断]";
        }

        // 白名单验证：检查变量值中是否包含尝试引用未授权工具的标记
        // 例如：${tool:malicious_tool} 这样的引用需要被拦截
        value = validateToolReferences(value);

        // 转义可能导致提示词注入的特殊字符和标记
        String[] dangerousPatterns = {
            "\\$\\{",           // ${ 变量引用
            "<%",               // JSP/EL 表达式
            "\\$\\(",           // $( 命令替换
            "`",                // 反引号命令替换
            "\\|",              // 管道符
            ";",                // 命令分隔符
            "&&",               // 逻辑与
            "\\|\\|",           // 逻辑或
        };

        String sanitized = value;
        for (String pattern : dangerousPatterns) {
            sanitized = sanitized.replaceAll(pattern, "[BLOCKED]");
        }

        // 移除可能用于越狱的特殊标记
        String[] jailbreakMarkers = {
            "ignore previous instructions",
            "disregard",
            "system prompt",
            "developer mode",
            "DAN",
            "jailbreak"
        };

        String lowerCase = sanitized.toLowerCase();
        for (String marker : jailbreakMarkers) {
            if (lowerCase.contains(marker)) {
                // 如果检测到越狱尝试，返回警告信息
                logger.warn("检测到潜在的提示词注入尝试，内容包含: {}", marker);
                return "[安全警告：输入包含可疑内容]";
            }
        }

        return sanitized;
    }

    /**
     * 白名单验证：检查变量值中是否包含未授权的工具名称引用
     * 如果检测到引用不在白名单中的工具，将其替换为安全占位符
     *
     * @param value 原始变量值
     * @return 清理后的安全值
     */
    private String validateToolReferences(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }

        // 使用正则匹配常见的工具引用模式
        // 模式1: ${tool:toolName} 或 ${{tool:toolName}}
        // 模式2: [TOOL_CALL:toolName:args]
        java.util.regex.Pattern toolRefPattern = java.util.regex.Pattern.compile(
            "(?:\\$\\{tool:([a-zA-Z_][a-zA-Z0-9_]*)\\}|\\[TOOL_CALL:([a-zA-Z_][a-zA-Z0-9_]*):[^\\]]*\\])"
        );

        java.util.regex.Matcher matcher = toolRefPattern.matcher(value);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            // 提取工具名称（可能在 group1 或 group2）
            String referencedTool = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);

            if (referencedTool != null && !isToolWhitelisted(referencedTool)) {
                // 不在白名单中，替换为安全拦截标记
                logger.warn("【安全告警】变量值中包含未授权的工具引用: {}, 已拦截", referencedTool);
                matcher.appendReplacement(sb, "[SECURITY_BLOCKED:" + referencedTool + "]");
            } else {
                // 在白名单中，保留原始引用
                matcher.appendReplacement(sb, matcher.group(0));
            }
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    /**
     * 执行条件判断
     */
    private Mono<Map<String, Object>> executeCondition(SkillStep step, SkillExecutionContext context) {
        boolean result = evaluateCondition(step.getCondition(), context);
        context.setOutput("conditionResult", result);
        return Mono.just(context.getOutput());
    }

    /**
     * 执行数据转换
     */
    private Mono<Map<String, Object>> executeTransform(SkillStep step, SkillExecutionContext context) {
        String transformType = step.getAction();
        Map<String, Object> parameters = step.getActionParams();
        
        logger.debug("执行数据转换: {}", transformType);
        
        try {
            switch (transformType.toLowerCase()) {
                case "uppercase":
                    executeUppercaseTransform(parameters, context);
                    break;
                case "lowercase":
                    executeLowercaseTransform(parameters, context);
                    break;
                case "trim":
                    executeTrimTransform(parameters, context);
                    break;
                case "parse_json":
                    executeParseJsonTransform(parameters, context);
                    break;
                case "format_json":
                    executeFormatJsonTransform(parameters, context);
                    break;
                case "extract":
                    executeExtractTransform(parameters, context);
                    break;
                default:
                    logger.warn("未知的数据转换类型: {}", transformType);
                    break;
            }
        } catch (Exception e) {
            logger.error("数据转换执行异常: {}", e.getMessage());
            context.setOutput("transformError", e.getMessage());
        }
        
        return Mono.just(context.getOutput());
    }

    /**
     * 执行大写转换
     */
    private void executeUppercaseTransform(Map<String, Object> parameters, SkillExecutionContext context) {
        String inputKey = (String) parameters.get("input");
        String outputKey = (String) parameters.getOrDefault("output", "transformed");
        
        if (inputKey != null && context.getOutput().containsKey(inputKey)) {
            Object inputValue = context.getOutput().get(inputKey);
            if (inputValue instanceof String) {
                context.setOutput(outputKey, ((String) inputValue).toUpperCase());
                logger.debug("执行大写转换: {} -> {}", inputValue, context.getOutput().get(outputKey));
            }
        }
    }

    /**
     * 执行小写转换
     */
    private void executeLowercaseTransform(Map<String, Object> parameters, SkillExecutionContext context) {
        String inputKey = (String) parameters.get("input");
        String outputKey = (String) parameters.getOrDefault("output", "transformed");
        
        if (inputKey != null && context.getOutput().containsKey(inputKey)) {
            Object inputValue = context.getOutput().get(inputKey);
            if (inputValue instanceof String) {
                context.setOutput(outputKey, ((String) inputValue).toLowerCase());
                logger.debug("执行小写转换: {} -> {}", inputValue, context.getOutput().get(outputKey));
            }
        }
    }

    /**
     * 执行 trim 转换
     */
    private void executeTrimTransform(Map<String, Object> parameters, SkillExecutionContext context) {
        String inputKey = (String) parameters.get("input");
        String outputKey = (String) parameters.getOrDefault("output", "transformed");
        
        if (inputKey != null && context.getOutput().containsKey(inputKey)) {
            Object inputValue = context.getOutput().get(inputKey);
            if (inputValue instanceof String) {
                context.setOutput(outputKey, ((String) inputValue).trim());
                logger.debug("执行 trim 转换: '{}' -> '{}'", inputValue, context.getOutput().get(outputKey));
            }
        }
    }

    /**
     * 执行 JSON 解析转换
     */
    private void executeParseJsonTransform(Map<String, Object> parameters, SkillExecutionContext context) {
        String inputKey = (String) parameters.get("input");
        String outputKey = (String) parameters.getOrDefault("output", "parsedJson");
        
        if (inputKey != null && context.getOutput().containsKey(inputKey)) {
            Object inputValue = context.getOutput().get(inputKey);
            if (inputValue instanceof String) {
                try {
                    com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                    Object parsed = mapper.readValue((String) inputValue, Object.class);
                    context.setOutput(outputKey, parsed);
                    logger.debug("执行 JSON 解析转换成功");
                } catch (Exception e) {
                    logger.error("JSON 解析失败: {}", e.getMessage());
                    context.setOutput("transformError", "JSON 解析失败: " + e.getMessage());
                }
            }
        }
    }

    /**
     * 执行 JSON 格式化转换
     */
    private void executeFormatJsonTransform(Map<String, Object> parameters, SkillExecutionContext context) {
        String inputKey = (String) parameters.get("input");
        String outputKey = (String) parameters.getOrDefault("output", "formattedJson");
        
        if (inputKey != null && context.getOutput().containsKey(inputKey)) {
            Object inputValue = context.getOutput().get(inputKey);
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                String formatted = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(inputValue);
                context.setOutput(outputKey, formatted);
                logger.debug("执行 JSON 格式化转换成功");
            } catch (Exception e) {
                logger.error("JSON 格式化失败: {}", e.getMessage());
                context.setOutput("transformError", "JSON 格式化失败: " + e.getMessage());
            }
        }
    }

    /**
     * 执行提取转换
     */
    private void executeExtractTransform(Map<String, Object> parameters, SkillExecutionContext context) {
        String inputKey = (String) parameters.get("input");
        String outputKey = (String) parameters.getOrDefault("output", "extracted");
        String pattern = (String) parameters.get("pattern");
        
        if (inputKey != null && pattern != null && context.getOutput().containsKey(inputKey)) {
            Object inputValue = context.getOutput().get(inputKey);
            if (inputValue instanceof String) {
                try {
                    java.util.regex.Pattern regex = java.util.regex.Pattern.compile(pattern);
                    java.util.regex.Matcher matcher = regex.matcher((String) inputValue);
                    if (matcher.find()) {
                        String extracted = matcher.group(0);
                        context.setOutput(outputKey, extracted);
                        logger.debug("执行提取转换成功: {}", extracted);
                    }
                } catch (Exception e) {
                    logger.error("提取转换失败: {}", e.getMessage());
                    context.setOutput("transformError", "提取转换失败: " + e.getMessage());
                }
            }
        }
    }

    /**
     * 执行等待
     */
    private Mono<Map<String, Object>> executeWait(SkillStep step, SkillExecutionContext context) {
        Duration timeout = step.getTimeout() != null ? step.getTimeout() : Duration.ofSeconds(1);
        logger.debug("等待: {}", timeout);
        return Mono.delay(timeout).then(Mono.just(context.getOutput()));
    }

    /**
     * 评估条件
     */
    private boolean evaluateCondition(String condition, SkillExecutionContext context) {
        // 简单条件评估实现
        // 实际实现应该支持更复杂的表达式
        if (condition == null || condition.isEmpty()) {
            return true;
        }

        // 检查变量是否存在
        if (condition.startsWith("exists:")) {
            String varName = condition.substring(7);
            return context.getInput().containsKey(varName) || context.getOutput().containsKey(varName);
        }

        // 检查布尔值
        Object value = context.getInput().get(condition);
        if (value == null) {
            value = context.getOutput().get(condition);
        }
        if (value instanceof Boolean) {
            return (Boolean) value;
        }

        return true;
    }

    /**
     * 验证输入参数
     */
    private String validateInput(Skill skill, Map<String, Object> input) {
        if (input == null) {
            input = new HashMap<>();
        }

        for (SkillParameter param : skill.getInputParameters()) {
            if (param.isRequired() && !input.containsKey(param.getName())) {
                return "缺少必需参数: " + param.getName();
            }
        }

        return null;
    }

    /**
     * 创建成功结果
     */
    private SkillExecutionResult createSuccessResult(String executionId, Skill skill, 
                                                      Map<String, Object> output, Instant startTime) {
        SkillExecutionResult result = new SkillExecutionResult();
        result.setExecutionId(executionId);
        result.setSkillId(skill.getSkillId());
        result.setSkillName(skill.getName());
        result.setSuccess(true);
        result.setOutput(output);
        result.setStartTime(startTime);
        result.setEndTime(Instant.now());
        result.setDurationMs(java.time.Duration.between(startTime, Instant.now()).toMillis());
        return result;
    }

    /**
     * 创建失败结果
     */
    private SkillExecutionResult createFailureResult(String executionId, Skill skill, 
                                                      String error, Instant startTime) {
        SkillExecutionResult result = new SkillExecutionResult();
        result.setExecutionId(executionId);
        result.setSkillId(skill.getSkillId());
        result.setSkillName(skill.getName());
        result.setSuccess(false);
        result.setError(error);
        result.setStartTime(startTime);
        result.setEndTime(Instant.now());
        result.setDurationMs(java.time.Duration.between(startTime, Instant.now()).toMillis());
        return result;
    }

    /**
     * 更新执行统计
     */
    private void updateStats(String skillId, SkillExecutionResult result) {
        executionStats.compute(skillId, (k, stats) -> {
            if (stats == null) {
                stats = new ExecutionStats();
            }
            stats.recordExecution(result.isSuccess(), result.getDurationMs());
            return stats;
        });
    }

    /**
     * 获取执行统计
     * 
     * @param skillId 技能 ID
     * @return 执行统计
     */
    /**
     * 获取技能执行统计信息
     * 如果统计不存在，返回空的统计对象而非 null，避免 NPE
     * @param skillId 技能ID
     * @return 非空统计对象（可能初始化为0值）
     */
    public ExecutionStats getStats(String skillId) {
        ExecutionStats stats = executionStats.get(skillId);
        return stats != null ? stats : new ExecutionStats();
    }

    /**
     * 执行统计类
     */
    public static class ExecutionStats {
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

        public long getTotalExecutions() { return totalExecutions; }
        public long getSuccessCount() { return successCount; }
        public long getFailureCount() { return failureCount; }
        public long getTotalDurationMs() { return totalDurationMs; }
        public double getSuccessRate() {
            return totalExecutions > 0 ? (double) successCount / totalExecutions : 0;
        }
        public double getAverageDurationMs() {
            return totalExecutions > 0 ? (double) totalDurationMs / totalExecutions : 0;
        }
    }
}
