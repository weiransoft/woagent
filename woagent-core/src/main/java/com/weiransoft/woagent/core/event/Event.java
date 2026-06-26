package com.weiransoft.woagent.core.event;

import java.io.Serializable;

/**
 * 事件接口
 */
public interface Event extends Serializable {

    /**
     * 获取事件类型
     * @return 事件类型
     */
    String getEventType();

    /**
     * 获取事件时间戳
     * @return 事件时间戳
     */
    long getTimestamp();

    /**
     * 获取事件源
     * @return 事件源
     */
    String getSource();
}
