# 任务调度器职责边界文档

## 一、概述

本文档定义了 WoAgent 项目中两个任务调度器的职责边界，确保任务调度逻辑清晰、职责明确。

## 二、核心组件职责

### 2.1 AgentTaskScheduler (业务层任务调度器)

**位置**: `woagent-business/src/main/java/com/weiransoft/woagent/business/task/AgentTaskScheduler.java`

**职责**:
- ✅ **智能体任务调度**: 调度智能体执行任务
- ✅ **周期性任务管理**: 管理周期性系统任务
- ✅ **事件驱动机制**: 提供任务更新事件通知机制
- ✅ **任务计数**: 统计任务执行情况

**主要功能**:
```java
// 调度智能体执行任务
public Mono<Boolean> scheduleAgentTask(AgentTask task)

// 管理周期性系统任务
public Mono<Boolean> schedulePeriodicTask(Runnable task, long initialDelay, long period, TimeUnit unit)

// 事件通知机制
public void addTaskEventListener(TaskEventListener listener)
public void removeTaskEventListener(TaskEventListener listener)
```

**使用场景**:
- 业务层智能体任务的调度和管理
- 周期性系统维护任务
- 事件驱动的任务更新通知

---

### 2.2 TaskScheduler (Swarm 层任务调度器)

**位置**: `woagent-business/src/main/java/com/weiransoft/woagent/business/swarm/TaskScheduler.java`

**职责**:
- ✅ **Swarm 任务调度**: 调度 Swarm 任务队列
- ✅ **任务优先级管理**: 按优先级排序和分配任务
- ✅ **任务状态跟踪**: 跟踪任务执行状态
- ✅ **并发控制**: 控制最大并发任务数

**主要功能**:
```java
// 调度任务到队列
public Mono<String> scheduleTask(TaskQueueItem task)

// 获取运行中的任务
public Flux<TaskQueueItem> getRunningTasks()

// 获取已完成的任务
public Flux<TaskQueueItem> getCompletedTasks()

// 获取任务统计
public Mono<TaskStats> getTaskStats()
```

**使用场景**:
- Swarm 智能体集群的任务调度
- 任务队列管理和优先级控制
- 任务执行状态跟踪

---

## 三、职责边界对比

| 维度 | AgentTaskScheduler | TaskScheduler |
|------|-------------------|---------------|
| **层级** | 业务层 | Swarm 层 |
| **任务类型** | 智能体任务 | Swarm 任务 |
| **调度方式** | 周期性调度 | 优先级队列调度 |
| **并发控制** | 线程池控制 | 最大并发数控制 |
| **事件机制** | 任务事件监听 | 任务状态跟踪 |
| **主要数据结构** | ScheduledExecutorService | PriorityBlockingQueue |

---

## 四、使用示例

### 4.1 AgentTaskScheduler 使用示例

```java
@Service
public class AgentService {
    
    @Autowired
    private AgentTaskScheduler agentTaskScheduler;
    
    // 调度智能体任务
    public Mono<Void> executeAgentTask(Agent agent) {
        AgentTask task = new AgentTask();
        task.setAgentId(agent.getId());
        task.setTaskType(TaskType.EXECUTE);
        
        return agentTaskScheduler.scheduleAgentTask(task)
            .doOnSuccess(success -> {
                logger.info("智能体任务调度成功: {}", agent.getId());
            });
    }
    
    // 注册周期性任务
    public Mono<Void> registerHeartbeatTask() {
        return agentTaskScheduler.schedulePeriodicTask(
            this::sendHeartbeat,
            0, 30, TimeUnit.SECONDS
        );
    }
}
```

### 4.2 TaskScheduler 使用示例

```java
@Service
public class SwarmService {
    
    @Autowired
    private TaskScheduler taskScheduler;
    
    // 调度 Swarm 任务
    public Mono<String> executeSwarmTask(SwarmTask task) {
        TaskQueueItem queueItem = new TaskQueueItem();
        queueItem.setTaskId(task.getId());
        queueItem.setName(task.getName());
        queueItem.setPriority(TaskPriority.HIGH);
        
        return taskScheduler.scheduleTask(queueItem)
            .doOnSuccess(taskId -> {
                logger.info("Swarm 任务调度成功: {}", taskId);
            });
    }
    
    // 获取任务统计
    public Mono<TaskStats> getTaskStatistics() {
        return taskScheduler.getTaskStats();
    }
}
```

---

## 五、职责边界原则

### 5.1 单一职责原则
- **AgentTaskScheduler**: 专注于智能体任务的调度和管理
- **TaskScheduler**: 专注于 Swarm 任务队列的管理和优先级控制

### 5.2 分层原则
- **业务层**: AgentTaskScheduler 处理业务相关的智能体任务
- **Swarm 层**: TaskScheduler 处理 Swarm 集群的任务调度

### 5.3 互不干扰原则
- 两个调度器使用不同的数据结构和调度策略
- 互不依赖，保持松耦合
- 通过明确的接口进行通信

---

## 六、未来扩展

### 6.1 可能的扩展方向

#### AgentTaskScheduler
- 支持更多任务类型
- 增强事件通知机制
- 支持任务优先级动态调整

#### TaskScheduler
- 支持更多调度策略
- 增强任务依赖管理
- 支持任务分组和批量操作

### 6.2 不应跨越的边界

- ❌ AgentTaskScheduler 不应处理 Swarm 任务队列
- ❌ TaskScheduler 不应处理智能体周期性任务
- ❌ 两个调度器不应共享任务数据

---

## 七、版本历史

| 版本 | 日期 | 作者 | 说明 |
|------|------|------|------|
| 1.0 | 2026-03-15 | WoAgent Team | 初始版本，定义职责边界 |

---

## 八、相关文档

- [WoAgent 架构设计文档](./woagent_architecture_detailed_design.md)
- [Task 模块职责边界文档](./TASK_MODULE_RESPONSIBILITY_BOUNDARIES.md)
- [代码审查报告](./CODE_REVIEW_REPORT.md)
