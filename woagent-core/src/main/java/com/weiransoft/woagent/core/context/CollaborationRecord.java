package com.weiransoft.woagent.core.context;

import java.time.Instant;

/**
 * 协作记录
 */
public class CollaborationRecord {
    
    /**
     * 记录ID
     */
    private String recordId;
    
    /**
     * 协作者ID
     */
    private String collaboratorId;
    
    /**
     * 协作内容
     */
    private String content;
    
    /**
     * 协作时间
     */
    private Instant timestamp;

    public String getRecordId() {
        return recordId;
    }

    public void setRecordId(String recordId) {
        this.recordId = recordId;
    }

    public String getCollaboratorId() {
        return collaboratorId;
    }

    public void setCollaboratorId(String collaboratorId) {
        this.collaboratorId = collaboratorId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
