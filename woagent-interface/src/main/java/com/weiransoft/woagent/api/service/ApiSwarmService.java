package com.weiransoft.woagent.api.service;

import com.weiransoft.woagent.business.swarm.SubagentContext;
import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * API Swarm 服务
 * 处理智能体群组相关的业务逻辑
 * 
 * 所有方法均返回响应式类型（Mono/Flux），避免阻塞调用
 */
@Service("apiSwarmService")
public class ApiSwarmService {

    private final SwarmManager swarmManager;

    /**
     * 构造方法
     * @param swarmManager Swarm 管理器
     */
    public ApiSwarmService(SwarmManager swarmManager) {
        this.swarmManager = swarmManager;
    }

    /**
     * 创建 Swarm
     * @param name Swarm 名称
     * @param description Swarm 描述
     * @return Swarm 的 Mono
     */
    public Mono<Swarm> createSwarm(String name, String description) {
        return swarmManager.createSwarm(null, name, description);
    }

    /**
     * 获取所有 Swarms
     * @return Swarm 列表的 Flux
     */
    public Flux<Swarm> getAllSwarms() {
        return swarmManager.getAllSwarms()
                .flatMapIterable(map -> map.values().stream().toList());
    }

    /**
     * 获取 Swarm
     * @param swarmId Swarm ID
     * @return Swarm 的 Mono
     */
    public Mono<Swarm> getSwarm(String swarmId) {
        return swarmManager.getSwarm(swarmId);
    }

    /**
     * 删除 Swarm
     * @param swarmId Swarm ID
     * @return 是否成功的 Mono
     */
    public Mono<Boolean> removeSwarm(String swarmId) {
        return swarmManager.removeSwarm(swarmId);
    }

    /**
     * 添加智能体到 Swarm
     * @param swarmId Swarm ID
     * @param agentId 智能体 ID
     * @param role 角色
     * @return 是否成功的 Mono
     */
    public Mono<Boolean> addAgentToSwarm(String swarmId, String agentId, String role) {
        return swarmManager.addAgentToSwarm(swarmId, agentId, role);
    }

    /**
     * 从 Swarm 移除智能体
     * @param swarmId Swarm ID
     * @param agentId 智能体 ID
     * @return 是否成功的 Mono
     */
    public Mono<Boolean> removeAgentFromSwarm(String swarmId, String agentId) {
        return swarmManager.removeAgentFromSwarm(swarmId, agentId);
    }

    /**
     * 生成子任务
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父运行 ID
     * @return 运行 ID 的 Mono
     */
    public Mono<String> spawn(String agentName, String task, String parentId) {
        // 使用增强版 spawn(...,SubagentContext) 替代已过时的 3 参版本
        return swarmManager.spawn(agentName, task, parentId, (SubagentContext) null);
    }

    /**
     * 获取所有运行
     * @return 运行列表的 Flux
     */
    public Flux<SubagentRun> getAllRuns() {
        return swarmManager.list();
    }

    /**
     * 获取运行
     * @param runId 运行 ID
     * @return 运行的 Mono
     */
    public Mono<SubagentRun> getRun(String runId) {
        return swarmManager.get(runId);
    }

    /**
     * 等待运行完成
     * @param runId 运行 ID
     * @param timeout 超时时间（秒）
     * @return 运行的 Mono
     */
    public Mono<SubagentRun> waitRun(String runId, long timeout) {
        return swarmManager.wait(runId, Duration.ofSeconds(timeout));
    }

    /**
     * 终止运行
     * @param runId 运行 ID
     * @return 是否成功的 Mono
     */
    public Mono<Boolean> killRun(String runId) {
        return swarmManager.kill(runId);
    }

    /**
     * 调整运行方向
     * @param runId 运行 ID
     * @param message 消息
     * @return 消息 ID 的 Mono
     */
    public Mono<String> steerRun(String runId, String message) {
        return swarmManager.steer(runId, message);
    }

    /**
     * 获取运行统计
     * @return 统计数据的 Mono
     */
    public Mono<Map<String, Object>> getStats() {
        return Mono.fromCallable(() -> {
            Map<String, Object> stats = new java.util.HashMap<>();
            stats.put("runningCount", swarmManager.getRunningCount());
            stats.put("swarmCount", swarmManager.getSwarmCount());
            stats.put("runCount", swarmManager.getRunCount());
            return stats;
        });
    }
}
