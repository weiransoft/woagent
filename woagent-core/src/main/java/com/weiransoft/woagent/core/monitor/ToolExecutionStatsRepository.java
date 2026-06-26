package com.weiransoft.woagent.core.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 工具执行统计仓储
 * 负责监控数据的存储和查询
 */
@Repository
public class ToolExecutionStatsRepository {

    private static final Logger logger = LoggerFactory.getLogger(ToolExecutionStatsRepository.class);

    /**
     * 统计数据存储（内存存储，实际应该使用数据库）
     */
    private final Map<Long, ToolExecutionStats> statsStore;

    /**
     * 按工具名称索引
     */
    private final Map<String, List<Long>> toolNameIndex;

    /**
     * 按用户 ID 索引
     */
    private final Map<String, List<Long>> userIdIndex;

    /**
     * 自增 ID 生成器
     */
    private long nextId = 1L;

    /**
     * 构造方法
     */
    public ToolExecutionStatsRepository() {
        this.statsStore = new ConcurrentHashMap<>();
        this.toolNameIndex = new ConcurrentHashMap<>();
        this.userIdIndex = new ConcurrentHashMap<>();
    }

    /**
     * 保存统计数据
     * 
     * @param stats 统计数据
     * @return 保存后的数据
     */
    public Mono<ToolExecutionStats> save(ToolExecutionStats stats) {
        return Mono.fromCallable(() -> {
            synchronized (this) {
                stats.setId(nextId++);
            }
            
            logger.debug("保存工具执行统计：toolName={}, userId={}, success={}", 
                    stats.getToolName(), stats.getUserId(), stats.isSuccess());
            
            statsStore.put(stats.getId(), stats);
            
            // 更新工具名称索引
            toolNameIndex.computeIfAbsent(stats.getToolName(), k -> new ArrayList<>())
                        .add(stats.getId());
            
            // 更新用户 ID 索引
            userIdIndex.computeIfAbsent(stats.getUserId(), k -> new ArrayList<>())
                      .add(stats.getId());
            
            return stats;
        });
    }

    /**
     * 根据 ID 查找统计数据
     * 
     * @param id 统计 ID
     * @return 统计数据
     */
    public Mono<ToolExecutionStats> findById(Long id) {
        return Mono.justOrEmpty(statsStore.get(id));
    }

    /**
     * 根据工具名称查找统计数据
     * 
     * @param toolName 工具名称
     * @return 统计数据列表
     */
    public Mono<List<ToolExecutionStats>> findByToolName(String toolName) {
        return Mono.fromCallable(() -> {
            List<Long> ids = toolNameIndex.get(toolName);
            if (ids == null || ids.isEmpty()) {
                return new ArrayList<>();
            }
            
            List<ToolExecutionStats> result = new ArrayList<>();
            for (Long id : ids) {
                ToolExecutionStats stats = statsStore.get(id);
                if (stats != null) {
                    result.add(stats);
                }
            }
            return result;
        });
    }

    /**
     * 根据用户 ID 查找统计数据
     * 
     * @param userId 用户 ID
     * @return 统计数据列表
     */
    public Mono<List<ToolExecutionStats>> findByUserId(String userId) {
        return Mono.fromCallable(() -> {
            List<Long> ids = userIdIndex.get(userId);
            if (ids == null || ids.isEmpty()) {
                return new ArrayList<>();
            }
            
            List<ToolExecutionStats> result = new ArrayList<>();
            for (Long id : ids) {
                ToolExecutionStats stats = statsStore.get(id);
                if (stats != null) {
                    result.add(stats);
                }
            }
            return result;
        });
    }

    /**
     * 查找最近 N 条记录
     * 
     * @param limit 限制数量
     * @return 统计数据列表
     */
    public Mono<List<ToolExecutionStats>> findRecent(int limit) {
        return Mono.fromCallable(() -> {
            return statsStore.values().stream()
                    .sorted((a, b) -> b.getExecutedAt().compareTo(a.getExecutedAt()))
                    .limit(limit)
                    .collect(Collectors.toList());
        });
    }

    /**
     * 根据时间范围查找
     * 
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计数据列表
     */
    public Mono<List<ToolExecutionStats>> findByTimeRange(Instant startTime, Instant endTime) {
        return Mono.fromCallable(() -> {
            return statsStore.values().stream()
                    .filter(stats -> {
                        Instant executedAt = stats.getExecutedAt();
                        return (startTime == null || !executedAt.isBefore(startTime)) &&
                               (endTime == null || !executedAt.isAfter(endTime));
                    })
                    .collect(Collectors.toList());
        });
    }

    /**
     * 统计工具执行次数
     * 
     * @param toolName 工具名称
     * @return 执行次数
     */
    public Mono<Long> countByToolName(String toolName) {
        return Mono.fromCallable(() -> {
            List<Long> ids = toolNameIndex.get(toolName);
            return ids != null ? (long) ids.size() : 0L;
        });
    }

    /**
     * 统计成功率
     * 
     * @param toolName 工具名称
     * @return 成功率（0.0-1.0）
     */
    public Mono<Double> successRateByToolName(String toolName) {
        return findByToolName(toolName)
                .map(statsList -> {
                    if (statsList.isEmpty()) {
                        return 0.0;
                    }
                    
                    long successCount = statsList.stream()
                            .filter(ToolExecutionStats::isSuccess)
                            .count();
                    
                    return (double) successCount / statsList.size();
                });
    }

    /**
     * 统计平均执行时间
     * 
     * @param toolName 工具名称
     * @return 平均执行时间（毫秒）
     */
    public Mono<Long> averageDurationByToolName(String toolName) {
        return findByToolName(toolName)
                .map(statsList -> {
                    if (statsList.isEmpty()) {
                        return 0L;
                    }
                    
                    return (long) statsList.stream()
                            .mapToLong(ToolExecutionStats::getDurationMs)
                            .average()
                            .orElse(0.0);
                });
    }

    /**
     * 清空所有数据（仅用于测试）
     */
    public void clear() {
        statsStore.clear();
        toolNameIndex.clear();
        userIdIndex.clear();
        nextId = 1L;
        logger.warn("清空所有工具执行统计数据");
    }
}
