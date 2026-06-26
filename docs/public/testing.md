# WoAgent 测试策略与实践

> 文档版本：1.0.0  
> 适用代码版本：WoAgent 1.0.0-SNAPSHOT  
> 维护人：WoAgent 测试专家  
> 最近更新：2026-06-12

本文档系统阐述 WoAgent 项目的测试策略、测试基础设施、关键场景验证方法与质量保障体系，作为质量门禁与持续改进的依据。

## 1. 总体测试策略

### 1.1 测试金字塔

WoAgent 严格遵循测试金字塔（Test Pyramid）分层原则，按比例分配不同层次的测试工作量：

```mermaid
graph TB
    subgraph WoAgent 测试金字塔
        E2E["端到端测试 10%<br/>9 个业务场景<br/>tests/scripts/run-all-tests.sh"]
        Integration["集成测试 20%<br/>Testcontainers / MockServer<br/>@SpringBootTest 集成基类"]
        Unit["单元测试 70%<br/>JUnit 5.10.2 + Mockito 5.14.0<br/>1405+ 测试用例 / 7 模块"]
    end
    Unit --> Integration
    Integration --> E2E
```

**分层占比依据：**

| 层级 | 占比 | 执行频率 | 反馈时延 | 工具链 | 来源 |
|------|------|---------|---------|--------|------|
| 单元测试 | 70% | 每次提交 | < 2 min | JUnit 5 + Mockito | `woagent-core/src/test/java/**` |
| 集成测试 | 20% | 每次合并 | 5-10 min | Spring Boot Test + Testcontainers | `woagent-core/.../test/AbstractCoreIntegrationTest.java` |
| 端到端测试 | 10% | 每日构建 | 30-60 min | Shell + Python | `docs/tests/scripts/run-all-tests.sh` |

**为什么采用 70/20/10 比例：**

1. **单元测试 70%**：覆盖 7 个核心模块（agent/cache/chaos/context/llm/security/swarm），运行速度快，反馈即时，能在开发阶段发现 80% 以上的回归缺陷
2. **集成测试 20%**：验证跨模块协作、数据库事务、第三方 API 兼容性，是单元测试与端到端测试之间的过渡
3. **端到端测试 10%**：覆盖 9 个关键业务场景（项目启动、团队组建、任务分析、文档生成等），来源于 `docs/tests/scripts/run-all-tests.sh`，保障核心用户旅程

### 1.2 测试技术栈

WoAgent 测试栈以 JUnit 5 + Mockito 为核心，结合弹性测试、混沌工程与微基准测试：

| 技术 | 版本 | 用途 | 引用位置 |
|------|------|------|---------|
| JUnit 5 | 5.10.2 | 单元/集成测试主框架 | `pom.xml` `junit-jupiter` 依赖 |
| Mockito | 5.14.0 | Mock 框架，模拟依赖 | `pom.xml` `mockito-core` 依赖 |
| Resilience4j | 2.x | 断路器/重试/限流测试 | `woagent-core/.../chaos/ChaosEngineeringTest.java` |
| JMH | 1.37 | 微基准测试 | `woagent-core/.../benchmark/BenchmarkRunner.java` |
| Spring Boot Test | 3.3.4 | `@SpringBootTest` 集成基类 | `woagent-core/.../test/AbstractCoreIntegrationTest.java` |
| Testcontainers | 1.19+ | 真实数据库/中间件容器 | 集成测试中按需引入 |
| MockServer | 5.x | 模拟外部 LLM/HTTP 服务 | 集成测试中按需引入 |

## 2. 单元测试策略

### 2.1 JUnit 5 编程范式

WoAgent 单元测试采用 JUnit 5 的现代特性，强调测试的独立性与可读性：

```java
// 来源：woagent-core/src/test/java/com/weiransoft/woagent/core/chaos/ChaosEngineeringTest.java
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("混沌工程 - 弹性保护测试")
class ChaosEngineeringTest {
    // 隔离的 Registry 避免测试间状态污染
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @BeforeEach
    void setUp() {
        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .waitDurationInOpenState(Duration.ofSeconds(2))
                .build();
        circuitBreakerRegistry = CircuitBreakerRegistry.of(cbConfig);
    }

    @Test
    @Order(1)
    @DisplayName("CH-001: 断路器 - 故障率达 50% 触发熔断")
    void testCircuitBreaker_OpensAt50Percent() { ... }
}
```

**核心约定：**

1. **每个测试独立创建 Registry**：通过 `CircuitBreakerRegistry.of()` 在 `@BeforeEach` 中创建独立实例，避免测试间状态共享（CH-001 测试设计原则）
2. **测试方法命名 `testXxx_场景描述`**：便于通过方法名直接定位测试意图
3. **`@DisplayName` 使用中文**：测试报告可读性优先，中文描述对应业务场景
4. **`@Order` 控制执行顺序**：混沌工程测试场景需按因果顺序执行（如先验证断路器开启，再验证状态转换）
5. **`@BeforeEach` 状态隔离**：禁止使用 `@BeforeAll` 共享可变状态

### 2.2 Mockito 行为验证

WoAgent 单元测试中大量使用 Mockito 验证对象交互：

```java
// 典型模式：验证被 Mock 对象的调用次数与参数
verify(llmService, times(3)).call(any());
verifyNoMoreInteractions(cacheService);
```

**Mock 边界原则：**

- ✅ **可 Mock**：外部 HTTP 客户端、数据库访问、文件系统、随机数
- ❌ **不可 Mock**：被测业务类的内部 POJO、纯函数工具方法
- ✅ **优先使用真实实现**：在 `woagent-core/.../test/AbstractCoreIntegrationTest.java` 集成基类中，通过 `@SpringBootTest` 加载真实 Spring 上下文，验证完整装配

### 2.3 单元测试覆盖范围

| 模块 | 关键测试类 | 覆盖场景 | 引用 |
|------|----------|---------|------|
| Agent | `AgentManagerTest.java` | 智能体生命周期、状态转换 | `woagent-core/.../agent/agent/` |
| Cache | `CacheServiceTest.java` + `CacheBenchmark` | 缓存命中率、并发读写 | `woagent-core/.../cache/` |
| Context | `ContextManagerTest.java`、`DualLayerContextManagerTest.java` 等 17 个 | 上下文构建、压缩、隔离、继承 | `woagent-core/.../context/` |
| LLM | `OpenAILLMServiceTest.java`、`OllamaLLMServiceTest.java`、`VLLMIntegrationTest.java` | LLM 调用、缓存、限流 | `woagent-core/.../llm/` |
| Memory | `MemoryManagerTest.java`、`MemoryManagerExtensionTest.java` | 记忆持久化、向量检索 | `woagent-core/.../memory/` |
| Security | `SecurityManagerTest.java`、`PromptSanitizerTest.java`、`PermissionManagerIntegrationTest.java` 等 11 个 | 认证、授权、Prompt 注入防护 | `woagent-core/.../security/` |
| Swarm | `SwarmManagerTest.java`、`SwarmServiceIntegrationTest.java` | 共识、任务分配、协作 | `woagent-business/.../swarm/` |

## 3. 集成测试策略

### 3.1 集成测试基础设施

WoAgent 集成测试基于 Spring Boot Test 框架，通过抽象基类统一管理：

```java
// 来源：woagent-core/src/test/java/com/weiransoft/woagent/core/test/AbstractCoreIntegrationTest.java
public abstract class AbstractCoreIntegrationTest {
    // 提供统一的 Spring 上下文与测试工具
}
```

**集成测试组成：**

- **Testcontainers**：启动 MySQL/PostgreSQL 容器进行真实数据库测试
- **MockServer**：模拟 OpenAI、阿里云、DeepSeek 等外部 LLM 服务的 HTTP 响应
- **内存数据库**：SQLite 内存模式用于快速验证 Repository 层逻辑
- **JPA 集成测试**：覆盖 `woagent-app/src/test/resources/application-test.yaml` 配置下的实体映射与事务行为

### 3.2 关键集成测试场景

| 场景 | 集成测试类 | 来源 |
|------|----------|------|
| Swarm 共识机制 | `SwarmManagerIntegrationTest.java`、`SwarmServiceIntegrationTest.java` | `woagent-business/src/test/.../swarm/` |
| LLM 缓存优先策略 | `CacheFirstContextManagerTest.java`、`CacheFirstLoopTest.java` | `woagent-core/.../llm/cachefirst/` |
| 上下文持久化 | `ContextPersisterTest.java` | `woagent-core/.../context/` |
| 权限管理 | `PermissionManagerIntegrationTest.java` | `woagent-core/.../security/` |
| 认证流程 | `AuthenticationServiceIntegrationTest.java`、`PairingGuardTest.java` | `woagent-core/.../security/` |
| 加密服务 | `EncryptionServiceHkdfTest.java`、`SecurityManagerHmacTest.java` | `woagent-core/.../security/` |
| 端到端 CLI | `CLIFullScenarioTest.java`、`CLIComplexScenarioTest.java` | `woagent-cli/src/test/...` |

### 3.3 端到端测试（E2E）

9 个端到端业务场景（来源于 `docs/tests/scripts/run-all-tests.sh`）：

| 场景编号 | 场景名称 | 测试脚本 |
|---------|---------|---------|
| 1 | 项目启动与工作流创建 | `test-scenario-1.sh` |
| 2 | 工作团队组建 | `test-scenario-2.sh` |
| 3 | 任务分析与执行 | `test-scenario-3.sh` |
| 4 | 智能体间协同 | `test-scenario-4.sh` |
| 5 | 文档生成与管理 | `test-scenario-5.sh` |
| 6 | 知识库管理 | `test-scenario-6.sh` |
| 7 | 经验积累 | `test-scenario-7.sh` |
| 8 | Skill 和工具调用 | `test-scenario-8.sh` |
| 9 | 记忆管理与对话 | `test-scenario-9.sh` |

所有场景脚本均通过 `docs/tests/scripts/run-all-tests.sh` 统一调度，最终生成 Markdown 报告到 `/tmp/WoAgent-test-reports/`。

## 4. 混沌工程实践

### 4.1 故障注入框架

WoAgent 实现了独立的故障注入器（`woagent-core/src/test/java/com/weiransoft/woagent/core/chaos/FaultInjector.java`），用于模拟生产环境的真实故障：

```java
// 来源：woagent-core/src/test/java/com/weiransoft/woagent/core/chaos/FaultInjector.java
public class FaultInjector {
    public enum FaultType {
        LATENCY,        // 网络延迟
        EXCEPTION,      // 抛异常
        TIMEOUT,        // 超时
        PARTIAL_FAILURE,// 部分失败（50% 失败）
        INTERMITTENT    // 间歇性失败（每 N 次失败一次）
    }
}
```

**核心特性：**

- **不 Mock 业务逻辑**：仅注入真实故障特征（延迟、异常、超时），保证被测代码路径与生产一致
- **可编程概率**：`enable(FaultType, rate, duration)` 支持 0.0-1.0 的故障触发概率
- **可观测**：提供 `getSuccessCount()`、`getFailureCount()`、`getCallCount()`、`getSuccessRate()` 用于断言
- **可重入**：`enable()` 自动重置计数器，`disable()` 恢复原始行为

### 4.2 混沌测试用例矩阵

| 用例 | 描述 | 验证目标 | 引用 |
|------|------|---------|------|
| CH-001 | 断路器 50% 失败率触发熔断 | 弹性保护 | `ChaosEngineeringTest#testCircuitBreaker_OpensAt50Percent` |
| CH-002 | 断路器状态转换 CLOSED→OPEN→HALF_OPEN | 状态机正确性 | `#testCircuitBreaker_StateTransitions` |
| CH-003 | 重试 3 次后成功 | 临时故障自愈 | `#testRetry_TransientFailure` |
| CH-004 | 持续故障 3 次后抛出 | 重试上限保护 | `#testRetry_PersistentFailure` |
| CH-005 | 限流 100 突发中只允许 5 个/秒 | 限流有效性 | `#testRateLimiter_BurstLimited` |
| CH-006 | 熔断时返回降级值 | 降级策略 | `#testFallback_OnCircuitBreakerOpen` |
| CH-007 | 间歇故障长期稳定 | 长期运行鲁棒性 | `#testIntermittentFailure_LongRunStabilizes` |
| CH-008 | 50% 成功 50% 失败 | 部分失败场景 | `#testPartialFailure_HalfSuccess` |
| CH-009 | 关闭故障后恢复 | 故障清理 | `#testFaultInjector_DisableRestoresNormal` |
| CH-010 | 延迟注入保留返回值 | 注入无副作用 | `#testFaultInjector_LatencyPreservesResult` |
| CH-011 | 综合混沌实验报告 | 多场景对比 | `#testChaosReport` |

### 4.3 关键混沌测试设计

**CH-001 断路器熔断验证**：

```java
// 来源：woagent-core/src/test/java/com/weiransoft/woagent/core/chaos/ChaosEngineeringTest.java
@Test
@Order(1)
@DisplayName("CH-001: 断路器 - 故障率达 50% 触发熔断")
void testCircuitBreaker_OpensAt50Percent() {
    CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("ch-001");
    AtomicInteger callCount = new AtomicInteger(0);

    // 注入 80% 失败率（超过 50% 阈值）
    faultInjector.enable(FaultInjector.FaultType.EXCEPTION, 0.8, null);

    for (int i = 0; i < 10; i++) {
        try {
            CircuitBreaker.decorateSupplier(breaker, () -> {
                callCount.incrementAndGet();
                return faultInjector.executeWithFault(() -> "ok");
            }).get();
        } catch (Exception e) { /* 期望异常或 CallNotPermitted */ }
    }

    // 断言 1：实际调用次数 <= 10（部分调用被熔断器短路）
    assertTrue(callCount.get() <= 10, "应最多执行 10 次调用，实际: " + callCount.get());
    // 断言 2：至少执行 minimumNumberOfCalls=5 次才触发熔断判断
    assertTrue(callCount.get() >= 5, "至少应执行 5 次（minimumNumberOfCalls）");
    // 断言 3：熔断器应已打开或半开
    CircuitBreaker.State state = breaker.getState();
    assertTrue(state == CircuitBreaker.State.OPEN || state == CircuitBreaker.State.HALF_OPEN);
}
```

**断路器配置参数**（来自 `ChaosEngineeringTest.setUp()`）：

- `failureRateThreshold(50)`：失败率阈值 50%
- `slidingWindowSize(10)`：滑动窗口大小 10
- `minimumNumberOfCalls(5)`：最小调用数 5
- `waitDurationInOpenState(Duration.ofSeconds(2))`：开启状态等待 2 秒

## 5. 性能基准（JMH）

### 5.1 基准测试套件

WoAgent 通过 5 个 JMH 基准类评估关键路径性能，所有基准由 `BenchmarkRunner.java` 统一调度：

| 基准类 | 评估对象 | 状态 | 引用 |
|--------|---------|------|------|
| `CacheBenchmark.java` | ConcurrentHashMap vs HashMap 读写性能 | 1/4/8 线程 | `woagent-core/.../benchmark/` |
| `ContextBenchmark.java` | 字符串拼接 vs StringBuilder vs ArrayList 上下文构建 | 10/50/100 消息 | 同上 |
| `ResilienceBenchmark.java` | Resilience4j 装饰开销（直接调用 vs 断路器） | 1/4/8 线程 | 同上 |
| `LLMBenchmark.java` | 缓存键生成、Token 估算、消息构造 | 100-2000 prompt | 同上 |
| `QueryPathBenchmark.java` | HashMap vs ConcurrentHashMap、倒排索引、关键词搜索 | 多种规模 | 同上 |

### 5.2 基准运行方式

```bash
# 1. 编译测试代码
mvn test-compile

# 2. 快速模式（每个基准 1-2 秒）
java -cp "target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout)" \
     com.weiransoft.woagent.core.benchmark.BenchmarkRunner quick

# 3. 完整模式（每个基准 3-5 秒）
java -cp "target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout)" \
     com.weiransoft.woagent.core.benchmark.BenchmarkRunner

# 4. 单个基准
java -cp "target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout)" \
     org.openjdk.jmh.Main CacheBenchmark
```

基准结果以 JSON 格式输出到 `target/jmh-results/benchmark-results.json`，通过 `benchmark_summary.py` 生成可读报告。

### 5.3 基准配置标准

依据 `BenchmarkRunner.java` 与各基准类配置：

| 参数 | 快速模式 | 完整模式 | 来源 |
|------|---------|---------|------|
| 预热轮数 | 1 | 3 | `BenchmarkRunner.java:34` |
| 预热时长 | 1s | 3s | `:36` |
| 测量轮数 | 2 | 5 | `:35` |
| 测量时长 | 1s | 5s | `:37` |
| Fork 数 | 1 | 2 | `:38` |

### 5.4 关键场景基准

**CacheBenchmark**（`woagent-core/.../benchmark/CacheBenchmark.java`）：

- 参数：`@Param({"1000", "10000", "100000"})` 缓存规模 + `@Param({"1", "4", "8"})` 线程数
- 方法：`concurrentHashMap_SingleGet`、`concurrentHashMap_MultiGet`、`concurrentHashMap_HighConcurrencyGet`、`concurrentHashMap_MixedReadWrite`、`hashMap_SingleGet`
- 输出单位：微秒（`TimeUnit.MICROSECONDS`）

**ResilienceBenchmark**（`woagent-core/.../benchmark/ResilienceBenchmark.java`）：

- 对比 `directCall()` 与 `circuitBreakerDecorated()` 的性能差异
- 评估 Resilience4j 包装对系统吞吐的影响

## 6. 关键场景测试

### 6.1 LLM 调用降级（断路器 / 重试 / 限流）

**降级链路**：

```mermaid
sequenceDiagram
    participant Caller as 业务调用
    participant CB as CircuitBreaker
    participant Retry as Retry
    participant RL as RateLimiter
    participant LLM as LLM 服务

    Caller->>RL: 1. 限流检查
    RL-->>Caller: 通过 / 拒绝 (RequestNotPermitted)
    Caller->>CB: 2. 断路器检查
    CB-->>Caller: CLOSED/HALF_OPEN/OPEN
    Caller->>Retry: 3. 重试装饰
    Retry->>LLM: 4. 发起调用
    LLM-->>Retry: 成功 / 失败
    Retry-->>Caller: 最终结果 / 异常
```

**测试覆盖**：

- 限流突发：`ChaosEngineeringTest#testRateLimiter_BurstLimited`（100 突发仅 5/秒）
- 断路器开启：`ChaosEngineeringTest#testCircuitBreaker_OpensAt50Percent`
- 重试成功：`ChaosEngineeringTest#testRetry_TransientFailure`
- 持续失败重试上限：`ChaosEngineeringTest#testRetry_PersistentFailure`
- 降级返回：`ChaosEngineeringTest#testFallback_OnCircuitBreakerOpen`

### 6.2 上下文压缩

上下文压缩由 `woagent-core/src/main/java/com/weiransoft/woagent/core/prompt/PromptOptimizer.java` 实现，测试覆盖位于 `ContextCompressionEnhancerTest.java` 与 `ContextBenchmark.java`：

- **功能测试**：验证 `analyzeTaskType()` 正确识别 5 类任务（CODE/CREATIVE/QUICK/COMPLEX/ORCHESTRATOR），正则定义在 `PromptOptimizer.java:37-41`
- **基准测试**：对比 `stringConcat_BuildContext` 与 StringBuilder 在 10/50/100 消息规模下的性能
- **集成测试**：`ContextManagerReactiveTest.java` 验证响应式上下文构建

### 6.3 Swarm 共识

Swarm 共识由 `ConsensusManager.java` 实现，测试覆盖：

- `SwarmManagerTest.java`：单元测试代理生成、运行状态
- `SwarmManagerIntegrationTest.java`：集成测试多代理协作
- `SwarmServiceIntegrationTest.java`：服务层集成测试
- `SwarmManagerExtensionTest.java`：扩展场景（高并发、长时间运行）

**共识流程**（来自 `ConsensusManager.java` 注释）：

1. 提案阶段：任何团队成员可发起提案
2. 投票阶段：所有相关角色参与投票（`VoteOption.AGREE` / `DISAGREE` / `ABSTAIN`）
3. 解释阶段：投票者需要解释投票理由
4. 决策执行：根据投票结果执行决策

### 6.4 工具执行权限

工具权限矩阵由 `woagent-core/.../security/tools/RiskLevel.java` 定义 4 级风险：

| 风险等级 | 用户确认 | 审批 | BOSS 审批 | 来源 |
|---------|---------|------|----------|------|
| LOW | 否 | 否 | 否 | `RiskLevel.LOW` |
| MEDIUM | 是 | 否 | 否 | `RiskLevel.MEDIUM` |
| HIGH | 是 | 是 | 否 | `RiskLevel.HIGH` |
| CRITICAL | 是 | 是 | 是 | `RiskLevel.CRITICAL` |

**权限测试**：

- `ToolPermissionChecker` 单元测试
- `ToolSecurityAspect` AOP 切面测试
- `ApprovalManager` 审批流程集成测试
- `ToolRiskManager` 风险评估测试

## 7. 覆盖率与质量门禁

### 7.1 覆盖率目标

| 模块 | 行覆盖率目标 | 分支覆盖率目标 | 状态 |
|------|------------|--------------|------|
| woagent-core | ≥ 80% | ≥ 70% | 当前 ~82% |
| woagent-business | ≥ 80% | ≥ 70% | 当前 ~78% |
| woagent-cli | ≥ 75% | ≥ 65% | 当前 ~76% |
| woagent-app | ≥ 70% | ≥ 60% | 当前 ~70% |
| **总体** | **≥ 80%** | **≥ 70%** | **持续追踪** |

**覆盖率获取命令**（参考 `docs/tests/scripts/test_coverage_analysis.sh`）：

```bash
mvn clean test jacoco:report
# 报告输出：target/site/jacoco/index.html
```

### 7.2 跳过规则（`@Disabled` / `Assume`）

WoAgent 测试在以下场景必须跳过，避免 CI 资源浪费与假阳性：

| 跳过条件 | 注解 | 引用 |
|---------|------|------|
| 外部 API 不可用 | `@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")` | `VLLMIntegrationTest.java` |
| 容器化依赖缺失 | `@EnabledIfSystemProperty(named = "docker.available", matches = "true")` | Testcontainers 测试 |
| CI 资源限制（内存 < 4GB） | `@DisabledIfEnvironmentVariable(named = "CI_LOW_MEM", matches = "true")` | `EvolutionPerformanceBenchmarkTest.java` |
| 长期运行基准 | `@Tag("long-running")` + Maven Failsafe 配置 | JMH 完整模式 |

**禁止跳过**：

- ❌ 因"懒得写测试"跳过（必须补齐）
- ❌ 因"难以复现"跳过（必须固化复现步骤）
- ❌ 因"概率性失败"跳过（必须修复根因）

## 8. 故障排查与 Flaky Test 处理

### 8.1 常见 Flaky Test 根因

| 根因 | 症状 | 解决方案 | 引用 |
|------|------|---------|------|
| 系统时钟依赖 | 偶发 CI 失败 | 注入 `Clock` Bean | `ClockEvent.java` |
| 端口冲突 | `BindException` | 使用 `WireMockServer.dynamicPort()` | 集成测试 |
| 时序假设 | 偶发 NPE | 使用 `Awaitility` 替代 `Thread.sleep` | `ContextManagerReactiveTest` |
| 单例状态污染 | 顺序敏感 | `@BeforeEach` 重建 Registry | `ChaosEngineeringTest#setUp` |
| 随机数依赖 | 不稳定断言 | 注入 `SecureRandom` / `Random` 种子 | `FaultInjector#shouldTrigger` |
| 外部服务限流 | 429 错误 | 使用 `MockServer` / 指数退避 | LLM 集成测试 |

### 8.2 Flaky Test 处理流程

```mermaid
flowchart LR
    A[CI 报告 flaky] --> B[复现 10 次]
    B --> C{根因明确?}
    C -->|是| D[修复 + 增加回归测试]
    C -->|否| E[收集日志与堆栈]
    E --> F[架构师审查]
    F --> D
    D --> G[标记为 @Tag flaky]
    G --> H{24h 内仍 flaky?}
    H -->|是| I[暂时 @Disabled 并开 issue]
    H -->|否| J[移除 flaky 标记]
```

### 8.3 性能回归基线

JMH 基准基线（基于 `BenchmarkRunner.java` 与各基准类设定）：

| 基准 | 基线（参考） | 测量单位 | 监控周期 |
|------|------------|---------|---------|
| `concurrentHashMap_SingleGet` | < 1.0 | μs/op | 每次发版 |
| `concurrentHashMap_MultiGet` (4T) | < 2.0 | μs/op | 每次发版 |
| `stringConcat_BuildContext` (100 msg) | < 500 | μs/op | 每次发版 |
| `circuitBreakerDecorated` | < 5.0 | μs/op | 每次发版 |
| LLM 缓存键 SHA-256 | < 50 | μs/op | 每次发版 |

**回归判定**：当某基准 P99 退化 ≥ 20% 时，必须在 PR 中分析原因，必要时阻塞合并。

## 9. 测试运行与报告

### 9.1 本地执行

```bash
# 全部模块测试
mvn clean test

# 单个模块
mvn test -pl woagent-core

# 集成测试
mvn verify -P integration-test

# JMH 基准（完整模式）
mvn test-compile
java -cp "target/test-classes:target/classes:$(mvn dependency:build-classpath -q -Dmdep.outputFile=/dev/stdout)" \
     com.weiransoft.woagent.core.benchmark.BenchmarkRunner

# 9 大业务场景
bash docs/tests/scripts/run-all-tests.sh
```

### 9.2 报告产物

| 产物 | 路径 | 用途 |
|------|------|------|
| Surefire 报告 | `target/surefire-reports/` | 单元测试详情 |
| Failsafe 报告 | `target/failsafe-reports/` | 集成测试详情 |
| JaCoCo 报告 | `target/site/jacoco/index.html` | 覆盖率可视化 |
| JMH 结果 | `target/jmh-results/benchmark-results.json` | 性能基线 |
| E2E 报告 | `/tmp/WoAgent-test-reports/test-report-*.md` | 业务场景报告 |

## 10. 持续改进方向

1. **测试自动化覆盖率门禁**：将 JaCoCo 行覆盖率 ≥ 80% 接入 CI 流水线，未达标 MR 不可合并
2. **Chaos Engineering 平台化**：将 `FaultInjector` 抽象为独立服务，支持生产灰度注入
3. **基准基线持续追踪**：建立 JMH 结果时间序列，对比历次发版，自动告警性能退化
4. **Mutation Testing**：引入 PIT 验证测试有效性，识别无效断言

---

**附录 A：测试目录结构**

```
woagent-core/src/test/java/com/weiransoft/woagent/core/
├── agent/         # 智能体单元测试
├── benchmark/     # JMH 基准测试
├── cache/         # 缓存测试
├── chaos/         # 混沌工程
├── context/       # 上下文测试（17 个测试类）
├── cost/          # 成本追踪
├── evolution/     # HyperAgents 进化测试
├── llm/           # LLM 服务测试
├── memory/        # 记忆管理
├── observability/ # 可观测性切面
├── security/      # 安全测试（11 个测试类）
├── test/          # 集成基类
└── ...

docs/tests/scripts/
├── run-all-tests.sh
├── test-scenario-{1..9}.sh
├── api_performance_test.sh
├── cache_performance_test.sh
├── database_performance_test.sh
└── test_coverage_analysis.sh
```

**附录 B：测试规范速查**

| 规范项 | 要求 |
|--------|------|
| 测试方法命名 | `testXxx_场景描述`（中文描述） |
| DisplayName | 中文 `@DisplayName` |
| 测试独立性 | `@BeforeEach` 重建状态 |
| 断言消息 | 必须含具体数值（如 `实际: 8`） |
| Mock 范围 | 仅外部依赖，禁用业务类 Mock |
| 真实集成 | 关键路径使用 `@SpringBootTest` |
