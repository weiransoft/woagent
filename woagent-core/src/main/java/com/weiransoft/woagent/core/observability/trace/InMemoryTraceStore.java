package com.weiransoft.woagent.core.observability.trace;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 内存跟踪存储实现
 * 使用 ConcurrentHashMap 存储跟踪数据，适合开发和测试环境
 */
public class InMemoryTraceStore implements TraceStore {

    private static final Logger logger = LoggerFactory.getLogger(InMemoryTraceStore.class);

    /**
     * 跟踪数据存储：traceId -> TraceData
     */
    private final Map<String, TraceData> traces = new ConcurrentHashMap<>();

    /**
     * 跨度索引：traceId -> list of SpanData
     */
    private final Map<String, List<SpanData>> spanIndex = new ConcurrentHashMap<>();

    @Override
    public Mono<Boolean> storeTrace(TraceData trace) {
        return Mono.fromCallable(() -> {
            String traceId = trace.getTraceId();
            traces.put(traceId, trace);
            logger.debug("Stored trace: {}", traceId);
            return true;
        }).onErrorResume(e -> {
            logger.error("Failed to store trace: {}", trace.getTraceId(), e);
            return Mono.just(false);
        });
    }

    @Override
    public Mono<Boolean> storeSpan(SpanData span) {
        return Mono.fromCallable(() -> {
            String traceId = span.getTraceId();
            spanIndex.computeIfAbsent(traceId, k -> new ArrayList<>()).add(span);
            logger.debug("Stored span: {} in trace: {}", span.getSpanId(), traceId);
            return true;
        }).onErrorResume(e -> {
            logger.error("Failed to store span: {}", span.getSpanId(), e);
            return Mono.just(false);
        });
    }

    @Override
    public Mono<TraceData> getTrace(String traceId) {
        return Mono.fromCallable(() -> {
            TraceData trace = traces.get(traceId);
            if (trace != null) {
                List<SpanData> spans = spanIndex.get(traceId);
                if (spans != null) {
                    for (SpanData span : spans) {
                        if (trace.getSpans().stream().noneMatch(s -> s.getSpanId().equals(span.getSpanId()))) {
                            trace.addSpan(span);
                        }
                    }
                }
            }
            return trace;
        });
    }

    @Override
    public Flux<TraceData> queryTraces(TraceQuery query) {
        return Flux.defer(() -> {
            List<TraceData> filteredTraces = traces.values().stream()
                    .filter(trace -> matchesQuery(trace, query))
                    .sorted(getComparator(query))
                    .skip(query.getOffset() != null ? query.getOffset() : 0)
                    .limit(query.getLimit() != null ? query.getLimit() : Integer.MAX_VALUE)
                    .collect(Collectors.toList());
            return Flux.fromIterable(filteredTraces);
        });
    }

    @Override
    public Mono<Long> countTraces(TraceQuery query) {
        return Mono.fromCallable(() -> 
            traces.values().stream()
                    .filter(trace -> matchesQuery(trace, query))
                    .count()
        );
    }

    @Override
    public Mono<Boolean> deleteTrace(String traceId) {
        return Mono.fromCallable(() -> {
            traces.remove(traceId);
            spanIndex.remove(traceId);
            logger.debug("Deleted trace: {}", traceId);
            return true;
        }).onErrorResume(e -> {
            logger.error("Failed to delete trace: {}", traceId, e);
            return Mono.just(false);
        });
    }

    @Override
    public Mono<Long> cleanupOldTraces(int daysToKeep) {
        return Mono.fromCallable(() -> {
            Instant cutoffTime = Instant.now().minusSeconds(daysToKeep * 86400L);
            List<String> oldTraceIds = traces.values().stream()
                    .filter(trace -> trace.getStartTime() != null && trace.getStartTime().isBefore(cutoffTime))
                    .map(TraceData::getTraceId)
                    .collect(Collectors.toList());
            
            oldTraceIds.forEach(traces::remove);
            oldTraceIds.forEach(spanIndex::remove);
            
            logger.info("Cleaned up {} old traces", oldTraceIds.size());
            return (long) oldTraceIds.size();
        });
    }

    @Override
    public String getName() {
        return "InMemoryTraceStore";
    }

    /**
     * 检查跟踪是否匹配查询条件
     */
    private boolean matchesQuery(TraceData trace, TraceQuery query) {
        if (!query.hasFilters()) {
            return true;
        }

        if (query.getTraceId() != null && !trace.getTraceId().equals(query.getTraceId())) {
            return false;
        }

        if (query.getTraceStatus() != null && trace.getStatus() != query.getTraceStatus()) {
            return false;
        }

        if (query.getStartTimeFrom() != null && trace.getStartTime() != null && 
            trace.getStartTime().isBefore(query.getStartTimeFrom())) {
            return false;
        }

        if (query.getStartTimeTo() != null && trace.getStartTime() != null && 
            trace.getStartTime().isAfter(query.getStartTimeTo())) {
            return false;
        }

        if (query.getEndTimeFrom() != null && trace.getEndTime() != null && 
            trace.getEndTime().isBefore(query.getEndTimeFrom())) {
            return false;
        }

        if (query.getEndTimeTo() != null && trace.getEndTime() != null && 
            trace.getEndTime().isAfter(query.getEndTimeTo())) {
            return false;
        }

        Long duration = trace.getDurationMs();
        if (query.getMinDurationMs() != null && (duration == null || duration < query.getMinDurationMs())) {
            return false;
        }

        if (query.getMaxDurationMs() != null && (duration == null || duration > query.getMaxDurationMs())) {
            return false;
        }

        Map<String, Object> traceAttributes = trace.getAttributes();
        for (Map.Entry<String, Object> filter : query.getAttributeFilters().entrySet()) {
            Object value = traceAttributes.get(filter.getKey());
            if (value == null || !value.equals(filter.getValue())) {
                return false;
            }
        }

        if (query.getAgentId() != null && !matchAttribute(traceAttributes, "agentId", query.getAgentId())) {
            return false;
        }

        if (query.getSessionId() != null && !matchAttribute(traceAttributes, "sessionId", query.getSessionId())) {
            return false;
        }

        if (query.getTaskId() != null && !matchAttribute(traceAttributes, "taskId", query.getTaskId())) {
            return false;
        }

        if (query.getSpanName() != null || query.getSpanType() != null || query.getSpanStatus() != null) {
            List<SpanData> spans = trace.getSpans();
            List<SpanData> indexedSpans = spanIndex.get(trace.getTraceId());
            if (indexedSpans != null) {
                spans = new ArrayList<>(spans);
                spans.addAll(indexedSpans);
            }

            boolean spanMatch = spans.stream().anyMatch(span -> {
                if (query.getSpanName() != null && !span.getName().equals(query.getSpanName())) {
                    return false;
                }
                if (query.getSpanType() != null && span.getType() != query.getSpanType()) {
                    return false;
                }
                if (query.getSpanStatus() != null && span.getStatus() != query.getSpanStatus()) {
                    return false;
                }
                return true;
            });

            if (!spanMatch) {
                return false;
            }
        }

        return true;
    }

    private boolean matchAttribute(Map<String, Object> attributes, String key, String expectedValue) {
        Object value = attributes.get(key);
        return value != null && value.toString().equals(expectedValue);
    }

    private Comparator<TraceData> getComparator(TraceQuery query) {
        Comparator<TraceData> comparator;
        switch (query.getSortBy()) {
            case "startTime":
                comparator = Comparator.comparing(trace -> trace.getStartTime() == null ? Instant.MIN : trace.getStartTime());
                break;
            case "endTime":
                comparator = Comparator.comparing(trace -> trace.getEndTime() == null ? Instant.MAX : trace.getEndTime());
                break;
            case "duration":
                comparator = Comparator.comparing(trace -> trace.getDurationMs() == null ? Long.MAX_VALUE : trace.getDurationMs());
                break;
            default:
                comparator = Comparator.comparing(trace -> trace.getStartTime() == null ? Instant.MIN : trace.getStartTime());
        }
        return query.isSortDesc() ? comparator.reversed() : comparator;
    }
}
