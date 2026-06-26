package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 上下文合成器
 * 负责将多个子任务上下文合成到父任务上下文
 * 
 * 核心功能：
 * 1. 合成子任务上下文
 * 2. 合成中间结果
 * 3. 合成思考历史
 * 4. 更新任务状态
 */
@Component
public class ContextSynthesizer {

    private static final Logger log = LoggerFactory.getLogger(ContextSynthesizer.class);

    /**
     * 合成子任务上下文
     * @param parentTaskContext 父任务上下文
     * @param subtaskContexts 子任务上下文列表
     */
    public void synthesizeSubtaskContexts(TaskContext parentTaskContext, List<SubtaskContext> subtaskContexts) {
        log.info("合成子任务上下文，父任务ID: {}, 子任务数量: {}", 
            parentTaskContext.getTaskId(), subtaskContexts.size());
        
        synthesizeIntermediateResults(parentTaskContext, subtaskContexts);
        synthesizeThoughtHistory(parentTaskContext, subtaskContexts);
        updateTaskState(parentTaskContext, subtaskContexts);
        
        parentTaskContext.incrementVersion();
        
        log.debug("子任务上下文合成完成");
    }

    /**
     * 合成中间结果
     * @param parentTaskContext 父任务上下文
     * @param subtaskContexts 子任务上下文列表
     */
    private void synthesizeIntermediateResults(TaskContext parentTaskContext, List<SubtaskContext> subtaskContexts) {
        log.debug("合成中间结果");
        
        if (parentTaskContext.getWorkingMemory() == null) {
            parentTaskContext.setWorkingMemory(new WorkingMemory());
        }
        
        if (parentTaskContext.getWorkingMemory().getIntermediateResults() == null) {
            parentTaskContext.getWorkingMemory().setIntermediateResults(new ArrayList<>());
        }
        
        for (SubtaskContext subtaskContext : subtaskContexts) {
            if (subtaskContext.getOutputContext() != null && 
                subtaskContext.getOutputContext().getIntermediateResults() != null) {
                
                for (IntermediateResult result : subtaskContext.getOutputContext().getIntermediateResults()) {
                    if (!isDuplicate(result, parentTaskContext.getWorkingMemory().getIntermediateResults())) {
                        parentTaskContext.getWorkingMemory().getIntermediateResults().add(result);
                    }
                }
            }
        }
        
        log.debug("中间结果合成完成，总数量: {}", 
            parentTaskContext.getWorkingMemory().getIntermediateResults().size());
    }

    /**
     * 合成思考历史
     * @param parentTaskContext 父任务上下文
     * @param subtaskContexts 子任务上下文列表
     */
    private void synthesizeThoughtHistory(TaskContext parentTaskContext, List<SubtaskContext> subtaskContexts) {
        log.debug("合成思考历史");
        
        if (parentTaskContext.getWorkingMemory() == null) {
            parentTaskContext.setWorkingMemory(new WorkingMemory());
        }
        
        if (parentTaskContext.getWorkingMemory().getThoughtHistory() == null) {
            parentTaskContext.getWorkingMemory().setThoughtHistory(new ArrayList<>());
        }
        
        for (SubtaskContext subtaskContext : subtaskContexts) {
            if (subtaskContext.getOutputContext() != null && 
                subtaskContext.getOutputContext().getThoughtHistory() != null) {
                
                parentTaskContext.getWorkingMemory().getThoughtHistory()
                    .addAll(subtaskContext.getOutputContext().getThoughtHistory());
            }
        }
        
        parentTaskContext.getWorkingMemory().getThoughtHistory().sort(
            (r1, r2) -> r1.getTimestamp().compareTo(r2.getTimestamp()));
        
        log.debug("思考历史合成完成，总数量: {}", 
            parentTaskContext.getWorkingMemory().getThoughtHistory().size());
    }

    /**
     * 更新任务状态
     * @param parentTaskContext 父任务上下文
     * @param subtaskContexts 子任务上下文列表
     */
    private void updateTaskState(TaskContext parentTaskContext, List<SubtaskContext> subtaskContexts) {
        log.debug("更新任务状态");
        
        if (parentTaskContext.getTaskState() == null) {
            parentTaskContext.setTaskState(new TaskState());
        }
        
        if (parentTaskContext.getTaskState().getSubtaskStatuses() == null) {
            parentTaskContext.getTaskState().setSubtaskStatuses(new ArrayList<>());
        }
        
        int completedCount = 0;
        int failedCount = 0;
        int totalProgress = 0;
        
        for (SubtaskContext subtaskContext : subtaskContexts) {
            SubtaskStatus subtaskStatus = new SubtaskStatus();
            subtaskStatus.setSubtaskId(subtaskContext.getSubtaskId());
            
            if (subtaskContext.getOutputContext() != null) {
                String statusStr = subtaskContext.getOutputContext().getStatus();
                subtaskStatus.setStatus(statusStr);
                
                if ("COMPLETED".equals(statusStr)) {
                    completedCount++;
                } else if ("FAILED".equals(statusStr)) {
                    failedCount++;
                }
            }
            
            parentTaskContext.getTaskState().getSubtaskStatuses().add(subtaskStatus);
        }
        
        int totalSubtasks = subtaskContexts.size();
        int progress = (totalSubtasks > 0) ? (completedCount * 100 / totalSubtasks) : 0;
        
        parentTaskContext.getTaskState().setProgress(progress);
        
        TaskStatus taskStatus;
        if (completedCount == totalSubtasks) {
            taskStatus = TaskStatus.COMPLETED;
        } else if (failedCount > 0) {
            taskStatus = TaskStatus.FAILED;
        } else {
            taskStatus = TaskStatus.IN_PROGRESS;
        }
        parentTaskContext.getTaskState().setStatus(taskStatus);
        
        log.debug("任务状态更新完成，状态: {}, 进度: {}", 
            parentTaskContext.getTaskState().getStatus(), 
            parentTaskContext.getTaskState().getProgress());
    }

    /**
     * 检查是否重复
     * @param result 中间结果
     * @param existingResults 已存在的结果列表
     * @return 是否重复
     */
    private boolean isDuplicate(IntermediateResult result, List<IntermediateResult> existingResults) {
        for (IntermediateResult existing : existingResults) {
            if (result.getResultId() != null && result.getResultId().equals(existing.getResultId())) {
                return true;
            }
            
            if (result.getContent() != null && result.getContent().equals(existing.getContent())) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * 生成最终结果摘要
     * @param parentTaskContext 父任务上下文
     * @return 结果摘要
     */
    public String generateResultSummary(TaskContext parentTaskContext) {
        log.debug("生成结果摘要");
        
        StringBuilder summary = new StringBuilder();
        
        summary.append("任务执行摘要:\n");
        summary.append("任务ID: ").append(parentTaskContext.getTaskId()).append("\n");
        
        TaskStatus taskStatus = parentTaskContext.getTaskState().getStatus();
        if (taskStatus != null) {
            summary.append("状态：").append(taskStatus.name()).append("\n");
        } else {
            summary.append("状态：").append(parentTaskContext.getTaskState().getStatus()).append("\n");
        }
        
        summary.append("进度: ").append(parentTaskContext.getTaskState().getProgress()).append("%\n");
        
        if (parentTaskContext.getTaskState().getSubtaskStatuses() != null) {
            summary.append("子任务状态:\n");
            for (SubtaskStatus subStatus : parentTaskContext.getTaskState().getSubtaskStatuses()) {
                summary.append("  - ").append(subStatus.getSubtaskId())
                      .append(": ").append(subStatus.getStatus()).append("\n");
            }
        }
        
        if (parentTaskContext.getWorkingMemory() != null && 
            parentTaskContext.getWorkingMemory().getIntermediateResults() != null) {
            summary.append("中间结果数量: ")
                  .append(parentTaskContext.getWorkingMemory().getIntermediateResults().size()).append("\n");
        }
        
        return summary.toString();
    }
}
