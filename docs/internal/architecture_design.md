# WoAgent 架构设计文档

## 1. 系统架构概览

WoAgent 采用模块化、分层架构设计，基于 Spring Boot 3.3.4 和 Spring WebFlux 构建，支持异步非阻塞处理。系统分为核心层、业务层、接口层和应用层，各层职责明确，边界清晰。

### 1.1 架构图

```mermaid
flowchart TD
    subgraph 应用层
        App[WoAgentApplication]
        Initializer[DataInitializer]
    end

    subgraph 接口层
        API[API接口]
        Channels[多渠道适配器]
    end

    subgraph 业务层
        Business[业务逻辑]
        Workflow[工作流引擎]
        Swarm[集群管理]
        Task[任务管理]
        Skill[技能管理]
    end

    subgraph 核心层
        Agent[代理管理]
        Memory[记忆系统]
        Context[上下文管理]
        LLM[LLM服务]
        Security[安全管理]
        Observability[可观测性]
    end

    subgraph 基础设施层
        DB[数据库]
        Cache[缓存]
        MessageQueue[消息队列]
        ExternalServices[外部服务]
    end

    App --> Initializer
    App --> API
    App --> Channels

    API --> Business
    Channels --> Business

    Business --> Workflow
    Business --> Swarm
    Business --> Task
    Business --> Skill

    Business --> Agent
    Business --> Memory
    Business --> Context
    Business --> LLM
    Business --> Security
    Business --> Observability

    Agent --> DB
    Memory --> DB
    Context --> DB
    Task --> DB
    Skill --> DB
    Workflow --> DB
    Swarm --> DB

    Memory --> Cache
    Agent --> MessageQueue
    Task --> MessageQueue

    LLM --> ExternalServices
```

## 2. 模块划分

### 2.1 核心模块

#### 2.1.1 woagent-core
核心功能实现模块，包含系统的基础组件和核心功能。

- **agent**：代理管理，包括代理创建、配置和状态管理
- **channels**：多渠道支持，包括各种渠道适配器
- **context**：上下文管理，处理代理执行上下文
- **memory**：记忆系统，管理代理的记忆和知识
- **llm**：LLM服务，集成各种AI模型
- **security**：安全管理，处理认证和授权
- **observability**：可观测性，包括监控和日志
- **config**：配置管理，处理系统配置
- **database**：数据库管理，处理数据存储

#### 2.1.2 woagent-business
业务逻辑实现模块，包含业务流程和规则。

- **assistant**：智能助手，处理用户交互和任务执行
- **task**：任务管理，处理任务创建、分配和执行
- **workflow**：工作流管理，定义和执行工作流程
- **swarm**：集群管理，处理多代理协作
- **skill**：技能管理，管理代理的技能和工具
- **collaboration**：协作管理，处理代理间的协作
- **mcp**：消息控制协议，处理代理间通信

#### 2.1.3 woagent-common
公共组件模块，包含系统共享的工具和组件。

- **util**：工具类
- **exception**：异常处理
- **constants**：常量定义
- **annotation**：自定义注解

#### 2.1.4 woagent-plugins
插件系统模块（当前为骨架模块，仅包含 `pom.xml`，尚无 Java 源码）。计划支持通过插件扩展系统功能，规划以下子模块：

- **plugin-api**：插件 API 定义
- **plugin-registry**：插件注册和管理
- **built-in-plugins**：内置插件

> **现状说明**：截至 2026-06-12，该模块未填充源代码，依赖关系已配置（依赖 `woagent-core`）。如有插件化需求，请直接使用 `woagent-core` 的 `cache/CacheService`、`plugin/PluginRegistry` 等接口能力。

#### 2.1.5 woagent-interface
接口定义模块，定义系统的外部接口。

- **api**：API接口定义
- **dto**：数据传输对象
- **service**：服务接口

#### 2.1.6 woagent-app
应用入口模块，包含应用启动和配置。

- **config**：应用配置
- **initializer**：数据初始化
- **WoAgentApplication**：应用主类

## 3. 技术栈

### 3.1 后端技术

| 技术 | 版本 | 用途 | 来源 |
|------|------|------|------|
| Java | 21 | 开发语言 | pom.xml:29 |
| Spring Boot | 3.3.4 | 应用框架 | pom.xml:32 |
| Spring WebFlux | 3.3.4 | 响应式Web框架 | pom.xml:33 |
| Spring Security | 6.3.3 | 安全框架 | pom.xml:40 |
| JPA | - | ORM框架 | pom.xml:74 |
| R2DBC | - | 响应式数据库访问 | pom.xml:80 |
| SQLite | - | 默认数据库 | pom.xml:106 |
| PostgreSQL | - | 可选数据库 | pom.xml:124 |
| Redis | - | 缓存 | pom.xml:142 |
| Caffeine | - | 本地缓存 | pom.xml:154 |
| Quartz | 2.3.2 | 任务调度 | pom.xml:41 |
| Micrometer | - | 指标监控 | pom.xml:166 |
| OpenTelemetry | - | 分布式追踪 | pom.xml:172 |
| Resilience4j | 2.1.0 | 容错库 | pom.xml:68, 254 |

### 3.2 AI模型集成

| 模型 | 用途 | 来源 |
|------|------|------|
| OpenAI | AI模型服务 | pom.xml:92 |
| Ollama | 本地AI模型 | pom.xml:99 |
| Alibaba DashScope | AI模型服务 | pom.xml:22 |

### 3.3 工具集成

| 工具 | 用途 | 来源 |
|------|------|------|
| FileReadTool | 文件读取 | woagent-business/src/main/java/com/weiransoft/woagent/business/tools/builtin/FileReadTool.java |
| FileWriteTool | 文件写入 | woagent-business/src/main/java/com/weiransoft/woagent/business/tools/builtin/FileWriteTool.java |
| ShellTool | Shell命令执行 | woagent-business/src/main/java/com/weiransoft/woagent/business/tools/builtin/ShellTool.java |
| GitTool | Git操作 | woagent-business/src/main/java/com/weiransoft/woagent/business/tools/git/GitTool.java |

## 4. 核心流程

### 4.1 请求处理流程

1. **请求接收**：通过不同渠道接收用户请求
2. **渠道适配**：渠道适配器将请求转换为统一格式
3. **意图识别**：分析请求意图和任务类型
4. **代理选择**：根据请求类型选择合适的代理
5. **上下文构建**：构建代理执行上下文
6. **任务执行**：代理执行任务并处理结果
7. **结果返回**：将执行结果返回给用户

### 4.2 任务处理流程

1. **任务创建**：用户或系统创建任务
2. **任务分解**：将复杂任务分解为子任务
3. **任务分配**：将任务分配给合适的代理
4. **任务执行**：代理执行任务并更新状态
5. **任务监控**：监控任务执行进度和状态
6. **任务完成**：任务执行完成并通知相关方
7. **任务归档**：任务被归档到历史记录

### 4.3 协作流程

1. **协作初始化**：创建协作任务和代理组
2. **任务分解**：将复杂任务分解为子任务
3. **任务分配**：将子任务分配给不同的代理
4. **并行执行**：多个代理并行执行子任务
5. **状态同步**：同步代理执行状态和结果
6. **共识达成**：通过投票等方式达成协作共识
7. **结果汇总**：汇总子任务结果并生成最终结果

### 4.4 记忆管理流程

1. **记忆存储**：将信息存储到记忆系统
2. **记忆 chunking**：将长文本分割成小的chunk
3. **记忆嵌入**：生成记忆的向量表示
4. **记忆检索**：基于语义相似性检索相关记忆
5. **记忆更新**：更新和维护记忆
6. **记忆卫生**：管理和优化记忆存储

## 5. 关键组件设计

### 5.1 代理管理

#### 5.1.1 AgentManager
- **功能**：管理代理的生命周期和状态
- **核心方法**：创建代理、获取代理、更新代理状态
- **实现**：`com.weiransoft.woagent.core.agent.AgentManager`

#### 5.1.2 Agent
- **功能**：智能代理的核心实现
- **核心属性**：代理ID、名称、配置、状态
- **实现**：`com.weiransoft.woagent.core.agent.Agent`

### 5.2 多渠道支持

#### 5.2.1 ChannelManager
- **功能**：管理所有渠道适配器
- **核心方法**：注册渠道、获取渠道、发送消息
- **实现**：`com.weiransoft.woagent.core.channels.ChannelManager`

#### 5.2.2 Channel
- **功能**：渠道适配器的抽象接口
- **核心方法**：发送消息、接收消息、关闭渠道
- **实现**：`com.weiransoft.woagent.core.channels.Channel`

### 5.3 记忆系统

#### 5.3.1 MemoryManager
- **功能**：管理代理的记忆和知识
- **核心方法**：存储记忆、检索记忆、更新记忆
- **实现**：`com.weiransoft.woagent.core.memory.MemoryManager`

#### 5.3.2 MemoryStore
- **功能**：记忆的持久化存储
- **核心方法**：保存记忆、加载记忆、删除记忆
- **实现**：`com.weiransoft.woagent.core.memory.store.MemoryStore`

### 5.4 任务管理

#### 5.4.1 TaskManager
- **功能**：管理任务的生命周期
- **核心方法**：创建任务、分配任务、跟踪任务状态
- **实现**：`com.weiransoft.woagent.business.task.TaskManager`

#### 5.4.2 TaskExecutor
- **功能**：执行具体任务
- **核心方法**：执行任务、处理任务结果
- **实现**：`com.weiransoft.woagent.business.task.TaskExecutor`

### 5.5 协作系统

#### 5.5.1 SwarmManager
- **功能**：管理多代理协作
- **核心方法**：创建集群、添加代理、执行协作任务
- **实现**：`com.weiransoft.woagent.business.swarm.SwarmManager`

#### 5.5.2 ConsensusManager
- **功能**：管理协作共识
- **核心方法**：发起投票、统计投票、达成共识
- **实现**：`com.weiransoft.woagent.business.swarm.ConsensusManager`

### 5.6 工作流管理

#### 5.6.1 WorkflowEngine
- **功能**：执行工作流程
- **核心方法**：启动工作流、执行工作流节点、处理工作流状态
- **实现**：`com.weiransoft.woagent.business.workflow.WorkflowEngine`

#### 5.6.2 WorkflowManager
- **功能**：管理工作流定义和实例
- **核心方法**：创建工作流、部署工作流、监控工作流状态
- **实现**：`com.weiransoft.woagent.business.workflow.WorkflowManager`

### 5.7 安全管理

#### 5.7.1 SecurityManager
- **功能**：管理系统安全
- **核心方法**：认证用户、授权访问、检测安全威胁
- **实现**：`com.weiransoft.woagent.core.security.SecurityManager`

#### 5.7.2 PermissionManager
- **功能**：管理权限
- **核心方法**：检查权限、授予权限、撤销权限
- **实现**：`com.weiransoft.woagent.core.security.PermissionManager`

### 5.8 可观测性

#### 5.8.1 MetricsService
- **功能**：收集和管理系统指标
- **核心方法**：记录指标、查询指标、导出指标
- **实现**：`com.weiransoft.woagent.core.observability.MetricsService`

#### 5.8.2 TraceManager
- **功能**：管理分布式追踪
- **核心方法**：创建追踪、记录 spans、查询追踪
- **实现**：`com.weiransoft.woagent.core.observability.trace.TraceManager`

## 6. 数据模型设计

### 6.1 核心实体

#### 6.1.1 Agent
- **表名**：`agent`
- **字段**：
  - `id`：代理ID
  - `name`：代理名称
  - `description`：代理描述
  - `config`：代理配置
  - `status`：代理状态
  - `created_at`：创建时间
  - `updated_at`：更新时间

#### 6.1.2 Task
- **表名**：`task`
- **字段**：
  - `id`：任务ID
  - `name`：任务名称
  - `description`：任务描述
  - `status`：任务状态
  - `priority`：任务优先级
  - `agent_id`：分配的代理ID
  - `created_at`：创建时间
  - `updated_at`：更新时间
  - `completed_at`：完成时间

#### 6.1.3 Memory
- **表名**：`memory`
- **字段**：
  - `id`：记忆ID
  - `content`：记忆内容
  - `embedding`：向量表示
  - `metadata`：元数据
  - `created_at`：创建时间
  - `updated_at`：更新时间

#### 6.1.4 Conversation
- **表名**：`conversation`
- **字段**：
  - `id`：对话ID
  - `agent_id`：代理ID
  - `user_id`：用户ID
  - `created_at`：创建时间
  - `updated_at`：更新时间

#### 6.1.5 Message
- **表名**：`message`
- **字段**：
  - `id`：消息ID
  - `conversation_id`：对话ID
  - `sender`：发送者
  - `content`：消息内容
  - `created_at`：创建时间

#### 6.1.6 Workflow
- **表名**：`workflow`
- **字段**：
  - `id`：工作流ID
  - `name`：工作流名称
  - `description`：工作流描述
  - `definition`：工作流定义
  - `created_at`：创建时间
  - `updated_at`：更新时间

#### 6.1.7 Skill
- **表名**：`skill`
- **字段**：
  - `id`：技能ID
  - `name`：技能名称
  - `description`：技能描述
  - `implementation`：技能实现
  - `parameters`：技能参数
  - `created_at`：创建时间
  - `updated_at`：更新时间

### 6.2 关系模型

- **Agent-Task**：一对多关系，一个代理可以执行多个任务
- **Task-Memory**：多对多关系，任务可以关联多个记忆
- **Agent-Conversation**：一对多关系，一个代理可以参与多个对话
- **Conversation-Message**：一对多关系，一个对话可以包含多个消息
- **Workflow-Task**：一对多关系，一个工作流可以包含多个任务
- **Agent-Skill**：多对多关系，一个代理可以拥有多个技能

## 7. 配置管理

### 7.1 配置文件

- **application.yaml**：主配置文件
- **application-dev.yaml**：开发环境配置
- **application-test.yaml**：测试环境配置

### 7.2 配置项

| 配置项 | 描述 | 默认值 | 来源 |
|--------|------|--------|------|
| `spring.application.name` | 应用名称 | woagent | application.yaml:4 |
| `spring.datasource.url` | 数据库URL | jdbc:sqlite:woagent.db | application.yaml:27 |
| `spring.jpa.hibernate.ddl-auto` | Hibernate DDL策略 | update | application.yaml:35 |
| `model.ollama.api-url` | Ollama API URL | http://localhost:11434/api/generate | application.yaml:54 |
| `memory.chunker.default-chunk-size` | 记忆分块大小 | 1000 | application.yaml:61 |
| `security.jwt.secret` | JWT密钥 | your-secret-key | application.yaml:70 |
| `security.jwt.expiration` | JWT过期时间 | 86400 | application.yaml:71 |

## 8. 部署与集成

### 8.1 部署方式

#### 8.1.1 本地部署
- **步骤**：
  1. 克隆代码库
  2. 配置环境变量
  3. 构建项目：`mvn clean package`
  4. 运行应用：`java -jar woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar`

#### 8.1.2 容器部署
- **步骤**：
  1. 构建Docker镜像：`docker build -t woagent .`
  2. 运行容器：`docker run -p 8080:8080 woagent`

#### 8.1.3 云部署
- **支持的云平台**：
  - AWS
  - Azure
  - Google Cloud
  - 阿里云

### 8.2 集成方式

#### 8.2.1 API集成
- **API地址**：`http://localhost:8080/api`
- **认证方式**：JWT
- **文档**：Swagger UI

#### 8.2.2 WebSocket集成
- **WebSocket地址**：`ws://localhost:8080/ws`
- **消息格式**：JSON

#### 8.2.3 第三方渠道集成
- **Discord**：通过Discord Bot集成
- **Slack**：通过Slack App集成
- **Telegram**：通过Telegram Bot集成
- **Signal**：通过Signal Bot集成
- **WhatsApp**：通过WhatsApp Business API集成

## 9. 监控与维护

### 9.1 监控指标

#### 9.1.1 系统指标
- **CPU使用率**：系统CPU使用情况
- **内存使用率**：系统内存使用情况
- **磁盘使用率**：系统磁盘使用情况
- **网络流量**：系统网络流量

#### 9.1.2 应用指标
- **请求量**：API请求数量
- **响应时间**：API响应时间
- **错误率**：API错误率
- **任务执行数**：任务执行数量
- **任务成功率**：任务执行成功率

#### 9.1.3 AI模型指标
- **模型调用次数**：AI模型调用次数
- **模型响应时间**：AI模型响应时间
- **模型错误率**：AI模型错误率
- **token使用量**：AI模型token使用量

### 9.2 日志管理

#### 9.2.1 日志级别
- **DEBUG**：详细的调试信息
- **INFO**：一般信息
- **WARN**：警告信息
- **ERROR**：错误信息
- **FATAL**：致命错误信息

#### 9.2.2 日志输出
- **控制台**：标准输出
- **文件**：日志文件
- **远程**：远程日志服务器

### 9.3 故障处理

#### 9.3.1 故障检测
- **健康检查**：定期检查系统健康状态
- **异常监控**：监控系统异常
- **性能监控**：监控系统性能

#### 9.3.2 故障告警
- **邮件告警**：通过邮件发送告警
- **短信告警**：通过短信发送告警
- **系统告警**：在系统内部显示告警

#### 9.3.3 故障恢复
- **自动恢复**：系统自动恢复故障
- **手动恢复**：管理员手动恢复故障
- **备份恢复**：从备份恢复系统

## 10. 扩展性设计

### 10.1 插件系统

- **插件API**：定义插件接口
- **插件注册**：插件自动注册机制
- **插件加载**：动态加载插件
- **插件管理**：管理插件生命周期

### 10.2 模块扩展

- **模块化设计**：系统采用模块化设计
- **依赖注入**：使用Spring依赖注入
- **接口抽象**：定义清晰的接口
- **配置驱动**：通过配置驱动功能

### 10.3 水平扩展

- **负载均衡**：支持负载均衡
- **分布式部署**：支持分布式部署
- **数据分片**：支持数据分片
- **缓存集群**：支持缓存集群

## 11. 安全设计

### 11.1 认证与授权

- **JWT认证**：使用JWT进行身份认证
- **基于角色的授权**：基于角色的访问控制
- **细粒度权限**：细粒度的权限控制
- **权限审计**：权限使用审计

### 11.2 数据安全

- **数据加密**：敏感数据加密存储
- **传输加密**：HTTPS传输加密
- **数据脱敏**：敏感数据脱敏
- **数据备份**：定期数据备份

### 11.3 安全防护

- **输入验证**：输入数据验证
- **SQL注入防护**：防止SQL注入
- **XSS防护**：防止XSS攻击
- **CSRF防护**：防止CSRF攻击
- **DDoS防护**：防止DDoS攻击

## 12. 结论

WoAgent 采用模块化、分层架构设计，基于Spring Boot和Spring WebFlux构建，支持异步非阻塞处理。系统具有良好的扩展性、可靠性和安全性，能够满足企业和个人用户的各种智能助手需求。

通过合理的模块划分和技术选型，WoAgent实现了多渠道支持、智能记忆、协作管理等核心功能，为用户提供高效、智能的服务。同时，系统的可观测性和安全设计确保了系统的可靠性和安全性。

WoAgent的架构设计为系统的持续演进和功能扩展提供了坚实的基础，有望成为智能代理领域的领先解决方案。