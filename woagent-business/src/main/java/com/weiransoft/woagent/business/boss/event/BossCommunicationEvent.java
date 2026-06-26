package com.weiransoft.woagent.business.boss.event;

import com.weiransoft.woagent.core.event.BaseEvent;

import java.util.Map;

/**
 * BOSS 通信事件
 * 用于 BOSS 批准、问题、反馈等通信场景
 *
 * @author Architect
 * @since 2026-04-03
 */
public class BossCommunicationEvent extends BaseEvent {

    private final String communicationType;
    private final Map<String, Object> data;

    /**
     * 构造方法
     *
     * @param communicationType 通信类型（APPROVAL_REQUEST, QUESTION_ASKED, FEEDBACK_RECEIVED 等）
     * @param source 事件源
     * @param data 事件数据
     */
    public BossCommunicationEvent(String communicationType, String source, Map<String, Object> data) {
        super("BOSS_COMMUNICATION", source);
        this.communicationType = communicationType;
        this.data = data;
    }

    public String getCommunicationType() {
        return communicationType;
    }

    public Map<String, Object> getData() {
        return data;
    }

    @Override
    public String toString() {
        return "BossCommunicationEvent{" +
                "communicationType='" + communicationType + '\'' +
                ", source='" + getSource() + '\'' +
                ", timestamp=" + getTimestamp() +
                ", data=" + data +
                '}';
    }
}
