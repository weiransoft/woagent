package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.Map;

/**
 * 经验条目
 */
public class ExperienceEntry {

    private String entryId;
    private String taskDescription;
    private String outcome;
    private boolean successful;
    private Map<String, Object> lessons;
    private Instant recordedAt;

    // Getters and Setters
    public String getEntryId() { return entryId; }
    public void setEntryId(String entryId) { this.entryId = entryId; }
    public String getTaskDescription() { return taskDescription; }
    public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public boolean isSuccessful() { return successful; }
    public void setSuccessful(boolean successful) { this.successful = successful; }
    public Map<String, Object> getLessons() { return lessons; }
    public void setLessons(Map<String, Object> lessons) { this.lessons = lessons; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
