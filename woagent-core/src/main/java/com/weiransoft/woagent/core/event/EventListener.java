package com.weiransoft.woagent.core.event;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.function.Predicate;

/**
 * 事件监听器，用于监听特定类型的事件
 */
public class EventListener {

    private final String listenerId;
    private final String eventType;
    private final Predicate<Event> condition;
    private final EventHandler handler;

    /**
     * 构造方法
     * @param listenerId 监听器ID
     * @param eventType 事件类型
     * @param condition 事件条件
     * @param handler 事件处理器
     */
    public EventListener(String listenerId, String eventType, Predicate<Event> condition, EventHandler handler) {
        this.listenerId = listenerId;
        this.eventType = eventType;
        this.condition = condition;
        this.handler = handler;
    }

    /**
     * 处理事件
     * @param event 事件
     * @return 是否处理成功
     */
    public Mono<Boolean> handleEvent(Event event) {
        // 检查事件类型是否匹配
        if (!eventType.equals(event.getEventType())) {
            return Mono.just(false);
        }
        
        // 检查事件条件是否满足
        if (condition != null && !condition.test(event)) {
            return Mono.just(false);
        }
        
        // 处理事件
        return handler.handle(event);
    }

    /**
     * 获取监听器ID
     * @return 监听器ID
     */
    public String getListenerId() {
        return listenerId;
    }

    /**
     * 获取事件类型
     * @return 事件类型
     */
    public String getEventType() {
        return eventType;
    }

    /**
     * 获取事件条件
     * @return 事件条件
     */
    public Predicate<Event> getCondition() {
        return condition;
    }

    /**
     * 获取事件处理器
     * @return 事件处理器
     */
    public EventHandler getHandler() {
        return handler;
    }

    /**
     * 事件处理器接口
     */
    @FunctionalInterface
    public interface EventHandler {
        /**
         * 处理事件
         * @param event 事件
         * @return 是否处理成功
         */
        Mono<Boolean> handle(Event event);
    }
}
