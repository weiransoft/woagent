# Tool 模块职责边界文档

## 文档版本：1.0
## 更新日期：2026-03-15

## 一、概述

本文档明确 WoAgent 项目中 tool 模块各组件的职责边界，避免功能重复和职责混乱。

## 二、核心组件职责

### 2.1 ToolRegistry vs ToolManager

#### ToolRegistry (业务层工具注册表)

**位置**: `woagent-business/src/main/java/com/weiransoft/woagent/business/tools/ToolRegistry.java`

**职责**:
- ✅ **业务工具管理**: 管理业务模块 (woagent-business) 中的工具
- ✅ **工具发现**: 提供工具查询、分类索引等功能
- ✅ **工具生命周期**: 支持工具的注册、注销、状态管理
- ✅ **工具元数据**: 维护工具的详细信息 (名称、类别、版本、参数等)
- ✅ **响应式 API**: 提供 Mono/Flux 响应式接口

**使用场景**:
- 业务工具 (TaskManagementTool, MemoryManagerTool 等) 的注册
- 根据工具名称或类别查询工具
- 工具列表展示和发现
- 工具版本管理

**索引方式**:
- 按工具名称索引 (`tools: Map<String, Tool>`)
- 按类别索引 (`categoryIndex: Map<String, Set<String>>`)

**示例**:
```java
// 注册业务工具
toolRegistry.register(taskManagementTool).subscribe();

// 查询工具
toolRegistry.getTool("task_management").subscribe();

// 按类别查询
toolRegistry.getToolsByCategory("memory").subscribe();
```

---

#### ToolManager (插件层工具管理器)

**位置**: `woagent-plugins/src/main/java/com/weiransoft/woagent/plugins/tools/ToolManager.java`

**职责**:
- ✅ **插件工具管理**: 管理插件模块 (woagent-plugins) 中的工具
- ✅ **简单注册**: 提供简单的工具注册功能
- ✅ **工具获取**: 根据工具 ID 获取工具实例
- ✅ **类型过滤**: 支持按工具类型过滤

**使用场景**:
- 插件工具 (FileTool, HttpTool, SystemCommandTool) 的注册
- 简单的工具查询
- 插件工具的加载和卸载

**索引方式**:
- 按工具 ID 索引 (`tools: Map<String, Tool>`)

**示例**:
```java
// 注册插件工具
toolManager.registerTool(fileTool).subscribe();

// 获取工具
toolManager.getTool("file_tool").subscribe();

// 按类型获取
toolManager.getToolsByType("file").subscribe();
```

---

#### 职责边界对比表

| 特性 | ToolRegistry | ToolManager |
|------|--------------|-------------|
| **所属模块** | woagent-business | woagent-plugins |
| **管理对象** | 业务工具 | 插件工具 |
| **索引方式** | 名称 + 类别 | ID |
| **API 风格** | 响应式 (Mono/Flux) | 响应式 (Mono) |
| **功能复杂度** | 高 (完整生命周期管理) | 低 (简单注册管理) |
| **分类索引** | ✅ 支持 | ❌ 不支持 |
| **工具发现** | ✅ 支持 | ❌ 基础支持 |
| **使用场景** | 业务工具管理 | 插件工具管理 |

---

### 2.2 ToolAutoRegistrar vs ToolRegistrar

#### ToolAutoRegistrar (注解扫描注册器)

**位置**: `woagent-business/src/main/java/com/weiransoft/woagent/business/tools/annotation/ToolAutoRegistrar.java`

**职责**:
- ✅ **注解扫描**: 扫描带有 `@RegisterTool` 注解的工具类
- ✅ **自动注册**: 在 Spring 容器初始化时自动注册工具
- ✅ **Bean 后处理**: 使用 BeanPostProcessor 机制
- ✅ **批量注册**: 支持批量扫描和注册

**注册机制**:
```java
@Component
public class ToolAutoRegistrar implements BeanPostProcessor, ApplicationContextAware {
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof Tool) {
            RegisterTool annotation = AnnotationUtils.findAnnotation(
                bean.getClass(), RegisterTool.class);
            if (annotation != null) {
                registerTool((Tool) bean, annotation);
            }
        }
        return bean;
    }
}
```

**使用场景**:
- ✅ 业务工具的自动注册
- ✅ 基于注解的声明式注册
- ✅ Spring 容器管理的工具

**示例**:
```java
@Component
@RegisterTool(
    name = "task_management",
    description = "任务管理工具",
    category = "task",
    version = "1.0.0"
)
public class TaskManagementTool implements Tool {
    // ...
}
```

---

#### ToolRegistrar (初始化注册器)

**位置**: `woagent-plugins/src/main/java/com/weiransoft/woagent/plugins/tools/ToolRegistrar.java`

**职责**:
- ✅ **初始化注册**: 在系统启动时注册插件工具
- ✅ **手动注册**: 通过代码手动创建和注册工具
- ✅ **InitializingBean**: 使用 Spring 的 InitializingBean 接口

**注册机制**:
```java
@Component
public class ToolRegistrar implements InitializingBean {
    @Override
    public void afterPropertiesSet() {
        registerTools();
    }
    
    private void registerTools() {
        FileTool fileTool = new FileTool();
        toolManager.registerTool(fileTool).subscribe();
        
        HttpTool httpTool = new HttpTool();
        toolManager.registerTool(httpTool).subscribe();
    }
}
```

**使用场景**:
- ✅ 插件工具的初始化注册
- ✅ 需要手动配置的工具
- ✅ 非 Spring 容器管理的工具

**示例**:
```java
@Component
public class ToolRegistrar implements InitializingBean {
    @Override
    public void afterPropertiesSet() {
        // 手动创建并注册插件工具
        toolManager.registerTool(new FileTool()).subscribe();
        toolManager.registerTool(new HttpTool()).subscribe();
    }
}
```

---

#### 注册方式对比表

| 特性 | ToolAutoRegistrar | ToolRegistrar |
|------|-------------------|---------------|
| **注册机制** | BeanPostProcessor | InitializingBean |
| **注册方式** | 注解扫描 | 手动代码 |
| **使用注解** | @RegisterTool | 无 |
| **管理模块** | business | plugins |
| **注册目标** | ToolRegistry | ToolManager |
| **适用场景** | Spring 管理的 Bean | 手动创建的对象 |
| **配置灵活性** | 中 (注解配置) | 高 (代码配置) |
| **自动化程度** | 高 | 中 |

---

## 三、工具分类和归属

### 3.1 业务工具 (注册到 ToolRegistry)

**位置**: `woagent-business/src/main/java/com/weiransoft/woagent/business/tools/`

| 工具类 | 注册名称 | 类别 | 注册方式 |
|--------|----------|------|----------|
| TaskManagementTool | task_management | task | @RegisterTool |
| TaskProcessingTool | task_process | task | @RegisterTool |
| MemoryManagerTool | memory_manager | memory | @RegisterTool |
| MemoryHygieneTool | memory_hygiene | memory | @RegisterTool |
| MemoryAssociationTool | memory_association | memory | @RegisterTool |
| MemoryClassificationTool | memory_classification | memory | @RegisterTool |
| CreateSwarmTool | create_swarm | swarm | @RegisterTool |
| AddAgentToSwarmTool | add_agent_to_swarm | swarm | @RegisterTool |
| SwarmChatTool | swarm_chat | swarm | @RegisterTool |
| SpawnSubagentTool | spawn_subagent | swarm | @RegisterTool |
| CreateWorkflowTool | create_workflow | workflow | @RegisterTool |
| GetWorkflowStatusTool | get_workflow_status | workflow | @RegisterTool |
| ExecuteWorkflowPhaseTool | execute_workflow_phase | workflow | @RegisterTool |
| PlanGeneratorTool | plan_generator | workflow | @RegisterTool |
| TaskAnalyzerTool | task_analyzer | workflow | @RegisterTool |
| TaskPublisherTool | task_publisher | workflow | @RegisterTool |
| TeamCoordinatorTool | team_coordinator | workflow | @RegisterTool |
| DependencyAnalyzerTool | dependency_analyzer | workflow | @RegisterTool |
| BossApproverTool | boss_approver | workflow | @RegisterTool |
| ResultFeedbackTool | result_feedback | workflow | @RegisterTool |
| GitTool | git | other | @RegisterTool |
| RuleTool | rule | other | @RegisterTool |
| ObservabilityQueryTool | observability_query | other | @RegisterTool |
| FileReadTool | file_read | builtin | @RegisterTool |
| FileWriteTool | file_write | builtin | @RegisterTool |
| ShellTool | shell | builtin | @RegisterTool |

**特点**:
- ✅ 都是 Spring Bean (@Component)
- ✅ 使用 @RegisterTool 注解
- ✅ 由 ToolAutoRegistrar 自动扫描注册
- ✅ 注册到 ToolRegistry

---

### 3.2 插件工具 (注册到 ToolManager)

**位置**: `woagent-plugins/src/main/java/com/weiransoft/woagent/plugins/tools/implementations/`

| 工具类 | 注册名称 | 类别 | 注册方式 |
|--------|----------|------|----------|
| FileTool | file_tool | file | 手动注册 |
| HttpTool | http_tool | http | 手动注册 |
| SystemCommandTool | system_command | system | 手动注册 |

**特点**:
- ✅ 不是 Spring Bean (无 @Component)
- ✅ 由 ToolRegistrar 手动创建和注册
- ✅ 注册到 ToolManager

---

### 3.3 工具重复问题分析

#### FileTool vs FileReadTool/FileWriteTool

**问题**: plugins 模块有 FileTool，business 模块有 FileReadTool 和 FileWriteTool

**分析**:
- **FileTool** (plugins): 提供通用的文件操作 (读、写、创建、删除、列表)
- **FileReadTool** (business): 专注于文件读取，包含安全防护机制
- **FileWriteTool** (business): 专注于文件写入，包含安全防护机制

**区别**:
1. **功能范围**:
   - FileTool: 多功能合一 (读、写、创建、删除、列表)
   - FileReadTool: 单一功能 (只读)
   - FileWriteTool: 单一功能 (只写)

2. **安全机制**:
   - FileTool: 基础安全检查
   - FileReadTool/FileWriteTool: 完善的安全机制 (路径遍历防护、允许目录限制、文件大小限制、符号链接检查)

3. **使用场景**:
   - FileTool: 插件层，提供基础文件操作能力
   - FileReadTool/FileWriteTool: 业务层，提供安全的文件操作

**建议**: ⏳ 待优化
- 方案 1: 合并 FileTool 到 business 模块，统一使用 FileReadTool 和 FileWriteTool
- 方案 2: 保持现状，在文档中说明两者的使用场景
- 方案 3: FileTool 作为底层实现，FileReadTool/FileWriteTool 作为高层封装

---

## 四、工具注册流程

### 4.1 业务工具注册流程 (ToolAutoRegistrar)

```
Spring 容器启动
  ↓
创建 Bean 实例
  ↓
BeanPostProcessor.postProcessAfterInitialization()
  ↓
检查是否有 @RegisterTool 注解
  ↓
有注解 → 提取注解信息
  ↓
调用 ToolRegistry.register()
  ↓
注册到 tools 映射
  ↓
更新 categoryIndex 索引
  ↓
完成注册
```

**时序图**:
```
Spring Container  ToolAutoRegistrar  ToolRegistry
       |                 |                |
       |--create Bean--> |                |
       |                 |                |
       |--postProcess-->|                |
       |                 |                |
       |                 |--check @RegisterTool
       |                 |                |
       |                 |--register()--> |
       |                 |                |--put(tools)
       |                 |                |--update(categoryIndex)
       |                 |                |
       |<----------------|<---------------|
```

---

### 4.2 插件工具注册流程 (ToolRegistrar)

```
Spring 容器启动
  ↓
创建 ToolRegistrar 实例
  ↓
调用 afterPropertiesSet()
  ↓
调用 registerTools()
  ↓
创建插件工具实例 (new FileTool())
  ↓
调用 ToolManager.registerTool()
  ↓
注册到 tools 映射
  ↓
完成注册
```

**时序图**:
```
Spring Container  ToolRegistrar  ToolManager
       |               |              |
       |--create------>|              |
       |               |              |
       |--afterProps-->|              |
       |               |              |
       |               |--new FileTool()
       |               |              |
       |               |--register()->|
       |               |              |--put(tools)
       |               |              |
       |<--------------|<-------------|
```

---

## 五、防止重复注册机制

### 5.1 ToolRegistry 的防重机制

```java
public Mono<Boolean> register(Tool tool) {
    return Mono.fromCallable(() -> {
        // 检查是否已存在
        if (tools.containsKey(name)) {
            logger.debug("工具已存在，跳过注册：{}", name);
            return false; // 已存在，返回 false
        }
        
        // 注册工具
        tools.put(name, tool);
        // ...
        return true;
    });
}
```

**机制**:
- ✅ 注册前检查工具名称是否已存在
- ✅ 如果已存在，跳过注册并返回 false
- ✅ 记录日志，便于调试

---

### 5.2 ToolAutoRegistrar 的防重机制

```java
private void registerTool(Tool tool, RegisterTool annotation) {
    // 先检查工具是否已注册
    if (toolRegistry.exists(tool.getName()).block()) {
        logger.debug("工具已注册，跳过：{}", tool.getName());
        return;
    }
    
    // 注册工具到注册表
    toolRegistry.register(tool).block();
}
```

**机制**:
- ✅ 注册前调用 toolRegistry.exists() 检查
- ✅ 如果已注册，直接跳过
- ✅ 双重检查 (ToolRegistry 也有检查)

---

### 5.3 重复注册场景分析

#### 场景 1: 同一个工具类被多次扫描
- **可能性**: ❌ 不可能
- **原因**: Spring 容器中的 Bean 是单例的，不会被多次创建
- **防护**: ToolAutoRegistrar 只处理一次 postProcessAfterInitialization

#### 场景 2: 工具名称相同但类不同
- **可能性**: ⚠️ 可能 (如果开发者疏忽)
- **防护**: ToolRegistry.register() 会检查名称，已存在则跳过
- **建议**: 使用唯一命名规范，如 `模块_功能` (task_management)

#### 场景 3: 同时注册到 ToolRegistry 和 ToolManager
- **可能性**: ⚠️ 可能 (如果工具同时被两种机制扫描)
- **防护**: 
  - 业务工具使用 @Component + @RegisterTool，只被 ToolAutoRegistrar 扫描
  - 插件工具手动创建，只被 ToolRegistrar 注册
- **建议**: 明确工具归属，不要混用

---

## 六、最佳实践

### 6.1 工具开发指南

#### 开发业务工具
```java
@Component
@RegisterTool(
    name = "my_tool",
    description = "我的工具",
    category = "custom",
    version = "1.0.0"
)
public class MyTool implements Tool {
    // 实现 Tool 接口
}
```

**要点**:
- ✅ 添加 @Component 注解
- ✅ 添加 @RegisterTool 注解
- ✅ 实现 Tool 接口
- ✅ 使用唯一的工具名称

---

#### 开发插件工具
```java
public class MyPluginTool extends BaseTool {
    public MyPluginTool() {
        super("my_plugin_tool", "插件工具", "plugin", "描述", parameters);
    }
    
    @Override
    public Mono<ToolResult> execute(ToolExecutionContext context) {
        // 实现执行逻辑
    }
}

// 在 ToolRegistrar 中注册
@Component
public class ToolRegistrar implements InitializingBean {
    @Override
    public void afterPropertiesSet() {
        toolManager.registerTool(new MyPluginTool()).subscribe();
    }
}
```

**要点**:
- ✅ 继承 BaseTool
- ✅ 在 ToolRegistrar 中手动注册
- ✅ 不要添加 @Component 注解

---

### 6.2 命名规范

#### 工具名称命名
- **格式**: `[模块]_[功能]`
- **示例**:
  - ✅ `task_management`
  - ✅ `memory_hygiene`
  - ✅ `create_swarm`
  - ❌ `tool1` (不清晰)
  - ❌ `myTool` (驼峰命名，不推荐)

#### 工具类别命名
- **推荐使用**:
  - `builtin` - 内置工具
  - `memory` - 记忆工具
  - `task` - 任务工具
  - `workflow` - 工作流工具
  - `swarm` - Swarm 工具
  - `git` - Git 工具
  - `observability` - 可观测性工具
  - `rule` - 规则工具
  - `plugin` - 插件工具

---

### 6.3 注册选择指南

**选择 ToolRegistry 还是 ToolManager?**

```
是否需要 Spring 容器管理？
  ├─ 是 → 使用 ToolRegistry (业务工具)
  │        - 添加 @Component
  │        - 添加 @RegisterTool
  │        - 由 ToolAutoRegistrar 自动注册
  │
  └─ 否 → 使用 ToolManager (插件工具)
           - 继承 BaseTool
           - 在 ToolRegistrar 中手动注册
```

**选择 @RegisterTool 还是 ToolRegistrar?**

```
工具是否是 Spring Bean?
  ├─ 是 → 使用 @RegisterTool 注解
  │        - 自动扫描注册
  │        - 声明式配置
  │
  └─ 否 → 使用 ToolRegistrar 手动注册
           - 手动创建实例
           - 代码式配置
```

---

## 七、架构决策记录

### 7.1 为什么需要两个注册表？

**决策**: 保留 ToolRegistry 和 ToolManager 两个注册表

**原因**:
1. **模块分离**: business 和 plugins 模块职责不同
2. **生命周期不同**: 业务工具由 Spring 管理，插件工具手动管理
3. **功能需求不同**: 
   - ToolRegistry 需要完整的生命周期管理和分类索引
   - ToolManager 只需要简单的注册和查询

**权衡**:
- ✅ 优点：模块边界清晰，职责分离
- ⚠️ 缺点：增加了一定的复杂性

---

### 7.2 为什么需要两种注册方式？

**决策**: 保留 ToolAutoRegistrar (注解扫描) 和 ToolRegistrar (手动注册)

**原因**:
1. **灵活性**: 不同场景需要不同的注册方式
2. **便利性**: 注解扫描更便利，手动注册更灵活
3. **兼容性**: 支持 Spring 管理和非 Spring 管理的工具

**权衡**:
- ✅ 优点：灵活，适应不同场景
- ⚠️ 缺点：需要理解两种机制的区别

---

### 7.3 如何处理重复的工具功能？

**决策**: 对于 FileTool vs FileReadTool/FileWriteTool，保持现状

**原因**:
1. **功能定位不同**: 
   - FileTool: 插件层，通用文件操作
   - FileReadTool/FileWriteTool: 业务层，安全文件操作
2. **安全级别不同**: 业务层工具包含更完善的安全机制
3. **使用场景不同**: 插件工具供内部使用，业务工具供 Agent 使用

**后续优化**:
- ⏳ 在文档中明确说明使用场景
- ⏳ 考虑在 FileTool 中添加安全警告
- ⏳ 未来可能合并或重构

---

## 八、总结

### 8.1 职责边界总结

| 组件 | 职责 | 使用场景 | 注册方式 |
|------|------|----------|----------|
| **ToolRegistry** | 业务工具管理 | 业务工具 | ToolAutoRegistrar |
| **ToolManager** | 插件工具管理 | 插件工具 | ToolRegistrar |
| **ToolAutoRegistrar** | 注解扫描注册 | Spring Bean | @RegisterTool |
| **ToolRegistrar** | 手动注册 | 非 Spring Bean | 代码注册 |

### 8.2 关键要点

1. ✅ **ToolRegistry** 管理业务工具，**ToolManager** 管理插件工具
2. ✅ **ToolAutoRegistrar** 使用注解扫描，**ToolRegistrar** 使用手动注册
3. ✅ 业务工具使用 @Component + @RegisterTool
4. ✅ 插件工具继承 BaseTool 并手动注册
5. ✅ 有防重机制，避免重复注册
6. ⚠️ FileTool 和 FileReadTool/FileWriteTool 功能相似但定位不同

### 8.3 后续优化建议

1. ⏳ 明确 FileTool 和 FileReadTool/FileWriteTool 的使用场景
2. ⏳ 考虑是否需要合并或重构重复的工具
3. ⏳ 完善工具命名规范和文档
4. ⏳ 添加工具注册和发现的监控

---

**文档版本**: 1.0  
**更新日期**: 2026-03-15  
**维护人**: 架构师 Agent  
**状态**: ✅ 已批准
