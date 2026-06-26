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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 团队协调工具
 * 用于工作流中的团队任务协调节点
 */
@Component
@RegisterTool(name = "team_coordinator", description = "协调团队任务分配，根据成员技能和工作量进行智能分配")
public class TeamCoordinatorTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(TeamCoordinatorTool.class);

    public String getToolId() {
        return "team_coordinator";
    }

    @Override
    public String getName() {
        return "team_coordinator";
    }

    @Override
    public String getDescription() {
        return "协调团队任务分配，根据成员技能和工作量进行智能分配";
    }

    @Override
    public String getCategory() {
        return "workflow";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.object("taskPlan", "任务计划", true),
                ToolParameter.array("teamMembers", "团队成员列表", true)
        );
    }

    @Override
    public String getExample() {
        return "TOOL_CALL: {\"name\": \"team_coordinator\", \"arguments\": {\"taskPlan\": {}, \"teamMembers\": [\"agent1\", \"agent2\", \"agent3\"]}}";
    }

    @Override
    public long getTimeoutMs() {
        return 15000; // 15秒超时
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        Map<String, Object> taskPlan = context.getParameter("taskPlan", Map.class);
        List<String> teamMembers = context.getParameter("teamMembers", List.class);

        logger.info("协调团队任务分配: 团队成员数={}", teamMembers != null ? teamMembers.size() : 0);

        try {
            // 模拟团队任务分配
            List<Map<String, Object>> subtasks = taskPlan != null ? (List<Map<String, Object>>) taskPlan.get("subtasks") : null;
            Map<String, Object> assignments = new HashMap<>();

            if (subtasks != null && teamMembers != null && !teamMembers.isEmpty()) {
                int memberIndex = 0;
                for (Map<String, Object> subtask : subtasks) {
                    String assignee = teamMembers.get(memberIndex % teamMembers.size());
                    assignments.put((String) subtask.get("id"), assignee);
                    memberIndex++;
                }
            }

            // 生成团队协调结果
            Map<String, Object> coordinationResult = Map.of(
                    "taskId", taskPlan != null ? taskPlan.get("taskId") : "unknown",
                    "assignments", assignments,
                    "teamMembers", teamMembers != null ? teamMembers : List.of(),
                    "message", "团队任务协调完成"
            );

            return Mono.just(ToolResult.success(getName(), coordinationResult, System.currentTimeMillis()));
        } catch (Exception e) {
            logger.error("协调团队任务失败: {}", e.getMessage(), e);
            return Mono.just(ToolResult.failure(getName(), "协调团队任务失败: " + e.getMessage(), System.currentTimeMillis()));
        }
    }
}
