package com.weiransoft.woagent.business.swarm;

import com.weiransoft.woagent.business.swarm.task.IntelligentTaskAllocator;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import javax.annotation.PreDestroy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 智能体群组管理器
 * 管理智能体群组的创建、运行、监控和生命周期
 * 
 * 根据智能代理集群模块 PRD，SwarmManager 负责：
 * - 代理生成：动态生成子代理执行任务
 * - 运行状态管理：跟踪和管理代理运行状态
 * - 任务分配：将任务分配给合适的代理
 * - 多代理协作：协调多个代理共同完成任务
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证 swarms 和 runs 映射的线程安全
 * - 所有操作都是响应式的，支持异步处理
 */
@Component
public class SwarmManager {

    private static final Logger logger = LoggerFactory.getLogger(SwarmManager.class);

    /**
     * 智能体群组存储
     */
    private final Map<String, Swarm> swarms;

    /**
     * 子代理运行存储
     */
    private final Map<String, SubagentRun> runs;

    /**
     * 任务调度器
     */
    private final TaskScheduler swarmTaskScheduler;

    /**
     * 共识管理器
     */
    private final ConsensusManager consensusManager;

    /**
     * 子 Agent Prompt 构建器
     */
    private final SubagentPromptBuilder subagentPromptBuilder;

    /**
     * 智能任务分配器
     */
    private final IntelligentTaskAllocator intelligentTaskAllocator;

    /**
     * 默认超时时间（秒）
     * 可通过配置文件覆盖
     */
    @Value("${woagent.swarm.default-timeout:300}")
    private int defaultTimeoutSeconds = 300;

    /**
     * 最大并发运行数
     */
    @Value("${woagent.swarm.max-concurrent-runs:100}")
    private int maxConcurrentRuns = 100;

    /**
     * 健康检查间隔（秒）
     * 可通过配置文件覆盖
     */
    @Value("${woagent.swarm.health-check-interval:30}")
    private int healthCheckIntervalSeconds = 30;

    /**
     * 健康检查心跳超时时间（秒）
     * 超过此时间没有心跳的 Agent 将被标记为离线
     */
    @Value("${woagent.swarm.health-check-heartbeat-timeout:60}")
    private int heartbeatTimeoutSeconds = 60;

    /**
     * 健康检查是否启用
     */
    @Value("${woagent.swarm.health-check-enabled:true}")
    private boolean healthCheckEnabled = true;

    /**
     * 健康检查器
     */
    private final SwarmHealthChecker healthChecker;

    /**
     * Agent 心跳记录
     * key: agentId, value: 最后一次心跳时间戳(毫秒)
     */
    private final Map<String, Long> agentHeartbeats;

    /**
     * Agent 在线状态
     * key: agentId, value: 是否在线
     */
    private final Map<String, Boolean> agentOnlineStatus;

    /**
     * Agent 离线回调监听器列表
     */
    private final List<AgentOfflineListener> agentOfflineListeners;

    /**
     * 构造方法
     */
    public SwarmManager() {
        this(new IntelligentTaskAllocator());
    }

    /**
     * 构造方法（带 IntelligentTaskAllocator）
     *
     * @param intelligentTaskAllocator 智能任务分配器
     */
    public SwarmManager(IntelligentTaskAllocator intelligentTaskAllocator) {
        this.swarms = new ConcurrentHashMap<>();
        this.runs = new ConcurrentHashMap<>();
        this.swarmTaskScheduler = new TaskScheduler();
        this.consensusManager = new ConsensusManager();
        this.subagentPromptBuilder = new SubagentPromptBuilder();
        this.intelligentTaskAllocator = intelligentTaskAllocator != null ? intelligentTaskAllocator : new IntelligentTaskAllocator();
        this.agentHeartbeats = new ConcurrentHashMap<>();
        this.agentOnlineStatus = new ConcurrentHashMap<>();
        this.agentOfflineListeners = new ArrayList<>();
        this.healthChecker = new SwarmHealthChecker();
        logger.info("SwarmManager 初始化完成，使用 IntelligentTaskAllocator");
    }

    /**
     * 构造方法（带 SubagentPromptBuilder）
     *
     * @param subagentPromptBuilder 子 Agent Prompt 构建器
     */
    public SwarmManager(SubagentPromptBuilder subagentPromptBuilder) {
        this.swarms = new ConcurrentHashMap<>();
        this.runs = new ConcurrentHashMap<>();
        this.swarmTaskScheduler = new TaskScheduler();
        this.consensusManager = new ConsensusManager();
        this.subagentPromptBuilder = subagentPromptBuilder != null ? subagentPromptBuilder : new SubagentPromptBuilder();
        this.intelligentTaskAllocator = new IntelligentTaskAllocator();
        this.agentHeartbeats = new ConcurrentHashMap<>();
        this.agentOnlineStatus = new ConcurrentHashMap<>();
        this.agentOfflineListeners = new ArrayList<>();
        this.healthChecker = new SwarmHealthChecker();
        logger.info("SwarmManager 初始化完成，使用 SubagentPromptBuilder");
    }

    /**
     * 销毁方法 - Spring Bean 销毁时自动调用
     * 修复 P1-4: 确保健康检查器在 Bean 销毁时自动停止，防止资源泄漏
     */
    @PreDestroy
    public void destroy() {
        logger.info("SwarmManager 正在销毁，停止健康检查器...");
        stopHealthChecker();
    }

    /**
     * 创建智能体群组
     *
     * @param swarmId 群组ID
     * @param name 群组名称
     * @param description 群组描述
     * @return 智能体群组 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SWARM_CREATE,
            message = "创建智能体群组: #name",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "swarm-manager"
    )
    public Mono<Swarm> createSwarm(String swarmId, String name, String description) {
        return Mono.fromCallable(() -> {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("群组名称不能为空");
            }

            Swarm swarm = new Swarm(swarmId != null ? swarmId : UUID.randomUUID().toString(), 
                                     name, description);
            swarms.put(swarm.getSwarmId(), swarm);
            
            logger.info("创建智能体群组: {} ({})", name, swarm.getSwarmId());
            return swarm;
        });
    }

    /**
     * 获取智能体群组
     * 
     * @param swarmId 群组ID
     * @return 智能体群组 Mono
     */
    public Mono<Swarm> getSwarm(String swarmId) {
        return Mono.justOrEmpty(swarms.get(swarmId));
    }

    /**
     * 删除智能体群组
     *
     * @param swarmId 群组ID
     * @return 是否成功 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SWARM_COMPLETE,
            message = "删除智能体群组: #swarmId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "swarm-manager"
    )
    public Mono<Boolean> removeSwarm(String swarmId) {
        return Mono.fromCallable(() -> {
            Swarm removed = swarms.remove(swarmId);
            if (removed != null) {
                logger.info("删除智能体群组: {} ({})", removed.getName(), swarmId);
                return true;
            }
            return false;
        });
    }

    /**
     * 获取所有智能体群组
     * 
     * @return 智能体群组映射 Mono
     */
    public Mono<Map<String, Swarm>> getAllSwarms() {
        return Mono.just(swarms);
    }

    /**
     * 获取所有智能体群组列表
     * 
     * @return 智能体群组列表 Flux
     */
    public Flux<Swarm> getAllSwarmsAsList() {
        return Flux.fromIterable(swarms.values());
    }

    /**
     * 检查智能体群组是否存在
     * 
     * @param swarmId 群组ID
     * @return 是否存在 Mono
     */
    public Mono<Boolean> exists(String swarmId) {
        return Mono.just(swarms.containsKey(swarmId));
    }

    /**
     * 更新智能体群组
     * 
     * @param swarm 智能体群组
     * @return 是否成功 Mono
     */
    public Mono<Boolean> updateSwarm(Swarm swarm) {
        return Mono.fromCallable(() -> {
            if (swarm == null || swarm.getSwarmId() == null) {
                return false;
            }

            if (!swarms.containsKey(swarm.getSwarmId())) {
                logger.warn("更新智能体群组失败，群组不存在: {}", swarm.getSwarmId());
                return false;
            }

            swarm.updateLastModified();
            swarms.put(swarm.getSwarmId(), swarm);
            logger.debug("更新智能体群组: {}", swarm.getSwarmId());
            return true;
        });
    }

    /**
     * 向群组添加智能体
     * 
     * @param swarmId 群组ID
     * @param agentId 智能体ID
     * @param role 角色
     * @return 是否成功 Mono
     */
    public Mono<Boolean> addAgentToSwarm(String swarmId, String agentId, String role) {
        return getSwarm(swarmId)
                .map(swarm -> {
                    swarm.addAgent(agentId, role);
                    logger.info("添加智能体到群组: {} -> {} (角色: {})", agentId, swarm.getName(), role);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    /**
     * 从群组移除智能体
     * 
     * @param swarmId 群组ID
     * @param agentId 智能体ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> removeAgentFromSwarm(String swarmId, String agentId) {
        return getSwarm(swarmId)
                .map(swarm -> {
                    swarm.removeAgent(agentId);
                    logger.info("从群组移除智能体: {} <- {}", swarm.getName(), agentId);
                    return true;
                })
                .defaultIfEmpty(false);
    }

    // ==================== 子代理管理 ====================

    /**
     * 生成新的代理执行任务（兼容旧版）
     *
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父运行 ID（可选）
     * @return 运行 ID Mono
     * @deprecated 请使用 {@link #spawn(String, String, String, SubagentContext)} 以获得完整上下文支持
     */
    @Deprecated
    public Mono<String> spawn(String agentName, String task, String parentId) {
        return spawn(agentName, task, parentId, null);
    }

    /**
     * 生成新的代理执行任务（增强版）
     *
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父运行 ID（可选）
     * @param context 子代理上下文（可选，为 null 时使用简化上下文）
     * @return 运行 ID Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SWARM_TASK,
            message = "生成子代理: #agentName, 任务: #task",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "swarm-manager"
    )
    public Mono<String> spawn(String agentName, String task, String parentId, SubagentContext context) {
        return Mono.fromCallable(() -> {
            if (agentName == null || agentName.trim().isEmpty()) {
                throw new IllegalArgumentException("代理名称不能为空");
            }
            if (task == null || task.trim().isEmpty()) {
                throw new IllegalArgumentException("任务描述不能为空");
            }

            // 并发控制：检查运行中的代理数量
            long runningCount = getRunningCount();
            if (runningCount >= maxConcurrentRuns) {
                throw new IllegalStateException(
                    String.format("已达到最大并发运行数限制 (%d/%d)，请稍后重试",
                        runningCount, maxConcurrentRuns));
            }

            // 构建 SubagentRun
            SubagentRun run = SubagentRun.create(agentName, task, parentId);

            if (context != null) {
                // 使用完整上下文
                run.setMetadata("subagentContext", context);
                run.setMetadata("systemPrompt", context.synthesizeSystemPrompt());
                run.setMetadata("swarmId", context.getSwarmId());
            } else {
                // 简化上下文（兼容旧版）
                run.setMetadata("systemPrompt", buildSimplePrompt(agentName, task));
            }

            runs.put(run.getRunId(), run);

            logger.info("生成子代理: {} (任务: {}, 运行ID: {}, 上下文: {})",
                    agentName, task, run.getRunId(), context != null ? "完整" : "简化");
            return run.getRunId();
        });
    }

    /**
     * 生成新的代理执行任务（完整参数版）
     *
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父运行 ID（可选）
     * @param swarmId Swarm ID
     * @param sharedContext 共享上下文数据（可选）
     * @return 运行 ID Mono
     */
    public Mono<String> spawn(String agentName, String task, String parentId,
                              String swarmId, Map<String, Object> sharedContext) {
        SubagentContext context = subagentPromptBuilder.buildSubagentContext(
                agentName, task, parentId, swarmId, sharedContext);
        return spawn(agentName, task, parentId, context);
    }

    /**
     * 智能分配任务到最合适的智能体
     * 
     * @param taskType 任务类型
     * @param taskDescription 任务描述
     * @param availableAgents 可用智能体列表
     * @param swarmId 所属 Swarm ID
     * @return 运行 ID Mono（如果分配成功）
     */
    @Observe(
            eventType = ObserverEvent.EventType.SWARM_TASK,
            message = "智能分配任务：#taskType",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "swarm-manager"
    )
    public Mono<String> assignTaskToIntelligentAgent(String taskType, String taskDescription,
                                                     java.util.List<com.weiransoft.woagent.core.agent.Agent> availableAgents,
                                                     String swarmId) {
        return Mono.fromCallable(() -> {
            if (availableAgents == null || availableAgents.isEmpty()) {
                throw new IllegalArgumentException("没有可用的智能体");
            }
            if (taskDescription == null || taskDescription.trim().isEmpty()) {
                throw new IllegalArgumentException("任务描述不能为空");
            }

            // 1. 创建任务需求
            IntelligentTaskAllocator.TaskRequirements requirements = 
                new IntelligentTaskAllocator.TaskRequirements(
                    taskType != null ? taskType : "GENERAL",
                    1 // 默认普通优先级
                );

            // 2. 使用智能分配器选择最合适的智能体
            var bestAgentOpt = intelligentTaskAllocator.assignTask(requirements, availableAgents);
            
            if (bestAgentOpt.isEmpty()) {
                throw new IllegalStateException("无法找到合适的智能体");
            }

            var bestAgent = bestAgentOpt.get();
            
            // 3. 更新负载
            intelligentTaskAllocator.updateWorkload(bestAgent.getAgentId(), 1);

            // 4. 生成子代理执行任务
            SubagentRun run = SubagentRun.create(bestAgent.getAgentName(), taskDescription, null);
            run.setMetadata("assignedBy", "intelligent_allocator");
            run.setMetadata("taskType", taskType);
            run.setMetadata("swarmId", swarmId);
            run.setMetadata("originalAgentId", bestAgent.getAgentId());
            
            runs.put(run.getRunId(), run);

            logger.info("智能分配任务：任务类型={}, 选中智能体={}, 运行 ID={}",
                    taskType, bestAgent.getAgentId(), run.getRunId());

            return run.getRunId();
        });
    }

    /**
     * 记录任务完成并更新智能体表现评分
     * 
     * @param agentId 智能体 ID
     * @param success 是否成功
     * @param quality 完成质量（0-1）
     */
    public void recordTaskCompletion(String agentId, boolean success, double quality) {
        if (intelligentTaskAllocator != null) {
            intelligentTaskAllocator.updatePerformanceScore(agentId, success, quality);
            // 任务完成后减少负载
            intelligentTaskAllocator.updateWorkload(agentId, -1);
            logger.info("记录任务完成：agentId={}, success={}, quality={}", agentId, success, quality);
        }
    }

    /**
     * 获取智能任务分配器
     * 
     * @return IntelligentTaskAllocator 实例
     */
    public IntelligentTaskAllocator getIntelligentTaskAllocator() {
        return intelligentTaskAllocator;
    }

    /**
     * 构建简化的 System Prompt（兼容旧版行为）
     *
     * @param agentName 代理名称
     * @param task 任务描述
     * @return 简化的 System Prompt
     */
    private String buildSimplePrompt(String agentName, String task) {
        return String.format("你是一个名为 %s 的智能体，请执行以下任务：\n\n%s",
                agentName, task);
    }

    /**
     * 获取子 Agent Prompt 构建器
     *
     * @return SubagentPromptBuilder 实例
     */
    public SubagentPromptBuilder getSubagentPromptBuilder() {
        return subagentPromptBuilder;
    }

    /**
     * 列出所有代理运行状态
     * 
     * @return 代理运行列表 Flux
     */
    public Flux<SubagentRun> list() {
        return Flux.fromIterable(runs.values());
    }

    /**
     * 获取指定代理运行状态
     * 
     * @param runId 运行 ID
     * @return 代理运行状态 Mono
     */
    public Mono<SubagentRun> get(String runId) {
        return Mono.justOrEmpty(runs.get(runId));
    }

    /**
     * 等待代理任务完成
     * 
     * @param runId 运行 ID
     * @param timeout 超时时间
     * @return 最终状态 Mono
     */
    public Mono<SubagentRun> wait(String runId, Duration timeout) {
        return get(runId)
                .flatMap(run -> {
                    if (run.isFinished()) {
                        return Mono.just(run);
                    }

                    // 轮询等待完成
                    return Mono.defer(() -> get(runId))
                            .filter(SubagentRun::isFinished)
                            .repeatWhenEmpty(100, flux -> flux.delayElements(Duration.ofMillis(100)))
                            .timeout(timeout != null ? timeout : Duration.ofSeconds(defaultTimeoutSeconds))
                            .onErrorResume(e -> {
                                logger.warn("等待代理任务超时: {}", runId);
                                return get(runId);
                            });
                });
    }

    /**
     * 终止代理任务
     * 
     * @param runId 运行 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> kill(String runId) {
        return Mono.fromCallable(() -> {
            SubagentRun run = runs.get(runId);
            if (run == null) {
                return false;
            }

            if (!run.isFinished()) {
                run.cancel();
                logger.info("终止代理任务: {} ({})", run.getAgentName(), runId);
            }
            return true;
        });
    }

    /**
     * 调整代理任务方向
     * 
     * @param runId 运行 ID
     * @param message 指导消息
     * @return 消息 ID Mono
     */
    public Mono<String> steer(String runId, String message) {
        return Mono.fromCallable(() -> {
            SubagentRun run = runs.get(runId);
            if (run == null) {
                throw new IllegalArgumentException("运行不存在: " + runId);
            }

            String messageId = UUID.randomUUID().toString();
            run.addSteerMessage(messageId, message);
            
            logger.info("调整代理任务方向: {} -> {}", runId, message);
            return messageId;
        });
    }

    /**
     * 启动代理运行
     *
     * @param runId 运行 ID
     * @return 是否成功 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.AGENT_START,
            message = "启动代理运行: #runId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "swarm-manager"
    )
    public Mono<Boolean> startRun(String runId) {
        return Mono.fromCallable(() -> {
            SubagentRun run = runs.get(runId);
            if (run == null) {
                return false;
            }
            return run.start();
        });
    }

    /**
     * 完成代理运行
     *
     * @param runId 运行 ID
     * @param output 执行输出
     * @return 是否成功 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SWARM_COMPLETE,
            message = "完成代理任务: #runId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            source = "swarm-manager"
    )
    public Mono<Boolean> completeRun(String runId, String output) {
        return Mono.fromCallable(() -> {
            SubagentRun run = runs.get(runId);
            if (run == null) {
                return false;
            }
            run.complete(output);
            logger.info("完成代理任务: {} ({})", run.getAgentName(), runId);
            return true;
        });
    }

    /**
     * 代理运行失败
     *
     * @param runId 运行 ID
     * @param error 错误信息
     * @return 是否成功 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.SWARM_ERROR,
            message = "代理任务失败: #runId, error=#error",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true,
            source = "swarm-manager"
    )
    public Mono<Boolean> failRun(String runId, String error) {
        return Mono.fromCallable(() -> {
            SubagentRun run = runs.get(runId);
            if (run == null) {
                return false;
            }
            run.fail(error);
            logger.error("代理任务失败: {} ({}) - {}", run.getAgentName(), runId, error);
            return true;
        });
    }

    /**
     * 获取运行中的代理数量
     * 
     * @return 运行中的代理数量
     */
    public long getRunningCount() {
        return runs.values().stream()
                .filter(r -> r.getStatus() == SubagentRun.RunStatus.RUNNING)
                .count();
    }

    /**
     * 清理已完成的运行
     * 
     * @param maxAgeMs 最大存活时间（毫秒）
     * @return 清理数量 Mono
     */
    public Mono<Long> cleanupCompletedRuns(long maxAgeMs) {
        return Mono.fromCallable(() -> {
            Instant threshold = Instant.now().minusMillis(maxAgeMs);
            long removed = runs.entrySet().stream()
                    .filter(e -> e.getValue().isFinished())
                    .filter(e -> e.getValue().getCompletedAt() != null && 
                                 e.getValue().getCompletedAt().isBefore(threshold))
                    .peek(e -> logger.debug("清理已完成运行: {}", e.getKey()))
                    .count();

            runs.entrySet().removeIf(e ->
                    e.getValue().isFinished() &&
                    e.getValue().getCompletedAt() != null &&
                    e.getValue().getCompletedAt().isBefore(threshold));

            return removed;
        });
    }

    // ==================== 任务调度 ====================

    /**
     * 获取任务调度器
     * 
     * @return 任务调度器
     */
    public TaskScheduler getTaskScheduler() {
        return swarmTaskScheduler;
    }

    /**
     * 获取共识管理器
     * 
     * @return 共识管理器
     */
    public ConsensusManager getConsensusManager() {
        return consensusManager;
    }

    /**
     * 获取群组数量
     * 
     * @return 群组数量
     */
    public int getSwarmCount() {
        return swarms.size();
    }

    /**
     * 获取运行数量
     * 
     * @return 运行数量
     */
    public int getRunCount() {
        return runs.size();
    }

    // ==================== 健康检查 ====================

    /**
     * 启动健康检查器
     * 使用配置的间隔定期检查所有 Agent 的健康状态
     */
    public void startHealthChecker() {
        if (!healthCheckEnabled) {
            logger.info("健康检查已禁用，跳过启动");
            return;
        }
        healthChecker.start();
    }

    /**
     * 停止健康检查器
     */
    public void stopHealthChecker() {
        healthChecker.stop();
    }

    /**
     * 获取健康检查器实例
     * 
     * @return SwarmHealthChecker 实例
     */
    public SwarmHealthChecker getHealthChecker() {
        return healthChecker;
    }

    /**
     * 记录 Agent 心跳信号
     * 最新收到 Agent 心跳时调用，更新其最后活跃时间
     * 
     * @param agentId Agent ID
     */
    public void recordHeartbeat(String agentId) {
        long now = System.currentTimeMillis();
        agentHeartbeats.put(agentId, now);

        /* 如果之前是离线状态，标记为重新上线 */
        Boolean wasOnline = agentOnlineStatus.put(agentId, true);
        if (wasOnline == null || !wasOnline) {
            logger.info("Agent 重新上线: {}", agentId);
            /* 通知离线监听器 Agent 已重新上线 */
            for (AgentOfflineListener listener : agentOfflineListeners) {
                try {
                    listener.onAgentOnline(agentId);
                } catch (Exception e) {
                    logger.warn("Agent 上线通知监听器执行异常: {}", e.getMessage());
                }
            }
        }
    }

    /**
     * 手动将 Agent 标记为离线
     * 
     * @param agentId Agent ID
     */
    public void markAgentOffline(String agentId) {
        agentOnlineStatus.put(agentId, false);
        logger.warn("Agent 被手动标记为离线: {}", agentId);
    }

    /**
     * 手动将 Agent 标记为在线
     * 
     * @param agentId Agent ID
     */
    public void markAgentOnline(String agentId) {
        agentOnlineStatus.put(agentId, true);
        agentHeartbeats.put(agentId, System.currentTimeMillis());
        logger.info("Agent 被手动标记为在线: {}", agentId);
    }

    /**
     * 检查指定 Agent 是否在线
     * 
     * @param agentId Agent ID
     * @return 是否在线
     */
    public boolean isAgentOnline(String agentId) {
        return agentOnlineStatus.getOrDefault(agentId, false);
    }

    /**
     * 获取 Agent 的最后心跳时间
     * 
     * @param agentId Agent ID
     * @return 最后心跳时间戳（毫秒），如果从未有过心跳则返回 -1
     */
    public long getAgentLastHeartbeat(String agentId) {
        return agentHeartbeats.getOrDefault(agentId, -1L);
    }

    /**
     * 获取所有在线 Agent 列表
     * 
     * @return 在线 Agent ID 列表
     */
    public List<String> getOnlineAgents() {
        return agentOnlineStatus.entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 获取所有离线 Agent 列表
     * 
     * @return 离线 Agent ID 列表
     */
    public List<String> getOfflineAgents() {
        return agentOnlineStatus.entrySet().stream()
                .filter(e -> !e.getValue())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 注册 Agent 离线事件监听器
     * 
     * @param listener 监听器实例
     */
    public void addAgentOfflineListener(AgentOfflineListener listener) {
        if (listener != null) {
            agentOfflineListeners.add(listener);
        }
    }

    /**
     * 移除 Agent 离线事件监听器
     * 
     * @param listener 监听器实例
     */
    public void removeAgentOfflineListener(AgentOfflineListener listener) {
        agentOfflineListeners.remove(listener);
    }

    /**
     * 重新分配离线 Agent 的任务
     * 将离线 Agent 的所有未完成任务重新分配给在线的空闲 Agent
     * 修复 P1-8: 使用 IntelligentTaskAllocator 进行智能分配，考虑负载和能力匹配
     * 
     * @param offlineAgentId 离线 Agent ID
     * @return 重新分配的任务数量
     */
    public int reassignTasksOfOfflineAgent(String offlineAgentId) {
        List<SubagentRun> pendingRuns = runs.values().stream()
                .filter(run -> run.getAgentName().equals(offlineAgentId))
                .filter(run -> run.getStatus() == SubagentRun.RunStatus.PENDING
                        || run.getStatus() == SubagentRun.RunStatus.RUNNING)
                .collect(Collectors.toList());

        if (pendingRuns.isEmpty()) {
            logger.debug("离线 Agent {} 没有未完成的任务需要重新分配", offlineAgentId);
            return 0;
        }

        List<String> onlineAgents = getOnlineAgents();
        if (onlineAgents.isEmpty()) {
            logger.warn("没有在线 Agent 可分配任务，{} 个任务将保持等待状态", pendingRuns.size());
            return 0;
        }

        int reassigned = 0;
        for (SubagentRun run : pendingRuns) {
            try {
                // 修复 P1-8: 使用 IntelligentTaskAllocator 智能选择最合适的 Agent
                // 构建任务需求
                IntelligentTaskAllocator.TaskRequirements requirements = 
                    new IntelligentTaskAllocator.TaskRequirements(
                        run.getMetadata("taskType") != null ? 
                            run.getMetadata("taskType").toString() : "GENERAL",
                        1 // 默认普通优先级
                    );

                // 构建可用 Agent 列表（从在线 Agent 中）
                // 使用简单的 Agent 实现类用于分配器
                List<com.weiransoft.woagent.core.agent.Agent> availableAgents = 
                    onlineAgents.stream()
                        .map(agentId -> new SimpleAgent(agentId, agentId))
                        .collect(Collectors.toList());

                // 使用智能分配器选择最合适的 Agent
                var bestAgentOpt = intelligentTaskAllocator.assignTask(requirements, availableAgents);
                
                String targetAgentId;
                if (bestAgentOpt.isPresent()) {
                    targetAgentId = bestAgentOpt.get().getAgentId();
                    // 更新目标 Agent 的负载
                    intelligentTaskAllocator.updateWorkload(targetAgentId, 1);
                    logger.debug("智能分配器选择 Agent: {} (任务: {})", targetAgentId, run.getTask());
                } else {
                    // 如果智能分配器失败，回退到简单轮询
                    int agentIndex = reassigned % onlineAgents.size();
                    targetAgentId = onlineAgents.get(agentIndex);
                    logger.warn("智能分配器失败，回退到轮询分配: {}", targetAgentId);
                }

                // 取消原运行并创建新的分配
                run.cancel();
                runs.remove(run.getRunId());

                // 创建新运行分配给目标 Agent
                SubagentRun newRun = SubagentRun.create(targetAgentId,
                        "[重新分配] " + run.getTask(), run.getParentId());
                newRun.setMetadata("reassignedFrom", offlineAgentId);
                newRun.setMetadata("originalRunId", run.getRunId());
                newRun.setMetadata("reassignReason", "原Agent离线，自动重新分配");
                newRun.setMetadata("assignedBy", "intelligent_allocator");
                runs.put(newRun.getRunId(), newRun);
                reassigned++;
                logger.info("任务已智能重新分配: 原Agent={}, 新Agent={}, 任务={}",
                        offlineAgentId, targetAgentId, run.getTask());
            } catch (Exception e) {
                logger.error("重新分配任务失败: runId={}, error={}", run.getRunId(), e.getMessage());
            }
        }

        logger.info("离线 Agent {} 的任务重新分配完成: 共 {} 个任务", offlineAgentId, reassigned);
        return reassigned;
    }

    /**
     * 简单的 Agent 实现类，用于任务分配器
     * 仅包含 ID 和名称，用于 IntelligentTaskAllocator 的分配逻辑
     */
    private static class SimpleAgent implements com.weiransoft.woagent.core.agent.Agent {
        private final String agentId;
        private final String agentName;

        public SimpleAgent(String agentId, String agentName) {
            this.agentId = agentId;
            this.agentName = agentName;
        }

        @Override
        public String getAgentId() {
            return agentId;
        }

        @Override
        public String getAgentName() {
            return agentName;
        }

        @Override
        public String getAgentType() {
            return "SIMPLE";
        }

        @Override
        public reactor.core.publisher.Mono<Boolean> initialize(Map<String, Object> config) {
            return reactor.core.publisher.Mono.just(true);
        }

        @Override
        public reactor.core.publisher.Mono<Boolean> start() {
            return reactor.core.publisher.Mono.just(true);
        }

        @Override
        public reactor.core.publisher.Mono<Boolean> stop() {
            return reactor.core.publisher.Mono.just(true);
        }

        @Override
        public reactor.core.publisher.Mono<com.weiransoft.woagent.core.agent.AgentResponse> execute(
                com.weiransoft.woagent.core.agent.AgentTask task, Map<String, Object> config) {
            return reactor.core.publisher.Mono.empty();
        }

        @Override
        public reactor.core.publisher.Mono<com.weiransoft.woagent.core.agent.AgentStatus> getStatus() {
            return reactor.core.publisher.Mono.empty();
        }

        @Override
        public reactor.core.publisher.Mono<Boolean> updateConfig(Map<String, Object> config) {
            return reactor.core.publisher.Mono.just(true);
        }

        @Override
        public reactor.core.publisher.Mono<Map<String, Object>> getConfig() {
            return reactor.core.publisher.Mono.just(java.util.Collections.emptyMap());
        }
    }

    /**
     * Agent 离线事件监听器接口
     */
    public interface AgentOfflineListener {

        /**
         * Agent 离线时调用
         * 
         * @param agentId 离线的 Agent ID
         */
        void onAgentOffline(String agentId);

        /**
         * Agent 重新上线时调用
         * 
         * @param agentId 上线的 Agent ID
         */
        void onAgentOnline(String agentId);
    }

    /**
     * Swarm 健康检查器
     * 定期检查所有 Agent 的健康状态，自动检测离线 Agent 并执行故障恢复
     * 
     * 功能：
     * 1. 定期检查 Agent 心跳超时
     * 2. 自动标记超时的 Agent 为离线
     * 3. 自动重新分配离线 Agent 的任务
     * 4. 记录健康检查日志
     */
    public class SwarmHealthChecker {

        /**
         * 定时任务执行器
         */
        private ScheduledExecutorService scheduler;

        /**
         * 定时任务句柄，用于取消任务
         */
        private ScheduledFuture<?> scheduledFuture;

        /**
         * 健康检查是否正在运行
         */
        private volatile boolean running = false;

        /**
         * 累计健康检查次数
         */
        private long checkCount = 0;

        /**
         * 累计检测到的离线 Agent 数量
         */
        private long offlineDetectedCount = 0;

        /**
         * 累计重新分配的任务数量
         */
        private long tasksReassignedCount = 0;

        /**
         * 启动健康检查
         * 使用 ScheduledExecutorService 按配置的间隔执行检查
         */
        public synchronized void start() {
            if (running) {
                logger.warn("健康检查器已在运行中，忽略重复启动");
                return;
            }

            scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "swarm-health-checker");
                thread.setDaemon(true);
                return thread;
            });

            scheduledFuture = scheduler.scheduleAtFixedRate(
                    this::performHealthCheck,
                    healthCheckIntervalSeconds,
                    healthCheckIntervalSeconds,
                    TimeUnit.SECONDS
            );

            running = true;
            logger.info("Swarm 健康检查器已启动: 间隔={}秒, 心跳超时={}秒",
                    healthCheckIntervalSeconds, heartbeatTimeoutSeconds);
        }

        /**
         * 停止健康检查
         */
        public synchronized void stop() {
            if (!running) {
                return;
            }

            if (scheduledFuture != null && !scheduledFuture.isCancelled()) {
                scheduledFuture.cancel(false);
            }
            if (scheduler != null && !scheduler.isShutdown()) {
                scheduler.shutdown();
                try {
                    if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                        scheduler.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    scheduler.shutdownNow();
                    Thread.currentThread().interrupt();
                }
            }

            running = false;
            logger.info("Swarm 健康检查器已停止: 总检查次数={}, 检测离线次数={}, 重新分配任务数={}",
                    checkCount, offlineDetectedCount, tasksReassignedCount);
        }

        /**
         * 执行一次健康检查
         * 检查所有有记录的 Agent 心跳，标记超时 Agent 为离线并重新分配任务
         */
        private void performHealthCheck() {
            try {
                checkCount++;
                long now = System.currentTimeMillis();
                long heartbeatTimeoutMs = heartbeatTimeoutSeconds * 1000L;

                logger.debug("执行健康检查 #{}, 当前时间={}, 心跳超时阈值={}ms", checkCount, now, heartbeatTimeoutMs);

                /* 检查所有有记录的 Agent */
                for (Map.Entry<String, Long> entry : agentHeartbeats.entrySet()) {
                    String agentId = entry.getKey();
                    long lastHeartbeat = entry.getValue();
                    long elapsed = now - lastHeartbeat;
                    boolean isOnline = agentOnlineStatus.getOrDefault(agentId, true);

                    /* 判断心跳是否超时 */
                    if (elapsed > heartbeatTimeoutMs && isOnline) {
                        /* 标记为离线 */
                        agentOnlineStatus.put(agentId, false);
                        offlineDetectedCount++;
                        logger.warn("健康检查: Agent {} 心跳超时 (距今 {}ms, 阈值 {}ms), 已标记为离线",
                                agentId, elapsed, heartbeatTimeoutMs);

                        /* 通知离线监听器 */
                        for (AgentOfflineListener listener : agentOfflineListeners) {
                            try {
                                listener.onAgentOffline(agentId);
                            } catch (Exception e) {
                                logger.warn("Agent 离线通知监听器执行异常: {}", e.getMessage());
                            }
                        }

                        /* 自动重新分配该 Agent 的任务 */
                        int reassigned = reassignTasksOfOfflineAgent(agentId);
                        if (reassigned > 0) {
                            tasksReassignedCount += reassigned;
                            logger.info("健康检查: 已自动重新分配 Agent {} 的 {} 个任务", agentId, reassigned);
                        }
                    }
                }

                /* 记录整体健康状态 */
                long onlineCount = agentOnlineStatus.values().stream().filter(Boolean::booleanValue).count();
                long totalCount = agentOnlineStatus.size();
                logger.info("健康检查 #{} 完成: 在线={}/{}, 心跳记录={}, 运行中任务={}",
                        checkCount, onlineCount, totalCount, agentHeartbeats.size(), getRunningCount());

            } catch (Exception e) {
                logger.error("健康检查执行异常: {}", e.getMessage(), e);
            }
        }

        /**
         * 立即执行一次健康检查
         */
        public void checkNow() {
            performHealthCheck();
        }

        /**
         * 获取健康检查是否正在运行
         * 
         * @return 是否运行中
         */
        public boolean isRunning() {
            return running;
        }

        /**
         * 获取累计检查次数
         * 
         * @return 检查次数
         */
        public long getCheckCount() {
            return checkCount;
        }

        /**
         * 获取累计检测到的离线次数
         * 
         * @return 离线次数
         */
        public long getOfflineDetectedCount() {
            return offlineDetectedCount;
        }

        /**
         * 获取累计重新分配任务数
         * 
         * @return 任务数量
         */
        public long getTasksReassignedCount() {
            return tasksReassignedCount;
        }

        /**
         * 获取健康检查配置
         * 
         * @return 配置信息字符串
         */
        public String getConfig() {
            return String.format("HealthCheckConfig{interval=%ds, heartbeatTimeout=%ds, enabled=%s}",
                    healthCheckIntervalSeconds, heartbeatTimeoutSeconds, healthCheckEnabled);
        }
    }
}
