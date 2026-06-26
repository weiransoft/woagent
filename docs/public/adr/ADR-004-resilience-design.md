# ADR-004：弹性设计（Resilience4j 断路器/重试/限流 + Sandbox 隔离）

- **状态**：已采纳（Accepted）
- **日期**：2026-06-12
- **决策者**：架构师
- **影响范围**：`woagent-bom` / `woagent-core` / `woagent-business` / `woagent-app/monitoring`

---

## 1. 背景（Context）

WoAgent 在生产环境面临三类故障风险：

1. **外部 LLM provider 抖动**：OpenAI / DashScope / DeepSeek 都曾出现区域性 5xx、超时、限流；单次 LLM 调用可能 1-30 秒。
2. **工具副作用风险**：`ShellTool` 执行任意命令、`FileWriteTool` 改写磁盘、`WebSearchTool` 拉取外部 HTTP 资源；恶意 prompt 注入或代码 bug 可能直接破坏主机。
3. **多 Agent 雪崩**：一个 Swarm 包含 10+ 子 Agent 并发调用 LLM，provider 限流后所有子 Agent 一起失败，最终任务完全失败。

若不引入弹性设计：

- LLM provider 短暂抖动会让 100% 任务失败，无降级路径。
- 任何一次工具 bug 都可能摧毁运行主机。
- 单实例故障会拖垮整个 Swarm。

## 2. 决策（Decision）

**采用 Resilience4j 2.2.0（断路器 + 重试 + 限流 + 隔离）作为应用层弹性框架，并结合自研多级 Sandbox 作为工具执行隔离层。**

```mermaid
graph TB
    REQ[请求入口] --> RL[RateLimiter<br/>令牌桶]
    RL --> CB[CircuitBreaker<br/>滑动窗口]
    CB --> RT[Retry<br/>指数退避]
    RT --> BL[Bulkhead<br/>信号量隔离]
    BL --> EX[业务执行]
    EX -->|LLM 调用| LLM[LLMProvider]
    EX -->|工具调用| SAND[Sandbox 选型]
    SAND --> BB[Bubblewrap]
    SAND --> DK[Docker]
    SAND --> FJ[Firejail]
    SAND --> LL[Landlock]
    EX -->|失败| FB[Fallback]
    FB -->|本地模型| OLL[Ollama]
    FB -->|缓存| CACHE[Caffeine]
    FB -->|降级响应| DR[DefaultResponse]
```

### 2.1 三层弹性矩阵

| 层级 | 组件 | 配置项 | 关键能力 |
|------|------|--------|----------|
| 入口限流 | `RateLimiter` | `resilience4j.ratelimiter.*` | 限制单实例 QPS，保护下游 provider 配额 |
| 故障隔离 | `CircuitBreaker` | `resilience4j.circuitbreaker.*` | 滑动窗口统计失败率，OPEN → HALF_OPEN → CLOSED |
| 瞬时恢复 | `Retry` | `resilience4j.retry.*` | 指数退避（默认 100ms 起，2x 递增，最多 3 次） |
| 资源隔离 | `Bulkhead` | `resilience4j.bulkhead.*` | 信号量隔离并发数，避免线程池耗尽 |
| 工具隔离 | `Sandbox`（自研） | `woagent-core/.../security/sandbox/` | 4 种 OS 级沙箱按平台自动选型 |

### 2.2 依赖与版本

- `woagent-bom/pom.xml:136-141`：声明 `io.github.resilience4j:resilience4j-spring-boot3:2.2.0`
- `woagent-core/pom.xml:65-69`：在 `woagent-core` 引入 `resilience4j-spring-boot3`
- `woagent-core/pom.xml:257-262`：引入 `resilience4j-reactor:2.1.0`（响应式适配器）

### 2.3 Sandbox 4 种实现

`woagent-core/src/main/java/com/weiransoft/woagent/core/security/sandbox/` 已实现：

| Sandbox | 平台 | 隔离强度 | 适用场景 |
|---------|------|----------|----------|
| `BubblewrapSandbox` | Linux | 强 | GNOME 桌面用户态沙箱 |
| `DockerSandbox` | 跨平台 | 强 | 容器化部署 |
| `FirejailSandbox` | Linux | 中 | 通用 Linux |
| `LandlockSandbox` | Linux 5.13+ | 轻 | 内核原生 |
| `NoopSandbox` | 跨平台 | 无 | 测试 / 已信任环境 |

`SandboxFactory` 根据宿主 OS + 风险等级自动选型；`SandboxConfig` 通过 `ToolSecurityAspect` 注入。

### 2.4 关键指标（已纳入监控）

`woagent-app/monitoring/README.md:121-133` 列出 11 项关键弹性指标：

```
woagent_circuit_breaker_state           # 0=CLOSED 1=OPEN 2=HALF_OPEN
woagent_circuit_breaker_rejected_total  # 熔断拒绝次数
woagent_retry_attempts_total            # 重试次数
woagent_rate_limiter_rejected_total     # 限流拒绝次数
woagent_queue_wait_seconds              # 队列等待时间分布
woagent_execution_time_seconds          # 任务执行时间分布
```

---

## 3. 备选方案

| 方案 | 优点 | 否决理由 |
|------|------|----------|
| Hystrix | 历史悠久 | 已停止维护，Netflix 2018 年宣布归档；不支持 Reactor |
| Sentinel（阿里） | 国内生态、Dashboard 完善 | 与 Spring Boot 3 / Reactor 原生集成弱；硬绑定阿里云 |
| Spring Retry | 简单 | 无断路器/限流；能力单薄 |
| Istio / Service Mesh | 平台层弹性 | 需要 Kubernetes + sidecar 部署；与单体应用 + CLI 场景不匹配 |
| gRPC 内建重试 | 网络层 | 范围局限；工具副作用风险需 OS 沙箱，与传输层解耦 |

## 4. 后果（Consequences）

### 4.1 正面

- **统一 API**：`@CircuitBreaker` / `@Retry` / `@RateLimiter` 注解在 `LLMServiceManager` / `SwarmManager` / `ToolExecutor` 上声明式启用，无需手写状态机。
- **响应式原生**：`resilience4j-reactor` 提供 `CircuitBreakerOperator.of(circuitBreaker)` 与 `Mono` / `Flux` 串联，错误传播、断路状态变化都在响应式链路上自动处理。
- **可观测性**：`/actuator/prometheus` 暴露 11 项弹性指标，Grafana Dashboard（`woagent-app/monitoring/grafana-dashboard.json`）实时展示熔断状态与重试次数。
- **工具安全兜底**：4 种 Sandbox 覆盖 Linux 桌面、容器、生产服务器；`PermissionCheckAspect` 拦截未授权工具调用，`ApprovalManager` 强制人工审批高风险操作。
- **降级路径**：OpenAI 限流时自动回退到本地 Ollama（`Fallback`）；LLM 响应缓存复用 `Caffeine`。

### 4.2 负面 / 代价

- **配置膨胀**：`resilience4j.circuitbreaker.instances.<name>.*` 每个实例都需配置，初期需要梳理调用方清单。
- **响应式操作符堆叠**：`Mono.defer(() -> service.call()).transform(CircuitBreakerOperator.of(cb)).retryWhen(Retry.onlyIf(...).exponentialBackoff(...))` 调试时调用栈深，需开启 `Hooks.onOperatorDebug`。
- **Sandbox 平台差异**：Bubblewrap / Landlock 仅 Linux 可用，macOS / Windows 自动降级为 `NoopSandbox`，需在 README 中明确告知。
- **重试 × LLM 成本放大**：重试 3 次 + 子 Agent 10 路并发，单次 provider 故障可能放大 30 倍 token 消耗；需配合 RateLimiter 限制最大重试次数。

## 5. 实施细节

### 5.1 LLM 调用弹性配置示例

```yaml
resilience4j:
  circuitbreaker:
    instances:
      llm-primary:
        slidingWindowSize: 20
        failureRateThreshold: 50
        waitDurationInOpenState: 30s
        permittedNumberOfCallsInHalfOpenState: 3
  retry:
    instances:
      llm-primary:
        maxAttempts: 3
        waitDuration: 200ms
        exponentialBackoffMultiplier: 2
  ratelimiter:
    instances:
      llm-primary:
        limitForPeriod: 50
        limitRefreshPeriod: 1s
        timeoutDuration: 0
```

### 5.2 Sandbox 选型策略

`SandboxFactory`（`woagent-core/.../security/sandbox/SandboxFactory.java`）选型优先级：

1. 检测 `Docker` 可用性 → `DockerSandbox`（生产环境）
2. 检测 `Bubblewrap` → `BubblewrapSandbox`（Linux 桌面）
3. 检测 `Firejail` → `FirejailSandbox`（Linux 服务器）
4. Linux Kernel ≥ 5.13 → `LandlockSandbox`（轻量隔离）
5. 全部不可用 → `NoopSandbox`（仅测试环境）

### 5.3 工具安全审批

`woagent-core/.../security/tools/` 提供：

- `ApprovalManager`：高风险操作（`ShellTool.execute` / `FileWriteTool.write` 等）强制用户审批。
- `ToolPermissionChecker`：AOP 切面（`ToolSecurityAspect`）拦截所有 `Tool.execute` 调用，按 `PermissionSet` 检查。
- `RiskLevel`：LOW / MEDIUM / HIGH / CRITICAL 四级风险评估。

## 6. 监控与告警

`woagent-app/monitoring/alerts.yml` 已配置告警规则（与 Prometheus 协同）：

- `CircuitBreakerOpen`：熔断器进入 OPEN 状态 1 分钟内告警。
- `RateLimiterRejected`：限流拒绝次数 5 分钟内 > 1000 触发告警。
- `SandboxFailure`：沙箱执行失败次数 1 分钟内 > 5 触发告警。
- 告警通道：飞书 / 钉钉 / 企微 / 邮件 / Slack Webhook（`monitoring/README.md:111-117`）。

## 7. 未来扩展

- **自适应熔断阈值**：根据历史失败率动态调整 `failureRateThreshold`，避免夜间流量低时段熔断器过度敏感。
- **Bulkhead 与连接池**：把数据库 / Redis 连接池纳入 Bulkhead 管理，避免下游连接池耗尽。
- **Sandbox 镜像预热**：Docker Sandbox 启动延迟 ~500ms，引入 sidecar 模式预热镜像池。
- **Cybernetics 自愈**：`woagent-business/.../cybernetics/KarpathyValidator` 与 `FeedbackControlService` 已实现自我评估，串联进 `SmartAgent` 主循环实现"故障 → 自愈 → 记录经验"闭环。

## 8. 参考代码

- `woagent-bom/pom.xml:136-141`（Resilience4j BOM）
- `woagent-core/pom.xml:65-69,257-262`（Resilience4j 与 Reactor 适配器）
- `woagent-core/src/main/java/com/weiransoft/woagent/core/security/sandbox/SandboxFactory.java`（Sandbox 选型）
- `woagent-core/src/main/java/com/weiransoft/woagent/core/security/sandbox/{Bubblewrap,Docker,Firejail,Landlock,Noop}Sandbox.java`
- `woagent-core/src/main/java/com/weiransoft/woagent/core/security/tools/ApprovalManager.java`（工具审批）
- `woagent-core/src/main/java/com/weiransoft/woagent/core/security/tools/ToolSecurityAspect.java`（安全切面）
- `woagent-business/src/main/java/com/weiransoft/woagent/business/swarm/llm/{LLMConcurrencyCoordinator,RateLimiter}.java`（LLM 并发与限流）
- `woagent-business/src/main/java/com/weiransoft/woagent/business/cybernetics/{KarpathyValidator,FeedbackControlService,CheckpointService}.java`（自愈能力）
- `woagent-app/monitoring/README.md`（指标与告警通道）
- `woagent-app/monitoring/alerts.yml`（告警规则）
- `woagent-app/monitoring/grafana-dashboard.json`（Grafana 仪表盘）
