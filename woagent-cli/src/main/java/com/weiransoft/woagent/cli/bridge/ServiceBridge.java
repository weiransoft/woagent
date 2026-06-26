package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.template.AgentTemplateService;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 服务桥接器
 * CLI 通过此组件访问所有现有服务
 * **不实现任何业务逻辑**，只是委托
 *
 * 设计参考：WoAgent 现有服务接口
 * @since 1.0.0
 */
@Component
public class ServiceBridge {

    private final TaskBridge taskBridge;
    private final SwarmBridge swarmBridge;
    private final SkillBridge skillBridge;
    private final WorkflowBridge workflowBridge;
    private final SessionBridge sessionBridge;
    private final ToolBridge toolBridge;
    private final AgentBridge agentBridge;
    private final AgentTemplateService agentTemplateService;
    private final LLMServiceManager llmServiceManager;
    
    // 新增的 Bridge
    private final ConfigBridge configBridge;
    private final ProvidersBridge providersBridge;
    private final SecurityBridge securityBridge;
    private final MemoryBridge memoryBridge;
    private final CostBridge costBridge;
    private final ChannelBridge channelBridge;
    
    // SmartAgent 相关依赖
    private final SkillExecutor skillExecutor;
    private final SwarmService swarmService;
    private final TaskListManager taskListManager;
    private final AgentManager agentManager;

    /**
     * 构造函数 - 通过 Spring 注入所有桥接器
     * 所有依赖必须非空，否则抛出异常
     */
    public ServiceBridge(
            TaskBridge taskBridge,
            SwarmBridge swarmBridge,
            SkillBridge skillBridge,
            WorkflowBridge workflowBridge,
            SessionBridge sessionBridge,
            ToolBridge toolBridge,
            AgentBridge agentBridge,
            ConfigBridge configBridge,
            ProvidersBridge providersBridge,
            SecurityBridge securityBridge,
            MemoryBridge memoryBridge,
            CostBridge costBridge,
            ChannelBridge channelBridge,
            AgentTemplateService agentTemplateService,
            LLMServiceManager llmServiceManager,
            SkillExecutor skillExecutor,
            SwarmService swarmService,
            TaskListManager taskListManager,
            AgentManager agentManager) {
        this.taskBridge = Objects.requireNonNull(taskBridge, "TaskBridge 不能为空");
        this.swarmBridge = Objects.requireNonNull(swarmBridge, "SwarmBridge 不能为空");
        this.skillBridge = Objects.requireNonNull(skillBridge, "SkillBridge 不能为空");
        this.workflowBridge = Objects.requireNonNull(workflowBridge, "WorkflowBridge 不能为空");
        this.sessionBridge = Objects.requireNonNull(sessionBridge, "SessionBridge 不能为空");
        this.toolBridge = Objects.requireNonNull(toolBridge, "ToolBridge 不能为空");
        this.agentBridge = Objects.requireNonNull(agentBridge, "AgentBridge 不能为空");
        this.configBridge = Objects.requireNonNull(configBridge, "ConfigBridge 不能为空");
        this.providersBridge = Objects.requireNonNull(providersBridge, "ProvidersBridge 不能为空");
        this.securityBridge = Objects.requireNonNull(securityBridge, "SecurityBridge 不能为空");
        this.memoryBridge = Objects.requireNonNull(memoryBridge, "MemoryBridge 不能为空");
        this.costBridge = Objects.requireNonNull(costBridge, "CostBridge 不能为空");
        this.channelBridge = Objects.requireNonNull(channelBridge, "ChannelBridge 不能为空");
        this.agentTemplateService = Objects.requireNonNull(agentTemplateService, "AgentTemplateService 不能为空");
        this.llmServiceManager = Objects.requireNonNull(llmServiceManager, "LLMServiceManager 不能为空");
        this.skillExecutor = Objects.requireNonNull(skillExecutor, "SkillExecutor 不能为空");
        this.swarmService = Objects.requireNonNull(swarmService, "SwarmService 不能为空");
        this.taskListManager = Objects.requireNonNull(taskListManager, "TaskListManager 不能为空");
        this.agentManager = Objects.requireNonNull(agentManager, "AgentManager 不能为空");
    }

    /**
     * 获取任务桥接器
     */
    public TaskBridge getTaskBridge() {
        return taskBridge;
    }

    /**
     * 获取 Swarm 桥接器
     */
    public SwarmBridge getSwarmBridge() {
        return swarmBridge;
    }

    /**
     * 获取技能桥接器
     */
    public SkillBridge getSkillBridge() {
        return skillBridge;
    }

    /**
     * 获取工作流桥接器
     */
    public WorkflowBridge getWorkflowBridge() {
        return workflowBridge;
    }

    /**
     * 获取会话桥接器
     */
    public SessionBridge getSessionBridge() {
        return sessionBridge;
    }

    /**
     * 获取工具桥接器
     */
    public ToolBridge getToolBridge() {
        return toolBridge;
    }

    /**
     * 获取智能体桥接器
     */
    public AgentBridge getAgentBridge() {
        return agentBridge;
    }

    /**
     * 获取智能体模板服务
     */
    public AgentTemplateService getAgentTemplateService() {
        return agentTemplateService;
    }

    /**
     * 获取 LLM 服务管理器
     */
    public LLMServiceManager getLlmServiceManager() {
        return llmServiceManager;
    }

    /**
     * 获取配置桥接器
     */
    public ConfigBridge getConfigBridge() {
        return configBridge;
    }

    /**
     * 获取提供商桥接器
     */
    public ProvidersBridge getProvidersBridge() {
        return providersBridge;
    }

    /**
     * 获取安全桥接器
     */
    public SecurityBridge getSecurityBridge() {
        return securityBridge;
    }

    /**
     * 获取记忆桥接器
     */
    public MemoryBridge getMemoryBridge() {
        return memoryBridge;
    }

    /**
     * 获取成本桥接器
     */
    public CostBridge getCostBridge() {
        return costBridge;
    }

    /**
     * 获取渠道桥接器
     */
    public ChannelBridge getChannelBridge() {
        return channelBridge;
    }

    /**
     * 获取 SkillExecutor 实例
     * 用于创建 SmartAgent
     *
     * @return SkillExecutor 实例
     */
    public SkillExecutor getSkillExecutor() {
        return skillExecutor;
    }

    /**
     * 获取 SwarmService 实例
     * 用于创建 SmartAgent
     *
     * @return SwarmService 实例
     */
    public SwarmService getSwarmService() {
        return swarmService;
    }

    /**
     * 获取 TaskListManager 实例
     * 用于创建 SmartAgent
     *
     * @return TaskListManager 实例
     */
    public TaskListManager getTaskListManager() {
        return taskListManager;
    }

    /**
     * 获取 AgentManager 实例
     * 用于获取已注册的 SmartAgent
     *
     * @return AgentManager 实例
     */
    public AgentManager getAgentManager() {
        return agentManager;
    }
}