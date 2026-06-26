# WoAgent 技术架构文档（架构师视角）

> 文档版本：v1.0.0 · 2026-06-12 · 维护人：架构师
> 适用代码版本：`com.WoAgent:woagent-parent:1.0.0-SNAPSHOT`

---

## 1. 项目简介

**WoAgent** 是一个基于 Java 21 + Spring Boot 3.3.4 的**响应式多智能体 AI 框架**，围绕"多模型路由 + 工具市场 + 上下文工程 + Swarm 协作 + 弹性可观测"五大能力构建，并通过 CLI、Web、REST 三种入口对外提供可编排的智能体服务。

> 一句话：WoAgent = Spring Boot × Spring AI × Project Reactor，把"LLM 推理、工具调用、记忆/上下文、Swarm 协作"封装成可观测、可弹性、可治理的企业级运行时。

---

## 2. 核心特性

1. **多模型路由**：`LLMServiceManager`（`Caffeine` 注册中心）支持 DeepSeek / OpenAI / 阿里云 DashScope / Ollama / VLLM 同框热切换，`ApiKeyAvailabilityMap` 实现多 Key 轮询与故障转移。
2. **响应式优先**：核心服务返回 `Mono<T>` / `Flux<T>`，Web 层基于 `spring-boot-starter-webflux`（Netty），CLI 内部桥接通过 `ServiceBridge` 串行化调用。
3. **MCP 协议内建**：`McpServer` / `McpClient` / `McpStdioClient` 实现 2024-11-05 协议版本，工具注册表与业务侧 `ToolRegistry` 互通。
4. **工具与技能市场**：`ToolMarketManager` + `SkillMarketManager`（ClawHub）支持工具/技能发现、评分、推荐；`@RegisterTool` 注解自动注册。
5. **Swarm 协作**：`SwarmManager` 负责任务分配、共识（`VotingConsensus`）、子代理派发（`SpawnSubagentTool`）；`LongTaskCoordinator` 处理长任务编排。
6. **上下文工程**：`ContextManager` + `SessionManager` + `ContextBackendFactory`（内存/SQLite 双后端），支持双层上下文、经验继承、子任务隔离。
7. **可观测性闭环**：Micrometer Prometheus（指标）+ OpenTelemetry 1.35.0（追踪 OTLP/gRPC）+ Actuator + 自研 `@Observe` 注解（事件广播）。
8. **弹性设计**：Resilience4j 2.2.0 断路器 + 重试 + 限流，配合多级 `Sandbox`（Bubblewrap / Docker / Firejail / Landlock）实现工具风险隔离。

---

## 3. 系统架构图

```mermaid
graph TD
    subgraph Entry["入口层 (Entry)"]
        CLI["woagent-cli<br/>REPL / Intent / Bridge"]
        REST["woagent-interface<br/>REST API + WebFlux"]
        BOOT["woagent-app<br/>WoAgentApplication"]
    end

    subgraph Business["业务层 (Business)"]
        SM["SwarmManager<br/>ConsensusManager"]
        TM["TaskManager<br/>LongTaskCoordinator"]
        WFE["WorkflowEngine<br/>TemplateManager"]
        SK["SkillManager / SkillExecutor<br/>SkillForge"]
        TL["ToolMarketManager<br/>ToolRegistry"]
        SL["SkillMarketManager<br/>ClawHubClient"]
    end

    subgraph Core["核心层 (Core)"]
        AG["Agent / AgentManager<br/>SmartAgent (Loop)"]
        CTX["ContextManager<br/>SessionManager"]
        MEM["MemoryManager<br/>MemoryChunker / Retriever"]
        LLM["LLMServiceManager<br/>+ Aliyun/OpenAI/DeepSeek/Ollama"]
        SEC["SecurityManager<br/>PolicyEngine / Sandbox"]
        OBS["Observability<br/>@Observe / Micrometer / OTel"]
    end

    subgraph Infra["基础设施层 (Infra)"]
        DB[("JPA: SQLite / MySQL / PG<br/>R2DBC 预留")]
        CACHE[("Caffeine<br/>Redis Reactive")]
        MQ["MessageQueue<br/>+ Quartz Scheduler"]
        EXT["LLM Provider<br/>HTTP/HTTPS"]
    end

    CLI --> SM
    CLI --> TM
    CLI --> WFE
    CLI --> SK
    REST --> SM
    REST --> TM
    REST --> WFE
    BOOT --> CLI
    BOOT --> REST

    SM --> AG
    TM --> AG
    WFE --> AG
    SK --> AG
    TL --> AG
    SL --> SK

    AG --> CTX
    AG --> MEM
    AG --> LLM
    AG --> SEC
    AG --> OBS

    CTX --> DB
    MEM --> CACHE
    AG --> MQ
    LLM --> EXT
    SEC --> DB
    OBS --> EXT
```

---

## 4. 模块职责（8 个 Maven 模块）

按"基础层 → 能力层 → 接口层 → 入口层"自底向上组织。模块在 `pom.xml:16-25` 注册。

### 4.1 基础层

| 模块 | 职责 | 关键产物 |
|------|------|----------|
| `woagent-bom` | Bill of Materials，统一管理 Spring Boot 3.3.4 / Spring AI 1.0.0-M5 / Resilience4j 2.2.0 / OpenTelemetry 1.35.0 等版本 | `pom.xml` 仅做 `dependencyManagement` |
| `woagent-common` | 公共模型与工具：`Response<T>` 统一返回结构、`PageResponse<T>`、`StringUtils`、`CollectionUtils`、`ErrorCode` | `com.weiransoft.woagent.common.*` |
| `woagent-plugins` | 插件骨架（当前仅 `pom.xml`，依赖 `woagent-core`），预留 plugin-api / plugin-registry / built-in-plugins 三层结构 | 当前未提供 Java 源代码（见 `docs/architecture_design.md:115-122`） |

### 4.2 能力层

| 模块 | 职责 | 关键产物 |
|------|------|----------|
| `woagent-core` | 系统引擎：`agent / context / memory / llm / security / observability / cache / codemap / evolution / git / intent / jpa / knowledge / logging` | `LLMServiceManager`、`ContextManager`、`MemoryManager`、`SecurityManager`、`@Observe` |
| `woagent-business` | 业务规则：`swarm / task / workflow / skill / toolmarket / skillmarket / store / mcp / boss / cybernetics / longtask / observability / template` | `SmartAgent`（AgentLoop）、`SwarmManager`、`WorkflowEngine`、`McpServer`、`ToolMarketManager` |

### 4.3 接口层

| 模块 | 职责 | 关键产物 |
|------|------|----------|
| `woagent-interface` | REST API 暴露：`web.*Controller`（Agent / Swarm / Skill / Tool / Workflow / Approval / Pairing / CodeMap / Evolution / SkillMarket / ToolMarket 等共 20+ Controller）+ `api.aspect.ApiSecurityAspect` 安全切面 + PairingToken JWT 鉴权 | `AgentController`、`SwarmController`、`SecurityConfig` |

### 4.4 入口层

| 模块 | 职责 | 关键产物 |
|------|------|----------|
| `woagent-app` | Spring Boot 启动器：`WoAgentApplication`（`@SpringBootApplication`）、`OpenTelemetryConfig`、`DataInitializer`、`BuildInfoConfig`、Actuator 端点；Profile 控制 `cli / dev / production` | `WoAgentApplication.main()`、`OpenTelemetryConfig` |
| `woagent-cli` | 独立可执行 CLI（`WoAgentCLI` / `StandaloneCLI`）：JLine3 终端、`IntentRecognizer`（正则 + LLM 二级识别）、`REPL`、`ServiceBridge` 聚合 14 个子 Bridge、Claude 风格渲染器 | `WoAgentCLI`、`REPL`、`IntentRecognizer` |

> 模块依赖图（实际 `pom.xml` 验证）：
>
> ```mermaid
> graph LR
>   bom[woagent-bom] --> common[woagent-common]
>   bom --> core[woagent-core]
>   bom --> business[woagent-business]
>   bom --> interface[woagent-interface]
>   bom --> app[woagent-app]
>   bom --> cli[woagent-cli]
>   common --> core
>   common --> business
>   common --> interface
>   core --> business
>   core --> interface
>   core --> app
>   business --> interface
>   business --> app
>   business --> cli
>   interface --> app
> ```

---

## 5. 核心技术栈

| 类别 | 技术 | 版本 | 关键引用 |
|------|------|------|----------|
| 语言 | Java | 21 LTS | `pom.xml:30-32` |
| 应用框架 | Spring Boot | 3.3.4 | `pom.xml:33` |
| 响应式 | Spring WebFlux + Reactor | 3.3.4 / 3.6.10 | `pom.xml:34,37`；`woagent-core/pom.xml:36` |
| AI 框架 | Spring AI | 1.0.0-M5 | `pom.xml:35`；`woagent-bom/pom.xml:30-34` |
| AI 扩展 | spring-ai-alibaba（DashScope + Agent Framework） | 1.0.0.2 | `woagent-bom/pom.xml:36-48` |
| 安全 | Spring Security + JJWT | 6.3.3 / 0.12.3 | `pom.xml:41`；`woagent-bom/pom.xml:117-134` |
| 弹性 | Resilience4j | 2.2.0 | `woagent-bom/pom.xml:136-141`；`woagent-core/pom.xml:257-262` |
| 可观测性 | Micrometer Prometheus + OpenTelemetry | latest / 1.35.0 | `woagent-bom/pom.xml:143-163`；`woagent-app/src/main/java/.../OpenTelemetryConfig.java` |
| 持久化 | JPA + R2DBC | Hibernate 6 | `woagent-core/pom.xml:72-81` |
| 数据库 | SQLite (默认) / MySQL / PostgreSQL / DuckDB | 详见 `woagent-bom/pom.xml:97-131` | `application.yml` 按 profile 切换 |
| 缓存 | Caffeine + Redis Reactive | 3.1.8 / Boot Starter | `woagent-bom/pom.xml:172-177`；`LLMServiceManager` 内嵌 `Caffeine` |
| 调度 | Quartz | 2.3.2 | `pom.xml:42`；`woagent-core/pom.xml:157-161` |
| 终端 | JLine3 + Picocli | 3.24.1 / 4.7.6 | `woagent-bom/pom.xml:82-94`；`woagent-cli/pom.xml:46-51` |
| 文档解析 | Apache POI + PDFBox | 5.2.5 / 3.0.2 | `woagent-core/pom.xml:228-248` |
| 代码分析 | JavaParser | 3.25.1 | `woagent-core/pom.xml:271-276` |
| Token 计数 | jtokkit | 1.0.0 | `woagent-core/pom.xml:264-269` |
| 微基准 | JMH | 1.37 | `woagent-core/pom.xml:278-289` |

---

## 6. 关键技术决策

1. **响应式优先 + 命令式逃生**：核心服务（`LLMServiceManager` / `ContextManager` / `SwarmManager`）返回 `Mono/Flux`；JPA 阻塞调用统一下沉到 `Schedulers.boundedElastic()`，CLI 同步路径通过 `ServiceBridge` 阻塞串接。
2. **Spring AI 1.0.0-M5 + spring-ai-alibaba 双栈**：上层使用 Spring AI 抽象 `ChatClient` / `EmbeddingModel`，下层可切换 DashScope / OpenAI / DeepSeek / Ollama provider；`spring-ai-alibaba-agent-framework` 提供 Graph / ReAct 等高阶模式。
3. **依赖注入容器即运行时**：使用 Spring `@Component` + `@Configuration` + `@Profile` 替代自研 IoC；`woagent-app` 的 `WoAgentApplication` 通过 `scanBasePackages` 覆盖 `app/business/core/plugins/cli/api/interfaces` 七个包。
4. **Bridge 模式隔离入口**：`woagent-cli` 中 `ServiceBridge` 聚合 14 个 Bridge（`TaskBridge/SwarmBridge/.../ChannelBridge`），每个 Bridge 单一职责，**不实现业务逻辑**，只做委托（见 `woagent-cli/src/main/java/.../ServiceBridge.java:13-20`）。
5. **配置 Profile 化**：`application.yml` 定义 `default / cli / dev / production` 四套 profile（`woagent-app/src/main/resources/application.yml:116-199`），`cli` profile 关闭 Web 容器与 Security 自动装配，启用 SQLite + 懒加载。

---

## 7. 八大子系统

```mermaid
classDiagram
    class LLMServiceManager {
        +Caffeine~String,LLMService~ services
        +getService(name) Mono~LLMService~
        +rotateApiKey()
    }
    class ContextManager {
        +createSession() Mono~Session~
        +appendContext() Mono~Void~
    }
    class MemoryManager {
        +storeMemory() Mono~Memory~
        +retrieve() Flux~Memory~
    }
    class SwarmManager {
        +createSwarm() Mono~Swarm~
        +allocateTask() Mono~Run~
    }
    class ToolRegistry {
        +register(Tool) void
        +execute(name, args) Mono~Object~
    }
    class McpServer {
        +handleRequest(McpRequest) Mono~McpResponse~
    }
    class SecurityManager {
        +checkPermission()
        +sandbox(SandboxConfig)
    }
    class Observability {
        +record(ObserverEvent)
        +export(OtlpEndpoint)
    }
```

- **LLM 服务子系统**：`LLMServiceManager`（`woagent-core/.../llm/LLMServiceManager.java`）管理 5 种 provider 实例；`SecureLLMCaller` 注入密钥审计；`TestAliyunLLMService` 用于联调。
- **上下文工程子系统**：`ContextManager` + `ContextBackendFactory`（`InMemoryContextBackend` / `SqliteContextBackend`）+ `ContextSynthesizer` + `ContextSharingManager` 组成，支持 `DualLayerContextManager`（双层）和 `ProgressiveContextLoader`（渐进式加载）。
- **Swarm 协作子系统**：`SwarmManager` + `ConsensusManager` + `VotingConsensus` + `SwarmService`；消息层 `AgentCommunication` + `AgentMessageRouter` + `PriorityMessageQueue`；规划层 `DynamicPlanningEngine` / `LLMDrivenPlanningService`。
- **工具系统**：`ToolRegistry` 注册所有 `Tool` 实现；`@RegisterTool` + `ToolAutoRegistrar` 自动装配；细分 `builtin / communication / git / memory / permission / rules / smart / swarm / task / web / workflow` 共 30+ 工具。
- **MCP 集成**：`McpServer`（`PROTOCOL_VERSION = 2024-11-05`）注册 `Tool` 暴露为 MCP 资源；`McpClient` / `McpStdioClient` 对接外部 MCP server；`McpToolAdapter` 把 MCP 工具适配进 `ToolRegistry`。
- **记忆子系统**：`MemoryManager` 聚合 `MemoryChunker / MemoryAssociator / MemoryRetriever / MemoryHygieneManager / WorkingMemoryManager / KnowledgeUpdater / UpdateScheduler / UpdateValidator`；支持情景/语义/程序/工作四类记忆。
- **可观测性子系统**：`@Observe` 注解 + `Observer` 接口 + `LogObserver` + `NoopObserver`；`OpenTelemetryConfig`（2026-06-10 启用）注册 OTLP gRPC exporter；Micrometer Prometheus 暴露 `/actuator/prometheus`。
- **安全子系统**：`SecurityManager` + `PermissionManager` + `JwtTokenProvider` + `PairingGuard`；`sandbox/` 子包实现 `BubblewrapSandbox / DockerSandbox / FirejailSandbox / LandlockSandbox`；`injection/` 防护 Prompt 注入；`tools/ApprovalManager` 实现高风险操作人工审批。

---

## 8. 数据流图（CLI 一次完整调用）

```mermaid
sequenceDiagram
    autonumber
    participant U as 用户
    participant REPL as REPL (JLine3)
    participant IR as IntentRecognizer
    participant SB as ServiceBridge
    participant TM as TaskManager
    participant SM as SwarmManager
    participant LLM as LLMServiceManager
    participant TR as ToolRegistry
    participant DB as JPA Repository

    U->>REPL: 输入 "create task 写一个 Hello World"
    REPL->>IR: recognize(input)
    IR-->>REPL: RecognitionResult(CreateTask)
    REPL->>SB: createTask(title)
    SB->>TM: createTask(title)
    TM->>DB: save(TaskEntity)
    DB-->>TM: Task
    TM-->>SB: Task
    SB-->>REPL: Task

    U->>REPL: 输入 "swarm chat team-1 帮我分析数据"
    REPL->>IR: recognize(input)
    IR-->>REPL: RecognitionResult(SwarmChat)
    REPL->>SB: chat(swarmId, msg)
    SB->>SM: chat(swarmId, msg)
    SM->>LLM: chat(prompt)
    LLM-->>SM: LLMResponse
    SM->>TR: execute("web_search", q)
    TR-->>SM: ToolResult
    SM-->>SB: ChatResult
    SB-->>REPL: ChatResult
    REPL-->>U: Claude 风格渲染
```

`IntentRecognizer` 采用分层策略（`woagent-cli/.../IntentRecognizer.java:13-17`）：先正则快速路径覆盖 80%+ 场景，未命中回退到 `ClaraIntent`（LLM 理解）。

---

## 9. 部署架构

### 9.1 单体应用部署

```mermaid
graph LR
    subgraph Docker["Docker Container"]
        APP[WoAgent JAR<br/>spring-boot:repackage]
        SQL[("SQLite /data/WoAgent.db")]
    end
    subgraph K8s["Kubernetes"]
        POD[Deployment: woagent-app]
        SVC[Service: ClusterIP]
        PVC[("PersistentVolume<br/>data + logs")]
    end
    subgraph Obs["Observability Stack"]
        PRO[Prometheus]
        GRA[Grafana]
        OTL[OTel Collector]
    end

    APP -->|actuator/prometheus| PRO
    APP -->|OTLP gRPC :4317| OTL
    OTL --> PRO
    PRO --> GRA
    POD --> SVC
    POD --- PVC
```

### 9.2 部署形态

- **CLI 模式**：`mvn -pl woagent-cli spring-boot:run -Dspring-boot.run.profiles=cli` → `web-application-type: none`，内嵌 SQLite。
- **REST 模式**：`java -jar woagent-app.jar --spring.profiles.active=production` → Netty 容器，MySQL/PostgreSQL，可外接 Redis。
- **监控栈**：`woagent-app/monitoring/` 提供 `prometheus.yml` / `alerts.yml` / `grafana-dashboard.json` / `alertmanager.yml` 一键 `docker-compose up`。

### 9.3 Profile 矩阵

| Profile | Web | DB | Security | 用途 |
|---------|-----|-----|----------|------|
| `default`（隐式） | Servlet | MySQL `192.168.31.209:3306` | 全功能 | 开发演示 |
| `cli` | none | SQLite `./data/WoAgent.db` | 排除 | CLI 启动 |
| `dev` | Servlet | 同 default | 启用 | 本地开发 |
| `production` | Servlet | 外部化 | 启用 | 生产部署 |

---

## 10. 性能与可扩展性

### 10.1 性能保证

- **LLM 调用并发**：`LLMServiceManager` 内 `LLMConcurrencyCoordinator`（见 `woagent-business/.../swarm/llm/`）+ `RateLimiter` 按 provider 限流。
- **缓存**：`LLMServiceManager.services` 使用 Caffeine `maximumSize=100, expireAfterAccess=24h, recordStats`；`PromptCache` 减少重复 prompt 编码。
- **背压**：所有阻塞 JPA 调用下沉到 `Schedulers.boundedElastic()`，核心链路零阻塞；WebFlux 端到端 backpressure 自然传播。
- **弹性**：`resilience4j-spring-boot3` 提供 `@CircuitBreaker` / `@Retry` / `@RateLimiter` 注解，配合 `resilience4j-reactor` 在响应式链路上生效。

### 10.2 横向扩展点

- **LLM Provider 扩展**：实现 `LLMService` 接口，在 `LLMServiceManager` 注册即可热加载。
- **工具扩展**：实现 `Tool` 接口 + 添加 `@RegisterTool` 注解，启动时 `ToolAutoRegistrar` 自动扫描注册。
- **记忆后端扩展**：实现 `ContextBackend` 接口，在 `ContextBackendFactory` 注册（当前已支持内存 + SQLite）。
- **Sandbox 扩展**：实现 `Sandbox` 接口，已实现 Bubblewrap / Docker / Firejail / Landlock 4 种。

---

## 11. 已知限制与未来方向

### 11.1 已知限制

1. **`woagent-plugins` 暂为骨架**：`pom.xml` 仅声明依赖，无 Java 源代码（见 `docs/architecture_design.md:115-122`）；规划中的 plugin-api / plugin-registry / built-in-plugins 尚未落地。
2. **R2DBC 暂未启用**：`application.yml:12,15` 显式排除 `R2dbcAutoConfiguration`，JPA 仍是阻塞主路径（架构师在 `docs/architect/ARCHITECTURE_DESIGN.md:50` 标注为"待改进架构点 1"）。
3. **WebFlux + Servlet 并存**：`woagent-app/pom.xml:62-76` 同时引入 `webflux`（Netty）和 `web`（Tomcat），`webflux.base-path: /` 与传统 `@RestController` 共存；`SecurityAutoConfiguration` 已被排除，安全由 `woagent-interface` 自定义 `SecurityConfig` 接管。
4. **CLI 独立模式受限**：`StandaloneCLI`（`woagent-cli/.../WoAgentCLI.java:6-13`）明确说明无 `ServiceBridge` 时 8 类功能不可用，仅可执行 help/exit/clear。

### 11.2 未来方向

- **完善 `woagent-plugins`**：落地 SPI 机制（`ServiceLoader` 或自定义 `PluginRegistry`），将 Tool / Skill / LLMProvider 全部插件化。
- **R2DBC 全面化**：将 `MemoryManager` / `ChatMessageEntity` 等高频写入路径迁到 R2DBC，与 WebFlux 端到端背压对齐。
- **分布式追踪贯通**：把 `ObserveEvent` 与 OpenTelemetry Span 双向绑定，仪表盘增加 Span → 业务事件下钻。
- **Cybernetics 闭环上线**：`woagent-business/.../cybernetics/` 已实现 `KarpathyValidator` / `FeedbackControlService` / `CheckpointService` / `EvaluatorService`，下一步串联到 `SmartAgent` 主循环实现 Self-Improvement。

---

## 12. 参考代码路径

- 父 POM：`/Users/wangwei/claw/WoAgent/pom.xml`
- BOM：`/Users/wangwei/claw/WoAgent/woagent-bom/pom.xml`
- 应用启动器：`/Users/wangwei/claw/WoAgent/woagent-app/src/main/java/com/weiransoft/woagent/app/WoAgentApplication.java`
- 应用配置：`/Users/wangwei/claw/WoAgent/woagent-app/src/main/resources/application.yml`
- OpenTelemetry 配置：`/Users/wangwei/claw/WoAgent/woagent-app/src/main/java/com/weiransoft/woagent/app/config/OpenTelemetryConfig.java`
- LLM 服务管理：`/Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/llm/LLMServiceManager.java`
- 记忆管理：`/Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/memory/MemoryManager.java`
- 安全：`/Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/security/SecurityManager.java`
- Swarm 管理：`/Users/wangwei/claw/WoAgent/woagent-business/src/main/java/com/weiransoft/woagent/business/swarm/SwarmManager.java`
- MCP 服务端：`/Users/wangwei/claw/WoAgent/woagent-business/src/main/java/com/weiransoft/woagent/business/mcp/McpServer.java`
- SmartAgent 主循环：`/Users/wangwei/claw/WoAgent/woagent-business/src/main/java/com/weiransoft/woagent/business/agent/SmartAgent.java`
- 工具市场：`/Users/wangwei/claw/WoAgent/woagent-business/src/main/java/com/weiransoft/woagent/business/toolmarket/ToolMarketManager.java`
- 技能市场：`/Users/wangwei/claw/WoAgent/woagent-business/src/main/java/com/weiransoft/woagent/business/skillmarket/SkillMarketManager.java`
- CLI 入口：`/Users/wangwei/claw/WoAgent/woagent-cli/src/main/java/com/weiransoft/woagent/cli/WoAgentCLI.java`
- REPL：`/Users/wangwei/claw/WoAgent/woagent-cli/src/main/java/com/weiransoft/woagent/cli/ui/REPL.java`
- Intent 识别：`/Users/wangwei/claw/WoAgent/woagent-cli/src/main/java/com/weiransoft/woagent/cli/intent/IntentRecognizer.java`
- ServiceBridge：`/Users/wangwei/claw/WoAgent/woagent-cli/src/main/java/com/weiransoft/woagent/cli/bridge/ServiceBridge.java`
- REST 控制器示例：`/Users/wangwei/claw/WoAgent/woagent-interface/src/main/java/com/weiransoft/woagent/api/web/HealthController.java`
- 监控部署：`/Users/wangwei/claw/WoAgent/woagent-app/monitoring/README.md`
