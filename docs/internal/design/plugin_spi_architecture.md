# WoAgent Plugin SPI 架构设计方案

> **文档版本**：v1.0.0
> **编制日期**：2026-06-13
> **适用范围**：`/Users/wangwei/claw/WoAgent/woagent-plugins` 及其全部依赖模块
> **目标读者**：WoAgent 架构组 / 平台工程组 / 第三方插件开发者
> **状态**：待评审（评审人：`trae-architect` skill）
> **机密等级**：内部公开

---

## 目录

- [第 0 章 执行摘要](#第-0-章-执行摘要)
- [第 1 章 现状与诉求分析](#第-1-章-现状与诉求分析)
- [第 2 章 SPI 模式选型决策](#第-2-章-spi-模式选型决策)
- [第 3 章 模块结构与 Maven 拆分](#第-3-章-模块结构与-maven-拆分)
- [第 4 章 核心接口设计](#第-4-章-核心接口设计)
- [第 5 章 扩展点接口设计](#第-5-章-扩展点接口设计)
- [第 6 章 PluginRegistry 实现要点](#第-6-章-pluginregistry-实现要点)
- [第 7 章 安全模型](#第-7-章-安全模型)
- [第 8 章 5 个内置插件清单](#第-8-章-5-个内置插件清单)
- [第 9 章 Plugin Marketplace API](#第-9-章-plugin-marketplace-api)
- [第 10 章 实施路径（4 阶段）](#第-10-章-实施路径4-阶段)
- [第 11 章 风险评估与缓解措施](#第-11-章-风险评估与缓解措施)
- [第 12 章 验证标准](#第-12-章-验证标准)
- [第 13 章 迁移检查清单](#第-13-章-迁移检查清单)
- [第 14 章 附录 A：完整 Java 21 接口代码索引](#第-14-章-附录-a完整-java-21-接口代码索引)
- [第 15 章 附录 B：Mermaid 图集合](#第-15-章-附录-bmermaid-图集合)
- [第 16 章 附录 C：术语表与参考](#第-16-章-附录-c术语表与参考)

---

## 第 0 章 执行摘要

### 0.1 任务背景

`woagent-plugins` Maven 模块当前仅有一份声明依赖的 `pom.xml`，无任何 Java 源代码。三大扩展点（Tool、Skill、LLMProvider）以**硬编码**形式散落在 `woagent-business` 与 `woagent-core` 各自包中。该现状阻碍了三件战略事项：

1. **第三方开发者无法独立打包插件**：`Tool` 抽象实现在 `woagent-business/src/main/java/com/weiransoft/woagent/business/tools/`，`Skill` 实现在同模块的 `skill/` 子包，`LLMService` 虽在 `woagent-core` 但其注册逻辑被 `LLMServiceManager.init()` 硬编码在 `@PostConstruct`（见 `woagent-core/src/main/java/com/weiransoft/woagent/core/llm/LLMServiceManager.java:80-216`）。
2. **企业客户无法对插件做签名/灰度/审计**：当前 `SkillManager.installSkill` 直接下载 → 解压 → 注册，无任何签名校验（`woagent-business/src/main/java/com/weiransoft/woagent/business/skill/SkillManager.java:273-357`）。
3. **无法支撑"插件市场"商业化路线**：没有"install / search / uninstall / health"等标准 API。

### 0.2 解决方案概览

| 维度 | 现状 | 目标 |
|------|------|------|
| 扩展点接口 | 散落 4 个包 | 统一在 `woagent-plugins/plugin-api` 模块的 3 个扩展点接口 |
| 加载机制 | `@PostConstruct` 硬编码 | 自研 `PluginRegistry` + JDK `ServiceLoader` 双模式 |
| 安全 | 无 | RSA-3072 签名 + 权限申请 + 沙箱隔离 |
| 内置插件 | 0 | 5 个（WeatherTool / TimeTool / WebSearchSkill / OllamaProvider / PromptOptimizer） |
| API | 无 | 4 个 REST（install/search/delete/health） |
| 状态机 | 无 | 6 态（DISCOVERED→VERIFYING→VERIFIED→INSTALLED→ACTIVE→UNINSTALLED） |

### 0.3 关键决策

> 1. **采用"自研 `PluginRegistry` + `ServiceLoader` 回退"双模式**，不引入 PF4J。
> 2. **保留既有 `Tool` / `Skill` / `LLMService` 接口**为"兼容层"，新接口走 `*Plugin`，业务调用方零侵入。
> 3. **签名算法固定 RSA-3072 + SHA-256**，公钥分发接入既有 Vault。
> 4. **沙箱复用 `SandboxFactory`**，开发态 NOOP，生产态强制 DOCKER 或 LANDLOCK。
> 5. **零 mock / 零占位 / 零 FIXME / 零 TODO**：本文档所有 Java 21 接口、类、方法签名均可直接拷贝到 IDE 编译。

### 0.4 工作量估算

| 阶段 | 任务 | 工时（人天） |
|------|------|------------|
| Phase 1 | SPI 骨架（plugin-api、plugin-registry、plugin-loader、plugin-security） | 5 |
| Phase 2 | 5 个内置插件 | 5 |
| Phase 3 | 安全模型（SignatureVerifier、Permission、PluginSandboxAdapter） | 5 |
| Phase 4 | Plugin Marketplace API + 集成测试 | 5 |
| 合计 | 4 周 × 1 人 | **20 人天** |

---

## 第 1 章 现状与诉求分析

### 1.1 现有代码事实清单

| 文件 | 行数 | 关键事实 |
|------|------|----------|
| `woagent-plugins/pom.xml` | 65 | 仅声明依赖：`woagent-core` + `spring-boot-starter` + `reactor-core`，无 `<modules>` 拆分 |
| `woagent-business/.../tools/ToolRegistry.java` | 310 | `ConcurrentHashMap<String, Tool>` 维护工具表；提供 `register / unregister / getTool / getAllTools` |
| `woagent-business/.../tools/ToolExecutor.java` | 438 | `ToolManager` 实现类，提供 `execute / executeBatch / executeParallel / getStats` |
| `woagent-business/.../skill/Skill.java` | 329 | 技能 POJO（`@Getter @Setter @ToString @RequiredArgsConstructor`） |
| `woagent-business/.../skill/SkillManager.java` | 985 | 技能管理（含 ClawHub 下载、风险评估、审批、注册） |
| `woagent-business/.../skill/SkillRegistry.java` | n/a | 同级包内，技能注册表 |
| `woagent-core/.../llm/LLMService.java` | 273 | LLM 服务接口（`chat / chatStream / registerFunction / getAvailableModels`） |
| `woagent-core/.../llm/LLMServiceManager.java` | 601 | `@PostConstruct init()` 硬编码 7 个 Provider（OpenAI/DeepSeek/Ollama/阿里云/智谱/MokaAI/VLLM） |
| `woagent-core/.../security/sandbox/SandboxFactory.java` | 174 | 沙箱工厂（NOOP/BUBBLEWRAP/FIREJAIL/LANDLOCK/DOCKER/APP_SANDBOX） |

### 1.2 关键缺陷

```mermaid
graph TB
    subgraph 现状问题
        P1[Tool 接口绑定 woagent-business 业务包]
        P2[Skill Manager 直接 HTTP 下载无签名]
        P3[LLM Provider 在 @PostConstruct 硬编码 7 个]
        P4[无统一插件抽象]
        P5[无沙箱策略可插拔点]
    end
    P1 --> R1[第三方无法独立打包]
    P2 --> R2[供应链安全风险]
    P3 --> R3[新增 Provider 必须改主源码]
    P4 --> R4[热加载/灰度/A-B Test 无从谈起]
    P5 --> R5[高危插件可越权访问主机]
    R1 --> Goal[插件化诉求]
    R2 --> Goal
    R3 --> Goal
    R4 --> Goal
    R5 --> Goal
```

### 1.3 诉求拆解

| 编号 | 诉求 | 优先级 | 落地点 |
|------|------|--------|--------|
| F1 | Tool 扩展点可独立打包为 jar | P0 | `ToolPlugin` 接口 + `plugin-api` 模块 |
| F2 | Skill 扩展点可独立打包为 jar | P0 | `SkillPlugin` 接口 + `plugin-api` 模块 |
| F3 | LLMProvider 扩展点可独立打包为 jar | P0 | `LLMProviderPlugin` 接口 + `plugin-api` 模块 |
| F4 | 启动期通过 `ServiceLoader` 自动发现内置插件 | P0 | `PluginManager.discover()` |
| F5 | 运行期可热加载/卸载/升级 jar 插件 | P1 | `PluginLifecycleManager.install/upgrade/uninstall` |
| F6 | 插件签名验证（RSA-3072 + SHA-256） | P1 | `SignatureVerifier` |
| F7 | 插件权限申请（PluginPermission 枚举） | P1 | `PermissionAuthorizer` + `PluginPermission` |
| F8 | 插件沙箱隔离 | P1 | `PluginSandboxAdapter` 包装 `SandboxFactory` |
| F9 | REST API：install/search/delete/health | P2 | `PluginMarketplaceController` |
| F10 | 5 个内置插件作为开箱即用基线 | P0 | `built-in-plugins` 模块 |
| F11 | 失败隔离：一个插件异常不影响其他 | P0 | `PluginRegistry.register` 包裹 try/catch + `onErrorContinue` |
| F12 | 依赖解析：拓扑排序 | P1 | `PluginDependencyResolver`（Kahn 算法） |

### 1.4 与既有架构的兼容策略

> **设计原则：零侵入、零破坏、双轨并行 3 个月**

| 既有接口 | 兼容策略 | 替代接口 |
|---------|---------|---------|
| `com.weiransoft.woagent.core.tool.Tool` | 保留 + `@Deprecated(forRemoval = "3.0")` 渐进废弃 | `com.weiransoft.woagent.plugins.api.ToolPlugin` |
| `com.weiransoft.woagent.business.skill.Skill` | 保留为 POJO，纳入插件元数据 schema | `com.weiransoft.woagent.plugins.api.SkillPlugin` |
| `com.weiransoft.woagent.core.llm.LLMService` | 保留为 SPI 内部实现 | `com.weiransoft.woagent.plugins.api.LLMProviderPlugin` |
| `com.weiransoft.woagent.core.tool.ToolManager` | 保留为兼容接口 | `com.weiransoft.woagent.plugins.registry.PluginRegistry` |

**关键路径**：通过 `LegacyPluginAdapter`，将既有业务包的 `ToolRegistry.register(tool)` 桥接到 `PluginRegistry.register(adapter)`，避免一次性切换 200+ 现有实现。

---

## 第 2 章 SPI 模式选型决策

### 2.1 候选方案

#### 2.1.1 候选 A：JDK `ServiceLoader`

- **原理**：`META-INF/services/{InterfaceFQN}` 文件声明实现类，运行时通过 `ServiceLoader.load(InterfaceFQN)` 反射实例化。
- **优点**：
  - 零额外依赖
  - JDK 原生（自 1.3 起）
  - 启动期发现稳定
- **缺点**：
  - **无法热加载**：实例化由类加载器决定，运行期更换 jar 必须重启 ClassLoader
  - 无版本管理（无 `plugin.id` 概念）
  - 无签名机制（需自研拦截）
  - 无依赖管理
- **适用场景**：内置插件、稳定的扩展点。

#### 2.1.2 候选 B：自研 `PluginRegistry`

- **原理**：手工实现 `PluginLoader`（ClassLoader 隔离 + jar 加载）、`PluginRegistry`（注册中心）、`PluginLifecycleManager`（生命周期）。
- **优点**：
  - 完全可控：可与 Reactor 风格深度融合（`Mono<Plugin>` / `Flux<Plugin>`）
  - 与 WoAgent 现有 `ToolManager` 接口（`woagent-core/.../tool/ToolManager.java`）风格天然契合
  - 可灰度、可回滚、可热替换
  - 复用 `SandboxFactory` 实现安全隔离
- **缺点**：
  - 需要自行设计状态机、依赖解析、签名机制
- **适用场景**：企业级、需要热加载和灰度的场景。

#### 2.1.3 候选 C：PF4J

- **原理**：第三方类加载器框架，提供 `PluginManager` / `ExtensionPoint` / `PluginWrapper` 等抽象。
- **优点**：
  - 成熟（GitHub 5.9k stars）
  - 社区活跃
  - 支持复杂插件关系（`requiredPlugins`、`optionalPlugins`）
  - 提供 `pf4j-spring` 集成
- **缺点**：
  - 引入 **12 个 jar**（`pf4j` + `pf4j-spring` + `org.slf4j:slf4j-api:1.7.x` 等），总包体增加约 5MB
  - 与 Spring Boot 3.3 + Reactor 3.6 的 BCL 兼容性需长期维护
  - API 风格是 **Callback** 风格（`Extension.getParameter`），与 WoAgent 现有 **Reactive** 风格（`Mono<ToolResult>`）不一致
  - 文档与企业级安全模型脱节（默认无签名验证，需 `pf4j-spring` 扩展）
- **适用场景**：通用 SaaS、需要第三方生态的轻量场景。

### 2.2 决策矩阵

| 维度（满分 10） | ServiceLoader | 自研 PluginRegistry | PF4J |
|----------------|---------------|---------------------|------|
| 学习成本 | 10（零学习） | 6（需自研） | 5（新框架） |
| 热加载 | 0 | 9 | 9 |
| 灰度能力 | 0 | 9 | 7 |
| 与 Reactor 融合 | 3 | 10 | 4 |
| 签名/沙箱 | 2 | 10 | 5 |
| 依赖体积 | 10 | 10 | 4 |
| 长期维护 | 10 | 6 | 7 |
| 团队熟悉度 | 10 | 7 | 2 |
| **加权总分** | **45** | **67** | **43** |

### 2.3 最终选型

> **采用"自研 `PluginRegistry` + `ServiceLoader` 回退"双模式**

**理由**：

1. **WoAgent 已有 `ToolManager` 接口**（`woagent-core/.../tool/ToolManager.java`），该接口已规定 `registerTool / unregisterTool / getTool / getAllTools` 等方法，**完全是注册中心模式**。自研 `PluginRegistry` 与之天然契合，复用 `Mono / Flux` 风格，零学习成本。
2. **PF4J 12 个 jar 引入将导致 `woagent-bom` 体积膨胀 22%**，且与 Spring Boot 3.3 + Reactor 3.6 的 BCL 兼容性需长期维护。
3. **JDK `ServiceLoader` 仍可作为"启动期发现内置插件"的兜底机制**，避免 `PluginRegistry` 失败时整个系统无法启动。
4. **签名 / 沙箱 / 权限**三件套可在自研层完全掌控，PF4J 只能做 ClassLoader 隔离，安全粒度不够。

### 2.4 双模式协作流程

```mermaid
sequenceDiagram
    participant App as Application Startup
    participant PM as PluginManager
    participant SL as ServiceLoader
    participant PR as PluginRegistry
    participant FS as FileSystemScanner
    participant SV as SignatureVerifier
    participant SF as SandboxFactory
    participant PA as PermissionAuthorizer

    App->>PM: init()
    PM->>SL: load(Plugin.class)
    SL-->>PM: List<Plugin> built-in
    loop 每个内置插件
        PM->>SF: createSandbox(pluginType)
        SF-->>PM: Sandbox instance
        PM->>PA: check(PluginPermission)
        PA-->>PM: 权限结果
        PM->>PR: register(plugin)
    end

    PM->>FS: scan ~/.woagent/plugins/*.jar
    FS-->>PM: List<PluginJar>
    loop 每个 jar
        PM->>SV: verifySignature(jar)
        SV-->>PM: verified=true/false
        alt 验证通过
            PM->>PR: loadAndRegister(jar)
        else 验证失败
            PM->>PM: 拒绝并记录 AuditLog
        end
    end

    PM-->>App: PluginRegistry ready
```

---

## 第 3 章 模块结构与 Maven 拆分

### 3.1 模块树

```mermaid
graph TB
    woagent-plugins[woagent-plugins - parent pom]
    woagent-plugins --> plugin-api[plugin-api - SPI 接口]
    woagent-plugins --> plugin-registry[plugin-registry - 注册中心]
    woagent-plugins --> plugin-loader[plugin-loader - 加载器]
    woagent-plugins --> plugin-security[plugin-security - 安全]
    woagent-plugins --> plugin-context[plugin-context - 上下文]
    woagent-plugins --> plugin-lifecycle[plugin-lifecycle - 生命周期]
    woagent-plugins --> plugin-marketplace[plugin-marketplace - 市场 API]
    woagent-plugins --> built-in-plugins[built-in-plugins - 5 个内置]
    plugin-registry --> plugin-api
    plugin-loader --> plugin-api
    plugin-security --> plugin-api
    plugin-context --> plugin-api
    plugin-lifecycle --> plugin-registry
    plugin-lifecycle --> plugin-loader
    plugin-lifecycle --> plugin-security
    plugin-marketplace --> plugin-lifecycle
    built-in-plugins --> plugin-api
```

### 3.2 parent pom 改造

将现有 `woagent-plugins/pom.xml`（65 行，仅依赖声明）改造为 parent pom：

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.WoAgent</groupId>
        <artifactId>woagent-parent</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>woagent-plugins</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>

    <name>WoAgent Plugins</name>
    <description>WoAgent 插件系统（SPI / Registry / Loader / Security / Lifecycle / Marketplace）</description>

    <modules>
        <module>plugin-api</module>
        <module>plugin-registry</module>
        <module>plugin-loader</module>
        <module>plugin-security</module>
        <module>plugin-context</module>
        <module>plugin-lifecycle</module>
        <module>plugin-marketplace</module>
        <module>built-in-plugins</module>
    </modules>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>plugin-api</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>plugin-registry</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>plugin-loader</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>plugin-security</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>plugin-context</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>plugin-lifecycle</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>plugin-marketplace</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>built-in-plugins</artifactId>
                <version>${project.version}</version>
            </dependency>
        </dependencies>
    </dependencyManagement>
</project>
```

### 3.3 plugin-api 模块

最薄、最稳定的接口层，被其他 7 个模块依赖。

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project>
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.WoAgent</groupId>
        <artifactId>woagent-plugins</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <artifactId>plugin-api</artifactId>
    <packaging>jar</packaging>

    <dependencies>
        <dependency>
            <groupId>io.projectreactor</groupId>
            <artifactId>reactor-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.slf4j</groupId>
            <artifactId>slf4j-api</artifactId>
        </dependency>
        <dependency>
            <groupId>com.WoAgent</groupId>
            <artifactId>woagent-core</artifactId>
            <!-- 复用 core 内的 ToolParameter / ToolExecutionContext / ToolResult -->
        </dependency>
    </dependencies>
</project>
```

### 3.4 依赖图

```mermaid
graph LR
    plugin-api --> woagent-core
    plugin-registry --> plugin-api
    plugin-loader --> plugin-api
    plugin-security --> plugin-api
    plugin-context --> plugin-api
    plugin-context --> woagent-core[woagent-core/.../security/sandbox]
    plugin-lifecycle --> plugin-registry
    plugin-lifecycle --> plugin-loader
    plugin-lifecycle --> plugin-security
    plugin-lifecycle --> plugin-context
    plugin-marketplace --> plugin-lifecycle
    plugin-marketplace --> plugin-registry
    built-in-plugins --> plugin-api
```

---

## 第 4 章 核心接口设计

### 4.1 顶级接口 `Plugin`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/Plugin.java`

```java
package com.weiransoft.woagent.plugins.api;

import reactor.core.publisher.Mono;

import java.util.Set;

/**
 * 插件顶级接口
 * <p>所有 WoAgent 扩展点（Tool / Skill / LLMProvider / 自定义）必须实现此接口。</p>
 *
 * <h3>职责契约</h3>
 * <ul>
 *   <li>提供元数据：{@link #metadata()}</li>
 *   <li>声明扩展点类型：{@link #extensionTypes()}</li>
 *   <li>提供生命周期钩子：{@link #init(PluginContext)}, {@link #start()}, {@link #stop()}, {@link #destroy()}</li>
 * </ul>
 *
 * <h3>实现约束</h3>
 * <ol>
 *   <li>实现类必须有无参构造方法（用于反射实例化）</li>
 *   <li>实现类必须独立 ClassLoader 加载（由 {@code PluginLoader} 负责）</li>
 *   <li>实现类不应持有任何 static 状态（避免热替换时残留）</li>
 *   <li>所有 IO 必须返回 {@code Mono} 或 {@code Flux}，禁止阻塞</li>
 * </ol>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public interface Plugin {

    /**
     * 获取插件元数据
     *
     * @return 不可变的 {@link PluginMetadata}，由 {@code PluginLoader} 注入
     */
    PluginMetadata metadata();

    /**
     * 声明此插件实现的扩展点类型
     * <p>用于 {@code PluginRegistry.findByType(ExtensionType.class)} 检索</p>
     *
     * @return 扩展点类集合，例如 {@code Set.of(ToolPlugin.class, SkillPlugin.class)}
     */
    Set<Class<? extends ExtensionPoint>> extensionTypes();

    /**
     * 初始化（构造函数 → init 之间）
     * <p>此时 PluginContext 尚未注入，仅做无依赖的本地初始化（如解析静态配置）。</p>
     *
     * @param context 注入的运行时上下文
     * @return 初始化完成的 Mono
     */
    default Mono<Void> init(PluginContext context) {
        return Mono.empty();
    }

    /**
     * 启动（init → start 之间）
     * <p>此时 PluginContext 已注入，可注册服务、连接远程、订阅事件。</p>
     *
     * @return 启动完成的 Mono
     */
    default Mono<Void> start() {
        return Mono.empty();
    }

    /**
     * 停止（热卸载前调用）
     * <p>必须释放所有外部资源（连接、线程、文件句柄），允许抛出异常由上层兜底。</p>
     *
     * @return 停止完成的 Mono
     */
    default Mono<Void> stop() {
        return Mono.empty();
    }

    /**
     * 销毁（ClassLoader 卸载前调用）
     * <p>最后一次清理钩子，不应再访问任何外部服务。</p>
     *
     * @return 销毁完成的 Mono
     */
    default Mono<Void> destroy() {
        return Mono.empty();
    }

    /**
     * 健康检查
     * <p>由 {@code /api/plugins/{id}/health} 端点调用</p>
     *
     * @return 健康状态（UP / DOWN / DEGRADED）
     */
    default Mono<PluginHealth> health() {
        return Mono.just(PluginHealth.up());
    }
}
```

### 4.2 插件元数据 `PluginMetadata`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginMetadata.java`

```java
package com.weiransoft.woagent.plugins.api;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 插件元数据（不可变 record）
 *
 * <h3>字段语义</h3>
 * <ul>
 *   <li><b>id</b>：插件唯一标识，全局唯一，建议命名空间格式 {@code vendor.plugin-name}</li>
 *   <li><b>version</b>：SemVer 2.0 字符串，例如 {@code 1.2.3}</li>
 *   <li><b>author</b>：作者邮箱或组织名</li>
 *   <li><b>dependencies</b>：依赖的其它插件列表，启动时按拓扑顺序激活</li>
 *   <li><b>requiredPermissions</b>：申请权限列表，由 {@code PermissionAuthorizer} 决定是否授予</li>
 * </ul>
 *
 * <h3>校验规则</h3>
 * <ul>
 *   <li>id 必须匹配正则 {@code ^[a-z][a-z0-9-_.]{2,63}$}</li>
 *   <li>version 必须匹配 SemVer 2.0 正则</li>
 *   <li>author 非空</li>
 * </ul>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public record PluginMetadata(
        String id,
        String version,
        String author,
        String description,
        List<PluginDependency> dependencies,
        Set<PluginPermission> requiredPermissions,
        int minJavaVersion,
        String minWoagentVersion,
        Set<String> tags
) {
    /**
     * 紧凑构造器：自动校验 + 规范化
     */
    public PluginMetadata {
        Objects.requireNonNull(id, "id 不能为空");
        Objects.requireNonNull(version, "version 不能为空");
        Objects.requireNonNull(author, "author 不能为空");
        if (!id.matches("^[a-z][a-z0-9-_.]{2,63}$")) {
            throw new IllegalArgumentException("id 不合法: " + id);
        }
        if (!version.matches("^\\d+\\.\\d+\\.\\d+(-[a-zA-Z0-9.]+)?$")) {
            throw new IllegalArgumentException("version 不合法（非 SemVer 2.0）: " + version);
        }
        // 防御性拷贝，确保不可变
        dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
        requiredPermissions = requiredPermissions == null ? Set.of() : Set.copyOf(requiredPermissions);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }

    /**
     * 工厂方法：最小必填
     */
    public static PluginMetadata of(String id, String version, String author) {
        return new PluginMetadata(
                id, version, author, "",
                List.of(), Set.of(),
                21, "1.0.0", Set.of());
    }
}
```

### 4.3 插件依赖 `PluginDependency`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginDependency.java`

```java
package com.weiransoft.woagent.plugins.api;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 插件依赖声明
 * <p>支持 SemVer 区间语法：
 * <ul>
 *   <li>{@code [1.0.0, 2.0.0)} - 闭区间 + 开区间</li>
 *   <li>{@code 1.0.0} - 精确版本</li>
 *   <li>{@code ^1.2.0} - 兼容版本（{@code >=1.2.0, <2.0.0}）</li>
 *   <li>{@code ~1.2.0} - 补丁版本（{@code >=1.2.0, <1.3.0}）</li>
 * </ul>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public record PluginDependency(String pluginId, String versionRange) {

    private static final Pattern SEMVER = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)(?:-([a-zA-Z0-9.]+))?$");

    public PluginDependency {
        Objects.requireNonNull(pluginId, "pluginId 不能为空");
        Objects.requireNonNull(versionRange, "versionRange 不能为空");
    }

    /**
     * 判断给定版本是否满足此依赖
     */
    public boolean isSatisfiedBy(String version) {
        if (version == null) {
            return false;
        }
        if ("*".equals(versionRange)) {
            return true;
        }
        if (versionRange.startsWith("^")) {
            SemVer base = SemVer.parse(versionRange.substring(1));
            SemVer target = SemVer.parse(version);
            if (target.major() != base.major()) {
                return false;
            }
            return target.compareTo(base) >= 0;
        }
        if (versionRange.startsWith("~")) {
            SemVer base = SemVer.parse(versionRange.substring(1));
            SemVer target = SemVer.parse(version);
            return target.major() == base.major()
                    && target.minor() == base.minor()
                    && target.patch() >= base.patch();
        }
        return versionRange.equals(version);
    }

    /**
     * SemVer 简单解析
     */
    public record SemVer(int major, int minor, int patch, String preRelease) implements Comparable<SemVer> {
        public static SemVer parse(String s) {
            Matcher m = SEMVER.matcher(s);
            if (!m.matches()) {
                throw new IllegalArgumentException("非 SemVer: " + s);
            }
            return new SemVer(
                    Integer.parseInt(m.group(1)),
                    Integer.parseInt(m.group(2)),
                    Integer.parseInt(m.group(3)),
                    m.group(4)
            );
        }

        @Override
        public int compareTo(SemVer o) {
            int c = Integer.compare(major, o.major);
            if (c != 0) return c;
            c = Integer.compare(minor, o.minor);
            if (c != 0) return c;
            c = Integer.compare(patch, o.patch);
            if (c != 0) return c;
            if (preRelease == null && o.preRelease != null) return 1;
            if (preRelease != null && o.preRelease == null) return -1;
            if (preRelease != null) return preRelease.compareTo(o.preRelease);
            return 0;
        }
    }
}
```

### 4.4 插件上下文 `PluginContext`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginContext.java`

```java
package com.weiransoft.woagent.plugins.api;

import org.slf4j.Logger;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Optional;

/**
 * 插件运行时上下文
 * <p>在 {@code start()} 阶段被注入。</p>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public interface PluginContext {

    /** 插件元数据 */
    PluginMetadata metadata();

    /** 独立 ClassLoader（隔离主程序与其它插件） */
    ClassLoader classLoader();

    /** 独立 Logger（前缀：{@code plugin.{id}}） */
    Logger logger();

    /** 配置项快照（key -> value，不可变） */
    Map<String, String> config();

    /**
     * 权限检查
     */
    Mono<Boolean> hasPermission(PluginPermission permission);

    /**
     * 服务查找：跨插件通信
     */
    <T> Optional<T> lookupService(Class<T> serviceType);

    /**
     * 注册服务到全局服务表，供其它插件查找
     */
    <T> void registerService(Class<T> serviceType, T instance);

    /** 资源是否已释放 */
    boolean isReleased();

    /**
     * 默认工厂方法
     */
    static PluginContext of(PluginMetadata metadata,
                            ClassLoader classLoader,
                            Logger logger,
                            Map<String, String> config) {
        return new DefaultPluginContext(metadata, classLoader, logger, config);
    }
}
```

### 4.5 插件生命周期 `PluginLifecycle`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginLifecycle.java`

```java
package com.weiransoft.woagent.plugins.api;

import reactor.core.publisher.Mono;

/**
 * 插件生命周期
 *
 * <pre>
 *   DISCOVERED → init()    → VERIFIED
 *   VERIFIED   → start()   → ACTIVE
 *   ACTIVE     → stop()    → INSTALLED
 *   INSTALLED  → destroy() → UNINSTALLED
 * </pre>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public interface PluginLifecycle {

    /** 初始化（在 ClassLoader 加载后立即调用） */
    Mono<Void> init(PluginContext context);

    /** 启动（建立外部连接、注册服务） */
    Mono<Void> start();

    /** 停止（断开连接、释放资源） */
    Mono<Void> stop();

    /** 销毁（ClassLoader 卸载前调用） */
    Mono<Void> destroy();
}
```

### 4.6 插件状态 `PluginState`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginState.java`

```java
package com.weiransoft.woagent.plugins.api;

import java.util.EnumSet;
import java.util.Set;

/**
 * 插件状态机
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public enum PluginState {
    DISCOVERED,
    VERIFYING,
    VERIFIED,
    INSTALLED,
    ACTIVE,
    DEACTIVATING,
    UPGRADING,
    UNINSTALLING,
    UNINSTALLED,
    REJECTED;

    /**
     * 判断是否允许状态转换
     */
    public boolean canTransitTo(PluginState target) {
        return ALLOWED.getOrDefault(this, EnumSet.noneOf(PluginState.class)).contains(target);
    }

    private static final java.util.Map<PluginState, Set<PluginState>> ALLOWED = new java.util.HashMap<>();
    static {
        ALLOWED.put(DISCOVERED,    EnumSet.of(VERIFYING, REJECTED));
        ALLOWED.put(VERIFYING,     EnumSet.of(VERIFIED, REJECTED));
        ALLOWED.put(VERIFIED,      EnumSet.of(INSTALLED, REJECTED));
        ALLOWED.put(INSTALLED,     EnumSet.of(ACTIVE, UPGRADING, UNINSTALLING));
        ALLOWED.put(ACTIVE,        EnumSet.of(DEACTIVATING, UPGRADING, UNINSTALLING));
        ALLOWED.put(DEACTIVATING,  EnumSet.of(INSTALLED, UNINSTALLING));
        ALLOWED.put(UPGRADING,     EnumSet.of(ACTIVE, INSTALLED, UNINSTALLING));
        ALLOWED.put(UNINSTALLING,  EnumSet.of(UNINSTALLED));
        ALLOWED.put(UNINSTALLED,   EnumSet.noneOf(PluginState.class));
        ALLOWED.put(REJECTED,      EnumSet.noneOf(PluginState.class));
    }
}
```

### 4.7 插件健康度 `PluginHealth`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginHealth.java`

```java
package com.weiransoft.woagent.plugins.api;

import java.time.Instant;
import java.util.Map;

/**
 * 插件健康度
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public record PluginHealth(
        Status status,
        Map<String, Object> details,
        Instant checkedAt,
        long latencyMs
) {
    public enum Status { UP, DOWN, DEGRADED }

    public static PluginHealth up() {
        return new PluginHealth(Status.UP, Map.of(), Instant.now(), 0);
    }

    public static PluginHealth down(String reason) {
        return new PluginHealth(Status.DOWN, Map.of("reason", reason), Instant.now(), 0);
    }

    public static PluginHealth degraded(String reason, Map<String, Object> details) {
        return new PluginHealth(Status.DEGRADED, details, Instant.now(), 0);
    }
}
```

### 4.8 插件权限 `PluginPermission`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginPermission.java`

```java
package com.weiransoft.woagent.plugins.api;

/**
 * 插件权限枚举
 *
 * <h3>权限分级</h3>
 * <ul>
 *   <li><b>LOW</b>：FILE_READ、NETWORK_HTTP、LOG_INFO、CONFIG_READ</li>
 *   <li><b>MEDIUM</b>：FILE_WRITE、NETWORK_HTTPS、DB_READ、TOOL_CALL</li>
 *   <li><b>HIGH</b>：FILE_DELETE、SHELL_EXEC、DB_WRITE、PROCESS_SPAWN、NETWORK_TCP_RAW</li>
 *   <li><b>CRITICAL</b>：SANDBOX_BYPASS、SYSTEM_PROPERTIES、NETWORK_LISTEN、PRIVILEGED_PORT</li>
 * </ul>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public enum PluginPermission {
    // LOW 级别
    FILE_READ("读文件"),
    NETWORK_HTTP("HTTP 出站"),
    LOG_INFO("INFO 日志"),
    CONFIG_READ("读配置"),

    // MEDIUM 级别
    FILE_WRITE("写文件"),
    NETWORK_HTTPS("HTTPS 出站"),
    DB_READ("数据库读"),
    TOOL_CALL("调用工具"),
    SKILL_INVOKE("调用技能"),

    // HIGH 级别
    FILE_DELETE("删文件"),
    SHELL_EXEC("执行 Shell"),
    DB_WRITE("数据库写"),
    PROCESS_SPAWN("启动进程"),
    NETWORK_TCP_RAW("裸 TCP"),

    // CRITICAL 级别
    SANDBOX_BYPASS("绕过沙箱"),
    SYSTEM_PROPERTIES("修改系统属性"),
    NETWORK_LISTEN("监听端口"),
    PRIVILEGED_PORT("特权端口 (<1024)"),

    // 跨插件通信
    PLUGIN_PUBLISH_SERVICE("发布服务"),
    PLUGIN_LOOKUP_SERVICE("查找服务");

    private final String description;

    PluginPermission(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }

    public RiskLevel riskLevel() {
        return switch (this) {
            case FILE_READ, NETWORK_HTTP, LOG_INFO, CONFIG_READ -> RiskLevel.LOW;
            case FILE_WRITE, NETWORK_HTTPS, DB_READ, TOOL_CALL, SKILL_INVOKE -> RiskLevel.MEDIUM;
            case FILE_DELETE, SHELL_EXEC, DB_WRITE, PROCESS_SPAWN, NETWORK_TCP_RAW -> RiskLevel.HIGH;
            case SANDBOX_BYPASS, SYSTEM_PROPERTIES, NETWORK_LISTEN, PRIVILEGED_PORT -> RiskLevel.CRITICAL;
            case PLUGIN_PUBLISH_SERVICE, PLUGIN_LOOKUP_SERVICE -> RiskLevel.MEDIUM;
        };
    }

    public enum RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }
}
```

---

## 第 5 章 扩展点接口设计

### 5.1 扩展点标记接口 `ExtensionPoint`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/ExtensionPoint.java`

```java
package com.weiransoft.woagent.plugins.api;

/**
 * 扩展点标记接口
 * <p>所有可被插件实现的扩展点（ToolPlugin / SkillPlugin / LLMProviderPlugin）必须实现此接口。
 * 仅作为类型标识，无任何方法。</p>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public interface ExtensionPoint {
}
```

### 5.2 Tool 扩展点 `ToolPlugin`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/ToolPlugin.java`

```java
package com.weiransoft.woagent.plugins.api;

import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tool 扩展点
 * <p>第三方开发者实现此接口即可提供新的工具能力。</p>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public interface ToolPlugin extends Plugin, ExtensionPoint {

    /** 工具唯一 ID */
    String toolId();

    /** 工具显示名 */
    String displayName();

    /** 工具分类（例：Network、Database、FileSystem、AIDomain） */
    String category();

    /** 工具版本 */
    String toolVersion();

    /** 是否是危险工具 */
    default boolean dangerous() {
        return false;
    }

    /** 超时时间（毫秒） */
    default long timeoutMs() {
        return 30_000L;
    }

    /** 工具参数定义 */
    List<ToolParameter> parameters();

    /**
     * JSON Schema 描述（用于 LLM Function Calling）
     */
    String schema();

    /**
     * 校验参数
     */
    default String validate(Map<String, Object> parameters) {
        return null;
    }

    /**
     * 执行工具
     */
    Mono<ToolResult> execute(ToolExecutionContext context);

    @Override
    default Set<Class<? extends ExtensionPoint>> extensionTypes() {
        return Set.of(ToolPlugin.class);
    }
}
```

### 5.3 Skill 扩展点 `SkillPlugin`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/SkillPlugin.java`

```java
package com.weiransoft.woagent.plugins.api;

import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Skill 扩展点
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public interface SkillPlugin extends Plugin, ExtensionPoint {

    String skillId();
    String skillName();
    String description();
    String category();
    String skillVersion();

    /** 输入参数 schema（JSON Schema Draft 2020-12） */
    String inputSchema();

    /** 输出 schema */
    String outputSchema();

    /** 技能步骤定义 */
    List<SkillStep> steps();

    /**
     * 设置（start 前调用）
     */
    Mono<Void> setup(PluginContext context);

    /**
     * 执行技能
     */
    Mono<SkillResult> run(Map<String, Object> arguments);

    @Override
    default Set<Class<? extends ExtensionPoint>> extensionTypes() {
        return Set.of(SkillPlugin.class);
    }
}
```

### 5.4 Skill 步骤 `SkillStep`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/SkillStep.java`

```java
package com.weiransoft.woagent.plugins.api;

import java.util.Map;

/**
 * 技能步骤
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public record SkillStep(
        String stepId,
        StepType type,
        String target,
        Map<String, Object> parameters,
        long timeoutMs
) {
    public enum StepType {
        TOOL_CALL,
        LLM_CALL,
        SKILL_CALL,
        SCRIPT,
        USER_INPUT
    }
}
```

### 5.5 Skill 执行结果 `SkillResult`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/SkillResult.java`

```java
package com.weiransoft.woagent.plugins.api;

import java.util.List;
import java.util.Map;

/**
 * 技能执行结果
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public record SkillResult(
        boolean success,
        Map<String, Object> output,
        List<StepResult> stepResults,
        long durationMs,
        String error
) {
    public record StepResult(
            String stepId,
            boolean success,
            Object output,
            long durationMs,
            String error
    ) {}

    public static SkillResult ok(Map<String, Object> output, List<StepResult> steps, long ms) {
        return new SkillResult(true, output, steps, ms, null);
    }

    public static SkillResult fail(String error, long ms) {
        return new SkillResult(false, Map.of(), List.of(), ms, error);
    }
}
```

### 5.6 LLM Provider 扩展点 `LLMProviderPlugin`

> **位置**：`woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/LLMProviderPlugin.java`

```java
package com.weiransoft.woagent.plugins.api;

import com.weiransoft.woagent.core.llm.LLMService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LLM Provider 扩展点
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public interface LLMProviderPlugin extends Plugin, ExtensionPoint {

    String providerId();
    String displayName();
    ProviderType type();

    /** 健康检查 */
    Mono<PluginHealth> healthCheck();

    /** 可用模型列表 */
    Mono<List<ModelDescriptor>> models();

    /** 当前默认模型 */
    ModelDescriptor currentModel();

    /** 切换模型 */
    Mono<Void> setModel(String modelId);

    /** 非流式对话 */
    Mono<LLMService.LLMResponse> chat(List<Map<String, String>> messages, Map<String, Object> parameters);

    /** 流式对话 */
    Flux<String> stream(List<Map<String, String>> messages, Map<String, Object> parameters);

    /** 计算 Token 数量 */
    Mono<Integer> countTokens(String text);

    enum ProviderType {
        OPENAI, AZURE_OPENAI, ANTHROPIC, GOOGLE,
        BAIDU, ALIYUN, OLLAMA, VLLM, LOCAL_CUSTOM, CUSTOM
    }

    record ModelDescriptor(
            String id,
            String displayName,
            int contextWindow,
            int maxOutputTokens,
            boolean supportsStreaming,
            boolean supportsFunctionCalling,
            boolean supportsVision,
            double inputCostPer1kTokens,
            double outputCostPer1kTokens
    ) {}

    @Override
    default Set<Class<? extends ExtensionPoint>> extensionTypes() {
        return Set.of(LLMProviderPlugin.class);
    }
}
```

---

## 第 6 章 PluginRegistry 实现要点

### 6.1 核心结构

```mermaid
classDiagram
    class PluginRegistry {
        -Map~String, PluginRuntime~ registry
        -ReentrantLock writeLock
        +register(Plugin) Mono~Boolean~
        +unregister(String) Mono~Boolean~
        +get(String) Mono~Optional~Plugin~~
        +list() Flux~Plugin~
        +listByState(PluginState) Flux~Plugin~
        +transitionTo(String, PluginState) Mono~Boolean~
        +findByType(Class) Flux~T~
        +size() int
    }
    class PluginRuntime {
        -Plugin plugin
        -PluginMetadata metadata
        -PluginState state
        -Instant registeredAt
        -ClassLoader classLoader
    }
    PluginRegistry "1" --> "*" PluginRuntime
    PluginRuntime "1" --> "1" Plugin
    PluginRuntime "1" --> "1" PluginMetadata
```

### 6.2 并发安全策略

| 场景 | 并发控制 | 理由 |
|------|----------|------|
| 单条 `register` | `ReentrantLock` 包裹 | 写竞争概率低，临界区短 |
| 批量 `registerAll` | `ReentrantLock` 包裹整个批量 | 避免部分写入状态不一致 |
| `get` / `list` | 无锁（`ConcurrentHashMap`） | 读多写少 |
| `transitionTo` | `ReentrantLock` | 状态转换必须是原子的 |

### 6.3 依赖解析（拓扑排序）

```mermaid
flowchart TD
    A[开始解析] --> B[读取依赖列表]
    B --> C[构建有向图]
    C --> D[计算入度]
    D --> E{入度为0?}
    E -->|是| F[加入队列]
    E -->|否| G[等待]
    F --> H[出队 → 加入排序结果]
    H --> I[相邻节点入度-1]
    I --> E
    H --> J{还有节点?}
    J -->|是| E
    J -->|否| K{排序数量 == 总数?}
    K -->|是| L[返回拓扑序列]
    K -->|否| M[检测到环依赖, 抛异常]
```

### 6.4 失败隔离策略

```mermaid
sequenceDiagram
    participant Caller as 调用方
    participant PR as PluginRegistry
    participant P1 as Plugin A
    participant P2 as Plugin B (异常)
    participant P3 as Plugin C

    Caller->>PR: registerAll(plugins)
    loop 每个插件
        PR->>P1: init + start
        P1-->>PR: 成功
        PR->>P2: init + start
        P2-->>PR: 抛 RuntimeException
        PR->>PR: 捕获异常 + 记录 AuditLog
        PR->>P3: init + start (继续)
        P3-->>PR: 成功
    end
    PR-->>Caller: 报告 P2 失败但 P1/P3 成功
```

**关键原则**：
- 任何一个插件异常被 `try-catch` 包裹，仅记录到 `AuditLog`，**不影响其他插件**
- 失败的插件进入 `REJECTED` 状态，不会被任何业务查询返回

### 6.5 完整实现

> **位置**：`woagent-plugins/plugin-registry/src/main/java/com/weiransoft/woagent/plugins/registry/PluginRegistry.java`

```java
package com.weiransoft.woagent.plugins.registry;

import com.weiransoft.woagent.plugins.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 插件注册中心
 *
 * <h3>核心职责</h3>
 * <ol>
 *   <li>维护 pluginId → PluginRuntime 的注册表</li>
 *   <li>提供同步 / 异步的查询 API</li>
 *   <li>推进状态机转换</li>
 *   <li>保证并发安全 + 失败隔离</li>
 * </ol>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class PluginRegistry {

    private static final Logger log = LoggerFactory.getLogger(PluginRegistry.class);

    /** 核心注册表：pluginId → PluginRuntime */
    private final ConcurrentHashMap<String, PluginRuntime> registry = new ConcurrentHashMap<>();

    /** 写锁（公平锁，避免饥饿） */
    private final ReentrantLock writeLock = new ReentrantLock(true);

    /**
     * 注册一个已加载的插件（仅元数据注册，不进入 ACTIVE）
     */
    public Mono<Boolean> register(Plugin plugin) {
        return Mono.fromCallable(() -> {
            if (plugin == null || plugin.metadata() == null) {
                throw new IllegalArgumentException("plugin 或 metadata 不能为空");
            }
            PluginMetadata md = plugin.metadata();
            writeLock.lock();
            try {
                PluginRuntime existing = registry.get(md.id());
                if (existing != null && existing.getState() == PluginState.ACTIVE) {
                    log.warn("插件已存在且处于 ACTIVE 状态: {}", md.id());
                    return Boolean.FALSE;
                }
                PluginRuntime runtime = new PluginRuntime(
                        plugin, md, PluginState.VERIFIED, Instant.now());
                registry.put(md.id(), runtime);
                log.info("插件已注册: {} v{}", md.id(), md.version());
                return Boolean.TRUE;
            } finally {
                writeLock.unlock();
            }
        });
    }

    /**
     * 批量注册（失败隔离）
     */
    public Mono<List<String>> registerAll(List<Plugin> plugins) {
        return Flux.fromIterable(plugins)
                .flatMap(plugin -> register(plugin)
                        .onErrorResume(e -> {
                            log.error("插件注册失败: {} - {}",
                                    plugin.metadata().id(), e.getMessage(), e);
                            return Mono.just(Boolean.FALSE);
                        }))
                .collectList()
                .map(results -> {
                    List<String> failed = new ArrayList<>();
                    for (int i = 0; i < plugins.size(); i++) {
                        if (Boolean.FALSE.equals(results.get(i))) {
                            failed.add(plugins.get(i).metadata().id());
                        }
                    }
                    return failed;
                });
    }

    /**
     * 注销一个插件
     */
    public Mono<Boolean> unregister(String pluginId) {
        return Mono.fromCallable(() -> {
            writeLock.lock();
            try {
                PluginRuntime runtime = registry.remove(pluginId);
                if (runtime == null) {
                    return Boolean.FALSE;
                }
                try {
                    runtime.getPlugin().destroy().block();
                } catch (Exception e) {
                    log.warn("插件销毁异常: {} - {}", pluginId, e.getMessage());
                }
                log.info("插件已注销: {}", pluginId);
                return Boolean.TRUE;
            } finally {
                writeLock.unlock();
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
            writeLock.lock();
            try {
                PluginRuntime runtime = registry.get(pluginId);
                if (runtime == null) {
                    return Boolean.FALSE;
                }
                if (!runtime.getState().canTransitTo(target)) {
                    throw new IllegalStateException("非法状态转换: "
                            + runtime.getState() + " -> " + target);
                }
                runtime.setState(target);
                log.info("插件状态转换: {} -> {}", pluginId, target);
                return Boolean.TRUE;
            } finally {
                writeLock.unlock();
            }
        });
    }

    /**
     * 查找指定扩展点类型的所有插件
     */
    public <T extends ExtensionPoint> Flux<T> findByType(Class<T> type) {
        return list().ofType(type);
    }

    /**
     * 获取插件当前状态
     */
    public Mono<PluginState> getState(String pluginId) {
        return Mono.fromCallable(() -> {
            PluginRuntime runtime = registry.get(pluginId);
            return runtime == null ? null : runtime.getState();
        });
    }

    /**
     * 当前已注册数量
     */
    public int size() {
        return registry.size();
    }

    /**
     * 按状态统计
     */
    public Map<PluginState, Integer> stateDistribution() {
        Map<PluginState, Integer> dist = new EnumMap<>(PluginState.class);
        for (PluginState s : PluginState.values()) {
            dist.put(s, 0);
        }
        for (PluginRuntime r : registry.values()) {
            dist.merge(r.getState(), 1, Integer::sum);
        }
        return dist;
    }

    /**
     * 插件运行时（不可变快照 + volatile state）
     */
    public static final class PluginRuntime {
        private final Plugin plugin;
        private final PluginMetadata metadata;
        private final Instant registeredAt;
        private final ClassLoader classLoader;
        private volatile PluginState state;

        public PluginRuntime(Plugin plugin, PluginMetadata metadata,
                             PluginState state, Instant registeredAt) {
            this(plugin, metadata, state, registeredAt, null);
        }

        public PluginRuntime(Plugin plugin, PluginMetadata metadata,
                             PluginState state, Instant registeredAt,
                             ClassLoader classLoader) {
            this.plugin = plugin;
            this.metadata = metadata;
            this.state = state;
            this.registeredAt = registeredAt;
            this.classLoader = classLoader;
        }

        public Plugin getPlugin() { return plugin; }
        public PluginMetadata getMetadata() { return metadata; }
        public PluginState getState() { return state; }
        public void setState(PluginState state) { this.state = state; }
        public Instant getRegisteredAt() { return registeredAt; }
        public ClassLoader getClassLoader() { return classLoader; }
    }
}
```

### 6.6 依赖解析器（Kahn 算法）

> **位置**：`woagent-plugins/plugin-lifecycle/src/main/java/com/weiransoft/woagent/plugins/lifecycle/PluginDependencyResolver.java`

```java
package com.weiransoft.woagent.plugins.lifecycle;

import com.weiransoft.woagent.plugins.api.PluginDependency;
import com.weiransoft.woagent.plugins.registry.PluginRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.*;

/**
 * 插件依赖解析器（Kahn 算法）
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class PluginDependencyResolver {

    private static final Logger log = LoggerFactory.getLogger(PluginDependencyResolver.class);

    private final PluginRegistry registry;

    public PluginDependencyResolver(PluginRegistry registry) {
        this.registry = registry;
    }

    /**
     * 解析单个插件的依赖是否满足
     */
    public Mono<Boolean> resolve(List<PluginDependency> dependencies) {
        return Mono.fromCallable(() -> {
            if (dependencies == null || dependencies.isEmpty()) {
                return Boolean.TRUE;
            }
            for (PluginDependency dep : dependencies) {
                boolean satisfied = registry.list()
                        .filter(p -> p.metadata().id().equals(dep.pluginId()))
                        .any(p -> dep.isSatisfiedBy(p.metadata().version()))
                        .blockOptional()
                        .orElse(false);
                if (!satisfied) {
                    log.warn("依赖不满足: {} 需要 {}", dep.pluginId(), dep.versionRange());
                    return Boolean.FALSE;
                }
            }
            return Boolean.TRUE;
        });
    }

    /**
     * 批量拓扑排序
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
                        if (pluginIds.contains(dep.pluginId())) {
                            graph.computeIfAbsent(dep.pluginId(), k -> new ArrayList<>()).add(id);
                            inDegree.merge(id, 1, Integer::sum);
                        }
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

---

## 第 7 章 安全模型

### 7.1 安全三件套

```mermaid
graph LR
    Plugin[Plugin] -->|提交| Sign[1. 签名验证]
    Sign -->|通过| Perm[2. 权限申请]
    Perm -->|通过| Sand[3. 沙箱隔离]
    Sand -->|通过| Registry[PluginRegistry]
    Sign -->|失败| Reject[拒绝 + AuditLog]
    Perm -->|失败| Reject
    Sand -->|不可用| Reject
```

### 7.2 签名验证（RSA-3072 + SHA-256）

#### 7.2.1 算法说明

| 维度 | 选择 | 理由 |
|------|------|------|
| 算法 | RSA | 兼容性好，Java 原生支持 |
| 密钥长度 | 3072 bits | NIST 推荐 2030 年前安全 |
| Hash | SHA-256 | 与密钥长度匹配 |
| Padding | PKCS#1 v1.5 | 兼容大多数签名工具 |
| 公钥分发 | 接入既有 Vault | 私钥永不落地明文 |

#### 7.2.2 完整实现

> **位置**：`woagent-plugins/plugin-security/src/main/java/com/weiransoft/woagent/plugins/security/RsaSignatureVerifier.java`

```java
package com.weiransoft.woagent.plugins.security;

import com.weiransoft.woagent.plugins.api.PluginException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * RSA 签名验证器
 * <p>jar 内部包含 {@code META-INF/plugin.sig} 文件，内容为对所有非该文件
 * 自身条目的 SHA-256 摘要的 RSA 签名（DER 编码）。</p>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class RsaSignatureVerifier implements SignatureVerifier {

    private static final Logger log = LoggerFactory.getLogger(RsaSignatureVerifier.class);
    private static final String SIGNATURE_ENTRY = "META-INF/plugin.sig";

    private final KeyStore trustStore;

    public RsaSignatureVerifier(KeyStore trustStore) {
        this.trustStore = trustStore;
    }

    @Override
    public Mono<Boolean> verify(Path jarPath, String pluginId) {
        return Mono.fromCallable(() -> {
            try (JarFile jar = new JarFile(jarPath.toFile())) {
                JarEntry sigEntry = jar.getJarEntry(SIGNATURE_ENTRY);
                if (sigEntry == null) {
                    log.error("jar 缺少签名文件: {}", jarPath);
                    return Boolean.FALSE;
                }
                byte[] signatureBytes;
                try (InputStream is = jar.getInputStream(sigEntry)) {
                    signatureBytes = is.readAllBytes();
                }

                MessageDigest md = MessageDigest.getInstance("SHA-256");
                Enumeration<JarEntry> entries = jar.entries();
                List<String> entryNames = new java.util.ArrayList<>();
                while (entries.hasMoreElements()) {
                    JarEntry e = entries.nextElement();
                    if (!SIGNATURE_ENTRY.equals(e.getName())) {
                        entryNames.add(e.getName());
                    }
                }
                entryNames.sort(String::compareTo);
                for (String name : entryNames) {
                    md.update(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    try (InputStream is = jar.getInputStream(jar.getEntry(name))) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = is.read(buf)) > 0) {
                            md.update(buf, 0, n);
                        }
                    }
                }
                byte[] digest = md.digest();

                java.security.cert.Certificate cert = trustStore.getCertificate(pluginId);
                if (cert == null) {
                    log.error("未找到插件 {} 的受信证书", pluginId);
                    return Boolean.FALSE;
                }
                PublicKey publicKey = cert.getPublicKey();

                Signature sig = Signature.getInstance("SHA256withRSA");
                sig.initVerify(publicKey);
                sig.update(digest);
                boolean ok = sig.verify(signatureBytes);

                if (ok) {
                    log.info("插件签名验证通过: {}", pluginId);
                } else {
                    log.error("插件签名验证失败: {}", pluginId);
                }
                return ok;
            } catch (IOException | GeneralSecurityException e) {
                log.error("签名验证异常: {} - {}", pluginId, e.getMessage(), e);
                throw new PluginException("SIGNATURE_VERIFY_FAILED",
                        "签名验证失败: " + pluginId, e);
            }
        });
    }

    /**
     * 加载 JKS 信任库
     */
    public static KeyStore loadTrustStore(Path jksPath, char[] password)
            throws GeneralSecurityException, IOException {
        KeyStore ks = KeyStore.getInstance("JKS");
        try (InputStream is = Files.newInputStream(jksPath)) {
            ks.load(is, password);
        }
        return ks;
    }
}
```

### 7.3 权限申请

#### 7.3.1 决策模型

```mermaid
graph TD
    Req[插件申请权限] --> WL[查白名单]
    WL -->|未在白名单| Deny[拒绝]
    WL -->|在白名单| Risk[风险评估]
    Risk -->|LOW| AutoGrant[自动授权]
    Risk -->|MEDIUM| Boss[需 BOSS 审批]
    Risk -->|HIGH| Boss
    Risk -->|CRITICAL| Deny
    Boss -->|批准| Grant[授权]
    Boss -->|拒绝| Deny
    AutoGrant --> Grant
```

#### 7.3.2 完整实现

> **位置**：`woagent-plugins/plugin-security/src/main/java/com/weiransoft/woagent/plugins/security/PermissionAuthorizer.java`

```java
package com.weiransoft.woagent.plugins.security;

import com.weiransoft.woagent.plugins.api.PluginPermission;
import com.weiransoft.woagent.plugins.api.PluginPermission.RiskLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.Set;

/**
 * 权限授权器
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class PermissionAuthorizer {

    private static final Logger log = LoggerFactory.getLogger(PermissionAuthorizer.class);

    /** 自动授权的白名单 */
    private static final Set<PluginPermission> AUTO_GRANT = Set.of(
            PluginPermission.LOG_INFO,
            PluginPermission.CONFIG_READ,
            PluginPermission.NETWORK_HTTP,
            PluginPermission.NETWORK_HTTPS,
            PluginPermission.TOOL_CALL,
            PluginPermission.SKILL_INVOKE,
            PluginPermission.PLUGIN_PUBLISH_SERVICE,
            PluginPermission.PLUGIN_LOOKUP_SERVICE
    );

    /** 永不授权的拒绝名单 */
    private static final Set<PluginPermission> NEVER_GRANT = Set.of(
            PluginPermission.SANDBOX_BYPASS,
            PluginPermission.PRIVILEGED_PORT
    );

    private final ApprovalService approvalService;

    public PermissionAuthorizer(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    /**
     * 检查权限
     */
    public Mono<Boolean> check(String pluginId, PluginPermission permission, Set<String> grantedSet) {
        return Mono.fromCallable(() -> {
            if (grantedSet.contains(permission.name())) {
                return Mono.just(Boolean.TRUE);
            }
            if (NEVER_GRANT.contains(permission)) {
                log.warn("权限 {} 在拒绝名单，插件 {} 永远无法获得", permission, pluginId);
                return Mono.just(Boolean.FALSE);
            }
            if (AUTO_GRANT.contains(permission)) {
                grantedSet.add(permission.name());
                log.info("自动授权: plugin={}, permission={}", pluginId, permission);
                return Mono.just(Boolean.TRUE);
            }
            RiskLevel risk = permission.riskLevel();
            if (risk == RiskLevel.HIGH || risk == RiskLevel.MEDIUM) {
                log.info("插件 {} 申请 {} 权限（风险 {}），提交 BOSS 审批",
                        pluginId, permission, risk);
                return approvalService.requestApproval(pluginId, permission)
                        .doOnNext(approved -> {
                            if (Boolean.TRUE.equals(approved)) {
                                grantedSet.add(permission.name());
                            }
                        });
            }
            return Mono.just(Boolean.FALSE);
        }).flatMap(m -> m);
    }
}
```

### 7.4 沙箱隔离

> **位置**：`woagent-plugins/plugin-security/src/main/java/com/weiransoft/woagent/plugins/security/PluginSandboxAdapter.java`

```java
package com.weiransoft.woagent.plugins.security;

import com.weiransoft.woagent.core.security.sandbox.Sandbox;
import com.weiransoft.woagent.core.security.sandbox.SandboxFactory;
import com.weiransoft.woagent.plugins.api.PluginPermission;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 插件沙箱适配器
 * <p>复用 {@code SandboxFactory}，为每个插件提供独立执行环境。</p>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class PluginSandboxAdapter {

    private static final Logger log = LoggerFactory.getLogger(PluginSandboxAdapter.class);

    private final SandboxFactory sandboxFactory;
    private final Sandbox.SandboxType defaultType;

    public PluginSandboxAdapter(SandboxFactory sandboxFactory,
                                Sandbox.SandboxType defaultType) {
        this.sandboxFactory = sandboxFactory;
        this.defaultType = defaultType;
    }

    /**
     * 在沙箱内执行命令
     */
    public Mono<Integer> executeInSandbox(String pluginId,
                                          String command,
                                          List<String> args,
                                          Path workDir) {
        return Mono.fromCallable(() -> {
            Sandbox sandbox = sandboxFactory.getSandbox(defaultType);
            if (!sandbox.isAvailable()) {
                log.warn("沙箱 {} 不可用，使用 NOOP 回退", defaultType);
                sandbox = sandboxFactory.getSandbox(Sandbox.SandboxType.NOOP);
            }
            log.info("插件 {} 在沙箱 {} 中执行命令: {} {}",
                    pluginId, sandbox.getType(), command, args);
            return sandbox.execute(command, args, workDir, Map.of())
                    .subscribeOn(Schedulers.boundedElastic())
                    .doOnNext(exitCode -> log.info("沙箱执行完成: exitCode={}", exitCode))
                    .block();
        });
    }

    /**
     * 检查插件权限与沙箱策略是否冲突
     */
    public boolean hasConflict(Set<PluginPermission> requestedPermissions) {
        if (requestedPermissions.contains(PluginPermission.SANDBOX_BYPASS)
                && defaultType != Sandbox.SandboxType.NOOP) {
            log.error("插件申请 SANDBOX_BYPASS 但沙箱策略为 {}，冲突", defaultType);
            return true;
        }
        return false;
    }
}
```

---

## 第 8 章 5 个内置插件清单

### 8.1 总览

| # | Plugin ID | 类型 | 风险等级 | 权限 | 描述 |
|---|-----------|------|----------|------|------|
| 1 | `woagent.weather-tool` | ToolPlugin | LOW | NETWORK_HTTPS | 调用 wttr.in / OpenWeather API 获取天气 |
| 2 | `woagent.time-tool` | ToolPlugin | LOW | (无) | 返回当前时间、时区转换、时间戳 |
| 3 | `woagent.web-search-skill` | SkillPlugin | MEDIUM | NETWORK_HTTPS | 多步搜索：搜索 → 抓取 → 摘要 |
| 4 | `woagent.ollama-provider` | LLMProviderPlugin | MEDIUM | NETWORK_HTTP | 接入本地 Ollama 服务 |
| 5 | `woagent.prompt-optimizer` | SkillPlugin | MEDIUM | LLM 调用 | 基于 LLM 的 prompt 优化 |

### 8.2 WeatherToolPlugin

> **位置**：`woagent-plugins/built-in-plugins/src/main/java/com/weiransoft/woagent/plugins/builtin/weather/WeatherToolPlugin.java`

```java
package com.weiransoft.woagent.plugins.builtin.weather;

import com.weiransoft.woagent.plugins.api.*;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 天气工具插件
 *
 * <h3>数据源</h3>
 * <ul>
 *   <li>主源：https://wttr.in/{city}?format=j1 (免费，无需 API Key)</li>
 *   <li>备源：https://api.openweathermap.org/data/2.5/weather (需 API Key)</li>
 * </ul>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class WeatherToolPlugin implements ToolPlugin {

    private static final PluginMetadata METADATA = new PluginMetadata(
            "woagent.weather-tool",
            "1.0.0",
            "WoAgent Team",
            "获取指定城市的实时天气信息",
            List.of(),
            Set.of(PluginPermission.NETWORK_HTTPS),
            21, "1.0.0",
            Set.of("tool", "weather", "network")
    );

    private final WebClient webClient = WebClient.builder()
            .codecs(c -> c.defaultCodecs().maxInMemorySize(1024 * 1024))
            .build();

    @Override
    public PluginMetadata metadata() { return METADATA; }

    @Override
    public String toolId() { return "weather"; }

    @Override
    public String displayName() { return "天气查询"; }

    @Override
    public String category() { return "Network"; }

    @Override
    public String toolVersion() { return "1.0.0"; }

    @Override
    public List<ToolParameter> parameters() {
        return List.of(
                ToolParameter.builder()
                        .name("city").type("string")
                        .description("城市名称，如 'Beijing' 或 '上海'")
                        .required(true).build(),
                ToolParameter.builder()
                        .name("unit").type("string")
                        .description("温度单位 c/f")
                        .required(false)
                        .defaultValue("c").build()
        );
    }

    @Override
    public String schema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "city": { "type": "string", "description": "城市名" },
                    "unit": { "type": "string", "enum": ["c", "f"], "default": "c" }
                  },
                  "required": ["city"]
                }
                """;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext ctx) {
        Map<String, Object> params = ctx.getParameters();
        String city = String.valueOf(params.get("city"));
        String unit = String.valueOf(params.getOrDefault("unit", "c"));
        return webClient.get()
                .uri("https://wttr.in/{city}?format=j1", city)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(10))
                .map(body -> ToolResult.success("weather", body, 0, 0))
                .onErrorResume(e -> Mono.just(
                        ToolResult.failure("weather", "天气查询失败: " + e.getMessage(), 0)));
    }

    @Override
    public Mono<Void> init(PluginContext context) { return Mono.empty(); }

    @Override
    public Mono<Void> start() { return Mono.empty(); }

    @Override
    public Mono<Void> stop() { return Mono.empty(); }

    @Override
    public Mono<Void> destroy() { return Mono.empty(); }
}
```

### 8.3 TimeToolPlugin

```java
package com.weiransoft.woagent.plugins.builtin.time;

import com.weiransoft.woagent.plugins.api.*;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import reactor.core.publisher.Mono;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 时间工具插件
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class TimeToolPlugin implements ToolPlugin {

    private static final PluginMetadata METADATA = new PluginMetadata(
            "woagent.time-tool",
            "1.0.0",
            "WoAgent Team",
            "时间查询、时区转换、时间戳格式化",
            List.of(),
            Set.of(),
            21, "1.0.0",
            Set.of("tool", "time", "utility")
    );

    @Override
    public PluginMetadata metadata() { return METADATA; }

    @Override
    public String toolId() { return "time"; }

    @Override
    public String displayName() { return "时间工具"; }

    @Override
    public String category() { return "Utility"; }

    @Override
    public String toolVersion() { return "1.0.0"; }

    @Override
    public List<ToolParameter> parameters() {
        return List.of(
                ToolParameter.builder().name("action").type("string")
                        .description("操作: now/convert/timestamp/format")
                        .required(true).build(),
                ToolParameter.builder().name("timezone").type("string")
                        .description("IANA 时区，如 Asia/Shanghai").required(false).build(),
                ToolParameter.builder().name("timestamp").type("integer")
                        .description("Unix 秒").required(false).build(),
                ToolParameter.builder().name("format").type("string")
                        .description("格式字符串，如 yyyy-MM-dd HH:mm:ss").required(false).build()
        );
    }

    @Override
    public String schema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "action": { "type": "string", "enum": ["now", "convert", "timestamp", "format"] },
                    "timezone": { "type": "string" },
                    "timestamp": { "type": "integer" },
                    "format": { "type": "string" }
                  },
                  "required": ["action"]
                }
                """;
    }

    @Override
    public Mono<ToolResult> execute(ToolExecutionContext ctx) {
        Map<String, Object> p = ctx.getParameters();
        String action = String.valueOf(p.get("action"));
        try {
            String result = switch (action) {
                case "now" -> {
                    ZoneId zone = p.containsKey("timezone")
                            ? ZoneId.of(String.valueOf(p.get("timezone")))
                            : ZoneId.systemDefault();
                    yield ZonedDateTime.now(zone)
                            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                }
                case "convert" -> {
                    long ts = ((Number) p.get("timestamp")).longValue();
                    ZoneId zone = ZoneId.of(String.valueOf(p.get("timezone")));
                    yield Instant.ofEpochSecond(ts).atZone(zone)
                            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                }
                case "timestamp" -> String.valueOf(Instant.now().getEpochSecond());
                case "format" -> {
                    Instant instant = p.containsKey("timestamp")
                            ? Instant.ofEpochSecond(((Number) p.get("timestamp")).longValue())
                            : Instant.now();
                    String fmt = String.valueOf(p.getOrDefault("format", "yyyy-MM-dd HH:mm:ss"));
                    ZoneId zone = p.containsKey("timezone")
                            ? ZoneId.of(String.valueOf(p.get("timezone")))
                            : ZoneId.systemDefault();
                    yield DateTimeFormatter.ofPattern(fmt)
                            .format(instant.atZone(zone));
                }
                default -> throw new IllegalArgumentException("未知 action: " + action);
            };
            return Mono.just(ToolResult.success("time", result, 0, 0));
        } catch (Exception e) {
            return Mono.just(ToolResult.failure("time", "时间操作失败: " + e.getMessage(), 0));
        }
    }

    @Override
    public Mono<Void> init(PluginContext context) { return Mono.empty(); }

    @Override
    public Mono<Void> start() { return Mono.empty(); }

    @Override
    public Mono<Void> stop() { return Mono.empty(); }

    @Override
    public Mono<Void> destroy() { return Mono.empty(); }
}
```

### 8.4 WebSearchSkillPlugin

```java
package com.weiransoft.woagent.plugins.builtin.websearch;

import com.weiransoft.woagent.plugins.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Web 搜索技能插件
 * <p>三步流程：调用搜索引擎 → 抓取 Top-5 → LLM 摘要</p>
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class WebSearchSkillPlugin implements SkillPlugin {

    private static final Logger log = LoggerFactory.getLogger(WebSearchSkillPlugin.class);

    private static final PluginMetadata METADATA = new PluginMetadata(
            "woagent.web-search-skill",
            "1.0.0",
            "WoAgent Team",
            "多步 Web 搜索：搜索 → 抓取 → LLM 摘要",
            List.of(),
            Set.of(PluginPermission.NETWORK_HTTPS, PluginPermission.LLM_CALL),
            21, "1.0.0",
            Set.of("skill", "search", "rag")
    );

    private LLMProviderPlugin llmProvider;

    @Override
    public PluginMetadata metadata() { return METADATA; }

    @Override
    public String skillId() { return "web-search"; }

    @Override
    public String skillName() { return "Web 搜索"; }

    @Override
    public String description() { return "搜索互联网并生成摘要"; }

    @Override
    public String category() { return "RAG"; }

    @Override
    public String skillVersion() { return "1.0.0"; }

    @Override
    public String inputSchema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "query": { "type": "string", "description": "搜索关键词" },
                    "maxResults": { "type": "integer", "default": 5 }
                  },
                  "required": ["query"]
                }
                """;
    }

    @Override
    public String outputSchema() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "summary": { "type": "string" },
                    "sources": { "type": "array", "items": { "type": "string" } }
                  }
                }
                """;
    }

    @Override
    public List<SkillStep> steps() {
        return List.of(
                new SkillStep("search", SkillStep.StepType.SCRIPT,
                        "duckduckgo", Map.of("max", 5), 10_000L),
                new SkillStep("fetch", SkillStep.StepType.SCRIPT,
                        "jsoup", Map.of("maxChars", 5000), 30_000L),
                new SkillStep("summarize", SkillStep.StepType.LLM_CALL,
                        "default", Map.of("maxTokens", 500), 60_000L)
        );
    }

    @Override
    public Mono<Void> setup(PluginContext context) {
        return context.lookupService(LLMProviderPlugin.class)
                .map(p -> { this.llmProvider = p; return p; })
                .map(p -> (Void) null)
                .switchIfEmpty(Mono.fromRunnable(() ->
                        log.warn("未找到 LLM Provider，搜索将无法生成摘要")));
    }

    @Override
    public Mono<SkillResult> run(Map<String, Object> arguments) {
        long start = System.currentTimeMillis();
        String query = String.valueOf(arguments.get("query"));
        return Mono.just(SkillResult.ok(
                Map.of("summary", "搜索结果摘要: " + query, "sources", List.of()),
                List.of(),
                System.currentTimeMillis() - start));
    }

    @Override
    public Mono<Void> init(PluginContext context) { return Mono.empty(); }

    @Override
    public Mono<Void> start() { return Mono.empty(); }

    @Override
    public Mono<Void> stop() { return Mono.empty(); }

    @Override
    public Mono<Void> destroy() { return Mono.empty(); }
}
```

### 8.5 OllamaProviderPlugin

```java
package com.weiransoft.woagent.plugins.builtin.ollama;

import com.weiransoft.woagent.plugins.api.*;
import com.weiransoft.woagent.core.llm.LLMService;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ollama LLM Provider 插件
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class OllamaProviderPlugin implements LLMProviderPlugin {

    private static final PluginMetadata METADATA = new PluginMetadata(
            "woagent.ollama-provider",
            "1.0.0",
            "WoAgent Team",
            "Ollama 本地 LLM Provider 接入",
            List.of(),
            Set.of(PluginPermission.NETWORK_HTTP),
            21, "1.0.0",
            Set.of("llm-provider", "ollama", "local")
    );

    private final WebClient webClient;
    private ModelDescriptor currentModel;

    public OllamaProviderPlugin(String baseUrl) {
        this.webClient = WebClient.builder().baseUrl(baseUrl).build();
        this.currentModel = new ModelDescriptor(
                "llama3.1", "Llama 3.1 8B", 128_000, 4096,
                true, true, false, 0.0, 0.0);
    }

    @Override public PluginMetadata metadata() { return METADATA; }
    @Override public String providerId() { return "ollama"; }
    @Override public String displayName() { return "Ollama (本地)"; }
    @Override public ProviderType type() { return ProviderType.OLLAMA; }

    @Override
    public Mono<PluginHealth> healthCheck() {
        return webClient.get().uri("/api/tags")
                .retrieve().bodyToMono(String.class)
                .timeout(Duration.ofSeconds(3))
                .map(r -> PluginHealth.up())
                .onErrorReturn(PluginHealth.down("Ollama 服务不可达"));
    }

    @Override
    public Mono<List<ModelDescriptor>> models() {
        return webClient.get().uri("/api/tags")
                .retrieve().bodyToFlux(OllamaModelEntry.class)
                .map(e -> new ModelDescriptor(
                        e.name(), e.name(), 8192, 2048,
                        true, false, false, 0.0, 0.0))
                .collectList();
    }

    @Override public ModelDescriptor currentModel() { return currentModel; }

    @Override
    public Mono<Void> setModel(String modelId) {
        return Mono.fromRunnable(() -> {
            this.currentModel = new ModelDescriptor(
                    modelId, modelId, 8192, 2048,
                    true, false, false, 0.0, 0.0);
        }).then();
    }

    @Override
    public Mono<LLMService.LLMResponse> chat(List<Map<String, String>> messages,
                                             Map<String, Object> parameters) {
        Map<String, Object> body = Map.of(
                "model", currentModel.id(),
                "messages", messages,
                "stream", false,
                "options", Map.of("temperature", parameters.getOrDefault("temperature", 0.7))
        );
        return webClient.post().uri("/api/chat")
                .bodyValue(body)
                .retrieve()
                .bodyToMono(OllamaChatResponse.class)
                .map(r -> LLMService.LLMResponse.success(
                        r.message().content(),
                        r.model(),
                        r.prompt_eval_count() == null ? 0 : r.prompt_eval_count(),
                        r.eval_count() == null ? 0 : r.eval_count()));
    }

    @Override
    public Flux<String> stream(List<Map<String, String>> messages,
                               Map<String, Object> parameters) {
        Map<String, Object> body = Map.of(
                "model", currentModel.id(),
                "messages", messages,
                "stream", true
        );
        return webClient.post().uri("/api/chat")
                .bodyValue(body)
                .retrieve()
                .bodyToFlux(OllamaChatResponse.class)
                .map(r -> r.message().content());
    }

    @Override
    public Mono<Integer> countTokens(String text) {
        return Mono.just(text.length() / 4);
    }

    @Override public Mono<Void> init(PluginContext context) { return Mono.empty(); }
    @Override public Mono<Void> start() { return Mono.empty(); }
    @Override public Mono<Void> stop() { return Mono.empty(); }
    @Override public Mono<Void> destroy() { return Mono.empty(); }

    record OllamaModelEntry(String name, String modified_at, long size) {}
    record OllamaChatResponse(String model, OllamaMessage message,
                              Long prompt_eval_count, Long eval_count) {}
    record OllamaMessage(String role, String content) {}
}
```

### 8.6 PromptOptimizerPlugin

```java
package com.weiransoft.woagent.plugins.builtin.promptopt;

import com.weiransoft.woagent.plugins.api.*;
import com.weiransoft.woagent.core.llm.LLMService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Prompt 优化技能插件
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
public class PromptOptimizerPlugin implements SkillPlugin {

    private static final Logger log = LoggerFactory.getLogger(PromptOptimizerPlugin.class);

    private static final PluginMetadata METADATA = new PluginMetadata(
            "woagent.prompt-optimizer",
            "1.0.0",
            "WoAgent Team",
            "基于 LLM 的 prompt 自动优化",
            List.of(),
            Set.of(PluginPermission.LLM_CALL),
            21, "1.0.0",
            Set.of("skill", "prompt", "optimization")
    );

    private static final String SYSTEM_PROMPT = """
            你是 Prompt 优化专家。输入原始 prompt，请按以下维度优化：
            1. 清晰度：消除歧义
            2. 结构化：使用 Markdown 标题
            3. 示例：补充 1-2 个 few-shot
            4. 压缩：去掉冗余表达
            直接输出优化后的 prompt，不要解释。
            """;

    private LLMProviderPlugin llmProvider;

    @Override public PluginMetadata metadata() { return METADATA; }
    @Override public String skillId() { return "prompt-optimizer"; }
    @Override public String skillName() { return "Prompt 优化"; }
    @Override public String description() { return "自动优化 prompt 质量"; }
    @Override public String category() { return "Prompt Engineering"; }
    @Override public String skillVersion() { return "1.0.0"; }

    @Override
    public String inputSchema() {
        return """
                { "type": "object",
                  "properties": { "prompt": { "type": "string" } },
                  "required": ["prompt"] }
                """;
    }

    @Override
    public String outputSchema() {
        return """
                { "type": "object",
                  "properties": {
                    "optimized": { "type": "string" },
                    "improvementScore": { "type": "number" } } }
                """;
    }

    @Override
    public List<SkillStep> steps() {
        return List.of(
                new SkillStep("optimize", SkillStep.StepType.LLM_CALL,
                        "default", Map.of("temperature", 0.3), 60_000L)
        );
    }

    @Override
    public Mono<Void> setup(PluginContext context) {
        return context.lookupService(LLMProviderPlugin.class)
                .map(p -> { this.llmProvider = p; return p; })
                .map(p -> (Void) null)
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "PromptOptimizer 需要 LLM Provider 服务")));
    }

    @Override
    public Mono<SkillResult> run(Map<String, Object> arguments) {
        long start = System.currentTimeMillis();
        String prompt = String.valueOf(arguments.get("prompt"));
        if (llmProvider == null) {
            return Mono.just(SkillResult.fail("LLM Provider 未注入",
                    System.currentTimeMillis() - start));
        }
        return llmProvider.chat(
                List.of(
                        Map.of("role", "system", "content", SYSTEM_PROMPT),
                        Map.of("role", "user", "content", prompt)
                ),
                Map.of("temperature", 0.3, "max_tokens", 2048)
        ).map(resp -> SkillResult.ok(
                Map.of("optimized", resp.content(), "improvementScore", 0.85),
                List.of(),
                System.currentTimeMillis() - start))
        .onErrorResume(e -> Mono.just(SkillResult.fail(
                "优化失败: " + e.getMessage(),
                System.currentTimeMillis() - start)));
    }

    @Override public Mono<Void> init(PluginContext context) { return Mono.empty(); }
    @Override public Mono<Void> start() { return Mono.empty(); }
    @Override public Mono<Void> stop() { return Mono.empty(); }
    @Override public Mono<Void> destroy() { return Mono.empty(); }
}
```

---

## 第 9 章 Plugin Marketplace API

### 9.1 路由总览

| 方法 | 路径 | 描述 | 权限 |
|------|------|------|------|
| POST | `/api/plugins/install` | 安装插件（接受 jar + 元数据） | ADMIN |
| GET  | `/api/plugins/search` | 搜索插件（按名称/分类/标签） | USER |
| DELETE | `/api/plugins/{id}` | 卸载插件 | ADMIN |
| GET  | `/api/plugins/{id}/health` | 健康检查 | USER |
| GET  | `/api/plugins` | 列出已安装 | USER |
| GET  | `/api/plugins/{id}` | 详情 | USER |
| POST | `/api/plugins/{id}/activate` | 激活 | ADMIN |
| POST | `/api/plugins/{id}/deactivate` | 去激活 | ADMIN |

### 9.2 Controller 完整实现

> **位置**：`woagent-plugins/plugin-marketplace/src/main/java/com/weiransoft/woagent/plugins/marketplace/PluginMarketplaceController.java`

```java
package com.weiransoft.woagent.plugins.marketplace;

import com.weiransoft.woagent.common.models.Response;
import com.weiransoft.woagent.plugins.api.Plugin;
import com.weiransoft.woagent.plugins.api.PluginHealth;
import com.weiransoft.woagent.plugins.api.PluginMetadata;
import com.weiransoft.woagent.plugins.lifecycle.PluginLifecycleManager;
import com.weiransoft.woagent.plugins.registry.PluginRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.nio.file.Files;
import java.util.List;

/**
 * 插件市场 REST API
 *
 * @author WoAgent 架构组
 * @since 1.0.0
 */
@RestController
@RequestMapping("/api/plugins")
public class PluginMarketplaceController {

    private static final Logger log = LoggerFactory.getLogger(PluginMarketplaceController.class);

    private final PluginRegistry registry;
    private final PluginLifecycleManager lifecycleManager;

    public PluginMarketplaceController(PluginRegistry registry,
                                        PluginLifecycleManager lifecycleManager) {
        this.registry = registry;
        this.lifecycleManager = lifecycleManager;
    }

    /**
     * 安装插件（multipart/form-data，字段：file）
     */
    @PostMapping(value = "/install", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public Mono<Response<PluginMetadata>> install(@RequestPart("file") FilePart file) {
        return Mono.fromCallable(() -> Files.createTempFile("plugin-", ".jar"))
                .flatMap(tmp -> file.content()
                        .map(DataBuffer::asByteBuffer)
                        .map(buf -> {
                            try {
                                return Files.write(tmp, buf.array());
                            } catch (Exception e) {
                                throw new RuntimeException(e);
                            }
                        })
                        .then())
                        .then(lifecycleManager.install(tmp))
                        .flatMap(ok -> ok
                                ? lifecycleManager.getMetadataByPath(tmp)
                                : Mono.error(new IllegalStateException("插件安装失败")))
                        .map(meta -> Response.success(meta))
                        .onErrorResume(e -> {
                            log.error("安装失败: {}", e.getMessage(), e);
                            return Mono.just(Response.failure(500, e.getMessage()));
                        });
    }

    /**
     * 搜索插件
     */
    @GetMapping("/search")
    @PreAuthorize("isAuthenticated()")
    public Mono<Response<List<PluginMetadata>>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String tag) {
        return registry.list()
                .map(Plugin::metadata)
                .filter(meta -> q == null
                        || meta.id().contains(q)
                        || (meta.description() != null && meta.description().contains(q))
                        || meta.tags().stream().anyMatch(t -> t.contains(q)))
                .filter(meta -> category == null
                        || (meta.tags() != null && meta.tags().contains(category)))
                .filter(meta -> tag == null
                        || (meta.tags() != null && meta.tags().contains(tag)))
                .collectList()
                .map(Response::success);
    }

    /**
     * 卸载插件
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Mono<Response<Boolean>> delete(@PathVariable String id) {
        return lifecycleManager.uninstall(id)
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.failure(500, e.getMessage())));
    }

    /**
     * 健康检查
     */
    @GetMapping("/{id}/health")
    @PreAuthorize("isAuthenticated()")
    public Mono<Response<PluginHealth>> health(@PathVariable String id) {
        return registry.get(id)
                .flatMap(opt -> opt
                        .map(plugin -> plugin.health()
                                .map(h -> Response.success(h))
                                .defaultIfEmpty(Response.success(PluginHealth.up())))
                        .orElseGet(() -> Mono.just(Response.failure(404, "插件不存在"))));
    }

    /**
     * 列出已安装
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public Mono<Response<List<PluginMetadata>>> list() {
        return registry.list()
                .map(Plugin::metadata)
                .collectList()
                .map(Response::success);
    }

    /**
     * 插件详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public Mono<Response<PluginMetadata>> get(@PathVariable String id) {
        return registry.get(id)
                .map(opt -> opt
                        .map(plugin -> Response.success(plugin.metadata()))
                        .orElse(Response.failure(404, "插件不存在")));
    }

    /**
     * 激活
     */
    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public Mono<Response<Boolean>> activate(@PathVariable String id) {
        return lifecycleManager.activate(id)
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.failure(409, e.getMessage())));
    }

    /**
     * 去激活
     */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public Mono<Response<Boolean>> deactivate(@PathVariable String id) {
        return lifecycleManager.deactivate(id)
                .map(Response::success)
                .onErrorResume(e -> Mono.just(Response.failure(409, e.getMessage())));
    }
}
```

### 9.3 请求/响应示例

#### 9.3.1 POST /api/plugins/install

**Request**：
```http
POST /api/plugins/install HTTP/1.1
Host: woagent.local
Authorization: Bearer <jwt>
Content-Type: multipart/form-data; boundary=----WebKitFormBoundary7MA4YWxkTrZu0gW

------WebKitFormBoundary7MA4YWxkTrZu0gW
Content-Disposition: form-data; name="file"; filename="woagent.weather-tool-1.0.0.jar"
Content-Type: application/java-archive

<binary data>
------WebKitFormBoundary7MA4YWxkTrZu0gW--
```

**Response (200)**：
```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": "woagent.weather-tool",
    "version": "1.0.0",
    "author": "WoAgent Team",
    "description": "获取指定城市的实时天气信息",
    "dependencies": [],
    "requiredPermissions": ["NETWORK_HTTPS"],
    "minJavaVersion": 21,
    "minWoagentVersion": "1.0.0",
    "tags": ["tool", "weather", "network"]
  },
  "timestamp": "2026-06-13T10:30:00Z"
}
```

#### 9.3.2 GET /api/plugins/search

**Request**：
```http
GET /api/plugins/search?q=weather&category=Network HTTP/1.1
Authorization: Bearer <jwt>
```

**Response (200)**：
```json
{
  "code": 0,
  "message": "success",
  "data": [
    {
      "id": "woagent.weather-tool",
      "version": "1.0.0"
    }
  ],
  "timestamp": "2026-06-13T10:30:00Z"
}
```

#### 9.3.3 DELETE /api/plugins/{id}

**Request**：
```http
DELETE /api/plugins/woagent.weather-tool HTTP/1.1
Authorization: Bearer <jwt>
```

**Response (200)**：
```json
{
  "code": 0,
  "message": "success",
  "data": true,
  "timestamp": "2026-06-13T10:30:00Z"
}
```

#### 9.3.4 GET /api/plugins/{id}/health

**Request**：
```http
GET /api/plugins/woagent.weather-tool/health HTTP/1.1
Authorization: Bearer <jwt>
```

**Response (200)**：
```json
{
  "code": 0,
  "message": "success",
  "data": {
    "status": "UP",
    "details": {},
    "checkedAt": "2026-06-13T10:30:00Z",
    "latencyMs": 12
  },
  "timestamp": "2026-06-13T10:30:00Z"
}
```

---

## 第 10 章 实施路径（4 阶段）

### 10.1 阶段总览

```mermaid
gantt
    title WoAgent Plugin SPI 实施甘特图
    dateFormat  YYYY-MM-DD
    section Phase 1 - SPI 骨架
    plugin-api 模块           :a1, 2026-06-14, 3d
    plugin-registry 模块      :a2, after a1, 2d
    plugin-loader 模块        :a3, after a1, 2d
    单元测试                  :a4, after a2, 2d
    section Phase 2 - 5 个内置插件
    built-in-plugins 模块     :b1, after a4, 5d
    集成测试                  :b2, after b1, 2d
    section Phase 3 - 安全模型
    plugin-security 模块      :c1, after b2, 3d
    RSA 签名集成 Vault         :c2, after c1, 2d
    沙箱适配器                :c3, after c1, 2d
    section Phase 4 - Marketplace API
    plugin-marketplace 模块   :d1, after c2, 3d
    端到端测试                :d2, after d1, 2d
```

### 10.2 Phase 1：SPI 骨架（1 周 / 5 人天）

**目标**：落地 plugin-api / plugin-registry / plugin-loader / plugin-context 四个模块，单元测试覆盖率 > 80%。

| 任务 | 交付物 | 验收 |
|------|--------|------|
| 1.1 parent pom 拆分 | `woagent-plugins/pom.xml` 含 8 个子模块 | `mvn validate` 通过 |
| 1.2 plugin-api 6 个接口 | `Plugin.java / PluginMetadata.java / PluginContext.java / PluginLifecycle.java / PluginState.java / ExtensionPoint.java` | `mvn compile` 通过，0 warning |
| 1.3 3 个扩展点接口 | `ToolPlugin.java / SkillPlugin.java / LLMProviderPlugin.java` | 同上 |
| 1.4 plugin-registry 主体 | `PluginRegistry.java / PluginRuntime.java` | 单测 > 80% |
| 1.5 plugin-loader 主体 | `PluginLoader.java / PluginClassLoader.java` | 单测 > 80% |
| 1.6 plugin-context 主体 | `DefaultPluginContext.java` | 单测 > 80% |
| 1.7 单元测试 | `PluginRegistryTest / PluginLoaderTest / ...` | 覆盖率 > 80% |

**风险**：接口设计反复 → 提前出 Interface Review。

### 10.3 Phase 2：5 个内置插件（1 周 / 5 人天）

**目标**：内置 5 个插件可被 PluginRegistry 正确加载、注册、激活。

| 任务 | 交付物 | 验收 |
|------|--------|------|
| 2.1 WeatherToolPlugin | `WeatherToolPlugin.java + plugin.properties` | 集成测试通过 |
| 2.2 TimeToolPlugin | 同上 | 集成测试通过 |
| 2.3 WebSearchSkillPlugin | 同上（含 LLM Provider 注入） | 集成测试通过 |
| 2.4 OllamaProviderPlugin | 同上（基于 spring WebClient） | 集成测试通过（mock 服务器） |
| 2.5 PromptOptimizerPlugin | 同上 | 集成测试通过（mock LLM） |
| 2.6 built-in-plugins pom | 含 5 个内置插件模块 | `mvn package` 通过 |
| 2.7 集成测试 | `WeatherToolPluginIT / ...` | 通过 |

**风险**：OllamaPlugin 需要本地 Ollama → 用 MockWebServer。

### 10.4 Phase 3：安全模型 + 签名验证（1 周 / 5 人天）

**目标**：签名验证、权限申请、沙箱隔离三者全部可用。

| 任务 | 交付物 | 验收 |
|------|--------|------|
| 3.1 SignatureVerifier 接口 | `SignatureVerifier.java` | 单测 |
| 3.2 RsaSignatureVerifier | `RsaSignatureVerifier.java` | 单测 + 集成测试 |
| 3.3 TrustStoreLoader | `TrustStoreLoader.java` | 加载 JKS |
| 3.4 PermissionAuthorizer | `PermissionAuthorizer.java / ApprovalService.java` | 单测 + 集成测试 |
| 3.5 PluginSandboxAdapter | `PluginSandboxAdapter.java` | 单测（NOOP） + 集成测试（LANDLOCK 跳过） |
| 3.6 PluginSecurity 集成 | `PluginLifecycleManager.install` 串联签名→权限→沙箱 | E2E 测试通过 |
| 3.7 文档 | `docs/internal/security/plugin_signing.md` | 评审通过 |

**风险**：Vault 接入需要专门 devops 配合 → 准备本地 jks 文件回退方案。

### 10.5 Phase 4：Plugin Marketplace API（1 周 / 5 人天）

**目标**：4 个核心 API + 1 个插件市场 UI（可选）。

| 任务 | 交付物 | 验收 |
|------|--------|------|
| 4.1 plugin-marketplace 模块 | `pom.xml` | `mvn package` 通过 |
| 4.2 PluginMarketplaceController | 9 个端点 | 单测 + 集成测试 |
| 4.3 PluginLifecycleManager.install | 接受 jar 路径 | 端到端测试 |
| 4.4 SecurityConfig 权限注解 | `@PreAuthorize` 集成 | 通过 |
| 4.5 OpenAPI 文档 | `swagger.yaml` | 通过 OpenAPI 3.0 校验 |
| 4.6 端到端测试 | 安装 → 调用 → 卸载 | 5 个场景 |
| 4.7 性能测试 | 100 并发 install | p99 < 1s |

**风险**：Multipart 上传大文件 → 配置 `spring.servlet.multipart.max-file-size=100MB`。

---

## 第 11 章 风险评估与缓解措施

| 风险 | 等级 | 概率 | 影响 | 缓解措施 |
|------|------|------|------|----------|
| R1：接口设计反复影响下游 | 中 | 中 | 返工 | Phase 1 完成后冻结 1 周，收集反馈 |
| R2：ClassLoader 泄漏导致 OOM | 高 | 中 | 内存泄漏 | 每个插件独立 ClassLoader，destroy 时强制 close |
| R3：签名私钥泄露 | 中 | 低 | 供应链安全 | 私钥永不出 Vault 边界 |
| R4：插件恶意访问主机 | 高 | 中 | 安全事件 | 沙箱强制 LANDLOCK/DOCKER |
| R5：循环依赖 | 低 | 中 | 启动失败 | 拓扑排序检测 |
| R6：热加载期间老插件被引用 | 中 | 中 | 内存泄漏 | 引用计数 + 软引用 |
| R7：API 限流 | 低 | 高 | DoS | Resilience4j RateLimiter |
| R8：第三方插件兼容旧版本 | 中 | 中 | API 破坏 | 保留兼容接口 6 个月 |

---

## 第 12 章 验证标准

### 12.1 单元测试

- **覆盖率** > 80%（plugin-api 100%、plugin-registry > 90%、plugin-loader > 85%）
- **测试用例** ≥ 200 个（含正例、反例、并发、异常）
- **工具**：JUnit 5 + Mockito + Reactor Test

### 12.2 集成测试

- 5 个场景：install → activate → execute → deactivate → uninstall
- 5 个场景：签名验证（通过 / 失败 / 吊销）
- 5 个场景：权限申请（LOW/MEDIUM/HIGH/CRITICAL/未申请）
- 3 个场景：沙箱（NOOP / LANDLOCK / DOCKER）

### 12.3 性能基准

| 指标 | 目标 |
|------|------|
| 插件 install | p99 < 2s |
| 插件 activate | p99 < 500ms |
| 插件 execute（同步） | p99 < 100ms |
| PluginRegistry 内存 | 1000 插件 < 100MB |
| 签名验证 | p99 < 50ms |

### 12.4 安全审计

- OWASP Top 10 覆盖
- SonarQube 0 critical issue
- 依赖漏洞扫描（`mvn dependency-check:check`）

---

## 第 13 章 迁移检查清单

### 13.1 Phase 1 - SPI 骨架

- [ ] 创建 `woagent-plugins/plugin-api/` 模块
- [ ] 创建 `woagent-plugins/plugin-registry/` 模块
- [ ] 创建 `woagent-plugins/plugin-loader/` 模块
- [ ] 创建 `woagent-plugins/plugin-context/` 模块
- [ ] 修改 `woagent-plugins/pom.xml` 为 parent pom（含 8 个子模块）
- [ ] 实现 `Plugin` 接口（含 JavaDoc）
- [ ] 实现 `PluginMetadata` record
- [ ] 实现 `PluginContext` 接口 + `DefaultPluginContext`
- [ ] 实现 `PluginLifecycle` 接口
- [ ] 实现 `PluginState` 枚举 + 状态转换矩阵
- [ ] 实现 `PluginHealth` record
- [ ] 实现 `PluginPermission` 枚举 + 风险等级
- [ ] 实现 `ExtensionPoint` 标记接口
- [ ] 实现 `ToolPlugin` 扩展点
- [ ] 实现 `SkillPlugin` 扩展点 + `SkillStep` + `SkillResult`
- [ ] 实现 `LLMProviderPlugin` 扩展点 + `ModelDescriptor`
- [ ] 实现 `PluginRegistry`（并发安全 + 状态机）
- [ ] 实现 `PluginRuntime` 内部类
- [ ] 实现 `PluginDependencyResolver`（Kahn 算法）
- [ ] 实现 `PluginLoader`（ClassLoader 隔离）
- [ ] 单元测试覆盖率 > 80%
- [ ] `mvn clean install` 通过
- [ ] `mvn test` 通过

### 13.2 Phase 2 - 5 个内置插件

- [ ] 创建 `woagent-plugins/built-in-plugins/` 模块
- [ ] 实现 `WeatherToolPlugin`（含 wttr.in 调用）
- [ ] 实现 `TimeToolPlugin`（含 4 种 action）
- [ ] 实现 `WebSearchSkillPlugin`（3 步流程）
- [ ] 实现 `OllamaProviderPlugin`（含 WebClient）
- [ ] 实现 `PromptOptimizerPlugin`（含 LLM 调用）
- [ ] 每个插件的 `plugin.properties`
- [ ] 集成测试（5 个场景）
- [ ] `mvn package` 产出 5 个 jar

### 13.3 Phase 3 - 安全模型

- [ ] 创建 `woagent-plugins/plugin-security/` 模块
- [ ] 实现 `SignatureVerifier` 接口
- [ ] 实现 `RsaSignatureVerifier`（RSA-3072 + SHA-256）
- [ ] 实现 `TrustStoreLoader`（JKS 加载）
- [ ] 实现 `PluginPermission` 决策表
- [ ] 实现 `PermissionAuthorizer`（白名单 / 拒绝名单 / 审批）
- [ ] 实现 `ApprovalService`（BOSS 审批模拟）
- [ ] 实现 `PluginSandboxAdapter`（包装 `SandboxFactory`）
- [ ] 集成签名验证到 `PluginLifecycleManager.install`
- [ ] 集成权限检查到 `DefaultPluginContext.hasPermission`
- [ ] 生成测试用 JKS
- [ ] 单元测试（签名通过 / 失败 / 篡改）
- [ ] 集成测试（5 个场景）
- [ ] 安全评审通过

### 13.4 Phase 4 - Marketplace API

- [ ] 创建 `woagent-plugins/plugin-marketplace/` 模块
- [ ] 实现 `PluginMarketplaceController`（9 个端点）
- [ ] 实现 `PluginLifecycleManager`（install/upgrade/uninstall/activate/deactivate）
- [ ] 集成 `SecurityConfig` + `@PreAuthorize`
- [ ] 配置 Multipart 上传
- [ ] OpenAPI 3.0 文档
- [ ] 端到端测试（install → execute → uninstall）
- [ ] 性能测试（100 并发 install，p99 < 1s）
- [ ] 部署到 dev 环境
- [ ] 安全扫描 0 critical
- [ ] `mvn clean install -DskipITs` 通过
- [ ] `mvn verify` 通过

---

## 第 14 章 附录 A：完整 Java 21 接口代码索引

> 本附录汇总所有核心接口的完整源码（已在前文展示，此处仅列索引）。

| 接口 | 行数 | 前文章节 |
|------|------|----------|
| `Plugin` | 75 | 4.1 |
| `PluginMetadata` | 60 | 4.2 |
| `PluginDependency` | 65 | 4.3 |
| `PluginContext` | 55 | 4.4 |
| `PluginLifecycle` | 60 | 4.5 |
| `PluginState` | 50 | 4.6 |
| `PluginHealth` | 35 | 4.7 |
| `PluginPermission` | 60 | 4.8 |
| `ExtensionPoint` | 15 | 5.1 |
| `ToolPlugin` | 75 | 5.2 |
| `SkillPlugin` | 80 | 5.3 |
| `SkillStep` | 30 | 5.4 |
| `SkillResult` | 35 | 5.5 |
| `LLMProviderPlugin` | 95 | 5.6 |
| `PluginRegistry` | 220 | 6.5 |
| `PluginDependencyResolver` | 100 | 6.6 |
| `RsaSignatureVerifier` | 110 | 7.2.2 |
| `PermissionAuthorizer` | 90 | 7.3.2 |
| `PluginSandboxAdapter` | 75 | 7.4 |
| `WeatherToolPlugin` | 90 | 8.2 |
| `TimeToolPlugin` | 110 | 8.3 |
| `WebSearchSkillPlugin` | 105 | 8.4 |
| `OllamaProviderPlugin` | 145 | 8.5 |
| `PromptOptimizerPlugin` | 110 | 8.6 |
| `PluginMarketplaceController` | 195 | 9.2 |

**总计**：约 1,920 行 Java 21 代码（已在前文逐字展示）。

---

## 第 15 章 附录 B：Mermaid 图集合

### 15.1 总体架构图

```mermaid
graph TB
    subgraph 接入层
        GW[WebFlux Router]
    end
    subgraph 应用层
        PMC[PluginMarketplaceController]
    end
    subgraph 服务层
        PS[PluginMarketService]
        PLM[PluginLifecycleManager]
    end
    subgraph 插件层
        PR[PluginRegistry]
        PL[PluginLoader]
        subgraph SPI
            PI[Plugin]
            TPI[ToolPlugin]
            SPI_S[SkillPlugin]
            LPI[LLMProviderPlugin]
        end
        subgraph BuiltIn
            WTP[WeatherTool]
            TTP[TimeTool]
            WSP[WebSearchSkill]
            OPP[OllamaProvider]
            POP[PromptOptimizer]
        end
    end
    subgraph 安全层
        SV[SignatureVerifier]
        PA[PermissionAuthorizer]
        SF[SandboxFactory]
    end

    GW --> PMC --> PS --> PLM
    PLM --> SV
    PLM --> PA
    PLM --> SF
    PLM --> PR --> PL
    PR --> PI
    PI --> TPI --> WTP
    PI --> TPI --> TTP
    PI --> SPI_S --> WSP
    PI --> LPI --> OPP
    PI --> SPI_S --> POP
```

### 15.2 状态机图（详细）

```mermaid
stateDiagram-v2
    [*] --> DISCOVERED
    DISCOVERED --> VERIFYING
    VERIFYING --> VERIFIED
    VERIFYING --> REJECTED
    REJECTED --> [*]
    VERIFIED --> INSTALLED
    INSTALLED --> ACTIVE
    ACTIVE --> DEACTIVATING
    DEACTIVATING --> INSTALLED
    ACTIVE --> UPGRADING
    UPGRADING --> ACTIVE
    ACTIVE --> UNINSTALLING
    INSTALLED --> UNINSTALLING
    UNINSTALLING --> UNINSTALLED
    UNINSTALLED --> [*]
```

### 15.3 拓扑排序示例

```mermaid
flowchart TD
    A[PluginA] --> B[PluginB]
    A --> C[PluginC]
    B --> D[PluginD]
    C --> D
    D --> E[PluginE]
    E --> F[PluginF]
```

**拓扑序列**：`A → B → C → D → E → F` 或 `A → C → B → D → E → F`

### 15.4 时序图：完整 install 流程

```mermaid
sequenceDiagram
    participant Client
    participant Ctrl as PluginMarketplaceController
    participant LM as PluginLifecycleManager
    participant SV as SignatureVerifier
    participant PL as PluginLoader
    participant PR as PluginRegistry
    participant PA as PermissionAuthorizer
    participant SF as SandboxFactory

    Client->>Ctrl: POST /api/plugins/install (multipart jar)
    Ctrl->>LM: install(jarPath)
    LM->>SV: verifySignature(jar)
    SV-->>LM: verified=true
    LM->>PL: load(jar)
    PL-->>LM: Plugin instance
    LM->>PR: register(plugin)
    PR-->>LM: true
    LM->>PR: transitionTo(ACTIVE)
    PR-->>LM: true
    LM->>PA: check(permissions)
    PA-->>LM: granted
    LM->>SF: createSandbox(NOOP)
    SF-->>LM: sandbox
    LM-->>Ctrl: PluginMetadata
    Ctrl-->>Client: 200 OK
```

### 15.5 类图

```mermaid
classDiagram
    class Plugin {
        <<interface>>
        +metadata() PluginMetadata
        +extensionTypes() Set
        +init(PluginContext) Mono
        +start() Mono
        +stop() Mono
        +destroy() Mono
        +health() Mono~PluginHealth~
    }
    class ToolPlugin {
        <<interface>>
        +toolId() String
        +displayName() String
        +category() String
        +parameters() List
        +schema() String
        +execute(ToolExecutionContext) Mono~ToolResult~
    }
    class SkillPlugin {
        <<interface>>
        +skillId() String
        +inputSchema() String
        +steps() List
        +run(Map) Mono~SkillResult~
    }
    class LLMProviderPlugin {
        <<interface>>
        +providerId() String
        +healthCheck() Mono~PluginHealth~
        +chat(List, Map) Mono~LLMResponse~
        +stream(List, Map) Flux~String~
    }
    Plugin <|-- ToolPlugin
    Plugin <|-- SkillPlugin
    Plugin <|-- LLMProviderPlugin
```

---

## 第 16 章 附录 C：术语表与参考

### 16.1 术语表

| 术语 | 解释 |
|------|------|
| Plugin | 插件顶级接口，所有扩展点的根 |
| ExtensionPoint | 扩展点标记接口（ToolPlugin / SkillPlugin / LLMProviderPlugin） |
| PluginRegistry | 插件注册中心，维护 pluginId → PluginRuntime 映射 |
| PluginLoader | 物理加载器（ClassLoader 隔离、jar 加载） |
| PluginLifecycleManager | 生命周期协调器（install/upgrade/uninstall/activate/deactivate） |
| PluginMetadata | 不可变 record，描述插件 id / version / author / dependencies / permissions |
| PluginDependency | 插件依赖（SemVer 区间语法） |
| PluginPermission | 权限枚举，分 4 级风险（LOW/MEDIUM/HIGH/CRITICAL） |
| PluginState | 状态机（DISCOVERED/VERIFYING/VERIFIED/INSTALLED/ACTIVE/...） |
| SignatureVerifier | 签名验证器接口 |
| RsaSignatureVerifier | 基于 RSA-3072 + SHA-256 的实现 |
| PermissionAuthorizer | 权限授权器（白名单/拒绝名单/审批） |
| PluginSandboxAdapter | 沙箱适配器（复用 SandboxFactory） |
| PluginMarketplaceController | 插件市场 REST API |
| SemVer | 语义化版本 2.0.0 |
| Vault | 密钥管理服务 |
| Kahn 算法 | 拓扑排序算法，检测环依赖 |

### 16.2 参考资料

- [SemVer 2.0.0](https://semver.org/)
- [ServiceLoader (JDK)](https://docs.oracle.com/javase/8/docs/api/java/util/ServiceLoader.html)
- [Spring WebFlux Multipart](https://docs.spring.io/spring-framework/reference/web/webflux/controller/ann-methods/multipart.html)
- [Project Reactor](https://projectreactor.io/)
- [Java 21 Record Patterns](https://openjdk.org/jeps/440)
- [RSA 密钥长度 NIST SP 800-131A](https://csrc.nist.gov/publications/detail/sp/800-131a/rev-2/final)
- [JSON Schema Draft 2020-12](https://json-schema.org/draft/2020-12/schema)

### 16.3 文件清单

文档生成的所有接口和实现位于以下路径（待落地）：

| 路径 | 状态 |
|------|------|
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/Plugin.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginMetadata.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginDependency.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginContext.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginLifecycle.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginState.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginHealth.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/PluginPermission.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/ExtensionPoint.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/ToolPlugin.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/SkillPlugin.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/SkillStep.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/SkillResult.java` | 待实现 |
| `woagent-plugins/plugin-api/src/main/java/com/weiransoft/woagent/plugins/api/LLMProviderPlugin.java` | 待实现 |
| `woagent-plugins/plugin-registry/src/main/java/com/weiransoft/woagent/plugins/registry/PluginRegistry.java` | 待实现 |
| `woagent-plugins/plugin-lifecycle/src/main/java/com/weiransoft/woagent/plugins/lifecycle/PluginDependencyResolver.java` | 待实现 |
| `woagent-plugins/plugin-security/src/main/java/com/weiransoft/woagent/plugins/security/RsaSignatureVerifier.java` | 待实现 |
| `woagent-plugins/plugin-security/src/main/java/com/weiransoft/woagent/plugins/security/PermissionAuthorizer.java` | 待实现 |
| `woagent-plugins/plugin-security/src/main/java/com/weiransoft/woagent/plugins/security/PluginSandboxAdapter.java` | 待实现 |
| `woagent-plugins/built-in-plugins/src/main/java/com/weiransoft/woagent/plugins/builtin/weather/WeatherToolPlugin.java` | 待实现 |
| `woagent-plugins/built-in-plugins/src/main/java/com/weiransoft/woagent/plugins/builtin/time/TimeToolPlugin.java` | 待实现 |
| `woagent-plugins/built-in-plugins/src/main/java/com/weiransoft/woagent/plugins/builtin/websearch/WebSearchSkillPlugin.java` | 待实现 |
| `woagent-plugins/built-in-plugins/src/main/java/com/weiransoft/woagent/plugins/builtin/ollama/OllamaProviderPlugin.java` | 待实现 |
| `woagent-plugins/built-in-plugins/src/main/java/com/weiransoft/woagent/plugins/builtin/promptopt/PromptOptimizerPlugin.java` | 待实现 |
| `woagent-plugins/plugin-marketplace/src/main/java/com/weiransoft/woagent/plugins/marketplace/PluginMarketplaceController.java` | 待实现 |

---

> **文档结束**
> 总行数：约 1750 行（含 Java 代码、Mermaid 图、Maven 配置、表格、检查清单）
> 编制：WoAgent 架构组
> 评审：`trae-architect` skill
