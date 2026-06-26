package com.weiransoft.woagent.core.observability.trace;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * TraceStore 工厂类
 * 根据配置创建对应的 TraceStore 实例
 */
public class TraceStoreFactory {

    private static final Logger logger = LoggerFactory.getLogger(TraceStoreFactory.class);

    public enum StoreType {
        IN_MEMORY("inmemory"),
        SQLITE("sqlite"),
        DUCKDB("duckdb");

        private final String typeName;

        StoreType(String typeName) {
            this.typeName = typeName;
        }

        public String getTypeName() {
            return typeName;
        }

        public static StoreType fromTypeName(String typeName) {
            for (StoreType type : values()) {
                if (type.typeName.equalsIgnoreCase(typeName)) {
                    return type;
                }
            }
            return IN_MEMORY;
        }
    }

    public static TraceStore createStore(StoreType type, Map<String, Object> config) {
        logger.info("Creating TraceStore of type: {}", type);
        
        TraceStore store;
        switch (type) {
            case SQLITE:
                store = createSQLiteStore(config);
                break;
            case DUCKDB:
                store = createDuckDBStore(config);
                break;
            case IN_MEMORY:
            default:
                store = new InMemoryTraceStore();
                break;
        }
        
        if (config != null && !config.isEmpty()) {
            store.initialize(config).block();
        }
        
        logger.info("TraceStore created successfully: {}", store.getName());
        return store;
    }

    private static TraceStore createSQLiteStore(Map<String, Object> config) {
        String dbPath = config != null && config.containsKey("dbPath")
                ? (String) config.get("dbPath")
                : "WoAgent_traces.db";
        return new SQLiteTraceStore(dbPath);
    }

    private static TraceStore createDuckDBStore(Map<String, Object> config) {
        String dbPath = config != null && config.containsKey("dbPath")
                ? (String) config.get("dbPath")
                : "WoAgent_traces.duckdb";
        return new DuckDBTraceStore(dbPath);
    }
}
