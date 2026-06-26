package com.weiransoft.woagent.business.tools.observability;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.observability.trace.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 可观测性查询工具
 * 提供对跟踪数据的查询和分析功能，支持 LLM 动态调用
 */
@Component
public class ObservabilityQueryTool implements Tool {

    private static final Logger logger = LoggerFactory.getLogger(ObservabilityQueryTool.class);

    /**
     * 跟踪管理器
     */
    private final TraceManager traceManager;

    /**
     * 构造方法
     *
     * @param traceManager 跟踪管理器
     */
    public ObservabilityQueryTool(TraceManager traceManager) {
        this.traceManager = traceManager;
    }

    public String getToolId() {
        return "observability_query";
    }

    @Override
    public String getName() {
        return "observability_query";
    }

    @Override
    public String getDescription() {
        return "可观测性查询工具，用于查询和分析系统跟踪数据，包括链路追踪、性能指标等";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public String getCategory() {
        return "observability";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return Arrays.asList(
            ToolParameter.string("operation", "操作类型：get_trace（获取单个跟踪）、query_traces（查询跟踪列表）、count_traces（统计跟踪数量）", true),
            ToolParameter.string("trace_id", "跟踪ID（获取单个跟踪时必需）", false),
            ToolParameter.string("agent_id", "智能体ID（可选过滤条件）", false),
            ToolParameter.string("session_id", "会话ID（可选过滤条件）", false),
            ToolParameter.string("task_id", "任务ID（可选过滤条件）", false),
            ToolParameter.string("span_name", "跨度名称（可选过滤条件）", false),
            ToolParameter.string("span_type", "跨度类型（可选过滤条件）", false),
            ToolParameter.string("span_status", "跨度状态（可选过滤条件）", false),
            ToolParameter.string("trace_status", "跟踪状态（可选过滤条件）", false),
            ToolParameter.string("start_time_from", "开始时间（ISO格式，可选过滤条件）", false),
            ToolParameter.string("start_time_to", "开始时间（ISO格式，可选过滤条件）", false),
            ToolParameter.integer("min_duration_ms", "最小持续时间（毫秒，可选过滤条件）", false),
            ToolParameter.integer("max_duration_ms", "最大持续时间（毫秒，可选过滤条件）", false),
            ToolParameter.integer("limit", "结果数量限制", false),
            ToolParameter.integer("offset", "结果偏移量", false),
            ToolParameter.string("sort_by", "排序字段", false),
            ToolParameter.bool("sort_desc", "是否降序排序", false)
        );
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        String operation = context.getStringParameter("operation");
        long startTime = System.currentTimeMillis();
        
        try {
            switch (operation) {
                case "get_trace":
                    return getTrace(context).map(result -> addExecutionTime(result, startTime));
                case "query_traces":
                    return queryTraces(context).map(result -> addExecutionTime(result, startTime));
                case "count_traces":
                    return countTraces(context).map(result -> addExecutionTime(result, startTime));
                case "get_active_stats":
                    return getActiveStats().map(result -> addExecutionTime(result, startTime));
                default:
                    return Mono.just(ToolResult.failure(getName(), "未知的操作类型: " + operation, getExecutionTime(startTime)));
            }
        } catch (Exception e) {
            logger.error("执行可观测性查询失败", e);
            return Mono.just(ToolResult.failure(getName(), "执行失败: " + e.getMessage(), getExecutionTime(startTime)));
        }
    }
    
    /**
     * 添加执行时间到结果中
     */
    private ToolResult addExecutionTime(ToolResult result, long startTime) {
        long executionTime = getExecutionTime(startTime);
        return ToolResult.success(result.getToolName(), result.getOutput(), executionTime);
    }
    
    /**
     * 计算执行时间
     */
    private long getExecutionTime(long startTime) {
        return System.currentTimeMillis() - startTime;
    }

    /**
     * 获取单个跟踪
     */
    private Mono<ToolResult> getTrace(ToolExecutionContext context) {
        String traceId = context.getStringParameter("trace_id");
        if (traceId == null || traceId.trim().isEmpty()) {
            return Mono.just(ToolResult.failure(getName(), "trace_id 不能为空", 0));
        }

        return traceManager.getTrace(traceId)
                .map(trace -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("trace_id", trace.getTraceId());
                    result.put("status", trace.getStatus().name());
                    result.put("start_time", trace.getStartTime() != null ? trace.getStartTime().toString() : null);
                    result.put("end_time", trace.getEndTime() != null ? trace.getEndTime().toString() : null);
                    result.put("duration_ms", trace.getDurationMs());
                    result.put("attributes", trace.getAttributes());
                    result.put("spans", trace.getSpans().stream().map(this::spanToMap).collect(Collectors.toList()));
                    return ToolResult.success(getName(), result, 0);
                })
                .switchIfEmpty(Mono.just(ToolResult.failure(getName(), "未找到跟踪: " + traceId, 0)));
    }

    /**
     * 查询跟踪列表
     */
    private Mono<ToolResult> queryTraces(ToolExecutionContext context) {
        TraceQuery query = buildTraceQuery(context);
        
        return traceManager.queryTraces(query)
                .collectList()
                .map(traces -> {
                    List<Map<String, Object>> traceList = traces.stream()
                            .map(this::traceToSimpleMap)
                            .collect(Collectors.toList());
                    
                    Map<String, Object> result = new HashMap<>();
                    result.put("traces", traceList);
                    result.put("count", traceList.size());
                    return ToolResult.success(getName(), result, 0);
                });
    }

    /**
     * 统计跟踪数量
     */
    private Mono<ToolResult> countTraces(ToolExecutionContext context) {
        TraceQuery query = buildTraceQuery(context);
        
        return traceManager.countTraces(query)
                .map(count -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("count", count);
                    return ToolResult.success(getName(), result, 0);
                });
    }

    /**
     * 获取活动统计信息
     */
    private Mono<ToolResult> getActiveStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("active_trace_count", traceManager.getActiveTraceCount());
        stats.put("active_span_count", traceManager.getActiveSpanCount());
        stats.put("store_name", traceManager.getTraceStore().getName());
        return Mono.just(ToolResult.success(getName(), stats, 0));
    }

    /**
     * 构建跟踪查询
     */
    private TraceQuery buildTraceQuery(ToolExecutionContext context) {
        TraceQuery query = new TraceQuery();

        String traceId = context.getStringParameter("trace_id", null);
        if (traceId != null) {
            query.setTraceId(traceId);
        }
        String agentId = context.getStringParameter("agent_id", null);
        if (agentId != null) {
            query.setAgentId(agentId);
        }
        String sessionId = context.getStringParameter("session_id", null);
        if (sessionId != null) {
            query.setSessionId(sessionId);
        }
        String taskId = context.getStringParameter("task_id", null);
        if (taskId != null) {
            query.setTaskId(taskId);
        }
        String spanName = context.getStringParameter("span_name", null);
        if (spanName != null) {
            query.setSpanName(spanName);
        }
        String spanType = context.getStringParameter("span_type", null);
        if (spanType != null) {
            query.setSpanType(SpanData.SpanType.valueOf(spanType));
        }
        String spanStatus = context.getStringParameter("span_status", null);
        if (spanStatus != null) {
            query.setSpanStatus(SpanData.SpanStatus.valueOf(spanStatus));
        }
        String traceStatus = context.getStringParameter("trace_status", null);
        if (traceStatus != null) {
            query.setTraceStatus(TraceData.TraceStatus.valueOf(traceStatus));
        }
        String startTimeFrom = context.getStringParameter("start_time_from", null);
        if (startTimeFrom != null) {
            query.setStartTimeFrom(Instant.parse(startTimeFrom));
        }
        String startTimeTo = context.getStringParameter("start_time_to", null);
        if (startTimeTo != null) {
            query.setStartTimeTo(Instant.parse(startTimeTo));
        }
        Integer minDurationMs = context.getIntegerParameter("min_duration_ms");
        if (minDurationMs != null) {
            query.setMinDurationMs(minDurationMs.longValue());
        }
        Integer maxDurationMs = context.getIntegerParameter("max_duration_ms");
        if (maxDurationMs != null) {
            query.setMaxDurationMs(maxDurationMs.longValue());
        }
        Integer limit = context.getIntegerParameter("limit");
        if (limit != null) {
            query.setLimit(limit);
        }
        Integer offset = context.getIntegerParameter("offset");
        if (offset != null) {
            query.setOffset(offset);
        }
        String sortBy = context.getStringParameter("sort_by", null);
        if (sortBy != null) {
            query.setSortBy(sortBy);
        }
        Boolean sortDesc = context.getBooleanParameter("sort_desc");
        if (sortDesc != null) {
            query.setSortDesc(sortDesc);
        }

        return query;
    }

    /**
     * 将跟踪转换为简单的 Map
     */
    private Map<String, Object> traceToSimpleMap(TraceData trace) {
        Map<String, Object> map = new HashMap<>();
        map.put("trace_id", trace.getTraceId());
        map.put("status", trace.getStatus().name());
        map.put("start_time", trace.getStartTime() != null ? trace.getStartTime().toString() : null);
        map.put("end_time", trace.getEndTime() != null ? trace.getEndTime().toString() : null);
        map.put("duration_ms", trace.getDurationMs());
        map.put("span_count", trace.getSpans().size());
        map.put("attributes", trace.getAttributes());
        return map;
    }

    /**
     * 将跨度转换为 Map
     */
    private Map<String, Object> spanToMap(SpanData span) {
        Map<String, Object> map = new HashMap<>();
        map.put("span_id", span.getSpanId());
        map.put("parent_span_id", span.getParentSpanId());
        map.put("name", span.getName());
        map.put("type", span.getType().name());
        map.put("status", span.getStatus().name());
        map.put("start_time", span.getStartTime().toString());
        map.put("end_time", span.getEndTime() != null ? span.getEndTime().toString() : null);
        map.put("duration_ms", span.getDurationMs());
        map.put("attributes", span.getAttributes());
        map.put("events", span.getEvents().stream().map(this::eventToMap).collect(Collectors.toList()));
        return map;
    }

    /**
     * 将事件转换为 Map
     */
    private Map<String, Object> eventToMap(SpanEvent event) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", event.getName());
        map.put("timestamp", event.getTimestamp().toString());
        map.put("attributes", event.getAttributes());
        return map;
    }
}
