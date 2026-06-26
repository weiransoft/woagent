package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.business.task.entity.TaskHistoryEntity;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.business.task.entity.TaskEntity;
import com.weiransoft.woagent.business.task.repository.TaskHistoryRepository;
import com.weiransoft.woagent.business.task.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 任务统计管理器
 * 提供任务的统计和分析功能
 */
@Component
public class TaskStats {

    private final TaskRepository taskRepository;
    private final TaskHistoryRepository taskHistoryRepository;

    /**
     * 构造函数，通过构造器注入依赖
     * @param taskRepository 任务仓储
     * @param taskHistoryRepository 任务历史仓储
     */
    public TaskStats(TaskRepository taskRepository, TaskHistoryRepository taskHistoryRepository) {
        this.taskRepository = taskRepository;
        this.taskHistoryRepository = taskHistoryRepository;
    }

    /**
     * 获取任务状态统计
     * @return 各状态的任务数量
     */
    public Map<String, Long> getStatusStats() {
        List<TaskEntity> allTasks = taskRepository.findAll();
        return allTasks.stream()
                .collect(Collectors.groupingBy(
                        task -> task.getStatus() != null ? task.getStatus().name() : "UNKNOWN",
                        Collectors.counting()
                ));
    }

    /**
     * 获取任务优先级统计
     * @return 各优先级的任务数量
     */
    public Map<String, Long> getPriorityStats() {
        List<TaskEntity> allTasks = taskRepository.findAll();
        return allTasks.stream()
                .collect(Collectors.groupingBy(
                        task -> task.getPriority() != null ? task.getPriority().name() : "UNKNOWN",
                        Collectors.counting()
                ));
    }

    /**
     * 获取用户任务统计
     * @param userId 用户ID
     * @return 用户任务统计
     */
    public UserTaskStats getUserTaskStats(String userId) {
        List<TaskEntity> userTasks = taskRepository.findByAssignee(userId);
        
        long total = userTasks.size();
        long completed = userTasks.stream()
                .filter(t -> TaskStatus.COMPLETED.equals(t.getStatus()))
                .count();
        long inProgress = userTasks.stream()
                .filter(t -> TaskStatus.IN_PROGRESS.equals(t.getStatus()))
                .count();
        long pending = userTasks.stream()
                .filter(t -> TaskStatus.PENDING.equals(t.getStatus()))
                .count();
        long overdue = userTasks.stream()
                .filter(t -> isOverdue(t))
                .count();
        
        return new UserTaskStats(userId, total, completed, inProgress, pending, overdue);
    }

    /**
     * 获取团队任务统计
     * @param teamId 团队ID
     * @return 团队任务统计
     */
    public TeamTaskStats getTeamTaskStats(String teamId) {
        // 基于创建者ID关联团队任务，这里假设创建者属于指定团队
        // 实际实现中应该有团队成员映射关系，这里使用简化实现
        List<TaskEntity> allTasks = taskRepository.findAll();
        List<TaskEntity> teamTasks = allTasks.stream()
                // 假设creatorId包含团队信息，实际实现中应该通过团队成员关系查询
                .filter(t -> t.getCreatorId() != null && t.getCreatorId().contains(teamId))
                .collect(Collectors.toList());
        
        long total = teamTasks.size();
        long completed = teamTasks.stream()
                .filter(t -> TaskStatus.COMPLETED.equals(t.getStatus()))
                .count();
        long inProgress = teamTasks.stream()
                .filter(t -> TaskStatus.IN_PROGRESS.equals(t.getStatus()))
                .count();
        long pending = teamTasks.stream()
                .filter(t -> TaskStatus.PENDING.equals(t.getStatus()))
                .count();
        long cancelled = teamTasks.stream()
                .filter(t -> TaskStatus.CANCELLED.equals(t.getStatus()))
                .count();
        
        // 计算完成率
        double completionRate = total > 0 ? (double) completed / total * 100 : 0;
        
        // 计算平均完成时间
        double avgCompletionTime = calculateAverageCompletionTime(teamTasks);
        
        return new TeamTaskStats(teamId, total, completed, inProgress, pending, cancelled, 
                completionRate, avgCompletionTime);
    }

    /**
     * 获取任务活动统计（按时间段）
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 活动统计
     */
    public TaskActivityStats getActivityStats(long startTime, long endTime) {
        List<TaskHistoryEntity> history = taskHistoryRepository.findAll().stream()
                .filter(h -> h.getTimestamp() >= startTime && h.getTimestamp() <= endTime)
                .collect(Collectors.toList());
        
        long created = history.stream()
                .filter(h -> "任务创建".equals(h.getComment()))
                .count();
        long completed = history.stream()
                .filter(h -> "任务完成".equals(h.getComment()))
                .count();
        long cancelled = history.stream()
                .filter(h -> "任务取消".equals(h.getComment()))
                .count();
        
        return new TaskActivityStats(startTime, endTime, created, completed, cancelled);
    }

    /**
     * 获取任务完成时间趋势
     * @param days 天数
     * @return 每天完成的任务数量
     */
    public Map<String, Long> getCompletionTrend(int days) {
        long startTime = System.currentTimeMillis() - (days * 24L * 60 * 60 * 1000);
        
        Map<String, Long> trend = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            long dayStart = startTime + (i * 24L * 60 * 60 * 1000);
            long dayEnd = dayStart + (24L * 60 * 60 * 1000);
            
            final long dStart = dayStart;
            final long dEnd = dayEnd;
            
            long count = taskHistoryRepository.findAll().stream()
                    .filter(h -> "任务完成".equals(h.getComment()))
                    .filter(h -> h.getTimestamp() >= dStart && h.getTimestamp() < dEnd)
                    .count();
            
            String date = new java.text.SimpleDateFormat("yyyy-MM-dd")
                    .format(new Date(dayStart));
            trend.put(date, count);
        }
        
        return trend;
    }

    /**
     * 获取效率指标
     * @param userId 用户ID（可选）
     * @return 效率指标
     */
    public EfficiencyMetrics getEfficiencyMetrics(String userId) {
        List<TaskEntity> tasks;
        if (userId != null && !userId.isEmpty()) {
            tasks = taskRepository.findByAssignee(userId);
        } else {
            tasks = taskRepository.findAll();
        }
        
        // 计算平均完成任务时间
        double avgCompletionTime = calculateAverageCompletionTime(tasks);
        
        // 计算按时完成率
        double onTimeRate = calculateOnTimeRate(tasks);
        
        // 计算重新分配率
        double reassignmentRate = calculateReassignmentRate(tasks);
        
        return new EfficiencyMetrics(avgCompletionTime, onTimeRate, reassignmentRate);
    }

    /**
     * 获取任务分布（按标签或类型）
     * @return 任务分布
     */
    public Map<String, Long> getTaskDistribution() {
        List<TaskEntity> allTasks = taskRepository.findAll();
        return allTasks.stream()
                .collect(Collectors.groupingBy(
                        task -> task.getType() != null ? task.getType().name() : "UNCATEGORIZED",
                        Collectors.counting()
                ));
    }

    /**
     * 检查任务是否逾期
     * @param task 任务
     * @return 是否逾期
     */
    private boolean isOverdue(TaskEntity task) {
        if (TaskStatus.COMPLETED.equals(task.getStatus()) || 
            TaskStatus.CANCELLED.equals(task.getStatus())) {
            return false;
        }
        
        // 根据任务优先级和类型确定逾期时间阈值
        long overdueThresholdMs = getOverdueThresholdMs(task);
        
        // 检查任务是否超过逾期阈值
        return (System.currentTimeMillis() - task.getCreatedAt()) > overdueThresholdMs;
    }
    
    /**
     * 根据任务优先级和类型获取逾期时间阈值
     * @param task 任务
     * @return 逾期时间阈值（毫秒）
     */
    private long getOverdueThresholdMs(TaskEntity task) {
        // 基础时间（毫秒）
        long baseTimeMs;
        
        // 根据优先级调整基础时间
        if (TaskPriority.HIGH.equals(task.getPriority())) {
            // 高优先级任务：2天
            baseTimeMs = 2L * 24 * 60 * 60 * 1000;
        } else if (TaskPriority.MEDIUM.equals(task.getPriority())) {
            // 中优先级任务：5天
            baseTimeMs = 5L * 24 * 60 * 60 * 1000;
        } else {
            // 低优先级任务：7天
            baseTimeMs = 7L * 24 * 60 * 60 * 1000;
        }
        
        // 根据任务类型进一步调整
        switch (task.getType()) {
            case URGENT:
                // 紧急任务：减少50%
                return baseTimeMs / 2;
            case ROUTINE:
                // 常规任务：增加20%
                return (long) (baseTimeMs * 1.2);
            case COMPLEX:
                // 复杂任务：增加50%
                return (long) (baseTimeMs * 1.5);
            default:
                return baseTimeMs;
        }
    }

    /**
     * 计算平均完成时间
     * @param tasks 任务列表
     * @return 平均完成时间（毫秒）
     */
    private double calculateAverageCompletionTime(List<TaskEntity> tasks) {
        List<TaskEntity> completedTasks = tasks.stream()
                .filter(t -> TaskStatus.COMPLETED.equals(t.getStatus()))
                .filter(t -> t.getCreatedAt() > 0 && t.getUpdatedAt() > 0)
                .collect(Collectors.toList());
        
        if (completedTasks.isEmpty()) {
            return 0;
        }
        
        double totalTime = completedTasks.stream()
                .mapToLong(t -> t.getUpdatedAt() - t.getCreatedAt())
                .sum();
        
        return totalTime / completedTasks.size();
    }

    /**
     * 计算按时完成率
     * @param tasks 任务列表
     * @return 按时完成率
     */
    private double calculateOnTimeRate(List<TaskEntity> tasks) {
        List<TaskEntity> completedTasks = tasks.stream()
                .filter(t -> TaskStatus.COMPLETED.equals(t.getStatus()))
                .collect(Collectors.toList());
        
        if (completedTasks.isEmpty()) {
            return 100.0;
        }
        
        // 按时完成率：假设任务在创建后7天内完成算按时
        long sevenDaysMs = 7L * 24 * 60 * 60 * 1000;
        long onTime = completedTasks.stream()
                .filter(t -> t.getUpdatedAt() > 0)
                .filter(t -> (t.getUpdatedAt() - t.getCreatedAt()) <= sevenDaysMs)
                .count();
        
        return (double) onTime / completedTasks.size() * 100;
    }

    /**
     * 计算重新分配率
     * @param tasks 任务列表
     * @return 重新分配率
     */
    private double calculateReassignmentRate(List<TaskEntity> tasks) {
        if (tasks.isEmpty()) {
            return 0.0;
        }
        
        // 统计被多次分配的任务
        long reassigned = taskHistoryRepository.findAll().stream()
                .filter(h -> h.getComment() != null && h.getComment().contains("分配"))
                .map(TaskHistoryEntity::getTaskId)
                .collect(Collectors.toSet())
                .size();
        
        return (double) reassigned / tasks.size() * 100;
    }

    /**
     * 用户任务统计
     */
    public static class UserTaskStats {
        private final String userId;
        private final long total;
        private final long completed;
        private final long inProgress;
        private final long pending;
        private final long overdue;

        public UserTaskStats(String userId, long total, long completed, 
                           long inProgress, long pending, long overdue) {
            this.userId = userId;
            this.total = total;
            this.completed = completed;
            this.inProgress = inProgress;
            this.pending = pending;
            this.overdue = overdue;
        }

        public String getUserId() { return userId; }
        public long getTotal() { return total; }
        public long getCompleted() { return completed; }
        public long getInProgress() { return inProgress; }
        public long getPending() { return pending; }
        public long getOverdue() { return overdue; }
        
        public double getCompletionRate() {
            return total > 0 ? (double) completed / total * 100 : 0;
        }
    }

    /**
     * 团队任务统计
     */
    public static class TeamTaskStats {
        private final String teamId;
        private final long total;
        private final long completed;
        private final long inProgress;
        private final long pending;
        private final long cancelled;
        private final double completionRate;
        private final double avgCompletionTime;

        public TeamTaskStats(String teamId, long total, long completed, 
                           long inProgress, long pending, long cancelled,
                           double completionRate, double avgCompletionTime) {
            this.teamId = teamId;
            this.total = total;
            this.completed = completed;
            this.inProgress = inProgress;
            this.pending = pending;
            this.cancelled = cancelled;
            this.completionRate = completionRate;
            this.avgCompletionTime = avgCompletionTime;
        }

        public String getTeamId() { return teamId; }
        public long getTotal() { return total; }
        public long getCompleted() { return completed; }
        public long getInProgress() { return inProgress; }
        public long getPending() { return pending; }
        public long getCancelled() { return cancelled; }
        public double getCompletionRate() { return completionRate; }
        public double getAvgCompletionTime() { return avgCompletionTime; }
    }

    /**
     * 任务活动统计
     */
    public static class TaskActivityStats {
        private final long startTime;
        private final long endTime;
        private final long created;
        private final long completed;
        private final long cancelled;

        public TaskActivityStats(long startTime, long endTime, 
                               long created, long completed, long cancelled) {
            this.startTime = startTime;
            this.endTime = endTime;
            this.created = created;
            this.completed = completed;
            this.cancelled = cancelled;
        }

        public long getStartTime() { return startTime; }
        public long getEndTime() { return endTime; }
        public long getCreated() { return created; }
        public long getCompleted() { return completed; }
        public long getCancelled() { return cancelled; }
        
        public long getNetChange() { return created - completed - cancelled; }
    }

    /**
     * 效率指标
     */
    public static class EfficiencyMetrics {
        private final double avgCompletionTime;
        private final double onTimeRate;
        private final double reassignmentRate;

        public EfficiencyMetrics(double avgCompletionTime, double onTimeRate, 
                               double reassignmentRate) {
            this.avgCompletionTime = avgCompletionTime;
            this.onTimeRate = onTimeRate;
            this.reassignmentRate = reassignmentRate;
        }

        public double getAvgCompletionTime() { return avgCompletionTime; }
        public double getOnTimeRate() { return onTimeRate; }
        public double getReassignmentRate() { return reassignmentRate; }
        
        public double getScore() {
            // 综合评分：按时完成率权重60%，重新分配率权重20%，平均完成时间权重20%
            double timeScore = Math.max(0, 100 - (avgCompletionTime / 60000)); // 转换为分钟
            return onTimeRate * 0.6 + (100 - reassignmentRate) * 0.2 + timeScore * 0.2;
        }
    }
}
