package com.weiransoft.woagent.business.tools.swarm;

import com.weiransoft.woagent.business.swarm.Swarm;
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
 * Swarm聊天工具
 * 用于与Swarm中的智能体进行对话和协作
 */
@RegisterTool(
        name = "swarm_chat",
        description = "与Swarm中的智能体进行对话和协作，获取集体决策",
        version = "1.0.0",
        category = "swarm",
        dangerous = false,
        timeoutMs = 30000,
        priority = 1
)
@Component
public class SwarmChatTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(SwarmChatTool.class);
    private final SwarmManager swarmManager;

    /**
     * 构造方法
     * @param swarmManager Swarm管理器
     */
    public SwarmChatTool(SwarmManager swarmManager) {
        this.swarmManager = swarmManager;
    }

    public String getToolId() {
        return "swarm_chat";
    }

    @Override
    public String getName() {
        return "swarm_chat";
    }

    @Override
    public String getDescription() {
        return "与Swarm中的智能体进行对话和协作，获取集体决策";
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
        parameters.add(ToolParameter.string("message", "消息内容", true));
        parameters.add(ToolParameter.string("senderId", "发送者ID（可选）", false));
        parameters.add(ToolParameter.string("senderName", "发送者名称（可选）", false));
        parameters.add(ToolParameter.string("targetAgent", "目标智能体（可选）", false));
        parameters.add(ToolParameter.integer("timeout", "超时时间（秒）", false));
        return parameters;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        return Mono.fromCallable(() -> {
            long startTime = System.currentTimeMillis();
            
            try {
                String swarmId = context.getStringParameter("swarmId");
                String message = context.getStringParameter("message");
                String senderId = context.getStringParameter("senderId", "system");
                String senderName = context.getStringParameter("senderName", "System");
                String targetAgent = context.getStringParameter("targetAgent", "ALL");
                
                logger.info("Swarm聊天: {} - {} -> {}", swarmId, senderName, targetAgent);
                
                // 获取Swarm
                Swarm swarm = swarmManager.getSwarm(swarmId).block();
                if (swarm == null) {
                    return ToolResult.failure(getName(), "Swarm不存在: " + swarmId, System.currentTimeMillis() - startTime);
                }
                
                // 记录群聊消息
                String messageId = swarm.sendMessage(senderId, senderName, message, targetAgent.equals("ALL") ? "system" : targetAgent);
                logger.debug("记录群聊消息: {} - {}", messageId, message);
                
                // 模拟Swarm聊天响应
                String response = String.format(
                    "Swarm响应 [%s]:\n" +
                    "消息ID: %s\n" +
                    "发送者: %s (%s)\n" +
                    "消息内容: %s\n" +
                    "目标: %s\n" +
                    "协作结果: 智能体已收到消息，正在处理...\n" +
                    "状态: 处理中",
                    swarmId, messageId, senderName, targetAgent.equals("ALL") ? "system" : targetAgent, message, targetAgent
                );
                
                return ToolResult.success(getName(), response, System.currentTimeMillis() - startTime);
                
            } catch (Exception e) {
                logger.error("Swarm聊天失败", e);
                return ToolResult.failure(getName(), e.getMessage(), System.currentTimeMillis() - startTime);
            }
        });
    }

    @Override
    public long getTimeoutMs() {
        return 30000;
    }

    @Override
    public String getExample() {
        return "{\n" +
               "  \"swarmId\": \"SWARM_12345678\",\n" +
               "  \"message\": \"请分析当前项目的技术方案\",\n" +
               "  \"senderId\": \"agent_001\",\n" +
               "  \"senderName\": \"Scrum Master\",\n" +
               "  \"targetAgent\": \"ALL\",\n" +
               "  \"timeout\": 30\n" +
               "}";
    }
}
