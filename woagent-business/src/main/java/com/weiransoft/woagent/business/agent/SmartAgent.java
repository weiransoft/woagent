package com.weiransoft.woagent.business.agent;

import com.weiransoft.woagent.business.agent.loop.AgentLoopFactory;
import com.weiransoft.woagent.business.agent.planning.ComponentCoordinator;
import com.weiransoft.woagent.business.agent.planning.DynamicPlanner;
import com.weiransoft.woagent.business.agent.planning.ThinkingState;
import com.weiransoft.woagent.business.cybernetics.loop.HookChain;
import com.weiransoft.woagent.business.cybernetics.loop.HookContext;
import com.weiransoft.woagent.business.cybernetics.loop.HookOutcome;
import com.weiransoft.woagent.business.cybernetics.loop.HookPhase;
import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskPriority;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.agent.AgentStatus;
import com.weiransoft.woagent.core.agent.AgentTask;
import com.weiransoft.woagent.core.intent.IntentManager;
import com.weiransoft.woagent.core.intent.IntentType;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.soul.SoulEngine;
import com.weiransoft.woagent.core.soul.Soul;
import com.weiransoft.woagent.core.soul.SoulPreset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.core.JsonProcessingException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeoutException;

public class SmartAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(SmartAgent.class);

    private final String agentId;
    private final String agentName;
    private final String agentType;
    private final String[] tools;
    private final SkillExecutor skillExecutor;
    private final ToolExecutor toolExecutor;
    private final SwarmService swarmService;
    private final TaskListManager taskListManager;
    private final LLMServiceManager llmServiceManager;
    private final IntentManager intentManager;
    private final ObjectMapper objectMapper;
    private final HookChain hookChain;

    // LLM 意图识别超时时间（毫秒）
    private static final long INTENT_RECOGNITION_TIMEOUT_MS = 5000;

    // 动态规划相关组件
    private DynamicPlanner dynamicPlanner;
    private ComponentCoordinator componentCoordinator;
    private ThinkingState thinkingState;
    private SoulEngine soulEngine;
    private Soul claraSoul;

    // 是否启用动态规划模式
    private boolean dynamicPlanningEnabled = true;

    private AgentStatus.Status status = AgentStatus.Status.STOPPED;

    private String currentTaskListId;
    private String currentSwarmId;

    // 当前思考会话
    private ThinkingState.ThinkingSession currentThinkingSession;

    /**
     * 唯一的私有构造函数
     * 通过 Builder 模式构建实例，确保所有参数都经过验证
     *
     * @param builder Builder 实例，包含所有配置参数
     */
    private SmartAgent(Builder builder) {
        this.agentId = builder.agentId;
        this.agentName = builder.agentName;
        this.agentType = builder.agentType;
        this.tools = builder.tools;
        this.skillExecutor = builder.skillExecutor;
        this.toolExecutor = builder.toolExecutor;
        this.swarmService = builder.swarmService;
        this.taskListManager = builder.taskListManager;
        this.llmServiceManager = builder.llmServiceManager;
        this.intentManager = builder.intentManager;
        this.componentCoordinator = builder.componentCoordinator;
        this.hookChain = builder.hookChain;
        this.objectMapper = new ObjectMapper();

        // 初始化动态规划组件
        initializeDynamicPlanningComponents();
    }

    /**
     * SmartAgent 构建器（Builder 模式）
     *
     * 使用方式：
     * <pre>
     * SmartAgent agent = new SmartAgent.Builder("agent-1", "测试智能体", "general")
     *     .systemPrompt("你是一个测试智能体")
     *     .tools(new String[]{"search", "analyze"})
     *     .skillExecutor(skillExecutor)
     *     .swarmService(swarmService)
     *     .taskListManager(taskListManager)
     *     .build();
     * </pre>
     *
     * 设计原则：
     * - 必填参数通过 Builder 构造函数传入，编译期保证不为空
     * - 可选参数通过链式方法设置，均有安全的默认值
     * - build() 方法完成最终验证和实例构造
     */
    public static class Builder {
        /** 必填：智能体唯一标识 */
        private final String agentId;
        /** 必填：智能体名称 */
        private final String agentName;
        /** 必填：智能体类型 */
        private final String agentType;

        /** 可选：系统提示词，默认为空字符串 */
        private String systemPrompt = "";
        /** 可选：工具列表，默认为空数组 */
        private String[] tools = new String[0];
        /** 可选：技能执行器，默认为 null */
        private SkillExecutor skillExecutor = null;
        /** 可选：工具执行器，默认为 null */
        private ToolExecutor toolExecutor = null;
        /** 可选：团队服务，默认为 null */
        private SwarmService swarmService = null;
        /** 可选：任务列表管理器，默认为 null */
        private TaskListManager taskListManager = null;
        /** 可选：Agent 循环工厂，默认为 null */
        private AgentLoopFactory agentLoopFactory = null;
        /** 可选：LLM 服务管理器，默认为 null */
        private LLMServiceManager llmServiceManager = null;
        /** 可选：意图管理器，默认为 null */
        private IntentManager intentManager = null;
        /** 可选：组件协调器，默认为 null */
        private ComponentCoordinator componentCoordinator = null;
        /** 可选：Cybernetics Hook 链，默认为 null（无闭环） */
        private HookChain hookChain = null;

        /**
         * 创建 Builder 实例
         *
         * @param agentId 智能体唯一标识（必填）
         * @param agentName 智能体名称（必填）
         * @param agentType 智能体类型（必填）
         * @throws IllegalArgumentException 如果必填参数为 null 或空
         */
        public Builder(String agentId, String agentName, String agentType) {
            if (agentId == null || agentId.trim().isEmpty()) {
                throw new IllegalArgumentException("agentId 不能为空");
            }
            if (agentName == null || agentName.trim().isEmpty()) {
                throw new IllegalArgumentException("agentName 不能为空");
            }
            if (agentType == null || agentType.trim().isEmpty()) {
                throw new IllegalArgumentException("agentType 不能为空");
            }
            this.agentId = agentId;
            this.agentName = agentName;
            this.agentType = agentType;
        }

        /**
         * 设置系统提示词
         *
         * @param systemPrompt 系统提示词，可以为 null（默认空字符串）
         * @return Builder 实例，支持链式调用
         */
        public Builder systemPrompt(String systemPrompt) {
            this.systemPrompt = systemPrompt != null ? systemPrompt : "";
            return this;
        }

        /**
         * 设置工具列表
         *
         * @param tools 工具名称数组，可以为 null（默认空数组）
         * @return Builder 实例，支持链式调用
         */
        public Builder tools(String[] tools) {
            this.tools = tools != null ? tools : new String[0];
            return this;
        }

        /**
         * 设置技能执行器
         *
         * @param skillExecutor 技能执行器实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder skillExecutor(SkillExecutor skillExecutor) {
            this.skillExecutor = skillExecutor;
            return this;
        }

        /**
         * 设置工具执行器
         *
         * @param toolExecutor 工具执行器实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder toolExecutor(ToolExecutor toolExecutor) {
            this.toolExecutor = toolExecutor;
            return this;
        }

        /**
         * 设置团队服务
         *
         * @param swarmService 团队服务实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder swarmService(SwarmService swarmService) {
            this.swarmService = swarmService;
            return this;
        }

        /**
         * 设置任务列表管理器
         *
         * @param taskListManager 任务列表管理器实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder taskListManager(TaskListManager taskListManager) {
            this.taskListManager = taskListManager;
            return this;
        }

        /**
         * 设置 Agent 循环工厂
         *
         * @param agentLoopFactory Agent 循环工厂实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder agentLoopFactory(AgentLoopFactory agentLoopFactory) {
            this.agentLoopFactory = agentLoopFactory;
            return this;
        }

        /**
         * 设置 LLM 服务管理器
         *
         * @param llmServiceManager LLM 服务管理器实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder llmServiceManager(LLMServiceManager llmServiceManager) {
            this.llmServiceManager = llmServiceManager;
            return this;
        }

        /**
         * 设置意图管理器
         *
         * @param intentManager 意图管理器实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder intentManager(IntentManager intentManager) {
            this.intentManager = intentManager;
            return this;
        }

        /**
         * 设置组件协调器
         *
         * @param componentCoordinator 组件协调器实例，可以为 null
         * @return Builder 实例，支持链式调用
         */
        public Builder componentCoordinator(ComponentCoordinator componentCoordinator) {
            this.componentCoordinator = componentCoordinator;
            return this;
        }

        /**
         * 设置 Cybernetics Hook 链
         * 传入后，SmartAgent.execute() 主循环会按 7 个阶段触发 Hook
         *
         * @param hookChain HookChain 实例，可为 null（无闭环模式）
         * @return Builder 实例，支持链式调用
         */
        public Builder hookChain(HookChain hookChain) {
            this.hookChain = hookChain;
            return this;
        }

        /**
         * 构建 SmartAgent 实例
         * 在构建前进行参数验证，确保所有必填参数有效
         *
         * @return 配置完成的 SmartAgent 实例
         * @throws IllegalArgumentException 如果必填参数无效
         */
        public SmartAgent build() {
            // 二次验证必填参数
            if (agentId == null || agentId.trim().isEmpty()) {
                throw new IllegalArgumentException("构建 SmartAgent 失败：agentId 不能为空");
            }
            if (agentName == null || agentName.trim().isEmpty()) {
                throw new IllegalArgumentException("构建 SmartAgent 失败：agentName 不能为空");
            }
            if (agentType == null || agentType.trim().isEmpty()) {
                throw new IllegalArgumentException("构建 SmartAgent 失败：agentType 不能为空");
            }
            return new SmartAgent(this);
        }
    }

    /**
     * 初始化动态规划组件
     * 延迟初始化以避免循环依赖
     */
    private void initializeDynamicPlanningComponents() {
        try {
            this.thinkingState = new ThinkingState();

            if (llmServiceManager != null) {
                this.dynamicPlanner = new DynamicPlanner(llmServiceManager);
            }

            // 初始化 Clara Soul
            this.soulEngine = new SoulEngine();
            this.claraSoul = Soul.fromPreset(SoulPreset.CLARA);

            log.info("动态规划组件初始化完成，Clara Soul 已加载");
        } catch (Exception e) {
            log.warn("动态规划组件初始化失败: {}", e.getMessage());
        }
    }

    /**
     * 设置组件协调器
     */
    public void setComponentCoordinator(ComponentCoordinator coordinator) {
        this.componentCoordinator = coordinator;
    }

    /**
     * 启用/禁用动态规划
     */
    public void setDynamicPlanningEnabled(boolean enabled) {
        this.dynamicPlanningEnabled = enabled;
        log.info("动态规划模式: {}", enabled ? "启用" : "禁用");
    }

    @Override
    public String getAgentId() { return agentId; }
    @Override
    public String getAgentName() { return agentName; }
    @Override
    public String getAgentType() { return agentType; }

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        this.status = AgentStatus.Status.RUNNING;
        if (config != null && config.containsKey("swarmId")) {
            this.currentSwarmId = (String) config.get("swarmId");
        }
        return Mono.just(true);
    }

    @Override
    public Mono<Boolean> start() {
        this.status = AgentStatus.Status.RUNNING;
        return Mono.just(true);
    }

    @Override
    public Mono<Boolean> stop() {
        this.status = AgentStatus.Status.STOPPED;
        return Mono.just(true);
    }

    @Override
    public Mono<AgentResponse> execute(AgentTask task, Map<String, Object> config) {
        return Mono.fromCallable(() -> {
            log.info("SmartAgent {} executing task: {}", agentId, task.getTaskId());

            // 如果 config 中有 swarmId，设置到当前 agent
            if (config != null && config.containsKey("swarmId")) {
                Object swarmIdValue = config.get("swarmId");
                if (swarmIdValue != null && !swarmIdValue.toString().isEmpty()) {
                    this.currentSwarmId = swarmIdValue.toString();
                    log.info("SmartAgent {} joined swarm: {}", agentId, currentSwarmId);
                }
            }

            String input = task.getTaskDescription();

            // ===== Cybernetics 闭环：PRE_TASK 阶段 =====
            // 任务开始前评估复杂度、加载经验、选择策略
            HookContext hookContext = triggerPreTaskHook(task, config, input);
            if (hookContext == null) {
                // hookChain 未注入时仍允许运行
                hookContext = HookContext.start(agentId, task, config);
            }

            String response;
            try {
                // 1. 启动思考状态跟踪
                if (thinkingState != null) {
                    currentThinkingSession = thinkingState.startSession(agentId, input);
                }

                // 2. 根据是否启用动态规划选择处理方式
                if (dynamicPlanningEnabled && dynamicPlanner != null && llmServiceManager != null) {
                    // 动态规划模式：使用LLM进行任务分解和规划
                    response = handleWithDynamicPlanning(input, config, hookContext);
                } else if (llmServiceManager != null) {
                    // LLM模式：意图识别+执行
                    response = handleWithLLM(input, config, hookContext);
                } else {
                    // 降级到原有逻辑
                    response = handleLegacy(input);
                }

                // 3. 如果智能体在团队中，自主进行团队沟通
                if (currentSwarmId != null && swarmService != null) {
                    autonomousTeamCommunication(input, response);
                }

                // 4. 完成思考会话
                if (thinkingState != null && currentThinkingSession != null) {
                    thinkingState.completeSession(currentThinkingSession.getSessionId(), true);
                }

                // ===== Cybernetics 闭环：COMPLETION 阶段 =====
                // 评估 + 写经验 + Prompt 进化
                triggerCompletionHook(hookContext, response, null);
            } catch (Exception e) {
                log.error("SmartAgent execute 异常: taskId={}, error={}", task.getTaskId(), e.getMessage(), e);
                // ===== Cybernetics 闭环：FAILURE 阶段 =====
                triggerCompletionHook(hookContext, null, e);
                throw e;
            }

            AgentResponse resp = new AgentResponse();
            resp.setResponseId(UUID.randomUUID().toString());
            resp.setTaskId(task.getTaskId());
            resp.setAgentId(agentId);
            resp.setSuccess(true);
            resp.setResponseData(Map.of(
                "output", response,
                "taskListId", currentTaskListId != null ? currentTaskListId : "",
                "taskList", getTaskListSummary(),
                "teamCommunication", currentTaskListId != null,
                "swarmId", currentSwarmId != null ? currentSwarmId : "",
                "thinkingState", getThinkingStateDisplay()
            ));
            return resp;
        });
    }

    // ========================================================================
    // Cybernetics 闭环 Hook 触发辅助方法
    // ========================================================================

    /**
     * 触发 PRE_TASK Hook
     * 任务开始时评估复杂度、加载经验、选择策略
     * 若 hookChain 未注入，返回 null（向后兼容）
     */
    private HookContext triggerPreTaskHook(AgentTask task, Map<String, Object> config, String input) {
        if (hookChain == null) {
            return null;
        }
        try {
            HookContext context = HookContext.start(agentId, task, config);
            HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_TASK, context);
            if (outcome != null && outcome.isAbort()) {
                log.warn("PRE_TASK Hook abort: taskId={}, reason={}",
                        task.getTaskId(), outcome.getAbortReason());
                // 抛出异常以阻止任务继续
                throw new IllegalStateException("PRE_TASK abort: " + outcome.getAbortReason());
            }
            return context;
        } catch (IllegalStateException abortEx) {
            throw abortEx;
        } catch (Exception e) {
            log.error("triggerPreTaskHook 异常: {}", e.getMessage(), e);
            return HookContext.start(agentId, task, config);
        }
    }

    /**
     * 触发 PRE_DECISION Hook
     * LLM 调用前验证输入
     */
    private void triggerPreDecisionHook(HookContext context) {
        if (hookChain == null || context == null) {
            return;
        }
        try {
            HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_DECISION, context);
            if (outcome != null && outcome.isAbort()) {
                log.warn("PRE_DECISION Hook abort: taskId={}, reason={}",
                        context.getTaskId(), outcome.getAbortReason());
                throw new IllegalStateException("PRE_DECISION abort: " + outcome.getAbortReason());
            }
        } catch (IllegalStateException abortEx) {
            throw abortEx;
        } catch (Exception e) {
            log.error("triggerPreDecisionHook 异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 触发 POST_DECISION Hook
     * LLM 决策生成后验证
     */
    private void triggerPostDecisionHook(HookContext context, Object decision) {
        if (hookChain == null || context == null) {
            return;
        }
        try {
            context.setDecision(decision);
            HookOutcome outcome = hookChain.executePhase(HookPhase.POST_DECISION, context);
            if (outcome != null && outcome.isAbort()) {
                log.warn("POST_DECISION Hook abort: taskId={}, reason={}",
                        context.getTaskId(), outcome.getAbortReason());
                throw new IllegalStateException("POST_DECISION abort: " + outcome.getAbortReason());
            }
        } catch (IllegalStateException abortEx) {
            throw abortEx;
        } catch (Exception e) {
            log.error("triggerPostDecisionHook 异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 触发 PRE_ACTION Hook
     * 计划步骤执行前验证
     */
    private void triggerPreActionHook(HookContext context, DynamicPlanner.ExecutionStep step) {
        if (hookChain == null || context == null) {
            return;
        }
        try {
            context.setCurrentStep(step);
            HookOutcome outcome = hookChain.executePhase(HookPhase.PRE_ACTION, context);
            if (outcome != null && outcome.isAbort()) {
                log.warn("PRE_ACTION Hook abort: taskId={}, step={}, reason={}",
                        context.getTaskId(), step != null ? step.getOrder() : "null",
                        outcome.getAbortReason());
                throw new IllegalStateException("PRE_ACTION abort: " + outcome.getAbortReason());
            }
        } catch (IllegalStateException abortEx) {
            throw abortEx;
        } catch (Exception e) {
            log.error("triggerPreActionHook 异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 触发 POST_ACTION Hook
     * 计划步骤执行后验证结果
     */
    private void triggerPostActionHook(HookContext context, String stepResult) {
        if (hookChain == null || context == null) {
            return;
        }
        try {
            context.setStepResult(stepResult);
            HookOutcome outcome = hookChain.executePhase(HookPhase.POST_ACTION, context);
            if (outcome != null && outcome.isAbort()) {
                log.warn("POST_ACTION Hook abort: taskId={}, reason={}",
                        context.getTaskId(), outcome.getAbortReason());
                // POST_ACTION abort 不抛异常（步骤已完成）
            }
        } catch (Exception e) {
            log.error("triggerPostActionHook 异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 触发 COMPLETION / FAILURE Hook
     * 任务完成时评估与学习；失败时归类失败案例
     */
    private void triggerCompletionHook(HookContext context, String output, Throwable error) {
        if (hookChain == null || context == null) {
            return;
        }
        try {
            if (output != null) {
                context.setOutput(output);
            }
            if (error != null) {
                context.setError(error);
                HookOutcome failOutcome = hookChain.executePhase(HookPhase.FAILURE, context);
                if (failOutcome != null && failOutcome.isAbort()) {
                    log.warn("FAILURE Hook abort: reason={}", failOutcome.getAbortReason());
                }
            } else {
                HookOutcome outcome = hookChain.executePhase(HookPhase.COMPLETION, context);
                if (outcome != null && outcome.isAbort()) {
                    log.warn("COMPLETION Hook abort: reason={}", outcome.getAbortReason());
                }
            }
        } catch (Exception e) {
            log.error("triggerCompletionHook 异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 使用动态规划处理任务
     * 核心流程：理解任务 -> 生成执行计划 -> 选择工具 -> 协调组件执行
     *
     * @param input 用户输入
     * @param config 配置参数
     * @param hookContext Cybernetics 闭环 Hook 上下文（可空）
     * @return 执行结果
     */
    private String handleWithDynamicPlanning(String input, Map<String, Object> config, HookContext hookContext) {
        log.info("SmartAgent {} using Dynamic Planning for: {}", agentId, input);

        try {
            // 记录思考状态：分析中
            if (thinkingState != null) {
                thinkingState.recordEvent(currentThinkingSession.getSessionId(),
                    ThinkingState.State.ANALYZING, "分析用户请求");

                thinkingState.recordEvent(currentThinkingSession.getSessionId(),
                    ThinkingState.State.PLANNING, "生成执行计划");
            }

            // ===== Cybernetics 闭环：PRE_DECISION 阶段 =====
            // 决策前验证输入
            triggerPreDecisionHook(hookContext);

            // 1. 构建规划上下文
            DynamicPlanner.PlanContext planContext = buildPlanContext(config);

            // 2. 使用DynamicPlanner生成执行计划
            DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(input, planContext).block();

            // ===== Cybernetics 闭环：POST_DECISION 阶段 =====
            // 决策后验证 LLM 生成的执行计划
            triggerPostDecisionHook(hookContext, plan);

            if (plan == null || plan.getSteps() == null || plan.getSteps().isEmpty()) {
                log.warn("动态规划未能生成有效计划，降级到LLM处理");
                return handleWithLLM(input, config, hookContext);
            }

            log.info("动态规划生成计划: {}个步骤, 类型: {}", plan.getSteps().size(), plan.getTaskType());

            // 如果是 GENERAL 类型（聊天），直接调用 LLM，不显示执行计划
            if ("GENERAL".equals(plan.getTaskType())) {
                log.info("检测到 GENERAL 类型任务，直接调用 LLM");
                for (DynamicPlanner.ExecutionStep step : plan.getSteps()) {
                    if ("LLM".equals(step.getComponent())) {
                        // ===== Cybernetics 闭环：PRE_ACTION / POST_ACTION 阶段 =====
                        triggerPreActionHook(hookContext, step);
                        String llmResult = executeLLMStep(step);
                        triggerPostActionHook(hookContext, llmResult);
                        return llmResult;
                    }
                }
                // 如果没有 LLM 步骤，降级到 LLM 处理
                return handleWithLLM(input, config, hookContext);
            }

            // 3. 记录计划生成完成
            if (thinkingState != null) {
                thinkingState.recordEvent(currentThinkingSession.getSessionId(),
                    ThinkingState.State.SELECTING_TOOLS, "选择执行工具");

                thinkingState.updateProgress(currentThinkingSession.getSessionId(), 0, plan.getSteps().size());
            }

            // 4. 如果配置了组件协调器，使用它执行计划
            if (componentCoordinator != null) {
                ComponentCoordinator.ExecutionContext execContext = buildExecutionContext(config);

                thinkingState.recordEvent(currentThinkingSession.getSessionId(),
                    ThinkingState.State.EXECUTING, "开始执行计划");

                ComponentCoordinator.ExecutionResult execResult =
                    componentCoordinator.executePlan(plan, execContext).block();

                if (execResult != null && execResult.isSuccess()) {
                    // 更新进度
                    if (thinkingState != null) {
                        thinkingState.completeSession(currentThinkingSession.getSessionId(), true);
                    }
                    return formatExecutionResult(execResult);
                }
            }

            // 5. 降级：按步骤顺序执行（简化实现）
            return executePlanSteps(plan, hookContext);

        } catch (Exception e) {
            log.error("动态规划执行失败: {}", e.getMessage());

            if (thinkingState != null) {
                thinkingState.completeSession(currentThinkingSession.getSessionId(), false);
            }

            // 降级到LLM处理
            return handleWithLLM(input, config, hookContext);
        }
    }

    /**
     * 构建规划上下文
     */
    private DynamicPlanner.PlanContext buildPlanContext(Map<String, Object> config) {
        DynamicPlanner.PlanContext context = new DynamicPlanner.PlanContext();
        context.setAgentId(agentId);
        context.setSwarmId(currentSwarmId);

        // 添加可用工具信息（合并用户配置工具 + 系统注册工具）
        Map<String, String> availableTools = new HashMap<>();
        if (tools != null && tools.length > 0) {
            for (String tool : tools) {
                availableTools.put(tool, "用户配置的工具");
            }
        }
        // 如果 ToolExecutor 可用，也包含系统注册的工具（用于 LLM 规划参考）
        if (toolExecutor != null) {
            try {
                Map<String, String> systemTools = toolExecutor.getAllTools().block();
                if (systemTools != null) {
                    systemTools.forEach((tool, desc) -> availableTools.putIfAbsent(tool, desc != null ? desc : "系统注册的工具"));
                }
            } catch (Exception e) {
                log.debug("获取系统注册工具失败: {}", e.getMessage());
            }
        }
        if (!availableTools.isEmpty()) {
            context.setAvailableTools(availableTools);
        }

        // 添加可用组件
        List<String> components = new ArrayList<>();
        if (taskListManager != null) components.add("TaskListManager");
        if (swarmService != null) components.add("SwarmService");
        if (skillExecutor != null) components.add("SkillExecutor");
        components.add("LLM");
        context.setAvailableComponents(components);

        return context;
    }

    /**
     * 构建执行上下文
     */
    private ComponentCoordinator.ExecutionContext buildExecutionContext(Map<String, Object> config) {
        ComponentCoordinator.ExecutionContext context = new ComponentCoordinator.ExecutionContext();
        context.setAgentId(agentId);
        context.setAgentName(agentName);
        context.setAgentType(agentType);
        context.setSwarmId(currentSwarmId);
        context.setCurrentTaskListId(currentTaskListId);
        if (config != null) {
            context.setWorkspaceId((String) config.get("workspaceId"));
        }
        return context;
    }

    /**
     * 执行计划步骤（当没有组件协调器时）
     * 真正执行计划中的每个步骤，而不只是返回描述
     *
     * @param plan 动态规划生成的执行计划
     * @param hookContext Cybernetics 闭环 Hook 上下文（可空）
     * @return 步骤执行结果
     */
    private String executePlanSteps(DynamicPlanner.ExecutionPlan plan, HookContext hookContext) {
        // 如果是 GENERAL 类型（聊天），只返回 LLM 回答
        if ("GENERAL".equals(plan.getTaskType())) {
            for (DynamicPlanner.ExecutionStep step : plan.getSteps()) {
                if ("LLM".equals(step.getComponent())) {
                    // ===== Cybernetics 闭环：PRE_ACTION / POST_ACTION 阶段 =====
                    triggerPreActionHook(hookContext, step);
                    String llmResult = executeLLMStep(step);
                    triggerPostActionHook(hookContext, llmResult);
                    return llmResult != null ? llmResult : "LLM 响应无效";
                }
            }
        }

        // 其他类型（任务）：执行步骤，积累上下文，最终综合输出
        // 上下文构建器：将前序步骤的结果传递给后续步骤
        StringBuilder contextBuilder = new StringBuilder();
        List<String> stepResults = new java.util.ArrayList<>();

        boolean hasFailure = false;
        int stepIndex = 0;
        for (DynamicPlanner.ExecutionStep step : plan.getSteps()) {
            stepIndex++;

            // 如果前面有步骤失败，跳过后续步骤
            if (hasFailure) {
                stepResults.add("[已跳过 - 前序步骤失败]");
                continue;
            }

            // ===== Cybernetics 闭环：PRE_ACTION 阶段 =====
            // 单个步骤执行前验证
            try {
                triggerPreActionHook(hookContext, step);
            } catch (IllegalStateException abortEx) {
                log.warn("步骤被 PRE_ACTION 拦截: {}", abortEx.getMessage());
                hasFailure = true;
                stepResults.add("步骤被拦截: " + abortEx.getMessage());
                continue;
            }

            // 真正执行步骤
            try {
                if (thinkingState != null) {
                    thinkingState.recordEvent(currentThinkingSession.getSessionId(),
                        ThinkingState.State.EXECUTING, "执行步骤 " + step.getOrder() + ": " + step.getAction());
                    thinkingState.updateProgress(currentThinkingSession.getSessionId(), stepIndex, plan.getSteps().size());
                }

                String stepResult = null;

                // 根据组件类型执行相应操作，传入已积累的上下文
                if ("LLM".equals(step.getComponent())) {
                    // 执行 LLM 对话（传入前序步骤的上下文）
                    stepResult = executeLLMStepWithContext(step, contextBuilder.toString());
                } else if ("TaskListManager".equals(step.getComponent())) {
                    stepResult = executeTaskStep(step);
                } else if ("SwarmService".equals(step.getComponent())) {
                    stepResult = executeSwarmStep(step);
                } else if ("SkillExecutor".equals(step.getComponent())) {
                    stepResult = executeSkillStep(step);
                } else if (step.getTool() != null) {
                    stepResult = executeToolStep(step);
                }

                // ===== Cybernetics 闭环：POST_ACTION 阶段 =====
                // 步骤执行后验证结果
                triggerPostActionHook(hookContext, stepResult);

                // 检查步骤结果是否表示失败
                if (stepResult != null && (stepResult.contains("失败") || stepResult.contains("错误") || stepResult.contains("不可用"))) {
                    hasFailure = true;
                }

                // 将步骤结果加入上下文，供后续步骤使用
                if (stepResult != null) {
                    stepResults.add(stepResult);
                    contextBuilder.append("【步骤").append(step.getOrder()).append(" - ")
                        .append(step.getAction()).append("的结果】\n")
                        .append(stepResult).append("\n\n");
                }
            } catch (Exception e) {
                log.warn("执行步骤失败: {}", e.getMessage());
                hasFailure = true;
                stepResults.add("步骤执行失败: " + e.getMessage());
            }
        }

        // 最终综合：用 LLM 将所有步骤结果综合成一段自然语言回复
        if (!stepResults.isEmpty() && llmServiceManager != null) {
            String synthesisResult = synthesizeResults(plan, stepResults, contextBuilder.toString());
            if (synthesisResult != null) {
                return synthesisResult;
            }
        }

        // 降级：如果综合失败，返回步骤结果摘要
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < stepResults.size(); i++) {
            result.append(stepResults.get(i));
            if (i < stepResults.size() - 1) {
                result.append("\n\n");
            }
        }
        return result.toString();
    }

    /**
     * 执行 LLM 步骤（带前序步骤上下文）
     * 将前序步骤的执行结果作为上下文传入，使 LLM 能基于已有信息进行推理
     */
    private String executeLLMStepWithContext(DynamicPlanner.ExecutionStep step, String previousContext) {
        try {
            log.debug("开始执行 LLM 步骤（带上下文）: {}", step.getAction());

            var llmServiceOpt = llmServiceManager.getDefaultService();
            if (llmServiceOpt.isEmpty()) {
                log.warn("默认 LLM 服务不可用");
                return "LLM 服务不可用";
            }

            var llmService = llmServiceOpt.get();

            String systemPrompt;
            if (soulEngine != null && claraSoul != null) {
                systemPrompt = soulEngine.createPersonalityPrompt(claraSoul);
            } else {
                systemPrompt = "你是一个专业的AI助手，名字叫 Clara，由 WoAgent 公司开发。请用中文回答用户的问题。";
            }

            // 构建带上下文的用户提示
            String userPrompt;
            if (previousContext != null && !previousContext.isEmpty()) {
                userPrompt = "以下是之前步骤的执行结果：\n\n" + previousContext +
                    "\n\n基于以上信息，请完成以下任务：" + step.getAction();
            } else {
                userPrompt = step.getAction();
            }

            var response = llmService.chat(systemPrompt, userPrompt)
                .timeout(Duration.ofSeconds(30))
                .block();

            if (response != null && response.success() && response.content() != null) {
                return response.content();
            } else {
                return "LLM 响应无效";
            }
        } catch (Exception e) {
            log.error("LLM 执行失败: {}", e.getMessage(), e);
            return "LLM 执行失败: " + e.getMessage();
        }
    }

    /**
     * 综合所有步骤结果，生成最终自然语言回复
     * 使用 LLM 将多步骤执行结果综合为一段连贯、用户友好的回复
     */
    private String synthesizeResults(DynamicPlanner.ExecutionPlan plan,
                                     List<String> stepResults,
                                     String fullContext) {
        try {
            var llmServiceOpt = llmServiceManager.getDefaultService();
            if (llmServiceOpt.isEmpty()) {
                return null;
            }

            var llmService = llmServiceOpt.get();

            String systemPrompt;
            if (soulEngine != null && claraSoul != null) {
                systemPrompt = soulEngine.createPersonalityPrompt(claraSoul);
            } else {
                systemPrompt = "你是一个专业的AI助手，名字叫 Clara。请用中文回答。";
            }

            String userPrompt = "以下是任务执行的结果：\n\n" + fullContext +
                "\n\n请将以上结果综合成一段简洁、友好的回复，直接回答用户的问题。" +
                "不要重复步骤编号、预期输出等元信息，只给出最终结论和建议。";

            var response = llmService.chat(systemPrompt, userPrompt)
                .timeout(Duration.ofSeconds(30))
                .block();

            if (response != null && response.success() && response.content() != null) {
                return response.content();
            }
            return null;
        } catch (Exception e) {
            log.warn("综合结果失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 执行 LLM 步骤
     */
    private String executeLLMStep(DynamicPlanner.ExecutionStep step) {
        try {
            log.debug("开始执行 LLM 步骤: {}", step.getAction());
            
            var llmServiceOpt = llmServiceManager.getDefaultService();
            if (llmServiceOpt.isEmpty()) {
                log.warn("默认 LLM 服务不可用");
                return "LLM 服务不可用";
            }

            var llmService = llmServiceOpt.get();
            log.debug("使用 LLM 服务: {}, 模型: {}", llmService.getName(), llmService.getCurrentModel().name());

            // 使用 Clara Soul 的系统提示
            String systemPrompt;
            if (soulEngine != null && claraSoul != null) {
                systemPrompt = soulEngine.createPersonalityPrompt(claraSoul);
                log.debug("使用 Clara Soul 系统提示，长度: {}", systemPrompt.length());
            } else {
                // 如果 SoulEngine 不可用，使用默认模板
                systemPrompt = "你是一个专业的AI助手，名字叫 Clara，由 WoAgent 公司开发。请用中文回答用户的问题。";
            }

            String userPrompt = step.getAction();

            // 确保用户提示是中文的
            if (!isChinese(userPrompt)) {
                userPrompt = "请用中文回答：" + userPrompt;
            }

            log.debug("系统提示: {}", systemPrompt);
            log.debug("用户提示: {}", userPrompt);

            var response = llmService.chat(systemPrompt, userPrompt)
                .timeout(Duration.ofSeconds(30))
                .block();

            if (response != null) {
                log.debug("LLM 响应: 成功={}, 内容长度={}", response.success(), response.content() != null ? response.content().length() : 0);
                if (response.success() && response.content() != null) {
                    String content = response.content();
                    log.debug("LLM 回答: {}", content);
                    // 如果回答不是中文，转换为中文
                    if (!isChinese(content)) {
                        content = "分析结果：" + content;
                    }
                    return content;
                } else {
                    log.warn("LLM 响应失败: {}", response.errorMessage());
                    return "LLM 响应无效: " + response.errorMessage();
                }
            } else {
                log.warn("LLM 响应为 null");
                return "LLM 响应无效: 无响应";
            }
        } catch (Exception e) {
            log.error("LLM 执行失败: {}", e.getMessage(), e);
            return "LLM 执行失败: " + e.getMessage();
        }
    }

    /**
     * 检查字符串是否包含中文字符
     */
    private boolean isChinese(String str) {
        if (str == null) return false;
        for (char c : str.toCharArray()) {
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
                Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS ||
                Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION) {
                return true;
            }
        }
        return false;
    }

    /**
     * 执行任务管理步骤
     */
    private String executeTaskStep(DynamicPlanner.ExecutionStep step) {
        if (taskListManager == null) {
            return "TaskListManager 不可用";
        }

        try {
            if (step.getAction().contains("创建任务")) {
                String taskListId = currentTaskListId;
                if (taskListId == null) {
                    TaskList newList = taskListManager.createTaskList("CLI-TaskList-" + System.currentTimeMillis(), "CLI 创建的任务列表", agentId);
                    taskListId = newList.getTaskListId();
                    currentTaskListId = taskListId;
                }

                TaskItem taskItem = new TaskItem();
                taskItem.setTaskId("task-" + UUID.randomUUID().toString().substring(0, 8));
                taskItem.setTitle(step.getAction());
                taskItem.setDescription(step.getAction());
                taskItem.setStatus(TaskItemStatus.PENDING);
                taskItem.setPriority(TaskPriority.MEDIUM);
                taskItem.setCreatedBy(agentId);
                taskItem.setAssignedAgent(agentId);

                taskListManager.addTaskItems(taskListId, List.of(taskItem));
                log.info("任务创建成功: {}", taskItem.getTaskId());
                return "任务创建成功: " + taskItem.getTaskId();

            } else if (step.getAction().contains("列出任务")) {
                if (currentTaskListId != null) {
                    int[] stats = taskListManager.getTaskListStatistics(currentTaskListId);
                    return String.format("任务列表: 总计=%d, 已完成=%d, 进行中=%d, 待处理=%d",
                        stats[0], stats[1], stats[2], stats[3]);
                }
                return "暂无任务列表，请先创建任务";
            }
            return "任务操作完成";
        } catch (Exception e) {
            log.error("任务操作失败: {}", e.getMessage());
            return "任务操作失败: " + e.getMessage();
        }
    }

    /**
     * 执行团队协作步骤
     */
    private String executeSwarmStep(DynamicPlanner.ExecutionStep step) {
        if (swarmService == null) {
            return "SwarmService 不可用";
        }

        try {
            String action = step.getAction();

            if (action.contains("创建团队")) {
                // 从参数中提取团队名称
                String teamName = extractTeamName(action, step.getParameters());
                if (teamName == null || teamName.isEmpty()) {
                    return "团队名称不能为空";
                }

                // 真实调用 SwarmService 创建团队
                var swarm = swarmService.createSwarm(
                    null,
                    teamName,
                    "由智能体 " + agentName + " 创建",
                    "default",
                    agentId
                ).block(Duration.ofSeconds(10));

                if (swarm != null) {
                    currentSwarmId = swarm.getSwarmId();
                    return "团队创建成功: " + teamName + " (ID: " + currentSwarmId + ")";
                } else {
                    return "团队创建失败: 返回结果为空";
                }

            } else if (action.contains("列出团队")) {
                // 真实调用 SwarmService 列出团队
                var swarms = swarmService.getAllSwarms().collectList().block();
                if (swarms != null && !swarms.isEmpty()) {
                    StringBuilder sb = new StringBuilder("团队列表:\n");
                    for (var swarm : swarms) {
                        String currentMarker = swarm.getSwarmId().equals(currentSwarmId) ? " (当前)" : "";
                        sb.append(String.format("  - %s (ID: %s)%s\n",
                            swarm.getName(), swarm.getSwarmId(), currentMarker));
                    }
                    return sb.toString();
                } else {
                    return "暂无团队";
                }

            } else if (action.contains("发送消息") || action.contains("通知")) {
                // 从参数中提取消息内容
                String message = extractMessage(action, step.getParameters());
                if (message == null || message.isEmpty()) {
                    return "消息内容不能为空";
                }

                if (currentSwarmId == null) {
                    return "当前不在团队中，无法发送消息";
                }

                // 真实调用 SwarmService 发送消息
                swarmService.sendMessage(currentSwarmId, agentId, agentName, message, agentType)
                    .block(Duration.ofSeconds(5));
                return "消息已发送到团队: " + message;
            }

            return "团队操作完成: " + action;
        } catch (Exception e) {
            log.error("团队操作失败: {}", e.getMessage());
            return "团队操作失败: " + e.getMessage();
        }
    }

    /**
     * 从动作或参数中提取团队名称
     */
    private String extractTeamName(String action, Map<String, Object> parameters) {
        // 优先从参数中获取
        if (parameters != null && parameters.containsKey("name")) {
            return parameters.get("name").toString();
        }
        if (parameters != null && parameters.containsKey("teamName")) {
            return parameters.get("teamName").toString();
        }

        // 从动作文本中提取
        String[] keywords = {"创建团队", "新建团队"};
        for (String keyword : keywords) {
            int index = action.indexOf(keyword);
            if (index >= 0) {
                String remaining = action.substring(index + keyword.length()).trim();
                if (!remaining.isEmpty()) {
                    // 提取第一个词作为团队名称
                    String[] words = remaining.split("[\\s,，。]");
                    if (words.length > 0 && !words[0].isEmpty()) {
                        return words[0];
                    }
                }
            }
        }

        return "默认团队-" + System.currentTimeMillis();
    }

    /**
     * 从动作或参数中提取消息内容
     */
    private String extractMessage(String action, Map<String, Object> parameters) {
        // 优先从参数中获取
        if (parameters != null && parameters.containsKey("message")) {
            return parameters.get("message").toString();
        }
        if (parameters != null && parameters.containsKey("content")) {
            return parameters.get("content").toString();
        }

        // 从动作文本中提取
        String[] keywords = {"发送消息", "通知", "告知"};
        for (String keyword : keywords) {
            int index = action.indexOf(keyword);
            if (index >= 0) {
                String remaining = action.substring(index + keyword.length()).trim();
                if (!remaining.isEmpty()) {
                    return remaining;
                }
            }
        }

        return action;
    }

    /**
     * 执行技能步骤
     */
    private String executeSkillStep(DynamicPlanner.ExecutionStep step) {
        if (skillExecutor == null) {
            return "SkillExecutor 不可用";
        }

        try {
            String action = step.getAction();
            String skillName = null;
            Map<String, Object> inputParams = new HashMap<>();

            // 从步骤中提取技能名称和参数
            if (step.getParameters() != null) {
                Object skill = step.getParameters().get("skill");
                if (skill != null) {
                    skillName = skill.toString();
                }
                inputParams.putAll(step.getParameters());
            }

            // 如果没有指定技能名称，从动作中推断
            if (skillName == null || skillName.isEmpty()) {
                if (action.contains("分析")) {
                    skillName = "analysis";
                } else if (action.contains("搜索")) {
                    skillName = "web-search";
                } else if (action.contains("报告") || action.contains("生成")) {
                    skillName = "report-generation";
                } else if (action.contains("学术")) {
                    skillName = "academic-analysis";
                }
            }

            // 设置默认输入
            inputParams.putIfAbsent("query", action);
            inputParams.putIfAbsent("userRequest", action);

            if (skillName != null && !skillName.isEmpty()) {
                thinkingState.recordEvent(currentThinkingSession.getSessionId(),
                    ThinkingState.State.EXECUTING, "执行技能: " + skillName);

                // 真实调用 SkillExecutor
                var result = skillExecutor.executeByName(skillName, inputParams)
                    .timeout(Duration.ofSeconds(60))
                    .block();

                if (result != null && result.isSuccess()) {
                    Object output = result.getOutput().get("result");
                    return output != null ? output.toString() : "技能执行成功";
                } else if (result != null) {
                    return "技能执行失败: " + result.getError();
                }
            }

            return "技能执行完成: " + action;
        } catch (Exception e) {
            log.error("技能执行失败: {}", e.getMessage());
            return "技能执行失败: " + e.getMessage();
        }
    }

    /**
     * 执行工具步骤
     */
    private String executeToolStep(DynamicPlanner.ExecutionStep step) {
        try {
            String tool = step.getTool();
            String action = step.getAction();

            // 根据工具名称或动作内容判断执行哪种工具
            if ("web_search".equals(tool) || "tool".equals(tool) ||
                action.contains("搜索") || action.contains("查找") || action.contains("查询")) {
                // 执行联网搜索
                return executeWebSearch(step);
            } else if ("file".equals(tool) || action.contains("文件") || action.contains("读写")) {
                // 执行文件操作
                return executeFileOperation(step);
            } else if ("database".equals(tool) || action.contains("数据库") || action.contains("查询数据")) {
                // 执行数据库操作
                return executeDatabaseOperation(step);
            }

            return "工具执行完成: " + tool + " (" + action + ")";
        } catch (Exception e) {
            log.error("工具执行失败: {}", e.getMessage());
            return "工具执行失败: " + e.getMessage();
        }
    }

    /**
     * 执行文件操作
     */
    private String executeFileOperation(DynamicPlanner.ExecutionStep step) {
        if (toolExecutor == null) {
            return "ToolExecutor 不可用，无法执行文件操作";
        }

        try {
            String action = step.getAction();
            Map<String, Object> parameters = step.getParameters();

            // 从参数中提取文件路径和操作类型
            String filePath = extractParameter(parameters, "path", "file", "filePath");
            String operation = extractParameter(parameters, "operation", "action", "type");

            if (filePath == null || filePath.isEmpty()) {
                return "文件路径不能为空";
            }

            // 根据操作类型执行相应的文件操作
            if (operation == null) {
                // 从动作中推断操作类型
                if (action.contains("读取") || action.contains("查看")) {
                    operation = "read";
                } else if (action.contains("写入") || action.contains("创建")) {
                    operation = "write";
                } else if (action.contains("删除")) {
                    operation = "delete";
                } else if (action.contains("列出") || action.contains("列表")) {
                    operation = "list";
                }
            }

            // 使用 ToolExecutor 执行文件操作
            Map<String, Object> toolParams = new HashMap<>();
            toolParams.put("path", filePath);
            toolParams.put("operation", operation);
            if (parameters != null) {
                toolParams.putAll(parameters);
            }

            var result = toolExecutor.execute("file_operation", toolParams)
                .timeout(Duration.ofSeconds(30))
                .block();

            if (result != null && result.isSuccess()) {
                Object outputObj = result.getOutput();
                if (outputObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> output = (Map<String, Object>) outputObj;
                    Object resultData = output.get("result");
                    return resultData != null ? resultData.toString() : "文件操作执行成功";
                }
                return "文件操作执行成功";
            } else if (result != null) {
                return "文件操作失败: " + result.getError();
            }

            return "文件操作执行完成: " + action;
        } catch (Exception e) {
            log.error("文件操作失败: {}", e.getMessage());
            return "文件操作失败: " + e.getMessage();
        }
    }

    /**
     * 执行数据库操作
     */
    private String executeDatabaseOperation(DynamicPlanner.ExecutionStep step) {
        if (toolExecutor == null) {
            return "ToolExecutor 不可用，无法执行数据库操作";
        }

        try {
            String action = step.getAction();
            Map<String, Object> parameters = step.getParameters();

            // 从参数中提取查询语句和数据库信息
            String query = extractParameter(parameters, "query", "sql", "statement");
            String database = extractParameter(parameters, "database", "db", "datasource");

            if (query == null || query.isEmpty()) {
                return "查询语句不能为空";
            }

            // 使用 ToolExecutor 执行数据库操作
            Map<String, Object> toolParams = new HashMap<>();
            toolParams.put("query", query);
            if (database != null && !database.isEmpty()) {
                toolParams.put("database", database);
            }
            if (parameters != null) {
                toolParams.putAll(parameters);
            }

            var result = toolExecutor.execute("database_query", toolParams)
                .timeout(Duration.ofSeconds(30))
                .block();

            if (result != null && result.isSuccess()) {
                Object outputObj = result.getOutput();
                if (outputObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> output = (Map<String, Object>) outputObj;
                    Object resultData = output.get("result");
                    return resultData != null ? resultData.toString() : "数据库操作执行成功";
                }
                return "数据库操作执行成功";
            } else if (result != null) {
                return "数据库操作失败: " + result.getError();
            }

            return "数据库操作执行完成: " + action;
        } catch (Exception e) {
            log.error("数据库操作失败: {}", e.getMessage());
            return "数据库操作失败: " + e.getMessage();
        }
    }

    /**
     * 从参数映射中提取参数值（支持多个可能的键名）
     */
    private String extractParameter(Map<String, Object> parameters, String... keys) {
        if (parameters == null || keys == null) {
            return null;
        }

        for (String key : keys) {
            Object value = parameters.get(key);
            if (value != null) {
                return value.toString();
            }
        }

        return null;
    }

    /**
     * 执行联网搜索
     */
    private String executeWebSearch(DynamicPlanner.ExecutionStep step) {
        try {
            // 从步骤中提取搜索查询
            String query = step.getAction();
            if (query == null || query.isEmpty()) {
                return "搜索查询为空";
            }

            // 提取实际查询（去掉"搜索"等前缀）
            String searchQuery = query.replaceAll(".*搜索", "").replaceAll(".*查找", "").trim();
            if (searchQuery.isEmpty()) {
                searchQuery = query;
            }

            thinkingState.recordEvent(currentThinkingSession.getSessionId(),
                ThinkingState.State.EXECUTING, "执行搜索: " + searchQuery);

            // 优先使用 ToolExecutor 执行 MCP 注册的搜索工具
            // MCP 工具名称优先级：
            //   duckduckgo-websearch 提供: search, fetch_content
            //   @ericthered926/duckduckgo-mcp-server 提供: duckduckgo_web_search, duckduckgo_news_search
            String[] searchToolNames = {
                "search",                    // duckduckgo-websearch 的搜索工具
                "duckduckgo_web_search",     // @ericthered926 的网页搜索工具
                "duckduckgo_news_search",    // @ericthered926 的新闻搜索工具
                "duckduckgo_search",         // 通用备选名称
                "web_search"                 // 通用备选名称
            };
            if (toolExecutor != null) {
                for (String toolName : searchToolNames) {
                    try {
                        Map<String, Object> params = new HashMap<>();
                        params.put("query", searchQuery);
                        // 不同 MCP 工具使用不同的参数名
                        if ("search".equals(toolName)) {
                            params.put("max_results", 10);
                        } else if ("duckduckgo_web_search".equals(toolName) || "duckduckgo_news_search".equals(toolName)) {
                            params.put("limit", 10);
                            params.put("region", "cn-zh");
                        } else {
                            params.put("num_results", 5);
                        }

                        var toolResult = toolExecutor.execute(toolName, params)
                            .timeout(Duration.ofSeconds(45))
                            .block();

                        if (toolResult != null && toolResult.isSuccess()) {
                            Object output = toolResult.getOutput();
                            String resultText = extractToolOutput(output);
                            if (resultText != null && !resultText.isEmpty()) {
                                log.info("搜索工具 {} 执行成功，结果长度: {}", toolName, resultText.length());
                                return resultText;
                            }
                        }
                    } catch (Exception e) {
                        log.debug("搜索工具 {} 不可用: {}", toolName, e.getMessage());
                    }
                }
            }

            // 备选：使用 SkillExecutor 执行 web-search 技能
            if (skillExecutor != null) {
                try {
                    Map<String, Object> params = new HashMap<>();
                    params.put("query", searchQuery);
                    params.put("numResults", 5);

                    var skillResult = skillExecutor.executeByName("web-search", params)
                        .timeout(Duration.ofSeconds(30))
                        .block();

                    if (skillResult != null && skillResult.isSuccess()) {
                        Object output = skillResult.getOutput().get("result");
                        return output != null ? output.toString() : "搜索完成";
                    }
                } catch (Exception e) {
                    log.debug("技能执行异常: {}, 降级到 LLM", e.getMessage());
                }
            }

            // 最终降级：使用 LLM 回答（明确标注无联网能力）
            if (llmServiceManager != null) {
                return executeSearchWithLLM(searchQuery);
            }

            return "搜索执行完成: " + searchQuery;
        } catch (Exception e) {
            log.error("搜索执行失败: {}", e.getMessage());
            return "搜索执行失败: " + e.getMessage();
        }
    }

    /**
     * 从工具执行结果中提取文本输出
     * 处理 MCP 工具返回的多种格式：String、Map（含 content 数组）、直接文本
     */
    private String extractToolOutput(Object output) {
        if (output == null) {
            return null;
        }
        if (output instanceof String) {
            return (String) output;
        }
        if (output instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> outputMap = (Map<String, Object>) output;
            // MCP tools/call 返回 content 数组格式
            Object content = outputMap.get("content");
            if (content instanceof List) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> contentList = (List<Map<String, Object>>) content;
                StringBuilder sb = new StringBuilder();
                for (Map<String, Object> item : contentList) {
                    if ("text".equals(item.get("type"))) {
                        sb.append(item.get("text"));
                    }
                }
                if (sb.length() > 0) {
                    return sb.toString();
                }
            }
            // 尝试 result 字段
            Object resultData = outputMap.get("result");
            if (resultData != null) {
                return resultData.toString();
            }
            return outputMap.toString();
        }
        return output.toString();
    }

    /**
     * 使用 LLM 执行搜索（降级方案）
     */
    private String executeSearchWithLLM(String searchQuery) {
        try {
            var llmServiceOpt = llmServiceManager.getDefaultService();
            if (llmServiceOpt.isEmpty()) {
                return "搜索执行失败: LLM 服务不可用";
            }

            var llmService = llmServiceOpt.get();

            // 明确告知 LLM 没有联网能力，避免编造虚假数据
            String systemPrompt = "你是一个AI助手。请注意，你当前没有联网搜索能力，无法获取实时信息。" +
                "请诚实地告诉用户你无法获取实时数据，不要编造任何搜索结果或实时信息。" +
                "你可以基于已有知识提供一般性建议。用中文回答。";
            String userPrompt = "用户想搜索以下内容但联网搜索不可用：" + searchQuery +
                "\n\n请诚实地说明你无法获取实时信息，然后基于已有知识提供一般性建议。";

            var response = llmService.chat(systemPrompt, userPrompt)
                .timeout(Duration.ofSeconds(60))
                .block();

            if (response != null && response.success() && response.content() != null) {
                return response.content();
            }

            return "搜索执行完成: " + searchQuery;
        } catch (Exception e) {
            log.error("LLM 搜索失败: {}", e.getMessage());
            return "搜索执行失败: " + e.getMessage();
        }
    }

    /**
     * 格式化执行结果
     */
    private String formatExecutionResult(ComponentCoordinator.ExecutionResult execResult) {
        if (execResult == null) {
            return "执行完成，无结果";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("任务执行完成\n\n");

        // 显示步骤结果
        if (execResult.getStepResults() != null) {
            sb.append("执行详情:\n");
            for (ComponentCoordinator.StepResult step : execResult.getStepResults()) {
                String status = step.isSuccess() ? "成功" : (step.isSkipped() ? "跳过" : "失败");
                sb.append(String.format("- 步骤%s [%s]: %s\n",
                    step.getStepId(),
                    status,
                    step.getAction()));
                if (!step.isSuccess() && step.getErrorMessage() != null) {
                    sb.append(String.format("  错误: %s\n", step.getErrorMessage()));
                }
            }
        }

        sb.append("\n").append(execResult.getSummary());
        return sb.toString();
    }

    /**
     * 获取思考状态显示
     */
    private String getThinkingStateDisplay() {
        if (thinkingState == null || currentThinkingSession == null) {
            return "";
        }
        return thinkingState.formatThinkingState(currentThinkingSession.getSessionId());
    }

    /**
     * 使用 LLM 理解意图并执行任务
     * 支持自然语言交互、CLI 命令解析和灵活的任务处理
     *
     * @param input 用户输入
     * @param config 配置参数
     * @param hookContext Cybernetics 闭环 Hook 上下文（可空）
     * @return 执行结果
     */
    private String handleWithLLM(String input, Map<String, Object> config, HookContext hookContext) {
        log.info("SmartAgent {} using LLM to understand: {}", agentId, input);

        try {
            // ===== Cybernetics 闭环：PRE_DECISION 阶段 =====
            // 决策前验证用户输入
            triggerPreDecisionHook(hookContext);

            // 1. 使用 LLM 理解意图（带超时控制）
            IntentResult intentResult = understandIntentWithTimeout(input);
            log.info("Intent recognized: {} with confidence {}",
                intentResult.getIntentType(), intentResult.getConfidence());

            // ===== Cybernetics 闭环：POST_DECISION 阶段 =====
            // 决策后验证 IntentResult
            triggerPostDecisionHook(hookContext, intentResult);

            // 2. 根据意图执行相应操作
            String result = executeIntent(intentResult, config);

            // 3. 生成自然语言响应
            return generateNaturalResponse(intentResult, result);

        } catch (Exception e) {
            log.error("LLM processing error", e);
            // 检查是否是超时异常
            if (e.getCause() instanceof TimeoutException) {
                log.warn("Intent recognition timeout after {}ms", INTENT_RECOGNITION_TIMEOUT_MS);
                return "意图识别超时，请使用更明确的指令。";
            }
            return handleLegacy(input);
        }
    }

    /**
     * 使用 LLM 理解用户意图（带超时控制）
     * 超时时间为 5 秒，超时时会抛出异常
     */
    private IntentResult understandIntentWithTimeout(String input) {
        var llmServiceOpt = llmServiceManager.getDefaultService();
        if (llmServiceOpt.isEmpty()) {
            return new IntentResult("GENERAL", 0.5, Map.of("query", input), "LLM 服务不可用");
        }

        var llmService = llmServiceOpt.get();

        // 构建系统提示
        String systemPrompt = buildIntentRecognitionPrompt();

        // 调用 LLM（带超时）
        List<Message> messages = Arrays.asList(
            new SystemMessage(systemPrompt),
            new UserMessage(input)
        );

        // 使用 timeout 操作符设置超时
        var response = llmService.chat(messages)
            .timeout(Duration.ofMillis(INTENT_RECOGNITION_TIMEOUT_MS))
            .block();
            
        if (response == null || !response.success() || response.content() == null) {
            return new IntentResult("GENERAL", 0.5, Map.of("query", input), "LLM 响应失败");
        }

        // 解析 LLM 返回的 JSON
        return parseIntentResult(response.content());
    }

    /**
     * 构建意图识别的系统提示
     */
    private String buildIntentRecognitionPrompt() {
        return """
            你是一个智能意图识别助手。请分析用户输入，识别其意图并返回 JSON 格式。
            
            支持的意图类型：
            - CREATE_TASK: 创建任务
            - LIST_TASK: 列出任务
            - COMPLETE_TASK: 完成任务
            - GET_TASK: 查看任务详情
            - CREATE_SWARM: 创建团队
            - LIST_SWARM: 列出团队
            - SWARM_CHAT: 团队对话
            - EXECUTE_SKILL: 执行技能
            - SEARCH: 搜索/联网查询
            - GENERAL: 一般对话
            
            返回 JSON 格式：
            {
              "intentType": "意图类型",
              "confidence": 置信度 (0.0-1.0),
              "parameters": {相关参数},
              "reply": "给用户的回复"
            }
            
            示例：
            用户："帮我创建一个任务，标题是学习 Java"
            返回：{"intentType":"CREATE_TASK","confidence":0.95,"parameters":{"title":"学习 Java"},"reply":"好的，我来帮你创建任务"}
            
            用户："列出我的任务"
            返回：{"intentType":"LIST_TASK","confidence":0.98,"parameters":{"limit":10},"reply":"我来帮你查看任务列表"}
            
            现在请分析用户输入：
            """;
    }

    /**
     * 解析 LLM 返回的意图结果
     * 使用 Jackson ObjectMapper 解析 JSON
     */
    @SuppressWarnings("unchecked")
    private IntentResult parseIntentResult(String llmResponse) {
        try {
            // 清理 Markdown 代码块标记
            String json = llmResponse.trim();
            if (json.startsWith("```json")) {
                json = json.substring(7);
            }
            if (json.endsWith("```")) {
                json = json.substring(0, json.length() - 3);
            }
            json = json.trim();

            // 使用 Jackson 解析 JSON
            Map<String, Object> resultMap = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});

            // 提取 intentType
            String intentType = (String) resultMap.get("intentType");
            if (intentType == null || intentType.trim().isEmpty()) {
                intentType = "GENERAL";
            }

            // 提取 confidence
            double confidence = 0.5;
            Object confObj = resultMap.get("confidence");
            if (confObj instanceof Number) {
                confidence = ((Number) confObj).doubleValue();
            } else if (confObj != null) {
                try {
                    confidence = Double.parseDouble(confObj.toString());
                } catch (NumberFormatException e) {
                    log.warn("Failed to parse confidence: {}", confObj);
                }
            }

            // 提取 reply
            String reply = (String) resultMap.get("reply");

            // 提取 parameters
            Map<String, Object> parameters = (Map<String, Object>) resultMap.get("parameters");
            if (parameters == null) {
                parameters = new HashMap<>();
            }

            return new IntentResult(intentType, confidence, parameters, reply);

        } catch (JsonProcessingException e) {
            log.error("Failed to parse JSON response: {}", llmResponse, e);
            return new IntentResult("GENERAL", 0.5, Map.of("query", llmResponse), "JSON 解析失败：" + e.getMessage());
        } catch (Exception e) {
            log.error("Parse intent result error", e);
            return new IntentResult("GENERAL", 0.5, Map.of("query", llmResponse), "解析失败：" + e.getMessage());
        }
    }

    /**
     * 根据意图执行操作
     * 使用配置化的意图类型和意图处理器
     */
    private String executeIntent(IntentResult intent, Map<String, Object> config) {
        String intentType = intent.getIntentType();
        
        // 1. 如果配置了 IntentManager，优先使用配置化的意图处理器
        if (intentManager != null && intentManager.hasHandler(intentType)) {
            log.info("Using configured intent handler for: {}", intentType);
            try {
                return executeWithIntentManager(intent, config);
            } catch (Exception e) {
                log.error("Intent handler execution failed, falling back to built-in logic", e);
            }
        }
        
        // 2. 使用 IntentType 枚举验证意图类型
        IntentType type = IntentType.fromName(intentType);
        if (type != null) {
            log.info("Recognized intent type: {}", type);
        } else {
            log.warn("Unknown intent type: {}, using GENERAL", intentType);
            intentType = "GENERAL";
        }
        
        // 3. 降级到内置处理逻辑
        return executeBuiltInIntent(intent, config);
    }
    
    /**
     * 使用 IntentManager 执行意图
     */
    private String executeWithIntentManager(IntentResult intent, Map<String, Object> config) {
        try {
            String userId = config != null ? (String) config.get("userId") : "default-user";
            String sessionId = config != null ? (String) config.get("sessionId") : "default-session";
            
            // 使用 IntentManager 执行意图
            var future = intentManager.executeIntent(
                intent.getIntentType(),
                intent.getParameters(),
                userId,
                sessionId
            );
            
            // 阻塞获取结果（带超时）
            var result = future.get(INTENT_RECOGNITION_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
            
            if (result.isSuccess()) {
                return result.getData() != null ? result.getData().toString() : "执行成功";
            } else {
                return "执行失败：" + result.getErrorMessage();
            }
        } catch (Exception e) {
            log.error("IntentManager execution error", e);
            throw new RuntimeException("Intent execution failed", e);
        }
    }
    
    /**
     * 使用内置逻辑执行意图
     */
    private String executeBuiltInIntent(IntentResult intent, Map<String, Object> config) {
        switch (intent.getIntentType()) {
            case "CREATE_TASK":
                return handleCreateTask(intent.getStringParameter("title"));
            case "LIST_TASK":
                return handleListTask();
            case "COMPLETE_TASK":
                return handleCompleteTask(intent.getStringParameter("taskId"));
            case "CREATE_SWARM":
                return handleCreateSwarm(intent.getStringParameter("name"));
            case "LIST_SWARM":
                return handleListSwarm();
            case "SWARM_CHAT":
                return handleSwarmChat(intent.getStringParameter("message"));
            case "EXECUTE_SKILL":
            case "SEARCH":
                return handleSkillExecution(intent.getStringParameter("query"));
            default:
                return handleGeneralTask(intent.getStringParameter("query"));
        }
    }

    /**
     * 创建任务
     */
    private String handleCreateTask(String title) {
        if (title == null || title.isEmpty()) {
            return "请提供任务标题";
        }
        
        if (taskListManager == null) {
            return "任务管理器不可用";
        }
        
        try {
            String taskListId = currentTaskListId != null ? currentTaskListId : createOfficialTaskList("CLI 任务");
            TaskItem taskItem = new TaskItem();
            taskItem.setTaskId("task-" + UUID.randomUUID().toString().substring(0, 8));
            taskItem.setTitle(title);
            taskItem.setDescription(title);
            taskItem.setStatus(TaskItemStatus.PENDING);
            taskItem.setPriority(TaskPriority.MEDIUM);
            taskItem.setCreatedBy(agentId);
            taskItem.setAssignedAgent(agentId);
            
            taskListManager.addTaskItems(taskListId, List.of(taskItem));
            currentTaskListId = taskListId;
            
            return "任务已创建：" + title + " (ID: " + taskItem.getTaskId() + ")";
        } catch (Exception e) {
            log.error("Failed to create task", e);
            return "创建任务失败：" + e.getMessage();
        }
    }

    /**
     * 列出任务
     */
    private String handleListTask() {
        if (taskListManager == null || currentTaskListId == null) {
            return "暂无任务列表";
        }
        
        try {
            int[] stats = taskListManager.getTaskListStatistics(currentTaskListId);
            double progress = taskListManager.getTaskListProgress(currentTaskListId);
            
            return String.format("任务列表 (ID: %s)\\n总计：%d | 已完成：%d | 进行中：%d | 待处理：%d\\n进度：%.1f%%",
                currentTaskListId, stats[0], stats[1], stats[2], stats[3], progress);
        } catch (Exception e) {
            log.error("Failed to list tasks", e);
            return "列出任务失败：" + e.getMessage();
        }
    }

    /**
     * 完成任务
     */
    private String handleCompleteTask(String taskId) {
        if (taskId == null || taskId.isEmpty()) {
            return "请提供任务 ID";
        }
        
        if (taskListManager == null) {
            return "任务管理器不可用";
        }
        
        try {
            taskListManager.updateTaskItemStatus(taskId, TaskItemStatus.COMPLETED);
            return "任务已完成：" + taskId;
        } catch (Exception e) {
            log.error("Failed to complete task", e);
            return "完成任务失败：" + e.getMessage();
        }
    }

    /**
     * 创建团队
     */
    private String handleCreateSwarm(String name) {
        if (name == null || name.isEmpty()) {
            return "请提供团队名称";
        }
        
        if (swarmService == null) {
            return "团队服务不可用";
        }
        
        try {
            // 使用 SwarmService 创建团队（参数顺序：swarmId, name, description, workspaceId, createdBy）
            Swarm swarm = swarmService.createSwarm(null, name, "由智能体 " + agentName + " 创建", "default", agentId)
                .block(Duration.ofSeconds(10));
            
            if (swarm != null) {
                currentSwarmId = swarm.getSwarmId();
                return "团队已创建：" + name + " (ID: " + currentSwarmId + ")";
            } else {
                return "创建团队失败：返回结果为空";
            }
        } catch (Exception e) {
            log.error("Failed to create swarm", e);
            return "创建团队失败：" + e.getMessage();
        }
    }

    /**
     * 列出团队
     */
    private String handleListSwarm() {
        if (swarmService == null) {
            return "团队服务不可用";
        }

        try {
            List<Swarm> swarms = swarmService.getAllSwarms().collectList().block();
            if (swarms != null && !swarms.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                sb.append("团队列表：\n");
                for (Swarm swarm : swarms) {
                    String currentMarker = swarm.getSwarmId().equals(currentSwarmId) ? " (当前)" : "";
                    sb.append(String.format("  - %s%s%n", swarm.getName(), currentMarker));
                }
                return sb.toString();
            } else {
                return "暂未加入任何团队";
            }
        } catch (Exception e) {
            log.error("Failed to list swarms", e);
            return "列出团队失败：" + e.getMessage();
        }
    }

    /**
     * 团队对话
     */
    private String handleSwarmChat(String message) {
        if (message == null || message.isEmpty()) {
            return "请提供消息内容";
        }
        
        if (currentSwarmId == null || swarmService == null) {
            return "当前不在团队中";
        }
        
        try {
            swarmService.sendMessage(currentSwarmId, agentId, agentName, message, agentType).block();
            return "消息已发送到团队：" + message;
        } catch (Exception e) {
            log.error("Failed to send swarm message", e);
            return "发送消息失败：" + e.getMessage();
        }
    }

    /**
     * 生成自然语言响应
     */
    private String generateNaturalResponse(IntentResult intent, String result) {
        StringBuilder sb = new StringBuilder();
        
        if (intent.reply != null && !intent.reply.isEmpty()) {
            sb.append(intent.reply).append("\\n\\n");
        }
        
        sb.append(result);
        
        return sb.toString();
    }

    /**
     * 意图识别结果（内部类）
     */
    private static class IntentResult {
        String intentType;
        double confidence;
        Map<String, Object> parameters;
        String reply;

        IntentResult(String intentType, double confidence, Map<String, Object> parameters, String reply) {
            this.intentType = intentType;
            this.confidence = confidence;
            this.parameters = parameters != null ? parameters : new HashMap<>();
            this.reply = reply;
        }

        public String getIntentType() {
            return intentType;
        }

        public double getConfidence() {
            return confidence;
        }

        public Map<String, Object> getParameters() {
            return parameters;
        }

        public Object getParameter(String key) {
            return parameters != null ? parameters.get(key) : null;
        }

        public String getStringParameter(String key) {
            Object value = getParameter(key);
            return value != null ? value.toString() : null;
        }

        @Override
        public String toString() {
            return "IntentResult{" +
                   "intentType='" + intentType + '\'' +
                   ", confidence=" + confidence +
                   ", reply='" + reply + '\'' +
                   ", parameters=" + (parameters != null ? parameters.size() : 0) + " items" +
                   '}';
        }
    }

    /**
     * 原有逻辑（降级使用）
     */
    private String handleLegacy(String input) {
        if (input != null && input.contains("规划")) {
            return handlePlanning(input);
        } else if (input != null && (input.contains("搜索") || input.contains("联网"))) {
            return handleSkillExecution(input);
        } else {
            return handleGeneralTask(input);
        }
    }

    /**
     * 智能体自主团队沟通
     * 当智能体在团队中时，根据任务情况自主决定是否与团队沟通
     */
    private void autonomousTeamCommunication(String taskDescription, String taskResult) {
        try {
            log.info("SmartAgent {} checking autonomous team communication, currentSwarmId={}, swarmService={}",
                agentId, currentSwarmId, swarmService);

            if (currentSwarmId == null) {
                log.info("SmartAgent {} skipping team communication: no swarmId", agentId);
                return;
            }

            if (swarmService == null) {
                log.warn("SmartAgent {} skipping team communication: no swarmService", agentId);
                return;
            }

            // 分析任务是否需要团队沟通
            boolean needsTeamCommunication = analyzeCommunicationNeed(taskDescription);
            log.info("SmartAgent {} needs team communication: {}", agentId, needsTeamCommunication);
            if (!needsTeamCommunication) {
                return;
            }

            // 1. 向团队通报任务接收
            log.info("SmartAgent {} reporting task received to team", agentId);
            reportToTeam("task_received", "已接收任务: " + truncate(taskDescription, 100));

            // 2. 如果任务产生了一些成果，向团队通报
            if (taskResult != null && taskResult.length() > 50) {
                String summary = summarizeResult(taskResult);
                log.info("SmartAgent {} reporting task progress to team", agentId);
                reportToTeam("task_progress", summary);
            }

            // 3. 如果有任务列表，向团队通报进展
            if (currentTaskListId != null && taskListManager != null) {
                try {
                    int[] stats = taskListManager.getTaskListStatistics(currentTaskListId);
                    StringBuilder progress = new StringBuilder("【任务进展通报】\n");
                    progress.append(String.format("TaskList: %s\n", currentTaskListId));
                    progress.append(String.format("总计: %d | 已完成: %d | 进行中: %d | 待处理: %d\n",
                        stats[0], stats[1], stats[2], stats[3]));
                    progress.append(String.format("进度: %.1f%%", taskListManager.getTaskListProgress(currentTaskListId)));
                    log.info("SmartAgent {} reporting task list update to team", agentId);
                    reportToTeam("task_update", progress.toString());
                } catch (Exception e) {
                    log.warn("Failed to report task list update", e);
                }
            }

            log.info("SmartAgent {} completed autonomous team communication", agentId);

        } catch (Exception e) {
            log.error("Failed to communicate with team", e);
        }
    }

    /**
     * 分析是否需要团队沟通
     * 基于任务描述判断是否需要与团队协作
     */
    private boolean analyzeCommunicationNeed(String taskDescription) {
        if (taskDescription == null || taskDescription.isEmpty()) {
            return false;
        }

        // 需要团队沟通的关键词
        String[] teamKeywords = {
            "团队", "协作", "讨论", "共识", "方案", "计划",
            "运营", "内容", "策略", "分析", "报告", "审核",
            "确认", "同意", "审批", "决策", "选择", "评估"
        };

        String lowerTask = taskDescription.toLowerCase();
        for (String keyword : teamKeywords) {
            if (lowerTask.contains(keyword.toLowerCase())) {
                return true;
            }
        }

        // Task List 存在也需要沟通
        return currentTaskListId != null;
    }

    /**
     * 生成任务结果摘要
     */
    private String summarizeResult(String result) {
        if (result == null || result.isEmpty()) {
            return "任务完成，无输出";
        }

        // 如果结果太长，进行摘要
        if (result.length() > 200) {
            return "【任务摘要】\n" + result.substring(0, 200) + "...\n(内容已截断)";
        }

        return "【任务结果】\n" + result;
    }

    /**
     * 截断字符串到指定长度
     */
    private String truncate(String str, int maxLength) {
        if (str == null) return "";
        if (str.length() <= maxLength) return str;
        return str.substring(0, maxLength) + "...";
    }

    private String handlePlanning(String input) {
        log.info("SmartAgent {} handling planning: {}", agentId, input);
        StringBuilder sb = new StringBuilder();
        sb.append("📋 任务规划报告\n\n");

        sb.append("【团队协作流程】\n");
        sb.append("1. 接收复杂任务\n");
        sb.append("2. 任务分解分析\n");
        sb.append("3. 向团队通报分解结果\n");
        sb.append("4. 讨论并确认疑问\n");
        sb.append("5. 等待团队共识\n");
        sb.append("6. 创建正式 Task List\n");
        sb.append("7. 执行并更新进展\n");
        sb.append("8. 与其他团队交接任务\n\n");

        // 使用 TaskListManager 创建正式的 TaskList 和 TaskItem
        String taskListId = createOfficialTaskList(input);

        // 获取生成的任务项 - 添加空检查
        List<com.weiransoft.woagent.business.longtask.entity.TaskItem> plannedTasks = new ArrayList<>();
        if (taskListManager != null && taskListId != null) {
            try {
                plannedTasks = taskListManager.getTaskItems(taskListId);
            } catch (Exception e) {
                log.warn("Failed to get task items from TaskListManager", e);
            }
        }

        // 自主向团队通报任务列表
        if (currentSwarmId != null && !plannedTasks.isEmpty()) {
            StringBuilder teamMsg = new StringBuilder();
            teamMsg.append("【任务规划通报】\n");
            teamMsg.append("我已接收到任务并完成初步规划，生成以下任务清单：\n\n");
            for (com.weiransoft.woagent.business.longtask.entity.TaskItem task : plannedTasks) {
                teamMsg.append(String.format("📌 [%s] %s\n   状态: %s\n   优先级: %s\n\n",
                    task.getTaskId(), task.getTitle(), task.getStatus(), task.getPriority()));
            }
            teamMsg.append("请团队成员确认是否有疑问或补充。");
            reportToTeam("planning_notification", teamMsg.toString());
        }

        // 报告当前 Task List 状态
        sb.append("【当前 Task List】\n");
        if (taskListManager != null && taskListId != null) {
            try {
                int[] stats = taskListManager.getTaskListStatistics(taskListId);
                sb.append(String.format("  TaskList ID: %s\n", taskListId));
                sb.append(String.format("  总计: %d | 已完成: %d | 进行中: %d | 待处理: %d\n",
                    stats[0], stats[1], stats[2], stats[3]));
                sb.append(String.format("  进度: %.1f%%\n", taskListManager.getTaskListProgress(taskListId)));
            } catch (Exception e) {
                log.warn("Failed to get task list stats", e);
                sb.append("  (获取任务列表统计失败)\n");
            }
        } else {
            sb.append("  (TaskListManager 未初始化)\n");
        }

        if (currentSwarmId != null) {
            sb.append(String.format("\n【当前团队】%s\n", currentSwarmId));
            sb.append("【团队协作】已向团队通报任务规划\n");
        }

        return sb.toString();
    }

    /**
     * 使用 TaskListManager 创建正式的 TaskList
     */
    private String createOfficialTaskList(String input) {
        if (taskListManager == null) {
            log.warn("TaskListManager not available, skipping official task list creation");
            return null;
        }

        try {
            // 创建任务清单
            String taskListName = "SmartAgent-" + agentName + "-" + System.currentTimeMillis();
            TaskList taskList = taskListManager.createTaskList(
                taskListName,
                input,
                agentId
            );
            currentTaskListId = taskList.getTaskListId();

            // 根据任务描述生成任务项
            List<com.weiransoft.woagent.business.longtask.entity.TaskItem> items =
                generateOfficialTaskItems(input);

            // 批量添加任务项
            try {
                taskListManager.addTaskItems(currentTaskListId, items);
            } catch (Exception e) {
                log.warn("Failed to add task items to TaskListManager", e);
            }

            log.info("SmartAgent {} created official TaskList: {} with {} items",
                agentId, currentTaskListId, items.size());

            return currentTaskListId;
        } catch (Exception e) {
            log.error("Failed to create official TaskList", e);
            return null;
        }
    }

    /**
     * 根据任务描述生成正式的任务项
     * 重构：拆分为多个小方法，提高可读性和可维护性
     */
    private List<com.weiransoft.woagent.business.longtask.entity.TaskItem> generateOfficialTaskItems(String input) {
        List<com.weiransoft.woagent.business.longtask.entity.TaskItem> tasks = new ArrayList<>();

        // 预处理任务内容
        String taskContent = preprocessTaskContent(input);

        // 分割任务段落
        String[] segments = taskContent.split("[\\n；;]");

        // 解析任务项
        int id = 1;
        for (String segment : segments) {
            List<String> items = parseTaskSegment(segment);
            for (String item : items) {
                if (id > 20) break; // 限制任务数量

                TaskItem taskItem = createTaskItem(item, id);
                tasks.add(taskItem);
                id++;
            }
            if (id > 20) break;
        }

        // 如果没有识别到任务，添加默认任务
        if (tasks.isEmpty()) {
            tasks.add(createDefaultTask(input));
        }

        return tasks;
    }

    /**
     * 预处理任务内容，移除无关前缀
     */
    private String preprocessTaskContent(String input) {
        String taskContent = input.trim();
        if (taskContent.contains("请") && taskContent.contains("规划任务")) {
            int planIndex = taskContent.indexOf("规划任务");
            if (planIndex >= 0) {
                taskContent = taskContent.substring(planIndex + 4);
            }
        }
        return taskContent;
    }

    /**
     * 解析任务段落，提取任务项
     */
    private List<String> parseTaskSegment(String segment) {
        List<String> items = new ArrayList<>();
        String line = segment.trim();

        // 跳过空行或过短的行
        if (line.isEmpty() || line.length() < 3) {
            return items;
        }

        // 跳过非任务描述的句子
        if ((line.contains("请") || line.contains("你")) && line.length() < 15) {
            return items;
        }

        // 清理行内容
        line = cleanTaskLine(line);

        // 分割任务项
        String[] taskItems = line.split("[，,；;]");
        for (String item : taskItems) {
            item = item.trim();
            if (item.isEmpty() || item.length() < 3) continue;

            // 移除编号前缀
            item = item.replaceFirst("^[0-9①②③④⑤⑥⑦⑧⑨\\s、。）\\)\\]]+", "");
            if (!item.isEmpty()) {
                items.add(item);
            }
        }

        return items;
    }

    /**
     * 清理任务行，移除无关前缀
     */
    private String cleanTaskLine(String line) {
        line = line.replaceFirst("^[，。、\\s]*包括[：:]*", "");
        line = line.replaceFirst("^[，。、\\s]*包含[：:]*", "");
        line = line.replaceFirst("^[，。、\\s]*其中[：:]*", "");
        return line;
    }

    /**
     * 创建任务项
     */
    private TaskItem createTaskItem(String title, int id) {
        TaskItem taskItem = new TaskItem();
        taskItem.setTaskId(String.format("ti-%s-%d", agentId.substring(0, 8), id));
        taskItem.setTitle(title);
        taskItem.setDescription(title);
        taskItem.setStatus(TaskItemStatus.PENDING);
        taskItem.setPriority(TaskPriority.MEDIUM);
        taskItem.setCreatedBy(agentId);
        taskItem.setAssignedAgent(agentId);
        return taskItem;
    }

    /**
     * 创建默认任务
     */
    private TaskItem createDefaultTask(String input) {
        TaskItem defaultTask = new TaskItem();
        defaultTask.setTaskId(String.format("ti-%s-default", agentId.substring(0, 8)));
        defaultTask.setTitle("任务分析与分解");
        defaultTask.setDescription(input);
        defaultTask.setStatus(TaskItemStatus.PENDING);
        defaultTask.setPriority(TaskPriority.MEDIUM);
        defaultTask.setCreatedBy(agentId);
        defaultTask.setAssignedAgent(agentId);
        return defaultTask;
    }

    private String handleGeneralTask(String input) {
        if (input.contains("TODO") || input.contains("任务") || input.contains("Task")) {
            return generateTaskListReport(input);
        }

        // 尝试使用 LLM 进行通用对话
        String llmResponse = callLLMForGeneralChat(input);
        if (llmResponse != null && !llmResponse.isEmpty()) {
            return llmResponse;
        }

        // 如果 LLM 调用失败，使用默认回复
        return String.format("你好！我是 %s，请问有什么可以帮助你的？\n\n你可以尝试以下命令：\n" +
                           "• 'create task <标题>' - 创建任务\n" +
                           "• 'list tasks' - 列出任务\n" +
                           "• 'help' - 查看帮助", agentName);
    }

    /**
     * 调用 LLM 进行通用对话
     */
    private String callLLMForGeneralChat(String input) {
        try {
            var llmServiceOpt = llmServiceManager.getDefaultService();
            if (llmServiceOpt.isEmpty()) {
                log.warn("LLM 服务不可用");
                return null;
            }

            var llmService = llmServiceOpt.get();

            String systemPrompt = String.format("你是一个友好的助手，名字叫 %s。请用中文回答用户的问题。", agentName);
            List<Message> messages = Arrays.asList(
                new SystemMessage(systemPrompt),
                new UserMessage(input)
            );

            var response = llmService.chat(messages)
                .timeout(Duration.ofSeconds(30))
                .block();

            if (response != null && response.success() && response.content() != null) {
                log.info("LLM 对话成功");
                return response.content();
            }

            log.warn("LLM 响应无效");
            return null;

        } catch (Exception e) {
            log.error("LLM 对话失败: {}", e.getMessage());
            return null;
        }
    }

    private String generateTaskListReport(String task) {
        StringBuilder sb = new StringBuilder();
        sb.append("📝 任务列表报告:\n\n");

        if (taskListManager != null && currentTaskListId != null) {
            try {
                int[] stats = taskListManager.getTaskListStatistics(currentTaskListId);
                sb.append(String.format("TaskList ID: %s\n", currentTaskListId));
                sb.append(String.format("总计: %d | 已完成: %d | 进行中: %d | 待处理: %d\n",
                    stats[0], stats[1], stats[2], stats[3]));
                sb.append(String.format("进度: %.1f%%\n", taskListManager.getTaskListProgress(currentTaskListId)));
            } catch (Exception e) {
                log.warn("Failed to get task list statistics", e);
                sb.append("(获取任务列表统计失败)\n");
            }
        } else {
            sb.append("(暂无任务列表，请先执行规划任务)\n");
        }

        return sb.toString();
    }

    public void reportToTeam(String taskId, String progress) {
        if (currentSwarmId == null || swarmService == null) return;

        String taskStatus = "UNKNOWN";
        if (taskListManager != null && currentTaskListId != null) {
            taskStatus = String.valueOf(taskListManager.getTaskListProgress(currentTaskListId)) + "%";
        }
        String message = String.format("【任务进展通报】\n任务: %s\n进度: %s\n进展: %s",
            taskId, taskStatus, progress);

        swarmService.sendMessage(
            currentSwarmId, agentId, agentName,
            message, agentType
        ).block();
    }

    private Map<String, Object> getTaskListSummary() {
        Map<String, Object> summary = new HashMap<>();
        if (taskListManager != null && currentTaskListId != null) {
            int[] stats = taskListManager.getTaskListStatistics(currentTaskListId);
            summary.put("taskListId", currentTaskListId);
            summary.put("total", stats[0]);
            summary.put("completed", stats[1]);
            summary.put("inProgress", stats[2]);
            summary.put("pending", stats[3]);
            summary.put("progress", taskListManager.getTaskListProgress(currentTaskListId));
        } else {
            summary.put("taskListId", "");
            summary.put("total", 0);
            summary.put("completed", 0);
            summary.put("inProgress", 0);
            summary.put("pending", 0);
            summary.put("progress", 0.0);
        }
        return summary;
    }

    /**
     * 处理技能执行
     * 使用 SkillExecutor 安全地执行技能，避免命令注入风险
     */
    private String handleSkillExecution(String input) {
        log.info("SmartAgent {} using Skill system for: {}", agentId, input);

        if (skillExecutor == null) {
            return "Skill system not available.";
        }

        try {
            // 提取搜索关键词
            String query = extractSearchQuery(input);
            if (query.isEmpty()) {
                return "请输入有效的搜索关键词";
            }

            // 使用 SkillExecutor 执行 agent-browser 技能
            Map<String, Object> skillInput = new HashMap<>();
            skillInput.put("query", query);
            skillInput.put("action", "search");

            var result = skillExecutor.executeByName("agent-browser", skillInput).block();

            if (result == null) {
                return "技能执行失败：未返回结果";
            }

            if (result.isSuccess()) {
                Object output = result.getOutput().get("result");
                return "🔍 搜索结果:\n" + (output != null ? output.toString() : "无结果");
            } else {
                return "搜索失败: " + result.getError();
            }

        } catch (Exception e) {
            log.error("Skill execution error", e);
            return "执行出错，请稍后重试";
        }
    }

    /**
     * 提取搜索关键词
     * 移除搜索相关的指令词，保留实际查询内容
     * 增强安全性：添加输入验证和长度限制
     */
    private String extractSearchQuery(String input) {
        if (input == null || input.trim().isEmpty()) {
            return "";
        }

        String query = input.trim();

        // 安全检查：限制输入长度，防止过长查询
        if (query.length() > 500) {
            log.warn("Search query too long: {} chars, truncating to 500", query.length());
            query = query.substring(0, 500);
        }

        // 安全检查：移除潜在的危险字符
        query = sanitizeInput(query);

        // 定义需要移除的关键词模式
        String[] patterns = {
            "(?i)搜索\\s*",
            "(?i)search\\s*",
            "(?i)联网\\s*",
            "(?i)查找\\s*",
            "(?i)查询\\s*"
        };

        for (String pattern : patterns) {
            query = query.replaceAll(pattern, "");
        }

        return query.trim();
    }

    /**
     * 清理输入，移除潜在的危险字符
     * 防止命令注入和脚本注入
     */
    private String sanitizeInput(String input) {
        if (input == null) {
            return "";
        }

        // 移除控制字符和特殊字符
        String sanitized = input.replaceAll("[\\x00-\\x1F\\x7F]", "");

        // 移除潜在的命令注入字符
        sanitized = sanitized.replaceAll("[;&|`$(){}\\[\\]<>]", "");

        return sanitized;
    }

    @Override
    public Mono<AgentStatus> getStatus() {
        AgentStatus agentStatus = new AgentStatus();
        agentStatus.setAgentId(agentId);
        agentStatus.setStatus(status);
        agentStatus.setLastUpdated(System.currentTimeMillis());
        return Mono.just(agentStatus);
    }

    @Override
    public Mono<Boolean> updateConfig(Map<String, Object> config) {
        if (config != null) {
            if (config.containsKey("swarmId")) {
                this.currentSwarmId = (String) config.get("swarmId");
            }
        }
        return Mono.just(true);
    }

    @Override
    public Mono<Map<String, Object>> getConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("agentId", agentId);
        config.put("agentName", agentName);
        config.put("agentType", agentType);
        config.put("tools", tools != null ? tools : new String[0]);
        config.put("swarmId", currentSwarmId != null ? currentSwarmId : "");
        config.put("taskListId", currentTaskListId != null ? currentTaskListId : "");

        if (taskListManager != null && currentTaskListId != null) {
            config.put("taskCount", taskListManager.getTaskListStatistics(currentTaskListId)[0]);
        } else {
            config.put("taskCount", 0);
        }

        return Mono.just(config);
    }

    public String getSwarmId() {
        return currentSwarmId;
    }

    public void setSwarmId(String swarmId) {
        this.currentSwarmId = swarmId;
    }

    public String getCurrentTaskListId() {
        return currentTaskListId;
    }
}
