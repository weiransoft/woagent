package com.weiransoft.woagent.core.context;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Scheduler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;

/**
 * 双层上下文管理器
 * 管理全局上下文和任务上下文的双层架构
 *
 * 核心功能：
 * 1. 全局上下文管理：跨任务、跨会话的长期上下文
 * 2. 任务上下文管理：单个任务的上下文信息
 * 3. 上下文同步：全局上下文和任务上下文的同步
 * 4. 上下文构建：构建完整的上下文供模型使用
 *
 * 内存管理策略：
 * - 全局上下文：最大 10000 条，30分钟未访问过期，24小时强制过期
 * - 任务上下文：最大 50000 条，10分钟未访问过期，1小时强制过期
 */
@Component
public class DualLayerContextManager {

    private static final Logger log = LoggerFactory.getLogger(DualLayerContextManager.class);

    /**
     * 全局上下文缓存配置
     * - maximumSize: 最大条目数 10000
     * - expireAfterAccess: 30分钟未访问则过期
     * - expireAfterWrite: 24小时强制过期
     */
    private final Cache<String, GlobalContext> globalContexts = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterAccess(Duration.ofMinutes(30))
            .expireAfterWrite(Duration.ofHours(24))
            .removalListener((key, value, cause) -> {
                log.info("全局上下文被移除: key={}, cause={}", key, cause);
            })
            .scheduler(Scheduler.forScheduledExecutorService(Executors.newScheduledThreadPool(1)))
            .build();

    /**
     * 任务上下文缓存配置
     * - maximumSize: 最大条目数 50000
     * - expireAfterAccess: 10分钟未访问则过期
     * - expireAfterWrite: 1小时强制过期
     */
    private final Cache<String, TaskContext> taskContexts = Caffeine.newBuilder()
            .maximumSize(50_000)
            .expireAfterAccess(Duration.ofMinutes(10))
            .expireAfterWrite(Duration.ofHours(1))
            .removalListener((key, value, cause) -> {
                log.info("任务上下文被移除: key={}, cause={}", key, cause);
            })
            .scheduler(Scheduler.forScheduledExecutorService(Executors.newScheduledThreadPool(1)))
            .build();

    /**
     * 上下文同步器
     */
    private final ContextSynchronizer contextSynchronizer;

    /**
     * 上下文过滤器
     */
    private final ContextFilter contextFilter;

    /**
     * 默认最大 token 数
     */
    private static final int DEFAULT_MAX_TOKENS = 8000;

    /**
     * 构造函数
     */
    public DualLayerContextManager(ContextSynchronizer contextSynchronizer, ContextFilter contextFilter) {
        this.contextSynchronizer = contextSynchronizer;
        this.contextFilter = contextFilter;
    }

    /**
     * 获取或创建全局上下文
     * @param userId 用户ID
     * @return 全局上下文
     */
    public Mono<GlobalContext> getOrCreateGlobalContext(String userId) {
        return Mono.fromCallable(() -> {
            GlobalContext context = globalContexts.get(userId, k -> {
                log.info("创建新的全局上下文，用户ID: {}", userId);
                GlobalContext newContext = new GlobalContext();

                UserProfile userProfile = new UserProfile();
                userProfile.setUserId(userId);
                newContext.setUserProfile(userProfile);

                return newContext;
            });

            log.debug("获取全局上下文，用户ID: {}, 版本: {}", userId, context.getVersion());
            return context;
        });
    }

    /**
     * 获取或创建任务上下文
     * @param taskId 任务ID
     * @return 任务上下文
     */
    public Mono<TaskContext> getOrCreateTaskContext(String taskId) {
        return Mono.fromCallable(() -> {
            TaskContext context = taskContexts.get(taskId, k -> {
                log.info("创建新的任务上下文，任务ID: {}", taskId);
                TaskContext newContext = new TaskContext();
                newContext.setTaskId(taskId);
                return newContext;
            });

            log.debug("获取任务上下文，任务ID: {}, 版本: {}", taskId, context.getVersion());
            return context;
        });
    }

    /**
     * 同步全局上下文和任务上下文
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @return 同步结果
     */
    public Mono<Void> syncContexts(GlobalContext globalContext, TaskContext taskContext) {
        return Mono.fromRunnable(() -> {
            log.info("同步全局上下文和任务上下文，任务ID: {}", taskContext.getTaskId());
            
            contextSynchronizer.syncContexts(globalContext, taskContext);
            
            globalContext.incrementVersion();
            taskContext.incrementVersion();
            
            log.debug("上下文同步完成，全局上下文版本: {}, 任务上下文版本: {}", 
                globalContext.getVersion(), taskContext.getVersion());
        });
    }

    /**
     * 构建完整上下文
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @return 完整上下文
     */
    public Mono<CompleteContext> buildCompleteContext(GlobalContext globalContext, TaskContext taskContext) {
        return Mono.fromCallable(() -> {
            log.info("构建完整上下文，任务 ID: {}", taskContext.getTaskId());
            
            CompleteContext completeContext = new CompleteContext();
            completeContext.setGlobalContext(globalContext);
            completeContext.setTaskContext(taskContext);
            completeContext.setBuildTime(Instant.now());
            
            log.debug("完整上下文构建完成");
            return completeContext;
        });
    }

    /**
     * 智能构建完整上下文（按需构建和 token 数限制）
     * 根据任务类型过滤全局上下文，并根据 token 数限制裁剪
     * 
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @return 优化后的完整上下文
     */
    public Mono<CompleteContext> buildOptimizedContext(GlobalContext globalContext, TaskContext taskContext) {
        return Mono.fromCallable(() -> {
            log.info("智能构建完整上下文，任务 ID: {}", taskContext.getTaskId());
            
            // 1. 根据任务类型过滤全局上下文
            TaskType taskType = taskContext.getTaskDefinition() != null 
                ? taskContext.getTaskDefinition().getTaskType() 
                : TaskType.STANDARD;
            
            GlobalContext filteredGlobal = contextFilter.filterByTaskType(globalContext, taskType);
            
            // 2. 构建完整上下文
            CompleteContext completeContext = new CompleteContext();
            completeContext.setGlobalContext(filteredGlobal);
            completeContext.setTaskContext(taskContext);
            completeContext.setBuildTime(Instant.now());
            
            // 3. 计算相关性评分
            double relevanceScore = contextFilter.calculateRelevanceScore(filteredGlobal, taskContext);
            completeContext.setRelevanceScore(relevanceScore);
            
            log.debug("过滤后的全局上下文，任务类型：{}, 相关性评分：{}", 
                taskType, relevanceScore);
            
            // 4. 根据 token 数限制优化上下文大小
            CompleteContext optimized = contextFilter.optimizeContextSize(
                completeContext, 
                DEFAULT_MAX_TOKENS
            );
            
            log.debug("智能构建完成，token 数已优化");
            return optimized;
        });
    }

    /**
     * 更新全局上下文
     * @param userId 用户ID
     * @param updater 更新函数
     * @return 更新后的全局上下文
     */
    public Mono<GlobalContext> updateGlobalContext(String userId, GlobalContextUpdater updater) {
        return getOrCreateGlobalContext(userId)
            .flatMap(context -> {
                updater.update(context);
                context.incrementVersion();
                return Mono.just(context);
            });
    }

    /**
     * 更新任务上下文
     * @param taskId 任务ID
     * @param updater 更新函数
     * @return 更新后的任务上下文
     */
    public Mono<TaskContext> updateTaskContext(String taskId, TaskContextUpdater updater) {
        return getOrCreateTaskContext(taskId)
            .flatMap(context -> {
                updater.update(context);
                context.incrementVersion();
                return Mono.just(context);
            });
    }

    /**
     * 删除全局上下文
     * @param userId 用户ID
     * @return 删除结果
     */
    public Mono<Void> deleteGlobalContext(String userId) {
        return Mono.fromRunnable(() -> {
            log.info("删除全局上下文，用户ID: {}", userId);
            globalContexts.invalidate(userId);
        });
    }

    /**
     * 删除任务上下文
     * @param taskId 任务ID
     * @return 删除结果
     */
    public Mono<Void> deleteTaskContext(String taskId) {
        return Mono.fromRunnable(() -> {
            log.info("删除任务上下文，任务ID: {}", taskId);
            taskContexts.invalidate(taskId);
        });
    }

    /**
     * 全局上下文更新器接口
     */
    @FunctionalInterface
    public interface GlobalContextUpdater {
        void update(GlobalContext context);
    }

    /**
     * 任务上下文更新器接口
     */
    @FunctionalInterface
    public interface TaskContextUpdater {
        void update(TaskContext context);
    }
}

/**
 * 完整上下文
 * 包含全局上下文和任务上下文的完整信息
 * 用于构建供模型使用的完整上下文数据
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
class CompleteContext {
    private GlobalContext globalContext;
    private TaskContext taskContext;
    private Instant buildTime;
    private double relevanceScore;

    public GlobalContext getGlobalContext() {
        return globalContext;
    }

    public void setGlobalContext(GlobalContext globalContext) {
        this.globalContext = globalContext;
    }

    public TaskContext getTaskContext() {
        return taskContext;
    }

    public void setTaskContext(TaskContext taskContext) {
        this.taskContext = taskContext;
    }

    public Instant getBuildTime() {
        return buildTime;
    }

    public void setBuildTime(Instant buildTime) {
        this.buildTime = buildTime;
    }

    public double getRelevanceScore() {
        return relevanceScore;
    }

    public void setRelevanceScore(double relevanceScore) {
        this.relevanceScore = relevanceScore;
    }
}
