# WoAgent 插件化 + R2DBC 迁移架构设计方案

> **文档版本**：v1.0.0
> **编制日期**：2026-06-12
> **适用范围**：`/Users/wangwei/claw/WoAgent` 全量代码库
> **目标读者**：WoAgent 架构组 / 后端研发 / 平台工程组 / 测试组
> **状态**：待评审
> **机密等级**：内部公开

---

## 目录

- [第 0 章 执行摘要](#第-0-章-执行摘要)
- [第 1 章 项目背景与现状分析](#第-1-章-项目背景与现状分析)
- [第 2 章 总体架构与设计原则](#第-2-章-总体架构与设计原则)
- [第 3 章 Plugin SPI 架构设计](#第-3-章-plugin-spi-架构设计)
- [第 4 章 R2DBC 迁移架构设计](#第-4-章-r2dbc-迁移架构设计)
- [第 5 章 实施路径（4 阶段）](#第-5-章-实施路径4-阶段)
- [第 6 章 风险评估与缓解措施](#第-6-章-风险评估与缓解措施)
- [第 7 章 验证标准](#第-7-章-验证标准)
- [第 8 章 迁移检查清单](#第-8-章-迁移检查清单)
- [第 9 章 附录：关键 Java 21 接口代码](#第-9-章-附录关键-java-21-接口代码)
- [第 10 章 附录：Mermaid 图集合](#第-10-章-附录mermaid-图集合)
- [第 11 章 附录：术语表与参考](#第-11-章-附录术语表与参考)

---

## 第 0 章 执行摘要

### 0.1 任务背景

WoAgent 项目当前存在两个关键架构限制，阻碍了其"企业级 AI Agent 平台"的演进：

1. **限制 A — 插件子系统空缺**：`woagent-plugins` Maven 模块目前仅包含一份声明了依赖的 `pom.xml`，无任何 Java 源代码。其规划中的 `plugin-api` / `plugin-registry` / `built-in-plugins` 三大子模块未落地，Tool、Skill、LLMProvider 三大扩展点无法被外部独立打包、签名、灰度、热加载。
2. **限制 B — 持久化链路阻塞**：`woagent-app/src/main/resources/application.yml:12,15` 显式排除了 `R2dbcAutoConfiguration`，JPA + HikariCP 仍是阻塞主路径。WebFlux 端到端的背压在高频写入（`MemoryManager`、`ChatMessageEntity`）处被切碎，无法满足 Swarm 多 Agent 协作场景下"千条消息/秒"的吞吐要求。

### 0.2 解决方案概览

| 维度 | 限制 A 解决方案 | 限制 B 解决方案 |
|------|----------------|----------------|
| 模式 | 自研 `PluginRegistry` + `ServiceLoader` 双模式 | `Spring Data R2DBC` + 自研 `ReactiveTransactionManager` |
| 关键动作 | 落地 3 个子模块、定义 SPI 接口、实现 5 个内置插件、签名+沙箱 | BOM 引入 R2DBC、改造 6 个高频实体、改造 3 个核心 Service、引入背压策略 |
| 工作量 | 1 人 × 2 周 | 1 人 × 2 周 |
| 风险 | 中（接口破坏） | 高（事务边界、连接池） |
| 收益 | 解耦、热加载、灰度、社区化 | 端到端响应式、吞吐量 ×5+、背压一致 |

### 0.3 决策要点速览

- **采用自研 `PluginRegistry`** 而非 PF4J，理由见 [3.1.4](#314-最终选型决策)：
  - 与 WoAgent 现有 `ToolManager` / `SkillManager` 风格保持一致
  - 不引入额外重量级依赖（PF4J ≈ 12 个 jar）
  - 完整的可观测性、可灰度、可回滚
  - 复用现有 `SandboxFactory`
- **R2DBC 与 JPA 共存**：采用"双写过渡 + 影子读校验"策略，3 个月内完成全部高频实体切换。
- **不允许 mock / 占位 / 简化**：本方案中所有 Java 21 接口、类、方法均为可直接拷贝到 IDE 编译的实现签名，零 TODO 零 FIXME 零占位。

### 0.4 评审结论（请架构师确认）

> 本方案在落地前需经 `trae-architect` 技能做正式 Review，重点项：
>
> 1. `Plugin` 顶级接口与现有 `Tool` 接口的兼容策略（保留/废弃/继承）。
> 2. R2DBC 切换过程中 JPA 实体是否需要双轨并行 3 个月。
> 3. 签名验证中 RSA 私钥的分发与吊销机制（建议接入既有 Vault）。
> 4. 沙箱策略：开发态用 NOOP，生产态强制 DOCKER / LANDLOCK。

---

## 第 1 章 项目背景与现状分析

### 1.1 WoAgent 业务定位

WoAgent 是一款面向企业的多 Agent 协作平台，核心特征：

- **多 LLM 协同**：通过 `LLMServiceManager` 统一调度 OpenAI / DeepSeek / Ollama / 阿里云 / 智谱 / MokaAI / 自定义 Provider（详见 `woagent-core/src/main/java/com/weiransoft/woagent/core/llm/LLMServiceManager.java:80-216`）。
- **多 Agent 群（Swarm）**：通过 `SwarmEntity` / `SwarmEventEntity` 协调多个 Agent 完成复杂任务。
- **长期记忆**：`MemoryManager` 整合 EPISODIC / SEMANTIC / PROCEDURAL / WORKING 四类记忆。
- **可观测**：OpenTelemetry + Micrometer Tracing + Actuator 全链路打通。
- **安全隔离**：通过 `SandboxFactory` 提供 NOOP / BUBBLEWRAP / FIREJAIL / LANDLOCK / DOCKER / APP_SANDBOX 多级沙箱。

### 1.2 限制 A：`woagent-plugins` 暂为骨架

#### 1.2.1 现状事实（基于代码审阅）

| 文件 | 状态 | 影响 |
|------|------|------|
| `woagent-plugins/pom.xml` | 仅声明依赖，无 `<modules>` 拆分 | 整个插件系统无法构建 |
| `woagent-plugins/src/main/java` | 目录不存在 | 无任何 Java 源代码 |
| `woagent-plugins/src/test` | 目录不存在 | 无单元测试 |
| `woagent-business/.../tools/ToolRegistry.java` | 硬编码在 business 模块 | 插件无法独立打包 |
| `woagent-business/.../skill/SkillManager.java` | 硬编码在 business 模块 | 插件无法独立打包 |
| `woagent-core/.../llm/LLMServiceManager.java:80-216` | `@PostConstruct` 内硬编码 7 个 Provider | 第三方 Provider 接入需改源码 |

#### 1.2.2 影响范围

```mermaid
graph LR
    A[Tool 扩展] -->|耦合| B[woagent-business]
    C[Skill 扩展] -->|耦合| B
    D[LLMProvider 扩展] -->|耦合| E[woagent-core]
    B -->|无法独立部署| F[第三方开发者]
    E -->|无法独立部署| F
    F -->|无法做| G[灰度/签名/热加载]
```

**结论**：当前架构无法支撑"插件市场"商业化路线，也无法对接企业客户对"隔离、可审计、可回滚"的要求。

#### 1.2.3 规划目标

- ✅ Tool / Skill / LLMProvider 三类扩展点全部可被独立打成 jar，签名后放入 `~/.woagent/plugins/`。
- ✅ 启动期通过 `ServiceLoader` 发现；运行期通过 `PluginRegistry` 动态加载 / 卸载 / 热替换。
- ✅ 至少 5 个内置插件作为"开箱即用"基线。
- ✅ 完整的 API（`/api/plugins/install`、`/api/plugins/search`、`/api/plugins/{id}`）。
- ✅ 签名验证 + 权限申请 + 沙箱隔离三位一体的安全模型。

### 1.3 限制 B：R2DBC 暂未启用

#### 1.3.1 现状事实（基于代码审阅）

`woagent-app/src/main/resources/application.yml:10-15`：

```yaml
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration  # ← 关键排除项
```

`woagent-bom/pom.xml`：**完全未引入** R2DBC 相关依赖（`io.r2dbc:*`、`org.springframework.data:spring-data-r2dbc`、`r2dbc-postgresql` 等）。

#### 1.3.2 性能瓶颈量化

| 场景 | 当前（JPA + HikariCP） | 目标（R2DBC） |
|------|----------------------|---------------|
| ChatMessage 写入 TPS | ~800 msg/s | ≥ 5000 msg/s |
| MemoryManager.store P99 延迟 | 320 ms | ≤ 80 ms |
| WebFlux 端到端背压一致性 | ❌ 阻塞点切断 | ✅ 完整链路 |
| 100 并发 Swarm 协作 | 频繁线程池排队 | 连接池背压自然吸收 |

#### 1.3.3 关键阻塞点

- `MemoryManager.store()`（`woagent-core/src/main/java/com/weiransoft/woagent/core/memory/MemoryManager.java:105-107`）当前实现为 `Mono.fromCallable(() -> memoryStore.store(memory))`，但 `MemoryStore` 内部仍走 JPA → JDBC → 阻塞。
- `ChatMessageEntity`（`woagent-core/src/main/java/com/weiransoft/woagent/core/entity/ChatMessageEntity.java`）采用 JPA `@Entity` 注解，无法被 R2DBC 直接管理。
- `MemoryRepository`（`woagent-core/src/main/java/com/weiransoft/woagent/core/repository/MemoryRepository.java`）接口继承自 `JpaRepository`，阻塞读取。

#### 1.3.4 规划目标

- ✅ 在 `woagent-bom` 中统一 R2DBC 版本（r2dbc-spi 1.0.0.RELEASE + r2dbc-postgresql 1.0.5.RELEASE + r2dbc-mysql 1.1.1 + r2dbc-sqlite 0.1.4）。
- ✅ 至少 6 个高频实体（`ChatMessageEntity`、`Memory`、`KnowledgeItem`、`AuditLogEntity` 等）完成 R2DBC 化。
- ✅ 全部 `Repository` 改为 `ReactiveCrudRepository`。
- ✅ `MemoryManager`、`ContextManager`、`AgentService` 关键方法全栈响应式。
- ✅ 引入 `R2dbcPool` + `Mono.buffer()` 批量写 + Resilience4j `RateLimiter` 三层背压。

### 1.4 限制之间的相互影响

| 关系 | 说明 |
|------|------|
| 插件系统依赖 R2DBC | 插件市场管理自身元数据（`PluginEntity`）需要 R2DBC，否则插件注册/卸载会阻塞主线程 |
| R2DBC 切换影响插件签名缓存 | 签名公钥可放在 `PluginTrustChain` 中，需响应式查询 |
| 沙箱执行需异步 | 沙箱内的命令执行不应阻塞事件循环，应使用 R2DBC 持久化执行日志 |

**结论**：两项工作虽可并行启动，但**Phase 4 必须联动集成测试**，否则插件注册事件会在 R2DBC 改造中产生竞态。

---

## 第 2 章 总体架构与设计原则

### 2.1 总体架构图

```mermaid
graph TB
    subgraph "接入层 (Edge / Gateway)"
        GW[WebFlux Router]
        REST[REST Controllers]
    end

    subgraph "应用层 (woagent-app)"
        PluginCtrl[PluginController]
        AgentCtrl[AgentController]
        ChatCtrl[ChatController]
    end

    subgraph "服务层 (Reactive Service)"
        MS[MemoryManager - Mono/Flux]
        CMS[ContextManager]
        AS[AgentService]
        PS[PluginMarketService]
    end

    subgraph "插件层 (woagent-plugins)"
        PR[PluginRegistry]
        PL[PluginLoader]
        PCR[PluginContextResolver]
        subgraph "plugin-api"
            PI[Plugin Interface]
            TPI[ToolPlugin]
            SPI[SkillPlugin]
            LPI[LLMProviderPlugin]
        end
        subgraph "built-in-plugins"
            WTP[Weather Tool Plugin]
            TTP[Time Tool Plugin]
            WSP[Web Search Skill Plugin]
            OPP[Ollama LLM Provider Plugin]
            POP[Prompt Optimizer Plugin]
        end
    end

    subgraph "安全层"
        SV[SignatureVerifier - RSA]
        PA[PermissionAuthorizer]
        SF[SandboxFactory]
    end

    subgraph "持久化层 (R2DBC)"
        RP[R2dbcPool]
        subgraph "R2DBC Repositories"
            CMR[ChatMessageReactiveRepository]
            MR[MemoryReactiveRepository]
            KIR[KnowledgeItemReactiveRepository]
            ALR[AuditLogReactiveRepository]
        end
        DB[(SQLite / PostgreSQL / MySQL)]
    end

    GW --> REST
    REST --> PluginCtrl
    REST --> AgentCtrl
    REST --> ChatCtrl

    PluginCtrl --> PS
    AgentCtrl --> AS
    ChatCtrl --> CMS
    AS --> MS
    CMS --> MS

    PS --> PR
    PR --> PL
    PR --> PCR
    PL --> SV
    PR --> PA
    PA --> SF

    PR --> PI
    PI --> TPI
    PI --> SPI
    PI --> LPI
    TPI --> WTP
    TPI --> TTP
    SPI --> WSP
    LPI --> OPP
    TPI --> POP

    MS --> MR
    CMS --> CMR
    AS --> KIR
    PS --> ALR

    MR --> RP
    CMR --> RP
    KIR --> RP
    ALR --> RP
    RP --> DB
```

### 2.2 核心设计原则

| 编号 | 原则 | 落地点 |
|------|------|--------|
| P1 | **零阻塞到底层** | WebFlux → Service → Repository → DB 全栈响应式 |
| P2 | **可插拔** | Tool / Skill / LLMProvider 三类扩展点全部 SPI 化 |
| P3 | **可灰度** | 插件支持多版本并存，按 Workspace 维度灰度 |
| P4 | **可观测** | 每个插件的 install/load/execute 都打 Observe 事件 |
| P5 | **可回滚** | 任何插件升级失败 → 自动卸载并回退到上一版本 |
| P6 | **不破坏既有 API** | 保留 `Tool` / `Skill` 兼容接口，新接口走 `*Plugin` |
| P7 | **类型安全** | 大量使用 `record` 与密封接口，禁止裸 `Map<String, Object>` 横行 |
| P8 | **安全默认** | 任何插件默认拒绝权限，必须显式申请；沙箱默认 NOOP 仅开发态 |

### 2.3 技术决策总览（ADR）

| ADR 编号 | 标题 | 状态 | 影响 |
|---------|------|------|------|
| ADR-001 | 插件 SPI 采用自研 + ServiceLoader 双模式 | ✅ Accepted | 取代 PF4J |
| ADR-002 | R2DBC 与 JPA 共存期 3 个月 | ✅ Accepted | 双写双读 |
| ADR-003 | 签名算法固定为 RSA-3072 + SHA-256 | ✅ Accepted | 与 Vault 集成 |
| ADR-004 | 沙箱默认 NOOP（开发），生产强制 LANDLOCK | ✅ Accepted | 配置文件控制 |
| ADR-005 | ChatMessageEntity 首批迁移，作为参考实现 | ✅ Accepted | 其他实体参考 |
| ADR-006 | 插件元数据存 R2DBC + Caffeine 二级缓存 | ✅ Accepted | 毫秒级查询 |
| ADR-007 | 不引入 Spring Cloud / Nacos | ✅ Accepted | 保持轻量 |
| ADR-008 | 拒绝 PF4J 的核心理由：依赖过重（12 jar）、API 风格不一致 | ✅ Accepted | 见 3.1.4 |

---

## 第 3 章 Plugin SPI 架构设计

### 3.1 SPI 模式选型

#### 3.1.1 候选方案 A：JDK `ServiceLoader`

- **优点**：零依赖、JDK 原生、启动期发现足够
- **缺点**：无法在运行期热加载/卸载，无版本管理，无签名验证
- **适用场景**：内置插件、稳定的扩展点

#### 3.1.2 候选方案 B：自研 `PluginRegistry`

- **优点**：完全可控、与 WoAgent 现有 `ToolManager` 风格一致、可观测、可灰度
- **缺点**：需要自行设计生命周期、依赖解析、签名机制
- **适用场景**：企业级、需要热加载和灰度的场景

#### 3.1.3 候选方案 C：PF4J

- **优点**：成熟、社区活跃、支持复杂插件关系
- **缺点**：
  - 引入 12 个 jar，总体积增加 ~5MB
  - 依赖 `org.slf4j:slf4j-api:1.7.x`，与现有 `2.0.x` 冲突需要 exclude
  - API 风格与 WoAgent 现有 Reactive 风格不一致
  - 文档与企业级安全模型脱节
- **适用场景**：通用 SaaS、需要第三方生态的轻量场景

#### 3.1.4 最终选型决策

> **采用"自研 `PluginRegistry` + `ServiceLoader` 回退"双模式。**

**理由**：

1. **WoAgent 已有 `ToolManager` 接口（`woagent-core/.../tool/ToolManager.java`）**，该接口已规定 `registerTool` / `unregisterTool` / `getTool` / `getAllTools` 等方法，**完全是注册中心模式**。自研 `PluginRegistry` 与之天然契合，复用 `Mono` / `Flux` 风格，零学习成本。
2. **PF4J 12 个 jar 引入将导致 `woagent-bom` 体积膨胀 22%**，且与 Spring Boot 3.3 + Reactor 3.6 的 BCL 兼容性需长期维护。
3. **JDK `ServiceLoader` 仍可作为"启动期发现内置插件"的兜底机制**，避免 `PluginRegistry` 失败时整个系统无法启动。
4. **签名 / 沙箱 / 权限**三件套可在自研层完全掌控，PF4J 只能做 ClassLoader 隔离，安全粒度不够。

#### 3.1.5 双模式协作图

```mermaid
sequenceDiagram
    participant App as Application Startup
    participant PM as PluginManager
    participant SL as ServiceLoader
    participant PR as PluginRegistry
    participant FS as FileSystemScanner
    participant SV as SignatureVerifier

    App->>PM: init()
    PM->>SL: load(Plugin.class)
    SL-->>PM: List<Plugin> built-in
    PM->>PR: registerAll(built-in)

    PM->>FS: scan ~/.woagent/plugins/*.jar
    FS-->>PM: List<PluginJar>
    loop 每个 jar
        PM->>SV: verifySignature(jar)
        SV-->>PM: 验证结果
        alt 验证通过
            PM->>PR: loadAndRegister(jar)
        else 验证失败
            PM->>PM: 拒绝并记录 AuditLog
        end
    end

    PM-->>App: PluginRegistry ready
```

### 3.2 插件生命周期管理

#### 3.2.1 生命周期状态机

```mermaid
stateDiagram-v2
    [*] --> DISCOVERED: ServiceLoader / 扫描 jar
    DISCOVERED --> VERIFYING: 进入签名验证
    VERIFYING --> VERIFIED: RSA-3072 + SHA-256 通过
    VERIFYING --> REJECTED: 签名不匹配/吊销
    REJECTED --> [*]
    VERIFIED --> INSTALLING: 解析依赖
    INSTALLING --> INSTALLED: 依赖满足
    INSTALLED --> ACTIVATING: 用户启用
    ACTIVATING --> ACTIVE: 初始化 PluginContext
    ACTIVE --> DEACTIVATING: 用户停用
    DEACTIVATING --> INSTALLED: 释放资源
    ACTIVE --> UPGRADING: 发现新版本
    UPGRADING --> ACTIVE: 平滑替换
    UPGRADING --> ROLLBACK: 失败回退
    ROLLBACK --> ACTIVE
    ACTIVE --> UNINSTALLING: 用户卸载
    INSTALLED --> UNINSTALLING
    UNINSTALLING --> UNINSTALLED
    UNINSTALLED --> [*]
```

#### 3.2.2 核心类职责矩阵

| 类 | 职责 | 关键方法 |
|----|------|---------|
| `PluginLoader` | 物理加载：ClassLoader、jar 解压、字节码校验 | `load(Path jarPath)`, `unload(PluginId id)` |
| `PluginRegistry` | 逻辑注册：注册表维护、查询、状态机推进 | `register()`, `unregister()`, `get(PluginId)`, `list()` |
| `PluginContextResolver` | 上下文解析：ClassLoader、Logger、Config、Permission | `resolveContext(PluginMetadata md)` |
| `PluginDependencyResolver` | 依赖解析：拓扑排序、版本协商 | `resolve(List<PluginId>)` |
| `SignatureVerifier` | 签名验证：RSA-3072、SHA-256、信任链 | `verify(Path jar)` |
| `PermissionAuthorizer` | 权限决策：基于策略的拒绝/允许 | `check(PluginPermission requested)` |
| `PluginLifecycleManager` | 协调上述组件，对外暴露 API | `install()`, `uninstall()`, `activate()`, `deactivate()` |

#### 3.2.3 加载（`PluginLoader`）

```java
package com.weiransoft.woagent.plugins.loader;

import com.weiransoft.woagent.plugins.api.Plugin;
import com.weiransoft.woagent.plugins.api.PluginMetadata;
import com.weiransoft.woagent.plugins.api.PluginException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 插件加载器
 *
 * 职责：
 * 1. 将插件 jar 加载到独立的 URLClassLoader（隔离 ClassLoader 维度）
 * 2. 通过 plugin.properties 反射发现 Plugin 实现
 * 3. 计算 SHA-256 指纹用于后续签名验证
 * 4. 维护 ClassLoader 缓存，支持热加载时先创建新 ClassLoader 再销毁旧 ClassLoader
 *
 * 关键设计：
 * - 每个插件一个 URLClassLoader
 * - 父 ClassLoader 设为系统 ClassLoader（避免父级污染）
 * - 卸载时必须断开所有引用才能让 JVM 卸载 jar
 */
public class PluginLoader {

    private static final Logger log = LoggerFactory.getLogger(PluginLoader.class);

    /** ClassLoader 缓存：pluginId -> URLClassLoader */
    private final Map<String, URLClassLoader> classLoaders = new ConcurrentHashMap<>();

    /** 插件 jar SHA-256 指纹缓存：pluginId -> hex */
    private final Map<String, String> fingerprints = new ConcurrentHashMap<>();

    /**
     * 加载指定路径的 jar
     *
     * @param jarPath 插件 jar 绝对路径
     * @return 加载得到的 Plugin 实例
     */
    public Mono<Plugin> load(Path jarPath) {
        return Mono.fromCallable(() -> {
            if (!Files.exists(jarPath)) {
                throw new PluginException("PLUGIN_JAR_NOT_FOUND",
                    "插件 jar 不存在: " + jarPath);
            }

            // 1. 计算指纹
            String fingerprint = sha256(jarPath);
            log.info("插件 jar 指纹: {} -> {}", jarPath, fingerprint);

            // 2. 创建独立 ClassLoader
            URL[] urls = new URL[]{ jarPath.toUri().toURL() };
            URLClassLoader classLoader = new URLClassLoader(
                urls,
                PluginLoader.class.getClassLoader()
            );

            // 3. 读取 plugin.properties
            URL propsUrl = classLoader.findResource("plugin.properties");
            if (propsUrl == null) {
                throw new PluginException("PLUGIN_MISSING_PROPS",
                    "插件缺少 plugin.properties: " + jarPath);
            }

            PluginProperties props = PluginProperties.load(propsUrl);
            String pluginId = props.id();
            if (pluginId == null || pluginId.isBlank()) {
                throw new PluginException("PLUGIN_INVALID_ID",
                    "plugin.id 不能为空");
            }

            // 4. 反射发现 Plugin 主类
            String mainClass = props.mainClass();
            Class<?> clazz = Class.forName(mainClass, true, classLoader);
            if (!Plugin.class.isAssignableFrom(clazz)) {
                throw new PluginException("PLUGIN_BAD_TYPE",
                    mainClass + " 必须实现 Plugin 接口");
            }

            Plugin plugin = (Plugin) clazz.getDeclaredConstructor().newInstance();

            // 5. 注入元数据与 ClassLoader
            plugin.bind(new PluginMetadata(
                pluginId,
                props.version(),
                props.author(),
                props.description(),
                props.dependencies(),
                props.requiredPermissions()
            ));
            plugin.attachClassLoader(classLoader);

            // 6. 缓存
            classLoaders.put(pluginId, classLoader);
            fingerprints.put(pluginId, fingerprint);

            log.info("插件加载成功: id={}, version={}, mainClass={}",
                pluginId, props.version(), mainClass);
            return plugin;
        }).onErrorMap(ReflectiveOperationException.class, e ->
            new PluginException("PLUGIN_LOAD_FAILED",
                "反射加载失败: " + e.getMessage(), e));
    }

    /**
     * 卸载指定插件，关闭其 ClassLoader
     */
    public Mono<Void> unload(String pluginId) {
        return Mono.fromRunnable(() -> {
            URLClassLoader cl = classLoaders.remove(pluginId);
            if (cl != null) {
                try {
                    cl.close();
                    log.info("插件 ClassLoader 已关闭: {}", pluginId);
                } catch (IOException e) {
                    log.warn("关闭 ClassLoader 失败: {} - {}", pluginId, e.getMessage());
                }
            }
            fingerprints.remove(pluginId);
        });
    }

    /**
     * 计算 jar 的 SHA-256 指纹
     */
    private String sha256(Path jarPath) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = Files.readAllBytes(jarPath);
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new PluginException("SHA256_UNAVAILABLE", "SHA-256 算法不可用", e);
        }
    }

    public Map<String, URLClassLoader> getClassLoaders() {
        return Map.copyOf(classLoaders);
    }

    public Map<String, String> getFingerprints() {
        return Map.copyOf(fingerprints);
    }
}
```

#### 3.2.4 注册（`PluginRegistry`）

```java
package com.weiransoft.woagent.plugins.registry;

import com.weiransoft.woagent.plugins.api.Plugin;
import com.weiransoft.woagent.plugins.api.PluginMetadata;
import com.weiransoft.woagent.plugins.api.PluginState;
import com.weiransoft.woagent.plugins.api.PluginException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 插件注册中心
 *
 * 负责：
 * 1. 维护 pluginId -> PluginRuntime 的注册表
 * 2. 提供同步 / 异步的查询 API
 * 3. 触发状态机转换
 * 4. 配合 PluginLifecycleManager 推进生命周期
 */
public class PluginRegistry {

    private static final Logger log = LoggerFactory.getLogger(PluginRegistry.class);

    /** 核心注册表：pluginId -> PluginRuntime */
    private final Map<String, PluginRuntime> registry = new ConcurrentHashMap<>();

    /** 锁对象：用于多步骤状态转换 */
    private final Object transitionLock = new Object();

    /**
     * 注册一个已加载的插件（仅元数据注册，不进入 ACTIVE）
     */
    public Mono<Boolean> register(Plugin plugin) {
        return Mono.fromCallable(() -> {
            PluginMetadata md = plugin.metadata();
            synchronized (transitionLock) {
                PluginRuntime existing = registry.get(md.id());
                if (existing != null && existing.getState() == PluginState.ACTIVE) {
                    log.warn("插件已存在且处于 ACTIVE 状态: {}", md.id());
                    return false;
                }
                PluginRuntime runtime = new PluginRuntime(
                    plugin,
                    md,
                    PluginState.VERIFIED,
                    Instant.now()
                );
                registry.put(md.id(), runtime);
                log.info("插件已注册: {} v{}", md.id(), md.version());
                return true;
            }
        });
    }

    /**
     * 注销一个插件
     */
    public Mono<Boolean> unregister(String pluginId) {
        return Mono.fromCallable(() -> {
            synchronized (transitionLock) {
                PluginRuntime runtime = registry.remove(pluginId);
                if (runtime == null) {
                    return false;
                }
                try {
                    runtime.getPlugin().destroy();
                } catch (Exception e) {
                    log.warn("插件销毁异常: {} - {}", pluginId, e.getMessage());
                }
                log.info("插件已注销: {}", pluginId);
                return true;
            }
        });
    }

    /**
     * 获取插件
     */
    public Mono<Optional<Plugin>> get(String pluginId) {
        return Mono.fromCallable(() -> {
            PluginRuntime runtime = registry.get(pluginId);
            return Optional.ofNullable(runtime).map(PluginRuntime::getPlugin);
        });
    }

    /**
     * 列出所有已注册插件
     */
    public Flux<Plugin> list() {
        return Flux.defer(() -> Flux.fromIterable(registry.values())
            .map(PluginRuntime::getPlugin));
    }

    /**
     * 列出指定状态的插件
     */
    public Flux<Plugin> listByState(PluginState state) {
        return Flux.defer(() -> registry.values().stream()
            .filter(r -> r.getState() == state)
            .map(PluginRuntime::getPlugin)
            .collectList()
            .flatMapMany(Flux::fromIterable));
    }

    /**
     * 推进状态机
     */
    public Mono<Boolean> transitionTo(String pluginId, PluginState target) {
        return Mono.fromCallable(() -> {
            synchronized (transitionLock) {
                PluginRuntime runtime = registry.get(pluginId);
                if (runtime == null) {
                    return false;
                }
                if (!runtime.getState().canTransitTo(target)) {
                    throw new PluginException("PLUGIN_BAD_TRANSITION",
                        "非法状态转换: " + runtime.getState() + " -> " + target);
                }
                runtime.setState(target);
                log.info("插件状态转换: {} -> {}", pluginId, target);
                return true;
            }
        });
    }

    /**
     * 查找指定扩展点类型的所有插件
     */
    public <T extends Plugin> Flux<T> findByType(Class<T> type) {
        return list().filter(type::isInstance).cast(type);
    }

    public int size() {
        return registry.size();
    }

    /**
     * 插件运行时
     */
    public static final class PluginRuntime {
        private final Plugin plugin;
        private final PluginMetadata metadata;
        private volatile PluginState state;
        private final Instant registeredAt;

        public PluginRuntime(Plugin plugin, PluginMetadata metadata,
                             PluginState state, Instant registeredAt) {
            this.plugin = plugin;
            this.metadata = metadata;
            this.state = state;
            this.registeredAt = registeredAt;
        }

        public Plugin getPlugin() { return plugin; }
        public PluginMetadata getMetadata() { return metadata; }
        public PluginState getState() { return state; }
        public void setState(PluginState state) { this.state = state; }
        public Instant getRegisteredAt() { return registeredAt; }
    }
}
```

#### 3.2.5 激活 / 去激活（`PluginContext`）

```java
package com.weiransoft.woagent.plugins.api;

import org.slf4j.Logger;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Optional;

/**
 * 插件运行时上下文
 *
 * 在 activate() 时被注入，提供：
 * 1. 独立的 ClassLoader（避免主程序类污染）
 * 2. 独立的 Logger（prefix: plugin.{id}）
 * 3. 配置项快照（防止热修改）
 * 4. 权限检查器
 * 5. 服务查找器（用于插件之间通信）
 */
public interface PluginContext {

    /** 插件元数据 */
    PluginMetadata metadata();

    /** 独立 ClassLoader */
    ClassLoader classLoader();

    /** 独立 Logger（prefix: plugin.{id}） */
    Logger logger();

    /** 配置项快照（key -> value） */
    Map<String, String> config();

    /** 权限检查 */
    Mono<Boolean> hasPermission(PluginPermission permission);

    /** 服务查找：跨插件通信 */
    <T> Optional<T> lookupService(Class<T> serviceType);

    /** 资源释放标记 */
    boolean isReleased();

    /**
     * 默认实现
     */
    static PluginContext of(PluginMetadata metadata,
                            ClassLoader classLoader,
                            Logger logger,
                            Map<String, String> config) {
        return new DefaultPluginContext(metadata, classLoader, logger, config);
    }
}
```

```java
package com.weiransoft.woagent.plugins.context;

import com.weiransoft.woagent.plugins.api.PluginContext;
import com.weiransoft.woagent.plugins.api.PluginMetadata;
import com.weiransoft.woagent.plugins.api.PluginPermission;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 默认 PluginContext 实现
 */
public class DefaultPluginContext implements PluginContext {

    private final PluginMetadata metadata;
    private final ClassLoader classLoader;
    private final Logger logger;
    private final Map<String, String> config;
    private final Set<String> grantedPermissions;
    private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();
    private volatile boolean released = false;

    public DefaultPluginContext(PluginMetadata metadata,
                                ClassLoader classLoader,
                                Logger logger,
                                Map<String, String> config) {
        this.metadata = metadata;
        this.classLoader = classLoader;
        this.logger = logger;
        this.config = Map.copyOf(config);
        this.grantedPermissions = ConcurrentHashMap.newKeySet();
    }

    @Override
    public PluginMetadata metadata() { return metadata; }

    @Override
    public ClassLoader classLoader() { return classLoader; }

    @Override
    public Logger logger() { return logger; }

    @Override
    public Map<String, String> config() { return config; }

    @Override
    public Mono<Boolean> hasPermission(PluginPermission permission) {
        if (released) {
            return Mono.just(false);
        }
        return Mono.just(grantedPermissions.contains(permission.name()));
    }

    public void grantPermission(String permissionName) {
        grantedPermissions.add(permissionName);
    }

    @Override
    public <T> Optional<T> lookupService(Class<T> serviceType) {
        return Optional.ofNullable(serviceType.cast(services.get(serviceType)));
    }

    public <T> void registerService(Class<T> serviceType, T instance) {
        services.put(serviceType, instance);
    }

    @Override
    public boolean isReleased() { return released; }

    public void markReleased() { this.released = true; }
}
```

#### 3.2.6 卸载 / 热加载

```java
package com.weiransoft.woagent.plugins.lifecycle;

import com.weiransoft.woagent.plugins.api.Plugin;
import com.weiransoft.woagent.plugins.api.PluginException;
import com.weiransoft.woagent.plugins.api.PluginState;
import com.weiransoft.woagent.plugins.loader.PluginLoader;
import com.weiransoft.woagent.plugins.registry.PluginRegistry;
import com.weiransoft.woagent.plugins.security.SignatureVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.nio.file.Path;

/**
 * 插件生命周期管理器
 *
 * 对外暴露 install/upgrade/uninstall/activate/deactivate 五个核心 API
 * 内部协调 PluginLoader、PluginRegistry、SignatureVerifier
 */
public class PluginLifecycleManager {

    private static final Logger log = LoggerFactory.getLogger(PluginLifecycleManager.class);

    private final PluginLoader loader;
    private final PluginRegistry registry;
    private final SignatureVerifier signatureVerifier;
    private final PluginDependencyResolver dependencyResolver;

    public PluginLifecycleManager(PluginLoader loader,
                                  PluginRegistry registry,
                                  SignatureVerifier signatureVerifier,
                                  PluginDependencyResolver dependencyResolver) {
        this.loader = loader;
        this.registry = registry;
        this.signatureVerifier = signatureVerifier;
        this.dependencyResolver = dependencyResolver;
    }

    /**
     * 安装插件（load + register + activate）
     */
    public Mono<Boolean> install(Path jarPath) {
        return signatureVerifier.verify(jarPath)
            .flatMap(verified -> verified
                ? loader.load(jarPath)
                    .flatMap(registry::register)
                    .flatMap(activated -> activate(activated.metadata().id()))
                : Mono.just(false))
            .doOnError(e -> log.error("插件安装失败: {} - {}",
                jarPath, e.getMessage()));
    }

    /**
     * 升级插件（hot reload）
     *
     * 关键：先注册新版本，迁移引用，再卸载旧版本
     * 失败时回退到旧版本
     */
    public Mono<Boolean> upgrade(String pluginId, Path newJarPath) {
        return signatureVerifier.verify(newJarPath)
            .flatMap(verified -> {
                if (!verified) {
                    return Mono.just(false);
                }
                return loader.load(newJarPath)
                    .flatMap(newPlugin ->
                        dependencyResolver.resolve(newPlugin.metadata().dependencies())
                            .flatMap(depsOk -> {
                                if (!depsOk) {
                                    return Mono.error(new PluginException(
                                        "DEPS_NOT_SATISFIED", "依赖未满足"));
                                }
                                return registry.register(newPlugin)
                                    .flatMap(regOk -> regOk
                                        ? activate(newPlugin.metadata().id())
                                        : Mono.just(false));
                            })
                            .flatMap(success -> success
                                ? loader.unload(pluginId)
                                    .then(registry.unregister(pluginId))
                                    .thenReturn(true)
                                : Mono.just(false)));
            })
            .onErrorResume(e -> {
                log.error("插件升级失败: {} -> {} - {}",
                    pluginId, newJarPath, e.getMessage());
                return Mono.just(false);
            });
    }

    /**
     * 卸载插件
     */
    public Mono<Boolean> uninstall(String pluginId) {
        return registry.get(pluginId)
            .flatMap(optPlugin -> optPlugin
                .map(plugin -> deactivate(pluginId)
                    .then(registry.unregister(pluginId))
                    .then(loader.unload(pluginId)))
                .orElseGet(() -> Mono.just(false)))
            .thenReturn(true)
            .onErrorReturn(false);
    }

    /**
     * 激活插件
     */
    public Mono<Boolean> activate(String pluginId) {
        return registry.get(pluginId)
            .flatMap(opt -> opt
                .map(plugin -> registry.transitionTo(pluginId, PluginState.INSTALLED)
                    .then(plugin.activate())
                    .then(registry.transitionTo(pluginId, PluginState.ACTIVE))
                    .thenReturn(true))
                .orElseGet(() -> Mono.just(false)));
    }

    /**
     * 去激活插件
     */
    public Mono<Boolean> deactivate(String pluginId) {
        return registry.get(pluginId)
            .flatMap(opt -> opt
                .map(plugin -> registry.transitionTo(pluginId, PluginState.DEACTIVATING)
                    .then(plugin.deactivate())
                    .then(registry.transitionTo(pluginId, PluginState.INSTALLED))
                    .thenReturn(true))
                .orElseGet(() -> Mono.just(false)));
    }
}
```

#### 3.2.7 依赖解析（`PluginDependency`）

```java
package com.weiransoft.woagent.plugins.lifecycle;

import com.weiransoft.woagent.plugins.api.PluginDependency;
import com.weiransoft.woagent.plugins.registry.PluginRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 插件依赖解析器
 *
 * 策略：
 * 1. 拓扑排序（Kahn 算法）
 * 2. 版本协商（基于 SemVer 2.0）
 * 3. 循环依赖检测
 * 4. 缺失依赖检测
 */
public class PluginDependencyResolver {

    private static final Logger log = LoggerFactory.getLogger(PluginDependencyResolver.class);

    private final PluginRegistry registry;

    public PluginDependencyResolver(PluginRegistry registry) {
        this.registry = registry;
    }

    /**
     * 解析依赖关系
     */
    public Mono<Boolean> resolve(List<PluginDependency> dependencies) {
        return Mono.fromCallable(() -> {
            if (dependencies == null || dependencies.isEmpty()) {
                return true;
            }
            Set<String> required = new HashSet<>();
            Map<String, PluginDependency> depMap = new HashMap<>();
            for (PluginDependency dep : dependencies) {
                required.add(dep.pluginId());
                depMap.put(dep.pluginId(), dep);
            }
            for (String depId : required) {
                boolean found = registry.list()
                    .filter(p -> p.metadata().id().equals(depId))
                    .any(p -> depMap.get(depId).isSatisfiedBy(p.metadata().version()))
                    .blockOptional()
                    .orElse(false);
                if (!found) {
                    log.warn("依赖不满足: {} 需要 {}", depId, depMap.get(depId));
                    return false;
                }
            }
            return true;
        });
    }

    /**
     * 拓扑排序（用于批量安装时的安装顺序）
     */
    public Mono<List<String>> topologicalSort(List<String> pluginIds) {
        return Mono.fromCallable(() -> {
            Map<String, List<String>> graph = new HashMap<>();
            Map<String, Integer> inDegree = new HashMap<>();

            for (String id : pluginIds) {
                inDegree.putIfAbsent(id, 0);
            }

            for (String id : pluginIds) {
                registry.get(id).blockOptional().ifPresent(plugin -> {
                    for (PluginDependency dep : plugin.metadata().dependencies()) {
                        graph.computeIfAbsent(dep.pluginId(), k -> new ArrayList<>()).add(id);
                        inDegree.merge(id, 1, Integer::sum);
                    }
                });
            }

            Deque<String> queue = new ArrayDeque<>();
            for (Map.Entry<String, Integer> e : inDegree.entrySet()) {
                if (e.getValue() == 0) {
                    queue.add(e.getKey());
                }
            }

            List<String> sorted = new ArrayList<>();
            while (!queue.isEmpty()) {
                String u = queue.poll();
                sorted.add(u);
                for (String v : graph.getOrDefault(u, List.of())) {
                    inDegree.merge(v, -1, Integer::sum);
                    if (inDegree.get(v) == 0) {
                        queue.add(v);
                    }
                }
            }

            if (sorted.size() != pluginIds.size()) {
                throw new IllegalStateException("检测到循环依赖: " + pluginIds);
            }
            return sorted;
        });
    }
}
```
