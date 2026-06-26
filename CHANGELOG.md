# WoAgent 项目变更日志

## [1.0.0-SNAPSHOT] - 2026-02-28

### 新增功能

#### 规则系统
- 实现统一规则实体（RuleEntity.java），支持用户、项目、团队三个层级的规则管理
- 实现规则仓储（RuleRepository.java），提供规则数据访问功能
- 实现规则工具（RuleTool.java），提供规则创建、查询、启用/禁用等工具接口
- 实现规则生成器（RuleGenerator.java），支持从经验、知识和记忆生成规则
- 实现规则选择器（RuleSelector.java），支持根据场景标签动态选择规则
- 实现规则管理器（RuleManager.java），提供规则的创建、更新、删除和查询功能
- 实现规则引擎（RuleEngine.java），提供规则的执行和评估功能
- 实现规则数据库存储和内存缓存机制
- 实现场景标签支持和动态注入机制
- 实现单元测试（RuleEntityTest），覆盖规则实体的所有核心功能

#### 工具系统
- 实现工具自动注册机制（@RegisterTool 注解）
- 实现工具执行器（ToolExecutor.java）
- 实现工具权限管理（ToolPermissionManager.java）
- 实现智能工具管理器（SmartToolManager.java）

#### 记忆系统
- 实现记忆管理工具（MemoryManagerTool.java）
- 实现记忆分类工具（MemoryClassificationTool.java）
- 实现记忆关联工具（MemoryAssociationTool.java）
- 实现记忆卫生工具（MemoryHygieneTool.java）

#### 任务和工作流
- 实现任务管理工具（TaskManagementTool.java）
- 实现工作流工具（WorkflowTool.java）
- 实现智能体群组工具（CreateSwarmTool.java）

### 修复问题

- 修复 RuleGenerator 中 ConnectorInput 方法调用错误
- 修复 RuleGenerator 中 LLMService infer 方法调用错误
- 修复 RuleTest 中规则 ID 为 null 的问题
- 修复 RuleAdder 中 JPA 注解缺失问题
- 修复 RuleEntity 中数据库约束错误

### 改进

- 优化规则系统架构，统一三个层级规则为单一实体
- 简化规则存储机制，采用数据库加内存缓存方式
- 改进规则选择逻辑，支持基于场景标签的动态选择

### 已知问题

无
