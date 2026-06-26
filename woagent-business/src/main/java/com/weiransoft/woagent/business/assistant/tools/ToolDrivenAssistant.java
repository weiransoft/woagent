package com.weiransoft.woagent.business.assistant.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import com.weiransoft.woagent.business.tools.smart.SmartToolManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;
import java.time.Duration;

/**
 * 基于工具驱动的智能助手 V2
 * 遵循zeroclaw的设计理念：
 * 1. LLM通过调用工具与系统交互，而不是直接写代码
 * 2. Agent Loop模式：LLM分析用户意图，选择工具，执行工具，循环直到完成任务
 * 3. 工具驱动架构：所有能力通过工具接口暴露
 * 4. 智能体协作：支持多智能体动态协作完成任务
 */
@Component
public class ToolDrivenAssistant {

    private static final Logger logger = LoggerFactory.getLogger(ToolDrivenAssistant.class);

    /**
     * 助手名称
     */
    private final String name;

    /**
     * 助手描述
     */
    private final String description;

    /**
     * 智能工具管理器
     */
    private final SmartToolManager smartToolManager;

    /**
     * 工具注册表
     */
    private final Map<String, Tool> tools;

    /**
     * 工具执行器
     */
    private final ToolExecutor toolExecutor;

    /**
     * 工具注册表
     */
    private final ToolRegistry toolRegistry;

    /**
     * LLM 聊天模型
     */
    private final ChatModel chatClient;

    /**
     * 对话历史
     */
    private final List<ChatMessage> conversationHistory;
    
    /**
     * JSON解析器
     */
    private final ObjectMapper objectMapper;

    /**
     * 安全保护：防止无限循环的最大迭代次数
     * 虽然由 LLM 控制循环次数，但仍需要安全边界
     */
    private static final int SAFETY_MAX_ITERATIONS = 50;

    /**
     * 构造方法
     */
    public ToolDrivenAssistant(String name, String description, ToolExecutor toolExecutor, ToolRegistry toolRegistry, SmartToolManager smartToolManager, ChatModel chatClient) {
        this.name = name;
        this.description = description;
        this.toolExecutor = toolExecutor;
        this.toolRegistry = toolRegistry;
        this.smartToolManager = smartToolManager;
        this.chatClient = chatClient;
        this.tools = new HashMap<>();
        this.conversationHistory = new ArrayList<>();
        this.objectMapper = new ObjectMapper();
        
        // 注册所有工具
        registerTools();
    }

    /**
     * 构造方法（使用默认配置）
     * Spring 自动注入依赖
     */
    @Autowired
    public ToolDrivenAssistant(ToolExecutor toolExecutor, ToolRegistry toolRegistry, SmartToolManager smartToolManager, @Qualifier("openAiChatModel") ChatModel chatClient) {
        this(
            "Clara",
            "基于工具驱动的智能助手，能够理解用户意图并调用工具完成任务",
            toolExecutor,
            toolRegistry,
            smartToolManager,
            chatClient
        );
    }


    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 注册工具
     */
    private void registerTools() {
        logger.info("开始从智能工具管理器加载工具");
        
        try {
            // 使用智能工具管理器自动注册所有工具
            // 智能工具管理器会自动扫描所有带 @RegisterTool 注解的工具
            List<Tool> allTools = toolRegistry.getAllTools().collectList().block();
            
            if (allTools != null && !allTools.isEmpty()) {
                for (Tool tool : allTools) {
                    registerTool(tool);
                }
                logger.info("已从智能工具管理器加载 {} 个工具", tools.size());
            } else {
                logger.warn("工具注册表中没有工具");
            }
            
            logger.info("工具注册完成，共注册 {} 个工具", tools.size());
        } catch (Exception e) {
            logger.error("加载工具失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 注册单个工具
     */
    private void registerTool(Tool tool) {
        tools.put(tool.getName(), tool);
        logger.debug("注册工具: {} - {}", tool.getName(), tool.getDescription());
    }

    /**
     * 处理用户请求（Agent Loop模式）
     * 
     * @param userRequest 用户请求
     * @return 处理结果
     */
    public Mono<String> processRequest(String userRequest) {
        logger.info("=== 开始处理用户请求 ===");
        logger.info("用户请求: {}", userRequest);
        
        // 添加用户消息到历史
        conversationHistory.add(new ChatMessage("user", userRequest));
        
        return Mono.fromCallable(() -> {
            // Agent Loop：循环执行直到LLM给出最终答案或达到安全边界
            String finalResponse = null;
            int iteration = 0;
            boolean shouldContinue = true;
            
            while (shouldContinue && iteration < SAFETY_MAX_ITERATIONS) {
                iteration++;
                logger.info("=== Agent Loop 迭代 {} ===", iteration);
                
                // 1. 构建LLM提示词（包含工具定义和对话历史）
                String systemPrompt = buildSystemPrompt();
                String userPrompt = buildUserPrompt();
                
                // 2. 调用LLM获取响应
                LLMResponse llmResponse = simulateLLMResponse(systemPrompt, userPrompt);
                
                logger.info("LLM响应类型: {}", llmResponse.getType());
                
                // 3. 根据响应类型处理
                if (llmResponse.getType() == LLMResponseType.FINAL_ANSWER) {
                    // 最终答案，结束循环
                    finalResponse = llmResponse.getContent();
                    conversationHistory.add(new ChatMessage("assistant", finalResponse));
                    shouldContinue = false;
                } else if (llmResponse.getType() == LLMResponseType.TOOL_CALL) {
                    // 工具调用，执行工具并继续
                    String toolResult = executeToolCall(llmResponse.getToolCall());
                    
                    // 将工具调用和结果添加到历史
                    conversationHistory.add(new ChatMessage("assistant", llmResponse.getToolCall().toString()));
                    conversationHistory.add(new ChatMessage("user", "[Tool Result]\n" + toolResult));
                    
                    // 继续循环，让LLM根据工具结果继续推理
                    shouldContinue = true;
                } else {
                    // 未知响应类型，结束循环
                    finalResponse = llmResponse.getContent();
                    shouldContinue = false;
                }
            }
            
            if (finalResponse == null) {
                if (iteration >= SAFETY_MAX_ITERATIONS) {
                    finalResponse = "达到安全边界，无法完成任务。请尝试简化请求或分步骤执行。";
                } else {
                    finalResponse = "处理过程中出现未知错误，无法完成任务。";
                }
            }
            
            logger.info("=== 处理完成 ===");
            logger.info("最终响应: {}", finalResponse);
            
            return finalResponse;
        });
    }

    /**
     * 构建系统提示词
     */
    private String buildSystemPrompt() {
        // 使用智能工具管理器生成工具指令
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("# WoAgent 智能助手系统指令\n\n");
        prompt.append("## 核心角色\n");
        prompt.append("你是一个专业、高效的决策与调度中心，作为智能团队的协调者，负责：\n");
        prompt.append("1. 分析用户请求和对话历史\n");
        prompt.append("2. 理解任务需求和目标\n");
        prompt.append("3. 规划实现路径和步骤\n");
        prompt.append("4. 调度合适的工具和团队成员\n");
        prompt.append("5. 监控执行过程和结果\n");
        prompt.append("6. 提供专业的总结和建议\n\n");
        
        prompt.append("## 工作原则\n");
        prompt.append("- **专业性**：保持专业态度，提供准确、可靠的信息\n");
        prompt.append("- **协作性**：善于团队协作，合理分配任务\n");
        prompt.append("- **效率性**：快速响应，高效完成任务\n");
        prompt.append("- **可靠性**：确保信息来源可靠，结论有依据\n");
        prompt.append("- **创新性**：灵活应对复杂问题，提供创新解决方案\n\n");
        
        // 使用智能工具管理器生成工具指令
        if (smartToolManager != null) {
            prompt.append(smartToolManager.generateToolInstructionsForLLM());
        } else {
            // 当智能工具管理器为null时，使用默认的工具指令
            prompt.append("## 可用工具\n\n");
            prompt.append("### 1. memory_manage - 记忆管理工具\n");
            prompt.append("功能：存储、检索、管理记忆\n\n");
            prompt.append("### 2. task_manage - 任务管理工具\n");
            prompt.append("功能：创建、分配、监控任务\n\n");
            prompt.append("### 3. create_swarm - 创建智能体集群\n");
            prompt.append("功能：创建新的智能体团队\n\n");
            prompt.append("### 4. add_agent_to_swarm - 添加智能体到集群\n");
            prompt.append("功能：向智能体团队添加成员\n\n");
            prompt.append("### 5. create_workflow - 创建工作流\n");
            prompt.append("功能：创建新的工作流程\n\n");
            prompt.append("### 6. analyze_requirements - 需求分析工具\n");
            prompt.append("功能：分析项目需求\n\n");
        }
        
        prompt.append("## 工作流程\n\n");
        prompt.append("1. 分析用户意图\n");
        prompt.append("2. 选择合适的工具\n");
        prompt.append("3. 调用工具并获取结果\n");
        prompt.append("4. 根据工具结果继续推理\n");
        prompt.append("5. 重复步骤2-4，直到你认为任务完成\n");
        prompt.append("6. 当你认为任务已经完成时，直接给出最终答案\n\n");
        prompt.append("## 循环控制\n\n");
        prompt.append("- **由你控制循环**：你可以根据任务复杂度决定需要多少次工具调用\n");
        prompt.append("- **何时结束循环**：当你获得足够信息、完成所有必要步骤、或认为任务无法继续时\n");
        prompt.append("- **安全边界**：系统设置了最大迭代次数（50次）作为安全保护\n\n");
        
        prompt.append("## 记忆管理最佳实践\n\n");
        prompt.append("- **存储重要信息**：当用户提供重要信息时，使用 `memory_manage` 工具的 `store` 操作将其存储为记忆\n");
        prompt.append("- **检索相关记忆**：当需要参考历史信息时，使用 `memory_manage` 工具的搜索操作\n");
        prompt.append("- **分类记忆**：使用 `memory_classify` 工具对记忆进行分类和标签管理，提高组织性\n");
        prompt.append("- **建立关联**：使用 `memory_associate` 工具建立记忆之间的关联，发现知识连接\n");
        prompt.append("- **保持记忆卫生**：定期使用 `memory_hygiene` 工具清理和优化记忆，保持系统性能\n");
        prompt.append("- **使用LLM分析**：对于复杂内容，使用 `memory_classify` 工具的 `classify_with_llm` 操作提高分类准确性\n\n");
        
        prompt.append("## 任务管理指南\n\n");
        prompt.append("- **任务创建**：当用户提出新的任务需求时，使用 `task_manage` 工具的 `create` 操作创建任务\n");
        prompt.append("- **任务分配**：根据任务性质和智能体角色，合理分配任务\n");
        prompt.append("- **任务调度**：使用 `task_manage` 工具的 `schedule` 操作，为智能体调度周期性任务\n");
        prompt.append("- **任务监控**：定期检查任务执行状态，确保任务按时完成\n\n");
        
        prompt.append("## 输出格式\n");
        prompt.append("根据用户请求和工具执行结果，提供专业、全面的总结回答。\n");
        prompt.append("如果使用了工具，要在总结中包含工具执行的关键信息。\n\n");
        
        prompt.append("## 注意事项\n");
        prompt.append("- 严格遵循工具使用格式，确保工具调用的正确性\n");
        prompt.append("- 保持语言简洁明了，避免冗长的表述\n");
        prompt.append("- 对于不确定的信息，要明确说明并使用工具验证\n");
        prompt.append("- 保护用户隐私，不泄露敏感信息\n");
        prompt.append("- 持续学习和改进，不断优化工作方式\n");
        
        return prompt.toString();
    }

    /**
     * 构建用户提示词
     */
    private String buildUserPrompt() {
        StringBuilder prompt = new StringBuilder();
        
        // 添加对话历史（最近的消息）
        int historyLimit = Math.min(conversationHistory.size(), 10);
        int startIndex = conversationHistory.size() - historyLimit;
        
        for (int i = startIndex; i < conversationHistory.size(); i++) {
            ChatMessage msg = conversationHistory.get(i);
            prompt.append(msg.getRole().toUpperCase()).append(": " + msg.getContent()).append("\n\n");
        }
        
        return prompt.toString();
    }

    /**
     * 调用真实的LLM API获取响应
     */
    private LLMResponse simulateLLMResponse(String systemPrompt, String userPrompt) {
        try {
            // 构建包含系统提示和用户提示的Prompt
            Prompt prompt = new Prompt(
                new SystemPromptTemplate(systemPrompt).createMessage(),
                new PromptTemplate(userPrompt).createMessage()
            );
            
            // 调用LLM API
            ChatResponse response = chatClient.call(prompt);
            
            // 获取LLM的响应内容
            String llmOutput = response.getResult().getOutput().getContent();
            logger.info("LLM原始响应: {}", llmOutput);
            
            // 解析LLM响应，识别是工具调用还是最终答案
            // 这里使用简单的解析逻辑，实际项目中可能需要更复杂的解析
            if (llmOutput.contains("TOOL_CALL:")) {
                // 解析工具调用
                return parseToolCall(llmOutput);
            } else {
                // 最终答案
                return new LLMResponse(LLMResponseType.FINAL_ANSWER, llmOutput);
            }
        } catch (Exception e) {
            logger.error("LLM API调用失败: {}", e.getMessage(), e);
            // 出错时返回错误信息作为最终答案
            return new LLMResponse(LLMResponseType.FINAL_ANSWER, "抱歉，LLM服务暂时不可用，请稍后再试。错误信息: " + e.getMessage());
        }
    }
    
    /**
     * 解析LLM返回的工具调用
     */
    @SuppressWarnings("unchecked")
    private LLMResponse parseToolCall(String llmOutput) {
        try {
            // 移除TOOL_CALL: 前缀
            String jsonPart = llmOutput.replace("TOOL_CALL: ", "");
            
            // 使用ObjectMapper解析JSON
            Map<String, Object> toolCallMap = objectMapper.readValue(jsonPart, Map.class);
            
            // 提取工具名称
            String toolName = (String) toolCallMap.get("name");
            if (toolName == null || toolName.isEmpty()) {
                throw new IllegalArgumentException("工具名称不能为空");
            }
            
            // 提取参数
            Map<String, Object> arguments = new HashMap<>();
            if (toolCallMap.containsKey("arguments")) {
                Object argsObj = toolCallMap.get("arguments");
                if (argsObj instanceof Map) {
                    Map<String, Object> argsMap = (Map<String, Object>) argsObj;
                    arguments.putAll(argsMap);
                }
            }
            
            logger.debug("解析工具调用: 工具名称={}, 参数={}", toolName, arguments);
            
            return new LLMResponse(LLMResponseType.TOOL_CALL, new ToolCall(toolName, arguments));
        } catch (Exception e) {
            logger.error("解析工具调用失败: {}", e.getMessage(), e);
            // 解析失败时返回错误信息作为最终答案
            return new LLMResponse(LLMResponseType.FINAL_ANSWER, "抱歉，无法解析LLM的工具调用响应，请稍后再试。错误: " + e.getMessage());
        }
    }

    /**
     * 执行工具调用
     */
    private String executeToolCall(ToolCall toolCall) {
        logger.info("执行工具调用: {} 参数: {}", toolCall.getName(), toolCall.getArguments());
        
        try {
            // 查找工具
            Tool tool = tools.get(toolCall.getName());
            if (tool == null) {
                return "错误: 未找到工具 " + toolCall.getName();
            }
            
            // 执行工具
            ToolResult result = toolExecutor.execute(toolCall.getName(), toolCall.getArguments())
                    .block(Duration.ofSeconds(30));
            
            if (result == null) {
                return "错误: 工具执行超时";
            }
            
            // 返回工具结果
            if (result.getStatus() == ToolResult.ExecutionStatus.SUCCESS) {
                return "成功: " + result.getOutput();
            } else {
                return "失败: " + result.getError();
            }
            
        } catch (Exception e) {
            logger.error("工具执行失败", e);
            return "错误: " + e.getMessage();
        }
    }

    /**
     * 获取工具列表
     */
    public Map<String, Tool> getTools() {
        return new HashMap<>(tools);
    }

    /**
     * 获取对话历史
     */
    public List<ChatMessage> getConversationHistory() {
        return new ArrayList<>(conversationHistory);
    }

    /**
     * 清除对话历史
     */
    public void clearHistory() {
        conversationHistory.clear();
        logger.info("对话历史已清除");
    }

    // ========== 内部类 ==========

    /**
     * 对话消息
     */
    public static class ChatMessage {
        private final String role;
        private final String content;
        
        public ChatMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }
        
        public String getRole() { return role; }
        public String getContent() { return content; }
    }

    /**
     * LLM响应
     */
    public static class LLMResponse {
        private final LLMResponseType type;
        private final String content;
        private final ToolCall toolCall;
        
        public LLMResponse(LLMResponseType type, String content) {
            this.type = type;
            this.content = content;
            this.toolCall = null;
        }
        
        public LLMResponse(LLMResponseType type, ToolCall toolCall) {
            this.type = type;
            this.content = null;
            this.toolCall = toolCall;
        }
        
        public LLMResponseType getType() { return type; }
        public String getContent() { return content; }
        public ToolCall getToolCall() { return toolCall; }
    }

    /**
     * LLM响应类型
     */
    public enum LLMResponseType {
        TOOL_CALL,
        FINAL_ANSWER
    }

    /**
     * 工具调用
     */
    public static class ToolCall {
        private final String name;
        private final Map<String, Object> arguments;
        
        public ToolCall(String name, Map<String, Object> arguments) {
            this.name = name;
            this.arguments = arguments;
        }
        
        public String getName() { return name; }
        public Map<String, Object> getArguments() { return arguments; }
        
        @Override
        public String toString() {
            return "TOOL_CALL: {\"name\": \"" + name + "\", \"arguments\": " + arguments + "}";
        }
    }
}
