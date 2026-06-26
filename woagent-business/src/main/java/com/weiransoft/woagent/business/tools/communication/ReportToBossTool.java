package com.weiransoft.woagent.business.tools.communication;

import com.weiransoft.woagent.business.boss.BossFeedbackService;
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

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 向 BOSS 报告工具
 * Agent 主动向 BOSS 报告进度、异常或重要发现
 *
 * @author Architect
 * @since 2026-04-03
 */
@Component
@RegisterTool(name = "report_to_boss", description = "向 BOSS 报告进度、异常或重要发现")
public class ReportToBossTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(ReportToBossTool.class);

    @Autowired
    private AgentMessageRouter messageRouter;

    @Autowired
    private BossFeedbackService feedbackService;

    @Override
    public String getName() {
        return "report_to_boss";
    }

    @Override
    public String getDescription() {
        return "向 BOSS 报告进度、异常或重要发现。用于主动汇报任务状态、遇到的问题或关键信息。";
    }

    @Override
    public String getCategory() {
        return "communication";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
            ToolParameter.string("reportType", "报告类型: PROGRESS/EXCEPTION/FINDING/COMPLETION", true),
            ToolParameter.string("title", "报告标题", true),
            ToolParameter.string("content", "报告内容", true),
            ToolParameter.string("severity", "严重程度: LOW/MEDIUM/HIGH/CRITICAL", false),
            ToolParameter.object("data", "结构化数据", false)
        );
    }

    @Override
    public String getExample() {
        return """
            TOOL_CALL: {
              "name": "report_to_boss",
              "arguments": {
                "reportType": "PROGRESS",
                "title": "任务进度更新 - 40% 完成",
                "content": "已完成性能分析和方案设计，正在进行 SQL 优化。预计 18:00 完成。",
                "severity": "MEDIUM",
                "data": {
                  "progress": 40,
                  "completed": ["性能分析", "方案设计"],
                  "inProgress": "SQL 优化",
                  "estimatedCompletion": "2026-04-03T18:00:00Z"
                }
              }
            }
            """;
    }

    @Override
    public long getTimeoutMs() {
        return 10000; // 10秒超时
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        String reportType = context.getParameter("reportType", String.class);
        String title = context.getParameter("title", String.class);
        String content = context.getParameter("content", String.class);
        String severity = context.getParameter("severity", String.class);
        Map<String, Object> data = context.getParameter("data", Map.class);
        String agentId = context.getCallerId();
        String taskId = context.getStringParameter("taskId");

        if (reportType == null || reportType.trim().isEmpty()) {
            return Mono.just(ToolResult.failure(getName(),
                "报告类型不能为空",
                System.currentTimeMillis()));
        }

        if (title == null || title.trim().isEmpty()) {
            return Mono.just(ToolResult.failure(getName(),
                "报告标题不能为空",
                System.currentTimeMillis()));
        }

        if (content == null || content.trim().isEmpty()) {
            return Mono.just(ToolResult.failure(getName(),
                "报告内容不能为空",
                System.currentTimeMillis()));
        }

        logger.info("Agent {} 向 BOSS 报告: type={}, title={}", agentId, reportType, title);

        // 根据报告类型选择消息类型
        AgentMessage.MessageType messageType = switch (reportType.toUpperCase()) {
            case "PROGRESS" -> AgentMessage.MessageType.PROGRESS;
            case "EXCEPTION" -> AgentMessage.MessageType.ESCALATION; // 异常使用 ESCALATION
            case "COMPLETION" -> AgentMessage.MessageType.COMPLETION;
            default -> AgentMessage.MessageType.NOTIFICATION;
        };

        // 创建反馈消息
        AgentMessage feedbackMsg = AgentMessage.builder()
            .messageId(UUID.randomUUID().toString())
            .sourceAgentId(agentId != null ? agentId : "unknown-agent")
            .targetAgentId("BOSS")
            .messageType(messageType)
            .priority(mapSeverityToPriority(severity))
            .taskId(taskId)
            .content(Map.of(
                "type", "FEEDBACK",
                "reportType", reportType,
                "title", title,
                "content", content,
                "severity", severity != null ? severity : "MEDIUM",
                "data", data != null ? data : Collections.emptyMap(),
                "timestamp", Instant.now().toString()
            ))
            .persistent(true)
            .build();

        // 发送消息
        messageRouter.sendMessage(feedbackMsg);

        // 记录反馈
        feedbackService.recordFeedback(feedbackMsg);

        logger.info("反馈已发送给 BOSS: messageId={}", feedbackMsg.getMessageId());

        return Mono.just(ToolResult.success(getName(), Map.of(
            "messageId", feedbackMsg.getMessageId(),
            "status", "已发送给 BOSS",
            "reportType", reportType,
            "title", title
        ), System.currentTimeMillis()));
    }

    /**
     * 映射严重程度到消息优先级
     */
    private AgentMessage.MessagePriority mapSeverityToPriority(String severity) {
        if (severity == null) {
            return AgentMessage.MessagePriority.NORMAL;
        }
        return switch (severity.toUpperCase()) {
            case "LOW" -> AgentMessage.MessagePriority.LOW;
            case "HIGH" -> AgentMessage.MessagePriority.HIGH;
            case "CRITICAL" -> AgentMessage.MessagePriority.CRITICAL;
            default -> AgentMessage.MessagePriority.NORMAL;
        };
    }
}
