<p align="center">
  <img src="https://img.shields.io/badge/Java-21-orange?logo=openjdk" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.3.4-green?logo=spring" alt="Spring Boot">
  <img src="https://img.shields.io/badge/Spring%20AI-1.0.0--M5-blue?logo=spring" alt="Spring AI">
  <img src="https://img.shields.io/badge/License-MIT-yellow" alt="License">
</p>

<h1 align="center">🤖 WoAgent</h1>

<p align="center">
  <strong>Enterprise Multi-Agent Collaboration Framework</strong><br>
  Enabling AI agents to collaborate, divide work, and deliver like a team
</p>

<p align="center">
  <a href="#-quick-start-">🚀 Quick Start</a> •
  <a href="#-core-capabilities-">✨ Core Capabilities</a> •
  <a href="#️-architecture-design-">🏗️ Architecture</a> •
  <a href="#-use-cases-">🎬 Use Cases</a> •
  <a href="#-documentation-">📚 Docs</a>
</p>

---

## 📖 Project Vision

### Why WoAgent?

Enterprise AI adoption is shifting from "single-point conversations" to "multi-agent collaboration," yet existing frameworks face three major challenges:

| Challenge | Current Pain Points |
|-----------|---------------------|
| **Model Silos** | Inconsistent LLM Provider interfaces, high switching costs, no failover |
| **Collaboration Difficulty** | Lack of standardized mechanisms for multi-agent teaming, task handoff, and consensus decision-making |
| **Production Readiness** | Enterprise capabilities like security, monitoring, rate limiting, and sandboxing must be built from scratch |

**WoAgent's Solution**: Build a **reactive, observable, resilient** multi-agent runtime on Java 21 + Spring Boot 3.3.4 + Spring AI, encapsulating "LLM reasoning, tool invocation, context management, and Swarm collaboration" into production-ready enterprise capabilities out of the box.

### Target Users

| Role | Core Value |
|------|------------|
| 🏢 **Enterprise Decision Makers** | Reduce AI adoption costs, build reusable agent assets |
| 🏗️ **Architects** | Clear layered architecture, extensible technical design |
| 👨‍💻 **Developers** | Annotation-based tool registration, configure-and-connect to LLMs |
| 🔧 **Operations** | Built-in Prometheus + Grafana monitoring stack |

---

## ✨ Core Capabilities

WoAgent is built around **8 core capabilities**, covering the complete chain from model integration to production deployment.

### 🎯 Capability Matrix

| Capability | Problem Solved | Design Philosophy | Value Delivered |
|------------|---------------|-------------------|-----------------|
| **🔌 Multi-LLM Intelligent Routing** | Single provider risk, no failover | 6+ Providers with hot-switching, API Key rotation + automatic failover | Multi-Provider redundancy, seamless failover |
| **🤝 Swarm Agent Collaboration** | Lack of standardized multi-agent collaboration | Team formation, consensus voting, task handoff, simulating real team collaboration | Automatic decomposition of complex tasks, multi-role collaboration |
| **🧰 Tool & Skill Marketplace** | Dispersed tools, redundant development | Unified discovery, rating, recommendation, auto-registration (`@RegisterTool`) | High tool reuse rate, 30+ built-in tools |
| **🔗 Built-in MCP Protocol** | Difficulty in cross-process tool invocation | Built-in MCP Server/Client (2024-11-05 protocol), seamless integration with business tools | Cross-process, cross-language tool interoperability |
| **🛡️ Enterprise Security System** | Prompt injection, tool abuse, data leakage | Multi-layer defense: Prompt sanitization → circuit breaker/rate limiting → multi-level sandbox isolation | Production-safe and controllable |
| **📊 Full-Stack Observability** | AI call black box, hard to troubleshoot | Metrics + Tracing + Event broadcasting trinity, built-in Grafana dashboards | Fast problem localization, visualized metrics |
| **⚡ Reactive High Concurrency** | Low throughput in traditional blocking architectures | Core services return `Mono/Flux`, WebFlux + Netty non-blocking | Non-blocking I/O, high concurrency support |
| **🧠 Dynamic Task Planning** | High cost of manual task decomposition | LLM-driven task decomposition + workflow generation + tool reasoning | Automated complex task processing |

### 🔌 Multi-LLM Intelligent Routing

**Problem Solved**: Enterprises often need to integrate multiple LLM Providers (OpenAI, Alibaba Cloud, DeepSeek, etc.) but face inconsistent interfaces, no failover, and chaotic key management.

**How It Works**:
- `LLMServiceManager` has built-in 6 Providers: DeepSeek / OpenAI / Alibaba Cloud DashScope / Ollama / VLLM / MokaAI
- Multi API Key rotation support, automatic failover to backup keys on single key failure
- Unified `LLMService` interface, transparent switching for business logic

**Value Delivered**:
- ✅ Multi-Provider support, single Provider failure doesn't affect business
- ✅ Cost optimization: select the most cost-effective model based on task complexity
- ✅ Flexible extension: add a new Provider by implementing the interface, no business code changes needed

### 🤝 Swarm Agent Collaboration

**Problem Solved**: Complex tasks often require multiple roles to collaborate (e.g., Product Manager + Developer + Tester), but existing frameworks lack standardized multi-agent collaboration mechanisms.

**How It Works**:
- `SwarmManager` manages agent teams, supporting team creation/deletion, member add/remove
- `VotingConsensus` implements consensus voting, multiple agents vote on proposals
- `LongTaskCoordinator` handles long task handoffs, supports task flow between different agents

**Value Delivered**:
- ✅ Automatic decomposition of complex tasks, multi-role collaborative completion
- ✅ Simulates real team collaboration, supporting role division (PM, dev, QA, etc.)
- ✅ Consensus decision-making mechanism, avoiding single-point decision risk

### 🧰 Tool & Skill Marketplace

**Problem Solved**: Tools are scattered across modules with severe redundant development; lack of unified discovery and recommendation mechanisms.

**How It Works**:
- `ToolMarketManager` + `SkillMarketManager` (ClawHub) implement unified tool/skill marketplace
- `@RegisterTool` annotation for automatic registration, scanned and registered at startup
- Supports tool rating, recommendation, and search, intelligently matching the best tool

**Value Delivered**:
- ✅ High tool reuse rate, eliminating redundant development
- ✅ 30+ built-in tools (Web search, code execution, file operations, etc.)
- ✅ Register custom tools in 3 lines: `@RegisterTool public String myTool() { ... }`

### 🔗 Built-in MCP Protocol

**Problem Solved**: Tools implemented in different processes and languages have difficulty interoperating, requiring a standardized protocol.

**How It Works**:
- Built-in MCP Server/Client, implementing the 2024-11-05 protocol version
- Business-side `ToolRegistry` seamlessly interoperates with MCP tools
- Supports stdio transport, compatible with any MCP-compatible tool service

**Value Delivered**:
- ✅ Cross-process, cross-language tool interoperability
- ✅ Integration with open-source MCP tool ecosystem (e.g., DuckDuckGo, filesystem tools)
- ✅ Standardized protocol, reducing tool integration costs

### 🛡️ Enterprise Security System

**Problem Solved**: AI applications face multiple security threats including prompt injection, tool abuse, and data leakage.

**How It Works**:
- **Input Security**: `PromptSanitizer` cleanses user input, preventing prompt injection attacks
- **Call Security**: `SecureLLMCaller` implements circuit breaker and rate limiting, preventing runaway LLM calls
- **Execution Security**: Multi-level `Sandbox` (Bubblewrap / Docker / Firejail / Landlock) isolates tool execution
- **Audit Trail**: Complete audit logs for critical operations

**Value Delivered**:
- ✅ Production-safe and controllable, meeting enterprise compliance requirements
- ✅ Tool execution risk isolation, preventing malicious code from affecting the host system
- ✅ Complete audit trail, traceable issues

### 📊 Full-Stack Observability

**Problem Solved**: AI call chains are complex, making troubleshooting difficult; lack of monitoring for key metrics like cost and performance.

**How It Works**:
- **Metrics Monitoring**: Micrometer + Prometheus, exposing LLM call volume, latency, error rate, and other metrics
- **Distributed Tracing**: OpenTelemetry OTLP/gRPC, tracing complete call chains
- **Event Broadcasting**: Custom `@Observe` annotation, automatic broadcasting of key events
- **Visualization**: Pre-built Grafana dashboards, ready to use

**Value Delivered**:
- ✅ Fast problem localization, complete call chain tracing
- ✅ Cost visualization, precise tracking of per-call LLM costs
- ✅ Performance bottlenecks visible at a glance, supporting continuous optimization

### ⚡ Reactive High Concurrency

**Problem Solved**: Traditional blocking architectures have low throughput and poor resource utilization in high-concurrency scenarios.

**How It Works**:
- Core services return `Mono<T>` / `Flux<T>`, non-blocking I/O
- Web layer based on Spring WebFlux + Netty, event-driven architecture
- CLI internally uses `ServiceBridge` for serialized calls, compatible with reactive

**Value Delivered**:
- ✅ Non-blocking I/O architecture, supporting high-concurrency LLM calls
- ✅ Significantly better resource utilization than traditional blocking architectures
- ✅ Low-latency response, event-driven architecture

### 🧠 Dynamic Task Planning

**Problem Solved**: High cost of manual task decomposition, lacking automated task planning and orchestration capabilities.

**How It Works**:
- `DynamicPlanner` based on LLM-driven task decomposition
- Automatically identifies task dependencies, generates structured execution plans
- Supports tool reasoning, automatically selecting the best tools for sub-task execution

**Value Delivered**:
- ✅ Automated complex task processing, reducing manual intervention
- ✅ High-quality task decomposition with accurate dependency identification
- ✅ Supports workflow templates, one-click execution for common tasks

### 🎭 Built-in Agent Templates

WoAgent provides **14 departments, 78 professional role templates**, covering investment, engineering, marketing, design, sales, product, project management, testing, support, spatial computing, specialized fields, academia, game development, and strategic planning.

#### Department & Role Overview

| Department | Roles | Representative Roles |
|------------|-------|----------------------|
| **💰 Investment** | 12 | Warren Buffett, Benjamin Graham, Charlie Munger, Peter Lynch, Cathie Wood |
| **🛠️ Engineering** | 12 | Frontend Developer, Backend Developer, AI Engineer, DevOps, Security Engineer, Code Reviewer, SRE, Database Engineer, Mobile Developer, Data Engineer, Platform Engineer, MCP Builder |
| **📢 Marketing** | 11 | Growth Hacker, Content Creator, SEO Specialist, Xiaohongshu Operations, Bilibili Strategy, Douyin Strategy, WeChat Marketing, Zhihu Strategy, Weibo Strategy, Cross-border E-commerce, Private Domain Operations |
| **🎨 Design** | 4 | UI Designer, UX Researcher, Brand Guardian, Image Prompt Engineer |
| **💼 Sales** | 4 | Outbound Strategist, Opportunity Coach, Solution Strategist, Sales Engineer |
| **📋 Product** | 4 | Product Manager, Sprint Prioritizer, Trend Researcher, Feedback Synthesizer |
| **📊 Project Management** | 3 | Project Producer, Project Shepherd, Jira Workflow Automation |
| **🧪 Testing** | 5 | Evidence Collector, Reality Checker, Performance Benchmark, API Testing, Accessibility Audit |
| **🎧 Support** | 4 | Customer Response, Analysis Report, Financial Tracking, Legal Compliance |
| **🥽 Spatial Computing** | 2 | XR Architect, visionOS Engineer |
| **⚡ Specialized** | 4 | Agent Orchestrator, Blockchain Security Audit, Healthcare Marketing Compliance, Cloud Architect, Data Scientist |
| **🎓 Academic** | 4 | Anthropologist, Geographer, Historian, Psychologist |
| **🎮 Game Development** | 4 | Game Designer, Unity Architect, Unreal Engineer, Narrative Writer |
| **🎯 Strategy** | 4 | Business Strategist, Competitive Analyst, Innovation Strategist, Digital Transformation |

#### Template Structure

Each template includes:
- **Role Definition**: Type, role name, category, expertise, description
- **Capability List**: Core capability list
- **Tool Configuration**: Available tool list
- **Behavior Constraints**: Behavioral boundaries and principles
- **Soul System**: Personality traits, cognitive characteristics, values, communication style
- **System Prompt**: Detailed role instructions

#### Usage Example

```bash
# Create a Buffett-style investment advisor
woagent> create agent --template investment/warren_buffett --name "Value Investment Advisor"

# Create a frontend developer
woagent> create agent --template engineering/frontend-developer --name "Frontend Developer"

# Create a Xiaohongshu operations expert
woagent> create agent --template marketing/xiaohongshu-operator --name "Xiaohongshu Operator"

# Form a cross-department collaboration team
woagent> create swarm "Product Launch Team"
woagent> add member --swarm swarm-001 --role product/product-manager --name "Product Manager"
woagent> add member --swarm swarm-001 --role engineering/frontend-developer --name "Frontend"
woagent> add member --swarm swarm-001 --role marketing/content-creator --name "Content Operations"
```

Template configuration files:
- `woagent-app/src/main/resources/agent-templates.yml` - Basic agile team templates (5 roles)
- `woagent-app/src/main/resources/builtin-agent-templates.yml` - Professional role template library (78 roles)

---

## 🏗️ Architecture Design

### Layered Architecture

WoAgent adopts a **four-layer architecture** with clear responsibilities and easy extensibility:

```mermaid
graph TD
    subgraph Entry["🚪 Entry Layer"]
        CLI["CLI<br/>REPL / Intent / Bridge"]
        REST["REST API<br/>WebFlux"]
        BOOT["Application<br/>Spring Boot"]
    end

    subgraph Business["💼 Business Layer"]
        SM["SwarmManager<br/>Team Collaboration"]
        TM["TaskManager<br/>Task Scheduling"]
        WFE["WorkflowEngine<br/>Workflow"]
        SK["SkillManager<br/>Skill Execution"]
        TL["ToolMarket<br/>Tool Marketplace"]
        MC["MCP<br/>Protocol Interop"]
    end

    subgraph Core["🧠 Core Layer"]
        AG["Agent<br/>Agent Core"]
        CTX["Context<br/>Context Management"]
        MEM["Memory<br/>Memory System"]
        LLM["LLM Router<br/>Model Routing"]
        SEC["Security<br/>Security Protection"]
        OBS["Observability<br/>Observability"]
    end

    subgraph Infra["🔧 Infrastructure Layer"]
        DB[("Database<br/>SQLite/MySQL/PG")]
        CACHE[("Cache<br/>Caffeine/Redis")]
        MQ["Message Queue<br/>Quartz"]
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

### Key Technical Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| **Programming Language** | Java 21 | Mature enterprise ecosystem, virtual threads boost concurrency performance |
| **Application Framework** | Spring Boot 3.3.4 | Out-of-the-box, comprehensive enterprise support |
| **AI Integration** | Custom LLMService abstraction + WebClient | Lightweight LLM call layer based on WebClient, supporting multi-Provider hot-switching, Spring AI for message type definitions and Function Calling adaptation |
| **Reactive** | Project Reactor + WebFlux | Non-blocking I/O, excellent performance in high-concurrency scenarios |
| **Data Storage** | SQLite/MySQL/PG | Smooth transition from embedded to enterprise |
| **Observability** | Prometheus + OpenTelemetry | Industry standard, mature ecosystem |
| **Resilience** | Resilience4j | One-stop solution for circuit breaker, rate limiting, and retry |

### Design Patterns Applied

- **Strategy Pattern**: `LLMService` interface with 6 Provider strategy implementations
- **Factory Pattern**: `ContextBackendFactory` creates in-memory/SQLite backends based on configuration
- **Observer Pattern**: `EventBus` event bus, `@Observe` annotation for automatic broadcasting
- **Template Method**: `AgentLoopFactory` defines the agent execution loop skeleton
- **Chain of Responsibility**: `PromptSanitizer` multi-layer sanitization chain

### Extensibility Design

- **Plugin-style Tool Registration**: `@RegisterTool` annotation, integrate custom tools in 3 lines
- **SPI Extension Points**: Provider, Sandbox, ContextBackend, and other core components are extensible
- **MCP Protocol Interoperability**: Compatible with any MCP-compatible external tool service

---

## 🚀 Quick Start

### Requirements

- **Java 21 LTS** (`java -version` ≥ 21)
- **Maven 3.9+** (`mvn -version` ≥ 3.9)
- **Operating System**: macOS / Linux / Windows
- **Memory**: At least 2 GB available memory

### 3-Step Startup

#### 1️⃣ Clone & Build

```bash
git clone https://github.com/WoAgent/WoAgent.git
cd WoAgent
mvn clean install -DskipTests
```

#### 2️⃣ Configure LLM Provider

Copy `.env.example` to `.env` and fill in at least one Provider's API Key:

```bash
# OpenAI
export LLM_API_KEY="sk-..."
export LLM_BASE_URL="https://api.openai.com"
export LLM_MODEL="gpt-4o"

# Or: Alibaba Cloud DashScope
export DASHSCOPE_API_KEY="sk-..."

# Or: DeepSeek
export DEEPSEEK_API_KEY="sk-..."

# Or: Ollama (local)
export OLLAMA_BASE_URL="http://localhost:11434"
```

#### 3️⃣ Start CLI

```bash
./scripts/woagent-start.sh
```

Once started successfully, you'll enter the `woagent>` prompt.

### First Example

```
woagent> Hello, introduce yourself

woagent> Create a data analysis agent, skilled in Python and SQL

woagent> list agent

woagent> chat agent-001 "Analyze the sales trends for the sales table in Q1 2026"
```

---

## 🎬 Use Cases

### Scenario 1: Quick Agent Creation via CLI

**Use Case**: Individual developers quickly validating ideas and creating personal agents.

```bash
# Start CLI
./scripts/woagent-start.sh

# Create an agent
woagent> Create a data analysis agent, skilled in Python and SQL

# List agents
woagent> list agent

# Chat with agent
woagent> chat agent-001 "Analyze the sales trends for the sales table in Q1 2026"
```

**Value**: Create a personal agent in 3 minutes, no coding required.

### Scenario 2: REST API Integration

**Use Case**: Enterprises integrating WoAgent into existing business systems.

```python
import requests

BASE_URL = "http://localhost:8080/api"

# 1. Login to get JWT
token = requests.post(f"{BASE_URL}/auth/login", json={
    "username": "admin",
    "password": "admin123"
}).json()["data"]["accessToken"]

headers = {"Authorization": f"Bearer {token}"}

# 2. Single-round LLM chat
resp = requests.post(f"{BASE_URL}/llm/chat", headers=headers, json={
    "provider": "openai",
    "model": "gpt-4o",
    "messages": [{"role": "user", "content": "Hello"}]
}).json()
print(resp["data"]["content"])
```

**Value**: Standard REST API, seamless integration into existing systems.

### Scenario 3: Swarm Team Collaboration

**Use Case**: Complex tasks requiring multi-role collaboration.

```bash
# Create a Swarm team
woagent> create swarm "Content Creation Team"

# Add team members
woagent> add member --swarm swarm-001 --role writer --name Editor
woagent> add member --swarm swarm-001 --role reviewer --name Reviewer

# Team collaboration to complete a task
woagent> swarm chat swarm-001 "Write a 500-word product introduction for WoAgent"
```

**Value**: Multi-role collaboration, automatic decomposition and execution of complex tasks.

### Scenario 4: Enterprise Deployment (Monitoring, Security)

**Use Case**: Production deployment requiring complete monitoring and security assurance.

```bash
# Start monitoring stack
cd woagent-app/monitoring
docker-compose up -d

# Access monitoring dashboards
# Prometheus: http://localhost:9090
# Grafana: http://localhost:3000 (admin/admin)
```

**Value**:
- ✅ Complete observability, fast problem localization
- ✅ Enterprise-grade security protection, compliance-ready
- ✅ Multi-Provider redundancy, high availability assurance

---

## 📊 Implementation Status

The following is an overview of the current implementation status of each core capability (as of 2026-06-26):

| Capability | Status | Completion | Description |
|------------|--------|------------|-------------|
| **🔌 Multi-LLM Intelligent Routing** | Complete | 100% | 6 Provider implementations (including MokaAI), API Key rotation, WebClient invocation, automatic failover |
| **🤝 Swarm Agent Collaboration** | Complete | 100% | SwarmManager + VotingConsensus (6 strategies) + LongTaskCoordinator. Multi-agent concurrent collaboration tests completed (11 test cases) |
| **🧰 Tool & Skill Marketplace** | Complete | 100% | @RegisterTool auto-registration, 30+ tools, ClawHub integration. Tool rating and recommendation engine implemented |
| **🔗 Built-in MCP Protocol** | Complete | 100% | McpServer/Client, stdio transport, ToolAdapter. MCP protocol end-to-end tests completed |
| **🛡️ Enterprise Security System** | Complete | 100% | PromptSanitizer, SecureLLMCaller, 4 sandbox types. Jasypt encryption for sensitive config, sandbox isolation tests completed |
| **📊 Full-Stack Observability** | Complete | 100% | OpenTelemetry + Prometheus + Grafana. JMH performance benchmarks (5 Benchmarks), LLM Provider Health Indicator implemented |
| **⚡ Reactive High Concurrency** | Complete | 100% | WebFlux + Netty, Controllers return Mono/Flux. Resilience4j rate limiting integrated |
| **🧠 Dynamic Task Planning** | Complete | 100% | DynamicPlanner LLM-driven task decomposition, WorkflowEngine. Planning quality assessment refined |
| **🎭 Agent Templates** | Complete | 100% | 78 role templates, 14 departments. Complete system prompts |
| **💻 REST API** | Complete | 100% | 20+ Controllers, unified Response wrapper, API versioning /api/v1/, 8 Controller API test classes |
| **🖥️ CLI** | Complete | 100% | REPL + intent recognition + 14 Bridges. Flyway database migration integrated |
| **🌐 Multi-Tenancy & i18n** | Complete | 100% | Multi-tenant isolation (TenantContext + Filter), internationalization i18n (Chinese/English message resources) |

### Recent Updates

This update (2026-06-26) completes all P0-P3 priority features. The following is an overview of newly added features:

#### P0 - Core Security & Quality Assurance

| Feature | Description | Implementation File |
|---------|-------------|---------------------|
| **Jasypt Encryption** | Encrypted storage of sensitive configuration, Jasypt + Spring Boot integration | `JasyptConfig.java` |
| **API Interface Testing** | Complete API test classes for 8 Controllers, covering core business interfaces | `woagent-interface/src/test/` |
| **Flyway Database Migration** | Versioned database migration, replacing JPA `ddl-auto: update` | `V1__initial_schema.sql` |
| **API Versioning** | All API paths uniformly prefixed with `/api/v1/` | `ApiVersioningConfig.java` |
| **Resilience4j Rate Limiting** | API layer integrated with Resilience4j RateLimiter, preventing interface abuse | `SecurityConfig.java` |

#### P1 - Performance & Feature Enhancement

| Feature | Description | Implementation File |
|---------|-------------|---------------------|
| **MokaAI Provider Implementation** | Independent implementation of MokaAI LLM Service, supporting NanoBanana2 and other models | `MokaAILLMService.java`, `LLMServiceType.MOKA` |
| **JMH Performance Benchmarks** | 5 Benchmark classes + BenchmarkRunner, covering LLM calls, Swarm collaboration, and other core scenarios | `jmh/` directory |

#### P2 - Testing & Observability Enhancement

| Feature | Description | Implementation File |
|---------|-------------|---------------------|
| **LLM Provider Health Indicator** | Custom HealthIndicator, monitoring LLM Provider availability | `LLMProviderHealthIndicator.java` |
| **Sandbox Isolation Tests** | Verification of isolation effectiveness for 4 sandbox types (Bubblewrap/Docker/Firejail/Landlock) | `SandboxIsolationTest.java` |
| **MCP Protocol End-to-End Tests** | Verifying the complete cross-process tool invocation chain | `McpProtocolE2ETest.java` |
| **Multi-Agent Concurrent Collaboration Tests** | 11 test cases, verifying Swarm correctness under concurrent scenarios | `ConcurrentSwarmCollaborationTest.java` |
| **Cross-Module E2E Scenario Tests** | Agent lifecycle E2E (10 tests) + Swarm collaboration E2E (12 tests) | `AgentLifecycleE2ETest.java`, `SwarmCollaborationE2ETest.java` |

#### P3 - Enterprise Features

| Feature | Description | Implementation File |
|---------|-------------|---------------------|
| **Multi-Tenancy Support** | Tenant isolation mechanism, supporting TenantContext + Filter + EntityListener | `TenantContext.java`, `TenantContextFilter.java`, `TenantProperties.java`, `TenantEntityListener.java` |
| **Internationalization (i18n)** | Chinese/English bilingual support, based on Spring MessageSource | `I18nConfig.java`, `I18nUtil.java`, `MessageConstants.java`, `messages.properties`, `messages_zh_CN.properties` |

---

## 🛠️ Technology Stack Overview

| Category | Technology | Purpose |
|----------|-----------|---------|
| **Core Framework** | Java 21, Spring Boot 3.3.4, Spring AI (type layer) | Application framework and AI message type definitions |
| **LLM Invocation** | WebClient + Custom LLMService abstraction | Multi-Provider hot-switching, prefix cache optimization |
| **Reactive** | Project Reactor, WebFlux | Non-blocking I/O, high concurrency support |
| **Observability** | Prometheus, OpenTelemetry, Micrometer | Metrics, tracing, monitoring |
| **Security** | Resilience4j, JWT, Sandbox, Jasypt | Circuit breaker/rate limiting, authentication/authorization, sandbox isolation, sensitive config encryption |
| **Storage** | SQLite/MySQL/PG, Redis, Caffeine | Persistence and caching |
| **Database Migration** | Flyway | Versioned database migration, replacing JPA `ddl-auto: update` |
| **CLI** | Picocli, JLine3 | Command-line interaction |
| **Protocol** | MCP 2024-11-05 | Cross-process tool interoperability |
| **Internationalization** | Spring MessageSource (i18n) | Multi-language support (Chinese/English) |
| **Multi-Tenancy** | TenantContext + Filter | Tenant data isolation and context propagation |

---

## 📚 Documentation

| Document | Target Audience | Content |
|----------|----------------|---------|
| [🚀 Quick Start (5 Minutes)](docs/public/getting-started.md) | New Users | Environment setup, first launch, first conversation |
| [🏗️ Architecture](docs/public/architecture.md) | Architects / Senior Developers | Module breakdown, technology stack, key technical decisions |
| [🔌 API Reference](docs/public/api-reference.md) | Integration Developers | All HTTP/WebSocket/SSE endpoints, error codes, SDK examples |
| [❓ FAQ](docs/public/faq.md) | Everyone | Differences from LangChain/AutoGen, licensing, troubleshooting |
| [🗺️ Roadmap](docs/public/roadmap.md) | Everyone | Completed features, planned features |
| [🔒 Security Guide](docs/public/security.md) | Security Engineers | Security configuration, best practices, vulnerability reporting |
| [📊 Observability Deployment](docs/public/observability.md) | Operations | Prometheus + Grafana deployment guide |

**Internal Documentation** (for contributors):
- [Architecture Design Docs](docs/internal/architect/) - In-depth architecture design
- [Product PRD](docs/internal/prd/) - Product requirements document
- [Contribution Guide](CONTRIBUTING.md) - How to contribute

---

## 🤝 Community & Support

We welcome all forms of contribution: Bug reports, feature suggestions, code PRs, documentation improvements.

### Contributing

1. Fork this repository
2. Create a feature branch: `git checkout -b feature/awesome-thing`
3. Commit code: Follow Java / Spring coding standards, key logic must have Chinese comments
4. Write tests: Unit tests in `src/test/java/`, shell scripts in `tests/scripts/`
5. Submit a PR describing the changes

See [CONTRIBUTING.md](CONTRIBUTING.md) for the complete contribution process and code standards.

### Contact

- **GitHub Issues**: [Report Issues / Feature Suggestions](https://github.com/WoAgent/WoAgent/issues)
- **GitHub Discussions**: [Discussions](https://github.com/WoAgent/WoAgent/discussions)
- **License**: [MIT License](LICENSE)

---

## 🙏 Acknowledgments

WoAgent would not exist without the following outstanding open-source projects:

- **Spring Boot / Spring WebFlux**: Core framework
- **Spring AI**: Message type definitions and Function Calling adaptation
- **Project Reactor**: Reactive programming foundation
- **Resilience4j**: Resilient design
- **OpenTelemetry / Micrometer**: Observability
- **Picocli / JLine3**: CLI experience
- **Caffeine / Redis**: Cache layer
- **SQLite / MySQL / PostgreSQL**: Data persistence

---

<p align="center">
  <b>WoAgent</b> · Making enterprise AI agent collaboration simple, reliable, and observable.<br>
  <sub>Built with Java 21 · Spring Boot 3.3.4 · WebFlux</sub>
</p>