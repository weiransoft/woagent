package com.weiransoft.woagent.core.event;

import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 事件总线
 */
@Component
public class EventBus {

    private final ApplicationEventPublisher eventPublisher;
    private final Sinks.Many<Event> sink;
    private final Flux<Event> events;
    private final Map<String, EventListener> listeners;

    /**
     * 构造方法
     * @param eventPublisher 应用事件发布器
     */
    public EventBus(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        this.sink = Sinks.many().multicast().onBackpressureBuffer();
        this.events = sink.asFlux();
        this.listeners = new ConcurrentHashMap<>();
        
        // 订阅所有事件，分发给监听器
        events.subscribe(this::dispatchEvent);
    }

    /**
     * 发布事件
     * @param event 事件
     * @return 是否成功
     */
    public boolean publish(Event event) {
        sink.tryEmitNext(event);
        eventPublisher.publishEvent(new EventApplicationEvent(event));
        return true;
    }

    /**
     * 订阅事件
     * @param eventType 事件类型
     * @param <T> 事件类型
     * @return 事件流
     */
    @SuppressWarnings("unchecked")
    public <T extends Event> Flux<T> subscribe(Class<T> eventType) {
        return events.filter(event -> eventType.isAssignableFrom(event.getClass()))
                .map(event -> (T) event);
    }

    /**
     * 订阅所有事件
     * @return 事件流
     */
    public Flux<Event> subscribe() {
        return events;
    }

    /**
     * 添加事件监听器
     * @param listener 事件监听器
     * @return 是否成功
     */
    public Mono<Boolean> addListener(EventListener listener) {
        listeners.put(listener.getListenerId(), listener);
        return Mono.just(true);
    }

    /**
     * 移除事件监听器
     * @param listenerId 监听器ID
     * @return 是否成功
     */
    public Mono<Boolean> removeListener(String listenerId) {
        return Mono.just(listeners.remove(listenerId) != null);
    }

    /**
     * 获取事件监听器
     * @param listenerId 监听器ID
     * @return 事件监听器
     */
    public Mono<EventListener> getListener(String listenerId) {
        return Mono.justOrEmpty(listeners.get(listenerId));
    }

    /**
     * 获取所有事件监听器
     * @return 事件监听器映射
     */
    public Mono<Map<String, EventListener>> getAllListeners() {
        return Mono.just(listeners);
    }

    /**
     * 根据事件类型获取监听器
     * @param eventType 事件类型
     * @return 事件监听器映射
     */
    public Mono<Map<String, EventListener>> getListenersByEventType(String eventType) {
        Map<String, EventListener> filteredListeners = listeners.entrySet().stream()
                .filter(entry -> entry.getValue().getEventType().equals(eventType))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return Mono.just(filteredListeners);
    }

    /**
     * 分发事件给监听器
     * @param event 事件
     */
    private void dispatchEvent(Event event) {
        listeners.values().forEach(listener -> {
            listener.handleEvent(event).subscribe();
        });
    }

    /**
     * 应用事件包装器
     */
    public static class EventApplicationEvent extends ApplicationEvent {

        /**
         * 构造方法
         * @param event 事件
         */
        public EventApplicationEvent(Event event) {
            super(event);
        }

        /**
         * 获取事件
         * @return 事件
         */
        public Event getEvent() {
            return (Event) getSource();
        }
    }
}