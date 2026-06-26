package com.weiransoft.woagent.business.swarm.store;

import com.weiransoft.woagent.business.swarm.SubagentRun;
import com.weiransoft.woagent.business.swarm.Swarm;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Swarm 存储接口
 * 定义 Swarm 模块的持久化操作
 * 
 * 根据智能代理集群模块 PRD，SwarmStore 负责：
 * - 运行数据持久化
 * - 事件追踪
 * - 群组管理
 * - 聊天消息存储
 */
public interface SwarmStore {

    // ==================== 运行管理 ====================

    /**
     * 创建或更新运行
     * 
     * @param run 运行实例
     * @param owner 所有者
     * @param startedAt 开始时间
     * @return 操作结果 Mono
     */
    Mono<Void> upsertRun(SubagentRun run, String owner, Instant startedAt);

    /**
     * 获取运行
     * 
     * @param runId 运行 ID
     * @return 运行实例 Mono
     */
    Mono<Optional<SubagentRun>> getRun(String runId);

    /**
     * 列出所有运行
     * 
     * @return 运行列表 Mono
     */
    Mono<List<SubagentRun>> listRuns();

    /**
     * 删除运行
     * 
     * @param runId 运行 ID
     * @return 操作结果 Mono
     */
    Mono<Void> deleteRun(String runId);

    /**
     * 更新心跳
     * 
     * @param runId 运行 ID
     * @param timestamp 心跳时间
     * @return 操作结果 Mono
     */
    Mono<Void> updateHeartbeat(String runId, Instant timestamp);

    /**
     * 更新子运行列表
     * 
     * @param runId 运行 ID
     * @param children 子运行 ID 列表
     * @return 操作结果 Mono
     */
    Mono<Void> updateChildren(String runId, List<String> children);

    /**
     * 清理过期运行
     * 
     * @param timeout 超时时间
     * @return 清理数量 Mono
     */
    Mono<Integer> sweepStaleInflight(Duration timeout);

    // ==================== 事件追踪 ====================

    /**
     * 追加事件
     * 
     * @param timestamp 时间戳
     * @param runId 运行 ID
     * @param kind 事件类型
     * @param payload 事件数据
     * @return 操作结果 Mono
     */
    Mono<Void> appendEvent(Instant timestamp, String runId, String kind, Map<String, Object> payload);

    /**
     * 列出事件
     * 
     * @param runId 运行 ID
     * @param limit 限制数量
     * @return 事件列表 Mono
     */
    Mono<List<SwarmEvent>> listEvents(String runId, int limit);

    // ==================== 群组管理 ====================

    /**
     * 创建或更新群组
     * 
     * @param swarm 群组实例
     * @return 操作结果 Mono
     */
    Mono<Void> upsertSwarm(Swarm swarm);

    /**
     * 获取群组
     * 
     * @param swarmId 群组 ID
     * @return 群组实例 Mono
     */
    Mono<Optional<Swarm>> getSwarm(String swarmId);

    /**
     * 列出所有群组
     * 
     * @return 群组列表 Mono
     */
    Mono<List<Swarm>> listSwarms();

    /**
     * 删除群组
     * 
     * @param swarmId 群组 ID
     * @return 操作结果 Mono
     */
    Mono<Void> deleteSwarm(String swarmId);

    // ==================== 聊天消息 ====================

    /**
     * 追加聊天消息
     * 
     * @param message 消息实例
     * @return 操作结果 Mono
     */
    Mono<Void> appendChatMessage(ChatMessage message);

    /**
     * 列出聊天消息
     * 
     * @param runId 运行 ID
     * @param taskId 任务 ID
     * @param limit 限制数量
     * @return 消息列表 Mono
     */
    Mono<List<ChatMessage>> listChatMessages(String runId, String taskId, int limit);
}
