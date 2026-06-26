# WoAgent 可观测性体系

> 文档版本：1.0.0  
> 适用代码版本：WoAgent 1.0.0-SNAPSHOT  
> 维护人：WoAgent 平台团队  
> 最近更新：2026-06-12

本文档系统阐述 WoAgent 项目的可观测性（Observability）体系，涵盖 Metrics / Tracing / Logging 三大支柱、Prometheus + Grafana 部署方案、关键业务指标、告警规则与分布式追踪配置。

## 1. 三大支柱总览

WoAgent 可观测性体系遵循行业标准的"三大支柱"模型，三个支柱相互补充，共同支撑生产环境的故障定位、性能调优与容量规划：

```mermaid
graph TB
    subgraph 三大支柱
        M[Metrics<br/>指标体系<br/>Micrometer + Prometheus]
        T[Tracing<br/>分布式追踪<br/>OpenTelemetry SDK]
        L[Logging<br/>结构化日志<br/>SLF4J + Logback + MDC]
    end

    subgraph 业务事件
        E1[LLM 调用]
        E2[工具执行]
        E3[任务调度]
        E4[Swarm 共识]
    end

    E1 --> M
    E1 --> T
    E1 --> L
    E2 --> M
    E2 --> T
    E2 --> L
    E3 --> M
    E3 --> T
    E3 --> L
    E4 --> M
    E4 --> T
    E4 --> L
```

**三大支柱对比**：

| 支柱 | 适用场景 | 存储后端 | 采样率 | 实施位置 |
|------|---------|---------|--------|---------|
| Metrics | 聚合统计、趋势分析、告警 | Prometheus + Grafana | 100% | `woagent-core/.../observability/MetricsService.java` |
| Tracing | 请求链路追踪、延迟瓶颈定位 | OpenTelemetry Collector + Jaeger/Tempo | 100%（关键路径） | `woagent-app/.../config/OpenTelemetryConfig.java` |
| Logging | 详细执行记录、调试定位 | Logback + 文件 + Loki/ELK | 100% | `woagent-app/src/main/resources/logback-spring.xml` |

## 2. Prometheus + Grafana 部署

### 2.1 部署架构

```mermaid
graph LR
    A[WoAgent App<br/>Spring Boot 3.3.4] -->|暴露 /actuator/prometheus| B[Prometheus<br/>15s 抓取]
    B --> C[Grafana<br/>可视化仪表板]
    B --> D[AlertManager<br/>告警路由]
    D -->|Webhook| E1[飞书]
    D -->|Webhook| E2[钉钉]
    D -->|Webhook| E3[企微]
    D -->|SMTP| E4[邮件]
    D -->|Webhook| E5[Slack]

    F[OpenTelemetry Collector<br/>gRPC :4317] --> G[Jaeger / Tempo<br/>Trace 后端]
    A -->|OTLP gRPC| F

    style A fill:#e1f5ff
    style B fill:#fff4e1
    style C fill:#e8f5e9
    style D fill:#ffebee
```

### 2.2 部署配置文件

WoAgent 监控栈的所有配置文件集中在 `woagent-app/monitoring/` 目录：

| 文件 | 作用 | 来源 |
|------|------|------|
| `prometheus.yml` | Prometheus 抓取配置 | `woagent-app/monitoring/prometheus.yml` |
| `alerts.yml` | 9 条告警规则 | `woagent-app/monitoring/alerts.yml` |
| `grafana-dashboard.json` | 11 个面板的仪表板 | `woagent-app/monitoring/grafana-dashboard.json` |
| `README.md` | 部署指南 | `woagent-app/monitoring/README.md` |

### 2.3 Prometheus 抓取配置

依据 `woagent-app/monitoring/prometheus.yml`：

```yaml
global:
  scrape_interval: 15s      # 全局抓取间隔
  evaluation_interval: 15s  # 规则评估间隔
  external_labels:
    cluster: 'woagent-prod'
    monitor: 'woagent-monitor'

rule_files:
  - "alerts.yml"

scrape_configs:
  # WoAgent 应用主指标
  - job_name: 'woagent-app'
    metrics_path: '/actuator/prometheus'
    scrape_interval: 10s     # 应用层 10s 抓取
    scrape_timeout: 5s
    static_configs:
      - targets: ['localhost:8080']
        labels:
          application: 'woagent'
          tier: 'backend'
          env: 'production'

  # WoAgent 业务指标（集群部署）
  - job_name: 'woagent-cluster'
    scrape_interval: 10s
    static_configs:
      - targets:
          - 'woagent-1.internal:8080'
          - 'woagent-2.internal:8080'
          - 'woagent-3.internal:8080'

  # OpenTelemetry Collector（Trace 数据）
  - job_name: 'otel-collector'
    static_configs:
      - targets: ['localhost:8888']
```

### 2.4 Spring Boot 端点暴露

在 `application.yml` 中启用 Prometheus 端点：

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
```

验证端点可用：

```bash
curl http://localhost:8080/actuator/prometheus
```

预期看到 `woagent_llm_calls_total`、`woagent_llm_latency_seconds` 等指标输出。

### 2.5 快速启动（Docker Compose）

引用 `woagent-app/monitoring/README.md`：

```yaml
version: '3.8'
services:
  prometheus:
    image: prom/prometheus:latest
    ports: ["9090:9090"]
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
      - ./alerts.yml:/etc/prometheus/alerts.yml

  grafana:
    image: grafana/grafana:latest
    ports: ["3000:3000"]
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=admin
    volumes:
      - grafana-storage:/var/lib/grafana

  alertmanager:
    image: prom/alertmanager:latest
    ports: ["9093:9093"]
```

启动命令：

```bash
cd woagent-app/monitoring
docker-compose up -d

# 访问
# Prometheus: http://localhost:9090
# Grafana:    http://localhost:3000 (admin/admin)
# 导入 WoAgent Dashboard: Dashboards -> Import -> 上传 grafana-dashboard.json
```

## 3. 关键业务指标（12+ 个）

### 3.1 指标清单

WoAgent 业务指标依据 `woagent-app/monitoring/README.md` 与 `MetricsService.java` 定义，命名规范遵循 Prometheus 最佳实践（`<namespace>_<subsystem>_<name>_<unit>`）：

| # | 指标名称 | 类型 | 标签 | 业务含义 | 引用 |
|---|---------|------|------|---------|------|
| 1 | `woagent_llm_calls_total` | Counter | `provider`, `status` | LLM 调用次数（按 Provider/状态） | README.md L123 |
| 2 | `woagent_llm_latency_seconds` | Histogram | `provider` | LLM 调用延迟分布 | README.md L124 |
| 3 | `woagent_llm_tokens_total` | Counter | `provider` | Token 使用量 | README.md L125 |
| 4 | `woagent_active_tasks` | Gauge | - | 当前活跃任务数 | README.md L126 |
| 5 | `woagent_tasks_completed_total` | Counter | - | 已完成任务数 | README.md L127 |
| 6 | `woagent_tasks_failed_total` | Counter | - | 失败任务数 | README.md L128 |
| 7 | `woagent_circuit_breaker_state` | Gauge | `name` | 断路器状态（0=CLOSED, 1=OPEN, 2=HALF_OPEN） | README.md L129 |
| 8 | `woagent_circuit_breaker_rejected_total` | Counter | - | 熔断器拒绝调用次数 | README.md L130 |
| 9 | `woagent_retry_attempts_total` | Counter | - | 重试次数 | README.md L131 |
| 10 | `woagent_rate_limiter_rejected_total` | Counter | - | 限流器拒绝次数 | README.md L132 |
| 11 | `woagent_queue_wait_seconds` | Histogram | - | 队列等待时间分布 | README.md L133 |
| 12 | `woagent_execution_time_seconds` | Histogram | - | 任务执行时间分布 | README.md L134 |
| 13 | `woagent_sessions_active` | Gauge | - | 活跃会话数 | `MetricsService.java:42` |
| 14 | `woagent_jvm_memory_used` | Gauge | - | JVM 堆内存使用（字节） | `MetricsService.java:62` |
| 15 | `woagent_jvm_memory_committed` | Gauge | - | JVM 堆内存已分配 | `MetricsService.java:66` |
| 16 | `woagent_jvm_memory_max` | Gauge | - | JVM 堆内存上限 | `MetricsService.java:70` |

### 3.2 业务指标实现

核心业务指标通过 `woagent-core/src/main/java/com/weiransoft/woagent/core/observability/MetricsService.java` 注册到 Micrometer：

```java
// 来源：woagent-core/src/main/java/com/weiransoft/woagent/core/observability/MetricsService.java
@Component
public class MetricsService {

    private final AtomicInteger activeSessions = new AtomicInteger(0);
    private final MemoryMXBean memoryMXBean;

    public MetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.memoryMXBean = ManagementFactory.getMemoryMXBean();

        // 活跃会话数
        Gauge.builder("woagent.sessions.active", activeSessions, AtomicInteger::get)
                .description("Number of active sessions")
                .register(meterRegistry);

        // 请求计数
        Counter.builder("woagent.requests.total")
                .description("Total number of requests")
                .register(meterRegistry);

        // 错误计数
        Counter.builder("woagent.errors.total")
                .description("Total number of errors")
                .register(meterRegistry);

        // JVM 内存
        Gauge.builder("woagent.jvm.memory.used", memoryMXBean,
                mem -> (double) mem.getHeapMemoryUsage().getUsed())
                .description("JVM memory used in bytes")
                .register(meterRegistry);
    }
}
```

### 3.3 工具执行统计

工具执行统计由 `woagent-core/src/main/java/com/weiransoft/woagent/core/monitor/ToolExecutionStats.java` 持久化：

- `woagent_tool_execution_duration_seconds`：单次工具执行耗时
- `tool_name`、`user_id`、`success`、`duration_ms`、`memory_used_mb`、`executed_at`、`error_message`

实体仓库：`ToolExecutionStatsRepository.java`，支持按时间窗口、用户、工具名多维分析。

## 4. Grafana 仪表板

### 4.1 仪表板结构

依据 `woagent-app/monitoring/grafana-dashboard.json`（UID=`woagent-prod`，刷新 10s），仪表板包含 11 个面板：

| 面板 ID | 标题 | 类型 | 关键 PromQL |
|--------|------|------|------------|
| 1 | Token 使用量（小时） | Stat | `sum(increase(woagent_llm_tokens_total[1h]))` |
| 2 | LLM 调用 P95 延迟 | Stat | `histogram_quantile(0.95, rate(woagent_llm_latency_seconds_bucket[5m]))` |
| 3 | 活跃任务数 | Stat | `sum(woagent_active_tasks)` |
| 4 | JVM CPU 使用率 | Stat | `avg(rate(jvm_cpu_recent_utilization[2m]))` |
| 5 | LLM 调用速率（按 Provider） | Timeseries | `sum(rate(woagent_llm_calls_total[1m])) by (provider)` |
| 6 | LLM 延迟分布（P50/P95/P99） | Timeseries | `histogram_quantile(0.50/0.95/0.99, ...)` |
| 7 | JVM 堆内存 | Timeseries | `jvm_memory_used_bytes`、`jvm_memory_committed_bytes`、`jvm_memory_max_bytes` |
| 8 | 任务吞吐（完成/失败） | Timeseries | `sum(rate(woagent_tasks_completed_total[5m]))` |
| 9 | 断路器调用 | Gauge | `sum(rate(woagent_circuit_breaker_calls_total[1m]))` |
| 10 | 弹性保护触发 | Timeseries | `increase(woagent_circuit_breaker_rejected_total[5m])` 等 |
| 11 | 队列/执行时间 | Timeseries | `histogram_quantile(0.95, rate(woagent_queue_wait_seconds_bucket[5m]))` |

### 4.2 仪表板阈值（颜色映射）

依据 `grafana-dashboard.json`：

| 面板 | 绿色区间 | 黄色区间 | 红色区间 |
|------|---------|---------|---------|
| Token/h | 0-1M | 1M-5M | ≥ 5M |
| LLM P95 延迟 | 0-5s | 5-10s | ≥ 10s |
| 活跃任务 | 0-100 | 100-200 | ≥ 200 |
| JVM CPU | 0-50% | 50-85% | ≥ 85% |
| 断路器调用 | 0-0.5/s | 0.5-0.9/s | ≥ 0.9/s |

### 4.3 仪表板导入

```bash
# Grafana 9.0+
# Dashboards -> Import -> Upload JSON File
# 选择 woagent-app/monitoring/grafana-dashboard.json
# 选择 Prometheus 数据源
# 完成
```

## 5. 告警规则（9 个）

依据 `woagent-app/monitoring/alerts.yml`，WoAgent 定义了 4 组共 12 条告警规则，覆盖 LLM、资源、任务、弹性保护与基础设施：

### 5.1 告警分组总览

```mermaid
graph TB
    subgraph LLM 告警
        A1[WoAgentLLMHighLatency<br/>P95 > 10s 持续 2m]
        A2[WoAgentLLMTokenOverrun<br/>1h 增 > 1M 持续 5m]
        A3[WoAgentLLMHighFailureRate<br/>5m 失败率 > 10% 持续 3m]
    end

    subgraph 资源告警
        A4[WoAgentHighMemoryUsage<br/>Heap > 4GB 持续 5m]
        A5[WoAgentHighCPUUsage<br/>CPU 空闲 < 15% 持续 5m]
    end

    subgraph 任务告警
        A6[WoAgentActiveTaskOverload<br/>活跃 > 200 持续 3m]
        A7[WoAgentLowTaskSuccessRate<br/>10m 完成 < 50 持续 10m]
        A8[WoAgentLongQueueWait<br/>P95 队列等待 > 60s 持续 3m]
    end

    subgraph 弹性保护
        A9[WoAgentCircuitBreakerOpen<br/>llm-service 状态==1 持续 1m]
        A10[WoAgentRateLimiterTriggered<br/>5m 拒绝 > 100 持续 2m]
    end

    subgraph 基础设施
        A11[WoAgentAppDown<br/>up==0 持续 1m]
        A12[WoAgentHighHTTPErrorRate<br/>5m 5xx 错误率 > 5% 持续 3m]
    end
```

### 5.2 告警规则详情表

| # | 告警名称 | 触发表达式 | 持续时间 | 严重度 | 响应团队 | 来源 |
|---|---------|----------|---------|--------|---------|------|
| 1 | WoAgentLLMHighLatency | `histogram_quantile(0.95, rate(woagent_llm_latency_seconds_bucket[5m])) > 10` | 2m | warning | ai-platform | `alerts.yml:11` |
| 2 | WoAgentLLMTokenOverrun | `increase(woagent_llm_tokens_total[1h]) > 1000000` | 5m | critical | ai-platform | `:22` |
| 3 | WoAgentLLMHighFailureRate | `sum(rate(woagent_llm_calls_total{status="failure"}[5m])) / sum(rate(woagent_llm_calls_total[5m])) > 0.1` | 3m | critical | ai-platform | `:33` |
| 4 | WoAgentHighMemoryUsage | `jvm_memory_used_bytes{area="heap"} > 4 * 1024 * 1024 * 1024` | 5m | warning | platform | `:51` |
| 5 | WoAgentHighCPUUsage | `100 - (avg by(instance)(rate(jvm_cpu_recent_utilization[2m])) * 100) < 15` | 5m | warning | platform | `:62` |
| 6 | WoAgentActiveTaskOverload | `woagent_active_tasks > 200` | 3m | warning | ai-platform | `:78` |
| 7 | WoAgentLowTaskSuccessRate | `sum(rate(woagent_tasks_completed_total[10m])) < 50` | 10m | warning | ai-platform | `:89` |
| 8 | WoAgentLongQueueWait | `histogram_quantile(0.95, rate(woagent_queue_wait_seconds_bucket[5m])) > 60` | 3m | warning | ai-platform | `:101` |
| 9 | WoAgentCircuitBreakerOpen | `woagent_circuit_breaker_state{name="llm-service"} == 1` | 1m | critical | ai-platform | `:116` |
| 10 | WoAgentRateLimiterTriggered | `increase(woagent_rate_limiter_rejected_total[5m]) > 100` | 2m | warning | ai-platform | `:127` |
| 11 | WoAgentAppDown | `up{job="woagent-app"} == 0` | 1m | critical | platform | `:142` |
| 12 | WoAgentHighHTTPErrorRate | `sum(rate(http_server_requests_seconds_count{status=~"5.."}[5m])) / sum(rate(http_server_requests_seconds_count[5m])) > 0.05` | 3m | critical | platform | `:153` |

### 5.3 告警评估间隔

所有告警分组（`alerts.yml`）使用 `interval: 30s` 进行评估，平衡实时性与 Prometheus 负载。

### 5.4 告警通知链路

AlertManager 推送渠道（参考 `woagent-app/monitoring/README.md` 章节"告警通知"）：

- **飞书**：Webhook 机器人
- **钉钉**：Webhook 机器人
- **企微**：Webhook 机器人
- **邮件**：SMTP 配置
- **Slack**：Incoming Webhook

## 6. 分布式追踪（OpenTelemetry）

### 6.1 OpenTelemetry 配置

依据 `woagent-app/src/main/java/com/weiransoft/woagent/app/config/OpenTelemetryConfig.java`（2026-06-10 启用）：

```java
// 来源：woagent-app/src/main/java/com/weiransoft/woagent/app/config/OpenTelemetryConfig.java
@Configuration
public class OpenTelemetryConfig {

    @Value("${woagent.observability.otel.endpoint:http://localhost:4317}")
    private String otlpEndpoint;   // 默认 OpenTelemetry Collector gRPC 端口

    @Value("${woagent.observability.otel.enabled:true}")
    private boolean otelEnabled;

    @Bean
    @Primary
    @ConditionalOnProperty(name = "woagent.observability.otel.enabled",
                            havingValue = "true", matchIfMissing = true)
    public OpenTelemetry openTelemetry() {
        Resource serviceResource = Resource.getDefault().merge(
                Resource.create(Attributes.builder()
                        .put("service.name", serviceName)
                        .put("service.version", serviceVersion)
                        .put("deployment.environment", deploymentEnvironment)
                        .build())
        );

        OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder()
                .setEndpoint(grpcEndpoint)
                .setTimeout(Duration.ofSeconds(10))
                .build();

        BatchSpanProcessor spanProcessor = BatchSpanProcessor.builder(spanExporter)
                .setMaxQueueSize(2048)
                .setMaxExportBatchSize(512)
                .setScheduleDelay(Duration.ofSeconds(5))
                .build();

        SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
                .addSpanProcessor(spanProcessor)
                .setResource(serviceResource)
                .build();

        // JVM 关闭钩子：确保优雅刷新
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("[OpenTelemetry] 应用关闭, 刷新并关闭 SDK");
            tracerProvider.close();
        }, "otel-shutdown-hook"));

        return sdk;
    }
}
```

**关键参数**：

| 参数 | 值 | 含义 |
|------|---|------|
| `otel.endpoint` | `http://localhost:4317` | OTLP gRPC 端点（默认） |
| `otel.enabled` | `true` | 启用（设为 false 回退到 NoOp） |
| `maxQueueSize` | 2048 | 队列最大 Span 数 |
| `maxExportBatchSize` | 512 | 单次批量导出 Span 数 |
| `scheduleDelay` | 5s | 批量导出间隔 |
| `service.name` | `WoAgent`（默认） | 服务名 |
| `service.version` | `1.0.0`（默认） | 服务版本 |

### 6.2 Trace 上下文传播

使用 **W3C TraceContext 传播器**（`W3CTraceContextPropagator.getInstance()`），与 OpenTelemetry 标准兼容，跨服务调用自动注入 `traceparent` / `tracestate` HTTP Header。

### 6.3 防御性降级

`OpenTelemetryConfig.java:141-145` 实现 OTel 初始化失败时回退到 NoOp：

```java
} catch (Throwable t) {
    // 防御性编程: OTel 初始化失败不应阻止应用启动
    logger.error("[OpenTelemetry] SDK 初始化失败, 回退到 NoOp: {}", t.getMessage(), t);
    return OpenTelemetry.noop();
}
```

**启用条件**：

- 默认启用（`matchIfMissing = true`）
- 通过 `woagent.observability.otel.enabled=false` 关闭
- 关闭时由 `noopOpenTelemetry()` Bean 提供 NoOp 实例，避免 `@Autowired OpenTelemetry` 失败

## 7. 日志体系（Logging）

### 7.1 日志栈

| 组件 | 选型 | 作用 | 引用 |
|------|------|------|------|
| 日志门面 | SLF4J 2.x | 统一日志接口 | 各业务类 `@Slf4j` |
| 日志实现 | Logback 1.5.x | 日志框架 | `logback-spring.xml` |
| 上下文 | MDC（Mapped Diagnostic Context） | 注入 traceId / userId | `logback-spring.xml:6` |
| 输出 | 控制台 + 文件（3 个级别） | 实时 + 持久化 | `logback-spring.xml` |

### 7.2 日志格式

依据 `woagent-app/src/main/resources/logback-spring.xml:6`：

```
%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] [%X{traceId:-},%X{userId:-}] %-5level %logger{36} - %msg%n
```

格式说明：

| 占位符 | 含义 | 示例 |
|--------|------|------|
| `%d` | 时间戳 | `2026-06-12 14:30:25.123` |
| `[%thread]` | 线程名 | `[http-nio-8080-exec-1]` |
| `[%X{traceId:-},%X{userId:-}]` | MDC 上下文（traceId, userId） | `[abc123def456,user-001]` |
| `%-5level` | 日志级别 | `INFO ` |
| `%logger{36}` | Logger 名（缩写 36 字符） | `c.w.w.core.observability.MetricsService` |
| `%msg` | 消息内容 | `LLM call success` |

### 7.3 文件 Appender

`logback-spring.xml` 配置 4 个 Appender：

| Appender | 输出目标 | 滚动策略 | 最大历史 |
|---------|---------|---------|---------|
| CONSOLE | 控制台 | 无 | - |
| CLI_CONSOLE | CLI 控制台（简化格式） | 无 | - |
| FILE_ALL | `${LOG_PATH}/WoAgent.log` | SizeAndTimeBased（100MB/天） | 30 天 / 10GB |
| FILE_INFO | `WoAgent-info.log` | SizeAndTimeBased | 30 天 / 10GB |
| FILE_WARN | `WoAgent-warn.log` | SizeAndTimeBased | 30 天 / 10GB |
| FILE_ERROR | `WoAgent-error.log` | SizeAndTimeBased | 30 天 / 10GB |

### 7.4 敏感信息脱敏

依据 `docs/SECURITY.md` 章节"日志安全"：

- API Key 只记录前 4 位和后 4 位
- 用户输入超过 100 字符时截断
- 密码和 Token 永远不记录

```java
log.info("API Key: {}****{}", 
    apiKey.substring(0, 4), 
    apiKey.substring(apiKey.length() - 4));
```

### 7.5 Trace Store

`woagent-core/src/main/java/com/weiransoft/woagent/core/observability/trace/` 提供 4 种 Trace 存储后端：

- `InMemoryTraceStore`：内存存储（默认）
- `SQLiteTraceStore`：SQLite 持久化
- `DuckDBTraceStore`：DuckDB 持久化
- `JdbcTraceStore`：通用 JDBC

通过 `TraceStoreFactory` 根据配置动态选择，配合 `TraceCleanupScheduler` 自动清理过期 Trace。

## 8. 业务可观测性（ObservabilityModule）

### 8.1 模块结构

依据 `docs/prd/observability_module_prd.md`，WoAgent 可观测性模块基于 AOP 机制实现优雅、无侵入的指标采集：

```mermaid
flowchart LR
    A[业务方法] -->|@Observe 注解| B[MethodObservabilityAspect]
    A -->|@Trace 注解| C[TraceAspect]
    B --> D[ObserverEvent]
    C --> E[SpanEvent]
    D --> F{Observer 类型}
    E --> G[TraceStore]
    F -->|LogObserver| H[日志文件]
    F -->|OtelObserver| I[OTel Collector]
    F -->|NoopObserver| J[NoOp]
```

### 8.2 核心注解

- `@Observe`（`woagent-core/.../observability/annotation/Observe.java`）：标记需要可观测性的方法
- `@Trace`（`woagent-core/.../observability/annotation/Trace.java`）：标记需要 Trace 追踪的方法

### 8.3 Observer 实现

`woagent-core/.../observability/` 目录提供 4 种 Observer：

| Observer | 作用 | 配置 |
|----------|------|------|
| `LogObserver` | 将事件写入日志文件 | 默认 |
| `TraceObserver` | 转发到 OpenTelemetry | `otel.enabled=true` |
| `NoopObserver` | 不做任何处理 | 兜底 |
| `ObserverFactory` | 工厂类动态选择 | 自动 |

## 9. 部署清单

部署完整的可观测性体系，需按以下顺序操作：

```mermaid
flowchart TB
    A[1. 启用 Spring Boot Actuator] --> B[2. 配置 application.yml]
    B --> C[3. 启动 Prometheus + Grafana + AlertManager]
    C --> D[4. 导入 Grafana Dashboard JSON]
    D --> E[5. 配置告警通知 Webhook]
    E --> F[6. 启动 OpenTelemetry Collector]
    F --> G[7. 验证 /actuator/prometheus 端点]
    G --> H[8. 验证告警规则触发]
```

**验证命令**：

```bash
# 1. 验证指标端点
curl http://localhost:8080/actuator/prometheus | grep woagent_

# 2. 验证 Prometheus 抓取
curl http://localhost:9090/api/v1/targets

# 3. 验证告警规则
curl http://localhost:9090/api/v1/rules

# 4. 验证 Trace 数据
curl http://localhost:16686/api/services  # Jaeger UI
```

## 10. 持续改进方向

1. **指标自适应采样**：低 QPS 接口降低采样率，高 QPS 接口开启完整采集
2. **Trace 智能采样**：基于错误率、延迟的尾部采样
3. **SLO/SLI 体系**：建立可用性（如 99.9%）与延迟（如 P95 < 5s）SLO 目标
4. **告警降噪**：使用 AlertManager 抑制规则避免告警风暴

---

**附录 A：相关源文件路径**

```
woagent-app/
├── monitoring/
│   ├── README.md
│   ├── prometheus.yml
│   ├── alerts.yml
│   └── grafana-dashboard.json
└── src/main/
    ├── java/.../config/OpenTelemetryConfig.java
    └── resources/logback-spring.xml

woagent-core/src/main/java/com/weiransoft/woagent/core/
├── observability/
│   ├── MetricsService.java
│   ├── Observer.java
│   ├── LogObserver.java
│   ├── NoopObserver.java
│   ├── TraceObserver.java
│   ├── ObserverFactory.java
│   ├── trace/                  # 4 种 TraceStore
│   └── annotation/             # @Observe / @Trace
└── monitor/
    ├── ToolExecutionStats.java
    └── ToolExecutionStatsRepository.java
```

**附录 B：常见运维命令**

```bash
# 查询最近 5 分钟 P95 延迟
curl -G http://localhost:9090/api/v1/query \
  --data-urlencode 'query=histogram_quantile(0.95, rate(woagent_llm_latency_seconds_bucket[5m]))'

# 查询当前活跃断路器
curl -G http://localhost:9090/api/v1/query \
  --data-urlencode 'query=woagent_circuit_breaker_state == 1'

# 触发测试告警（人为制造 5xx）
hey -n 1000 -c 10 http://localhost:8080/api/health-fail
```
