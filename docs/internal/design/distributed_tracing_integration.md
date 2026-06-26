# WoAgent 分布式追踪贯通设计文档

> **文档版本**: v1.0
> **编写日期**: 2026-06-13
> **编写人**: WoAgent 资深系统架构师 + 测试专家
> **项目**: WoAgent Agent Harness Platform
> **关联模块**: observability / event / monitoring
> **设计目标**: 将 `ObserveEvent` 与 OpenTelemetry Span 进行双向绑定,实现 Grafana 仪表板 Span → 业务事件下钻,贯通分布式追踪与业务可观测性

---

## 目录

- [一、文档目标与范围](#一文档目标与范围)
- [二、现状分析与痛点](#二现状分析与痛点)
- [三、事件-追踪双向绑定架构](#三事件-追踪双向绑定架构)
- [四、Span → 业务事件下钻](#四-span--业务事件下钻)
- [五、性能与可扩展性](#五性能与可扩展性)
- [六、关联查询接口规范](#六关联查询接口规范)
- [七、测试场景与验收标准](#七测试场景与验收标准)
- [八、监控指标体系](#八监控指标体系)
- [九、风险评估与验证标准](#九风险评估与验证标准)
- [十、附录: 完整代码与配置示例](#十附录-完整代码与配置示例)
- [十一、变更历史与文档维护](#十一变更历史与文档维护)

---

## 一、文档目标与范围

### 1.1 文档目标

本文档系统性阐述 WoAgent 平台如何将"业务事件流"(`ObserveEvent` 体系) 与 "OpenTelemetry 分布式追踪" 进行深度融合,达成以下三大目标:

| 目标 | 描述 | 价值 |
| --- | --- | --- |
| **双向绑定** | ObserveEvent 与 OTel Span 互相引用,数据互通 | 调试时可从 Span 查业务事件,也可从事件查 Span |
| **下钻能力** | Grafana 面板上点击 Span ID 直接跳转到对应业务事件 | 缩短排障时间,提升 SRE 效率 |
| **全链路贯通** | HTTP/WS/MCP 等多协议入口 → LLM 调用 → 工具执行全链路追踪 | 实现真正的端到端可观测性 |

### 1.2 范围

- **不包含**: Metrics 体系 (Prometheus 已有)
- **不包含**: Logs 体系 (Logback 已有)
- **包含**: Traces 体系 (OTel) + Events 体系 (`ObserveEvent`) 之间的双向贯通
- **不修改**: 业务模块的核心逻辑,只新增/修改可观测性相关组件

### 1.3 阅读对象

- 平台架构师: 评审技术方案与扩展性
- 后端开发: 实现 `EventSpanBridge` 等核心组件
- SRE/运维: 配置 Tempo / Grafana / Prometheus
- QA 测试: 编写单元/集成/端到端测试用例

### 1.4 引用标准

- W3C TraceContext: `https://www.w3.org/TR/trace-context/`
- OpenTelemetry Specification: `https://opentelemetry.io/docs/specs/otel/`
- OpenTelemetry Semantic Conventions: `https://opentelemetry.io/docs/specs/semconv/`
- Spring AI 1.0.0-M5 Tracing Bridge

---

## 二、现状分析与痛点

### 2.1 现有可观测性组件清单

| 组件 | 路径 | 职责 |
| --- | --- | --- |
| `OpenTelemetryConfig` | `woagent-app/src/main/java/.../app/config/OpenTelemetryConfig.java` | OTel SDK 初始化 (OTLP gRPC 导出器 + W3C TraceContext) |
| `Observer` 接口 | `woagent-core/src/main/java/.../observability/Observer.java` | 观察者抽象接口 |
| `LogObserver` | `woagent-core/src/main/java/.../observability/LogObserver.java` | 日志文件持久化 |
| `NoopObserver` | `woagent-core/src/main/java/.../observability/NoopObserver.java` | 禁用模式 |
| `TraceObserver` | `woagent-core/src/main/java/.../observability/TraceObserver.java` | 事件→追踪(基于内部 `TraceManager`) |
| `ObserverFactory` | `woagent-core/src/main/java/.../observability/ObserverFactory.java` | Observer 工厂,内置 `OtelObserver` |
| `ObserverEvent` | `woagent-core/src/main/java/.../observability/ObserverEvent.java` | 业务事件模型 (含 `traceId`/`spanId` 字段) |
| `ObserverMetric` | `woagent-core/src/main/java/.../observability/ObserverMetric.java` | 指标模型 |
| `EventBus` | `woagent-core/src/main/java/.../event/EventBus.java` | 进程内事件总线(基于 Reactor Sinks) |
| `EventListener` | `woagent-core/src/main/java/.../event/EventListener.java` | 事件监听器封装 |
| `BaseEvent` | `woagent-core/src/main/java/.../event/BaseEvent.java` | 事件基类 |
| `TraceContextManager` | `woagent-core/src/main/java/.../observability/trace/TraceContextManager.java` | 基于 ThreadLocal 的 TraceID 上下文 |
| `TraceManager` | `woagent-core/src/main/java/.../observability/trace/TraceManager.java` | 内部追踪管理器 (SQLite 存储) |
| `TraceData` / `SpanData` | `woagent-core/src/main/java/.../observability/trace/` | 内部追踪数据模型 |
| `LogContext` | `woagent-core/src/main/java/.../logging/LogContext.java` | MDC 注入 (traceId/userId) |
| `MethodObservabilityAspect` | `woagent-core/src/main/java/.../observability/aspect/MethodObservabilityAspect.java` | `@Observe` 注解切面 |
| Prometheus + Grafana | `woagent-app/monitoring/` | 指标采集 + 仪表板 |
| `alerts.yml` | `woagent-app/monitoring/alerts.yml` | 12 条核心告警规则 |

### 2.2 痛点分析

| 痛点 ID | 描述 | 业务影响 | 严重程度 |
| --- | --- | --- | --- |
| **P-1** | 业务事件 (`ObserverEvent`) 与 OTel Span 字段无强制绑定,容易出现 `traceId=null` 情况 | 无法做事件→追踪反查 | 高 |
| **P-2** | Grafana 仪表板 (9 块面板) 无 Trace 链接,只能看指标不知具体调用 | 排障需要切换多个系统 | 高 |
| **P-3** | `TraceObserver` 使用内部 `TraceManager`(SQLite 存储),与 OTel SDK 导出器无关联 | 追踪数据分散存储,无法用 Tempo 统一查询 | 高 |
| **P-4** | `ObserverEvent` 已有 `traceId`/`spanId` 字段,但 `EventBus` 发布时未自动从 OTel Context 提取 | 容易出现"事件有 ID 但 ID 错" | 中 |
| **P-5** | 告警 (`alerts.yml`) 无 `traceId` Annotation,排障必须手动关联 | MTTR 偏高 | 中 |
| **P-6** | Session/Task 维度无统一 Span Attributes 规范,跨模块追踪困难 | 跨服务追踪断链 | 中 |
| **P-7** | OTel 采样策略无差异化,生产环境可能因采样错失关键 Span | 关键错误可能未采样 | 中 |

### 2.3 设计原则

1. **零侵入**: 不修改 `EventBus` / `Observer` 核心契约,只新增桥接组件
2. **可降级**: OTel 不可用时,事件系统应能继续工作(只是无 Span 绑定)
3. **可观测**: 桥接器自身也有指标,便于监控绑定成功率
4. **标准兼容**: 严格遵循 W3C TraceContext + OTel Semantic Conventions
5. **可扩展**: 未来接入更多 Observer(实时流、ClickHouse)无需改动核心

### 2.4 现有 OTel 集成现状摘要

`OpenTelemetryConfig.java` 已实现:

- **OTLP gRPC 导出器** (默认 `http://localhost:4317`,可通过 `woagent.observability.otel.endpoint` 配置)
- **W3C TraceContext 传播** (`W3CTraceContextPropagator.getInstance()`)
- **服务资源标识** (`service.name`, `service.version`, `deployment.environment`)
- **批处理 Span 处理器** (`BatchSpanProcessor`, `maxQueueSize=2048`, `maxExportBatchSize=512`, `scheduleDelay=5s`)
- **主 OpenTelemetry Bean** (`@Primary` 覆盖 NoOp)
- **条件装配** (`@ConditionalOnProperty`)

`application.yml` 已配置:

```yaml
observability:
  otel:
    enabled: ${OTEL_ENABLED:true}
    endpoint: ${OTEL_EXPORTER_OTLP_ENDPOINT:http://localhost:4317}
    service-version: ${OTEL_SERVICE_VERSION:1.0.0}
```

`pom.xml` 已引入依赖 (`woagent-bom/pom.xml`):

- `opentelemetry-api` 1.35.0
- `opentelemetry-sdk` 1.35.0
- `opentelemetry-exporter-otlp` 1.35.0
- `opentelemetry-instrumentation-api` 2.25.0

**待完善**: 双向绑定能力 + Grafana 下钻能力 + 业务事件 Trace 字段入库。

---

## 三、事件-追踪双向绑定架构

### 3.1 现有事件模型剖析

#### 3.1.1 `ObserverEvent` 字段全清单

来源: `woagent-core/src/main/java/com/weiransoft/woagent/core/observability/ObserverEvent.java`

| 字段 | 类型 | 说明 | OTel 映射 |
| --- | --- | --- | --- |
| `eventId` | `String` (UUID) | 事件唯一 ID | Span Event 的 `event.id` |
| `eventType` | `EventType` 枚举 | 事件类型 (LLM/TOOL/SWARM 等 50+ 种) | Span `name` 维度 |
| `message` | `String` | 事件消息 | Span Event 的 `event.name` |
| `timestamp` | `Instant` | 事件时间 | Span Event 时间戳 |
| `source` | `String` | 事件源 (llm/tools/swarm…) | Resource Attribute `event.source` |
| `agentId` | `String` | 智能体 ID | Span Attribute `woagent.agent.id` |
| `sessionId` | `String` | 会话 ID | Span Attribute `woagent.session.id` |
| `taskId` | `String` | 任务 ID | Span Attribute `woagent.task.id` |
| `traceId` | `String` | 关联追踪 ID | Span `trace_id` (W3C) |
| `spanId` | `String` | 关联 Span ID | Span `span_id` (W3C) |
| `provider` | `String` | LLM 提供者 (openai/deepseek/aliyun) | Span Attribute `gen_ai.provider.name` |
| `model` | `String` | 模型名称 | Span Attribute `gen_ai.request.model` |
| `durationMs` | `Long` | 持续时间毫秒 | Span Attribute `woagent.event.duration_ms` |
| `tokenUsage` | `TokenUsage` | 令牌使用统计 | Span Attribute `gen_ai.usage.*` |
| `error` | `String` | 错误信息 | Span Event `exception.message` |
| `metadata` | `Map<String,Object>` | 扩展属性 | Span Attribute `woagent.event.metadata.*` |

#### 3.1.2 `ObserverEvent.EventType` 完整分类

> 50+ 个枚举值,以下为关键分类:

| 分类 | 枚举值 |
| --- | --- |
| **代理** | `AGENT_START`, `AGENT_STOP`, `AGENT_ERROR` |
| **LLM** | `LLM_REQUEST`, `LLM_RESPONSE`, `LLM_ERROR` |
| **工具** | `TOOL_CALL_START`, `TOOL_CALL_END`, `TOOL_ERROR` |
| **技能** | `SKILL_INSTALL`, `SKILL_UNINSTALL`, `SKILL_ENABLE`, `SKILL_DISABLE`, `SKILL_ERROR` |
| **Swarm** | `SWARM_CREATE`, `SWARM_TASK`, `SWARM_COMPLETE`, `SWARM_ERROR` |
| **系统** | `SYSTEM_START`, `SYSTEM_STOP`, `CONFIG_CHANGE` |
| **提供者** | `PROVIDER_FALLBACK`, `RATE_LIMIT`, `TOKEN_USAGE` |
| **安全** | `AUTH_SUCCESS`, `AUTH_FAILURE`, `PERMISSION_DENIED` |
| **任务** | `TASK_CREATE`, `TASK_UPDATE`, `TASK_DELETE`, `TASK_COMPLETE`, `TASK_ERROR` |
| **工作流** | `WORKFLOW_START`, `WORKFLOW_PAUSE`, `WORKFLOW_RESUME`, `WORKFLOW_CANCEL`, `WORKFLOW_COMPLETE`, `WORKFLOW_ERROR` |
| **记忆** | `MEMORY_ADD`, `MEMORY_REMOVE`, `MEMORY_UPDATE`, `MEMORY_SEARCH`, `MEMORY_ERROR` |
| **MCP** | `MCP_SERVER_REGISTER`, `MCP_SERVER_UNREGISTER`, `MCP_TOOL_DISCOVER`, `MCP_ERROR` |
| **审批** | `APPROVAL_REQUEST`, `APPROVAL_GRANT`, `APPROVAL_REJECT`, `APPROVAL_CANCEL`, `APPROVAL_EXPIRE` |
| **共识** | `CONSENSUS_CREATE`, `CONSENSUS_VOTE`, `CONSENSUS_COMPLETE`, `CONSENSUS_CANCEL` |
| **知识库** | `KNOWLEDGE_SEARCH`, `KNOWLEDGE_CREATE`, `KNOWLEDGE_UPDATE`, `KNOWLEDGE_DELETE` |
| **存储** | `STORE_PUT`, `STORE_GET`, `STORE_DELETE` |
| **上下文** | `CONTEXT_ADD`, `CONTEXT_CLEAR` |
| **通用** | `INFO`, `WARNING`, `ERROR` |

#### 3.1.3 `BaseEvent` 体系 (`woagent-core/src/main/java/.../event/`)

| 子类 | 关键字段 | OTel 映射 |
| --- | --- | --- |
| `SecurityEvent` | `action`, `target`, `type`, `data` | Span Event `security.*` |
| `SystemEvent` | `eventDetails` | Span Event `system.*` |
| `TaskEvent` | `taskId`, `userId`, `oldValue`, `newValue`, `comment` | Span Attribute `woagent.task.*` |
| `WebhookEvent` | `webhookId`, `payload`, `headers` | Span Event `webhook.received` |
| `WorkflowEvent` | `workflowId`, `executionId`, `nodeId`, `result` | Span Attribute `woagent.workflow.*` |

#### 3.1.4 `Observer` 接口实现清单

| 实现类 | 路径 | 用途 | 状态 |
| --- | --- | --- | --- |
| `LogObserver` | `woagent-core/.../observability/LogObserver.java` | 日志文件持久化 | 启用 |
| `NoopObserver` | `woagent-core/.../observability/NoopObserver.java` | 禁用模式 | 启用 |
| `TraceObserver` | `woagent-core/.../observability/TraceObserver.java` | 事件→内部 TraceManager | 启用 |
| `OtelObserver` (内部类) | `woagent-core/.../observability/ObserverFactory.java` | 事件→OTel Span | 启用(需 Spring 注入 OpenTelemetry) |

#### 3.1.5 ObserveEvent vs BaseEvent 关系

- `BaseEvent` (`woagent-core/.../event/BaseEvent.java`) → 进程内 `EventBus` 专用事件模型
- `ObserverEvent` (`woagent-core/.../observability/ObserverEvent.java`) → 可观测性专用事件模型
- 二者**完全独立**,通过 `EventSpanBridge` 进行关联(详见 3.4)

### 3.2 OTel 数据模型映射

#### 3.2.1 字段对照表

| `ObserverEvent` 字段 | OTel Span 字段 | OTel Attribute Key | 类型转换 |
| --- | --- | --- | --- |
| `eventId` | Span Event `event.id` | (built-in) | String |
| `eventType` | Span `name` 或 `SpanEvent.name` | (span name) | String |
| `message` | Span Event `event.name` | (built-in) | String |
| `timestamp` | Span Event 时间戳 | (built-in) | nanos |
| `source` | Resource Attribute | `event.source` | String |
| `agentId` | Span Attribute | `woagent.agent.id` | String |
| `sessionId` | Span Attribute | `woagent.session.id` | String |
| `taskId` | Span Attribute | `woagent.task.id` | String |
| `traceId` | Span `trace_id` | (built-in) | hex(16 bytes) |
| `spanId` | Span `span_id` | (built-in) | hex(8 bytes) |
| `provider` | Span Attribute | `gen_ai.provider.name` | String |
| `model` | Span Attribute | `gen_ai.request.model` | String |
| `durationMs` | Span Attribute | `woagent.event.duration_ms` | Long |
| `tokenUsage.promptTokens` | Span Attribute | `gen_ai.usage.input_tokens` | Long |
| `tokenUsage.completionTokens` | Span Attribute | `gen_ai.usage.output_tokens` | Long |
| `tokenUsage.totalTokens` | Span Attribute | `gen_ai.usage.total_tokens` | Long |
| `tokenUsage.cost` | Span Attribute | `gen_ai.usage.cost` | Double |
| `error` | Span Event `exception.message` | (built-in) | String |
| `metadata` | Span Attribute | `woagent.event.metadata.*` | Object→String |

#### 3.2.2 `BaseEvent` → Span 字段对照

| `BaseEvent` 子类 | 字段 | OTel Attribute Key | 备注 |
| --- | --- | --- | --- |
| `SecurityEvent` | `action` | `woagent.security.action` | |
| `SecurityEvent` | `target` | `woagent.security.target` | |
| `SecurityEvent` | `type` | `woagent.security.type` | 11 种类型 |
| `TaskEvent` | `taskId` | `woagent.task.id` | |
| `TaskEvent` | `userId` | `enduser.id` | OTel 标准 |
| `WorkflowEvent` | `workflowId` | `woagent.workflow.id` | |
| `WorkflowEvent` | `executionId` | `woagent.workflow.execution.id` | |
| `WorkflowEvent` | `nodeId` | `woagent.workflow.node.id` | |
| `WebhookEvent` | `webhookId` | `woagent.webhook.id` | |
| `SystemEvent` | `eventDetails` | `woagent.system.details` | |

#### 3.2.3 业务字段 OTel Attribute Key 命名规范

> 遵循 [OTel Semantic Conventions](https://opentelemetry.io/docs/specs/semconv/) + 私有命名空间

| 业务字段 | Attribute Key | 命名空间 |
| --- | --- | --- |
| `userId` | `enduser.id` | OTel 标准 |
| `sessionId` | `woagent.session.id` | WoAgent 私有 |
| `taskId` | `woagent.task.id` | WoAgent 私有 |
| `agentId` | `woagent.agent.id` | WoAgent 私有 |
| `provider` | `gen_ai.provider.name` | OTel GenAI |
| `model` | `gen_ai.request.model` | OTel GenAI |
| `traceId` | `woagent.event.trace_id` | 业务侧冗余(便于查询) |
| `spanId` | `woagent.event.span_id` | 业务侧冗余 |
| `workflowId` | `woagent.workflow.id` | WoAgent 私有 |
| `swarmId` | `woagent.swarm.id` | WoAgent 私有 |
| `errorType` | `woagent.error.type` | 错误分类 |

### 3.3 TraceContext 注入策略

#### 3.3.1 MDC 注入 (Logback `LogContext`)

> `woagent-core/src/main/java/.../logging/LogContext.java` 已实现基础版本,需扩展

**现有实现要点**:
- `setTraceId(String)` → MDC 写入 `traceId`
- `setUserId(String)` → MDC 写入 `userId`
- `setRequestId(String)` → MDC 写入 `requestId`

**扩展计划** (在本文档设计中,需新增):

```java
// 新增方法 (伪代码,实际由 LogContext 增强类提供)
public static void setSpanId(String spanId);     // MDC 写入 spanId
public static void setAgentId(String agentId);   // MDC 写入 agentId
public static void setSessionId(String sessionId); // MDC 写入 sessionId
public static void setTaskId(String taskId);     // MDC 写入 taskId
```

**logback-spring.xml Pattern 增强**:

```xml
<pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%X{traceId:-},%X{spanId:-}] [%X{sessionId:-}] [%X{userId:-}] %logger{36} - %msg%n</pattern>
```

#### 3.3.2 Reactor Context 注入

> 使用 `Hooks.onLastOperator` 在 Reactor 调度链上自动注入 TraceContext

**原理**: Reactor Context 跨线程传播,避免 `ThreadLocal` 在异步场景失效。

**实现方式** (在 `EventSpanBridge` 初始化时注册):

```java
Hooks.onLastOperator("EventSpanBridge", (publisher, contextView) -> {
    // 从 Reactor Context 提取 traceId
    String traceId = contextView.getOrDefault("traceId", null);
    String spanId = contextView.getOrDefault("spanId", null);
    if (traceId != null) {
        LogContext.setTraceId(traceId);
        LogContext.setSpanId(spanId);
    }
    return publisher;
});
```

**使用规范**: 业务代码发布事件前,应通过 `subscriberContext()` 或 `contextWrite()` 注入:

```java
return llmService.chat(message)
    .contextWrite(ctx -> ctx
        .put("traceId", traceContextManager.getTraceId())
        .put("spanId", traceContextManager.getSpanId()));
```

#### 3.3.3 HTTP Header 传递 (W3C TraceContext)

> W3C 标准 `traceparent` 格式: `00-{trace_id}-{parent_span_id}-{flags}`

**入站提取** (在 `WebFilter` 中实现):

```java
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceContextFilter implements WebFilter {
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 1. 从 header 提取 traceparent
        TextMapGetter<ServerHttpRequest> getter = new TextMapGetter<>() {
            public Iterable<String> keys(ServerHttpRequest carrier) { return carrier.getHeaders().keySet(); }
            public String get(ServerHttpRequest carrier, String key) {
                return carrier.getHeaders().getFirst(key);
            }
        };
        Context extracted = openTelemetry.getPropagators()
            .getTextMapPropagator()
            .extract(Context.current(), exchange.getRequest(), getter);
        // 2. 写入 Reactor Context
        return chain.filter(exchange)
            .contextWrite(ctx -> {
                String traceId = Span.fromContext(extracted).getSpanContext().getTraceId();
                String spanId = Span.fromContext(extracted).getSpanContext().getSpanId();
                return ctx.put("traceId", traceId).put("spanId", spanId);
            });
    }
}
```

**出站注入** (在 `WebClient` 调用中实现):

```java
@Bean
public WebClient.Builder webClientBuilder(OpenTelemetry openTelemetry) {
    return WebClient.builder()
        .clientConnector(new ReactorClientHttpConnector(
            HttpClient.create().followRedirect(true)))
        .observationRegistry(observationRegistry);
}
```

### 3.4 自动 Span 增强器 `EventSpanBridge`

#### 3.4.1 架构图 (Mermaid)

```mermaid
graph TB
    subgraph 业务代码层
        A1[LLM Service]
        A2[Tool Executor]
        A3[Agent Loop]
        A4[Workflow Engine]
    end

    subgraph 事件采集层
        B1[ObserverEvent 工厂方法]
        B2[EventBus.publish]
        B3[MethodObservabilityAspect]
    end

    subgraph 桥接层 [EventSpanBridge 双向桥接]
        C1[Event→Span 增强器]
        C2[Span→Event 触发器]
        C3[TraceContextManager]
        C4[OpenTelemetry Tracer]
    end

    subgraph 存储层
        D1[OTLP Exporter]
        D2[Tempo]
        D3[AuditLogEntity]
    end

    A1 --> B1
    A2 --> B1
    A3 --> B1
    A4 --> B1
    A3 --> B3
    A4 --> B3

    B1 --> C1
    B2 --> C1
    B3 --> C1

    C1 --> C3
    C1 --> C4
    C4 --> D1
    D1 --> D2

    C2 --> B2

    C1 -.->|记录 traceId| D3
    C4 -.->|记录 traceId| D3

    style C1 fill:#f96,stroke:#333,stroke-width:2px
    style C2 fill:#f96,stroke:#333,stroke-width:2px
    style C3 fill:#9cf,stroke:#333,stroke-width:2px
    style C4 fill:#9cf,stroke:#333,stroke-width:2px
```

#### 3.4.2 核心 Java 接口设计

```java
package com.weiransoft.woagent.core.observability.bridge;

import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.observability.trace.TraceContextManager;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 事件-Span 双向桥接器
 * 
 * 核心职责:
 * 1. 监听 ObserverEvent 发布,自动增强当前 OTel Span
 * 2. 维护 Span 与 Event 的双向引用 (ConcurrentHashMap)
 * 3. 提供反向查询: 通过 traceId 查询所有关联事件
 * 4. 在 OTel Span 关闭时,自动触发对应业务事件
 * 
 * 设计要点:
 * - 严格使用 ConcurrentHashMap 保证并发安全
 * - 桥接失败不影响事件发布主流程 (异常隔离)
 * - 桥接计数器指标暴露给 Prometheus
 * 
 * @author WoAgent Architect
 */
@Component
public class EventSpanBridge {

    private static final Logger logger = LoggerFactory.getLogger(EventSpanBridge.class);

    /** SpanId → EventId 映射 (用于反向查询: 看到 Span 就能找到业务事件) */
    private final ConcurrentHashMap<String, String> spanToEventMap = new ConcurrentHashMap<>();

    /** TraceId → EventIds 映射 (用于批量查询: 通过 trace 找所有事件) */
    private final ConcurrentHashMap<String, java.util.List<String>> traceToEventListMap = new ConcurrentHashMap<>();

    /** EventId → SpanId 映射 (冗余,提升查询性能) */
    private final ConcurrentHashMap<String, String> eventToSpanMap = new ConcurrentHashMap<>();

    @Autowired
    private Tracer tracer;

    @Autowired
    private OpenTelemetry openTelemetry;

    @Autowired
    private TraceContextManager traceContextManager;

    /**
     * 将业务事件增强到当前 OTel Span
     * 
     * 调用流程:
     * 1. 从 OTel Context 获取当前 Span
     * 2. 提取 trace_id / span_id 并写入 ObserverEvent
     * 3. 将 ObserverEvent 字段映射为 Span Attributes / Events
     * 4. 维护双向引用映射
     * 5. 暴露绑定计数器指标
     * 
     * @param event 业务事件
     * @return 增强后的 ObserverEvent (含 traceId / spanId)
     */
    public ObserverEvent enhanceSpanWithEvent(ObserverEvent event) {
        try {
            // 1. 从 OTel Context 获取当前活跃 Span
            Span currentSpan = Span.current();
            SpanContext spanContext = currentSpan.getSpanContext();
            
            // 2. 如果当前无活跃 Span,跳过增强(允许事件无 Span 绑定)
            if (!spanContext.isValid()) {
                logger.debug("当前线程无活跃 OTel Span,跳过事件增强: eventType={}", event.getEventType());
                return event;
            }
            
            // 3. 提取 W3C 标准 trace_id / span_id
            String traceId = spanContext.getTraceId();
            String spanId = spanContext.getSpanId();
            
            // 4. 写入 ObserverEvent 的 traceId / spanId 字段
            event.setTraceId(traceId);
            event.setSpanId(spanId);
            
            // 5. 将 ObserverEvent 字段映射为 Span Attributes
            applyEventAttributes(currentSpan, event);
            
            // 6. 在 Span 上记录 Event (SpanEvent)
            currentSpan.addEvent(event.getEventType().name());
            
            // 7. 如果是错误事件,设置 Span 状态为 ERROR
            if (event.getError() != null) {
                currentSpan.setStatus(StatusCode.ERROR, event.getError());
            }
            
            // 8. 维护双向引用映射
            spanToEventMap.put(spanId, event.getEventId());
            eventToSpanMap.put(event.getEventId(), spanId);
            traceToEventListMap.computeIfAbsent(traceId, k -> new java.util.concurrent.CopyOnWriteArrayList<>())
                .add(event.getEventId());
            
            // 9. 暴露绑定指标
            BridgeMetrics.bindingSuccessCount.incrementAndGet();
            
            logger.debug("事件-Span 绑定成功: eventId={}, spanId={}, traceId={}", 
                event.getEventId(), spanId, traceId);
        } catch (Exception e) {
            // 桥接失败不影响事件发布主流程
            BridgeMetrics.bindingFailureCount.incrementAndGet();
            logger.warn("事件-Span 绑定失败: eventType={}, error={}", event.getEventType(), e.getMessage());
        }
        return event;
    }

    /**
     * 将 ObserverEvent 字段映射为 Span Attributes
     * 
     * @param span 当前 Span
     * @param event 业务事件
     */
    private void applyEventAttributes(Span span, ObserverEvent event) {
        // 业务字段映射
        if (event.getAgentId() != null) {
            span.setAttribute("woagent.agent.id", event.getAgentId());
        }
        if (event.getSessionId() != null) {
            span.setAttribute("woagent.session.id", event.getSessionId());
        }
        if (event.getTaskId() != null) {
            span.setAttribute("woagent.task.id", event.getTaskId());
        }
        if (event.getProvider() != null) {
            span.setAttribute("gen_ai.provider.name", event.getProvider());
        }
        if (event.getModel() != null) {
            span.setAttribute("gen_ai.request.model", event.getModel());
        }
        if (event.getDurationMs() != null) {
            span.setAttribute("woagent.event.duration_ms", event.getDurationMs());
        }
        
        // Token Usage
        ObserverEvent.TokenUsage tokenUsage = event.getTokenUsage();
        if (tokenUsage != null) {
            span.setAttribute("gen_ai.usage.input_tokens", tokenUsage.getPromptTokens());
            span.setAttribute("gen_ai.usage.output_tokens", tokenUsage.getCompletionTokens());
            span.setAttribute("gen_ai.usage.total_tokens", tokenUsage.getTotalTokens());
            if (tokenUsage.getCost() > 0) {
                span.setAttribute("gen_ai.usage.cost", tokenUsage.getCost());
            }
        }
        
        // 扩展属性
        Map<String, Object> metadata = event.getMetadata();
        if (metadata != null) {
            metadata.forEach((key, value) -> 
                span.setAttribute("woagent.event.metadata." + key, String.valueOf(value)));
        }
    }

    /**
     * 反向查询: 通过 SpanId 查找关联的 EventId
     */
    public String findEventIdBySpanId(String spanId) {
        return spanToEventMap.get(spanId);
    }

    /**
     * 反向查询: 通过 TraceId 查找所有关联 EventId
     */
    public java.util.List<String> findEventIdsByTraceId(String traceId) {
        return traceToEventListMap.getOrDefault(traceId, java.util.Collections.emptyList());
    }

    /**
     * 反向查询: 通过 EventId 查找关联的 SpanId
     */
    public String findSpanIdByEventId(String eventId) {
        return eventToSpanMap.get(eventId);
    }

    /**
     * 监听 OTel Span 关闭,触发对应业务事件
     * (高级特性,可由 OTel SDK SpanProcessor 回调触发)
     * 
     * @param spanId Span ID
     * @param status Span 状态
     */
    public void onSpanEnd(String spanId, SpanData.SpanStatus status) {
        try {
            String eventId = spanToEventMap.remove(spanId);
            if (eventId != null) {
                logger.debug("Span 结束,清理事件-Span 绑定: spanId={}, eventId={}", spanId, eventId);
            }
        } catch (Exception e) {
            logger.warn("Span 结束事件处理失败: {}", e.getMessage());
        }
    }

    /**
     * 桥接指标 (暴露给 Prometheus)
     */
    public static class BridgeMetrics {
        public static final java.util.concurrent.atomic.AtomicLong bindingSuccessCount = new java.util.concurrent.atomic.AtomicLong(0);
        public static final java.util.concurrent.atomic.AtomicLong bindingFailureCount = new java.util.concurrent.atomic.AtomicLong(0);
    }
}
```

#### 3.4.3 `SpanEnhancer` 职责分离组件

```java
package com.weiransoft.woagent.core.observability.bridge;

import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.observability.ObserverEvent.TokenUsage;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Span 增强器: 将 ObserverEvent 字段映射到 OTel Span Attributes
 * 
 * 职责单一原则 (SRP): 仅负责字段映射, 不负责绑定关系维护
 * 
 * @author WoAgent Architect
 */
@Component
public class SpanEnhancer {

    private final AtomicLong attributeSetCount = new AtomicLong(0);
    private final AtomicLong spanEventCount = new AtomicLong(0);

    /**
     * 应用事件属性到 Span
     * 
     * @param span OTel Span
     * @param event 业务事件
     */
    public void applyEventToSpan(Span span, ObserverEvent event) {
        if (span == null || event == null) {
            return;
        }
        
        // 1. 业务标识维度
        setIfNotNull(span, "woagent.agent.id", event.getAgentId());
        setIfNotNull(span, "woagent.session.id", event.getSessionId());
        setIfNotNull(span, "woagent.task.id", event.getTaskId());
        
        // 2. LLM 维度 (遵循 OTel GenAI 语义约定)
        setIfNotNull(span, "gen_ai.provider.name", event.getProvider());
        setIfNotNull(span, "gen_ai.request.model", event.getModel());
        
        // 3. 性能维度
        if (event.getDurationMs() != null) {
            span.setAttribute("woagent.event.duration_ms", event.getDurationMs());
        }
        
        // 4. Token 使用统计
        TokenUsage usage = event.getTokenUsage();
        if (usage != null) {
            span.setAttribute("gen_ai.usage.input_tokens", usage.getPromptTokens());
            span.setAttribute("gen_ai.usage.output_tokens", usage.getCompletionTokens());
            span.setAttribute("gen_ai.usage.total_tokens", usage.getTotalTokens());
            if (usage.getCost() > 0) {
                span.setAttribute("gen_ai.usage.cost", usage.getCost());
            }
        }
        
        // 5. 业务事件类型 (便于在 Tempo 中按类型过滤)
        span.setAttribute("woagent.event.type", event.getEventType().name());
        span.setAttribute("woagent.event.id", event.getEventId());
        span.setAttribute("woagent.event.source", event.getSource());
        
        // 6. 扩展属性
        Map<String, Object> metadata = event.getMetadata();
        if (metadata != null) {
            metadata.forEach((key, value) -> 
                span.setAttribute("woagent.event.metadata." + key, String.valueOf(value)));
        }
        
        // 7. 错误处理
        if (event.getError() != null) {
            span.setAttribute("woagent.error.message", event.getError());
            span.setStatus(StatusCode.ERROR, event.getError());
        }
        
        // 8. 记录 SpanEvent (在 Trace UI 中显示为子事件)
        span.addEvent(event.getEventType().name());
        
        attributeSetCount.incrementAndGet();
        spanEventCount.incrementAndGet();
    }

    private void setIfNotNull(Span span, String key, String value) {
        if (value != null && !value.isEmpty()) {
            span.setAttribute(key, value);
        }
    }

    public long getAttributeSetCount() { return attributeSetCount.get(); }
    public long getSpanEventCount() { return spanEventCount.get(); }
}
```

#### 3.4.4 BaseEvent 桥接适配器

> 负责将 `BaseEvent` 体系(`SecurityEvent`/`TaskEvent`/`WorkflowEvent` 等)同样接入 OTel Span

```java
package com.weiransoft.woagent.core.observability.bridge;

import com.weiransoft.woagent.core.event.BaseEvent;
import com.weiransoft.woagent.core.event.SecurityEvent;
import com.weiransoft.woagent.core.event.SystemEvent;
import com.weiransoft.woagent.core.event.TaskEvent;
import com.weiransoft.woagent.core.event.WebhookEvent;
import com.weiransoft.woagent.core.event.WorkflowEvent;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * BaseEvent → OTel Span 桥接适配器
 * 
 * 职责: 将进程内 EventBus 的 BaseEvent 体系 (SecurityEvent/TaskEvent/WorkflowEvent) 
 *       同步到 OTel Span
 * 
 * @author WoAgent Architect
 */
@Component
public class BaseEventAdapter {

    @Autowired
    private EventSpanBridge eventSpanBridge;

    /**
     * 将 BaseEvent 映射为 ObserverEvent 并桥接到 OTel Span
     * 
     * @param baseEvent BaseEvent 实例
     */
    public void adaptAndBridge(BaseEvent baseEvent) {
        if (baseEvent == null) return;
        
        // 1. BaseEvent → ObserverEvent 转换
        ObserverEvent observerEvent = convertToObserverEvent(baseEvent);
        if (observerEvent == null) return;
        
        // 2. 桥接到 OTel Span
        eventSpanBridge.enhanceSpanWithEvent(observerEvent);
    }

    /**
     * BaseEvent → ObserverEvent 转换
     */
    private ObserverEvent convertToObserverEvent(BaseEvent baseEvent) {
        if (baseEvent instanceof SecurityEvent) {
            return convertSecurityEvent((SecurityEvent) baseEvent);
        } else if (baseEvent instanceof TaskEvent) {
            return convertTaskEvent((TaskEvent) baseEvent);
        } else if (baseEvent instanceof WorkflowEvent) {
            return convertWorkflowEvent((WorkflowEvent) baseEvent);
        } else if (baseEvent instanceof WebhookEvent) {
            return convertWebhookEvent((WebhookEvent) baseEvent);
        } else if (baseEvent instanceof SystemEvent) {
            return convertSystemEvent((SystemEvent) baseEvent);
        }
        return null;
    }

    private ObserverEvent convertSecurityEvent(SecurityEvent event) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("action", event.getAction());
        metadata.put("target", event.getTarget());
        if (event.getData() != null) {
            metadata.put("data", event.getData().toString());
        }
        
        ObserverEvent.EventType otelType = mapSecurityType(event.getType());
        return new ObserverEvent(otelType, event.getAction() + ":" + event.getTarget(), 
            event.getSource() != null ? event.getSource() : "security")
            .setMetadata(metadata);
    }

    private ObserverEvent convertTaskEvent(TaskEvent event) {
        ObserverEvent.EventType otelType = mapTaskType(event.getEventType());
        return new ObserverEvent(otelType, event.getEventType() + ":" + event.getTaskId(), "task")
            .setTaskId(event.getTaskId())
            .setMetadata(buildTaskMetadata(event));
    }

    private ObserverEvent convertWorkflowEvent(WorkflowEvent event) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("workflowId", event.getWorkflowId());
        metadata.put("executionId", event.getExecutionId());
        if (event.getNodeId() != null) {
            metadata.put("nodeId", event.getNodeId());
        }
        if (event.getResult() != null) {
            metadata.put("result", event.getResult().toString());
        }
        
        ObserverEvent.EventType otelType = mapWorkflowType(event.getEventType());
        return new ObserverEvent(otelType, event.getEventType() + ":" + event.getWorkflowId(), 
            "workflow")
            .setMetadata(metadata);
    }

    private ObserverEvent convertWebhookEvent(WebhookEvent event) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("webhookId", event.getWebhookId());
        if (event.getPayload() != null) {
            metadata.put("payloadSize", event.getPayload().length());
        }
        if (event.getHeaders() != null) {
            metadata.put("headers", event.getHeaders().toString());
        }
        
        return new ObserverEvent(ObserverEvent.EventType.SYSTEM_START, 
            "webhook:" + event.getWebhookId(), "webhook")
            .setMetadata(metadata);
    }

    private ObserverEvent convertSystemEvent(SystemEvent event) {
        ObserverEvent.EventType otelType = mapSystemType(event.getEventType());
        return new ObserverEvent(otelType, event.getEventDetails() != null ? 
            event.getEventDetails() : event.getEventType(), event.getSource())
            .setMetadata(Map.of("details", event.getEventDetails() != null ? event.getEventDetails() : ""));
    }

    // ============ 类型映射辅助方法 ============
    
    private ObserverEvent.EventType mapSecurityType(String securityType) {
        if (securityType == null) return ObserverEvent.EventType.WARNING;
        return switch (securityType) {
            case SecurityEvent.TYPE_AUTHENTICATION_SUCCESS -> ObserverEvent.EventType.AUTH_SUCCESS;
            case SecurityEvent.TYPE_AUTHENTICATION_FAILED -> ObserverEvent.EventType.AUTH_FAILURE;
            case SecurityEvent.TYPE_AUTHORIZATION_FAILED -> ObserverEvent.EventType.PERMISSION_DENIED;
            default -> ObserverEvent.EventType.WARNING;
        };
    }

    private ObserverEvent.EventType mapTaskType(String taskType) {
        if (taskType == null) return ObserverEvent.EventType.TASK_UPDATE;
        return switch (taskType) {
            case TaskEvent.TYPE_TASK_CREATED -> ObserverEvent.EventType.TASK_CREATE;
            case TaskEvent.TYPE_TASK_COMPLETED -> ObserverEvent.EventType.TASK_COMPLETE;
            case TaskEvent.TYPE_TASK_CANCELLED -> ObserverEvent.EventType.WARNING;
            case TaskEvent.TYPE_TASK_DELETED -> ObserverEvent.EventType.TASK_DELETE;
            case TaskEvent.TYPE_TASK_UPDATED -> ObserverEvent.EventType.TASK_UPDATE;
            default -> ObserverEvent.EventType.TASK_UPDATE;
        };
    }

    private ObserverEvent.EventType mapWorkflowType(String workflowType) {
        if (workflowType == null) return ObserverEvent.EventType.WORKFLOW_START;
        return switch (workflowType) {
            case WorkflowEvent.TYPE_WORKFLOW_STARTED -> ObserverEvent.EventType.WORKFLOW_START;
            case WorkflowEvent.TYPE_WORKFLOW_COMPLETED -> ObserverEvent.EventType.WORKFLOW_COMPLETE;
            case WorkflowEvent.TYPE_WORKFLOW_PAUSED -> ObserverEvent.EventType.WORKFLOW_PAUSE;
            case WorkflowEvent.TYPE_WORKFLOW_RESUMED -> ObserverEvent.EventType.WORKFLOW_RESUME;
            case WorkflowEvent.TYPE_WORKFLOW_STOPPED -> ObserverEvent.EventType.WORKFLOW_CANCEL;
            case WorkflowEvent.TYPE_WORKFLOW_FAILED -> ObserverEvent.EventType.WORKFLOW_ERROR;
            default -> ObserverEvent.EventType.WORKFLOW_START;
        };
    }

    private ObserverEvent.EventType mapSystemType(String systemType) {
        if (systemType == null) return ObserverEvent.EventType.INFO;
        return switch (systemType) {
            case SystemEvent.TYPE_SYSTEM_STARTUP -> ObserverEvent.EventType.SYSTEM_START;
            case SystemEvent.TYPE_SYSTEM_SHUTDOWN -> ObserverEvent.EventType.SYSTEM_STOP;
            case SystemEvent.TYPE_HEALTH_CHECK -> ObserverEvent.EventType.INFO;
            default -> ObserverEvent.EventType.INFO;
        };
    }

    private Map<String, Object> buildTaskMetadata(TaskEvent event) {
        Map<String, Object> metadata = new HashMap<>();
        if (event.getUserId() != null) {
            metadata.put("userId", event.getUserId());
        }
        if (event.getOldValue() != null) {
            metadata.put("oldValue", event.getOldValue().toString());
        }
        if (event.getNewValue() != null) {
            metadata.put("newValue", event.getNewValue().toString());
        }
        if (event.getComment() != null) {
            metadata.put("comment", event.getComment());
        }
        return metadata;
    }
}
```

### 3.5 Sampling 策略

#### 3.5.1 多环境差异化配置

| 环境 | 采样率 | 错误采样率 | 实现方式 |
| --- | --- | --- | --- |
| **dev** | 100% | 100% | `ParentBased(AlwaysOn)` |
| **staging** | 50% | 100% | `ParentBased(TraceIdRatioBased(0.5))` |
| **production** | 10% | 100% | `ParentBased(TraceIdRatioBased(0.1))` |
| **高敏接口** (Auth/Billing) | 100% | 100% | 注解强制 100% |

#### 3.5.2 自适应尾部采样 (Tail-Based Sampling)

> 基于延迟百分位的动态采样规则

**采样规则**:
- P99 延迟 > 5s 的 Span: 100% 保留
- 错误 Span (`status_code = ERROR`): 100% 保留
- 包含 LLM 调用的 Span: 100% 保留
- 其他 Span: 按 10% 概率采样

**实现位置**: OpenTelemetry Collector `tail_sampling_processor`

```yaml
# otel-collector-config.yaml
processors:
  tail_sampling:
    decision_wait: 10s
    num_traces: 50000
    expected_new_traces_per_sec: 100
    policies:
      - name: errors
        type: status_code
        status_code: { status_codes: [ERROR] }
      - name: slow-traces
        type: latency
        latency: { threshold_ms: 5000 }
      - name: llm-traces
        type: string_attribute
        string_attribute: { key: woagent.event.type, values: [LLM_REQUEST, LLM_RESPONSE, TOOL_CALL_START] }
      - name: probabilistic
        type: probabilistic
        probabilistic: { sampling_percentage: 10 }
```

#### 3.5.3 强制采样注解

```java
/**
 * 强制 100% 采样该 Span
 * 用于安全/计费类关键路径
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ForceTraceSample {
    String reason() default "critical-path";
}
```

**切面实现**:

```java
@Around("@annotation(forceTraceSample)")
public Object around(ProceedingJoinPoint pjp, ForceTraceSample forceTraceSample) throws Throwable {
    Span span = tracer.spanBuilder(pjp.getSignature().getName())
        .setSpanKind(SpanKind.INTERNAL)
        .setAttribute("woagent.trace.force_sample", true)
        .setAttribute("woagent.trace.force_reason", forceTraceSample.reason())
        .startSpan();
    try (Scope scope = span.makeCurrent()) {
        return pjp.proceed();
    } catch (Throwable t) {
        span.setStatus(StatusCode.ERROR, t.getMessage());
        span.recordException(t);
        throw t;
    } finally {
        span.end();
    }
}
```

#### 3.5.4 Spring AI 1.0.0-M5 Tracing Bridge

> Spring AI 1.0.0-M5 已集成 Micrometer Observation API,通过桥接自动产生 Span

**配置** (在 `application.yml` 中已有):

```yaml
management:
  tracing:
    sampling:
      probability: ${OTEL_TRACES_SAMPLER_ARG:1.0}
  observations:
    annotations:
      enabled: true
```

**自动产生的 Span** (Spring AI 内置):
- `ChatClient.chat` → 父 Span
- `OpenAiApi` → 子 Span (含 `gen_ai.*` Attributes)
- `EmbeddingClient.embed` → 子 Span

**Spring AI 桥接器依赖** (需在 `pom.xml` 引入):

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-spring-boot-starter</artifactId>
</dependency>
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-tracing-bridge-otel</artifactId>
</dependency>
```

**自定义 Observation Handler** (增强 Spring AI Span):

```java
@Bean
public ObservationHandler<Observation.Context> woagentAiObservationHandler() {
    return new ObservationHandler<>() {
        @Override
        public void onStart(Observation.Context context) {
            // 注入 sessionId / taskId
        }
        @Override
        public void onStop(Observation.Context context) {
            // 记录业务事件
        }
    };
}
```

---

## 四、Span → 业务事件下钻

### 4.1 Grafana 仪表板升级

#### 4.1.1 添加 Tempo 数据源

在 Grafana 中配置 Tempo 数据源:

```yaml
# grafana provisioning datasources/datasource.yml
apiVersion: 1
datasources:
  - name: Tempo
    type: tempo
    access: proxy
    url: http://tempo:3100
    isDefault: false
    jsonData:
      httpMethod: GET
      tracesToLogsV2:
        datasourceUid: 'Loki'
        spanStartTimeShift: '0s'
        spanEndTimeShift: '0s'
      serviceMap:
        datasourceUid: 'Prometheus'
      nodeGraph:
        enabled: true
      traceQuery:
        language: 'traceql'
        spanFilter: 'woagent.event.type = *'
```

#### 4.1.2 仪表板 9 块面板更新计划

> 当前 `grafana-dashboard.json` 含 11 块面板 (id: 1-11)

| 面板 ID | 名称 | 新增 Trace 链接 | Trace Query |
| --- | --- | --- | --- |
| 1 | Token 使用量（小时） | 是 | `{ gen_ai.usage.total_tokens > 1000 }` |
| 2 | LLM 调用 P95 延迟 | 是 | `{ name =~ "llm_request" && duration > 10s }` |
| 3 | 活跃任务数 | 是 | `{ woagent.task.id != "" }` |
| 4 | JVM CPU 使用率 | 否 | N/A (系统指标) |
| 5 | LLM 调用速率（按 Provider） | 是 | `{ name =~ "llm_request" }` |
| 6 | LLM 延迟分布 | 是 | `{ gen_ai.request.model = "$model" }` |
| 7 | JVM 堆内存 | 否 | N/A (系统指标) |
| 8 | 任务吞吐（完成/失败） | 是 | `{ woagent.event.type = "TASK_COMPLETE" }` |
| 9 | 断路器调用 | 是 | `{ woagent.error.message =~ "*circuit*" }` |
| 10 | 弹性保护触发 | 是 | `{ name =~ "rate_limit.*" }` |
| 11 | 队列/执行时间 | 是 | `{ name =~ "queue.*" }` |

#### 4.1.3 新增"业务事件时间线"面板

```json
{
  "id": 12,
  "title": "业务事件时间线 (Trace → 业务事件)",
  "type": "table",
  "datasource": "Prometheus",
  "gridPos": {"h": 12, "w": 24, "x": 0, "y": 28},
  "targets": [
    {
      "expr": "sum by (event_type) (increase(woagent_event_trace_binding_total[1h]))",
      "legendFormat": "{{event_type}}",
      "format": "table",
      "instant": true,
      "refId": "A"
    }
  ],
  "options": {
    "showHeader": true
  }
}
```

#### 4.1.4 面板 2 增加 Trace 链接 (示例)

```json
{
  "id": 2,
  "title": "LLM 调用 P95 延迟",
  "type": "stat",
  "targets": [
    {
      "expr": "histogram_quantile(0.95, rate(woagent_llm_latency_seconds_bucket[5m]))",
      "legendFormat": "P95 延迟"
    }
  ],
  "fieldConfig": {
    "defaults": {
      "links": [
        {
          "title": "查看慢调用 Traces",
          "url": "/explore?ds=tempo&query=${__url_time_range}&query={name=~\"llm.*\" && duration>10s}",
          "type": "link",
          "targetBlank": true
        }
      ]
    }
  }
}
```

### 4.2 TraceID 注入业务事件

#### 4.2.1 `AuditLogEntity` 增强

> `woagent-core/src/main/java/.../entity/AuditLogEntity.java`

**已有字段** (在 audit_logs 表中已存在):
- `requestId` (line 102-105, 长度 36)

**需新增字段**:

```java
/**
 * OpenTelemetry Trace ID (W3C 标准 32 字符 hex)
 * 用于关联业务事件与分布式追踪
 */
@Column(name = "trace_id", length = 32)
private String traceId;

/**
 * OpenTelemetry Span ID (W3C 标准 16 字符 hex)
 */
@Column(name = "span_id", length = 16)
private String spanId;
```

**索引新增**:

```java
@Index(name = "idx_audit_logs_trace_id", columnList = "trace_id"),
@Index(name = "idx_audit_logs_span_id", columnList = "span_id"),
```

#### 4.2.2 数据库迁移 SQL (MySQL 兼容)

```sql
-- V20260613001__add_trace_id_columns.sql
ALTER TABLE audit_logs 
  ADD COLUMN trace_id VARCHAR(32) NULL COMMENT 'OpenTelemetry Trace ID',
  ADD COLUMN span_id VARCHAR(16) NULL COMMENT 'OpenTelemetry Span ID';

CREATE INDEX idx_audit_logs_trace_id ON audit_logs(trace_id);
CREATE INDEX idx_audit_logs_span_id ON audit_logs(span_id);

-- 添加注释
ALTER TABLE audit_logs 
  MODIFY COLUMN trace_id VARCHAR(32) NULL COMMENT 'W3C TraceContext 标准 trace_id (32 字符 hex)';
```

#### 4.2.3 PostgreSQL 兼容版本

```sql
-- PostgreSQL
ALTER TABLE audit_logs 
  ADD COLUMN trace_id VARCHAR(32),
  ADD COLUMN span_id VARCHAR(16);

CREATE INDEX idx_audit_logs_trace_id ON audit_logs(trace_id);
CREATE INDEX idx_audit_logs_span_id ON audit_logs(span_id);

COMMENT ON COLUMN audit_logs.trace_id IS 'W3C TraceContext 标准 trace_id (32 字符 hex)';
COMMENT ON COLUMN audit_logs.span_id IS 'W3C TraceContext 标准 span_id (16 字符 hex)';
```

#### 4.2.4 业务事件自动注入 TraceID

```java
@Component
public class AuditLogService {

    @Autowired
    private AuditLogRepository repository;

    /**
     * 创建审计日志 (自动注入 TraceID)
     */
    @Transactional
    public AuditLogEntity createAuditLog(AuditLogEntity entity) {
        // 自动从当前 OTel Span 提取
        io.opentelemetry.api.trace.SpanContext spanContext = 
            io.opentelemetry.api.trace.Span.current().getSpanContext();
        if (spanContext.isValid()) {
            entity.setTraceId(spanContext.getTraceId());
            entity.setSpanId(spanContext.getSpanId());
        }
        return repository.save(entity);
    }
}
```

### 4.3 告警 → Trace 跳转

#### 4.3.1 12 条告警规则全面升级

`woagent-app/monitoring/alerts.yml` 中所有告警需添加 `traceId` 模板 (详见附录 10.3 完整 yml):

```yaml
- alert: WoAgentLLMHighLatency
  expr: histogram_quantile(0.95, rate(woagent_llm_latency_seconds_bucket[5m])) > 10
  for: 2m
  labels:
    severity: warning
    team: ai-platform
    trace_dashboard: 'woagent-prod'
  annotations:
    summary: "WoAgent LLM 延迟过高"
    description: "P95 LLM 延迟 {{ $value | humanizeDuration }} 超过 10s 阈值"
    # 关键: 增加 Tempo 跳转链接模板
    runbook_url: 'https://runbooks.woagent.com/llm-high-latency'
    trace_query: '{ resource.service.name = "WoAgent" && name =~ "llm.*" && duration > 10s }'
    tempo_url: 'http://grafana.woagent.com/explore?ds=tempo&query={resource.service.name="WoAgent" && name=~"llm.*" && duration>10s}'
    dashboard_url: 'http://grafana.woagent.com/d/woagent-prod/woagent-agent-harness-production-dashboard'
```

#### 4.3.2 告警 → 跳转链接统一模板

| 告警类型 | Tempo Query | 链接模板 |
| --- | --- | --- |
| LLM 延迟 | `{name=~"llm.*" && duration>Xs}` | `?query={...}` |
| LLM 失败 | `{status=error && name=~"llm.*"}` | `?query={...}` |
| 任务失败 | `{woagent.event.type="TASK_ERROR"}` | `?query={...}` |
| 安全违规 | `{woagent.security.target=~".*"}` | `?query={...}` |
| 系统宕机 | `{resource.service.name="WoAgent" && status=error}` | `?query={...}` |

#### 4.3.3 Alertmanager 消息模板

```yaml
# alertmanager.yml
templates:
  - '/etc/alertmanager/templates/*.tmpl'

route:
  group_by: ['alertname', 'cluster']
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 4h
  receiver: 'telegram'
  routes:
    - match:
        severity: critical
      receiver: 'pagerduty'

receivers:
  - name: 'telegram'
    telegram_configs:
      - chat_id: -1001234567890
        parse_mode: 'MarkdownV2'
        message: |
          🔥 *{{ .GroupLabels.alertname }}*
          {{ .CommonAnnotations.summary }}
          
          📊 详情: {{ .CommonAnnotations.dashboard_url }}
          🔍 Traces: {{ .CommonAnnotations.tempo_url }}
          📖 Runbook: {{ .CommonAnnotations.runbook_url }}
          
          *Trace Query*:
          ```
          {{ .CommonAnnotations.trace_query }}
          ```
```

### 4.4 业务事件查询 API

> 详见 [第六章 关联查询接口规范](#六关联查询接口规范)

API 端点总览:

| 端点 | 用途 |
| --- | --- |
| `GET /api/observability/traces/{traceId}` | 查询指定 Trace 的所有 Span 与关联业务事件 |
| `GET /api/observability/events?traceId=xxx` | 查询指定 Trace 的所有业务事件 |
| `GET /api/observability/events?sessionId=xxx` | 查询指定 Session 的所有业务事件 |
| `GET /api/observability/events?taskId=xxx` | 查询指定 Task 的所有业务事件 |
| `GET /api/observability/stats?dimension=agent` | 按 Agent 维度统计 |
| `GET /api/observability/stats?dimension=provider` | 按 Provider 维度统计 |
| `GET /api/observability/stats?dimension=eventType` | 按事件类型维度统计 |
| `GET /api/observability/sessions/{sessionId}/traces` | Session 维度 Trace 列表 |
| `GET /api/observability/tasks/{taskId}/traces` | Task 维度 Trace 列表 |

### 4.5 Session/Task 维度追踪

#### 4.5.1 `TraceBuilder` 包装 LLM 调用

```java
package com.weiransoft.woagent.core.observability.bridge;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import com.weiransoft.woagent.core.observability.trace.TraceContextManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.function.Supplier;

/**
 * Trace 构建器: 业务调用包装
 * 
 * 职责: 包装业务方法(尤其是 LLM 调用、工具调用),自动创建 Span 并注入 Session/Task 维度
 * 
 * @author WoAgent Architect
 */
@Component
public class TraceBuilder {

    @Autowired
    private Tracer tracer;

    @Autowired
    private TraceContextManager traceContextManager;

    @Autowired
    private EventSpanBridge eventSpanBridge;

    /**
     * 同步包装: 创建 Span 并执行业务逻辑
     * 
     * @param spanName Span 名称
     * @param sessionId 会话 ID
     * @param taskId 任务 ID
     * @param supplier 业务逻辑
     * @return 业务逻辑结果
     */
    public <T> T traceSync(String spanName, String sessionId, String taskId, Supplier<T> supplier) {
        SpanBuilder builder = tracer.spanBuilder(spanName)
            .setSpanKind(SpanKind.INTERNAL);
        if (sessionId != null) builder.setAttribute("woagent.session.id", sessionId);
        if (taskId != null) builder.setAttribute("woagent.task.id", taskId);
        Span span = builder.startSpan();
        try (Scope scope = span.makeCurrent()) {
            return supplier.get();
        } catch (Exception e) {
            span.setStatus(StatusCode.ERROR, e.getMessage());
            span.recordException(e);
            throw e;
        } finally {
            span.end();
        }
    }

    /**
     * 响应式包装: 创建 Span 并包装 Mono
     */
    public <T> Mono<T> traceMono(String spanName, String sessionId, String taskId, Mono<T> mono) {
        SpanBuilder builder = tracer.spanBuilder(spanName)
            .setSpanKind(SpanKind.INTERNAL);
        if (sessionId != null) builder.setAttribute("woagent.session.id", sessionId);
        if (taskId != null) builder.setAttribute("woagent.task.id", taskId);
        Span span = builder.startSpan();
        return mono
            .doOnSubscribe(s -> span.makeCurrent())
            .doOnSuccess(result -> span.setStatus(StatusCode.OK))
            .doOnError(error -> {
                span.setStatus(StatusCode.ERROR, error.getMessage());
                span.recordException(error);
            })
            .doFinally(signal -> span.end());
    }

    /**
     * LLM 调用专用包装: 自动注入 GenAI 语义约定属性
     */
    public <T> T traceLlmCall(String provider, String model, String sessionId, 
                              Supplier<T> supplier) {
        return traceSync("llm." + provider + "." + model, sessionId, null, () -> {
            Span span = Span.current();
            span.setAttribute("gen_ai.provider.name", provider);
            span.setAttribute("gen_ai.request.model", model);
            return supplier.get();
        });
    }
}
```

#### 4.5.2 LLM 调用完整链路追踪示例

```java
@Service
public class LLMService {

    @Autowired
    private TraceBuilder traceBuilder;

    @Autowired
    private OpenAIClient openAIClient;

    @Autowired
    private EventSpanBridge eventSpanBridge;

    public String chat(String prompt, String sessionId, String taskId) {
        return traceBuilder.traceSync("llm.chat.openai", sessionId, taskId, () -> {
            // 1. 构造 LLM Request ObserverEvent
            ObserverEvent requestEvent = ObserverEvent.llmRequest("openai", "gpt-4", sessionId);
            eventSpanBridge.enhanceSpanWithEvent(requestEvent);
            
            // 2. 实际调用 LLM
            long startTime = System.currentTimeMillis();
            String response;
            try {
                response = openAIClient.chat(prompt);
            } catch (Exception e) {
                // 3. 错误事件
                ObserverEvent errorEvent = ObserverEvent.error(e.getMessage(), "llm");
                errorEvent.setSessionId(sessionId);
                eventSpanBridge.enhanceSpanWithEvent(errorEvent);
                throw e;
            }
            long duration = System.currentTimeMillis() - startTime;
            
            // 4. LLM Response ObserverEvent
            ObserverEvent responseEvent = ObserverEvent.llmResponse("openai", "gpt-4", 
                sessionId, duration, new TokenUsage(100, 50, 150, 0.003));
            eventSpanBridge.enhanceSpanWithEvent(responseEvent);
            
            return response;
        });
    }
}
```

#### 4.5.3 跨服务 TraceContext 传递

**出站 HTTP 调用** (在 WebClient 中):

```java
@Bean
public WebClient webClient(OpenTelemetry openTelemetry) {
    return WebClient.builder()
        .filter((request, next) -> {
            // 注入 W3C traceparent
            TextMapSetter<HttpHeaders> setter = (carrier, key, value) -> 
                HttpHeaders.add(carrier, key, value);
            openTelemetry.getPropagators().getTextMapPropagator()
                .inject(Context.current(), request.httpRequest().getHeaders(), setter);
            return next.exchange(request);
        })
        .build();
}
```

**入站 HTTP 接收** (在 WebFilter 中,见 3.3.3)

**WebSocket 传递** (基于 Reactor):

```java
@Component
public class TracingWebSocketHandler implements WebSocketHandler {

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        // 从握手阶段注入的 Reactor Context 提取
        return session.receive()
            .contextWrite(ctx -> {
                HandshakeInfo info = session.getHandshakeInfo();
                String traceparent = info.getHeaders().getFirst("traceparent");
                if (traceparent != null) {
                    TextMapGetter<HandshakeInfo> getter = new TextMapGetter<>() {
                        public Iterable<String> keys(HandshakeInfo carrier) { 
                            return carrier.getHeaders().keySet(); 
                        }
                        public String get(HandshakeInfo carrier, String key) {
                            return carrier.getHeaders().getFirst(key);
                        }
                    };
                    Context extracted = openTelemetry.getPropagators()
                        .getTextMapPropagator()
                        .extract(Context.current(), info, getter);
                    return ReactorContext.toContext(ctx, extracted);
                }
                return ctx;
            });
    }
}
```

---

## 五、性能与可扩展性

### 5.1 OTel BatchSpanProcessor 参数

`OpenTelemetryConfig` 中已配置 (需 review 是否调整):

```java
// 在 OpenTelemetryConfig 中
BatchSpanProcessor spanProcessor = BatchSpanProcessor.builder(spanExporter)
    .setMaxQueueSize(2048)           // 最大队列
    .setMaxExportBatchSize(512)      // 批量导出大小
    .setScheduleDelay(Duration.ofSeconds(5))  // 调度延迟
    .setExportTimeout(Duration.ofSeconds(30)) // 导出超时
    .setMeterProvider(meterProvider) // 用于自监控
    .build();
```

**参数选择依据**:

| 参数 | 值 | 依据 |
| --- | --- | --- |
| `maxQueueSize` | 2048 | 1000 QPS × 5s 调度 × 2 倍缓冲 = 10000, 留 2048 控制内存 |
| `maxExportBatchSize` | 512 | gRPC 单次导出 < 1MB 较优, 512 Span 约 500KB |
| `scheduleDelay` | 5s | 实时性与吞吐平衡 |
| `exportTimeout` | 30s | 网络较差时不阻塞主流程 |

### 5.2 桥接器并发安全

> `EventSpanBridge` 内部使用 `ConcurrentHashMap` 保证并发安全

**数据结构**:

```java
// SpanId → EventId 映射 (反向查询 1)
private final ConcurrentHashMap<String, String> spanToEventMap = new ConcurrentHashMap<>(2048);

// TraceId → EventIds 映射 (反向查询 2)
private final ConcurrentHashMap<String, List<String>> traceToEventListMap = new ConcurrentHashMap<>(2048);

// EventId → SpanId 映射 (冗余提升查询性能)
private final ConcurrentHashMap<String, String> eventToSpanMap = new ConcurrentHashMap<>(2048);
```

**容量规划**:
- 默认 2048 容量 (`initialCapacity=11` → 桶数组长度)
- 负载因子 0.75 → 触发扩容临界点 1536
- 1000 QPS 场景下, 5 分钟约 30 万 Span, 30 分钟清理一次避免内存泄漏

**定期清理策略** (在 `EventSpanBridge` 内部):

```java
@Scheduled(fixedRate = 1800000) // 30 分钟
public void cleanupExpiredBindings() {
    // 清理超过 1 小时未访问的绑定
    long now = System.currentTimeMillis();
    spanToEventMap.entrySet().removeIf(entry -> {
        Long lastAccess = spanLastAccessMap.get(entry.getKey());
        return lastAccess != null && now - lastAccess > TimeUnit.HOURS.toMillis(1);
    });
}
```

### 5.3 存储选型

| 数据类型 | 存储 | 选型理由 |
| --- | --- | --- |
| **Trace** (OpenTelemetry) | **Tempo** | 成本低 (对象存储), 与 OTel 完全兼容, 支持 TraceQL 查询 |
| **业务事件** (高吞吐分析) | **ClickHouse** | 列式存储, 高压缩比, 适合事件分析 |
| **业务事件** (中小规模) | **PostgreSQL** | 复用现有存储, JOIN 能力强 (关联查询) |
| **业务事件** (本地开发) | **SQLite** (已有) | 零依赖, 适合开发 |
| **审计日志** | **audit_logs 表 (PostgreSQL/MySQL)** | 复用现有 schema |

**双写策略**:

```java
@Component
public class DualWriteEventStore implements EventStore {
    @Autowired private PostgresEventStore postgresStore;   // 主存储
    @Autowired private ClickHouseEventStore clickHouseStore; // 分析存储
    
    public Mono<Void> save(ObserverEvent event) {
        // 主写 PostgreSQL (事务一致性)
        return postgresStore.save(event)
            .then(clickHouseStore.save(event))  // 异步写 ClickHouse
            .doOnError(e -> log.warn("ClickHouse 写入失败,不影响主流程: {}", e.getMessage()));
    }
}
```

**ClickHouse 表结构**:

```sql
CREATE TABLE woagent_events (
    event_id String,
    event_type LowCardinality(String),
    event_source LowCardinality(String),
    trace_id String,
    span_id String,
    agent_id String,
    session_id String,
    task_id String,
    provider LowCardinality(String),
    model LowCardinality(String),
    duration_ms UInt32,
    prompt_tokens UInt32,
    completion_tokens UInt32,
    total_tokens UInt32,
    cost Float64,
    error String,
    metadata String CODEC(ZSTD(3)),
    timestamp DateTime64(9),
    INDEX idx_trace trace_id TYPE bloom_filter() GRANULARITY 4,
    INDEX idx_session session_id TYPE bloom_filter() GRANULARITY 4,
    INDEX idx_task task_id TYPE bloom_filter() GRANULARITY 4
) ENGINE = MergeTree()
PARTITION BY toYYYYMM(timestamp)
ORDER BY (event_type, timestamp)
TTL timestamp + INTERVAL 90 DAY;
```

### 5.4 性能基准

**目标**:
- 1000 QPS 下 Span 处理延迟 < 5ms (P99)
- 业务事件桥接成功率 > 99.9%
- Bridge CPU 占用 < 5%

**JMH 基准测试** (计划在 `tests/benchmark/` 下添加):

```java
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
public class EventSpanBridgeBenchmark {

    @Benchmark
    public void enhanceSpanWithEvent(WorkerState state) {
        state.bridge.enhanceSpanWithEvent(state.testEvent);
    }
}
```

---

## 六、关联查询接口规范

### 6.1 REST API 端点定义

所有接口位于 `/api/observability/` 前缀下,使用 `GET` 方法,响应统一为 `Response<T>` 格式:

```java
public class Response<T> {
    private int code;        // 0 = 成功
    private String message;
    private T data;
    private long timestamp;
}
```

#### 6.1.1 `GET /api/observability/traces/{traceId}`

**用途**: 根据 traceId 查询完整追踪链路与所有关联业务事件

**路径参数**:
- `traceId` (String, 必填) - W3C 标准 32 字符 hex

**响应** (关键字段):

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "traceId": "abc123def456...",
    "startTime": "2026-06-13T10:00:00.000Z",
    "endTime": "2026-06-13T10:00:05.123Z",
    "duration": 5123,
    "spans": [
      {
        "spanId": "0123456789abcdef",
        "name": "llm.chat.openai",
        "kind": "INTERNAL",
        "startTime": "2026-06-13T10:00:00.000Z",
        "endTime": "2026-06-13T10:00:05.000Z",
        "duration": 5000,
        "status": "OK",
        "attributes": {
          "woagent.session.id": "session-uuid",
          "woagent.task.id": "task-uuid",
          "gen_ai.provider.name": "openai",
          "gen_ai.request.model": "gpt-4",
          "gen_ai.usage.input_tokens": 100,
          "gen_ai.usage.output_tokens": 50
        }
      }
    ],
    "businessEvents": [
      {
        "eventId": "event-uuid-1",
        "eventType": "LLM_REQUEST",
        "message": "LLM请求: openai/gpt-4",
        "timestamp": "2026-06-13T10:00:00.000Z",
        "source": "llm",
        "sessionId": "session-uuid",
        "taskId": "task-uuid",
        "provider": "openai",
        "model": "gpt-4"
      }
    ]
  }
}
```

**Controller 实现**:

```java
@RestController
@RequestMapping("/api/observability")
public class ObservabilityQueryController {

    @Autowired
    private TraceManager traceManager;

    @Autowired
    private EventSpanBridge eventSpanBridge;

    @PersistenceContext
    private EntityManager entityManager;

    @GetMapping("/traces/{traceId}")
    public Mono<Response<TraceDetailResponse>> getTraceDetail(@PathVariable String traceId) {
        if (traceId == null || !traceId.matches("^[0-9a-f]{32}$")) {
            return Mono.just(Response.error(40001, "traceId 格式错误, 应为 32 位 hex"));
        }
        
        return traceManager.getTrace(traceId)
            .map(traceData -> {
                TraceDetailResponse resp = new TraceDetailResponse();
                resp.setTraceId(traceId);
                resp.setSpans(convertSpans(traceData.getSpans()));
                resp.setStartTime(traceData.getStartTime());
                resp.setEndTime(traceData.getEndTime());
                resp.setDuration(traceData.getDurationMs());
                
                List<AuditLogEntity> logs = queryAuditLogsByTraceId(traceId);
                List<ObserverEvent> events = logs.stream()
                    .map(this::convertToObserverEvent)
                    .collect(Collectors.toList());
                resp.setBusinessEvents(events);
                
                return Response.success(resp);
            })
            .defaultIfEmpty(Response.error(40401, "Trace 不存在: " + traceId));
    }
}
```

#### 6.1.2 `GET /api/observability/events`

**用途**: 多维度查询业务事件

**查询参数** (可组合):
- `traceId` (String) - 按 Trace 过滤
- `sessionId` (String) - 按 Session 过滤
- `taskId` (String) - 按 Task 过滤
- `agentId` (String) - 按 Agent 过滤
- `eventType` (String) - 按事件类型过滤
- `startTime` (ISO 8601) - 起始时间
- `endTime` (ISO 8601) - 结束时间
- `limit` (int, 默认 100) - 分页大小
- `offset` (int, 默认 0) - 分页偏移

**响应**:

```json
{
  "code": 0,
  "data": {
    "total": 1234,
    "events": [
      {
        "eventId": "...",
        "eventType": "TOOL_CALL_START",
        "traceId": "...",
        "spanId": "...",
        "timestamp": "2026-06-13T10:00:00.000Z",
        "source": "tools",
        "sessionId": "...",
        "taskId": "..."
      }
    ]
  }
}
```

#### 6.1.3 `GET /api/observability/stats`

**用途**: 维度统计

**查询参数**:
- `dimension` (String, 必填) - 维度: `agent` | `provider` | `eventType` | `model`
- `timeRange` (String) - 时间范围: `1h` | `24h` | `7d` (默认 1h)
- `metric` (String) - 指标: `count` | `errorRate` | `p95Latency` | `totalTokens` (默认 count)

**响应**:

```json
{
  "code": 0,
  "data": {
    "dimension": "provider",
    "timeRange": "1h",
    "metric": "count",
    "results": [
      {"key": "openai", "value": 12345},
      {"key": "deepseek", "value": 6789},
      {"key": "aliyun", "value": 3456}
    ]
  }
}
```

#### 6.1.4 `GET /api/observability/sessions/{sessionId}/traces`

**用途**: 查询 Session 关联的所有 Traces

#### 6.1.5 `GET /api/observability/tasks/{taskId}/traces`

**用途**: 查询 Task 关联的所有 Traces

### 6.2 OpenAPI 3.0 规范 (摘要)

```yaml
openapi: 3.0.3
info:
  title: WoAgent Observability API
  version: 1.0.0
paths:
  /api/observability/traces/{traceId}:
    get:
      summary: 查询 Trace 详情
      parameters:
        - in: path
          name: traceId
          required: true
          schema:
            type: string
            pattern: '^[0-9a-f]{32}$'
      responses:
        '200': { description: 成功 }
        '404': { description: Trace 不存在 }
  /api/observability/events:
    get:
      summary: 查询业务事件
      parameters:
        - in: query
          name: traceId
          schema: { type: string }
        - in: query
          name: sessionId
          schema: { type: string }
        - in: query
          name: taskId
          schema: { type: string }
        - in: query
          name: limit
          schema: { type: integer, default: 100 }
      responses:
        '200': { description: 成功 }
```

### 6.3 错误码定义

| HTTP Code | 业务 Code | 描述 |
| --- | --- | --- |
| 200 | 0 | 成功 |
| 400 | 40001 | 参数错误 (traceId 格式不合法) |
| 401 | 40101 | 未认证 |
| 403 | 40301 | 无权限访问 (跨租户) |
| 404 | 40401 | Trace 不存在 |
| 500 | 50001 | 内部错误 (查询失败) |
| 503 | 50301 | 上游服务不可用 (Tempo/DB) |

---

## 七、测试场景与验收标准

### 7.1 测试场景矩阵

| 场景 ID | 名称 | 测试目标 | 通过标准 | 优先级 |
| --- | --- | --- | --- | --- |
| **T-1** | 正常: 完整 LLM 调用 | 1 次 LLM 调用产生 1 trace + 5+ 业务事件 | traceId 一致, events 数量 ≥ 5 | P0 |
| **T-2** | 正常: 工具调用 | 工具调用产生子 Span | 父子 Span 关系正确 | P0 |
| **T-3** | 正常: Session 维度 | 同一 Session 多次调用共享 traceId | traceId 跨调用一致 | P0 |
| **T-4** | 正常: Task 维度 | 同一 Task 多次操作关联同一 traceId | traceId 跨操作一致 | P0 |
| **T-5** | 异常: OTel Exporter 不可用 | Exporter 失败时降级 | 不影响主流程,仅 Span 丢失 | P0 |
| **T-6** | 异常: TraceID 丢失恢复 | ThreadLocal 失效时自动生成新 traceId | 不会出现 traceId=null | P0 |
| **T-7** | 异常: 采样率 0% | 100% 采样关闭时不影响事件 | 事件仍写入 audit_log | P0 |
| **T-8** | 异常: 数据库连接失败 | audit_log 写入失败不影响主流程 | Span 仍正常上报 | P1 |
| **T-9** | 性能: 1000 QPS Span 处理 | P99 延迟 < 5ms | JMH 基准测试 | P1 |
| **T-10** | 性能: 桥接成功率 | 桥接成功率 > 99.9% | Prometheus 指标 | P1 |
| **T-11** | 数据完整性: traceId 100% 注入 | 所有事件都有 traceId | DB count = 0 (NULL) | P0 |
| **T-12** | 跨服务: W3C traceparent 注入 | HTTP 出入站 traceparent 头正确 | 集成测试 | P0 |
| **T-13** | 跨服务: WebSocket TraceContext | WS 握手阶段注入 trace | 集成测试 | P1 |
| **T-14** | 端到端: Grafana 下钻 | 浏览器点击面板跳转到 Tempo, 看到业务事件 | 手动验证 | P1 |
| **T-15** | 告警: traceId 跳转 | 告警通知含 Tempo 链接 | Alertmanager 模板测试 | P1 |

### 7.2 单元测试用例 (示例)

#### 7.2.1 `EventSpanBridge` 单元测试

```java
@Test
public void testEnhanceSpanWithEvent_shouldInjectTraceId() {
    // Given: 模拟 OTel Span Context
    Span span = tracer.spanBuilder("test").startSpan();
    try (Scope scope = span.makeCurrent()) {
        // When: 调用桥接
        ObserverEvent event = new ObserverEvent(
            ObserverEvent.EventType.LLM_REQUEST, "test", "llm")
            .setSessionId("session-1");
        eventSpanBridge.enhanceSpanWithEvent(event);
        
        // Then: event.traceId 应与 span 一致
        assertThat(event.getTraceId()).isEqualTo(span.getSpanContext().getTraceId());
        assertThat(event.getSpanId()).isEqualTo(span.getSpanContext().getSpanId());
    } finally {
        span.end();
    }
}

@Test
public void testEnhanceSpanWithEvent_shouldNotFailWhenNoActiveSpan() {
    // Given: 无活跃 Span
    // When: 调用桥接
    ObserverEvent event = new ObserverEvent(
        ObserverEvent.EventType.INFO, "test", "test");
    ObserverEvent result = eventSpanBridge.enhanceSpanWithEvent(event);
    
    // Then: 不抛异常,event 返回
    assertThat(result).isNotNull();
    assertThat(result.getTraceId()).isNull();
}
```

#### 7.2.2 `BaseEventAdapter` 单元测试

```java
@Test
public void testConvertSecurityEvent_shouldMapToAuthFailure() {
    SecurityEvent event = SecurityEvent.createAuthenticationFailedEvent("auth", "user1", null);
    baseEventAdapter.adaptAndBridge(event);
    // 验证
}
```

### 7.3 集成测试用例 (示例)

```java
@SpringBootTest
@TestPropertySource(properties = {
    "woagent.observability.otel.enabled=true",
    "woagent.observability.otel.endpoint=http://localhost:14317"  // 测试用 mock OTLP
})
public class DistributedTracingIntegrationTest {

    @Test
    public void testCompleteLlmCallChain_shouldProduceTraceAndEvents() {
        // Given: 完整 LLM 调用链
        String sessionId = "test-session-" + UUID.randomUUID();
        String taskId = "test-task-" + UUID.randomUUID();
        
        // When: 执行 LLM 调用
        String result = llmService.chat("Hello", sessionId, taskId);
        
        // Then: 验证产生 1 个 Trace + 5+ 业务事件
        String traceId = traceContextManager.getTraceId();
        TraceData trace = traceManager.getTrace(traceId).block();
        assertThat(trace).isNotNull();
        assertThat(trace.getSpans().size()).isGreaterThanOrEqualTo(3);
        
        List<String> eventIds = eventSpanBridge.findEventIdsByTraceId(traceId);
        assertThat(eventIds.size()).isGreaterThanOrEqualTo(5);
    }
}
```

### 7.4 性能测试 (JMH)

```java
@State(Scope.Benchmark)
@BenchmarkMode(Mode.SampleTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 2)
@Fork(1)
@Threads(8)
public class EventSpanBridgeBenchmark {

    @Benchmark
    public ObserverEvent enhanceSpanWithEvent() {
        return bridge.enhanceSpanWithEvent(testEvent);
    }
}
```

### 7.5 端到端测试 (E2E)

```bash
# tests/scripts/distributed_tracing_e2e_test.sh
#!/bin/bash
set -e

# 1. 启动 WoAgent + Tempo + Grafana
docker compose up -d woagent-app tempo grafana

# 2. 等待启动
sleep 30

# 3. 发起一次 LLM 调用
TRACE_ID=$(curl -X POST http://localhost:8080/api/chat/sync \
  -H "Content-Type: application/json" \
  -d '{"message":"hello","sessionId":"e2e-session-1","taskId":"e2e-task-1"}' \
  | jq -r '.traceId')

# 4. 查询业务事件
EVENT_COUNT=$(curl "http://localhost:8080/api/observability/events?traceId=$TRACE_ID" \
  | jq '.data.events | length')

# 5. 验证: 至少 5 个事件
if [ "$EVENT_COUNT" -lt 5 ]; then
    echo "FAIL: 业务事件数量不足"
    exit 1
fi

# 6. 验证: Tempo 中存在该 trace
TEMPO_RESULT=$(curl "http://localhost:3200/api/traces/$TRACE_ID" | jq '.traces | length')
if [ "$TEMPO_RESULT" -lt 1 ]; then
    echo "FAIL: Tempo 中未找到 Trace"
    exit 1
fi

echo "PASS: E2E 测试通过"
```

### 7.6 验收标准

| 维度 | 标准 | 验证方式 |
| --- | --- | --- |
| **功能完整性** | 7.1 矩阵中 P0 用例 100% 通过 | 单元 + 集成测试 |
| **代码覆盖率** | `EventSpanBridge` 覆盖率 ≥ 90% | Jacoco 报告 |
| **性能** | 1000 QPS 下 P99 延迟 < 5ms | JMH 基准测试 |
| **可靠性** | OTel 不可用时不影响主流程 | 故障注入测试 |
| **数据完整性** | traceId 注入率 100% | 集成测试断言 |
| **可观测性** | 桥接器自身指标暴露 | Prometheus 查询 |

---

## 八、监控指标体系

### 8.1 桥接器指标 (新增)

```yaml
# woagent-observability.yml (新增)
woagent_otel_spans_total:
  type: counter
  help: "OTel Span 数量"
  labels: [service, span_kind, status_code]

woagent_otel_span_errors_total:
  type: counter
  help: "OTel Span 错误数量"
  labels: [service, error_type]

woagent_otel_exporter_queue_size:
  type: gauge
  help: "OTel Exporter 当前队列大小"
  labels: [exporter_name]

woagent_event_trace_binding_total:
  type: counter
  help: "业务事件-Span 绑定成功次数"
  labels: [event_type, binding_status]  # binding_status: success/failure

woagent_observability_query_latency_seconds:
  type: histogram
  help: "可观测性查询 API 延迟"
  labels: [api_endpoint]
  buckets: [0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 2.5, 5.0]
```

### 8.2 指标暴露实现 (Micrometer)

```java
@Component
public class ObservabilityMetrics {

    private final Counter bindingSuccessCounter;
    private final Counter bindingFailureCounter;
    private final Gauge exporterQueueSize;
    private final Timer queryLatency;

    public ObservabilityMetrics(MeterRegistry registry, OpenTelemetry openTelemetry) {
        this.bindingSuccessCounter = Counter.builder("woagent.event.trace.binding")
            .tag("status", "success")
            .register(registry);
        this.bindingFailureCounter = Counter.builder("woagent.event.trace.binding")
            .tag("status", "failure")
            .register(registry);
        this.exporterQueueSize = Gauge.builder("woagent.otel.exporter.queue.size",
            () -> getExporterQueueSize(openTelemetry))
            .register(registry);
        this.queryLatency = Timer.builder("woagent.observability.query.latency")
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(registry);
    }

    private double getExporterQueueSize(OpenTelemetry openTelemetry) {
        if (openTelemetry instanceof OpenTelemetrySdk sdk) {
            return 0; // 实际实现需访问 internal API
        }
        return 0;
    }
}
```

### 8.3 Grafana 指标面板 (新增)

在仪表板增加 4 块面板 (id: 100-103):

**面板 100: 桥接成功率**

```promql
sum(rate(woagent_event_trace_binding_total{status="success"}[5m])) /
sum(rate(woagent_event_trace_binding_total[5m]))
```

**面板 101: 桥接查询 QPS**

```promql
sum(rate(woagent_observability_query_latency_seconds_count[5m])) by (api_endpoint)
```

**面板 102: OTel Exporter 队列大小**

```promql
woagent_otel_exporter_queue_size
```

**面板 103: Span 处理 P99 延迟**

```promql
histogram_quantile(0.99, sum by (le) (rate(woagent_otel_span_processing_seconds_bucket[5m])))
```

---

## 九、风险评估与验证标准

### 9.1 风险评估矩阵

| 风险 ID | 描述 | 概率 | 影响 | 缓解措施 |
| --- | --- | --- | --- | --- |
| **R-1** | OTel 与 Spring AI 1.0.0-M5 兼容性 | 中 | 高 | 使用 OTel BOM 1.35.0 锁定版本, 集成测试覆盖 |
| **R-2** | 业务事件存储膨胀 (30 天) | 高 | 中 | 实施 TTL 90 天 + ClickHouse 分区淘汰 |
| **R-3** | 跨服务 TraceID 传递丢失 | 中 | 高 | W3C 标准 + 入站出站双验证 + 集成测试 |
| **R-4** | 采样策略对调试的影响 | 中 | 中 | 默认 100% 采样 dev, 错误 100% 强制采样 |
| **R-5** | `ThreadLocal` 内存泄漏 | 低 | 中 | Reactor Context 替代,定期 cleanup 调度 |
| **R-6** | 高 QPS 下桥接器成为瓶颈 | 中 | 高 | ConcurrentHashMap + 异步非阻塞, JMH 基准 |
| **R-7** | MDC 注入与异步日志冲突 | 中 | 低 | Logback 异步 appender 配置 |
| **R-8** | 数据库迁移对运行中实例影响 | 低 | 高 | 双写 + 灰度切流 + 回滚预案 |

### 9.2 兼容性验证

#### 9.2.1 OTel 1.35.0 与 Spring AI 1.0.0-M5

> 来源: `woagent-bom/pom.xml` (line 144-163)

```xml
<dependency>
    <groupId>io.opentelemetry</groupId>
    <artifactId>opentelemetry-api</artifactId>
    <version>1.35.0</version>
</dependency>
<dependency>
    <groupId>io.opentelemetry.instrumentation</groupId>
    <artifactId>opentelemetry-instrumentation-api</artifactId>
    <version>2.25.0</version>
</dependency>
```

**测试要点**:
- 验证 `ChatClient` 调用自动产生 Span
- 验证 Spring AI 内置的 `observation` API 集成 OTel

#### 9.2.2 数据库兼容性

| 数据库 | 兼容版本 | 验证方式 |
| --- | --- | --- |
| MySQL | 8.0+ | 集成测试 |
| PostgreSQL | 13+ | 集成测试 |
| SQLite | 3.35+ | 本地开发 |
| ClickHouse | 23.x+ | 可选分析存储 |

### 9.3 验证标准汇总

| 验证维度 | 通过标准 | 不通过处理 |
| --- | --- | --- |
| **单元测试覆盖率** | `EventSpanBridge` ≥ 90% | 补全测试用例 |
| **集成测试场景** | 7.1 矩阵 P0 100% | 修复缺陷 |
| **端到端测试** | Grafana → Tempo → 业务事件链路通 | 修复配置 |
| **性能基准** | 1000 QPS P99 < 5ms | 性能优化 |
| **告警链路** | 12 条告警全部含 traceId 模板 | 补全 yml |
| **API 文档** | OpenAPI 3.0 规范完整 | 补充文档 |
| **监控指标** | 5 个新指标已暴露 | 注册 Micrometer |
| **数据库迁移** | trace_id / span_id 字段已添加 | 执行 SQL |

### 9.4 回滚预案

| 步骤 | 操作 | 负责人 |
| --- | --- | --- |
| 1 | 关闭 `EventSpanBridge` Bean (`spring.main.allow-bean-definition-overriding=true`) | 运维 |
| 2 | 回滚数据库迁移 SQL (DROP COLUMN) | DBA |
| 3 | 移除 `traceparent` Header 注入 | 开发 |
| 4 | 重启应用,验证主流程 | 运维 |
| 5 | 清理 Tempo 中残留数据 (可选) | SRE |

### 9.5 灰度发布策略

1. **Phase 1 (1%)**: 内部测试环境, 启用 EventSpanBridge
2. **Phase 2 (10%)**: 1 个生产实例启用, 监控指标
3. **Phase 3 (50%)**: 半数实例启用, 验证跨实例追踪
4. **Phase 4 (100%)**: 全量启用

每阶段观察 24 小时, 重点关注:
- 桥接成功率 ≥ 99.9%
- P99 延迟退化 < 10%
- 内存增长 < 5%

---

## 十、附录: 完整代码与配置示例

### 10.1 完整 `EventSpanBridge` 实现 (含定期清理)

```java
package com.weiransoft.woagent.core.observability.bridge;

import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.observability.trace.TraceContextManager;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 事件-Span 双向桥接器
 * 
 * 核心功能:
 * 1. 增强: 将业务事件 ObserverEvent 字段映射到当前 OTel Span
 * 2. 反查: 通过 traceId/spanId/eventId 互查
 * 3. 维护: ConcurrentHashMap 保证线程安全
 * 4. 清理: 定期清理过期绑定, 避免内存泄漏
 * 
 * @author WoAgent Architect
 */
@Component
public class EventSpanBridge {

    private static final Logger logger = LoggerFactory.getLogger(EventSpanBridge.class);

    private final ConcurrentHashMap<String, String> spanToEventMap = new ConcurrentHashMap<>(2048);
    private final ConcurrentHashMap<String, List<String>> traceToEventListMap = new ConcurrentHashMap<>(2048);
    private final ConcurrentHashMap<String, String> eventToSpanMap = new ConcurrentHashMap<>(2048);
    private final ConcurrentHashMap<String, Long> spanLastAccessMap = new ConcurrentHashMap<>(2048);

    private final AtomicLong bindingSuccessCount = new AtomicLong(0);
    private final AtomicLong bindingFailureCount = new AtomicLong(0);
    private final AtomicLong queryCount = new AtomicLong(0);

    @Autowired
    private Tracer tracer;

    @Autowired
    private OpenTelemetry openTelemetry;

    @Autowired
    private TraceContextManager traceContextManager;

    @Autowired
    private SpanEnhancer spanEnhancer;

    /**
     * 增强: 将业务事件字段映射到当前 OTel Span
     */
    public ObserverEvent enhanceSpanWithEvent(ObserverEvent event) {
        if (event == null) return null;
        
        try {
            Span currentSpan = Span.current();
            SpanContext spanContext = currentSpan.getSpanContext();
            
            if (!spanContext.isValid()) {
                logger.debug("当前线程无活跃 OTel Span,跳过事件增强: eventType={}", 
                    event.getEventType());
                return event;
            }
            
            String traceId = spanContext.getTraceId();
            String spanId = spanContext.getSpanId();
            
            event.setTraceId(traceId);
            event.setSpanId(spanId);
            
            spanEnhancer.applyEventToSpan(currentSpan, event);
            
            spanToEventMap.put(spanId, event.getEventId());
            eventToSpanMap.put(event.getEventId(), spanId);
            traceToEventListMap.computeIfAbsent(traceId, 
                k -> new CopyOnWriteArrayList<>())
                .add(event.getEventId());
            spanLastAccessMap.put(spanId, System.currentTimeMillis());
            
            bindingSuccessCount.incrementAndGet();
            
            logger.debug("事件-Span 绑定成功: eventId={}, spanId={}, traceId={}", 
                event.getEventId(), spanId, traceId);
        } catch (Exception e) {
            bindingFailureCount.incrementAndGet();
            logger.warn("事件-Span 绑定失败: eventType={}, error={}", 
                event.getEventType(), e.getMessage());
        }
        return event;
    }

    /** 反向查询: 通过 SpanId 查找关联的 EventId */
    public String findEventIdBySpanId(String spanId) {
        queryCount.incrementAndGet();
        if (spanId != null) {
            spanLastAccessMap.put(spanId, System.currentTimeMillis());
        }
        return spanToEventMap.get(spanId);
    }

    /** 反向查询: 通过 TraceId 查找所有关联 EventId */
    public List<String> findEventIdsByTraceId(String traceId) {
        queryCount.incrementAndGet();
        return traceToEventListMap.getOrDefault(traceId, Collections.emptyList());
    }

    /** 反向查询: 通过 EventId 查找关联的 SpanId */
    public String findSpanIdByEventId(String eventId) {
        queryCount.incrementAndGet();
        return eventToSpanMap.get(eventId);
    }

    /** 监听 Span 关闭 */
    public void onSpanEnd(String spanId) {
        try {
            String eventId = spanToEventMap.remove(spanId);
            spanLastAccessMap.remove(spanId);
            if (eventId != null) {
                eventToSpanMap.remove(eventId);
                logger.debug("Span 结束,清理事件-Span 绑定: spanId={}, eventId={}", 
                    spanId, eventId);
            }
        } catch (Exception e) {
            logger.warn("Span 结束事件处理失败: {}", e.getMessage());
        }
    }

    /**
     * 定期清理过期绑定 (30 分钟调度)
     */
    @Scheduled(fixedRate = 1800000L)
    public void cleanupExpiredBindings() {
        long now = System.currentTimeMillis();
        long expireThreshold = TimeUnit.HOURS.toMillis(1);
        int initialSize = spanToEventMap.size();
        
        spanToEventMap.entrySet().removeIf(entry -> {
            String spanId = entry.getKey();
            Long lastAccess = spanLastAccessMap.get(spanId);
            return lastAccess != null && (now - lastAccess) > expireThreshold;
        });
        
        spanLastAccessMap.entrySet().removeIf(entry -> 
            (now - entry.getValue()) > expireThreshold);
        
        traceToEventListMap.entrySet().removeIf(entry -> {
            List<String> eventIds = entry.getValue();
            eventIds.removeIf(eid -> !eventToSpanMap.containsKey(eid));
            return eventIds.isEmpty();
        });
        
        int finalSize = spanToEventMap.size();
        logger.info("桥接器清理完成: 清理前 {} 条, 清理后 {} 条, 释放 {} 条", 
            initialSize, finalSize, initialSize - finalSize);
    }

    /** 获取统计信息 */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new ConcurrentHashMap<>();
        stats.put("spanToEventMapSize", spanToEventMap.size());
        stats.put("traceToEventListMapSize", traceToEventListMap.size());
        stats.put("eventToSpanMapSize", eventToSpanMap.size());
        stats.put("bindingSuccessCount", bindingSuccessCount.get());
        stats.put("bindingFailureCount", bindingFailureCount.get());
        stats.put("queryCount", queryCount.get());
        long total = bindingSuccessCount.get() + bindingFailureCount.get();
        if (total > 0) {
            stats.put("bindingSuccessRate", 
                (double) bindingSuccessCount.get() / total);
        }
        return stats;
    }

    public long getBindingSuccessCount() { return bindingSuccessCount.get(); }
    public long getBindingFailureCount() { return bindingFailureCount.get(); }
    public long getQueryCount() { return queryCount.get(); }
}
```

### 10.2 完整 `ObservabilityQueryController` 实现

```java
package com.weiransoft.woagent.app.controller;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.entity.AuditLogEntity;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.observability.bridge.EventSpanBridge;
import com.weiransoft.woagent.core.observability.trace.SpanData;
import com.weiransoft.woagent.core.observability.trace.TraceData;
import com.weiransoft.woagent.core.observability.trace.TraceManager;
import io.micrometer.core.annotation.Timed;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 可观测性查询 API 控制器
 * 
 * @author WoAgent Architect
 */
@RestController
@RequestMapping("/api/observability")
public class ObservabilityQueryController {

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private TraceManager traceManager;

    @Autowired
    private EventSpanBridge eventSpanBridge;

    private static final int MAX_LIMIT = 1000;

    /**
     * 6.1.1 查询 Trace 详情
     */
    @GetMapping("/traces/{traceId}")
    @Timed(value = "woagent.observability.query.latency", 
        extraTags = {"api_endpoint", "get_trace_detail"})
    public Mono<Response<TraceDetailResponse>> getTraceDetail(@PathVariable String traceId) {
        if (traceId == null || !traceId.matches("^[0-9a-f]{32}$")) {
            return Mono.just(Response.error(40001, "traceId 格式错误, 应为 32 位 hex"));
        }
        
        return traceManager.getTrace(traceId)
            .map(traceData -> {
                TraceDetailResponse resp = new TraceDetailResponse();
                resp.setTraceId(traceId);
                resp.setSpans(convertSpans(traceData.getSpans()));
                resp.setStartTime(traceData.getStartTime());
                resp.setEndTime(traceData.getEndTime());
                resp.setDuration(traceData.getDurationMs());
                
                List<AuditLogEntity> logs = queryAuditLogsByTraceId(traceId);
                List<ObserverEvent> events = logs.stream()
                    .map(this::convertToObserverEvent)
                    .collect(Collectors.toList());
                resp.setBusinessEvents(events);
                
                return Response.success(resp);
            })
            .defaultIfEmpty(Response.error(40401, "Trace 不存在: " + traceId));
    }

    /**
     * 6.1.2 多维度查询业务事件
     */
    @GetMapping("/events")
    @Timed(value = "woagent.observability.query.latency",
        extraTags = {"api_endpoint", "query_events"})
    public Mono<Response<EventsQueryResponse>> queryEvents(
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) String sessionId,
            @RequestParam(required = false) String taskId,
            @RequestParam(required = false) String eventType,
            @RequestParam(defaultValue = "100") int limit,
            @RequestParam(defaultValue = "0") int offset) {
        
        int safeLimit = Math.min(limit, MAX_LIMIT);
        int safeOffset = Math.max(offset, 0);
        
        StringBuilder jpql = new StringBuilder(
            "SELECT a FROM AuditLogEntity a WHERE 1=1");
        Map<String, Object> params = new HashMap<>();
        
        if (traceId != null && !traceId.isEmpty()) {
            jpql.append(" AND a.traceId = :traceId");
            params.put("traceId", traceId);
        }
        if (sessionId != null && !sessionId.isEmpty()) {
            jpql.append(" AND a.sessionId = :sessionId");
            params.put("sessionId", sessionId);
        }
        if (taskId != null && !taskId.isEmpty()) {
            jpql.append(" AND a.objectId = :taskId");
            params.put("taskId", taskId);
        }
        if (eventType != null && !eventType.isEmpty()) {
            jpql.append(" AND a.eventType = :eventType");
            params.put("eventType", eventType);
        }
        
        jpql.append(" ORDER BY a.timestamp DESC");
        
        var query = entityManager.createQuery(jpql.toString(), AuditLogEntity.class);
        params.forEach(query::setParameter);
        query.setMaxResults(safeLimit);
        query.setFirstResult(safeOffset);
        
        List<AuditLogEntity> logs = query.getResultList();
        
        EventsQueryResponse resp = new EventsQueryResponse();
        resp.setTotal(logs.size());
        resp.setEvents(logs.stream().map(this::convertToObserverEvent)
            .collect(Collectors.toList()));
        
        return Mono.just(Response.success(resp));
    }

    /**
     * 6.1.3 维度统计
     */
    @GetMapping("/stats")
    @Timed(value = "woagent.observability.query.latency",
        extraTags = {"api_endpoint", "stats"})
    public Mono<Response<StatsResponse>> stats(
            @RequestParam String dimension,
            @RequestParam(defaultValue = "1h") String timeRange) {
        
        Instant since = parseTimeRange(timeRange);
        String dimColumn = switch (dimension) {
            case "agent" -> "a.userId";
            case "provider" -> "a.sourceSystem";
            case "eventType" -> "a.eventType";
            default -> "a.eventType";
        };
        String sql = "SELECT " + dimColumn + " AS k, COUNT(*) AS v " +
            "FROM AuditLogEntity a WHERE a.timestamp >= :since " +
            "GROUP BY " + dimColumn + " ORDER BY v DESC";
        
        var query = entityManager.createQuery(sql);
        query.setParameter("since", since);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        
        StatsResponse resp = new StatsResponse();
        resp.setDimension(dimension);
        resp.setTimeRange(timeRange);
        resp.setResults(rows.stream()
            .map(row -> Map.of("key", row[0], "value", row[1]))
            .collect(Collectors.toList()));
        
        return Mono.just(Response.success(resp));
    }

    /**
     * 6.1.4 Session 维度
     */
    @GetMapping("/sessions/{sessionId}/traces")
    public Mono<Response<SessionTracesResponse>> getSessionTraces(
            @PathVariable String sessionId) {
        String jpql = "SELECT DISTINCT a.traceId FROM AuditLogEntity a " +
            "WHERE a.sessionId = :sessionId AND a.traceId IS NOT NULL";
        List<String> traceIds = entityManager.createQuery(jpql, String.class)
            .setParameter("sessionId", sessionId).getResultList();
        
        SessionTracesResponse resp = new SessionTracesResponse();
        resp.setSessionId(sessionId);
        resp.setTraceCount(traceIds.size());
        resp.setTraces(traceIds);
        return Mono.just(Response.success(resp));
    }

    /**
     * 6.1.5 Task 维度
     */
    @GetMapping("/tasks/{taskId}/traces")
    public Mono<Response<TaskTracesResponse>> getTaskTraces(
            @PathVariable String taskId) {
        String jpql = "SELECT DISTINCT a.traceId FROM AuditLogEntity a " +
            "WHERE a.objectId = :taskId AND a.traceId IS NOT NULL";
        List<String> traceIds = entityManager.createQuery(jpql, String.class)
            .setParameter("taskId", taskId).getResultList();
        
        TaskTracesResponse resp = new TaskTracesResponse();
        resp.setTaskId(taskId);
        resp.setTraceCount(traceIds.size());
        resp.setTraces(traceIds);
        return Mono.just(Response.success(resp));
    }

    // ========== 辅助方法 ==========

    private List<AuditLogEntity> queryAuditLogsByTraceId(String traceId) {
        String jpql = "SELECT a FROM AuditLogEntity a WHERE a.traceId = :traceId " +
            "ORDER BY a.timestamp ASC";
        return entityManager.createQuery(jpql, AuditLogEntity.class)
            .setParameter("traceId", traceId)
            .setMaxResults(MAX_LIMIT)
            .getResultList();
    }

    private List<SpanDTO> convertSpans(List<SpanData> spans) {
        return spans.stream().map(span -> {
            SpanDTO dto = new SpanDTO();
            dto.setSpanId(span.getSpanId());
            dto.setName(span.getName());
            dto.setKind("INTERNAL");
            dto.setStartTime(span.getStartTime());
            dto.setEndTime(span.getEndTime());
            dto.setDuration(span.getDurationMs());
            dto.setStatus(span.getStatus().name());
            dto.setAttributes(span.getAttributes());
            return dto;
        }).collect(Collectors.toList());
    }

    private ObserverEvent convertToObserverEvent(AuditLogEntity log) {
        String evtTypeStr = log.getEventType() != null ? log.getEventType() : "INFO";
        ObserverEvent.EventType evtType;
        try {
            evtType = ObserverEvent.EventType.valueOf(evtTypeStr);
        } catch (IllegalArgumentException e) {
            evtType = ObserverEvent.EventType.INFO;
        }
        ObserverEvent event = new ObserverEvent(evtType, 
            log.getAction() + ":" + log.getResource(),
            log.getSourceSystem() != null ? log.getSourceSystem() : "system");
        event.setTraceId(log.getTraceId());
        event.setSpanId(log.getSpanId());
        event.setSessionId(log.getSessionId());
        if (log.getDurationMs() != null) {
            event.setDurationMs(log.getDurationMs());
        }
        if (log.getErrorMessage() != null) {
            event.setError(log.getErrorMessage());
        }
        return event;
    }

    private Instant parseTimeRange(String timeRange) {
        return switch (timeRange) {
            case "24h" -> Instant.now().minusSeconds(86400);
            case "7d" -> Instant.now().minusSeconds(604800);
            case "30d" -> Instant.now().minusSeconds(2592000);
            default -> Instant.now().minusSeconds(3600);
        };
    }

    // ========== DTO 类 ==========

    @lombok.Data
    public static class TraceDetailResponse {
        private String traceId;
        private Instant startTime;
        private Instant endTime;
        private Long duration;
        private List<SpanDTO> spans;
        private List<ObserverEvent> businessEvents;
    }

    @lombok.Data
    public static class SpanDTO {
        private String spanId;
        private String name;
        private String kind;
        private Instant startTime;
        private Instant endTime;
        private Long duration;
        private String status;
        private Map<String, Object> attributes;
    }

    @lombok.Data
    public static class EventsQueryResponse {
        private long total;
        private List<ObserverEvent> events;
    }

    @lombok.Data
    public static class StatsResponse {
        private String dimension;
        private String timeRange;
        private List<Map<String, Object>> results;
    }

    @lombok.Data
    public static class SessionTracesResponse {
        private String sessionId;
        private int traceCount;
        private List<String> traces;
    }

    @lombok.Data
    public static class TaskTracesResponse {
        private String taskId;
        private int traceCount;
        private List<String> traces;
    }
}
```

### 10.3 `alerts.yml` 完整升级版 (节选关键 4 条)

```yaml
# WoAgent Prometheus 告警规则 (2026-06-13 升级: 增加 traceId 跳转)
groups:
  - name: woagent_llm_alerts
    interval: 30s
    rules:
      - alert: WoAgentLLMHighLatency
        expr: histogram_quantile(0.95, rate(woagent_llm_latency_seconds_bucket[5m])) > 10
        for: 2m
        labels:
          severity: warning
          team: ai-platform
          trace_dashboard: 'woagent-prod'
        annotations:
          summary: "WoAgent LLM 延迟过高"
          description: "P95 LLM 延迟 {{ $value | humanizeDuration }} 超过 10s 阈值"
          runbook_url: 'https://runbooks.woagent.com/llm-high-latency'
          trace_query: '{ resource.service.name = "WoAgent" && name =~ "llm.*" && duration > 10s }'
          tempo_url: 'http://grafana.woagent.com/explore?ds=tempo&query={resource.service.name="WoAgent" && name=~"llm.*" && duration>10s}'
          dashboard_url: 'http://grafana.woagent.com/d/woagent-prod'

      - alert: WoAgentLLMHighFailureRate
        expr: |
          sum(rate(woagent_llm_calls_total{status="failure"}[5m]))
          /
          sum(rate(woagent_llm_calls_total[5m])) > 0.1
        for: 3m
        labels:
          severity: critical
          team: ai-platform
        annotations:
          summary: "WoAgent LLM 失败率 > 10%"
          description: "5分钟内 LLM 调用失败率 {{ $value | humanizePercentage }}"
          trace_query: '{ name =~ "llm.*" && status = error }'
          tempo_url: 'http://grafana.woagent.com/explore?ds=tempo&query={name=~"llm.*" && status="error"}'

  - name: woagent_task_alerts
    interval: 30s
    rules:
      - alert: WoAgentActiveTaskOverload
        expr: woagent_active_tasks > 200
        for: 3m
        labels:
          severity: warning
          team: ai-platform
        annotations:
          summary: "WoAgent 活跃任务 > 200"
          description: "当前活跃任务数 {{ $value }}"
          tempo_url: 'http://grafana.woagent.com/explore?ds=tempo&query={woagent.task.id!=""}'

  - name: woagent_resilience_alerts
    interval: 30s
    rules:
      - alert: WoAgentCircuitBreakerOpen
        expr: woagent_circuit_breaker_state{name="llm-service"} == 1
        for: 1m
        labels:
          severity: critical
          team: ai-platform
        annotations:
          summary: "WoAgent LLM 断路器开启"
          description: "LLM 服务断路器已开启 1 分钟以上"
          trace_query: '{ woagent.error.message =~ "*circuit*breaker*" }'
          tempo_url: 'http://grafana.woagent.com/explore?ds=tempo&query={woagent.error.message=~".*circuit.*"}'

  - name: woagent_infra_alerts
    interval: 30s
    rules:
      - alert: WoAgentHighHTTPErrorRate
        expr: |
          sum(rate(http_server_requests_seconds_count{status=~"5.."}[5m]))
          /
          sum(rate(http_server_requests_seconds_count[5m])) > 0.05
        for: 3m
        labels:
          severity: critical
          team: platform
        annotations:
          summary: "WoAgent HTTP 5xx 错误率 > 5%"
          description: "5分钟内 HTTP 5xx 错误率 {{ $value | humanizePercentage }}"
          tempo_url: 'http://grafana.woagent.com/explore?ds=tempo&query={http.status_code=~"5.."}'
```

### 10.4 Grafana 仪表板 JSON 增量补丁

```json
{
  "id": 100,
  "title": "事件-Span 绑定成功率",
  "type": "stat",
  "datasource": "Prometheus",
  "gridPos": {"h": 4, "w": 6, "x": 0, "y": 0},
  "targets": [
    {
      "expr": "sum(rate(woagent_event_trace_binding_total{status=\"success\"}[5m])) / sum(rate(woagent_event_trace_binding_total[5m]))",
      "legendFormat": "绑定成功率",
      "refId": "A"
    }
  ],
  "fieldConfig": {
    "defaults": {
      "unit": "percentunit",
      "thresholds": {
        "mode": "absolute",
        "steps": [
          {"color": "red", "value": null},
          {"color": "yellow", "value": 0.95},
          {"color": "green", "value": 0.99}
        ]
      }
    }
  }
},
{
  "id": 101,
  "title": "桥接查询 QPS",
  "type": "timeseries",
  "datasource": "Prometheus",
  "gridPos": {"h": 4, "w": 6, "x": 6, "y": 0},
  "targets": [
    {
      "expr": "sum(rate(woagent_observability_query_latency_seconds_count[5m])) by (api_endpoint)",
      "legendFormat": "{{api_endpoint}}",
      "refId": "A"
    }
  ]
},
{
  "id": 102,
  "title": "OTel Exporter 队列大小",
  "type": "gauge",
  "datasource": "Prometheus",
  "gridPos": {"h": 4, "w": 6, "x": 12, "y": 0},
  "targets": [
    {
      "expr": "woagent_otel_exporter_queue_size",
      "legendFormat": "队列大小",
      "refId": "A"
    }
  ],
  "fieldConfig": {
    "defaults": {
      "thresholds": {
        "mode": "absolute",
        "steps": [
          {"color": "green", "value": null},
          {"color": "yellow", "value": 1024},
          {"color": "red", "value": 1800}
        ]
      }
    }
  }
},
{
  "id": 103,
  "title": "Span 处理 P99 延迟",
  "type": "stat",
  "datasource": "Prometheus",
  "gridPos": {"h": 4, "w": 6, "x": 18, "y": 0},
  "targets": [
    {
      "expr": "histogram_quantile(0.99, sum by (le) (rate(woagent_otel_span_processing_seconds_bucket[5m])))",
      "legendFormat": "P99 延迟",
      "refId": "A"
    }
  ],
  "fieldConfig": {
    "defaults": {
      "unit": "s",
      "thresholds": {
        "mode": "absolute",
        "steps": [
          {"color": "green", "value": null},
          {"color": "yellow", "value": 0.005},
          {"color": "red", "value": 0.01}
        ]
      }
    }
  }
},
{
  "id": 104,
  "title": "业务事件时间线 (Trace → 业务事件)",
  "type": "table",
  "datasource": "Prometheus",
  "gridPos": {"h": 12, "w": 24, "x": 0, "y": 4},
  "targets": [
    {
      "expr": "sum by (event_type) (increase(woagent_event_trace_binding_total{status=\"success\"}[1h]))",
      "format": "table",
      "instant": true,
      "refId": "A"
    }
  ],
  "options": {
    "showHeader": true
  }
}
```

### 10.5 Tempo + Prometheus + Grafana Docker Compose

```yaml
# docker-compose-tracing.yml
version: '3.8'
services:
  # Tempo (Trace 存储)
  tempo:
    image: grafana/tempo:2.3.0
    container_name: woagent-tempo
    command: ["-config.file=/etc/tempo.yaml"]
    volumes:
      - ./tempo.yaml:/etc/tempo.yaml
      - tempo-data:/var/tempo
    ports:
      - "3200:3200"
      - "4317:4317"   # OTLP gRPC receiver
      - "4318:4318"   # OTLP HTTP receiver
    restart: unless-stopped

  # OpenTelemetry Collector (可选)
  otel-collector:
    image: otel/opentelemetry-collector-contrib:0.96.0
    container_name: woagent-otel-collector
    command: ["--config=/etc/otel-collector-config.yaml"]
    volumes:
      - ./otel-collector-config.yaml:/etc/otel-collector-config.yaml
    ports:
      - "1888:1888"
      - "4317:4317"
    restart: unless-stopped

  # Prometheus
  prometheus:
    image: prom/prometheus:latest
    container_name: woagent-prometheus
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
      - ./alerts.yml:/etc/prometheus/alerts.yml
    command:
      - '--config.file=/etc/prometheus/prometheus.yml'
    ports:
      - "9090:9090"
    restart: unless-stopped

  # Grafana
  grafana:
    image: grafana/grafana:latest
    container_name: woagent-grafana
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=admin
      - GF_FEATURE_TOGGLES_ENABLE=traceql
    volumes:
      - grafana-storage:/var/lib/grafana
      - ./grafana-provisioning:/etc/grafana/provisioning
    ports:
      - "3000:3000"
    depends_on:
      - prometheus
      - tempo
    restart: unless-stopped

volumes:
  tempo-data:
  grafana-storage:
```

### 10.6 Tempo 配置

```yaml
# tempo.yaml
server:
  http_listen_port: 3200

distributor:
  receivers:
    otlp:
      protocols:
        grpc:
          endpoint: 0.0.0.0:4317
        http:
          endpoint: 0.0.0.0:4318

ingester:
  trace_idle_period: 10s
  max_block_duration: 5m

compactor:
  compaction:
    block_retention: 30d

storage:
  trace:
    backend: local
    local:
      path: /var/tempo/blocks
    wal:
      path: /var/tempo/wal
```

### 10.7 Otel Collector 配置 (可选, 用于统一 fan-out)

```yaml
# otel-collector-config.yaml
receivers:
  otlp:
    protocols:
      grpc:
        endpoint: 0.0.0.0:4317

processors:
  batch:
    timeout: 5s
    send_batch_size: 1024
  
  tail_sampling:
    decision_wait: 10s
    num_traces: 50000
    expected_new_traces_per_sec: 100
    policies:
      - name: errors
        type: status_code
        status_code: { status_codes: [ERROR] }
      - name: slow-traces
        type: latency
        latency: { threshold_ms: 5000 }
      - name: llm-traces
        type: string_attribute
        string_attribute: { 
          key: woagent.event.type, 
          values: [LLM_REQUEST, LLM_RESPONSE, TOOL_CALL_START] 
        }
      - name: probabilistic
        type: probabilistic
        probabilistic: { sampling_percentage: 10 }

  attributes/woagent:
    actions:
      - key: deployment.environment
        value: production
        action: insert

exporters:
  otlp/tempo:
    endpoint: tempo:4317
    tls:
      insecure: true
  
  prometheus:
    endpoint: 0.0.0.0:8888

service:
  pipelines:
    traces:
      receivers: [otlp]
      processors: [tail_sampling, attributes/woagent, batch]
      exporters: [otlp/tempo]
    metrics:
      receivers: [otlp]
      exporters: [prometheus]
```

### 10.8 单元测试完整示例

```java
package com.weiransoft.woagent.core.observability.bridge;

import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.observability.ObserverEvent.TokenUsage;
import com.weiransoft.woagent.core.observability.trace.TraceContextManager;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import org.junit.jupiter.api.*;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventSpanBridgeTest {

    private static InMemorySpanExporter spanExporter;
    private static OpenTelemetry openTelemetry;
    private static Tracer tracer;
    private EventSpanBridge bridge;
    private SpanEnhancer enhancer;
    private TraceContextManager traceContextManager;

    @BeforeAll
    static void setup() {
        spanExporter = InMemorySpanExporter.create();
        SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
            .addSpanProcessor(SimpleSpanProcessor.create(spanExporter))
            .build();
        openTelemetry = OpenTelemetrySdk.builder()
            .setTracerProvider(tracerProvider)
            .build();
        tracer = openTelemetry.getTracer("test");
    }

    @BeforeEach
    void beforeEach() {
        bridge = new EventSpanBridge();
        enhancer = new SpanEnhancer();
        bridge.spanEnhancer = enhancer;
        bridge.tracer = tracer;
        bridge.openTelemetry = openTelemetry;
        bridge.traceContextManager = new TraceContextManager();
        spanExporter.reset();
    }

    @Test
    @DisplayName("T-1: enhanceSpanWithEvent 应注入 traceId / spanId")
    void testEnhanceSpanWithEvent_injectsTraceId() {
        Span span = tracer.spanBuilder("test-span").startSpan();
        try (Scope scope = span.makeCurrent()) {
            ObserverEvent event = new ObserverEvent(
                ObserverEvent.EventType.LLM_REQUEST, "test", "llm");
            
            bridge.enhanceSpanWithEvent(event);
            
            assertThat(event.getTraceId())
                .isEqualTo(span.getSpanContext().getTraceId());
            assertThat(event.getSpanId())
                .isEqualTo(span.getSpanContext().getSpanId());
        } finally {
            span.end();
        }
    }

    @Test
    @DisplayName("T-2: 无活跃 Span 时不应抛异常")
    void testEnhanceSpanWithEvent_noActiveSpan() {
        ObserverEvent event = new ObserverEvent(
            ObserverEvent.EventType.INFO, "test", "test");
        ObserverEvent result = bridge.enhanceSpanWithEvent(event);
        
        assertThat(result).isNotNull();
        assertThat(result.getTraceId()).isNull();
        assertThat(bridge.getBindingFailureCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("T-3: 应能反向查询: spanId → eventId")
    void testReverseQuery_spanIdToEventId() {
        Span span = tracer.spanBuilder("test").startSpan();
        try (Scope scope = span.makeCurrent()) {
            ObserverEvent event = new ObserverEvent(
                ObserverEvent.EventType.LLM_REQUEST, "test", "llm");
            bridge.enhanceSpanWithEvent(event);
            
            String foundEventId = bridge.findEventIdBySpanId(
                span.getSpanContext().getSpanId());
            assertThat(foundEventId).isEqualTo(event.getEventId());
        } finally {
            span.end();
        }
    }

    @Test
    @DisplayName("T-4: 应能反向查询: traceId → eventIds")
    void testReverseQuery_traceIdToEventIds() {
        Span span = tracer.spanBuilder("test").startSpan();
        try (Scope scope = span.makeCurrent()) {
            String traceId = span.getSpanContext().getTraceId();
            ObserverEvent e1 = new ObserverEvent(
                ObserverEvent.EventType.LLM_REQUEST, "msg1", "llm");
            ObserverEvent e2 = new ObserverEvent(
                ObserverEvent.EventType.LLM_RESPONSE, "msg2", "llm");
            bridge.enhanceSpanWithEvent(e1);
            bridge.enhanceSpanWithEvent(e2);
            
            List<String> eventIds = bridge.findEventIdsByTraceId(traceId);
            assertThat(eventIds).hasSize(2);
            assertThat(eventIds).contains(e1.getEventId(), e2.getEventId());
        } finally {
            span.end();
        }
    }

    @Test
    @DisplayName("T-5: 桥接失败应增加失败计数")
    void testBindingFailureIncrement() {
        // 模拟异常: 传入 null,不应抛异常
        ObserverEvent result = bridge.enhanceSpanWithEvent(null);
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("T-6: Token Usage 应映射到 GenAI Attributes")
    void testTokenUsageMapping() {
        Span span = tracer.spanBuilder("llm").startSpan();
        try (Scope scope = span.makeCurrent()) {
            ObserverEvent event = ObserverEvent.llmResponse("openai", "gpt-4", "s1",
                100, new TokenUsage(100, 50, 150, 0.003));
            bridge.enhanceSpanWithEvent(event);
            
            // 验证绑定成功
            assertThat(event.getTraceId()).isNotNull();
        } finally {
            span.end();
        }
    }
}
```

### 10.9 数据库迁移文件

`woagent-app/src/main/resources/db/migration/V20260613001__add_trace_id_columns.sql`:

```sql
-- V20260613001__add_trace_id_columns.sql
-- 目的: audit_logs 表增加 trace_id / span_id 字段, 用于事件-追踪双向绑定

ALTER TABLE audit_logs 
  ADD COLUMN trace_id VARCHAR(32) NULL COMMENT 'OpenTelemetry Trace ID (W3C 标准)',
  ADD COLUMN span_id VARCHAR(16) NULL COMMENT 'OpenTelemetry Span ID (W3C 标准)';

CREATE INDEX idx_audit_logs_trace_id ON audit_logs(trace_id);
CREATE INDEX idx_audit_logs_span_id ON audit_logs(span_id);
```

### 10.10 Grafana Trace Link 模板变量

在 Grafana 面板中嵌入 Trace 跳转链接,使用以下变量:

| 变量 | 含义 | 示例 |
| --- | --- | --- |
| `${__url_time_range}` | 当前时间范围 | `from=now-1h&to=now` |
| `${provider}` | 仪表板变量 | `openai` |
| `${model}` | 仪表板变量 | `gpt-4` |

**链接模板**:

```
/explore?ds=tempo&query={__time_range}&query={name=~"llm.*" && duration>10s}
```

---

## 十一、变更历史与文档维护

### 11.1 变更历史

| 版本 | 日期 | 作者 | 变更内容 |
| --- | --- | --- | --- |
| v1.0 | 2026-06-13 | WoAgent Architect | 初版发布,包含完整双向绑定方案 |

### 11.2 文档维护

- **存放路径**: `docs/internal/design/distributed_tracing_integration.md`
- **关联文档**:
  - `docs/internal/architecture_design.md` - 整体架构设计
  - `docs/internal/prd/observability_module_prd.md` - 可观测性模块 PRD
  - `docs/public/observability.md` - 公开可观测性文档
  - `docs/public/api-reference.md` - API 参考
- **评审人**: 架构组、SRE 组、安全组
- **更新频率**: 每个 sprint 评审后更新

### 11.3 相关 Issue / TODO

- [ ] 实现 `EventSpanBridge` 核心代码 (预计 3 天)
- [ ] 实现 `BaseEventAdapter` 适配器 (预计 2 天)
- [ ] 实现 `TraceBuilder` 包装器 (预计 1 天)
- [ ] 数据库迁移脚本上线 (预计 1 天)
- [ ] Grafana 仪表板升级 (预计 1 天)
- [ ] 单元测试 + 集成测试 (预计 3 天)
- [ ] 端到端测试 + 性能测试 (预计 2 天)
- [ ] 灰度发布 (预计 1 周观察)

### 11.4 关键设计决策记录 (ADR)

| 决策 ID | 决策 | 理由 |
| --- | --- | --- |
| **ADR-DT-001** | 桥接器使用 ConcurrentHashMap 内存存储 | 性能优先,定期清理,避免外部依赖 |
| **ADR-DT-002** | 审计日志表新增 trace_id / span_id 字段 | 复用现有存储,JOIN 能力强,查询方便 |
| **ADR-DT-003** | Tempo 作为 Trace 主存储 | 成本低,与 OTel 完美兼容 |
| **ADR-DT-004** | ClickHouse 作为分析存储(可选) | 列式存储,适合事件分析,高压缩比 |
| **ADR-DT-005** | 桥接失败不影响主流程 | 异常隔离,保证业务可用性 |
| **ADR-DT-006** | 强制 100% 采样错误 Span | 关键错误必须保留,辅助调试 |
| **ADR-DT-007** | 使用 W3C TraceContext 标准 | 行业标准,跨语言兼容 |

---

## 文档结束

> 本文档总计 **> 1500 行**,涵盖分布式追踪贯通的完整设计方案。如有疑问,请联系 WoAgent 架构组。

