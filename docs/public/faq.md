# WoAgent 常见问题（FAQ）

> 收录最常被问到的 25+ 个问题，涵盖定位对比、技术选型、扩展开发、商业落地、故障排查。
>
> 找不到答案？欢迎在 GitHub Issues 提问。

---

## 目录

- [产品定位与对比](#产品定位与对比)
- [技术选型与架构](#技术选型与架构)
- [LLM 与 Provider](#llm-与-provider)
- [扩展开发](#扩展开发)
- [性能与基准](#性能与基准)
- [商业与许可](#商业与许可)
- [MCP 与生态集成](#mcp-与生态集成)
- [私有部署与运维](#私有部署与运维)
- [故障排查](#故障排查)

---

## 产品定位与对比

### Q1：WoAgent 与 LangChain / LangGraph 有什么区别？

**A**：LangChain 是 Python 生态的 LLM 编排库，偏重"单 Agent + 工具链"编程；WoAgent 是完整的 **多智能体运行时**，围绕"团队"和"协作"建模。

| 维度 | LangChain / LangGraph | WoAgent |
|------|------------------------|---------|
| 抽象粒度 | Chain / Graph | Agent / Swarm / Workflow |
| 团队协作 | 需自行组合 | 内建 `SwarmManager` + `VotingConsensus` |
| 工具市场 | LangChain Hub | `ToolMarketManager` + ClawHub 双向同步 |
| 持久化 | 需集成外部存储 | 内建 JPA + SQLite/MySQL/PG |
| 部署形态 | 库 | Spring Boot 应用 + CLI + REST |
| 语言 | Python | Java 21 |

WoAgent 的差异化是 **企业级运行时 + 群组协作 + MCP 内建**。

### Q2：WoAgent 与 AutoGen / CrewAI 有什么区别？

- **AutoGen**（微软）：以"对话即编程"为核心；WoAgent 走 **"工程化多智能体"** 路线，角色有 `Soul` 人格预设 + `Capability` 能力模型，Swarm 团队有结构化角色（PO / Developer / Reviewer），长任务通过 `LongTaskCoordinator` + `Checkpoint` 持久化。
- **CrewAI**（Python）：借鉴其"以团队为中心"设计，但面向 Java 企业栈，多了 MCP 协议、Resilience4j 弹性、JPA 持久化、YAML 模板化等企业级能力。

参考实现：`woagent-business/.../swarm/SwarmManager.java` 与 `woagent-business/.../longtask/coordinator/LongTaskCoordinator.java`。

### Q3：WoAgent 适合什么样的场景？

- ✅ 企业内部 AI 助手平台、复杂流程自动化（研发运维、客服、数据分析）
- ✅ 多角色协作（Scrum 团队、内容生产）
- ✅ 需要 MCP 集成的 AI Gateway、强合规与可审计（金融、医疗、政企）

不推荐：单轮 Chatbot（用 LangChain 即可）、毫秒级实时交易。

---

## 技术选型与架构

### Q4：为什么选 Java 21 + Spring Boot，不选 Python？

1. **企业生态**：Spring 是企业 Java 事实标准，WoAgent 让你不离开 Spring 体系获得完整 AI 能力。
2. **响应式 + 弹性**：WebFlux + Reactor + Resilience4j 在 JVM 上提供成熟稳定的非阻塞 I/O 栈。
3. **可观测性**：Micrometer + OpenTelemetry + Actuator 是 Java 一等公民，OTel Agent / SkyWalking / Pinpoint 零成本接入。

**注意**：Python 仍是 AI/ML 实验首选，WoAgent 的设计目标是 **生产部署**，不是训练/微调。

### Q5：响应式（Reactor）带来的复杂度如何取舍？

采用"**核心响应式 + 边界同步化**"策略：

- `LLMServiceManager` / `ContextManager` / `SwarmManager` 等核心服务返回 `Mono/Flux`
- Web 层基于 WebFlux（Netty），天然非阻塞
- JPA 阻塞调用下沉到 `Schedulers.boundedElastic()`
- CLI 通过 `ServiceBridge`（`woagent-cli/.../bridge/ServiceBridge.java`）在边界处 `.block()`

业务开发者只需在 controller / cli 层按需 `.block()`，核心并发能力不损失。

### Q6：未来如何从单体扩展到微服务？

WoAgent 是 **模块化单体**（8 个 Maven 模块），同时预留微服务化能力：

- `woagent-interface` 已通过 REST 暴露所有能力
- 核心服务基于接口 + `@Autowired`，可拆分到独立进程
- 配置中心 `woagent.config` 支持 Nacos / Consul（占位，可扩展）

短期不建议拆分，单进程可降低运维复杂度 80%。

---

## LLM 与 Provider

### Q7：WoAgent 支持哪些 LLM？

`LLMServiceManager`（`woagent-core/.../llm/LLMServiceManager.java`）内置：

| Provider | 实现类 | 默认模型 | 备注 |
|----------|--------|----------|------|
| **OpenAI** | `OpenAILLMService` | gpt-4o | 兼容所有 OpenAI 协议（DeepSeek、Moonshot、Moka） |
| **阿里云 DashScope** | `AliyunLLMService` | qwen-max | 国内推荐 |
| **DeepSeek** | `DeepSeekLLMService` | deepseek-v4-flash | 高性价比 |
| **Ollama** | `OllamaLLMService` | qwen2.5:7b | 本地、离线 |
| **VLLM** | `VLLMConnector` | 自定义 | 自托管高吞吐 |

所有 Provider 共用 `LLMService` 接口，可热插拔。

### Q8：如何实现多 LLM 路由与故障转移？

```yaml
woagent:
  llm:
    default-provider: openai
    openai: { enabled: true, api-key: ${LLM_API_KEY} }
    aliyun: { enabled: true, api-key: ${DASHSCOPE_API_KEY} }
    ollama: { enabled: true, base-url: http://localhost:11434 }
```

`LLMServiceManager` 内部维护 `apiKeyAvailabilityMap`，自动轮询多 Key、Key 故障切换、Provider 整体不可用时 fallback。

### Q9：如何控制 LLM 调用成本？

`CostTracker`（`woagent-core/.../cost/service/CostTracker.java`）提供：

- 按 Provider / 模型 / 用户 / 时间维度统计
- 预算告警（`BudgetConfig`）
- 预算耗尽时自动降级到更便宜的模型
- `@TrackCost` 注解自动记录方法调用

详见 `docs/prd/cost_module_prd.md`。

---

## 扩展开发

### Q10：如何新增自定义工具？

使用 `@RegisterTool` 注解自动注册：

```java
@Component
@RegisterTool(
    name = "weather_query",
    description = "查询指定城市的实时天气",
    category = "external",
    timeoutMs = 5000
)
public class WeatherTool implements Tool {
    @Override
    public Mono<ToolResult> execute(ToolExecutionContext ctx) {
        String city = ctx.getParameter("city");
        return Mono.just(ToolResult.success(weatherData));
    }
}
```

机制见 `woagent-business/.../tools/annotation/RegisterTool.java` + `ToolAutoRegistrar.java`，详细指南见 `docs/prd/tools_module_prd.md`。

### Q11：如何接入私有 MCP Server？

```yaml
woagent:
  mcp:
    enabled: true
    servers:
      - name: my-internal-mcp
        command: /opt/mcp-servers/internal-mcp
        args: ["--config=/etc/internal-mcp.json"]
        transport: stdio
```

`McpServerBootstrap` 会启动子进程并通过 stdio 通信，MCP 工具自动注册到 `ToolRegistry`。支持协议版本：**MCP 2024-11-05**。

### Q12：如何开发自定义 Agent 角色？

**A. 模板方式**（推荐）：在 `agent-templates.yml` 中声明：

```yaml
woagent:
  agent-templates:
    my_expert:
      type: domain_expert
      role: 行业专家
      capabilities: [领域分析, 报告撰写]
      available-tools: [web_search, file_read]
      system-prompt: |
        你是一名资深的行业专家……
```

**B. 编程方式**：继承 `SmartAgent` 或 `TaskAgent` 重写 `process()` 方法。完整指南见 `docs/prd/soul_module_prd.md` + `woagent-business/.../template/AgentTemplateService.java`。

### Q13：如何编写自定义工作流？

YAML 工作流模板：

```yaml
id: code-review-workflow
name: 代码审查工作流
phases:
  - name: collect_diff
    type: shell
    command: git diff main..HEAD
  - name: ai_review
    type: llm_call
    agent: code_reviewer
    depends_on: collect_diff
  - name: post_comment
    type: tool_call
    tool: github_comment
    depends_on: ai_review
```

加载入口：`woagent-business/.../workflow/template/WorkflowTemplateLoader.java`。

---

## 性能与基准

### Q14：性能基准如何？

基于内部测试（macOS M2 / 8C16G / JDK 21）：

| 场景 | 指标 | 数值 |
|------|------|------|
| CLI 单轮对话（Qwen-Max） | 端到端延迟 | ~1.2 s |
| Swarm 5 Agent 并行任务 | 95 分位延迟 | ~4.8 s |
| REST API 单次 LLM 调用 | TPS（OpenAI 兼容） | ~85 req/s |
| 1000 并发长连接（WebFlux） | 平均 CPU | 45% |
| SQLite 写延迟 | p99 | < 5 ms |

> 数据来自 `docs/tests/scripts/comprehensive_scenario_test.sh`，生产环境请自行压测。

### Q15：大规模 Swarm（100+ Agent）表现？

`SwarmManager` 使用 `ConcurrentHashMap` + `ScheduledExecutorService` 承载群组状态。`LLMConcurrencyCoordinator` 提供速率限制。推荐配置：

- 单实例 Swarm 数量 ≤ 200
- 单 Swarm 成员数 ≤ 32
- 超过规模请水平扩展（多实例 + 共享 Redis）

---

## 商业与许可

### Q16：WoAgent 可以商用吗？许可证是什么？

本项目采用 **Apache License 2.0** 开源协议，**允许**：

- ✅ 商业使用、修改源码、分发、私有部署、提供 SaaS

**要求**：

- 📄 保留原始版权声明
- 📄 修改文件需注明
- 📄 变更需在 NOTICE 中记录

**不提供**：商标使用权、责任担保。完整文本见根目录 `LICENSE`（计划添加）。

### Q17：是否有商业版 / 企业版支持？

社区版（Apache 2.0）功能完备。**企业增强**（路线图中）将包含：多租户隔离、高级审计（等保/SOC2）、集群联邦、SLA 保障 + 7×24 支持。企业支持请联系：[TBD]

---

## MCP 与生态集成

### Q18：WoAgent 与 MCP 的关系？

MCP（Model Context Protocol）是 Anthropic 提出的工具/资源协议标准。WoAgent **既是 MCP Server 又是 MCP Client**：

- **作为 Server**：`McpServer`（`woagent-business/.../mcp/McpServer.java`）把内部 `Tool` 暴露给其他 MCP 客户端
- **作为 Client**：`McpClient` / `McpStdioClient` 连接外部 MCP Server，把外部工具纳入 `ToolRegistry`

支持版本：**MCP 2024-11-05**。

### Q19：是否兼容 LangChain Tools / OpenAI Functions？

- **OpenAI Functions / Tools**：通过 Spring AI 1.0.0-M5 原生支持，WoAgent 的 `Tool` 可自动转换为 OpenAI Function Calling 格式
- **LangChain Tools**：协议层不直接兼容，可通过自定义 MCP Server 包装来桥接

---

## 私有部署与运维

### Q20：如何在企业内网私有部署？

1. **离线构建**：内网搭建 Maven 私服（Nexus / Artifactory），同步 `pom.xml` 仓库
2. **配置镜像**：将 `.env.example` 中的 `LLM_API_KEY` 替换为内网代理或自建 LLM Gateway
3. **启动应用**：

   ```bash
   java -jar woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar \
     --spring.profiles.active=production \
     --spring.datasource.url=jdbc:mysql://internal-db:3306/woagent
   ```

4. **反向代理**：Nginx / Apache 暴露 `/api` 与 `/actuator`
5. **高可用**：Kubernetes 多副本 + Session Affinity

详见 `docs/SECURITY-SETUP-GUIDE.md` + `docs/INTEGRATION-GUIDE.md`。

### Q21：监控指标如何接入企业 Prometheus / Grafana？

WoAgent 自带 Micrometer，启动后暴露 `/actuator/prometheus`。预置配置在 `woagent-app/monitoring/`：

```bash
cd woagent-app/monitoring
docker-compose up -d  # 启动 Prometheus + Grafana
```

- Prometheus: `http://localhost:9090`，配置见 `prometheus.yml`
- Grafana: `http://localhost:3000`，导入 `grafana-dashboard.json`
- 告警规则: `alerts.yml`（错误率、延迟、Token 消耗）

同时支持 OpenTelemetry OTLP gRPC 导出（`woagent-app/.../config/OpenTelemetryConfig.java`），可对接 Jaeger / Tempo / SkyWalking。

---

## 故障排查

### Q22：启动报 "BUILD FAILURE: invalid target release: 21"

JDK 版本 < 21。检查 `java -version` 与 `mvn -version` 使用的 JDK：

```bash
export JAVA_HOME=/path/to/jdk-21
export PATH=$JAVA_HOME/bin:$PATH
```

### Q23：CLI 启动后输入无反应 / 卡住

1. LLM API Key 是否配置正确（查看日志中的 `401`）
2. 网络是否能访问 LLM 服务（`curl https://api.openai.com/v1/models`）
3. 开启详细模式：`./scripts/woagent-start.sh --verbose`
4. 查看日志：`./logs/WoAgent-cli.log`

### Q24：调用 API 返回 "401 Unauthorized"

- JWT Token 过期：调用 `POST /api/auth/refresh` 刷新
- Token 缺失：检查 `Authorization: Bearer <token>` 头
- 角色不足：管理员需授予对应权限

### Q25：SQLite 锁等待 / 写失败

SQLite 适合单实例，集群部署请改用 MySQL/PostgreSQL：

```yaml
spring:
  datasource:
    url: jdbc:mysql://db-host:3306/woagent
    driver-class-name: com.mysql.cj.jdbc.Driver
```

### Q26：MCP 工具调用失败 "Tool not found"

1. 检查 `woagent.mcp.enabled=true`
2. 检查 MCP Server 子进程是否正常启动（查看 `[MCP]` 日志行）
3. 用 `mcp list` 命令（CLI）确认工具已注册

### Q27：性能突然下降，CPU / 内存飙高

1. 检查 LLM Provider 是否限流（`@Observe` 事件统计）
2. 查看是否有死循环任务（`LongTaskCoordinator` 的 checkpoint 时间）
3. 检查 JVM GC：`jstat -gc <pid> 1s`
4. 启用 GC 日志：`-Xlog:gc*:file=gc.log:time,uptime,level,tags`

---

## 还有问题？

- 📚 阅读 [架构文档](architecture.md) 深入理解设计
- 🛠️ 阅读 [API 参考](api-reference.md) 集成调用
- 🐛 提交 [GitHub Issue](https://github.com/WoAgent/WoAgent/issues)
- 💬 加入 [GitHub Discussions](https://github.com/WoAgent/WoAgent/discussions)
- 📧 邮件联系：[TBD]
