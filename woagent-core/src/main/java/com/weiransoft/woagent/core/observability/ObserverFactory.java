package com.weiransoft.woagent.core.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 观察者工厂
 * 用于创建和管理不同类型的观察者实例
 *
 * 根据可观测性模块 PRD：
 * - 支持创建 LogObserver、OtelObserver、NoopObserver
 * - 支持动态配置观察者类型
 * - 支持观察者缓存和复用
 * - 支持观察者组合
 */
public class ObserverFactory {

    private static final Logger logger = LoggerFactory.getLogger(ObserverFactory.class);

    /**
     * 观察者类型枚举
     */
    public enum ObserverType {
        /**
         * 日志观察者
         */
        LOG("log", "日志观察者"),

        /**
         * OpenTelemetry 观察者
         */
        OTEL("otel", "OpenTelemetry 观察者"),

        /**
         * OpenTelemetry (别名)
         */
        OPENTELEMETRY("opentelemetry", "OpenTelemetry 观察者"),

        /**
         * OTLP 协议
         */
        OTLP("otlp", "OTLP 观察者"),

        /**
         * 无操作观察者
         */
        NONE("none", "无操作观察者"),

        /**
         * 无操作 (别名)
         */
        NOOP("noop", "无操作观察者");

        private final String key;
        private final String displayName;

        ObserverType(String key, String displayName) {
            this.key = key;
            this.displayName = displayName;
        }

        public String getKey() {
            return key;
        }

        public String getDisplayName() {
            return displayName;
        }

        /**
         * 根据键获取类型
         */
        public static ObserverType fromKey(String key) {
            if (key == null) {
                return NONE;
            }
            String lowerKey = key.toLowerCase();
            for (ObserverType type : values()) {
                if (type.getKey().equals(lowerKey)) {
                    return type;
                }
            }
            return NONE;
        }
    }

    /**
     * 观察者缓存
     */
    private final Map<String, Observer> observerCache;

    /**
     * 观察者配置
     */
    private final Map<String, Map<String, Object>> observerConfigs;

    /**
     * 当前活跃的观察者
     */
    private Observer currentObserver;

    /**
     * 默认观察者类型
     */
    private ObserverType defaultType = ObserverType.LOG;

    /**
     * 是否启用缓存
     */
    private boolean enableCache = true;

    /**
     * 构造方法
     */
    public ObserverFactory() {
        this.observerCache = new ConcurrentHashMap<>();
        this.observerConfigs = new ConcurrentHashMap<>();
    }

    /**
     * 创建观察者
     *
     * @param type 观察者类型
     * @param config 配置信息
     * @return 观察者实例
     */
    public Observer createObserver(ObserverType type, Map<String, Object> config) {
        String cacheKey = buildCacheKey(type, config);

        if (enableCache) {
            Observer cached = observerCache.get(cacheKey);
            if (cached != null) {
                logger.debug("使用缓存的观察者: {}", cached.name());
                return cached;
            }
        }

        Observer observer = createObserverInternal(type, config);

        if (observer.isAvailable()) {
            if (enableCache) {
                observerCache.put(cacheKey, observer);
            }
            logger.info("创建观察者成功: {} ({})", observer.name(), type.getDisplayName());
        } else {
            logger.warn("观察者不可用，回退到 NoopObserver: {}", type.getDisplayName());
            observer = new NoopObserver();
        }

        return observer;
    }

    /**
     * 根据配置创建观察者
     *
     * @param config 配置信息
     * @return 观察者实例
     */
    public Observer createObserver(Map<String, Object> config) {
        if (config == null) {
            return createObserver(defaultType, null);
        }

        Object typeObj = config.get("backend");
        if (typeObj == null) {
            typeObj = config.get("type");
        }
        if (typeObj == null) {
            return createObserver(defaultType, config);
        }

        ObserverType type = ObserverType.fromKey(typeObj.toString());
        return createObserver(type, config);
    }

    /**
     * 创建默认观察者
     *
     * @return 观察者实例
     */
    public Observer createDefaultObserver() {
        return createObserver(defaultType, null);
    }

    /**
     * 内部创建方法
     */
    private Observer createObserverInternal(ObserverType type, Map<String, Object> config) {
        Observer observer;

        switch (type) {
            case LOG:
                observer = new LogObserver();
                break;

            case OTEL:
            case OPENTELEMETRY:
            case OTLP:
                observer = createOtelObserver(config);
                break;

            case NONE:
            case NOOP:
            default:
                observer = new NoopObserver();
                break;
        }

        if (config != null) {
            observer.initialize(config);
        }

        return observer;
    }

    /**
     * 创建 OpenTelemetry 观察者
     * 尝试创建，如果失败则返回 NoopObserver
     * 
     * 修复：使用 Spring 管理的 OpenTelemetry Bean，避免双重初始化
     */
    private Observer createOtelObserver(Map<String, Object> config) {
        try {
            // 尝试加载 OpenTelemetry 类
            Class<?> otelClass = Class.forName("io.opentelemetry.api.OpenTelemetry");
            logger.info("OpenTelemetry 类已找到，使用 OpenTelemetry 观察者");

            // 从配置中获取 Spring 管理的 OpenTelemetry Bean
            io.opentelemetry.api.OpenTelemetry openTelemetryBean = null;
            if (config != null && config.containsKey("openTelemetry")) {
                Object otelObj = config.get("openTelemetry");
                if (otelObj instanceof io.opentelemetry.api.OpenTelemetry) {
                    openTelemetryBean = (io.opentelemetry.api.OpenTelemetry) otelObj;
                }
            }

            // 如果没有提供 Spring Bean，使用默认实现
            if (openTelemetryBean == null) {
                logger.warn("未提供 Spring 管理的 OpenTelemetry Bean，使用默认实现");
                openTelemetryBean = io.opentelemetry.api.OpenTelemetry.noop();
            }

            return new OtelObserver(openTelemetryBean, config);
        } catch (ClassNotFoundException e) {
            logger.warn("OpenTelemetry 依赖未找到，回退到 LogObserver: {}", e.getMessage());
            return new LogObserver();
        } catch (Exception e) {
            logger.error("创建 OpenTelemetry 观察者失败: {}", e.getMessage());
            return new NoopObserver();
        }
    }

    /**
     * 设置当前活跃的观察者
     *
     * @param observer 观察者
     */
    public void setCurrentObserver(Observer observer) {
        this.currentObserver = observer;
    }

    /**
     * 获取当前观察者
     *
     * @return 当前观察者
     */
    public Observer getCurrentObserver() {
        if (currentObserver == null) {
            currentObserver = createDefaultObserver();
        }
        return currentObserver;
    }

    /**
     * 设置默认观察者类型
     *
     * @param type 观察者类型
     */
    public void setDefaultType(ObserverType type) {
        this.defaultType = type;
    }

    /**
     * 获取默认观察者类型
     *
     * @return 观察者类型
     */
    public ObserverType getDefaultType() {
        return defaultType;
    }

    /**
     * 设置是否启用缓存
     *
     * @param enableCache 是否启用缓存
     */
    public void setEnableCache(boolean enableCache) {
        this.enableCache = enableCache;
    }

    /**
     * 清空缓存
     */
    public void clearCache() {
        observerCache.values().forEach(Observer::shutdown);
        observerCache.clear();
    }

    /**
     * 关闭所有观察者
     */
    public void shutdownAll() {
        observerCache.values().forEach(Observer::shutdown);
        if (currentObserver != null) {
            currentObserver.shutdown();
        }
        logger.info("所有观察者已关闭");
    }

    /**
     * 构建缓存键
     */
    private String buildCacheKey(ObserverType type, Map<String, Object> config) {
        if (config == null || config.isEmpty()) {
            return type.name();
        }
        return type.name() + "_" + config.hashCode();
    }

    /**
     * 获取观察者统计信息
     *
     * @return 统计信息
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new ConcurrentHashMap<>();
        stats.put("cacheSize", observerCache.size());
        stats.put("defaultType", defaultType.name());
        stats.put("currentObserver", currentObserver != null ? currentObserver.name() : "null");
        return stats;
    }

    /**
     * OpenTelemetry 观察者实现
     * 集成 OpenTelemetry API 实现真实的事件和指标记录
     * 
     * 修复说明：
     * 1. 使用 Spring 管理的 OpenTelemetry Bean，避免双重初始化
     * 2. flush() 方法使用 forceFlush() 而非 close()+重建，避免丢失进行中的 Span
     */
    private static class OtelObserver implements Observer {

        private final String name = "OtelObserver";
        private final Map<String, Object> config;
        private io.opentelemetry.api.OpenTelemetry openTelemetry;
        private io.opentelemetry.api.trace.Tracer tracer;
        private io.opentelemetry.api.metrics.Meter meter;
        private io.opentelemetry.sdk.trace.SdkTracerProvider tracerProvider;

        /**
         * 构造方法 - 接受 Spring 管理的 OpenTelemetry 实例
         * @param openTelemetry Spring Bean 管理的 OpenTelemetry 实例
         * @param config 配置信息
         */
        public OtelObserver(io.opentelemetry.api.OpenTelemetry openTelemetry, Map<String, Object> config) {
            this.openTelemetry = openTelemetry;
            this.config = config;
        }

        @Override
        public void recordEvent(ObserverEvent event) {
            if (tracer == null) {
                logger.warn("OtelObserver 未初始化，无法记录事件");
                return;
            }

            // 使用 OpenTelemetry API 记录事件
            io.opentelemetry.api.trace.Span span = tracer.spanBuilder(event.getMessage())
                    .setSpanKind(io.opentelemetry.api.trace.SpanKind.INTERNAL)
                    .startSpan();
            
            try (io.opentelemetry.context.Scope scope = span.makeCurrent()) {
                // 设置事件类型属性
                span.setAttribute("event.type", event.getEventType().toString());
                
                // 设置元数据属性
                if (event.getMetadata() != null) {
                    for (Map.Entry<String, Object> entry : event.getMetadata().entrySet()) {
                        span.setAttribute(entry.getKey(), String.valueOf(entry.getValue()));
                    }
                }
                
                // 记录事件消息
                span.addEvent(event.getMessage());
                
                logger.debug("OtelObserver 记录事件: type={}, message={}, metadata={}", 
                    event.getEventType(), event.getMessage(), event.getMetadata());
            } finally {
                span.end();
            }
        }

        @Override
        public void recordMetric(ObserverMetric metric) {
            if (meter == null) {
                logger.warn("OtelObserver 未初始化，无法记录指标");
                return;
            }

            // 使用 OpenTelemetry API 记录指标
            logger.debug("OtelObserver 记录指标: name={}, value={}, type={}, metadata={}", 
                metric.getName(), metric.getValue(), metric.getMetricType(), metric.getMetadata());
            
            // 根据指标类型创建不同的指标
            switch (metric.getMetricType()) {
                case LATENCY:
                case RESPONSE_TIME:
                case TOOL_DURATION:
                    // 使用直方图记录时间相关指标
                    io.opentelemetry.api.metrics.DoubleHistogram histogram = meter.histogramBuilder(metric.getName())
                            .setDescription(metric.getName())
                            .setUnit("ms")
                            .build();
                    histogram.record(metric.getValue());
                    break;
                case TOKEN_USAGE:
                case ERROR_COUNT:
                case FAILURE_COUNT:
                case TOOL_CALLS:
                case ACTIVE_SESSIONS:
                case TOTAL_SESSIONS:
                case ACTIVE_AGENTS:
                case AGENT_TASKS:
                case SWARM_SIZE:
                    // 使用计数器记录计数相关指标
                    io.opentelemetry.api.metrics.LongCounter counter = meter.counterBuilder(metric.getName())
                            .setDescription(metric.getName())
                            .setUnit("1")
                            .build();
                    counter.add((long) metric.getValue());
                    break;
                case ERROR_RATE:
                case CPU_USAGE:
                    // 使用仪表记录比率相关指标
                    meter.gaugeBuilder(metric.getName())
                            .setDescription(metric.getName())
                            .setUnit("%")
                            .buildWithCallback(measurement -> {
                                measurement.record(metric.getValue());
                            });
                    break;
                default:
                    // 默认使用计数器
                    io.opentelemetry.api.metrics.LongCounter defaultCounter = meter.counterBuilder(metric.getName())
                            .setDescription(metric.getName())
                            .setUnit("1")
                            .build();
                    defaultCounter.add((long) metric.getValue());
                    break;
            }
        }

        @Override
        public void flush() {
            // 刷新 OpenTelemetry 缓冲区
            // 修复：使用 forceFlush() 而非 close()+重建，避免丢失进行中的 Span
            if (tracerProvider != null) {
                try {
                    // 调用 forceFlush() 强制刷新缓冲区
                    tracerProvider.forceFlush().join(5, java.util.concurrent.TimeUnit.SECONDS);
                    logger.debug("OtelObserver 刷新缓冲区成功");
                } catch (Exception e) {
                    logger.error("OtelObserver 刷新缓冲区失败: {}", e.getMessage(), e);
                }
            } else {
                logger.warn("OtelObserver 未初始化 TracerProvider，无法刷新缓冲区");
            }
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void initialize(Map<String, Object> config) {
            logger.info("OtelObserver 初始化: 使用 Spring 管理的 OpenTelemetry Bean");
            
            try {
                // 从 Spring Bean 获取 Tracer 和 Meter
                tracer = openTelemetry.getTracer("com.weiransoft.woagent", "1.0.0");
                meter = openTelemetry.getMeter("com.weiransoft.woagent");
                
                // 尝试获取 SdkTracerProvider 以支持 forceFlush
                if (openTelemetry instanceof io.opentelemetry.sdk.OpenTelemetrySdk) {
                    io.opentelemetry.sdk.OpenTelemetrySdk sdk = (io.opentelemetry.sdk.OpenTelemetrySdk) openTelemetry;
                    this.tracerProvider = sdk.getSdkTracerProvider();
                }
                
                logger.info("OtelObserver 初始化成功，已集成 Spring OpenTelemetry Bean");
            } catch (Exception e) {
                logger.error("OtelObserver 初始化失败: {}", e.getMessage(), e);
            }
        }

        @Override
        public void shutdown() {
            // 修复：不再关闭 Spring 管理的 OpenTelemetry Bean
            // 由 Spring 容器负责生命周期管理
            logger.info("OtelObserver 关闭（Spring 管理生命周期）");
        }
    }
}
