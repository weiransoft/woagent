package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;

/**
 * 完成预测
 */
public class CompletionPrediction {

    private String workflowId;
    private long estimatedDurationMs;
    private double confidence;
    private Instant predictionTime;
    private Instant estimatedCompletionTime;

    // Getters and Setters
    public String getWorkflowId() { return workflowId; }
    public void setWorkflowId(String workflowId) { this.workflowId = workflowId; }
    public long getEstimatedDurationMs() { return estimatedDurationMs; }
    public void setEstimatedDurationMs(long estimatedDurationMs) { this.estimatedDurationMs = estimatedDurationMs; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public Instant getPredictionTime() { return predictionTime; }
    public void setPredictionTime(Instant predictionTime) { this.predictionTime = predictionTime; }
    public Instant getEstimatedCompletionTime() { return estimatedCompletionTime; }
    public void setEstimatedCompletionTime(Instant estimatedCompletionTime) { this.estimatedCompletionTime = estimatedCompletionTime; }
}
