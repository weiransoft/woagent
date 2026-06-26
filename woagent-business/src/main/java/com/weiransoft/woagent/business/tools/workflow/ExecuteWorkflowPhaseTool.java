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
 * 执行Workflow阶段工具
 * 用于执行工作流的特定阶段
 */
@RegisterTool(
        name = "execute_workflow_phase",
        description = "执行工作流的特定阶段，管理任务执行和进度",
        version = "1.0.0",
        category = "workflow",
        dangerous = false,
        timeoutMs = 60000,
        priority = 1
)
@Component
public class ExecuteWorkflowPhaseTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(ExecuteWorkflowPhaseTool.class);

    public String getToolId() {
        return "execute_workflow_phase";
    }

    @Override
    public String getName() {
        return "execute_workflow_phase";
    }

    @Override
    public String getDescription() {
        return "执行工作流的特定阶段，管理任务执行和进度";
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
        parameters.add(ToolParameter.string("phaseName", "阶段名称", true));
        parameters.add(ToolParameter.object("phaseData", "阶段数据", false));
        parameters.add(ToolParameter.integer("timeout", "超时时间（秒）", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String workflowId = context.getStringParameter("workflowId");
                String phaseName = context.getStringParameter("phaseName");
                int timeout = context.getIntegerParameter("timeout", 60);
                
                logger.info("执行Workflow阶段: {} - {}", workflowId, phaseName);
                
                // 模拟执行Workflow阶段
                String result = String.format(
                    "Workflow阶段执行成功！\n" +
                    "Workflow ID: %s\n" +
                    "阶段: %s\n" +
                    "状态: 已完成\n" +
                    "执行时间: %d秒\n" +
                    "下一步: 继续执行下一个阶段或使用 get_workflow_status 查看状态",
                    workflowId, phaseName, timeout
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("执行Workflow阶段失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 60000;
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"workflowId\": \"WF_12345678\",\n" +
               "  \"phaseName\": \"需求分析\",\n" +
               "  \"timeout\": 60\n" +
               "}";
    }
}
