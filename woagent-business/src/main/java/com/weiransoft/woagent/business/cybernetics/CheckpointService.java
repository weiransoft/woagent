package com.weiransoft.woagent.business.cybernetics;

import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.handoff.HandoffManager;
import com.weiransoft.woagent.business.longtask.handoff.HandoffManager.HandoffDocument;
import com.weiransoft.woagent.business.longtask.manager.CheckpointManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * 检查点服务
 *
 * v5.0 关键设计：复用现有 CheckpointManager 和 HandoffManager，
 * 不重复建设，仅做薄封装和扩展。
 *
 * 扩展点：
 * 1. 步骤级心跳上报（自适应间隔）- 根据任务复杂度动态调整心跳间隔
 * 2. Agent交接文档创建（委托HandoffManager）- 扩展交接文档字段
 * 3. 性能画像案例记录（委托MemoryManager）- 记录执行案例用于策略学习
 *
 * 设计原则：
 * - 委托模式：核心操作委托给 CheckpointManager/HandoffManager
 * - 扩展不修改：在委托基础上增加 cybernetics 特有逻辑
 * - 响应式友好：所有方法返回同步结果，由上层 FeedbackControlService 包装为 Mono
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
@Service
public class CheckpointService {

    private static final Logger logger = LoggerFactory.getLogger(CheckpointService.class);

    /**
     * 心跳记录最大数量
     * 超过此限制时清理最旧的记录，防止内存泄漏
     */
    private static final int MAX_HEARTBEAT_RECORDS = 10000;

    /**
     * 心跳过期阈值（秒）
     * 超过5分钟未更新的心跳记录视为过期，将被清理
     */
    private static final long HEARTBEAT_EXPIRY_SECONDS = 300;

    /** 检查点管理器（委托目标） */
    private final CheckpointManager checkpointManager;

    /** 交接班管理器（委托目标） */
    private final HandoffManager handoffManager;

    /** 工程控制论配置 */
    private final CyberneticsConfig cyberneticsConfig;

    /**
     * 执行案例存储（内存中）
     *
     * 使用 ConcurrentLinkedDeque 保证线程安全，
     * 新案例添加到尾部，旧案例从头部移除
     */
    private final ConcurrentLinkedDeque<ExecutionCase> caseLibrary = new ConcurrentLinkedDeque<>();

    /**
     * 按任务类型索引的案例映射
     *
     * key: taskType, value: 该类型的案例列表
     * 用于加速按任务类型检索相似案例
     */
    private final ConcurrentHashMap<String, List<ExecutionCase>> caseIndexByType = new ConcurrentHashMap<>();

    /**
     * 心跳记录存储
     *
     * key: "taskId:stepId", value: 上次心跳时间
     * 用于判断是否需要上报心跳
     */
    private final ConcurrentHashMap<String, Instant> heartbeatRecords = new ConcurrentHashMap<>();

    /**
     * 构造函数
     *
     * @param checkpointManager 检查点管理器（可选，可能未初始化）
     * @param handoffManager 交接班管理器（可选，可能未初始化）
     * @param cyberneticsConfig 工程控制论配置
     */
    public CheckpointService(
            @Autowired(required = false) CheckpointManager checkpointManager,
            @Autowired(required = false) HandoffManager handoffManager,
            CyberneticsConfig cyberneticsConfig) {
        this.checkpointManager = checkpointManager;
        this.handoffManager = handoffManager;
        this.cyberneticsConfig = cyberneticsConfig;
        logger.info("CheckpointService 初始化完成，心跳基础间隔: {}秒", cyberneticsConfig.getHeartbeatBaseIntervalSeconds());
    }

    /**
     * 保存检查点
     *
     * 委托 CheckpointManager.createCheckpoint() 创建检查点，
     * 同时记录步骤级心跳。
     *
     * @param taskId 任务ID
     * @param stepId 步骤ID
     * @param contextSnapshot 上下文快照
     * @param variables 变量状态
     * @return 创建的检查点实体，如果 CheckpointManager 不可用返回 null
     */
    public Checkpoint saveCheckpoint(String taskId, String stepId,
                                     Map<String, Object> contextSnapshot,
                                     Map<String, Object> variables) {
        if (checkpointManager == null) {
            logger.warn("CheckpointManager 不可用，无法保存检查点: taskId={}, stepId={}", taskId, stepId);
            return null;
        }

        try {
            Checkpoint checkpoint = checkpointManager.createCheckpoint(
                    taskId,
                    stepId,
                    "cybernetics_step",
                    "cybernetics_agent",
                    List.of(),
                    List.of(),
                    contextSnapshot != null ? contextSnapshot : new HashMap<>(),
                    variables != null ? variables : new HashMap<>(),
                    new HashMap<>(),
                    "Cybernetics检查点自动保存"
            );

            // 记录步骤级心跳
            reportStepHeartbeat(taskId, stepId, 5);

            logger.info("检查点保存成功: taskId={}, stepId={}, checkpointId={}",
                    taskId, stepId, checkpoint.getCheckpointId());
            return checkpoint;
        } catch (Exception e) {
            logger.error("检查点保存失败: taskId={}, stepId={}, error={}", taskId, stepId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 恢复检查点
     *
     * 委托 CheckpointManager.restoreFromCheckpoint() 恢复检查点，
     * 增加恢复前的安全检查。
     *
     * @param checkpointId 检查点ID
     * @return 恢复的检查点实体，如果不可用返回 null
     */
    public Checkpoint restoreCheckpoint(String checkpointId) {
        if (checkpointManager == null) {
            logger.warn("CheckpointManager 不可用，无法恢复检查点: {}", checkpointId);
            return null;
        }

        try {
            // 先检查是否可以恢复
            if (!checkpointManager.canRestore(checkpointId)) {
                logger.warn("检查点不可恢复: {}", checkpointId);
                return null;
            }

            Checkpoint checkpoint = checkpointManager.restoreFromCheckpoint(checkpointId);
            logger.info("检查点恢复成功: checkpointId={}", checkpointId);
            return checkpoint;
        } catch (Exception e) {
            logger.error("检查点恢复失败: checkpointId={}, error={}", checkpointId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 创建交接文档
     *
     * 委托 HandoffManager.createHandoff() 创建交接文档，
     * 扩展字段：添加 cybernetics 上下文信息（策略名称、评估结果等）。
     *
     * @param taskId 任务ID
     * @param fromAgent 交出任务的Agent
     * @param toAgent 接收任务的Agent
     * @param completedWork 已完成工作列表
     * @param currentState 当前状态
     * @param nextSteps 下一步骤列表
     * @param pendingIssues 待处理问题列表
     * @param contextForNext 传递给下一个Agent的上下文
     * @return 创建的交接文档，如果 HandoffManager 不可用返回 null
     */
    public HandoffDocument createHandoffDocument(String taskId, String fromAgent, String toAgent,
                                                  List<String> completedWork,
                                                  Map<String, Object> currentState,
                                                  List<String> nextSteps,
                                                  List<String> pendingIssues,
                                                  Map<String, Object> contextForNext) {
        if (handoffManager == null) {
            logger.warn("HandoffManager 不可用，无法创建交接文档: taskId={}", taskId);
            return null;
        }

        try {
            // 委托 HandoffManager 创建交接文档
            HandoffDocument doc = handoffManager.createHandoff(
                    taskId,
                    fromAgent,
                    toAgent,
                    HandoffManager.HandoffReason.OTHER,
                    completedWork,
                    currentState,
                    nextSteps,
                    pendingIssues,
                    List.of()
            );

            // 扩展字段：将 cybernetics 上下文信息注入到 contextForNext
            if (contextForNext != null && !contextForNext.isEmpty()) {
                Map<String, Object> enrichedContext = new HashMap<>(doc.getContextForNext());
                enrichedContext.putAll(contextForNext);

                // 添加 cybernetics 元数据
                enrichedContext.put("cyberneticsEnabled", true);
                enrichedContext.put("handoffCreatedAt", Instant.now().toString());

                doc.setContextForNext(enrichedContext);
            }

            logger.info("交接文档创建成功: taskId={}, from={}, to={}, handoffId={}",
                    taskId, fromAgent, toAgent, doc.getHandoffId());
            return doc;
        } catch (Exception e) {
            logger.error("交接文档创建失败: taskId={}, error={}", taskId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 步骤级心跳上报
     *
     * 根据任务复杂度自适应调整心跳间隔：
     * - 复杂度 ≤ 3：60秒间隔（简单任务，低频上报）
     * - 复杂度 4-7：120秒间隔（中等任务，中频上报）
     * - 复杂度 > 7：300秒间隔（复杂任务，低频上报避免干扰）
     *
     * 心跳机制用于监控步骤执行状态，检测超时或卡死。
     *
     * @param taskId 任务ID
     * @param stepId 步骤ID
     * @param complexity 任务复杂度（1-10）
     * @return 是否成功上报心跳（间隔未到时返回 false）
     */
    public boolean reportStepHeartbeat(String taskId, String stepId, int complexity) {
        String heartbeatKey = taskId + ":" + stepId;
        Instant now = Instant.now();

        // 以10%概率触发过期心跳清理，避免频繁清理影响性能
        if (Math.random() < 0.1) {
            cleanExpiredHeartbeats(now);
        }

        // 获取自适应心跳间隔
        int intervalSeconds = getAdaptiveHeartbeatIntervalSeconds(complexity);
        Instant lastHeartbeat = heartbeatRecords.get(heartbeatKey);

        // 判断是否需要上报（距离上次心跳超过间隔时间）
        if (lastHeartbeat != null) {
            long elapsedSeconds = Duration.between(lastHeartbeat, now).getSeconds();
            if (elapsedSeconds < intervalSeconds) {
                logger.debug("心跳间隔未到，跳过上报: taskId={}, stepId={}, elapsed={}s, interval={}s",
                        taskId, stepId, elapsedSeconds, intervalSeconds);
                return false;
            }
        }

        // 记录心跳
        heartbeatRecords.put(heartbeatKey, now);
        logger.debug("步骤心跳上报: taskId={}, stepId={}, complexity={}, interval={}s",
                taskId, stepId, complexity, intervalSeconds);
        return true;
    }

    /**
     * 清理过期的心跳记录
     *
     * 清理策略：
     * 1. 清理超过5分钟未更新的心跳记录（任务可能已完成或超时）
     * 2. 当记录总数超过 MAX_HEARTBEAT_RECORDS 时，清理最旧的记录
     *
     * @param now 当前时间，用于判断过期
     */
    private void cleanExpiredHeartbeats(Instant now) {
        int sizeBefore = heartbeatRecords.size();
        if (sizeBefore == 0) {
            return;
        }

        // 第一步：清理超过5分钟未更新的过期记录
        heartbeatRecords.entrySet().removeIf(entry -> {
            long elapsedSeconds = Duration.between(entry.getValue(), now).getSeconds();
            return elapsedSeconds > HEARTBEAT_EXPIRY_SECONDS;
        });

        // 第二步：如果记录数仍超过上限，按时间排序后移除最旧的记录
        if (heartbeatRecords.size() > MAX_HEARTBEAT_RECORDS) {
            // 按时间升序排序，找到需要保留的截止时间点
            Instant cutoffTime = heartbeatRecords.values().stream()
                    .sorted()
                    .skip(Math.max(0, heartbeatRecords.size() - MAX_HEARTBEAT_RECORDS))
                    .findFirst()
                    .orElse(now);

            heartbeatRecords.entrySet().removeIf(entry ->
                    entry.getValue().isBefore(cutoffTime));

            logger.info("心跳记录超过上限({})，已清理最旧记录，当前数量: {}",
                    MAX_HEARTBEAT_RECORDS, heartbeatRecords.size());
        }

        int removed = sizeBefore - heartbeatRecords.size();
        if (removed > 0) {
            logger.debug("心跳记录清理完成: 清理={}, 剩余={}", removed, heartbeatRecords.size());
        }
    }

    /**
     * 获取自适应心跳间隔（秒）
     *
     * 根据任务复杂度动态调整心跳上报频率：
     * - 复杂度 ≤ 3：基础间隔（60秒）
     * - 复杂度 4-7：2倍基础间隔（120秒）
     * - 复杂度 > 7：5倍基础间隔（300秒）
     *
     * @param complexity 任务复杂度（1-10）
     * @return 心跳间隔秒数
     */
    public int getAdaptiveHeartbeatIntervalSeconds(int complexity) {
        int baseInterval = cyberneticsConfig.getHeartbeatBaseIntervalSeconds();

        if (complexity <= 3) {
            return baseInterval;
        } else if (complexity <= 7) {
            return baseInterval * 2;
        } else {
            return baseInterval * 5;
        }
    }

    /**
     * 记录执行案例到性能画像
     *
     * 将执行案例添加到案例库，用于后续的策略学习和案例检索。
     * 案例库大小受 cyberneticsConfig.maxCaseLibrarySize 限制，
     * 超出限制时移除最旧的案例。
     *
     * @param executionCase 执行案例
     */
    public void recordExecutionCase(ExecutionCase executionCase) {
        if (executionCase == null) {
            return;
        }

        // 添加到案例库
        caseLibrary.addLast(executionCase);

        // 维护按类型索引
        caseIndexByType.computeIfAbsent(executionCase.getTaskType(), k -> Collections.synchronizedList(new ArrayList<>()))
                .add(executionCase);

        // 限制案例库大小
        int maxSize = cyberneticsConfig.getMaxCaseLibrarySize();
        while (caseLibrary.size() > maxSize) {
            ExecutionCase removed = caseLibrary.pollFirst();
            if (removed != null) {
                List<ExecutionCase> typeCases = caseIndexByType.get(removed.getTaskType());
                if (typeCases != null) {
                    typeCases.remove(removed);
                }
            }
        }

        logger.debug("执行案例已记录: caseId={}, type={}, complexity={}, success={}",
                executionCase.getCaseId(), executionCase.getTaskType(),
                executionCase.getComplexity(), executionCase.isSuccess());
    }

    /**
     * 检索相似案例
     *
     * 从案例库中检索与指定任务类型和复杂度相似的历史案例。
     * 相似条件：任务类型相同且复杂度差异不超过2。
     * 结果按时间倒序排列，最多返回 limit 条。
     *
     * 冷启动处理：当案例库为空时，返回空列表，
     * 由 FeedbackControlService 负责使用种子数据或默认策略。
     *
     * @param taskType 任务类型
     * @param complexity 任务复杂度
     * @param limit 返回数量限制
     * @return 相似案例列表
     */
    public List<ExecutionCase> retrieveSimilarCases(String taskType, int complexity, int limit) {
        List<ExecutionCase> typeCases = caseIndexByType.get(taskType);
        if (typeCases == null || typeCases.isEmpty()) {
            logger.debug("案例库中无类型为 {} 的案例", taskType);
            return new ArrayList<>();
        }

        // 过滤相似案例（复杂度差异 <= 2）
        List<ExecutionCase> similarCases = typeCases.stream()
                .filter(c -> Math.abs(c.getComplexity() - complexity) <= 2)
                .sorted((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()))
                .limit(limit)
                .toList();

        logger.debug("检索到 {} 条相似案例: type={}, complexity={}", similarCases.size(), taskType, complexity);
        return similarCases;
    }

    /**
     * 获取案例库统计信息
     *
     * @return 统计信息映射
     */
    public Map<String, Object> getCaseLibraryStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalCases", caseLibrary.size());
        stats.put("indexedTypes", caseIndexByType.keySet());
        stats.put("maxSize", cyberneticsConfig.getMaxCaseLibrarySize());

        long successCount = caseLibrary.stream().filter(ExecutionCase::isSuccess).count();
        stats.put("successCount", successCount);
        stats.put("failureCount", caseLibrary.size() - successCount);

        if (!caseLibrary.isEmpty()) {
            double successRate = (double) successCount / caseLibrary.size() * 100;
            stats.put("successRate", String.format("%.1f%%", successRate));
        }

        return stats;
    }
}
