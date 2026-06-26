# WoAgent MCP 模块 PRD 文档

## 1. 产品概览

WoAgent MCP (Model Context Protocol) 模块是系统的外部工具集成中心，负责管理和执行来自外部 MCP 服务器的工具。该模块通过标准化的协议与外部 MCP 服务器通信，实现工具的发现、调用和结果处理，为 WoAgent 系统提供丰富的扩展能力。

## 2. 核心功能

### 2.1 功能模块

| 功能模块 | 模块描述 | 对应代码文件 | 优先级 |
|---------|---------|-------------|--------|
| MCP 客户端 | 与单个 MCP 服务器通信的客户端 | woagent-business/src/main/java/com/weiransoft/woagent/business/mcp/McpClient.java | 高 |
| MCP 管理器 | 管理多个 MCP 服务器的管理器 | woagent-business/src/main/java/com/weiransoft/woagent/business/mcp/McpManager.java | 高 |
| 工具适配器 | 将 MCP 工具适配到 WoAgent 工具系统 | woagent-business/src/main/java/com/weiransoft/woagent/business/mcp/McpToolAdapter.java | 高 |
| 服务器存储 | 存储 MCP 服务器配置和状态 | woagent-business/src/main/java/com/weiransoft/woagent/business/mcp/McpServerStore.java | 中 |
| 协议实现 | 实现 MCP 协议的核心逻辑 | woagent-business/src/main/java/com/weiransoft/woagent/business/mcp/McpServer.java | 高 |

### 2.2 功能点

| 功能点 | 描述 | 输入/输出/流程 | 详细说明 | 优先级 |
|--------|------|---------------|----------|--------|
| MCP 服务器管理 | 管理 MCP 服务器的注册、启动、停止 | 输入：服务器配置<br>输出：操作结果<br>流程：注册配置 → 启动服务器 → 管理连接 | 管理 MCP 服务器的整个生命周期，包括注册配置、启动、停止、状态监控等 | 高 |
| 工具发现 | 自动发现 MCP 服务器提供的工具 | 输入：MCP 服务器连接<br>输出：工具列表<br>流程：连接服务器 → 调用工具列表 API → 解析结果 | 自动发现 MCP 服务器提供的所有工具，包括工具名称、描述和输入模式 | 高 |
| 工具调用 | 调用 MCP 服务器提供的工具 | 输入：工具名称和参数<br>输出：工具执行结果<br>流程：构建调用请求 → 发送到服务器 → 处理响应 | 调用 MCP 服务器提供的工具，传递参数，获取执行结果 | 高 |
| 资源管理 | 管理 MCP 服务器提供的资源 | 输入：资源 URI<br>输出：资源内容<br>流程：构建资源请求 → 发送到服务器 → 处理响应 | 管理 MCP 服务器提供的资源，包括读取资源内容、列出可用资源等 | 中 |
| 提示管理 | 管理 MCP 服务器提供的提示模板 | 输入：提示名称和参数<br>输出：提示消息<br>流程：构建提示请求 → 发送到服务器 → 处理响应 | 管理 MCP 服务器提供的提示模板，包括获取提示内容、列出可用提示等 | 中 |
| 服务器监控 | 监控 MCP 服务器的状态和健康状况 | 输入：服务器连接<br>输出：服务器状态<br>流程：定期检查连接 → 验证响应 → 更新状态 | 监控 MCP 服务器的状态和健康状况，及时发现和处理服务器异常 | 中 |

## 3. 核心流程

### 3.1 MCP 服务器启动流程

```mermaid
flowchart TD
    A[接收启动请求] --> B[验证服务器配置]
    B --> C[启动服务器进程]
    C --> D[初始化 MCP 连接]
    D --> E[握手和能力协商]
    E --> F[刷新工具列表]
    F --> G[刷新资源列表]
    G --> H[刷新提示列表]
    H --> I[标记服务器为运行状态]
```

### 3.2 工具调用流程

```mermaid
flowchart TD
    A[接收工具调用请求] --> B[验证服务器状态]
    B --> C[构建工具调用请求]
    C --> D[发送请求到 MCP 服务器]
    D --> E[处理服务器响应]
    E --> F[解析工具执行结果]
    F --> G[返回执行结果]
```

### 3.3 服务器管理流程

```mermaid
flowchart TD
    A[接收服务器操作请求] --> B{操作类型}
    B -->|注册| C[验证配置]
    C --> D[存储配置]
    B -->|启动| E[检查配置]
    E --> F[启动服务器]
    B -->|停止| G[检查服务器状态]
    G --> H[停止服务器]
    B -->|删除| I[检查服务器状态]
    I --> J[停止服务器]
    J --> K[删除配置]
    D --> L[返回操作结果]
    F --> L
    H --> L
    K --> L
```

## 4. 用户接口

### 4.1 命令行接口

| 命令 | 参数 | 描述 | 示例 |
|------|------|------|------|
| mcp register | --name <名称> --command <命令> --args <参数> | 注册 MCP 服务器 | `WoAgent mcp register --name "test" --command "node" --args "server.js"` |
| mcp start | --name <名称> | 启动 MCP 服务器 | `WoAgent mcp start --name "test"` |
| mcp stop | --name <名称> | 停止 MCP 服务器 | `WoAgent mcp stop --name "test"` |
| mcp list | | 列出所有 MCP 服务器 | `WoAgent mcp list` |
| mcp tools | --name <名称> | 列出 MCP 服务器提供的工具 | `WoAgent mcp tools --name "test"` |
| mcp resources | --name <名称> | 列出 MCP 服务器提供的资源 | `WoAgent mcp resources --name "test"` |
| mcp prompts | --name <名称> | 列出 MCP 服务器提供的提示 | `WoAgent mcp prompts --name "test"` |
| mcp call | --name <服务器名称> --tool <工具名称> --args <参数> | 调用 MCP 工具 | `WoAgent mcp call --name "test" --tool "web_search" --args '{"query": "test"}'` |

### 4.2 Web API

| 端点 | 方法 | 描述 | 请求体 | 响应体 |
|------|------|------|--------|--------|
| /api/mcp/servers | POST | 注册 MCP 服务器 | `{"name": "test", "command": "node", "args": ["server.js"]}` | `{"status": "success"}` |
| /api/mcp/servers | GET | 列出 MCP 服务器 | N/A | `{"servers": [{"name": "test", "status": "running"}]}` |
| /api/mcp/servers/{name} | GET | 获取 MCP 服务器详情 | N/A | `{"name": "test", "status": "running", "tools": [...]}` |
| /api/mcp/servers/{name} | DELETE | 删除 MCP 服务器 | N/A | `{"status": "success"}` |
| /api/mcp/servers/{name}/start | POST | 启动 MCP 服务器 | N/A | `{"status": "success"}` |
| /api/mcp/servers/{name}/stop | POST | 停止 MCP 服务器 | N/A | `{"status": "success"}` |
| /api/mcp/servers/{name}/tools | GET | 列出 MCP 服务器提供的工具 | N/A | `{"tools": [...]}` |
| /api/mcp/servers/{name}/resources | GET | 列出 MCP 服务器提供的资源 | N/A | `{"resources": [...]}` |
| /api/mcp/servers/{name}/prompts | GET | 列出 MCP 服务器提供的提示 | N/A | `{"prompts": [...]}` |
| /api/mcp/call | POST | 调用 MCP 工具 | `{"server": "test", "tool": "web_search", "arguments": {"query": "test"}}` | `{"result": {...}}` |

### 4.3 内部接口

| 接口 | 方法 | 描述 | 参数 | 返回值 |
|------|------|------|------|--------|
| MCPClient | start | 启动 MCP 客户端 | config: MCPServerConfig | Mono<Void> |
| MCPClient | stop | 停止 MCP 客户端 | 无 | Mono<Void> |
| MCPClient | refreshTools | 刷新工具列表 | 无 | Mono<Void> |
| MCPClient | refreshResources | 刷新资源列表 | 无 | Mono<Void> |
| MCPClient | refreshPrompts | 刷新提示列表 | 无 | Mono<Void> |
| MCPClient | callTool | 调用工具 | name: String, arguments: Optional<JsonObject> | Mono<ToolCallResult> |
| MCPClient | readResource | 读取资源 | uri: String | Mono<ContentBlock> |
| MCPClient | getPrompt | 获取提示 | name: String, arguments: Optional<Map<String, String>> | Mono<List<PromptMessage>> |
| MCPManager | registerServer | 注册 MCP 服务器 | config: MCPServerConfig | Mono<Void> |
| MCPManager | startServer | 启动 MCP 服务器 | name: String | Mono<Void> |
| MCPManager | stopServer | 停止 MCP 服务器 | name: String | Mono<Void> |
| MCPManager | callTool | 调用 MCP 工具 | serverName: String, toolName: String, arguments: Optional<JsonObject> | Mono<ToolCallResult> |
| MCPManager | getRunningServers | 获取运行中的服务器 | 无 | Mono<List<String>> |
| MCPManager | get_all_tools | 获取所有服务器的工具 | 无 | Mono<Map<String, List<ToolDefinition>>> |
| MCPToolAdapter | adaptTool | 将 MCP 工具适配到 WoAgent 工具 | tool: MCPTool | Mono<Tool> |

## 5. 实现计划

### 5.1 开发阶段

| 阶段 | 任务 | 预计时长 | 依赖 | 输出 |
|------|------|----------|------|------|
| 阶段 1 | MCP 模块基础框架搭建 | 2 天 | 基础项目结构 | MCPClient.java, MCPManager.java |
| 阶段 2 | 协议核心实现 | 3 天 | 阶段 1 | MCP 协议核心逻辑 |
| 阶段 3 | MCP 客户端实现 | 3 天 | 阶段 2 | 完整的 MCP 客户端 |
| 阶段 4 | MCP 管理器实现 | 2 天 | 阶段 3 | 完整的 MCP 管理器 |
| 阶段 5 | 工具适配器实现 | 2 天 | 阶段 3 | MCP 工具到 WoAgent 工具的适配器 |
| 阶段 6 | 服务器存储实现 | 2 天 | 阶段 1 | MCP 服务器配置和状态存储 |
| 阶段 7 | 命令行接口实现 | 2 天 | 阶段 4, 5 | MCP 相关的命令行命令 |
| 阶段 8 | Web API 实现 | 2 天 | 阶段 4, 5 | MCP 相关的 REST API |
| 阶段 9 | 测试和优化 | 3 天 | 所有阶段 | 测试报告和性能优化 |

### 5.2 子任务分解

| 子任务 | 描述 | 负责模块 | 预计时长 | 依赖 |
|--------|------|----------|----------|------|
| S1-1 | 搭建 MCP 模块基础框架 | MCP 模块 | 1 天 | 基础项目结构 |
| S1-2 | 定义核心数据结构 | MCP 模块 | 1 天 | S1-1 |
| S2-1 | 实现 MCP 协议模型 | 协议实现 | 1 天 | S1-2 |
| S2-2 | 实现请求/响应处理 | 协议实现 | 1 天 | S2-1 |
| S2-3 | 实现初始化和能力协商 | 协议实现 | 1 天 | S2-2 |
| S3-1 | 实现 MCP 客户端连接管理 | MCP 客户端 | 1 天 | S2-3 |
| S3-2 | 实现工具发现和调用 | MCP 客户端 | 1 天 | S3-1 |
| S3-3 | 实现资源和提示管理 | MCP 客户端 | 1 天 | S3-2 |
| S4-1 | 实现 MCP 服务器管理 | MCP 管理器 | 1 天 | S3-3 |
| S4-2 | 实现多服务器协调 | MCP 管理器 | 1 天 | S4-1 |
| S5-1 | 实现工具适配逻辑 | 工具适配器 | 1 天 | S3-2 |
| S5-2 | 实现适配器注册 | 工具适配器 | 1 天 | S5-1 |
| S6-1 | 实现服务器配置存储 | 服务器存储 | 1 天 | S1-2 |
| S6-2 | 实现服务器状态管理 | 服务器存储 | 1 天 | S6-1 |
| S7-1 | 实现 MCP 相关命令行命令 | 命令行接口 | 2 天 | S4-2, S5-2 |
| S8-1 | 实现 MCP 相关 REST API | Web API | 2 天 | S4-2, S5-2 |
| S9-1 | 编写单元测试 | 测试 | 1 天 | 所有模块 |
| S9-2 | 编写集成测试 | 测试 | 1 天 | S9-1 |
| S9-3 | 性能测试和优化 | 测试 | 1 天 | S9-2 |

## 6. 测试计划

### 6.1 测试目标

- 验证 MCP 客户端能够正确连接和通信 MCP 服务器
- 验证 MCP 管理器能够正确管理多个 MCP 服务器
- 验证工具适配器能够正确适配 MCP 工具到 WoAgent 工具系统
- 验证工具调用流程能够正确执行工具并处理结果
- 验证资源和提示管理功能能够正确处理资源和提示
- 验证命令行接口和 Web API 能够正确处理 MCP 相关操作
- 验证系统在不同场景下的性能和稳定性

### 6.2 测试用例

| 测试用例 | 测试目标 | 测试步骤 | 预期结果 | 优先级 |
|----------|----------|----------|----------|--------|
| MCP 客户端基本功能测试 | 验证 MCP 客户端基本功能 | 1. 创建 MCP 客户端<br>2. 连接服务器<br>3. 检查连接状态 | MCP 客户端能够正确连接服务器 | 高 |
| 工具发现测试 | 验证工具发现功能 | 1. 连接 MCP 服务器<br>2. 调用工具发现<br>3. 检查工具列表 | 系统能够正确发现 MCP 服务器提供的工具 | 高 |
| 工具调用测试 | 验证工具调用功能 | 1. 连接 MCP 服务器<br>2. 调用工具<br>3. 检查调用结果 | 系统能够正确调用 MCP 工具并获取结果 | 高 |
| 资源管理测试 | 验证资源管理功能 | 1. 连接 MCP 服务器<br>2. 读取资源<br>3. 检查资源内容 | 系统能够正确读取 MCP 服务器提供的资源 | 中 |
| 提示管理测试 | 验证提示管理功能 | 1. 连接 MCP 服务器<br>2. 获取提示<br>3. 检查提示内容 | 系统能够正确获取 MCP 服务器提供的提示 | 中 |
| MCP 管理器测试 | 验证 MCP 管理器功能 | 1. 注册多个服务器<br>2. 启动/停止服务器<br>3. 检查服务器状态 | MCP 管理器能够正确管理多个服务器 | 高 |
| 工具适配器测试 | 验证工具适配器功能 | 1. 获取 MCP 工具<br>2. 适配到 WoAgent 工具<br>3. 检查适配结果 | 工具适配器能够正确适配 MCP 工具 | 高 |
| 命令行接口测试 | 验证命令行接口 | 1. 执行各种命令<br>2. 检查命令输出 | 命令行接口能够正确处理 MCP 相关操作 | 中 |
| Web API 测试 | 验证 Web API | 1. 调用各种 API<br>2. 检查 API 响应 | Web API 能够正确处理 MCP 相关操作 | 中 |
| 性能测试 | 验证系统性能 | 1. 执行大量工具调用<br>2. 测量响应时间 | 系统性能满足要求 | 中 |
| 错误处理测试 | 验证错误处理 | 1. 提供无效输入<br>2. 模拟服务器错误<br>3. 检查错误处理 | 系统能够优雅处理错误情况 | 中 |

### 6.3 测试数据

| 测试数据 | 数据描述 | 用途 | 来源 |
|----------|----------|------|------|
| MCP 服务器配置 | 各种 MCP 服务器配置 | 服务器管理测试 | 手动生成 |
| 工具调用参数 | 各种工具调用参数 | 工具调用测试 | 手动生成 |
| 资源 URI | 各种资源 URI | 资源管理测试 | 手动生成 |
| 提示名称和参数 | 各种提示名称和参数 | 提示管理测试 | 手动生成 |
| 错误输入 | 各种无效输入 | 错误处理测试 | 手动生成 |

## 7. 验收标准

### 7.1 功能验收

- [x] MCP 客户端能够正确连接和通信 MCP 服务器
- [ ] MCP 管理器能够正确管理多个 MCP 服务器
- [ ] 工具适配器能够正确适配 MCP 工具到 WoAgent 工具系统
- [x] 工具调用流程能够正确执行工具并处理结果
- [x] 资源和提示管理功能能够正确处理资源和提示
- [ ] 命令行接口和 Web API 能够正确处理 MCP 相关操作
- [x] 系统能够优雅处理错误情况

### 7.2 性能验收

- [x] MCP 服务器启动时间 < 5 秒
- [x] 工具调用响应时间 < 3 秒（取决于服务器性能）
- [ ] 系统能够同时管理至少 5 个 MCP 服务器
- [x] 系统能够同时处理至少 20 个工具调用请求
- [x] 内存使用稳定，无内存泄漏
- [x] CPU 使用率合理，无过度消耗

### 7.3 安全验收

- [ ] MCP 服务器通信经过安全验证
- [x] 工具调用参数经过安全检查
- [x] 敏感信息不被存储或泄露
- [x] 输入验证确保无注入攻击
- [ ] 权限控制确保无未授权访问

## 8. 风险评估

| 风险 | 影响 | 可能性 | 缓解措施 |
|------|------|--------|----------|
| MCP 服务器不稳定 | 影响工具调用可靠性 | 中 | 实现服务器健康检查和自动重连机制 |
| 工具调用超时 | 影响用户体验和系统稳定性 | 中 | 实现工具调用超时机制，设置合理的超时时间 |
| 协议兼容性问题 | 影响与不同 MCP 服务器的通信 | 低 | 严格实现 MCP 协议，增加协议版本协商 |
| 资源消耗过高 | MCP 服务器可能消耗大量资源 | 中 | 实现资源限制和监控机制 |
| 安全漏洞 | MCP 服务器可能存在安全漏洞 | 低 | 实现安全隔离和权限控制 |

## 9. 依赖管理

| 依赖 | 版本 | 用途 | 来源 |
|------|------|------|------|
| Spring Boot | 3.x | 基础框架 | Maven Central |
| Project Reactor | 3.x | 响应式编程 | Maven Central |
| Jackson | 2.x | JSON 序列化 | Maven Central |
| OkHttp | 4.x | HTTP 客户端 | Maven Central |
| SQLite JDBC | 3.x | 本地数据库 | Maven Central |
| Log4j2 | 2.x | 日志记录 | Maven Central |
| Lombok | 1.x | 减少样板代码 | Maven Central |

## 10. 代码规范

- 遵循 Java 代码规范和阿里代码规范
- 使用 Lombok 减少样板代码
- 使用 Project Reactor 实现响应式编程
- 方法和关键逻辑必须有详细的中文注释
- 错误处理使用自定义异常类，提供清晰的错误信息
- 日志记录使用 Log4j2，记录关键操作和错误
- 测试代码放在 tests 目录下，遵循测试规范

## 11. 部署与集成

### 11.1 部署方式

- 作为 WoAgent 模块，随主应用一起部署
- 支持 Jar 包部署和 Docker 容器部署
- 配置通过 application.yml 管理

### 11.2 集成点

- 与命令行接口集成：处理命令行输入的 mcp 命令
- 与 Web API 集成：处理 HTTP 请求的 MCP 相关操作
- 与工具系统集成：为工具系统提供 MCP 工具
- 与核心模块集成：为核心模块提供 MCP 工具执行能力
- 与文件系统集成：存储 MCP 服务器配置和状态

## 12. 监控与维护

### 12.1 监控指标

| 指标 | 描述 | 监控方式 | 阈值 |
|------|------|----------|------|
| MCP 服务器启动时间 | MCP 服务器启动的时间 | Micrometer 指标 | < 5 秒 |
| 工具调用时间 | 工具调用的响应时间 | Micrometer 指标 | < 3 秒 |
| 运行中的服务器数量 | 当前运行中的 MCP 服务器数量 | Micrometer 指标 | 监控趋势 |
| 工具调用错误率 | 工具调用失败的比例 | Micrometer 指标 | < 1% |
| 服务器健康状态 | MCP 服务器的健康状态 | Micrometer 指标 | 监控趋势 |

### 12.2 日志记录

| 日志级别 | 记录内容 | 频率 |
|----------|----------|------|
| INFO | 关键操作，如服务器启动、停止、工具调用 | 每次操作 |
| DEBUG | 详细的处理步骤，如协议握手、请求构建 | 开发环境 |
| WARN | 警告信息，如服务器连接失败、工具调用超时 | 当发生时 |
| ERROR | 错误信息，如服务器启动失败、工具调用错误 | 当发生时 |

### 12.3 常见问题与解决方案

| 问题 | 可能原因 | 解决方案 |
|------|----------|----------|
| MCP 服务器启动失败 | 配置错误或服务器不可用 | 检查配置和服务器状态 |
| 工具调用失败 | 服务器错误或参数无效 | 检查服务器状态和参数 |
| 服务器连接断开 | 网络问题或服务器崩溃 | 实现自动重连机制 |
| 性能下降 | 服务器负载过高 | 增加服务器资源或优化调用频率 |
| 内存泄漏 | 连接未正确关闭 | 检查连接管理代码 |

## 13. 扩展与未来规划

- 支持更多 MCP 协议版本
- 实现 MCP 服务器自动发现机制
- 增加 MCP 服务器集群支持
- 实现工具调用缓存，提高性能
- 增加 MCP 服务器健康检查和自动恢复
- 支持 MCP 服务器负载均衡
- 实现 MCP 工具的智能路由

## 14. 修改履历

| 版本 | 修改日期 | 修改人 | 修改内容 | 备注 |
|------|----------|--------|----------|------|
| 1.1 | 2026-02-25 | 系统自动更新 | 根据最新代码更新实现状态：<br>• ✅ 已完成：MCP 客户端基础功能（连接管理、请求发送、工具调用）<br>• ✅ 已完成：MCP 服务端基础功能（请求处理、工具管理、资源管理）<br>• ✅ 已完成：MCP 协议核心实现（消息格式、错误处理）<br>• ✅ 已完成：MCP 插件管理基础功能<br>• ⚠️ 部分实现：工具调用流程（基础功能已实现，高级功能待完善）<br>• ⚠️ 部分实现：资源和提示管理（基础功能已实现，高级功能待完善）<br>• ❌ 未完成：MCP 管理器（管理多个 MCP 服务器）<br>• ❌ 未完成：工具适配器（将 MCP 工具适配到 WoAgent 工具系统）<br>• ❌ 未完成：服务器存储（持久化存储）<br>• ❌ 未完成：命令行接口<br>• ❌ 未完成：Web API<br>• ❌ 未完成：安全验证和权限控制 | 实现完成度：约 40%
