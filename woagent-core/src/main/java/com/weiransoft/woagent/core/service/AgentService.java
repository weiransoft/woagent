package com.weiransoft.woagent.core.service;

import com.weiransoft.woagent.core.entity.Agent;
import com.weiransoft.woagent.core.repository.AgentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 智能体服务
 * 处理智能体相关的业务逻辑
 *
 * 响应式说明 (2026-06-10):
 * - 保留同步方法以保持向后兼容
 * - 新增 {@code Mono} 风格的响应式方法, 用于 WebFlux 控制器
 * - 响应式方法使用 {@code Schedulers.boundedElastic()} 将阻塞的 JPA 调用卸载到弹性线程池,
 *   避免阻塞 Netty 事件循环线程
 */
@Service
public class AgentService {

    private static final Logger logger = LoggerFactory.getLogger(AgentService.class);

    @Autowired
    private AgentRepository agentRepository;

    // ==================== 同步方法 (向后兼容) ====================

    /**
     * 获取所有智能体
     * 从数据库获取所有智能体并转换为 Map 格式
     * @return 智能体映射
     */
    public Map<String, Agent> getAllAgents() {
        List<Agent> agents = agentRepository.findAll();
        Map<String, Agent> agentMap = new HashMap<>();
        for (Agent agent : agents) {
            agentMap.put(agent.getId(), agent);
        }
        return agentMap;
    }

    /**
     * 获取智能体
     * 从数据库获取指定 ID 的智能体
     * @param agentId 智能体ID
     * @return 智能体，不存在则返回 null
     */
    public Agent getAgent(String agentId) {
        return agentRepository.findById(agentId).orElse(null);
    }

    /**
     * 根据工作空间 ID 获取智能体
     * @param workspaceId 工作空间 ID
     * @return 智能体列表
     */
    public List<Agent> getAgentsByWorkspaceId(String workspaceId) {
        return agentRepository.findByWorkspaceId(workspaceId);
    }

    /**
     * 根据状态获取智能体
     * @param status 状态
     * @return 智能体列表
     */
    public List<Agent> getAgentsByStatus(String status) {
        return agentRepository.findByStatus(status);
    }

    /**
     * 根据类型获取智能体
     * @param agentType 智能体类型
     * @return 智能体列表
     */
    public List<Agent> getAgentsByType(String agentType) {
        return agentRepository.findByAgentType(agentType);
    }

    /**
     * 根据灵魂 ID 获取智能体
     * @param soulId 灵魂 ID
     * @return 智能体列表
     */
    public List<Agent> getAgentsBySoulId(String soulId) {
        return agentRepository.findBySoulId(soulId);
    }

    /**
     * 获取所有智能体列表（用于 AgentGroup）
     * @return 智能体列表
     */
    public List<Agent> getAllAgentsList() {
        return agentRepository.findAll();
    }

    // ==================== 响应式方法 (Mono) ====================
    // 新增方法遵循 Reactive Streams 规范, 阻塞 JPA 调用在 boundedElastic 调度器上执行

    /**
     * 响应式: 获取所有智能体 Map
     * 阻塞的 JPA findAll 在弹性线程池中执行
     *
     * @return 智能体映射的 Mono 包装
     */
    public Mono<Map<String, Agent>> getAllAgentsReactive() {
        return Mono.fromCallable(this::getAllAgents)
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取所有智能体失败: {}", e.getMessage(), e));
    }

    /**
     * 响应式: 根据 ID 获取单个智能体
     *
     * @param agentId 智能体ID
     * @return 智能体的 Mono 包装, 不存在时 Mono 完成 (无值)
     */
    public Mono<Agent> getAgentReactive(String agentId) {
        return Mono.fromCallable(() -> agentRepository.findById(agentId).orElse(null))
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取智能体失败: agentId={}, error={}", agentId, e.getMessage(), e));
    }

    /**
     * 响应式: 根据工作空间 ID 获取智能体列表
     *
     * @param workspaceId 工作空间 ID
     * @return 智能体列表的 Mono 包装
     */
    public Mono<List<Agent>> getAgentsByWorkspaceIdReactive(String workspaceId) {
        return Mono.fromCallable(() -> agentRepository.findByWorkspaceId(workspaceId))
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取工作空间智能体失败: workspaceId={}, error={}", workspaceId, e.getMessage(), e));
    }

    /**
     * 响应式: 根据状态获取智能体列表
     *
     * @param status 状态
     * @return 智能体列表的 Mono 包装
     */
    public Mono<List<Agent>> getAgentsByStatusReactive(String status) {
        return Mono.fromCallable(() -> agentRepository.findByStatus(status))
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取状态智能体失败: status={}, error={}", status, e.getMessage(), e));
    }

    /**
     * 响应式: 根据类型获取智能体列表
     *
     * @param agentType 智能体类型
     * @return 智能体列表的 Mono 包装
     */
    public Mono<List<Agent>> getAgentsByTypeReactive(String agentType) {
        return Mono.fromCallable(() -> agentRepository.findByAgentType(agentType))
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取类型智能体失败: type={}, error={}", agentType, e.getMessage(), e));
    }

    /**
     * 响应式: 根据灵魂 ID 获取智能体列表
     *
     * @param soulId 灵魂 ID
     * @return 智能体列表的 Mono 包装
     */
    public Mono<List<Agent>> getAgentsBySoulIdReactive(String soulId) {
        return Mono.fromCallable(() -> agentRepository.findBySoulId(soulId))
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取灵魂智能体失败: soulId={}, error={}", soulId, e.getMessage(), e));
    }

    /**
     * 响应式: 获取所有智能体列表
     *
     * @return 智能体列表的 Mono 包装
     */
    public Mono<List<Agent>> getAllAgentsListReactive() {
        return Mono.fromCallable(agentRepository::findAll)
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> logger.error("响应式获取智能体列表失败: {}", e.getMessage(), e));
    }
}
