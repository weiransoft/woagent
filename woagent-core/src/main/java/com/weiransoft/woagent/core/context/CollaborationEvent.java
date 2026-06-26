package com.weiransoft.woagent.core.context;

import java.time.Instant;

/**
 * 协作事件
 */
public class CollaborationEvent {
    
    /**
     * 事件ID
     */
    private String eventId;
    
    /**
     * 协作者ID
     */
    private String collaboratorId;
    
    /**
     * 事件类型
     */
    private String eventType;
    
    /**
     * 事件内容
     */
    private String content;
    
    /**
     * 事件时间
     */
    private Instant timestamp;

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getCollaboratorId() {
        return collaboratorId;
    }

    public void setCollaboratorId(String collaboratorId) {
        this.collaboratorId = collaboratorId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }
    
    /**
     * 获取事件类型（别名方法）
     * @return 事件类型
     */
    public String getType() {
        return eventType;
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
