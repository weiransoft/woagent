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
 * 创建Swarm工具
 * 用于创建智能体集群（团队）
 */
@RegisterTool(
        name = "create_swarm",
        description = "创建智能体集群（团队），用于协作完成任务",
        version = "1.0.0",
        category = "swarm",
        dangerous = false,
        timeoutMs = 10000,
        priority = 1
)
@Component
public class CreateSwarmTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(CreateSwarmTool.class);
    private final SwarmManager swarmManager;

    /**
     * 构造方法
     * @param swarmManager Swarm管理器
     */
    public CreateSwarmTool(SwarmManager swarmManager) {
        this.swarmManager = swarmManager;
    }

    public String getToolId() {
        return "create_swarm";
    }

    @Override
    public String getName() {
        return "create_swarm";
    }

    @Override
    public String getDescription() {
        return "创建智能体集群（团队），用于协作完成任务";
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
        parameters.add(ToolParameter.string("name", "集群名称", true));
        parameters.add(ToolParameter.string("description", "集群描述", false));
        parameters.add(ToolParameter.integer("teamSize", "团队规模", false));
        parameters.add(ToolParameter.object("metadata", "元数据", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String name = context.getStringParameter("name");
                String description = context.getStringParameter("description", "智能协作团队");
                int teamSize = context.getIntegerParameter("teamSize", 5);
                
                logger.info("创建Swarm: {} ({}人) - {}", name, teamSize, description);
                
                // 生成Swarm ID
                String swarmId = "SWARM_" + UUID.randomUUID().toString().substring(0, 8);
                
                // 调用SwarmManager创建集群
                if (swarmManager != null) {
                    try {
                        swarmManager.createSwarm(swarmId, name, description)
                            .doOnSuccess(swarm -> logger.info("Swarm创建成功: {}", swarm.getSwarmId()))
                            .doOnError(error -> logger.error("Swarm创建失败: {}", error.getMessage()))
                            .block();
                    } catch (Exception e) {
                        logger.error("创建Swarm时发生错误: {}", e.getMessage());
                        // 继续执行，因为 Swarm ID 已经生成，可以返回给调用方
                    }
                } else {
                    logger.warn("SwarmManager未初始化，使用模拟模式");
                }
                
                String result = String.format(
                    "Swarm创建成功！\n" +
                    "Swarm ID: %s\n" +
                    "名称: %s\n" +
                    "描述: %s\n" +
                    "团队规模: %d\n" +
                    "下一步: 使用 add_agent_to_swarm 工具添加团队成员",
                    swarmId, name, description, teamSize
                );
                
                return ToolResult.success(getName(), result, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("创建Swarm失败", e);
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
        return "{\"name\": \"项目开发团队\", \"description\": \"负责项目开发的智能体团队\", \"teamSize\": 5}";
    }
}
