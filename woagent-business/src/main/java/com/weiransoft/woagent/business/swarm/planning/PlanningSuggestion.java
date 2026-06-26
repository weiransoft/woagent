package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.List;

/**
 * 规划建议
 */
public class PlanningSuggestion {

    private String taskDescription;
    private List<KnowledgeEntry> relevantKnowledge;
    private List<ExperienceEntry> similarExperiences;
    private List<String> recommendations;
    private Instant generatedAt;

    public PlanningSuggestion() {
        this.generatedAt = Instant.now();
    }

    // Getters and Setters
    public String getTaskDescription() { return taskDescription; }
    public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
    public List<KnowledgeEntry> getRelevantKnowledge() { return relevantKnowledge; }
    public void setRelevantKnowledge(List<KnowledgeEntry> relevantKnowledge) { this.relevantKnowledge = relevantKnowledge; }
    public List<ExperienceEntry> getSimilarExperiences() { return similarExperiences; }
    public void setSimilarExperiences(List<ExperienceEntry> similarExperiences) { this.similarExperiences = similarExperiences; }
    public List<String> getRecommendations() { return recommendations; }
    public void setRecommendations(List<String> recommendations) { this.recommendations = recommendations; }
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
}
