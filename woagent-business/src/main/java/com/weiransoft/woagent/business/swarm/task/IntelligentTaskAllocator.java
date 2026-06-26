package com.weiransoft.woagent.business.swarm.task;

import com.weiransoft.woagent.core.agent.Agent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 智能任务分配器
 * 
 * 根据智能体的负载和历史表现智能分配任务
 * 
 * 核心功能：
 * 1. 负载均衡
 * 2. 历史表现评估
 * 3. 动态权重调整
 * 4. 任务分配统计
 * 
 * @since 1.0.0
 */
@Component
public class IntelligentTaskAllocator {

    private static final Logger log = LoggerFactory.getLogger(IntelligentTaskAllocator.class);

    /**
     * 智能体当前负载
     */
    private final Map<String, Integer> agentWorkloads;

    /**
     * 智能体历史表现评分
     */
    private final Map<String, AgentPerformanceScore> performanceScores;

    /**
     * 任务分配历史
     */
    private final List<TaskAssignment> assignmentHistory;

    /**
     * 分配统计
     */
    private final AssignmentStatistics statistics;

    public IntelligentTaskAllocator() {
        this.agentWorkloads = new ConcurrentHashMap<>();
        this.performanceScores = new ConcurrentHashMap<>();
        this.assignmentHistory = new ArrayList<>(1000);
        this.statistics = new AssignmentStatistics();
        log.info("IntelligentTaskAllocator 初始化完成");
    }

    /**
     * 为任务分配最合适的智能体
     * 
     * @param taskRequirements 任务需求
     * @param availableAgents 可用智能体列表
     * @return 被选中的智能体，如果没有合适的则返回 null
     */
    public Optional<Agent> assignTask(TaskRequirements taskRequirements, List<Agent> availableAgents) {
        log.debug("开始分配任务：requirements={}, availableAgents={}", 
                 taskRequirements, availableAgents.size());

        if (availableAgents.isEmpty()) {
            log.warn("没有可用的智能体");
            return Optional.empty();
        }

        // 1. 计算每个智能体的综合评分
        Map<String, Double> agentScores = new HashMap<>();
        for (Agent agent : availableAgents) {
            double score = calculateAgentScore(agent, taskRequirements);
            agentScores.put(agent.getAgentId(), score);
            log.debug("智能体评分：agentId={}, score={}", agent.getAgentId(), score);
        }

        // 2. 选择评分最高的智能体
        Optional<Agent> bestAgent = availableAgents.stream()
            .max(Comparator.comparingDouble(a -> agentScores.getOrDefault(a.getAgentId(), 0.0)));

        // 3. 记录分配结果
        if (bestAgent.isPresent()) {
            recordAssignment(bestAgent.get(), taskRequirements, agentScores.get(bestAgent.get().getAgentId()));
            statistics.incrementTotalAssignments();
            log.info("任务分配成功：agentId={}, score={}", 
                    bestAgent.get().getAgentId(), agentScores.get(bestAgent.get().getAgentId()));
        } else {
            statistics.incrementFailedAssignments();
            log.warn("任务分配失败：无合适智能体");
        }

        return bestAgent;
    }

    /**
     * 计算智能体综合评分
     * 
     * @param agent 智能体
     * @param requirements 任务需求
     * @return 综合评分（0-100）
     */
    private double calculateAgentScore(Agent agent, TaskRequirements requirements) {
        String agentId = agent.getAgentId();
        
        // 1. 负载评分（权重 60%）- 负载越低评分越高
        double workloadScore = calculateWorkloadScore(agentId);
        
        // 2. 历史表现评分（权重 40%）
        double performanceScore = calculatePerformanceScore(agentId);

        // 3. 计算加权总分
        double totalScore = workloadScore * 0.6 + performanceScore * 0.4;

        log.debug("智能体评分详情：agentId={}, workload={}, performance={}, total={}",
                 agentId, workloadScore, performanceScore, totalScore);

        return totalScore;
    }

    /**
     * 计算负载评分
     * 
     * @param agentId 智能体 ID
     * @return 负载评分（0-100）
     */
    private double calculateWorkloadScore(String agentId) {
        int currentWorkload = agentWorkloads.getOrDefault(agentId, 0);
        
        // 负载越低，评分越高
        // 0 任务：100 分，10+ 任务：0 分
        double score = Math.max(0, 100 - (currentWorkload * 10));
        
        log.debug("负载评分：agentId={}, workload={}, score={}", 
                 agentId, currentWorkload, score);
        
        return score;
    }

    /**
     * 计算历史表现评分
     * 
     * @param agentId 智能体 ID
     * @return 表现评分（0-100）
     */
    private double calculatePerformanceScore(String agentId) {
        AgentPerformanceScore score = performanceScores.get(agentId);
        if (score == null) {
            return 50.0; // 默认中等评分
        }

        // 根据历史成功率计算评分
        double successRate = score.getSuccessRate();
        double avgQuality = score.getAverageQuality();
        
        double performanceScore = (successRate * 0.6 + avgQuality * 0.4) * 100;
        
        log.debug("表现评分：agentId={}, successRate={}, avgQuality={}, score={}",
                 agentId, successRate, avgQuality, performanceScore);
        
        return performanceScore;
    }

    /**
     * 更新智能体负载
     * 
     * @param agentId 智能体 ID
     * @param delta 负载变化量
     */
    public void updateWorkload(String agentId, int delta) {
        agentWorkloads.compute(agentId, (key, current) -> {
            int newValue = (current != null ? current : 0) + delta;
            return Math.max(0, newValue); // 确保不为负数
        });
        
        log.debug("更新负载：agentId={}, delta={}, newWorkload={}",
                 agentId, delta, agentWorkloads.get(agentId));
    }

    /**
     * 更新智能体表现评分
     * 
     * @param agentId 智能体 ID
     * @param success 是否成功
     * @param quality 完成质量（0-1）
     */
    public void updatePerformanceScore(String agentId, boolean success, double quality) {
        performanceScores.computeIfAbsent(agentId, k -> new AgentPerformanceScore(agentId));
        performanceScores.get(agentId).recordCompletion(success, quality);
        
        log.debug("更新表现评分：agentId={}, success={}, quality={}, newScore={}",
                 agentId, success, quality, performanceScores.get(agentId));
    }

    /**
     * 记录任务分配
     * 
     * @param agent 被分配的智能体
     * @param requirements 任务需求
     * @param score 分配评分
     */
    private void recordAssignment(Agent agent, TaskRequirements requirements, double score) {
        TaskAssignment assignment = new TaskAssignment();
        
        assignmentHistory.add(assignment);
        
        // 保持历史记录在合理范围内
        if (assignmentHistory.size() > 1000) {
            assignmentHistory.subList(0, assignmentHistory.size() - 500).clear();
        }
    }

    /**
     * 获取分配统计信息
     * 
     * @return 统计信息
     */
    public AssignmentStatistics getStatistics() {
        return statistics;
    }

    /**
     * 任务需求
     */
    public static class TaskRequirements {
        private final String taskType;
        private final int priority;

        public TaskRequirements(String taskType, int priority) {
            this.taskType = taskType;
            this.priority = priority;
        }

        public String getTaskType() { return taskType; }
        public int getPriority() { return priority; }

        @Override
        public String toString() {
            return String.format("TaskRequirements{type=%s, priority=%d}", taskType, priority);
        }
    }

    /**
     * 智能体表现评分
     */
    private static class AgentPerformanceScore {
        private final String agentId;
        private int totalTasks;
        private int successfulTasks;
        private double totalQuality;

        public AgentPerformanceScore(String agentId) {
            this.agentId = agentId;
            this.totalTasks = 0;
            this.successfulTasks = 0;
            this.totalQuality = 0.0;
        }

        public synchronized void recordCompletion(boolean success, double quality) {
            totalTasks++;
            if (success) {
                successfulTasks++;
            }
            totalQuality += quality;
        }

        public double getSuccessRate() {
            return totalTasks > 0 ? (double) successfulTasks / totalTasks : 0.0;
        }

        public double getAverageQuality() {
            return totalTasks > 0 ? totalQuality / totalTasks : 0.0;
        }

        @Override
        public String toString() {
            return String.format("AgentPerformanceScore{agentId=%s, total=%d, success=%d, rate=%.2f, quality=%.2f}",
                               agentId, totalTasks, successfulTasks, getSuccessRate(), getAverageQuality());
        }
    }

    /**
     * 任务分配记录
     */
    private static class TaskAssignment {
        public TaskAssignment() {
        }
    }

    /**
     * 分配统计
     */
    public static class AssignmentStatistics {
        private final java.util.concurrent.atomic.AtomicInteger totalAssignments = 
            new java.util.concurrent.atomic.AtomicInteger(0);
        private final java.util.concurrent.atomic.AtomicInteger failedAssignments = 
            new java.util.concurrent.atomic.AtomicInteger(0);

        public void incrementTotalAssignments() {
            totalAssignments.incrementAndGet();
        }

        public void incrementFailedAssignments() {
            failedAssignments.incrementAndGet();
        }

        public int getTotalAssignments() {
            return totalAssignments.get();
        }

        public int getFailedAssignments() {
            return failedAssignments.get();
        }

        public double getSuccessRate() {
            int total = totalAssignments.get();
            return total > 0 ? (double) (total - failedAssignments.get()) / total : 0.0;
        }

        @Override
        public String toString() {
            return String.format("AssignmentStatistics{total=%d, failed=%d, successRate=%.2f}",
                               totalAssignments.get(), failedAssignments.get(), getSuccessRate());
        }
    }
}
