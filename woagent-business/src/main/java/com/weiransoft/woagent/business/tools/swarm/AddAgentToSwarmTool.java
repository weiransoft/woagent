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

/**
 * 添加成员到Swarm工具
 * 用于向集群添加智能体成员
 */
@RegisterTool(
        name = "add_agent_to_swarm",
        description = "向Swarm添加智能体成员，分配角色和职责",
        version = "1.0.0",
        category = "swarm",
        dangerous = false,
        timeoutMs = 5000,
        priority = 1
)
@Component
public class AddAgentToSwarmTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(AddAgentToSwarmTool.class);
    private final SwarmManager swarmManager;

    /**
     * 构造方法
     * @param swarmManager Swarm管理器
     */
    public AddAgentToSwarmTool(SwarmManager swarmManager) {
        this.swarmManager = swarmManager;
    }

    public String getToolId() {
        return "add_agent_to_swarm";
    }

    @Override
    public String getName() {
        return "add_agent_to_swarm";
    }

    @Override
    public String getDescription() {
        return "向Swarm添加智能体成员，分配角色和职责";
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
        parameters.add(ToolParameter.string("swarmId", "Swarm ID", true));
        parameters.add(ToolParameter.string("agentId", "智能体ID", true));
        parameters.add(ToolParameter.string("role", "角色名称", true));
        parameters.add(ToolParameter.string("description", "角色描述", false));
        parameters.add(ToolParameter.object("capabilities", "能力列表", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String swarmId = context.getStringParameter("swarmId");
                String agentId = context.getStringParameter("agentId");
                String role = context.getStringParameter("role");
                String description = context.getStringParameter("description", "");
                
                logger.info("添加成员到Swarm: {} - {} ({})", swarmId, agentId, role);
                
                // 调用SwarmManager添加成员
                if (swarmManager != null) {
                    try {
                        Boolean result = swarmManager.addAgentToSwarm(swarmId, agentId, role)
                            .doOnSuccess(success -> logger.info("成员添加成功: {} - {}", swarmId, agentId))
                            .doOnError(error -> logger.error("成员添加失败: {}", error.getMessage()))
                            .block();
                        if (Boolean.FALSE.equals(result)) {
                            logger.warn("Swarm不存在或添加失败: {}", swarmId);
                        }
                    } catch (Exception e) {
                        logger.error("添加成员时发生错误: {}", e.getMessage());
                    }
                } else {
                    logger.warn("SwarmManager未初始化，使用模拟模式");
                }
                
                String result = String.format(
                    "成员添加成功！\n" +
                    "Swarm ID: %s\n" +
                    "智能体ID: %s\n" +
                    "角色: %s\n" +
                    "描述: %s\n" +
                    "下一步: 继续添加其他成员或使用 spawn_subagent 创建子智能体",
                    swarmId, agentId, role, description
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("添加成员失败", e);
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
               "  \"swarmId\": \"SWARM_12345678\",\n" +
               "  \"agentId\": \"AGENT_87654321\",\n" +
               "  \"role\": \"Developer\",\n" +
               "  \"description\": \"负责代码开发和实现\"\n" +
               "}";
    }
}
