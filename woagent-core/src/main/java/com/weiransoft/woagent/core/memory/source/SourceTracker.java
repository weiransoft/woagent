package com.weiransoft.woagent.core.memory.source;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 来源追溯管理器
 * 追踪知识来源和可信度评估
 *
 * 根据记忆模块 PRD:
 * - 支持多种来源类型
 * - 支持可信度评估
 * - 支持来源追踪
 * - 支持用途记录
 */
@Component
public class SourceTracker {

    private static final Logger logger = LoggerFactory.getLogger(SourceTracker.class);

    /**
     * 来源类型
     */
    public enum SourceType {
        /**
         * 用户输入
         */
        USER_INPUT("用户输入", "用户直接输入", 0.95),

        /**
         * 文档导入
         */
        DOCUMENT_IMPORT("文档导入", "从文档导入", 0.80),

        /**
         * 网络爬取
         */
        WEB_CRAWL("网络爬取", "从网络获取", 0.65),

        /**
         * 智能体生成
         */
        AGENT_GENERATED("智能体生成", "AI智能体生成", 0.75),

        /**
         * 系统默认
         */
        SYSTEM_DEFAULT("系统默认", "系统预设", 0.90),

        /**
         * 外部 API
         */
        EXTERNAL_API("外部API", "第三方API返回", 0.70);

        private final String displayName;
        private final String description;
        private final double baseCredibility;

        SourceType(String displayName, String description, double baseCredibility) {
            this.displayName = displayName;
            this.description = description;
            this.baseCredibility = baseCredibility;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        public double getBaseCredibility() {
            return baseCredibility;
        }
    }

    /**
     * 来源记录
     */
    public static class SourceRecord implements Serializable {
        private final String recordId;
        private final String knowledgeId;
        private final SourceType sourceType;
        private final String sourceIdentifier;
        private final String sourceDescription;
        private final double baseCredibility;
        private final Instant sourceTime;
        private final Instant recordedAt;
        private final Map<String, Object> metadata;

        public SourceRecord(String knowledgeId, SourceType sourceType, String sourceIdentifier, String sourceDescription) {
            this.recordId = UUID.randomUUID().toString();
            this.knowledgeId = knowledgeId;
            this.sourceType = sourceType;
            this.sourceIdentifier = sourceIdentifier;
            this.sourceDescription = sourceDescription;
            this.baseCredibility = sourceType.getBaseCredibility();
            this.sourceTime = Instant.now();
            this.recordedAt = Instant.now();
            this.metadata = new ConcurrentHashMap<>();
        }

        public String getRecordId() {
            return recordId;
        }

        public String getKnowledgeId() {
            return knowledgeId;
        }

        public SourceType getSourceType() {
            return sourceType;
        }

        public String getSourceIdentifier() {
            return sourceIdentifier;
        }

        public String getSourceDescription() {
            return sourceDescription;
        }

        public double getBaseCredibility() {
            return baseCredibility;
        }

        public Instant getSourceTime() {
            return sourceTime;
        }

        public Instant getRecordedAt() {
            return recordedAt;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void addMetadata(String key, Object value) {
            metadata.put(key, value);
        }
    }

    /**
     * 用途记录
     */
    public static class UsageRecord implements Serializable {
        private final String recordId;
        private final String knowledgeId;
        private final String usageContext;
        private final Instant usedAt;
        private final boolean success;
        private final String feedback;

        public UsageRecord(String knowledgeId, String usageContext, boolean success) {
            this.recordId = UUID.randomUUID().toString();
            this.knowledgeId = knowledgeId;
            this.usageContext = usageContext;
            this.usedAt = Instant.now();
            this.success = success;
            this.feedback = null;
        }

        public String getRecordId() {
            return recordId;
        }

        public String getKnowledgeId() {
            return knowledgeId;
        }

        public String getUsageContext() {
            return usageContext;
        }

        public Instant getUsedAt() {
            return usedAt;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
        }
    }

    /**
     * 可信度评估结果
     */
    public static class CredibilityAssessment implements Serializable {
        private final String knowledgeId;
        private final double credibilityScore;
        private final String assessmentLevel;
        private final List<String> factors;
        private final Instant assessedAt;

        public CredibilityAssessment(String knowledgeId, double credibilityScore) {
            this.knowledgeId = knowledgeId;
            this.credibilityScore = credibilityScore;
            this.assessmentLevel = assessLevel(credibilityScore);
            this.factors = new ArrayList<>();
            this.assessedAt = Instant.now();
        }

        private String assessLevel(double score) {
            if (score >= 0.9) return "非常高";
            if (score >= 0.7) return "高";
            if (score >= 0.5) return "中";
            if (score >= 0.3) return "低";
            return "非常低";
        }

        public String getKnowledgeId() {
            return knowledgeId;
        }

        public double getCredibilityScore() {
            return credibilityScore;
        }

        public String getAssessmentLevel() {
            return assessmentLevel;
        }

        public List<String> getFactors() {
            return factors;
        }

        public void addFactor(String factor) {
            factors.add(factor);
        }

        public Instant getAssessedAt() {
            return assessedAt;
        }
    }

    /**
     * 来源记录映射
     */
    private final Map<String, SourceRecord> sourceRecords;

    /**
     * 用途记录映射
     */
    private final Map<String, List<UsageRecord>> usageRecords;

    /**
     * 来源类型统计
     */
    private final Map<SourceType, AtomicCounter> sourceTypeCounters;

    /**
     * 原子计数器
     */
    private static class AtomicCounter {
        private int count = 0;

        public synchronized void increment() {
            count++;
        }

        public synchronized int get() {
            return count;
        }
    }

    /**
     * 构造方法
     */
    public SourceTracker() {
        this.sourceRecords = new ConcurrentHashMap<>();
        this.usageRecords = new ConcurrentHashMap<>();
        this.sourceTypeCounters = new ConcurrentHashMap<>();

        for (SourceType type : SourceType.values()) {
            sourceTypeCounters.put(type, new AtomicCounter());
        }
    }

    /**
     * 记录来源
     *
     * @param knowledgeId 知识 ID
     * @param sourceType 来源类型
     * @param sourceIdentifier 来源标识
     * @param sourceDescription 来源描述
     * @return 来源记录
     */
    public SourceRecord recordSource(String knowledgeId, SourceType sourceType,
                                   String sourceIdentifier, String sourceDescription) {
        SourceRecord record = new SourceRecord(knowledgeId, sourceType, sourceIdentifier, sourceDescription);
        sourceRecords.put(knowledgeId, record);
        sourceTypeCounters.get(sourceType).increment();

        logger.info("记录来源: {} - {} ({})", knowledgeId, sourceType.getDisplayName(), sourceIdentifier);
        return record;
    }

    /**
     * 记录用途
     *
     * @param knowledgeId 知识 ID
     * @param usageContext 用途上下文
     * @param success 是否成功
     * @return 用途记录
     */
    public UsageRecord recordUsage(String knowledgeId, String usageContext, boolean success) {
        UsageRecord record = new UsageRecord(knowledgeId, usageContext, success);
        usageRecords.computeIfAbsent(knowledgeId, k -> new ArrayList<>()).add(record);

        logger.debug("记录用途: {} - {}", knowledgeId, usageContext);
        return record;
    }

    /**
     * 获取来源记录
     *
     * @param knowledgeId 知识 ID
     * @return 来源记录
     */
    public SourceRecord getSource(String knowledgeId) {
        return sourceRecords.get(knowledgeId);
    }

    /**
     * 获取用途记录
     *
     * @param knowledgeId 知识 ID
     * @return 用途记录列表
     */
    public List<UsageRecord> getUsageRecords(String knowledgeId) {
        List<UsageRecord> records = usageRecords.get(knowledgeId);
        return records != null ? new ArrayList<>(records) : new ArrayList<>();
    }

    /**
     * 评估可信度
     *
     * @param knowledgeId 知识 ID
     * @return 可信度评估结果
     */
    public CredibilityAssessment assessCredibility(String knowledgeId) {
        SourceRecord source = sourceRecords.get(knowledgeId);
        if (source == null) {
            return new CredibilityAssessment(knowledgeId, 0.5);
        }

        double score = source.getBaseCredibility();

        List<UsageRecord> usages = usageRecords.get(knowledgeId);
        if (usages != null && !usages.isEmpty()) {
            long successCount = usages.stream().filter(UsageRecord::isSuccess).count();
            double successRate = (double) successCount / usages.size();
            score = score * 0.7 + successRate * 0.3;

            if (successCount > 10) {
                score = Math.min(1.0, score + 0.1);
            }
        }

        if (source.getSourceTime() != null) {
            long daysSinceSource = java.time.Duration.between(source.getSourceTime(), Instant.now()).toDays();
            if (daysSinceSource > 365) {
                score *= 0.8;
            } else if (daysSinceSource > 180) {
                score *= 0.9;
            }
        }

        CredibilityAssessment assessment = new CredibilityAssessment(knowledgeId, score);

        if (source.getSourceType() == SourceType.USER_INPUT) {
            assessment.addFactor("来源类型: 用户输入");
        } else if (source.getSourceType() == SourceType.WEB_CRAWL) {
            assessment.addFactor("来源类型: 网络爬取");
            assessment.addFactor("建议核实准确性");
        }

        if (usages != null && usages.size() > 5) {
            assessment.addFactor("使用次数: " + usages.size());
        }

        return assessment;
    }

    /**
     * 获取来源统计
     *
     * @return 统计映射
     */
    public Map<SourceType, Integer> getSourceStatistics() {
        Map<SourceType, Integer> stats = new HashMap<>();
        sourceTypeCounters.forEach((type, counter) -> stats.put(type, counter.get()));
        return stats;
    }

    /**
     * 清空来源统计
     */
    public void clearSourceStatistics() {
        sourceTypeCounters.values().forEach(counter -> counter.count = 0);
    }

    /**
     * 获取知识使用频率
     *
     * @param knowledgeId 知识 ID
     * @return 使用次数
     */
    public int getUsageCount(String knowledgeId) {
        List<UsageRecord> records = usageRecords.get(knowledgeId);
        return records != null ? records.size() : 0;
    }

    /**
     * 获取最常用的知识
     *
     * @param limit 限制数量
     * @return 知识 ID 列表
     */
    public List<String> getMostUsedKnowledge(int limit) {
        return usageRecords.entrySet().stream()
                .sorted((e1, e2) -> Integer.compare(e2.getValue().size(), e1.getValue().size()))
                .limit(limit)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 清理旧记录
     *
     * @param daysOld 天数
     * @return 清理数量
     */
    public int cleanupOldRecords(int daysOld) {
        Instant cutoff = Instant.now().minus(java.time.Duration.ofDays(daysOld));
        int cleaned = 0;

        List<String> toRemove = new ArrayList<>();
        for (Map.Entry<String, SourceRecord> entry : sourceRecords.entrySet()) {
            if (entry.getValue().getRecordedAt().isBefore(cutoff)) {
                toRemove.add(entry.getKey());
            }
        }

        for (String key : toRemove) {
            sourceRecords.remove(key);
            cleaned++;
        }

        logger.info("清理旧记录: {}", cleaned);
        return cleaned;
    }

    // Getters

    public int getTotalSourceCount() {
        return sourceRecords.size();
    }

    public int getTotalUsageCount() {
        return usageRecords.values().stream().mapToInt(List::size).sum();
    }
}
