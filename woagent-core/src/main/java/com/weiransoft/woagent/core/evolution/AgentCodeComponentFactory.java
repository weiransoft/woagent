package com.weiransoft.woagent.core.evolution;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Agent代码组件工厂
 *
 * 用于创建和管理AgentCodeComponent实例。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
public class AgentCodeComponentFactory {

    private static final Map<AgentCodeComponent.ComponentType, Function<String, AgentCodeComponent>> CREATORS =
        Map.of(
            AgentCodeComponent.ComponentType.PROMPT, PromptComponent::new,
            AgentCodeComponent.ComponentType.TOOL, name -> new ToolComponent(name, ""),
            AgentCodeComponent.ComponentType.STRATEGY, name -> new StrategyComponent(name, StrategyComponent.StrategyType.DEDUCTIVE),
            AgentCodeComponent.ComponentType.WORKFLOW, name -> new WorkflowComponent()
        );

    /**
     * 创建指定类型的组件
     *
     * @param type 组件类型
     * @param name 组件名称
     * @return 组件实例
     */
    public static AgentCodeComponent createComponent(AgentCodeComponent.ComponentType type, String name) {
        return CREATORS.getOrDefault(type, PromptComponent::new).apply(name);
    }

    /**
     * 创建提示词组件
     *
     * @param systemPrompt 系统提示词
     * @return 提示词组件
     */
    public static PromptComponent createPromptComponent(String systemPrompt) {
        return new PromptComponent(systemPrompt);
    }

    /**
     * 创建工具组件
     *
     * @param toolName 工具名称
     * @param toolDescription 工具描述
     * @return 工具组件
     */
    public static ToolComponent createToolComponent(String toolName, String toolDescription) {
        return new ToolComponent(toolName, toolDescription);
    }

    /**
     * 创建策略组件
     *
     * @param strategyName 策略名称
     * @param strategyType 策略类型
     * @return 策略组件
     */
    public static StrategyComponent createStrategyComponent(String strategyName, StrategyComponent.StrategyType strategyType) {
        return new StrategyComponent(strategyName, strategyType);
    }

    /**
     * 创建工作流组件
     *
     * @param workflowName 工作流名称
     * @param steps 工作流步骤
     * @return 工作流组件
     */
    public static WorkflowComponent createWorkflowComponent(String workflowName, List<WorkflowComponent.WorkflowStep> steps) {
        return new WorkflowComponent(workflowName, steps);
    }

    /**
     * 根据组件ID列表获取组件
     *
     * @param components 组件列表
     * @param componentId 组件ID
     * @return 组件实例，如果不存在返回null
     */
    public static AgentCodeComponent findById(List<AgentCodeComponent> components, String componentId) {
        return components.stream()
                .filter(c -> c.getComponentId().equals(componentId))
                .findFirst()
                .orElse(null);
    }

    /**
     * 根据组件类型过滤组件
     *
     * @param components 组件列表
     * @param type 组件类型
     * @return 过滤后的组件列表
     */
    public static List<AgentCodeComponent> filterByType(List<AgentCodeComponent> components, AgentCodeComponent.ComponentType type) {
        return components.stream()
                .filter(c -> c.getComponentType() == type)
                .collect(Collectors.toList());
    }
}
