package com.weiransoft.woagent.core.agent;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 智能体管理器
 */
@Component
public class AgentManager {

    private final Map<String, Agent> agents = new ConcurrentHashMap<>();

    /**
     * 注册智能体
     * @param agent 智能体
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "注册智能体：#agent.agentId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> registerAgent(Agent agent) {
        agents.put(agent.getAgentId(), agent);
        return Mono.just(true);
    }

    /**
     * 注销智能体
     * @param agentId 智能体 ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.AGENT_STOP,
            message = "注销智能体：#agentId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> unregisterAgent(String agentId) {
        agents.remove(agentId);
        return Mono.just(true);
    }

    /**
     * 获取智能体
     * @param agentId 智能体ID
     * @return 智能体
     */
    public Mono<Agent> getAgent(String agentId) {
        return Mono.justOrEmpty(agents.get(agentId));
    }

    /**
     * 获取所有智能体
     * @return 智能体映射
     */
    public Mono<Map<String, Agent>> getAllAgents() {
        return Mono.just(agents);
    }

    /**
     * 检查智能体是否存在
     * @param agentId 智能体ID
     * @return 是否存在
     */
    public Mono<Boolean> exists(String agentId) {
        return Mono.just(agents.containsKey(agentId));
    }

    /**
     * 启动智能体
     * @param agentId 智能体 ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.AGENT_START,
            message = "启动智能体：#agentId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> startAgent(String agentId) {
        Agent agent = agents.get(agentId);
        if (agent != null) {
            return agent.start();
        }
        return Mono.just(false);
    }

    /**
     * 停止智能体
     * @param agentId 智能体 ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.AGENT_STOP,
            message = "停止智能体：#agentId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<Boolean> stopAgent(String agentId) {
        Agent agent = agents.get(agentId);
        if (agent != null) {
            return agent.stop();
        }
        return Mono.just(false);
    }

    /**
     * 重启智能体
     * @param agentId 智能体ID
     * @return 是否成功
     */
    public Mono<Boolean> restartAgent(String agentId) {
        Agent agent = agents.get(agentId);
        if (agent != null) {
            return agent.stop().then(agent.start());
        }
        return Mono.just(false);
    }
}
