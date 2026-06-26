package com.weiransoft.woagent.core.evolution;

import java.util.List;
import java.util.UUID;

/**
 * 工作流组件
 *
 * 封装Agent的任务执行流程定义，
 * 包括工作流名称、步骤列表、流转条件等。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
public class WorkflowComponent implements AgentCodeComponent {

    private final String componentId;
    private String content;
    private String version;
    private String description;

    /**
     * 工作流名称
     */
    private String workflowName;

    /**
     * 工作流步骤列表
     */
    private List<WorkflowStep> steps;

    /**
     * 默认下一步
     */
    private String defaultNextStep;

    /**
     * 工作流步骤定义
     */
    public static class WorkflowStep {
        private String stepId;
        private String stepName;
        private String action;
        private String condition;
        private String nextStepOnSuccess;
        private String nextStepOnFailure;
        private int timeoutSeconds;

        public WorkflowStep() {
        }

        public WorkflowStep(String stepId, String stepName, String action) {
            this.stepId = stepId;
            this.stepName = stepName;
            this.action = action;
            this.timeoutSeconds = 300;
        }

        public String getStepId() {
            return stepId;
        }

        public void setStepId(String stepId) {
            this.stepId = stepId;
        }

        public String getStepName() {
            return stepName;
        }

        public void setStepName(String stepName) {
            this.stepName = stepName;
        }

        public String getAction() {
            return action;
        }

        public void setAction(String action) {
            this.action = action;
        }

        public String getCondition() {
            return condition;
        }

        public void setCondition(String condition) {
            this.condition = condition;
        }

        public String getNextStepOnSuccess() {
            return nextStepOnSuccess;
        }

        public void setNextStepOnSuccess(String nextStepOnSuccess) {
            this.nextStepOnSuccess = nextStepOnSuccess;
        }

        public String getNextStepOnFailure() {
            return nextStepOnFailure;
        }

        public void setNextStepOnFailure(String nextStepOnFailure) {
            this.nextStepOnFailure = nextStepOnFailure;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }
    }

    /**
     * 构造函数
     */
    public WorkflowComponent() {
        this.componentId = UUID.randomUUID().toString();
        this.version = "1.0.0";
    }

    /**
     * 构造函数
     *
     * @param workflowName 工作流名称
     * @param steps 工作流步骤列表
     */
    public WorkflowComponent(String workflowName, List<WorkflowStep> steps) {
        this();
        this.workflowName = workflowName;
        this.steps = steps;
        updateContent();
    }

    @Override
    public String getComponentId() {
        return componentId;
    }

    @Override
    public ComponentType getComponentType() {
        return ComponentType.WORKFLOW;
    }

    @Override
    public String getContent() {
        return content;
    }

    @Override
    public void setContent(String content) {
        this.content = content;
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public AgentCodeComponent deepCopy() {
        WorkflowComponent copy = new WorkflowComponent();
        copy.content = this.content;
        copy.version = incrementVersion(this.version);
        copy.description = this.description;
        copy.workflowName = this.workflowName;
        copy.defaultNextStep = this.defaultNextStep;

        if (this.steps != null) {
            copy.steps = this.steps.stream()
                    .map(step -> {
                        WorkflowStep newStep = new WorkflowStep();
                        newStep.setStepId(step.getStepId());
                        newStep.setStepName(step.getStepName());
                        newStep.setAction(step.getAction());
                        newStep.setCondition(step.getCondition());
                        newStep.setNextStepOnSuccess(step.getNextStepOnSuccess());
                        newStep.setNextStepOnFailure(step.getNextStepOnFailure());
                        newStep.setTimeoutSeconds(step.getTimeoutSeconds());
                        return newStep;
                    })
                    .toList();
        }

        return copy;
    }

    public String getWorkflowName() {
        return workflowName;
    }

    public void setWorkflowName(String workflowName) {
        this.workflowName = workflowName;
        updateContent();
    }

    public List<WorkflowStep> getSteps() {
        return steps;
    }

    public void setSteps(List<WorkflowStep> steps) {
        this.steps = steps;
        updateContent();
    }

    public String getDefaultNextStep() {
        return defaultNextStep;
    }

    public void setDefaultNextStep(String defaultNextStep) {
        this.defaultNextStep = defaultNextStep;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    private void updateContent() {
        if (workflowName != null && steps != null) {
            StringBuilder sb = new StringBuilder();
            sb.append(workflowName).append(":\n");
            for (WorkflowStep step : steps) {
                sb.append("  - [").append(step.getStepId()).append("] ")
                  .append(step.getStepName())
                  .append(": ").append(step.getAction());
                if (step.getCondition() != null) {
                    sb.append(" (条件: ").append(step.getCondition()).append(")");
                }
                sb.append("\n");
            }
            this.content = sb.toString();
        }
    }

    private String incrementVersion(String version) {
        String[] parts = version.split("\\.");
        if (parts.length == 3) {
            int patch = Integer.parseInt(parts[2]) + 1;
            return parts[0] + "." + parts[1] + "." + patch;
        }
        return version + ".1";
    }
}
