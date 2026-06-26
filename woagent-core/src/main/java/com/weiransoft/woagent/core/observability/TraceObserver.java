package com.weiransoft.woagent.core.observability;

import com.weiransoft.woagent.core.observability.trace.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 跟踪观察者
 * 将事件转换为跟踪数据并存储
 *
 * 根据可观测性模块 PRD：
 * - 支持将事件转换为跟踪数据
 * - 集成 TraceManager 进行跟踪管理
 * - 支持链路追踪的创建和管理
 */
public class TraceObserver implements Observer {

    private static final Logger logger = LoggerFactory.getLogger(TraceObserver.class);

    /**
     * 跟踪管理器
     */
    private final TraceManager traceManager;

    /**
     * 会话到跟踪的映射
     */
    private final Map<String, String> sessionTraceMap = new ConcurrentHashMap<>();

    /**
     * 观察者名称
     */
    private final String name = "TraceObserver";

    /**
     * 当前跟踪上下文（线程本地）
     */
    private final ThreadLocal<String> currentTraceId = new ThreadLocal<>();
    private final ThreadLocal<String> currentSpanId = new ThreadLocal<>();

    /**
     * 构造方法
     *
     * @param traceManager 跟踪管理器
     */
    public TraceObserver(TraceManager traceManager) {
        this.traceManager = traceManager;
        logger.info("TraceObserver initialized");
    }

    @Override
    public void recordEvent(ObserverEvent event) {
        try {
            processEvent(event);
        } catch (Exception e) {
            logger.error("Failed to process event: {}", event.getEventType(), e);
        }
    }

    @Override
    public void recordMetric(ObserverMetric metric) {
        String traceId = currentTraceId.get();
        String spanId = currentSpanId.get();

        if (spanId != null) {
            traceManager.addSpanAttribute(spanId, "metric_" + metric.getName(), metric.getValue())
                    .subscribe(
                        success -> {}, // 成功时什么都不做
                        error -> logger.warn("Failed to add metric to span: {}", spanId, error)
                    );
        }
    }

    @Override
    public void flush() {
        logger.debug("TraceObserver flush");
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void initialize(Map<String, Object> config) {
        logger.info("TraceObserver initialized with config: {}", config);
    }

    @Override
    public void shutdown() {
        currentTraceId.remove();
        currentSpanId.remove();
        sessionTraceMap.clear();
        logger.info("TraceObserver shutdown");
    }

    /**
     * 处理事件
     */
    private void processEvent(ObserverEvent event) {
        switch (event.getEventType()) {
            case AGENT_START:
                handleStartEvent(event);
                break;
            case AGENT_STOP:
                handleEndEvent(event, TraceData.TraceStatus.COMPLETED);
                break;
            case LLM_REQUEST:
                handleLlmRequestEvent(event);
                break;
            case LLM_RESPONSE:
                handleLlmResponseEvent(event);
                break;
            case TOOL_CALL_START:
                handleToolCallEvent(event);
                break;
            case TOOL_CALL_END:
                handleToolCallEndEvent(event);
                break;
            case ERROR:
                handleErrorEvent(event);
                break;
            default:
                handleGenericEvent(event);
        }
    }

    /**
     * 处理开始事件
     */
    private void handleStartEvent(ObserverEvent event) {
        String name = event.getMessage();
        Map<String, Object> attributes = event.getMetadata();

        traceManager.startTrace(name, attributes)
                .subscribe(trace -> {
                    String traceId = trace.getTraceId();
                    currentTraceId.set(traceId);

                    if (event.getSessionId() != null) {
                        sessionTraceMap.put(event.getSessionId(), traceId);
                    }

                    traceManager.startSpan(traceId, null, "main", SpanData.SpanType.AGENT)
                            .subscribe(span -> {
                                currentSpanId.set(span.getSpanId());
                                addEventAttributes(span.getSpanId(), event);
                            });
                });
    }

    /**
     * 处理结束事件
     */
    private void handleEndEvent(ObserverEvent event, TraceData.TraceStatus status) {
        String spanId = currentSpanId.get();
        String traceId = currentTraceId.get();

        if (spanId != null) {
            traceManager.endSpan(spanId, SpanData.SpanStatus.OK)
                    .subscribe();
            currentSpanId.remove();
        }

        if (traceId != null) {
            traceManager.endTrace(traceId, status)
                    .subscribe();
            currentTraceId.remove();
        }

        if (event.getSessionId() != null) {
            sessionTraceMap.remove(event.getSessionId());
        }
    }

    /**
     * 处理 LLM 请求事件
     */
    private void handleLlmRequestEvent(ObserverEvent event) {
        String traceId = getOrCreateTraceId(event);
        String parentSpanId = currentSpanId.get();

        traceManager.startSpan(traceId, parentSpanId, "llm_request", SpanData.SpanType.LLM)
                .subscribe(span -> {
                    currentSpanId.set(span.getSpanId());
                    addEventAttributes(span.getSpanId(), event);
                    if (event.getProvider() != null) {
                        traceManager.addSpanAttribute(span.getSpanId(), "provider", event.getProvider())
                                .subscribe();
                    }
                });
    }

    /**
     * 处理 LLM 响应事件
     */
    private void handleLlmResponseEvent(ObserverEvent event) {
        String spanId = currentSpanId.get();
        if (spanId != null) {
            addEventAttributes(spanId, event);
            if (event.getDurationMs() != null) {
                traceManager.addSpanAttribute(spanId, "duration_ms", event.getDurationMs())
                        .subscribe();
            }
            traceManager.endSpan(spanId, SpanData.SpanStatus.OK)
                    .subscribe();
            currentSpanId.remove();
        }
    }

    /**
     * 处理工具调用事件
     */
    private void handleToolCallEvent(ObserverEvent event) {
        String traceId = getOrCreateTraceId(event);
        String parentSpanId = currentSpanId.get();

        traceManager.startSpan(traceId, parentSpanId, "tool_call", SpanData.SpanType.TOOL)
                .subscribe(span -> {
                    currentSpanId.set(span.getSpanId());
                    addEventAttributes(span.getSpanId(), event);
                });
    }

    /**
     * 处理工具调用结束事件
     */
    private void handleToolCallEndEvent(ObserverEvent event) {
        String spanId = currentSpanId.get();
        if (spanId != null) {
            addEventAttributes(spanId, event);
            if (event.getDurationMs() != null) {
                traceManager.addSpanAttribute(spanId, "duration_ms", event.getDurationMs())
                        .subscribe();
            }
            traceManager.endSpan(spanId, SpanData.SpanStatus.OK)
                    .subscribe();
            currentSpanId.remove();
        }
    }

    /**
     * 处理错误事件
     */
    private void handleErrorEvent(ObserverEvent event) {
        String spanId = currentSpanId.get();
        String traceId = currentTraceId.get();

        if (spanId != null) {
            SpanEvent errorEvent = new SpanEvent("error", event.getTimestamp());
            errorEvent.setAttribute("message", event.getMessage());
            if (event.getError() != null) {
                errorEvent.setAttribute("error", event.getError());
            }
            traceManager.addSpanEvent(spanId, errorEvent).subscribe();
            traceManager.endSpan(spanId, SpanData.SpanStatus.ERROR).subscribe();
            currentSpanId.remove();
        }

        if (traceId != null) {
            traceManager.endTrace(traceId, TraceData.TraceStatus.FAILED).subscribe();
            currentTraceId.remove();
        }
    }

    /**
     * 处理通用事件
     */
    private void handleGenericEvent(ObserverEvent event) {
        String spanId = currentSpanId.get();
        if (spanId != null) {
            SpanEvent spanEvent = new SpanEvent(event.getEventType().name(), event.getTimestamp());
            spanEvent.setAttribute("message", event.getMessage());
            traceManager.addSpanEvent(spanId, spanEvent).subscribe();
        }
    }

    /**
     * 获取或创建跟踪 ID
     */
    private String getOrCreateTraceId(ObserverEvent event) {
        String traceId = currentTraceId.get();

        if (traceId == null && event.getSessionId() != null) {
            traceId = sessionTraceMap.get(event.getSessionId());
        }

        if (traceId == null) {
            traceManager.startTrace("default_trace").block();
            traceId = currentTraceId.get();
        }

        return traceId;
    }

    /**
     * 添加事件属性到跨度
     */
    private void addEventAttributes(String spanId, ObserverEvent event) {
        Map<String, Object> metadata = event.getMetadata();
        if (metadata != null) {
            metadata.forEach((key, value) -> {
                traceManager.addSpanAttribute(spanId, key, value).subscribe();
            });
        }

        if (event.getAgentId() != null) {
            traceManager.addSpanAttribute(spanId, "agentId", event.getAgentId()).subscribe();
        }
        if (event.getSessionId() != null) {
            traceManager.addSpanAttribute(spanId, "sessionId", event.getSessionId()).subscribe();
        }
    }

    /**
     * 获取跟踪管理器
     */
    public TraceManager getTraceManager() {
        return traceManager;
    }

    /**
     * 设置当前跟踪 ID（用于外部使用）
     */
    public void setCurrentTraceId(String traceId) {
        currentTraceId.set(traceId);
    }

    /**
     * 获取当前跟踪 ID
     */
    public String getCurrentTraceId() {
        return currentTraceId.get();
    }

    /**
     * 设置当前跨度 ID（用于外部使用）
     */
    public void setCurrentSpanId(String spanId) {
        currentSpanId.set(spanId);
    }

    /**
     * 获取当前跨度 ID
     */
    public String getCurrentSpanId() {
        return currentSpanId.get();
    }
}
