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

import java.util.List;
import java.util.Map;

/**
 * 任务分析工具
 * 用于工作流中的任务分析节点
 */
@Component
@RegisterTool(name = "task_analyzer", description = "分析任务需求，包括任务目标、所需资源、潜在风险、预计完成时间等")
public class TaskAnalyzerTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(TaskAnalyzerTool.class);

    public String getToolId() {
        return "task_analyzer";
    }

    @Override
    public String getName() {
        return "task_analyzer";
    }

    @Override
    public String getDescription() {
        return "分析任务需求，包括任务目标、所需资源、潜在风险、预计完成时间等";
    }

    @Override
    public String getCategory() {
        return "workflow";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("title", "任务标题", true),
                ToolParameter.string("description", "任务描述", true),
                ToolParameter.string("priority", "任务优先级", false),
                ToolParameter.string("taskType", "任务类型", false)
        );
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"task_analyzer\", \"arguments\": {\"title\": \"开发新功能\", \"description\": \"开发用户管理系统的新功能\", \"priority\": \"HIGH\", \"taskType\": \"DEVELOPMENT\"}}";
    }

    @Override
    public long getTimeoutMs() {
        return 30000;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        long startTime = System.currentTimeMillis();
        String title = context.getStringParameter("title");
        String description = context.getStringParameter("description");
        String priority = context.getStringParameter("priority");
        String taskType = context.getStringParameter("taskType");

        logger.info("执行任务分析: 任务标题={}", title);

        try {
            Map<String, Object> analysisResult = Map.of(
                    "title", title,
                    "description", description,
                    "priority", priority != null ? priority : "MEDIUM",
                    "taskType", taskType != null ? taskType : "OTHER",
                    "analysis", "任务分析结果：这是一个测试任务，需要完成以下子任务：1. 子任务1 2. 子任务2",
                    "estimatedTime", 8 * 60 * 60 * 1000,
                    "requiredSkills", List.of("Java", "Spring Boot", "Database"),
                    "potentialRisks", List.of("技术风险", "时间风险")
            );

            return Mono.just(ToolResult.success(getName(), analysisResult, System.currentTimeMillis() - startTime));
        } catch (Exception e) {
            logger.error("执行任务分析失败: {}", e.getMessage(), e);
            return Mono.just(ToolResult.failure(getName(), "执行任务分析失败: " + e.getMessage(), System.currentTimeMillis() - startTime));
        }
    }
}
