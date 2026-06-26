package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.core.entity.WorkflowExecutionEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 工作流统计管理器
 * 提供工作流的统计和分析功能
 */
@Component
public class WorkflowStats {

    /**
     * 获取工作流执行状态统计
     * @return 各状态的工作流执行数量
     */
    public Map<String, Long> getStatusStats() {
        List<WorkflowExecutionEntity> allExecutions = List.of();
        return allExecutions.stream()
                .collect(Collectors.groupingBy(
                        execution -> execution.getStatus() != null ? execution.getStatus() : "UNKNOWN",
                        Collectors.counting()
                ));
    }

    /**
     * 获取工作流执行统计
     * @param workflowId 工作流ID
     * @return 工作流执行统计
     */
    public WorkflowExecutionStats getWorkflowExecutionStats(String workflowId) {
        List<WorkflowExecutionEntity> executions = List.of();
        
        long total = executions.size();
        long completed = executions.stream()
                .filter(e -> "COMPLETED".equals(e.getStatus()))
                .count();
        long failed = executions.stream()
                .filter(e -> "FAILED".equals(e.getStatus()))
                .count();
        long running = executions.stream()
                .filter(e -> "RUNNING".equals(e.getStatus()))
                .count();
        long cancelled = executions.stream()
                .filter(e -> "CANCELLED".equals(e.getStatus()))
                .count();
        
        // 计算平均执行时间
        double avgExecutionTime = calculateAverageExecutionTime(executions);
        
        // 计算成功率
        double successRate = total > 0 ? (double) completed / total * 100 : 0;
        
        return new WorkflowExecutionStats(workflowId, total, completed, failed, running, cancelled, 
                avgExecutionTime, successRate);
    }

    /**
     * 获取智能体工作流执行统计
     * @param agentId 智能体ID
     * @return 智能体工作流执行统计
     */
    public WorkflowExecutionStats getAgentWorkflowStats(String agentId) {
        List<WorkflowExecutionEntity> executions = List.of();
        
        long total = executions.size();
        long completed = executions.stream()
                .filter(e -> "COMPLETED".equals(e.getStatus()))
                .count();
        long failed = executions.stream()
                .filter(e -> "FAILED".equals(e.getStatus()))
                .count();
        long running = executions.stream()
                .filter(e -> "RUNNING".equals(e.getStatus()))
                .count();
        
        double avgExecutionTime = calculateAverageExecutionTime(executions);
        double successRate = total > 0 ? (double) completed / total * 100 : 0;
        
        return new WorkflowExecutionStats(agentId, total, completed, failed, running, 0, 
                avgExecutionTime, successRate);
    }

    /**
     * 获取工作流活动统计（按时间段）
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 活动统计
     */
    public WorkflowActivityStats getActivityStats(long startTime, long endTime) {
        List<WorkflowExecutionEntity> executions = List.of();
        
        long started = executions.size();
        long completed = executions.stream()
                .filter(e -> "COMPLETED".equals(e.getStatus()))
                .count();
        long failed = executions.stream()
                .filter(e -> "FAILED".equals(e.getStatus()))
                .count();
        
        return new WorkflowActivityStats(startTime, endTime, started, completed, failed);
    }

    /**
     * 获取执行时间趋势
     * @param days 天数
     * @return 每天执行的工作流数量
     */
    public Map<String, Long> getExecutionTrend(int days) {
        long startTime = System.currentTimeMillis() - (days * 24L * 60 * 60 * 1000);
        
        Map<String, Long> trend = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            long dayStart = startTime + (i * 24L * 60 * 60 * 1000);
            long dayEnd = dayStart + (24L * 60 * 60 * 1000);
            
            long count = 0;
            
            String date = new java.text.SimpleDateFormat("yyyy-MM-dd")
                    .format(new Date(dayStart));
            trend.put(date, count);
        }
        
        return trend;
    }

    /**
     * 获取效率指标
     * @param workflowId 工作流ID（可选）
     * @return 效率指标
     */
    public EfficiencyMetrics getEfficiencyMetrics(String workflowId) {
        List<WorkflowExecutionEntity> executions = List.of();
        
        // 计算平均执行时间
        double avgExecutionTime = calculateAverageExecutionTime(executions);
        
        // 计算成功率
        double successRate = calculateSuccessRate(executions);
        
        // 计算失败率
        double failureRate = calculateFailureRate(executions);
        
        return new EfficiencyMetrics(avgExecutionTime, successRate, failureRate);
    }

    /**
     * 获取Token使用统计
     * @param workflowId 工作流ID
     * @return Token使用统计
     */
    public TokenUsageStats getTokenUsageStats(String workflowId) {
        List<WorkflowExecutionEntity> executions = List.of();
        
        Long totalTokenUsage = executions.stream()
                .filter(e -> e.getTokenUsage() != null)
                .mapToLong(WorkflowExecutionEntity::getTokenUsage)
                .sum();
        
        Double avgTokenUsage = executions.stream()
                .filter(e -> e.getTokenUsage() != null)
                .mapToLong(WorkflowExecutionEntity::getTokenUsage)
                .average()
                .orElse(0.0);
        
        return new TokenUsageStats(workflowId, totalTokenUsage, avgTokenUsage, executions.size());
    }

    /**
     * 获取执行时间分布
     * @param workflowId 工作流ID
     * @return 执行时间分布
     */
    public Map<String, Long> getExecutionTimeDistribution(String workflowId) {
        Map<String, Long> distribution = new LinkedHashMap<>();
        distribution.put("0-1s", 0L);
        distribution.put("1-5s", 0L);
        distribution.put("5-30s", 0L);
        distribution.put("30s-1m", 0L);
        distribution.put("1m-5m", 0L);
        distribution.put("5m+", 0L);
        
        return distribution;
    }

    /**
     * 获取重试统计
     * @param workflowId 工作流ID
     * @return 重试统计
     */
    public RetryStats getRetryStats(String workflowId) {
        List<WorkflowExecutionEntity> executions = List.of();
        
        long totalRetries = executions.stream()
                .filter(e -> e.getRetryCount() != null)
                .mapToLong(WorkflowExecutionEntity::getRetryCount)
                .sum();
        
        long executionsWithRetry = executions.stream()
                .filter(e -> e.getRetryCount() != null && e.getRetryCount() > 0)
                .count();
        
        double avgRetries = executions.isEmpty() ? 0 : (double) totalRetries / executions.size();
        
        return new RetryStats(workflowId, totalRetries, executionsWithRetry, executions.size(), avgRetries);
    }

    /**
     * 计算平均执行时间
     * @param executions 执行列表
     * @return 平均执行时间（毫秒）
     */
    private double calculateAverageExecutionTime(List<WorkflowExecutionEntity> executions) {
        List<WorkflowExecutionEntity> completedExecutions = executions.stream()
                .filter(e -> e.getDurationMs() != null)
                .collect(Collectors.toList());
        
        if (completedExecutions.isEmpty()) {
            return 0;
        }
        
        double totalTime = completedExecutions.stream()
                .mapToLong(WorkflowExecutionEntity::getDurationMs)
                .sum();
        
        return totalTime / completedExecutions.size();
    }

    /**
     * 计算成功率
     * @param executions 执行列表
     * @return 成功率
     */
    private double calculateSuccessRate(List<WorkflowExecutionEntity> executions) {
        if (executions.isEmpty()) {
            return 100.0;
        }
        
        long completed = executions.stream()
                .filter(e -> "COMPLETED".equals(e.getStatus()))
                .count();
        
        return (double) completed / executions.size() * 100;
    }

    /**
     * 计算失败率
     * @param executions 执行列表
     * @return 失败率
     */
    private double calculateFailureRate(List<WorkflowExecutionEntity> executions) {
        if (executions.isEmpty()) {
            return 0.0;
        }
        
        long failed = executions.stream()
                .filter(e -> "FAILED".equals(e.getStatus()))
                .count();
        
        return (double) failed / executions.size() * 100;
    }

    /**
     * 工作流执行统计
     */
    public static class WorkflowExecutionStats {
        private final String workflowId;
        private final long total;
        private final long completed;
        private final long failed;
        private final long running;
        private final long cancelled;
        private final double avgExecutionTime;
        private final double successRate;

        public WorkflowExecutionStats(String workflowId, long total, long completed, long failed,
                                    long running, long cancelled, double avgExecutionTime, double successRate) {
            this.workflowId = workflowId;
            this.total = total;
            this.completed = completed;
            this.failed = failed;
            this.running = running;
            this.cancelled = cancelled;
            this.avgExecutionTime = avgExecutionTime;
            this.successRate = successRate;
        }

        public String getWorkflowId() { return workflowId; }
        public long getTotal() { return total; }
        public long getCompleted() { return completed; }
        public long getFailed() { return failed; }
        public long getRunning() { return running; }
        public long getCancelled() { return cancelled; }
        public double getAvgExecutionTime() { return avgExecutionTime; }
        public double getSuccessRate() { return successRate; }
    }

    /**
     * 工作流活动统计
     */
    public static class WorkflowActivityStats {
        private final long startTime;
        private final long endTime;
        private final long started;
        private final long completed;
        private final long failed;

        public WorkflowActivityStats(long startTime, long endTime, long started, 
                                   long completed, long failed) {
            this.startTime = startTime;
            this.endTime = endTime;
            this.started = started;
            this.completed = completed;
            this.failed = failed;
        }

        public long getStartTime() { return startTime; }
        public long getEndTime() { return endTime; }
        public long getStarted() { return started; }
        public long getCompleted() { return completed; }
        public long getFailed() { return failed; }
        
        public double getCompletionRate() {
            return started > 0 ? (double) completed / started * 100 : 0;
        }
    }

    /**
     * 效率指标
     */
    public static class EfficiencyMetrics {
        private final double avgExecutionTime;
        private final double successRate;
        private final double failureRate;

        public EfficiencyMetrics(double avgExecutionTime, double successRate, double failureRate) {
            this.avgExecutionTime = avgExecutionTime;
            this.successRate = successRate;
            this.failureRate = failureRate;
        }

        public double getAvgExecutionTime() { return avgExecutionTime; }
        public double getSuccessRate() { return successRate; }
        public double getFailureRate() { return failureRate; }
        
        public double getScore() {
            // 综合评分：成功率权重70%，失败率权重20%，执行时间权重10%
            double timeScore = Math.max(0, 100 - (avgExecutionTime / 1000)); // 转换为秒
            return successRate * 0.7 + (100 - failureRate) * 0.2 + timeScore * 0.1;
        }
    }

    /**
     * Token使用统计
     */
    public static class TokenUsageStats {
        private final String workflowId;
        private final long totalTokenUsage;
        private final double avgTokenUsage;
        private final int executionCount;

        public TokenUsageStats(String workflowId, long totalTokenUsage, 
                             double avgTokenUsage, int executionCount) {
            this.workflowId = workflowId;
            this.totalTokenUsage = totalTokenUsage;
            this.avgTokenUsage = avgTokenUsage;
            this.executionCount = executionCount;
        }

        public String getWorkflowId() { return workflowId; }
        public long getTotalTokenUsage() { return totalTokenUsage; }
        public double getAvgTokenUsage() { return avgTokenUsage; }
        public int getExecutionCount() { return executionCount; }
    }

    /**
     * 重试统计
     */
    public static class RetryStats {
        private final String workflowId;
        private final long totalRetries;
        private final long executionsWithRetry;
        private final int totalExecutions;
        private final double avgRetries;

        public RetryStats(String workflowId, long totalRetries, long executionsWithRetry,
                         int totalExecutions, double avgRetries) {
            this.workflowId = workflowId;
            this.totalRetries = totalRetries;
            this.executionsWithRetry = executionsWithRetry;
            this.totalExecutions = totalExecutions;
            this.avgRetries = avgRetries;
        }

        public String getWorkflowId() { return workflowId; }
        public long getTotalRetries() { return totalRetries; }
        public long getExecutionsWithRetry() { return executionsWithRetry; }
        public int getTotalExecutions() { return totalExecutions; }
        public double getAvgRetries() { return avgRetries; }
    }
}
