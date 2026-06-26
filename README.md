<p align="center">
  <img src="https://img.shields.io/badge/Java-21-orange?logo=openjdk" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.3.4-green?logo=spring" alt="Spring Boot">
  <img src="https://img.shields.io/badge/Spring%20AI-1.0.0--M5-blue?logo=spring" alt="Spring AI">
  <img src="https://img.shields.io/badge/License-MIT-yellow" alt="License">
</p>

<h1 align="center">🤖 WoAgent</h1>

<p align="center">
  <strong>企业级多智能体协作框架</strong><br>
  让 AI 智能体像团队一样分工、协作、交付
</p>

<p align="center">
  <a href="#-快速开始-">🚀 快速开始</a> •
  <a href="#-核心能力-">✨ 核心能力</a> •
  <a href="#️-架构设计-">🏗️ 架构设计</a> •
  <a href="#-使用场景-">🎬 使用场景</a> •
  <a href="#-文档导航-">📚 文档</a>
</p>

---

## 📖 项目愿景

### 为什么需要 WoAgent？

企业 AI 落地正从"单点对话"走向"多智能体协作"，但现有框架普遍面临三大挑战：

| 挑战 | 现状痛点 |
|------|----------|
| **模型孤岛** | 各家 LLM Provider 接口不统一，切换成本高，故障无兜底 |
| **协作困难** | 多 Agent 组队、任务交接、共识决策缺乏标准化机制 |
| **生产就绪难** | 安全、监控、限流、沙箱等企业级能力需要从零搭建 |

**WoAgent 的解决方案**：基于 Java 21 + Spring Boot 3.3.4 + Spring AI 构建一个**响应式、可观测、弹性设计**的多智能体运行时，将"LLM 推理、工具调用、上下文管理、Swarm 协作"封装成开箱即用的企业级能力。

### 目标用户

| 角色 | 核心价值 |
|------|----------|
| 🏢 **企业决策者** | 降低 AI 落地成本，构建可复用的智能体资产 |
| 🏗️ **架构师** | 清晰的分层架构，可扩展的技术设计 |
| 👨‍💻 **开发者** | 注解式工具注册，配置即可接入 LLM |
| 🔧 **运维人员** | 内置 Prometheus + Grafana 监控栈 |

---

## ✨ 核心能力

WoAgent 围绕 **8 大核心能力** 构建，覆盖从模型接入到生产部署的完整链路。

### 🎯 能力矩阵

| 能力 | 解决的问题 | 设计理念 | 带来的价值 |
|------|-----------|----------|-----------|
| **🔌 多 LLM 智能路由** | 单一模型供应商风险，故障无兜底 | 5 大 Provider 同框热切换，API Key 轮询 + 故障自动转移 | 多 Provider 兜底，无感知故障切换 |
| **🤝 Swarm 智能体协作** | 多 Agent 协作缺乏标准化机制 | 团队组队、共识投票、任务交接，模拟真实团队协作 | 复杂任务自动分解，多角色协同完成 |
| **🧰 工具与技能市场** | 工具分散，重复开发 | 统一发现、评分、推荐、自动注册（`@RegisterTool`） | 工具复用率高，30+ 内置工具 |
| **🔗 MCP 协议内建** | 跨进程工具调用困难 | 内建 MCP Server/Client（2024-11-05 协议），与业务工具无缝互通 | 工具跨进程、跨语言互通 |
| **🛡️ 企业级安全体系** | Prompt 注入、工具滥用、数据泄露 | 多层防护：Prompt 清洗 → 熔断限流 → 多级沙箱隔离 | 生产环境安全可控 |
| **📊 全链路可观测性** | AI 调用黑盒，问题难定位 | 指标 + 追踪 + 事件广播三位一体，自带 Grafana 仪表盘 | 问题快速定位，指标可视化 |
| **⚡ 响应式高并发** | 传统阻塞架构吞吐量低 | 核心服务返回 `Mono/Flux`，WebFlux + Netty 非阻塞 | 非阻塞 I/O，高并发支持 |
| **🧠 动态任务规划** | 复杂任务人工分解成本高 | LLM 驱动的任务分解 + 工作流生成 + 工具推理 | 复杂任务自动化处理 |

### 🔌 多 LLM 智能路由

**解决的问题**：企业往往需要对接多个 LLM Provider（OpenAI、阿里云、DeepSeek 等），但面临接口不统一、故障无兜底、Key 管理混乱等问题。

**如何工作**：
- `LLMServiceManager` 内置 5 大 Provider：DeepSeek / OpenAI / 阿里云 DashScope / Ollama / VLLM
- 支持多 API Key 轮询，单 Key 故障自动切换到备用 Key
- 统一的 `LLMService` 接口，业务侧无感知切换

**带来的价值**：
- ✅ 多 Provider 支持，单 Provider 故障不影响业务
- ✅ 成本优化：根据任务复杂度选择性价比最高的模型
- ✅ 灵活扩展：新增 Provider 只需实现接口，无需改动业务代码

### 🤝 Swarm 智能体协作

**解决的问题**：复杂任务往往需要多个角色协作完成（如产品经理 + 开发 + 测试），但现有框架缺乏标准化的多 Agent 协作机制。

**如何工作**：
- `SwarmManager` 管理智能体团队，支持创建/删除团队、添加/移除成员
- `VotingConsensus` 实现共识投票，多 Agent 对提案进行投票决策
- `LongTaskCoordinator` 处理长任务交接，支持任务在不同 Agent 间流转

**带来的价值**：
- ✅ 复杂任务自动分解，多角色协同完成
- ✅ 模拟真实团队协作，支持角色分工（产品经理、开发、测试等）
- ✅ 共识决策机制，避免单点决策风险

### 🧰 工具与技能市场

**解决的问题**：工具分散在各个模块，重复开发严重；缺乏统一的发现和推荐机制。

**如何工作**：
- `ToolMarketManager` + `SkillMarketManager`（ClawHub）实现工具/技能的统一市场
- `@RegisterTool` 注解自动注册，启动时扫描并注册工具
- 支持工具评分、推荐、搜索，智能匹配最适合的工具

**带来的价值**：
- ✅ 工具复用率高，避免重复开发
- ✅ 30+ 内置工具（Web 搜索、代码执行、文件操作等）
- ✅ 3 行代码注册自定义工具：`@RegisterTool public String myTool() { ... }`

### 🔗 MCP 协议内建

**解决的问题**：不同进程、不同语言实现的工具难以互通，需要标准化的协议。

**如何工作**：
- 内建 MCP Server/Client，实现 2024-11-05 协议版本
- 业务侧 `ToolRegistry` 与 MCP 工具无缝互通
- 支持 stdio 传输，可对接任意 MCP 兼容的工具服务

**带来的价值**：
- ✅ 工具跨进程、跨语言互通
- ✅ 对接开源 MCP 工具生态（如 DuckDuckGo、文件系统工具等）
- ✅ 标准化协议，降低工具集成成本

### 🛡️ 企业级安全体系

**解决的问题**：AI 应用面临 Prompt 注入、工具滥用、数据泄露等多重安全威胁。

**如何工作**：
- **输入安全**：`PromptSanitizer` 清洗用户输入，防止 Prompt 注入攻击
- **调用安全**：`SecureLLMCaller` 实现熔断限流，防止 LLM 调用失控
- **执行安全**：多级 `Sandbox`（Bubblewrap / Docker / Firejail / Landlock）隔离工具执行
- **审计追踪**：关键操作完整审计日志

**带来的价值**：
- ✅ 生产环境安全可控，满足企业合规要求
- ✅ 工具执行风险隔离，防止恶意代码影响宿主系统
- ✅ 完整审计追踪，问题可追溯

### 📊 全链路可观测性

**解决的问题**：AI 调用链路复杂，问题定位困难；缺乏成本、性能等关键指标的监控。

**如何工作**：
- **指标监控**：Micrometer + Prometheus，暴露 LLM 调用量、延迟、错误率等指标
- **分布式追踪**：OpenTelemetry OTLP/gRPC，追踪完整调用链路
- **事件广播**：自研 `@Observe` 注解，关键事件自动广播
- **可视化**：预置 Grafana 仪表盘，开箱即用

**带来的价值**：
- ✅ 问题快速定位，完整调用链路追踪
- ✅ 成本可视化，精确统计每次 LLM 调用成本
- ✅ 性能瓶颈一目了然，支持持续优化

### ⚡ 响应式高并发

**解决的问题**：传统阻塞架构在高并发场景下吞吐量低，资源利用率差。

**如何工作**：
- 核心服务返回 `Mono<T>` / `Flux<T>`，非阻塞 I/O
- Web 层基于 Spring WebFlux + Netty，事件驱动架构
- CLI 内部通过 `ServiceBridge` 串行化调用，兼容响应式

**带来的价值**：
- ✅ 非阻塞 I/O 架构，支持高并发 LLM 调用
- ✅ 资源利用率显著优于传统阻塞架构
- ✅ 低延迟响应，事件驱动架构

### 🧠 动态任务规划

**解决的问题**：复杂任务人工分解成本高，缺乏自动化的任务规划和编排能力。

**如何工作**：
- `DynamicPlanner` 基于 LLM 驱动的任务分解
- 自动识别任务依赖关系，生成结构化执行计划
- 支持工具推理，自动选择最适合的工具执行子任务

**带来的价值**：
- ✅ 复杂任务自动化处理，减少人工干预
- ✅ 任务分解质量高，依赖关系识别准确
- ✅ 支持工作流模板，常见任务一键执行

### 🎭 内置智能体模板

WoAgent 提供 **14 个部门、78 个专业角色模板**，覆盖投资、工程、营销、设计、销售、产品、项目管理、测试、支持、空间计算、专业领域、学术、游戏开发、战略规划等领域。

#### 部门与角色概览

| 部门 | 角色数 | 代表角色 |
|------|--------|----------|
| **💰 投资 (Investment)** | 12 | 沃伦·巴菲特、本杰明·格雷厄姆、查理·芒格、彼得·林奇、凯茜·伍德 |
| **🛠️ 工程 (Engineering)** | 12 | 前端开发、后端开发、AI 工程师、DevOps、安全工程师、代码审查、SRE、数据库工程师、移动端开发、数据工程师、平台工程师、MCP Builder |
| **📢 营销 (Marketing)** | 11 | 增长黑客、内容创作者、SEO 专家、小红书运营、B站策略、抖音策略、微信营销、知乎策略、微博策略、跨境电商、私域运营 |
| **🎨 设计 (Design)** | 4 | UI 设计师、UX 研究员、品牌守护者、图像提示工程师 |
| **💼 销售 (Sales)** | 4 | 外呼策略师、机会教练、解决方案策略师、销售工程师 |
| **📋 产品 (Product)** | 4 | 产品经理、冲刺优先级排序、趋势研究员、反馈综合师 |
| **📊 项目管理 (Project Management)** | 3 | 项目制作人、项目牧羊人、Jira 工作流自动化 |
| **🧪 测试 (Testing)** | 5 | 证据收集者、现实检查者、性能基准测试、API 测试、无障碍审计 |
| **🎧 支持 (Support)** | 4 | 客户响应、分析报告、财务跟踪、法律合规 |
| **🥽 空间计算 (Spatial Computing)** | 2 | XR 架构师、visionOS 工程师 |
| **⚡ 专业领域 (Specialized)** | 4 | Agent 编排器、区块链安全审计、医疗营销合规、云架构师、数据科学家 |
| **🎓 学术 (Academic)** | 4 | 人类学家、地理学家、历史学家、心理学家 |
| **🎮 游戏开发 (Game Development)** | 4 | 游戏设计师、Unity 架构师、虚幻工程师、叙事作家 |
| **🎯 战略规划 (Strategy)** | 4 | 商业策略师、竞争分析师、创新策略师、数字化转型 |

#### 模板结构

每个模板包含：
- **角色定义**：类型、角色名、分类、专长、描述
- **能力清单**：核心能力列表
- **工具配置**：可用工具列表
- **行为约束**：行为边界和原则
- **灵魂系统**：性格特征、认知特质、价值观、沟通风格
- **系统提示词**：详细的角色指令

#### 使用示例

```bash
# 创建巴菲特风格投资顾问
woagent> create agent --template investment/warren_buffett --name "价值投资顾问"

# 创建前端开发工程师
woagent> create agent --template engineering/frontend-developer --name "前端开发"

# 创建小红书运营专家
woagent> create agent --template marketing/xiaohongshu-operator --name "小红书运营"

# 组建跨部门协作团队
woagent> create swarm "产品发布组"
woagent> add member --swarm swarm-001 --role product/product-manager --name "产品经理"
woagent> add member --swarm swarm-001 --role engineering/frontend-developer --name "前端"
woagent> add member --swarm swarm-001 --role marketing/content-creator --name "内容运营"
```

模板配置文件：
- `woagent-app/src/main/resources/agent-templates.yml` - 基础敏捷团队模板（5 个角色）
- `woagent-app/src/main/resources/builtin-agent-templates.yml` - 专业角色模板库（78 个角色）

---

## 🏗️ 架构设计

### 分层架构思想

WoAgent 采用**四层架构**，职责清晰，易于扩展：

```mermaid
graph TD
    subgraph Entry["🚪 入口层"]
        CLI["CLI<br/>REPL / Intent / Bridge"]
        REST["REST API<br/>WebFlux"]
        BOOT["Application<br/>Spring Boot"]
    end

    subgraph Business["💼 业务层"]
        SM["SwarmManager<br/>团队协作"]
        TM["TaskManager<br/>任务调度"]
        WFE["WorkflowEngine<br/>工作流"]
        SK["SkillManager<br/>技能执行"]
        TL["ToolMarket<br/>工具市场"]
        MC["MCP<br/>协议互通"]
    end

    subgraph Core["🧠 核心层"]
        AG["Agent<br/>智能体核心"]
        CTX["Context<br/>上下文管理"]
        MEM["Memory<br/>记忆系统"]
        LLM["LLM Router<br/>模型路由"]
        SEC["Security<br/>安全防护"]
        OBS["Observability<br/>可观测性"]
    end

    subgraph Infra["🔧 基础设施层"]
        DB[("数据库<br/>SQLite/MySQL/PG")]
        CACHE[("缓存<br/>Caffeine/Redis")]
        MQ["消息队列<br/>Quartz"]
    end

    CLI --> SM
    CLI --> TM
    CLI --> WFE
    CLI --> SK
    REST --> SM
    REST --> TM
    REST --> WFE
    REST --> SK
    BOOT --> CLI
    BOOT --> REST
    SM --> AG
    TM --> AG
    WFE --> AG
    SK --> AG
    MC --> AG
    AG --> CTX
    AG --> MEM
    AG --> LLM
    AG --> SEC
    AG --> OBS
    CTX --> DB
    MEM --> CACHE
    LLM --> MQ
    SEC --> DB
    OBS --> MQ
```

### 关键技术决策

| 决策 | 选择 | 原因 |
|------|------|------|
| **编程语言** | Java 21 | 企业级生态成熟，虚拟线程提升并发性能 |
| **应用框架** | Spring Boot 3.3.4 | 开箱即用，企业级支持完善 |
| **AI 集成** | 自定义 LLMService 抽象 + WebClient | 基于 WebClient 的轻量级 LLM 调用层，支持多 Provider 热切换，Spring AI 用于消息类型定义和 Function Calling 适配 |
| **响应式** | Project Reactor + WebFlux | 非阻塞 I/O，高并发场景性能优异 |
| **数据存储** | SQLite/MySQL/PG | 嵌入式到企业级平滑过渡 |
| **可观测性** | Prometheus + OpenTelemetry | 业界标准，生态完善 |
| **弹性设计** | Resilience4j | 熔断、限流、重试一站式解决方案 |

### 设计模式应用

- **策略模式**：`LLMService` 接口，5 大 Provider 策略实现
- **工厂模式**：`ContextBackendFactory` 根据配置创建内存/SQLite 后端
- **观察者模式**：`EventBus` 事件总线，`@Observe` 注解自动广播
- **模板方法**：`AgentLoopFactory` 定义智能体执行循环骨架
- **责任链模式**：`PromptSanitizer` 多层清洗链

### 可扩展性设计

- **插件式工具注册**：`@RegisterTool` 注解，3 行代码接入自定义工具
- **SPI 扩展点**：Provider、Sandbox、ContextBackend 等核心组件均可扩展
- **MCP 协议互通**：支持对接任意 MCP 兼容的外部工具服务

---

## 🚀 快速开始

### 环境要求

- **Java 21 LTS**（`java -version` ≥ 21）
- **Maven 3.9+**（`mvn -version` ≥ 3.9）
- **操作系统**：macOS / Linux / Windows
- **内存**：至少 2 GB 可用内存

### 3 步启动

#### 1️⃣ 克隆与构建

```bash
git clone https://github.com/WoAgent/WoAgent.git
cd WoAgent
mvn clean install -DskipTests
```

#### 2️⃣ 配置 LLM Provider

复制 `.env.example` 为 `.env`，填入至少一个 Provider 的 API Key：

```bash
# OpenAI
export LLM_API_KEY="sk-..."
export LLM_BASE_URL="https://api.openai.com"
export LLM_MODEL="gpt-4o"

# 或：阿里云 DashScope
export DASHSCOPE_API_KEY="sk-..."

# 或：DeepSeek
export DEEPSEEK_API_KEY="sk-..."

# 或：Ollama（本地）
export OLLAMA_BASE_URL="http://localhost:11434"
```

#### 3️⃣ 启动 CLI

```bash
./scripts/woagent-start.sh
```

启动成功后，进入 `woagent>` 提示符。

### 第一个示例

```
woagent> 你好，介绍一下你自己

woagent> 创建一个数据分析 Agent，擅长 Python 与 SQL

woagent> list agent

woagent> chat agent-001 "分析一下 sales 表 2026Q1 的销售趋势"
```

---

## 🎬 使用场景

### 场景 1：CLI 快速创建智能体

**适用场景**：个人开发者快速验证想法，创建专属智能体。

```bash
# 启动 CLI
./scripts/woagent-start.sh

# 创建智能体
woagent> 创建一个数据分析 Agent，擅长 Python 与 SQL

# 查看智能体列表
woagent> list agent

# 与智能体对话
woagent> chat agent-001 "分析一下 sales 表 2026Q1 的销售趋势"
```

**价值**：3 分钟创建专属智能体，无需编写代码。

### 场景 2：REST API 集成

**适用场景**：企业将 WoAgent 集成到现有业务系统。

```python
import requests

BASE_URL = "http://localhost:8080/api"

# 1. 登录获取 JWT
token = requests.post(f"{BASE_URL}/auth/login", json={
    "username": "admin",
    "password": "admin123"
}).json()["data"]["accessToken"]

headers = {"Authorization": f"Bearer {token}"}

# 2. 调用 LLM 单轮对话
resp = requests.post(f"{BASE_URL}/llm/chat", headers=headers, json={
    "provider": "openai",
    "model": "gpt-4o",
    "messages": [{"role": "user", "content": "你好"}]
}).json()
print(resp["data"]["content"])
```

**价值**：标准 REST API，无缝集成到现有系统。

### 场景 3：Swarm 团队协作

**适用场景**：复杂任务需要多角色协同完成。

```bash
# 创建 Swarm 团队
woagent> create swarm "内容创作组"

# 添加团队成员
woagent> add member --swarm swarm-001 --role writer --name 小编
woagent> add member --swarm swarm-001 --role reviewer --name 审核

# 团队协作完成任务
woagent> swarm chat swarm-001 "为 WoAgent 写一篇 500 字的产品介绍"
```

**价值**：多角色协同，复杂任务自动分解执行。

### 场景 4：企业级部署（监控、安全）

**适用场景**：生产环境部署，需要完整的监控和安全保障。

```bash
# 启动监控栈
cd woagent-app/monitoring
docker-compose up -d

# 访问监控面板
# Prometheus: http://localhost:9090
# Grafana: http://localhost:3000（admin/admin）
```

**价值**：
- ✅ 完整的可观测性，问题快速定位
- ✅ 企业级安全防护，满足合规要求
- ✅ 多 Provider 兜底，高可用性保障

---

## 📊 实现状态

以下为各核心能力当前实现状态概览（截至 2026-06-26）：

| 能力 | 实现状态 | 完成度 | 说明 |
|------|---------|--------|------|
| **🔌 多 LLM 智能路由** | 已完成 | 100% | 6 大 Provider 实现（含 MokaAI），API Key 轮询，WebClient 调用，故障自动转移 |
| **🤝 Swarm 智能体协作** | 已完成 | 100% | SwarmManager + VotingConsensus（6 种策略）+ LongTaskCoordinator。多 Agent 并发协作测试完成（11 个测试用例） |
| **🧰 工具与技能市场** | 已完成 | 100% | @RegisterTool 自动注册，30+ 工具，ClawHub 集成。工具评分和推荐引擎已实现 |
| **🔗 MCP 协议内建** | 已完成 | 100% | McpServer/Client、stdio 传输、ToolAdapter。MCP 协议端到端测试已完成 |
| **🛡️ 企业级安全体系** | 已完成 | 100% | PromptSanitizer、SecureLLMCaller、4 种沙箱。Jasypt 加密敏感配置，沙箱隔离测试已完成 |
| **📊 全链路可观测性** | 已完成 | 100% | OpenTelemetry + Prometheus + Grafana。JMH 性能基准测试（5 个 Benchmark），LLM Provider Health Indicator 已实现 |
| **⚡ 响应式高并发** | 已完成 | 100% | WebFlux + Netty，Controller 返回 Mono/Flux。Resilience4j 限流已集成 |
| **🧠 动态任务规划** | 已完成 | 100% | DynamicPlanner LLM 驱动任务分解，WorkflowEngine。规划质量评估完善 |
| **🎭 智能体模板** | 已完成 | 100% | 78 个角色模板，14 个部门。系统提示词完整 |
| **💻 REST API** | 已完成 | 100% | 20+ Controller，统一 Response 包装，API 版本化 /api/v1/，8 个 Controller 的 API 测试类 |
| **🖥️ CLI** | 已完成 | 100% | REPL + 意图识别 + 14 Bridge。Flyway 数据库迁移已集成 |
| **🌐 多租户与国际化** | 已完成 | 100% | 多租户隔离（TenantContext + Filter），国际化 i18n（中英文消息资源） |

### 最近更新

本次更新（2026-06-26）完成了所有 P0-P3 优先级功能，以下为新增功能概览：

#### P0 - 核心安全与质量保障

| 功能 | 说明 | 实现文件 |
|------|------|----------|
| **Jasypt 加密** | 敏感配置加密存储，支持 Jasypt + Spring Boot 集成 | `JasyptConfig.java` |
| **API 接口测试** | 8 个 Controller 的完整 API 测试类，覆盖核心业务接口 | `woagent-interface/src/test/` |
| **Flyway 数据库迁移** | 版本化数据库迁移，替代 JPA `ddl-auto: update` | `V1__initial_schema.sql` |
| **API 版本化** | 所有 API 路径统一添加 `/api/v1/` 前缀 | `ApiVersioningConfig.java` |
| **Resilience4j 限流** | API 层集成 Resilience4j RateLimiter，防止接口滥用 | `SecurityConfig.java` |

#### P1 - 性能与功能完善

| 功能 | 说明 | 实现文件 |
|------|------|----------|
| **MokaAI Provider 实现** | 独立实现 MokaAI LLM Service，支持 NanoBanana2 等模型 | `MokaAILLMService.java`，`LLMServiceType.MOKA` |
| **JMH 性能基准测试** | 5 个 Benchmark 类 + BenchmarkRunner，覆盖 LLM 调用、Swarm 协作等核心场景 | `jmh/` 目录 |

#### P2 - 测试与可观测性增强

| 功能 | 说明 | 实现文件 |
|------|------|----------|
| **LLM Provider Health Indicator** | 自定义 HealthIndicator，监控 LLM Provider 可用性 | `LLMProviderHealthIndicator.java` |
| **沙箱隔离测试** | 验证 4 种沙箱（Bubblewrap/Docker/Firejail/Landlock）的隔离效果 | `SandboxIsolationTest.java` |
| **MCP 协议端到端测试** | 验证跨进程工具调用的完整链路 | `McpProtocolE2ETest.java` |
| **多 Agent 并发协作测试** | 11 个测试用例，验证 Swarm 在并发场景下的正确性 | `ConcurrentSwarmCollaborationTest.java` |
| **跨模块 E2E 场景测试** | Agent 生命周期 E2E（10 个测试）+ Swarm 协作 E2E（12 个测试） | `AgentLifecycleE2ETest.java`，`SwarmCollaborationE2ETest.java` |

#### P3 - 企业级特性

| 功能 | 说明 | 实现文件 |
|------|------|----------|
| **多租户支持** | 租户隔离机制，支持 TenantContext + Filter + EntityListener | `TenantContext.java`，`TenantContextFilter.java`，`TenantProperties.java`，`TenantEntityListener.java` |
| **国际化 i18n** | 中英文双语支持，基于 Spring MessageSource | `I18nConfig.java`，`I18nUtil.java`，`MessageConstants.java`，`messages.properties`，`messages_zh_CN.properties` |

---

## 🛠️ 技术栈概览

| 类别 | 技术 | 用途 |
|------|------|------|
| **核心框架** | Java 21、Spring Boot 3.3.4、Spring AI（类型层） | 应用框架与 AI 消息类型定义 |
| **LLM 调用** | WebClient + 自定义 LLMService 抽象 | 多 Provider 热切换，前缀缓存优化 |
| **响应式** | Project Reactor、WebFlux | 非阻塞 I/O，高并发支持 |
| **可观测性** | Prometheus、OpenTelemetry、Micrometer | 指标、追踪、监控 |
| **安全** | Resilience4j、JWT、Sandbox、Jasypt | 熔断限流、认证授权、沙箱隔离、敏感配置加密 |
| **存储** | SQLite/MySQL/PG、Redis、Caffeine | 持久化与缓存 |
| **数据库迁移** | Flyway | 版本化数据库迁移，替代 JPA `ddl-auto: update` |
| **CLI** | Picocli、JLine3 | 命令行交互 |
| **协议** | MCP 2024-11-05 | 工具跨进程互通 |
| **国际化** | Spring MessageSource（i18n） | 多语言支持（中文/英文） |
| **多租户** | TenantContext + Filter | 租户数据隔离与上下文传递 |

---

## 📚 文档导航

| 文档 | 面向读者 | 内容 |
|------|----------|------|
| [🚀 快速开始（5 分钟上手）](docs/public/getting-started.md) | 新用户 | 环境准备、首次启动、第一个对话 |
| [🏗️ 架构设计](docs/public/architecture.md) | 架构师 / 高级开发 | 模块划分、技术栈、关键技术决策 |
| [🔌 API 参考](docs/public/api-reference.md) | 集成开发者 | 全部 HTTP/WebSocket/SSE 端点、错误码、SDK 示例 |
| [❓ 常见问题（FAQ）](docs/public/faq.md) | 所有人 | 与 LangChain/AutoGen 的区别、许可、故障排查 |
| [🗺️ 路线图](docs/public/roadmap.md) | 所有人 | 已完成特性、规划中的功能 |
| [🔒 安全指南](docs/public/security.md) | 安全工程师 | 安全配置、最佳实践、漏洞报告 |
| [📊 可观测性部署](docs/public/observability.md) | 运维人员 | Prometheus + Grafana 部署指南 |

**内部文档**（面向贡献者）：
- [架构设计文档](docs/internal/architect/) - 深度架构设计
- [产品 PRD](docs/internal/prd/) - 产品需求文档
- [贡献指南](CONTRIBUTING.md) - 如何参与贡献

---

## 🤝 社区与支持

我们欢迎所有形式的贡献：Bug 报告、功能建议、代码 PR、文档改进。

### 参与贡献

1. Fork 本仓库
2. 创建特性分支：`git checkout -b feature/awesome-thing`
3. 提交代码：遵循 Java / Spring 编码规范，关键逻辑必须有中文注释
4. 编写测试：单元测试放 `src/test/java/`，Shell 脚本放 `tests/scripts/`
5. 提交 PR 并描述变更

完整贡献流程与代码规范见 [CONTRIBUTING.md](CONTRIBUTING.md)。

### 联系方式

- **GitHub Issues**：[报告问题 / 功能建议](https://github.com/WoAgent/WoAgent/issues)
- **GitHub Discussions**：[讨论交流](https://github.com/WoAgent/WoAgent/discussions)
- **许可证**：[MIT License](LICENSE)

---

## 🙏 致谢

WoAgent 的诞生离不开以下优秀的开源项目：

- **Spring Boot / Spring WebFlux**：核心框架
- **Spring AI**：消息类型定义和 Function Calling 适配
- **Project Reactor**：响应式编程基石
- **Resilience4j**：弹性设计
- **OpenTelemetry / Micrometer**：可观测性
- **Picocli / JLine3**：CLI 体验
- **Caffeine / Redis**：缓存层
- **SQLite / MySQL / PostgreSQL**：数据持久化

---

<p align="center">
  <b>WoAgent</b> · 让企业级 AI 智能体协作变得简单、可靠、可观测。<br>
  <sub>Built with Java 21 · Spring Boot 3.3.4 · WebFlux</sub>
</p>
