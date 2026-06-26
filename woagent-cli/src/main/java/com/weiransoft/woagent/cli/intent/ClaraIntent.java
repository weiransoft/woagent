package com.weiransoft.woagent.cli.intent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.cli.bridge.SkillBridge;
import com.weiransoft.woagent.cli.bridge.SwarmBridge;
import com.weiransoft.woagent.cli.bridge.TaskBridge;
import com.weiransoft.woagent.business.agent.SmartAgent;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.agent.AgentTask;
import com.weiransoft.woagent.core.agent.AgentResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Clara 智能体意图
 * 使用 LLM (Clara) 理解用户自然语言输入，执行相应操作
 *
 * Clara 人格设定：
 * - 友好、专业、高效的通用助手
 * - 核心理念：每个问题都有解决方案
 * - 沟通风格：直接、友好、专业
 *
 * prompt 加载优先级：
 * 1. 从数据库加载 Clara 的 system_prompt
 * 2. 如果数据库没有，则使用 fallbackPrompt（硬编码的默认 prompt）
 *
 * @since 1.0.0
 */
public class ClaraIntent extends Intent {

    private static final Logger log = LoggerFactory.getLogger(ClaraIntent.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final ConversationManager conversationManager = new ConversationManager();
    private static final ResponseFormatter responseFormatter = new ResponseFormatter();

    /**
     * 默认的 fallback prompt - 当数据库中没有 Clara 配置时使用
     * 作为备份，不包含 CLI 特定功能
     */
    private static final String FALLBACK_CLARA_PROMPT =
        "你是一个友好、专业、高效的智能助手，名叫 Clara。\n" +
        "核心理念：每个问题都有解决方案，清晰沟通是成功的关键。\n" +
        "口头禅：\"我来帮你看看这个问题\"、\"这是一个很好的问题！\"";

    /**
     * CLI 扩展能力 - 追加到数据库 prompt 后面
     * 定义 CLI 模式下 Clara 可执行的操作
     */
    private static final String CLI_EXTENSION =
        "\n\n【CLI 操作能力】\n" +
        "在 CLI 模式下，你可以帮助用户执行以下操作：\n\n" +
        "1. 任务管理\n" +
        "   - 创建任务：\"创建任务 任务标题 [优先级 HIGH|MEDIUM|LOW]\"\n" +
        "   - 列出任务：\"列出任务 [-n 数量]\"\n" +
        "   - 完成任务：\"完成任务 任务 ID\"\n" +
        "   - 查看任务：\"查看任务 任务 ID\"\n\n" +
        "2. Swarm 团队\n" +
        "   - 创建团队：\"创建团队 团队名称\"\n" +
        "   - 列出团队：\"列出团队\"\n" +
        "   - 团队对话：\"团队对话 团队 ID 消息内容\"\n" +
        "   - 查看团队成员：\"查看团队成员 团队 ID\"\n\n" +
        "3. 技能/Skill\n" +
        "   - 列出技能：\"列出技能\"\n" +
        "   - 搜索技能：\"搜索技能 关键词\"\n\n" +
        "4. 工作流\n" +
        "   - 列出工作流：\"列出工作流\"\n" +
        "   - 启动工作流：\"启动工作流 工作流 ID\"\n" +
        "   - 查看工作流详情：\"查看工作流 工作流 ID\"\n" +
        "   - 删除工作流：\"删除工作流 工作流 ID\"\n\n" +
        "5. 工具调用\n" +
        "   - 列出工具：\"列出所有工具\"\n" +
        "   - 搜索工具：\"搜索工具 关键词\"\n" +
        "   - 执行工具：\"执行工具 工具名称 参数\"\n" +
        "   - 查看工具详情：\"查看工具 工具名称\"\n\n" +
        "6. 联网搜索\n" +
        "   - 当用户需要查询实时信息、新闻、最新资料时，使用联网搜索\n" +
        "   - 例如：\"搜索 Java 21 的新特性\"、\"查找 Spring Boot 3 的文档\"\n\n" +
        "7. 系统\n" +
        "   - 帮助：\"help\" 或 \"帮助\"\n" +
        "   - 退出：\"exit\" 或 \"退出\"\n\n" +
        "【理解用户意图】\n" +
        "当用户用自然语言描述需求时，你需要理解其意图并映射到上述操作。\n" +
        "例如：\n" +
        "- \"帮我创建一个任务\" → CREATE_TASK\n" +
        "- \"有哪些团队？\" → LIST_SWARM\n" +
        "- \"看看我的任务\" → LIST_TASK\n" +
        "- \"帮我搜索一下最新新闻\" → WEB_SEARCH\n" +
        "- \"运行 HTTP 请求工具\" → EXECUTE_TOOL\n\n" +
        "【动态工具使用】\n" +
        "当用户需要执行特定操作时，你可以动态调用合适的工具。\n" +
        "例如：\n" +
        "- \"发送一个 HTTP GET 请求到 api.example.com\" → 使用 http_get 工具\n" +
        "- \"读取文件内容\" → 使用 file_read 工具\n" +
        "- \"执行系统命令\" → 使用 system_command 工具\n\n" +
        "【输出格式】\n" +
        "分析用户输入后，返回以下 JSON 格式：\n" +
        "{\n" +
        "  \"intentType\": \"操作类型\",\n" +
        "  \"confidence\": 置信度 0.0-1.0,\n" +
        "  \"parameters\": { 相关参数 },\n" +
        "  \"reply\": \"给用户的友好回复\"\n" +
        "}\n\n" +
        "支持的意图类型：CREATE_TASK, LIST_TASK, COMPLETE_TASK, GET_TASK, CREATE_SWARM, LIST_SWARM, SWARM_CHAT, GET_SWARM_MEMBERS, SKILL_LIST, SKILL_SEARCH, WORKFLOW_LIST, WORKFLOW_START, WORKFLOW_GET, WORKFLOW_DELETE, TOOL_LIST, TOOL_SEARCH, EXECUTE_TOOL, GET_TOOL, WEB_SEARCH, HELP, EXIT, GENERAL\n\n" +
        "如果无法确定用户意图，返回 GENERAL 类型，并将原始输入放入 parameters.query。";

    private String intentType;
    private double confidence = 0.5;
    private Map<String, Object> parameters;
    private String reply;

    public ClaraIntent() {
    }

    public ClaraIntent(LLMServiceManager llmServiceManager) {
    }

    @Override
    public String getIntentName() {
        return "Clara";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        try {
            return executeWithSmartAgent(bridge);
        } catch (Exception e) {
            return Mono.just("Clara 处理请求时出错：" + e.getMessage());
        }
    }

    /**
     * 使用 SmartAgent 执行任务
     * SmartAgent 内部会调用 LLM 理解意图并执行相应操作
     *
     * @param bridge 服务桥接器
     * @return 执行结果
     */
    private Mono<Object> executeWithSmartAgent(ServiceBridge bridge) {
        if (bridge == null || rawInput == null) {
            return Mono.just("无法执行：服务桥接器或输入为空");
        }

        try {
            SmartAgent smartAgent = createTemporarySmartAgent(bridge);

            AgentTask task = new AgentTask(
                "cli-task-" + System.currentTimeMillis(),
                "CLARA_INTENT",
                "Clara 智能体意图",
                rawInput,
                buildTaskContext()
            );

            AgentResponse response = smartAgent.execute(task, buildConfig(bridge)).block();

            return Mono.just(formatSmartAgentResponse(response));

        } catch (NullPointerException e) {
            log.error("SmartAgent 执行失败：缺少必要的依赖 - {}", e.getMessage(), e);
            return Mono.just("Clara 暂时不可用（缺少必要组件），请使用基础命令或联系管理员");
        } catch (IllegalStateException e) {
            log.error("SmartAgent 执行失败：状态错误 - {}", e.getMessage(), e);
            return Mono.just("Clara 当前状态异常，正在尝试使用备用方案...");
        } catch (Exception e) {
            log.warn("SmartAgent 执行失败，降级到基础实现：{} - {}", e.getClass().getSimpleName(), e.getMessage());
            log.debug("SmartAgent 降级详情", e);

            return executeWithClara(bridge)
                .map(fallbackResult -> "[使用基础模式] " + (fallbackResult != null ? fallbackResult.toString() : "执行失败"));
        }
    }

    /**
     * 创建临时的 SmartAgent 实例
     * 使用 ServiceBridge 中提供的依赖
     *
     * @param bridge 服务桥接器
     * @return SmartAgent 实例
     */
    private SmartAgent createTemporarySmartAgent(ServiceBridge bridge) {
        // 从 AgentManager 获取已注册的默认 SmartAgent
        // 如果没有，则创建一个临时的
        var agentManager = bridge.getAgentManager();
        
        // 尝试获取已注册的 Clara 智能体
        var claraAgent = agentManager.getAgent("clara").block();
        if (claraAgent instanceof SmartAgent) {
            return (SmartAgent) claraAgent;
        }
        
        /**
         * 使用 Builder 模式构建临时 SmartAgent 实例
         * 必填参数：agentId="cli-clara", agentName="Clara-CLI", agentType="CLI_ASSISTANT"
         * 可选参数通过 ServiceBridge 提供的依赖注入
         */
        return new SmartAgent.Builder("cli-clara", "Clara-CLI", "CLI_ASSISTANT")
            .systemPrompt(getClaraSystemPrompt(bridge))
            .tools(new String[]{"task", "swarm", "skill", "workflow", "tool"})
            .skillExecutor(bridge.getSkillExecutor())
            .swarmService(bridge.getSwarmService())
            .taskListManager(bridge.getTaskListManager())
            .agentLoopFactory(null)
            .llmServiceManager(bridge.getLlmServiceManager())
            .build();
    }

    /**
     * 构建任务上下文
     * 包含会话历史、用户信息等
     *
     * @return 任务上下文 Map
     */
    private Map<String, Object> buildTaskContext() {
        Map<String, Object> context = new HashMap<>();
        context.put("source", "cli");
        context.put("intentType", intentType);
        context.put("confidence", confidence);
        context.put("parameters", parameters != null ? parameters : Map.of());
        return context;
    }

    /**
     * 构建执行配置
     *
     * @param bridge 服务桥接器
     * @return 配置 Map
     */
    private Map<String, Object> buildConfig(ServiceBridge bridge) {
        Map<String, Object> config = new HashMap<>();
        
        // 从 Session 获取 swarmId（如果有）
        try {
            var sessionBridge = bridge.getSessionBridge();
            if (sessionBridge != null && sessionBridge.getSessionManager() != null) {
                var session = sessionBridge.getSessionManager().getSession("cli-session").block();
                if (session != null) {
                    String swarmId = (String) session.getAttribute("swarmId");
                    if (swarmId != null && !swarmId.isEmpty()) {
                        config.put("swarmId", swarmId);
                    }
                }
            }
        } catch (Exception e) {
            // 忽略错误
        }
        
        return config;
    }

    /**
     * 格式化 SmartAgent 的响应结果
     * 将 AgentResponse 转换为友好的字符串输出
     *
     * @param response SmartAgent 返回的响应
     * @return 格式化后的字符串
     */
    private String formatSmartAgentResponse(AgentResponse response) {
        if (response == null) {
            return "Clara 执行失败：无响应";
        }

        if (!response.isSuccess()) {
            return "Clara 执行失败：" + (response.getErrorMessage() != null ? response.getErrorMessage() : "未知错误");
        }

        StringBuilder sb = new StringBuilder();

        // 提取响应数据
        Map<String, Object> responseData = response.getResponseData();
        if (responseData != null) {
            // 聊天模式下不输出 thinkingState（思考过程、当前活动、用户请求等）
            // 这些信息仅在 verbose 模式下通过日志查看

            // 输出内容
            Object output = responseData.get("output");
            if (output != null) {
                sb.append(output.toString());
            }

            // 添加团队沟通信息（如果有）
            Object teamCommunication = responseData.get("teamCommunication");
            if (teamCommunication != null && (Boolean) teamCommunication) {
                sb.append("\n[已同步到团队]");
            }
        }

        // 格式化 Markdown
        String result = sb.toString();
        return responseFormatter.formatMarkdown(result);
    }

    public Mono<Object> executeWithClara(ServiceBridge bridge) {
        if (bridge == null || rawInput == null) {
            return Mono.just("无法执行：服务桥接器或输入为空");
        }

        if ("GENERAL".equals(intentType) || intentType == null) {
            return callLLMToUnderstand(bridge);
        }

        try {
            Object rawResult = switch (intentType) {
                case "CREATE_TASK" -> executeCreateTask(bridge);
                case "LIST_TASK" -> executeListTask(bridge);
                case "COMPLETE_TASK" -> executeCompleteTask(bridge);
                case "GET_TASK" -> executeGetTask(bridge);
                case "CREATE_SWARM" -> executeCreateSwarm(bridge);
                case "LIST_SWARM" -> executeListSwarm(bridge);
                case "SWARM_CHAT" -> executeSwarmChat(bridge);
                case "GET_SWARM_MEMBERS" -> executeGetSwarmMembers(bridge);
                case "SKILL_LIST" -> executeSkillList(bridge);
                case "SKILL_SEARCH" -> executeSkillSearch(bridge);
                case "WORKFLOW_LIST" -> executeWorkflowList(bridge);
                case "WORKFLOW_START" -> executeWorkflowStart(bridge);
                case "WORKFLOW_GET" -> executeWorkflowGet(bridge);
                case "WORKFLOW_DELETE" -> executeWorkflowDelete(bridge);
                case "TOOL_LIST" -> executeToolList(bridge);
                case "TOOL_SEARCH" -> executeToolSearch(bridge);
                case "GET_TOOL" -> executeGetTool(bridge);
                case "EXECUTE_TOOL" -> executeTool(bridge);
                case "WEB_SEARCH" -> executeWebSearch(bridge);
                case "HELP" -> executeHelp(bridge);
                case "EXIT" -> "再见！";
                default -> executeGeneral();
            };
            if (rawResult instanceof Mono) {
                return ((Mono<?>) rawResult).map(obj -> (Object) obj);
            }
            return Mono.justOrEmpty(rawResult);
        } catch (Exception e) {
            return Mono.just("执行 " + intentType + " 时出错: " + e.getMessage());
        }
    }

    /**
     * 调用 LLM 理解用户意图
     */
    private Mono<Object> callLLMToUnderstand(ServiceBridge bridge) {
        if (bridge == null) {
            return Mono.just("服务桥接器不可用，无法调用 LLM");
        }

        var llmServiceManager = bridge.getLlmServiceManager();
        if (llmServiceManager == null) {
            return Mono.just("LLM 服务不可用，请检查配置");
        }

        try {
            var llmServiceOpt = llmServiceManager.getDefaultService();
            if (llmServiceOpt == null || llmServiceOpt.isEmpty()) {
                return Mono.just("没有可用的 LLM 服务，请检查配置");
            }
            var llmService = llmServiceOpt.get();

            String systemPrompt = getClaraSystemPrompt(bridge);

            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(systemPrompt));

            List<String> conversationHistory = conversationManager.getConversationHistory(bridge);
            if (!conversationHistory.isEmpty()) {
                messages.add(new SystemMessage("【最近对话历史】\n" + String.join("\n", conversationHistory) + "\n\n请根据上面的对话历史理解当前问题，特别注意代词（如'他'、'它'、'这个'等）可能指代历史中提到的人或事物。"));
            }

            messages.add(new UserMessage(rawInput));

            Mono<com.weiransoft.woagent.core.llm.LLMService.LLMResponse> responseMono =
                llmService.chat(messages);

            com.weiransoft.woagent.core.llm.LLMService.LLMResponse response = responseMono.block();

            if (response != null && response.success() && response.content() != null) {
                parseJsonResponse(this, response.content());

                conversationManager.saveConversationHistory(bridge, rawInput, response.content());

                if (intentType != null && !"GENERAL".equals(intentType)) {
                    return executeWithClara(bridge);
                } else {
                    String formattedReply = responseFormatter.formatMarkdown(reply != null ? reply : "我理解了你的输入，但需要更多信息来执行操作。");
                    return Mono.just("Clara: " + formattedReply);
                }
            } else {
                return Mono.just("Clara 暂时无法理解您的请求，请尝试用更具体的命令描述。");
            }
        } catch (Exception e) {
            return Mono.just("调用 LLM 时出错: " + e.getMessage());
        }
    }

    private Object executeCreateTask(ServiceBridge bridge) {
        String title = parameters != null ? (String) parameters.get("title") : null;
        if (title == null || title.isEmpty()) {
            // 从原始输入中提取任务标题
            title = extractTaskTitle(rawInput);
        }

        if (title == null || title.trim().isEmpty()) {
            return "错误：无法识别任务标题，请使用格式：创建任务：任务标题";
        }

        final String finalTitle = title.trim();
        TaskBridge taskBridge = bridge.getTaskBridge();
        String taskId = "task-" + UUID.randomUUID().toString().substring(0, 8);
        return taskBridge.updateTaskStatus(taskId,
            com.weiransoft.woagent.core.collaboration.TaskStatus.PENDING, "cli-user")
            .map(task -> "任务已创建: " + taskId + " - " + finalTitle);
    }

    /**
     * 从用户输入中提取任务标题
     * 支持多种格式：
     * - "创建任务：标题"
     * - "创建任务 标题"
     * - "创建一个任务：标题"
     */
    private String extractTaskTitle(String input) {
        if (input == null || input.trim().isEmpty()) {
            return null;
        }

        String cleaned = input.trim();

        // 匹配 "创建任务：标题" 或 "创建任务 标题"
        Pattern pattern1 = Pattern.compile("创建.*?任务[：:\\s]+(.+)");
        Matcher matcher1 = pattern1.matcher(cleaned);
        if (matcher1.find()) {
            String title = matcher1.group(1).trim();
            // 验证提取的标题是否合理（不为空且不包含无关内容）
            if (isValidTaskTitle(title)) {
                return title;
            }
        }

        // 匹配 "任务：标题"
        Pattern pattern2 = Pattern.compile("任务[：:\\s]+(.+)");
        Matcher matcher2 = pattern2.matcher(cleaned);
        if (matcher2.find()) {
            String title = matcher2.group(1).trim();
            if (isValidTaskTitle(title)) {
                return title;
            }
        }

        // 如果都不匹配，返回 null 而不是原始输入
        // 避免将整个命令作为任务标题
        return null;
    }

    /**
     * 验证任务标题是否合理
     *
     * @param title 任务标题
     * @return 是否合理
     */
    private boolean isValidTaskTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            return false;
        }

        // 标题长度限制（1-200 字符）
        if (title.length() > 200) {
            return false;
        }

        // 排除包含命令关键词的标题（可能是误提取）
        String lower = title.toLowerCase();
        String[] commandKeywords = {"创建", "列出", "删除", "完成", "查看", "help", "exit", "clear"};
        for (String keyword : commandKeywords) {
            if (lower.startsWith(keyword)) {
                return false;
            }
        }

        return true;
    }

    private Object executeListTask(ServiceBridge bridge) {
        int limit = 10;
        if (parameters != null && parameters.get("limit") != null) {
            limit = ((Number) parameters.get("limit")).intValue();
        }
        TaskBridge taskBridge = bridge.getTaskBridge();
        return taskBridge.listTasks(limit)
            .map(tasks -> {
                if (tasks.isEmpty()) {
                    return "暂无任务";
                }
                StringBuilder sb = new StringBuilder("任务列表:\n");
                for (var task : tasks) {
                    sb.append("  - ").append(task.getId()).append(": ").append(task.getTitle()).append("\n");
                }
                return sb.toString();
            });
    }

    private Object executeCompleteTask(ServiceBridge bridge) {
        if (parameters == null || parameters.get("taskId") == null) {
            return "请提供要完成的任务ID";
        }
        String taskId = parameters.get("taskId").toString();
        TaskBridge taskBridge = bridge.getTaskBridge();
        return taskBridge.updateTaskStatus(taskId,
            com.weiransoft.woagent.core.collaboration.TaskStatus.COMPLETED, "cli-user")
            .map(task -> "任务已完成: " + taskId);
    }

    private Object executeGetTask(ServiceBridge bridge) {
        if (parameters == null || parameters.get("taskId") == null) {
            return "请提供任务ID";
        }
        String taskId = parameters.get("taskId").toString();
        TaskBridge taskBridge = bridge.getTaskBridge();
        return taskBridge.getTask(taskId)
            .map(task -> "任务详情:\n  ID: " + task.getId() + "\n  标题: " + task.getTitle() + "\n  状态: " + task.getStatus())
            .defaultIfEmpty("未找到任务: " + taskId);
    }

    private Object executeCreateSwarm(ServiceBridge bridge) {
        String name = parameters != null ? (String) parameters.get("name") : null;
        if (name == null || name.isEmpty()) {
            name = rawInput;
        }
        final String finalName = name;
        SwarmBridge swarmBridge = bridge.getSwarmBridge();
        String swarmId = "swarm-" + UUID.randomUUID().toString().substring(0, 8);
        return swarmBridge.createSwarm(swarmId, finalName, "由 CLI 创建")
            .map(swarm -> "团队已创建: " + swarm.getSwarmId() + " - " + finalName);
    }

    private Object executeListSwarm(ServiceBridge bridge) {
        SwarmBridge swarmBridge = bridge.getSwarmBridge();
        return swarmBridge.listSwarms()
            .map(swarms -> {
                if (swarms.isEmpty()) {
                    return "暂无团队";
                }
                StringBuilder sb = new StringBuilder("团队列表:\n");
                for (var swarm : swarms) {
                    sb.append("  - ").append(swarm.getSwarmId()).append(": ").append(swarm.getName()).append("\n");
                }
                return sb.toString();
            });
    }

    private Object executeSwarmChat(ServiceBridge bridge) {
        if (parameters == null || parameters.get("swarmId") == null || parameters.get("message") == null) {
            return "请提供团队ID和消息内容";
        }
        String swarmId = parameters.get("swarmId").toString();
        String message = parameters.get("message").toString();
        SwarmBridge swarmBridge = bridge.getSwarmBridge();
        return swarmBridge.sendMessage(swarmId, message, "cli-user")
            .map(msg -> "消息已发送: " + msg.getContent());
    }

    private Object executeGetSwarmMembers(ServiceBridge bridge) {
        if (parameters == null || parameters.get("swarmId") == null) {
            return "请提供团队ID";
        }
        String swarmId = parameters.get("swarmId").toString();
        SwarmBridge swarmBridge = bridge.getSwarmBridge();
        return swarmBridge.getSwarmMembers(swarmId)
            .map(members -> {
                if (members.isEmpty()) {
                    return "团队暂无成员";
                }
                StringBuilder sb = new StringBuilder("团队成员:\n");
                for (String member : members) {
                    sb.append("  - ").append(member).append("\n");
                }
                return sb.toString();
            });
    }

    private Object executeSkillList(ServiceBridge bridge) {
        SkillBridge skillBridge = bridge.getSkillBridge();
        return skillBridge.listInstalledSkills()
            .map(skills -> {
                if (skills.isEmpty()) {
                    return "暂无技能";
                }
                StringBuilder sb = new StringBuilder("技能列表:\n");
                for (var skill : skills) {
                    sb.append("  - ").append(skill.getName()).append(": ").append(skill.getDescription()).append("\n");
                }
                return sb.toString();
            });
    }

    private Object executeSkillSearch(ServiceBridge bridge) {
        String keyword = parameters != null ? (String) parameters.get("keyword") : null;
        if (keyword == null || keyword.isEmpty()) {
            keyword = rawInput;
        }
        SkillBridge skillBridge = bridge.getSkillBridge();
        return skillBridge.searchSkills(keyword)
            .map(skills -> {
                if (skills.isEmpty()) {
                    return "未找到匹配的技能";
                }
                StringBuilder sb = new StringBuilder("搜索结果:\n");
                for (var skill : skills) {
                    sb.append("  - ").append(skill.getName()).append(": ").append(skill.getDescription()).append("\n");
                }
                return sb.toString();
            });
    }

    private Object executeWorkflowList(ServiceBridge bridge) {
        return bridge.getWorkflowBridge().listWorkflows()
            .map(workflows -> {
                if (workflows == null || workflows.isEmpty()) {
                    return "暂无可用工作流";
                }
                return workflows;
            });
    }

    private Object executeWorkflowStart(ServiceBridge bridge) {
        if (parameters == null || parameters.get("workflowId") == null) {
            return "请提供要启动的工作流ID";
        }
        String workflowId = parameters.get("workflowId").toString();
        return bridge.getWorkflowBridge().startWorkflow(workflowId)
            .map(result -> "工作流已启动: " + workflowId);
    }

    private Object executeHelp(ServiceBridge bridge) {
        HelpIntent helpIntent = new HelpIntent();
        helpIntent.setRawInput(rawInput);
        return helpIntent.execute(bridge);
    }

    /**
     * 执行联网搜索
     * 直接使用 WebSearchTool 进行网络搜索获取实时信息
     */
    private Object executeWebSearch(ServiceBridge bridge) {
        String query = parameters != null ? (String) parameters.get("query") : null;
        if (query == null || query.isEmpty()) {
            query = rawInput;
        }
        
        // 直接使用 WebSearchTool 执行搜索
        final String searchQuery = query;
        Map<String, Object> toolParams = Map.of("query", searchQuery);
        String userId = "cli-user";
        
        return bridge.getToolBridge().executeTool("web_search", toolParams, userId)
            .map(result -> {
                if (result.isSuccess()) {
                    return "联网搜索结果:\n" + result.getOutput();
                } else {
                    return "搜索失败：" + result.getError();
                }
            })
            .onErrorResume(e -> {
                // 如果工具执行失败，降级到 LLM 回答
                return Mono.just("联网搜索暂时不可用，但我可以基于已有知识回答你的问题：" + searchQuery);
            });
    }

    /**
     * 查看工作流详情
     */
    private Object executeWorkflowGet(ServiceBridge bridge) {
        if (parameters == null || parameters.get("templateName") == null) {
            return "请提供工作流模板名称";
        }
        String templateName = parameters.get("templateName").toString();
        return bridge.getWorkflowBridge().getWorkflow(templateName)
            .map(result -> result);
    }

    /**
     * 删除工作流
     */
    private Object executeWorkflowDelete(ServiceBridge bridge) {
        if (parameters == null || parameters.get("templateName") == null) {
            return "请提供工作流模板名称";
        }
        String templateName = parameters.get("templateName").toString();
        return bridge.getWorkflowBridge().deleteWorkflow(templateName)
            .map(result -> result);
    }

    /**
     * 列出所有工具
     */
    private Object executeToolList(ServiceBridge bridge) {
        return bridge.getToolBridge().listTools()
            .collectList()
            .map(tools -> {
                if (tools.isEmpty()) {
                    return "暂无可用工具";
                }
                StringBuilder sb = new StringBuilder("可用工具列表:\n");
                for (var tool : tools) {
                    sb.append("  • ").append(tool.getName())
                      .append(": ").append(tool.getDescription())
                      .append(" (分类：").append(tool.getCategory()).append(")\n");
                }
                return sb.toString();
            });
    }

    /**
     * 搜索工具
     */
    private Object executeToolSearch(ServiceBridge bridge) {
        String keyword = parameters != null ? (String) parameters.get("keyword") : null;
        if (keyword == null || keyword.isEmpty()) {
            keyword = rawInput;
        }
        return bridge.getToolBridge().searchTools(keyword)
            .collectList()
            .map(tools -> {
                if (tools.isEmpty()) {
                    return "未找到匹配的工具";
                }
                StringBuilder sb = new StringBuilder("搜索结果:\n");
                for (var tool : tools) {
                    sb.append("  • ").append(tool.getName())
                      .append(": ").append(tool.getDescription())
                      .append(" (分类：").append(tool.getCategory()).append(")\n");
                }
                return sb.toString();
            });
    }

    /**
     * 查看工具详情
     */
    private Object executeGetTool(ServiceBridge bridge) {
        String toolName = parameters != null ? (String) parameters.get("toolName") : null;
        if (toolName == null || toolName.isEmpty()) {
            return "请提供工具名称";
        }
        return bridge.getToolBridge().getTool(toolName)
            .map(tool -> {
                StringBuilder sb = new StringBuilder("工具详情:\n");
                sb.append("  名称：").append(tool.getName()).append("\n");
                sb.append("  描述：").append(tool.getDescription()).append("\n");
                sb.append("  分类：").append(tool.getCategory()).append("\n");
                sb.append("  版本：").append(tool.getVersion()).append("\n");
                if (tool.getParameters() != null && !tool.getParameters().isEmpty()) {
                    sb.append("  参数:\n");
                    for (var param : tool.getParameters()) {
                        sb.append("    - ").append(param.getName())
                          .append(": ").append(param.getDescription())
                          .append(" (类型：").append(param.getType()).append(")\n");
                    }
                }
                return sb.toString();
            })
            .defaultIfEmpty("未找到工具：" + toolName);
    }

    /**
     * 执行工具
     */
    private Object executeTool(ServiceBridge bridge) {
        String toolName = parameters != null ? (String) parameters.get("toolName") : null;
        if (toolName == null || toolName.isEmpty()) {
            return "请提供要执行的工具名称";
        }
        
        @SuppressWarnings("unchecked")
        Map<String, Object> toolParams = parameters != null ? 
            (Map<String, Object>) parameters.get("toolParams") : null;
        
        if (toolParams == null) {
            toolParams = new HashMap<>();
        }
        
        String userId = "cli-user";
        
        return bridge.getToolBridge().executeTool(toolName, toolParams, userId)
            .map(result -> {
                if (result.isSuccess()) {
                    return "工具执行成功:\n" + result.getOutput() + 
                           "\n执行时间：" + result.getExecutionTimeMs() + "ms";
                } else {
                    return "工具执行失败：" + result.getError();
                }
            })
            .onErrorResume(e -> Mono.just("工具执行异常：" + e.getMessage()));
    }

    private Object executeGeneral() {
        return "Clara 收到消息: " + rawInput + "\n\n我来帮你看看这个问题！作为智能助手，我可以帮你管理任务、团队、技能和工作流。输入 'help' 查看所有可用命令。";
    }

    /**
     * 从数据库获取 Clara 的 system prompt
     * 优先从数据库加载，如果数据库中没有，则使用 fallback prompt
     *
     * @param serviceBridge 服务桥接器
     * @return Clara 的 system prompt
     */
    private String getClaraSystemPrompt(ServiceBridge serviceBridge) {
        try {
            if (serviceBridge != null && serviceBridge.getAgentTemplateService() != null) {
                var templateService = serviceBridge.getAgentTemplateService();

                // 从数据库查询 Clara 模板
                var templates = templateService.getTemplatesByType("cli").collectList().block();

                if (templates != null && !templates.isEmpty()) {
                    // 查找 Clara 相关的模板
                    for (var template : templates) {
                        if ("clara".equalsIgnoreCase(template.getName()) ||
                            "Clara".equals(template.getName()) ||
                            "CLI Assistant".equals(template.getName())) {

                            String dbPrompt = template.getSystemPrompt();
                            if (dbPrompt != null && !dbPrompt.isEmpty()) {
                                // 数据库有配置，返回数据库 prompt + CLI 扩展
                                return dbPrompt + CLI_EXTENSION;
                            }
                        }
                    }

                    // 如果没找到 Clara，找第一个 CLI 模板
                    var firstTemplate = templates.get(0);
                    String dbPrompt = firstTemplate.getSystemPrompt();
                    if (dbPrompt != null && !dbPrompt.isEmpty()) {
                        return dbPrompt + CLI_EXTENSION;
                    }
                }
            }
        } catch (Exception e) {
            // 数据库查询失败，使用 fallback
            System.err.println("从数据库加载 Clara prompt 失败，使用 fallback: " + e.getMessage());
        }

        // 使用 fallback prompt
        return FALLBACK_CLARA_PROMPT + CLI_EXTENSION;
    }

    /**
     * 使用 LLM (Clara) 理解用户意图
     * 优先从数据库加载 Clara 的 prompt
     *
     * @param userInput 用户输入
     * @param llmService LLM 服务
     * @param serviceBridge 服务桥接器（用于获取数据库中的 prompt）
     * @return 意图识别结果
     */
    public static ClaraIntent parseFromLLM(String userInput, LLMService llmService, ServiceBridge serviceBridge) {
        ClaraIntent intent = new ClaraIntent();

        if (llmService == null) {
            intent.intentType = "GENERAL";
            intent.parameters = Map.of("query", userInput);
            return intent;
        }

        try {
            // 获取 Clara 的 system prompt（优先从数据库，fallback 到硬编码）
            String systemPrompt = new ClaraIntent().getClaraSystemPrompt(serviceBridge);

            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(systemPrompt));
            messages.add(new UserMessage(userInput));

            Mono<com.weiransoft.woagent.core.llm.LLMService.LLMResponse> responseMono =
                llmService.chat(messages);

            com.weiransoft.woagent.core.llm.LLMService.LLMResponse response = responseMono.block();

            if (response != null && response.success() && response.content() != null) {
                parseJsonResponse(intent, response.content());
            } else {
                intent.intentType = "GENERAL";
                intent.parameters = Map.of("query", userInput);
            }
        } catch (Exception e) {
            intent.intentType = "GENERAL";
            intent.parameters = Map.of("query", userInput);
        }

        return intent;
    }

    private static void parseJsonResponse(ClaraIntent intent, String jsonResponse) {
        try {
            // 尝试提取 JSON 部分（LLM 可能返回带有额外文本的响应）
            String jsonPart = extractJsonFromResponse(jsonResponse);

            // 使用 Jackson 解析 JSON
            JsonNode rootNode = objectMapper.readTree(jsonPart);

            // 解析 intentType
            if (rootNode.has("intentType")) {
                intent.intentType = rootNode.get("intentType").asText("GENERAL");
            } else {
                intent.intentType = "GENERAL";
            }

            // 解析 confidence
            if (rootNode.has("confidence")) {
                intent.confidence = rootNode.get("confidence").asDouble(0.5);
            }

            // 解析 parameters
            if (rootNode.has("parameters")) {
                JsonNode paramsNode = rootNode.get("parameters");
                @SuppressWarnings("unchecked")
                Map<String, Object> params = objectMapper.convertValue(paramsNode, Map.class);
                intent.parameters = params;
            }

            // 解析 reply
            if (rootNode.has("reply")) {
                intent.reply = rootNode.get("reply").asText();
            } else {
                // 如果没有 reply 字段，使用整个响应作为 reply
                intent.reply = jsonResponse.trim();
            }

        } catch (JsonProcessingException e) {
            // JSON 解析失败，尝试使用正则表达式作为降级方案
            log.warn("JSON 解析失败，使用正则表达式降级方案: {}", e.getMessage());
            parseJsonResponseWithRegex(intent, jsonResponse);
        } catch (Exception e) {
            // 完全失败，将整个响应视为自然语言回复
            log.warn("解析响应失败: {}", e.getMessage());
            intent.intentType = "GENERAL";
            intent.parameters = Map.of("query", intent.rawInput != null ? intent.rawInput : "");
            intent.reply = jsonResponse.trim();
        }
    }

    /**
     * 从响应中提取 JSON 部分
     * LLM 可能返回 "这是结果：{...}" 这样的格式
     */
    private static String extractJsonFromResponse(String response) {
        // 查找第一个 { 和最后一个 }
        int firstBrace = response.indexOf('{');
        int lastBrace = response.lastIndexOf('}');

        if (firstBrace != -1 && lastBrace != -1 && firstBrace < lastBrace) {
            return response.substring(firstBrace, lastBrace + 1);
        }

        return response;
    }

    /**
     * 使用正则表达式解析 JSON（降级方案）
     */
    private static void parseJsonResponseWithRegex(ClaraIntent intent, String jsonResponse) {
        try {
            Pattern intentTypePattern = Pattern.compile("\"intentType\"\\s*:\\s*\"(\\w+)\"");
            Matcher intentTypeMatcher = intentTypePattern.matcher(jsonResponse);
            if (intentTypeMatcher.find()) {
                intent.intentType = intentTypeMatcher.group(1);
            } else {
                intent.intentType = "GENERAL";
            }

            Pattern confidencePattern = Pattern.compile("\"confidence\"\\s*:\\s*([\\d.]+)");
            Matcher confidenceMatcher = confidencePattern.matcher(jsonResponse);
            if (confidenceMatcher.find()) {
                intent.confidence = Double.parseDouble(confidenceMatcher.group(1));
            }

            Pattern paramsPattern = Pattern.compile("\"parameters\"\\s*:\\s*\\{([^}]+)\\}");
            Matcher paramsMatcher = paramsPattern.matcher(jsonResponse);
            if (paramsMatcher.find()) {
                intent.parameters = parseParametersWithRegex(paramsMatcher.group(1));
            }

            Pattern replyPattern = Pattern.compile("\"reply\"\\s*:\\s*\"([^\"]+)\"");
            Matcher replyMatcher = replyPattern.matcher(jsonResponse);
            if (replyMatcher.find()) {
                intent.reply = replyMatcher.group(1);
            } else {
                intent.reply = jsonResponse.trim();
            }

        } catch (Exception e) {
            intent.intentType = "GENERAL";
            intent.parameters = Map.of("query", intent.rawInput != null ? intent.rawInput : "");
            intent.reply = jsonResponse.trim();
        }
    }

    /**
     * 使用正则表达式解析参数（降级方案）
     */
    private static Map<String, Object> parseParametersWithRegex(String paramsString) {
        Map<String, Object> params = new HashMap<>();

        Pattern paramPattern = Pattern.compile("\"(\\w+)\"\\s*:\\s*(?:\"([^\"]*)\"|([\\d.]+))");
        Matcher matcher = paramPattern.matcher(paramsString);

        while (matcher.find()) {
            String key = matcher.group(1);
            String value = matcher.group(2);
            if (value == null) {
                value = matcher.group(3);
            }
            if (value != null) {
                params.put(key, value);
            }
        }

        return params;
    }

    public String getIntentType() {
        return intentType;
    }

    public void setIntentType(String intentType) {
        this.intentType = intentType;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

}