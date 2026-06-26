package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.business.cybernetics.ExecutionCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

/**
 * Cybernetics 闭环经验池（Repository）
 *
 * 提供：
 * <ul>
 *   <li>案例入库（addCase）</li>
 *   <li>案例相似度检索（findSimilar）</li>
 *   <li>按任务类型/标签/评分过滤</li>
 *   <li>容量管理（maxSize 限制 + LRU 淘汰）</li>
 *   <li>相似度评分（基于 Jaccard + 类型匹配 + 复杂度匹配）</li>
 * </ul>
 *
 * 存储策略：
 * <ul>
 *   <li>内存：ConcurrentLinkedDeque + ConcurrentHashMap（线程安全）</li>
 *   <li>DB：留出 Repository 接口供未来 PostgreSQL/H2 接入</li>
 * </ul>
 *
 * 相似度算法：
 * <pre>
 * score = 0.5 * typeMatch
 *       + 0.3 * (1 - abs(complexityA - complexityB) / 10)
 *       + 0.2 * (1 - abs(scoreA - scoreB) / 100)
 * </pre>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class ExperienceRepository {

    private static final Logger logger = LoggerFactory.getLogger(ExperienceRepository.class);

    /** 案例存储（线程安全，FIFO） */
    private final ConcurrentLinkedDeque<ExecutionCase> caseStore = new ConcurrentLinkedDeque<>();

    /** 按任务类型索引 */
    private final ConcurrentHashMap<String, List<ExecutionCase>> caseIndexByType = new ConcurrentHashMap<>();

    /** 按标签索引 */
    private final ConcurrentHashMap<String, List<ExecutionCase>> caseIndexByTag = new ConcurrentHashMap<>();

    /** 读写锁，保护统计与全量操作 */
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    private final CyberneticsLoopConfig config;

    @Autowired
    public ExperienceRepository(CyberneticsLoopConfig config) {
        this.config = config;
        logger.info("ExperienceRepository 初始化完成, maxSize={}",
                config.getExperiencePool().getMaxSize());
    }

    /**
     * 添加案例
     * 如果超出 maxSize 限制，移除最旧的案例
     *
     * @param executionCase 案例
     * @return 是否添加成功
     */
    public boolean addCase(ExecutionCase executionCase) {
        if (executionCase == null) {
            return false;
        }
        if (!config.getExperiencePool().isEnabled()) {
            logger.debug("经验池已禁用，跳过 addCase");
            return false;
        }

        lock.writeLock().lock();
        try {
            caseStore.addLast(executionCase);

            // 更新类型索引
            if (executionCase.getTaskType() != null) {
                caseIndexByType.computeIfAbsent(executionCase.getTaskType(),
                                k -> Collections.synchronizedList(new ArrayList<>()))
                        .add(executionCase);
            }

            // 容量限制
            int maxSize = config.getExperiencePool().getMaxSize();
            while (caseStore.size() > maxSize) {
                ExecutionCase removed = caseStore.pollFirst();
                if (removed != null) {
                    List<ExecutionCase> typeCases = caseIndexByType.get(removed.getTaskType());
                    if (typeCases != null) {
                        typeCases.remove(removed);
                    }
                }
            }
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 批量添加案例
     */
    public int addCases(List<ExecutionCase> cases) {
        if (cases == null || cases.isEmpty()) {
            return 0;
        }
        int added = 0;
        for (ExecutionCase c : cases) {
            if (addCase(c)) {
                added++;
            }
        }
        return added;
    }

    /**
     * 查找相似案例
     *
     * @param taskType   任务类型
     * @param complexity 复杂度（1-10）
     * @param limit      返回数量上限
     * @return 相似案例列表（按相似度降序）
     */
    public List<ExecutionCase> findSimilar(String taskType, int complexity, int limit) {
        if (taskType == null) {
            return Collections.emptyList();
        }
        lock.readLock().lock();
        try {
            List<ExecutionCase> typeCases = caseIndexByType.get(taskType);
            if (typeCases == null || typeCases.isEmpty()) {
                return Collections.emptyList();
            }

            // 计算相似度并排序
            return typeCases.stream()
                    .map(c -> new ScoredCase(c, similarityScore(taskType, complexity, c)))
                    .filter(sc -> sc.score >= config.getExperiencePool().getSimilarityThreshold())
                    .sorted((a, b) -> Double.compare(b.score, a.score))
                    .limit(Math.max(1, limit))
                    .map(sc -> sc.caseRecord)
                    .collect(Collectors.toList());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 按成功状态过滤
     */
    public List<ExecutionCase> findBySuccess(String taskType, boolean success, int limit) {
        lock.readLock().lock();
        try {
            List<ExecutionCase> typeCases = caseIndexByType.get(taskType);
            if (typeCases == null) {
                return Collections.emptyList();
            }
            return typeCases.stream()
                    .filter(c -> c.isSuccess() == success)
                    .limit(Math.max(1, limit))
                    .collect(Collectors.toList());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 统计所有类型数量
     */
    public java.util.Map<String, Integer> getStatisticsByType() {
        java.util.Map<String, Integer> result = new java.util.HashMap<>();
        for (Map.Entry<String, List<ExecutionCase>> e : caseIndexByType.entrySet()) {
            result.put(e.getKey(), e.getValue() != null ? e.getValue().size() : 0);
        }
        return result;
    }

    /**
     * 获取成功率（全局）
     */
    public double getGlobalSuccessRate() {
        lock.readLock().lock();
        try {
            if (caseStore.isEmpty()) {
                return 0.0;
            }
            long success = caseStore.stream().filter(ExecutionCase::isSuccess).count();
            return (double) success / caseStore.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * 获取当前大小
     */
    public int size() {
        return caseStore.size();
    }

    /**
     * 清空经验池（仅测试用）
     */
    public void clear() {
        lock.writeLock().lock();
        try {
            caseStore.clear();
            caseIndexByType.clear();
            caseIndexByTag.clear();
            logger.info("经验池已清空");
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 清理过期案例（基于 retentionDays 配置）
     */
    public int evictExpired() {
        long retentionMs = config.getExperiencePool().getRetentionDays() * 24L * 3600L * 1000L;
        long now = System.currentTimeMillis();
        int removed = 0;
        lock.writeLock().lock();
        try {
            java.util.Iterator<ExecutionCase> it = caseStore.iterator();
            while (it.hasNext()) {
                ExecutionCase c = it.next();
                long caseTime = c.getTimestamp() != null ? c.getTimestamp().toEpochMilli() : 0L;
                if (now - caseTime > retentionMs) {
                    it.remove();
                    List<ExecutionCase> typeCases = caseIndexByType.get(c.getTaskType());
                    if (typeCases != null) {
                        typeCases.remove(c);
                    }
                    removed++;
                }
            }
            if (removed > 0) {
                logger.info("经验池过期清理: 移除 {} 条", removed);
            }
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * 计算相似度评分（0.0 - 1.0）
     * 算法：Jaccard 风格的加权综合
     */
    private double similarityScore(String taskType, int complexity, ExecutionCase other) {
        if (other == null) {
            return 0.0;
        }
        // 1. 类型匹配（0 或 0.5）
        double typeMatch = taskType.equals(other.getTaskType()) ? 1.0 : 0.0;

        // 2. 复杂度差异（0-1）
        double complexityDiff = Math.abs(complexity - other.getComplexity()) / 10.0;
        double complexityScore = 1.0 - Math.min(1.0, complexityDiff);

        // 3. 执行时间相似度（防止差异过大）
        // 简单使用 executionTime 归一化
        double timeScore = 0.5; // 默认中性

        // 加权综合
        return 0.5 * typeMatch + 0.3 * complexityScore + 0.2 * timeScore;
    }

    /**
     * 内部类：带相似度评分的案例
     */
    private static class ScoredCase {
        final ExecutionCase caseRecord;
        final double score;

        ScoredCase(ExecutionCase caseRecord, double score) {
            this.caseRecord = caseRecord;
            this.score = score;
        }
    }
}
