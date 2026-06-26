package com.weiransoft.woagent.business.tools.workflow;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 任务发布工具
 * 用于工作流中的任务发布节点
 */
@Component
@RegisterTool(name = "task_publisher", description = "发布任务到团队成员，更新任务清单")
public class TaskPublisherTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(TaskPublisherTool.class);

    public String getToolId() {
        return "task_publisher";
    }

    @Override
    public String getName() {
        return "task_publisher";
    }

    @Override
    public String getDescription() {
        return "发布任务到团队成员，更新任务清单";
    }

    @Override
    public String getCategory() {
        return "workflow";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.object("taskPlan", "任务计划", true),
                ToolParameter.object("assignments", "团队任务分配", true),
                ToolParameter.object("approvalResult", "BOSS 批准结果", true)
        );
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"task_publisher\", \"arguments\": {\"taskPlan\": {}, \"assignments\": {}, \"approvalResult\": {}}}";
    }

    @Override
    public long getTimeoutMs() {
        return 15000; // 15秒超时
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        Map<String, Object> taskPlan = context.getParameter("taskPlan", Map.class);
        Map<String, Object> assignments = context.getParameter("assignments", Map.class);
        Map<String, Object> approvalResult = context.getParameter("approvalResult", Map.class);

        logger.info("发布任务到团队成员: 任务ID={}", taskPlan != null ? taskPlan.get("taskId") : "unknown");

        try {
            // 检查 BOSS 批准结果
            boolean approved = approvalResult != null && Boolean.TRUE.equals(approvalResult.getOrDefault("approved", false));
            if (!approved) {
                return Mono.just(ToolResult.failure(getName(), "任务计划未获得 BOSS 批准，无法发布", System.currentTimeMillis()));
            }

            // 模拟任务发布过程
            // 实际项目中应该调用任务管理服务发布任务
            int publishedTasks = assignments != null ? assignments.size() : 0;

            // 生成任务发布结果
            Map<String, Object> publishResult = Map.of(
                    "taskId", taskPlan != null ? taskPlan.get("taskId") : "unknown",
                    "publishedTasks", publishedTasks,
                    "assignments", assignments != null ? assignments : Map.of(),
                    "message", "任务发布成功"
            );

            return Mono.just(ToolResult.success(getName(), publishResult, System.currentTimeMillis()));
        } catch (Exception e) {
            logger.error("发布任务失败: {}", e.getMessage(), e);
            return Mono.just(ToolResult.failure(getName(), "发布任务失败: " + e.getMessage(), System.currentTimeMillis()));
        }
    }
}
