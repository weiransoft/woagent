package com.weiransoft.woagent.core.observability.trace;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 追踪管理器
 * 用于管理分布式追踪
 */
public class TraceManager {
    
    private final TraceStore traceStore;
    private final Map<String, TraceData> activeTraces;
    private final Map<String, SpanData> activeSpans;
    
    /**
     * 构造方法
     * @param traceStore 追踪存储
     */
    public TraceManager(TraceStore traceStore) {
        this.traceStore = traceStore;
        this.activeTraces = new ConcurrentHashMap<>();
        this.activeSpans = new ConcurrentHashMap<>();
    }
    
    /**
     * 获取追踪存储
     * @return 追踪存储
     */
    public TraceStore getTraceStore() {
        return traceStore;
    }
    
    /**
     * 开始一个新的追踪
     * @param operationName 操作名称
     * @return 追踪上下文
     */
    public Mono<TraceData> startTrace(String operationName) {
        return Mono.fromCallable(() -> {
            TraceData trace = new TraceData(java.util.UUID.randomUUID().toString())
                    .setAttribute("operation.name", operationName);
            trace.setStatus(TraceData.TraceStatus.IN_PROGRESS);
            trace.setStartTime(Instant.now());
            activeTraces.put(trace.getTraceId(), trace);
            traceStore.storeTrace(trace).subscribe();
            return trace;
        });
    }
    
    /**
     * 开始一个新的追踪
     * @param operationName 操作名称
     * @param attributes 追踪属性
     * @return 追踪上下文
     */
    public Mono<TraceData> startTrace(String operationName, Map<String, Object> attributes) {
        return Mono.fromCallable(() -> {
            TraceData trace = new TraceData(java.util.UUID.randomUUID().toString())
                    .setAttribute("operation.name", operationName);
            if (attributes != null) {
                attributes.forEach(trace::setAttribute);
            }
            trace.setStatus(TraceData.TraceStatus.IN_PROGRESS);
            trace.setStartTime(Instant.now());
            activeTraces.put(trace.getTraceId(), trace);
            traceStore.storeTrace(trace).subscribe();
            return trace;
        });
    }
    
    /**
     * 结束当前追踪
     * @param traceId 追踪ID
     * @param status 追踪状态
     * @return 结束追踪的结果
     */
    public Mono<Void> endTrace(String traceId, TraceData.TraceStatus status) {
        return Mono.fromRunnable(() -> {
            TraceData trace = activeTraces.get(traceId);
            if (trace != null) {
                trace.setStatus(status);
                trace.setEndTime(Instant.now());
                traceStore.storeTrace(trace).subscribe();
                activeTraces.remove(traceId);
            }
        });
    }
    
    /**
     * 开始一个新的跨度
     * @param traceId 追踪ID
     * @param parentSpanId 父跨度ID
     * @param name 跨度名称
     * @param type 跨度类型
     * @return 跨度数据
     */
    public Mono<SpanData> startSpan(String traceId, String parentSpanId, String name, SpanData.SpanType type) {
        return Mono.fromCallable(() -> {
            SpanData span = new SpanData(java.util.UUID.randomUUID().toString(), traceId, name)
                    .setType(type);
            if (parentSpanId != null) {
                span.setParentSpanId(parentSpanId);
            }
            span.setStatus(SpanData.SpanStatus.UNSET);
            span.setStartTime(Instant.now());
            activeSpans.put(span.getSpanId(), span);
            
            // 将跨度添加到追踪中
            TraceData trace = activeTraces.get(traceId);
            if (trace != null) {
                trace.addSpan(span);
            }
            
            return span;
        });
    }
    
    /**
     * 结束指定的跨度
     * @param spanId 跨度ID
     * @param status 跨度状态
     * @return 结束跨度的结果
     */
    public Mono<Void> endSpan(String spanId, SpanData.SpanStatus status) {
        return Mono.fromRunnable(() -> {
            SpanData span = activeSpans.get(spanId);
            if (span != null) {
                span.setStatus(status);
                span.setEndTime(Instant.now());
                activeSpans.remove(spanId);
                
                // 更新追踪存储
                TraceData trace = activeTraces.get(span.getTraceId());
                if (trace != null) {
                    traceStore.storeTrace(trace).subscribe();
                }
            }
        });
    }
    
    /**
     * 为跨度添加属性
     * @param spanId 跨度ID
     * @param key 属性键
     * @param value 属性值
     * @return 添加属性的结果
     */
    public Mono<Void> addSpanAttribute(String spanId, String key, Object value) {
        return Mono.fromRunnable(() -> {
            SpanData span = activeSpans.get(spanId);
            if (span != null) {
                span.setAttribute(key, value);
            }
        });
    }
    
    /**
     * 为跨度添加事件
     * @param spanId 跨度ID
     * @param event 跨度事件
     * @return 添加事件的结果
     */
    public Mono<Void> addSpanEvent(String spanId, SpanEvent event) {
        return Mono.fromRunnable(() -> {
            SpanData span = activeSpans.get(spanId);
            if (span != null) {
                span.addEvent(event);
            }
        });
    }
    
    /**
     * 获取指定的追踪
     * @param traceId 追踪ID
     * @return 追踪数据
     */
    public Mono<TraceData> getTrace(String traceId) {
        // 首先检查活跃追踪
        TraceData activeTrace = activeTraces.get(traceId);
        if (activeTrace != null) {
            return Mono.just(activeTrace);
        }
        // 然后从存储中获取
        return traceStore.getTrace(traceId);
    }
    
    /**
     * 查询追踪列表
     * @param query 查询条件
     * @return 追踪数据流
     */
    public Flux<TraceData> queryTraces(TraceQuery query) {
        return traceStore.queryTraces(query);
    }
    
    /**
     * 统计追踪数量
     * @param query 查询条件
     * @return 追踪数量
     */
    public Mono<Long> countTraces(TraceQuery query) {
        return traceStore.countTraces(query);
    }
    
    /**
     * 删除指定的追踪
     * @param traceId 追踪ID
     * @return 删除结果
     */
    public Mono<Boolean> deleteTrace(String traceId) {
        activeTraces.remove(traceId);
        return traceStore.deleteTrace(traceId);
    }
    
    /**
     * 获取活跃追踪数量
     * @return 活跃追踪数量
     */
    public long getActiveTraceCount() {
        return activeTraces.size();
    }
    
    /**
     * 获取活跃跨度数量
     * @return 活跃跨度数量
     */
    public long getActiveSpanCount() {
        return activeSpans.size();
    }
}
