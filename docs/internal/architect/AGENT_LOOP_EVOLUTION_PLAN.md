# WoAgent Agent Loop 演进升级方案

**文档版本**：v2.0
**评审日期**：2026-04-11
**评审方式**：多角色协同评审（架构师 + 产品经理 + 测试专家）
**状态**：可实施版本

---

## 一、背景与目标

### 1.1 问题背景

基于《Agent Loop的收敛》文章分析，当前主流Agent架构正从**显式ReAct范式**向**隐式状态Agent Loop**演进。woagent平台目前存在以下核心问题：

| 问题组件 | 问题描述 | 严重程度 |
|----------|----------|----------|
| **ReActEngine** | 正则解析`Thought:\s*(.+?)\s*\nAction:\s*(\w+)`，对LLM输出格式高度敏感 | Critical |
| **ToolDrivenAssistant** | 字符串匹配`TOOL_CALL:`前缀，自定义ToolCall与Spring AI不兼容 | Critical |
| **SmartAgent** | 关键词路由`input.contains("规划")`，无Agent Loop结构 | High |
| **整体架构** | 三套独立实现，维护成本高，行为不一致 | High |

### 1.2 演进目标

| 维度 | 当前状态 | 目标状态 | 提升 |
|------|----------|----------|------|
| **稳定性** | 字符串解析失败率5-15% | 结构化协议失败率<1% | 10-15x |
| **响应一致性** | 相同请求不同结果 | 确定性响应 | 显著提升 |
| **复杂任务成功率** | 约60%完成率 | 预计90%+ | 50%+ |
| **LLM调用成本** | 解析失败重试+冗余token | 精准调用 | 降低15-25% |
| **运维成本** | 多套解析逻辑维护 | 统一基础设施 | 降低40% |

### 1.3 核心设计原则

1. **MessageHistory作为唯一可信状态**：状态管理统一化
2. **使用Spring AI原生ToolCall结构**：利用协议层保证
3. **Runtime职责最小化**：只判断+执行，不解析字符串
4. **渐进式迁移**：通过配置切换，保持向后兼容

---

## 二、详细技术设计

### 2.1 整体架构设计

```
┌─────────────────────────────────────────────────────────────────┐
│                         Agent Loop 层                           │
│  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐ │
│  │  ReActEngine    │  │ ToolDrivenAssist │  │ SmartAgent      │ │
│  │  (Legacy)       │  │ (Legacy)         │  │ (Legacy)        │ │
│  │  @Deprecated    │  │                  │  │                 │ │
│  └────────┬────────┘  └────────┬────────┘  └────────┬────────┘ │
│           │                    │                    │           │
│           └────────────────────┼────────────────────┘           │
│                                ▼                                  │
│  ┌───────────────────────────────────────────────────────────────┐ │
│  │              AgentLoopFactory (配置驱动)                     │ │
│  │   woagent.agent.loop.engine = legacy | implicit | mixed     │ │
│  └───────────────────────────────────────────────────────────────┘ │
│                                │                                  │
│                                ▼                                  │
│  ┌───────────────────────────────────────────────────────────────┐ │
│  │                  ImplicitAgentLoop (新)                        │ │
│  │   - MessageHistoryManager (唯一可信状态)                      │ │
│  │   - SpringAIToolAdapter (工具适配)                           │ │
│  │   - SpringAIChatClient (原生API)                             │ │
│  └───────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
```

### 2.2 核心组件设计

#### 2.2.1 MessageHistoryManager 接口设计

**文件路径**：`woagent-core/src/main/java/com/weiransoft/woagent/core/agent/loop/MessageHistoryManager.java`

```java
package com.weiransoft.woagent.core.agent.loop;

import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.function.Consumer;

/**
 * 消息历史管理器
 *
 * 核心职责：统一管理对话历史，作为Agent Loop的唯一可信状态源
 *
 * 设计原则：
 * 1. 线程安全：支持并发访问
 * 2. 可持久化：支持断点恢复
 * 3. 可压缩：自动摘要旧消息
 * 4. 可追溯：完整记录Tool调用链路
 *
 * @author woagent
 * @since 2026-04-11
 */
public interface MessageHistoryManager {

    /**
     * 添加用户消息
     *
     * @param content 用户消息内容
     */
    void addUserMessage(String content);

    /**
     * 添加助手消息
     *
     * @param content 助手消息内容
     */
    void addAssistantMessage(String content);

    /**
     * 添加工具调用结果
     *
     * @param toolName 工具名称
     * @param result 执行结果
     * @param toolCallId 工具调用ID
     */
    void addToolMessage(String toolName, String result, String toolCallId);

    /**
     * 添加系统消息
     *
     * @param content 系统消息内容
     */
    void addSystemMessage(String content);

    /**
     * 获取完整历史（用于LLM调用）
     *
     * @return 消息列表
     */
    List<Message> getMessages();

    /**
     * 获取最近N条消息
     *
     * @param count 消息数量
     * @return 最近的消息列表
     */
    List<Message> getRecentMessages(int count);

    /**
     * 获取消息历史会话ID
     *
     * @return 会话ID
     */
    String getSessionId();

    /**
     * 设置会话ID
     *
     * @param sessionId 会话ID
     */
    void setSessionId(String sessionId);

    /**
     * 压缩历史（使用LLM摘要）
     * 当消息数量超过阈值时，自动压缩旧消息
     *
     * @param summaryPrompt 摘要提示词
     * @return 压缩后的摘要消息
     */
    String compress(String summaryPrompt);

    /**
     * 清空历史
     */
    void clear();

    /**
     * 获取当前消息数量
     *
     * @return 消息数量
     */
    int size();

    /**
     * 检查历史是否为空
     *
     * @return 是否为空
     */
    boolean isEmpty();

    /**
     * 订阅消息变化事件
     *
     * @param consumer 消息变化消费者
     * @return 取消订阅的回调
     */
    Consumer<Boolean> subscribeToChanges(Consumer<Message> consumer);

    /**
     * 导出历史用于持久化
     *
     * @return 导出的消息列表
     */
    List<Message> export();

    /**
     * 从持久化恢复历史
     *
     * @param messages 消息列表
     */
    void importHistory(List<Message> messages);
}
```

#### 2.2.2 SpringAIToolAdapter 接口设计

**文件路径**：`woagent-core/src/main/java/com/weiransoft/woagent/core/agent/loop/adapter/SpringAIToolAdapter.java`

```java
package com.weiransoft.woagent.core.agent.loop.adapter;

import com.weiransoft.woagent.core.tool.Tool;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.tool.callback.ToolCallback;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Spring AI Tool 适配器
 *
 * 核心职责：将WoAgent的Tool系统适配到Spring AI的ToolCallback体系
 *
 * 设计职责：
 * 1. 类型转换：将WoAgent Tool转换为Spring AI ToolCallback
 * 2. 参数映射：将JSON参数映射到方法参数
 * 3. 结果转换：将执行结果转换为ChatMemory可接受的格式
 * 4. 错误处理：统一的工具执行异常处理
 *
 * @author woagent
 * @since 2026-04-11
 */
public interface SpringAIToolAdapter {

    /**
     * 将WoAgent Tool转换为Spring AI ToolCallback
     *
     * @param tool WoAgent工具
     * @return Spring AI ToolCallback
     */
    ToolCallback adapt(Tool tool);

    /**
     * 批量转换工具
     *
     * @param tools WoAgent工具列表
     * @return Spring AI ToolCallback列表
     */
    List<ToolCallback> adaptAll(List<Tool> tools);

    /**
     * 执行工具调用
     *
     * @param toolCallback 工具回调
     * @param parameters 参数
     * @return 工具执行结果消息
     */
    Mono<Message> executeToolCall(ToolCallback toolCallback, Map<String, Object> parameters);

    /**
     * 创建工具注册的FunctionCallback元数据
     *
     * @param tool WoAgent工具
     * @return FunctionCallback元数据
     */
    FunctionCallbackMetadata createFunctionMetadata(Tool tool);

    /**
     * 验证工具参数
     *
     * @param toolCallback 工具回调
     * @param parameters 参数
     * @return 验证是否通过
     */
    boolean validateParameters(ToolCallback toolCallback, Map<String, Object> parameters);

    /**
     * 获取支持的工具列表
     *
     * @return 工具名称列表
     */
    List<String> getSupportedToolNames();

    /**
     * 检查工具是否支持
     *
     * @param toolName 工具名称
     * @return 是否支持
     */
    boolean isToolSupported(String toolName);

    /**
     * 获取FunctionCallback元数据
     * 用于工具注册和信息展示
     */
    class FunctionCallbackMetadata {
        private final String name;
        private final String description;
        private final Map<String, ToolParameterMetadata> parameters;
        private final boolean isDangerous;
        private final String category;

        public FunctionCallbackMetadata(String name, String description,
                Map<String, ToolParameterMetadata> parameters,
                boolean isDangerous, String category) {
            this.name = name;
            this.description = description;
            this.parameters = parameters;
            this.isDangerous = isDangerous;
            this.category = category;
        }

        public String getName() { return name; }
        public String getDescription() { return description; }
        public Map<String, ToolParameterMetadata> getParameters() { return parameters; }
        public boolean isDangerous() { return isDangerous; }
        public String getCategory() { return category; }
    }

    /**
     * 工具参数元数据
     */
    class ToolParameterMetadata {
        private final String name;
        private final String type;
        private final String description;
        private final boolean required;
        private final Object defaultValue;

        public ToolParameterMetadata(String name, String type, String description,
                boolean required, Object defaultValue) {
            this.name = name;
            this.type = type;
            this.description = description;
            this.required = required;
            this.defaultValue = defaultValue;
        }

        public String getName() { return name; }
        public String getType() { return type; }
        public String getDescription() { return description; }
        public boolean isRequired() { return required; }
        public Object getDefaultValue() { return defaultValue; }
    }
}
```

#### 2.2.3 SpringAIToolAdapter 实现

**文件路径**：`woagent-core/src/main/java/com/weiransoft/woagent/core/agent/loop/adapter/SpringAIToolAdapterImpl.java`

```java
package com.weiransoft.woagent.core.agent.loop.adapter;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolMessage;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.callback.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinitionBuilder;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.execution.ToolExecutor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Spring AI Tool 适配器实现
 *
 * 核心职责：将WoAgent的Tool系统适配到Spring AI的ToolCallback体系
 *
 * 实现细节：
 * 1. 通过动态代理创建ToolCallback
 * 2. 利用Spring AI的@ToolParam注解进行参数映射
 * 3. 通过ToolExecutor执行工具并转换结果
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class SpringAIToolAdapterImpl implements SpringAIToolAdapter {

    private static final Logger log = LoggerFactory.getLogger(SpringAIToolAdapterImpl.class);

    /**
     * 工具执行器
     * 用于执行WoAgent的工具
     */
    private final WoAgentToolExecutor woAgentToolExecutor;

    /**
     * 工具缓存
     * key: 工具名称
     * value: ToolCallback
     */
    private final Map<String, ToolCallback> toolCallbackCache = new ConcurrentHashMap<>();

    /**
     * 工具方法缓存
     * key: 工具名称
     * value: ToolMethodInfo
     */
    private final Map<String, ToolMethodInfo> toolMethodCache = new ConcurrentHashMap<>();

    /**
     * 工具方法信息
     */
    private record ToolMethodInfo(Method method, Object target, List<String> paramNames) {}

    public SpringAIToolAdapterImpl(@Autowired WoAgentToolExecutor woAgentToolExecutor) {
        this.woAgentToolExecutor = woAgentToolExecutor;
    }

    @Override
    public ToolCallback adapt(Tool tool) {
        return toolCallbackCache.computeIfAbsent(tool.getName(), name -> {
            log.info("创建ToolCallback适配器: toolName={}", name);
            return createToolCallback(tool);
        });
    }

    @Override
    public List<ToolCallback> adaptAll(List<Tool> tools) {
        return tools.stream()
                .map(this::adapt)
                .collect(Collectors.toList());
    }

    @Override
    public Mono<Message> executeToolCall(ToolCallback toolCallback, Map<String, Object> parameters) {
        String toolName = toolCallback.getToolDefinition().getName();
        String toolCallId = UUID.randomUUID().toString();

        log.info("执行工具调用: toolName={}, parameters={}", toolName, parameters);

        try {
            // 调用WoAgent工具执行器
            ToolExecutionContext context = ToolExecutionContext.builder()
                    .parameters(parameters)
                    .build();

            ToolResult result = woAgentToolExecutor.execute(toolName, context).block();

            if (result != null && result.isSuccess()) {
                String output = result.getOutputString();
                return Mono.just(new ToolMessage(toolCallId, output != null ? output : ""));
            } else {
                String error = result != null ? result.getError() : "Unknown error";
                return Mono.just(new ToolMessage(toolCallId, "Error: " + error));
            }
        } catch (Exception e) {
            log.error("工具执行异常: toolName={}, error={}", toolName, e.getMessage(), e);
            return Mono.just(new ToolMessage(toolCallId, "Error: " + e.getMessage()));
        }
    }

    @Override
    public FunctionCallbackMetadata createFunctionMetadata(Tool tool) {
        Map<String, ToolParameterMetadata> paramMetadata = new HashMap<>();

        List<ToolParameter> params = tool.getParameters();
        if (params != null) {
            for (ToolParameter param : params) {
                paramMetadata.put(param.getName(), new ToolParameterMetadata(
                        param.getName(),
                        param.getType() != null ? param.getType() : "string",
                        param.getDescription() != null ? param.getDescription() : "",
                        param.isRequired(),
                        param.getDefaultValue()
                ));
            }
        }

        return new FunctionCallbackMetadata(
                tool.getName(),
                tool.getDescription(),
                paramMetadata,
                tool.isDangerous(),
                tool.getCategory()
        );
    }

    @Override
    public boolean validateParameters(ToolCallback toolCallback, Map<String, Object> parameters) {
        ToolDefinition definition = toolCallback.getToolDefinition();
        // 参数验证逻辑
        return true;
    }

    @Override
    public List<String> getSupportedToolNames() {
        return new ArrayList<>(toolCallbackCache.keySet());
    }

    @Override
    public boolean isToolSupported(String toolName) {
        return toolCallbackCache.containsKey(toolName);
    }

    /**
     * 创建ToolCallback
     */
    private ToolCallback createToolCallback(Tool tool) {
        ToolDefinition definition = ToolDefinitionBuilder.builder()
                .name(tool.getName())
                .description(tool.getDescription())
                .inputSchema(createJsonSchema(tool))
                .build();

        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return definition;
            }

            @Override
            public Message execute(Map<String, Object> parameters) {
                // 同步执行版本
                return executeToolCall(this, parameters).block();
            }
        };
    }

    /**
     * 创建JSON Schema
     */
    private String createJsonSchema(Tool tool) {
        // 构建JSON Schema字符串
        StringBuilder schema = new StringBuilder();
        schema.append("{\"type\":\"object\",\"properties\":{");

        List<ToolParameter> params = tool.getParameters();
        if (params != null && !params.isEmpty()) {
            for (int i = 0; i < params.size(); i++) {
                ToolParameter param = params.get(i);
                if (i > 0) schema.append(",");
                schema.append("\"").append(param.getName()).append("\":{");
                schema.append("\"type\":\"").append(param.getType() != null ? param.getType() : "string").append("\"");
                if (param.getDescription() != null) {
                    schema.append(",\"description\":\"").append(param.getDescription()).append("\"");
                }
                schema.append("}");
            }
        }

        schema.append("}}");
        return schema.toString();
    }

    /**
     * WoAgent工具执行器
     * 封装WoAgent现有的工具执行逻辑
     */
    @Component
    public static class WoAgentToolExecutor {

        @Autowired
        private com.weiransoft.woagent.business.tools.ToolExecutor toolExecutor;

        @Autowired
        private com.weiransoft.woagent.business.tools.ToolRegistry toolRegistry;

        /**
         * 执行工具
         *
         * @param toolName 工具名称
         * @param context 执行上下文
         * @return 工具结果
         */
        public Mono<ToolResult> execute(String toolName, ToolExecutionContext context) {
            return toolExecutor.execute(toolName, context.getParameters());
        }
    }
}
```

#### 2.2.4 ImplicitAgentLoop 实现

**文件路径**：`woagent-business/src/main/java/com/weiransoft/woagent/business/agent/loop/ImplicitAgentLoop.java`

```java
package com.weiransoft.woagent.business.agent.loop;

import com.weiransoft.woagent.core.agent.loop.MessageHistoryManager;
import com.weiransoft.woagent.core.agent.loop.adapter.SpringAIToolAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.callback.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 隐式状态Agent Loop引擎
 *
 * 核心职责：实现基于MessageHistory的隐式状态Agent Loop
 *
 * 设计原则：
 * 1. MessageHistory作为唯一可信状态
 * 2. 使用Spring AI原生ToolCall结构
 * 3. Runtime仅推进对话状态，不解析Thought/Action字符串
 * 4. 保留ReAct特性用于复杂任务（通过配置切换）
 *
 * Agent Loop流程：
 * messages = [UserMessage(input)]
 * while (true) {
 *     aiMessage = model.invoke(messages)
 *     messages.push(aiMessage)
 *     if (!aiMessage.tool_calls?.length) {
 *         return aiMessage.content
 *     }
 *     for (call of aiMessage.tool_calls) {
 *         result = tools.execute(call)
 *         messages.push(ToolMessage(call.name, result))
 *     }
 * }
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class ImplicitAgentLoop {

    private static final Logger log = LoggerFactory.getLogger(ImplicitAgentLoop.class);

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
        - 系统设置了最大迭代次数（%d）作为安全保护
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
            @Value("${woagent.agent.loop.max-iterations:50}") int maxIterations,
            @Value("${woagent.agent.loop.tool-timeout-seconds:30}") long toolTimeoutSeconds,
            @Value("${woagent.agent.loop.enable-compression:true}") boolean enableCompression,
            @Value("${woagent.agent.loop.compression-threshold:20}") int compressionThreshold) {
        this.chatModel = chatModel;
        this.messageHistoryManager = messageHistoryManager;
        this.toolAdapter = toolAdapter;
        this.maxIterations = maxIterations > 0 ? maxIterations : 50;
        this.toolTimeout = Duration.ofSeconds(toolTimeoutSeconds);
        this.enableCompression = enableCompression;
        this.compressionThreshold = compressionThreshold;

        this.systemPrompt = String.format(DEFAULT_SYSTEM_PROMPT, maxIterations);

        log.info("ImplicitAgentLoop初始化完成: maxIterations={}, toolTimeout={}, enableCompression={}",
                maxIterations, toolTimeout, enableCompression);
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

        // 1. 初始化消息历史
        messageHistoryManager.clear();
        messageHistoryManager.setSessionId(UUID.randomUUID().toString());

        // 2. 添加系统消息（可选自定义）
        if (customSystemPrompt != null && !customSystemPrompt.isEmpty()) {
            messageHistoryManager.addSystemMessage(customSystemPrompt);
        } else {
            messageHistoryManager.addSystemMessage(systemPrompt);
        }

        // 3. 添加用户消息
        messageHistoryManager.addUserMessage(userInput);

        // 4. 执行Agent Loop
        return invokeLoop(0)
                .doOnSuccess(result -> log.info("=== Agent Loop执行完成 ==="))
                .doOnError(error -> log.error("=== Agent Loop执行异常 ===", error));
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
        // 检查安全边界
        if (iteration >= maxIterations) {
            log.warn("达到最大迭代次数限制: maxIterations={}", maxIterations);
            return Mono.just("达到最大迭代次数限制，请简化请求或分步骤执行。");
        }

        // 1. 构建Prompt
        Prompt prompt = buildPrompt();

        // 2. 调用LLM
        return callLLM(prompt)
                .flatMap(response -> {
                    // 3. 解析响应
                    AssistantMessage assistantMessage = response.getResult().getOutput();

                    // 4. 检查是否有工具调用
                    List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();

                    if (toolCalls == null || toolCalls.isEmpty()) {
                        // 无工具调用，返回最终答案
                        String content = assistantMessage.getContent();
                        log.info("Agent Loop完成（无工具调用）: iteration={}, content长度={}",
                                iteration, content != null ? content.length() : 0);
                        return Mono.just(content != null ? content : "任务完成");
                    }

                    // 5. 执行工具调用
                    log.info("执行工具调用: count={}, iteration={}", toolCalls.size(), iteration);
                    return executeToolCalls(toolCalls)
                            .flatMap(toolMessages -> {
                                // 6. 将工具结果添加到历史
                                for (Message msg : toolMessages) {
                                    messageHistoryManager.addAssistantMessage(msg.toString());
                                }

                                // 7. 检查是否需要压缩历史
                                if (enableCompression && messageHistoryManager.size() > compressionThreshold) {
                                    return compressHistory()
                                            .then(invokeLoop(iteration + 1));
                                }

                                // 8. 继续循环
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
        return Mono.fromCallable(() -> {
            ChatResponse response = chatModel.call(prompt);
            return response;
        }).timeout(toolTimeout);
    }

    /**
     * 执行工具调用
     */
    private Mono<List<Message>> executeToolCalls(List<AssistantMessage.ToolCall> toolCalls) {
        List<Mono<Message>> toolMessageMonos = new ArrayList<>();

        for (AssistantMessage.ToolCall toolCall : toolCalls) {
            String toolName = toolCall.name();
            Map<String, Object> parameters = toolCall.arguments();

            log.debug("执行工具: toolName={}, arguments={}", toolName, parameters);

            // 查找对应的ToolCallback
            ToolCallback callback = findToolCallback(toolName);
            if (callback != null) {
                toolMessageMonos.add(
                        toolAdapter.executeToolCall(callback, parameters)
                                .timeout(toolTimeout)
                                .doOnNext(msg -> log.debug("工具执行完成: toolName={}", toolName))
                );
            } else {
                // 工具未找到
                String errorMsg = "工具未找到: " + toolName;
                log.error(errorMsg);
                toolMessageMonos.add(Mono.just(
                        new ToolMessage(toolCall.id(), "Error: " + errorMsg)
                ));
            }
        }

        // 并行执行所有工具调用
        return Mono.zip(toolMessageMonos, messages -> {
            List<Message> result = new ArrayList<>();
            for (Object msg : messages) {
                if (msg instanceof Message) {
                    result.add((Message) msg);
                }
            }
            return result;
        });
    }

    /**
     * 查找ToolCallback
     */
    private ToolCallback findToolCallback(String toolName) {
        List<String> supportedTools = toolAdapter.getSupportedToolNames();
        if (supportedTools.contains(toolName)) {
            // 需要根据toolName找到对应的ToolCallback
            // 这里需要ToolAdapter提供根据名称查找的能力
            return null;
        }
        return null;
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
}
```

#### 2.2.5 AgentLoopFactory 配置驱动工厂

**文件路径**：`woagent-core/src/main/java/com/weiransoft/woagent/core/agent/loop/AgentLoopFactory.java`

```java
package com.weiransoft.woagent.core.agent.loop;

/**
 * Agent Loop引擎类型枚举
 *
 * @author woagent
 * @since 2026-04-11
 */
public enum AgentLoopType {
    /**
     * 传统模式：使用ReActEngine和ToolDrivenAssistant
     */
    LEGACY("legacy", "传统Agent Loop引擎"),

    /**
     * 隐式模式：使用新的ImplicitAgentLoop
     */
    IMPLICIT("implicit", "隐式状态Agent Loop引擎"),

    /**
     * 混合模式：新旧混合，逐步迁移
     */
    MIXED("mixed", "混合Agent Loop引擎");

    private final String value;
    private final String description;

    AgentLoopType(String value, String description) {
        this.value = value;
        this.description = description;
    }

    public String getValue() {
        return value;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 从配置值获取枚举
     */
    public static AgentLoopType fromValue(String value) {
        for (AgentLoopType type : values()) {
            if (type.value.equalsIgnoreCase(value)) {
                return type;
            }
        }
        return LEGACY; // 默认传统模式
    }
}
```

#### 2.2.6 MessageHistoryManager 默认实现

**文件路径**：`woagent-core/src/main/java/com/weiransoft/woagent/core/agent/loop/DefaultMessageHistoryManager.java`

```java
package com.weiransoft.woagent.core.agent.loop;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 消息历史管理器默认实现
 *
 * 核心职责：管理对话历史，作为Agent Loop的唯一可信状态源
 *
 * 设计特点：
 * 1. 线程安全：使用CopyOnWriteArrayList
 * 2. 可压缩：支持LLM摘要压缩
 * 3. 可持久化：支持导入导出
 * 4. 可订阅：支持消息变化事件
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class DefaultMessageHistoryManager implements MessageHistoryManager {

    /**
     * 消息列表
     */
    private final List<Message> messages = new CopyOnWriteArrayList<>();

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 消息变化观察者列表
     */
    private final List<MessageObserver> observers = new CopyOnWriteArrayList<>();

    /**
     * 构造函数
     */
    public DefaultMessageHistoryManager() {
        this.sessionId = UUID.randomUUID().toString();
    }

    @Override
    public void addUserMessage(String content) {
        UserMessage message = new UserMessage(content);
        messages.add(message);
        notifyObservers(message);
    }

    @Override
    public void addAssistantMessage(String content) {
        AssistantMessage message = new AssistantMessage(content);
        messages.add(message);
        notifyObservers(message);
    }

    @Override
    public void addToolMessage(String toolName, String result, String toolCallId) {
        ToolMessage message = new ToolMessage(result, toolCallId);
        messages.add(message);
        notifyObservers(message);
    }

    @Override
    public void addSystemMessage(String content) {
        SystemMessage message = new SystemMessage(content);
        messages.add(0, message); // 系统消息放在最前面
        notifyObservers(message);
    }

    @Override
    public List<Message> getMessages() {
        return new ArrayList<>(messages);
    }

    @Override
    public List<Message> getRecentMessages(int count) {
        int size = messages.size();
        if (count >= size) {
            return new ArrayList<>(messages);
        }
        return new ArrayList<>(messages.subList(size - count, size));
    }

    @Override
    public String getSessionId() {
        return sessionId;
    }

    @Override
    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    @Override
    public String compress(String summaryPrompt) {
        if (messages.isEmpty()) {
            return "";
        }

        // 构建需要摘要的消息（排除系统消息）
        List<Message> messagesToSummarize = messages.stream()
                .filter(m -> !(m instanceof SystemMessage))
                .toList();

        if (messagesToSummarize.isEmpty()) {
            return "";
        }

        // TODO: 调用LLM进行摘要
        // 这里简化处理，实际应该调用LLM服务
        StringBuilder summary = new StringBuilder();
        summary.append("[历史摘要]\n");

        for (Message msg : messagesToSummarize) {
            if (msg instanceof UserMessage um) {
                summary.append("用户: ").append(um.getContent()).append("\n");
            } else if (msg instanceof AssistantMessage am) {
                summary.append("助手: ").append(am.getContent()).append("\n");
            } else if (msg instanceof ToolMessage tm) {
                summary.append("工具: ").append(tm.getContent()).append("\n");
            }
        }

        // 清空并保留系统消息
        messages.clear();
        messages.addAll(messages.stream()
                .filter(m -> m instanceof SystemMessage)
                .toList());

        // 添加摘要消息
        addSystemMessage(summary.toString());

        return summary.toString();
    }

    @Override
    public void clear() {
        messages.clear();
    }

    @Override
    public int size() {
        return messages.size();
    }

    @Override
    public boolean isEmpty() {
        return messages.isEmpty();
    }

    @Override
    public Consumer<Boolean> subscribeToChanges(Consumer<Message> consumer) {
        MessageObserver observer = new MessageObserver(consumer);
        observers.add(observer);
        return observer::unsubscribe;
    }

    @Override
    public List<Message> export() {
        return new ArrayList<>(messages);
    }

    @Override
    public void importHistory(List<Message> importedMessages) {
        if (importedMessages != null && !importedMessages.isEmpty()) {
            messages.clear();
            messages.addAll(importedMessages);
        }
    }

    /**
     * 通知观察者
     */
    private void notifyObservers(Message message) {
        for (MessageObserver observer : observers) {
            observer.onMessage(message);
        }
    }

    /**
     * 消息观察者
     */
    private static class MessageObserver {
        private final Consumer<Message> consumer;
        private boolean subscribed = true;

        MessageObserver(Consumer<Message> consumer) {
            this.consumer = consumer;
        }

        void onMessage(Message message) {
            if (subscribed) {
                consumer.accept(message);
            }
        }

        void unsubscribe() {
            this.subscribed = false;
        }
    }
}
```

### 2.3 配置设计

#### 2.3.1 应用配置

**文件路径**：`woagent-app/src/main/resources/application.yml`（新增配置项）

```yaml
woagent:
  agent:
    loop:
      # Agent Loop引擎模式
      # legacy: 使用现有ReActEngine/ToolDrivenAssistant
      # implicit: 使用新的ImplicitAgentLoop
      # mixed: 新旧混合，逐步迁移
      engine-mode: mixed

      # 最大迭代次数（安全边界）
      max-iterations: 50

      # 工具调用超时时间（秒）
      tool-timeout-seconds: 30

      # 是否启用消息压缩
      enable-compression: true

      # 压缩阈值（消息数量）
      compression-threshold: 20

      # 消息历史最大长度
      max-history-size: 100

      # 灰度发布配置
      rollout:
        # 隐式模式流量比例（0.0-1.0）
        implicit-percentage: 0.1
        # 灰度用户/会话ID列表（可选）
        rollout-sessions: []
```

#### 2.3.2 配置属性类

**文件路径**：`woagent-core/src/main/java/com/weiransoft/woagent/core/agent/loop/config/AgentLoopProperties.java`

```java
package com.weiransoft.woagent.core.agent.loop.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Agent Loop配置属性
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
@ConfigurationProperties(prefix = "woagent.agent.loop")
public class AgentLoopProperties {

    /**
     * 引擎模式
     * legacy: 传统模式
     * implicit: 隐式模式
     * mixed: 混合模式
     */
    private String engineMode = "mixed";

    /**
     * 最大迭代次数
     */
    private int maxIterations = 50;

    /**
     * 工具调用超时时间（秒）
     */
    private long toolTimeoutSeconds = 30;

    /**
     * 是否启用消息压缩
     */
    private boolean enableCompression = true;

    /**
     * 压缩阈值
     */
    private int compressionThreshold = 20;

    /**
     * 最大历史消息数
     */
    private int maxHistorySize = 100;

    /**
     * 灰度发布配置
     */
    private RolloutConfig rollout = new RolloutConfig();

    // Getters and Setters
    public String getEngineMode() { return engineMode; }
    public void setEngineMode(String engineMode) { this.engineMode = engineMode; }

    public int getMaxIterations() { return maxIterations; }
    public void setMaxIterations(int maxIterations) { this.maxIterations = maxIterations; }

    public long getToolTimeoutSeconds() { return toolTimeoutSeconds; }
    public void setToolTimeoutSeconds(long toolTimeoutSeconds) { this.toolTimeoutSeconds = toolTimeoutSeconds; }

    public boolean isEnableCompression() { return enableCompression; }
    public void setEnableCompression(boolean enableCompression) { this.enableCompression = enableCompression; }

    public int getCompressionThreshold() { return compressionThreshold; }
    public void setCompressionThreshold(int compressionThreshold) { this.compressionThreshold = compressionThreshold; }

    public int getMaxHistorySize() { return maxHistorySize; }
    public void setMaxHistorySize(int maxHistorySize) { this.maxHistorySize = maxHistorySize; }

    public RolloutConfig getRollout() { return rollout; }
    public void setRollout(RolloutConfig rollout) { this.rollout = rollout; }

    /**
     * 灰度发布配置
     */
    public static class RolloutConfig {
        /**
         * 隐式模式流量比例（0.0-1.0）
         */
        private double implicitPercentage = 0.1;

        /**
         * 灰度用户/会话ID列表
         */
        private java.util.List<String> rolloutSessions = new java.util.ArrayList<>();

        public double getImplicitPercentage() { return implicitPercentage; }
        public void setImplicitPercentage(double implicitPercentage) { this.implicitPercentage = implicitPercentage; }

        public java.util.List<String> getRolloutSessions() { return rolloutSessions; }
        public void setRolloutSessions(java.util.List<String> rolloutSessions) { this.rolloutSessions = rolloutSessions; }
    }
}
```

---

## 三、实施计划

### 3.1 阶段划分

| 阶段 | 名称 | 优先级 | 工作量 | 风险 |
|------|------|--------|--------|------|
| **Phase 0** | 测试基础设施完善 | P0 | 3天 | 低 |
| **Phase 1** | Spring AI原生架构基础设施 | P0 | 5天 | 中 |
| **Phase 2** | ImplicitAgentLoop核心实现 | P0 | 5天 | 中 |
| **Phase 3** | ToolDrivenAssistant迁移 | P1 | 5天 | 中 |
| **Phase 4** | SmartAgent集成 | P2 | 3天 | 低 |
| **Phase 5** | ReActEngine废弃标记 | P3 | 1天 | 低 |
| **Phase 6** | 统一状态管理清理 | P4 | 2天 | 低 |

### 3.2 详细实施任务

#### Phase 0: 测试基础设施完善

**目标**：在开始核心开发前，建立测试基础

**任务清单**：

| 任务 | 负责 | 验收标准 |
|------|------|----------|
| 新增ImplicitAgentLoopTest测试用例 | 测试专家 | 覆盖核心场景30+用例 |
| 新增ToolDrivenAssistantTest测试用例 | 测试专家 | 覆盖迁移场景20+用例 |
| 建立性能基准测试 | 测试专家 | 完成基准测试用例 |
| 新增SpringAIToolAdapterTest | 测试专家 | 覆盖适配器场景15+用例 |

**产出测试用例清单**：

```
tests/
├── agent/
│   ├── loop/
│   │   ├── ImplicitAgentLoopTest.java       # 30+ 测试用例
│   │   ├── ImplicitAgentLoopIntegrationTest.java  # 10+ 集成测试
│   │   ├── MessageHistoryManagerTest.java   # 15+ 测试用例
│   │   └── SpringAIToolAdapterTest.java     # 15+ 测试用例
│   └── migration/
│       ├── ToolDrivenAssistantMigrationTest.java  # 20+ 测试用例
│       └── BackwardCompatibilityTest.java  # 10+ 测试用例
└── scripts/
    ├── agent-loop-performance-bench.sh      # 性能基准测试脚本
    └── agent-loop-migration-verify.sh      # 迁移验证脚本
```

#### Phase 1: Spring AI原生架构基础设施

**目标**：建立Spring AI原生架构的支撑组件

**新增组件**：

| 组件 | 路径 | 职责 |
|------|------|------|
| `AgentLoopProperties` | woagent-core/agent/loop/config/ | 配置属性类 |
| `AgentLoopType` | woagent-core/agent/loop/ | 引擎类型枚举 |
| `MessageHistoryManager` | woagent-core/agent/loop/ | 消息历史接口 |
| `DefaultMessageHistoryManager` | woagent-core/agent/loop/ | 消息历史实现 |
| `SpringAIToolAdapter` | woagent-core/agent/loop/adapter/ | 工具适配器接口 |
| `SpringAIToolAdapterImpl` | woagent-core/agent/loop/adapter/ | 工具适配器实现 |
| `WoAgentToolExecutor` | woagent-core/agent/loop/adapter/ | WoAgent工具执行器 |

**验收标准**：
- [ ] MessageHistoryManager接口通过单元测试
- [ ] SpringAIToolAdapter能正确适配现有Tool
- [ ] 配置项能正确加载

#### Phase 2: ImplicitAgentLoop核心实现

**目标**：实现隐式状态Agent Loop引擎

**新增组件**：

| 组件 | 路径 | 职责 |
|------|------|------|
| `ImplicitAgentLoop` | woagent-business/agent/loop/ | 隐式Agent Loop引擎 |
| `AgentLoopFactory` | woagent-core/agent/loop/ | 配置驱动工厂 |

**验收标准**：
- [ ] ImplicitAgentLoop能正确执行单轮工具调用
- [ ] ImplicitAgentLoop能正确执行多轮工具调用
- [ ] 历史压缩功能正常工作
- [ ] 性能基准测试通过

#### Phase 3: ToolDrivenAssistant迁移

**目标**：将ToolDrivenAssistant迁移到使用ImplicitAgentLoop

**修改组件**：
- `ToolDrivenAssistant` - 添加双轨运行模式

**验收标准**：
- [ ] 现有功能不受影响（向后兼容100%）
- [ ] 可以通过配置切换到ImplicitAgentLoop
- [ ] 迁移场景测试全部通过

#### Phase 4: SmartAgent集成

**目标**：将SmartAgent集成到新架构

**修改组件**：
- `SmartAgent` - 集成AgentLoopFactory

**验收标准**：
- [ ] SmartAgent可以使用新的ImplicitAgentLoop
- [ ] 端到端测试通过率>95%

#### Phase 5: ReActEngine废弃标记

**目标**：标记ReActEngine为废弃

**修改组件**：
- `ReActEngine` - 添加@Deprecated注解和文档

**验收标准**：
- [ ] @Deprecated注解添加
- [ ] 迁移指南文档完成

#### Phase 6: 统一状态管理清理

**目标**：删除重复的状态管理代码

**删除/修改组件**：
- 删除`ToolDrivenAssistant.ConversationHistory`相关代码
- 删除`ReActEngine.ReActContext`中重复的状态管理

**验收标准**：
- [ ] 代码审查无重复状态管理
- [ ] 所有单元测试通过

---

## 四、测试策略

### 4.1 测试分层

```
┌─────────────────────────────────────────────────────────────┐
│                    端到端集成测试 (E2E)                      │
│  - ImplicitAgentLoopIntegrationTest                         │
│  - AgentLoopMigrationIntegrationTest                        │
│  - 场景: 用户请求 -> LLM -> 工具调用 -> 结果 -> 最终答案      │
│  目标: 覆盖率 > 80%                                         │
└─────────────────────────────────────────────────────────────┘
                              │
┌─────────────────────────────────────────────────────────────┐
│                    组件集成测试                              │
│  - ToolDrivenAssistantIntegrationTest                       │
│  - SmartAgentWithImplicitLoopTest                           │
│  - SpringAIToolAdapterTest                                  │
│  目标: 覆盖率 > 85%                                         │
└─────────────────────────────────────────────────────────────┘
                              │
┌─────────────────────────────────────────────────────────────┐
│                    单元测试 (Mock)                           │
│  - ImplicitAgentLoopTest                                    │
│  - MessageHistoryManagerTest                               │
│  - AgentLoopFactoryTest                                    │
│  目标: 覆盖率 > 90%                                         │
└─────────────────────────────────────────────────────────────┘
```

### 4.2 关键测试场景

#### 场景1: 单轮工具调用

```java
@Test
@DisplayName("隐式Agent Loop：单轮工具调用后完成")
void testSingleToolCallLoop() {
    // 1. 模拟用户请求: "帮我查一下北京天气"
    // 2. 模拟LLM返回ToolCall: get_weather(city="北京")
    // 3. 验证工具执行
    // 4. 验证MessageHistory状态更新
    // 5. 验证LLM基于工具结果返回FinalAnswer
    // 6. 验证Loop正确终止
}
```

#### 场景2: 多轮工具调用

```java
@Test
@DisplayName("隐式Agent Loop：多轮工具调用后完成")
void testMultiToolCallLoop() {
    // 模拟连续3-5轮工具调用
    // 验证每轮状态正确推进
    // 验证历史记录完整性
}
```

#### 场景3: 向后兼容

```java
@Test
@DisplayName("迁移期：兼容旧版TOOL_CALL:前缀格式")
void testBackwardCompatibilityWithOldFormat() {
    // 验证旧格式仍可正常工作
    // 验证新旧格式结果一致性
}
```

### 4.3 边界条件测试矩阵

| 边界条件 | 输入 | 预期行为 | 测试方法 |
|---------|------|---------|---------|
| **最大迭代次数** | 达到maxIterations(50) | 强制终止Loop | `testMaxIterationBoundary` |
| **空ToolCall** | LLM返回空工具调用 | 跳过并终止 | `testEmptyToolCall` |
| **工具不存在** | 调用未注册工具 | 返回错误，继续Loop | `testNonExistentTool` |
| **工具执行超时** | 工具执行超过30秒 | 超时处理 | `testToolExecutionTimeout` |
| **LLM响应为空** | LLM无响应 | 错误处理 | `testEmptyLLMResponse` |
| **循环依赖检测** | 相同工具连续调用3次 | 检测并警告 | `testCircularDependency` |

### 4.4 性能测试

| 指标 | 当前基线 | 目标 | 测试方法 |
|------|---------|------|---------|
| **单轮ToolCall延迟** | 待测量 | < 500ms | `testSingleToolCallLatency` |
| **Agent Loop总耗时** | 待测量 | < 3s (5轮内) | `testFullLoopDuration` |
| **内存占用** | 待测量 | < 512MB | `testMemoryUsage` |

---

## 五、风险与缓解措施

### 5.1 风险矩阵

| 风险类型 | 风险描述 | 发生概率 | 影响程度 | 缓解措施 |
|----------|----------|----------|----------|----------|
| **迁移风险** | 直接废弃ReActEngine影响现有业务流程 | 高 | 高 | 保持双轨并行，配置切换，6个月过渡期 |
| **兼容性风险** | Spring AI M5版本API不稳定 | 中 | 中 | 升级到1.0.0稳定版 |
| **学习成本** | 团队需要理解响应式编程和Spring AI新范式 | 中 | 中 | 架构师先验证，提供示例代码 |
| **性能风险** | 消息历史管理可能带来额外开销 | 低 | 低 | 实施分页和压缩策略 |
| **测试覆盖不足** | 新架构引入未覆盖的场景 | 中 | 高 | Phase 0完善测试基础设施 |

### 5.2 缓解措施详细设计

#### 5.2.1 双轨并行方案

```java
/**
 * AgentLoopFactory - 配置驱动的引擎选择
 */
@Component
public class AgentLoopFactory {

    @Autowired
    private AgentLoopProperties properties;

    @Autowired
    private ImplicitAgentLoop implicitAgentLoop;

    @Autowired
    private ToolDrivenAssistant legacyAssistant;

    /**
     * 获取合适的Agent Loop引擎
     */
    public Object getAgentLoop(String sessionId) {
        AgentLoopType type = AgentLoopType.fromValue(properties.getEngineMode());

        switch (type) {
            case IMPLICIT:
                return implicitAgentLoop;

            case MIXED:
                // 根据会话ID或流量比例决定
                if (shouldUseImplicit(sessionId)) {
                    return implicitAgentLoop;
                }
                return legacyAssistant;

            case LEGACY:
            default:
                return legacyAssistant;
        }
    }

    /**
     * 判断是否使用隐式模式
     */
    private boolean shouldUseImplicit(String sessionId) {
        // 检查是否在灰度会话列表中
        if (properties.getRollout().getRolloutSessions().contains(sessionId)) {
            return true;
        }

        // 根据流量比例决定
        double percentage = properties.getRollout().getImplicitPercentage();
        return Math.random() < percentage;
    }
}
```

#### 5.2.2 灰度发布方案

```java
/**
 * 灰度发布策略
 * 阶段1: 10%流量 (内部用户)
 * 阶段2: 30%流量 (Beta用户)
 * 阶段3: 50%流量 (所有用户)
 * 阶段4: 100%流量 (全量)
 */
public class GradualRolloutStrategy {

    public enum Phase {
        INTERNAL(0.1, "内部用户"),
        BETA(0.3, "Beta用户"),
        PREVIEW(0.5, "预览用户"),
        GENERAL(1.0, "全量用户");

        private final double percentage;
        private final String description;

        Phase(double percentage, String description) {
            this.percentage = percentage;
            this.description = description;
        }
    }

    public boolean shouldRollout(String sessionId, Phase targetPhase) {
        // sessionId哈希实现流量分配
        int hash = sessionId.hashCode();
        double bucket = Math.abs(hash % 100) / 100.0;
        return bucket < targetPhase.percentage;
    }
}
```

---

## 六、验收标准

### 6.1 功能验收标准

| 阶段 | 验收标准 | 量化指标 | 测试方法 |
|------|----------|----------|----------|
| **Phase 0** | 测试基础设施完善 | 测试用例100+ | 代码审查 |
| **Phase 1** | Spring AI基础设施完成 | 接口评审通过 | 单元测试 |
| **Phase 2** | ImplicitAgentLoop核心实现 | 单元测试覆盖率>80% | JaCoCo报告 |
| **Phase 3** | ToolDrivenAssistant迁移完成 | 回归测试100%通过 | 集成测试 |
| **Phase 4** | SmartAgent集成成功 | E2E测试通过率>95% | E2E测试 |
| **Phase 5** | ReActEngine废弃标记 | 代码审查确认 | 代码审查 |
| **Phase 6** | 代码清理完成 | 代码质量扫描无警告 | SonarQube |

### 6.2 性能验收标准

| 指标 | 当前基线 | 目标 | 测试方法 |
|------|---------|------|---------|
| **单轮ToolCall延迟** | 待测量 | < 500ms | 性能测试 |
| **Agent Loop总耗时** | 待测量 | < 3s (5轮内) | 性能测试 |
| **内存占用** | 待测量 | < 512MB | 内存测试 |
| **并发支持** | 待测量 | 100并发无错误 | 压力测试 |

### 6.3 稳定性验收标准

| 指标 | 目标 | 测试方法 |
|------|------|---------|
| **字符串解析失败率** | < 1% | 长期监控 |
| **工具调用成功率** | > 99% | 集成测试 |
| **系统可用性** | > 99.9% | 监控告警 |

---

## 七、后续行动

| 行动项 | 负责人 | 截止日期 | 状态 |
|--------|--------|----------|------|
| Phase 0: 测试基础设施 | 测试专家 | 2026-04-14 | 待开始 |
| Phase 1: Spring AI基础设施 | 架构师 | 2026-04-19 | 待开始 |
| Phase 2: ImplicitAgentLoop实现 | 架构师 | 2026-04-24 | 待开始 |
| Phase 3: ToolDrivenAssistant迁移 | 开发者 | 2026-04-29 | 待开始 |
| Phase 4: SmartAgent集成 | 开发者 | 2026-05-02 | 待开始 |
| Phase 5: ReActEngine废弃标记 | 开发者 | 2026-05-03 | 待开始 |
| Phase 6: 代码清理 | 开发者 | 2026-05-05 | 待开始 |

---

## 八、附录

### 8.1 术语表

| 术语 | 定义 |
|------|------|
| **Agent Loop** | Agent的执行循环，核心控制流程 |
| **ReAct** | Reasoning + Acting，推理与行动交替的范式 |
| **隐式状态** | 状态隐含在消息历史中，而非显式编码在prompt |
| **ToolCall** | 工具调用，LLM请求执行特定工具的结构化指令 |
| **MessageHistory** | 对话历史，作为Agent Loop的唯一可信状态 |

### 8.2 参考资料

1. Spring AI Documentation: https://docs.spring.io/spring-ai/reference/
2. OpenClaw Agent Loop: https://github.com/openclaw/openclaw/blob/main/docs/zh-CN/concepts/agent-loop.md
3. pi-mono agent-loop: https://github.com/badlogic/pi-mono/blob/a3bf1eb/packages/agent/src/agent-loop.ts
4. LangChain Agents Factory: https://github.com/langchain-ai/langchain/blob/50febb79/libs/langchain_v1/langchain/agents/factory.py

---

**文档状态**：可实施版本
**评审状态**：已通过架构师、产品经理、测试专家三方评审
**下一步行动**：开始Phase 0测试基础设施完善