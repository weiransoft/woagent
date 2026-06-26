package com.weiransoft.woagent.core.event;

/**
 * 基础事件类
 */
public abstract class BaseEvent implements Event {

    private final String eventType;
    private final long timestamp;
    private final String source;

    /**
     * 构造方法
     * @param eventType 事件类型
     * @param source 事件源
     */
    public BaseEvent(String eventType, String source) {
        this.eventType = eventType;
        this.timestamp = System.currentTimeMillis();
        this.source = source;
    }

    /**
     * 获取事件类型
     * @return 事件类型
     */
    @Override
    public String getEventType() {
        return eventType;
    }

    /**
     * 获取事件时间戳
     * @return 事件时间戳
     */
    @Override
    public long getTimestamp() {
        return timestamp;
    }

    /**
     * 获取事件源
     * @return 事件源
     */
    @Override
    public String getSource() {
        return source;
    }
}
