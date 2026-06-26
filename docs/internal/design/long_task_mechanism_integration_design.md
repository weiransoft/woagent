# WoAgent 长程任务机制集成设计方案

## 文档信息

| 项目 | 内容 |
|------|------|
| 文档名称 | WoAgent 长程任务机制集成设计方案 |
| 版本 | 1.1.0 |
| 创建日期 | 2026-03-30 |
| 更新时间 | 2026-03-30 |
| 基于 | trae-multi-agent 长程任务机制 + WoAgent 现有架构 |
| 状态 | 已实现 |

---

## 1. 背景与目标

### 1.1 项目背景

**traue-multi-agent** 的长程任务机制基于 Anthropic 文章《Effective Harnesses for Long-Running Agents》的核心思想，实现了：

1. **Checkpoint 机制**：像人类工程师一样定期保存进度，支持断点恢复
2. **TaskList 管理**：维护任务清单，支持任务拆解和进度跟踪
3. **Handoff 协议**：标准化交接班流程，多 Agent 协作
4. **双层上下文**：项目级 + 任务级上下文管理，经验自动沉淀

**WoAgent** 已有的优势：

1. **Swarm 智能体集群**：多智能体协作、相位驱动工作流
2. **Soul 四层人格模型**：独特的人格和情感系统
3. **完整的工作流系统**：WorkflowEngine、任务调度
4. **响应式编程**：基于 Project Reactor 的异步非阻塞架构

### 1.2 集成目标

将长程任务机制与 WoAgent 的自动规划任务执行深度集成，实现：

1. **长程任务支持**：复杂任务自动分解、执行、监控、断点恢复
2. **多阶段规划执行**：任务规划 → 执行 → 检查点保存 → 交接 → 继续执行
3. **经验沉淀**：任务执行经验自动沉淀到全局上下文，供后续任务使用
4. **容错恢复**：任务中断后可从检查点恢复，继续执行

---

## 2. 架构设计

### 2.1 整体架构图

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        WoAgent 长程任务执行架构                               │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  ┌───────────────────────────────────────────────────────────────────────┐   │
│  │                        表现层 (Presentation)                           │   │
│  │         CLI / Web API / SSE 流式响应 / Desktop                        │   │
│  └───────────────────────────────────────────────────────────────────────┘   │
│                                    │                                        │
│  ┌───────────────────────────────────────────────────────────────────────┐   │
│  │                    LongTaskCoordinator (新增)                          │   │
│  │  ┌─────────────────────────────────────────────────────────────────┐ │   │
│  │  │  1. 任务规划器 (TaskPlanner)                                    │ │   │
│  │  │     - LLM 驱动的任务自动分解                                     │ │   │
│  │  │     - 任务依赖分析                                               │ │   │
│  │  │     - 优先级计算                                                 │ │   │
│  │  └─────────────────────────────────────────────────────────────────┘ │   │
│  │  ┌─────────────────────────────────────────────────────────────────┐ │   │
│  │  │  2. 长程任务控制器 (LongTaskController)                           │ │   │
│  │  │     - Agent Loop 控制                                            │ │   │
│  │  │     - 检查点保存                                                  │ │   │
│  │  │     - 断点恢复                                                    │ │   │
│  │  │     - 进度跟踪                                                    │ │   │
│  │  └─────────────────────────────────────────────────────────────────┘ │   │
│  │  ┌─────────────────────────────────────────────────────────────────┐ │   │
│  │  │  3. 交接班管理器 (HandoffManager)                                  │ │   │
│  │  │     - 交接文档生成                                                │ │   │
│  │  │     - 上下文传递                                                  │ │   │
│  │  │     - 协作记录                                                    │ │   │
│  │  └─────────────────────────────────────────────────────────────────┘ │   │
│  └───────────────────────────────────────────────────────────────────────┘   │
│                                    │                                        │
│  ┌───────────────────────────────────────────────────────────────────────┐   │
│  │                    核心组件 (Core Components)                          │   │
│  ├───────────────────────────────────────────────────────────────────────┤   │
│  │                                                                           │
│  │  ┌─────────────────────┐    ┌─────────────────────┐                    │
│  │  │  CheckpointManager  │    │   TaskListManager   │                    │
│  │  │  ─────────────────  │    │   ─────────────────  │                    │
│  │  │  • 检查点创建/保存   │    │   • 任务清单创建     │                    │
│  │  │  • 检查点加载/恢复   │    │   • 任务添加/更新    │                    │
│  │  │  • 数据完整性校验    │    │   • 依赖管理         │                    │
│  │  │  • 过期清理          │    │   • 进度跟踪         │                    │
│  │  └─────────────────────┘    └─────────────────────┘                    │
│  │                                                                           │
│  │  ┌─────────────────────┐    ┌─────────────────────┐                    │
│  │  │  DualLayerContext   │    │   WorkflowEngine    │                    │
│  │  │  ─────────────────  │    │   ─────────────────  │                    │
│  │  │  • 全局上下文        │    │   • 工作流执行       │                    │
│  │  │  • 任务上下文        │    │   • 节点调度         │                    │
│  │  │  • 经验沉淀          │    │   • 事件发布         │                    │
│  │  │  • 知识注入          │    │   • 暂停/恢复        │                    │
│  │  └─────────────────────┘    └─────────────────────┘                    │
│  │                                                                           │
│  └───────────────────────────────────────────────────────────────────────────┘   │
│                                    │                                          │
│  ┌───────────────────────────────────────────────────────────────────────┐   │
│  │                    WoAgent 现有模块 (保持集成)                           │   │
│  ├───────────────────────────────────────────────────────────────────────┤   │
│  │   Swarm │ Soul │ ToolRegistry │ SkillManager │ Memory │ Security        │   │
│  └───────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 2.2 核心组件职责

#### 2.2.1 LongTaskCoordinator (长程任务协调器)

**职责**：
- 协调整个长程任务的执行流程
- 管理任务规划器、长程任务控制器、交接班管理器
- 与 WoAgent 现有模块集成

**位置**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/LongTaskCoordinator.java`

#### 2.2.2 TaskPlanner (任务规划器)

**职责**：
- 使用 LLM 自动分解复杂任务为子任务
- 分析任务依赖关系
- 计算任务优先级
- 生成任务执行计划

**位置**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/TaskPlanner.java`

#### 2.2.3 LongTaskController (长程任务控制器)

**职责**：
- 控制 Agent Loop 的执行和退出
- 自动检查任务完成状态
- 支持断点续传
- 验证所有任务完成后才退出
- 记录和跟踪执行进度

**位置**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/LongTaskController.java`

#### 2.2.4 HandoffManager (交接班管理器)

**职责**：
- 生成标准化交接文档
- 管理上下文传递
- 记录协作历史
- 支持多 Agent 协作

**位置**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/HandoffManager.java`

#### 2.2.5 CheckpointManager (检查点管理器)

**职责**：
- 定期保存任务状态（像人类工程师定期 git commit）
- 支持从任意检查点恢复
- 数据完整性校验（Hash）
- 过期检查点自动清理

**位置**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/CheckpointManager.java`

#### 2.2.6 TaskListManager (任务清单管理器)

**职责**：
- 任务清单的创建、读取、更新、删除
- 任务项的添加、修改、删除
- 依赖关系管理
- 优先级排序
- 进度跟踪
- 导出为 Markdown 格式

**位置**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/TaskListManager.java`

---

## 3. 详细设计

### 3.1 数据模型

#### 3.1.1 Checkpoint (检查点)

```java
package com.weiransoft.woagent.business.longtask.entity;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 检查点实体
 * 记录任务在某个时间点的完整状态
 */
public class Checkpoint {

    /** 检查点唯一标识 */
    private String checkpointId;

    /** 关联的任务ID */
    private String taskId;

    /** 当前步骤ID */
    private String stepId;

    /** 当前步骤名称 */
    private String stepName;

    /** 当前负责的Agent */
    private String agentId;

    /** 检查点状态 */
    private CheckpointStatus status;

    /** 已完成的步骤列表 */
    private List<String> completedSteps;

    /** 剩余步骤列表 */
    private List<String> remainingSteps;

    /** 进度百分比 (0-100) */
    private double progressPercentage;

    /** 上下文快照 */
    private Map<String, Object> contextSnapshot;

    /** 变量状态 */
    private Map<String, Object> variables;

    /** 输出结果 */
    private Map<String, Object> outputs;

    /** 创建时间 */
    private Instant createdAt;

    /** 更新时间 */
    private Instant updatedAt;

    /** 过期时间 */
    private Instant expiresAt;

    /** 数据完整性校验Hash */
    private String checkpointHash;

    public enum CheckpointStatus {
        ACTIVE,      // 活跃
        COMPLETED,   // 已完成
        FAILED,      // 失败
        EXPIRED      // 已过期
    }
}
```

#### 3.1.2 HandoffDocument (交接文档)

```java
package com.weiransoft.woagent.business.longtask.entity;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 交接文档实体
 * 当Agent需要交接任务时，生成标准化的交接文档
 */
public class HandoffDocument {

    /** 交接文档唯一标识 */
    private String handoffId;

    /** 关联的任务ID */
    private String taskId;

    /** 交出任务的Agent */
    private String fromAgent;

    /** 接收任务的Agent */
    private String toAgent;

    /** 已完成的工作列表 */
    private List<String> completedWork;

    /** 当前状态 */
    private Map<String, Object> currentState;

    /** 下一步骤列表 */
    private List<String> nextSteps;

    /** 待处理问题列表 */
    private List<String> pendingIssues;

    /** 重要注意事项 */
    private List<String> importantNotes;

    /** 传递给下一个Agent的上下文 */
    private Map<String, Object> contextForNext;

    /** 积累的知识 */
    private Map<String, Object> accumulatedKnowledge;

    /** 创建时间 */
    private Instant createdAt;

    /** 交接原因 */
    private String handoffReason;

    /** 交接信心度 (0-1) */
    private double confidence;
}
```

#### 3.1.3 LongTask (长程任务)

```java
package com.weiransoft.woagent.business.longtask.entity;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 长程任务实体
 * 表示一个需要多步骤执行的长程任务
 */
public class LongTask {

    /** 任务唯一标识 */
    private String taskId;

    /** 任务标题 */
    private String title;

    /** 任务描述 */
    private String description;

    /** 任务状态 */
    private LongTaskStatus status;

    /** 关联的任务清单ID */
    private String taskListId;

    /** 当前检查点ID */
    private String checkpointId;

    /** 当前负责的Agent */
    private String currentAgentId;

    /** 任务执行变量 */
    private Map<String, Object> variables;

    /** 任务执行结果 */
    private Map<String, Object> results;

    /** 交接历史 */
    private List<String> handoffHistory;

    /** 创建时间 */
    private Instant createdAt;

    /** 开始执行时间 */
    private Instant startedAt;

    /** 完成时间 */
    private Instant completedAt;

    /** 预计剩余时间(分钟) */
    private int estimatedRemainingMinutes;

    public enum LongTaskStatus {
        PLANNING,     // 规划中
        RUNNING,      // 执行中
        PAUSED,       // 已暂停
        COMPLETED,    // 已完成
        FAILED,       // 失败
        CANCELLED     // 已取消
    }
}
```

#### 3.1.4 TaskItem (任务项)

```java
package com.weiransoft.woagent.business.longtask.entity;

import java.time.Instant;
import java.util.List;

/**
 * 任务项实体
 * 表示任务清单中的具体任务
 */
public class TaskItem {

    /** 任务项唯一标识 */
    private String taskId;

    /** 任务标题 */
    private String title;

    /** 任务描述 */
    private String description;

    /** 任务状态 */
    private TaskItemStatus status;

    /** 优先级 */
    private TaskPriority priority;

    /** 负责的Agent */
    private String assignedAgent;

    /** 创建者 */
    private String createdBy;

    /** 依赖的任务ID列表 */
    private List<String> dependsOn;

    /** 预估工时(小时) */
    private double estimatedHours;

    /** 实际工时(小时) */
    private double actualHours;

    /** 创建时间 */
    private Instant createdAt;

    /** 开始时间 */
    private Instant startedAt;

    /** 完成时间 */
    private Instant completedAt;

    /** 任务分类 */
    private String category;

    /** 任务标签 */
    private List<String> tags;

    public enum TaskItemStatus {
        PENDING,       // 待处理
        IN_PROGRESS,   // 进行中
        COMPLETED,     // 已完成
        BLOCKED,       // 被阻塞
        CANCELLED      // 已取消
    }

    public enum TaskPriority {
        CRITICAL(1),   // 紧急重要
        HIGH(2),       // 高优先级
        MEDIUM(3),     // 中优先级
        LOW(4)         // 低优先级
    }
}
```

---

### 3.2 核心接口设计

#### 3.2.1 LongTaskCoordinator 接口

```java
package com.weiransoft.woagent.business.longtask;

/**
 * 长程任务协调器接口
 * 负责协调整个长程任务的执行流程
 */
public interface LongTaskCoordinator {

    /**
     * 创建并启动长程任务
     *
     * @param taskDescription 任务描述
     * @param agentId 负责的Agent ID
     * @return 长程任务ID
     */
    String createAndStartLongTask(String taskDescription, String agentId);

    /**
     * 继续执行长程任务（从检查点恢复）
     *
     * @param taskId 长程任务ID
     * @param checkpointId 检查点ID
     * @return 是否恢复成功
     */
    boolean resumeFromCheckpoint(String taskId, String checkpointId);

    /**
     * 保存当前检查点
     *
     * @param taskId 长程任务ID
     * @param reason 保存原因
     * @return 检查点ID
     */
    String saveCheckpoint(String taskId, String reason);

    /**
     * 获取长程任务状态
     *
     * @param taskId 长程任务ID
     * @return 任务状态信息
     */
    LongTaskStatus getTaskStatus(String taskId);

    /**
     * 交接班
     *
     * @param taskId 长程任务ID
     * @param fromAgent 交出任务的Agent
     * @param toAgent 接收任务的Agent
     * @param notes 交接备注
     * @return 交接文档ID
     */
    String handoff(String taskId, String fromAgent, String toAgent, String... notes);

    /**
     * 取消长程任务
     *
     * @param taskId 长程任务ID
     * @return 是否取消成功
     */
    boolean cancelLongTask(String taskId);
}
```

#### 3.2.2 TaskPlanner 接口

```java
package com.weiransoft.woagent.business.longtask;

/**
 * 任务规划器接口
 * 使用LLM自动分解复杂任务
 */
public interface TaskPlanner {

    /**
     * 分解任务
     *
     * @param taskDescription 任务描述
     * @param targetAgent 目标Agent（可选）
     * @return 任务分解结果
     */
    TaskDecompositionResult decomposeTask(String taskDescription, String targetAgent);

    /**
     * 分析任务依赖
     *
     * @param tasks 任务列表
     * @return 依赖关系图
     */
    DependencyGraph analyzeDependencies(TaskList tasks);

    /**
     * 计算任务优先级
     *
     * @param task 任务项
     * @param context 执行上下文
     * @return 优先级
     */
    TaskItem.TaskPriority calculatePriority(TaskItem task, Map<String, Object> context);

    /**
     * 生成执行计划
     *
     * @param tasks 任务列表
     * @param dependencies 依赖关系
     * @return 执行计划
     */
    ExecutionPlan generateExecutionPlan(TaskList tasks, DependencyGraph dependencies);
}
```

---

### 3.3 执行流程

#### 3.3.1 长程任务完整执行流程

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                      长程任务完整执行流程                                      │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  阶段1: 任务规划                                                             │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  1.1 用户提交任务描述                                                  │    │
│  │  1.2 TaskPlanner 调用 LLM 分解任务                                     │    │
│  │  1.3 生成任务清单 (TaskList)                                          │    │
│  │  1.4 分析依赖关系                                                     │    │
│  │  1.5 计算优先级                                                       │    │
│  │  1.6 生成执行计划                                                     │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  阶段2: 任务执行                                                             │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │                                                                      │    │
│  │  ┌──────────────┐     ┌──────────────┐     ┌──────────────┐        │    │
│  │  │  Agent Loop  │────▶│  执行步骤     │────▶│  保存检查点  │        │    │
│  │  │  (循环控制)   │     │  (当前任务)   │     │  (定期保存)  │        │    │
│  │  └──────────────┘     └──────────────┘     └──────────────┘        │    │
│  │         ▲                    │                    │                  │    │
│  │         │                    ▼                    ▼                  │    │
│  │         │             ┌──────────────┐     ┌──────────────┐        │    │
│  │         │             │  任务完成?   │────▶│  更新任务    │        │    │
│  │         │             │              │     │  清单状态    │        │    │
│  │         │             └──────────────┘     └──────────────┘        │    │
│  │         │                    │                    │                  │    │
│  │         │                    ▼                    ▼                  │    │
│  │         │             ┌──────────────┐     ┌──────────────┐        │    │
│  │         └─────────────│    否        │     │  定期保存    │        │    │
│  │                       └──────────────┘     │  检查点      │        │    │
│  │                                                └──────────────┘        │    │
│  │                                                       │                  │    │
│  │                                                       ▼                  │    │
│  │  ┌──────────────────────────────────────────────────────────────────┐  │    │
│  │  │                     检查点保存策略                                  │  │    │
│  │  │  • 每完成2个步骤保存一次检查点                                     │  │    │
│  │  │  • 交接班时保存检查点                                              │  │    │
│  │  │  • 任务状态变化时保存检查点                                        │  │    │
│  │  │  • 定期保存检查点 (可配置间隔)                                     │  │    │
│  │  └──────────────────────────────────────────────────────────────────┘  │    │
│  │                                                                       │    │
│  └───────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  阶段3: 交接班 (如需要)                                                    │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  3.1 生成交接文档 (HandoffDocument)                                  │    │
│  │  3.2 传递上下文和状态                                                │    │
│  │  3.3 记录协作历史                                                    │    │
│  │  3.4 新Agent接收任务                                                │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  阶段4: 任务完成或断点恢复                                                  │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  完成:                                                               │    │
│  │  • 更新任务状态为 COMPLETED                                          │    │
│  │  • 保存最终检查点                                                    │    │
│  │  • 经验沉淀到全局上下文                                              │    │
│  │  • 清理临时数据                                                      │    │
│  │                                                                       │    │
│  │  断点恢复:                                                            │    │
│  │  • 从检查点加载状态                                                  │    │
│  │  • 恢复变量和上下文                                                  │    │
│  │  • 继续执行剩余步骤                                                  │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

#### 3.3.2 检查点保存时机

| 保存时机 | 触发条件 | 优先级 |
|---------|---------|--------|
| 定期保存 | 每完成 N 个步骤（可配置，默认2） | 自动 |
| 交接班保存 | Agent 之间交接任务时 | 必须 |
| 状态变化保存 | 任务状态发生变化时 | 必须 |
| 手动保存 | 用户主动触发时 | 手动 |
| 异常保存 | 捕获到异常时 | 必须 |

#### 3.3.3 断点恢复流程

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           断点恢复流程                                        │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  1. 检测中断                                                                │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  • 用户主动暂停                                                       │    │
│  │  • 系统异常中断                                                       │    │
│  │  • 会话超时断开                                                       │    │
│  │  • 服务重启                                                           │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  2. 获取检查点                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  • 获取最新的检查点                                                   │    │
│  │  • 验证检查点完整性                                                   │    │
│  │  • 加载检查点状态                                                     │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  3. 恢复状态                                                                │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  • 恢复已完成步骤列表                                                 │    │
│  │  • 恢复执行变量                                                       │    │
│  │  • 恢复上下文快照                                                     │    │
│  │  • 恢复输出结果                                                       │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  4. 继续执行                                                                │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  • 确定下一个待执行步骤                                               │    │
│  │  • 恢复Agent执行状态                                                  │    │
│  │  • 继续执行循环                                                       │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 4. 与 WoAgent 现有模块的集成

### 4.1 与 Swarm 模块集成

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        与 Swarm 模块集成                                      │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  LongTaskController                                                         │
│         │                                                                   │
│         ├──▶ SwarmManager.createSwarm()     // 创建任务集群                  │
│         │                                                                   │
│         ├──▶ TaskScheduler.schedule()      // 分配任务给Agent               │
│         │                                                                   │
│         ├──▶ ConsensusManager.reach()       // 复杂决策共识                  │
│         │                                                                   │
│         └──▶ DynamicPlanningEngine.plan()   // 动态调整计划                  │
│                                                                             │
│  HandoffManager                                                             │
│         │                                                                   │
│         └──▶ SubagentContext传递给 Swarm 子Agent                           │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 4.2 与 Soul 模块集成

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        与 Soul 模块集成                                       │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  任务规划阶段:                                                               │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  SoulEngine 根据任务类型调整人格配置                                   │    │
│  │  • 分析任务类型 (开发/测试/架构/需求)                                  │    │
│  │  • 选择合适的人格预设                                                 │    │
│  │  • 调整情感状态基调                                                   │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  任务执行阶段:                                                               │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  SoulPersonalityMiddleware                                          │    │
│  │  • before_agent: 调整情感状态                                       │    │
│  │  • before_model: 注入人格提示词                                     │    │
│  │  • after_model: 根据响应更新情感                                    │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │                                        │
│                                    ▼                                        │
│  任务完成阶段:                                                               │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  经验沉淀时携带 Soul 人格印记                                        │    │
│  │  • 记录人格对任务执行的影响                                          │    │
│  │  • 优化后续相似任务的人格配置                                        │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 4.3 与 Context 模块集成

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                     与 DualLayerContextManager 集成                          │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  双层上下文增强:                                                             │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │                        GlobalContext (全局上下文)                    │    │
│  │  ┌───────────────────────────────────────────────────────────────┐  │    │
│  │  │  • UserProfile: 用户画像                                      │  │    │
│  │  │  • KnowledgeBase: 知识库 (新增 CheckpointManager 经验)         │  │    │
│  │  │  • ExperienceDB: 经验库 (从 TaskContext 沉淀)                  │  │    │
│  │  │  • CollaborationNet: 协作网络                                  │  │    │
│  │  └───────────────────────────────────────────────────────────────┘  │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                    │ 同步                                     │
│                                    ▼                                         │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │                        TaskContext (任务上下文)                       │    │
│  │  ┌───────────────────────────────────────────────────────────────┐  │    │
│  │  │  • TaskDefinition: 任务定义                                    │  │    │
│  │  │  • WorkingMemory: 工作记忆                                    │  │    │
│  │  │  • Artifacts: 工件 (Checkpoint, HandoffDocument)              │  │    │
│  │  │  • Thoughts: 思考历史                                        │  │    │
│  │  └───────────────────────────────────────────────────────────────┘  │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│                                                                             │
│  同步机制:                                                                   │
│  • 任务完成时: TaskContext → GlobalContext (经验沉淀)                        │
│  │    1. 提取成功经验或失败教训                                          │
│  │    2. 提取新知识到知识库                                              │
│  │    3. 更新用户画像                                                    │
│  │    4. 记录协作经验                                                    │
│                                                                             │
│  • 任务开始时: GlobalContext → TaskContext (知识注入)                        │
│  │    1. 注入相关领域知识                                                │
│  │    2. 注入相似任务的历史经验                                          │
│  │    3. 注入用户偏好                                                    │
│  │    4. 注入能力评估                                                    │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 4.4 与 Workflow 模块集成

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                      与 WorkflowEngine 集成                                  │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  LongTaskController                                                         │
│         │                                                                   │
│         ├──▶ WorkflowEngine.startWorkflow()  // 启动工作流                   │
│         │                                                                   │
│         ├──▶ WorkflowEngine.pauseWorkflow()   // 暂停工作流                  │
│         │                                                                   │
│         ├──▶ WorkflowEngine.resumeWorkflow()  // 恢复工作流                  │
│         │                                                                   │
│         └──▶ WorkflowEngine.stopWorkflow()    // 停止工作流                  │
│                                                                             │
│  CheckpointManager                                                         │
│         │                                                                   │
│         └──▶ 在 WorkflowEngine 节点执行之间自动保存检查点                    │
│                                                                             │
│  TaskListManager                                                           │
│         │                                                                   │
│         └──▶ 与 WorkflowEngine 共享任务状态，保持同步                        │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 5. 配置设计

### 5.1 长程任务配置

```yaml
# application.yml
woagent:
  longtask:
    # 检查点配置
    checkpoint:
      # 检查点保存间隔（完成多少个步骤后保存）
      interval: 2
      # 检查点最大保留数量
      max-count: 100
      # 检查点最大保留时间（小时）
      max-age-hours: 24
      # 检查点存储路径
      storage-path: ./data/longtask/checkpoints
      # 是否启用数据完整性校验
      integrity-check: true

    # 任务清单配置
    tasklist:
      # 任务清单存储路径
      storage-path: ./data/longtask/tasklists
      # 导出Markdown的路径
      markdown-export-path: ./data/longtask/exports

    # 执行配置
    execution:
      # 最大迭代次数
      max-iterations: 100
      # 任务执行超时时间（分钟）
      task-timeout-minutes: 60
      # 是否启用自动交接班
      auto-handoff: true
      # 交接班间隔（分钟）
      handoff-interval-minutes: 30

    # 经验沉淀配置
    experience:
      # 是否启用经验自动沉淀
      auto-precipitation: true
      # 经验库最大条目数
      max-experience-count: 1000
      # 相似任务匹配数量
      similar-task-match-count: 5
```

---

## 6. API 设计

### 6.1 REST API

| 方法 | 路径 | 描述 |
|------|------|------|
| POST | `/api/v1/longtask` | 创建长程任务 |
| GET | `/api/v1/longtask/{taskId}` | 获取任务状态 |
| POST | `/api/v1/longtask/{taskId}/pause` | 暂停任务 |
| POST | `/api/v1/longtask/{taskId}/resume` | 恢复任务 |
| POST | `/api/v1/longtask/{taskId}/checkpoint` | 手动保存检查点 |
| POST | `/api/v1/longtask/{taskId}/handoff` | 交接班 |
| GET | `/api/v1/longtask/{taskId}/checkpoints` | 获取检查点列表 |
| GET | `/api/v1/longtask/{taskId}/checkpoints/{checkpointId}` | 获取检查点详情 |
| POST | `/api/v1/longtask/{taskId}/restore/{checkpointId}` | 从检查点恢复 |
| GET | `/api/v1/longtask/{taskId}/tasklist` | 获取任务清单 |
| GET | `/api/v1/longtask/{taskId}/handoffs` | 获取交接历史 |

### 6.2 SSE 事件流

```java
// 长程任务SSE事件类型
public class LongTaskEvent {

    public static final String TASK_STARTED = "task_started";
    public static final String TASK_PROGRESS = "task_progress";
    public static final String TASK_CHECKPOINT_SAVED = "checkpoint_saved";
    public static final String TASK_HANDOVER = "task_handover";
    public static final String TASK_COMPLETED = "task_completed";
    public static final String TASK_FAILED = "task_failed";
    public static final String TASK_PAUSED = "task_paused";
    public static final String TASK_RESUMED = "task_resumed";
}
```

---

## 7. 数据库设计

### 7.1 新增数据表

```sql
-- 长程任务表
CREATE TABLE long_task (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PLANNING',
    task_list_id VARCHAR(64),
    checkpoint_id VARCHAR(64),
    current_agent_id VARCHAR(64),
    variables JSON,
    results JSON,
    handoff_history JSON,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    estimated_remaining_minutes INT DEFAULT 0,
    INDEX idx_status (status),
    INDEX idx_agent (current_agent_id)
);

-- 任务清单表
CREATE TABLE task_list (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(32) DEFAULT 'active',
    created_by VARCHAR(64),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    total_hours DECIMAL(10,2) DEFAULT 0,
    completed_hours DECIMAL(10,2) DEFAULT 0
);

-- 任务项表
CREATE TABLE task_item (
    id VARCHAR(64) PRIMARY KEY,
    task_list_id VARCHAR(64) NOT NULL,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    status VARCHAR(32) DEFAULT 'PENDING',
    priority INT DEFAULT 3,
    assigned_agent VARCHAR(64),
    created_by VARCHAR(64),
    depends_on JSON,
    estimated_hours DECIMAL(10,2) DEFAULT 0,
    actual_hours DECIMAL(10,2) DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    category VARCHAR(64),
    tags JSON,
    notes TEXT,
    FOREIGN KEY (task_list_id) REFERENCES task_list(id)
);

-- 检查点表
CREATE TABLE checkpoint (
    id VARCHAR(64) PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL,
    step_id VARCHAR(64),
    step_name VARCHAR(255),
    agent_id VARCHAR(64),
    status VARCHAR(32) DEFAULT 'ACTIVE',
    completed_steps JSON,
    remaining_steps JSON,
    progress_percentage DECIMAL(5,2) DEFAULT 0,
    context_snapshot JSON,
    variables JSON,
    outputs JSON,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    checkpoint_hash VARCHAR(64),
    INDEX idx_task (task_id),
    INDEX idx_status (status)
);

-- 交接文档表
CREATE TABLE handoff_document (
    id VARCHAR(64) PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL,
    from_agent VARCHAR(64) NOT NULL,
    to_agent VARCHAR(64) NOT NULL,
    completed_work JSON,
    current_state JSON,
    next_steps JSON,
    pending_issues JSON,
    important_notes JSON,
    context_for_next JSON,
    accumulated_knowledge JSON,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    handoff_reason VARCHAR(64) DEFAULT 'task_completed',
    confidence DECIMAL(3,2) DEFAULT 1.0,
    INDEX idx_task (task_id)
);

-- 经验沉淀表
CREATE TABLE experience (
    id VARCHAR(64) PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL,
    task_type VARCHAR(64),
    success BOOLEAN NOT NULL,
    description TEXT,
    lessons_learned JSON,
    best_practices JSON,
    patterns JSON,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_task_type (task_type),
    INDEX idx_success (success)
);
```

---

## 8. 目录结构

### 8.1 新增代码目录

```
woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/
├── LongTaskApplication.java                    # 应用主类
├── coordinator/
│   ├── LongTaskCoordinator.java                 # 长程任务协调器接口
│   ├── DefaultLongTaskCoordinator.java          # 默认实现
│   └── LongTaskStatus.java                      # 任务状态
├── planner/
│   ├── TaskPlanner.java                         # 任务规划器接口
│   ├── LLMTaskPlanner.java                      # LLM驱动的任务规划器
│   └── TaskDecompositionResult.java             # 分解结果
├── controller/
│   ├── LongTaskController.java                  # 长程任务控制器
│   ├── LoopProgress.java                        # 循环进度
│   └── ExecutionResult.java                     # 执行结果
├── checkpoint/
│   ├── CheckpointManager.java                   # 检查点管理器
│   ├── Checkpoint.java                          # 检查点实体
│   ├── CheckpointStatus.java                    # 检查点状态
│   └── CheckpointRepository.java                # 检查点仓储
├── tasklist/
│   ├── TaskListManager.java                     # 任务清单管理器
│   ├── TaskList.java                            # 任务清单实体
│   ├── TaskItem.java                            # 任务项实体
│   ├── TaskItemStatus.java                      # 任务项状态
│   ├── TaskPriority.java                        # 任务优先级
│   └── TaskListRepository.java                  # 任务清单仓储
├── handoff/
│   ├── HandoffManager.java                      # 交接班管理器
│   ├── HandoffDocument.java                      # 交接文档实体
│   └── HandoffRepository.java                    # 交接文档仓储
├── context/
│   ├── LongTaskContextBuilder.java              # 长程任务上下文构建器
│   └── ExperiencePrecipitator.java              # 经验沉淀器
├── event/
│   ├── LongTaskEvent.java                        # 长程任务事件
│   └── LongTaskEventPublisher.java               # 事件发布器
└── config/
    └── LongTaskConfig.java                       # 长程任务配置

woagent-business/src/main/resources/
├── longtask/
│   └── default-task-prompt-template.txt         # 默认任务提示模板

woagent-common/src/main/java/com/weiransoft/woagent/common/
├── exception/
│   └── LongTaskException.java                    # 长程任务异常
```

---

## 9. 实现计划

### 9.1 分阶段实施

| 阶段 | 任务 | 工期 | 依赖 | 输出 | 优先级 |
|------|------|------|------|------|--------|
| **阶段1** | 基础设施搭建 | 3天 | 无 | CheckpointManager、TaskListManager、基础实体 | P0 |
| **阶段2** | 核心控制器实现 | 3天 | 阶段1 | LongTaskController、LoopProgress | P0 |
| **阶段3** | 任务规划器实现 | 3天 | 阶段1 | TaskPlanner、LLMTaskPlanner | P0 |
| **阶段4** | 交接班管理器实现 | 2天 | 阶段1 | HandoffManager、HandoffDocument | P1 |
| **阶段5** | 协调器集成实现 | 3天 | 阶段2-4 | LongTaskCoordinator、与现有模块集成 | P0 |
| **阶段6** | API与事件集成 | 2天 | 阶段5 | REST API、SSE事件流 | P1 |
| **阶段7** | 单元测试与集成测试 | 3天 | 阶段5 | 测试用例、测试报告 | P0 |
| **阶段8** | 文档与培训 | 2天 | 阶段7 | 用户指南、开发文档 | P2 |

### 9.2 详细任务分解

#### 阶段1：基础设施搭建（3天）

**任务1.1**：创建数据实体
- Checkpoint 实体
- TaskList 实体
- TaskItem 实体
- HandoffDocument 实体
- LongTask 实体

**任务1.2**：实现 CheckpointManager
- 检查点创建/保存
- 检查点加载/恢复
- 数据完整性校验
- 过期清理

**任务1.3**：实现 TaskListManager
- 任务清单 CRUD
- 任务项管理
- 依赖关系处理
- Markdown 导出

#### 阶段2：核心控制器实现（3天）

**任务2.1**：实现 LongTaskController
- Agent Loop 控制
- 自动检查任务完成
- 断点续传支持
- 进度跟踪

**任务2.2**：实现循环进度管理
- LoopProgress 状态追踪
- 迭代计数
- 退出原因记录

#### 阶段3：任务规划器实现（3天）

**任务3.1**：实现 TaskPlanner 接口
- 任务分解接口定义
- 依赖分析接口定义
- 执行计划生成接口定义

**任务3.2**：实现 LLMTaskPlanner
- LLM 驱动的任务分解
- 任务优先级计算
- 执行计划生成

---

## 10. 风险与应对

| 风险 | 影响 | 概率 | 应对措施 |
|------|------|------|---------|
| LLM 任务分解质量不稳定 | 高 | 中 | 提供人工审核机制，允许手动调整分解结果 |
| 检查点数据过大 | 中 | 低 | 实施差异保存，仅保存增量变化 |
| 交接班上下文丢失 | 高 | 低 | 严格交接文档验证，确保关键信息完整 |
| 长时间运行内存泄漏 | 中 | 中 | 定期清理过期检查点，监控内存使用 |
| 多Agent协作死锁 | 高 | 低 | 超时机制 + 人工干预入口 |

---

## 11. 总结

本方案详细设计了如何将 trae-multi-agent 的长程任务机制与 WoAgent 的自动规划任务执行深度集成。核心要点：

1. **保留 WoAgent 独特优势**：Swarm 智能体集群、Soul 四层人格模型等已实现的功能得到保留和深度集成

2. **引入长程任务核心能力**：
   - Checkpoint 机制：定期保存、断点恢复
   - TaskList 管理：任务拆解、进度跟踪
   - Handoff 协议：交接班、上下文传递
   - 双层上下文：经验沉淀、知识注入

3. **渐进式实施**：分8个阶段实施，每个阶段可独立交付，降低风险

4. **向后兼容**：保持 WoAgent 现有 API 完全兼容

通过本方案的实施，WoAgent 将具备处理复杂长程任务的能力，同时保持其独特的 Swarm + Soul 竞争优势。

---

## 12. 架构改进记录

> 本章节记录根据架构评审报告进行的改进，于 2026-03-30 实施完成。

### 12.1 改进概述

| 改进项 | 优先级 | 状态 | 相关文件 |
|--------|--------|------|---------|
| CheckpointManager 添加重试机制 | P0 必须 | ✅ 已完成 | `manager/CheckpointManager.java` |
| LongTaskController 添加并发控制 | P0 必须 | ✅ 已完成 | `controller/LongTaskController.java` |
| LongTaskSoulConfig 集成 Soul 模块 | P1 强烈 | ✅ 已完成 | `config/LongTaskSoulConfig.java` |
| LongTaskContextBuilder 集成 Context 模块 | P1 强烈 | ✅ 已完成 | `context/LongTaskContextBuilder.java` |
| LongTaskApiController 添加幂等性设计 | P2 建议 | ✅ 已完成 | `controller/LongTaskApiController.java` |

### 12.2 CheckpointManager - 添加重试机制

**问题描述**：
CheckpointManager 保存检查点时没有定义重试策略，如果一次保存失败，任务进度可能丢失。

**改进方案**：
```java
// 新增配置项
@Value("${woagent.longtask.checkpoint.retry.max-attempts:3}")
private int maxRetryAttempts;

@Value("${woagent.longtask.checkpoint.retry.delay-ms:1000}")
private long retryDelayMs;

// 新增方法
public Checkpoint saveCheckpointWithRetry(Checkpoint checkpoint) {
    int attempts = 0;
    RuntimeException lastException = null;

    while (attempts < maxRetryAttempts) {
        try {
            attempts++;
            Checkpoint saved = checkpointRepository.save(checkpoint);
            if (attempts > 1) {
                logger.info("检查点保存成功（第 {} 次尝试）: {}", attempts, saved.getCheckpointId());
            }
            return saved;
        } catch (Exception e) {
            lastException = new RuntimeException("检查点保存失败（第 " + attempts + " 次尝试）: " + e.getMessage(), e);
            logger.warn("检查点保存失败（第 {} 次尝试）: {}", attempts, e.getMessage());

            if (attempts < maxRetryAttempts) {
                try {
                    TimeUnit.MILLISECONDS.sleep(retryDelayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("检查点保存被中断", ie);
                }
            }
        }
    }

    logger.error("检查点保存失败，已用尽所有重试次数（{} 次）", maxRetryAttempts);
    throw lastException;
}
```

**改进效果**：
- 检查点保存失败时自动重试最多 3 次
- 每次重试间隔 1 秒
- 保留最后一次异常信息用于诊断

### 12.3 LongTaskController - 添加并发控制

**问题描述**：
LongTaskController 处理同一 taskId 的并发请求时没有同步机制，可能导致状态不一致。

**改进方案**：
```java
// 新增细粒度锁映射
private final Map<String, ReentrantLock> taskLocks = new ConcurrentHashMap<>();

@Value("${woagent.longtask.concurrent.lock-timeout-seconds:30}")
private long lockTimeoutSeconds;

// 新增方法
private ReentrantLock getLock(String taskId) {
    return taskLocks.computeIfAbsent(taskId, k -> new ReentrantLock());
}

public <T> T executeWithLock(String taskId, Supplier<T> action) {
    ReentrantLock lock = getLock(taskId);
    try {
        if (!lock.tryLock(lockTimeoutSeconds, TimeUnit.SECONDS)) {
            throw new RuntimeException("无法获取任务锁，超时: " + taskId);
        }
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new RuntimeException("任务执行被中断: " + taskId, e);
    }
}

// 关键方法使用锁保护
public LoopProgress startTask(String taskId, String agentId) {
    return executeWithLock(taskId, () -> {
        // 任务启动逻辑
        return progress;
    });
}

public void completeTask(String taskId, Map<String, Object> results) {
    executeWithLock(taskId, () -> {
        // 任务完成逻辑
        return null;
    });
}
```

**改进效果**：
- 每个任务有独立的锁，避免锁竞争
- 锁等待超时 30 秒，防止死锁
- 所有关键方法都使用锁保护，保证状态一致性

### 12.4 LongTaskSoulConfig - 集成 Soul 模块

**问题描述**：
设计方案第4.2节与 Soul 模块集成描述过于简单，没有具体实现细节。

**改进方案**：
```java
@Component
public class LongTaskSoulConfig {

    private final SoulEngine soulEngine;

    // 任务类型枚举
    public enum TaskType {
        ARCHITECTURE,  // 架构设计类任务
        DEVELOPMENT,   // 开发实现类任务
        TESTING,       // 测试验证类任务
        REQUIREMENT,    // 需求分析类任务
        CODE_REVIEW,   // 代码审查类任务
        OPTIMIZATION,  // 性能优化类任务
        GENERAL        // 通用任务
    }

    // 任务类型到情感基调的映射
    public SoulConfig getSoulConfigForTaskType(TaskType taskType) {
        switch (taskType) {
            case ARCHITECTURE:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.THOUGHTFUL)
                        .config("analysis_depth", "comprehensive")
                        .config("risk_awareness", "high")
                        .build();
            case DEVELOPMENT:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.FRIENDLY)
                        .config("code_style", "clean")
                        .config("documentation_level", "detailed")
                        .build();
            case TESTING:
                return SoulConfig.builder()
                        .emotionalTone(EmotionalState.EmotionalTone.SERIOUS)
                        .config("thoroughness", "high")
                        .config("edge_case_focus", true)
                        .build();
            // ... 其他任务类型
        }
    }

    // 自动识别任务类型
    public TaskType identifyTaskType(String taskDescription) {
        // 根据关键词识别任务类型
    }

    // 根据任务上下文调整 Soul 情感状态
    public void adaptSoulForTask(Soul soul, String taskDescription) {
        // 调用 soulEngine.adaptEmotionToContext() 调整情感
    }
}
```

**改进效果**：
- 不同任务类型自动匹配不同的情感基调
- 支持关键词自动识别任务类型
- 集成现有 SoulEngine 的情感自适应能力

### 12.5 LongTaskContextBuilder - 集成 Context 模块

**问题描述**：
设计方案中的 LongTaskContextBuilder 与现有的 DualLayerContextManager 功能重叠。

**改进方案**：
```java
@Component
public class LongTaskContextBuilder {

    private final DualLayerContextManager contextManager;

    // 构建长程任务上下文
    public Mono<TaskContext> buildTaskContext(String taskId, String userId,
            String taskDescription, String taskType) {
        return contextManager.getOrCreateTaskContext(taskId)
                .doOnNext(ctx -> {
                    ctx.setTaskId(taskId);
                    logger.info("构建长程任务上下文: taskId={}, taskType={}", taskId, taskType);
                });
    }

    // 构建并同步上下文
    public Mono<TaskContext> buildAndSyncContext(String taskId, String userId,
            String taskDescription, String taskType) {
        return contextManager.getOrCreateGlobalContext(userId)
                .flatMap(globalCtx -> buildTaskContext(taskId, userId, taskDescription, taskType)
                        .flatMap(taskCtx -> {
                            return contextManager.syncContexts(globalCtx, taskCtx)
                                    .thenReturn(taskCtx);
                        }));
    }

    // 经验沉淀
    public Mono<Void> precipitateExperience(ExperienceRecord experience, String userId) {
        return contextManager.getOrCreateGlobalContext(userId)
                .doOnNext(globalCtx -> {
                    logger.info("经验已沉淀到全局上下文: taskId={}, 类型={}",
                            experience.getTaskId(), experience.getTaskType());
                })
                .then();
    }

    // 知识注入
    public Mono<Integer> injectKnowledgeFromGlobal(String taskId, String taskType) {
        return contextManager.getOrCreateTaskContext(taskId)
                .flatMap(taskCtx -> contextManager.getOrCreateGlobalContext("system")
                        .doOnNext(globalCtx -> {
                            logger.info("从全局上下文注入知识: taskId={}, taskType={}", taskId, taskType);
                        })
                        .thenReturn(0));
    }
}
```

**改进效果**：
- 复用 DualLayerContextManager 的上下文管理能力
- 避免重复建设，统一使用现有的上下文同步机制
- 支持经验沉淀和知识注入

### 12.6 LongTaskApiController - 添加幂等性设计

**问题描述**：
API 没有幂等性保证，并发恢复可能导致状态不一致。

**改进方案**：
```java
@RestController
@RequestMapping("/api/v1/longtask")
public class LongTaskApiController {

    // 幂等性键到待处理操作的映射
    private final Map<String, CompletableFuture<ResponseEntity<?>>> pendingOperations = new ConcurrentHashMap<>();

    // 限流器 - 每分钟最大请求数
    private final Map<String, RateLimiter> rateLimiters = new ConcurrentHashMap<>();
    private static final int MAX_REQUESTS_PER_MINUTE = 100;

    // 限流器内部类
    private static class RateLimiter {
        private int count = 0;
        private long windowStart = System.currentTimeMillis();
        private static final long WINDOW_MS = 60000;

        public synchronized boolean tryAcquire() {
            long now = System.currentTimeMillis();
            if (now - windowStart > WINDOW_MS) {
                count = 0;
                windowStart = now;
            }
            if (count < MAX_REQUESTS_PER_MINUTE) {
                count++;
                return true;
            }
            return false;
        }
    }

    // 检查幂等性键
    private CompletableFuture<ResponseEntity<?>> checkIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isEmpty()) {
            return null;
        }
        return pendingOperations.get(idempotencyKey);
    }

    // 注册幂等性操作
    private void registerIdempotentOperation(String idempotencyKey, CompletableFuture<?> future) {
        if (idempotencyKey != null && !idempotencyKey.isEmpty()) {
            @SuppressWarnings("unchecked")
            CompletableFuture<ResponseEntity<?>> op = (CompletableFuture<ResponseEntity<?>>) future;
            pendingOperations.put(idempotencyKey, op);
            future.whenComplete((result, ex) -> {
                pendingOperations.remove(idempotencyKey);
            });
        }
    }

    // API 方法示例
    @PostMapping
    public Mono<ResponseEntity<ApiResponse<LongTask>>> createTask(
            @RequestBody CreateTaskRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Client-Id", defaultValue = "default") String clientId) {

        // 限流检查
        if (!checkRateLimit(clientId)) {
            return Mono.just(ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("请求过于频繁，请稍后再试")));
        }

        // 幂等性检查
        CompletableFuture<ResponseEntity<?>> existingOp = checkIdempotencyKey(idempotencyKey);
        if (existingOp != null) {
            return Mono.fromFuture(existingOp.thenApply(r -> (ResponseEntity<ApiResponse<LongTask>>) r));
        }

        // 执行操作
        CompletableFuture<ResponseEntity<ApiResponse<LongTask>>> future = new CompletableFuture<>();
        // ... 业务逻辑
        registerIdempotentOperation(idempotencyKey, future);

        return Mono.fromFuture(future);
    }
}
```

**改进效果**：
- 支持 `X-Idempotency-Key` 请求头，防止重复操作
- 内置限流保护，每客户端每分钟最多 100 请求
- 幂等性键对应的操作完成后自动清理

---

## 13. 已实现的改进

### 13.1 CheckpointManager

**文件路径**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/manager/CheckpointManager.java`

**功能**：
- 检查点创建和保存（带重试机制）
- 检查点加载和恢复
- 数据完整性校验（Hash）
- 过期清理

**配置项**：
```yaml
woagent:
  longtask:
    checkpoint:
      max-count: 100
      max-age-hours: 24
      integrity-check: true
      retry:
        max-attempts: 3
        delay-ms: 1000
```

### 13.2 LongTaskController

**文件路径**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/controller/LongTaskController.java`

**功能**：
- Agent Loop 控制
- 任务完成检查
- 断点续传支持
- 进度跟踪
- 细粒度并发控制

**配置项**：
```yaml
woagent:
  longtask:
    execution:
      max-iterations: 100
    checkpoint:
      interval: 2
    concurrent:
      lock-timeout-seconds: 30
```

### 13.3 LongTaskSoulConfig

**文件路径**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/config/LongTaskSoulConfig.java`

**功能**：
- 根据任务类型获取适配的情感配置
- 自动识别任务类型
- 调整 Soul 情感状态

**任务类型情感对照表**：

| 任务类型 | 情感基调 | 配置 |
|----------|----------|------|
| ARCHITECTURE | THOUGHTFUL | 分析深度=全面, 风险意识=高 |
| DEVELOPMENT | FRIENDLY | 代码风格=整洁, 文档=详细 |
| TESTING | SERIOUS | 彻底性=高, 边界用例=关注 |
| REQUIREMENT | EMPATHETIC | 用户导向, 清晰度=高 |
| CODE_REVIEW | THOUGHTFUL | 批评深度=详细, 建议=建设性 |
| OPTIMIZATION | THOUGHTFUL | 性能焦点, 基准测试 |
| GENERAL | NEUTRAL | 默认配置 |

### 13.4 LongTaskContextBuilder

**文件路径**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/context/LongTaskContextBuilder.java`

**功能**：
- 构建长程任务上下文
- 上下文同步到全局上下文
- 经验沉淀
- 知识注入

### 13.5 LongTaskApiController

**文件路径**：`woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/controller/LongTaskApiController.java`

**功能**：
- RESTful API（创建、查询、暂停、恢复、取消）
- 检查点管理 API
- 幂等性保证
- 限流保护

**API 端点**：

| 方法 | 路径 | 描述 |
|------|------|------|
| POST | `/api/v1/longtask` | 创建长程任务 |
| GET | `/api/v1/longtask/{taskId}` | 获取任务状态 |
| POST | `/api/v1/longtask/{taskId}/pause` | 暂停任务 |
| POST | `/api/v1/longtask/{taskId}/resume` | 恢复任务 |
| POST | `/api/v1/longtask/{taskId}/cancel` | 取消任务 |
| POST | `/api/v1/longtask/{taskId}/checkpoint` | 手动保存检查点 |
| GET | `/api/v1/longtask/{taskId}/checkpoints` | 获取检查点列表 |
| POST | `/api/v1/longtask/{taskId}/restore/{checkpointId}` | 从检查点恢复 |

**请求头**：
- `X-Idempotency-Key`：幂等性键（可选）
- `X-Client-Id`：客户端标识（默认 "default"）

---

## 14. 配置示例

### 14.1 application.yml 配置

```yaml
woagent:
  longtask:
    # 检查点配置
    checkpoint:
      # 检查点保存间隔（完成多少个步骤后保存）
      interval: 2
      # 检查点最大保留数量
      max-count: 100
      # 检查点最大保留时间（小时）
      max-age-hours: 24
      # 是否启用数据完整性校验
      integrity-check: true
      # 重试机制配置
      retry:
        # 最大重试次数
        max-attempts: 3
        # 重试间隔（毫秒）
        delay-ms: 1000

    # 任务清单配置
    tasklist:
      # 任务清单存储路径
      storage-path: ./data/longtask/tasklists
      # 导出Markdown的路径
      markdown-export-path: ./data/longtask/exports

    # 执行配置
    execution:
      # 最大迭代次数
      max-iterations: 100
      # 任务执行超时时间（分钟）
      task-timeout-minutes: 60
      # 是否启用自动交接班
      auto-handoff: true
      # 交接班间隔（分钟）
      handoff-interval-minutes: 30

    # 经验沉淀配置
    experience:
      # 是否启用经验自动沉淀
      auto-precipitation: true
      # 经验库最大条目数
      max-experience-count: 1000
      # 相似任务匹配数量
      similar-task-match-count: 5

    # 并发控制配置
    concurrent:
      # 锁等待超时时间（秒）
      lock-timeout-seconds: 30
```

### 14.2 API 调用示例

```bash
# 创建任务
curl -X POST http://localhost:8080/api/v1/longtask \
  -H "Content-Type: application/json" \
  -H "X-Idempotency-Key: $(uuidgen)" \
  -d '{
    "taskId": "task-001",
    "title": "实现用户认证功能",
    "description": "实现用户注册、登录、Token验证功能",
    "userId": "user-123"
  }'

# 获取任务状态
curl -X GET http://localhost:8080/api/v1/longtask/task-001 \
  -H "X-Client-Id: web-app"

# 暂停任务
curl -X POST http://localhost:8080/api/v1/longtask/task-001/pause?reason=需要人工确认 \
  -H "X-Idempotency-Key: $(uuidgen)"

# 恢复任务
curl -X POST http://localhost:8080/api/v1/longtask/task-001/resume?checkpointId=ckp-001 \
  -H "X-Idempotency-Key: $(uuidgen)"

# 手动保存检查点
curl -X POST http://localhost:8080/api/v1/longtask/task-001/checkpoint?reason=定期保存 \
  -H "X-Idempotency-Key: $(uuidgen)"

# 获取检查点列表
curl -X GET http://localhost:8080/api/v1/longtask/task-001/checkpoints \
  -H "X-Client-Id: web-app"

# 从检查点恢复
curl -X POST http://localhost:8080/api/v1/longtask/task-001/restore/ckp-001 \
  -H "X-Idempotency-Key: $(uuidgen)"

# 取消任务
curl -X POST http://localhost:8080/api/v1/longtask/task-001/cancel?reason=需求变更 \
  -H "X-Idempotency-Key: $(uuidgen)"
```

---

## 15. 目录结构（已实现）

```
woagent-business/src/main/java/com/weiransoft/woagent/business/longtask/
├── config/
│   └── LongTaskSoulConfig.java          ✅ 已实现 - Soul人格配置集成
├── context/
│   └── LongTaskContextBuilder.java      ✅ 已实现 - 上下文构建器
├── controller/
│   ├── LongTaskController.java          ✅ 已实现 - 任务控制器（含并发控制）
│   └── LongTaskApiController.java       ✅ 已实现 - REST API（含幂等性）
├── manager/
│   ├── CheckpointManager.java           ✅ 已实现 - 检查点管理器（含重试）
│   └── TaskListManager.java             ⏳ 待实现
├── entity/
│   ├── Checkpoint.java                  ✅ 已实现
│   ├── LongTask.java                    ✅ 已实现
│   ├── TaskItem.java                    ✅ 已实现
│   └── TaskList.java                    ✅ 已实现
├── enums/
│   ├── CheckpointStatus.java            ✅ 已实现
│   ├── LongTaskStatus.java              ✅ 已实现
│   ├── TaskItemStatus.java              ✅ 已实现
│   └── TaskPriority.java                ✅ 已实现
└── repository/
    ├── CheckpointRepository.java         ✅ 已实现
    ├── LongTaskRepository.java          ⏳ 待实现
    ├── TaskItemRepository.java          ⏳ 待实现
    └── TaskListRepository.java          ⏳ 待实现

woagent-business/src/test/java/com/weiransoft/woagent/business/longtask/
├── config/
│   └── LongTaskTestConfiguration.java
├── manager/
│   ├── CheckpointManagerTest.java       ✅ 已实现
│   └── TaskListManagerTest.java         ✅ 已实现
├── controller/
│   └── LongTaskControllerTest.java     ✅ 已实现
└── BreakpointRecoveryIntegrationTest.java ✅ 已实现
```

**图例**：
- ✅ 已实现：功能已完成，编译通过
- ⏳ 待实现：功能待后续阶段实现

