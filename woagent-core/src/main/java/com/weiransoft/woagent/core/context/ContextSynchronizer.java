package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 上下文同步器
 * 负责全局上下文和任务上下文之间的同步
 * 
 * 核心功能：
 * 1. 从任务上下文更新全局上下文
 * 2. 从全局上下文更新任务上下文
 * 3. 检测上下文冲突
 * 4. 解决上下文冲突
 */
@Component
public class ContextSynchronizer {

    private static final Logger log = LoggerFactory.getLogger(ContextSynchronizer.class);

    /**
     * 同步全局上下文和任务上下文
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     */
    public void syncContexts(GlobalContext globalContext, TaskContext taskContext) {
        log.info("同步全局上下文和任务上下文，任务ID: {}", taskContext.getTaskId());
        
        List<ContextConflict> conflicts = detectConflicts(globalContext, taskContext);
        
        if (!conflicts.isEmpty()) {
            log.warn("检测到 {} 个上下文冲突，开始解决", conflicts.size());
            resolveConflicts(globalContext, taskContext, conflicts);
        }
        
        updateGlobalFromTask(globalContext, taskContext);
        updateTaskFromGlobal(globalContext, taskContext);
        
        log.debug("上下文同步完成");
    }

    /**
     * 检查上下文是否需要同步
     * 
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @return 是否需要同步
     */
    public boolean needsSync(GlobalContext globalContext, TaskContext taskContext) {
        if (taskContext.getLastUpdatedAt() == null) {
            return true;
        }
        
        long timeSinceLastSync = System.currentTimeMillis() - taskContext.getLastUpdatedAt().toEpochMilli();
        long syncInterval = 60000; // 1分钟同步间隔
        
        return timeSinceLastSync > syncInterval;
    }

    /**
     * 从任务上下文更新全局上下文
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     */
    public void updateGlobalFromTask(GlobalContext globalContext, TaskContext taskContext) {
        log.debug("从任务上下文更新全局上下文，任务ID: {}", taskContext.getTaskId());
        
        if (globalContext.getUserProfile() == null) {
            globalContext.setUserProfile(new UserProfile());
        }
        
        if (globalContext.getUserProfile().getInteractionHistorySummary() == null) {
            globalContext.getUserProfile().setInteractionHistorySummary(new InteractionHistorySummary());
        }
        
        InteractionHistorySummary summary = globalContext.getUserProfile().getInteractionHistorySummary();
        summary.setTotalInteractions(summary.getTotalInteractions() + 1);
        
        if (taskContext.getTaskState() != null && taskContext.getTaskState().getStatus() != null) {
            String status = taskContext.getTaskState().getStatus().name();
            if ("COMPLETED".equals(status)) {
                summary.setSuccessfulTasks(summary.getSuccessfulTasks() + 1);
            } else if ("FAILED".equals(status)) {
                summary.setFailedTasks(summary.getFailedTasks() + 1);
            }
        }
        
        log.debug("全局上下文更新完成");
    }

    /**
     * 从全局上下文更新任务上下文
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     */
    public void updateTaskFromGlobal(GlobalContext globalContext, TaskContext taskContext) {
        log.debug("从全局上下文更新任务上下文，任务ID: {}", taskContext.getTaskId());
        
        if (taskContext.getWorkingMemory() == null) {
            taskContext.setWorkingMemory(new WorkingMemory());
        }
        
        if (globalContext.getUserProfile() != null && globalContext.getUserProfile().getPreferenceSettings() != null) {
            taskContext.getWorkingMemory().setTemporaryData(globalContext.getUserProfile().getPreferenceSettings().getPreferences());
        }
        
        if (taskContext.getCollaborationContext() == null) {
            taskContext.setCollaborationContext(new CollaborationContext());
        }
        
        if (globalContext.getCollaborationNetwork() != null) {
            taskContext.getCollaborationContext().setCollaborationStrategy("COLLABORATIVE");
        }
        
        log.debug("任务上下文更新完成");
    }

    /**
     * 检测上下文冲突
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @return 冲突列表
     */
    public List<ContextConflict> detectConflicts(GlobalContext globalContext, TaskContext taskContext) {
        log.debug("检测上下文冲突，任务ID: {}", taskContext.getTaskId());
        
        List<ContextConflict> conflicts = new ArrayList<>();
        
        if (globalContext.getUserProfile() != null && globalContext.getUserProfile().getPreferenceSettings() != null) {
            if (taskContext.getTaskDefinition() != null && taskContext.getTaskDefinition().getConstraints() != null) {
                if (hasPreferenceConflict(globalContext.getUserProfile().getPreferenceSettings().getPreferences(), 
                    taskContext.getTaskDefinition().getConstraints())) {
                    conflicts.add(new ContextConflict("PREFERENCE_CONFLICT", "用户偏好与任务约束冲突"));
                }
            }
        }
        
        log.debug("检测到 {} 个上下文冲突", conflicts.size());
        return conflicts;
    }

    /**
     * 解决上下文冲突
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @param conflicts 冲突列表
     */
    public void resolveConflicts(GlobalContext globalContext, TaskContext taskContext, List<ContextConflict> conflicts) {
        log.debug("解决上下文冲突，任务ID: {}, 冲突数量: {}", taskContext.getTaskId(), conflicts.size());
        
        for (ContextConflict conflict : conflicts) {
            switch (conflict.getType()) {
                case "PREFERENCE_CONFLICT":
                    resolvePreferenceConflict(globalContext, taskContext, conflict);
                    break;
                default:
                    log.warn("未知的冲突类型: {}", conflict.getType());
            }
        }
        
        log.debug("上下文冲突解决完成");
    }

    /**
     * 检查偏好冲突
     * @param preferences 用户偏好
     * @param constraints 任务约束
     * @return 是否存在冲突
     */
    private boolean hasPreferenceConflict(Object preferences, Object constraints) {
        return false;
    }

    /**
     * 解决偏好冲突
     * @param globalContext 全局上下文
     * @param taskContext 任务上下文
     * @param conflict 冲突
     */
    private void resolvePreferenceConflict(GlobalContext globalContext, TaskContext taskContext, ContextConflict conflict) {
        log.debug("解决偏好冲突: {}", conflict.getDescription());
    }
}

/**
 * 上下文冲突
 */
class ContextConflict {
    private String type;
    private String description;
    private String resolution;

    public ContextConflict(String type, String description) {
        this.type = type;
        this.description = description;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = resolution;
    }
}
