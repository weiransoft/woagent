package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.Map;

/**
 * 知识条目
 */
public class KnowledgeEntry {

    private String entryId;
    private String title;
    private String content;
    private String category;
    private Map<String, Object> metadata;
    private Instant createdAt;

    // Getters and Setters
    public String getEntryId() { return entryId; }
    public void setEntryId(String entryId) { this.entryId = entryId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
