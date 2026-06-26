package com.weiransoft.woagent.core.memory.update;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 知识动态更新管理器
 * 根据最新实践以及互联网相关业界动态更新知识库
 *
 * 根据记忆模块 PRD：
 * - 支持多种更新触发方式
 * - 支持更新验证
 * - 支持增量更新
 * - 支持版本管理
 */
@Component
public class KnowledgeUpdater {

    private static final Logger logger = LoggerFactory.getLogger(KnowledgeUpdater.class);

    /**
     * 更新类型
     */
    public enum UpdateType {
        /**
         * 定时更新
         */
        SCHEDULED("定时更新", "按计划时间更新"),

        /**
         * 事件触发更新
         */
        EVENT_DRIVEN("事件触发", "根据特定事件更新"),

        /**
         * 手动更新
         */
        MANUAL("手动更新", "用户手动触发更新"),

        /**
         * 智能更新
         */
        INTELLIGENT("智能更新", "根据内容分析自动更新");

        private final String displayName;
        private final String description;

        UpdateType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 更新状态
     */
    public enum UpdateStatus {
        /**
         * 待处理
         */
        PENDING("待处理", "等待处理"),

        /**
         * 进行中
         */
        IN_PROGRESS("进行中", "正在更新"),

        /**
         * 已完成
         */
        COMPLETED("已完成", "更新成功"),

        /**
         * 失败
         */
        FAILED("失败", "更新失败"),

        /**
         * 已取消
         */
        CANCELLED("已取消", "已取消更新");

        private final String displayName;
        private final String description;

        UpdateStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 更新任务
     */
    public static class UpdateTask implements Serializable {
        private final String taskId;
        private final String knowledgeId;
        private final UpdateType updateType;
        private final String newContent;
        private final String updateSource;
        private final String reason;
        private UpdateStatus status;
        private final Instant createdAt;
        private Instant startedAt;
        private Instant completedAt;
        private String errorMessage;
        private Map<String, Object> metadata;

        public UpdateTask(String knowledgeId, UpdateType updateType, String newContent,
                        String updateSource, String reason) {
            this.taskId = UUID.randomUUID().toString();
            this.knowledgeId = knowledgeId;
            this.updateType = updateType;
            this.newContent = newContent;
            this.updateSource = updateSource;
            this.reason = reason;
            this.status = UpdateStatus.PENDING;
            this.createdAt = Instant.now();
            this.metadata = new ConcurrentHashMap<>();
        }

        public String getTaskId() {
            return taskId;
        }

        public String getKnowledgeId() {
            return knowledgeId;
        }

        public UpdateType getUpdateType() {
            return updateType;
        }

        public String getNewContent() {
            return newContent;
        }

        public String getUpdateSource() {
            return updateSource;
        }

        public String getReason() {
            return reason;
        }

        public UpdateStatus getStatus() {
            return status;
        }

        public void setStatus(UpdateStatus status) {
            this.status = status;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public Instant getStartedAt() {
            return startedAt;
        }

        public void setStartedAt(Instant startedAt) {
            this.startedAt = startedAt;
        }

        public Instant getCompletedAt() {
            return completedAt;
        }

        public void setCompletedAt(Instant completedAt) {
            this.completedAt = completedAt;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void addMetadata(String key, Object value) {
            metadata.put(key, value);
        }

        public Duration getDuration() {
            if (startedAt == null) return Duration.ZERO;
            Instant end = completedAt != null ? completedAt : Instant.now();
            return Duration.between(startedAt, end);
        }
    }

    /**
     * 更新配置
     */
    public static class UpdateConfig {
        private Duration scheduledInterval = Duration.ofHours(24);
        private boolean enableAutoUpdate = true;
        private boolean enableValidation = true;
        private boolean enableVersioning = true;
        private int maxRetries = 3;
        private double similarityThreshold = 0.8;

        public Duration getScheduledInterval() {
            return scheduledInterval;
        }

        public UpdateConfig setScheduledInterval(Duration interval) {
            this.scheduledInterval = interval;
            return this;
        }

        public boolean isEnableAutoUpdate() {
            return enableAutoUpdate;
        }

        public UpdateConfig setEnableAutoUpdate(boolean enable) {
            this.enableAutoUpdate = enable;
            return this;
        }

        public boolean isEnableValidation() {
            return enableValidation;
        }

        public UpdateConfig setEnableValidation(boolean enable) {
            this.enableValidation = enable;
            return this;
        }

        public boolean isEnableVersioning() {
            return enableVersioning;
        }

        public UpdateConfig setEnableVersioning(boolean enable) {
            this.enableVersioning = enable;
            return this;
        }

        public int getMaxRetries() {
            return maxRetries;
        }

        public UpdateConfig setMaxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        public double getSimilarityThreshold() {
            return similarityThreshold;
        }

        public UpdateConfig setSimilarityThreshold(double threshold) {
            this.similarityThreshold = threshold;
            return this;
        }
    }

    /**
     * 版本记录
     */
    public static class VersionRecord implements Serializable {
        private final String versionId;
        private final String knowledgeId;
        private final String content;
        private final Instant timestamp;
        private final UpdateType updateType;
        private final String reason;

        public VersionRecord(String knowledgeId, String content, UpdateType updateType, String reason) {
            this.versionId = UUID.randomUUID().toString();
            this.knowledgeId = knowledgeId;
            this.content = content;
            this.timestamp = Instant.now();
            this.updateType = updateType;
            this.reason = reason;
        }

        public String getVersionId() {
            return versionId;
        }

        public String getKnowledgeId() {
            return knowledgeId;
        }

        public String getContent() {
            return content;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public UpdateType getUpdateType() {
            return updateType;
        }

        public String getReason() {
            return reason;
        }
        
        /**
         * 获取文本内容
         * @return 文本内容
         */
        public String getText() {
            return content;
        }
    }

    /**
     * 更新任务映射
     */
    private final Map<String, UpdateTask> updateTasks;

    /**
     * 待处理任务队列
     */
    private final List<UpdateTask> pendingTasks;

    /**
     * 版本历史
     */
    private final Map<String, List<VersionRecord>> versionHistory;

    /**
     * 更新统计
     */
    private final Map<UpdateStatus, AtomicCounter> statusCounters;

    /**
     * 更新配置
     */
    private UpdateConfig config;

    /**
     * 原子计数器
     */
    private static class AtomicCounter {
        private int count = 0;

        public synchronized void increment() {
            count++;
        }

        public synchronized void decrement() {
            if (count > 0) count--;
        }

        public synchronized int get() {
            return count;
        }
    }

    /**
     * 构造方法
     */
    public KnowledgeUpdater() {
        this.updateTasks = new ConcurrentHashMap<>();
        this.pendingTasks = new ArrayList<>();
        this.versionHistory = new ConcurrentHashMap<>();
        this.statusCounters = new ConcurrentHashMap<>();
        this.config = new UpdateConfig();

        for (UpdateStatus status : UpdateStatus.values()) {
            statusCounters.put(status, new AtomicCounter());
        }
    }

    /**
     * 创建更新任务
     *
     * @param knowledgeId 知识 ID
     * @param updateType 更新类型
     * @param newContent 新内容
     * @param updateSource 更新来源
     * @param reason 更新原因
     * @return 更新任务
     */
    public UpdateTask createUpdateTask(String knowledgeId, UpdateType updateType, String newContent,
                                     String updateSource, String reason) {
        UpdateTask task = new UpdateTask(knowledgeId, updateType, newContent, updateSource, reason);
        updateTasks.put(task.getTaskId(), task);
        pendingTasks.add(task);
        statusCounters.get(UpdateStatus.PENDING).increment();

        logger.info("创建更新任务: {} - {} ({})", knowledgeId, updateType.getDisplayName(), reason);
        return task;
    }

    /**
     * 手动触发更新
     *
     * @param knowledgeId 知识 ID
     * @param newContent 新内容
     * @param reason 更新原因
     * @return 更新任务
     */
    public UpdateTask triggerManualUpdate(String knowledgeId, String newContent, String reason) {
        return createUpdateTask(knowledgeId, UpdateType.MANUAL, newContent, "USER", reason);
    }

    /**
     * 事件触发更新
     *
     * @param knowledgeId 知识 ID
     * @param newContent 新内容
     * @param eventSource 事件来源
     * @return 更新任务
     */
    public UpdateTask triggerEventUpdate(String knowledgeId, String newContent, String eventSource) {
        return createUpdateTask(knowledgeId, UpdateType.EVENT_DRIVEN, newContent, eventSource, "事件触发");
    }

    /**
     * 执行更新
     *
     * @param taskId 任务 ID
     * @param currentContent 当前内容
     * @return 更新后的内容（如果验证通过）
     */
    public String executeUpdate(String taskId, String currentContent) {
        UpdateTask task = updateTasks.get(taskId);
        if (task == null) {
            throw new IllegalArgumentException("更新任务不存在: " + taskId);
        }

        task.setStatus(UpdateStatus.IN_PROGRESS);
        task.setStartedAt(Instant.now());
        statusCounters.get(UpdateStatus.PENDING).decrement();
        statusCounters.get(UpdateStatus.IN_PROGRESS).increment();

        try {
            if (config.isEnableValidation()) {
                if (!validateUpdate(task, currentContent)) {
                    throw new RuntimeException("更新验证失败");
                }
            }

            if (config.isEnableVersioning()) {
                saveVersion(task.getKnowledgeId(), currentContent, task.getUpdateType(), task.getReason());
            }

            task.setStatus(UpdateStatus.COMPLETED);
            task.setCompletedAt(Instant.now());
            pendingTasks.remove(task);
            statusCounters.get(UpdateStatus.IN_PROGRESS).decrement();
            statusCounters.get(UpdateStatus.COMPLETED).increment();

            logger.info("更新任务完成: {}", taskId);
            return task.getNewContent();

        } catch (Exception e) {
            task.setStatus(UpdateStatus.FAILED);
            task.setErrorMessage(e.getMessage());
            task.setCompletedAt(Instant.now());
            pendingTasks.remove(task);
            statusCounters.get(UpdateStatus.IN_PROGRESS).decrement();
            statusCounters.get(UpdateStatus.FAILED).increment();

            logger.error("更新任务失败: {} - {}", taskId, e.getMessage());
            return null;
        }
    }

    /**
     * 验证更新
     */
    private boolean validateUpdate(UpdateTask task, String currentContent) {
        if (task.getNewContent() == null || task.getNewContent().isEmpty()) {
            logger.warn("更新内容为空");
            return false;
        }

        if (currentContent != null && config.getSimilarityThreshold() > 0) {
            double similarity = calculateSimilarity(currentContent, task.getNewContent());
            task.addMetadata("similarity", similarity);

            if (similarity > config.getSimilarityThreshold()) {
                logger.warn("更新内容与当前内容相似度过高: {}", similarity);
                return false;
            }
        }

        return true;
    }

    /**
     * 计算相似度
     */
    private double calculateSimilarity(String text1, String text2) {
        if (text1 == null || text2 == null) return 0;
        if (text1.equals(text2)) return 1.0;

        Set<String> words1 = new HashSet<>(Arrays.asList(text1.toLowerCase().split("\\s+")));
        Set<String> words2 = new HashSet<>(Arrays.asList(text2.toLowerCase().split("\\s+")));

        if (words1.isEmpty() && words2.isEmpty()) return 1.0;
        if (words1.isEmpty() || words2.isEmpty()) return 0.0;

        Set<String> intersection = new HashSet<>(words1);
        intersection.retainAll(words2);

        Set<String> union = new HashSet<>(words1);
        union.addAll(words2);

        return (double) intersection.size() / union.size();
    }

    /**
     * 保存版本
     */
    private void saveVersion(String knowledgeId, String content, UpdateType updateType, String reason) {
        VersionRecord version = new VersionRecord(knowledgeId, content, updateType, reason);
        versionHistory.computeIfAbsent(knowledgeId, k -> new ArrayList<>()).add(version);

        logger.debug("保存版本: {} - {}", knowledgeId, version.getVersionId());
    }

    /**
     * 获取版本历史
     *
     * @param knowledgeId 知识 ID
     * @return 版本列表
     */
    public List<VersionRecord> getVersionHistory(String knowledgeId) {
        List<VersionRecord> versions = versionHistory.get(knowledgeId);
        return versions != null ? new ArrayList<>(versions) : new ArrayList<>();
    }

    /**
     * 回滚到指定版本
     *
     * @param knowledgeId 知识 ID
     * @param versionId 版本 ID
     * @return 更新任务
     */
    public UpdateTask rollback(String knowledgeId, String versionId) {
        List<VersionRecord> versions = versionHistory.get(knowledgeId);
        if (versions == null) {
            throw new IllegalArgumentException("版本历史不存在: " + knowledgeId);
        }

        VersionRecord targetVersion = versions.stream()
                .filter(v -> v.getVersionId().equals(versionId))
                .findFirst()
                .orElse(null);

        if (targetVersion == null) {
            throw new IllegalArgumentException("版本不存在: " + versionId);
        }

        return createUpdateTask(knowledgeId, UpdateType.MANUAL, targetVersion.getContent(),
                "ROLLBACK", "回滚到版本: " + versionId);
    }

    /**
     * 取消更新任务
     *
     * @param taskId 任务 ID
     * @return 是否成功
     */
    public boolean cancelTask(String taskId) {
        UpdateTask task = updateTasks.get(taskId);
        if (task == null) {
            return false;
        }

        if (task.getStatus() != UpdateStatus.PENDING) {
            return false;
        }

        task.setStatus(UpdateStatus.CANCELLED);
        pendingTasks.remove(task);
        statusCounters.get(UpdateStatus.PENDING).decrement();
        statusCounters.get(UpdateStatus.CANCELLED).increment();

        logger.info("取消更新任务: {}", taskId);
        return true;
    }

    /**
     * 获取待处理任务
     *
     * @return 任务列表
     */
    public List<UpdateTask> getPendingTasks() {
        return new ArrayList<>(pendingTasks);
    }

    /**
     * 获取更新任务
     *
     * @param taskId 任务 ID
     * @return 更新任务
     */
    public UpdateTask getTask(String taskId) {
        return updateTasks.get(taskId);
    }

    /**
     * 获取更新统计
     *
     * @return 统计映射
     */
    public Map<UpdateStatus, Integer> getUpdateStatistics() {
        Map<UpdateStatus, Integer> stats = new HashMap<>();
        statusCounters.forEach((status, counter) -> stats.put(status, counter.get()));
        return stats;
    }

    /**
     * 清理旧版本
     *
     * @param knowledgeId 知识 ID
     * @param keepCount 保留版本数
     * @return 清理数量
     */
    public int cleanupOldVersions(String knowledgeId, int keepCount) {
        List<VersionRecord> versions = versionHistory.get(knowledgeId);
        if (versions == null || versions.size() <= keepCount) {
            return 0;
        }

        versions.sort(Comparator.comparing(VersionRecord::getTimestamp).reversed());
        
        List<VersionRecord> toKeep = new ArrayList<>(versions.subList(0, keepCount));
        int removedCount = versions.size() - keepCount;
        
        versionHistory.put(knowledgeId, toKeep);

        logger.info("清理旧版本: {} - {}", knowledgeId, removedCount);
        return removedCount;
    }

    /**
     * 设置配置
     */
    public void setConfig(UpdateConfig config) {
        this.config = config;
    }

    /**
     * 获取配置
     */
    public UpdateConfig getConfig() {
        return config;
    }

    /**
     * 获取待处理任务数量
     */
    public int getPendingTaskCount() {
        return pendingTasks.size();
    }

    /**
     * 获取总任务数量
     */
    public int getTotalTaskCount() {
        return updateTasks.size();
    }
}
