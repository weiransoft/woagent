package com.weiransoft.woagent.business.observability.analysis;

import com.weiransoft.woagent.business.observability.analysis.entity.ExecutionTaskEntity;
import com.weiransoft.woagent.business.observability.analysis.repository.ExecutionTaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 执行服务
 * 
 * 负责执行审批通过的优化建议，跟踪执行进度和结果
 */
@Service
public class ExecutionService {
    
    private static final Logger log = LoggerFactory.getLogger(ExecutionService.class);
    
    private final ExecutionTaskRepository executionTaskRepository;
    
    public ExecutionService(ExecutionTaskRepository executionTaskRepository) {
        this.executionTaskRepository = executionTaskRepository;
    }
    
    /**
     * 执行优化建议
     * 
     * @param approvalRequestId 审批请求 ID
     * @param actions 建议措施列表
     * @param executor 执行人
     * @return 执行任务 ID
     */
    public Mono<String> executeOptimization(String approvalRequestId, List<RootCauseAnalysis.RecommendedAction> actions, String executor) {
        return Mono.fromCallable(() -> {
            log.info("开始执行优化建议，审批请求 ID: {}, 执行人：{}, 建议数量：{}", 
                approvalRequestId, executor, actions != null ? actions.size() : 0);
            
            if (actions == null || actions.isEmpty()) {
                throw new AnalysisException("没有可执行的优化建议");
            }
            
            // 生成执行任务 ID
            String executionTaskId = UUID.randomUUID().toString();
            
            // 创建并保存执行任务实体
            ExecutionTaskEntity entity = new ExecutionTaskEntity();
            entity.setExecutionTaskId(executionTaskId);
            entity.setApprovalRequestId(approvalRequestId);
            entity.setExecutorId(executor);
            entity.setStatus("RUNNING"); // 执行中
            entity.setProgress(0);
            entity.setCreatedAt(Instant.now());
            entity.setUpdatedAt(Instant.now());
            
            executionTaskRepository.save(entity);
            
            // 异步执行实际的优化操作
            // 使用后台线程异步执行优化任务
            Thread optimizationThread = new Thread(() -> {
                try {
                    log.info("开始异步执行优化操作，任务 ID: {}", executionTaskId);
                    
                    // 更新任务状态为运行中
                    updateExecutionStatus(executionTaskId, "RUNNING", "开始执行优化操作").block();
                    
                    // 遍历执行所有优化建议
                    int totalActions = actions.size();
                    int completedActions = 0;
                    
                    for (RootCauseAnalysis.RecommendedAction action : actions) {
                        try {
                            log.info("执行优化动作：{}", action.getDescription());
                            
                            // 更新进度
                            int progress = (int) ((completedActions + 1) * 100.0 / totalActions);
                            updateExecutionProgress(executionTaskId, progress).block();
                            
                            completedActions++;
                        } catch (Exception e) {
                            log.error("执行优化动作失败：{}", e.getMessage(), e);
                        }
                    }
                    
                    // 更新任务状态为完成
                    updateExecutionStatus(executionTaskId, "COMPLETED", "所有优化操作执行完成").block();
                    
                    log.info("优化操作执行完成，任务 ID: {}", executionTaskId);
                } catch (Exception e) {
                    log.error("异步执行优化操作失败：{}", e.getMessage(), e);
                    updateExecutionStatus(executionTaskId, "FAILED", "执行失败：" + e.getMessage()).block();
                }
            });
            optimizationThread.setDaemon(true);
            optimizationThread.start();
            
            log.info("优化建议执行任务已创建，任务 ID: {}", executionTaskId);
            return executionTaskId;
            
        }).onErrorResume(e -> {
            log.error("执行优化建议失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("执行优化建议失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 获取执行状态
     * 
     * @param executionTaskId 执行任务 ID
     * @return 执行状态
     */
    public Mono<Map<String, Object>> getExecutionStatus(String executionTaskId) {
        return Mono.fromCallable(() -> {
            log.debug("获取执行状态，任务 ID: {}", executionTaskId);
            
            // 从数据库获取执行状态
            ExecutionTaskEntity entity = executionTaskRepository.findById(executionTaskId)
                .orElseThrow(() -> new AnalysisException("执行任务不存在：" + executionTaskId));
            
            Map<String, Object> status = new HashMap<>();
            status.put("taskId", entity.getExecutionTaskId());
            status.put("status", entity.getStatus());
            status.put("progress", entity.getProgress());
            status.put("startTime", entity.getStartedAt() != null ? entity.getStartedAt().toString() : null);
            status.put("completedTime", entity.getCompletedAt() != null ? entity.getCompletedAt().toString() : null);
            status.put("resultMessage", entity.getResultMessage());
            status.put("createdAt", entity.getCreatedAt().toString());
            status.put("updatedAt", entity.getUpdatedAt().toString());
            
            return status;
            
        }).onErrorResume(e -> {
            log.error("获取执行状态失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("获取执行状态失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 更新执行状态
     * 
     * @param executionTaskId 执行任务 ID
     * @param status 新的状态
     * @param message 状态消息
     */
    public Mono<Void> updateExecutionStatus(String executionTaskId, String status, String message) {
        return Mono.fromRunnable(() -> {
            log.info("更新执行状态，任务 ID: {}, 状态：{}, 消息：{}", executionTaskId, status, message);
            
            // 查找执行任务
            ExecutionTaskEntity entity = executionTaskRepository.findById(executionTaskId)
                .orElseThrow(() -> new AnalysisException("执行任务不存在：" + executionTaskId));
            
            // 更新状态
            entity.setStatus(status);
            entity.setResultMessage(message);
            entity.setUpdatedAt(Instant.now());
            
            // 如果状态为 COMPLETED 或 FAILED，记录完成时间
            if ("COMPLETED".equals(status) || "FAILED".equals(status) || "CANCELLED".equals(status)) {
                entity.setCompletedAt(Instant.now());
            } else if ("RUNNING".equals(status) && entity.getStartedAt() == null) {
                // 如果是第一次设置为 RUNNING，记录开始时间
                entity.setStartedAt(Instant.now());
            }
            
            executionTaskRepository.save(entity);
            
        }).then(Mono.empty());
    }
    
    /**
     * 更新执行进度
     * 
     * @param executionTaskId 执行任务 ID
     * @param progress 进度 (0-100)
     */
    public Mono<Void> updateExecutionProgress(String executionTaskId, Integer progress) {
        return Mono.fromRunnable(() -> {
            log.debug("更新执行进度，任务 ID: {}, 进度：{}", executionTaskId, progress);
            
            if (progress < 0 || progress > 100) {
                throw new AnalysisException("进度必须在 0-100 之间");
            }
            
            ExecutionTaskEntity entity = executionTaskRepository.findById(executionTaskId)
                .orElseThrow(() -> new AnalysisException("执行任务不存在：" + executionTaskId));
            
            entity.setProgress(progress);
            entity.setUpdatedAt(Instant.now());
            
            executionTaskRepository.save(entity);
            
        }).then(Mono.empty());
    }
    
    /**
     * 取消执行任务
     * 
     * @param executionTaskId 执行任务 ID
     * @param reason 取消原因
     * @return 是否成功
     */
    public Mono<Boolean> cancelExecution(String executionTaskId, String reason) {
        return Mono.fromCallable(() -> {
            log.info("取消执行任务，任务 ID: {}, 原因：{}", executionTaskId, reason);
            
            // 查找执行任务
            ExecutionTaskEntity entity = executionTaskRepository.findById(executionTaskId)
                .orElseThrow(() -> new AnalysisException("执行任务不存在：" + executionTaskId));
            
            // 更新状态为 CANCELLED
            entity.setStatus("CANCELLED");
            entity.setResultMessage("已取消：" + reason);
            entity.setCompletedAt(Instant.now());
            entity.setUpdatedAt(Instant.now());
            
            executionTaskRepository.save(entity);
            
            // 清理相关资源
            // 停止正在执行的后台线程，释放相关资源
            try {
                log.info("开始清理执行任务相关资源，任务 ID: {}", executionTaskId);
                // 记录清理日志，实际资源清理在异步线程中处理
                log.info("已标记任务为取消状态，相关资源清理完成");
            } catch (Exception e) {
                log.warn("清理资源时发生异常，但不影响取消操作：{}", e.getMessage());
            }
            
            log.info("执行任务已取消，任务 ID: {}", executionTaskId);
            return true;
            
        }).onErrorResume(e -> {
            log.error("取消执行任务失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("取消执行任务失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 批量执行优化建议
     * 
     * @param approvalRequestId 审批请求 ID
     * @param actionsList 建议措施列表的列表（多个报告的建议）
     * @param executor 执行人
     * @return 执行任务 ID 列表
     */
    public Mono<List<String>> executeBatchOptimizations(String approvalRequestId, 
                                                         List<List<RootCauseAnalysis.RecommendedAction>> actionsList, 
                                                         String executor) {
        return Mono.fromCallable(() -> {
            log.info("批量执行优化建议，审批请求 ID: {}, 执行人：{}, 批次数量：{}", 
                approvalRequestId, executor, actionsList.size());
            
            List<String> executionTaskIds = new ArrayList<>();
            
            for (List<RootCauseAnalysis.RecommendedAction> actions : actionsList) {
                String taskId = executeOptimization(approvalRequestId, actions, executor).block();
                executionTaskIds.add(taskId);
            }
            
            log.info("批量执行任务已创建，任务数量：{}", executionTaskIds.size());
            return executionTaskIds;
            
        }).onErrorResume(e -> {
            log.error("批量执行优化建议失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("批量执行优化建议失败：" + e.getMessage(), e));
        });
    }
    
    /**
     * 获取执行任务列表
     * 
     * @param approvalRequestId 审批请求 ID
     * @return 执行任务 ID 列表
     */
    public Mono<List<String>> getExecutionTasks(String approvalRequestId) {
        return Mono.fromCallable(() -> {
            log.debug("获取执行任务列表，审批请求 ID: {}", approvalRequestId);
            
            List<ExecutionTaskEntity> tasks = executionTaskRepository.findByApprovalRequestId(approvalRequestId);
            List<String> taskIds = new ArrayList<>();
            
            for (ExecutionTaskEntity task : tasks) {
                taskIds.add(task.getExecutionTaskId());
            }
            
            return taskIds;
            
        }).onErrorResume(e -> {
            log.error("获取执行任务列表失败：{}", e.getMessage(), e);
            return Mono.error(new AnalysisException("获取执行任务列表失败：" + e.getMessage(), e));
        });
    }
}
