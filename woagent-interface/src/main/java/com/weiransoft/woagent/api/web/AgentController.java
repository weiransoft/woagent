package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentTask;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.entity.Agent;
import com.weiransoft.woagent.core.service.AgentService;

import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.UUID;

/**
 * 智能体控制器
 */
@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentService agentService;

    private final AgentManager agentManager;

    /**
     * 构造方法
     * @param agentService 智能体服务
     * @param agentManager 智能体管理器
     */
    public AgentController(AgentService agentService, AgentManager agentManager) {
        this.agentService = agentService;
        this.agentManager = agentManager;
    }

    /**
     * 获取所有智能体
     * 调用 AgentService 从数据库获取所有智能体
     * 已升级为 AgentService 的纯响应式方法, 避免在 Netty 事件循环上阻塞
     * @return 智能体映射
     */
    @GetMapping
    public Mono<Response<Map<String, Agent>>> getAllAgents() {
        return agentService.getAllAgentsReactive()
                .map(Response::success);
    }

    /**
     * 获取智能体
     * 调用 AgentService 从数据库获取指定 ID 的智能体
     * 已升级为 AgentService 的纯响应式方法
     * @param agentId 智能体ID
     * @return 智能体
     */
    @GetMapping("/{agentId}")
    public Mono<Response<Agent>> getAgent(@PathVariable String agentId) {
        return agentService.getAgentReactive(agentId)
                .map(agent -> agent != null ? Response.success(agent) : Response.error("Agent not found: " + agentId));
    }

    /**
     * 执行智能体任务
     * @param agentId 智能体ID
     * @param swarmId 可选的团队ID（智能体执行时加入团队）
     * @param task 任务
     * @return 执行结果
     */
    @PostMapping("/{agentId}/execute")
    public Mono<Response<AgentResponse>> executeAgent(
            @PathVariable String agentId,
            @RequestParam(required = false) String swarmId,
            @RequestBody AgentTask task) {
        // 确保 task 不为空
        final AgentTask finalTask = task;
        final String finalSwarmId = swarmId;

        return agentManager.getAgent(agentId)
                .flatMap(agent -> {
                    return agent.getConfig()
                            .defaultIfEmpty(Map.of())
                            .flatMap(config -> {
                                Map<String, Object> executionConfig = new java.util.HashMap<>();
                                executionConfig.putAll(config);
                                // 如果请求中传入了 swarmId，优先使用
                                if (finalSwarmId != null && !finalSwarmId.isEmpty()) {
                                    executionConfig.put("swarmId", finalSwarmId);
                                } else {
                                    executionConfig.putIfAbsent("swarmId", "");
                                }
                                return agent.execute(finalTask, executionConfig);
                            });
                })
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }

    /**
     * 启动智能体
     * @param agentId 智能体ID
     * @return 是否成功
     */
    @PostMapping("/{agentId}/start")
    public Mono<Response<Boolean>> startAgent(@PathVariable String agentId) {
        return agentManager.startAgent(agentId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }

    /**
     * 停止智能体
     * @param agentId 智能体ID
     * @return 是否成功
     */
    @PostMapping("/{agentId}/stop")
    public Mono<Response<Boolean>> stopAgent(@PathVariable String agentId) {
        return agentManager.stopAgent(agentId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }

    /**
     * 重启智能体
     * @param agentId 智能体ID
     * @return 是否成功
     */
    @PostMapping("/{agentId}/restart")
    public Mono<Response<Boolean>> restartAgent(@PathVariable String agentId) {
        return agentManager.restartAgent(agentId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }
}
