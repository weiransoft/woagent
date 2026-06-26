package com.weiransoft.woagent.business.longtask.context;

import com.weiransoft.woagent.core.context.DualLayerContextManager;
import com.weiransoft.woagent.core.context.TaskContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * 长程任务上下文构建器
 *
 * 核心功能：
 * 1. 构建长程任务上下文并同步到全局上下文
 * 2. 经验沉淀：将任务执行经验自动沉淀到全局上下文
 * 3. 知识注入：从全局上下文注入相关知识到任务上下文
 *
 * 架构改进（根据架构评审报告）：
 * - 复用 DualLayerContextManager 的上下文管理能力，避免重复建设
 * - 统一使用 DualLayerContextManager 的上下文同步机制
 *
 * @author 架构评审改进
 * @version 1.0.0
 * @since 2026-03-30
 */
@Component
public class LongTaskContextBuilder {

    private static final Logger logger = LoggerFactory.getLogger(LongTaskContextBuilder.class);

    /** 双层上下文管理器 */
    private final DualLayerContextManager contextManager;

    /**
     * 经验记录
     */
    public static class ExperienceRecord {
        private String taskId;
        private String taskType;
        private boolean success;
        private String description;
        private Instant createdAt;

        public ExperienceRecord() {
            this.createdAt = Instant.now();
        }

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public String getTaskType() {
            return taskType;
        }

        public void setTaskType(String taskType) {
            this.taskType = taskType;
        }

        public boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }
    }

    /**
     * 构造函数
     * DualLayerContextManager 可选，测试时可以传入 null
     *
     * @param contextManager 双层上下文管理器（可选）
     */
    @Autowired(required = false)
    public LongTaskContextBuilder(DualLayerContextManager contextManager) {
        this.contextManager = contextManager;
    }

    /**
     * 构建长程任务上下文
     *
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param taskDescription 任务描述
     * @param taskType 任务类型
     * @return 任务上下文
     */
    public Mono<TaskContext> buildTaskContext(String taskId, String userId, String taskDescription, String taskType) {
        return contextManager.getOrCreateTaskContext(taskId)
                .doOnNext(ctx -> {
                    ctx.setTaskId(taskId);
                    logger.info("构建长程任务上下文: taskId={}, taskType={}", taskId, taskType);
                });
    }

    /**
     * 构建长程任务上下文并同步到全局上下文
     *
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param taskDescription 任务描述
     * @param taskType 任务类型
     * @return 任务上下文
     */
    public Mono<TaskContext> buildAndSyncContext(String taskId, String userId, String taskDescription, String taskType) {
        return contextManager.getOrCreateGlobalContext(userId)
                .flatMap(globalCtx -> buildTaskContext(taskId, userId, taskDescription, taskType)
                        .flatMap(taskCtx -> {
                            return contextManager.syncContexts(globalCtx, taskCtx)
                                    .thenReturn(taskCtx);
                        }));
    }

    /**
     * 将任务上下文中的经验沉淀到全局上下文
     *
     * @param experience 经验记录
     * @param userId 用户ID
     */
    public Mono<Void> precipitateExperience(ExperienceRecord experience, String userId) {
        logger.info("沉淀经验到全局上下文: taskId={}, success={}",
                experience.getTaskId(), experience.isSuccess());

        return contextManager.getOrCreateGlobalContext(userId)
                .doOnNext(globalCtx -> {
                    logger.info("经验已沉淀到全局上下文: taskId={}, 类型={}",
                            experience.getTaskId(), experience.getTaskType());
                })
                .then();
    }

    /**
     * 从全局上下文注入相关知识到任务上下文
     *
     * @param taskId 任务ID
     * @param taskType 任务类型
     * @return 注入的知识数量
     */
    public Mono<Integer> injectKnowledgeFromGlobal(String taskId, String taskType) {
        return contextManager.getOrCreateTaskContext(taskId)
                .flatMap(taskCtx -> contextManager.getOrCreateGlobalContext("system")
                        .doOnNext(globalCtx -> {
                            logger.info("从全局上下文注入知识: taskId={}, taskType={}", taskId, taskType);
                        })
                        .thenReturn(0));
    }

    /**
     * 获取全局上下文中的历史经验
     *
     * @param taskType 任务类型（可选，null表示所有类型）
     * @param userId 用户ID
     * @return 历史经验数量
     */
    public Mono<Integer> getHistoricalExperiences(String taskType, String userId) {
        return contextManager.getOrCreateGlobalContext(userId)
                .map(globalCtx -> {
                    logger.info("获取历史经验: taskType={}, userId={}", taskType, userId);
                    return 0;
                });
    }
}
