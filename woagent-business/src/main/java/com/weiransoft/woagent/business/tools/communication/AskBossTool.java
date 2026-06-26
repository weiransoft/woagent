package com.weiransoft.woagent.business.tools.communication;

import com.weiransoft.woagent.business.boss.BossQuestionService;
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
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

/**
 * 向 BOSS 询问工具
 * Agent 主动向 BOSS 询问问题或请求澄清
 *
 * @author Architect
 * @since 2026-04-03
 */
@Component
@RegisterTool(name = "ask_boss", description = "向 BOSS 询问问题或请求澄清")
public class AskBossTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(AskBossTool.class);

    @Autowired
    private AgentMessageRouter messageRouter;

    @Autowired
    private BossQuestionService questionService;

    @Override
    public String getName() {
        return "ask_boss";
    }

    @Override
    public String getDescription() {
        return "向 BOSS 询问问题或请求澄清。当遇到不确定性、需要决策或缺少关键信息时使用。";
    }

    @Override
    public String getCategory() {
        return "communication";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
            ToolParameter.string("question", "要询问的问题", true),
            ToolParameter.array("options", "可选项（如果是选择题）", false),
            ToolParameter.string("context", "问题上下文", false),
            ToolParameter.string("urgency", "紧急程度: LOW/NORMAL/HIGH/URGENT", false)
        );
    }

    @Override
    public String getExample() {
        return """
            TOOL_CALL: {
              "name": "ask_boss",
              "arguments": {
                "question": "优化系统性能 - 请问优先优化哪个指标？",
                "options": ["响应时间", "吞吐量", "内存占用"],
                "context": "当前响应时间 500ms，吞吐量 1000 req/s，内存 2GB",
                "urgency": "HIGH"
              }
            }
            """;
    }

    @Override
    public long getTimeoutMs() {
        return 300000; // 5分钟超时
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        String question = context.getParameter("question", String.class);
        List<String> options = context.getParameter("options", List.class);
        String contextInfo = context.getParameter("context", String.class);
        String urgency = context.getParameter("urgency", String.class);
        String agentId = context.getCallerId();

        if (question == null || question.trim().isEmpty()) {
            return Mono.just(ToolResult.failure(getName(),
                "问题不能为空",
                System.currentTimeMillis()));
        }

        logger.info("Agent {} 向 BOSS 询问: {}", agentId, question);

        // 创建 QUERY 消息
        AgentMessage queryMsg = AgentMessage.builder()
            .messageId(UUID.randomUUID().toString())
            .sourceAgentId(agentId != null ? agentId : "unknown-agent")
            .targetAgentId("BOSS")
            .messageType(AgentMessage.MessageType.QUERY)
            .priority(mapUrgencyToPriority(urgency))
            .content(Map.of(
                "type", "QUESTION",
                "question", question,
                "options", options != null ? options : Collections.emptyList(),
                "context", contextInfo != null ? contextInfo : "",
                "hasOptions", options != null && !options.isEmpty()
            ))
            .persistent(true)
            .build();

        messageRouter.sendMessage(queryMsg);

        // 异步等待回答
        return questionService.waitForAnswer(
            queryMsg.getMessageId(),
            Duration.ofMinutes(5)
        ).map(answer -> {
            logger.info("BOSS 回答了问题: questionId={}", queryMsg.getMessageId());
            return ToolResult.success(getName(), Map.of(
                "answer", answer.getContent() != null ? answer.getContent() : "",
                "selectedOption", answer.getSelectedOption() != null ? answer.getSelectedOption() : "",
                "reasoning", answer.getReasoning() != null ? answer.getReasoning() : ""
            ), System.currentTimeMillis());
        }).timeout(Duration.ofMinutes(5))
          .onErrorResume(TimeoutException.class, e -> {
              logger.warn("等待 BOSS 回答超时: questionId={}", queryMsg.getMessageId());
              return Mono.just(ToolResult.failure(getName(),
                  "等待 BOSS 回答超时（5分钟），将使用默认方案继续",
                  System.currentTimeMillis()));
          })
          .onErrorResume(Exception.class, e -> {
              logger.error("询问 BOSS 失败: error={}", e.getMessage(), e);
              return Mono.just(ToolResult.failure(getName(),
                  "询问 BOSS 失败: " + e.getMessage(),
                  System.currentTimeMillis()));
          });
    }

    /**
     * 映射紧急程度到消息优先级
     */
    private AgentMessage.MessagePriority mapUrgencyToPriority(String urgency) {
        if (urgency == null) {
            return AgentMessage.MessagePriority.NORMAL;
        }
        return switch (urgency.toUpperCase()) {
            case "LOW" -> AgentMessage.MessagePriority.LOW;
            case "HIGH" -> AgentMessage.MessagePriority.HIGH;
            case "URGENT" -> AgentMessage.MessagePriority.URGENT;
            default -> AgentMessage.MessagePriority.NORMAL;
        };
    }
}
