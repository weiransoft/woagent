package com.weiransoft.woagent.core.observability.trace;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 基于 JDBC 的抽象跟踪存储实现
 * 提供通用的 JDBC 操作方法，供具体数据库实现继承
 */
public abstract class JdbcTraceStore implements TraceStore {

    private static final Logger logger = LoggerFactory.getLogger(JdbcTraceStore.class);

    protected final ObjectMapper objectMapper = new ObjectMapper();

    protected String dbPath;

    protected Connection connection;

    protected JdbcTraceStore(String dbPath) {
        this.dbPath = dbPath;
    }

    protected abstract Connection createConnection() throws SQLException;

    protected abstract String getCreateTracesTableSql();

    protected abstract String getCreateSpansTableSql();

    protected abstract String getCreateSpanEventsTableSql();

    protected abstract String getCreateSpanAttributesTableSql();

    protected abstract String getCreateTraceAttributesTableSql();

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        return Mono.fromCallable(() -> {
            if (config.containsKey("dbPath")) {
                this.dbPath = (String) config.get("dbPath");
            }
            initializeDatabase();
            return true;
        }).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(e -> {
                    logger.error("Failed to initialize database", e);
                    return Mono.just(false);
                });
    }

    protected void initializeDatabase() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = createConnection();
        }
        createTables();
    }

    protected void createTables() throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(getCreateTracesTableSql())) {
            stmt.execute();
        }
        try (PreparedStatement stmt = connection.prepareStatement(getCreateSpansTableSql())) {
            stmt.execute();
        }
        try (PreparedStatement stmt = connection.prepareStatement(getCreateSpanEventsTableSql())) {
            stmt.execute();
        }
        try (PreparedStatement stmt = connection.prepareStatement(getCreateSpanAttributesTableSql())) {
            stmt.execute();
        }
        try (PreparedStatement stmt = connection.prepareStatement(getCreateTraceAttributesTableSql())) {
            stmt.execute();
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

    protected String serializeAttributes(Map<String, Object> attributes) {
        try {
            return objectMapper.writeValueAsString(attributes);
        } catch (Exception e) {
            logger.warn("Failed to serialize attributes", e);
            return "{}";
        }
    }

    @SuppressWarnings("unchecked")
    protected Map<String, Object> deserializeAttributes(String json) {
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

    protected Instant parseInstant(String timestamp) {
        if (timestamp == null || timestamp.isEmpty()) {
            return null;
        }
        return Instant.parse(timestamp);
    }

    protected String formatInstant(Instant instant) {
        if (instant == null) {
            return null;
        }
        return instant.toString();
    }
}
