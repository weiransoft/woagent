package com.weiransoft.woagent.core.observability.trace;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SQLite 跟踪存储实现
 * 使用 SQLite 数据库存储跟踪数据，适合单机环境
 */
public class SQLiteTraceStore implements TraceStore {

    private static final Logger logger = LoggerFactory.getLogger(SQLiteTraceStore.class);

    private static final String DEFAULT_DB_PATH = "WoAgent_traces.db";

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final String dbPath;

    private Connection connection;

    public SQLiteTraceStore() {
        this(DEFAULT_DB_PATH);
    }

    public SQLiteTraceStore(String dbPath) {
        this.dbPath = dbPath;
    }

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        return Mono.fromCallable(() -> {
            initializeDatabase();
            return true;
        }).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(e -> {
                    logger.error("Failed to initialize SQLite database", e);
                    return Mono.just(false);
                });
    }

    private void initializeDatabase() throws SQLException {
        if (connection == null || connection.isClosed()) {
            String url = "jdbc:sqlite:" + dbPath;
            connection = DriverManager.getConnection(url);
            createTables();
        }
    }

    private void createTables() throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("""
            CREATE TABLE IF NOT EXISTS traces (
                trace_id TEXT PRIMARY KEY,
                name TEXT,
                status TEXT NOT NULL,
                start_time TEXT,
                end_time TEXT,
                attributes TEXT,
                created_at TEXT DEFAULT CURRENT_TIMESTAMP
            )
            """)) {
            stmt.execute();
        }

        try (PreparedStatement stmt = connection.prepareStatement("""
            CREATE TABLE IF NOT EXISTS spans (
                span_id TEXT PRIMARY KEY,
                trace_id TEXT NOT NULL,
                parent_span_id TEXT,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                status TEXT NOT NULL,
                start_time TEXT,
                end_time TEXT,
                attributes TEXT,
                events TEXT,
                FOREIGN KEY (trace_id) REFERENCES traces(trace_id) ON DELETE CASCADE
            )
            """)) {
            stmt.execute();
        }
        
        // 创建索引以优化查询性能
        createIndexIfNotExists("idx_traces_start_time", "traces", "start_time DESC");
        createIndexIfNotExists("idx_traces_status", "traces", "status");
        createIndexIfNotExists("idx_traces_created_at", "traces", "created_at DESC");
        createIndexIfNotExists("idx_spans_trace_id", "spans", "trace_id");
        createIndexIfNotExists("idx_spans_start_time", "spans", "start_time DESC");
    }
    
    /**
     * 如果索引不存在则创建
     * @param indexName 索引名称
     * @param tableName 表名称
     * @param columns 列定义
     * @throws SQLException SQL 异常
     */
    private void createIndexIfNotExists(String indexName, String tableName, String columns) throws SQLException {
        String sql = String.format("CREATE INDEX IF NOT EXISTS %s ON %s (%s)", indexName, tableName, columns);
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.execute();
            logger.debug("创建索引：{}", indexName);
        }
    }

    @Override
    public Mono<Boolean> shutdown() {
        return Mono.fromCallable(() -> {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
            return true;
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Boolean> storeTrace(TraceData trace) {
        return Mono.fromCallable(() -> {
            try {
                initializeDatabase();
                
                String upsertSql = """
                    INSERT OR REPLACE INTO traces (trace_id, name, status, start_time, end_time, attributes)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """;
                
                try (PreparedStatement stmt = connection.prepareStatement(upsertSql)) {
                    stmt.setString(1, trace.getTraceId());
                    stmt.setString(2, (String) trace.getAttributes().get("name"));
                    stmt.setString(3, trace.getStatus().name());
                    stmt.setString(4, formatInstant(trace.getStartTime()));
                    stmt.setString(5, formatInstant(trace.getEndTime()));
                    stmt.setString(6, serializeAttributes(trace.getAttributes()));
                    stmt.executeUpdate();
                }

                for (SpanData span : trace.getSpans()) {
                    storeSpanInternal(span);
                }

                logger.debug("Stored trace: {}", trace.getTraceId());
                return true;
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(e -> {
                    logger.error("Failed to store trace: {}", trace.getTraceId(), e);
                    return Mono.just(false);
                });
    }

    @Override
    public Mono<Boolean> storeSpan(SpanData span) {
        return Mono.fromCallable(() -> {
            try {
                initializeDatabase();
                storeSpanInternal(span);
                logger.debug("Stored span: {} in trace: {}", span.getSpanId(), span.getTraceId());
                return true;
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(e -> {
                    logger.error("Failed to store span: {}", span.getSpanId(), e);
                    return Mono.just(false);
                });
    }

    private void storeSpanInternal(SpanData span) throws SQLException {
        String upsertSql = """
            INSERT OR REPLACE INTO spans (span_id, trace_id, parent_span_id, name, type, status, start_time, end_time, attributes, events)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        
        try (PreparedStatement stmt = connection.prepareStatement(upsertSql)) {
            stmt.setString(1, span.getSpanId());
            stmt.setString(2, span.getTraceId());
            stmt.setString(3, span.getParentSpanId());
            stmt.setString(4, span.getName());
            stmt.setString(5, span.getType().name());
            stmt.setString(6, span.getStatus().name());
            stmt.setString(7, formatInstant(span.getStartTime()));
            stmt.setString(8, formatInstant(span.getEndTime()));
            stmt.setString(9, serializeAttributes(span.getAttributes()));
            stmt.setString(10, serializeSpanEvents(span.getEvents()));
            stmt.executeUpdate();
        }
    }

    @Override
    public Mono<TraceData> getTrace(String traceId) {
        return Mono.fromCallable(() -> {
            try {
                initializeDatabase();
                
                String selectSql = "SELECT * FROM traces WHERE trace_id = ?";
                try (PreparedStatement stmt = connection.prepareStatement(selectSql)) {
                    stmt.setString(1, traceId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            TraceData trace = new TraceData(rs.getString("trace_id"));
                            trace.setStatus(TraceData.TraceStatus.valueOf(rs.getString("status")));
                            
                            Map<String, Object> attributes = deserializeAttributes(rs.getString("attributes"));
                            for (Map.Entry<String, Object> entry : attributes.entrySet()) {
                                trace.setAttribute(entry.getKey(), entry.getValue());
                            }
                            
                            List<SpanData> spans = getSpansForTrace(traceId);
                            for (SpanData span : spans) {
                                trace.addSpan(span);
                            }
                            
                            return trace;
                        }
                    }
                }
                return null;
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Flux<TraceData> queryTraces(TraceQuery query) {
        return Flux.defer(() -> {
            try {
                initializeDatabase();
                
                StringBuilder sql = new StringBuilder("SELECT trace_id FROM traces WHERE 1=1");
                List<Object> params = new ArrayList<>();
                
                buildQueryConditions(sql, params, query);
                
                sql.append(" ORDER BY start_time DESC");
                if (query.getLimit() != null) {
                    sql.append(" LIMIT ?");
                    params.add(query.getLimit());
                }
                if (query.getOffset() != null) {
                    sql.append(" OFFSET ?");
                    params.add(query.getOffset());
                }
                
                List<TraceData> traces = new ArrayList<>();
                try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                    for (int i = 0; i < params.size(); i++) {
                        stmt.setObject(i + 1, params.get(i));
                    }
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            String traceId = rs.getString("trace_id");
                            TraceData trace = loadTraceById(traceId);
                            if (trace != null) {
                                traces.add(trace);
                            }
                        }
                    }
                }
                return Flux.fromIterable(traces);
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Long> countTraces(TraceQuery query) {
        return Mono.fromCallable(() -> {
            try {
                initializeDatabase();
                
                StringBuilder sql = new StringBuilder("SELECT COUNT(*) as count FROM traces WHERE 1=1");
                List<Object> params = new ArrayList<>();
                
                buildQueryConditions(sql, params, query);
                
                try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
                    for (int i = 0; i < params.size(); i++) {
                        stmt.setObject(i + 1, params.get(i));
                    }
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            return rs.getLong("count");
                        }
                    }
                }
                return 0L;
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    private void buildQueryConditions(StringBuilder sql, List<Object> params, TraceQuery query) {
        if (query.getTraceId() != null) {
            sql.append(" AND trace_id = ?");
            params.add(query.getTraceId());
        }
        if (query.getTraceStatus() != null) {
            sql.append(" AND status = ?");
            params.add(query.getTraceStatus().name());
        }
        if (query.getAgentId() != null) {
            sql.append(" AND attributes LIKE ?");
            params.add("%\"agentId\":\"" + query.getAgentId() + "\"%");
        }
        if (query.getSessionId() != null) {
            sql.append(" AND attributes LIKE ?");
            params.add("%\"sessionId\":\"" + query.getSessionId() + "\"%");
        }
        if (query.getStartTimeFrom() != null) {
            sql.append(" AND start_time >= ?");
            params.add(formatInstant(query.getStartTimeFrom()));
        }
        if (query.getStartTimeTo() != null) {
            sql.append(" AND start_time <= ?");
            params.add(formatInstant(query.getStartTimeTo()));
        }
    }

    @Override
    public Mono<Boolean> deleteTrace(String traceId) {
        return Mono.fromCallable(() -> {
            try {
                initializeDatabase();
                String deleteSql = "DELETE FROM traces WHERE trace_id = ?";
                try (PreparedStatement stmt = connection.prepareStatement(deleteSql)) {
                    stmt.setString(1, traceId);
                    int affected = stmt.executeUpdate();
                    logger.debug("Deleted trace: {}, affected rows: {}", traceId, affected);
                    return affected > 0;
                }
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(e -> {
                    logger.error("Failed to delete trace: {}", traceId, e);
                    return Mono.just(false);
                });
    }

    @Override
    public Mono<Long> cleanupOldTraces(int daysToKeep) {
        return Mono.fromCallable(() -> {
            try {
                initializeDatabase();
                Instant cutoffTime = Instant.now().minusSeconds(daysToKeep * 86400L);
                String deleteSql = "DELETE FROM traces WHERE start_time < ?";
                try (PreparedStatement stmt = connection.prepareStatement(deleteSql)) {
                    stmt.setString(1, formatInstant(cutoffTime));
                    long deleted = stmt.executeUpdate();
                    logger.info("Cleaned up {} old traces", deleted);
                    return deleted;
                }
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 执行全面的数据清理
     * 包括：
     * 1. 清理过期的 traces
     * 2. 清理孤立的 spans（没有对应 trace 的 spans）
     * 3. 执行 VACUUM 优化数据库文件
     * 
     * @param daysToKeep 保留天数
     * @return 清理的 traces 数量
     */
    public Mono<CleanupResult> performFullCleanup(int daysToKeep) {
        return Mono.fromCallable(() -> {
            try {
                initializeDatabase();
                
                // 1. 清理过期的 traces
                Instant cutoffTime = Instant.now().minusSeconds(daysToKeep * 86400L);
                String deleteTracesSql = "DELETE FROM traces WHERE start_time < ?";
                long deletedTraces = 0;
                try (PreparedStatement stmt = connection.prepareStatement(deleteTracesSql)) {
                    stmt.setString(1, formatInstant(cutoffTime));
                    deletedTraces = stmt.executeUpdate();
                }
                
                // 2. 清理孤立的 spans（由于外键约束，应该会自动删除，但为了保险起见）
                String deleteOrphanSpansSql = """
                    DELETE FROM spans 
                    WHERE trace_id NOT IN (SELECT trace_id FROM traces)
                    """;
                long deletedSpans = 0;
                try (PreparedStatement stmt = connection.prepareStatement(deleteOrphanSpansSql)) {
                    deletedSpans = stmt.executeUpdate();
                }
                
                // 3. 执行 VACUUM 优化数据库文件
                try (PreparedStatement stmt = connection.prepareStatement("VACUUM")) {
                    stmt.execute();
                    logger.info("Database vacuum completed");
                }
                
                logger.info("Full cleanup completed: {} traces deleted, {} orphan spans deleted", 
                        deletedTraces, deletedSpans);
                
                return new CleanupResult(deletedTraces, deletedSpans);
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 清理结果类
     */
    public static class CleanupResult {
        private final long deletedTraces;
        private final long deletedSpans;

        public CleanupResult(long deletedTraces, long deletedSpans) {
            this.deletedTraces = deletedTraces;
            this.deletedSpans = deletedSpans;
        }

        public long getDeletedTraces() {
            return deletedTraces;
        }

        public long getDeletedSpans() {
            return deletedSpans;
        }

        @Override
        public String toString() {
            return String.format("CleanupResult{deletedTraces=%d, deletedSpans=%d}", deletedTraces, deletedSpans);
        }
    }

    @Override
    public String getName() {
        return "SQLiteTraceStore";
    }

    private List<SpanData> getSpansForTrace(String traceId) throws SQLException {
        List<SpanData> spans = new ArrayList<>();
        String sql = "SELECT * FROM spans WHERE trace_id = ? ORDER BY start_time";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, traceId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    SpanData span = new SpanData(rs.getString("span_id"), rs.getString("trace_id"), rs.getString("name"));
                    span.setParentSpanId(rs.getString("parent_span_id"));
                    span.setType(SpanData.SpanType.valueOf(rs.getString("type")));
                    span.setStatus(SpanData.SpanStatus.valueOf(rs.getString("status")));
                    
                    Map<String, Object> attributes = deserializeAttributes(rs.getString("attributes"));
                    for (Map.Entry<String, Object> entry : attributes.entrySet()) {
                        span.setAttribute(entry.getKey(), entry.getValue());
                    }
                    
                    List<SpanEvent> events = deserializeSpanEvents(rs.getString("events"));
                    for (SpanEvent event : events) {
                        span.addEvent(event);
                    }
                    
                    spans.add(span);
                }
            }
        }
        return spans;
    }

    private TraceData loadTraceById(String traceId) throws SQLException {
        String selectSql = "SELECT * FROM traces WHERE trace_id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(selectSql)) {
            stmt.setString(1, traceId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    TraceData trace = new TraceData(rs.getString("trace_id"));
                    trace.setStatus(TraceData.TraceStatus.valueOf(rs.getString("status")));
                    
                    Map<String, Object> attributes = deserializeAttributes(rs.getString("attributes"));
                    for (Map.Entry<String, Object> entry : attributes.entrySet()) {
                        trace.setAttribute(entry.getKey(), entry.getValue());
                    }
                    
                    List<SpanData> spans = getSpansForTrace(traceId);
                    for (SpanData span : spans) {
                        trace.addSpan(span);
                    }
                    
                    return trace;
                }
            }
        }
        return null;
    }

    private String serializeAttributes(Map<String, Object> attributes) {
        try {
            return objectMapper.writeValueAsString(attributes);
        } catch (Exception e) {
            logger.warn("Failed to serialize attributes", e);
            return "{}";
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> deserializeAttributes(String json) {
        if (json == null || json.isEmpty()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            logger.warn("Failed to deserialize attributes", e);
            return new HashMap<>();
        }
    }

    private String serializeSpanEvents(List<SpanEvent> events) {
        try {
            return objectMapper.writeValueAsString(events);
        } catch (Exception e) {
            logger.warn("Failed to serialize span events", e);
            return "[]";
        }
    }

    @SuppressWarnings("unchecked")
    private List<SpanEvent> deserializeSpanEvents(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<Map<String, Object>> eventMaps = objectMapper.readValue(json, List.class);
            List<SpanEvent> events = new ArrayList<>();
            for (Map<String, Object> eventMap : eventMaps) {
                SpanEvent event = new SpanEvent(
                    (String) eventMap.get("name"),
                    parseInstant((String) eventMap.get("timestamp"))
                );
                Map<String, Object> attrs = (Map<String, Object>) eventMap.get("attributes");
                if (attrs != null) {
                    for (Map.Entry<String, Object> entry : attrs.entrySet()) {
                        event.setAttribute(entry.getKey(), entry.getValue());
                    }
                }
                events.add(event);
            }
            return events;
        } catch (Exception e) {
            logger.warn("Failed to deserialize span events", e);
            return new ArrayList<>();
        }
    }

    private Instant parseInstant(String timestamp) {
        if (timestamp == null || timestamp.isEmpty()) {
            return null;
        }
        return Instant.parse(timestamp);
    }

    private String formatInstant(Instant instant) {
        if (instant == null) {
            return null;
        }
        return instant.toString();
    }
}
