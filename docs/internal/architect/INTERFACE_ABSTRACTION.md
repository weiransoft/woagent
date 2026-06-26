# 接口抽象方案

## 一、概述

本文档定义了 WoAgent 项目中需要接口抽象的关键组件，确保代码符合面向接口编程原则。

## 二、接口抽象原则

### 2.1 单一职责原则
- 每个接口只定义一个职责
- 接口方法应该具有高内聚性

### 2.2 依赖倒置原则
- 高层模块依赖接口，不依赖实现
- 降低模块间的耦合度

### 2.3 开闭原则
- 接口对扩展开放
- 实现对修改关闭

## 三、关键组件接口定义

### 3.1 SkillManager 接口

#### 3.1.1 接口职责
- 技能注册和管理
- 技能查询和搜索
- 技能推荐
- 技能统计

#### 3.1.2 接口定义

```java
public interface SkillManager {
    // 技能注册
    Mono<Void> registerSkill(SkillInfo skillInfo);
    
    // 技能查询
    Mono<SkillInfo> getSkill(String skillId);
    Flux<SkillInfo> listSkills();
    
    // 技能搜索
    Mono<List<SkillInfo>> searchSkills(String query, SkillSearchOptions options);
    
    // 技能推荐
    Mono<List<SkillInfo>> recommendSkills(String context, List<String> currentSkills);
    
    // 技能统计
    Mono<SkillStatistics> getStatistics();
}
```

### 3.2 TaskManager 接口

#### 3.2.1 接口职责
- 任务创建和管理
- 任务调度
- 任务状态管理
- 任务结果处理

#### 3.2.2 接口定义

```java
public interface TaskManager {
    // 任务创建
    Mono<String> createTask(Task task);
    
    // 任务调度
    Mono<Void> scheduleTask(String taskId);
    
    // 任务状态管理
    Mono<Task> getTask(String taskId);
    Mono<Void> updateTaskStatus(String taskId, TaskStatus status);
    
    // 任务结果处理
    Mono<TaskResult> getTaskResult(String taskId);
    Mono<Void> handleTaskResult(String taskId, TaskResult result);
}
```

### 3.3 ConsensusManager 接口

#### 3.3.1 接口职责
- 共识机制
- 投票管理
- 状态跟踪
- 决策执行

#### 3.3.2 接口定义

```java
public interface ConsensusManager {
    // 共识创建
    Mono<String> createConsensus(ConsensusRequest request);
    
    // 投票管理
    Mono<Void> vote(String consensusId, Vote vote);
    Mono<VoteResult> getVoteResult(String consensusId);
    
    // 状态跟踪
    Mono<ConsensusStatus> getConsensusStatus(String consensusId);
    
    // 决策执行
    Mono<Void> executeDecision(String consensusId);
}
```

### 3.4 WorkflowManager 接口

#### 3.4.1 接口职责
- 工作流创建和管理
- 工作流执行
- 工作流状态管理
- 工作流历史记录

#### 3.4.2 接口定义

```java
public interface WorkflowManager {
    // 工作流创建
    Mono<String> createWorkflow(WorkflowDefinition definition);
    
    // 工作流执行
    Mono<String> executeWorkflow(String workflowId, Map<String, Object> input);
    
    // 工作流状态管理
    Mono<WorkflowStatus> getWorkflowStatus(String workflowId);
    Mono<Void> updateWorkflowStatus(String workflowId, WorkflowStatus status);
    
    // 工作流历史记录
    Mono<List<WorkflowExecutionRecord>> getExecutionHistory(String workflowId);
}
```

### 3.5 ToolManager 接口

#### 3.5.1 接口职责
- 工具注册和管理
- 工具查询
- 工具执行
- 工具权限控制

#### 3.5.2 接口定义

```java
public interface ToolManager {
    // 工具注册
    Mono<Void> registerTool(ToolInfo toolInfo);
    
    // 工具查询
    Mono<ToolInfo> getTool(String toolId);
    Flux<ToolInfo> listTools();
    Flux<ToolInfo> listToolsByCategory(String category);
    
    // 工具执行
    Mono<ToolResult> executeTool(String toolId, Map<String, Object> parameters);
    
    // 工具权限控制
    Mono<Boolean> hasPermission(String userId, String toolId);
}
```

## 四、接口实现类

### 4.1 SkillManager 实现

```java
@Component
public class DefaultSkillManager implements SkillManager {
    
    private final SkillRegistry skillRegistry;
    private final SkillCacheManager skillCacheManager;
    private final SkillSearchService skillSearchService;
    private final SkillRecommendationService skillRecommendationService;
    private final SkillStatisticsService skillStatisticsService;
    
    // 构造方法注入
}
```

### 4.2 TaskManager 实现

```java
@Component
public class DefaultTaskManager implements TaskManager {
    
    private final TaskCreationService taskCreationService;
    private final TaskSchedulingService taskSchedulingService;
    private final TaskStatusService taskStatusService;
    private final TaskResultService taskResultService;
    
    // 构造方法注入
}
```

### 4.3 ConsensusManager 实现

```java
@Component
public class DefaultConsensusManager implements ConsensusManager {
    
    private final ConsensusProtocolService consensusProtocolService;
    private final VotingService votingService;
    private final ConsensusStateService consensusStateService;
    private final DecisionExecutionService decisionExecutionService;
    
    // 构造方法注入
}
```

## 五、接口抽象优势

### 5.1 测试优势
- 可以独立测试每个接口
- 便于 Mock 测试
- 提高测试覆盖率

### 5.2 扩展优势
- 新实现可以替换旧实现
- 便于功能扩展
- 降低修改风险

### 5.3 维护优势
- 职责清晰，易于理解
- 便于代码维护
- 降低耦合度

## 六、实施计划

### 6.1 第一阶段：定义接口
- 为关键组件定义接口
- 确保接口职责单一
- 编写接口文档

### 6.2 第二阶段：实现接口
- 实现每个接口
- 确保实现符合接口定义
- 添加单元测试

### 6.3 第三阶段：重构调用方
- 修改调用方使用接口
- 移除对实现类的依赖
- 验证功能正确性

### 6.4 第四阶段：验证
- 运行所有测试
- 性能测试
- 代码审查

## 七、优先级

1. **高优先级**: SkillManager (功能最复杂，影响最大)
2. **高优先级**: TaskManager (核心功能，使用频繁)
3. **中优先级**: ConsensusManager (Swarm 核心功能)
4. **中优先级**: WorkflowManager (工作流核心功能)
5. **低优先级**: ToolManager (工具管理，相对简单)

## 八、版本历史

| 版本 | 日期 | 作者 | 说明 |
|------|------|------|------|
| 1.0 | 2026-03-15 | WoAgent Team | 初始版本，定义接口抽象方案 |
