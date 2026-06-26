package com.weiransoft.woagent.business.tools.workflow;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 任务计划生成工具
 * 用于工作流中的任务计划生成节点
 */
@Component
@RegisterTool(name = "plan_generator", description = "根据任务分析结果生成详细的任务计划，包括子任务分解等")
public class PlanGeneratorTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(PlanGeneratorTool.class);

    public String getToolId() {
        return "plan_generator";
    }

    @Override
    public String getName() {
        return "plan_generator";
    }

    @Override
    public String getDescription() {
        return "根据任务分析结果生成详细的任务计划，包括子任务分解等";
    }

    @Override
    public String getCategory() {
        return "workflow";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("taskId", "任务ID", true),
                ToolParameter.string("title", "任务标题", true),
                ToolParameter.string("description", "任务描述", true),
                ToolParameter.object("analysisResult", "任务分析结果", true)
        );
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"plan_generator\", \"arguments\": {\"taskId\": \"task-1\", \"title\": \"开发新功能\", \"description\": \"开发用户管理系统的新功能\", \"analysisResult\": {}}}";
    }

    @Override
    public long getTimeoutMs() {
        return 20000;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        long startTime = System.currentTimeMillis();
        String taskId = context.getStringParameter("taskId");
        String title = context.getStringParameter("title");
        String description = context.getStringParameter("description");
        Map<String, Object> analysisResult = context.getParameter("analysisResult", Map.class, new HashMap<>());

        logger.info("生成任务计划: 任务ID={}, 任务标题={}", taskId, title);

        try {
            List<Map<String, Object>> subtasks = new ArrayList<>();
            
            for (int i = 1; i <= 2; i++) {
                Map<String, Object> subtask = new HashMap<>();
                subtask.put("id", UUID.randomUUID().toString());
                subtask.put("title", "子任务" + i + ": " + title);
                subtask.put("description", "子任务" + i + "描述");
                subtask.put("priority", analysisResult.getOrDefault("priority", "MEDIUM"));
                subtask.put("estimatedTime", 4 * 60 * 60 * 1000);
                subtask.put("status", "PENDING");
                subtasks.add(subtask);
            }

            Map<String, Object> planResult = Map.of(
                    "taskId", taskId,
                    "title", title,
                    "description", description,
                    "subtasks", subtasks,
                    "totalEstimatedTime", 8 * 60 * 60 * 1000,
                    "message", "任务计划生成完成"
            );

            return Mono.just(ToolResult.success(getName(), planResult, System.currentTimeMillis() - startTime));
        } catch (Exception e) {
            logger.error("生成任务计划失败: {}", e.getMessage(), e);
            return Mono.just(ToolResult.failure(getName(), "生成任务计划失败: " + e.getMessage(), System.currentTimeMillis() - startTime));
        }
    }
}
