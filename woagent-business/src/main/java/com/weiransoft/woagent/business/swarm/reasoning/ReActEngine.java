package com.weiransoft.woagent.business.swarm.reasoning;

import com.weiransoft.woagent.business.tools.ToolRegistry;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ReAct 推理引擎
 *
 * 核心功能：显式实现 Thought → Action → Observation 循环
 *
 * @deprecated 从2026-04-11起，此组件已被标记为废弃
 *             请使用 {@link com.weiransoft.woagent.business.agent.loop.ImplicitAgentLoop} 替代
 *             ImplicitAgentLoop 基于隐式状态设计，稳定性更高
 *
 * 迁移指南：
 * 1. 使用 AgentLoopFactory.getAgentLoop() 获取合适的引擎
 * 2. 配置 woagent.agent.loop.engine-mode=implicit 使用新引擎
 * 3. 配置 woagent.agent.loop.engine-mode=mixed 进行灰度测试
 *
 * 设计原理：
 * - Thought: 推理下一步行动，确定使用哪个工具
 * - Action: 执行工具调用
 * - Observation: 观察执行结果，更新上下文
 * - 循环直到达到 maxSteps 或认为任务完成
 *
 * @author Architect
 * @since 2026-03-29
 */
@Deprecated
@Component
public class ReActEngine {

    private static final Logger log = LoggerFactory.getLogger(ReActEngine.class);

    /**
     * 默认最大推理步骤数
     */
    private static final int DEFAULT_MAX_STEPS = 10;

    /**
     * 最大输出长度限制
     */
    private static final int MAX_OUTPUT_LENGTH = 2000;

    /**
     * LLM 服务（用于生成 Thought）
     */
    private final LLMService llmService;

    /**
     * 工具注册表
     */
    private final ToolRegistry toolRegistry;

    /**
     * 最大推理步骤数
     */
    private final int maxSteps;

    /**
     * 推理步骤记录
     */
    private final List<ReActStep> steps;

    /**
     * 推理步骤模式（用于解析 LLM 输出）
     * 格式: Thought: xxx\nAction: tool_name\nAction_Input: {"param": "value"}
     */
    private static final Pattern STEP_PATTERN = Pattern.compile(
        "Thought:\\s*(.+?)\\s*\\nAction:\\s*(\\w+)\\s*\\nAction_Input:\\s*(\\{.*\\}|.*)",
        Pattern.DOTALL
    );

    /**
     * 结束模式
     * 格式: Thought: xxx\nFinal_Answer: xxx
     */
    private static final Pattern FINISH_PATTERN = Pattern.compile(
        "Thought:\\s*(.+?)\\s*\\nFinal_Answer:\\s*(.+)",
        Pattern.DOTALL
    );

    /**
     * 默认构造函数
     */
    public ReActEngine() {
        this.llmService = null;
        this.toolRegistry = null;
        this.maxSteps = DEFAULT_MAX_STEPS;
        this.steps = new ArrayList<>();
    }

    /**
     * 构造函数
     */
    public ReActEngine(LLMService llmService, ToolRegistry toolRegistry) {
        this(llmService, toolRegistry, DEFAULT_MAX_STEPS);
    }

    /**
     * 构造函数
     *
     * @param llmService LLM 服务
     * @param toolRegistry 工具注册表
     * @param maxSteps 最大推理步骤数
     */
    public ReActEngine(LLMService llmService, ToolRegistry toolRegistry, int maxSteps) {
        this.llmService = llmService;
        this.toolRegistry = toolRegistry;
        this.maxSteps = maxSteps > 0 ? maxSteps : DEFAULT_MAX_STEPS;
        this.steps = new ArrayList<>();
    }

    /**
     * 执行 ReAct 推理循环
     *
     * @param task 任务描述
     * @param context 执行上下文
     * @return 推理结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "ReAct 推理执行: task=#task",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "react-engine"
    )
    public ReActResult execute(String task, ReActContext context) {
        log.info("开始 ReAct 推理: task={}", truncate(task, 50));
        steps.clear();

        String currentThought = null;
        boolean finished = false;
        String finalAnswer = null;

        for (int step = 0; step < maxSteps && !finished; step++) {
            log.debug("ReAct 推理步骤 {}: ", step + 1);

            ThoughtResult thought = think(task, context, currentThought);

            if (thought.isFinished()) {
                finished = true;
                finalAnswer = thought.getFinalAnswer();
                log.info("ReAct 推理完成: 步骤数={}, 完成状态=直接完成", step + 1);
                break;
            }

            ActionResult action = act(thought.getAction(), thought.getActionInput());

            if (action.isError()) {
                log.warn("Action 执行失败: tool={}, error={}", thought.getAction(), action.getError());
                currentThought = thought.getThought();
                steps.add(new ReActStep(step + 1, thought.getThought(),
                    thought.getAction(), null, "Error: " + action.getError()));
                continue;
            }

            String observation = action.getResult();

            steps.add(new ReActStep(step + 1, thought.getThought(),
                thought.getAction(), action.getResult(), observation));

            context.appendHistory("assistant", thought.getThought());
            context.appendHistory("tool", formatToolUse(thought.getAction(), action.getResult()));
            context.appendObservation(observation);

            currentThought = thought.getThought();

            log.debug("步骤 {} 完成: action={}, observation长度={}",
                step + 1, thought.getAction(), observation.length());

            if (shouldFinish(observation, context)) {
                finished = true;
                finalAnswer = observation;
                log.info("ReAct 推理完成: 步骤数={}, 完成状态=观察结束", step + 1);
            }
        }

        if (!finished) {
            log.warn("ReAct 推理达到最大步骤数限制: maxSteps={}", maxSteps);
        }

        return new ReActResult(new ArrayList<>(steps), finished, finalAnswer, stepCount());
    }

    /**
     * Thought 阶段
     */
    private ThoughtResult think(String task, ReActContext context, String previousThought) {
        String prompt = buildThoughtPrompt(task, context, previousThought);

        try {
            String response = llmService.generate(prompt);

            Matcher finishMatcher = FINISH_PATTERN.matcher(response);
            if (finishMatcher.find()) {
                String thought = finishMatcher.group(1).trim();
                String answer = finishMatcher.group(2).trim();
                return ThoughtResult.finished(thought, answer);
            }

            Matcher stepMatcher = STEP_PATTERN.matcher(response);
            if (stepMatcher.find()) {
                String thought = stepMatcher.group(1).trim();
                String action = stepMatcher.group(2).trim();
                String actionInput = stepMatcher.group(3).trim();
                return ThoughtResult.continue_(thought, action, actionInput);
            }

            return parseFallback(response);

        } catch (Exception e) {
            log.error("Thought 生成失败: {}", e.getMessage());
            return ThoughtResult.error("LLM 调用失败: " + e.getMessage());
        }
    }

    /**
     * Action 阶段
     */
    private ActionResult act(String action, String actionInput) {
        if (action == null || action.isEmpty()) {
            return ActionResult.error("Action 名称为空");
        }

        try {
            Tool tool = toolRegistry.getTool(action).block();
            if (tool == null) {
                return ActionResult.error("未找到工具: " + action);
            }

            Map<String, Object> params = parseActionInput(actionInput);

            ToolExecutionContext execContext = ToolExecutionContext.builder()
                .parameters(params)
                .build();

            ToolResult result = tool.execute(execContext).block();

            if (result != null && result.isSuccess()) {
                String output = result.getOutputString();
                if (output == null) {
                    output = "";
                }
                if (output.length() > MAX_OUTPUT_LENGTH) {
                    output = output.substring(0, MAX_OUTPUT_LENGTH) + "...[输出已截断]";
                }
                return ActionResult.success(output);
            } else {
                return ActionResult.error(result != null ? result.getError() : "执行失败");
            }

        } catch (Exception e) {
            log.error("Action 执行异常: tool={}, error={}", action, e.getMessage());
            return ActionResult.error("执行异常: " + e.getMessage());
        }
    }

    /**
     * 构建 Thought Prompt
     */
    private String buildThoughtPrompt(String task, ReActContext context, String previousThought) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("你是一个 AI 助手，使用 ReAct (Reasoning + Acting) 模式进行推理。\n\n");

        prompt.append("## 可用工具\n\n");
        prompt.append(getAvailableToolsDescription());
        prompt.append("\n\n");

        prompt.append("## 任务\n\n");
        prompt.append(task).append("\n\n");

        if (context.hasHistory()) {
            prompt.append("## 对话历史\n\n");
            prompt.append(context.getHistoryString()).append("\n\n");
        }

        if (context.hasObservations()) {
            prompt.append("## 观察结果\n\n");
            prompt.append(context.getObservationsString()).append("\n\n");
        }

        if (previousThought != null) {
            prompt.append("## 上一步推理\n\n");
            prompt.append(previousThought).append("\n\n");
        }

        prompt.append("## 输出格式\n\n");
        prompt.append("请按以下格式输出：\n\n");
        prompt.append("如果任务完成：\n");
        prompt.append("Thought: <你的推理>\n");
        prompt.append("Final_Answer: <最终答案>\n\n");
        prompt.append("如果需要继续：\n");
        prompt.append("Thought: <你的推理>\n");
        prompt.append("Action: <工具名称>\n");
        prompt.append("Action_Input: <JSON格式的参数>\n\n");
        prompt.append("注意：Action_Input 必须是有效的 JSON 格式。");

        return prompt.toString();
    }

    /**
     * 获取可用工具描述
     */
    private String getAvailableToolsDescription() {
        List<Tool> tools = toolRegistry.getAllTools().collectList().block();
        if (tools == null || tools.isEmpty()) {
            return "无可用工具";
        }

        StringBuilder sb = new StringBuilder();
        for (Tool tool : tools) {
            sb.append("- ").append(tool.getName()).append(": ");
            sb.append(tool.getDescription());
            sb.append("\n");
        }
        return sb.toString();
    }

    /**
     * 解析 Action 输入参数
     */
    private Map<String, Object> parseActionInput(String actionInput) {
        Map<String, Object> params = new HashMap<>();

        if (actionInput == null || actionInput.isEmpty()) {
            return params;
        }

        actionInput = actionInput.trim();
        if (actionInput.startsWith("{") && actionInput.endsWith("}")) {
            try {
                String json = actionInput.substring(1, actionInput.length() - 1);
                parseJsonObject(json, params);
            } catch (Exception e) {
                log.warn("JSON 解析失败: {}", e.getMessage());
                params.put("input", actionInput);
            }
        } else {
            params.put("input", actionInput);
        }

        return params;
    }

    /**
     * 简单的 JSON 对象解析
     */
    private void parseJsonObject(String json, Map<String, Object> result) {
        Pattern pairPattern = Pattern.compile("\"(\\w+)\"\\s*:\\s*(\"[^\"]*\"|\\d+|true|false|null)");
        Matcher matcher = pairPattern.matcher(json);

        while (matcher.find()) {
            String key = matcher.group(1);
            String value = matcher.group(2);

            if (value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            } else if (value.equals("null")) {
                value = null;
            } else if (value.equals("true")) {
                result.put(key, true);
                continue;
            } else if (value.equals("false")) {
                result.put(key, false);
                continue;
            }

            result.put(key, value);
        }
    }

    /**
     * 解析失败时的回退处理
     */
    private ThoughtResult parseFallback(String response) {
        if (response.toLowerCase().contains("final_answer") ||
            response.toLowerCase().contains("完成") ||
            response.toLowerCase().contains("答案是")) {
            return ThoughtResult.finished("无法解析响应", response);
        }

        if (response.toLowerCase().contains("action:")) {
            Pattern actionPattern = Pattern.compile("Action:\\s*(\\w+)");
            Matcher matcher = actionPattern.matcher(response);
            if (matcher.find()) {
                String action = matcher.group(1);
                return ThoughtResult.continue_("执行 " + action, action, "{}");
            }
        }

        return ThoughtResult.error("无法解析 LLM 响应");
    }

    /**
     * 判断是否应该结束
     */
    private boolean shouldFinish(String observation, ReActContext context) {
        if (observation == null || observation.length() < 10) {
            return false;
        }

        if (observation.toLowerCase().contains("error") ||
            observation.toLowerCase().contains("失败") ||
            observation.toLowerCase().contains("异常")) {
            return false;
        }

        return observation.contains("完成") ||
               observation.contains("答案") ||
               observation.contains("结论") ||
               observation.contains("result") ||
               observation.contains("answer");
    }

    /**
     * 格式化工具使用记录
     */
    private String formatToolUse(String action, String result) {
        return String.format("[使用工具: %s] %s", action,
            result != null ? truncate(result, 100) : "无结果");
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
     * 获取步骤数
     */
    public int stepCount() {
        return steps.size();
    }

    /**
     * 获取最大步骤数
     */
    public int getMaxSteps() {
        return maxSteps;
    }

    // ==================== 内部类 ====================

    /**
     * Thought 推理结果
     */
    public static class ThoughtResult {
        private final boolean finished;
        private final String thought;
        private final String action;
        private final String actionInput;
        private final String finalAnswer;
        private final boolean isError;
        private final String errorMessage;

        private ThoughtResult(boolean finished, String thought, String action,
                           String actionInput, String finalAnswer, boolean isError, String errorMessage) {
            this.finished = finished;
            this.thought = thought;
            this.action = action;
            this.actionInput = actionInput;
            this.finalAnswer = finalAnswer;
            this.isError = isError;
            this.errorMessage = errorMessage;
        }

        public static ThoughtResult finished(String thought, String answer) {
            return new ThoughtResult(true, thought, null, null, answer, false, null);
        }

        public static ThoughtResult continue_(String thought, String action, String actionInput) {
            return new ThoughtResult(false, thought, action, actionInput, null, false, null);
        }

        public static ThoughtResult error(String errorMessage) {
            return new ThoughtResult(false, null, null, null, null, true, errorMessage);
        }

        public boolean isFinished() { return finished; }
        public boolean isError() { return isError; }
        public String getThought() { return thought; }
        public String getAction() { return action; }
        public String getActionInput() { return actionInput; }
        public String getFinalAnswer() { return finalAnswer; }
        public String getErrorMessage() { return errorMessage; }
    }

    /**
     * Action 执行结果
     */
    public static class ActionResult {
        private final boolean success;
        private final String result;
        private final String error;

        private ActionResult(boolean success, String result, String error) {
            this.success = success;
            this.result = result;
            this.error = error;
        }

        public static ActionResult success(String result) {
            return new ActionResult(true, result, null);
        }

        public static ActionResult error(String error) {
            return new ActionResult(false, null, error);
        }

        public boolean isSuccess() { return success; }
        public boolean isError() { return !success; }
        public String getResult() { return result; }
        public String getError() { return error; }
    }

    /**
     * ReAct 步骤
     */
    public static class ReActStep {
        private final int stepNumber;
        private final String thought;
        private final String action;
        private final String actionResult;
        private final String observation;

        public ReActStep(int stepNumber, String thought, String action,
                        String actionResult, String observation) {
            this.stepNumber = stepNumber;
            this.thought = thought;
            this.action = action;
            this.actionResult = actionResult;
            this.observation = observation;
        }

        public int getStepNumber() { return stepNumber; }
        public String getThought() { return thought; }
        public String getAction() { return action; }
        public String getActionResult() { return actionResult; }
        public String getObservation() { return observation; }

        @Override
        public String toString() {
            return String.format("Step %d: Thought=%s, Action=%s",
                stepNumber,
                thought != null ? truncate(thought, 30) : "null",
                action);
        }

        private String truncate(String text, int maxLength) {
            if (text == null || text.length() <= maxLength) {
                return text;
            }
            return text.substring(0, maxLength) + "...";
        }
    }

    /**
     * ReAct 结果
     */
    public static class ReActResult {
        private final List<ReActStep> steps;
        private final boolean finished;
        private final String finalAnswer;
        private final int totalSteps;

        public ReActResult(List<ReActStep> steps, boolean finished,
                          String finalAnswer, int totalSteps) {
            this.steps = steps;
            this.finished = finished;
            this.finalAnswer = finalAnswer;
            this.totalSteps = totalSteps;
        }

        public List<ReActStep> getSteps() { return steps; }
        public boolean isFinished() { return finished; }
        public String getFinalAnswer() { return finalAnswer; }
        public int getTotalSteps() { return totalSteps; }

        public String getSummary() {
            return String.format("ReAct Result: steps=%d, finished=%s, answer长度=%d",
                totalSteps, finished,
                finalAnswer != null ? finalAnswer.length() : 0);
        }
    }

    /**
     * ReAct 上下文
     */
    public static class ReActContext {
        private final List<String> history;
        private final List<String> observations;
        private final Map<String, Object> metadata;

        public ReActContext() {
            this.history = new ArrayList<>();
            this.observations = new ArrayList<>();
            this.metadata = new HashMap<>();
        }

        public void appendHistory(String role, String content) {
            history.add(String.format("[%s] %s", role, content));
        }

        public void appendObservation(String observation) {
            observations.add(observation);
        }

        public void setMetadata(String key, Object value) {
            metadata.put(key, value);
        }

        public Object getMetadata(String key) {
            return metadata.get(key);
        }

        public boolean hasHistory() {
            return !history.isEmpty();
        }

        public boolean hasObservations() {
            return !observations.isEmpty();
        }

        public String getHistoryString() {
            return String.join("\n", history);
        }

        public String getObservationsString() {
            return String.join("\n---\n", observations);
        }
    }

    /**
     * LLM 服务接口
     */
    public interface LLMService {
        String generate(String prompt);
    }
}