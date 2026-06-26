package com.weiransoft.woagent.core.event;

/**
 * 系统事件
 */
public class SystemEvent extends BaseEvent {

    /**
     * 系统事件类型
     */
    public static final String TYPE_SYSTEM_STARTUP = "system.startup";
    public static final String TYPE_SYSTEM_SHUTDOWN = "system.shutdown";
    public static final String TYPE_CRON_TRIGGERED = "cron.triggered";
    public static final String TYPE_HEALTH_CHECK = "health.check";

    private final String eventDetails;

    /**
     * 构造方法
     * @param eventType 事件类型
     * @param source 事件源
     * @param eventDetails 事件详情
     */
    public SystemEvent(String eventType, String source, String eventDetails) {
        super(eventType, source);
        this.eventDetails = eventDetails;
    }

    /**
     * 获取事件详情
     * @return 事件详情
     */
    public String getEventDetails() {
        return eventDetails;
    }
}
