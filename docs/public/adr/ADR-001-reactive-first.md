# ADR-001：响应式优先（Project Reactor 替代传统命令式）

- **状态**：已采纳（Accepted）
- **日期**：2026-06-12
- **决策者**：架构师
- **影响范围**：`woagent-core` / `woagent-business` / `woagent-interface` / `woagent-cli`

---

## 1. 背景（Context）

WoAgent 需要同时支撑三种典型负载：

1. **LLM 推理调用**：单次 1-30 秒，HTTP 长连接，天然流式（SSE / WebFlux）。
2. **工具执行**：`ShellTool / FileReadTool / WebSearchTool` 等 IO 密集，延迟分布从 50ms 到 60s 不等。
3. **多 Agent 协作（Swarm）**：N 个 Agent 并行调用 LLM + 工具，结果需要 backpressure 合并。

若采用 Spring MVC + CompletableFuture：

- 每个请求独占 Servlet 线程，Tomcat 200 线程上限在 50 路并发 Swarm 场景下立即耗尽。
- 流式响应需要 `SseEmitter` 手动管理，写出顺序、异常传播、客户端断连处理复杂。
- 多层回调地狱（CompletableFuture → ListenableFuture → Runnable）导致异常堆栈丢失、上下文（MDC / SecurityContext）穿透困难。

## 2. 决策（Decision）

**采用 Project Reactor（`reactor-core` 3.6.10）+ Spring WebFlux 作为统一异步编程模型**，所有业务服务方法返回 `Mono<T>` 或 `Flux<T>`，Web 层基于 `spring-boot-starter-webflux`（Netty）。

```mermaid
graph LR
    A[HTTP Request] --> B[Netty EventLoop]
    B --> C[WebFlux Handler]
    C --> D[Mono/Flux Pipeline]
    D --> E[LLMServiceManager.chat Mono]
    D --> F[ToolRegistry.execute Mono]
    D --> G[SwarmManager.allocate Mono]
    E --> H[WebClient]
    F --> I[JPA on boundedElastic]
    G --> J[VoteConsensus Flux]
    H --> K[Netty Response Stream]
    I --> K
    J --> K
```

## 3. 备选方案（Alternatives Considered）

| 方案 | 优点 | 否决理由 |
|------|------|----------|
| Spring MVC + `CompletableFuture` | 生态成熟、阻塞编程直观 | 线程模型固定，无法流式合并；高并发场景扩容困难 |
| Kotlin Coroutines | 语法糖最自然 | 团队 Java 21 主语言，引入新语言增加构建复杂度；与 Spring AI 1.0.0-M5 集成不成熟 |
| RxJava 3 | 历史悠久 | 与 Spring WebFlux / Spring Security 6 集成不如 Reactor 原生 |
| Vert.x | 性能更高 | 与 Spring Security 6 / Spring Data / Spring AI 集成弱，需要重写大量胶水代码 |

## 4. 后果（Consequences）

### 4.1 正面

- **统一抽象**：所有异步场景使用同一组操作符（`map / flatMap / zip / merge / onErrorResume / retry`），学习成本集中。
- **背压（Backpressure）天然支持**：`Flux.request(n)` 让消费者按需拉取，避免 LLM 流式输出被消费者阻塞导致 OOM。
- **上下文穿透**：`ReactorContext` + `Hooks.onEachOperator` 可统一注入 MDC / SecurityContext / OpenTelemetry Span。
- **WebFlux 端到端非阻塞**：从 Netty 接收到 `WebClient` 调用，整条链路无线程切换。

### 4.2 负面 / 代价

- **JPA 阻塞不兼容**：`spring-data-jpa` 是阻塞的，必须在 `Schedulers.boundedElastic()` 线程池执行（架构师在 `docs/architect/ARCHITECTURE_DESIGN.md:50` 列为"待改进项 1"）。
- **调试复杂度**：调用栈经过多次 `subscribeOn / publishOn` 后变得不直观，需依赖 `Hooks.onOperatorDebug()` 开启调试模式。
- **团队学习曲线**：阻塞编程思维的 Java 工程师需要适应"没有 `if` 决定下一步，必须用 `flatMap`"。

## 5. 实现要点

- 核心服务返回 `Mono<T>` / `Flux<T>`：
  - `LLMServiceManager.getService(name)` → `Mono<LLMService>`
  - `ContextManager.createSession()` → `Mono<Session>`
  - `SwarmManager.allocate(task)` → `Mono<SubagentRun>`
  - `ToolRegistry.execute(name, args)` → `Mono<Object>`
- 阻塞 JPA / SQLite 写入统一在 `Schedulers.boundedElastic()`：
  ```java
  return repository.save(entity)
      .subscribeOn(Schedulers.boundedElastic());
  ```
- Web 层 `Mono<ServerResponse>` / `Flux<ServerResponse>` 自动由 Netty 处理。

## 6. 参考代码

- `pom.xml:34,37`（Spring WebFlux / Reactor 版本）
- `woagent-core/pom.xml:36,133-137`（响应式依赖）
- `woagent-core/src/main/java/com/weiransoft/woagent/core/llm/LLMServiceManager.java:11-13,80+`（Reactor 入口）
- `woagent-core/src/main/java/com/weiransoft/woagent/core/context/ContextManager.java`（响应式上下文）
- `woagent-business/src/main/java/com/weiransoft/woagent/business/swarm/SwarmManager.java:6-11`（Flux/Mono 在 Swarm 中）
- `woagent-cli/src/main/java/com/weiransoft/woagent/cli/intent/IntentRecognizer.java:4`（Reactor 集成）
- `docs/architecture_design.md:5`（架构定位：基于 Spring WebFlux 构建）
