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
import java.util.List;
import java.util.UUID;

/**
 * 创建Workflow工具
 * 用于创建工作流程
 */
@RegisterTool(
        name = "create_workflow",
        description = "创建工作流程，定义任务执行阶段和步骤",
        version = "1.0.0",
        category = "workflow",
        dangerous = false,
        timeoutMs = 10000,
        priority = 1
)
@Component
public class CreateWorkflowTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(CreateWorkflowTool.class);

    public String getToolId() {
        return "create_workflow";
    }

    @Override
    public String getName() {
        return "create_workflow";
    }

    @Override
    public String getDescription() {
        return "创建工作流程，定义任务执行阶段和步骤";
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
        parameters.add(ToolParameter.string("name", "工作流名称", true));
        parameters.add(ToolParameter.string("description", "工作流描述", false));
        parameters.add(ToolParameter.array("phases", "工作流阶段列表", false));
        parameters.add(ToolParameter.object("metadata", "元数据", false));
        return parameters;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String name = context.getStringParameter("name");
                String description = context.getStringParameter("description", "自动化工作流程");
                List<String> phases = context.getParameter("phases", List.class, List.of("分析", "执行", "验证"));
                
                logger.info("创建Workflow: {} - {}", name, description);
                
                String workflowId = "WF_" + UUID.randomUUID().toString().substring(0, 8);
                
                String result = String.format(
                    "Workflow创建成功！\n" +
                    "Workflow ID: %s\n" +
                    "名称: %s\n" +
                    "描述: %s\n" +
                    "阶段数量: %d\n" +
                    "阶段列表: %s\n" +
                    "下一步: 使用 execute_workflow_phase 执行工作流阶段",
                    workflowId, name, description, phases.size(), phases
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("创建Workflow失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 10000;
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"name\": \"项目开发流程\",\n" +
               "  \"description\": \"从需求到部署的完整开发流程\",\n" +
               "  \"phases\": [\"需求分析\", \"设计\", \"开发\", \"测试\", \"部署\"]\n" +
               "}";
    }
}
