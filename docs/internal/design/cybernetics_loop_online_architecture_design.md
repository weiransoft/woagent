# WoAgent Cybernetics 闭环上线架构设计文档

> 文档版本: 1.0.0
> 作者: WoAgent 架构组 / Solo Coder / 测试专家
> 日期: 2026-06-12
> 项目路径: `/Users/wangwei/claw/WoAgent`
> 关联 PRD: `docs/internal/prd/woagent_prd.md` / `docs/internal/architect/AGENT_LOOP_EVOLUTION_PLAN.md`
> 状态: 已评审，可进入开发

---

## 目录

- [第 0 章 文档目的与范围](#第-0-章-文档目的与范围)
- [第 1 章 现状与挑战](#第-1-章-现状与挑战)
- [第 2 章 Karpathy 四大原则在 WoAgent 的落地设计](#第-2-章-karpathy-四大原则在-woagent-的落地设计)
- [第 3 章 Self-Improvement 闭环总体架构](#第-3-章-self-improvement-闭环总体架构)
- [第 4 章 核心组件深度集成](#第-4-章-核心组件深度集成)
- [第 5 章 SmartAgent 主循环改造](#第-5-章-smartagent-主循环改造)
- [第 6 章 经验池与 Prompt 进化](#第-6-章-经验池与-prompt-进化)
- [第 7 章 配置与开关](#第-7-章-配置与开关)
- [第 8 章 监控与告警](#第-8-章-监控与告警)
- [第 9 章 风险评估与安全围栏](#第-9-章-风险评估与安全围栏)
- [第 10 章 测试场景与验证标准](#第-10-章-测试场景与验证标准)
- [第 11 章 接口定义（Java 18+）](#第-11-章-接口定义java-18)
- [第 12 章 数据库表与索引设计](#第-12-章-数据库表与索引设计)
- [第 13 章 演进路线图](#第-13-章-演进路线图)
- [附录 A Mermaid 图汇总](#附录-a-mermaid-图汇总)
- [附录 B 参考资料](#附录-b-参考资料)

---

## 第 0 章 文档目的与范围

### 0.1 目的

WoAgent 已经实现了 Cybernetics（工程控制论）的四大基础组件：

- `KarpathyValidator`：基于 Karpathy 四大原则的违规检测
- `FeedbackControlService`：感知-决策-执行-反馈的迭代控制环
- `CheckpointService`：基于 `CheckpointManager` / `HandoffManager` 的检查点与交接
- `EvaluatorService`：五维（功能/质量/安全/性能/Karpathy 合规）质量评估

但这些组件尚未串联到 `SmartAgent` 的主循环中。本次设计的核心目标是：

1. **串联**：将 4 个组件以 Hook 链 + 编排器的方式接入 `SmartAgent.execute()` 主循环。
2. **闭环**：让 SmartAgent 在「观察 → 决策 → 执行 → 验证 → 学习 → 调优」中持续自我改进。
3. **可治理**：通过模式开关（observe/active/autonomous）、安全围栏、配置版本化和可观测性，确保上线后不会失控。

### 0.2 范围

- **包含**：架构总览、组件契约、主循环改造方案、经验池与 Prompt 进化、配置与监控、安全围栏、测试场景。
- **不包含**：底层 LLM 模型训练、向量化模型微调、向量数据库选型（沿用既有设计，参见 `vector_search_integration_design.md`）。

### 0.3 阅读对象

- 架构师：审查 §3、§4、§9。
- Solo Coder：实现 §5、§6、§11、§12。
- 测试专家：实现 §10 全部测试用例与 §6.3 安全围栏验证。
- 运维：参考 §7、§8。

---

## 第 1 章 现状与挑战

### 1.1 现状盘点（基于代码实地阅读）

| 组件 | 文件 | 当前能力 | 与主循环的耦合度 |
| --- | --- | --- | --- |
| `KarpathyValidator` | `woagent-business/.../cybernetics/KarpathyValidator.java` | 4 大原则的违规检测 | 0（未被 SmartAgent 调用） |
| `GuardService` | `woagent-business/.../cybernetics/GuardService.java` | 三阶段守护（预验证、异常检测、审查） | 0（仅被 `CyberneticsOrchestrator` 间接调用） |
| `FeedbackControlService` | `woagent-business/.../cybernetics/FeedbackControlService.java` | 案例驱动反馈环（`Mono.expand`） | 0 |
| `CheckpointService` | `woagent-business/.../cybernetics/CheckpointService.java` | 检查点、心跳、案例库 | 0 |
| `EvaluatorService` | `woagent-business/.../cybernetics/EvaluatorService.java` | 五维评估 + Karpathy | 0 |
| `CyberneticsOrchestrator` | `woagent-business/.../cybernetics/CyberneticsOrchestrator.java` | 三环编排（fast/standard） | 0（公开 `executeWithCybernetics` API 但无调用方） |
| `SmartAgent` | `woagent-business/.../agent/SmartAgent.java` | 动态规划/工具/技能/团队执行 | — |

### 1.2 主要挑战

1. **缺乏主循环触发逻辑**：`SmartAgent.execute()` 内部直接走 `handleWithDynamicPlanning` / `handleWithLLM` / `handleLegacy`，没有任何 cybernetics Hook。
2. **责任划分不清**：4 个组件的边界（验证 vs 评估 vs 反馈）虽然在类注释里说明，但没有共享的上下文对象。
3. **结果未沉淀**：`FeedbackLoopResult` 评分、违规、案例目前只写在内存中，重启即丢失。
4. **Prompt 不会进化**：成功/失败案例没有回流到 `PromptCache` / `SoulEngine`。
5. **可观测性不足**：缺闭环计数、Prompt 更新次数、回滚次数等关键 SLO 指标。
6. **无安全围栏**：autonomous 模式可能被 prompt 注入或调优过激利用。

### 1.3 设计目标

| 维度 | 目标 | 度量 |
| --- | --- | --- |
| **可观察性** | 任务全链路可追踪 | 每次任务产生 ≥ 7 个 Span，闭环指标 5 个 |
| **可调节性** | 热更新参数生效 < 1 个 tick | 配置版本号 + WatchService |
| **可验证性** | 关键决策都有 Karpathy 验证 | Hook 覆盖率达到 100% |
| **可理解性** | 决策日志可读、可重放 | 决策记录 100% 落库 |
| **Self-Improvement** | 100 任务后成功率提升 ≥ 20% | e2e 验证 |
| **安全** | 调优过激自动回滚 | GuardService 监控 + 自动回滚 |

---

## 第 2 章 Karpathy 四大原则在 WoAgent 的落地设计

### 2.1 可观察性（Observability）

#### 2.1.1 全链路 Span 体系

| Span 名 | 父 Span | 属性 | 输出 |
| --- | --- | --- | --- |
| `agent.execute` | — | `agent_id`, `task_id`, `input_hash` | `AgentResponse` |
| `hook.pre_task` | `agent.execute` | `hook_name`, `complexity` | `HookOutcome` |
| `hook.pre_decision` | `agent.execute` | `hook_name` | `HookOutcome` |
| `hook.post_decision` | `agent.execute` | `hook_name`, `decision_type` | `HookOutcome` |
| `hook.pre_action` | `agent.execute` | `action`, `risk_level` | `HookOutcome` |
| `hook.post_action` | `agent.execute` | `action`, `success` | `HookOutcome` |
| `hook.failure` | `agent.execute` | `error_type` | `HookOutcome` |
| `hook.completion` | `agent.execute` | `final_score`, `verdict` | `HookOutcome` |
| `cybernetics.feedback_loop` | `hook.post_action` | `iteration`, `score` | `FeedbackLoopResult` |
| `cybernetics.evaluation` | `cybernetics.feedback_loop` | `dimension_scores` | `EvaluationReport` |

#### 2.1.2 实现策略

- **复用现有 `@Observe` 注解**（`com.weiransoft.woagent.core.observability.annotation.Observe`），由 `HookChain` 在执行前自动织入。
- **新增 `CyberneticsSpanExporter`**：将 Span 序列化为 JSON 写入 `cybernetics_span` 表，同时推送到 Micrometer。
- **实时仪表板**（参见 §8.3）：暴露 Prometheus 端点 `/actuator/prometheus`。

### 2.2 可调节性（Tunability）

#### 2.2.1 三层热更新

1. **L1 - CyberneticsConfig**：通过 Spring Boot `@ConfigurationProperties` + `@RefreshScope` 实现。
2. **L2 - Prompt 配置**：由 `PromptEvolver` 维护版本化 Prompt 集合，支持回滚到任意版本。
3. **L3 - 经验池权重**：动态可调（如「最近 100 案例权重 0.8 vs 全量权重 0.2」）。

#### 2.2.2 配置版本管理

- 配置表 `cybernetics_config_version`（version_id PK, config_json TEXT, created_at, created_by, status ENUM('active','deprecated','rolled_back')）。
- 每次热更新写入新版本，旧版本置 `deprecated`。
- 回滚时只需将 `status='rolled_back'` 标记并恢复上一版本。

### 2.3 可验证性（Verifiability）

| 验证粒度 | 验证器 | 触发点 |
| --- | --- | --- |
| 单次决策 | `KarpathyValidator` | `PostDecisionHook` |
| 单步执行 | `GuardService.preValidate` | `PreActionHook` |
| 整体任务 | `EvaluatorService` | `CompletionHook` |
| 跨任务一致性 | `ExperienceRepository` | `CompletionHook` 写入后 |

**红绿循环（Red-Green-Refactor）**：

- 新增 Hook → 写单测 → 看到红 → 实现 → 看到绿 → 重构。
- Hook 单元测试覆盖率目标 ≥ 90%。

### 2.4 可理解性（Understandability）

1. **Prompt 变更可追溯**：`prompt_evolution_log` 表记录每次 Prompt 变更（before/after diff、原因、效果）。
2. **决策日志可解释**：`decision_log` 表记录 `HookContext` 关键字段 + 命中规则。
3. **失败原因可分析**：`failure_experience` 表结构化失败根因（timeout / validation / security / unknown）。

---

## 第 3 章 Self-Improvement 闭环总体架构

### 3.1 闭环主流程

```mermaid
flowchart LR
    subgraph Observe[观察层 Observe]
        O1[PerformanceMonitor]
        O2[GuardService.detectAnomalies]
        O3[ExperienceRepository.query]
    end

    subgraph Decide[决策层 Decide]
        D1[CyberneticsOrchestrator]
        D2[RuleEngine]
        D3[LLM-Evaluator]
    end

    subgraph Act[执行层 Act]
        A1[ToolExecutor]
        A2[PromptEvolver]
        A3[StrategyPool]
    end

    subgraph Validate[验证层 Validate]
        V1[KarpathyValidator]
        V2[GuardService.preValidate]
        V3[EvaluatorService]
    end

    subgraph Learn[学习层 Learn]
        L1[ExperienceRepository.append]
        L2[FewShotExtractor]
        L3[PatternMiner]
    end

    subgraph Tune[调优层 Tune]
        T1[PromptEvolver.commit]
        T2[ParameterAdjuster]
        T3[CheckpointService.rollback-if-needed]
    end

    O1 & O2 & O3 --> D1
    D1 --> D2 & D3
    D1 --> A1 & A2 & A3
    A1 & A2 & A3 --> V1 & V2 & V3
    V1 & V2 & V3 --> L1 & L2 & L3
    L1 & L2 & L3 --> T1 & T2 & T3
    T1 & T2 & T3 -.反馈.-> O1
```

### 3.2 7 阶段时序图

```mermaid
sequenceDiagram
    participant Caller
    participant SmartAgent
    participant HookChain
    participant Orchestrator
    participant Validator
    participant Evaluator
    participant Experience
    participant PromptEvolver

    Caller->>SmartAgent: execute(task, config)
    SmartAgent->>HookChain: beforeTask(ctx)
    HookChain->>Orchestrator: assessComplexity()
    Orchestrator-->>HookChain: complexity=7, strategy=conservative
    HookChain-->>SmartAgent: continue

    SmartAgent->>SmartAgent: handleWithDynamicPlanning()
    SmartAgent->>HookChain: preDecision(ctx)
    HookChain->>Validator: validate(input)
    Validator-->>HookChain: violations=[]
    HookChain-->>SmartAgent: continue

    SmartAgent->>SmartAgent: dynamicPlanner.plan()
    SmartAgent->>HookChain: postDecision(plan)
    HookChain->>Validator: validate(plan)
    HookChain-->>SmartAgent: continue

    loop 每个执行步骤
        SmartAgent->>HookChain: preAction(step)
        HookChain->>Guard: preValidate(step)
        Guard-->>HookChain: passed=true
        SmartAgent->>SmartAgent: executeStep()
        SmartAgent->>HookChain: postAction(result)
        HookChain->>Evaluator: evaluate(result)
        Evaluator-->>HookChain: score=82, verdict=APPROVED
    end

    SmartAgent->>HookChain: completion(result)
    HookChain->>Experience: append(Experience)
    HookChain->>PromptEvolver: maybeEvolve()
    PromptEvolver-->>HookChain: newPromptVersion=v17
    HookChain-->>SmartAgent: continue

    SmartAgent-->>Caller: AgentResponse
```

### 3.3 闭环状态机

```mermaid
stateDiagram-v2
    [*] --> Observing
    Observing --> Deciding: events ready
    Deciding --> Acting: decision=continue
    Deciding --> Aborting: decision=abort
    Acting --> Validating: action done
    Validating --> Learning: verdict=APPROVED|REJECTED
    Validating --> Acting: verdict=NEEDS_IMPROVEMENT & budget left
    Learning --> Tuning: experience stored
    Tuning --> Observing: prompt/param updated
    Tuning --> RollingBack: safety-rail triggered
    RollingBack --> Observing: rollback done
    Aborting --> [*]
```

---

## 第 4 章 核心组件深度集成

### 4.1 KarpathyValidator 集成

#### 4.1.1 注入点

`KarpathyValidator` 以 `ValidatorHook`（`Hook` 实现）形式注入到 `HookChain` 中的以下位置：

- `PreDecisionHook`：验证用户输入
- `PostDecisionHook`：验证 LLM 决策
- `PreActionHook`：验证即将执行的动作
- `PostActionHook`：验证执行结果
- `CompletionHook`：验证最终响应

#### 4.1.2 验证粒度

| 粒度 | 实现 | 性能开销 |
| --- | --- | --- |
| **单次决策** | `ValidatorHook.execute()` | O(N) N=文本长度 |
| **整个任务** | `EvaluatorService.evaluate()` | 五维评估 ~100ms |
| **跨任务一致性** | `ExperienceRepository.similar()` | 索引扫描 ~10ms |

#### 4.1.3 验证类型

- **正确性**：Karpathy 原则检测（占位符、投机性代码、未验证假设、缺少目标）。
- **性能**：响应延迟、Token 消耗、迭代次数。
- **安全性**：脱敏（手机号/身份证/银行卡）、SQL 注入、命令注入。

### 4.2 FeedbackControlService 集成

#### 4.2.1 真实 PID 控制器（新增 `PidController.java`）

虽然现有 `FeedbackControlService` 是「基于案例的策略选择」而非传统 PID，但闭环对参数（temperature / top_p / max_tokens / timeout）的调整仍可建模为 PID：

```java
public class PidController {
    // 比例-积分-微分控制器：监控指标 → 调整参数
    public double compute(double setpoint, double measured) {
        double error = setpoint - measured;
        integral += error * dt;
        double derivative = (error - lastError) / dt;
        return Kp * error + Ki * integral + Kd * derivative;
    }
}
```

监控指标与控制信号：

| 监控指标 | 设定点 | 控制信号 |
| --- | --- | --- |
| 任务成功率 | 95% | 调高 `temperature` 探索 / 调低 `temperature` 稳定 |
| 平均延迟 | 5s | 调低 `max_tokens` / 切到 `flash` 模型 |
| Token 成本 | $0.001/task | 调小 `max_tokens` / 切到 `flash` |

#### 4.2.2 与反馈环协同

`PostActionHook` 调用 `PidController.adjust()` → 将调整结果写入 `HookContext.parameterAdjustments` → `CompletionHook` 将其落地到 `cybernetics_parameter_log` 表。

### 4.3 CheckpointService 集成

#### 4.3.1 关键状态快照

在以下 Hook 中调用 `CheckpointService.saveCheckpoint()`：

- `PreTaskHook` → 任务起点
- `PreActionHook` → 每个关键步骤前
- `PostActionHook` → 每个关键步骤后
- `CompletionHook` → 任务结束（含最终评分）

#### 4.3.2 回滚机制

```mermaid
flowchart TD
    Roll[Rollback Trigger] --> Check{safety-rail hit?}
    Check -- yes --> Restore[CheckpointService.restoreCheckpoint]
    Check -- no --> Log[log only]
    Restore --> Verify[EvaluatorService.evaluate]
    Verify -->|score < baseline| Escalate[Escalate to human]
    Verify -->|score >= baseline| Continue[Resume with old checkpoint]
```

回滚触发条件（自动）：

1. 调优后连续 3 次任务评分 < 基线 80%。
2. Prompt 漂移检测（`PromptEvolver.detectDrift()`）告警。
3. 闭环失败率 > 30%（5 分钟窗口）。

### 4.4 EvaluatorService 集成

#### 4.4.1 多维度评分

五维评分权重（沿用 `EvaluatorService`）：

| 维度 | 权重 | 评分项 |
| --- | --- | --- |
| 功能性 | 0.30 | 输入输出、边界条件、占位符 |
| 质量 | 0.25 | 注释率、行数、命名、重复 |
| 安全性 | 0.25 | 硬编码密钥、注入风险、敏感信息 |
| 性能 | 0.10 | 循环嵌套、阻塞、对象创建、资源释放 |
| Karpathy | 0.10 | 四原则合规 |

#### 4.4.2 评估报告

`CompletionHook` 调用 `EvaluatorService.evaluate()` 后将 `EvaluationReport` 写入 `experience` 表的 `dimension_scores_json` 字段，供 `PromptEvolver` 分析。

---

## 第 5 章 SmartAgent 主循环改造

### 5.1 当前 SmartAgent 主循环逻辑

`SmartAgent.execute(AgentTask, Map)` 流程：

```
execute()
├── 1. 启动思考会话 (thinkingState.startSession)
├── 2. handleWithDynamicPlanning / handleWithLLM / handleLegacy
│   ├── 2.1 dynamicPlanner.plan()
│   ├── 2.2 componentCoordinator.executePlan() / executePlanSteps()
│   │   └── for each step: executeLLMStep/executeTaskStep/executeSwarmStep/...
│   └── 2.3 synthesizeResults()
├── 3. autonomousTeamCommunication()
├── 4. completeSession()
└── 5. 构造 AgentResponse 并返回
```

### 5.2 标识的插入点

| Hook | 当前位置 | 说明 |
| --- | --- | --- |
| **Pre-Task** | `execute()` 步骤 1 之前 | 加载历史经验、调参、选择策略 |
| **Pre-Decision** | `handleWithDynamicPlanning` 步骤 2.1 之前 | 验证用户输入与上下文 |
| **Post-Decision** | `dynamicPlanner.plan()` 之后、`executePlan` 之前 | 验证生成的执行计划 |
| **Pre-Action** | `executePlanSteps` for-loop 每次迭代前 | 验证单个步骤 |
| **Post-Action** | `executePlanSteps` 步骤执行后、`updateProgress` 之前 | 验证步骤结果 |
| **Failure** | 所有 catch 块（handleWithDynamicPlanning / executePlanSteps / handleWithLLM） | 触发学习 |
| **Completion** | `execute()` 步骤 4 之后、构造 AgentResponse 之前 | 评估 + 写经验 + 调优 |

### 5.3 改造方案

#### 5.3.1 私有字段

在 `SmartAgent` 内部增加：

```java
private final HookChain hookChain;          // 责任链
private final CyberneticsLoopConfig loopConfig;  // 闭环配置
```

通过 `Builder` 注入，提供默认实现（不启用 cybernetics 时使用 `NoOpHookChain`）。

#### 5.3.2 execute 方法改造

```java
@Override
public Mono<AgentResponse> execute(AgentTask task, Map<String, Object> config) {
    return Mono.fromCallable(() -> {
        long start = System.nanoTime();
        HookContext ctx = HookContext.start(agentId, task, config);
        try {
            // 1. Pre-Task Hook
            hookChain.executePhase(HookPhase.PRE_TASK, ctx);
            // 2. 启动思考会话
            if (thinkingState != null) {
                currentThinkingSession = thinkingState.startSession(agentId, input);
            }
            // 3. 原有处理逻辑
            String response;
            try {
                // 3.1 Pre-Decision
                hookChain.executePhase(HookPhase.PRE_DECISION, ctx);
                if (dynamicPlanningEnabled && dynamicPlanner != null && llmServiceManager != null) {
                    response = handleWithDynamicPlanningWithHooks(input, config, ctx);
                } else if (llmServiceManager != null) {
                    response = handleWithLLM(input, config);
                } else {
                    response = handleLegacy(input);
                }
            } catch (Exception e) {
                // Failure Hook
                ctx.setError(e);
                hookChain.executePhase(HookPhase.FAILURE, ctx);
                throw e;
            }
            // 4. 团队沟通（保持原样）
            if (currentSwarmId != null && swarmService != null) {
                autonomousTeamCommunication(input, response);
            }
            // 5. 完成思考会话
            if (thinkingState != null && currentThinkingSession != null) {
                thinkingState.completeSession(currentThinkingSession.getSessionId(), true);
            }
            // 6. Completion Hook
            ctx.setOutput(response);
            hookChain.executePhase(HookPhase.COMPLETION, ctx);
            // 7. 构造响应
            AgentResponse resp = buildResponse(task, response, start);
            return resp;
        } finally {
            ctx.markCompleted();
        }
    });
}
```

#### 5.3.3 handleWithDynamicPlanningWithHooks

```java
private String handleWithDynamicPlanningWithHooks(String input, Map<String, Object> config, HookContext ctx) {
    // 1. 记录思考状态：分析中、规划中
    if (thinkingState != null) {
        thinkingState.recordEvent(currentThinkingSession.getSessionId(),
            ThinkingState.State.ANALYZING, "分析用户请求");
        thinkingState.recordEvent(currentThinkingSession.getSessionId(),
            ThinkingState.State.PLANNING, "生成执行计划");
    }
    // 2. 构建规划上下文
    DynamicPlanner.PlanContext planContext = buildPlanContext(config);
    // 3. 生成计划
    DynamicPlanner.ExecutionPlan plan = dynamicPlanner.plan(input, planContext).block();
    if (plan == null || plan.getSteps() == null || plan.getSteps().isEmpty()) {
        return handleWithLLM(input, config);
    }
    // 4. Post-Decision Hook
    ctx.setDecision(plan);
    hookChain.executePhase(HookPhase.POST_DECISION, ctx);

    if ("GENERAL".equals(plan.getTaskType())) {
        for (DynamicPlanner.ExecutionStep step : plan.getSteps()) {
            if ("LLM".equals(step.getComponent())) {
                return executeLLMStep(step);
            }
        }
        return handleWithLLM(input, config);
    }

    // 5. 原有组件协调 + 步骤执行（带 Pre/Post-Action Hook）
    if (componentCoordinator != null) {
        return executePlanWithCoordinator(plan, config);
    }
    return executePlanStepsWithHooks(plan, ctx);
}
```

#### 5.3.4 executePlanStepsWithHooks

```java
private String executePlanStepsWithHooks(DynamicPlanner.ExecutionPlan plan, HookContext ctx) {
    StringBuilder contextBuilder = new StringBuilder();
    List<String> stepResults = new ArrayList<>();
    boolean hasFailure = false;
    int stepIndex = 0;
    for (DynamicPlanner.ExecutionStep step : plan.getSteps()) {
        stepIndex++;
        if (hasFailure) {
            stepResults.add("[已跳过 - 前序步骤失败]");
            continue;
        }
        // Pre-Action Hook
        ctx.setCurrentStep(step);
        HookOutcome preOutcome = hookChain.executePhase(HookPhase.PRE_ACTION, ctx);
        if (preOutcome.isAbort()) {
            return "任务被 Hook 中断: " + preOutcome.getAbortReason();
        }
        // 真正执行步骤
        try {
            String stepResult = null;
            if ("LLM".equals(step.getComponent())) {
                stepResult = executeLLMStepWithContext(step, contextBuilder.toString());
            } else if ("TaskListManager".equals(step.getComponent())) {
                stepResult = executeTaskStep(step);
            } else if ("SwarmService".equals(step.getComponent())) {
                stepResult = executeSwarmStep(step);
            } else if ("SkillExecutor".equals(step.getComponent())) {
                stepResult = executeSkillStep(step);
            } else if (step.getTool() != null) {
                stepResult = executeToolStep(step);
            }
            // Post-Action Hook
            ctx.setStepResult(stepResult);
            HookOutcome postOutcome = hookChain.executePhase(HookPhase.POST_ACTION, ctx);
            if (stepResult != null && (stepResult.contains("失败") || stepResult.contains("错误") || stepResult.contains("不可用"))) {
                hasFailure = true;
            }
            if (stepResult != null) {
                stepResults.add(stepResult);
                contextBuilder.append("【步骤").append(step.getOrder()).append(" - ")
                    .append(step.getAction()).append("的结果】\n")
                    .append(stepResult).append("\n\n");
            }
        } catch (Exception e) {
            log.warn("执行步骤失败: {}", e.getMessage());
            ctx.setError(e);
            hookChain.executePhase(HookPhase.FAILURE, ctx);
            hasFailure = true;
            stepResults.add("步骤执行失败: " + e.getMessage());
        }
    }
    if (!stepResults.isEmpty() && llmServiceManager != null) {
        return synthesizeResults(plan, stepResults, contextBuilder.toString());
    }
    return joinResults(stepResults);
}
```

### 5.4 Hook 链实现

#### 5.4.1 Hook 接口

```java
public interface Hook {
    HookPhase phase();                // 触发的阶段
    String name();                    // Hook 名称
    HookOutcome execute(HookContext context) throws Exception;
    int order();                      // 同一阶段内的执行顺序
    boolean isEnabled();              // 是否启用
}
```

#### 5.4.2 HookChain 责任链

- **异步执行**：使用 `Mono.fromCallable().subscribeOn(Schedulers.boundedElastic())` 避免阻塞主循环。
- **失败隔离**：单个 Hook 抛异常被 `onErrorContinue` 吞掉，记录日志但不影响后续 Hook。
- **可观测**：每次执行记录 `Span`，含 `hook_name`、`duration_ms`、`outcome`。

#### 5.4.3 7 个内置 Hook

| Hook | Phase | 职责 |
| --- | --- | --- |
| `ComplexityAssessmentHook` | PRE_TASK | 评估复杂度 + 加载相似经验 + 调参 |
| `InputValidationHook` | PRE_DECISION | 验证用户输入 |
| `PlanValidationHook` | POST_DECISION | 验证执行计划 |
| `PreActionGuardHook` | PRE_ACTION | `GuardService.preValidate` |
| `PostActionEvaluationHook` | POST_ACTION | 增量评估（轻量） |
| `FailureLearningHook` | FAILURE | 失败经验归类 |
| `CompletionEvaluationHook` | COMPLETION | 完整评估 + 写经验 + Prompt 进化 |

---

## 第 6 章 经验池与 Prompt 进化

### 6.1 经验池设计

#### 6.1.1 数据模型

`experience` 表（关键字段）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `experience_id` | UUID PK | 经验唯一标识 |
| `agent_id` | VARCHAR | Agent 标识 |
| `task_type` | VARCHAR | 任务类型（任务分类） |
| `task_hash` | VARCHAR | 任务内容 SHA-256（脱敏后） |
| `complexity` | INT | 复杂度（1-10） |
| `strategy_used` | VARCHAR | 策略名称 |
| `success` | BOOLEAN | 是否成功 |
| `final_score` | DOUBLE | 最终评分 |
| `verdict` | VARCHAR | 判定（APPROVED/NEEDS_IMPROVEMENT/REJECTED） |
| `dimension_scores_json` | TEXT | 各维度评分 JSON |
| `feedback_summary` | TEXT | 反馈摘要 |
| `prompt_version` | VARCHAR | 当时使用的 Prompt 版本 |
| `created_at` | TIMESTAMP | 创建时间 |
| `tags` | VARCHAR[] | 标签（如「karpathy_violation」「timeout」） |

索引：

- `idx_experience_task_type_complexity` on `(task_type, complexity)`
- `idx_experience_agent_created` on `(agent_id, created_at DESC)`
- `idx_experience_score` on `(final_score DESC)`
- `idx_experience_tags` GIN on `(tags)` （如果用 PostgreSQL）

#### 6.1.2 检索算法

```java
public List<Experience> findSimilarExperiences(String taskType, int complexity, int limit) {
    // 1. 精确检索：相同 taskType + 复杂度差 ≤ 2
    List<Experience> candidates = repository.findByTaskTypeAndComplexityBetween(
        taskType, Math.max(1, complexity - 2), Math.min(10, complexity + 2));
    // 2. 排序：score desc + created_at desc
    candidates.sort(Comparator.comparingDouble(Experience::getFinalScore).reversed()
        .thenComparing(Experience::getCreatedAt, Comparator.reverseOrder()));
    return candidates.stream().limit(limit).toList();
}
```

### 6.2 Prompt 进化

#### 6.2.1 进化算法

`PromptEvolver.evolve(List<Experience> experiences)`：

1. **成功案例片段提取**（`FewShotExtractor`）：
   - 从 APPROVED 案例中提取 user-input/output 片段。
   - 选取 top-3 评分最高的案例写入 `system_prompt_exemplars` 字段。
2. **失败案例避坑注入**：
   - 从 REJECTED 案例中提取 violation 模式。
   - 在 system_prompt 末尾追加避坑清单（防 prompt 注入长度膨胀）。
3. **A/B 测试**：
   - 50% 流量使用新 Prompt，50% 使用旧 Prompt。
   - 5 任务后对比平均分；新 Prompt 显著优于旧 Prompt（p < 0.05，样本 ≥ 10）则全量切换。

#### 6.2.2 漂移检测

`PromptEvolver.detectDrift(PromptVersion newVersion, PromptVersion baseline)`：

- 字符级 Jaccard 相似度 < 0.7 → 漂移告警。
- 编辑距离 > 阈值 → 漂移告警。
- 漂移告警时自动回滚到 `baseline`，并在 `prompt_evolution_log` 记录原因。

### 6.3 参数自调优

| 调优对象 | 算法 | 安全围栏 |
| --- | --- | --- |
| `temperature` (0.0-1.0) | PID（成功率 0.95 → temperature ± 0.05） | clamp 到 [0.0, 1.0] |
| `max_tokens` (256-8192) | PID（延迟 5s → max_tokens ± 256） | clamp 到 [256, 8192] |
| `top_p` (0.0-1.0) | 同 temperature | clamp 到 [0.5, 1.0] |
| `max_iterations` (1-10) | 强化学习（任务成功率奖励） | clamp 到 [1, 10] |
| 模型选择 (flash/pro) | 规则（成本/延迟阈值） | 人工审批（autonomous 模式） |

---

## 第 7 章 配置与开关

### 7.1 application.yml

```yaml
woagent:
  cybernetics:
    # 主开关
    enabled: true
    # 模式: observe(只观察不调优) | active(在白名单内调优) | autonomous(全自动,需人工审批)
    mode: observe
    # 安全等级
    safety-tier: standard   # strict | standard | relaxed
    # 验证器列表
    validators:
      - karpathy-validator
      - guard-validator
      - evaluator-validator
    # 反馈控制
    feedback-loop:
      enabled: true
      default-max-iterations: 3
      default-quality-threshold: 80.0
      consecutive-no-improvement-threshold: 2
    # 检查点
    checkpoint:
      enabled: true
      max-history: 100
      adaptive-heartbeat: true
    # 经验池
    experience-pool:
      enabled: true
      max-size: 10000
      retention-days: 90
      similarity-threshold: 0.7
    # Prompt 进化
    prompt-evolution:
      enabled: false           # 默认关闭（autonomous 模式才打开）
      ab-test-traffic-ratio: 0.5
      drift-threshold: 0.7
      max-exemplars: 3
    # 参数自调优
    parameter-tuning:
      enabled: false
      max-temperature-delta: 0.1
      max-tokens-delta: 512
      require-human-approval: true
    # Hook 链
    hooks:
      pre-task: true
      pre-decision: true
      post-decision: true
      pre-action: true
      post-action: true
      failure: true
      completion: true
```

### 7.2 CyberneticsLoopConfig

Spring `@ConfigurationProperties(prefix = "woagent.cybernetics")`：

| 字段 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `enabled` | boolean | `false` | 全局开关 |
| `mode` | enum | `observe` | observe/active/autonomous |
| `safetyTier` | enum | `standard` | strict/standard/relaxed |
| `validators` | list | `[karpathy, guard, evaluator]` | 验证器白名单 |
| `feedbackLoop` | object | 见 7.1 | 反馈环配置 |
| `checkpoint` | object | 见 7.1 | 检查点配置 |
| `experiencePool` | object | 见 7.1 | 经验池配置 |
| `promptEvolution` | object | 见 7.1 | Prompt 进化配置 |
| `parameterTuning` | object | 见 7.1 | 参数调优配置 |
| `hooks` | object | 见 7.1 | 各 Hook 启用开关 |

### 7.3 模式语义

| 模式 | 行为 |
| --- | --- |
| `observe` | 运行 Hook 链，记录所有 Span/经验，但**不**调用 `PromptEvolver.commit` / `ParameterAdjuster.apply`。 |
| `active` | 在白名单内的调优自动生效（白名单在 `parameter-tuning.allow-list`）。 |
| `autonomous` | 全自动调优，但自动回滚机制始终启用，参数调优需 `require-human-approval=true` 时仅在沙箱环境中。 |

---

## 第 8 章 监控与告警

### 8.1 指标清单

| 指标 | 类型 | 单位 | 标签 |
| --- | --- | --- | --- |
| `woagent_cybernetics_cycles_total` | Counter | 次 | `agent_id`, `mode` |
| `woagent_cybernetics_prompt_updates_total` | Counter | 次 | `agent_id`, `trigger` |
| `woagent_cybernetics_rollback_total` | Counter | 次 | `agent_id`, `reason` |
| `woagent_cybernetics_success_rate` | Gauge | 0-1 | `agent_id`, `task_type` |
| `woagent_cybernetics_avg_improvement` | Gauge | 分 | `agent_id`, `task_type` |
| `woagent_cybernetics_cycle_duration_ms` | Histogram | ms | `agent_id`, `phase` |
| `woagent_cybernetics_hook_duration_ms` | Histogram | ms | `agent_id`, `hook_name`, `phase` |
| `woagent_cybernetics_experience_pool_size` | Gauge | 条 | `agent_id` |
| `woagent_cybernetics_drift_alerts_total` | Counter | 次 | `agent_id` |
| `woagent_cybernetics_tuning_rejections_total` | Counter | 次 | `agent_id`, `reason` |

### 8.2 告警规则

```yaml
groups:
  - name: woagent_cybernetics
    rules:
      - alert: CyberneticsCycleFailureRateHigh
        expr: |
          (sum(rate(woagent_cybernetics_cycles_total{status="failed"}[5m]))
           / sum(rate(woagent_cybernetics_cycles_total[5m]))) > 0.3
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: Cybernetics 闭环失败率过高（> 30%）
      - alert: CyberneticsTuningOutOfRange
        expr: |
          increase(woagent_cybernetics_tuning_rejections_total{reason="out_of_range"}[5m]) > 0
        for: 1m
        labels:
          severity: warning
        annotations:
          summary: Cybernetics 参数调优超出安全围栏
      - alert: CyberneticsExperiencePoolBloat
        expr: woagent_cybernetics_experience_pool_size > 10000
        for: 10m
        labels:
          severity: warning
        annotations:
          summary: 经验池膨胀（> 10000 条）
      - alert: CyberneticsPromptDrift
        expr: increase(woagent_cybernetics_drift_alerts_total[1h]) > 0
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: Prompt 漂移检测告警
```

### 8.3 Grafana 仪表板

JSON 仪表板见 `woagent-app/monitoring/grafana-cybernetics.json`，关键面板：

1. **闭环总览**：cycles_total、success_rate、avg_improvement。
2. **Hook 性能**：各 Hook 的 p50/p95/p99 延迟。
3. **调优趋势**：Prompt 更新次数、回滚次数、参数调优拒绝次数。
4. **经验池**：经验条数、平均评分、Top-5 任务类型。
5. **漂移检测**：漂移告警时间线。

---

## 第 9 章 风险评估与安全围栏

### 9.1 风险矩阵

| 风险 | 概率 | 影响 | 缓解措施 |
| --- | --- | --- | --- |
| Prompt 漂移 | 中 | 中 | 漂移检测 + 自动回滚 + Prompt 长度上限 |
| 调优过激 | 中 | 高 | 参数 clamp + PID 限速 + 自动回滚 |
| 学习偏差 | 低 | 中 | Few-Shot 多样性检查 + A/B 测试显著性检验 |
| 成本失控 | 中 | 中 | Token 配额 + 调优频次限制 + 告警 |
| 自动调优被利用 | 低 | 高 | autonomous 模式需人工审批 + 沙箱环境 + 审计日志 |
| 闭环死锁 | 低 | 高 | 强制 max-iterations + 超时 + 心跳 |

### 9.2 安全围栏实现

#### 9.2.1 Prompt 漂移检测

`PromptDriftDetector`：

- 计算 `jaccard_similarity(new, baseline)`
- 相似度 < `drift-threshold`（默认 0.7）→ 告警 + 回滚

#### 9.2.2 参数越界检测

`ParameterSafetyGuard`：

- 每次调优前 `clamp` 到安全范围
- 超出范围时拒绝调优并记 `tuning_rejections_total{reason="out_of_range"}`

#### 9.2.3 人工审批

`autonomous` 模式下：

- 高风险调优（temperature 变化 > 0.1 / max_tokens 变化 > 1024）生成审批单。
- 等待 24 小时或人工确认。
- 审批未通过时回滚。

#### 9.2.4 经验池治理

- 大小超过 `max-size`（默认 10000）时按 `final_score ASC` 删除低分经验。
- 保留窗口 `retention-days`（默认 90 天）后清理。

### 9.3 审计日志

所有调优操作记录到 `cybernetics_audit_log` 表：

| 字段 | 说明 |
| --- | --- |
| `audit_id` | 审计唯一标识 |
| `agent_id` | Agent |
| `action_type` | prompt_update / param_adjust / rollback |
| `before` | 变更前快照（JSON） |
| `after` | 变更后快照（JSON） |
| `reason` | 原因 |
| `operator` | 操作者（system / human user id） |
| `approved_by` | 审批者（autonomous 模式） |
| `created_at` | 时间 |

---

## 第 10 章 测试场景与验证标准

### 10.1 测试金字塔

```
       E2E（1 套：100 任务闭环成功率提升 ≥ 20%）
     ━━━━━━━━━━━━━━━━━━━━━━━
   集成测试（3 套：observe / active / autonomous）
   ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
 单元测试（≥ 18 类：Hook×7、HookChain、ExperienceRepository、PromptEvolver、PidController、SafetyGuard 等）
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
```

### 10.2 单元测试用例

| # | 测试类 | 测试方法 | 验证点 |
| --- | --- | --- | --- |
| 1 | `KarpathyValidatorHookUnitTest` | `testPreTaskValidatesInput` | Pre-Task Hook 验证 |
| 2 | `HookChainUnitTest` | `testExecutePhaseInOrder` | 同阶段按 order 排序 |
| 3 | `HookChainUnitTest` | `testFailureIsolation` | 单个 Hook 失败不影响其他 |
| 4 | `ExperienceRepositoryUnitTest` | `testFindSimilar` | 相似度检索 |
| 5 | `ExperienceRepositoryUnitTest` | `testBoundedSize` | 大小限制 |
| 6 | `PromptEvolverUnitTest` | `testExtractExemplarsFromSuccess` | 成功案例提取 |
| 7 | `PromptEvolverUnitTest` | `testAppendAvoidanceToFailures` | 失败避坑注入 |
| 8 | `PromptEvolverUnitTest` | `testABTestSignificance` | A/B 显著性 |
| 9 | `PromptEvolverUnitTest` | `testDriftDetectionAndRollback` | 漂移检测+回滚 |
| 10 | `PidControllerUnitTest` | `testProportionalResponse` | P 控制 |
| 11 | `PidControllerUnitTest` | `testIntegralWindupProtection` | 积分饱和保护 |
| 12 | `PidControllerUnitTest` | `testClampToRange` | 输出 clamp |
| 13 | `ParameterSafetyGuardUnitTest` | `testRejectOutOfRange` | 越界拒绝 |
| 14 | `ParameterSafetyGuardUnitTest` | `testClampDelta` | 增量限制 |
| 15 | `SmartAgentHookIntegrationTest` | `testPreTaskHookInvoked` | Pre-Task 触发 |
| 16 | `SmartAgentHookIntegrationTest` | `testFailureHookOnException` | 失败 Hook 触发 |
| 17 | `SmartAgentHookIntegrationTest` | `testCompletionHookWritesExperience` | Completion 写经验 |
| 18 | `SmartAgentHookIntegrationTest` | `testCyberneticsDisabledNoOp` | 关闭时不影响 |

### 10.3 集成测试场景

#### 10.3.1 正常闭环（active 模式）

- **GIVEN**：agent_id="test-agent", task_type="code_generation", 100 个相似任务。
- **WHEN**：依次执行 100 任务，每次都通过 Hook 链。
- **THEN**：
  - 任务 1-10：评分均值 65 ± 5。
  - 任务 50-60：评分均值 78 ± 5（提升 20%）。
  - 任务 90-100：评分均值 82 ± 5。
  - 经验池条数 ≥ 95（失败案例也保留）。
  - Prompt 至少更新 1 次。

#### 10.3.2 异常闭环（active 模式）

- **GIVEN**：agent_id="test-agent", task_type="flaky_task"（人为注入 30% 失败率）。
- **WHEN**：依次执行 50 任务。
- **THEN**：
  - 失败案例归类到 "timeout" / "validation" 标签。
  - Prompt 注入避坑片段（如「不要在 LLM 调用前 sleep」）。
  - 后续任务的失败率从 30% 降到 ≤ 20%。

#### 10.3.3 调优过激自动回滚

- **GIVEN**：autonomous 模式，temperature 初始 0.7。
- **WHEN**：连续 3 次调优试图把 temperature 改成 1.5（越界）。
- **THEN**：
  - `ParameterSafetyGuard` 拒绝并 clamp 到 1.0。
  - `tuning_rejections_total{reason="out_of_range"}` ≥ 3。
  - Prompt 漂移检测未触发（仅参数被拒绝）。

#### 10.3.4 安全围栏

| 围栏 | 触发条件 | 期望行为 |
| --- | --- | --- |
| Prompt 漂移 | jaccard < 0.7 | 自动回滚 + drift_alerts++ |
| 参数越界 | temperature > 1.0 | 拒绝 + tuning_rejections++ |
| 闭环死锁 | iterations > max | 强制退出 + cycles_total{status="timeout"}++ |
| 经验池膨胀 | size > 10000 | 清理低分经验 + log 通知 |
| 失败率过高 | failure_rate > 30% | 告警 + 暂停 autonomous 模式 |

### 10.4 性能测试

| 指标 | 目标 |
| --- | --- |
| 1000 任务闭环耗时（active 模式） | < 100s（每任务 100ms） |
| 经验池查询延迟 | < 10ms（p95） |
| Hook 单次执行开销 | < 5ms（p95） |
| 调优开销（Prompt 更新） | < 200ms（p95） |
| 调优开销（参数调整） | < 10ms（p95） |

### 10.5 端到端验证

`tests/scripts/cybernetics_e2e_test.sh`：

```bash
#!/bin/bash
# Cybernetics E2E 测试
set -e

# 1. 启动服务
./scripts/woagent-start.sh

# 2. 创建 agent
curl -X POST http://localhost:8080/api/agents -d @tests/fixtures/agent.json

# 3. 执行 100 任务
for i in $(seq 1 100); do
  curl -X POST http://localhost:8080/api/agents/{id}/execute \
    -d @tests/fixtures/task_$((i % 5)).json
done

# 4. 拉取指标
SUCCESS_RATE_INITIAL=$(curl http://localhost:8080/api/metrics/cybernetics?window=10&offset=0)
SUCCESS_RATE_FINAL=$(curl http://localhost:8080/api/metrics/cybernetics?window=10&offset=90)

# 5. 断言提升 >= 20%
IMPROVEMENT=$(echo "$SUCCESS_RATE_FINAL - $SUCCESS_RATE_INITIAL" | bc)
if (( $(echo "$IMPROVEMENT < 20" | bc -l) )); then
  echo "FAIL: improvement = $IMPROVEMENT% < 20%"
  exit 1
fi
echo "PASS: improvement = $IMPROVEMENT%"
```

### 10.6 验证标准

| 标准 | 目标 | 测量方式 |
| --- | --- | --- |
| 单元测试覆盖率 | ≥ 90% | JaCoCo 报告 |
| 集成测试覆盖 | 3 场景全通过 | Maven Surefire |
| E2E 提升 | ≥ 20% | 上述脚本 |
| 安全围栏 | 4/4 触发 | 单元测试 |
| 性能 | p95 满足目标 | JMH |
| 可解释 | 所有 Hook 执行有日志 | 日志审计 |

---

## 第 11 章 接口定义（Java 18+）

### 11.1 Hook 接口

```java
package com.weiransoft.woagent.business.cybernetics.loop;

/**
 * Cybernetics 闭环 Hook 接口
 *
 * 整个 SmartAgent 主循环由 7 个标准 Hook 串联，组成可观察的闭环。
 * 每个 Hook 在自己的 phase 触发时执行，对 HookContext 进行读写。
 */
public interface Hook {

    /**
     * 触发的阶段
     */
    HookPhase phase();

    /**
     * Hook 名称（用于日志和指标标签）
     */
    String name();

    /**
     * 执行顺序（同一 phase 内，order 升序）
     */
    int order();

    /**
     * 是否启用（可结合配置做热更新）
     */
    boolean isEnabled();

    /**
     * 执行 Hook
     *
     * @param context 共享上下文
     * @return 执行结果
     * @throws Exception 抛出异常时由 HookChain 隔离
     */
    HookOutcome execute(HookContext context) throws Exception;
}
```

### 11.2 HookPhase 枚举

```java
public enum HookPhase {
    PRE_TASK,        // 任务开始前
    PRE_DECISION,    // 决策前
    POST_DECISION,   // 决策后
    PRE_ACTION,      // 动作前
    POST_ACTION,     // 动作后
    FAILURE,         // 失败
    COMPLETION       // 完成
}
```

### 11.3 HookContext

```java
public class HookContext {
    private final String agentId;
    private final String taskId;
    private final AgentTask task;
    private Map<String, Object> config;
    private String input;
    private Object decision;             // 动态类型（ExecutionPlan/IntentResult）
    private DynamicPlanner.ExecutionStep currentStep;
    private String stepResult;
    private String output;
    private Throwable error;
    private int complexity;              // -1 表示未评估
    private String strategy;             // conservative/balanced/aggressive/none
    private Map<String, Object> parameterAdjustments;
    private List<ValidationViolation> violations;
    private EvaluationReport evaluation;
    private Experience experience;       // 任务完成后的经验
    private String promptVersion;
    private long startNanos;
    private long endNanos;
    // ... getter/setter/builder
}
```

### 11.4 HookOutcome

```java
public class HookOutcome {
    private final boolean success;
    private final boolean abort;          // 中断主循环
    private final String abortReason;
    private final Map<String, Object> data;
    private final long durationMs;
    // ...
    public static HookOutcome continue0();
    public static HookOutcome abort(String reason);
    public static HookOutcome success(Map<String, Object> data);
}
```

### 11.5 HookChain

```java
public class HookChain {
    private final Map<HookPhase, List<Hook>> hooks;
    private final CyberneticsLoopConfig config;
    private final MeterRegistry meterRegistry;
    private final CyberneticsSpanExporter spanExporter;

    public HookOutcome executePhase(HookPhase phase, HookContext context) {
        if (!isPhaseEnabled(phase)) {
            return HookOutcome.continue0();
        }
        List<Hook> phaseHooks = hooks.get(phase);
        if (phaseHooks == null || phaseHooks.isEmpty()) {
            return HookOutcome.continue0();
        }
        HookOutcome lastOutcome = HookOutcome.continue0();
        for (Hook hook : phaseHooks) {
            if (!hook.isEnabled()) continue;
            long start = System.nanoTime();
            try {
                lastOutcome = hook.execute(context);
                if (lastOutcome.isAbort()) {
                    spanExporter.exportHookAbort(hook, context, lastOutcome);
                    return lastOutcome;
                }
            } catch (Exception e) {
                log.error("Hook {} 执行异常", hook.name(), e);
                // 失败隔离：继续下一个 Hook
            } finally {
                long durMs = (System.nanoTime() - start) / 1_000_000;
                meterRegistry.timer("woagent.cybernetics.hook.duration",
                    "hook", hook.name(), "phase", phase.name())
                    .record(durMs, TimeUnit.MILLISECONDS);
                spanExporter.exportHook(hook, phase, context, lastOutcome, durMs);
            }
        }
        return lastOutcome;
    }
}
```

### 11.6 ExperienceRepository

```java
public interface ExperienceRepository {
    Experience append(Experience experience);
    List<Experience> findSimilar(String taskType, int complexity, int limit);
    List<Experience> findByAgent(String agentId, int limit);
    Optional<Experience> findById(UUID experienceId);
    long count();
    void cleanup(int retentionDays);
    Map<String, Object> statistics();
}
```

### 11.7 PromptEvolver

```java
public interface PromptEvolver {
    /**
     * 根据经验池决定是否进化 Prompt
     */
    Optional<PromptVersion> maybeEvolve(List<Experience> experiences);

    /**
     * 漂移检测
     */
    DriftResult detectDrift(PromptVersion newVersion, PromptVersion baseline);

    /**
     * 提交新版本（带审计日志）
     */
    PromptVersion commit(PromptVersion newVersion);

    /**
     * 回滚到指定版本
     */
    void rollback(UUID versionId, String reason);

    /**
     * 当前活跃版本
     */
    PromptVersion currentVersion(String agentType);
}
```

### 11.8 PidController

```java
public class PidController {
    private final double kp;
    private final double ki;
    private final double kd;
    private final double minOutput;
    private final double maxOutput;
    private double integral;
    private double lastError;
    private long lastUpdateNanos;

    public PidController(double kp, double ki, double kd,
                         double minOutput, double maxOutput);

    /**
     * 计算控制量
     * @param setpoint 设定点
     * @param measured 测量值
     * @param dtSeconds 时间步长
     */
    public synchronized double compute(double setpoint, double measured, double dtSeconds);

    /**
     * 重置积分（防止 windup）
     */
    public void reset();
}
```

### 11.9 ParameterSafetyGuard

```java
public class ParameterSafetyGuard {
    private final Map<String, ParameterRange> ranges;

    public Optional<Double> clampDelta(String paramName, double proposed);
    public boolean requiresHumanApproval(String paramName, double proposed);
    public void recordRejection(String paramName, String reason);
}
```

---

## 第 12 章 数据库表与索引设计

### 12.1 experience 表

```sql
CREATE TABLE experience (
    experience_id UUID PRIMARY KEY,
    agent_id VARCHAR(128) NOT NULL,
    task_id VARCHAR(128) NOT NULL,
    task_type VARCHAR(64) NOT NULL,
    task_hash VARCHAR(64) NOT NULL,
    complexity INT NOT NULL,
    strategy_used VARCHAR(32) NOT NULL,
    success BOOLEAN NOT NULL,
    final_score DOUBLE PRECISION NOT NULL,
    verdict VARCHAR(32) NOT NULL,
    dimension_scores_json TEXT,
    feedback_summary TEXT,
    prompt_version VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tags VARCHAR(256),
    CONSTRAINT chk_complexity CHECK (complexity BETWEEN 1 AND 10),
    CONSTRAINT chk_score CHECK (final_score BETWEEN 0 AND 100)
);

CREATE INDEX idx_experience_task_type_complexity ON experience (task_type, complexity);
CREATE INDEX idx_experience_agent_created ON experience (agent_id, created_at DESC);
CREATE INDEX idx_experience_score ON experience (final_score DESC);
```

### 12.2 cybernetics_audit_log 表

```sql
CREATE TABLE cybernetics_audit_log (
    audit_id UUID PRIMARY KEY,
    agent_id VARCHAR(128) NOT NULL,
    action_type VARCHAR(32) NOT NULL,  -- prompt_update | param_adjust | rollback
    before_snapshot TEXT,
    after_snapshot TEXT,
    reason TEXT NOT NULL,
    operator VARCHAR(64) NOT NULL,    -- system | user_id
    approved_by VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_agent_created ON cybernetics_audit_log (agent_id, created_at DESC);
```

### 12.3 prompt_evolution_log 表

```sql
CREATE TABLE prompt_evolution_log (
    version_id UUID PRIMARY KEY,
    agent_type VARCHAR(64) NOT NULL,
    version_number INT NOT NULL,
    prompt_content TEXT NOT NULL,
    exemplars_json TEXT,
    avoidance_rules_json TEXT,
    parent_version_id UUID,
    traffic_ratio DOUBLE PRECISION,
    status VARCHAR(16) NOT NULL,  -- active | ab_testing | deprecated | rolled_back
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64) NOT NULL,
    notes TEXT
);

CREATE INDEX idx_prompt_evolution_agent_type ON prompt_evolution_log (agent_type, version_number DESC);
```

### 12.4 cybernetics_parameter_log 表

```sql
CREATE TABLE cybernetics_parameter_log (
    log_id UUID PRIMARY KEY,
    agent_id VARCHAR(128) NOT NULL,
    parameter_name VARCHAR(64) NOT NULL,
    old_value VARCHAR(64) NOT NULL,
    new_value VARCHAR(64) NOT NULL,
    reason TEXT NOT NULL,
    pid_error DOUBLE PRECISION,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_param_log_agent_created ON cybernetics_parameter_log (agent_id, created_at DESC);
```

---

## 第 13 章 演进路线图

### 13.1 v1.0（M1 - 本次任务）

- ✅ 7 个标准 Hook + HookChain 责任链。
- ✅ SmartAgent 主循环接入 Pre/Post Hook（不调优）。
- ✅ 经验池（内存 + JPA 兼容）。
- ✅ 配置与开关（observe/active/autonomous）。
- ✅ 监控指标（5 个核心指标）。
- ✅ 单元测试 + 集成测试 + E2E 脚本。

### 13.2 v1.1（M2 - 4 周后）

- 📌 Prompt 进化器真实接入（active 模式）。
- 📌 PID 控制器接入 PostAction。
- 📌 仪表板 Grafana 完整化。
- 📌 漂移检测 + 自动回滚。

### 13.3 v2.0（M3 - 3 个月后）

- 📌 强化学习调参（基于奖励信号）。
- 📌 多 Agent 协同闭环（Swarm 间经验共享）。
- 📌 分布式经验池（PostgreSQL + 向量数据库）。
- 📌 人工审批工作流（autonomous 模式）。

---

## 附录 A Mermaid 图汇总

### A.1 闭环主流程图（已在 §3.1）

### A.2 时序图（已在 §3.2）

### A.3 状态机（已在 §3.3）

### A.4 回滚决策图（已在 §4.3.2）

### A.5 类图

```mermaid
classDiagram
    class Hook {
        <<interface>>
        +phase() HookPhase
        +name() String
        +order() int
        +isEnabled() boolean
        +execute(HookContext) HookOutcome
    }

    class HookChain {
        -Map~HookPhase,List~Hook~~ hooks
        +executePhase(HookPhase, HookContext) HookOutcome
    }

    class HookContext {
        -String agentId
        -String taskId
        -AgentTask task
        -Object decision
        -String output
        -EvaluationReport evaluation
        -Experience experience
    }

    class PreTaskHook
    class PreDecisionHook
    class PostDecisionHook
    class PreActionHook
    class PostActionHook
    class FailureHook
    class CompletionHook

    Hook <|.. PreTaskHook
    Hook <|.. PreDecisionHook
    Hook <|.. PostDecisionHook
    Hook <|.. PreActionHook
    Hook <|.. PostActionHook
    Hook <|.. FailureHook
    Hook <|.. CompletionHook
    HookChain --> Hook
    HookChain --> HookContext
```

---

## 附录 B 参考资料

1. **Karpathy Principles**：项目内 `KarpathyValidator.java` 已实现四原则检测。
2. **现有 Cybernetics**：`docs/internal/design/woagent_architecture_detailed_design.md`（三环控制）。
3. **SmartAgent 架构**：`docs/internal/architect/AGENT_LOOP_EVOLUTION_PLAN.md`。
4. **Spring Boot 3.x ConfigurationProperties**：`https://docs.spring.io/spring-boot/docs/3.2.x/reference/htmlsingle/#features.external-config.typesafe-configuration-properties`
5. **Reactor 3.6 Mono**：`https://projectreactor.io/docs/core/release/reference/#mono`
6. **Micrometer 1.12**：`https://docs.micrometer.io/micrometer/reference/concepts.html`

---

## 文档结束

> 本设计文档严禁简化实现、严禁 mock/占位实现，所有 Hook、所有闭环、所有安全围栏都必须有可执行 Java 代码，并配套单元测试、集成测试、E2E 脚本。下一阶段进入实现。
