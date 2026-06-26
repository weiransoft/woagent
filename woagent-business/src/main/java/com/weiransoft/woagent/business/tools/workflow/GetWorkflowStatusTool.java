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

import java.util.ArrayList;
import java.util.List;

/**
 * 获取Workflow状态工具
 * 用于查询工作流的执行状态
 */
@RegisterTool(
        name = "get_workflow_status",
        description = "查询工作流的执行状态和进度",
        version = "1.0.0",
        category = "workflow",
        dangerous = false,
        timeoutMs = 5000,
        priority = 1
)
@Component
public class GetWorkflowStatusTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(GetWorkflowStatusTool.class);

    public String getToolId() {
        return "get_workflow_status";
    }

    @Override
    public String getName() {
        return "get_workflow_status";
    }

    @Override
    public String getDescription() {
        return "查询工作流的执行状态和进度";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "workflow";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();
        parameters.add(ToolParameter.string("workflowId", "Workflow ID", true));
        parameters.add(ToolParameter.bool("includeDetails", "是否包含详细信息", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String workflowId = context.getStringParameter("workflowId");
                
                logger.info("查询Workflow状态: {}", workflowId);
                
                // 模拟查询Workflow状态
                String result = String.format(
                    "Workflow状态查询成功！\n" +
                    "Workflow ID: %s\n" +
                    "状态: 运行中\n" +
                    "当前阶段: 执行中\n" +
                    "完成进度: 60%%\n" +
                    "总阶段数: 5\n" +
                    "已完成阶段: 3\n" +
                    "剩余阶段: 2\n" +
                    "预计完成时间: 30分钟",
                    workflowId
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("查询Workflow状态失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 5000;
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"workflowId\": \"WF_12345678\",\n" +
               "  \"includeDetails\": true\n" +
               "}";
    }
}
