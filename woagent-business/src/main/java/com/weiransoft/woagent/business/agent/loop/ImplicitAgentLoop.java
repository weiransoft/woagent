package com.weiransoft.woagent.business.agent.loop;

import com.weiransoft.woagent.core.agent.loop.AgentLoopMetrics;
import com.weiransoft.woagent.core.agent.loop.MessageHistoryManager;
import com.weiransoft.woagent.core.agent.loop.adapter.SpringAIToolAdapter;
import com.weiransoft.woagent.core.agent.loop.config.AgentLoopProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;

/**
 * 隐式状态Agent Loop引擎
 *
 * 核心职责：实现基于MessageHistory的隐式状态Agent Loop
 *
 * 设计原则：
 * 1. MessageHistory作为唯一可信状态
 * 2. 使用Spring AI原生API
 * 3. Runtime仅推进对话状态，不解析Thought/Action字符串
 * 4. 兼容遗留格式的工具调用
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class ImplicitAgentLoop {

    private static final Logger log = LoggerFactory.getLogger(ImplicitAgentLoop.class);

    /**
     * 工具调用正则表达式（兼容旧格式）
     * 格式：[TOOL_CALL:toolName:arguments]
     */
    private static final Pattern TOOL_CALL_PATTERN = Pattern.compile(
            "\\[TOOL_CALL:([a-zA-Z_][a-zA-Z0-9_]*):([^\\]]+)\\]",
            Pattern.MULTILINE
    );

    /**
     * 结构化JSON工具调用解析器
     * 格式：{"tool_calls": [{"name": "xxx", "arguments": {...}}]}
     */
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    /**
     * JSON中工具调用列表的键名
     */
    private static final String TOOL_CALLS_KEY = "tool_calls";

    /**
     * 默认系统提示词
     */
    private static final String DEFAULT_SYSTEM_PROMPT = """
        你是一个专业的AI助手，能够通过工具调用与系统交互来完成任务。

        工作原则：
        - 当需要完成特定任务时，选择合适的工具进行调用
        - 工具调用后，根据返回结果决定下一步行动
        - 当任务完成时，提供清晰、专业的回答

        循环控制：
        - 通过工具调用处理复杂任务
        - 当获得足够信息或任务完成时，给出最终答案
        - 系统设置了最大迭代次数作为安全保护
        """;

    /**
     * ChatModel
     */
    private final ChatModel chatModel;

    /**
     * 消息历史管理器
     */
    private final MessageHistoryManager messageHistoryManager;

    /**
     * Spring AI Tool适配器
     */
    private final SpringAIToolAdapter toolAdapter;

    /**
     * Agent Loop监控指标
     */
    private final AgentLoopMetrics metrics;

    /**
     * 最大迭代次数（安全边界）
     */
    private final int maxIterations;

    /**
     * 工具调用超时时间
     */
    private final Duration toolTimeout;

    /**
     * 系统提示词
     */
    private final String systemPrompt;

    /**
     * 是否启用压缩
     */
    private final boolean enableCompression;

    /**
     * 压缩阈值
     */
    private final int compressionThreshold;

    /**
     * 构造函数
     */
    @Autowired
    public ImplicitAgentLoop(
            ChatModel chatModel,
            MessageHistoryManager messageHistoryManager,
            SpringAIToolAdapter toolAdapter,
            AgentLoopProperties properties,
            @Autowired(required = false) AgentLoopMetrics metrics) {
        this.chatModel = chatModel;
        this.messageHistoryManager = messageHistoryManager;
        this.toolAdapter = toolAdapter;
        this.metrics = metrics;
        this.maxIterations = properties.getMaxIterations() > 0 ? properties.getMaxIterations() : 50;
        this.toolTimeout = Duration.ofSeconds(properties.getToolTimeoutSeconds());
        this.enableCompression = properties.isEnableCompression();
        this.compressionThreshold = properties.getCompressionThreshold();
        this.systemPrompt = DEFAULT_SYSTEM_PROMPT;

        log.info("ImplicitAgentLoop初始化完成: maxIterations={}, toolTimeout={}, enableCompression={}, metricsEnabled={}",
                maxIterations, toolTimeout, enableCompression, metrics != null);
    }

    /**
     * 执行Agent Loop
     *
     * @param userInput 用户输入
     * @return 最终响应
     */
    public Mono<String> execute(String userInput) {
        return execute(userInput, null);
    }

    /**
     * 执行Agent Loop（带系统提示词）
     *
     * @param userInput 用户输入
     * @param customSystemPrompt 自定义系统提示词（可选）
     * @return 最终响应
     */
    public Mono<String> execute(String userInput, String customSystemPrompt) {
        log.info("=== 开始执行Agent Loop ===");
        log.info("用户输入: {}", truncate(userInput, 100));

        messageHistoryManager.clear();
        messageHistoryManager.setSessionId(UUID.randomUUID().toString());

        if (customSystemPrompt != null && !customSystemPrompt.isEmpty()) {
            messageHistoryManager.addSystemMessage(customSystemPrompt);
        } else {
            messageHistoryManager.addSystemMessage(systemPrompt);
        }

        messageHistoryManager.addUserMessage(userInput);

        if (metrics != null) {
            metrics.incrementActiveLoops();
        }

        Instant startTime = Instant.now();

        return invokeLoop(0)
                .doOnSuccess(result -> {
                    long duration = Duration.between(startTime, Instant.now()).toMillis();
                    log.info("=== Agent Loop执行完成 ===, 耗时={}ms", duration);
                    if (metrics != null) {
                        metrics.recordSuccess();
                        metrics.recordLoopDuration(duration);
                        metrics.decrementActiveLoops();
                    }
                })
                .doOnError(error -> {
                    long duration = Duration.between(startTime, Instant.now()).toMillis();
                    log.error("=== Agent Loop执行异常 ===, 耗时={}ms, error={}", duration, error.getMessage());
                    if (metrics != null) {
                        metrics.recordFailure(error.getMessage());
                        metrics.recordLoopDuration(duration);
                        metrics.decrementActiveLoops();
                    }
                });
    }

    /**
     * 恢复执行（从指定消息历史恢复）
     *
     * @param userInput 用户输入
     * @param sessionId 会话ID
     * @return 最终响应
     */
    public Mono<String> resume(String userInput, String sessionId) {
        log.info("=== 恢复Agent Loop ===");
        log.info("sessionId={}, userInput={}", sessionId, truncate(userInput, 100));

        messageHistoryManager.setSessionId(sessionId);
        messageHistoryManager.addUserMessage(userInput);

        return invokeLoop(0);
    }

    /**
     * 执行Loop迭代
     *
     * @param iteration 当前迭代次数
     * @return 最终响应
     */
    private Mono<String> invokeLoop(int iteration) {
        if (iteration >= maxIterations) {
            log.warn("达到最大迭代次数限制: maxIterations={}", maxIterations);
            return Mono.just("达到最大迭代次数限制，请简化请求或分步骤执行。");
        }

        Prompt prompt = buildPrompt();

        return callLLM(prompt)
                .flatMap(response -> {
                    String content = response.getResult().getOutput().getContent();

                    List<ToolCallResult> toolCalls = extractToolCalls(content);

                    if (toolCalls == null || toolCalls.isEmpty()) {
                        log.info("Agent Loop完成（无工具调用）: iteration={}, content长度={}",
                                iteration, content != null ? content.length() : 0);
                        return Mono.just(content != null ? content : "任务完成");
                    }

                    log.info("执行工具调用: count={}, iteration={}", toolCalls.size(), iteration);
                    return executeToolCalls(toolCalls)
                            .flatMap(results -> {
                                for (String result : results) {
                                    messageHistoryManager.addAssistantMessage(result);
                                }

                                if (enableCompression && messageHistoryManager.size() > compressionThreshold) {
                                    return compressHistory()
                                            .then(invokeLoop(iteration + 1));
                                }

                                return invokeLoop(iteration + 1);
                            });
                })
                .onErrorResume(error -> {
                    log.error("LLM调用异常: iteration={}, error={}", iteration, error.getMessage(), error);
                    return Mono.just("处理请求时发生错误: " + error.getMessage());
                });
    }

    /**
     * 构建Prompt
     */
    private Prompt buildPrompt() {
        List<Message> messages = messageHistoryManager.getMessages();
        return new Prompt(messages);
    }

    /**
     * 调用LLM
     */
    private Mono<ChatResponse> callLLM(Prompt prompt) {
        return Mono.fromCallable(() -> chatModel.call(prompt))
                .timeout(toolTimeout);
    }

    /**
     * 提取工具调用
     * 优先使用结构化JSON解析，失败时回退到正则表达式（兼容旧格式）
     *
     * JSON格式：{"tool_calls": [{"name": "xxx", "arguments": {...}}]}
     * 正则格式：[TOOL_CALL:toolName:arguments]
     *
     * @param content LLM 返回的文本内容
     * @return 提取到的工具调用列表，如果没有找到则返回空列表
     */
    private List<ToolCallResult> extractToolCalls(String content) {
        if (content == null) {
            return List.of();
        }

        // 第一阶段：尝试结构化JSON解析
        List<ToolCallResult> jsonCalls = extractToolCallsFromJson(content);
        if (!jsonCalls.isEmpty()) {
            log.debug("通过JSON解析提取到 {} 个工具调用", jsonCalls.size());
            return jsonCalls;
        }

        // 第二阶段：回退到正则表达式解析（兼容旧格式）
        List<ToolCallResult> regexCalls = extractToolCallsFromRegex(content);
        if (!regexCalls.isEmpty()) {
            log.debug("通过正则表达式提取到 {} 个工具调用（旧格式兼容）", regexCalls.size());
        }
        return regexCalls;
    }

    /**
     * 使用结构化JSON从内容中提取工具调用
     * JSON格式期望如下：
     * <pre>
     * {
     *   "tool_calls": [
     *     {"name": "tool_name", "arguments": {"key": "value"}},
     *     {"name": "another_tool", "arguments": {...}}
     *   ]
     * }
     * </pre>
     *
     * @param content LLM 返回的文本内容
     * @return 解析出的工具调用列表，如果格式不匹配返回空列表
     */
    @SuppressWarnings("unchecked")
    private List<ToolCallResult> extractToolCallsFromJson(String content) {
        List<ToolCallResult> calls = new ArrayList<>();

        try {
            // 尝试从内容中提取 JSON 对象
            // LLM 可能将 JSON 包裹在 Markdown 代码块中，先提取 JSON
            String jsonContent = extractJsonBlock(content);
            if (jsonContent == null || jsonContent.isEmpty()) {
                return calls;
            }

            // 解析外层的 JSON 对象
            Map<String, Object> rootObj = JSON_MAPPER.readValue(jsonContent,
                new TypeReference<Map<String, Object>>() {});

            // 检查是否包含 tool_calls 键
            Object toolCallsObj = rootObj.get(TOOL_CALLS_KEY);
            if (toolCallsObj == null) {
                return calls;
            }

            // 解析工具调用数组
            List<Map<String, Object>> toolCallList;
            if (toolCallsObj instanceof List) {
                toolCallList = (List<Map<String, Object>>) toolCallsObj;
            } else {
                // 不是数组格式，跳过
                return calls;
            }

            // 遍历每个工具调用
            for (Map<String, Object> toolCall : toolCallList) {
                Object nameObj = toolCall.get("name");
                Object argsObj = toolCall.get("arguments");

                if (nameObj == null) {
                    continue;
                }

                String toolName = nameObj.toString();
                String arguments;

                // 将 arguments 序列化为字符串格式
                if (argsObj == null) {
                    arguments = "";
                } else if (argsObj instanceof String) {
                    arguments = (String) argsObj;
                } else {
                    // 将 Map 或其他复杂对象序列化为 JSON 字符串
                    arguments = JSON_MAPPER.writeValueAsString(argsObj);
                }

                calls.add(new ToolCallResult(toolName, arguments));
            }

        } catch (Exception e) {
            // JSON 解析失败是预期行为（内容可能不是 JSON 格式）
            log.debug("JSON 工具调用解析失败（将尝试正则表达式回退）: {}", e.getMessage());
        }

        return calls;
    }

    /**
     * 从内容中提取 JSON 块
     * 处理 LLM 将 JSON 包裹在 Markdown 代码块中的情况
     * <pre>
     * ```json
     * {"tool_calls": [...]}
     * ```
     * </pre>
     *
     * @param content 原始内容
     * @return 提取出的 JSON 字符串，如果无法提取则返回 null
     */
    private String extractJsonBlock(String content) {
        if (content == null || content.isEmpty()) {
            return null;
        }

        String trimmed = content.trim();

        // 处理带 Markdown 代码块标记的 JSON
        // 匹配 ```json ... ``` 或 ```JSON ... ```
        Pattern markdownJsonPattern = Pattern.compile(
            "```(?:json|JSON)?\\s*\\n?([\\s\\S]*?)\\n?```",
            Pattern.MULTILINE
        );
        Matcher matcher = markdownJsonPattern.matcher(trimmed);
        if (matcher.find()) {
            String extracted = matcher.group(1).trim();
            if (extracted.startsWith("{")) {
                return extracted;
            }
        }

        // 直接查找最外层的大括号
        int firstBrace = trimmed.indexOf('{');
        int lastBrace = trimmed.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1);
        }

        return null;
    }

    /**
     * 使用正则表达式从内容中提取工具调用（旧格式兼容）
     * 格式：[TOOL_CALL:toolName:arguments]
     *
     * @param content LLM 返回的文本内容
     * @return 解析出的工具调用列表
     */
    private List<ToolCallResult> extractToolCallsFromRegex(String content) {
        List<ToolCallResult> calls = new ArrayList<>();

        if (content == null) {
            return calls;
        }

        Matcher matcher = TOOL_CALL_PATTERN.matcher(content);
        while (matcher.find()) {
            String toolName = matcher.group(1);
            String args = matcher.group(2);
            calls.add(new ToolCallResult(toolName, args.trim()));
        }

        return calls;
    }

    /**
     * 执行工具调用
     */
    private Mono<List<String>> executeToolCalls(List<ToolCallResult> toolCalls) {
        List<Mono<String>> resultMonos = new ArrayList<>();

        for (ToolCallResult call : toolCalls) {
            String toolName = call.toolName;
            Map<String, Object> parameters = parseArguments(call.arguments());

            log.debug("执行工具: toolName={}, arguments={}", toolName, parameters);

            if (metrics != null) {
                metrics.recordToolCall(toolName);
            }

            final String tn = toolName;
            resultMonos.add(Mono.fromCallable(() -> {
                long startTime = System.currentTimeMillis();
                String result = toolAdapter.executeTool(tn, parameters);
                long duration = System.currentTimeMillis() - startTime;
                if (metrics != null) {
                    metrics.recordToolCallDuration(duration);
                }
                return String.format("[Tool: %s] %s", tn, result);
            }).timeout(toolTimeout));
        }

        return Mono.zip(resultMonos, results -> {
            List<String> list = new ArrayList<>();
            for (Object obj : results) {
                if (obj instanceof String) {
                    list.add((String) obj);
                }
            }
            return list;
        });
    }

    /**
     * 解析函数参数
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseArguments(String arguments) {
        Map<String, Object> params = new HashMap<>();

        if (arguments == null || arguments.isEmpty()) {
            return params;
        }

        arguments = arguments.trim();

        if (arguments.startsWith("{") && arguments.endsWith("}")) {
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                params = mapper.readValue(arguments, Map.class);
            } catch (Exception e) {
                log.warn("解析参数失败: {}", e.getMessage());
                params.put("input", arguments);
            }
        } else {
            params.put("input", arguments);
        }

        return params;
    }

    /**
     * 压缩历史
     */
    private Mono<Void> compressHistory() {
        log.info("压缩消息历史: 当前大小={}", messageHistoryManager.size());

        String summaryPrompt = "请简要总结之前的对话要点，保留关键信息用于后续对话。";

        return Mono.fromCallable(() -> {
            String summary = messageHistoryManager.compress(summaryPrompt);
            log.info("历史压缩完成: summary长度={}", summary.length());
            return summary;
        }).then();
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
     * 获取当前会话ID
     */
    public String getCurrentSessionId() {
        return messageHistoryManager.getSessionId();
    }

    /**
     * 获取消息历史
     */
    public List<Message> getMessageHistory() {
        return messageHistoryManager.getMessages();
    }

    /**
     * 工具调用结果
     */
    private record ToolCallResult(String toolName, String arguments) {}
}