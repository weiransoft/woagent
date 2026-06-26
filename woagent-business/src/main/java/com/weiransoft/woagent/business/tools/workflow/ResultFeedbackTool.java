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
 * 结果反馈工具
 * 用于工作流中的结果反馈节点
 */
@Component
@RegisterTool(name = "result_feedback", description = "向用户反馈任务处理的结果")
public class ResultFeedbackTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(ResultFeedbackTool.class);

    public String getToolId() {
        return "result_feedback";
    }

    @Override
    public String getName() {
        return "result_feedback";
    }

    @Override
    public String getDescription() {
        return "向用户反馈任务处理的结果";
    }

    @Override
    public String getCategory() {
        return "workflow";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.object("publishResult", "任务发布结果", true)
        );
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"result_feedback\", \"arguments\": {\"publishResult\": {}}}";
    }

    @Override
    public long getTimeoutMs() {
        return 10000;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> publishResult = context.getParameter("publishResult", Map.class);

        logger.info("向用户反馈任务处理结果: 任务ID={}", publishResult.get("taskId"));

        try {
            Map<String, Object> feedbackResult = Map.of(
                    "taskId", publishResult.get("taskId"),
                    "message", "任务处理完成",
                    "publishResult", publishResult,
                    "status", "SUCCESS"
            );

            return Mono.just(ToolResult.success(getName(), feedbackResult, System.currentTimeMillis() - startTime));
        } catch (Exception e) {
            logger.error("反馈任务处理结果失败: {}", e.getMessage(), e);
            return Mono.just(ToolResult.failure(getName(), "反馈任务处理结果失败: " + e.getMessage(), System.currentTimeMillis() - startTime));
        }
    }
}
