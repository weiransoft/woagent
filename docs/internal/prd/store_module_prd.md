# 存储模块 (store) 产品需求文档

## 1. 产品概览

存储模块是 WoAgent 系统的核心数据存储组件，负责提供统一的数据库存储功能，包括聊天会话、工作流、知识、经验、团队和灵魂等实体的持久化存储。

- 该模块为系统的各个组件提供统一的数据存储接口，确保数据的一致性和可靠性。
- 支持多种实体类型的存储和管理，包括工作流、聊天记录、知识条目、经验数据、团队信息和灵魂配置等。
- 使用 SQLite 作为存储后端，提供轻量级、嵌入式的数据库解决方案。
- 通过数据库连接池管理连接，提高系统性能和资源利用率。
- 提供完整的 CRUD 操作，支持实体的创建、读取、更新和删除。

## 2. 核心功能

### 2.1 功能模块

存储模块包含以下核心功能模块：

| 模块名称 | 功能描述 | 优先级 |
|---------|---------|--------|
| 工作流存储 | 提供工作流、工作流步骤和工作流模板的持久化存储 | 高 |
| 聊天存储 | 提供聊天会话和消息的持久化存储 | 高 |
| 知识存储 | 提供知识条目和知识库的持久化存储 | 中 |
| 经验存储 | 提供经验数据和经验总结的持久化存储 | 中 |
| 团队存储 | 提供团队信息和团队成员的持久化存储 | 中 |
| 灵魂存储 | 提供灵魂配置和灵魂状态的持久化存储 | 中 |

### 2.2 核心功能

#### 2.2.1 工作流存储

- **工作流管理**：支持工作流的创建、读取、更新和删除操作
- **工作流步骤管理**：支持工作流步骤的添加、更新和查询
- **工作流模板管理**：支持工作流模板的创建、更新、删除和查询
- **工作流状态管理**：支持工作流状态的跟踪和更新，包括 created、running、paused、completed、cancelled 等状态
- **工作流步骤状态管理**：支持工作流步骤状态的跟踪和更新，包括 pending、running、completed、failed 等状态
- **工作流关联管理**：支持工作流与角色的关联管理
- **工作流元数据**：支持存储和管理工作流的扩展元数据

#### 2.2.2 聊天存储

- **聊天会话管理**：支持聊天会话的创建、读取、更新和删除操作
- **消息管理**：支持消息的添加、查询和管理
- **会话状态管理**：支持会话状态的跟踪和更新
- **消息元数据**：支持存储和管理消息的扩展元数据
- **会话历史**：支持查询和管理会话历史记录

#### 2.2.3 知识存储

- **知识条目管理**：支持知识条目的创建、读取、更新和删除操作
- **知识库管理**：支持知识库的创建、更新、删除和查询
- **知识分类**：支持知识条目的分类和标签管理
- **知识检索**：支持知识条目的检索和查询
- **知识元数据**：支持存储和管理知识条目的扩展元数据

#### 2.2.4 经验存储

- **经验数据管理**：支持经验数据的创建、读取、更新和删除操作
- **经验总结**：支持经验总结的生成和管理
- **经验分类**：支持经验数据的分类和标签管理
- **经验检索**：支持经验数据的检索和查询
- **经验元数据**：支持存储和管理经验数据的扩展元数据

#### 2.2.5 团队存储

- **团队管理**：支持团队的创建、读取、更新和删除操作
- **团队成员管理**：支持团队成员的添加、删除和管理
- **团队角色管理**：支持团队角色的定义和管理
- **团队状态管理**：支持团队状态的跟踪和更新
- **团队元数据**：支持存储和管理团队的扩展元数据

#### 2.2.6 灵魂存储

- **灵魂配置管理**：支持灵魂配置的创建、读取、更新和删除操作
- **灵魂状态管理**：支持灵魂状态的跟踪和更新
- **灵魂属性管理**：支持灵魂属性的定义和管理
- **灵魂元数据**：支持存储和管理灵魂的扩展元数据

## 3. 核心流程

### 3.1 工作流存储流程

```mermaid
flowchart TD
    A[创建工作流存储实例] --> B[初始化数据库连接池]
    B --> C[初始化数据库 schema]
    C --> D[处理工作流操作请求]
    D --> E{操作类型}
    E -->|创建工作流| F[生成工作流 ID]
    F --> G[插入工作流数据]
    G --> H[返回工作流实例]
    E -->|获取工作流| I[查询工作流数据]
    I --> J[查询关联的步骤]
    J --> K[返回工作流实例]
    E -->|更新工作流| L[更新工作流数据]
    L --> M[返回操作结果]
    E -->|删除工作流| N[删除工作流数据]
    N --> O[返回操作结果]
    E -->|添加步骤| P[生成步骤 ID]
    P --> Q[插入步骤数据]
    Q --> R[更新工作流时间戳]
    R --> S[返回步骤实例]
    E -->|更新步骤| T[更新步骤数据]
    T --> U[更新工作流时间戳]
    U --> V[返回操作结果]
    E -->|管理模板| W[处理模板操作]
    W --> X[执行模板的 CRUD 操作]
    X --> Y[返回操作结果]
```

### 3.2 聊天存储流程

```mermaid
flowchart TD
    A[创建聊天存储实例] --> B[初始化数据库连接池]
    B --> C[初始化数据库 schema]
    C --> D[处理聊天操作请求]
    D --> E{操作类型}
    E -->|创建会话| F[生成会话 ID]
    F --> G[插入会话数据]
    G --> H[返回会话实例]
    E -->|获取会话| I[查询会话数据]
    I --> J[查询关联的消息]
    J --> K[返回会话实例]
    E -->|更新会话| L[更新会话数据]
    L --> M[返回操作结果]
    E -->|删除会话| N[删除会话数据]
    N --> O[返回操作结果]
    E -->|添加消息| P[生成消息 ID]
    P --> Q[插入消息数据]
    Q --> R[更新会话时间戳]
    R --> S[返回消息实例]
    E -->|获取消息| T[查询消息数据]
    T --> U[返回消息列表]
```

### 3.3 知识存储流程

```mermaid
flowchart TD
    A[创建知识存储实例] --> B[初始化数据库连接池]
    B --> C[初始化数据库 schema]
    C --> D[处理知识操作请求]
    D --> E{操作类型}
    E -->|创建知识条目| F[生成条目 ID]
    F --> G[插入条目数据]
    G --> H[返回条目实例]
    E -->|获取知识条目| I[查询条目数据]
    I --> J[返回条目实例]
    E -->|更新知识条目| K[更新条目数据]
    K --> L[返回操作结果]
    E -->|删除知识条目| M[删除条目数据]
    M --> N[返回操作结果]
    E -->|创建知识库| O[生成知识库 ID]
    O --> P[插入知识库数据]
    P --> Q[返回知识库实例]
    E -->|管理知识库| R[处理知识库操作]
    R --> S[执行知识库的 CRUD 操作]
    S --> T[返回操作结果]
```

## 4. 用户接口

### 4.1 配置接口

存储模块提供以下配置选项：

| 配置项 | 描述 | 默认值 | 示例 |
|--------|------|--------|------|
| `database.path` | 数据库文件路径 | `workspace_dir/.zeroclaw/` | `/data/zeroclaw/` |
| `database.type` | 数据库类型 | `sqlite` | `sqlite` |
| `database.pool_size` | 数据库连接池大小 | 5 | 10 |
| `database.timeout` | 数据库操作超时时间 | 30 | 60 |
| `database.migration.enabled` | 是否启用数据库迁移 | true | false |

### 4.2 编程接口

存储模块提供以下编程接口：

#### 4.2.1 工作流存储接口

| 接口 | 描述 | 参数 | 返回值 |
|------|------|------|--------|
| `WorkflowStore::new()` | 创建工作流存储实例 | `workspace_dir: &Path` | `Result<WorkflowStore>` |
| `WorkflowStore::from_pool()` | 从现有连接池创建工作流存储 | `pool: Arc<DbPool>` | `Result<WorkflowStore>` |
| `create_workflow()` | 创建工作流 | `name: &str, description: &str, roles: Vec<String>, created_by: Option<String>` | `Result<Workflow>` |
| `get_workflow()` | 获取工作流 | `id: &str` | `Result<Option<Workflow>>` |
| `list_workflows()` | 列出所有工作流 | `limit: Option<usize>` | `Result<Vec<Workflow>>` |
| `update_workflow()` | 更新工作流 | `id: &str, name: Option<&str>, description: Option<&str>, status: Option<&str>, roles: Option<Vec<String>>` | `Result<()>` |
| `delete_workflow()` | 删除工作流 | `id: &str` | `Result<()>` |
| `add_step()` | 添加工作流步骤 | `workflow_id: &str, name: &str, description: &str, order: i32` | `Result<WorkflowStep>` |
| `update_step()` | 更新工作流步骤 | `id: &str, name: Option<&str>, description: Option<&str>, status: Option<&str>, assigned_to: Option<&str>` | `Result<()>` |
| `create_template()` | 创建工作流模板 | `name: &str, description: &str, categories: Vec<String>, applicable_scenarios: Vec<String>, content: &str` | `Result<WorkflowTemplate>` |
| `get_template()` | 获取工作流模板 | `id: &str` | `Result<Option<WorkflowTemplate>>` |
| `list_templates()` | 列出所有工作流模板 | 无 | `Result<Vec<WorkflowTemplate>>` |
| `update_template()` | 更新工作流模板 | `id: &str, name: Option<&str>, description: Option<&str>, categories: Option<Vec<String>>, applicable_scenarios: Option<Vec<String>>, content: Option<&str>` | `Result<()>` |
| `delete_template()` | 删除工作流模板 | `id: &str` | `Result<()>` |

#### 4.2.2 聊天存储接口

| 接口 | 描述 | 参数 | 返回值 |
|------|------|------|--------|
| `ChatStore::new()` | 创建聊天存储实例 | `workspace_dir: &Path` | `Result<ChatStore>` |
| `create_session()` | 创建聊天会话 | `name: &str, participants: Vec<String>, created_by: Option<String>` | `Result<ChatSession>` |
| `get_session()` | 获取聊天会话 | `id: &str` | `Result<Option<ChatSession>>` |
| `list_sessions()` | 列出所有聊天会话 | `limit: Option<usize>` | `Result<Vec<ChatSession>>` |
| `update_session()` | 更新聊天会话 | `id: &str, name: Option<&str>, participants: Option<Vec<String>>, status: Option<&str>` | `Result<()>` |
| `delete_session()` | 删除聊天会话 | `id: &str` | `Result<()>` |
| `add_message()` | 添加聊天消息 | `session_id: &str, sender: &str, content: &str, message_type: &str` | `Result<ChatMessage>` |
| `get_messages()` | 获取聊天消息 | `session_id: &str, limit: Option<usize>, offset: Option<usize>` | `Result<Vec<ChatMessage>>` |

#### 4.2.3 知识存储接口

| 接口 | 描述 | 参数 | 返回值 |
|------|------|------|--------|
| `KnowledgeStore::new()` | 创建知识存储实例 | `workspace_dir: &Path` | `Result<KnowledgeStore>` |
| `create_knowledge()` | 创建知识条目 | `title: &str, content: &str, categories: Vec<String>, tags: Vec<String>, created_by: Option<String>` | `Result<Knowledge>` |
| `get_knowledge()` | 获取知识条目 | `id: &str` | `Result<Option<Knowledge>>` |
| `list_knowledge()` | 列出知识条目 | `category: Option<&str>, tag: Option<&str>, limit: Option<usize>, offset: Option<usize>` | `Result<Vec<Knowledge>>` |
| `update_knowledge()` | 更新知识条目 | `id: &str, title: Option<&str>, content: Option<&str>, categories: Option<Vec<String>>, tags: Option<Vec<String>>` | `Result<()>` |
| `delete_knowledge()` | 删除知识条目 | `id: &str` | `Result<()>` |
| `search_knowledge()` | 搜索知识条目 | `query: &str, limit: Option<usize>` | `Result<Vec<Knowledge>>` |

#### 4.2.4 经验存储接口

| 接口 | 描述 | 参数 | 返回值 |
|------|------|------|--------|
| `ExperienceStore::new()` | 创建经验存储实例 | `workspace_dir: &Path` | `Result<ExperienceStore>` |
| `create_experience()` | 创建经验数据 | `title: &str, content: &str, type: &str, tags: Vec<String>, created_by: Option<String>` | `Result<Experience>` |
| `get_experience()` | 获取经验数据 | `id: &str` | `Result<Option<Experience>>` |
| `list_experience()` | 列出经验数据 | `type: Option<&str>, tag: Option<&str>, limit: Option<usize>, offset: Option<usize>` | `Result<Vec<Experience>>` |
| `update_experience()` | 更新经验数据 | `id: &str, title: Option<&str>, content: Option<&str>, type: Option<&str>, tags: Option<Vec<String>>` | `Result<()>` |
| `delete_experience()` | 删除经验数据 | `id: &str` | `Result<()>` |

#### 4.2.5 团队存储接口

| 接口 | 描述 | 参数 | 返回值 |
|------|------|------|--------|
| `TeamStore::new()` | 创建团队存储实例 | `workspace_dir: &Path` | `Result<TeamStore>` |
| `create_team()` | 创建团队 | `name: &str, description: &str, members: Vec<String>, created_by: Option<String>` | `Result<Team>` |
| `get_team()` | 获取团队 | `id: &str` | `Result<Option<Team>>` |
| `list_teams()` | 列出所有团队 | `limit: Option<usize>` | `Result<Vec<Team>>` |
| `update_team()` | 更新团队 | `id: &str, name: Option<&str>, description: Option<&str>, members: Option<Vec<String>>` | `Result<()>` |
| `delete_team()` | 删除团队 | `id: &str` | `Result<()>` |
| `add_member()` | 添加团队成员 | `team_id: &str, member_id: &str, role: &str` | `Result<()>` |
| `remove_member()` | 删除团队成员 | `team_id: &str, member_id: &str` | `Result<()>` |

#### 4.2.6 灵魂存储接口

| 接口 | 描述 | 参数 | 返回值 |
|------|------|------|--------|
| `SoulStore::new()` | 创建灵魂存储实例 | `workspace_dir: &Path` | `Result<SoulStore>` |
| `create_soul()` | 创建灵魂配置 | `name: &str, description: &str, config: serde_json::Value, created_by: Option<String>` | `Result<Soul>` |
| `get_soul()` | 获取灵魂配置 | `id: &str` | `Result<Option<Soul>>` |
| `list_souls()` | 列出所有灵魂配置 | `limit: Option<usize>` | `Result<Vec<Soul>>` |
| `update_soul()` | 更新灵魂配置 | `id: &str, name: Option<&str>, description: Option<&str>, config: Option<serde_json::Value>, status: Option<&str>` | `Result<()>` |
| `delete_soul()` | 删除灵魂配置 | `id: &str` | `Result<()>` |
| `update_soul_state()` | 更新灵魂状态 | `id: &str, state: serde_json::Value` | `Result<()>` |

### 4.3 命令行接口

存储模块提供以下命令行接口：

| 命令 | 描述 | 参数 | 示例 |
|------|------|------|------|
| `store workflow list` | 列出所有工作流 | `--limit <数量>` | `zeroclaw store workflow list --limit 10` |
| `store workflow create` | 创建工作流 | `--name <名称> --description <描述> --roles <角色列表>` | `zeroclaw store workflow create --name "Test Workflow" --description "Test Description" --roles "role1,role2"` |
| `store workflow get` | 获取工作流详情 | `--id <工作流ID>` | `zeroclaw store workflow get --id "workflow-123"` |
| `store workflow update` | 更新工作流 | `--id <工作流ID> --name <名称> --description <描述> --status <状态>` | `zeroclaw store workflow update --id "workflow-123" --status "running"` |
| `store workflow delete` | 删除工作流 | `--id <工作流ID>` | `zeroclaw store workflow delete --id "workflow-123"` |
| `store workflow step add` | 添加工作流步骤 | `--workflow-id <工作流ID> --name <名称> --description <描述> --order <顺序>` | `zeroclaw store workflow step add --workflow-id "workflow-123" --name "Step 1" --description "Step Description" --order 1` |
| `store workflow template list` | 列出工作流模板 | 无 | `zeroclaw store workflow template list` |
| `store chat list` | 列出所有聊天会话 | `--limit <数量>` | `zeroclaw store chat list --limit 10` |
| `store chat get` | 获取聊天会话详情 | `--id <会话ID>` | `zeroclaw store chat get --id "session-123"` |
| `store knowledge list` | 列出知识条目 | `--category <分类> --tag <标签> --limit <数量>` | `zeroclaw store knowledge list --category "tech" --limit 10` |
| `store knowledge search` | 搜索知识条目 | `--query <查询语句> --limit <数量>` | `zeroclaw store knowledge search --query "rust programming" --limit 5` |

## 3. 实现计划

### 3.1 技术选型

| 技术/框架 | 版本 | 用途 | 选型理由 |
|-----------|------|------|----------|
| Java | 17 LTS | 主要开发语言 | 提供稳定的语言特性和良好的跨平台支持 |
| Spring Boot | 3.x | 应用框架 | 提供快速开发和依赖管理能力 |
| SQLite | 3.x | 嵌入式数据库 | 轻量级、嵌入式的数据库解决方案，适合本地存储 |
| JDBC | 4.2+ | 数据库连接 | 提供与 SQLite 的连接能力 |
| HikariCP | 4.x | 连接池 | 高性能的数据库连接池，提高系统性能 |
| JPA (Java Persistence API) | 3.x | 对象关系映射 | 提供对象与数据库表的映射能力 |
| Jackson | 2.x | JSON 处理 | 提供 JSON 序列化和反序列化能力 |
| Lombok | 1.x | 代码简化 | 减少样板代码，提高开发效率 |
| SLF4J | 2.x | 日志门面 | 提供统一的日志记录接口 |

### 3.2 关键设计

#### 3.2.1 类结构设计

| 类名 | 说明 | 职责 | 所属文件/模块 |
|------|------|------|--------------|
| `StoreManager` | 存储管理核心类 | 管理存储模块的配置和组件 | `store/StoreManager.java` |
| `WorkflowStore` | 工作流存储 | 管理工作流、步骤和模板的存储 | `store/workflow/WorkflowStore.java` |
| `ChatStore` | 聊天存储 | 管理聊天会话和消息的存储 | `store/chat/ChatStore.java` |
| `KnowledgeStore` | 知识存储 | 管理知识条目的存储 | `store/knowledge/KnowledgeStore.java` |
| `ExperienceStore` | 经验存储 | 管理经验数据的存储 | `store/experience/ExperienceStore.java` |
| `TeamStore` | 团队存储 | 管理团队和成员的存储 | `store/team/TeamStore.java` |
| `SoulStore` | 灵魂存储 | 管理灵魂配置和状态的存储 | `store/soul/SoulStore.java` |
| `DbPoolManager` | 数据库连接池管理 | 管理数据库连接池的创建和使用 | `store/db/DbPoolManager.java` |
| `SqlSchemaManager` | SQL schema 管理 | 管理数据库 schema 的初始化和迁移 | `store/db/SqlSchemaManager.java` |

#### 3.2.2 数据库与数据结构设计

**工作流相关表结构**：

**`workflows` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 工作流 ID | PRIMARY KEY |
| `name` | `VARCHAR(255)` | 工作流名称 | NOT NULL |
| `description` | `TEXT` | 工作流描述 | |
| `status` | `VARCHAR(50)` | 工作流状态 | NOT NULL |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `updated_at` | `BIGINT` | 更新时间戳 | NOT NULL |
| `created_by` | `VARCHAR(255)` | 创建者 | |
| `roles` | `TEXT` | 关联角色（JSON） | |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**`workflow_steps` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 步骤 ID | PRIMARY KEY |
| `workflow_id` | `VARCHAR(36)` | 工作流 ID | FOREIGN KEY |
| `name` | `VARCHAR(255)` | 步骤名称 | NOT NULL |
| `description` | `TEXT` | 步骤描述 | |
| `status` | `VARCHAR(50)` | 步骤状态 | NOT NULL |
| `step_order` | `INTEGER` | 步骤顺序 | NOT NULL |
| `assigned_to` | `VARCHAR(255)` | 分配给的代理 | |
| `started_at` | `BIGINT` | 开始时间戳 | |
| `completed_at` | `BIGINT` | 完成时间戳 | |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**`workflow_templates` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 模板 ID | PRIMARY KEY |
| `name` | `VARCHAR(255)` | 模板名称 | NOT NULL |
| `description` | `TEXT` | 模板描述 | |
| `categories` | `TEXT` | 分类标签（JSON） | |
| `applicable_scenarios` | `TEXT` | 适用场景（JSON） | |
| `content` | `TEXT` | 模板内容 | NOT NULL |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `updated_at` | `BIGINT` | 更新时间戳 | NOT NULL |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**聊天相关表结构**：

**`chat_sessions` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 会话 ID | PRIMARY KEY |
| `name` | `VARCHAR(255)` | 会话名称 | NOT NULL |
| `status` | `VARCHAR(50)` | 会话状态 | NOT NULL |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `updated_at` | `BIGINT` | 更新时间戳 | NOT NULL |
| `created_by` | `VARCHAR(255)` | 创建者 | |
| `participants` | `TEXT` | 参与者列表（JSON） | |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**`chat_messages` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 消息 ID | PRIMARY KEY |
| `session_id` | `VARCHAR(36)` | 会话 ID | FOREIGN KEY |
| `sender` | `VARCHAR(255)` | 发送者 | NOT NULL |
| `content` | `TEXT` | 消息内容 | NOT NULL |
| `message_type` | `VARCHAR(50)` | 消息类型 | NOT NULL |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**知识相关表结构**：

**`knowledge` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 知识 ID | PRIMARY KEY |
| `title` | `VARCHAR(255)` | 标题 | NOT NULL |
| `content` | `TEXT` | 内容 | NOT NULL |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `updated_at` | `BIGINT` | 更新时间戳 | NOT NULL |
| `created_by` | `VARCHAR(255)` | 创建者 | |
| `categories` | `TEXT` | 分类（JSON） | |
| `tags` | `TEXT` | 标签（JSON） | |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**经验相关表结构**：

**`experience` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 经验 ID | PRIMARY KEY |
| `title` | `VARCHAR(255)` | 标题 | NOT NULL |
| `content` | `TEXT` | 内容 | NOT NULL |
| `type` | `VARCHAR(50)` | 经验类型 | NOT NULL |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `updated_at` | `BIGINT` | 更新时间戳 | NOT NULL |
| `created_by` | `VARCHAR(255)` | 创建者 | |
| `tags` | `TEXT` | 标签（JSON） | |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**团队相关表结构**：

**`teams` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 团队 ID | PRIMARY KEY |
| `name` | `VARCHAR(255)` | 团队名称 | NOT NULL |
| `description` | `TEXT` | 团队描述 | |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `updated_at` | `BIGINT` | 更新时间戳 | NOT NULL |
| `created_by` | `VARCHAR(255)` | 创建者 | |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**`team_members` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 成员 ID | PRIMARY KEY |
| `team_id` | `VARCHAR(36)` | 团队 ID | FOREIGN KEY |
| `member_id` | `VARCHAR(255)` | 成员标识符 | NOT NULL |
| `role` | `VARCHAR(50)` | 成员角色 | NOT NULL |
| `joined_at` | `BIGINT` | 加入时间戳 | NOT NULL |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

**灵魂相关表结构**：

**`souls` 表**：

| 字段名 | 数据类型 | 描述 | 约束 |
|--------|----------|------|------|
| `id` | `VARCHAR(36)` | 灵魂 ID | PRIMARY KEY |
| `name` | `VARCHAR(255)` | 灵魂名称 | NOT NULL |
| `description` | `TEXT` | 灵魂描述 | |
| `status` | `VARCHAR(50)` | 灵魂状态 | NOT NULL |
| `created_at` | `BIGINT` | 创建时间戳 | NOT NULL |
| `updated_at` | `BIGINT` | 更新时间戳 | NOT NULL |
| `created_by` | `VARCHAR(255)` | 创建者 | |
| `config` | `TEXT` | 灵魂配置（JSON） | NOT NULL |
| `state` | `TEXT` | 灵魂状态（JSON） | |
| `metadata` | `TEXT` | 扩展元数据（JSON） | |

#### 3.2.3 关键函数与算法设计

| 函数名 | 说明 | 参数 | 返回值 | 实现要点 | 所属文件/模块 |
|--------|------|------|--------|----------|--------------|
| `WorkflowStore::new()` | 创建工作流存储实例 | `workspace_dir: Path` | `WorkflowStore` | 初始化数据库连接池，创建工作流存储实例 | `workflow/WorkflowStore.java` |
| `WorkflowStore::create_workflow()` | 创建工作流 | `name: String, description: String, roles: List<String>, created_by: Optional<String>` | `Workflow` | 生成工作流 ID，插入工作流数据，返回工作流实例 | `workflow/WorkflowStore.java` |
| `WorkflowStore::get_workflow()` | 获取工作流 | `id: String` | `Optional<Workflow>` | 查询工作流数据，查询关联的步骤，返回工作流实例 | `workflow/WorkflowStore.java` |
| `WorkflowStore::update_workflow()` | 更新工作流 | `id: String, name: Optional<String>, description: Optional<String>, status: Optional<String>, roles: Optional<List<String>>` | `void` | 更新工作流数据，返回操作结果 | `workflow/WorkflowStore.java` |
| `WorkflowStore::add_step()` | 添加工作流步骤 | `workflow_id: String, name: String, description: String, order: int` | `WorkflowStep` | 生成步骤 ID，插入步骤数据，更新工作流时间戳，返回步骤实例 | `workflow/WorkflowStore.java` |
| `WorkflowStore::update_step()` | 更新工作流步骤 | `id: String, name: Optional<String>, description: Optional<String>, status: Optional<String>, assigned_to: Optional<String>` | `void` | 更新步骤数据，更新工作流时间戳，返回操作结果 | `workflow/WorkflowStore.java` |
| `DbPoolManager::getPool()` | 获取数据库连接池 | `config: DatabaseConfig` | `DataSource` | 创建和配置数据库连接池，返回数据源实例 | `db/DbPoolManager.java` |
| `SqlSchemaManager::initSchema()` | 初始化数据库 schema | `conn: Connection, schemaType: SchemaType` | `void` | 加载和执行 schema SQL 文件，初始化数据库表结构 | `db/SqlSchemaManager.java` |

### 3.3 实现步骤

| 阶段 | 任务 | 描述 | 完成标准 |
|------|------|------|----------|
| 阶段 1 | 项目初始化 | 创建存储模块的 Maven 项目结构，添加必要的依赖 | 项目结构完整，依赖配置正确 |
| 阶段 2 | 数据库管理 | 实现数据库连接池管理和 schema 初始化功能 | 能够正确创建和管理数据库连接池，初始化数据库 schema |
| 阶段 3 | 工作流存储 | 实现工作流、步骤和模板的存储功能 | 能够正确执行工作流的 CRUD 操作，管理步骤和模板 |
| 阶段 4 | 聊天存储 | 实现聊天会话和消息的存储功能 | 能够正确执行聊天会话和消息的 CRUD 操作 |
| 阶段 5 | 知识存储 | 实现知识条目的存储功能 | 能够正确执行知识条目的 CRUD 操作，支持搜索 |
| 阶段 6 | 经验存储 | 实现经验数据的存储功能 | 能够正确执行经验数据的 CRUD 操作 |
| 阶段 7 | 团队存储 | 实现团队和成员的存储功能 | 能够正确执行团队和成员的 CRUD 操作 |
| 阶段 8 | 灵魂存储 | 实现灵魂配置和状态的存储功能 | 能够正确执行灵魂的 CRUD 操作，管理状态 |
| 阶段 9 | 集成测试 | 测试存储模块与其他模块的集成 | 模块间集成正常，功能完整 |
| 阶段 10 | 性能优化 | 优化存储模块的性能，包括查询优化、连接池配置等 | 存储操作性能良好，资源占用合理 |

## 4. 测试计划

### 4.1 单元测试

| 测试用例 | 测试目标 | 测试方法 | 预期结果 |
|----------|----------|----------|----------|
| 工作流存储测试 | 测试工作流的 CRUD 操作 | 测试工作流的创建、获取、更新和删除 | 能够正确执行工作流的 CRUD 操作 |
| 步骤管理测试 | 测试工作流步骤的管理 | 测试添加步骤、更新步骤状态等操作 | 能够正确管理工作流步骤 |
| 模板管理测试 | 测试工作流模板的管理 | 测试模板的创建、获取、更新和删除 | 能够正确管理工作流模板 |
| 聊天存储测试 | 测试聊天会话和消息的管理 | 测试会话的创建、获取、消息的添加和查询 | 能够正确管理聊天会话和消息 |
| 知识存储测试 | 测试知识条目的管理 | 测试知识条目的创建、获取、更新、删除和搜索 | 能够正确管理知识条目，支持搜索 |
| 经验存储测试 | 测试经验数据的管理 | 测试经验数据的创建、获取、更新和删除 | 能够正确管理经验数据 |
| 团队存储测试 | 测试团队和成员的管理 | 测试团队的创建、获取、更新、删除，以及成员的添加和删除 | 能够正确管理团队和成员 |
| 灵魂存储测试 | 测试灵魂配置和状态的管理 | 测试灵魂的创建、获取、更新、删除，以及状态的更新 | 能够正确管理灵魂配置和状态 |
| 数据库连接测试 | 测试数据库连接池的管理 | 测试连接池的创建、连接获取和释放 | 能够正确管理数据库连接池 |
| 异常处理测试 | 测试异常情况下的系统行为 | 测试各种异常情况下的系统行为 | 系统能够优雅处理异常，保持稳定性 |

### 4.2 集成测试

| 测试用例 | 测试目标 | 测试方法 | 预期结果 |
|----------|----------|----------|----------|
| 存储模块与核心模块集成测试 | 测试存储模块与核心模块的集成 | 启动系统，测试核心模块对存储的访问 | 核心模块能够正确访问和使用存储功能 |
| 存储模块与配置模块集成测试 | 测试存储模块与配置模块的集成 | 测试不同配置下的存储行为 | 能够根据配置正确调整存储行为 |
| 多模块并发访问测试 | 测试多个模块并发访问存储 | 模拟多个模块同时访问存储，测试系统稳定性 | 系统能够处理并发访问，保持数据一致性 |
| 完整工作流流程测试 | 测试完整的工作流管理流程 | 执行完整的工作流创建、步骤管理、状态更新流程 | 能够正确执行完整的工作流管理流程 |
| 聊天会话完整流程测试 | 测试完整的聊天会话管理流程 | 执行完整的会话创建、消息添加、会话查询流程 | 能够正确执行完整的聊天会话管理流程 |

### 4.3 边界测试

| 测试用例 | 测试目标 | 测试方法 | 预期结果 |
|----------|----------|----------|----------|
| 大数据测试 | 测试存储模块处理大量数据的能力 | 存储和查询大量数据，测试系统性能和稳定性 | 系统能够处理大量数据，性能稳定 |
| 并发访问测试 | 测试存储模块处理并发访问的能力 | 模拟大量并发请求，测试系统稳定性 | 系统能够处理并发访问，保持数据一致性 |
| 数据库故障测试 | 测试数据库故障时的系统行为 | 模拟数据库故障，测试系统的错误处理 | 系统能够优雅处理数据库故障，保持稳定性 |
| 无效数据测试 | 测试存储模块处理无效数据的能力 | 尝试存储无效数据，测试系统的错误处理 | 系统能够正确处理无效数据，返回适当的错误信息 |
| 长字符串测试 | 测试存储模块处理长字符串的能力 | 存储和查询包含长字符串的数据，测试系统稳定性 | 系统能够处理长字符串，不出现异常 |
| 空数据测试 | 测试存储模块处理空数据的能力 | 存储和查询空数据，测试系统稳定性 | 系统能够正确处理空数据，不出现异常 |

## 5. 需求溯源

| 需求编号 | 需求描述 | 实现说明 | 验证方法 | 溯源 |
|----------|----------|----------|----------|------|
| STORE-001 | 工作流存储 | 实现 WorkflowStore 类，支持工作流、步骤和模板的存储 | 测试工作流的 CRUD 操作，验证存储功能 | 源文件: src/store/workflow.rs |
| STORE-002 | 聊天存储 | 实现 ChatStore 类，支持聊天会话和消息的存储 | 测试聊天会话和消息的 CRUD 操作 | 源文件: src/store/chat.rs |
| STORE-003 | 知识存储 | 实现 KnowledgeStore 类，支持知识条目的存储 | 测试知识条目的 CRUD 操作和搜索功能 | 源文件: src/store/knowledge.rs |
| STORE-004 | 经验存储 | 实现 ExperienceStore 类，支持经验数据的存储 | 测试经验数据的 CRUD 操作 | 源文件: src/store/experience.rs |
| STORE-005 | 团队存储 | 实现 TeamStore 类，支持团队和成员的存储 | 测试团队和成员的 CRUD 操作 | 源文件: src/store/team.rs |
| STORE-006 | 灵魂存储 | 实现 SoulStore 类，支持灵魂配置和状态的存储 | 测试灵魂的 CRUD 操作和状态管理 | 源文件: src/store/soul.rs |
| STORE-007 | 数据库连接池管理 | 实现数据库连接池管理，提高系统性能 | 测试连接池的创建和管理，验证性能提升 | 源文件: src/db/pool.rs |
| STORE-008 | 数据库 schema 管理 | 实现数据库 schema 的初始化和迁移 | 测试 schema 的初始化和迁移，验证数据库结构 | 源文件: src/store/workflow.rs:113-144 |

## 6. 风险/依赖备注

| 类型 | 关联项/备注 | 备注 | 备注 |
|------|------------|------|------|
| 依赖 | SQLite | 依赖 SQLite 作为存储后端，需要确保版本兼容性 | 建议使用最新稳定版本的 SQLite，确保功能兼容性 |
| 依赖 | JDBC | 依赖 JDBC 驱动连接 SQLite，需要确保驱动版本兼容性 | 建议使用官方推荐的 JDBC 驱动版本 |
| 依赖 | HikariCP | 依赖 HikariCP 作为连接池，需要确保配置合理 | 建议根据系统负载调整连接池大小和其他参数 |
| 风险 | 数据库性能 | 随着数据量增长，数据库查询性能可能下降 | 建议实现查询优化、索引设计和数据分片策略 |
| 风险 | 数据库锁定 | 并发访问可能导致数据库锁定，影响系统性能 | 建议使用适当的事务隔离级别，优化并发访问模式 |
| 风险 | 数据备份 | 缺乏自动数据备份机制可能导致数据丢失 | 建议实现定期数据备份功能，确保数据安全性 |
| 风险 | 数据迁移 | 系统升级时可能需要数据迁移，存在数据丢失风险 | 建议实现自动化的数据迁移工具，确保数据一致性 |
| 依赖 | JSON 处理 | 依赖 Jackson 处理 JSON 数据，需要确保性能和兼容性 | 建议使用最新版本的 Jackson，优化 JSON 处理性能 |
| 风险 | 存储路径权限 | 数据库文件路径可能存在权限问题，导致存储失败 | 建议确保存储路径有适当的读写权限，提供权限配置指南 |
| 依赖 | 时间戳处理 | 依赖时间戳进行数据排序和查询，需要确保一致性 | 建议使用统一的时间戳生成和处理机制，确保系统一致性 |