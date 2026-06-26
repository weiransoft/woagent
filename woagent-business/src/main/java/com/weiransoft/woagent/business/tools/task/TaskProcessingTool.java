package com.weiransoft.woagent.business.tools.task;

import com.weiransoft.woagent.business.task.TaskProcessingService;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 任务处理工具，用于智能体处理接收到的任务
 * 包括任务分析、依赖处理、团队协同和BOSS批准等流程
 */
@Component
@RegisterTool(name = "task_process", description = "处理智能体接收到的任务，包括任务分析、依赖处理、团队协同和BOSS批准等流程")
public class TaskProcessingTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(TaskProcessingTool.class);

    private final TaskProcessingService taskProcessingService;

    /**
     * 构造函数，通过构造器注入依赖
     * @param taskProcessingService 任务处理服务
     */
    public TaskProcessingTool(TaskProcessingService taskProcessingService) {
        this.taskProcessingService = taskProcessingService;
    }

    public String getToolId() {
        return "task_process";
    }

    @Override
    public String getName() {
        return "task_process";
    }

    @Override
    public String getDescription() {
        return "处理智能体接收到的任务，包括任务分析、依赖处理、团队协同和BOSS批准等流程";
    }

    @Override
    public String getCategory() {
        return "task";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("title", "任务标题", true),
                ToolParameter.string("description", "任务描述", true),
                ToolParameter.string("priority", "任务优先级: HIGH, MEDIUM, LOW", false),
                ToolParameter.string("taskType", "任务类型: DEVELOPMENT, TESTING, DOCUMENTATION, DESIGN, DEPLOYMENT, RESEARCH, MAINTENANCE, OTHER", false),
                ToolParameter.string("assigneeType", "任务分配类型: INDIVIDUAL, TEAM, UNASSIGNED", false),
                ToolParameter.array("assignees", "任务分配对象列表", false),
                ToolParameter.string("agentId", "智能体ID", true)
        );
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"task_process\", \"arguments\": {\"title\": \"开发新功能\", \"description\": \"开发用户管理系统的新功能\", \"priority\": \"HIGH\", \"taskType\": \"DEVELOPMENT\", \"agentId\": \"agent1\"}}";
    }

    @Override
    public long getTimeoutMs() {
        return 60000;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        String title = context.getStringParameter("title");
        String description = context.getStringParameter("description");
        String priorityStr = context.getStringParameter("priority");
        String taskTypeStr = context.getStringParameter("taskType");
        String assigneeTypeStr = context.getStringParameter("assigneeType");
        List<String> assignees = context.getParameter("assignees", List.class, List.of());
        String agentId = context.getStringParameter("agentId");

        logger.info("执行任务处理操作: 任务标题={}, 智能体ID={}", title, agentId);

        try {
            // 创建任务对象
            com.weiransoft.woagent.business.task.Task task = new com.weiransoft.woagent.business.task.Task(
                    UUID.randomUUID().toString(),
                    title,
                    description,
                    com.weiransoft.woagent.core.collaboration.TaskStatus.PENDING,
                    priorityStr != null ? com.weiransoft.woagent.business.task.TaskPriority.valueOf(priorityStr.toUpperCase()) : com.weiransoft.woagent.business.task.TaskPriority.MEDIUM,
                    taskTypeStr != null ? com.weiransoft.woagent.business.task.TaskType.valueOf(taskTypeStr.toUpperCase()) : com.weiransoft.woagent.business.task.TaskType.OTHER,
                    null,
                    null,
                    null,
                    assigneeTypeStr != null ? com.weiransoft.woagent.business.task.TaskAssigneeType.valueOf(assigneeTypeStr.toUpperCase()) : com.weiransoft.woagent.business.task.TaskAssigneeType.UNASSIGNED,
                    assignees
            );

            // 调用任务处理服务
            return taskProcessingService.processTask(task, agentId)
                    .map(result -> {
                        Map<String, Object> output = Map.of(
                                "message", result.getMessage(),
                                "taskId", result.getTaskId(),
                                "subtaskIds", result.getSubtaskIds(),
                                "success", result.isSuccess()
                        );
                        return ToolResult.success(getName(), output, System.currentTimeMillis());
                    })
                    .onErrorResume(e -> {
                        logger.error("处理任务失败: {}", e.getMessage(), e);
                        return Mono.just(ToolResult.failure(getName(), "处理任务失败: " + e.getMessage(), System.currentTimeMillis()));
                    });
        } catch (Exception e) {
            logger.error("执行任务处理操作失败: {}", e.getMessage(), e);
            return Mono.just(ToolResult.failure(getName(), "执行操作失败: " + e.getMessage(), System.currentTimeMillis()));
        }
    }
}
