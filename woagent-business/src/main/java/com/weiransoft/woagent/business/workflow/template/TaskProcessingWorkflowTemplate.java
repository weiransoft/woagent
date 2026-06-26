package com.weiransoft.woagent.business.workflow.template;

import com.weiransoft.woagent.business.workflow.Workflow;
import com.weiransoft.woagent.business.workflow.WorkflowNode;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 任务处理工作流模板
 * 将任务处理机制作为内置工作流实现
 */
@Component
public class TaskProcessingWorkflowTemplate implements WorkflowTemplate {

    @Override
    public String getTemplateId() {
        return "task_processing_workflow";
    }

    @Override
    public String getName() {
        return "任务处理工作流";
    }

    @Override
    public String getDescription() {
        return "处理智能体接收到的任务，包括任务分析、依赖处理、团队协同和BOSS批准等流程";
    }

    @Override
    public Workflow createWorkflow(Map<String, Object> config) {
        Workflow workflow = new Workflow(
                "task_processing_workflow",
                "任务处理工作流",
                "处理智能体接收到的任务，包括任务分析、依赖处理、团队协同和BOSS批准等流程"
        );

        // 创建工作流节点
        // 1. 任务分析节点
        WorkflowNode taskAnalysisNode = new WorkflowNode(
                "task_analysis",
                "任务分析",
                "tool"
        );
        taskAnalysisNode.setConfig("toolId", "task_analyzer");
        workflow.addNode("task_analysis", taskAnalysisNode);

        // 2. 依赖处理节点
        WorkflowNode dependencyNode = new WorkflowNode(
                "dependency_analysis",
                "依赖处理",
                "tool"
        );
        dependencyNode.setConfig("toolId", "dependency_analyzer");
        workflow.addNode("dependency_analysis", dependencyNode);

        // 3. 任务计划生成节点
        WorkflowNode planGenerationNode = new WorkflowNode(
                "plan_generation",
                "任务计划生成",
                "tool"
        );
        planGenerationNode.setConfig("toolId", "plan_generator");
        workflow.addNode("plan_generation", planGenerationNode);

        // 4. 团队任务协调节点
        WorkflowNode teamCoordinationNode = new WorkflowNode(
                "team_coordination",
                "团队任务协调",
                "tool"
        );
        teamCoordinationNode.setConfig("toolId", "team_coordinator");
        workflow.addNode("team_coordination", teamCoordinationNode);

        // 5. BOSS批准节点
        WorkflowNode bossApprovalNode = new WorkflowNode(
                "boss_approval",
                "BOSS批准",
                "tool"
        );
        bossApprovalNode.setConfig("toolId", "boss_approver");
        workflow.addNode("boss_approval", bossApprovalNode);

        // 6. 任务发布节点
        WorkflowNode taskPublishingNode = new WorkflowNode(
                "task_publishing",
                "任务发布",
                "tool"
        );
        taskPublishingNode.setConfig("toolId", "task_publisher");
        workflow.addNode("task_publishing", taskPublishingNode);

        // 7. 结果反馈节点
        WorkflowNode resultFeedbackNode = new WorkflowNode(
                "result_feedback",
                "结果反馈",
                "tool"
        );
        resultFeedbackNode.setConfig("toolId", "result_feedback");
        workflow.addNode("result_feedback", resultFeedbackNode);

        // 建立节点连接
        workflow.addEdge("task_analysis", "dependency_analysis");
        workflow.addEdge("dependency_analysis", "plan_generation");
        workflow.addEdge("plan_generation", "team_coordination");
        workflow.addEdge("team_coordination", "boss_approval");
        workflow.addEdge("boss_approval", "task_publishing");
        workflow.addEdge("task_publishing", "result_feedback");

        // 设置开始节点
        workflow.setStartNodeId("task_analysis");

        return workflow;
    }
}
