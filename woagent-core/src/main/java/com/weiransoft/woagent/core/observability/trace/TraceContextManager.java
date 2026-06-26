package com.weiransoft.woagent.core.observability.trace;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TraceID 上下文管理器
 * 实现 TraceID 的跨方法传播和上下文管理
 * 
 * 功能特性：
 * - 使用 ThreadLocal 存储当前线程的 TraceID
 * - 支持父子 TraceID 的层级关系
 * - 提供 TraceID 的生成、获取和清除功能
 * - 支持跨线程的 TraceID 传播
 */
@Component
public class TraceContextManager {

    private static final Logger logger = LoggerFactory.getLogger(TraceContextManager.class);

    /**
     * ThreadLocal 存储当前线程的 TraceID
     */
    private static final ThreadLocal<String> currentTraceId = new ThreadLocal<>();

    /**
     * ThreadLocal 存储当前线程的 SpanID
     */
    private static final ThreadLocal<String> currentSpanId = new ThreadLocal<>();

    /**
     * ThreadLocal 存储父级 SpanID
     */
    private static final ThreadLocal<String> parentSpanId = new ThreadLocal<>();

    /**
     * 存储 TraceID 的层级关系
     */
    private final ConcurrentHashMap<String, String> traceHierarchy = new ConcurrentHashMap<>();

    /**
     * 生成新的 TraceID
     * 
     * @return 新生成的 TraceID
     */
    public String generateTraceId() {
        String traceId = UUID.randomUUID().toString().replace("-", "");
        logger.debug("生成新的 TraceID: {}", traceId);
        return traceId;
    }

    /**
     * 生成新的 SpanID
     * 
     * @return 新生成的 SpanID
     */
    public String generateSpanId() {
        String spanId = UUID.randomUUID().toString().substring(0, 16);
        logger.debug("生成新的 SpanID: {}", spanId);
        return spanId;
    }

    /**
     * 设置当前线程的 TraceID
     * 
     * @param traceId TraceID
     */
    public void setTraceId(String traceId) {
        currentTraceId.set(traceId);
        logger.trace("设置 TraceID: {}", traceId);
    }

    /**
     * 获取当前线程的 TraceID
     * 
     * @return 当前 TraceID，如果没有则生成新的
     */
    public String getTraceId() {
        String traceId = currentTraceId.get();
        if (traceId == null) {
            traceId = generateTraceId();
            setTraceId(traceId);
        }
        return traceId;
    }

    /**
     * 设置当前线程的 SpanID
     * 
     * @param spanId SpanID
     */
    public void setSpanId(String spanId) {
        currentSpanId.set(spanId);
        logger.trace("设置 SpanID: {}", spanId);
    }

    /**
     * 获取当前线程的 SpanID
     * 
     * @return 当前 SpanID，如果没有则生成新的
     */
    public String getSpanId() {
        String spanId = currentSpanId.get();
        if (spanId == null) {
            spanId = generateSpanId();
            setSpanId(spanId);
        }
        return spanId;
    }

    /**
     * 设置父级 SpanID
     * 
     * @param spanId 父级 SpanID
     */
    public void setParentSpanId(String spanId) {
        parentSpanId.set(spanId);
    }

    /**
     * 获取父级 SpanID
     * 
     * @return 父级 SpanID
     */
    public String getParentSpanId() {
        return parentSpanId.get();
    }

    /**
     * 开始一个新的 Span
     * 自动设置父子关系
     * 
     * @param spanName Span 名称
     * @return SpanID
     */
    public String beginSpan(String spanName) {
        String parentSpan = getSpanId();
        String newSpan = generateSpanId();
        
        setParentSpanId(parentSpan);
        setSpanId(newSpan);
        
        logger.trace("开始 Span: {} (parent: {})", spanName, parentSpan);
        return newSpan;
    }

    /**
     * 结束当前 Span
     * 恢复父级 SpanID
     */
    public void endSpan() {
        String parentSpan = getParentSpanId();
        if (parentSpan != null) {
            setSpanId(parentSpan);
            setParentSpanId(null);
        } else {
            currentSpanId.remove();
        }
        logger.trace("结束 Span");
    }

    /**
     * 清除当前线程的上下文
     * 防止内存泄漏
     */
    public void clear() {
        currentTraceId.remove();
        currentSpanId.remove();
        parentSpanId.remove();
        logger.trace("清除 Trace 上下文");
    }

    /**
     * 获取 Trace 层级关系
     * 
     * @param traceId TraceID
     * @return 父级 TraceID
     */
    public String getParentTraceId(String traceId) {
        return traceHierarchy.get(traceId);
    }

    /**
     * 设置 Trace 层级关系
     * 
     * @param traceId TraceID
     * @param parentTraceId 父级 TraceID
     */
    public void setParentTraceId(String traceId, String parentTraceId) {
        if (parentTraceId != null) {
            traceHierarchy.put(traceId, parentTraceId);
            logger.trace("设置 Trace 层级关系：{} -> {}", traceId, parentTraceId);
        }
    }

    /**
     * 获取当前 Trace 上下文信息
     * 
     * @return Trace 上下文信息
     */
    public TraceContextInfo getContextInfo() {
        return new TraceContextInfo(
                currentTraceId.get(),
                currentSpanId.get(),
                parentSpanId.get()
        );
    }

    /**
     * Trace 上下文信息类
     */
    public static class TraceContextInfo {
        private final String traceId;
        private final String spanId;
        private final String parentSpanId;

        public TraceContextInfo(String traceId, String spanId, String parentSpanId) {
            this.traceId = traceId;
            this.spanId = spanId;
            this.parentSpanId = parentSpanId;
        }

        public String getTraceId() {
            return traceId;
        }

        public String getSpanId() {
            return spanId;
        }

        public String getParentSpanId() {
            return parentSpanId;
        }

        @Override
        public String toString() {
            return String.format("TraceContextInfo{traceId='%s', spanId='%s', parentSpanId='%s'}",
                    traceId, spanId, parentSpanId);
        }
    }
}
