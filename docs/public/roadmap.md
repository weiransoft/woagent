# WoAgent 路线图

> 适用版本：WoAgent 1.0.0-SNAPSHOT（2026-06 基线）
>
> 更新时间：2026-06-12
>
> 路线图受社区反馈与生态进展影响会动态调整，欢迎通过 [GitHub Issues](https://github.com/WoAgent/WoAgent/issues) 提交需求。

---

## 概览

```mermaid
gantt
    title WoAgent 2026 路线图
    dateFormat  YYYY-MM
    section Q1 已完成
    核心框架 (Agent/Swarm/Workflow)   :done, 2026-01, 2026-03
    MCP 协议内建                     :done, 2026-02, 2026-03
    可观测性 (OTel + Prometheus)     :done, 2026-03, 2026-04
    工具市场 + SkillMarket           :done, 2026-03, 2026-04
    section Q2 进行中
    插件市场（plugin-api）            :active, 2026-04, 2026-06
    Web UI (React + WebFlux)         :active, 2026-05, 2026-07
    移动端 SDK (iOS/Android)         :         2026-06, 2026-08
    section Q3 规划
    多模态 (Vision/Voice)            :         2026-07, 2026-09
    知识图谱 (GraphRAG)              :         2026-08, 2026-10
    智能体自进化 (HyperAgents)       :         2026-09, 2026-11
    section Q4 规划
    企业版（多租户/审计/集群）       :         2026-10, 2026-12
    SaaS 托管服务                    :         2026-11, 2027-01
```

---

## 2026 Q1：核心框架（已完成 ✅）

> 2026-01 ~ 2026-03

**目标**：交付可生产使用的多智能体核心框架。

### 已完成特性

| 类别 | 特性 | 关键代码 |
|------|------|----------|
| **核心引擎** | SmartAgent 智能体运行时（ReAct + 动态规划） | `woagent-business/.../agent/SmartAgent.java` |
| | `AgentLoopFactory` 多循环模式支持 | `woagent-business/.../agent/loop/AgentLoopFactory.java` |
| | `DynamicPlanner` LLM 驱动的任务分解 | `woagent-business/.../agent/planning/DynamicPlanner.java` |
| **Swarm 协作** | `SwarmManager` 多智能体群组管理 | `woagent-business/.../swarm/SwarmManager.java` |
| | `VotingConsensus` 共识决策 | `woagent-business/.../swarm/consensus/VotingConsensus.java` |
| | `LongTaskCoordinator` 长任务协调 + Checkpoint | `woagent-business/.../longtask/coordinator/LongTaskCoordinator.java` |
| **工具系统** | `@RegisterTool` 注解自动注册 | `woagent-business/.../tools/annotation/RegisterTool.java` |
| | 30+ 内置工具（FileRead/Shell/Git/Memory/Task/Workflow） | `woagent-business/.../tools/builtin/` |
| | `ToolPermissionManager` 权限审批 | `woagent-business/.../tools/permission/ToolPermissionManager.java` |
| **MCP 协议** | MCP 2024-11-05 Server + Client | `woagent-business/.../mcp/McpServer.java` |
| | `McpStdioClient` 子进程通信 | `woagent-business/.../mcp/McpStdioClient.java` |
| | `McpToolAdapter` 工具适配器 | `woagent-business/.../mcp/McpToolAdapter.java` |
| **LLM 路由** | `LLMServiceManager` 5 Provider 同框 | `woagent-core/.../llm/LLMServiceManager.java` |
| | `SecureLLMCaller` 安全调用 + 弹性 | `woagent-core/.../llm/SecureLLMCaller.java` |
| | 多 API Key 轮询与故障转移 | `LLMServiceManager.apiKeyAvailabilityMap` |
| **可观测性** | `@Observe` 注解 + Micrometer Prometheus | `woagent-core/.../observability/` |
| | OpenTelemetry OTLP gRPC 导出（2026-04 启用） | `woagent-app/.../config/OpenTelemetryConfig.java` |
| | Grafana 仪表盘 + 告警规则 | `woagent-app/monitoring/` |
| **安全** | `PromptSanitizer` 注入防护 | `woagent-core/.../security/PromptSanitizer.java` |
| | 多级 `Sandbox`（Bubblewrap / Docker / Firejail / Landlock） | `woagent-core/.../security/sandbox/` |
| | JWT + Pairing Token + API Key 三重鉴权 | `woagent-core/.../security/JwtTokenProvider.java` |
| **CLI** | `WoAgentCLI` + `REPL`（JLine3） | `woagent-cli/.../ui/REPL.java` |
| | `IntentRecognizer` 正则 + LLM 二级识别 | `woagent-cli/.../intent/IntentRecognizer.java` |
| | Claude 风格渲染（进度条/Markdown/状态行） | `woagent-cli/.../ui/ClaudeStyleRenderer.java` |
| **REST API** | 20+ Controller（Agent/Swarm/Skill/Workflow/Approval/...） | `woagent-interface/.../web/` |
| | 统一 `Response<T>` 包装 + 业务错误码 1000-12000 | `woagent-common/.../models/Response.java` |
| **持久化** | JPA + SQLite（默认）/ MySQL / PostgreSQL / DuckDB | `woagent-app/src/main/resources/schema-*.sql` |
| **成本管理** | `CostTracker` + `BudgetManager` + `@TrackCost` | `woagent-core/.../cost/service/CostTracker.java` |
| **记忆系统** | `MemoryManager` + Chunking + Embedding + Hygiene | `woagent-core/.../memory/MemoryManager.java` |
| **上下文工程** | 双层 Context、Session 隔离、Token 预算 | `woagent-core/.../context/ContextManager.java` |

### Q1 关键里程碑

- ✅ 2026-01：项目骨架 + Maven 多模块 + Spring Boot 3.3.4 集成
- ✅ 2026-02：`LLMServiceManager` 5 Provider 全部接入
- ✅ 2026-03：MCP 2024-11-05 协议端到端跑通；`SwarmManager` MVP 上线
- ✅ 2026-04（边界）：OpenTelemetry OTLP 上线；Grafana 仪表盘预置

### 完成度（参考 `docs/prd/woagent_development_progress.md`）

| 模块 | 完成度 |
|------|--------|
| Agent 核心 | 90% |
| Swarm 协作 | 85% |
| 任务管理 | 95% |
| 工具系统 | 90% |
| MCP | 90% |
| 可观测性 | 85% |
| 安全管理 | 80% |
| 记忆系统 | 85% |
| 成本管理 | 70% |

---

## 2026 Q2：插件市场 / Web UI / 移动端（进行中 🚧）

> 2026-04 ~ 2026-06

**目标**：把"框架"升级为"平台"，引入生态扩展能力与全端用户体验。

### 进行中特性

| 类别 | 特性 | 状态 | 关键代码 / 计划 |
|------|------|------|----------------|
| **插件市场** | `plugin-api` 定义 SPI | 设计中 | `woagent-plugins/`（当前仅 `pom.xml`） |
| | 插件签名与版本管理 | 设计中 | 参考 Maven 仓库协议 |
| | 官方插件：Jira / GitLab / Notion | 规划 | - |
| **Web UI** | React 18 + TypeScript + Vite | 开发中 | 前端仓库待发布 |
| | WebFlux SSE 流式输出 | 开发中 | `/api/llm/chat/stream` |
| | Agent 工作流可视化编辑器 | 设计中 | 借鉴 React Flow |
| | Swarm 团队实时监控大屏 | 设计中 | WebSocket 推送 |
| **移动端 SDK** | iOS（Swift） | 设计中 | 计划独立仓库 `woagent-ios-sdk` |
| | Android（Kotlin） | 设计中 | 计划独立仓库 `woagent-android-sdk` |
| | Pairing Code 配对流 | 设计中 | 复用 `PairingToken` |
| **模板化** | 远程模板市场 | 规划 | ClawHub 协议 v2 |
| | 模板版本号 + 签名验证 | 规划 | - |
| **Cybernetics** | `KarpathyValidator` 工程控制论 | 实现中 | `woagent-business/.../cybernetics/KarpathyValidator.java` |
| | 反馈控制 + 评估循环 | 实现中 | `woagent-business/.../cybernetics/FeedbackControlService.java` |
| | Guard + Evaluator + Checkpoint + Feedback 四大技能 | 实现中 | `woagent-business/.../cybernetics/skill/` |

### Q2 关键里程碑

- ✅ 2026-04：OpenTelemetry OTLP 正式启用
- 🚧 2026-05：Cybernetics MVP、`plugin-api` SPI 定义
- 🚧 2026-06：Web UI 内部测试版、移动端 SDK 草案

---

## 2026 Q3：多模态 / 知识图谱（规划中 📋）

> 2026-07 ~ 2026-09

**目标**：从文本智能体进化为"全感知"智能体；引入结构化知识以提升复杂任务能力。

### 规划特性

| 类别 | 特性 | 计划交付 | 关联设计 |
|------|------|----------|----------|
| **多模态** | Vision（图像理解） | 集成 Qwen-VL / GPT-4V | 扩展 `LLMService` 接口 |
| | Voice（语音输入/输出 TTS/ASR） | 集成阿里云语音 / OpenAI Whisper | 新增 `voice/` 子包 |
| | Video（视频帧采样理解） | 第三方 API 包装 | - |
| **知识图谱** | GraphRAG（基于图谱的检索增强） | 自研实现 | `docs/design/vector_search_integration_design.md` |
| | 实体/关系抽取 LLM 链 | 实现 | - |
| | 图存储适配器（Neo4j / NebulaGraph） | 适配器 | - |
| | 图谱可视化（Web UI） | 前端组件 | - |
| **自进化（HyperAgents）** | Agent 代码池 + 变异器 | 实现 | `docs/design/HyperAgents_Self_Improvement_Architecture_Design.md` |
| | 经验回放 + 评估器 | 实现 | `woagent-core/.../evolution/` |
| | 自我防护栏（SelfImprovementGuardrails） | 实现 | `woagent-business/.../swarm/evolution/SelfImprovementGuardrails.java` |
| **长任务增强** | Checkpoint 加密 + 跨机迁移 | 实现 | `woagent-business/.../longtask/manager/CheckpointManager.java` |
| | 任务图可视化（依赖图） | 前端 | - |
| **代码能力** | 仓库级 CodeMap（已有 50%） | 完善 | `woagent-core/.../codemap/CodeMapGenerator.java` |
| | LLM 驱动的 PR Review | 新工具 | - |

### Q3 关键里程碑

- 📋 2026-07：Vision 模型接入（Qwen-VL 优先）
- 📋 2026-08：GraphRAG MVP + Web UI 知识图谱
- 📋 2026-09：HyperAgents 自进化闭环

---

## 2026 Q4：企业版 / SaaS（规划中 📋）

> 2026-10 ~ 2026-12

**目标**：面向中大型企业提供生产可用的商业版本，同时开放 SaaS 托管服务降低使用门槛。

### 规划特性

| 类别 | 特性 | 计划交付 | 备注 |
|------|------|----------|------|
| **企业版** | 多租户隔离（`tenant_id` 穿透） | 实现 | 兼容 `WoAgent` 现有数据模型 |
| | 高级审计（满足等保 2.0 / SOC2） | 实现 | `AuditLogService` 扩展 |
| | SSO 集成（OIDC / SAML） | 实现 | 复用 Spring Security |
| | 集群联邦（多实例 Session 共享） | 实现 | Redis Reactive Session |
| | 私有模型部署指南 | 文档 | 涵盖 vLLM / Ollama / TGI |
| **SaaS 托管** | 多区域部署 | 规划 | aws-cn / aliyun / tencent |
| | 一键开通 + 模板市场订阅 | 规划 | - |
| | 托管计费（按 Token 计费） | 规划 | 复用 `CostTracker` |
| **开发者体验** | CLI 自动更新 | 实现 | - |
| | VS Code / JetBrains 插件 | 规划 | - |
| | 完整 OpenAPI 3.1 Schema 生成 | 实现 | SpringDoc |
| | 交互式 API Playground | 实现 | Swagger UI |
| **合规** | 数据脱敏（Prompt 注入自动屏蔽手机/身份证/银行卡） | 实现 | 扩展 `LogSanitizer` |
| | GDPR / 个保法数据导出 | 实现 | 用户管理 API |
| | 审计日志保留 ≥ 180 天 | 实现 | 定时归档 |

### Q4 关键里程碑

- 📋 2026-10：企业版 Multi-Tenancy 落地
- 📋 2026-11：SaaS 托管 Beta（邀请制）
- 📋 2026-12：企业版 GA、商业许可证发布

---

## 长期愿景（2027+）

> 不承诺时间表，但表达方向。

### 1. **通用智能体操作系统（AgentOS）**

WoAgent 不再只是框架，而是 **智能体运行时操作系统**：

- 多模态 I/O 子系统（视觉/语音/触觉/IoT）
- 智能体调度器（类进程调度）
- 资源隔离（类容器）
- 系统调用接口（类 POSIX for Agent）

### 2. **联邦 Swarm（Federated Swarm）**

跨组织、跨地域的智能体协作：

- 区块链结算（按贡献分配 Token）
- 隐私计算（联邦学习 + 安全多方计算）
- 标准化协作协议（Agent-to-Agent Economy）

### 3. **Autopoietic Agents（自创生智能体）**

参考生物自创生（Autopoiesis）理论：

- 智能体可自我复制、变异、淘汰
- 维护自身边界与内部稳态
- 群体智能涌现

### 4. **AGI 协作平台**

当 AGI 雏形出现时，WoAgent 致力于提供：

- 人与 AGI 协作的安全通道
- AGI 之间的可治理交互协议
- 与人类社会兼容的价值对齐框架

---

## 贡献与反馈

我们欢迎社区参与：

- 🌟 **Star & Watch**：<https://github.com/WoAgent/WoAgent>
- 🐛 **Bug 报告**：<https://github.com/WoAgent/WoAgent/issues>
- 💡 **功能建议**：<https://github.com/WoAgent/WoAgent/discussions/categories/ideas>
- 🛠️ **代码贡献**：见 `docs/AGENTS.md` 与 `CONTRIBUTING.md`
- 📅 **季度规划会议**：每季度首月 15 日晚 20:00（北京时间），社区 Discord 公开会议

---

## 版本发布节奏

| 类型 | 频率 | 命名规则 |
|------|------|----------|
| 主版本 | 每年 1 次（Q4） | `2.0.0` |
| 次版本 | 每季度 1 次 | `1.1.0`, `1.2.0`, `1.3.0`, `1.4.0` |
| 修订版本 | 每月 1~2 次 | `1.0.1`, `1.0.2` |
| 紧急修复 | 按需 | 立即发布 |

LTS 版本：每个主版本维护 18 个月，季度发布安全补丁。

---

<p align="center">
  <b>WoAgent 路线图</b> · 由社区驱动，与生态共同进化<br>
  <sub>最后更新：2026-06-12 · 下次回顾：2026-09-12</sub>
</p>
