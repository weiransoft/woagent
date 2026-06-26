package com.weiransoft.woagent.business.longtask.handoff;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.longtask.entity.Checkpoint;
import com.weiransoft.woagent.business.longtask.manager.CheckpointManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 交接班管理器
 *
 * 核心功能：
 * 1. 生成标准化交接文档
 * 2. 管理上下文传递
 * 3. 记录协作历史
 * 4. 支持多Agent协作
 *
 * @author 架构评审改进
 * @version 1.0.0
 * @since 2026-03-30
 */
@Component
public class HandoffManager {

    private static final Logger logger = LoggerFactory.getLogger(HandoffManager.class);

    /** 检查点管理器 */
    private final CheckpointManager checkpointManager;

    /** JSON处理对象 */
    private final ObjectMapper objectMapper;

    /**
     * 交接文档存储 - 使用 LRU 策略防止无界增长
     * 修复 P0-2: 原 HashMap 无清理机制会导致内存泄漏，改用 LinkedHashMap 实现 LRU 清理
     * 最大存储数量默认 1000，超过后自动移除最久未访问的记录
     */
    private final Map<String, HandoffDocument> handoffStore;

    /**
     * 最大交接文档存储数量，超过后自动清理最久未访问的记录
     */
    private static final int MAX_HANDOFF_STORE_SIZE = 1000;

    /**
     * 交接文档
     */
    public static class HandoffDocument {
        /** 交接文档唯一标识 */
        private String handoffId;

        /** 关联的任务ID */
        private String taskId;

        /** 交出任务的Agent */
        private String fromAgent;

        /** 接收任务的Agent */
        private String toAgent;

        /** 已完成的工作列表 */
        private List<String> completedWork;

        /** 当前状态 */
        private Map<String, Object> currentState;

        /** 下一步骤列表 */
        private List<String> nextSteps;

        /** 待处理问题列表 */
        private List<String> pendingIssues;

        /** 重要注意事项 */
        private List<String> importantNotes;

        /** 传递给下一个Agent的上下文 */
        private Map<String, Object> contextForNext;

        /** 积累的知识 */
        private Map<String, Object> accumulatedKnowledge;

        /** 创建时间 */
        private Instant createdAt;

        /** 交接原因 */
        private String handoffReason;

        /** 交接信心度 (0-1) */
        private double confidence;

        public HandoffDocument() {
            this.completedWork = new ArrayList<>();
            this.nextSteps = new ArrayList<>();
            this.pendingIssues = new ArrayList<>();
            this.importantNotes = new ArrayList<>();
            this.currentState = new HashMap<>();
            this.contextForNext = new HashMap<>();
            this.accumulatedKnowledge = new HashMap<>();
            this.createdAt = Instant.now();
            this.confidence = 1.0;
        }

        public HandoffDocument(String handoffId, String taskId, String fromAgent, String toAgent) {
            this();
            this.handoffId = handoffId;
            this.taskId = taskId;
            this.fromAgent = fromAgent;
            this.toAgent = toAgent;
        }

        public String getHandoffId() {
            return handoffId;
        }

        public void setHandoffId(String handoffId) {
            this.handoffId = handoffId;
        }

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public String getFromAgent() {
            return fromAgent;
        }

        public void setFromAgent(String fromAgent) {
            this.fromAgent = fromAgent;
        }

        public String getToAgent() {
            return toAgent;
        }

        public void setToAgent(String toAgent) {
            this.toAgent = toAgent;
        }

        public List<String> getCompletedWork() {
            return completedWork;
        }

        public void setCompletedWork(List<String> completedWork) {
            this.completedWork = completedWork;
        }

        public Map<String, Object> getCurrentState() {
            return currentState;
        }

        public void setCurrentState(Map<String, Object> currentState) {
            this.currentState = currentState;
        }

        public List<String> getNextSteps() {
            return nextSteps;
        }

        public void setNextSteps(List<String> nextSteps) {
            this.nextSteps = nextSteps;
        }

        public List<String> getPendingIssues() {
            return pendingIssues;
        }

        public void setPendingIssues(List<String> pendingIssues) {
            this.pendingIssues = pendingIssues;
        }

        public List<String> getImportantNotes() {
            return importantNotes;
        }

        public void setImportantNotes(List<String> importantNotes) {
            this.importantNotes = importantNotes;
        }

        public Map<String, Object> getContextForNext() {
            return contextForNext;
        }

        public void setContextForNext(Map<String, Object> contextForNext) {
            this.contextForNext = contextForNext;
        }

        public Map<String, Object> getAccumulatedKnowledge() {
            return accumulatedKnowledge;
        }

        public void setAccumulatedKnowledge(Map<String, Object> accumulatedKnowledge) {
            this.accumulatedKnowledge = accumulatedKnowledge;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }

        public String getHandoffReason() {
            return handoffReason;
        }

        public void setHandoffReason(String handoffReason) {
            this.handoffReason = handoffReason;
        }

        public double getConfidence() {
            return confidence;
        }

        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }

        /**
         * 生成交接文档摘要
         */
        public String toSummary() {
            return String.format("Handoff[id=%s, task=%s, from=%s, to=%s, reason=%s]",
                    handoffId, taskId, fromAgent, toAgent, handoffReason);
        }

        /**
         * 导出为可读格式
         */
        public String toReadableFormat() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== 交接文档 ===\n");
            sb.append(String.format("ID: %s\n", handoffId));
            sb.append(String.format("任务: %s\n", taskId));
            sb.append(String.format("交接: %s → %s\n", fromAgent, toAgent));
            sb.append(String.format("原因: %s\n", handoffReason));
            sb.append(String.format("信心度: %.0f%%\n", confidence * 100));
            sb.append(String.format("时间: %s\n", createdAt));

            sb.append("\n已完成工作:\n");
            for (String work : completedWork) {
                sb.append(String.format("  - %s\n", work));
            }

            sb.append("\n当前状态:\n");
            for (Map.Entry<String, Object> entry : currentState.entrySet()) {
                sb.append(String.format("  - %s: %s\n", entry.getKey(), entry.getValue()));
            }

            sb.append("\n下一步骤:\n");
            for (String step : nextSteps) {
                sb.append(String.format("  - %s\n", step));
            }

            if (!pendingIssues.isEmpty()) {
                sb.append("\n待处理问题:\n");
                for (String issue : pendingIssues) {
                    sb.append(String.format("  - ⚠️ %s\n", issue));
                }
            }

            if (!importantNotes.isEmpty()) {
                sb.append("\n重要注意事项:\n");
                for (String note : importantNotes) {
                    sb.append(String.format("  - %s\n", note));
                }
            }

            return sb.toString();
        }
    }

    /**
     * 交接原因枚举
     */
    public enum HandoffReason {
        TASK_COMPLETED("任务完成"),
        SHIFT_END("交班结束"),
        AGENT_UNAVAILABLE("Agent不可用"),
        SKILL_REQUIRED("需要特定技能"),
        LOAD_BALANCE("负载均衡"),
        USER_REQUEST("用户请求"),
        ERROR_RECOVERY("错误恢复"),
        OTHER("其他");

        private final String description;

        HandoffReason(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 构造函数
     * 初始化 LRU 存储，当超过最大容量时自动移除最久未访问的记录
     */
    public HandoffManager(
            @Autowired(required = false) CheckpointManager checkpointManager,
            ObjectMapper objectMapper) {
        this.checkpointManager = checkpointManager;
        this.objectMapper = objectMapper;
        // 使用 LinkedHashMap 实现 LRU 缓存策略
        // accessOrder=true 表示按访问顺序排序，最近访问的放最后
        // 当 size > MAX_HANDOFF_STORE_SIZE 时，移除最久未访问的元素（即第一个元素）
        this.handoffStore = new LinkedHashMap<String, HandoffDocument>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, HandoffDocument> eldest) {
                boolean shouldRemove = size() > MAX_HANDOFF_STORE_SIZE;
                if (shouldRemove) {
                    logger.info("LRU 清理交接文档: handoffId={}, 当前大小={}", 
                            eldest.getKey(), size());
                }
                return shouldRemove;
            }
        };
    }

    /**
     * 创建交接文档
     *
     * @param taskId 任务ID
     * @param fromAgent 交出任务的Agent
     * @param toAgent 接收任务的Agent
     * @param reason 交接原因
     * @param completedWork 已完成工作
     * @param currentState 当前状态
     * @param nextSteps 下一步骤
     * @param pendingIssues 待处理问题
     * @param notes 重要注意事项
     * @return 交接文档
     */
    @Transactional
    public HandoffDocument createHandoff(
            String taskId,
            String fromAgent,
            String toAgent,
            HandoffReason reason,
            List<String> completedWork,
            Map<String, Object> currentState,
            List<String> nextSteps,
            List<String> pendingIssues,
            List<String> notes) {

        String handoffId = generateHandoffId();

        HandoffDocument doc = new HandoffDocument(handoffId, taskId, fromAgent, toAgent);
        doc.setHandoffReason(reason.getDescription());
        doc.setCompletedWork(completedWork != null ? new ArrayList<>(completedWork) : new ArrayList<>());
        doc.setCurrentState(currentState != null ? new HashMap<>(currentState) : new HashMap<>());
        doc.setNextSteps(nextSteps != null ? new ArrayList<>(nextSteps) : new ArrayList<>());
        doc.setPendingIssues(pendingIssues != null ? new ArrayList<>(pendingIssues) : new ArrayList<>());
        doc.setImportantNotes(notes != null ? new ArrayList<>(notes) : new ArrayList<>());

        // 保存交接文档
        handoffStore.put(handoffId, doc);

        // 在交接时创建检查点
        if (checkpointManager != null) {
            try {
                checkpointManager.createCheckpoint(
                        taskId,
                        null,
                        "交接班",
                        fromAgent,
                        completedWork,
                        nextSteps,
                        currentState,
                        new HashMap<>(),
                        new HashMap<>(),
                        "交接班保存: " + reason.getDescription()
                );
            } catch (Exception e) {
                logger.warn("交接时保存检查点失败: {}", e.getMessage());
            }
        }

        logger.info("创建交接文档: {}", doc.toSummary());
        return doc;
    }

    /**
     * 获取交接文档
     *
     * @param handoffId 交接文档ID
     * @return 交接文档
     */
    public HandoffDocument getHandoff(String handoffId) {
        return handoffStore.get(handoffId);
    }

    /**
     * 获取任务的所有交接文档
     *
     * @param taskId 任务ID
     * @return 交接文档列表
     */
    public List<HandoffDocument> getHandoffsByTaskId(String taskId) {
        return handoffStore.values().stream()
                .filter(doc -> taskId.equals(doc.getTaskId()))
                .sorted((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()))
                .toList();
    }

    /**
     * 获取Agent的交接历史
     *
     * @param agentId Agent ID
     * @return 交接文档列表
     */
    public List<HandoffDocument> getHandoffHistory(String agentId) {
        return handoffStore.values().stream()
                .filter(doc -> agentId.equals(doc.getFromAgent()) || agentId.equals(doc.getToAgent()))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .toList();
    }

    /**
     * 添加已完成工作到交接文档
     *
     * @param handoffId 交接文档ID
     * @param completedWork 已完成工作
     */
    public void addCompletedWork(String handoffId, List<String> completedWork) {
        HandoffDocument doc = handoffStore.get(handoffId);
        if (doc != null && completedWork != null) {
            doc.getCompletedWork().addAll(completedWork);
        }
    }

    /**
     * 添加待处理问题到交接文档
     *
     * @param handoffId 交接文档ID
     * @param issues 待处理问题
     */
    public void addPendingIssues(String handoffId, List<String> issues) {
        HandoffDocument doc = handoffStore.get(handoffId);
        if (doc != null && issues != null) {
            doc.getPendingIssues().addAll(issues);
        }
    }

    /**
     * 添加重要注意事项到交接文档
     *
     * @param handoffId 交接文档ID
     * @param notes 注意事项
     */
    public void addImportantNotes(String handoffId, List<String> notes) {
        HandoffDocument doc = handoffStore.get(handoffId);
        if (doc != null && notes != null) {
            doc.getImportantNotes().addAll(notes);
        }
    }

    /**
     * 更新交接信心度
     *
     * @param handoffId 交接文档ID
     * @param confidence 信心度 (0-1)
     */
    public void updateConfidence(String handoffId, double confidence) {
        HandoffDocument doc = handoffStore.get(handoffId);
        if (doc != null) {
            doc.setConfidence(Math.max(0, Math.min(1, confidence)));
        }
    }

    /**
     * 向交接文档添加积累的知识
     *
     * @param handoffId 交接文档ID
     * @param knowledge 知识
     */
    public void addAccumulatedKnowledge(String handoffId, Map<String, Object> knowledge) {
        HandoffDocument doc = handoffStore.get(handoffId);
        if (doc != null && knowledge != null) {
            doc.getAccumulatedKnowledge().putAll(knowledge);
        }
    }

    /**
     * 生成交接文档ID
     */
    private String generateHandoffId() {
        return String.format("handoff-%s", UUID.randomUUID().toString().substring(0, 8));
    }

    /**
     * 从检查点恢复交接上下文
     *
     * @param checkpointId 检查点ID
     * @return 恢复的上下文
     */
    public Map<String, Object> recoverContextFromCheckpoint(String checkpointId) {
        if (checkpointManager == null) {
            return new HashMap<>();
        }

        var optionalCheckpoint = checkpointManager.loadCheckpoint(checkpointId);
        if (optionalCheckpoint.isEmpty()) {
            logger.warn("检查点不存在: {}", checkpointId);
            return new HashMap<>();
        }

        Checkpoint checkpoint = optionalCheckpoint.get();
        Map<String, Object> context = new HashMap<>();

        try {
            if (checkpoint.getContextSnapshotJson() != null && !checkpoint.getContextSnapshotJson().isEmpty()) {
                context = objectMapper.readValue(
                        checkpoint.getContextSnapshotJson(),
                        new TypeReference<Map<String, Object>>() {});
            }
        } catch (JsonProcessingException e) {
            logger.error("解析上下文快照失败", e);
        }

        context.put("checkpointId", checkpointId);
        context.put("stepId", checkpoint.getStepId());
        context.put("stepName", checkpoint.getStepName());
        context.put("agentId", checkpoint.getAgentId());
        context.put("progress", checkpoint.getProgressPercentage());

        return context;
    }

    /**
     * 验证交接文档完整性
     *
     * @param handoffId 交接文档ID
     * @return 是否完整
     */
    public boolean validateHandoff(String handoffId) {
        HandoffDocument doc = handoffStore.get(handoffId);
        if (doc == null) {
            return false;
        }

        // 基本验证
        if (doc.getTaskId() == null || doc.getTaskId().isEmpty()) {
            return false;
        }
        if (doc.getFromAgent() == null || doc.getFromAgent().isEmpty()) {
            return false;
        }
        if (doc.getToAgent() == null || doc.getToAgent().isEmpty()) {
            return false;
        }

        return true;
    }

    /**
     * 获取交接统计信息
     *
     * @param taskId 任务ID
     * @return 统计信息
     */
    public Map<String, Object> getHandoffStatistics(String taskId) {
        List<HandoffDocument> docs = getHandoffsByTaskId(taskId);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalHandoffs", docs.size());

        if (docs.isEmpty()) {
            stats.put("averageConfidence", 0.0);
            stats.put("totalPendingIssues", 0);
            return stats;
        }

        double avgConfidence = docs.stream()
                .mapToDouble(HandoffDocument::getConfidence)
                .average()
                .orElse(0.0);
        stats.put("averageConfidence", avgConfidence);

        int totalIssues = docs.stream()
                .mapToInt(doc -> doc.getPendingIssues().size())
                .sum();
        stats.put("totalPendingIssues", totalIssues);

        return stats;
    }
}
