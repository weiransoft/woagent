package com.weiransoft.woagent.business.workflow;

import com.weiransoft.woagent.core.event.Event;
import com.weiransoft.woagent.core.event.EventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.function.Predicate;

/**
 * 工作流事件监听器，用于监听事件并触发工作流执行
 */
@Component
public class WorkflowEventListener extends EventListener {

    private static final Logger logger = LoggerFactory.getLogger(WorkflowEventListener.class);

    private String workflowId;
    private Map<String, Object> context;

    /**
     * 构造方法，用于 Spring 自动注入
     * @param workflowManager 工作流管理器
     */
    @Autowired
    public WorkflowEventListener(WorkflowManager workflowManager) {
        super("default-workflow-listener", "workflow", event -> true, event -> Mono.just(true));
        this.workflowId = "";
        this.context = Map.of();
    }

    /**
     * 构造方法
     * @param listenerId 监听器 ID
     * @param eventType 事件类型
     * @param condition 事件条件
     * @param workflowManager 工作流管理器
     * @param workflowId 工作流 ID
     * @param context 执行上下文
     */
    public WorkflowEventListener(String listenerId, String eventType, Predicate<Event> condition, WorkflowManager workflowManager, String workflowId, Map<String, Object> context) {
        super(listenerId, eventType, condition, event -> handleWorkflowEvent(event, workflowManager, workflowId, context));
        this.workflowId = workflowId;
        this.context = context;
    }

    /**
     * 处理工作流事件
     * @param event 事件
     * @param workflowManager 工作流管理器
     * @param workflowId 工作流 ID
     * @param context 执行上下文
     * @return 是否处理成功
     */
    private static Mono<Boolean> handleWorkflowEvent(Event event, WorkflowManager workflowManager, String workflowId, Map<String, Object> context) {
        try {
            logger.info("触发工作流执行：workflowId={}, eventType={}", workflowId, event.getEventType());
            
            // 执行工作流
            return workflowManager.executeWorkflow(workflowId, context)
                    .map(execution -> {
                        logger.info("工作流执行成功：workflowId={}, executionId={}", workflowId, execution.getExecutionId());
                        return true;
                    })
                    .onErrorResume(error -> {
                        logger.error("工作流执行失败：workflowId={}, error={}", workflowId, error.getMessage(), error);
                        return Mono.just(false);
                    });
        } catch (Exception e) {
            logger.error("处理工作流事件异常：workflowId={}, error={}", workflowId, e.getMessage(), e);
            return Mono.just(false);
        }
    }

    /**
     * 获取工作流 ID
     * @return 工作流 ID
     */
    public String getWorkflowId() {
        return workflowId;
    }

    /**
     * 获取执行上下文
     * @return 执行上下文
     */
    public Map<String, Object> getContext() {
        return context;
    }
}
