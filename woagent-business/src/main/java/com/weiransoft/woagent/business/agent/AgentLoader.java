package com.weiransoft.woagent.business.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.agent.planning.ComponentCoordinator;
import com.weiransoft.woagent.business.cybernetics.loop.HookChain;
import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.service.AgentService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class AgentLoader {

    private static final Logger log = LoggerFactory.getLogger(AgentLoader.class);

    private final AgentService agentService;
    private final AgentManager agentManager;
    private final SkillExecutor skillExecutor;
    private final SwarmService swarmService;
    private final TaskListManager taskListManager;
    private final ComponentCoordinator componentCoordinator;
    private final ObjectMapper objectMapper;
    /** Cybernetics 闭环 Hook 链（可为 null） */
    private final HookChain hookChain;

    @Autowired
    public AgentLoader(AgentService agentService, AgentManager agentManager,
                      SkillExecutor skillExecutor,
                      SwarmService swarmService, TaskListManager taskListManager,
                      ComponentCoordinator componentCoordinator,
                      ObjectMapper objectMapper,
                      @Autowired(required = false) HookChain hookChain) {
        this.agentService = agentService;
        this.agentManager = agentManager;
        this.skillExecutor = skillExecutor;
        this.swarmService = swarmService;
        this.taskListManager = taskListManager;
        this.componentCoordinator = componentCoordinator;
        this.objectMapper = objectMapper;
        this.hookChain = hookChain;
        log.info("AgentLoader 初始化完成, hookChain={}", hookChain != null ? "已注入" : "未注入");
    }

    @PostConstruct
    public void loadAgents() {
        log.info("Loading agents from database...");

        try {
            Map<String, com.weiransoft.woagent.core.entity.Agent> agentsFromDb = agentService.getAllAgents();
            log.info("Found {} agents in database", agentsFromDb.size());

            agentsFromDb.forEach((id, dbAgent) -> {
                try {
                    loadAgent(dbAgent);
                } catch (Exception e) {
                    log.error("Failed to load agent: {}", id, e);
                }
            });

            Map<String, Agent> loadedAgents = agentManager.getAllAgents().block();
            log.info("Successfully loaded {} agents into AgentManager", loadedAgents != null ? loadedAgents.size() : 0);
        } catch (Exception e) {
            log.error("Failed to load agents from database", e);
        }
    }

    private void loadAgent(com.weiransoft.woagent.core.entity.Agent dbAgent) {
        String agentId = dbAgent.getId();
        String agentName = dbAgent.getName();
        String agentType = dbAgent.getAgentType();
        String systemPrompt = dbAgent.getSystemPrompt();
        String toolsJson = dbAgent.getTools();

        String[] tools = parseTools(toolsJson);

        /**
         * 使用 Builder 模式构建 SmartAgent 实例
         * 必填参数：agentId, agentName, agentType
         * 可选参数：systemPrompt, tools, skillExecutor, swarmService, taskListManager, hookChain
         */
        SmartAgent.Builder builder = new SmartAgent.Builder(agentId, agentName, agentType)
            .systemPrompt(systemPrompt)
            .tools(tools)
            .skillExecutor(skillExecutor)
            .swarmService(swarmService)
            .taskListManager(taskListManager)
            .componentCoordinator(componentCoordinator);

        // 注入 HookChain（如果存在）
        if (hookChain != null) {
            builder.hookChain(hookChain);
        }

        SmartAgent agent = builder.build();
        agentManager.registerAgent(agent).block();
        log.info("Loaded agent: {} ({})", agentName, agentId);
    }

    /**
     * 解析工具 JSON 字符串
     * 使用 Spring 注入的 ObjectMapper 单例，避免重复创建
     *
     * @param toolsJson 工具 JSON 字符串
     * @return 工具名称数组
     */
    @SuppressWarnings("unchecked")
    private String[] parseTools(String toolsJson) {
        if (toolsJson == null || toolsJson.isEmpty()) {
            return new String[0];
        }

        try {
            java.util.List<String> toolsList = objectMapper.readValue(toolsJson, java.util.List.class);
            return toolsList.toArray(new String[0]);
        } catch (Exception e) {
            log.warn("Failed to parse tools JSON: {}", toolsJson);
            return new String[0];
        }
    }
}
