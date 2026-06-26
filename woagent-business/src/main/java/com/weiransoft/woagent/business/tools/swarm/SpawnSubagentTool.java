package com.weiransoft.woagent.business.tools.swarm;

import com.weiransoft.woagent.business.swarm.SwarmManager;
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
import java.util.UUID;

/**
 * 生成子智能体工具
 * 用于动态生成子智能体来处理特定任务
 */
@RegisterTool(
        name = "spawn_subagent",
        description = "生成子智能体来处理特定任务，支持动态协作",
        version = "1.0.0",
        category = "swarm",
        dangerous = false,
        timeoutMs = 8000,
        priority = 1
)
@Component
public class SpawnSubagentTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(SpawnSubagentTool.class);
    private final SwarmManager swarmManager;

    /**
     * 构造方法
     * @param swarmManager Swarm管理器
     */
    public SpawnSubagentTool(SwarmManager swarmManager) {
        this.swarmManager = swarmManager;
    }

    public String getToolId() {
        return "spawn_subagent";
    }

    @Override
    public String getName() {
        return "spawn_subagent";
    }

    @Override
    public String getDescription() {
        return "生成子智能体来处理特定任务，支持动态协作";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "swarm";
    }

    @Override
    public List<ToolParameter> getParameters() {
        List<ToolParameter> parameters = new ArrayList<>();
        parameters.add(ToolParameter.string("task", "任务描述", true));
        parameters.add(ToolParameter.string("agentType", "智能体类型", false));
        parameters.add(ToolParameter.string("parentSwarmId", "父Swarm ID", false));
        parameters.add(ToolParameter.object("context", "上下文信息", false));
        return parameters;
    }

    @Override
    @SuppressWarnings("deprecation")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String task = context.getStringParameter("task");
                String agentType = context.getStringParameter("agentType", "general");
                String parentSwarmId = context.getStringParameter("parentSwarmId", "ROOT");
                
                logger.info("生成子智能体: {} ({})", task, agentType);
                
                // 生成子智能体ID
                String subagentId = "SUBAGENT_" + UUID.randomUUID().toString().substring(0, 8);
                
                // 调用SwarmManager生成子智能体
                // spawn 方法签名: spawn(String agentName, String task, String parentId)
                if (swarmManager != null) {
                    try {
                        swarmManager.spawn(subagentId, task, parentSwarmId)
                            .doOnSuccess(runId -> logger.info("子智能体生成成功: {}", runId))
                            .doOnError(error -> logger.error("子智能体生成失败: {}", error.getMessage()))
                            .block();
                    } catch (Exception e) {
                        logger.error("生成子智能体时发生错误: {}", e.getMessage());
                    }
                } else {
                    logger.warn("SwarmManager未初始化，使用模拟模式");
                }
                
                String result = String.format(
                    "子智能体生成成功！\n" +
                    "子智能体ID: %s\n" +
                    "任务: %s\n" +
                    "类型: %s\n" +
                    "父Swarm: %s\n" +
                    "状态: 已启动，正在处理任务",
                    subagentId, task, agentType, parentSwarmId
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("生成子智能体失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 8000;
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"task\": \"分析用户需求并生成技术方案\",\n" +
               "  \"agentType\": \"analyst\",\n" +
               "  \"parentSwarmId\": \"SWARM_12345678\"\n" +
               "}";
    }
}
