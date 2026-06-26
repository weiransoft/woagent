package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.core.agent.Agent;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.agent.AgentStatus;
import com.weiransoft.woagent.core.agent.AgentTask;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 智能体服务桥接
 * CLI 与 Agent 模块的交互接口
 * 
 * 审计验证：AgentManager.java (woagent-core)
 * @since 1.0.0
 */
public class AgentBridge {

    private final AgentManager agentManager;

    /**
     * 构造函数
     * 
     * @param agentManager 智能体管理器
     */
    public AgentBridge(AgentManager agentManager) {
        this.agentManager = agentManager;
    }

    /**
     * 默认构造函数（用于非 Spring 环境）
     */
    public AgentBridge() {
        this.agentManager = null;
    }

    /**
     * CLI: 列出所有智能体
     * 
     * @return 智能体列表 Mono
     */
    public Mono<Map<String, Agent>> listAgents() {
        if (agentManager == null) {
            return Mono.just(Map.of());
        }
        return agentManager.getAllAgents();
    }

    /**
     * CLI: 获取智能体详情
     * 
     * @param agentId 智能体 ID
     * @return 智能体 Mono
     */
    public Mono<Agent> getAgent(String agentId) {
        if (agentManager == null) {
            return Mono.empty();
        }
        return agentManager.getAgent(agentId);
    }

    /**
     * CLI: 启动智能体
     * 
     * @param agentId 智能体 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> startAgent(String agentId) {
        if (agentManager == null) {
            return Mono.just(false);
        }
        return agentManager.startAgent(agentId);
    }

    /**
     * CLI: 停止智能体
     * 
     * @param agentId 智能体 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> stopAgent(String agentId) {
        if (agentManager == null) {
            return Mono.just(false);
        }
        return agentManager.stopAgent(agentId);
    }

    /**
     * CLI: 注册智能体
     * 
     * @param agent 智能体对象
     * @return 是否成功 Mono
     */
    public Mono<Boolean> registerAgent(Agent agent) {
        if (agentManager == null) {
            return Mono.just(false);
        }
        return agentManager.registerAgent(agent);
    }

    /**
     * CLI: 注销智能体
     * 
     * @param agentId 智能体 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> unregisterAgent(String agentId) {
        if (agentManager == null) {
            return Mono.just(false);
        }
        return agentManager.unregisterAgent(agentId);
    }

    /**
     * CLI: 检查智能体是否存在
     * 
     * @param agentId 智能体 ID
     * @return 是否存在 Mono
     */
    public Mono<Boolean> agentExists(String agentId) {
        if (agentManager == null) {
            return Mono.just(false);
        }
        return agentManager.exists(agentId);
    }

    /**
     * CLI: 获取智能体状态
     * 
     * @param agentId 智能体 ID
     * @return 智能体状态 Mono
     */
    public Mono<AgentStatus> getAgentStatus(String agentId) {
        if (agentManager == null) {
            return Mono.empty();
        }
        return agentManager.getAgent(agentId)
            .flatMap(Agent::getStatus);
    }

    /**
     * CLI: 向智能体发送消息（执行任务）
     * 
     * @param agentId 智能体 ID
     * @param message 消息内容
     * @return 智能体响应 Mono
     */
    public Mono<AgentResponse> sendMessage(String agentId, String message) {
        if (agentManager == null) {
            return Mono.error(new UnsupportedOperationException("AgentManager 不可用"));
        }
        return agentManager.getAgent(agentId)
            .switchIfEmpty(Mono.error(new IllegalArgumentException("智能体不存在：" + agentId)))
            .flatMap(agent -> {
                AgentTask task = new AgentTask(
                    "cli-task-" + System.currentTimeMillis(),
                    "CLI_COMMAND",
                    "CLI 用户命令",
                    message,
                    Map.of("source", "cli", "message", message)
                );
                return agent.execute(task, Map.of("source", "cli"));
            });
    }

    /**
     * 获取 AgentManager 实例
     * 
     * @return AgentManager 实例
     */
    public AgentManager getAgentManager() {
        return agentManager;
    }
}
