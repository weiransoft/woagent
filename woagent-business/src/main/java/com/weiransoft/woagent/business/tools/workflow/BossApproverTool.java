package com.weiransoft.woagent.business.tools.workflow;

import com.weiransoft.woagent.business.boss.BossApprovalService;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import com.weiransoft.woagent.business.swarm.comm.AgentMessageRouter;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.business.tools.annotation.RegisterTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

/**
 * BOSS批准工具
 * 用于工作流中的 BOSS 批准节点
 * 增强版：支持真实的 BOSS 交互和异步等待批准
 */
@Component
@RegisterTool(name = "boss_approver", description = "向 BOSS 报告任务计划并获取批准")
public class BossApproverTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(BossApproverTool.class);

    @Autowired
    private AgentMessageRouter messageRouter;

    @Autowired
    private BossApprovalService bossApprovalService;

    public String getToolId() {
        return "boss_approver";
    }

    @Override
    public String getName() {
        return "boss_approver";
    }

    @Override
    public String getDescription() {
        return "向 BOSS 报告任务计划并获取批准";
    }

    @Override
    public String getCategory() {
        return "workflow";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.object("taskPlan", "任务计划", true),
                ToolParameter.object("assignments", "团队任务分配", true)
        );
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"boss_approver\", \"arguments\": {\"taskPlan\": {}, \"assignments\": {}}}";
    }

    @Override
    public long getTimeoutMs() {
        return 600000; // 10分钟超时
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        Map<String, Object> taskPlan = context.getParameter("taskPlan", Map.class);
        Map<String, Object> assignments = context.getParameter("assignments", Map.class);
        String agentId = context.getCallerId(); // 使用 callerId 作为 agentId
        String taskId = taskPlan != null ? (String) taskPlan.get("taskId") : "unknown";

        logger.info("Agent {} 请求 BOSS 批准任务计划: taskId={}", agentId, taskId);

        // 1. 创建 ESCALATION 消息（向 BOSS 升级）
        AgentMessage escalationMsg = AgentMessage.builder()
            .messageId(UUID.randomUUID().toString())
            .sourceAgentId(agentId != null ? agentId : "unknown-agent")
            .targetAgentId("BOSS") // BOSS 的特殊 ID
            .messageType(AgentMessage.MessageType.ESCALATION)
            .priority(AgentMessage.MessagePriority.HIGH)
            .taskId(taskId)
            .content(Map.of(
                "type", "APPROVAL_REQUEST",
                "taskPlan", taskPlan != null ? taskPlan : Map.of(),
                "assignments", assignments != null ? assignments : Map.of(),
                "reason", "需要 BOSS 批准任务计划"
            ))
            .persistent(true) // 持久化
            .build();

        // 2. 发送消息
        messageRouter.sendMessage(escalationMsg);

        // 3. 异步等待 BOSS 回复
        return bossApprovalService.waitForApproval(
            escalationMsg.getMessageId(),
            Duration.ofMinutes(10) // 10 分钟超时
        ).map(approval -> {
            if (approval.isApproved()) {
                logger.info("BOSS 批准了任务计划: taskId={}", taskId);
                return ToolResult.success(getName(), Map.of(
                    "taskId", taskId,
                    "approved", true,
                    "message", "BOSS 已批准任务计划",
                    "feedback", approval.getFeedback() != null ? approval.getFeedback() : ""
                ), System.currentTimeMillis());
            } else {
                logger.warn("BOSS 拒绝了任务计划: taskId={}, reason={}", taskId, approval.getReason());
                return ToolResult.failure(getName(),
                    "BOSS 拒绝了任务计划: " + approval.getReason(),
                    System.currentTimeMillis());
            }
        }).timeout(Duration.ofMinutes(10))
          .onErrorResume(TimeoutException.class, e -> {
              logger.error("等待 BOSS 批准超时: taskId={}", taskId);
              return Mono.just(ToolResult.failure(getName(),
                  "等待 BOSS 批准超时（10分钟），请稍后重试",
                  System.currentTimeMillis()));
          })
          .onErrorResume(Exception.class, e -> {
              logger.error("获取 BOSS 批准失败: taskId={}, error={}", taskId, e.getMessage(), e);
              return Mono.just(ToolResult.failure(getName(),
                  "获取 BOSS 批准失败: " + e.getMessage(),
                  System.currentTimeMillis()));
          });
    }
}
