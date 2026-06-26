package com.weiransoft.woagent.core.event;

/**
 * 任务事件类
 * 用于表示任务相关的系统事件
 */
public class TaskEvent implements Event {
    
    // 任务事件类型常量
    public static final String TYPE_TASK_CREATED = "task_created";
    public static final String TYPE_TASK_STATUS_CHANGED = "task_status_changed";
    public static final String TYPE_TASK_ASSIGNED = "task_assigned";
    public static final String TYPE_TASK_COMPLETED = "task_completed";
    public static final String TYPE_TASK_CANCELLED = "task_cancelled";
    public static final String TYPE_TASK_UPDATED = "task_updated";
    public static final String TYPE_TASK_DELETED = "task_deleted";

    private final String eventType;
    private final String taskId;
    private final String userId;
    private final String source;
    private final long timestamp;
    
    private Object oldValue;
    private Object newValue;
    private String comment;

    /**
     * 构造方法
     * @param eventType 事件类型
     * @param taskId 任务ID
     * @param userId 用户ID
     */
    public TaskEvent(String eventType, String taskId, String userId) {
        this.eventType = eventType;
        this.taskId = taskId;
        this.userId = userId;
        this.source = "TaskSystem";
        this.timestamp = System.currentTimeMillis();
    }

    /**
     * 构造方法（带值变更）
     * @param eventType 事件类型
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param oldValue 旧值
     * @param newValue 新值
     */
    public TaskEvent(String eventType, String taskId, String userId, Object oldValue, Object newValue) {
        this(eventType, taskId, userId);
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    /**
     * 构造方法（带评论）
     * @param eventType 事件类型
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param comment 评论
     */
    public TaskEvent(String eventType, String taskId, String userId, String comment) {
        this(eventType, taskId, userId);
        this.comment = comment;
    }

    @Override
    public String getEventType() {
        return eventType;
    }

    @Override
    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public String getSource() {
        return source;
    }

    /**
     * 获取任务ID
     * @return 任务ID
     */
    public String getTaskId() {
        return taskId;
    }

    /**
     * 获取用户ID
     * @return 用户ID
     */
    public String getUserId() {
        return userId;
    }

    /**
     * 获取旧值
     * @return 旧值
     */
    public Object getOldValue() {
        return oldValue;
    }

    /**
     * 获取新值
     * @return 新值
     */
    public Object getNewValue() {
        return newValue;
    }

    /**
     * 获取评论
     * @return 评论
     */
    public String getComment() {
        return comment;
    }

    /**
     * 获取时间戳
     * @return 时间戳
     */
    public long getTimestampInternal() {
        return timestamp;
    }
    
    /**
     * 获取事件类型（向后兼容）
     * @return 事件类型
     */
    public String getType() {
        return eventType;
    }

    @Override
    public String toString() {
        return String.format("TaskEvent{type='%s', taskId='%s', userId='%s', timestamp=%d}", 
                eventType, taskId, userId, timestamp);
    }
}