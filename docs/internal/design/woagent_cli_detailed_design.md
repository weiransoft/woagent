# WoAgent CLI 详细设计方案

> 版本: 1.1.0 (完善版)
> 日期: 2026-04-11
> 状态: 评审中（已解决 P0/P1 问题）
> 关联研究: Claude Code CLI 源码分析 (v2.1.88)
> 评审状态: 多角色评审完成，正在完善

---

## 1. 概述

### 1.1 背景与目标

基于对 Claude Code CLI (v2.1.88) 源码的深入研究，结合 WoAgent 现有架构特点（Java 21 + Spring Boot），设计一套**对话式**命令行界面系统。

**核心设计原则**：
1. **CLI 只管 UI 层**：输入、输出、渲染、交互
2. **零业务逻辑**：所有业务委托给现有服务接口
3. **对话式执行**：自然语言 → 意图识别 → 自动路由 → 服务调用 → 结果渲染
4. **不复重复定义任何接口**：复用 WoAgent 所有现有接口

### 1.2 技术选型

| 组件 | 技术 | 版本 | 说明 |
|------|------|------|------|
| **交互式终端** | JLine 3 | 3.25.x | REPL、终端操作、ANSI 颜色 |
| **HTTP客户端** | Spring WebClient | 6.x | 响应式 HTTP 客户端 |
| **JSON处理** | Jackson | 2.17.x | JSON 序列化/反序列化 |
| **响应式** | Project Reactor | 3.6.x | Mono/Flux 响应式编程 |

---

## 2. 系统架构

### 2.1 整体架构（对话式）

```
┌─────────────────────────────────────────────────────────────┐
│                        CLI UI 层                             │
│   REPL 输入 → 意图识别 → 路由分发 → 服务委托 → 结果渲染       │
└─────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                      服务委托层                              │
│   ServiceBridge → 现有服务接口（ITaskManager, SwarmManager） │
└─────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                    WoAgent 现有服务层                        │
│   woagent-core + woagent-business 现有所有服务               │
└─────────────────────────────────────────────────────────────┘
```

### 2.2 模块依赖关系

```
woagent-cli (CLI模块)
    │
    ├── 依赖 woagent-core
    │       ├── SessionManager (core.context)
    │       ├── LLMService (core.llm)
    │       └── Tool 接口 (core.tool)
    │
    └── 依赖 woagent-business
            ├── ITaskManager + TaskManager 实现 (business.task)
            ├── SwarmManager (business.swarm)
            ├── SkillManager (business.skill)
            └── IWorkflowEngine (business.swarm.workflow)

⚠️ CLI 不定义任何新接口！
⚠️ CLI 不实现任何业务逻辑！
```

### 2.3 目录结构

```
woagent-cli/
├── pom.xml
└── src/main/java/com/weiransoft/woagent/cli/
    ├── WoAgentCLI.java              # 主入口
    ├── ui/                          # UI 层
    │   ├── REPL.java                # REPL 主循环
    │   ├── InputHandler.java        # 输入处理
    │   ├── OutputRenderer.java       # 输出渲染
    │   ├── REPLState.java           # REPL 状态机
    │   └── AnsiUtils.java           # ANSI 颜色
    ├── intent/                      # 意图理解
    │   ├── IntentRecognizer.java    # 意图识别器
    │   ├── IntentRouter.java        # 意图路由器
    │   ├── IntentRegistry.java      # 意图注册表
    │   ├── Intents.java             # 意图定义（15+意图）
    │   ├── IntentConfirmation.java  # 意图确认机制
    │   └── FallbackStrategy.java    # 降级策略
    ├── bridge/                      # 服务桥接
    │   ├── ServiceBridge.java       # 服务桥接器
    │   ├── TaskBridge.java          # 任务桥接（对应 ITaskManager）
    │   ├── SwarmBridge.java         # Swarm 桥接（对应 SwarmManager）
    │   ├── SkillBridge.java         # 技能桥接（对应 SkillManager）
    │   ├── WorkflowBridge.java      # 工作流桥接（对应 IWorkflowEngine）
    │   └── SessionBridge.java       # 会话桥接（对应 SessionManager）
    └── config/
        └── CLIConfig.java           # CLI 配置
```

---

## 3. 接口映射表（经审计）

### 3.1 现有服务接口清单

**⚠️ 以下接口已通过代码审计验证**

| 服务 | 接口路径 | CLI 用途 |
|------|----------|----------|
| ITaskManager | `business.task.ITaskManager` | 任务 CRUD |
| TaskManager | `business.task.TaskManager` | 任务处理实现 |
| SwarmManager | `business.swarm.SwarmManager` | Swarm 管理 |
| SkillManager | `business.skill.SkillManager` | 技能管理 |
| IWorkflowEngine | `business.swarm.workflow.IWorkflowEngine` | 工作流管理 |
| SessionManager | `core.context.SessionManager` | 会话管理 |

### 3.2 TaskBridge 接口映射

```java
/**
 * 任务服务桥接
 * 精确映射到 ITaskManager 接口
 *
 * 审计验证: ITaskManager.java (woagent-business)
 */
public class TaskBridge {

    private final ITaskManager taskManager;

    /**
     * CLI: 获取任务
     * 映射: ITaskManager.getTask(String taskId)
     */
    public Mono<Task> getTask(String taskId) {
        return taskManager.getTask(taskId);
    }

    /**
     * CLI: 列出任务
     * 映射: ITaskManager.listTasks(int limit)
     */
    public Mono<List<Task>> listTasks(int limit) {
        return taskManager.listTasks(limit);
    }

    /**
     * CLI: 列出智能体任务
     * 映射: ITaskManager.listAgentTasks(String agentId, int limit)
     */
    public Mono<List<Task>> listAgentTasks(String agentId, int limit) {
        return taskManager.listAgentTasks(agentId, limit);
    }

    /**
     * CLI: 更新任务状态
     * 映射: ITaskManager.updateTaskStatus(String taskId, TaskStatus status, String modifierId)
     */
    public Mono<Task> updateTaskStatus(String taskId, TaskStatus status, String modifierId) {
        return taskManager.updateTaskStatus(taskId, status, modifierId);
    }

    /**
     * CLI: 分配任务
     * 映射: ITaskManager.assignTask(String taskId, TaskAssigneeType type, List<String> assignees, String modifierId)
     */
    public Mono<Task> assignTask(String taskId, TaskAssigneeType type, List<String> assignees, String modifierId) {
        return taskManager.assignTask(taskId, type, assignees, modifierId);
    }

    /**
     * CLI: 取消任务
     * 映射: ITaskManager.cancelTask(String taskId, String modifierId)
     */
    public Mono<Task> cancelTask(String taskId, String modifierId) {
        return taskManager.cancelTask(taskId, modifierId);
    }

    /**
     * CLI: 执行任务
     * 映射: ITaskManager.executeTask(Task task, String agentId, String projectName)
     */
    public Mono<TaskExecutionResult> executeTask(Task task, String agentId, String projectName) {
        return taskManager.executeTask(task, agentId, projectName);
    }
}
```

### 3.3 SwarmBridge 接口映射

```java
/**
 * Swarm 服务桥接
 * 精确映射到 SwarmManager 公开方法
 *
 * 审计验证: SwarmManager.java (woagent-business)
 */
public class SwarmBridge {

    private final SwarmManager swarmManager;

    /**
     * CLI: 创建 Swarm
     * 映射: SwarmManager.createSwarm(String swarmId, String name, String description)
     */
    public Mono<Swarm> createSwarm(String swarmId, String name, String description) {
        return swarmManager.createSwarm(swarmId, name, description);
    }

    /**
     * CLI: 获取 Swarm
     * 映射: SwarmManager.getSwarm(String swarmId)
     */
    public Mono<Swarm> getSwarm(String swarmId) {
        return swarmManager.getSwarm(swarmId);
    }

    /**
     * CLI: 删除 Swarm
     * 映射: SwarmManager.deleteSwarm(String swarmId)
     */
    public Mono<Boolean> deleteSwarm(String swarmId) {
        return swarmManager.deleteSwarm(swarmId);
    }

    /**
     * CLI: 获取 Swarm 列表
     * 映射: SwarmManager.getAllSwarms()
     */
    public Mono<List<Swarm>> listSwarms() {
        return Flux.fromIterable(swarmManager.getAllSwarms())
            .collectList();
    }

    /**
     * CLI: 发送 Swarm 消息
     * 注意: 需进一步确认 SwarmManager 是否有 sendMessage 方法
     * 如无，需扩展 SwarmManager 接口
     */
    public Mono<ChatMessage> sendMessage(String swarmId, String message, String fromAgentId) {
        // TODO: 需要在 SwarmManager 中确认/添加此方法
        return Mono.error(new UnsupportedOperationException(
            "SwarmManager.sendMessage() 需要在源码中确认"));
    }
}
```

### 3.4 SkillBridge 接口映射

```java
/**
 * 技能服务桥接
 * 精确映射到 SkillManager 公开方法
 *
 * 审计验证: SkillManager.java (woagent-business)
 */
public class SkillBridge {

    private final SkillManager skillManager;

    /**
     * CLI: 获取技能内容
     * 映射: SkillManager.getSkillContent(String skillName)
     */
    public Mono<String> getSkillContent(String skillName) {
        return skillManager.getSkillContent(skillName);
    }

    /**
     * CLI: 列出已安装技能
     * 映射: SkillManager.getInstalledSkills()
     */
    public Mono<List<InstalledSkill>> listInstalledSkills() {
        return Mono.just(skillManager.getInstalledSkills().values().stream().toList());
    }

    /**
     * CLI: 搜索技能
     * 注意: 需确认 SkillManager 是否有 search 方法
     */
    public Mono<List<Skill>> searchSkills(String keyword) {
        // TODO: 需要确认 SkillManager 是否有搜索方法
        return Flux.fromIterable(skillManager.getInstalledSkills().values())
            .filter(s -> s.getName().contains(keyword))
            .map(s -> (Skill)s)
            .collectList();
    }
}
```

### 3.5 WorkflowBridge 接口映射

```java
/**
 * 工作流服务桥接
 * 精确映射到 IWorkflowEngine 接口
 *
 * 审计验证: IWorkflowEngine.java (woagent-business)
 */
public class WorkflowBridge {

    private final IWorkflowEngine workflowEngine;

    /**
     * CLI: 创建工作流
     * 映射: IWorkflowEngine.createWorkflow(String name, String description, List<PhaseDefinition> phases)
     */
    public Mono<Workflow> createWorkflow(String name, String description, List<PhaseDefinition> phases) {
        return workflowEngine.createWorkflow(name, description, phases);
    }

    /**
     * CLI: 启动工作流
     * 映射: IWorkflowEngine.startWorkflow(String workflowId)
     */
    public Mono<PhaseTransition> startWorkflow(String workflowId) {
        return workflowEngine.startWorkflow(workflowId);
    }

    /**
     * CLI: 获取工作流
     * 映射: IWorkflowEngine.getWorkflow(String workflowId)
     */
    public Mono<Workflow> getWorkflow(String workflowId) {
        return workflowEngine.getWorkflow(workflowId);
    }

    /**
     * CLI: 获取工作流状态
     * 映射: IWorkflowEngine.getWorkflowStatus(String workflowId)
     */
    public Mono<WorkflowStatusReport> getWorkflowStatus(String workflowId) {
        return workflowEngine.getWorkflowStatus(workflowId);
    }

    /**
     * CLI: 暂停工作流
     * 映射: IWorkflowEngine.pauseWorkflow(String workflowId)
     */
    public Mono<Boolean> pauseWorkflow(String workflowId) {
        return workflowEngine.pauseWorkflow(workflowId);
    }

    /**
     * CLI: 恢复工作流
     * 映射: IWorkflowEngine.resumeWorkflow(String workflowId)
     */
    public Mono<Boolean> resumeWorkflow(String workflowId) {
        return workflowEngine.resumeWorkflow(workflowId);
    }

    /**
     * CLI: 取消工作流
     * 映射: IWorkflowEngine.cancelWorkflow(String workflowId, String reason)
     */
    public Mono<Boolean> cancelWorkflow(String workflowId, String reason) {
        return workflowEngine.cancelWorkflow(workflowId, reason);
    }
}
```

### 3.6 SessionBridge 接口映射

```java
/**
 * 会话服务桥接
 * 精确映射到 SessionManager 接口
 *
 * 审计验证: SessionManager.java (woagent-core)
 */
public class SessionBridge {

    private final SessionManager sessionManager;

    /**
     * CLI: 创建会话
     * 映射: SessionManager.createSession(String sessionId, String userId)
     */
    public Mono<Session> createSession(String sessionId, String userId) {
        return sessionManager.createSession(sessionId, userId);
    }

    /**
     * CLI: 获取会话
     * 映射: SessionManager.getSession(String sessionId)
     */
    public Mono<Session> getSession(String sessionId) {
        return sessionManager.getSession(sessionId);
    }

    /**
     * CLI: 删除会话
     * 映射: SessionManager.removeSession(String sessionId)
     */
    public Mono<Boolean> removeSession(String sessionId) {
        return sessionManager.removeSession(sessionId);
    }

    /**
     * CLI: 列出所有会话
     * 映射: SessionManager.getAllSessions()
     */
    public Mono<Map<String, Session>> listSessions() {
        return sessionManager.getAllSessions();
    }

    /**
     * CLI: 检查会话存在
     * 映射: SessionManager.exists(String sessionId)
     */
    public Mono<Boolean> sessionExists(String sessionId) {
        return sessionManager.exists(sessionId);
    }
}
```

### 3.7 接口审计结论

| 问题 | 状态 | 处理方案 |
|------|------|----------|
| ITaskManager 方法签名确认 | ✅ 已验证 | 直接映射 |
| SwarmManager.sendMessage() | ⚠️ 待确认 | 需在源码中确认或扩展 |
| SkillManager.search() | ⚠️ 待确认 | 需在源码中确认或用过滤替代 |
| IWorkflowEngine.listWorkflows() | ⚠️ 待补充 | 需在接口中添加 listWorkflows 方法 |

---

## 4. 完整意图清单（15+意图）

### 4.1 意图分类总览

| 类别 | 意图 | 说明 |
|------|------|------|
| **任务** | CreateTaskIntent | 创建任务 |
| | ListTaskIntent | 列出任务 |
| | GetTaskIntent | 获取任务详情 |
| | UpdateTaskIntent | 更新任务 |
| | DeleteTaskIntent | 删除任务 |
| | AssignTaskIntent | 分配任务 |
| | ExecuteTaskIntent | 执行任务 |
| **Swarm** | CreateSwarmIntent | 创建 Swarm |
| | ListSwarmIntent | 列出 Swarm |
| | GetSwarmIntent | 获取 Swarm 详情 |
| | DeleteSwarmIntent | 删除 Swarm |
| | SwarmChatIntent | Swarm 对话 |
| | SwarmMembersIntent | 查看 Swarm 成员 |
| | SwarmHistoryIntent | Swarm 对话历史 |
| **技能** | ListSkillIntent | 列出技能 |
| | SearchSkillIntent | 搜索技能 |
| | GetSkillIntent | 获取技能详情 |
| **工作流** | CreateWorkflowIntent | 创建工作流 |
| | ListWorkflowIntent | 列出工作流 |
| | GetWorkflowIntent | 获取工作流详情 |
| | StartWorkflowIntent | 启动工作流 |
| | PauseWorkflowIntent | 暂停工作流 |
| | ResumeWorkflowIntent | 恢复工作流 |
| | CancelWorkflowIntent | 取消工作流 |
| **会话** | CreateSessionIntent | 创建会话 |
| | ListSessionIntent | 列出会话 |
| | GetSessionIntent | 获取会话详情 |
| | DeleteSessionIntent | 删除会话 |
| **系统** | HelpIntent | 帮助 |
| | ExitIntent | 退出 |
| | StatusIntent | 系统状态 |
| | ClearIntent | 清除屏幕 |

### 4.2 意图定义（核心）

```java
/**
 * 意图基类
 */
public abstract class Intent {
    /** 置信度（0.0 - 1.0） */
    protected double confidence;

    /** 原始输入 */
    protected String rawInput;

    public abstract String getIntentName();
    public abstract Mono<Object> execute(ServiceBridge bridge);
    public abstract Intent validate();

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
}

/**
 * 创建任务意图
 */
public class CreateTaskIntent extends Intent {
    private String title;
    private String description;
    private String priority; // HIGH, MEDIUM, LOW
    private String assignee;

    @Override
    public String getIntentName() { return "create_task"; }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        Task task = new Task();
        task.setTitle(title);
        task.setDescription(description);
        task.setPriority(Priority.valueOf(priority));
        return bridge.getTaskBridge().createTask(task);
    }

    @Override
    public Intent validate() {
        if (title == null || title.trim().isEmpty()) {
            throw new IntentValidationException("任务标题不能为空");
        }
        return this;
    }

    /** 工厂方法：从自然语言解析 */
    public static CreateTaskIntent parse(String input) {
        CreateTaskIntent intent = new CreateTaskIntent();
        intent.setRawInput(input);
        intent.setTitle(extractBetween(input, "标题是", "优先级"));
        String priorityStr = extractBetween(input, "优先级是", null);
        intent.setPriority(priorityStr != null ? priorityStr.toUpperCase() : "MEDIUM");
        return intent;
    }
}

/**
 * 列出任务意图
 */
public class ListTaskIntent extends Intent {
    private int limit = 10;
    private String status;
    private String assignee;

    @Override
    public String getIntentName() { return "list_task"; }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        if (assignee != null) {
            return bridge.getTaskBridge().listAgentTasks(assignee, limit);
        }
        return bridge.getTaskBridge().listTasks(limit);
    }

    @Override
    public Intent validate() { return this; }

    public static ListTaskIntent parse(String input) {
        ListTaskIntent intent = new ListTaskIntent();
        intent.setRawInput(input);
        String limitStr = extractNumber(input);
        if (limitStr != null) {
            intent.setLimit(Integer.parseInt(limitStr));
        }
        intent.setStatus(extractBetween(input, "状态是", null));
        return intent;
    }
}

/**
 * Swarm 对话意图
 */
public class SwarmChatIntent extends Intent {
    private String swarmId;
    private String message;
    private String targetAgentId;

    @Override
    public String getIntentName() { return "swarm_chat"; }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return bridge.getSwarmBridge().sendMessage(swarmId, message, targetAgentId);
    }

    @Override
    public Intent validate() {
        if (swarmId == null || message == null) {
            throw new IntentValidationException("Swarm ID 和消息内容不能为空");
        }
        return this;
    }

    public static SwarmChatIntent parse(String input) {
        SwarmChatIntent intent = new SwarmChatIntent();
        intent.setRawInput(input);
        intent.setSwarmId(extractSwarmId(input));
        intent.setMessage(extractMessage(input));
        return intent;
    }
}

/**
 * 帮助意图
 */
public class HelpIntent extends Intent {
    private String topic;

    @Override
    public String getIntentName() { return "help"; }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        return Mono.just(getHelpContent(topic));
    }

    @Override
    public Intent validate() { return this; }

    public static HelpIntent parse(String input) {
        HelpIntent intent = new HelpIntent();
        intent.setRawInput(input);
        for (String t : Arrays.asList("task", "swarm", "skill", "workflow")) {
            if (input.contains(t)) {
                intent.setTopic(t);
                break;
            }
        }
        return intent;
    }
}
```

---

## 5. 意图识别器设计

### 5.1 分层识别策略

```java
/**
 * 意图识别器
 * 采用分层识别策略：快速路径 → LLM 理解
 *
 * 性能目标：快速路径覆盖 >= 80% 用户输入
 */
public class IntentRecognizer {

    /** 快速路径匹配器 */
    private final FastMatcher fastMatcher;

    /** LLM 服务 */
    private final LLMService llmService;

    /** 意图注册表 */
    private final IntentRegistry registry;

    /** 置信度阈值 */
    private static final double CONFIDENCE_THRESHOLD = 0.8;

    /**
     * 识别意图
     */
    public RecognitionResult recognize(String userInput, REPLContext context) {
        // 1. 预处理
        String processed = preprocess(userInput);

        // 2. 快速路径匹配（优先）
        Intent fastMatch = fastMatcher.match(processed);
        if (fastMatch != null && fastMatch.getConfidence() >= CONFIDENCE_THRESHOLD) {
            return RecognitionResult.success(fastMatch, MatchMode.FAST);
        }

        // 3. 规则 + 关键词匹配
        Intent ruleMatch = matchByRules(processed);
        if (ruleMatch != null && ruleMatch.getConfidence() >= CONFIDENCE_THRESHOLD) {
            return RecognitionResult.success(ruleMatch, MatchMode.RULE);
        }

        // 4. LLM 语义理解（最后）
        Intent llmMatch = llmUnderstand(processed);
        if (llmMatch != null) {
            return RecognitionResult.success(llmMatch, MatchMode.LLM);
        }

        // 5. 无法识别
        return RecognitionResult.failure("无法理解输入，请尝试更清晰的表达");
    }

    private String preprocess(String input) {
        return input.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}

/**
 * 快速匹配模式
 */
public enum FastPattern {
    CREATE_TASK("^create\\s+task\\s+.*", CreateTaskIntent::parse),
    LIST_TASK("^(list|show)\\s+tasks?.*", ListTaskIntent::parse),
    SWARM_CHAT("^swarm\\s+chat\\s+.*", SwarmChatIntent::parse),
    HELP("^(help|\\?)$", HelpIntent::parse),
    EXIT("^(exit|quit|bye)$", ExitIntent::parse),
    CLEAR("^clear$", ClearIntent::parse);

    private final Pattern pattern;
    private final IntentParser parser;

    FastPattern(String regex, IntentParser parser) {
        this.pattern = Pattern.compile(regex);
        this.parser = parser;
    }

    public boolean matches(String input) {
        return pattern.matcher(input).find();
    }

    public Intent createIntent(String input) {
        Intent intent = parser.parse(input);
        intent.setConfidence(1.0);
        return intent;
    }
}
```

### 5.2 意图确认机制

```java
/**
 * 意图确认机制
 * 当置信度低于阈值时，询问用户确认
 */
public class IntentConfirmation {

    private static final double LOW_CONFIDENCE_THRESHOLD = 0.6;
    private static final double HIGH_CONFIDENCE_THRESHOLD = 0.8;

    public boolean needConfirmation(Intent intent) {
        return intent.getConfidence() < HIGH_CONFIDENCE_THRESHOLD;
    }

    public String generateConfirmationPrompt(Intent intent) {
        double confidence = intent.getConfidence() * 100;
        return String.format(
            "我理解您想【%s】，置信度 %.0f%%。是否正确？[Y/n]",
            intent.getIntentName(), confidence
        );
    }

    public ConfirmationResult handleResponse(Intent intent, String response, REPL repl) {
        String normalized = response.trim().toLowerCase();

        if (normalized.isEmpty() || normalized.equals("y") || normalized.equals("yes")) {
            return ConfirmationResult.ACCEPTED;
        }

        if (normalized.equals("n") || normalized.equals("no")) {
            return ConfirmationResult.REJECTED;
        }

        if (normalized.startsWith("change ")) {
            String clarification = normalized.substring(7);
            return ConfirmationResult.CLARIFICATION_NEEDED.withInput(clarification);
        }

        return ConfirmationResult.UNKNOWN;
    }

    public String generateDisambiguationPrompt(List<Intent> candidates) {
        StringBuilder sb = new StringBuilder("您想执行哪个操作？\n");
        for (int i = 0; i < candidates.size(); i++) {
            Intent intent = candidates.get(i);
            sb.append(String.format("  %d. %s (置信度 %.0f%%)\n",
                i + 1, intent.getIntentName(), intent.getConfidence() * 100));
        }
        sb.append("请输入编号或描述您的需求：");
        return sb.toString();
    }
}
```

### 5.3 降级策略

```java
/**
 * 降级策略
 * 当主要识别方式失败时的处理方案
 */
public class FallbackStrategy {

    public enum FallbackMode {
        RULE_MATCH,
        LLM_FALLBACK,
        HELP,
        FUZZY_SEARCH,
        ERROR
    }

    public FallbackResult execute(FallbackMode mode, String input, ServiceBridge bridge) {
        return switch (mode) {
            case RULE_MATCH -> fallbackToRuleMatch(input);
            case LLM_FALLBACK -> fallbackToLLM(input);
            case HELP -> fallbackToHelp(input);
            case FUZZY_SEARCH -> fallbackToFuzzySearch(input, bridge);
            case ERROR -> FallbackResult.error("无法理解输入: " + input);
        };
    }

    private FallbackResult fallbackToFuzzySearch(String input, ServiceBridge bridge) {
        String keyword = extractKeyword(input);

        List<Object> results = new ArrayList<>();

        Mono<List<Task>> tasks = bridge.getTaskBridge().listTasks(10);
        Mono<List<Swarm>> swarms = bridge.getSwarmBridge().listSwarms();
        Mono<List<Skill>> skills = bridge.getSkillBridge().listInstalledSkills();

        return Flux.zip(tasks.cast(Object.class), swarms.cast(Object.class), skills.cast(Object.class))
            .flatMap(tuple -> {
                List<Object> all = new ArrayList<>();
                all.addAll(tuple.getT1());
                all.addAll(tuple.getT2());
                all.addAll(tuple.getT3());

                List<Object> filtered = all.stream()
                    .filter(obj -> matchesKeyword(obj, keyword))
                    .toList();

                return Flux.fromIterable(filtered);
            })
            .collectList()
            .map(FallbackResult::success)
            .defaultIfEmpty(FallbackResult.error("未找到匹配结果"));
    }

    private boolean matchesKeyword(Object obj, String keyword) {
        return obj.toString().toLowerCase().contains(keyword.toLowerCase());
    }
}
```

---

## 6. 错误处理设计

### 6.1 分层异常体系

```java
/**
 * CLI 异常基类
 */
public class CLIException extends RuntimeException {
    private final ErrorCode errorCode;
    private final Object[] args;

    public CLIException(String message) {
        super(message);
        this.errorCode = ErrorCode.UNKNOWN;
        this.args = new Object[0];
    }

    public CLIException(ErrorCode errorCode, Object... args) {
        super(errorCode.getMessage(args));
        this.errorCode = errorCode;
        this.args = args;
    }
}

/**
 * 错误码定义
 */
public enum ErrorCode {
    UNKNOWN(1, "未知错误: %s"),
    VALIDATION_ERROR(2, "输入验证失败: %s"),
    SERVICE_ERROR(3, "服务调用失败: %s"),
    INTENT_ERROR(4, "无法理解输入: %s"),
    TIMEOUT_ERROR(5, "操作超时，请稍后重试"),
    AUTH_ERROR(10, "认证失败，请重新登录"),
    PERMISSION_ERROR(11, "权限不足: %s"),
    NOT_FOUND(20, "%s 不存在: %s"),
    CONFLICT(21, "资源冲突: %s");

    private final int code;
    private final String template;

    ErrorCode(int code, String template) {
        this.code = code;
        this.template = template;
    }

    public String getMessage(Object... args) {
        return String.format(template, args);
    }

    public int getCode() { return code; }
}
```

### 6.2 超时处理

```java
/**
 * 超时配置
 */
public class TimeoutConfig {
    public static final int DEFAULT_TIMEOUT = 30;
    public static final int LLM_TIMEOUT = 10;
    public static final int SERVICE_TIMEOUT = 60;
    public static final int INPUT_TIMEOUT = 300;
}

/**
 * 超时执行辅助类
 */
public class TimeoutUtils {

    public static <T> Mono<T> withTimeout(Mono<T> mono, int seconds) {
        return mono.timeout(Duration.ofSeconds(seconds))
            .onErrorResume(TimeoutException.class, e ->
                Mono.error(new CLIException(ErrorCode.TIMEOUT_ERROR)));
    }

    public static <T> T withTimeoutBlocking(Supplier<T> supplier, int seconds) {
        try {
            return withTimeout(Mono.fromSupplier(supplier), seconds)
                .block(Duration.ofSeconds(seconds));
        } catch (Exception e) {
            if (e instanceof CLIException) {
                throw (CLIException) e;
            }
            throw new CLIException(ErrorCode.TIMEOUT_ERROR);
        }
    }
}
```

### 6.3 边界情况处理

```java
/**
 * 输入验证工具
 */
public class InputValidator {

    public static final int MAX_INPUT_LENGTH = 1000;
    public static final int MAX_MESSAGE_LENGTH = 10000;

    public static String validateInput(String input) {
        if (input == null) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR, "输入不能为空");
        }

        String trimmed = input.trim();

        if (trimmed.isEmpty()) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR, "输入不能为空");
        }

        if (trimmed.length() > MAX_INPUT_LENGTH) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR,
                "输入过长，最大 " + MAX_INPUT_LENGTH + " 字符");
        }

        if (containsDangerousChars(trimmed)) {
            throw new CLIException(ErrorCode.VALIDATION_ERROR,
                "输入包含危险字符");
        }

        return trimmed;
    }

    private static boolean containsDangerousChars(String input) {
        String lower = input.toLowerCase();
        return lower.contains(";rm ") ||
               lower.contains("; del ") ||
               lower.contains("--") ||
               lower.contains("/*");
    }
}
```

---

## 7. REPL 状态管理

### 7.1 REPL 状态机

```java
/**
 * REPL 状态机
 * 管理 REPL 的各种交互模式
 */
public class REPLStateMachine {

    private REPLState currentState = REPLState.NORMAL;
    private final Map<String, Object> context = new HashMap<>();

    public enum REPLState {
        NORMAL,
        SWARM_CHAT,
        MULTILINE,
        CONFIRMATION,
        SELECTION,
        SEARCH
    }

    public void enterSwarmChat(String swarmId) {
        this.currentState = REPLState.SWARM_CHAT;
        this.context.put("swarmId", swarmId);
        this.context.put("chatHistory", new ArrayList<ChatMessage>());
    }

    public REPLState exitCurrentMode() {
        REPLState previous = this.currentState;
        this.currentState = REPLState.NORMAL;
        this.context.clear();
        return previous;
    }

    public Optional<String> getCurrentSwarmId() {
        if (this.currentState == REPLState.SWARM_CHAT) {
            return Optional.ofNullable((String) context.get("swarmId"));
        }
        return Optional.empty();
    }

    public String getPrompt() {
        return switch (currentState) {
            case NORMAL -> "woagent> ";
            case SWARM_CHAT -> "[Swarm " + context.get("swarmId") + "]> ";
            case CONFIRMATION -> "[确认] ";
            case SELECTION -> "[选择] ";
            default -> "woagent> ";
        };
    }
}

/**
 * REPL 主循环
 */
public class REPL implements AutoCloseable {

    private final REPLStateMachine stateMachine;
    private final IntentRecognizer recognizer;
    private final ServiceBridge serviceBridge;
    private final OutputRenderer renderer;
    private final LineReader lineReader;
    private volatile boolean running = true;

    public void start() {
        printBanner();

        while (running) {
            try {
                String prompt = stateMachine.getPrompt();
                String input = lineReader.readLine(prompt);

                if (input == null) {
                    break;
                }

                processInput(input);

            } catch (UserInterruptException e) {
                handleInterrupt();
            } catch (EndOfFileException e) {
                handleEOF();
            }
        }
    }

    private void processInput(String input) {
        input = InputValidator.validateInput(input);

        if (isExitCommand(input)) {
            running = false;
            renderer.renderSuccess("再见！");
            return;
        }

        if (stateMachine.getCurrentState() == REPLState.SWARM_CHAT) {
            processSwarmChatInput(input);
            return;
        }

        RecognitionResult result = recognizer.recognize(input, getContext());

        if (result.isSuccess()) {
            Intent intent = result.getIntent();

            if (confirmation.needConfirmation(intent)) {
                handleConfirmation(intent);
                return;
            }

            executeIntent(intent);
        } else {
            handleFallback(input);
        }
    }

    private void processSwarmChatInput(String input) {
        if (input.equalsIgnoreCase("back") || input.equalsIgnoreCase("exit")) {
            stateMachine.exitCurrentMode();
            renderer.renderSuccess("已退出 Swarm 对话模式");
            return;
        }

        String swarmId = stateMachine.getCurrentSwarmId().orElseThrow();
        SwarmChatIntent intent = new SwarmChatIntent();
        intent.setSwarmId(swarmId);
        intent.setMessage(input);

        executeIntent(intent);
    }
}
```

---

## 8. 测试策略

### 8.1 测试覆盖目标

| 层级 | 测试类型 | 覆盖率目标 |
|------|----------|-----------|
| 意图识别 | 单元测试 | 90%+ |
| 桥接层 | 单元测试 | 85%+ |
| REPL | 集成测试 | 80%+ |
| 端到端 | E2E 测试 | 核心流程 100% |

### 8.2 意图识别测试用例

```java
/**
 * 意图识别测试
 */
class IntentRecognizerTest {

    @Test
    void testFastPath_CreateTask() {
        Intent intent = recognizer.recognize("create task 修复登录bug", null);
        assertThat(intent).isInstanceOf(CreateTaskIntent.class);
        assertThat(intent.getConfidence()).isEqualTo(1.0);
    }

    @Test
    void testFastPath_ListTask() {
        Intent intent = recognizer.recognize("list tasks", null);
        assertThat(intent).isInstanceOf(ListTaskIntent.class);
    }

    @Test
    void testFastPath_SwarmChat() {
        Intent intent = recognizer.recognize("swarm chat swarm-123 Hello", null);
        assertThat(intent).isInstanceOf(SwarmChatIntent.class);
        assertThat(((SwarmChatIntent)intent).getSwarmId()).isEqualTo("swarm-123");
    }

    @Test
    void testNaturalLanguage_Chinese() {
        Intent intent = recognizer.recognize("帮我创建一个任务，标题是测试任务", null);
        assertThat(intent).isInstanceOf(CreateTaskIntent.class);
    }

    @Test
    void testLowConfidence_NeedsConfirmation() {
        Intent intent = recognizer.recognize("看看那个任务", null);
        assertThat(confirmation.needConfirmation(intent)).isTrue();
    }
}
```

### 8.3 桥接层集成测试

```java
/**
 * TaskBridge 集成测试
 */
class TaskBridgeIntegrationTest {

    @Test
    void testListTasks() {
        List<Task> tasks = bridge.listTasks(10).block();
        assertThat(tasks).isNotNull();
    }

    @Test
    void testGetTask() {
        Task task = bridge.getTask("task-123").block();
        assertThat(task).isNotNull();
    }

    @Test
    void testTimeout() {
        assertThatThrownBy(() ->
            bridge.listTasks(1000).block(Duration.ofSeconds(1))
        ).isInstanceOf(CLIException.class);
    }
}
```

---

## 9. 实现计划

### 第一阶段：基础设施 (1 周)

| 任务 | 说明 | 交付物 |
|------|------|--------|
| CLI 模块创建 | 建立 woagent-cli 模块结构 | pom.xml, 基础目录 |
| REPL 主循环 | JLine3 集成 | REPL.java |
| ServiceBridge | 服务桥接器初始化 | ServiceBridge.java |

### 第二阶段：核心桥接 (1 周)

| 任务 | 说明 | 交付物 |
|------|------|--------|
| TaskBridge | 任务服务桥接 | TaskBridge.java |
| SwarmBridge | Swarm 服务桥接 | SwarmBridge.java |
| SkillBridge | 技能服务桥接 | SkillBridge.java |
| WorkflowBridge | 工作流服务桥接 | WorkflowBridge.java |

### 第三阶段：意图系统 (1 周)

| 任务 | 说明 | 交付物 |
|------|------|--------|
| 意图识别器 | 规则 + LLM 识别 | IntentRecognizer.java |
| 意图注册表 | 15+ 意图定义 | IntentRegistry.java |
| 确认机制 | 置信度确认 | IntentConfirmation.java |
| 降级策略 | 模糊搜索降级 | FallbackStrategy.java |

### 第四阶段：完善与测试 (1 周)

| 任务 | 说明 | 交付物 |
|------|------|--------|
| REPL 状态机 | 模式切换 | REPLStateMachine.java |
| 错误处理 | 超时、边界处理 | 异常体系 |
| 测试 | 单元 + 集成测试 | Test cases |

---

## 10. 附录

### 10.1 待确认事项

| # | 问题 | 负责人 | 状态 |
|---|------|--------|------|
| 1 | SwarmManager.sendMessage() 方法存在性 | 架构师 | 待确认 |
| 2 | SkillManager.search() 方法存在性 | 架构师 | 待确认 |
| 3 | IWorkflowEngine.listWorkflows() 需添加 | 架构师 | 待设计 |

### 10.2 参考资料

- [Claude Code 源码分析](../claude-code-sourcemap-main/CLAUDE-CODE-MAP.md)
- [WoAgent ITaskManager 接口](../woagent-business/.../ITaskManager.java)
- [WoAgent SwarmManager 接口](../woagent-business/.../SwarmManager.java)
- [JLine3 官方文档](https://github.com/jline/jline3)

### 10.3 版本历史

| 版本 | 日期 | 作者 | 描述 |
|------|------|------|------|
| 1.0.0 | 2026-04-11 | WoAgent Team | 初始版本 |
| 1.1.0 | 2026-04-11 | WoAgent Team | 解决 P0/P1 问题：接口审计、意图清单完善、确认机制、降级策略、REPL 状态管理 |
