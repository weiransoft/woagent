package com.weiransoft.woagent.core.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 协作上下文构建器
 * 负责构建和管理群体智能协作的上下文
 * 
 * 核心功能：
 * 1. 构建协作上下文
 * 2. 更新协作上下文
 * 3. 管理协作历史
 * 4. 评估协作效果
 */
@Component
public class CollaborationContextBuilder {

    private static final Logger log = LoggerFactory.getLogger(CollaborationContextBuilder.class);

    /**
     * 构建协作上下文
     * @param taskId 任务ID
     * @param participants 参与者列表
     * @param collaborationGoal 协作目标
     * @return 协作上下文
     */
    public CollaborationContext buildCollaborationContext(String taskId, List<String> participants, 
                                                         String collaborationGoal) {
        log.info("构建协作上下文，任务ID: {}, 参与者数量: {}", taskId, participants.size());
        
        CollaborationContext collaborationContext = new CollaborationContext();
        collaborationContext.setCollaborationId(generateCollaborationId(taskId));
        collaborationContext.setParticipants(participants);
        collaborationContext.setCollaborationGoal(collaborationGoal);
        collaborationContext.setCollaborationStrategy(determineCollaborationStrategy(participants));
        collaborationContext.setCollaborationHistory(new ArrayList<>());
        collaborationContext.setCollaborationState(new CollaborationState());
        collaborationContext.setCollaborationMetrics(new CollaborationMetrics());
        
        CollaborationState state = collaborationContext.getCollaborationState();
        state.setStatus("INITIALIZED");
        state.setProgress(0);
        state.setCurrentPhase("PLANNING");
        
        CollaborationMetrics metrics = collaborationContext.getCollaborationMetrics();
        metrics.setMessageCount(0);
        metrics.setCollaborationCount(0);
        metrics.setEffectiveness(0.0);
        metrics.setSatisfaction(0.0);
        
        log.debug("协作上下文构建完成，协作ID: {}", collaborationContext.getCollaborationId());
        return collaborationContext;
    }

    /**
     * 更新协作上下文
     * @param collaborationContext 协作上下文
     * @param event 协作事件
     */
    public void updateCollaborationContext(CollaborationContext collaborationContext, CollaborationEvent event) {
        log.info("更新协作上下文，协作ID: {}, 事件类型: {}", 
            collaborationContext.getCollaborationId(), event.getType());
        
        if (collaborationContext.getCollaborationHistory() == null) {
            collaborationContext.setCollaborationHistory(new ArrayList<>());
        }
        
        collaborationContext.getCollaborationHistory().add(event);
        
        updateCollaborationState(collaborationContext, event);
        updateCollaborationMetrics(collaborationContext, event);
        
        log.debug("协作上下文更新完成");
    }

    /**
     * 更新协作状态
     * @param collaborationContext 协作上下文
     * @param event 协作事件
     */
    private void updateCollaborationState(CollaborationContext collaborationContext, CollaborationEvent event) {
        if (collaborationContext.getCollaborationState() == null) {
            collaborationContext.setCollaborationState(new CollaborationState());
        }
        
        CollaborationState state = collaborationContext.getCollaborationState();
        
        switch (event.getType()) {
            case "START":
                state.setStatus("IN_PROGRESS");
                state.setCurrentPhase("EXECUTION");
                break;
            case "PROGRESS":
                state.setProgress(Math.min(100, state.getProgress() + 10));
                break;
            case "COMPLETE":
                state.setStatus("COMPLETED");
                state.setProgress(100);
                state.setCurrentPhase("COMPLETED");
                break;
            case "FAIL":
                state.setStatus("FAILED");
                state.setCurrentPhase("FAILED");
                break;
            default:
                break;
        }
    }

    /**
     * 更新协作指标
     * @param collaborationContext 协作上下文
     * @param event 协作事件
     */
    private void updateCollaborationMetrics(CollaborationContext collaborationContext, CollaborationEvent event) {
        if (collaborationContext.getCollaborationMetrics() == null) {
            collaborationContext.setCollaborationMetrics(new CollaborationMetrics());
        }
        
        CollaborationMetrics metrics = collaborationContext.getCollaborationMetrics();
        
        metrics.setMessageCount(metrics.getMessageCount() + 1);
        
        if ("COLLABORATION".equals(event.getType())) {
            metrics.setCollaborationCount(metrics.getCollaborationCount() + 1);
        }
        
        if (metrics.getMessageCount() > 0) {
            metrics.setEffectiveness(calculateEffectiveness(collaborationContext));
            metrics.setSatisfaction(calculateSatisfaction(collaborationContext));
        }
    }

    /**
     * 计算协作效果
     * @param collaborationContext 协作上下文
     * @return 协作效果
     */
    private double calculateEffectiveness(CollaborationContext collaborationContext) {
        CollaborationMetrics metrics = collaborationContext.getCollaborationMetrics();
        CollaborationState state = collaborationContext.getCollaborationState();
        
        double effectiveness = 0.0;
        
        if (metrics.getCollaborationCount() > 0) {
            effectiveness = Math.min(1.0, metrics.getCollaborationCount() / 10.0);
        }
        
        if ("COMPLETED".equals(state.getStatus())) {
            effectiveness += 0.5;
        }
        
        return Math.min(1.0, effectiveness);
    }

    /**
     * 计算满意度
     * @param collaborationContext 协作上下文
     * @return 满意度
     */
    private double calculateSatisfaction(CollaborationContext collaborationContext) {
        CollaborationMetrics metrics = collaborationContext.getCollaborationMetrics();
        
        if (metrics.getMessageCount() == 0) {
            return 0.0;
        }
        
        double satisfaction = 0.5;
        
        if (metrics.getEffectiveness() > 0.8) {
            satisfaction += 0.3;
        }
        
        if (metrics.getCollaborationCount() > 5) {
            satisfaction += 0.2;
        }
        
        return Math.min(1.0, satisfaction);
    }

    /**
     * 确定协作策略
     * @param participants 参与者列表
     * @return 协作策略
     */
    private String determineCollaborationStrategy(List<String> participants) {
        if (participants.size() == 1) {
            return "SINGLE_AGENT";
        } else if (participants.size() <= 3) {
            return "COLLABORATIVE";
        } else {
            return "HIERARCHICAL";
        }
    }

    /**
     * 生成协作ID
     * @param taskId 任务ID
     * @return 协作ID
     */
    private String generateCollaborationId(String taskId) {
        return "COLL-" + taskId + "-" + System.currentTimeMillis();
    }

    /**
     * 评估协作效果
     * @param collaborationContext 协作上下文
     * @return 评估结果
     */
    public CollaborationEvaluation evaluateCollaboration(CollaborationContext collaborationContext) {
        log.info("评估协作效果，协作ID: {}", collaborationContext.getCollaborationId());
        
        CollaborationEvaluation evaluation = new CollaborationEvaluation();
        
        if (collaborationContext.getCollaborationMetrics() != null) {
            evaluation.setEffectiveness(collaborationContext.getCollaborationMetrics().getEffectiveness());
            evaluation.setSatisfaction(collaborationContext.getCollaborationMetrics().getSatisfaction());
            evaluation.setMessageCount(collaborationContext.getCollaborationMetrics().getMessageCount());
            evaluation.setCollaborationCount(collaborationContext.getCollaborationMetrics().getCollaborationCount());
        }
        
        if (collaborationContext.getCollaborationState() != null) {
            evaluation.setStatus(collaborationContext.getCollaborationState().getStatus());
            evaluation.setProgress(collaborationContext.getCollaborationState().getProgress());
        }
        
        evaluation.setEvaluationTime(Instant.now());
        
        log.debug("协作效果评估完成，效果: {}, 满意度: {}", 
            evaluation.getEffectiveness(), evaluation.getSatisfaction());
        
        return evaluation;
    }
}

/**
 * 协作评估结果
 */
class CollaborationEvaluation {
    private double effectiveness;
    private double satisfaction;
    private int messageCount;
    private int collaborationCount;
    private String status;
    private int progress;
    private Instant evaluationTime;

    public double getEffectiveness() {
        return effectiveness;
    }

    public void setEffectiveness(double effectiveness) {
        this.effectiveness = effectiveness;
    }

    public double getSatisfaction() {
        return satisfaction;
    }

    public void setSatisfaction(double satisfaction) {
        this.satisfaction = satisfaction;
    }

    public int getMessageCount() {
        return messageCount;
    }

    public void setMessageCount(int messageCount) {
        this.messageCount = messageCount;
    }

    public int getCollaborationCount() {
        return collaborationCount;
    }

    public void setCollaborationCount(int collaborationCount) {
        this.collaborationCount = collaborationCount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public Instant getEvaluationTime() {
        return evaluationTime;
    }

    public void setEvaluationTime(Instant evaluationTime) {
        this.evaluationTime = evaluationTime;
    }
}
