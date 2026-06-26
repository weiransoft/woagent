package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.core.event.Event;
import com.weiransoft.woagent.core.event.EventBus;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * 工作流事件管理器，用于管理工作流事件监听器
 */
@Component
public class WorkflowEventManager {

    private final EventBus eventBus;
    private final WorkflowManager workflowManager;
    private final Map<String, WorkflowEventListener> workflowListeners;

    /**
     * 构造方法
     * @param eventBus 事件总线
     * @param workflowManager 工作流管理器
     */
    public WorkflowEventManager(EventBus eventBus, WorkflowManager workflowManager) {
        this.eventBus = eventBus;
        this.workflowManager = workflowManager;
        this.workflowListeners = new ConcurrentHashMap<>();
    }

    /**
     * 添加工作流事件监听器
     * @param eventType 事件类型
     * @param condition 事件条件
     * @param workflowId 工作流ID
     * @param context 执行上下文
     * @return 监听器ID
     */
    public Mono<String> addWorkflowListener(String eventType, Predicate<Event> condition, String workflowId, Map<String, Object> context) {
        String listenerId = java.util.UUID.randomUUID().toString();
        WorkflowEventListener listener = new WorkflowEventListener(
                listenerId,
                eventType,
                condition,
                workflowManager,
                workflowId,
                context
        );
        
        workflowListeners.put(listenerId, listener);
        return eventBus.addListener(listener)
                .map(success -> listenerId);
    }

    /**
     * 移除工作流事件监听器
     * @param listenerId 监听器ID
     * @return 是否成功
     */
    public Mono<Boolean> removeWorkflowListener(String listenerId) {
        WorkflowEventListener listener = workflowListeners.remove(listenerId);
        if (listener != null) {
            return eventBus.removeListener(listenerId);
        }
        return Mono.just(false);
    }

    /**
     * 获取工作流事件监听器
     * @param listenerId 监听器ID
     * @return 监听器
     */
    public Mono<WorkflowEventListener> getWorkflowListener(String listenerId) {
        return Mono.justOrEmpty(workflowListeners.get(listenerId));
    }

    /**
     * 获取所有工作流事件监听器
     * @return 监听器映射
     */
    public Mono<Map<String, WorkflowEventListener>> getAllWorkflowListeners() {
        return Mono.just(workflowListeners);
    }

    /**
     * 根据工作流ID获取监听器
     * @param workflowId 工作流ID
     * @return 监听器映射
     */
    public Mono<Map<String, WorkflowEventListener>> getListenersByWorkflowId(String workflowId) {
        Map<String, WorkflowEventListener> filteredListeners = workflowListeners.entrySet().stream()
                .filter(entry -> entry.getValue().getWorkflowId().equals(workflowId))
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return Mono.just(filteredListeners);
    }

    /**
     * 根据事件类型获取监听器
     * @param eventType 事件类型
     * @return 监听器映射
     */
    public Mono<Map<String, WorkflowEventListener>> getListenersByEventType(String eventType) {
        Map<String, WorkflowEventListener> filteredListeners = workflowListeners.entrySet().stream()
                .filter(entry -> entry.getValue().getEventType().equals(eventType))
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return Mono.just(filteredListeners);
    }
}
