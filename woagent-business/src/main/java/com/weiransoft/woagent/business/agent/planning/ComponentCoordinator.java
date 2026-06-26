package com.weiransoft.woagent.business.agent.planning;

import com.weiransoft.woagent.business.longtask.entity.TaskItem;
import com.weiransoft.woagent.business.longtask.entity.TaskList;
import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskPriority;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.skill.SkillExecutionResult;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 组件协调器
 * 动态协调系统中的各个组件（SwarmService、SkillExecutor、TaskListManager等）
 *
 * 核心功能：
 * 1. 组件调用 - 根据执行计划调用相应的系统组件
 * 2. 任务跟踪 - 使用TaskListManager管理任务执行
 * 3. 团队协作 - 使用SwarmService进行团队沟通
 * 4. 技能执行 - 使用SkillExecutor执行技能
 * 5. 工具执行 - 使用ToolExecutor执行工具
 * 6. 结果聚合 - 聚合多个组件的执行结果
 *
 * @author 架构师
 * @version 1.0.0
 * @since 2026-04-14
 */
@Component
public class ComponentCoordinator {

    private static final Logger log = LoggerFactory.getLogger(ComponentCoordinator.class);

    /**
     * LLM服务管理器
     */
    private final LLMServiceManager llmServiceManager;

    /**
     * 任务列表管理器
     */
    private final TaskListManager taskListManager;

    /**
     * 团队服务
     */
    private final SwarmService swarmService;

    /**
     * 技能执行器
     */
    private final SkillExecutor skillExecutor;

    /**
     * 工具执行器
     */
    private final ToolExecutor toolExecutor;

    /**
     * 构造方法
     *
     * @param llmServiceManager LLM服务管理器
     * @param taskListManager 任务列表管理器
     * @param swarmService 团队服务
     * @param skillExecutor 技能执行器
     * @param toolExecutor 工具执行器
     */
    public ComponentCoordinator(
            LLMServiceManager llmServiceManager,
            TaskListManager taskListManager,
            SwarmService swarmService,
            SkillExecutor skillExecutor,
            ToolExecutor toolExecutor) {
        this.llmServiceManager = llmServiceManager;
        this.taskListManager = taskListManager;
        this.swarmService = swarmService;
        this.skillExecutor = skillExecutor;
        this.toolExecutor = toolExecutor;
    }

    /**
     * 执行动态计划
     * 根据执行计划协调各个组件完成任务
     *
     * @param plan 执行计划
     * @param context 执行上下文
     * @return 执行结果 Mono
     */
    public Mono<ExecutionResult> executePlan(DynamicPlanner.ExecutionPlan plan, ExecutionContext context) {
        return Mono.fromCallable(() -> {
            log.info("开始执行计划: {}, 包含{}个步骤", plan.getPlanId(), plan.getSteps().size());

            ExecutionResult result = new ExecutionResult();
            result.setPlanId(plan.getPlanId());
            result.setStartTime(Instant.now());

            List<DynamicPlanner.ExecutionStep> steps = plan.getSteps();
            Map<String, Object> sharedContext = new HashMap<>();
            List<StepResult> stepResults = new ArrayList<>();

            // 复用已有任务清单或创建新的
            String taskListId = context.getCurrentTaskListId() != null
                ? context.getCurrentTaskListId()
                : createTaskListForPlan(plan);
            result.setTaskListId(taskListId);

            // 按顺序执行步骤
            for (int i = 0; i < steps.size(); i++) {
                DynamicPlanner.ExecutionStep step = steps.get(i);

                // 检查依赖是否满足
                if (!checkDependencies(step, steps, stepResults, plan)) {
                    log.warn("步骤{}的依赖未满足，跳过执行", step.getStepId());
                    StepResult skippedResult = createSkippedResult(step, "依赖未满足");
                    stepResults.add(skippedResult);
                    continue;
                }

                // 记录开始执行
                log.info("执行步骤{}: {}", step.getOrder(), step.getAction());
                StepResult stepResult = executeStep(step, sharedContext, context, taskListId);
                stepResults.add(stepResult);

                // 如果步骤失败且不可跳过，记录错误
                if (!stepResult.isSuccess() && !stepResult.isSkipped()) {
                    log.error("步骤执行失败: {}", step.getStepId());
                    // 对于关键步骤，遇到错误时停止执行
                    if (isCriticalStep(step)) {
                        log.warn("关键步骤失败，停止执行计划");
                        break;
                    }
                }

                // 更新共享上下文
                if (stepResult.getOutput() != null) {
                    sharedContext.put("step_" + step.getOrder() + "_output", stepResult.getOutput());
                }
            }

            result.setStepResults(stepResults);
            result.setEndTime(Instant.now());

            // 生成最终总结
            result.setSummary(generateExecutionSummary(result));

            // 通知团队执行完成（如果需要团队协作）
            if (plan.isRequiresCollaboration() && context.getSwarmId() != null) {
                notifyTeamCompletion(context.getSwarmId(), result);
            }

            log.info("计划执行完成: {}, 成功{}步, 失败{}步",
                plan.getPlanId(),
                stepResults.stream().filter(StepResult::isSuccess).count(),
                stepResults.stream().filter(r -> !r.isSuccess() && !r.isSkipped()).count());

            return result;

        }).onErrorResume(e -> {
            log.error("计划执行异常: {}", e.getMessage());
            ExecutionResult errorResult = new ExecutionResult();
            errorResult.setPlanId(plan.getPlanId());
            errorResult.setSuccess(false);
            errorResult.setErrorMessage(e.getMessage());
            errorResult.setStartTime(Instant.now());
            errorResult.setEndTime(Instant.now());
            return Mono.just(errorResult);
        });
    }

    /**
     * 执行单个步骤
     *
     * @param step 执行步骤
     * @param sharedContext 共享上下文
     * @param context 执行上下文
     * @param taskListId 任务清单ID
     * @return 步骤执行结果
     */
    private StepResult executeStep(DynamicPlanner.ExecutionStep step,
                                   Map<String, Object> sharedContext,
                                   ExecutionContext context,
                                   String taskListId) {
        StepResult result = new StepResult();
        result.setStepId(step.getStepId());
        result.setAction(step.getAction());
        result.setStartTime(Instant.now());

        try {
            // 添加任务项到任务清单
            String taskItemId = addTaskItemForStep(taskListId, step);
            result.setTaskItemId(taskItemId);

            // 根据组件类型执行
            Object output;
            if (step.getTool() != null && !step.getTool().isEmpty()) {
                // 执行工具
                output = executeTool(step, sharedContext);
            } else if (step.getComponent() != null && !step.getComponent().isEmpty()) {
                // 执行组件
                output = executeComponent(step, sharedContext, context);
            } else {
                // 默认使用LLM处理
                output = executeWithLLM(step, sharedContext);
            }

            result.setSuccess(true);
            result.setOutput(output);
            result.setErrorMessage(null);

            // 更新任务项状态
            if (taskItemId != null && taskListManager != null) {
                taskListManager.updateTaskItemStatus(taskItemId, TaskItemStatus.COMPLETED);
            }

            log.info("步骤执行成功: {}", step.getStepId());

        } catch (Exception e) {
            log.error("步骤执行异常: {} - {}", step.getStepId(), e.getMessage());
            result.setSuccess(false);
            result.setErrorMessage(e.getMessage());

            // 更新任务项状态为失败
            if (result.getTaskItemId() != null && taskListManager != null) {
                try {
                    taskListManager.updateTaskItemStatus(result.getTaskItemId(), TaskItemStatus.BLOCKED);
                } catch (Exception ex) {
                    log.warn("更新任务状态失败: {}", ex.getMessage());
                }
            }
        }

        result.setEndTime(Instant.now());
        return result;
    }

    /**
     * 执行工具
     */
    private Object executeTool(DynamicPlanner.ExecutionStep step, Map<String, Object> sharedContext) {
        if (toolExecutor == null) {
            throw new RuntimeException("工具执行器不可用");
        }

        String toolName = step.getTool();
        Map<String, Object> parameters = resolveParameters(step.getParameters(), sharedContext);

        log.info("执行工具: {}, 参数: {}", toolName, parameters);

        ToolResult toolResult = toolExecutor.execute(toolName, parameters).block(Duration.ofMinutes(1));

        if (toolResult == null) {
            throw new RuntimeException("工具执行返回为空");
        }

        if (!toolResult.isSuccess()) {
            throw new RuntimeException("工具执行失败: " + toolResult.getError());
        }

        return toolResult.getOutput();
    }

    /**
     * 执行组件
     */
    private Object executeComponent(DynamicPlanner.ExecutionStep step,
                                    Map<String, Object> sharedContext,
                                    ExecutionContext context) {
        String component = step.getComponent().toUpperCase();

        switch (component) {
            case "TASKLISTMANAGER":
            case "TASK_MANAGER":
                return executeTaskManager(step, sharedContext, context);

            case "SWARMSERVICE":
            case "SWARM":
                return executeSwarmService(step, sharedContext, context);

            case "SKILLEXECUTOR":
            case "SKILL":
                return executeSkill(step, sharedContext);

            case "LLM":
                return executeWithLLM(step, sharedContext);

            default:
                log.warn("未知组件类型: {}, 使用LLM处理", component);
                return executeWithLLM(step, sharedContext);
        }
    }

    /**
     * 执行任务管理器
     */
    private Object executeTaskManager(DynamicPlanner.ExecutionStep step, Map<String, Object> sharedContext,
                                     ExecutionContext context) {
        if (taskListManager == null) {
            throw new RuntimeException("任务列表管理器不可用");
        }

        String action = step.getAction();
        Map<String, Object> params = resolveParameters(step.getParameters(), sharedContext);

        if (action.contains("创建") || action.contains("添加")) {
            String title = (String) params.getOrDefault("title", "未命名任务");
            TaskItem item = taskListManager.addTaskItem(
                (String) params.getOrDefault("taskListId", context.getCurrentTaskListId()),
                title,
                (String) params.getOrDefault("description", title),
                TaskPriority.MEDIUM,
                context.getAgentId()
            );
            return Map.of("taskId", item.getTaskId(), "title", title);
        } else if (action.contains("列表") || action.contains("查看")) {
            String taskListId = (String) params.getOrDefault("taskListId", context.getCurrentTaskListId());
            List<TaskItem> items = taskListManager.getTaskItems(taskListId);
            return Map.of("items", items, "count", items.size());
        } else if (action.contains("完成")) {
            String taskId = (String) params.get("taskId");
            if (taskId != null) {
                taskListManager.updateTaskItemStatus(taskId, TaskItemStatus.COMPLETED);
                return Map.of("taskId", taskId, "status", "COMPLETED");
            }
        }

        return Map.of("action", action, "status", "completed");
    }

    /**
     * 执行团队服务
     */
    private Object executeSwarmService(DynamicPlanner.ExecutionStep step,
                                       Map<String, Object> sharedContext,
                                       ExecutionContext context) {
        if (swarmService == null) {
            throw new RuntimeException("团队服务不可用");
        }

        String action = step.getAction();
        Map<String, Object> params = resolveParameters(step.getParameters(), sharedContext);
        String swarmId = (String) params.getOrDefault("swarmId", context.getSwarmId());

        if (swarmId == null) {
            throw new RuntimeException("团队ID不可用");
        }

        if (action.contains("通知") || action.contains("发送") || action.contains("消息")) {
            String message = (String) params.get("message");
            String messageId = swarmService.sendMessage(
                swarmId,
                context.getAgentId(),
                context.getAgentName(),
                message != null ? message : step.getAction(),
                context.getAgentType()
            ).block(Duration.ofSeconds(10));

            return Map.of("messageId", messageId, "status", "sent");
        } else if (action.contains("创建")) {
            String name = (String) params.getOrDefault("name", "团队");
            Swarm swarm = swarmService.createSwarm(null, name, "由智能体创建",
                context.getWorkspaceId(), context.getAgentId()).block(Duration.ofSeconds(10));
            return Map.of("swarmId", swarm.getSwarmId(), "name", swarm.getName());
        }

        return Map.of("action", action, "status", "completed");
    }

    /**
     * 执行技能
     */
    private Object executeSkill(DynamicPlanner.ExecutionStep step, Map<String, Object> sharedContext) {
        if (skillExecutor == null) {
            throw new RuntimeException("技能执行器不可用");
        }

        Map<String, Object> params = resolveParameters(step.getParameters(), sharedContext);
        String skillName = (String) params.get("skill");
        String task = (String) params.get("task");

        if (skillName != null && !skillName.isEmpty()) {
            SkillExecutionResult skillResult = skillExecutor.executeByName(skillName, params)
                .block(Duration.ofMinutes(5));
            if (skillResult != null && skillResult.isSuccess()) {
                return skillResult.getOutput();
            } else if (skillResult != null) {
                throw new RuntimeException("技能执行失败: " + skillResult.getError());
            }
        }

        // 如果没有指定技能，使用LLM处理
        if (task != null) {
            return executeWithLLM(step, sharedContext);
        }

        throw new RuntimeException("技能名称不可用");
    }

    /**
     * 使用LLM执行
     */
    private Object executeWithLLM(DynamicPlanner.ExecutionStep step, Map<String, Object> sharedContext) {
        var llmServiceOpt = llmServiceManager.getDefaultService();
        if (llmServiceOpt.isEmpty()) {
            throw new RuntimeException("LLM服务不可用");
        }

        String prompt = buildStepPrompt(step, sharedContext);
        var llmService = llmServiceOpt.get();

        var response = llmService.chat(List.of(
            new org.springframework.ai.chat.messages.UserMessage(prompt)
        )).block(Duration.ofSeconds(30));

        if (response != null && response.success() && response.content() != null) {
            return Map.of("response", response.content(), "type", "llm");
        }

        throw new RuntimeException("LLM调用失败");
    }

    /**
     * 构建步骤提示词
     */
    private String buildStepPrompt(DynamicPlanner.ExecutionStep step, Map<String, Object> sharedContext) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("任务: ").append(step.getAction()).append("\n");

        if (step.getExpectedOutput() != null) {
            prompt.append("预期输出: ").append(step.getExpectedOutput()).append("\n");
        }

        // 添加上下文信息
        if (!sharedContext.isEmpty()) {
            prompt.append("\n上下文信息:\n");
            for (Map.Entry<String, Object> entry : sharedContext.entrySet()) {
                prompt.append(String.format("- %s: %s\n", entry.getKey(),
                    truncate(String.valueOf(entry.getValue()), 200)));
            }
        }

        return prompt.toString();
    }

    /**
     * 解析参数（替换上下文变量）
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> resolveParameters(Map<String, Object> parameters,
                                                 Map<String, Object> sharedContext) {
        if (parameters == null) {
            return new HashMap<>();
        }

        Map<String, Object> resolved = new HashMap<>();
        for (Map.Entry<String, Object> entry : parameters.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String) {
                String strValue = (String) value;
                // 替换 ${step_X_output} 格式的变量
                if (strValue.contains("${") && strValue.contains("}")) {
                    for (Map.Entry<String, Object> ctx : sharedContext.entrySet()) {
                        strValue = strValue.replace("${" + ctx.getKey() + "}", String.valueOf(ctx.getValue()));
                    }
                }
                resolved.put(entry.getKey(), strValue);
            } else {
                resolved.put(entry.getKey(), value);
            }
        }
        return resolved;
    }

    /**
     * 检查依赖是否满足
     * 默认按顺序执行：前一步骤完成才能执行当前步骤
     * 同时也会检查 plan 中声明的依赖关系
     */
    private boolean checkDependencies(DynamicPlanner.ExecutionStep step,
                                     List<DynamicPlanner.ExecutionStep> allSteps,
                                     List<StepResult> completedSteps,
                                     DynamicPlanner.ExecutionPlan plan) {
        if (step.getOrder() == 1) {
            return true; // 第一个步骤没有依赖
        }

        // 获取已完成步骤的 stepId 集合
        Set<String> completedStepIds = completedSteps.stream()
            .filter(StepResult::isSuccess)
            .map(StepResult::getStepId)
            .collect(java.util.stream.Collectors.toSet());

        // 检查 plan 级别声明的依赖关系
        Map<String, List<String>> planDeps = plan.getDependencies();
        if (planDeps != null && planDeps.containsKey(step.getStepId())) {
            List<String> requiredDeps = planDeps.get(step.getStepId());
            for (String depId : requiredDeps) {
                if (!completedStepIds.contains(depId)) {
                    log.debug("步骤 {} 依赖步骤 {} 未完成", step.getStepId(), depId);
                    return false;
                }
            }
            return true;
        }

        // 默认：依赖前一个步骤（序号顺序）
        int prevOrder = step.getOrder() - 1;
        return allSteps.stream()
            .filter(s -> s.getOrder() == prevOrder)
            .findFirst()
            .map(prevStep -> completedStepIds.contains(prevStep.getStepId()))
            .orElse(true);
    }

    /**
     * 检查是否为关键步骤
     */
    private boolean isCriticalStep(DynamicPlanner.ExecutionStep step) {
        // 搜索类步骤是关键步骤
        return step.getAction() != null &&
               (step.getAction().contains("搜索") ||
                step.getAction().contains("联网") ||
                step.getAction().contains("获取"));
    }

    /**
     * 创建任务清单
     */
    private String createTaskListForPlan(DynamicPlanner.ExecutionPlan plan) {
        if (taskListManager == null) {
            return null;
        }

        try {
            TaskList taskList = taskListManager.createTaskList(
                "SmartAgent-" + plan.getPlanId().substring(0, 8),
                plan.getSummary(),
                "SmartAgent"
            );

            // 添加任务项
            List<TaskItem> items = new ArrayList<>();
            for (DynamicPlanner.ExecutionStep step : plan.getSteps()) {
                TaskItem item = new TaskItem();
                item.setTaskId("step-" + step.getOrder());
                item.setTitle(step.getAction());
                item.setDescription(step.getReasoning());
                item.setStatus(TaskItemStatus.PENDING);
                item.setPriority(TaskPriority.MEDIUM);
                items.add(item);
            }

            if (!items.isEmpty()) {
                taskListManager.addTaskItems(taskList.getTaskListId(), items);
            }

            log.info("创建任务清单: {}", taskList.getTaskListId());
            return taskList.getTaskListId();

        } catch (Exception e) {
            log.error("创建任务清单失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 添加任务项
     */
    private String addTaskItemForStep(String taskListId, DynamicPlanner.ExecutionStep step) {
        if (taskListManager == null || taskListId == null) {
            return null;
        }

        try {
            TaskItem item = taskListManager.addTaskItem(
                taskListId,
                step.getAction(),
                step.getReasoning(),
                TaskPriority.MEDIUM,
                "SmartAgent"
            );
            return item.getTaskId();
        } catch (Exception e) {
            log.warn("添加任务项失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 创建跳过的结果
     */
    private StepResult createSkippedResult(DynamicPlanner.ExecutionStep step, String reason) {
        StepResult result = new StepResult();
        result.setStepId(step.getStepId());
        result.setAction(step.getAction());
        result.setSuccess(false);
        result.setSkipped(true);
        result.setErrorMessage(reason);
        result.setStartTime(Instant.now());
        result.setEndTime(Instant.now());
        return result;
    }

    /**
     * 生成执行总结
     */
    private String generateExecutionSummary(ExecutionResult result) {
        long totalSteps = result.getStepResults().size();
        long successSteps = result.getStepResults().stream()
            .filter(StepResult::isSuccess).count();
        long failedSteps = result.getStepResults().stream()
            .filter(r -> !r.isSuccess() && !r.isSkipped()).count();
        long skippedSteps = result.getStepResults().stream()
            .filter(StepResult::isSkipped).count();

        return String.format("执行完成: 总步骤=%d, 成功=%d, 失败=%d, 跳过=%d, 耗时=%dms",
            totalSteps, successSteps, failedSteps, skippedSteps,
            Duration.between(result.getStartTime(), result.getEndTime()).toMillis());
    }

    /**
     * 通知团队执行完成
     */
    private void notifyTeamCompletion(String swarmId, ExecutionResult result) {
        if (swarmService == null || swarmId == null) {
            return;
        }

        try {
            String message = "任务执行完成\n" + result.getSummary();
            swarmService.sendMessage(swarmId, "system", "SmartAgent", message, "coordinator")
                .block(Duration.ofSeconds(5));
        } catch (Exception e) {
            log.warn("通知团队失败: {}", e.getMessage());
        }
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
     * 执行上下文
     */
    public static class ExecutionContext {
        private String swarmId;
        private String agentId;
        private String agentName;
        private String agentType;
        private String workspaceId;
        private String currentTaskListId;

        public String getSwarmId() { return swarmId; }
        public void setSwarmId(String swarmId) { this.swarmId = swarmId; }
        public String getAgentId() { return agentId; }
        public void setAgentId(String agentId) { this.agentId = agentId; }
        public String getAgentName() { return agentName; }
        public void setAgentName(String agentName) { this.agentName = agentName; }
        public String getAgentType() { return agentType; }
        public void setAgentType(String agentType) { this.agentType = agentType; }
        public String getWorkspaceId() { return workspaceId; }
        public void setWorkspaceId(String workspaceId) { this.workspaceId = workspaceId; }
        public String getCurrentTaskListId() { return currentTaskListId; }
        public void setCurrentTaskListId(String currentTaskListId) { this.currentTaskListId = currentTaskListId; }
    }

    /**
     * 执行结果
     */
    public static class ExecutionResult {
        private String planId;
        private String taskListId;
        private boolean success;
        private String summary;
        private String errorMessage;
        private List<StepResult> stepResults;
        private Instant startTime;
        private Instant endTime;

        public String getPlanId() { return planId; }
        public void setPlanId(String planId) { this.planId = planId; }
        public String getTaskListId() { return taskListId; }
        public void setTaskListId(String taskListId) { this.taskListId = taskListId; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getSummary() { return summary; }
        public void setSummary(String summary) { this.summary = summary; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        public List<StepResult> getStepResults() { return stepResults; }
        public void setStepResults(List<StepResult> stepResults) { this.stepResults = stepResults; }
        public Instant getStartTime() { return startTime; }
        public void setStartTime(Instant startTime) { this.startTime = startTime; }
        public Instant getEndTime() { return endTime; }
        public void setEndTime(Instant endTime) { this.endTime = endTime; }
    }

    /**
     * 步骤执行结果
     */
    public static class StepResult {
        private String stepId;
        private String action;
        private String taskItemId;
        private boolean success;
        private boolean skipped;
        private Object output;
        private String errorMessage;
        private Instant startTime;
        private Instant endTime;

        public String getStepId() { return stepId; }
        public void setStepId(String stepId) { this.stepId = stepId; }
        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }
        public String getTaskItemId() { return taskItemId; }
        public void setTaskItemId(String taskItemId) { this.taskItemId = taskItemId; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public boolean isSkipped() { return skipped; }
        public void setSkipped(boolean skipped) { this.skipped = skipped; }
        public Object getOutput() { return output; }
        public void setOutput(Object output) { this.output = output; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        public Instant getStartTime() { return startTime; }
        public void setStartTime(Instant startTime) { this.startTime = startTime; }
        public Instant getEndTime() { return endTime; }
        public void setEndTime(Instant endTime) { this.endTime = endTime; }
    }

    /**
     * 组件调用记录
     */
    public static class ComponentCallRecord {
        private String component;
        private String action;
        private Map<String, Object> parameters;
        private Object result;
        private Instant timestamp;

        public String getComponent() { return component; }
        public void setComponent(String component) { this.component = component; }
        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }
        public Map<String, Object> getParameters() { return parameters; }
        public void setParameters(Map<String, Object> parameters) { this.parameters = parameters; }
        public Object getResult() { return result; }
        public void setResult(Object result) { this.result = result; }
        public Instant getTimestamp() { return timestamp; }
        public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    }
}