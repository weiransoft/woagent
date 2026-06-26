# ADR-003：8 模块分层架构（基础/能力/接口/入口）

- **状态**：已采纳（Accepted）
- **日期**：2026-06-12
- **决策者**：架构师
- **影响范围**：`pom.xml` 顶层模块声明、CI 构建、依赖方向

---

## 1. 背景（Context）

WoAgent 同时面对三组矛盾：

1. **AI 能力快速演进** vs **核心引擎稳定**：LLM provider、Tool 类型、Skill 模板需要频繁新增，但 Agent 主循环、Context 模型不能被破坏。
2. **多入口形态共存** vs **业务逻辑复用**：CLI（`woagent-cli`）、REST API（`woagent-interface`）、Spring Boot 启动器（`woagent-app`）需要共享同一套业务规则。
3. **单仓库 vs 多团队协作**：核心引擎、业务规则、API 适配分属不同小组，需要明确的依赖边界和构建顺序。

若采用传统的"按技术分层"（controller/service/dao），会导致：

- 上层入口变化（新增 gRPC、CLI）必须修改 service 层引用。
- 业务变更（新增 Tool 类型）会让 dao 同步变更，破坏接口稳定性。
- 测试无法局部隔离，CI 必须全量构建。

## 2. 决策（Decision）

**采用 8 模块四层架构（基础 → 能力 → 接口 → 入口）**，严格按"上层依赖下层，禁止反向依赖"组织 Maven 多模块项目。

```mermaid
graph TD
    subgraph L4["入口层 (Entry)"]
        APP["woagent-app<br/>Spring Boot 启动器"]
        CLI["woagent-cli<br/>JLine3 + REPL"]
    end

    subgraph L3["接口层 (Interface)"]
        IF["woagent-interface<br/>REST + WebFlux + Security"]
    end

    subgraph L2["能力层 (Capability)"]
        BIZ["woagent-business<br/>业务规则 + Swarm/Skill/Workflow/MCP"]
        CORE["woagent-core<br/>引擎: LLM/Context/Memory/Security"]
    end

    subgraph L1["基础层 (Foundation)"]
        PLG["woagent-plugins<br/>插件骨架"]
        COM["woagent-common<br/>Response/ErrorCode/Utils"]
        BOM["woagent-bom<br/>BOM 版本管理"]
    end

    APP --> IF
    APP --> BIZ
    APP --> CORE
    APP --> CLI
    CLI --> BIZ
    CLI --> CORE
    IF --> BIZ
    IF --> CORE
    IF --> PLG
    BIZ --> CORE
    BIZ --> PLG
    BIZ --> COM
    CORE --> COM
    PLG --> CORE
    BOM -.版本管理.-> COM
    BOM -.版本管理.-> CORE
    BOM -.版本管理.-> BIZ
    BOM -.版本管理.-> IF
    BOM -.版本管理.-> APP
    BOM -.版本管理.-> CLI
    BOM -.版本管理.-> PLG
```

### 2.1 各层职责与禁止规则

| 层 | 模块 | 职责 | 禁止 |
|----|------|------|------|
| 入口层 | `woagent-app` / `woagent-cli` | 启动、组装、Profile 切换 | 写业务逻辑 |
| 接口层 | `woagent-interface` | REST 路由、DTO、Security、AOP | 调用数据库/直接访问 core 内部类 |
| 能力层 | `woagent-business` | 业务规则、Swarm/Skill/Workflow/MCP/Tool Market | 依赖 `woagent-interface` |
| 能力层 | `woagent-core` | 引擎：`LLMServiceManager / ContextManager / MemoryManager / SecurityManager` | 依赖 `woagent-business` |
| 基础层 | `woagent-plugins` | 插件 SPI 骨架 | 包含任何业务实现 |
| 基础层 | `woagent-common` | `Response<T>` / `PageResponse<T>` / `ErrorCode` / `StringUtils` | 依赖任何上层模块 |
| 基础层 | `woagent-bom` | `dependencyManagement` 统一版本 | 包含 Java 源码 |

### 2.2 实际依赖关系（已由 `pom.xml` 验证）

| 源 | 依赖目标 | 证据 |
|----|----------|------|
| `woagent-app` | `woagent-core/plugins/business/interface/cli` | `woagent-app/pom.xml:22-49` |
| `woagent-cli` | `woagent-core/business` | `woagent-cli/pom.xml:35-44` |
| `woagent-interface` | `woagent-common/core/plugins/business` | `woagent-interface/pom.xml:22-45` |
| `woagent-business` | `woagent-common/core/plugins` | `woagent-business/pom.xml:22-45` |
| `woagent-core` | `woagent-common` | `woagent-core/pom.xml:22-25` |
| `woagent-plugins` | `woagent-core` | `woagent-plugins/pom.xml:22-25` |
| `woagent-common` | （无） | `woagent-common/pom.xml` 顶层依赖 |

## 3. 备选方案

| 方案 | 优点 | 否决理由 |
|------|------|----------|
| 单一 fat-jar | 构建简单、调试方便 | 无法局部编译；CI 慢；团队冲突频繁 |
| 3 模块（core/business/api） | 简单 | CLI 与 Web 共用 `api` 模块会让 CLI 引入 web 依赖 |
| 6 模块（拆出 security/observability/llm） | 单一职责 | 过度拆分导致"接口倒挂"，`woagent-core` 失去统辖地位 |
| 按业务域拆分（agent-module/task-module） | DDD 风格 | 业务域之间相互调用密集，跨域导入会破坏封装 |
| 12+ 模块（按子系统拆分） | 高度解耦 | WoAgent 体量（8 万行级）拆 12+ 模块反而增加维护成本 |

## 4. 后果（Consequences）

### 4.1 正面

- **依赖方向单一**：编译时通过 Maven `dependency` 强制执行，避免循环依赖。
- **局部构建加速**：`mvn -pl woagent-core -am compile` 即可单独验证核心引擎；CI 可按模块并行。
- **可替换性**：未来若要把 CLI 拆为独立仓库，仅保留 `woagent-cli` + 业务模块依赖即可，核心无需改动。
- **测试隔离清晰**：单元测试在 `src/test/java`（业务模块），集成测试在 `tests/`（顶层），物理路径强制分离。
- **多入口可插拔**：`woagent-app` 通过 `scanBasePackages`（`WoAgentApplication.java:52-60`）聚合七个包，按 `Profile` 决定是否装配 Web / Security / R2DBC。

### 4.2 负面 / 代价

- **包冲突风险**：7 个根包同属 `com.weiransoft.woagent.*`，IDE 索引需加载全部模块。
- **重复打包**：CLI 与 app 都依赖 `woagent-core`，但需要分别构建可执行 jar。
- **跨模块重构成本**：例如 `woagent-core` 的工具类想升级到 `woagent-common` 时，需修改 4+ 模块的依赖。
- **`woagent-plugins` 暂为骨架**：当前仅 `pom.xml`，无 Java 源码（见 `docs/architecture_design.md:115-122`），需在下一迭代补齐 SPI。

## 5. 实施细节

### 5.1 包扫描策略

`WoAgentApplication` 显式声明 `scanBasePackages`（`WoAgentApplication.java:52-60`）：

```java
scanBasePackages = {
    "com.weiransoft.woagent.app",
    "com.weiransoft.woagent.business",
    "com.weiransoft.woagent.core",
    "com.weiransoft.woagent.plugins",
    "com.weiransoft.woagent.cli",
    "com.weiransoft.woagent.api",
    "com.weiransoft.woagent.interfaces"
}
```

### 5.2 Profile 切换与模块裁剪

`application.yml:116-199` 定义的 `cli` profile 排除 8 个 Spring Boot AutoConfiguration（`SecurityAutoConfiguration` / `R2dbcAutoConfiguration` / `WebSocketServletAutoConfiguration` 等），让 CLI 模式下不引入 `woagent-interface` 的 Servlet 依赖冲突。

### 5.3 跨模块 Bridge 模式

CLI 中 `ServiceBridge`（`woagent-cli/.../bridge/ServiceBridge.java`）聚合 14 个 Bridge，每个 Bridge 单一职责、**不实现业务逻辑**，仅做委托。这是"入口层依赖能力层但不污染能力层"的关键解耦点。

## 6. 未来扩展点

- **`woagent-plugins` 落地**：实现 `PluginRegistry` + `ServiceLoader`，让 Tool / Skill / LLMProvider 通过 classpath jar 自动注册。
- **`woagent-core` 拆分**：`llm` / `security` / `observability` 各自升级为独立模块（当代码量超过 5 万行时）。
- **测试目录统一**：`tests/` 顶层目录已存在 `tests/scripts/` 与 `tests/java/`，需梳理"单测 vs 集成测试 vs 端到端测试"的归类规则。

## 7. 参考代码

- `pom.xml:16-25`（模块聚合）
- `woagent-bom/pom.xml:50-80`（BOM 中各模块版本管理）
- `woagent-app/src/main/java/com/weiransoft/woagent/app/WoAgentApplication.java:43-65`（启动器与扫描策略）
- `woagent-app/src/main/resources/application.yml:116-199`（Profile 切换）
- `docs/architecture_design.md:79-138`（模块划分与现状说明）
- `docs/architect/ARCHITECTURE_DESIGN.md:1-50`（架构师审查与待改进点）
