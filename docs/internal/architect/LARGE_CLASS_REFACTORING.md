# 类职责过大重构方案

## 一、概述

本文档定义了 WoAgent 项目中类职责过大的问题和重构方案，确保代码符合单一职责原则。

## 二、问题分析

### 2.1 问题类列表

| 类名 | 行数 | 问题描述 |
|------|------|----------|
| SkillManager | 925 | 职责过多，包含技能管理、缓存、搜索、推荐等多个功能 |
| TaskManager | 500 | 职责过多，包含任务创建、调度、状态管理、依赖处理等多个功能 |
| ConsensusManager | 431 | 职责过多，包含共识机制、投票、状态跟踪等多个功能 |
| WorkflowEngine | 195 | 职责适中，但可以进一步优化 |

### 2.2 问题影响

- **维护成本高**: 类越大，修改风险越高
- **测试困难**: 无法独立测试各个功能
- **理解成本高**: 新开发者难以快速理解类的职责
- **扩展性差**: 新功能添加困难

## 三、重构方案

### 3.1 SkillManager 重构方案

#### 3.1.1 当前职责
- 技能注册和发现
- 技能缓存管理
- 技能搜索
- 技能推荐
- 技能评估
- 技能统计

#### 3.1.2 重构方案

**方案 A: 按功能拆分 (推荐)**

```
SkillManager (协调器)
├── SkillRegistry (技能注册)
├── SkillCacheManager (技能缓存)
├── SkillSearchService (技能搜索)
├── SkillRecommendationService (技能推荐)
├── SkillEvaluationService (技能评估)
└── SkillStatisticsService (技能统计)
```

**方案 B: 按领域拆分**

```
SkillManager (协调器)
├── SkillDomainService (领域服务)
│   ├── SkillLifecycleService (生命周期)
│   ├── SkillDiscoveryService (发现)
│   └── SkillIntegrationService (集成)
└── SkillQueryService (查询服务)
    ├── SkillSearchService (搜索)
    ├── SkillRecommendationService (推荐)
    └── SkillStatisticsService (统计)
```

#### 3.1.3 推荐方案

采用**方案 A**，理由:
- 职责清晰，易于理解
- 便于单元测试
- 便于独立扩展
- 符合单一职责原则

### 3.2 TaskManager 重构方案

#### 3.2.1 当前职责
- 任务创建和初始化
- 任务调度
- 任务状态管理
- 任务依赖处理
- 任务执行
- 任务结果处理

#### 3.2.2 重构方案

```
TaskManager (协调器)
├── TaskCreationService (任务创建)
├── TaskSchedulingService (任务调度)
├── TaskStatusService (状态管理)
├── TaskDependencyService (依赖处理)
├── TaskExecutionService (任务执行)
└── TaskResultService (结果处理)
```

### 3.3 ConsensusManager 重构方案

#### 3.3.1 当前职责
- 共识机制
- 投票管理
- 状态跟踪
- 决策执行

#### 3.3.2 重构方案

```
ConsensusManager (协调器)
├── ConsensusProtocolService (共识协议)
├── VotingService (投票管理)
├── ConsensusStateService (状态跟踪)
└── DecisionExecutionService (决策执行)
```

## 四、重构步骤

### 4.1 第一阶段：创建接口层

1. 为每个子服务定义接口
2. 定义统一的 Manager 接口
3. 确保接口职责单一

### 4.2 第二阶段：实现子服务

1. 实现每个子服务
2. 确保子服务职责单一
3. 添加单元测试

### 4.3 第三阶段：重构 Manager

1. 修改 Manager 为协调器
2. 注入子服务
3. 移除重复代码

### 4.4 第四阶段：验证

1. 运行所有测试
2. 性能测试
3. 代码审查

## 五、重构风险

### 5.1 风险点

- **接口变更**: 可能影响调用方
- **测试覆盖**: 需要确保测试覆盖
- **性能影响**: 需要验证性能

### 5.2 缓解措施

- 保持接口向后兼容
- 逐步重构，先实现后修改
- 充分的测试覆盖
- 性能测试验证

## 六、优先级

1. **高优先级**: SkillManager (925 行，功能最复杂)
2. **中优先级**: TaskManager (500 行，功能较多)
3. **低优先级**: ConsensusManager (431 行，功能适中)

## 七、版本历史

| 版本 | 日期 | 作者 | 说明 |
|------|------|------|------|
| 1.0 | 2026-03-15 | WoAgent Team | 初始版本，定义重构方案 |
