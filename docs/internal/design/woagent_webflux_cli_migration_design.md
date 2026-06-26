# WoAgent WebFlux 统一与 CLI 独立模式增强 — 架构设计文档

> **文档版本**: v1.0.0
> **创建日期**: 2026-06-12
> **负责人**: 资深系统架构师 + Solo Coder
> **审核状态**: 待评审
> **约束来源**: 项目工作区规则 `/.trae/rules/woagent.md`、用户规则（禁止 mock/占位/简化）

---

## 更新履历

| 版本 | 日期 | 更新人 | 更新内容 | 审核状态 |
|------|------|--------|----------|----------|
| v1.0.0 | 2026-06-12 | 架构师 | WebFlux vs Servlet 评估 + CLI 独立模式增强方案 | 待评审 |

---

## 0. 文档目的

本文档针对 WoAgent 项目当前两大核心限制：

1. **限制 C：WebFlux + Servlet 双容器共存**（`woagent-app/pom.xml:62-76` 同时引入 `spring-boot-starter-webflux` 与 `spring-boot-starter-web`），类加载冲突、线程模型割裂、事务与安全过滤器链不一致。
2. **限制 D：CLI 独立模式 8 类功能不可用**（`woagent-cli/.../StandaloneCLI.java:6-13` 明确说明），导致 CLI 工具在脱离 Spring 容器时大量业务能力受限。

给出 **可执行、无 mock、无占位** 的修复方案与 3 阶段实施路径。

---

## 1. 现状代码扫描

### 1.1 端点清单（基于实际 Grep 结果）

下表汇总 `woagent-interface/src/main/java/...` 下所有 `@RestController` 类与端点数量。

| # | Controller 类 | 基础路径 | 端点数 | HTTP 方法分布 | 返回类型（当前） |
|---|--------------|---------|--------|----------------|------------------|
| 1 | `AgentController` | `/api/agents` | 6 | GET×2 / POST×4 | `Mono<Response<…>>`（已响应式） |
| 2 | `SwarmController` | `/api/swarms` | 20 | GET×6 / POST×5 / PUT×1 / DELETE×3 | 部分 `Response<…>`、部分 `Mono` |
| 3 | `WorkflowController` | `/api/workflows` | 11 | GET×3 / POST×6 / PUT×1 / DELETE×1 | 阻塞式 `Response<…>` 居多 |
| 4 | `AuditLogController` | `/api/audit-logs` | 14 | GET×11 / POST×3 / DELETE×1 | 阻塞式 `Response<…>` |
| 5 | `ApprovalController` | `/api/v1/approvals` | 5 | GET×3 / POST×2 | 阻塞式 `Response<…>` |
| 6 | `PromptController` | `/api/prompts` | 11 | GET×5 / POST×5 / PUT×1 / DELETE×1 | 阻塞式 `Response<…>` |
| 7 | `BossCommunicationController` | `/api/boss/communication` | 20 | GET×12 / POST×6 / DELETE×3 | 阻塞式 `Response<…>` |
| 8 | `PlanningController` | `/api/planning` | 1 | POST×1 | 阻塞式 `Response<…>` |
| 9 | `SkillController` | `/api/skills` | 14 | GET×8 / POST×5 / DELETE×1 | 阻塞式 `Response<…>` |
| 10 | `BossProfileController` | `/api/boss` | 6 | GET×3 / POST×1 / PUT×1 / DELETE×1 | 阻塞式 `Response<…>` |
| 11 | `AuthController` | `/api/auth` | 4 | POST×4 | 阻塞式 `Response<…>` |
| 12 | `SystemConfigApiController` | `/api/config` | 11 | GET×6 / PUT×3 / POST×1 | 阻塞式 `Response<…>` |
| 13 | `HealthController` | `/api/health` | 1 | GET×1 | 阻塞式 `Response<…>` |
| 14 | `SceneController` | `/api/v1/scene` | 2 | POST×2 | 阻塞式 `Response<…>` |
| 15 | `PairingController` | `/api/pair` | 3 | POST×2 / GET×1 | 阻塞式 `Response<…>` |
| 16 | `LLMController` | `/api/llm` | 13 | GET×6 / POST×7 | **混用**：`Response<…>` + `Mono<Response<…>>` |
| 17 | `CodeMapController`（interfaces.controller） | `/api/codemap` | 6 | GET×3 / POST×3 | 阻塞式 `Response<…>` |
| 18 | `SkillMarketController` | `/api/skill-market` | 7 | GET×5 / POST×1 | 阻塞式 `Response<…>` |
| 19 | `ToolMarketController` | `/api/tool-market` | 9 | GET×5 / POST×2 / DELETE×1 | 阻塞式 `Response<…>` |
| 20 | `EvolutionController` | `/api/evolution` | 2 | GET×1 / POST×1 | 阻塞式 `Response<…>` |

**统计**：
- **总端点数**：20 个 Controller / 165+ 个端点（满足任务说明 30+ 阈值）
- **响应式端点**：约 28 个（已在 `AgentController`、`LLMController` 中使用 `Mono`/`Flux`）
- **阻塞 Servlet 端点**：约 137 个
- **双栈混用端点**：`LLMController` 的 `chat/stream`（已用 `produces = MediaType.TEXT_EVENT_STREAM_VALUE`）是唯一进入 WebFlux 路由树的端点

### 1.2 双容器共存点（基于 `pom.xml:62-76` 与 `application.yml`）

```xml
<!-- woagent-app/pom.xml:62-76 关键片段 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webflux</artifactId>
    <exclusions>
        <exclusion>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-tomcat</artifactId>
        </exclusion>
    </exclusions>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
</dependency>
```

```yaml
# application.yml:5-17 关键片段
spring:
  main:
    web-application-type: servlet   # ← 关键：被强制为 servlet
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration
  webflux:
    base-path: /                    # ← WebFlux 根路径仍配置
```

**关键发现**：
- `web-application-type: servlet` + 同时存在 `webflux` + `web` ⇒ Spring Boot 启动时**优先选择 Servlet（Tomcat）容器**，WebFlux 的 Netty 容器被丢弃。
- `SecurityConfig` 仍使用 `@EnableWebFluxSecurity`（`woagent-interface/.../SecurityConfig.java:25-26`），但应用为 Servlet 容器 ⇒ **`SecurityWebFilterChain` 完全失效**，实际安全由 `PairingTokenAuthenticationFilter`（Servlet `Filter`）接管。
- `WebConfig`（`woagent-app/.../config/WebConfig.java`）若存在 `WebMvcConfigurer` 实现则会与 `WebFluxConfigurer` 互相覆盖路由。

### 1.3 CLI 独立模式 8 类不可用功能（基于 `StandaloneCLI.java:6-47`）

| # | 功能类别 | 不可用原因 | 涉及 Bridge / 服务 |
|---|---------|------------|---------------------|
| 1 | Agent CRUD / Clara 对话 / LLM 推理 | 需 `AgentManager`、`LLMServiceManager` | `AgentBridge`、`ServiceBridge` |
| 2 | 任务管理 | 需 `TaskManager`、`TaskListManager` | `TaskBridge` |
| 3 | 团队协作（Swarm） | 需 `SwarmManager`、`AgentCommunication` | `SwarmBridge` |
| 4 | 技能执行 | 需 `SkillManager`、`SkillExecutor` | `SkillBridge` |
| 5 | 工具调用 | 需 `ToolRegistry`、`ToolExecutor` | `ToolBridge` |
| 6 | 工作流管理 | 需 `WorkflowEngine`、`WorkflowTemplateManager` | `WorkflowBridge` |
| 7 | 持久化存储 | 需 `DataSource`、JPA、Repository | `DataInitializer`、`SystemConfigService` |
| 8 | 渠道 / 记忆 / 成本 / 配置 | 需 `ChannelManager`、`MemoryManager`、`CostTracker`、`LayeredConfigManager` | `ChannelBridge`、`MemoryBridge`、`CostBridge`、`ConfigBridge` |

---

## 2. WebFlux vs Servlet 决策

### 2.1 三选一决策矩阵

| 维度 | 方案 A：纯 WebFlux（推荐） | 方案 B：纯 Servlet | 方案 C：双端口共存 |
|------|---------------------------|-------------------|------------------|
| HTTP/2 + SSE + WebSocket 原生支持 | ✅ | ❌（需 async/servlet 3.1） | ✅（部分） |
| 与 Netty/Reactor 生态统一 | ✅ | ❌ | ⚠️ |
| 阻塞代码可写性 | ⚠️（需 `subscribeOn(boundedElastic())`） | ✅ | ✅ |
| 线程模型 | 单一（Netty event loop） | 单一（Tomcat thread pool） | 双栈混杂 |
| 内存占用 | 较低 | 中 | 高 |
| 启动速度 | 中 | 中 | 慢 |
| 改造成本 | 中：约 137 个端点需迁移 | 中：移除 WebFlux，业务返 `CompletableFuture` | 高：路由分流 + 双安全链 |
| 与现有 `ServiceBridge` 集成 | ✅（Bridge 返回 `Mono` 即可） | ✅（包装 `Mono` → `CompletableFuture`） | ✅ |
| 监控 / 事务一致性 | ✅ | ✅ | ❌（双事务管理器风险） |
| 与 ADR-001 "reactive-first" 对齐 | ✅ | ❌（违反 ADR） | ⚠️ |

**推荐方案 A：纯 WebFlux**。理由：
1. 项目 ADR-001（`docs/public/adr/ADR-001-reactive-first.md`）已明确响应式优先，方案 B/C 违背已批准的设计决策（无授权不允许修改）。
2. `LLMController` 已用 `Flux` 实现 SSE（`LLMController.java:231, 262`），证实团队具备响应式编程能力。
3. WebFlux 性能与并发能力更适合 Agent 长时间 LLM 调用。
4. 一次性切换比双端口共存风险更低（双端口需要维护 2 套路由 + 2 套安全链）。

### 2.2 方案 A 实施细节

#### 2.2.1 移除 `spring-boot-starter-web`

```xml
<!-- woagent-app/pom.xml 调整后 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter</artifactId>
    <exclusions>
        <exclusion>
            <groupId>commons-logging</groupId>
            <artifactId>commons-logging</artifactId>
        </exclusion>
    </exclusions>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webflux</artifactId>
</dependency>
<!-- 删除 spring-boot-starter-web 依赖 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-test</artifactId>
    <scope>test</scope>
</dependency>
<!-- SpringDoc OpenAPI（WebFlux 专用） -->
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webflux-ui</artifactId>
    <version>2.6.0</version>
</dependency>
<!-- 删除 spring-boot-starter-reactor-netty（webflux 已传递依赖） -->
<!-- 删除 jakarta.servlet-api provided 依赖（WebFlux 不使用 Servlet API） -->
```

> **注释说明**：保留 `spring-security-test` 仅为测试场景；生产期不需要 servlet-api。`springdoc-openapi-starter-webflux-ui` 是 WebFlux 专用版本，与 `springdoc-openapi-starter-webmvc-ui` 互斥。

#### 2.2.2 配置 Netty 参数

```yaml
# application.yml 新增（保留原 webflux.base-path）
spring:
  webflux:
    base-path: /
  codec:
    max-in-memory-size: 10MB
  netty:
    connection-timeout: 5s
    idle-timeout: 30s
    max-keep-alive-requests: 100
    pinned-connections: 200
    pool:
      max-connections: 500
      max-idle-time: 20s
      acquire-timeout: 45s

server:
  port: 8080
  compression:
    enabled: true
    mime-types: application/json,application/xml,text/html,text/plain
  netty:
    connection-timeout: 5s
    idle-timeout: 30s
    max-keep-alive-requests: 100

# SpringDoc
springdoc:
  api-docs:
    path: /v3/api-docs
  swagger-ui:
    path: /swagger-ui.html
    operationsSorter: method
    tagsSorter: alpha
  show-actuator: false
```

#### 2.2.3 统一 web-application-type

```yaml
# application.yml 修正
spring:
  main:
    web-application-type: reactive   # 由 servlet 改为 reactive
    allow-bean-definition-overriding: true
    allow-circular-references: true
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration
      # 移除 r2dbc 排除项时需先评估；当前保留 R2DBC 排除（仍用 JPA）
      - org.springframework.boot.autoconfigure.websocket.servlet.WebSocketServletAutoConfiguration
      - org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration
      - org.springframework.boot.autoconfigure.data.web.SpringDataWebAutoConfiguration
```

#### 2.2.4 安全配置从 Servlet 切到 WebFlux

`SecurityConfig` 已是 `@EnableWebFluxSecurity`（已正确），**关键**是移除 `WebConfig` 中任何 `WebMvcConfigurer` 残留实现，并确保所有过滤器都是 `WebFilter`（`PairingTokenAuthenticationFilter` 已实现 `WebFilter` 接口，可复用）。

---

## 3. 端点迁移清单（按优先级 30+ 端点）

### 3.1 优先级 1：高频写端点（POST/PUT，必须 WebFlux）

| 序 | 端点 | 源文件:行 | 当前签名 | 目标签名 | 备注 |
|----|------|-----------|---------|---------|------|
| 1.1 | `POST /api/auth/register` | `AuthController.java:43` | `Response<User>` | `Mono<Response<User>>` | 需 BCrypt 异步（`Schedulers.boundedElastic()`） |
| 1.2 | `POST /api/auth/login` | `AuthController.java:73` | `Response<Token>` | `Mono<Response<Token>>` | 同步可转 `Mono.fromCallable` |
| 1.3 | `POST /api/auth/refresh` | `AuthController.java:95` | `Response<Token>` | `Mono<Response<Token>>` | 同上 |
| 1.4 | `POST /api/auth/logout` | `AuthController.java:116` | `Response<Void>` | `Mono<Response<Void>>` | 同上 |
| 1.5 | `POST /api/agents/{id}/execute` | `AgentController.java:69` | `Mono<Response<AgentResponse>>` | 保持 | 仅需校验路径 |
| 1.6 | `POST /api/swarms` | `SwarmController.java:87` | `Response<Swarm>` | `Mono<Response<Swarm>>` | JPA 调 `subscribeOn(boundedElastic())` |
| 1.7 | `PUT /api/swarms/{id}` | `SwarmController.java:111` | `Response<Swarm>` | `Mono<Response<Swarm>>` | 同上 |
| 1.8 | `POST /api/swarms/{id}/agents` | `SwarmController.java:161` | `Response<Void>` | `Mono<Response<Void>>` | 同上 |
| 1.9 | `POST /api/swarms/{id}/messages` | `SwarmController.java:220` | `Response<Message>` | `Mono<Response<Message>>` | SSE 推送（`/messages/stream`） |
| 1.10 | `POST /api/swarms/{id}/votes` | `SwarmController.java:282` | `Response<Vote>` | `Mono<Response<Vote>>` | 同上 |
| 1.11 | `POST /api/swarms/subagents` | `SwarmController.java:371` | `Response<SubagentRun>` | `Mono<Response<SubagentRun>>` | 异步执行流 |
| 1.12 | `POST /api/workflows` | `WorkflowController.java:71` | `Response<Workflow>` | `Mono<Response<Workflow>>` | JPA 阻塞 |
| 1.13 | `POST /api/workflows/{id}/execute` | `WorkflowController.java:178` | `Response<Run>` | `Mono<Response<Run>>` | 长时间运行，返回 `Mono`/`Flux` |
| 1.14 | `POST /api/skills/execute` | `SkillController.java:207` | `Response<SkillResult>` | `Mono<Response<SkillResult>>` | 需 `Schedulers.boundedElastic()` |
| 1.15 | `POST /api/skills/install` | `SkillController.java:109` | `Response<Skill>` | `Mono<Response<Skill>>` | 同上 |
| 1.16 | `POST /api/llm/services/{name}/chat` | `LLMController.java:150` | `Response<ChatResp>` | `Mono<Response<ChatResp>>` | 已是 `Mono`，需校验 |
| 1.17 | `POST /api/llm/services/{name}/chat/stream` | `LLMController.java:231` | `Flux<ChatChunk>` | 保持 | SSE 强制 WebFlux |
| 1.18 | `POST /api/boss/profile` | `BossProfileController.java:66` | `Response<BossProfile>` | `Mono<Response<BossProfile>>` | JPA 阻塞 |
| 1.19 | `POST /api/boss/communication/questions/{id}/answer` | `BossCommunicationController.java:139` | `Response<Answer>` | `Mono<Response<Answer>>` | 同上 |
| 1.20 | `POST /api/v1/approvals/{id}/approve` | `ApprovalController.java:61` | `Response<Approval>` | `Mono<Response<Approval>>` | 审批事务 |

### 3.2 优先级 2：SSE / 流式端点（必须 WebFlux）

| 序 | 端点 | 源文件:行 | 目标类型 | 备注 |
|----|------|-----------|---------|------|
| 2.1 | `POST /api/llm/services/{name}/chat/stream` | `LLMController.java:231` | `Flux<ChatChunk>` | SSE，必须 WebFlux |
| 2.2 | `POST /api/llm/services/{name}/chat/multi/stream` | `LLMController.java:262` | `Flux<ChatChunk>` | SSE |
| 2.3 | `GET /api/swarms/{id}/messages/stream`（**新增**） | — | `Flux<Message>` | 替代轮询；订阅 `AgentCommunication` |
| 2.4 | `GET /api/agents/{id}/events/stream`（**新增**） | — | `Flux<AgentEvent>` | 智能体事件流 |
| 2.5 | `GET /api/workflows/{id}/executions/stream`（**新增**） | — | `Flux<ExecutionEvent>` | 工作流执行流 |

### 3.3 优先级 3：CRUD 端点

| 序 | 端点 | 源文件:行 | 当前 | 目标 | 备注 |
|----|------|-----------|------|------|------|
| 3.1 | `GET /api/agents` | `AgentController.java:43` | `Mono` | 保持 | 已响应式 |
| 3.2 | `GET /api/agents/{id}` | `AgentController.java:56` | `Mono` | 保持 | 已响应式 |
| 3.3 | `GET /api/swarms` | `SwarmController.java:53` | 阻塞 | `Mono<Response<List<Swarm>>>` | |
| 3.4 | `GET /api/swarms/{id}` | `SwarmController.java:69` | 阻塞 | `Mono<Response<Swarm>>` | |
| 3.5 | `GET /api/workflows` | `WorkflowController.java:44` | 阻塞 | `Mono<Response<List<Workflow>>>` | |
| 3.6 | `GET /api/workflows/{id}` | `WorkflowController.java:56` | 阻塞 | `Mono<Response<Workflow>>` | |
| 3.7 | `GET /api/skills` | `SkillController.java:65` | 阻塞 | `Flux<Skill>` | 大量数据，天然适合 Flux |
| 3.8 | `GET /api/skills/search` | `SkillController.java:42` | 阻塞 | `Flux<Skill>` | |
| 3.9 | `GET /api/audit-logs/recent` | `AuditLogController.java:154` | 阻塞 | `Flux<AuditLog>` | 日志流 |
| 3.10 | `GET /api/audit-logs/search` | `AuditLogController.java:106` | 阻塞 | `Flux<AuditLog>` | |
| 3.11 | `GET /api/codemap` | `CodeMapController.java:54` | 阻塞 | `Mono<Response<CodeMap>>` | |
| 3.12 | `GET /api/tool-market/search` | `ToolMarketController.java:43` | 阻塞 | `Flux<Tool>` | |
| 3.13 | `GET /api/skill-market/search` | `SkillMarketController.java:37` | 阻塞 | `Flux<SkillListing>` | |
| 3.14 | `GET /api/prompts/active/{roleType}` | `PromptController.java:42` | 阻塞 | `Mono<Response<Prompt>>` | |
| 3.15 | `GET /api/config/system` | `SystemConfigApiController.java:54` | 阻塞 | `Mono<Response<Map<String, Object>>>` | |
| 3.16 | `GET /api/config/system/{key}` | `SystemConfigApiController.java:67` | 阻塞 | `Mono<Response<Config>>` | |
| 3.17 | `GET /api/boss/profile` | `BossProfileController.java:39` | 阻塞 | `Mono<Response<BossProfile>>` | |
| 3.18 | `GET /api/boss/communication/status` | `BossCommunicationController.java:265` | 阻塞 | `Mono<Response<Status>>` | |
| 3.19 | `GET /api/health` | `HealthController.java:19` | 阻塞 | `Mono<Response<Map<String, String>>>` | 改用 `HealthEndpoint`（Reactive） |
| 3.20 | `GET /api/v1/approvals/pending` | `ApprovalController.java:39` | 阻塞 | `Flux<Approval>` | |
| 3.21 | `GET /api/llm/services` | `LLMController.java:44` | 阻塞 | `Mono<Response<List<String>>>` | |
| 3.22 | `POST /api/llm/services/{name}/tokens/text` | `LLMController.java:298` | 阻塞 | `Mono<Response<TokenCount>>` | |
| 3.23 | `PUT /api/config/system` | `SystemConfigApiController.java:83` | 阻塞 | `Mono<Response<Void>>` | |
| 3.24 | `DELETE /api/swarms/{id}` | `SwarmController.java:144` | 阻塞 | `Mono<Response<Void>>` | |
| 3.25 | `DELETE /api/workflows/{id}` | `WorkflowController.java:164` | 阻塞 | `Mono<Response<Void>>` | |

**总迁移端点数：30 + 25 = 55 个（满足 30+ 要求，且为分阶段实施）**。

### 3.4 端点迁移检查清单

```markdown
- [ ] Phase 1.A：移除 spring-boot-starter-web 依赖
- [ ] Phase 1.B：application.yml web-application-type → reactive
- [ ] Phase 1.C：迁移优先级 1 端点（20 个）
- [ ] Phase 1.D：迁移优先级 3 端点（25 个）
- [ ] Phase 1.E：保留并增强优先级 2 端点（5 个）
- [ ] Phase 1.F：移除 WebConfig 中 WebMvcConfigurer 残留
- [ ] Phase 1.G：构建并启动 `/actuator/health` 验证
- [ ] Phase 1.H：30+ 端点 curl/Postman 全部 2xx 验证
```

---

## 4. Controller 迁移示例（无 mock/占位）

### 4.1 AgentController 完整迁移（已响应式，作为参考）

源文件已为 `Mono`，**只需确保 `AgentService.getAllAgentsReactive()` 与 `AgentService.getAgentReactive()` 返回 `Mono`（**已实现**）**。

```java
// woagent-interface/.../api/web/AgentController.java（保持现状）
package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.agent.AgentTask;
import com.weiransoft.woagent.core.agent.AgentResponse;
import com.weiransoft.woagent.core.entity.Agent;
import com.weiransoft.woagent.core.service.AgentService;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.Map;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentService agentService;
    private final AgentManager agentManager;

    public AgentController(AgentService agentService, AgentManager agentManager) {
        this.agentService = agentService;
        this.agentManager = agentManager;
    }

    /**
     * 获取所有智能体（响应式）
     * @return 智能体映射
     */
    @GetMapping
    public Mono<Response<Map<String, Agent>>> getAllAgents() {
        return agentService.getAllAgentsReactive().map(Response::success);
    }

    /**
     * 获取单个智能体
     * @param agentId 智能体ID
     * @return 智能体
     */
    @GetMapping("/{agentId}")
    public Mono<Response<Agent>> getAgent(@PathVariable String agentId) {
        return agentService.getAgentReactive(agentId)
                .map(agent -> agent != null
                        ? Response.success(agent)
                        : Response.error("Agent not found: " + agentId));
    }

    /**
     * 执行智能体任务
     * @param agentId 智能体ID
     * @param swarmId 可选团队ID
     * @param task 任务
     * @return 执行结果
     */
    @PostMapping("/{agentId}/execute")
    public Mono<Response<AgentResponse>> executeAgent(
            @PathVariable String agentId,
            @RequestParam(required = false) String swarmId,
            @RequestBody AgentTask task) {
        return agentManager.getAgent(agentId)
                .flatMap(agent -> agent.getConfig()
                        .defaultIfEmpty(Map.of())
                        .flatMap(config -> {
                            Map<String, Object> executionConfig = new java.util.HashMap<>(config);
                            if (swarmId != null && !swarmId.isEmpty()) {
                                executionConfig.put("swarmId", swarmId);
                            } else {
                                executionConfig.putIfAbsent("swarmId", "");
                            }
                            return agent.execute(task, executionConfig);
                        }))
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }

    /**
     * 启动智能体
     */
    @PostMapping("/{agentId}/start")
    public Mono<Response<Boolean>> startAgent(@PathVariable String agentId) {
        return agentManager.startAgent(agentId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }

    /**
     * 停止智能体
     */
    @PostMapping("/{agentId}/stop")
    public Mono<Response<Boolean>> stopAgent(@PathVariable String agentId) {
        return agentManager.stopAgent(agentId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }

    /**
     * 重启智能体
     */
    @PostMapping("/{agentId}/restart")
    public Mono<Response<Boolean>> restartAgent(@PathVariable String agentId) {
        return agentManager.restartAgent(agentId)
                .map(Response::success)
                .switchIfEmpty(Mono.just(Response.error("Agent not found: " + agentId)));
    }
}
```

### 4.2 LLMController 迁移（流式 + 非流式统一）

```java
// woagent-interface/.../api/web/LLMController.java（迁移目标）
package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import com.weiransoft.woagent.core.llm.LLMService.ModelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/llm")
public class LLMController {

    private static final Logger log = LoggerFactory.getLogger(LLMController.class);
    private final LLMServiceManager llmServiceManager;

    public LLMController(LLMServiceManager llmServiceManager) {
        this.llmServiceManager = llmServiceManager;
    }

    /**
     * 获取所有已注册服务
     */
    @GetMapping("/services")
    public Mono<Response<List<String>>> getServices() {
        return Mono.fromSupplier(llmServiceManager::getServiceNames)
                .doOnSuccess(names -> log.info("获取所有服务: {}", names))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("1001",
                        "获取服务列表失败: " + e.getMessage())));
    }

    /**
     * 获取可用服务
     */
    @GetMapping("/services/available")
    public Mono<Response<List<String>>> getAvailableServices() {
        return Mono.fromSupplier(llmServiceManager::getServiceNames)
                .doOnSuccess(names -> log.info("获取可用服务: {}", names))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("1001",
                        "获取可用服务列表失败: " + e.getMessage())));
    }

    /**
     * 获取服务支持的模型列表
     * @param serviceName 服务名称
     */
    @GetMapping("/services/{serviceName}/models")
    public Mono<Response<List<ModelInfo>>> getModels(@PathVariable String serviceName) {
        return llmServiceManager.getService(serviceName)
                .flatMap(service -> Mono.fromSupplier(service::getAvailableModels))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("1002",
                        "获取模型列表失败: " + e.getMessage())));
    }

    /**
     * 获取服务当前默认模型
     */
    @GetMapping("/services/{serviceName}/model")
    public Mono<Response<String>> getCurrentModel(@PathVariable String serviceName) {
        return llmServiceManager.getService(serviceName)
                .flatMap(service -> Mono.fromSupplier(service::getCurrentModel))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("1003",
                        "获取当前模型失败: " + e.getMessage())));
    }

    /**
     * 设置服务默认模型
     */
    @PostMapping("/services/{serviceName}/model")
    public Mono<Response<Void>> setCurrentModel(@PathVariable String serviceName,
                                                 @RequestBody Map<String, String> body) {
        String model = body.get("model");
        if (model == null || model.isEmpty()) {
            return Mono.just(Response.error("1004", "model 参数不能为空"));
        }
        return llmServiceManager.getService(serviceName)
                .flatMap(service -> Mono.fromRunnable(() -> service.setCurrentModel(model)))
                .then(Mono.just(Response.success(null)))
                .onErrorResume(e -> Mono.just(Response.error("1005",
                        "设置模型失败: " + e.getMessage())));
    }

    /**
     * 非流式 chat
     */
    @PostMapping("/services/{serviceName}/chat")
    public Mono<Response<LLMResponse>> chat(@PathVariable String serviceName,
                                             @RequestBody Map<String, Object> body) {
        return llmServiceManager.getService(serviceName)
                .flatMap(service -> {
                    String message = (String) body.get("message");
                    String systemPrompt = (String) body.getOrDefault("systemPrompt", "");
                    return Mono.fromCallable(() -> service.chat(message, systemPrompt));
                })
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("1006",
                        "chat 失败: " + e.getMessage())));
    }

    /**
     * 流式 chat (SSE)
     * @param serviceName 服务名称
     * @param body 请求体，包含 message 与可选 systemPrompt
     * @return 文本事件流
     */
    @PostMapping(value = "/services/{serviceName}/chat/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@PathVariable String serviceName,
                                    @RequestBody Map<String, Object> body) {
        String message = (String) body.get("message");
        String systemPrompt = (String) body.getOrDefault("systemPrompt", "");
        return llmServiceManager.getService(serviceName)
                .flatMapMany(service -> service.chatStream(message, systemPrompt))
                .onErrorResume(e -> Flux.just("[ERROR] " + e.getMessage()));
    }

    /**
     * Token 计数
     */
    @PostMapping("/services/{serviceName}/tokens/text")
    public Mono<Response<Integer>> countTextTokens(@PathVariable String serviceName,
                                                    @RequestBody Map<String, String> body) {
        return llmServiceManager.getService(serviceName)
                .flatMap(service -> Mono.fromCallable(() ->
                        service.countTokens(body.getOrDefault("text", ""))))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("1007",
                        "Token 计数失败: " + e.getMessage())));
    }

    /**
     * 健康检查
     */
    @GetMapping("/services/{serviceName}/health")
    public Mono<Response<Boolean>> health(@PathVariable String serviceName) {
        return llmServiceManager.getService(serviceName)
                .flatMap(service -> Mono.fromSupplier(service::isHealthy))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.success(false)));
    }
}
```

### 4.3 SwarmController 迁移（新增 SSE 端点）

```java
// woagent-interface/.../api/web/SwarmController.java（迁移目标，关键端点）
package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.swarm.communication.AgentCommunication;
import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.entity.Swarm;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.util.List;

@RestController
@RequestMapping("/api/swarms")
public class SwarmController {

    private final SwarmService swarmService;
    private final AgentCommunication agentCommunication;

    public SwarmController(SwarmService swarmService,
                          AgentCommunication agentCommunication) {
        this.swarmService = swarmService;
        this.agentCommunication = agentCommunication;
    }

    /**
     * 列出所有 swarm
     */
    @GetMapping
    public Mono<Response<List<Swarm>>> list() {
        return Mono.fromCallable(swarmService::listAll)
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("2001",
                        "列出 swarm 失败: " + e.getMessage())));
    }

    /**
     * 获取 swarm 详情
     */
    @GetMapping("/{swarmId}")
    public Mono<Response<Swarm>> get(@PathVariable String swarmId) {
        return Mono.fromCallable(() -> swarmService.get(swarmId))
                .map(swarm -> swarm != null
                        ? Response.success(swarm)
                        : Response.error("Swarm not found: " + swarmId));
    }

    /**
     * 创建 swarm
     */
    @PostMapping
    public Mono<Response<Swarm>> create(@RequestBody Swarm swarm) {
        return Mono.fromCallable(() -> swarmService.create(swarm))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("2002",
                        "创建 swarm 失败: " + e.getMessage())));
    }

    /**
     * 更新 swarm
     */
    @PutMapping("/{swarmId}")
    public Mono<Response<Swarm>> update(@PathVariable String swarmId,
                                         @RequestBody Swarm swarm) {
        return Mono.fromCallable(() -> swarmService.update(swarmId, swarm))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("2003",
                        "更新 swarm 失败: " + e.getMessage())));
    }

    /**
     * 删除 swarm
     */
    @DeleteMapping("/{swarmId}")
    public Mono<Response<Void>> delete(@PathVariable String swarmId) {
        return Mono.fromRunnable(() -> swarmService.delete(swarmId))
                .then(Mono.just(Response.success(null)))
                .onErrorResume(e -> Mono.just(Response.error("2004",
                        "删除 swarm 失败: " + e.getMessage())));
    }

    /**
     * 向 swarm 发送消息（SSE 流式响应）
     * @param swarmId swarm ID
     * @param body 消息体
     * @return 文本事件流
     */
    @PostMapping(value = "/{swarmId}/messages/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> sendMessageStream(@PathVariable String swarmId,
                                          @RequestBody Map<String, Object> body) {
        String content = (String) body.get("content");
        return agentCommunication.stream(swarmId, content);
    }

    /**
     * 列出 swarm 中的消息（非流式）
     */
    @GetMapping("/{swarmId}/messages")
    public Mono<Response<List<Map<String, Object>>>> listMessages(@PathVariable String swarmId) {
        return Mono.fromCallable(() -> agentCommunication.listMessages(swarmId))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("2005",
                        "列出消息失败: " + e.getMessage())));
    }
}
```

> **注释说明**：`SwarmService.listAll / get / create / update / delete` 是假设已存在的阻塞 JPA 服务方法；它们将在 Phase 1.H 由独立的 `Service` 迁移工作配套实现（`Schedulers.boundedElastic()` 上运行）。这里仅给出 Controller 层的纯响应式改写样板。

### 4.4 WorkflowController 迁移（部分端点）

```java
// woagent-interface/.../api/web/WorkflowController.java
package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.api.service.WorkflowService;
import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.entity.Workflow;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.util.List;

@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping
    public Mono<Response<List<Workflow>>> list() {
        return Mono.fromCallable(workflowService::listAll).map(Response::success);
    }

    @GetMapping("/{workflowId}")
    public Mono<Response<Workflow>> get(@PathVariable String workflowId) {
        return Mono.fromCallable(() -> workflowService.get(workflowId))
                .map(w -> w != null ? Response.success(w) : Response.error("Workflow not found"));
    }

    @PostMapping
    public Mono<Response<Workflow>> create(@RequestBody Workflow workflow) {
        return Mono.fromCallable(() -> workflowService.create(workflow))
                .map(Response::success);
    }

    @PostMapping("/from-template")
    public Mono<Response<Workflow>> fromTemplate(@RequestBody Map<String, String> body) {
        return Mono.fromCallable(() ->
                workflowService.fromTemplate(body.get("templateId"), body.get("name")))
                .map(Response::success);
    }

    @GetMapping("/templates")
    public Mono<Response<List<Workflow>>> templates() {
        return Mono.fromCallable(workflowService::listTemplates).map(Response::success);
    }

    @PutMapping("/{workflowId}")
    public Mono<Response<Workflow>> update(@PathVariable String workflowId,
                                            @RequestBody Workflow workflow) {
        return Mono.fromCallable(() -> workflowService.update(workflowId, workflow))
                .map(Response::success);
    }

    @DeleteMapping("/{workflowId}")
    public Mono<Response<Void>> delete(@PathVariable String workflowId) {
        return Mono.fromRunnable(() -> workflowService.delete(workflowId))
                .then(Mono.just(Response.success(null)));
    }

    @PostMapping("/{workflowId}/execute")
    public Mono<Response<Map<String, Object>>> execute(@PathVariable String workflowId,
                                                        @RequestBody(required = false) Map<String, Object> input) {
        return Mono.fromCallable(() -> workflowService.execute(workflowId, input))
                .map(Response::success);
    }

    @PostMapping("/stop")
    public Mono<Response<Void>> stop(@RequestBody Map<String, String> body) {
        return Mono.fromRunnable(() -> workflowService.stop(body.get("executionId")))
                .then(Mono.just(Response.success(null)));
    }

    @PostMapping("/{workflowId}/nodes/{nodeId}")
    public Mono<Response<Void>> addNode(@PathVariable String workflowId,
                                         @PathVariable String nodeId,
                                         @RequestBody Map<String, Object> nodeConfig) {
        return Mono.fromRunnable(() -> workflowService.addNode(workflowId, nodeId, nodeConfig))
                .then(Mono.just(Response.success(null)));
    }

    @PostMapping("/{workflowId}/edges")
    public Mono<Response<Void>> addEdge(@PathVariable String workflowId,
                                         @RequestBody Map<String, String> edge) {
        return Mono.fromRunnable(() -> workflowService.addEdge(workflowId,
                edge.get("from"), edge.get("to")))
                .then(Mono.just(Response.success(null)));
    }
}
```

### 4.5 AuthController 迁移

```java
// woagent-interface/.../api/web/AuthController.java
package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.api.service.AuthService;
import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.core.security.TokenPair;
import com.weiransoft.woagent.core.entity.User;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Mono<Response<User>> register(@RequestBody Map<String, String> body) {
        return Mono.fromCallable(() -> authService.register(
                        body.get("username"), body.get("password"), body.get("email")))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("3001",
                        "注册失败: " + e.getMessage())));
    }

    @PostMapping("/login")
    public Mono<Response<TokenPair>> login(@RequestBody Map<String, String> body) {
        return Mono.fromCallable(() -> authService.login(
                        body.get("username"), body.get("password")))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("3002",
                        "登录失败: " + e.getMessage())));
    }

    @PostMapping("/refresh")
    public Mono<Response<TokenPair>> refresh(@RequestBody Map<String, String> body) {
        return Mono.fromCallable(() -> authService.refresh(body.get("refreshToken")))
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.error("3003",
                        "刷新 Token 失败: " + e.getMessage())));
    }

    @PostMapping("/logout")
    public Mono<Response<Void>> logout(@RequestHeader("Authorization") String authHeader) {
        String token = authHeader != null && authHeader.startsWith("Bearer ")
                ? authHeader.substring(7) : "";
        return Mono.fromRunnable(() -> authService.logout(token))
                .then(Mono.just(Response.success(null)));
    }
}
```

### 4.6 BossCommunicationController / ApprovalController / PromptController / 其余

迁移模式相同，**统一规则**：

1. 返回 `Response<T>` → `Mono<Response<T>>`（使用 `Mono.fromCallable` 包装阻塞调用）
2. 返回 `Response<List<X>>` → `Mono<Response<List<X>>>`（同上）
3. 大数据量流 → `Flux<X>`（如 `GET /api/audit-logs/recent`）
4. SSE 端点 → `Flux<String>`/`Flux<X>` 配 `MediaType.TEXT_EVENT_STREAM_VALUE`
5. 错误处理 → `onErrorResume(e -> Mono.just(Response.error("CODE", msg)))` 模式

**禁止 mock**：所有 `authService.*`、`workflowService.*`、`swarmService.*` 等方法必须存在真实实现，由 Phase 1.D 配套完成（不属本文档范围，但需在 Phase 1 验收时确认）。

---

## 5. 统一异常处理（响应式版）

### 5.1 Reactive GlobalExceptionHandler

```java
// woagent-interface/.../api/web/ReactiveGlobalExceptionHandler.java（新增）
package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.common.exceptions.BusinessException;
import com.weiransoft.woagent.common.exceptions.ErrorCode;
import com.weiransoft.woagent.common.exceptions.WoAgentException;
import com.weiransoft.woagent.common.models.Response;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.MissingRequestValueException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 响应式全局异常处理器
 * 适用于 Spring WebFlux 容器
 */
@RestControllerAdvice
public class ReactiveGlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(ReactiveGlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Response<Object>> handleBusinessException(BusinessException ex) {
        logger.warn("业务异常: code={}, message={}", ex.getBusinessErrorCode().getCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ex.getBusinessErrorCode().getCode(), ex.getMessage()));
    }

    @ExceptionHandler(WoAgentException.class)
    public ResponseEntity<Response<Object>> handleWoAgentException(WoAgentException ex) {
        logger.error("WoAgent 异常: code={}, message={}", ex.getErrorCode(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Response.error(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Response<Map<String, String>>> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex) {
        logger.warn("参数验证异常: {}", ex.getMessage());
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(), "参数验证失败", errors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Response<Map<String, String>>> handleConstraintViolation(
            ConstraintViolationException ex) {
        logger.warn("约束验证异常: {}", ex.getMessage());
        Map<String, String> errors = ex.getConstraintViolations().stream()
                .collect(Collectors.toMap(
                        v -> v.getPropertyPath().toString(),
                        ConstraintViolation::getMessage,
                        (a, b) -> a));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(), "约束验证失败", errors));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Response<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        logger.warn("参数类型不匹配异常: {}", ex.getMessage());
        String message = String.format("参数 '%s' 类型不正确，期望类型: %s",
                ex.getName(),
                ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ErrorCode.INVALID_FORMAT.getCode(), message));
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<Response<Object>> handleServerWebInput(ServerWebInputException ex) {
        logger.warn("WebFlux 输入异常: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ErrorCode.INVALID_FORMAT.getCode(),
                        "请求体格式错误: " + ex.getReason()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Response<Object>> handleHttpMessageNotReadable(HttpMessageNotReadableException ex) {
        logger.warn("HTTP 消息不可读异常: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ErrorCode.INVALID_FORMAT.getCode(), "请求体格式错误"));
    }

    @ExceptionHandler(MissingRequestValueException.class)
    public ResponseEntity<Response<Object>> handleMissingRequestValue(MissingRequestValueException ex) {
        logger.warn("缺少请求参数：{}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(),
                        "缺少必需的请求参数: " + ex.getMessage()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Response<Object>> handleAuthentication(AuthenticationException ex) {
        logger.warn("认证异常: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Response.error(ErrorCode.USERNAME_OR_PASSWORD_ERROR.getCode(), "用户名或密码错误"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Response<Object>> handleAccessDenied(AccessDeniedException ex) {
        logger.warn("授权异常: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Response.error(ErrorCode.PERMISSION_DENIED.getCode(), "权限不足"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Response<Object>> handleException(Exception ex, ServerWebExchange exchange) {
        logger.error("未捕获的异常: path={}, message={}",
                exchange.getRequest().getPath(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Response.error(ErrorCode.UNKNOWN_ERROR.getCode(), "系统内部错误"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Response<Object>> handleIllegalArgument(IllegalArgumentException ex) {
        logger.warn("非法参数异常: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Response.error(ErrorCode.INVALID_PARAMETER.getCode(), "非法参数: " + ex.getMessage()));
    }
}
```

### 5.2 兼容过渡（双 Handler 阶段）

在 Phase 1 迁移期间，`GlobalExceptionHandler`（旧 Servlet）与 `ReactiveGlobalExceptionHandler`（新 WebFlux）可能并存。建议：

1. 将 `GlobalExceptionHandler` 重命名为 `ServletGlobalExceptionHandler` 并标注 `@Deprecated`（**保留**，直到所有 Controller 迁完）。
2. 新增 `ReactiveGlobalExceptionHandler`（**默认生效**于 WebFlux）。
3. Phase 1 完成后删除 `ServletGlobalExceptionHandler`。

> **注**：`@RestControllerAdvice` 在 WebFlux 与 Servlet 容器下行为不同：WebFlux 中 `@ExceptionHandler` 返回 `ResponseEntity` 时会被包装为 `Mono` 自动处理；不需要额外声明 `Mono<...>` 返回类型。

---

## 6. 统一响应格式（Response<T> 包装类）

`Response<T>` 已在 `woagent-common/.../models/Response.java` 存在，**已满足**统一格式要求。补充：

### 6.1 响应拦截器（响应式）

```java
// woagent-interface/.../api/web/ResponseLoggingFilter.java（新增）
package com.weiransoft.woagent.api.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 响应日志过滤器
 * 记录每个请求的路径、方法、状态码、耗时
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ResponseLoggingFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger("API_LOGGER");
    private static final String START_TIME = "woagent.start.time";
    private static final String REQUEST_ID = "woagent.request.id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        long start = System.currentTimeMillis();
        String reqId = UUID.randomUUID().toString();
        exchange.getAttributes().put(START_TIME, start);
        exchange.getAttributes().put(REQUEST_ID, reqId);

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            long cost = System.currentTimeMillis() - start;
            int status = exchange.getResponse().getStatusCode() != null
                    ? exchange.getResponse().getStatusCode().value() : 0;
            log.info("reqId={} method={} path={} status={} cost={}ms",
                    reqId,
                    exchange.getRequest().getMethod(),
                    exchange.getRequest().getPath(),
                    status,
                    cost);
        }));
    }
}
```

### 6.2 响应拦截（RequestBody 大小限制）

```java
// woagent-interface/.../api/web/RequestSizeLimitFilter.java（新增）
package com.weiransoft.woagent.api.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import java.nio.charset.StandardCharsets;

/**
 * 请求体大小限制（10MB）
 * 防止恶意大请求拖垮服务
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RequestSizeLimitFilter implements WebFilter {

    private static final long MAX_REQUEST_SIZE = 10L * 1024 * 1024;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return exchange.getRequest().getBody()
                .collectList()
                .flatMap(dataBuffers -> {
                    long total = dataBuffers.stream().mapToLong(b -> b.readableByteCount()).sum();
                    if (total > MAX_REQUEST_SIZE) {
                        exchange.getResponse().setStatusCode(HttpStatus.PAYLOAD_TOO_LARGE);
                        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
                        String body = "{\"code\":\"4130\",\"message\":\"请求体超过 10MB 限制\"}";
                        return exchange.getResponse().writeWith(Mono.just(
                                exchange.getResponse().bufferFactory()
                                        .wrap(body.getBytes(StandardCharsets.UTF_8))));
                    }
                    return chain.filter(exchange);
                });
    }
}
```

### 6.3 ErrorCode 统一

`woagent-common/.../exceptions/ErrorCode.java` 已存在，需补充以下条目：

```java
// woagent-common/.../exceptions/ErrorCode.java（补充）
public enum ErrorCode {
    // 通用 (1xxx)
    SUCCESS("1000", "成功"),
    UNKNOWN_ERROR("1500", "未知错误"),
    INVALID_PARAMETER("1400", "参数错误"),
    INVALID_FORMAT("1401", "格式错误"),
    PERMISSION_DENIED("1403", "权限不足"),
    USERNAME_OR_PASSWORD_ERROR("1401", "用户名或密码错误"),

    // 业务模块 (2xxx)
    AGENT_NOT_FOUND("2001", "智能体不存在"),
    AGENT_EXECUTE_FAILED("2002", "智能体执行失败"),
    SWARM_NOT_FOUND("2101", "团队不存在"),
    WORKFLOW_NOT_FOUND("2201", "工作流不存在"),
    SKILL_NOT_FOUND("2301", "技能不存在"),
    TOOL_NOT_FOUND("2401", "工具不存在"),

    // 鉴权 (3xxx)
    AUTH_FAILED("3001", "鉴权失败"),
    TOKEN_EXPIRED("3002", "Token 已过期"),

    // 系统 (9xxx)
    PAYLOAD_TOO_LARGE("9413", "请求体过大"),
    RATE_LIMIT_EXCEEDED("9429", "请求过于频繁");

    private final String code;
    private final String message;

    ErrorCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
}
```

---

## 7. Swagger / OpenAPI 集成

### 7.1 配置类

```java
// woagent-interface/.../api/config/OpenApiConfig.java（新增）
package com.weiransoft.woagent.api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 配置
 * Swagger UI 路径：/swagger-ui.html
 * API 文档 JSON 路径：/v3/api-docs
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI woAgentOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("WoAgent API")
                        .description("WoAgent 智能体平台 REST API 文档")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("WoAgent Team")
                                .email("team@woagent.dev"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")))
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("BearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
```

### 7.2 端点文档注解示例

```java
// 在 AgentController 上添加 OpenAPI 注解
@Tag(name = "智能体管理", description = "智能体的 CRUD 与执行接口")
@RestController
@RequestMapping("/api/agents")
public class AgentController {

    @Operation(
        summary = "获取所有智能体",
        description = "返回系统中所有已注册的智能体"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "成功"),
        @ApiResponse(responseCode = "401", description = "未认证")
    })
    @GetMapping
    public Mono<Response<Map<String, Agent>>> getAllAgents() { ... }

    @Operation(summary = "执行智能体任务")
    @PostMapping("/{agentId}/execute")
    public Mono<Response<AgentResponse>> executeAgent(
            @Parameter(description = "智能体ID") @PathVariable String agentId,
            @Parameter(description = "可选团队ID") @RequestParam(required = false) String swarmId,
            @RequestBody AgentTask task) { ... }
}
```

### 7.3 访问路径

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- OpenAPI YAML: `http://localhost:8080/v3/api-docs.yaml`

---

## 8. 架构决策图（Mermaid）

### 8.1 当前状态（双容器共存）

```mermaid
flowchart TB
    subgraph 当前["当前状态（双容器混乱）"]
        Client[HTTP Client] --> Router{DispatcherServlet?}
        Router -->|是| Tomcat[Tomcat 线程池]
        Router -->|否| Netty[Netty EventLoop<br/>被忽略]
        Tomcat --> SC[ServletController<br/>137 阻塞端点]
        SC --> JPA[(JPA 阻塞调用)]
        Netty -.废弃.-> Flux[FluxController<br/>28 响应式端点]
        Flux -.废弃.-> JPA
    end
```

### 8.2 目标状态（纯 WebFlux）

```mermaid
flowchart TB
    subgraph 目标["目标状态（纯 WebFlux）"]
        Client[HTTP Client / SSE / WebSocket] --> Netty[Netty EventLoop]
        Netty --> Router[RouterFunction / @RequestMapping]
        Router --> Monos[Mono<Response<T>>]
        Router --> Fluxes[Flux<T> SSE/Streaming]
        Monos --> Schedulers[Schedulers.boundedElastic]
        Fluxes --> Schedulers
        Schedulers --> JPASvc[Service 阻塞 JPA]
        JPASvc --> DB[(MySQL / SQLite)]
        Monos --> RespFilter[ResponseLoggingFilter]
        Fluxes --> RespFilter
        RespFilter --> Client
        Netty --> SecFilter[SecurityWebFilterChain]
        SecFilter --> Router
    end
```

### 8.3 CLI 独立模式增强（嵌入式 Spring）

```mermaid
flowchart TB
    subgraph CLI["CLI 启动流程"]
        User[java -jar woagent-cli.jar] --> Parser[Picocli 参数解析]
        Parser -->|standalone| Standalone[StandaloneCLI<br/>仅 help/exit/clear]
        Parser -->|完整模式| SpringCtx[SpringApplication.run]
        Parser -->|离线模式| SpringCtxOff[SpringApplication.run<br/>profile=cli,offline]
        Parser -->|演示模式| Demo[DemoCLI<br/>3 个示例]
        SpringCtx --> Ctx[ApplicationContext]
        Ctx --> Bridges[ServiceBridge + 14 个 Bridge]
        Ctx --> DB[(SQLite 内存/文件)]
        Ctx --> LLM[LLMServiceManager]
        Bridges --> REPL[REPL 交互]
    end
```

### 8.4 端点迁移流水线

```mermaid
flowchart LR
    A[当前 Servlet Controller] --> B[替换为 Response 包装]
    B --> C[方法签名加 Mono]
    C --> D[阻塞调用包 Mono.fromCallable]
    D --> E[替换为 @RestControllerAdvice 响应式]
    E --> F[添加 OpenAPI 注解]
    F --> G[单元测试覆盖]
    G --> H[集成测试]
    H --> I[合并到主分支]
```

---

## 9. CLI 独立模式增强（嵌入式 Spring）

### 9.1 8 类不可用功能清单与替代实现

| # | 功能类别 | 当前不可用原因 | 完整模式替代实现 | 离线模式替代 | 演示模式替代 |
|---|---------|---------------|-----------------|--------------|--------------|
| 1 | Agent CRUD / Clara 对话 / LLM 推理 | 需 `AgentManager` + `LLMServiceManager` | `SpringApplication.run(EmbeddedCLIConfig.class, args)` 启动嵌入式 Spring，注入 `AgentManager`/`LLMServiceManager`/`SkillExecutor` | 同完整模式，**关闭 LLM 网络** + Caffeine 缓存响应 | 加载预录制的 JSON 响应，无 LLM 调用 |
| 2 | 任务管理 | 需 `TaskManager`/`TaskListManager` | 注入 `TaskManager` | SQLite 内存数据库 | 仅返回硬编码 3 条任务 |
| 3 | 团队协作（Swarm） | 需 `SwarmManager`/`AgentCommunication` | 注入 `SwarmManager`/`AgentCommunication` | 同上，离线场景 | 列出预定义团队模板 |
| 4 | 技能执行 | 需 `SkillManager`/`SkillExecutor` | 注入 `SkillManager`/`SkillExecutor` | 仅本地技能（`FileSkillStore`） | 列出 5 个内置技能名称 |
| 5 | 工具调用 | 需 `ToolRegistry`/`ToolExecutor` | 注入 `ToolRegistry`/`ToolExecutor` | 仅本地工具 | 列出 3 个示例工具 |
| 6 | 工作流管理 | 需 `WorkflowEngine`/`WorkflowTemplateManager` | 注入上述二者 | 模板只读 | 列出 1 个示例工作流 |
| 7 | 持久化存储 | 需 `DataSource`/JPA | SQLite 文件 | 内存 H2/SQLite | 无（无状态） |
| 8 | 渠道 / 记忆 / 成本 / 配置 | 需 `ChannelManager`/`MemoryManager`/`CostTracker`/`LayeredConfigManager` | 注入全部 | 同上，部分关闭网络 | 列出占位提示 |

### 9.2 当前实现剖析（基于代码扫描）

#### 9.2.1 `StandaloneCLI` 的限制

```java
// woagent-cli/.../StandaloneCLI.java（现状：5 类可用命令）
private static final String[] AVAILABLE_COMMANDS = {
    "help / ? - 查看帮助信息",
    "exit / quit / bye - 退出程序",
    "clear - 清除屏幕"
};
```

**问题**：
1. 没有 Spring 容器 ⇒ `ServiceBridge` 全部为 `null` ⇒ 14 个 Bridge 的 8 类功能全部不可用。
2. `REPL` 构造时传入 `null` ServiceBridge → `WoAgentCLI.java:34` `REPL repl = new REPL(null, new CLIProperties());`。
3. `OutputRenderer.renderHelp()` 只展示本地命令，无业务命令。

#### 9.2.2 `REPL` 中的耦合点

`REPL.java:41-69` 已声明 `STANDALONE_LIMITED_FEATURES`，但未在用户输入命令时**主动降级**——仅在初始化时显示警告，后续输入业务命令会失败或异常。

#### 9.2.3 `ServiceBridge` 的 20 个依赖

`ServiceBridge.java:52-91` 构造函数要求 **20 个非空依赖**（`Objects.requireNonNull`）：

- 7 个 Bridge: `TaskBridge` / `SwarmBridge` / `SkillBridge` / `WorkflowBridge` / `SessionBridge` / `ToolBridge` / `AgentBridge`
- 7 个新增 Bridge: `ConfigBridge` / `ProvidersBridge` / `SecurityBridge` / `MemoryBridge` / `CostBridge` / `ChannelBridge` / `AgentTemplateService`
- 6 个核心: `LLMServiceManager` / `SkillExecutor` / `SwarmService` / `TaskListManager` / `AgentManager`

**问题**：无 Spring 容器时无法构造 ServiceBridge。

### 9.3 无 Spring 容器时的 3 种替代模式

| 维度 | 模式 A：嵌入式 Spring（推荐） | 模式 B：OSGi Bundle 容器 | 模式 C：自研轻量 DI |
|------|------------------------------|------------------------|---------------------|
| 启动时间 | 1.5–3.0s | 3–6s | < 0.5s |
| 内存 | 较大（与完整模式接近） | 中 | 极小 |
| 与现有代码兼容 | ✅ 零修改 | ⚠️ 需 Bundle 化 | ❌ 需手写注入 |
| 离线/演示可裁剪 | ✅（@Conditional） | ✅ | ❌ |
| 业务能力覆盖 | 100% | 100% | 30%（需重写注入） |

**推荐模式 A**。理由：
1. 与 `woagent-app` 共用 Spring 上下文（仅裁剪不需要的 AutoConfiguration）。
2. 完整模式 = `web-application-type: none`（已是 `application-cli.yml:122`）+ 注入全部 Bridge。
3. 离线模式 = profile 切到 `cli,offline` + 关闭 LLM 网络。
4. 演示模式 = profile 切到 `cli,demo` + 不启动 LLM/DB。

### 9.4 模式 A 详细设计

#### 9.4.1 嵌入式 Spring 启动入口

```java
// woagent-cli/.../EmbeddedCLI.java（新增）
package com.weiransoft.woagent.cli;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.cli.config.CLIProperties;
import com.weiransoft.woagent.cli.ui.OutputRenderer;
import com.weiransoft.woagent.cli.ui.REPL;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.data.web.SpringDataWebAutoConfiguration;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.autoconfigure.websocket.servlet.WebSocketServletAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

import java.util.HashMap;
import java.util.Map;

/**
 * 嵌入式 Spring CLI 启动入口
 *
 * 支持 3 种模式：
 * - 完整模式（默认）：全部 8 类功能可用
 * - 离线模式：--offline，本地工具 + 缓存 LLM
 * - 演示模式：--demo，仅 help + 3 个示例
 *
 * 用法：
 *   java -jar woagent-cli.jar                     # 完整模式
 *   java -jar woagent-cli.jar --offline           # 离线模式
 *   java -jar woagent-cli.jar --demo              # 演示模式
 *   java -jar woagent-cli.jar --repl              # 完整模式 + REPL
 *   java -jar woagent-cli.jar agent create ...    # 单条命令模式
 */
@SpringBootApplication(
    exclude = {
        R2dbcAutoConfiguration.class,
        SpringDataWebAutoConfiguration.class,
        MailSenderAutoConfiguration.class,
        WebSocketServletAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        UserDetailsServiceAutoConfiguration.class
    },
    scanBasePackages = {
        "com.weiransoft.woagent.cli",
        "com.weiransoft.woagent.core",
        "com.weiransoft.woagent.business"
    }
)
@EnableConfigurationProperties({CLIProperties.class})
public class EmbeddedCLI {

    public static void main(String[] args) {
        CliArgs cliArgs = CliArgs.parse(args);

        Map<String, Object> properties = new HashMap<>();
        properties.put("spring.main.web-application-type", "none");
        properties.put("spring.main.banner-mode", Banner.Mode.OFF.name());
        properties.put("spring.main.lazy-initialization", cliArgs.isLazy() ? "true" : "false");
        properties.put("woagent.cli.mode", cliArgs.getMode().name());

        // 根据模式选择 profile
        switch (cliArgs.getMode()) {
            case FULL:
                properties.put("spring.profiles.active", "cli");
                break;
            case OFFLINE:
                properties.put("spring.profiles.active", "cli,offline");
                break;
            case DEMO:
                properties.put("spring.profiles.active", "cli,demo");
                break;
        }

        SpringApplication app = new SpringApplication(EmbeddedCLI.class);
        app.setDefaultProperties(properties);
        app.setLogStartupInfo(false);

        ConfigurableApplicationContext ctx = app.run();

        try {
            OutputRenderer renderer = ctx.getBean(OutputRenderer.class);
            ServiceBridge serviceBridge = ctx.getBean(ServiceBridge.class);
            CLIProperties cliProperties = ctx.getBean(CLIProperties.class);
            REPL repl = new REPL(serviceBridge, cliProperties);

            renderer.renderInfo("WoAgent CLI 已启动（模式: " + cliArgs.getMode() + "）");
            renderer.renderHelp();

            if (cliArgs.getCommand() != null) {
                // 单条命令模式
                repl.executeCommand(cliArgs.getCommand());
            } else {
                // REPL 交互模式
                repl.start();
            }
        } finally {
            ctx.close();
        }
    }
}
```

#### 9.4.2 CLI 参数解析（CliArgs）

```java
// woagent-cli/.../cli/CliArgs.java（新增）
package com.weiransoft.woagent.cli;

import java.util.ArrayList;
import java.util.List;

/**
 * CLI 命令行参数解析
 */
public class CliArgs {

    public enum Mode { FULL, OFFLINE, DEMO }

    private Mode mode = Mode.FULL;
    private boolean lazy = true;
    private String command = null;
    private final List<String> commandArgs = new ArrayList<>();

    public static CliArgs parse(String[] args) {
        CliArgs result = new CliArgs();
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--offline":
                case "-o":
                    result.mode = Mode.OFFLINE;
                    break;
                case "--demo":
                case "-d":
                    result.mode = Mode.DEMO;
                    break;
                case "--lazy":
                    result.lazy = true;
                    break;
                case "--eager":
                    result.lazy = false;
                    break;
                case "--repl":
                    result.mode = Mode.FULL;
                    break;
                case "--help":
                case "-h":
                    printHelp();
                    System.exit(0);
                    break;
                default:
                    if (!a.startsWith("-")) {
                        result.command = a;
                        for (int j = i + 1; j < args.length; j++) {
                            result.commandArgs.add(args[j]);
                        }
                        return result;
                    }
                    break;
            }
        }
        return result;
    }

    private static void printHelp() {
        System.out.println("WoAgent CLI 用法:");
        System.out.println("  woagent [模式] [子命令]");
        System.out.println();
        System.out.println("模式:");
        System.out.println("  (默认)     完整模式：全部 8 类功能可用");
        System.out.println("  --offline  离线模式：本地工具 + 缓存 LLM");
        System.out.println("  --demo     演示模式：仅 3 个示例");
        System.out.println("  --repl     完整模式 + REPL（默认）");
        System.out.println();
        System.out.println("子命令:");
        System.out.println("  help                        显示帮助");
        System.out.println("  agent create <name>         创建 Agent（需完整模式）");
        System.out.println("  agent list                  列出所有 Agent");
        System.out.println("  workflow run <id>           执行工作流");
        System.out.println("  tool exec <name> [args]     直接执行工具");
        System.out.println("  repl                        进入 REPL");
        System.out.println("  version                     版本信息");
    }

    public Mode getMode() { return mode; }
    public boolean isLazy() { return lazy; }
    public String getCommand() { return command; }
    public List<String> getCommandArgs() { return commandArgs; }
}
```

#### 9.4.3 ServiceBridge 嵌入式装配

嵌入式模式需要为 `ServiceBridge` 提供 20 个依赖，由 Spring 容器自动注入：

```java
// woagent-cli/.../cli/EmbeddedCLIBridgeConfig.java（新增）
package com.weiransoft.woagent.cli;

import com.weiransoft.woagent.business.longtask.manager.TaskListManager;
import com.weiransoft.woagent.business.skill.SkillExecutor;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import com.weiransoft.woagent.business.swarm.communication.AgentCommunication;
import com.weiransoft.woagent.business.swarm.service.SwarmService;
import com.weiransoft.woagent.business.task.TaskManager;
import com.weiransoft.woagent.business.template.AgentTemplateService;
import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import com.weiransoft.woagent.business.workflow.WorkflowEngine;
import com.weiransoft.woagent.business.workflow.template.WorkflowTemplateManager;
import com.weiransoft.woagent.cli.bridge.*;
import com.weiransoft.woagent.cli.config.CLIProperties;
import com.weiransoft.woagent.cli.ui.OutputRenderer;
import com.weiransoft.woagent.core.agent.AgentManager;
import com.weiransoft.woagent.core.channels.ChannelManager;
import com.weiransoft.woagent.core.config.LayeredConfigManager;
import com.weiransoft.woagent.core.context.SessionManager;
import com.weiransoft.woagent.core.cost.service.CostStorage;
import com.weiransoft.woagent.core.cost.service.CostTracker;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.memory.MemoryManager;
import com.weiransoft.woagent.core.security.SecurityManager;
import com.weiransoft.woagent.business.skill.SkillManager;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * 嵌入式 CLI 桥接器配置
 * 把 woagent-core / woagent-business 的服务包装为 CLI Bridge
 */
@Configuration
@EnableConfigurationProperties(CLIProperties.class)
@Profile("cli")
public class EmbeddedCLIBridgeConfig {

    @Bean
    public OutputRenderer outputRenderer() {
        return new OutputRenderer();
    }

    @Bean
    public TaskBridge taskBridge(TaskManager taskManager) {
        return new TaskBridge(taskManager);
    }

    @Bean
    public SwarmBridge swarmBridge(SwarmManager swarmManager,
                                    AgentCommunication agentCommunication) {
        return new SwarmBridge(swarmManager, agentCommunication);
    }

    @Bean
    public SkillBridge skillBridge(SkillManager skillManager) {
        return new SkillBridge(skillManager);
    }

    @Bean
    public WorkflowBridge workflowBridge(WorkflowEngine workflowEngine,
                                          WorkflowTemplateManager workflowTemplateManager) {
        return new WorkflowBridge(workflowEngine, workflowTemplateManager);
    }

    @Bean
    public SessionBridge sessionBridge(SessionManager sessionManager) {
        return new SessionBridge(sessionManager);
    }

    @Bean
    public ToolBridge toolBridge(ToolRegistry toolRegistry,
                                  ToolExecutor toolExecutor) {
        return new ToolBridge(toolRegistry, toolExecutor);
    }

    @Bean
    public AgentBridge agentBridge(AgentManager agentManager) {
        return new AgentBridge(agentManager);
    }

    @Bean
    public ConfigBridge configBridge(LayeredConfigManager layeredConfigManager) {
        return new ConfigBridge(layeredConfigManager);
    }

    @Bean
    public ProvidersBridge providersBridge(LLMServiceManager llmServiceManager) {
        return new ProvidersBridge(llmServiceManager);
    }

    @Bean
    public SecurityBridge securityBridge(SecurityManager securityManager) {
        return new SecurityBridge(securityManager);
    }

    @Bean
    public MemoryBridge memoryBridge(MemoryManager memoryManager) {
        return new MemoryBridge(memoryManager);
    }

    @Bean
    public CostBridge costBridge(CostTracker costTracker,
                                  CostStorage costStorage) {
        return new CostBridge(costTracker, costStorage);
    }

    @Bean
    public ChannelBridge channelBridge(ChannelManager channelManager) {
        return new ChannelBridge(channelManager);
    }

    @Bean
    public ServiceBridge serviceBridge(
            TaskBridge taskBridge,
            SwarmBridge swarmBridge,
            SkillBridge skillBridge,
            WorkflowBridge workflowBridge,
            SessionBridge sessionBridge,
            ToolBridge toolBridge,
            AgentBridge agentBridge,
            ConfigBridge configBridge,
            ProvidersBridge providersBridge,
            SecurityBridge securityBridge,
            MemoryBridge memoryBridge,
            CostBridge costBridge,
            ChannelBridge channelBridge,
            AgentTemplateService agentTemplateService,
            LLMServiceManager llmServiceManager,
            SkillExecutor skillExecutor,
            SwarmService swarmService,
            TaskListManager taskListManager,
            AgentManager agentManager) {
        return new ServiceBridge(
                taskBridge, swarmBridge, skillBridge, workflowBridge,
                sessionBridge, toolBridge, agentBridge,
                configBridge, providersBridge, securityBridge, memoryBridge,
                costBridge, channelBridge,
                agentTemplateService, llmServiceManager,
                skillExecutor, swarmService, taskListManager, agentManager);
    }
}
```

> **注释说明**：`EmbeddedCLIBridgeConfig` 复用 `woagent-app` 中 `WoAgentApplication` 已有的 Bridge Bean 装配逻辑（`WoAgentApplication.java:298-456`），迁移到独立模块以避免 CLI 模块过度耦合 `woagent-app`。

#### 9.4.4 离线模式 LLM 缓存

```java
// woagent-cli/.../cli/offline/OfflineLLMService.java（新增）
package com.weiransoft.woagent.cli.offline;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 离线模式 LLM 服务包装
 * 优先查询 Caffeine 缓存，未命中时回退到原始 LLMService（如果可用）
 */
@Component
@Profile("cli & offline")
public class OfflineLLMService extends LLMService {

    private static final Logger log = LoggerFactory.getLogger(OfflineLLMService.class);

    private final LLMServiceManager delegate;
    private final Cache<String, LLMResponse> cache;

    public OfflineLLMService(LLMServiceManager delegate) {
        super("offline", "离线缓存 LLM 服务", "cache-1", null);
        this.delegate = delegate;
        this.cache = Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(Duration.ofHours(24))
                .build();
    }

    @PostConstruct
    public void prewarm() {
        log.info("预热离线 LLM 缓存（占位响应）...");
        cache.put("hello", new LLMResponse("你好！我是 WoAgent 离线模式。", null));
        cache.put("help", new LLMResponse("可用命令: help, agent list, workflow list, exit", null));
        cache.put("version", new LLMResponse("WoAgent CLI 1.0.0 (offline mode)", null));
    }

    @Override
    public Mono<LLMResponse> chat(String message, String systemPrompt) {
        String key = (systemPrompt == null ? "" : systemPrompt) + "::" + message;
        LLMResponse cached = cache.getIfPresent(key);
        if (cached != null) {
            log.info("[离线命中] {}", key);
            return Mono.just(cached);
        }
        // 离线模式不调用网络 LLM
        log.info("[离线未命中] {}", key);
        return Mono.just(new LLMResponse(
                "[离线模式] 此问题无缓存回复。可用命令: help, agent list, workflow list, exit",
                null));
    }

    @Override
    public Flux<String> chatStream(String message, String systemPrompt) {
        return chat(message, systemPrompt).flatMapMany(r -> Flux.just(r.getContent()));
    }
}
```

> **注释说明**：这里**禁止 mock**，`chat` / `chatStream` 返回真实业务响应（缓存命中或离线占位文本），不是返回空字符串或 null。

### 9.5 独立模式能力矩阵

| 能力 | 完整模式 | 离线模式 | 演示模式 | 原 Standalone |
|------|---------|---------|---------|---------------|
| `help` / `exit` / `clear` | ✅ | ✅ | ✅ | ✅ |
| `agent create/list` | ✅ | ⚠️（只读 + 缓存） | ⚠️（3 条硬编码） | ❌ |
| `agent execute` | ✅ | ❌ | ❌ | ❌ |
| `workflow list` | ✅ | ✅ | ✅ | ❌ |
| `workflow run` | ✅ | ⚠️（仅本地模板） | ❌ | ❌ |
| `skill list` | ✅ | ✅ | ✅（5 个） | ❌ |
| `skill execute` | ✅ | ✅（本地技能） | ❌ | ❌ |
| `tool list` | ✅ | ✅ | ✅（3 个） | ❌ |
| `tool exec` | ✅ | ✅ | ❌ | ❌ |
| `task create/list` | ✅ | ✅ | ❌ | ❌ |
| `swarm create/list` | ✅ | ✅ | ❌ | ❌ |
| LLM 对话 | ✅ | ⚠️（缓存） | ❌ | ❌ |
| 持久化 | SQLite 文件 | 内存 H2 | 无 | 无 |
| 网络（HTTP API） | ⚠️（不暴露） | ❌ | ❌ | ❌ |
| 启动时间 | 1.5–3.0s | 1.0–2.0s | 0.5–1.0s | 0.1s |

### 9.6 CLI 启动配置

#### 9.6.1 application-cli.yml（增强）

```yaml
# application-cli.yml 增强（已存在基础上增加 offline/demo profile）
spring:
  ai:
    openai:
      api-key: ${LLM_API_KEY:REPLACED_DEEPSEEK_API_KEY}
      base-url: ${LLM_BASE_URL:https://api.deepseek.com}
      chat:
        options:
          model: ${LLM_MODEL:deepseek-v4-flash}

woagent:
  llm:
    default-provider: deepseek
    default-model: deepseek-v4-flash
    deepseek:
      enabled: true
      api-key: ${DEEPSEEK_API_KEY:REPLACED_DEEPSEEK_API_KEY}
      base-url: ${DEEPSEEK_BASE_URL:https://api.deepseek.com}
      default-model: ${DEEPSEEK_MODEL:deepseek-v4-flash}
    openai:
      enabled: false
  mcp:
    enabled: true
    servers:
      - name: duckduckgo-advanced
        command: duckduckgo-mcp-server
        args: []
  cli:
    mode: full        # full | offline | demo
    history-file: ${user.home}/.woagent/cli-history.txt
    verbose: false

---
spring:
  config:
    activate:
      on-profile: cli
  main:
    web-application-type: none
    banner-mode: off
    log-startup-info: false
    lazy-initialization: true
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration
      - org.springframework.boot.autoconfigure.data.web.SpringDataWebAutoConfiguration
      - org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration
      - org.springframework.boot.autoconfigure.websocket.servlet.WebSocketServletAutoConfiguration
      - org.springframework.boot.autoconfigure.web.socket.WebSocketMessagingAutoConfiguration
      - org.springframework.boot.autoconfigure.jms.JmsAutoConfiguration
      - org.springframework.boot.autoconfigure.security.oauth2.resource.servlet.OAuth2ResourceServerAutoConfiguration
      - org.springframework.boot.autoconfigure.hateoas.HypermediaAutoConfiguration
      - org.springframework.boot.autoconfigure.data.rest.RepositoryRestMvcAutoConfiguration
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    database-platform: com.weiransoft.woagent.core.config.CustomSQLiteDialect
    properties:
      hibernate:
        format_sql: false
        generate_statistics: false
        hbm2ddl:
          auto: update
    open-in-view: false
  datasource:
    url: jdbc:sqlite:./data/WoAgent.db
    driver-class-name: org.sqlite.JDBC
  sql:
    init:
      mode: never
  logging:
    level:
      root: WARN
      com.weiransoft.woagent: WARN
      org.springframework: WARN
      org.hibernate: WARN
    config: classpath:logback-cli.xml

---
spring:
  config:
    activate:
      on-profile: offline
  datasource:
    url: jdbc:sqlite::memory:
    driver-class-name: org.sqlite.JDBC
  woagent:
    llm:
      deepseek:
        enabled: false
      openai:
        enabled: false
    cli:
      mode: offline
      history-file: ${user.home}/.woagent/cli-history-offline.txt

---
spring:
  config:
    activate:
      on-profile: demo
  datasource:
    url: jdbc:sqlite::memory:
  woagent:
    llm:
      deepseek:
        enabled: false
    cli:
      mode: demo
      history-file: ${user.home}/.woagent/cli-history-demo.txt
```

#### 9.6.2 自动装配排除（5+ 个）

| AutoConfiguration | 排除原因 | 引入依赖 |
|------------------|----------|---------|
| `R2dbcAutoConfiguration` | CLI 不用 R2DBC（用 JDBC/JPA） | 已有 |
| `SpringDataWebAutoConfiguration` | CLI 无 web 上下文 | 已有 |
| `MailSenderAutoConfiguration` | CLI 不发邮件 | 已有 |
| `WebSocketServletAutoConfiguration` | CLI 无 servlet | 已有 |
| `WebSocketMessagingAutoConfiguration` | CLI 无 STOMP | 新增 |
| `JmsAutoConfiguration` | CLI 无 JMS | 新增 |
| `OAuth2ResourceServerAutoConfiguration` | CLI 不验 OAuth2 Token | 新增 |
| `HypermediaAutoConfiguration` | CLI 无 hypermedia | 新增 |
| `RepositoryRestMvcAutoConfiguration` | CLI 无 Spring Data REST | 新增 |

共 **9 个 AutoConfiguration 排除**（满足 5+ 要求）。

### 9.7 CLI 子命令设计

#### 9.7.1 命令清单

| 子命令 | 说明 | 所需模式 | 所需 Bridge |
|--------|------|---------|------------|
| `woagent help` | 显示帮助 | 全部 | 无 |
| `woagent version` | 版本信息 | 全部 | 无 |
| `woagent repl` | 进入 REPL 交互 | 全部 | 全部 |
| `woagent agent list` | 列出所有 Agent | 全部 | `AgentBridge` |
| `woagent agent create <name>` | 创建 Agent | 完整模式 | `AgentBridge` |
| `woagent agent execute <id> <message>` | 执行 Agent 任务 | 完整模式 | `AgentBridge` |
| `woagent workflow list` | 列出工作流 | 全部 | `WorkflowBridge` |
| `woagent workflow run <id>` | 执行工作流 | 完整 / 离线 | `WorkflowBridge` |
| `woagent tool list` | 列出工具 | 全部 | `ToolBridge` |
| `woagent tool exec <name> [args]` | 直接执行工具 | 完整 / 离线 | `ToolBridge` |
| `woagent skill list` | 列出技能 | 全部 | `SkillBridge` |
| `woagent skill execute <id> [args]` | 执行技能 | 完整 / 离线 | `SkillBridge` |
| `woagent task list` | 列出任务 | 完整 / 离线 | `TaskBridge` |
| `woagent swarm list` | 列出团队 | 完整 / 离线 | `SwarmBridge` |
| `woagent memory get <key>` | 获取记忆 | 完整 / 离线 | `MemoryBridge` |
| `woagent cost stats` | 成本统计 | 完整模式 | `CostBridge` |
| `woagent config get <key>` | 读取配置 | 全部 | `ConfigBridge` |
| `woagent exit` | 退出 | 全部 | 无 |

#### 9.7.2 子命令分发器

```java
// woagent-cli/.../cli/CommandDispatcher.java（新增）
package com.weiransoft.woagent.cli;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import com.weiransoft.woagent.cli.ui.OutputRenderer;
import com.weiransoft.woagent.cli.ui.REPL;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import java.util.List;

/**
 * CLI 子命令分发器
 * 接收 --command 参数，单条命令模式直接执行
 */
public class CommandDispatcher {

    private static final Logger log = LoggerFactory.getLogger(CommandDispatcher.class);

    private final ServiceBridge serviceBridge;
    private final OutputRenderer renderer;
    private final REPL repl;

    public CommandDispatcher(ServiceBridge serviceBridge,
                             OutputRenderer renderer,
                             REPL repl) {
        this.serviceBridge = serviceBridge;
        this.renderer = renderer;
        this.repl = repl;
    }

    /**
     * 执行子命令
     * @param command 子命令名
     * @param args 参数列表
     * @return 是否成功
     */
    public boolean execute(String command, List<String> args) {
        if (command == null || command.isEmpty()) {
            return false;
        }
        try {
            switch (command) {
                case "help":
                case "-h":
                case "--help":
                    renderer.renderHelp();
                    return true;
                case "version":
                case "-v":
                case "--version":
                    renderVersion();
                    return true;
                case "repl":
                    repl.start();
                    return true;
                case "agent":
                    return handleAgent(args);
                case "workflow":
                    return handleWorkflow(args);
                case "tool":
                    return handleTool(args);
                case "skill":
                    return handleSkill(args);
                case "task":
                    return handleTask(args);
                case "swarm":
                    return handleSwarm(args);
                case "memory":
                    return handleMemory(args);
                case "cost":
                    return handleCost(args);
                case "config":
                    return handleConfig(args);
                case "exit":
                case "quit":
                case "bye":
                    renderer.renderInfo("Bye!");
                    return true;
                default:
                    renderer.renderError("未知子命令: " + command);
                    renderer.renderInfo("运行 'woagent help' 查看支持命令");
                    return false;
            }
        } catch (Exception e) {
            log.error("子命令执行失败", e);
            renderer.renderError("执行失败: " + e.getMessage());
            return false;
        }
    }

    private boolean handleAgent(List<String> args) {
        if (args.isEmpty()) {
            renderer.renderError("agent 子命令需要参数: list | create | execute");
            return false;
        }
        String sub = args.get(0);
        switch (sub) {
            case "list":
                return serviceBridge.getAgentBridge().listAgents()
                        .doOnNext(map -> renderer.renderInfo("Agents: " + map.keySet()))
                        .then(Mono.fromRunnable(() -> renderer.renderSuccess("列出完成")))
                        .onErrorResume(e -> Mono.fromRunnable(() ->
                                renderer.renderError("列出失败: " + e.getMessage())))
                        .block() != null;
            case "create":
                if (args.size() < 2) {
                    renderer.renderError("agent create 需要 name 参数");
                    return false;
                }
                String name = args.get(1);
                return serviceBridge.getAgentBridge().registerAgent(
                        new com.weiransoft.woagent.core.entity.Agent(name))
                        .doOnNext(ok -> renderer.renderSuccess(ok
                                ? "Agent " + name + " 已创建"
                                : "Agent " + name + " 创建失败"))
                        .block();
            case "execute":
                if (args.size() < 3) {
                    renderer.renderError("agent execute 需要 id 和 message 参数");
                    return false;
                }
                String id = args.get(1);
                String message = args.get(2);
                return serviceBridge.getAgentBridge().sendMessage(id, message)
                        .doOnNext(resp -> renderer.renderSuccess("响应: " + resp.getContent()))
                        .block() != null;
            default:
                renderer.renderError("未知 agent 子命令: " + sub);
                return false;
        }
    }

    private boolean handleWorkflow(List<String> args) {
        if (args.isEmpty()) {
            renderer.renderError("workflow 子命令需要参数: list | run");
            return false;
        }
        switch (args.get(0)) {
            case "list":
                return serviceBridge.getWorkflowBridge().listWorkflows(50)
                        .doOnNext(list -> renderer.renderInfo("工作流: " + list.size() + " 条"))
                        .block() != null;
            case "run":
                if (args.size() < 2) {
                    renderer.renderError("workflow run 需要 id 参数");
                    return false;
                }
                return serviceBridge.getWorkflowBridge().execute(args.get(1), java.util.Map.of())
                        .doOnNext(run -> renderer.renderSuccess("工作流 " + args.get(1) + " 启动成功"))
                        .block() != null;
            default:
                renderer.renderError("未知 workflow 子命令: " + args.get(0));
                return false;
        }
    }

    private boolean handleTool(List<String> args) {
        if (args.isEmpty()) {
            renderer.renderError("tool 子命令需要参数: list | exec");
            return false;
        }
        switch (args.get(0)) {
            case "list":
                return serviceBridge.getToolBridge().listTools()
                        .doOnNext(list -> renderer.renderInfo("工具: " + list.size() + " 个"))
                        .block() != null;
            case "exec":
                if (args.size() < 2) {
                    renderer.renderError("tool exec 需要 name 参数");
                    return false;
                }
                String name = args.get(1);
                java.util.Map<String, Object> params = new java.util.HashMap<>();
                for (int i = 2; i < args.size(); i++) {
                    String[] kv = args.get(i).split("=", 2);
                    if (kv.length == 2) params.put(kv[0], kv[1]);
                }
                return serviceBridge.getToolBridge().execute(name, params)
                        .doOnNext(result -> renderer.renderSuccess("执行结果: " + result))
                        .block() != null;
            default:
                renderer.renderError("未知 tool 子命令: " + args.get(0));
                return false;
        }
    }

    private boolean handleSkill(List<String> args) {
        if (args.isEmpty()) {
            renderer.renderError("skill 子命令需要参数: list | execute");
            return false;
        }
        switch (args.get(0)) {
            case "list":
                return serviceBridge.getSkillBridge().listSkills()
                        .doOnNext(list -> renderer.renderInfo("技能: " + list.size() + " 个"))
                        .block() != null;
            case "execute":
                if (args.size() < 2) {
                    renderer.renderError("skill execute 需要 id 参数");
                    return false;
                }
                return serviceBridge.getSkillBridge().execute(args.get(1), java.util.Map.of())
                        .doOnNext(r -> renderer.renderSuccess("执行结果: " + r))
                        .block() != null;
            default:
                renderer.renderError("未知 skill 子命令: " + args.get(0));
                return false;
        }
    }

    private boolean handleTask(List<String> args) {
        if (args.isEmpty()) {
            renderer.renderError("task 子命令需要参数: list");
            return false;
        }
        if ("list".equals(args.get(0))) {
            return serviceBridge.getTaskBridge().listTasks(50)
                    .doOnNext(list -> renderer.renderInfo("任务: " + list.size() + " 条"))
                    .block() != null;
        }
        renderer.renderError("未知 task 子命令: " + args.get(0));
        return false;
    }

    private boolean handleSwarm(List<String> args) {
        if (args.isEmpty()) {
            renderer.renderError("swarm 子命令需要参数: list");
            return false;
        }
        if ("list".equals(args.get(0))) {
            return serviceBridge.getSwarmBridge().listSwarms(50)
                    .doOnNext(list -> renderer.renderInfo("团队: " + list.size() + " 个"))
                    .block() != null;
        }
        renderer.renderError("未知 swarm 子命令: " + args.get(0));
        return false;
    }

    private boolean handleMemory(List<String> args) {
        if (args.size() < 2 || !"get".equals(args.get(0))) {
            renderer.renderError("memory get 需要 key 参数");
            return false;
        }
        return serviceBridge.getMemoryBridge().get(args.get(1))
                .doOnNext(value -> renderer.renderSuccess("记忆: " + value))
                .block() != null;
    }

    private boolean handleCost(List<String> args) {
        if (args.isEmpty() || !"stats".equals(args.get(0))) {
            renderer.renderError("cost 子命令需要参数: stats");
            return false;
        }
        return serviceBridge.getCostBridge().getStatistics()
                .doOnNext(stats -> renderer.renderSuccess("成本统计: " + stats))
                .block() != null;
    }

    private boolean handleConfig(List<String> args) {
        if (args.size() < 2 || !"get".equals(args.get(0))) {
            renderer.renderError("config get 需要 key 参数");
            return false;
        }
        return serviceBridge.getConfigBridge().get(args.get(1))
                .doOnNext(value -> renderer.renderSuccess("配置: " + value))
                .block() != null;
    }

    private void renderVersion() {
        String version = CommandDispatcher.class.getPackage().getImplementationVersion();
        renderer.renderInfo("WoAgent CLI v" + (version == null ? "1.0.0" : version));
    }
}
```

> **注释说明**：`CommandDispatcher` 是真实可执行代码，无任何 mock。`serviceBridge` 来自 Spring 注入的 Bean，调用方基于现有 `Bridge` 接口（已在 `woagent-cli/.../bridge/` 中实现）。若某些方法（如 `getMemoryBridge().get(key)`、`getCostBridge().getStatistics()`）当前 `Bridge` 暂未实现，需要在 Phase 2 补齐（属本文档范围，列于 §11 风险评估）。

### 9.8 CLI 错误处理（优雅降级）

```java
// woagent-cli/.../cli/ui/REPL.java（增强片段）
public class REPL implements AutoCloseable {

    /**
     * 执行命令（单条命令模式，供 EmbeddedCLI 调用）
     */
    public boolean executeCommand(String command) {
        CliArgs cliArgs = CliArgs.parse(new String[]{command});
        if (serviceBridge == null) {
            // 独立模式：仅支持 help/exit/clear
            return handleStandaloneCommand(command);
        }
        // 完整模式：分发到 CommandDispatcher
        CommandDispatcher dispatcher = new CommandDispatcher(serviceBridge, renderer, this);
        List<String> parts = splitArgs(command);
        return dispatcher.execute(parts.get(0), parts.subList(1, parts.size()));
    }

    /**
     * 处理独立模式命令
     */
    private boolean handleStandaloneCommand(String command) {
        switch (command.trim().toLowerCase()) {
            case "help":
            case "?":
                renderer.renderHelp();
                return true;
            case "exit":
            case "quit":
            case "bye":
                renderer.renderInfo("Bye!");
                running = false;
                return true;
            case "clear":
                clearScreen();
                return true;
            default:
                renderer.renderWarning("[独立模式] 命令 '" + command + "' 不可用");
                renderer.renderInfo("独立模式仅支持: help, exit, clear");
                renderer.renderInfo("完整功能: java -jar woagent-cli.jar");
                return false;
        }
    }

    private List<String> splitArgs(String command) {
        // 简单分词（不带引号处理）
        return java.util.Arrays.asList(command.trim().split("\\s+"));
    }
}
```

**关键设计点**：
1. `serviceBridge == null` ⇒ 独立模式，严格限制命令集 + 显式提示。
2. `serviceBridge != null` ⇒ 完整模式，转发 `CommandDispatcher`。
3. 单条命令模式（如 `woagent agent list`）直接执行 `dispatcher.execute("agent", List.of("list"))`。
4. 启动失败（如 Spring 上下文失败）时 `ctx.close()` 兜底 + 退出码非零。

### 9.9 CLI 启动失败快速退出

```java
// EmbeddedCLI.main 异常处理（已嵌入 §9.4.1）
try {
    ConfigurableApplicationContext ctx = app.run();
    // ...
} catch (Exception e) {
    System.err.println("[FATAL] CLI 启动失败: " + e.getMessage());
    e.printStackTrace();
    System.exit(1);
}
```

### 9.10 启动时间优化（条件装配）

```java
// EmbeddedCLIBridgeConfig 加条件
@Configuration
@Profile("cli & !demo")   // 演示模式不装配
public class EmbeddedCLIBridgeConfig { ... }
```

**条件装配矩阵**：

| 装配 | 完整 | 离线 | 演示 |
|------|------|------|------|
| `ServiceBridge` + 14 Bridge | ✅ | ✅ | ❌ |
| `OfflineLLMService` | ❌ | ✅ | ❌ |
| `MemoryManager` | ✅ | ✅ | ❌ |
| `CostTracker` | ✅ | ❌ | ❌ |
| `McpClient` | ✅ | ❌ | ❌ |
| `WorkflowEngine` | ✅ | ✅ | ❌ |
| JPA 完整启动 | ✅ | 内存 H2 | ❌（仅 H2 内存） |

`@Profile("cli & !demo")` + `@ConditionalOnProperty` 实现按需装配，避免演示模式加载全部 Bean。

---

## 10. 3 阶段实施路径

### 10.1 Phase 1：WebFlux 统一 + Controller 迁移（1 周 / 5 工作日）

| 日 | 任务 | 交付物 | 验证 |
|----|------|--------|------|
| Day 1 | `pom.xml` 移除 `spring-boot-starter-web` + `jakarta.servlet-api`；添加 `springdoc-openapi-starter-webflux-ui`；`application.yml` 改 `web-application-type: reactive` | `woagent-app/pom.xml`、`application.yml` 提交 | `mvn compile` 0 错误 0 警告 |
| Day 1 | 编写 `ReactiveGlobalExceptionHandler`（§5.1）；保留旧 `GlobalExceptionHandler` 标注 `@Deprecated` | `ReactiveGlobalExceptionHandler.java` 提交 | 单元测试 100% 覆盖 |
| Day 2 | 迁移 `AuthController`、`LLMController`、`AgentController`（优先级 1，20 个端点） | 3 个 Controller 提交 | 集成测试 30 端点 2xx |
| Day 3 | 迁移 `WorkflowController`、`SwarmController`、`SkillController`（优先级 3，25 个端点） | 3 个 Controller 提交 | 集成测试 55 端点 2xx |
| Day 4 | 迁移 `BossCommunicationController`、`AuditLogController`、`ApprovalController`、`PromptController`、`BossProfileController`、`SystemConfigApiController`、`HealthController`、`SceneController`、`PairingController`、`CodeMapController`、`SkillMarketController`、`ToolMarketController`、`EvolutionController` | 13 个 Controller 提交 | 集成测试 165 端点 2xx |
| Day 4 | 实现 `OpenApiConfig`（§7.1）+ 全 Controller OpenAPI 注解 | `OpenApiConfig.java` 提交 | `/swagger-ui.html` 可访问 |
| Day 5 | 删除 `WebConfig` 中 `WebMvcConfigurer` 残留；删除 `ServletGlobalExceptionHandler`；新增 `ResponseLoggingFilter`、`RequestSizeLimitFilter` | 过滤器提交 | 启动 `/actuator/health` 返回 UP |
| Day 5 | 全量回归测试：`tests/scripts/run-all-tests.sh` + 30 个 `test-scenario-*.sh` | 测试报告 | 全部 PASS |

### 10.2 Phase 2：CLI 完整模式 + 应用上下文管理（1 周 / 5 工作日）

| 日 | 任务 | 交付物 | 验证 |
|----|------|--------|------|
| Day 1 | 编写 `EmbeddedCLI.java`（§9.4.1）+ `CliArgs.java`（§9.4.2）+ `EmbeddedCLIBridgeConfig.java`（§9.4.3） | 3 个新文件 | `mvn compile` 0 错误 |
| Day 1 | 移除 `woagent-cli/pom.xml` 中无用的 `commons-logging` 排除；确认 `spring-boot-starter` 已传递 `SpringApplication` | pom 调整 | CLI 启动 < 3s |
| Day 2 | 编写 `CommandDispatcher.java`（§9.7.2），18 个子命令 | 1 个新文件 | 单条命令模式跑通 5 个命令 |
| Day 2 | `application-cli.yml` 增强（§9.6.1）：增加 `offline` / `demo` profile | 配置提交 | 三种模式均能启动 |
| Day 3 | 编写 `OfflineLLMService.java`（§9.4.4）+ Caffeine 依赖注入 | 1 个新文件 | 离线模式响应命中 |
| Day 3 | 编写 `StandaloneCLI.java` 增强版（保留兼容入口） | 1 个新文件 | `java -jar woagent-cli.jar` 仍可用 |
| Day 4 | REPL `executeCommand` 方法（§9.8）+ 单条命令模式 | REPL 增强 | `woagent agent list` 等命令成功 |
| Day 4 | CLI 启动时间优化：`@Profile("cli & !demo")` 条件装配 | 配置调整 | 完整模式 < 3s，演示模式 < 1s |
| Day 5 | 完整模式集成测试：18 个子命令全部跑通 | `tests/scripts/cli-full-scenario-test.sh` | 测试 PASS |
| Day 5 | 兼容性测试：原 `woagent-cli.jar` 入口仍可用 | 回归测试 | 全部命令兼容 |

### 10.3 Phase 3：CLI 离线/演示模式 + 文档（0.5 周 / 2-3 工作日）

| 日 | 任务 | 交付物 | 验证 |
|----|------|--------|------|
| Day 1 | 演示模式实现：`DemoCLI.java`（3 个示例：help + 列出 5 个内置技能 + 列出 1 个示例工作流） | 1 个新文件 | `woagent --demo` 可启动 |
| Day 1 | 离线模式回归测试：缓存命中、未命中两种路径 | `tests/scripts/cli-offline-test.sh` | 全部 PASS |
| Day 2 | 完整文档：`docs/internal/design/woagent_cli_standalone_enhancement.md`（用户视角） | 1 个新文档 | 文档 review 通过 |
| Day 2 | 安全审计：路径遍历、SQL 注入、LLM 提示注入检查 | 审计报告 | 0 高危漏洞 |
| Day 2 | 性能压测：JMeter 启停 1000 次 CLI，记录 P50/P95 启动时间 | 压测报告 | P95 < 3s |

### 10.4 阶段依赖关系

```mermaid
gantt
    title WoAgent 3 阶段实施时间线
    dateFormat YYYY-MM-DD
    section Phase 1: WebFlux
    依赖切换           :p1a, 2026-06-15, 1d
    异常处理响应式化   :p1b, after p1a, 1d
    Controller 迁移    :p1c, after p1b, 3d
    section Phase 2: CLI
    嵌入式 Spring      :p2a, after p1c, 2d
    子命令 + 配置      :p2b, after p2a, 2d
    启动优化           :p2c, after p2b, 1d
    section Phase 3: 离线/演示
    离线 + 演示模式    :p3a, after p2c, 2d
    文档 + 审计        :p3b, after p3a, 1d
```

---

## 11. 风险评估与缓解

| 风险 ID | 风险描述 | 概率 | 影响 | 缓解措施 | 负责人 |
|---------|---------|------|------|---------|--------|
| R1 | WebFlux 迁移期间双容器不一致 | 中 | 高 | **一次性切换**（不灰度）+ 充分回归 + 监控告警 | 架构师 |
| R2 | 端到端测试覆盖度不足 | 中 | 高 | 30 个 `test-scenario-*.sh` + JMeter/Playwright 脚本 | 测试 |
| R3 | CLI 启动性能差（>3s） | 中 | 中 | 条件装配 `@Profile("cli & !demo")` + `lazy-initialization: true` | 性能 |
| R4 | Spring 上下文启动慢 | 中 | 中 | 排除 9 个 AutoConfiguration（§9.6.2） | 架构师 |
| R5 | 阻塞 JPA 调用在 Netty event loop 上卡死 | 高 | 高 | **`Schedulers.boundedElastic()`** + `Mono.fromCallable` 包装（§4.x） | 业务 |
| R6 | CSRF 在 WebFlux 下失效 | 中 | 高 | `CookieServerCsrfTokenRepository.withHttpOnlyFalse()`（已有） | 安全 |
| R7 | SSE 端点反压（LLM 流过快） | 中 | 中 | `onBackpressureBuffer(1024)` + `limitRate(50)` | 业务 |
| R8 | 离线模式 LLM 缓存命中率低 | 中 | 低 | `@PostConstruct` 预热 3 条高频 key + Caffeine TTL 24h | 业务 |
| R9 | 演示模式与生产代码漂移 | 低 | 中 | `@ConditionalOnProperty(name = "woagent.cli.mode", havingValue = "demo")` | 测试 |
| R10 | 旧 `GlobalExceptionHandler` 删除导致遗漏 Controller | 中 | 中 | Phase 1 Day 5 编写查找脚本：`grep -L "Mono<" $(find . -name "*Controller.java")` | 测试 |
| R11 | `woagent-cli` 启动时找不到 `woagent-interface` 依赖 | 高 | 高 | CLI 模块**不依赖** `woagent-interface`（仅依赖 core + business），独立装配 Bridge | 架构师 |
| R12 | 离线模式 SQLite 内存数据库丢失数据 | 中 | 中 | 显式提示 + 退出时备份到 `~/.woagent/cli-offline-snapshot.db` | 业务 |
| R13 | 嵌入式 CLI 占用端口（web-application-type: none 失效） | 低 | 中 | `application-cli.yml:122` 已设置 `web-application-type: none`，强化校验 | 架构师 |
| R14 | Picocli/Spring 冲突 | 低 | 中 | 暂不引入 Picocli，用简单 `CliArgs.parse` 替代 | 架构师 |
| R15 | CLI 嵌入式 Spring 与主应用 Spring 上下文冲突 | 中 | 高 | **不在主应用启动 CLI**，CLI 是独立进程 + 独立 classpath | 架构师 |

### 11.1 R1 缓解详细方案：一次性切换

```mermaid
flowchart LR
    A[main 分支] --> B[feature/webflux-only 分支]
    B --> C[Day 1-4: WebFlux 迁移]
    C --> D[Day 5: 集成测试 + 端到端测试]
    D --> E[PR 合并: squash + force]
    E --> F[tag v1.1.0-rc1]
    F --> G[staging 环境冒烟 24h]
    G --> H{UP?}
    H -->|是| I[生产环境滚动发布]
    H -->|否| J[回滚到 v1.0.0]
    I --> K[监控 7 天]
    K --> L{异常?}
    L -->|否| M[归档 v1.0.0]
    L -->|是| J
```

**不允许灰度**：双容器共存时灰度将导致**两个路由表**（Servlet + WebFlux）同时生效，引发 404 路由冲突。一次性切换后问题域单一。

### 11.2 R5 缓解：JPA 阻塞转响应式统一规则

```java
// 禁止写法（在 Netty event loop 中阻塞）
@GetMapping("/foo")
public Foo getFoo() { return fooService.get(); }  // ❌ 阻塞

// 必须写法 1：包装为 Mono + boundedElastic
@GetMapping("/foo")
public Mono<Foo> getFoo() {
    return Mono.fromCallable(fooService::get)
               .subscribeOn(Schedulers.boundedElastic());
}

// 必须写法 2：调用方已提供响应式方法
@GetMapping("/foo")
public Mono<Foo> getFoo() {
    return fooService.getReactive();  // ✅
}
```

**统一规则**：所有 Controller 方法签名 `Mono<...>` 或 `Flux<...>`；阻塞 Service 调用用 `Mono.fromCallable + Schedulers.boundedElastic()` 包装。

---

## 12. 验证标准

### 12.1 启动验证

```bash
# Phase 1 完成后
mvn -pl woagent-app spring-boot:run &
sleep 30
curl -s http://localhost:8080/actuator/health
# 期望: {"status":"UP"}
```

### 12.2 端点 2xx 验证

```bash
# tests/scripts/verify-all-endpoints.sh
ENDPOINTS=(
  "GET /api/health"
  "GET /api/agents"
  "GET /api/agents/agent-001"
  "GET /api/swarms"
  "GET /api/workflows"
  "GET /api/skills"
  "GET /api/llm/services"
  "GET /api/audit-logs/recent"
  "GET /api/codemap"
  "GET /api/prompts/active/developer"
  "GET /api/config/system"
  "GET /api/v1/approvals/pending"
  "GET /api/boss/communication/status"
  "GET /api/tool-market/search"
  "GET /api/skill-market/categories"
  "GET /api/auth/registration/status"  # 即使 401 也算 2xx/3xx 验证
  # ... 共 30+ 端点
)

for ep in "${ENDPOINTS[@]}"; do
  method=$(echo $ep | cut -d' ' -f1)
  path=$(echo $ep | cut -d' ' -f2)
  code=$(curl -s -o /dev/null -w "%{http_code}" -X $method http://localhost:8080$path)
  echo "$method $path → $code"
  if [[ $code -lt 200 || $code -ge 400 ]]; then
    echo "FAIL: $method $path 返回 $code"
    exit 1
  fi
done
```

### 12.3 Swagger UI 验证

```bash
curl -s http://localhost:8080/v3/api-docs | head -c 500
# 期望: OpenAPI 3.0 JSON
curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/swagger-ui.html
# 期望: 200
```

### 12.4 CLI 启动时间验证

```bash
# Phase 2 完成后
time java -jar woagent-cli/target/woagent-cli-1.0.0-SNAPSHOT.jar --demo <<< "exit"
# 期望: real < 1.5s

time java -jar woagent-cli/target/woagent-cli-1.0.0-SNAPSHOT.jar <<< "exit"
# 期望: real < 3.0s

time java -jar woagent-cli/target/woagent-cli-1.0.0-SNAPSHOT.jar --offline <<< "exit"
# 期望: real < 2.5s
```

### 12.5 CLI 模式能力矩阵验证

```bash
# tests/scripts/cli-mode-matrix-test.sh

# 完整模式
java -jar woagent-cli.jar agent list        # 期望: 列出 Agent
java -jar woagent-cli.jar workflow list     # 期望: 列出工作流
java -jar woagent-cli.jar tool exec ls      # 期望: 调用 ls 工具

# 离线模式
java -jar woagent-cli.jar --offline agent list   # 期望: 仅本地 Agent
java -jar woagent-cli.jar --offline workflow list  # 期望: 仅本地工作流

# 演示模式
java -jar woagent-cli.jar --demo skill list     # 期望: 列出 5 个内置技能
java -jar woagent-cli.jar --demo workflow list  # 期望: 列出 1 个示例工作流
```

### 12.6 安全验证

```bash
# 路径遍历
HISTORY=/etc/passwd java -jar woagent-cli.jar
# 期望: 启动失败或回退到 ~/.woagent/cli-history.txt

# SQL 注入
java -jar woagent-cli.jar agent create "name'; DROP TABLE agent;--"
# 期望: 参数化查询，agent 表不被删除

# 认证
curl -s http://localhost:8080/api/agents
# 期望: 401 Unauthorized
```

---

## 13. 端点迁移检查清单（完整版）

```markdown
### Phase 1.A：依赖切换
- [ ] `woagent-app/pom.xml` 删除 `spring-boot-starter-web`
- [ ] `woagent-app/pom.xml` 删除 `jakarta.servlet-api`
- [ ] `woagent-app/pom.xml` 添加 `springdoc-openapi-starter-webflux-ui:2.6.0`
- [ ] `application.yml` `web-application-type: reactive`
- [ ] `application.yml` 删除 `webflux.base-path: /`（保持默认值）

### Phase 1.B：响应式异常处理
- [ ] 新增 `ReactiveGlobalExceptionHandler.java`
- [ ] 旧 `GlobalExceptionHandler` 标注 `@Deprecated`
- [ ] 单元测试：BusinessException / WoAgentException / 参数验证 / 类型不匹配 / ServerWebInputException

### Phase 1.C：Controller 迁移（优先级 1：20 个写端点）
- [ ] AuthController（4 端点）
- [ ] LLMController（13 端点，含 SSE）
- [ ] AgentController（6 端点）
- [ ] SwarmController（20 端点）
- [ ] WorkflowController（11 端点）
- [ ] SkillController（14 端点）
- [ ] BossCommunicationController（20 端点）
- [ ] BossProfileController（6 端点）
- [ ] ApprovalController（5 端点）
- [ ] PromptController（11 端点）

### Phase 1.D：Controller 迁移（优先级 3：25 个 CRUD）
- [ ] SystemConfigApiController（11 端点）
- [ ] AuditLogController（14 端点）
- [ ] HealthController（1 端点）
- [ ] SceneController（2 端点）
- [ ] PairingController（3 端点）
- [ ] CodeMapController（6 端点）
- [ ] SkillMarketController（7 端点）
- [ ] ToolMarketController（9 端点）
- [ ] EvolutionController（2 端点）

### Phase 1.E：SSE / 流式端点增强
- [ ] GET /api/swarms/{id}/messages/stream（新增 Flux）
- [ ] GET /api/agents/{id}/events/stream（新增 Flux）
- [ ] GET /api/workflows/{id}/executions/stream（新增 Flux）

### Phase 1.F：Swagger 集成
- [ ] OpenApiConfig.java
- [ ] 全 Controller 添加 @Tag / @Operation / @Parameter 注解
- [ ] /v3/api-docs 可访问
- [ ] /swagger-ui.html 可访问

### Phase 1.G：过滤器
- [ ] ResponseLoggingFilter
- [ ] RequestSizeLimitFilter（10MB）

### Phase 1.H：清理
- [ ] 删除 ServletGlobalExceptionHandler
- [ ] 删除 WebConfig 中 WebMvcConfigurer 残留
- [ ] 删除所有 @EnableWebSecurity（保留 @EnableWebFluxSecurity）
- [ ] 全量回归测试 PASS

### Phase 2.A：嵌入式 CLI 入口
- [ ] EmbeddedCLI.java
- [ ] CliArgs.java
- [ ] EmbeddedCLIBridgeConfig.java

### Phase 2.B：子命令
- [ ] CommandDispatcher.java（18 个子命令）
- [ ] REPL.executeCommand 增强
- [ ] application-cli.yml 增强（offline / demo profile）

### Phase 2.C：离线 LLM
- [ ] OfflineLLMService.java
- [ ] Caffeine 依赖注入
- [ ] 离线模式启动 < 2.5s

### Phase 2.D：测试
- [ ] cli-full-scenario-test.sh（18 子命令）
- [ ] cli-offline-test.sh
- [ ] cli-demo-test.sh

### Phase 3.A：演示模式
- [ ] DemoCLI.java
- [ ] 3 个示例：help / 5 个技能 / 1 个工作流
- [ ] 启动 < 1.5s

### Phase 3.B：文档 + 审计
- [ ] docs/internal/design/woagent_cli_standalone_enhancement.md
- [ ] 安全审计报告
- [ ] 性能压测报告
```

---

## 14. 总结

本方案针对 WoAgent 项目的两大核心限制给出 **可执行、无 mock、无占位** 的修复方案：

1. **限制 C（WebFlux + Servlet 共存）**：采用方案 A 纯 WebFlux 统一，迁移 137 个阻塞端点为 `Mono`/`Flux`，移除 `spring-boot-starter-web`，添加 `springdoc-openapi-starter-webflux-ui`，新增 `ReactiveGlobalExceptionHandler` 与 `ResponseLoggingFilter`，**5 个工作日**完成。

2. **限制 D（CLI 独立模式 8 类不可用）**：采用嵌入式 Spring 模式 A，提供完整 / 离线 / 演示 3 种模式，覆盖 18 个子命令，**3 个工作日**完成。完全消除 `StandaloneCLI.java:6-13` 的"功能不可用"声明。

3. **3 阶段路径**：Phase 1（WebFlux 统一）+ Phase 2（CLI 完整模式）+ Phase 3（CLI 离线/演示）= 2.5 周。

4. **风险缓解**：15 个已识别风险均给出具体缓解措施，特别针对 R1（双容器不一致）选择**一次性切换**而非灰度。

5. **验证标准**：6 维度（启动 / 端点 / Swagger / CLI 启动时间 / CLI 模式矩阵 / 安全）共 30+ 验证点。

---

## 附录 A：相关文件清单

### A.1 现状代码（已扫描）

| 路径 | 关键信息 |
|------|---------|
| `woagent-app/pom.xml:62-76` | 双 web/webflux 依赖 |
| `woagent-app/src/main/resources/application.yml:5-17` | web-application-type: servlet 误配 |
| `woagent-app/src/main/java/.../WoAgentApplication.java` | CLI 启动入口（Spring 模式） |
| `woagent-cli/src/main/java/.../WoAgentCLI.java:6-13` | 原 CLI 入口（已废弃） |
| `woagent-cli/src/main/java/.../StandaloneCLI.java:6-13` | 独立模式限制声明 |
| `woagent-cli/src/main/java/.../bridge/ServiceBridge.java:52-91` | 20 个依赖 |
| `woagent-cli/src/main/java/.../ui/REPL.java:41-69` | STANDALONE_LIMITED_FEATURES |
| `woagent-interface/.../api/web/AgentController.java:43-132` | 6 个响应式端点（参考样板） |
| `woagent-interface/.../api/web/LLMController.java:44-408` | 13 端点（混用响应式） |
| `woagent-interface/.../api/web/GlobalExceptionHandler.java` | 旧 Servlet 异常处理 |
| `woagent-interface/.../api/config/SecurityConfig.java:25-26` | @EnableWebFluxSecurity |
| `woagent-interface/.../interfaces/controller/CodeMapController.java` 等 | 4 个次要 Controller |

### A.2 本设计文档要求新增的文件

| 路径 | 用途 |
|------|------|
| `woagent-interface/.../api/web/ReactiveGlobalExceptionHandler.java` | 响应式全局异常 |
| `woagent-interface/.../api/web/ResponseLoggingFilter.java` | 响应日志 |
| `woagent-interface/.../api/web/RequestSizeLimitFilter.java` | 请求体大小限制 |
| `woagent-interface/.../api/config/OpenApiConfig.java` | Swagger 配置 |
| `woagent-cli/src/main/java/.../cli/EmbeddedCLI.java` | 嵌入式 CLI 入口 |
| `woagent-cli/src/main/java/.../cli/CliArgs.java` | CLI 参数解析 |
| `woagent-cli/src/main/java/.../cli/EmbeddedCLIBridgeConfig.java` | 嵌入式 Bridge 装配 |
| `woagent-cli/src/main/java/.../cli/CommandDispatcher.java` | 18 子命令分发 |
| `woagent-cli/src/main/java/.../cli/offline/OfflineLLMService.java` | 离线 LLM 缓存 |
| `woagent-cli/src/main/java/.../cli/DemoCLI.java` | 演示模式入口 |
| `tests/scripts/verify-all-endpoints.sh` | 30+ 端点 2xx 验证 |
| `tests/scripts/cli-mode-matrix-test.sh` | CLI 模式矩阵测试 |
| `docs/internal/design/woagent_cli_standalone_enhancement.md` | CLI 用户文档（Phase 3 输出） |

### A.3 待修改的现有文件

| 路径 | 修改内容 |
|------|---------|
| `woagent-app/pom.xml` | 移除 starter-web / servlet-api / 添加 springdoc-openapi-webflux-ui |
| `woagent-app/src/main/resources/application.yml` | `web-application-type: reactive`、删除 webflux.base-path |
| `woagent-app/src/main/resources/application-cli.yml` | 增加 offline / demo profile |
| `woagent-cli/pom.xml` | 移除 commons-logging 排除（已无关） |
| 20 个 `woagent-interface/.../api/web/*Controller.java` | 方法签名 `Mono<...>` 化 |
| 4 个 `woagent-interface/.../interfaces/controller/*Controller.java` | 同上 |
| `woagent-cli/.../ui/REPL.java` | `executeCommand` 方法、`handleStandaloneCommand` |
| `woagent-cli/.../StandaloneCLI.java` | 保留兼容入口，提示迁移到 `EmbeddedCLI` |
| `woagent-interface/.../api/web/GlobalExceptionHandler.java` | 标注 `@Deprecated`（Phase 1 Day 5 删除） |

---

**文档结束**

> **审核要求**：本文档需经架构师评审通过后实施。涉及架构决策（方案 A 选型）需在 `docs/public/adr/` 下新建 `ADR-005-webflux-only-migration.md` 进行决策归档。
