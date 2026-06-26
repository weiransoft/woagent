# WoAgent 架构详细设计文档

## 1. 架构概述

### 1.1 设计目标

WoAgent 是一个高性能、可扩展的 AI 智能体系统，采用 Java 21 LTS、Spring Boot 3.x、Spring WebFlux 等技术栈，实现模块化、插件化的架构设计。系统支持多智能体协作、多渠道通信、记忆管理、工具集成、技能管理、任务管理、工作流等核心功能。

### 1.2 核心设计原则

| 原则 | 描述 |
|------|------|
| **模块化** | 采用 Maven 多模块结构，实现高内聚低耦合 |
| **响应式** | 基于 Project Reactor 实现全异步非阻塞 |
| **插件化** | 支持动态加载渠道、工具、模型提供商插件 |
| **可观测** | 内置完整的监控、追踪、告警能力 |
| **安全优先** | 多层安全防护，支持 RBAC 和审计日志 |
| **记忆增强** | 实现多类型记忆管理，支持记忆检索和关联 |
| **多渠道集成** | 支持多种通信渠道，如 CLI、WebSocket、Telegram、Discord 等 |
| **智能体协作** | 支持多智能体集群和任务分发 |
| **技能扩展** | 支持技能的注册、执行和管理 |
| **工作流编排** | 支持复杂任务的工作流编排 |

### 1.3 技术栈

| 类别 | 技术 | 版本 | 用途 |
|------|------|------|------|
| 基础平台 | Java | 21 LTS | 开发语言 |
| 应用框架 | Spring Boot | 3.3.x | 应用开发框架 |
| Web 框架 | Spring WebFlux | 3.3.x | 响应式 Web 框架 |
| 数据库 | SQLite | 3.x | 数据存储 |
| 缓存 | Redis + Caffeine | 7.x / 3.x | 多级缓存 |
| ORM | Spring Data JPA | 3.3.x | 数据库访问 |
| 异步编程 | Project Reactor | 3.6.x | 响应式编程 |
| 命令行 | Picocli | 4.x | 命令行解析 |
| JSON | Jackson | 2.x | JSON 序列化 |
| 日志 | Log4j2 | 2.x | 日志系统 |
| 安全 | Spring Security | 6.x | 安全框架 |
| 任务调度 | Quartz | 2.x | 任务调度 |
| 测试 | JUnit 5 + Mockito | 5.x | 单元测试 |
| 构建 | Maven | 3.9.x | 项目构建 |

---

## 2. Maven 多模块结构

### 2.1 模块划分

```
WoAgent/
├── pom.xml                              # 父 POM
├── WoAgent-bom/                           # BOM (Bill of Materials)
│   └── pom.xml
├── WoAgent-common/                        # 公共模块
│   ├── pom.xml
│   └── src/
├── WoAgent-core/                          # 核心模块
│   ├── pom.xml
│   └── src/
├── WoAgent-business/                      # 业务模块
│   ├── pom.xml
│   ├── skills/                          # 技能目录
│   └── src/
├── WoAgent-app/                           # 应用启动模块
│   ├── pom.xml
│   ├── data/                            # 数据目录
│   └── src/
└── docs/                                # 文档目录
    ├── design/                          # 设计文档
    ├── prd/                             # PRD 文档
    └── api/                             # API 文档
```

### 2.2 模块依赖关系

```
                              ┌─────────────┐
                              │  WoAgent-bom  │
                              └──────┬──────┘
                                     │
                              ┌──────▼──────┐
                              │WoAgent-common │
                              └──────┬──────┘
                                     │
                              ┌──────▼──────┐
                              │ WoAgent-core  │
                              └──────┬──────┘
                                     │
                              ┌──────▼──────┐
                              │WoAgent-business│
                              └──────┬──────┘
                                     │
                              ┌──────▼──────┐
                              │  WoAgent-app  │
                              └─────────────┘
```

### 2.3 模块职责说明

| 模块 | 职责 | 依赖模块 | 包名 |
|------|------|----------|------|
| WoAgent-bom | 版本管理，统一依赖版本 | 无 | - |
| WoAgent-common | 公共基础设施，工具类，异常定义 | 无 | com.WoAgent.common |
| WoAgent-core | 核心功能实现，包括智能体、模型提供商、通道管理、记忆系统、上下文管理、成本管理、事件系统、LLM 服务等 | common | com.WoAgent.core |
| WoAgent-business | 业务逻辑实现，包括技能管理、任务管理、工作流、MCP 集成、智能代理集群、工具市场、助手、知识库等 | core | com.WoAgent.business |
| WoAgent-app | 应用启动入口，配置管理，系统初始化 | core, business | com.WoAgent.app |

---

## 3. 核心模块详细设计

### 3.1 WoAgent-bom (Bill of Materials)

统一管理所有模块版本，确保版本一致性。

### 3.2 WoAgent-common (公共模块)

提供所有模块共享的基础设施代码。

**目录结构**：

```
WoAgent-common/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── common/
                        ├── collaboration/        # 协作相关
                        │   ├── ResourceUpdateTask.java
                        │   ├── Task.java
                        │   ├── TaskAssigneeType.java
                        │   ├── TaskPriority.java
                        │   ├── TaskStatus.java
                        │   └── TaskType.java
                        ├── exceptions/           # 异常定义
                        │   ├── BusinessException.java
                        │   ├── ErrorCode.java
                        │   ├── WoAgentException.java
                        │   └── SystemException.java
                        ├── models/               # 基础模型
                        │   ├── PageResponse.java
                        │   └── Response.java
                        └── utils/                # 工具类
                            ├── CollectionUtils.java
                            └── StringUtils.java
```

**核心类设计**：

```java
/**
 * WoAgent 基础异常类
 * 所有业务异常的基类，提供统一的异常处理机制
 */
public class WoAgentException extends RuntimeException {
    
    private final String errorCode;
    private final String errorMessage;

    public WoAgentException(String errorCode, String errorMessage) {
        super(errorMessage);
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    public WoAgentException(String errorCode, String errorMessage, Throwable cause) {
        super(errorMessage, cause);
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    public String getErrorCode() { return errorCode; }
    public String getErrorMessage() { return errorMessage; }
}

/**
 * 统一响应结果
 * 所有 API 返回值的统一封装
 */
public class Response {
    
    private final boolean success;
    private final String errorCode;
    private final String message;
    private final Object data;

    private Response(boolean success, String errorCode, String message, Object data) {
        this.success = success;
        this.errorCode = errorCode;
        this.message = message;
        this.data = data;
    }

    /**
     * 创建成功结果
     */
    public static Response success(Object data) {
        return new Response(true, null, "success", data);
    }

    public static Response success() {
        return new Response(true, null, "success", null);
    }

    /**
     * 创建失败结果
     */
    public static Response error(String errorCode, String message) {
        return new Response(false, errorCode, message, null);
    }

    public boolean isSuccess() { return success; }
    public String getErrorCode() { return errorCode; }
    public String getMessage() { return message; }
    public Object getData() { return data; }
}
```

### 3.3 WoAgent-core (核心模块)

提供智能体、模型提供商、通道管理、记忆系统等核心功能。

**目录结构**：

```
WoAgent-core/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    ├── api/                  # API 接口
                    │   └── web/
                    │       └── PairingController.java
                    └── core/
                        ├── agent/               # 智能体
                        │   ├── tool/
                        │   │   ├── ModelSelectionTool.java
                        │   │   └── ProviderSelectionTool.java
                        │   ├── Agent.java            # 智能体接口
                        │   ├── AgentManager.java     # 智能体管理器
                        │   ├── AgentResponse.java    # 智能体响应
                        │   ├── AgentStatus.java      # 智能体状态
                        │   └── AgentTask.java        # 智能体任务
                        ├── cache/               # 缓存
                        │   ├── CacheConfig.java
                        │   └── CacheService.java
                        ├── channels/            # 通道管理
                        │   ├── adapters/
                        │   │   ├── ApiChannel.java
                        │   │   ├── ConsoleChannel.java
                        │   │   ├── DiscordChannel.java
                        │   │   ├── SignalChannel.java
                        │   │   ├── SlackChannel.java
                        │   │   ├── TelegramChannel.java
                        │   │   ├── WebSocketChannel.java
                        │   │   └── WhatsAppChannel.java
                        │   ├── error/
                        │   │   └── ChannelErrorHandler.java
                        │   ├── monitoring/
                        │   │   └── ChannelMonitor.java
                        │   ├── ratelimit/
                        │   │   └── ChannelRateLimiter.java
                        │   ├── Channel.java            # 通道基类
                        │   ├── ChannelManager.java     # 通道管理器
                        │   └── ChannelMessage.java     # 通道消息
                        ├── concurrency/         # 并发控制
                        │   ├── ConcurrencyControlManager.java
                        │   ├── MemoryOwnerService.java
                        │   └── RuleConcurrencyService.java
                        ├── config/              # 配置管理
                        │   ├── approval/
                        │   │   └── ConfigApprovalManager.java
                        │   ├── ConfigManager.java
                        │   ├── ConfigPermissionManager.java
                        │   ├── WoAgentAgentsConfig.java
                        │   ├── WoAgentLLMConfig.java
                        │   ├── WoAgentLLMProperties.java
                        │   └── LayeredConfigManager.java
                        ├── connector/           # 模型连接器
                        │   ├── ConnectorInput.java
                        │   ├── ConnectorResponse.java
                        │   ├── DefaultModelConnector.java
                        │   ├── ModelConnector.java
                        │   ├── ModelConnectorManager.java
                        │   ├── OllamaConnector.java
                        │   ├── OpenAIConnector.java
                        │   └── VLLMConnector.java
                        ├── context/             # 上下文管理
                        │   ├── CapabilityModel.java
                        │   ├── CollaborationContextBuilder.java
                        │   ├── CollaborationNetwork.java
                        │   ├── ContextInheritor.java
                        │   ├── ContextIsolator.java
                        │   ├── ContextManager.java
                        │   ├── ContextSharingManager.java
                        │   ├── ContextSynchronizer.java
                        │   ├── ContextSynthesizer.java
                        │   ├── DomainKnowledge.java
                        │   ├── DualLayerContextManager.java
                        │   ├── ExperienceRecommender.java
                        │   ├── GlobalContext.java
                        │   ├── HistoricalExperience.java
                        │   ├── KnowledgeGraphBuilder.java
                        │   ├── Session.java
                        │   ├── SessionManager.java
                        │   ├── SubtaskContext.java
                        │   ├── SummarizationMiddleware.java
                        │   ├── TaskContext.java
                        │   ├── ThoughtContextManager.java
                        │   ├── ThoughtProcessRecorder.java
                        │   ├── ThoughtResultSynthesizer.java
                        │   ├── ThoughtStrategyAdjuster.java
                        │   └── UserProfile.java
                        ├── cost/                # 成本管理
                        │   ├── annotation/
                        │   │   └── TrackCost.java
                        │   ├── aspect/
                        │   │   └── CostTrackingAspect.java
                        │   ├── config/
                        │   │   └── CostModuleConfig.java
                        │   ├── enums/
                        │   │   ├── BillingMode.java
                        │   │   └── Currency.java
                        │   ├── model/
                        │   │   ├── BudgetCheckResult.java
                        │   │   ├── BudgetConfig.java
                        │   │   ├── CostRecord.java
                        │   │   ├── CostSummary.java
                        │   │   ├── ModelPricing.java
                        │   │   ├── ModelStats.java
                        │   │   └── ProviderPricing.java
                        │   └── service/
                        │       ├── CostMetricsService.java
                        │       ├── CostStorage.java
                        │       ├── CostTracker.java
                        │       └── TokenCounter.java
                        ├── database/            # 数据库管理
                        │   └── DatabaseManager.java
                        ├── document/            # 文档管理
                        │   ├── DocumentChangeEvent.java
                        │   ├── DocumentChangeListener.java
                        │   ├── DocumentLoader.java
                        │   ├── DocumentSyncManager.java
                        │   └── DocumentWatcher.java
                        ├── entity/              # 实体类
                        │   ├── Agent.java
                        │   ├── ApprovalEntity.java
                        │   ├── ApprovalHistoryEntity.java
                        │   ├── ApprovalPolicyEntity.java
                        │   ├── AuditLogEntity.java
                        │   ├── ChatMessageEntity.java
                        │   ├── ClockEvent.java
                        │   ├── Config.java
                        │   ├── Conversation.java
                        │   ├── CostRecordEntity.java
                        │   ├── Experience.java
                        │   ├── KnowledgeItem.java
                        │   ├── Memory.java
                        │   ├── Message.java
                        │   ├── ModelEntity.java
                        │   ├── ProviderEntity.java
                        │   ├── ResourceUpdateTaskEntity.java
                        │   ├── RuleEntity.java
                        │   ├── RuleExecutionEntity.java
                        │   ├── SkillApprovalEntity.java
                        │   ├── SkillEntity.java
                        │   ├── SoulEntity.java
                        │   ├── SubagentRunEntity.java
                        │   ├── SwarmEntity.java
                        │   ├── SwarmEventEntity.java
                        │   ├── TeamMemberConfig.java
                        │   ├── User.java
                        │   ├── WorkflowEntity.java
                        │   ├── WorkflowExecutionEntity.java
                        │   └── Workspace.java
                        ├── event/               # 事件系统
                        │   ├── BaseEvent.java
                        │   ├── Event.java
                        │   ├── EventBus.java
                        │   ├── EventListener.java
                        │   ├── SecurityEvent.java
                        │   ├── SystemEvent.java
                        │   ├── TaskEvent.java
                        │   ├── WebhookEvent.java
                        │   └── WorkflowEvent.java
                        ├── git/                 # Git 管理
                        │   └── GitManager.java
                        ├── index/               # 索引管理
                        │   └── InvertedIndex.java
                        ├── llm/                 # LLM 服务
                        │   ├── AliyunLLMService.java
                        │   ├── LLMService.java
                        │   ├── LLMServiceManager.java
                        │   ├── OllamaLLMService.java
                        │   ├── OpenAILLMService.java
                        │   └── TestAliyunLLMService.java
                        ├── logging/             # 日志管理
                        │   ├── LogContext.java
                        │   └── LogFilter.java
                        ├── memory/              # 记忆系统
                        │   ├── classification/        # 知识分类
                        │   │   └── KnowledgeClassifier.java
                        │   ├── chunking/              # 记忆分块
                        │   │   └── MemoryChunker.java
                        │   ├── source/                # 来源追踪
                        │   │   └── SourceTracker.java
                        │   ├── tag/                   # 标签管理
                        │   │   └── TagManager.java
                        │   ├── update/                # 知识更新
                        │   │   └── KnowledgeUpdater.java
                        │   ├── EmbeddingService.java     # 嵌入服务
                        │   ├── ExperienceManager.java    # 经验管理
                        │   ├── LocalEmbeddingService.java # 本地嵌入服务
                        │   ├── Memory.java               # 记忆实体
                        │   ├── MemoryHygiene.java        # 记忆卫生
                        │   ├── MemoryManager.java        # 记忆管理器
                        │   ├── MemoryMiddleware.java     # 记忆中间件
                        │   ├── MemorySegment.java        # 记忆片段
                        │   └── MemoryUsage.java          # 记忆使用情况
                        ├── observability/       # 可观测性
                        │   ├── annotation/
                        │   │   ├── Observe.java
                        │   │   └── Trace.java
                        │   ├── aspect/
                        │   │   └── TraceAspect.java
                        │   ├── trace/
                        │   │   ├── DuckDBTraceStore.java
                        │   │   ├── JdbcTraceStore.java
                        │   │   ├── SQLiteTraceStore.java
                        │   │   ├── SpanData.java
                        │   │   ├── SpanEvent.java
                        │   │   ├── TraceData.java
                        │   │   ├── TraceManager.java
                        │   │   ├── TraceQuery.java
                        │   │   ├── TraceStore.java
                        │   │   └── TraceStoreFactory.java
                        │   ├── AlertManager.java
                        │   ├── LogObserver.java
                        │   ├── MetricsService.java
                        │   ├── NoopObserver.java
                        │   ├── Observer.java
                        │   ├── ObserverEvent.java
                        │   ├── ObserverFactory.java
                        │   ├── ObserverMetric.java
                        │   └── TraceObserver.java
                        ├── prompt/              # 提示管理
                        │   ├── ConversationCompactor.java
                        │   ├── PromptCache.java
                        │   ├── PromptOptimizer.java
                        │   ├── TaskType.java
                        │   └── TokenBudgetManager.java
                        ├── provider/            # 模型提供商
                        │   ├── annotation/
                        │   │   └── RegisterProvider.java
                        │   ├── config/
                        │   │   ├── AgentModelConfig.java
                        │   │   └── ProviderConfig.java
                        │   ├── sync/
                        │   │   ├── ModelSyncScheduler.java
                        │   │   └── ModelSyncService.java
                        │   ├── AliyunProvider.java
                        │   ├── AnthropicProvider.java
                        │   ├── DefaultModelProvider.java
                        │   ├── GLMProvider.java
                        │   ├── GeminiProvider.java
                        │   ├── KimiProvider.java
                        │   ├── MinimaxProvider.java
                        │   ├── ModelCaller.java
                        │   ├── ModelInfo.java
                        │   ├── ModelInput.java
                        │   ├── ModelProvider.java
                        │   ├── ModelProviderManager.java
                        │   ├── ModelResponse.java
                        │   ├── OllamaProvider.java
                        │   ├── OpenAIProvider.java
                        │   └── OpenRouterProvider.java
                        └── repository/          # 数据仓库
                            ├── AgentRepository.java
                            ├── ApprovalJpaRepository.java
                            ├── ApprovalRepository.java
                            ├── AuditLogJpaRepository.java
                            ├── ChatMessageJpaRepository.java
                            ├── ClockEventRepository.java
                            ├── ConfigRepository.java
                            ├── ConversationRepository.java
                            ├── CostRecordRepository.java
                            ├── ExperienceRepository.java
                            ├── KnowledgeItemRepository.java
                            ├── MemoryRepository.java
                            └── MessageRepository.java
```

**核心接口设计**：

```java
/**
 * 智能体接口
 */
public interface Agent {

    /**
     * 获取智能体ID
     * @return 智能体ID
     */
    String getAgentId();

    /**
     * 获取智能体名称
     * @return 智能体名称
     */
    String getAgentName();

    /**
     * 获取智能体类型
     * @return 智能体类型
     */
    String getAgentType();

    /**
     * 初始化智能体
     * @param config 配置
     * @return 是否成功
     */
    Mono<Boolean> initialize(Map<String, Object> config);

    /**
     * 启动智能体
     * @return 是否成功
     */
    Mono<Boolean> start();

    /**
     * 停止智能体
     * @return 是否成功
     */
    Mono<Boolean> stop();

    /**
     * 执行任务
     * @param task 任务
     * @param config 配置
     * @return 执行结果
     */
    Mono<AgentResponse> execute(AgentTask task, Map<String, Object> config);

    /**
     * 获取智能体状态
     * @return 智能体状态
     */
    Mono<AgentStatus> getStatus();

    /**
     * 更新智能体配置
     * @param config 配置
     * @return 是否成功
     */
    Mono<Boolean> updateConfig(Map<String, Object> config);

    /**
     * 获取智能体配置
     * @return 智能体配置
     */
    Mono<Map<String, Object>> getConfig();
}

/**
 * 模型供应商接口
 * 定义了模型供应商的基本方法，如 Kimi、MiniMax、OpenAI 等
 */
public interface ModelProvider {

    /**
     * 获取供应商名称
     * @return 供应商名称
     */
    String getProviderName();

    /**
     * 获取供应商类型
     * @return 供应商类型
     */
    String getProviderType();

    /**
     * 获取默认对接方式
     * @return 默认对接方式名称
     */
    String getDefaultConnector();

    /**
     * 设置对接方式
     * @param connector 模型对接方式
     */
    void setConnector(ModelConnector connector);

    /**
     * 获取对接方式
     * @return 模型对接方式
     */
    ModelConnector getConnector();

    /**
     * 初始化供应商
     * @param config 配置
     * @return 是否成功
     */
    Mono<Boolean> initialize(Map<String, Object> config);

    /**
     * 执行模型推理
     * @param modelName 模型名称
     * @param input 输入
     * @param config 配置
     * @return 推理结果
     */
    Mono<ModelResponse> infer(String modelName, ModelInput input, Map<String, Object> config);

    /**
     * 获取模型列表
     * @return 模型列表
     */
    Mono<Map<String, ModelInfo>> getModels();

    /**
     * 检查供应商健康状态
     * @return 健康状态
     */
    Mono<Boolean> healthCheck();

    /**
     * 关闭供应商
     * @return 是否成功
     */
    Mono<Boolean> shutdown();
}

/**
 * 模型输入
 */
public class ModelInput {

    private String prompt;
    private Map<String, Object> parameters;

    /**
     * 构造方法
     */
    public ModelInput() {
    }

    /**
     * 构造方法
     * @param prompt 提示词
     */
    public ModelInput(String prompt) {
        this.prompt = prompt;
    }

    /**
     * 构造方法
     * @param prompt 提示词
     * @param parameters 参数
     */
    public ModelInput(String prompt, Map<String, Object> parameters) {
        this.prompt = prompt;
        this.parameters = parameters;
    }

    /**
     * 获取提示词
     * @return 提示词
     */
    public String getPrompt() {
        return prompt;
    }

    /**
     * 设置提示词
     * @param prompt 提示词
     */
    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    /**
     * 获取参数
     * @return 参数
     */
    public Map<String, Object> getParameters() {
        return parameters;
    }

    /**
     * 设置参数
     * @param parameters 参数
     */
    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }
}

/**
 * 模型响应
 */
public class ModelResponse {

    private String output;
    private Map<String, Object> metadata;
    private boolean success;
    private String errorMessage;

    /**
     * 构造方法
     */
    public ModelResponse() {
    }

    /**
     * 构造方法
     * @param output 输出
     * @param success 是否成功
     */
    public ModelResponse(String output, boolean success) {
        this.output = output;
        this.success = success;
    }

    /**
     * 构造方法
     * @param output 输出
     * @param metadata 元数据
     * @param success 是否成功
     */
    public ModelResponse(String output, Map<String, Object> metadata, boolean success) {
        this.output = output;
        this.metadata = metadata;
        this.success = success;
    }

    /**
     * 构造方法
     * @param success 是否成功
     * @param errorMessage 错误消息
     */
    public ModelResponse(boolean success, String errorMessage) {
        this.success = success;
        this.errorMessage = errorMessage;
    }

    /**
     * 获取输出
     * @return 输出
     */
    public String getOutput() {
        return output;
    }

    /**
     * 设置输出
     * @param output 输出
     */
    public void setOutput(String output) {
        this.output = output;
    }

    /**
     * 获取元数据
     * @return 元数据
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }

    /**
     * 设置元数据
     * @param metadata 元数据
     */
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    /**
     * 是否成功
     * @return 是否成功
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * 设置是否成功
     * @param success 是否成功
     */
    public void setSuccess(boolean success) {
        this.success = success;
    }

    /**
     * 获取错误消息
     * @return 错误消息
     */
    public String getErrorMessage() {
        return errorMessage;
    }

    /**
     * 设置错误消息
     * @param errorMessage 错误消息
     */
    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}

/**
 * 记忆管理器
 * 管理智能体的记忆存储、检索和遗忘
 * 
 * 记忆类型：
 * - EPISODIC（情景记忆）：具体事件和经历
 * - SEMANTIC（语义记忆）：概念和知识
 * - PROCEDURAL（程序记忆）：技能和流程
 * - WORKING（工作记忆）：当前任务的临时信息
 */
@Component
public class MemoryManager {

    private static final Logger log = LoggerFactory.getLogger(MemoryManager.class);

    /**
     * 记忆存储
     */
    private final MemoryRepository memoryRepository;

    /**
     * 嵌入服务
     */
    private final EmbeddingService embeddingService;

    /**
     * 记忆分块器
     */
    private final MemoryChunker memoryChunker;

    /**
     * 缓存服务
     */
    private final CacheService redisCacheService;

    /**
     * 工作记忆过期时间：1小时
     */
    private static final Duration WORKING_MEMORY_EXPIRATION = Duration.ofHours(1);

    /**
     * ObjectMapper 用于序列化/反序列化工作记忆
     */
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 默认衰减率
     */
    private static final double DEFAULT_DECAY_RATE = 0.01;

    /**
     * 最大工作记忆容量
     */
    private static final int MAX_WORKING_MEMORY = 100;

    /**
     * 重排序服务管理器
     */
    private final RerankerManager rerankerManager;

    /**
     * 是否启用重排序
     */
    private boolean rerankingEnabled = true;

    /**
     * 重排序返回top结果数量
     */
    private int defaultTopN = 10;

    /**
     * 知识分类器
     */
    private final KnowledgeClassifier knowledgeClassifier;

    /**
     * 标签管理器
     */
    private final TagManager tagManager;

    public MemoryManager(
            MemoryRepository memoryRepository,
            EmbeddingService embeddingService,
            CacheService redisCacheService,
            RerankerManager rerankerManager,
            KnowledgeClassifier knowledgeClassifier,
            TagManager tagManager) {
        this.memoryRepository = memoryRepository;
        this.embeddingService = embeddingService;
        this.redisCacheService = redisCacheService;
        this.rerankerManager = rerankerManager;
        this.knowledgeClassifier = knowledgeClassifier;
        this.tagManager = tagManager;
        this.memoryChunker = new MemoryChunker();
    }

    /**
     * 设置是否启用重排序
     * @param enabled 是否启用
     */
    public void setRerankingEnabled(boolean enabled) {
        this.rerankingEnabled = enabled;
        log.info("记忆重排序功能: {}", enabled ? "启用" : "禁用");
    }

    /**
     * 设置默认返回结果数量
     * @param topN 数量
     */
    public void setDefaultTopN(int topN) {
        this.defaultTopN = Math.max(1, topN);
    }

    /**
     * 存储记忆
     * @param memory 记忆对象
     * @return 存储后的记忆
     */
    public Mono<Memory> store(Memory memory) {
        return Mono.fromCallable(() -> {
            // 生成嵌入向量
            if (memory.getContent() != null && !memory.getContent().isEmpty()) {
                float[] embedding = embeddingService.generateEmbedding(memory.getContent());
                memory.setEmbedding(floatsToBytes(embedding));
            }
            
            Memory saved = memoryRepository.save(memory);
            
            // 检查保存结果是否为 null
            if (saved == null) {
                log.error("保存记忆失败: memoryRepository.save() 返回 null");
                throw new RuntimeException("保存记忆失败：返回值为 null");
            }
            
            // 自动分类和标签处理
            if (saved.getContent() != null && !saved.getContent().isEmpty()) {
                // 知识分类
                if (knowledgeClassifier != null) {
                    knowledgeClassifier.classify(saved.getContent()).subscribe(classificationResult -> {
                        log.debug("记忆分类结果: {}", classificationResult);
                        // 可以将分类结果存储到记忆的元数据中
                        String metadata = saved.getMetadata();
                        if (metadata == null || metadata.isEmpty()) {
                            metadata = "{}";
                        }
                        // 这里可以更新元数据，添加分类信息
                    });
                }
                
                // 自动添加标签（示例：根据内容关键词添加标签）
                // 这里可以实现更复杂的标签生成逻辑
                if (tagManager != null) {
                    if (saved.getContent().contains("技术") || saved.getContent().contains("Spring") || saved.getContent().contains("框架")) {
                        tagManager.createTag("技术", TagManager.TagDimension.DOMAIN, "技术相关知识").subscribe(tag -> {
                            tagManager.associateTag(saved.getId(), tag.getId()).subscribe();
                        });
                    }
                    if (saved.getContent().contains("产品")) {
                        tagManager.createTag("产品", TagManager.TagDimension.DOMAIN, "产品相关知识").subscribe(tag -> {
                            tagManager.associateTag(saved.getId(), tag.getId()).subscribe();
                        });
                    }
                }
            }
            
            log.debug("存储记忆: id={}, type={}, agentId={}", saved.getId(), saved.getMemoryType(), saved.getAgentId());
            return saved;
        });
    }

    /**
     * 检索记忆
     * @param memoryId 记忆ID
     * @return 记忆对象
     */
    public Mono<Memory> retrieve(String memoryId) {
        return Mono.fromCallable(() -> memoryRepository.findById(memoryId))
                .flatMap(memory -> memory != null ? Mono.just(memory) : Mono.empty());
    }

    /**
     * 语义搜索记忆（支持重排序）
     * @param agentId 智能体ID
     * @param query 查询文本
     * @param limit 返回数量限制
     * @return 相关记忆列表
     */
    public Mono<List<Memory>> semanticSearch(String agentId, String query, int limit) {
        // 实现语义搜索逻辑
        return Mono.empty();
    }

    /**
     * 混合检索（关键词 + 语义，支持重排序）
     * @param agentId 智能体ID
     * @param query 查询文本
     * @param keywords 关键词
     * @param limit 返回数量限制
     * @return 相关记忆列表
     */
    public Mono<List<Memory>> hybridSearch(String agentId, String query, List<String> keywords, int limit) {
        // 实现混合搜索逻辑
        return Mono.empty();
    }

    /**
     * 应用记忆衰减
     * @param agentId 智能体ID
     */
    public Mono<Void> applyDecay(String agentId) {
        // 实现记忆衰减逻辑
        return Mono.empty();
    }

    /**
     * 巩固记忆（增加重要性）
     * @param memoryId 记忆ID
     * @param importance 增加的重要性值
     */
    public Mono<Void> consolidate(String memoryId, int importance) {
        // 实现记忆巩固逻辑
        return Mono.empty();
    }

    /**
     * 关联记忆
     * @param memoryId1 记忆ID 1
     * @param memoryId2 记忆ID 2
     */
    public Mono<Void> associate(String memoryId1, String memoryId2) {
        // 实现记忆关联逻辑
        return Mono.empty();
    }

    /**
     * 存储长文本记忆，自动分块
     * @param agentId 智能体ID
     * @param content 长文本内容
     * @param memoryType 记忆类型
     * @param context 上下文
     * @return 存储的记忆列表
     */
    public Mono<List<Memory>> storeLongText(String agentId, String content, String memoryType, String context) {
        // 实现长文本分块存储逻辑
        return Mono.empty();
    }

    /**
     * 执行记忆卫生清理
     * @param agentId 智能体ID
     * @param config 清理配置
     * @return 清理结果
     */
    public Mono<Map<String, Object>> performMemoryHygiene(String agentId, MemoryHygieneConfig config) {
        // 实现记忆卫生清理逻辑
        return Mono.empty();
    }

    /**
     * 将 float 数组转换为 byte 数组
     * @param floats float 数组
     * @return byte 数组
     */
    private byte[] floatsToBytes(float[] floats) {
        // 实现转换逻辑
        return new byte[0];
    }
}

/**
 * 通道
 */
public class Channel {

    private static final Logger logger = LoggerFactory.getLogger(Channel.class);

    private final String channelId;
    private final String name;
    private final String type;
    private final Sinks.Many<ChannelMessage> sink;
    private final Flux<ChannelMessage> messages;
    private boolean closed;
    private ChannelMonitoringManager monitoringManager;

    /**
     * 构造方法
     * @param channelId 通道ID
     * @param name 通道名称
     * @param type 通道类型
     */
    public Channel(String channelId, String name, String type) {
        this.channelId = channelId;
        this.name = name;
        this.type = type;
        this.sink = Sinks.many().multicast().onBackpressureBuffer();
        this.messages = sink.asFlux();
        this.closed = false;
    }

    /**
     * 获取通道ID
     * @return 通道ID
     */
    public String getChannelId() {
        return channelId;
    }

    /**
     * 获取通道名称
     * @return 通道名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取通道类型
     * @return 通道类型
     */
    public String getType() {
        return type;
    }

    /**
     * 设置监控管理器
     * @param monitoringManager 监控管理器
     */
    public void setMonitoringManager(ChannelMonitoringManager monitoringManager) {
        this.monitoringManager = monitoringManager;
    }

    /**
     * 发送消息
     * @param message 消息
     * @return 是否成功
     */
    public boolean send(ChannelMessage message) {
        if (closed) {
            return false;
        }

        long startTime = System.currentTimeMillis();
        try {
            sink.tryEmitNext(message);
            long processingTime = System.currentTimeMillis() - startTime;
            
            // 记录消息发送
            if (monitoringManager != null) {
                monitoringManager.recordMessageSent(channelId, message, processingTime);
            }
            
            return true;
        } catch (Exception e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("发送消息失败: {}", e.getMessage(), e);
            
            // 记录错误
            if (monitoringManager != null) {
                monitoringManager.recordError(channelId, e.getMessage());
            }
            
            return false;
        }
    }

    /**
     * 订阅消息
     * @return 消息流
     */
    public Flux<ChannelMessage> subscribe() {
        return messages.doOnNext(message -> {
            long startTime = System.currentTimeMillis();
            try {
                // 记录消息接收
                if (monitoringManager != null) {
                    long processingTime = System.currentTimeMillis() - startTime;
                    monitoringManager.recordMessageReceived(channelId, message, processingTime);
                }
            } catch (Exception e) {
                long processingTime = System.currentTimeMillis() - startTime;
                logger.error("处理消息失败: {}", e.getMessage(), e);
                
                // 记录错误
                if (monitoringManager != null) {
                    monitoringManager.recordError(channelId, e.getMessage());
                }
            }
        });
    }

    /**
     * 关闭通道
     */
    public void close() {
        if (!closed) {
            closed = true;
            sink.tryEmitComplete();
        }
    }

    /**
     * 是否关闭
     * @return 是否关闭
     */
    public boolean isClosed() {
        return closed;
    }

    /**
     * 发送消息（供适配器使用）
     * @param message 消息
     */
    public void sendMessage(ChannelMessage message) {
        // 默认实现调用父类的send方法，子类可以重写
        send(message);
    }

    /**
     * 接收消息
     * @param message 消息
     */
    public void receiveMessage(ChannelMessage message) {
        // 默认实现为空，子类可以重写
    }

    /**
     * 添加消息监听器
     * @param listener 监听器
     */
    public void addMessageListener(MessageListener listener) {
        // 默认实现为空，子类可以重写
    }

    /**
     * 移除消息监听器
     * @param listener 监听器
     */
    public void removeMessageListener(MessageListener listener) {
        // 默认实现为空，子类可以重写
    }

    /**
     * 连接
     */
    public void connect() {
        // 默认实现为空，子类可以重写
    }

    /**
     * 断开连接
     */
    public void disconnect() {
        // 默认实现为空，子类可以重写
    }

    /**
     * 是否已连接
     * @return 连接状态
     */
    public boolean isConnected() {
        // 默认实现返回false，子类可以重写
        return false;
    }

    /**
     * 连接
     */
    public void connect();

    /**
     * 断开连接
     */
    public void disconnect();

    /**
     * 是否已连接
     * @return 连接状态
     */
    public boolean isConnected();
}
```

### 3.4 WoAgent-business (业务模块)

提供技能管理、任务管理、工作流、MCP 集成等业务逻辑实现。

**目录结构**：

```
WoAgent-business/
├── pom.xml
├── skills/                             # 技能目录
│   ├── test-execution/
│   ├── test-skill/
│   ├── test-skill-2/
│   ├── test-skill-3/
│   └── test-skill-a/
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── business/
                        ├── agent/              # 智能体模板
                        │   └── template/
                        │       └── AgentTemplate.java
                        ├── approval/           # 审批管理
                        │   └── ApprovalManager.java
                        ├── assistant/          # 助手
                        │   ├── tools/
                        │   │   └── AssistantTools.java
                        │   └── LLMAssistant.java
                        ├── knowledge/          # 知识库
                        │   ├── KnowledgeBase.java
                        │   └── KnowledgeItem.java
                        ├── mcp/                # MCP 集成
                        │   ├── McpClient.java
                        │   ├── McpManager.java
                        │   ├── McpMessage.java
                        │   ├── McpRequest.java
                        │   ├── McpResponse.java
                        │   ├── McpServer.java
                        │   ├── McpServerStore.java
                        │   └── McpToolAdapter.java
                        ├── skill/              # 技能管理
                        │   ├── ClawHubClient.java
                        │   ├── Skill.java
                        │   ├── SkillExecutionContext.java
                        │   ├── SkillExecutionResult.java
                        │   ├── SkillExecutor.java
                        │   ├── SkillForge.java
                        │   ├── SkillManager.java
                        │   ├── SkillParameter.java
                        │   ├── SkillRegistry.java
                        │   └── SkillStep.java
                        ├── store/              # 存储管理
                        │   ├── StoreItem.java
                        │   └── StoreManager.java
                        ├── swarm/              # 智能体集群
                        │   ├── context/
                        │   │   ├── AgentContext.java
                        │   │   ├── ContextBuilder.java
                        │   │   ├── ContextMessage.java
                        │   │   ├── ContextSnapshot.java
                        │   │   └── ContextTemplate.java
                        │   ├── llm/
                        │   │   ├── AgentLLMClient.java
                        │   │   └── RateLimiter.java
                        │   ├── monitor/
                        │   │   ├── Alert.java
                        │   │   ├── AlertRule.java
                        │   │   ├── Metric.java
                        │   │   └── MetricPoint.java
                        │   ├── planning/
                        │   │   ├── GeneratedPhase.java
                        │   │   ├── HistoricalData.java
                        │   │   ├── KnowledgeEntry.java
                        │   │   ├── SubTask.java
                        │   │   └── TaskComplexity.java
                        │   ├── scheduler/
                        │   │   ├── LaneQueue.java
                        │   │   └── LaneTask.java
                        │   ├── security/
                        │   │   ├── AccessToken.java
                        │   │   ├── AuditLog.java
                        │   │   ├── EncryptedData.java
                        │   │   └── PermissionSet.java
                        │   ├── store/
                        │   │   ├── ChatMessage.java
                        │   │   ├── JpaSwarmStore.java
                        │   │   ├── SwarmEvent.java
                        │   │   └── SwarmStore.java
                        │   ├── workflow/
                        │   │   ├── Deliverable.java
                        │   │   ├── Workflow.java
                        │   │   ├── WorkflowEngine.java
                        │   │   └── WorkflowPhase.java
                        │   ├── ConsensusManager.java
                        │   ├── SubagentRun.java
                        │   ├── Swarm.java
                        │   ├── SwarmManager.java
                        │   ├── TaskQueueItem.java
                        │   └── TaskScheduler.java
                        ├── task/               # 任务管理
                        │   ├── entity/
                        │   │   ├── TaskEntity.java
                        │   │   └── TaskHistoryEntity.java
                        │   ├── repository/
                        │   │   └── TaskRepository.java
                        │   ├── DependencyGraph.java
                        │   ├── ParsedTaskAction.java
                        │   ├── Task.java
                        │   ├── TaskActionType.java
                        │   ├── TaskAssigneeType.java
                        │   ├── TaskHistoryManager.java
                        │   ├── TaskManager.java
                        │   ├── TaskPriority.java
                        │   ├── TaskProcessingService.java
                        │   ├── TaskScheduler.java
                        │   ├── TaskStats.java
                        │   ├── TaskStatus.java
                        │   ├── TaskType.java
                        │   └── TeamTaskSynchronizer.java
                        ├── toolmarket/         # 工具市场
                        │   ├── ToolInfo.java
                        │   ├── ToolMarketManager.java
                        │   ├── ToolSearchOptions.java
                        │   ├── ToolSource.java
                        │   └── ToolStats.java
                        ├── tools/              # 工具系统
                        │   ├── annotation/
                        │   │   └── RegisterTool.java
                        │   ├── builtin/
                        │   │   ├── FileReadTool.java
                        │   │   ├── FileWriteTool.java
                        │   │   └── ShellTool.java
                        │   ├── chain/
                        │   │   └── ToolChainManager.java
                        │   ├── git/
                        │   │   └── GitTool.java
                        │   ├── rules/
                        │   │   └── RuleTool.java
                        │   ├── smart/
                        │   │   ├── SmartToolManager.java
                        │   │   └── ToolCommand.java
                        │   ├── swarm/
                        │   │   ├── CreateSwarmTool.java
                        │   │   ├── SpawnSubagentTool.java
                        │   │   └── SwarmChatTool.java
                        │   ├── task/
                        │   │   ├── TaskManagementTool.java
                        │   │   └── TaskProcessingTool.java
                        │   ├── Tool.java
                        │   ├── ToolExecutor.java
                        │   ├── ToolParameter.java
                        │   ├── ToolRegistry.java
                        │   └── ToolResult.java
                        └── workflow/           # 工作流
                            ├── ConditionEvaluator.java
                            ├── ConditionNode.java
                            ├── ErrorHandler.java
                            ├── LoopNode.java
                            ├── ParallelNode.java
                            ├── RetryPolicy.java
                            ├── Workflow.java
                            ├── WorkflowEngine.java
                            ├── WorkflowEventManager.java
                            ├── WorkflowExecution.java
                            ├── WorkflowManager.java
                            ├── WorkflowNode.java
                            ├── WorkflowScheduler.java
                            └── WorkflowStats.java
```

**核心接口设计**：

```java
/**
 * 技能管理
 */
public class SkillManager {

    /**
     * 注册技能
     * @param skill 技能
     * @return 是否成功
     */
    public Mono<Boolean> registerSkill(Skill skill);

    /**
     * 执行技能
     * @param skillName 技能名称
     * @param parameters 参数
     * @param context 执行上下文
     * @return 执行结果
     */
    public Mono<SkillExecutionResult> executeSkill(String skillName, Map<String, Object> parameters, SkillExecutionContext context);

    /**
     * 列出所有技能
     * @return 技能列表
     */
    public Flux<Skill> listSkills();

    /**
     * 获取技能信息
     * @param skillName 技能名称
     * @return 技能信息
     */
    public Mono<Skill> getSkill(String skillName);
}

/**
 * 任务管理
 */
public class TaskManager {

    /**
     * 创建任务
     * @param task 任务
     * @return 任务ID
     */
    public Mono<String> createTask(Task task);

    /**
     * 更新任务
     * @param taskId 任务ID
     * @param task 任务
     * @return 是否成功
     */
    public Mono<Boolean> updateTask(String taskId, Task task);

    /**
     * 完成任务
     * @param taskId 任务ID
     * @return 是否成功
     */
    public Mono<Boolean> completeTask(String taskId);

    /**
     * 列出所有任务
     * @param status 任务状态
     * @return 任务列表
     */
    public Flux<Task> listTasks(TaskStatus status);

    /**
     * 获取任务
     * @param taskId 任务ID
     * @return 任务
     */
    public Mono<Task> getTask(String taskId);
}

/**
 * 工作流管理
 */
public class WorkflowManager {

    /**
     * 创建工作流
     * @param workflow 工作流
     * @return 工作流ID
     */
    public Mono<String> createWorkflow(Workflow workflow);

    /**
     * 启动工作流
     * @param workflowId 工作流ID
     * @param parameters 参数
     * @return 执行ID
     */
    public Mono<String> startWorkflow(String workflowId, Map<String, Object> parameters);

    /**
     * 获取工作流执行状态
     * @param executionId 执行ID
     * @return 执行状态
     */
    public Mono<WorkflowExecution> getWorkflowExecution(String executionId);

    /**
     * 列出所有工作流
     * @return 工作流列表
     */
    public Flux<Workflow> listWorkflows();
}

/**
 * MCP 管理
 */
public class McpManager {

    /**
     * 注册 MCP 服务器
     * @param server MCP 服务器
     * @return 是否成功
     */
    public Mono<Boolean> registerServer(McpServer server);

    /**
     * 启动 MCP 服务器
     * @param serverName 服务器名称
     * @return 是否成功
     */
    public Mono<Boolean> startServer(String serverName);

    /**
     * 停止 MCP 服务器
     * @param serverName 服务器名称
     * @return 是否成功
     */
    public Mono<Boolean> stopServer(String serverName);

    /**
     * 调用 MCP 工具
     * @param serverName 服务器名称
     * @param toolName 工具名称
     * @param parameters 参数
     * @return 调用结果
     */
    public Mono<McpResponse> callTool(String serverName, String toolName, Map<String, Object> parameters);
}

/**
 * 智能体集群管理
 */
public class SwarmManager {

    /**
     * 创建集群
     * @param swarm 集群
     * @return 集群ID
     */
    public Mono<String> createSwarm(Swarm swarm);

    /**
     * 启动集群
     * @param swarmId 集群ID
     * @return 是否成功
     */
    public Mono<Boolean> startSwarm(String swarmId);

    /**
     * 停止集群
     * @param swarmId 集群ID
     * @return 是否成功
     */
    public Mono<Boolean> stopSwarm(String swarmId);

    /**
     * 生成子智能体
     * @param swarmId 集群ID
     * @param subagent 子智能体
     * @return 子智能体运行ID
     */
    public Mono<String> spawnSubagent(String swarmId, SubagentRun subagent);
}
```

### 3.5 WoAgent-app (应用启动模块)

提供应用启动入口，配置管理，系统初始化等功能。

**目录结构**：

```
WoAgent-app/
├── pom.xml
├── data/                              # 数据目录
│   └── security/
│       ├── role_permissions.json
│       ├── user_permissions.json
│       └── user_roles.json
└── src/
    └── main/
        ├── java/
        │   └── com/
        │       └── WoAgent/
        │           └── app/
        │               ├── config/
        │               │   └── AppJpaConfig.java
        │               └── WoAgentApplication.java
        └── resources/
            ├── workflow-templates/     # 工作流模板
            │   └── task_processing_workflow.yaml
            ├── agent-templates.yml     # 智能体模板
            ├── application.yml         # 应用配置
            ├── approval_schema.sql     # 审批表结构
            ├── logback-spring.xml      # 日志配置
            └── schema.sql             # 数据库表结构
```

**核心类设计**：

```java
/**
 * WoAgent 应用主类
 */
@SpringBootApplication
@EnableJpaRepositories(basePackages = "com.WoAgent.core.repository")
@EntityScan(basePackages = "com.WoAgent.core.entity")
public class WoAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(WoAgentApplication.class, args);
    }

    @Bean
    public CommandLineRunner commandLineRunner(ApplicationContext ctx) {
        return args -> {
            System.out.println("WoAgent 应用启动成功！");
            // 初始化系统组件
            initializeSystem(ctx);
        };
    }

    private void initializeSystem(ApplicationContext ctx) {
        // 初始化智能体
        AgentManager agentManager = ctx.getBean(AgentManager.class);
        // 初始化模型提供商
        ModelProviderManager providerManager = ctx.getBean(ModelProviderManager.class);
        // 初始化通道
        ChannelManager channelManager = ctx.getBean(ChannelManager.class);
        // 初始化技能
        SkillManager skillManager = ctx.getBean(SkillManager.class);
        // 初始化工作流
        WorkflowManager workflowManager = ctx.getBean(WorkflowManager.class);
        
        System.out.println("系统初始化完成！");
    }
}

/**
 * 应用 JPA 配置
 */
@Configuration
@EnableJpaRepositories(basePackages = "com.WoAgent.core.repository")
@EntityScan(basePackages = "com.WoAgent.core.entity")
public class AppJpaConfig {

    @Bean
    public DataSource dataSource() {
        // 配置数据源
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:sqlite:mem:WoAgent?cache=shared");
        config.setUsername("");
        config.setPassword("");
        return new HikariDataSource(config);
    }

    @Bean
    public EntityManagerFactory entityManagerFactory() {
        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource());
        factory.setPackagesToScan("com.WoAgent.core.entity");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.afterPropertiesSet();
        return factory.getObject();
    }

    @Bean
    public PlatformTransactionManager transactionManager() {
        JpaTransactionManager transactionManager = new JpaTransactionManager();
        transactionManager.setEntityManagerFactory(entityManagerFactory());
        return transactionManager;
    }
}
```

**配置文件示例**：

```yaml
# application.yml
spring:
  application:
    name: WoAgent
  datasource:
    url: jdbc:sqlite:WoAgent.db
    username: 
    password:
    driver-class-name: org.sqlite.JDBC
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true
    database-platform: org.hibernate.community.dialect.SQLiteDialect

WoAgent:
  agent:
    defaultModel: gpt-4o
    defaultProvider: openai
  providers:
    openai:
      apiKey: ${OPENAI_API_KEY}
      baseUrl: https://api.openai.com/v1
    ollama:
      baseUrl: http://localhost:11434
  channels:
    cli:
      enabled: true
    websocket:
      enabled: true
      port: 8080
  memory:
    embedding:
      provider: openai
      model: text-embedding-3-small
  workflow:
    defaultTemplate: task_processing_workflow
```

**目录结构**：

```
WoAgent-mcp/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── mcp/
                        ├── client/              # MCP 客户端
                        │   ├── MCPClient.java
                        │   ├── MCPClientConfig.java
                        │   ├── MCPConnection.java
                        │   └── MCPProcess.java
                        ├── manager/             # MCP 管理器
                        │   ├── MCPManager.java
                        │   ├── MCPServerRegistry.java
                        │   └── MCPServerMonitor.java
                        ├── protocol/            # 协议实现
                        │   ├── MCPProtocol.java
                        │   ├── MCPRequest.java
                        │   ├── MCPResponse.java
                        │   ├── InitializeRequest.java
                        │   ├── InitializeResponse.java
                        │   ├── ToolCallRequest.java
                        │   └── ToolCallResponse.java
                        ├── adapter/             # 工具适配器
                        │   ├── MCPToolAdapter.java
                        │   ├── MCPToolDefinition.java
                        │   └── MCPToolExecutor.java
                        ├── resource/            # 资源管理
                        │   ├── ResourceManager.java
                        │   └── ResourceReader.java
                        ├── prompt/              # 提示管理
                        │   ├── PromptManager.java
                        │   └── PromptTemplate.java
                        └── store/               # 存储层
                            ├── MCPServerStore.java
                            └── MCPServerEntity.java
```

**核心接口设计**：

```java
/**
 * MCP 客户端接口
 * 与单个 MCP 服务器通信，管理连接生命周期
 */
public interface MCPClient {
    
    /**
     * 启动客户端并连接服务器
     * @return 启动结果
     */
    Mono<Void> start();
    
    /**
     * 停止客户端并断开连接
     * @return 停止结果
     */
    Mono<Void> stop();
    
    /**
     * 获取服务器名称
     * @return 服务器名称
     */
    String getServerName();
    
    /**
     * 获取服务器状态
     * @return 服务器状态
     */
    Mono<MCPServerStatus> getStatus();
    
    /**
     * 刷新工具列表
     * @return 操作结果
     */
    Mono<Void> refreshTools();
    
    /**
     * 获取工具列表
     * @return 工具定义列表
     */
    Flux<MCPToolDefinition> getTools();
    
    /**
     * 调用工具
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @return 调用结果
     */
    Mono<ToolCallResult> callTool(String toolName, JsonObject arguments);
    
    /**
     * 刷新资源列表
     * @return 操作结果
     */
    Mono<Void> refreshResources();
    
    /**
     * 获取资源列表
     * @return 资源列表
     */
    Flux<MCPResource> getResources();
    
    /**
     * 读取资源
     * @param uri 资源 URI
     * @return 资源内容
     */
    Mono<ResourceContent> readResource(String uri);
    
    /**
     * 刷新提示列表
     * @return 操作结果
     */
    Mono<Void> refreshPrompts();
    
    /**
     * 获取提示列表
     * @return 提示列表
     */
    Flux<MCPPrompt> getPrompts();
    
    /**
     * 获取提示内容
     * @param name 提示名称
     * @param arguments 提示参数
     * @return 提示消息列表
     */
    Flux<PromptMessage> getPrompt(String name, Map<String, String> arguments);
}

/**
 * MCP 管理器接口
 * 管理多个 MCP 服务器，提供统一的服务器管理入口
 */
public interface MCPManager {
    
    /**
     * 注册 MCP 服务器
     * @param config 服务器配置
     * @return 操作结果
     */
    Mono<Void> registerServer(MCPServerConfig config);
    
    /**
     * 启动 MCP 服务器
     * @param name 服务器名称
     * @return 操作结果
     */
    Mono<Void> startServer(String name);
    
    /**
     * 停止 MCP 服务器
     * @param name 服务器名称
     * @return 操作结果
     */
    Mono<Void> stopServer(String name);
    
    /**
     * 移除 MCP 服务器
     * @param name 服务器名称
     * @return 操作结果
     */
    Mono<Void> removeServer(String name);
    
    /**
     * 获取 MCP 客户端
     * @param name 服务器名称
     * @return MCP 客户端
     */
    Mono<MCPClient> getClient(String name);
    
    /**
     * 获取所有运行中的服务器
     * @return 服务器名称列表
     */
    Flux<String> getRunningServers();
    
    /**
     * 获取所有工具
     * @return 服务器名称到工具列表的映射
     */
    Mono<Map<String, List<MCPToolDefinition>>> getAllTools();
    
    /**
     * 调用 MCP 工具
     * @param serverName 服务器名称
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @return 调用结果
     */
    Mono<ToolCallResult> callTool(String serverName, String toolName, JsonObject arguments);
}

/**
 * MCP 工具适配器接口
 * 将 MCP 工具适配到 WoAgent 工具系统，实现协议转换
 */
public interface MCPToolAdapter {
    
    /**
     * 适配 MCP 工具为 WoAgent 工具
     * @param serverName 服务器名称
     * @param mcpTool MCP 工具定义
     * @return WoAgent 工具定义
     */
    Mono<ToolDefinition> adapt(String serverName, MCPToolDefinition mcpTool);
    
    /**
     * 批量适配工具
     * @param tools MCP 工具映射
     * @return WoAgent 工具列表
     */
    Flux<ToolDefinition> adaptAll(Map<String, List<MCPToolDefinition>> tools);
}

/**
 * MCP 服务器配置
 * 定义 MCP 服务器的启动参数和运行时配置
 */
@Data
@Builder
public class MCPServerConfig {
    
    private String name;                    // 服务器名称
    private String command;                 // 启动命令
    private List<String> args;              // 命令参数
    private Map<String, String> env;        // 环境变量
    private Duration startupTimeout;        // 启动超时（默认 30 秒）
    private Duration callTimeout;           // 调用超时（默认 60 秒）
    private boolean autoStart;              // 是否自动启动
    private boolean enabled;                // 是否启用
}

/**
 * MCP 工具定义
 * 描述 MCP 服务器提供的工具
 */
@Data
@Builder
public class MCPToolDefinition {
    
    private String name;                    // 工具名称
    private String description;             // 工具描述
    private JsonObject inputSchema;         // 输入 Schema (JSON Schema)
    private String serverName;              // 所属服务器
}

/**
 * MCP 服务器状态枚举
 */
public enum MCPServerStatus {
    STOPPED,        // 已停止
    STARTING,       // 启动中
    RUNNING,        // 运行中
    ERROR,          // 错误
    STOPPING        // 停止中
}
```

### 3.5 WoAgent-tools (工具系统模块)

管理内置工具和外部工具的注册、执行和权限控制。

**目录结构**：

```
WoAgent-tools/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── tools/
                        ├── api/                # 工具 API
                        │   ├── Tool.java
                        │   ├── ToolDefinition.java
                        │   ├── ToolExecutor.java
                        │   ├── ToolResult.java
                        │   └── ToolContext.java
                        ├── registry/           # 工具注册表
                        │   ├── ToolRegistry.java
                        │   ├── ToolCategory.java
                        │   └── ToolMetadata.java
                        ├── builtin/            # 内置工具
                        │   ├── file/
                        │   │   ├── FileReadTool.java
                        │   │   ├── FileWriteTool.java
                        │   │   └── FileSearchTool.java
                        │   ├── process/
                        │   │   ├── ProcessExecuteTool.java
                        │   │   └── ProcessKillTool.java
                        │   ├── web/
                        │   │   ├── WebSearchTool.java
                        │   │   └── WebFetchTool.java
                        │   └── code/
                        │       ├── CodeExecuteTool.java
                        │       └── CodeAnalyzeTool.java
                        ├── permission/         # 权限管理
                        │   ├── ToolPermission.java
                        │   ├── PermissionManager.java
                        │   └── PermissionPolicy.java
                        └── executor/           # 执行器
                            ├── ToolExecutorImpl.java
                            ├── ToolExecutionMonitor.java
                            └── ToolExecutionResult.java
```

**核心接口设计**：

```java
/**
 * 工具接口
 * 定义工具的基本操作，所有工具必须实现此接口
 */
public interface Tool {
    
    /**
     * 获取工具定义
     * @return 工具定义
     */
    ToolDefinition getDefinition();
    
    /**
     * 执行工具
     * @param context 执行上下文
     * @param arguments 工具参数
     * @return 执行结果
     */
    Mono<ToolResult> execute(ToolContext context, Map<String, Object> arguments);
    
    /**
     * 验证参数
     * @param arguments 工具参数
     * @return 验证结果
     */
    Mono<Boolean> validate(Map<String, Object> arguments);
}

/**
 * 工具定义
 * 描述工具的元信息和参数规范
 */
@Data
@Builder
public class ToolDefinition {
    
    private String name;                    // 工具名称
    private String description;             // 工具描述
    private JsonObject parameters;          // 参数 Schema (JSON Schema)
    private ToolCategory category;          // 工具分类
    private List<String> requiredParams;    // 必需参数
    private boolean dangerous;              // 是否危险操作
    private Duration timeout;               // 执行超时
}

/**
 * 工具注册表接口
 * 管理工具的注册和查找
 */
public interface ToolRegistry {
    
    /**
     * 注册工具
     * @param tool 工具实例
     * @return 操作结果
     */
    Mono<Void> register(Tool tool);
    
    /**
     * 注销工具
     * @param name 工具名称
     * @return 操作结果
     */
    Mono<Void> unregister(String name);
    
    /**
     * 获取工具
     * @param name 工具名称
     * @return 工具实例
     */
    Mono<Tool> getTool(String name);
    
    /**
     * 获取工具定义
     * @param name 工具名称
     * @return 工具定义
     */
    Mono<ToolDefinition> getDefinition(String name);
    
    /**
     * 获取所有工具定义
     * @return 工具定义列表
     */
    Flux<ToolDefinition> getAllDefinitions();
    
    /**
     * 按分类获取工具
     * @param category 工具分类
     * @return 工具定义列表
     */
    Flux<ToolDefinition> getByCategory(ToolCategory category);
}

/**
 * 工具执行器接口
 * 执行工具并管理执行过程
 */
public interface ToolExecutor {
    
    /**
     * 执行工具
     * @param toolName 工具名称
     * @param arguments 工具参数
     * @param context 执行上下文
     * @return 执行结果
     */
    Mono<ToolResult> execute(String toolName, Map<String, Object> arguments, ToolContext context);
    
    /**
     * 批量执行工具
     * @param calls 工具调用列表
     * @param context 执行上下文
     * @return 执行结果列表
     */
    Flux<ToolResult> executeBatch(List<ToolCall> calls, ToolContext context);
}
```

### 3.6 WoAgent-memory (记忆系统模块)

实现短期、中期、长期记忆的存储和检索。

**目录结构**：

```
WoAgent-memory/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── memory/
                        ├── api/                # 记忆 API
                        │   ├── Memory.java
                        │   ├── MemoryEntry.java
                        │   ├── MemoryQuery.java
                        │   └── MemoryCategory.java
                        ├── manager/            # 记忆管理器
                        │   ├── MemoryManager.java
                        │   ├── MemoryStore.java
                        │   └── MemoryCompactor.java
                        ├── store/              # 存储实现
                        │   ├── MemoryRepository.java
                        │   ├── SQLiteMemoryStore.java
                        │   └── RedisMemoryStore.java
                        ├── recall/             # 记忆检索
                        │   ├── MemoryRecaller.java
                        │   ├── RecallStrategy.java
                        │   └── RecallContext.java
                        ├── embedding/          # 向量嵌入
                        │   ├── EmbeddingService.java
                        │   └── EmbeddingModel.java
                        └── consolidation/      # 记忆巩固
                            ├── MemoryConsolidator.java
                            └── ConsolidationRule.java
```

### 3.7 WoAgent-providers (模型提供商模块)

集成各种 AI 模型提供商，支持动态插件配置。

**目录结构**：

```
WoAgent-providers/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── providers/
                        ├── api/                # 提供商 API
                        │   ├── ModelProvider.java
                        │   ├── ModelConfig.java
                        │   ├── ChatRequest.java
                        │   ├── ChatResponse.java
                        │   └── StreamingResponse.java
                        ├── registry/           # 提供商注册表
                        │   ├── ProviderRegistry.java
                        │   └── ProviderMetadata.java
                        ├── openai/             # OpenAI 提供商
                        │   ├── OpenAIProvider.java
                        │   ├── OpenAIConfig.java
                        │   └── OpenAIClient.java
                        ├── anthropic/          # Anthropic 提供商
                        │   ├── AnthropicProvider.java
                        │   ├── AnthropicConfig.java
                        │   └── AnthropicClient.java
                        ├── ollama/             # Ollama 提供商
                        │   ├── OllamaProvider.java
                        │   ├── OllamaConfig.java
                        │   └── OllamaClient.java
                        ├── gemini/             # Gemini 提供商
                        │   ├── GeminiProvider.java
                        │   └── GeminiConfig.java
                        └── openrouter/         # OpenRouter 提供商
                            ├── OpenRouterProvider.java
                            └── OpenRouterConfig.java
```

### 3.8 WoAgent-channels (渠道模块)

管理各种通信渠道，采用插件化架构。

**目录结构**：

```
WoAgent-channels/
├── pom.xml
├── WoAgent-channels-core/             # 渠道核心
│   ├── pom.xml
│   └── src/main/java/com/WoAgent/channels/core/
│       ├── Channel.java
│       ├── ChannelManager.java
│       ├── ChannelConfig.java
│       ├── InboundMessage.java
│       └── OutboundMessage.java
├── WoAgent-channels-cli/              # CLI 渠道
│   ├── pom.xml
│   └── src/main/java/com/WoAgent/channels/cli/
│       └── CLIChannel.java
├── WoAgent-channels-websocket/        # WebSocket 渠道
│   ├── pom.xml
│   └── src/main/java/com/WoAgent/channels/websocket/
│       └── WebSocketChannel.java
├── WoAgent-channels-telegram/         # Telegram 渠道 (插件)
│   ├── pom.xml
│   └── src/main/java/com/WoAgent/channels/telegram/
│       └── TelegramChannel.java
└── WoAgent-channels-discord/          # Discord 渠道 (插件)
    ├── pom.xml
    └── src/main/java/com/WoAgent/channels/discord/
        └── DiscordChannel.java
```

### 3.9 WoAgent-swarm (多代理集群模块)

实现多代理协作、任务分发和共识机制。

**目录结构**：

```
WoAgent-swarm/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── swarm/
                        ├── api/                # Swarm API
                        │   ├── Swarm.java
                        │   ├── SwarmConfig.java
                        │   ├── SwarmMember.java
                        │   └── SwarmResult.java
                        ├── manager/            # Swarm 管理器
                        │   ├── SwarmManager.java
                        │   ├── SwarmRegistry.java
                        │   └── SwarmMonitor.java
                        ├── routing/            # 多代理路由
                        │   ├── AgentRouter.java
                        │   ├── RoutingRule.java
                        │   └── RoutingContext.java
                        ├── subagent/           # 子代理
                        │   ├── SubAgent.java
                        │   ├── SubAgentSpawner.java
                        │   └── SubAgentConfig.java
                        ├── consensus/          # 共识机制
                        │   ├── ConsensusManager.java
                        │   ├── VotingStrategy.java
                        │   └── ConsensusResult.java
                        └── expert/             # 专家代理
                            ├── ExpertAgent.java
                            ├── ExpertManager.java
                            └── ExpertConfig.java
                        └── chat/               # 群聊沟通
                            ├── SwarmChatManager.java
                            ├── SwarmChatMessage.java
                            ├── SwarmMessageType.java
                            ├── ChatSessionConfig.java
                            └── ChatNotification.java
```

### 3.10 WoAgent-workflow (工作流模块)

实现基于 Scrum 的智能体协作工作流。

**目录结构**：

```
WoAgent-workflow/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── workflow/
                        ├── api/                # 工作流 API
                        │   ├── Workflow.java
                        │   ├── WorkflowConfig.java
                        │   ├── Sprint.java
                        │   └── Task.java
                        ├── manager/            # 工作流管理器
                        │   ├── WorkflowManager.java
                        │   ├── WorkflowRegistry.java
                        │   └── WorkflowMonitor.java
                        ├── template/           # 工作流模板
                        │   ├── WorkflowTemplate.java
                        │   ├── ScrumTemplate.java
                        │   ├── RapidPrototypeTemplate.java
                        │   └── ResearchTemplate.java
                        ├── sprint/             # Sprint 管理
                        │   ├── SprintManager.java
                        │   ├── SprintPlanner.java
                        │   └── SprintReview.java
                        ├── chat/               # 群聊协作
                        │   ├── ChatManager.java
                        │   ├── ChatMessage.java
                        │   └── MessageType.java
                        └── consensus/          # 共识决策
                            ├── ConsensusEngine.java
                            ├── VoteManager.java
                            └── DecisionResult.java
```

### 3.11 WoAgent-hitl (人在回路模块)

实现人在回路机制，关键决策需要 BOSS 审批确认。

**目录结构**：

```
WoAgent-hitl/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── hitl/
                        ├── api/                # 人在回路 API
                        │   ├── HumanInTheLoopManager.java
                        │   ├── ApprovalRequest.java
                        │   ├── ApprovalResult.java
                        │   ├── ApprovalType.java
                        │   ├── ApprovalAction.java
                        │   ├── ApprovalStatus.java
                        │   └── ApprovalContext.java
                        ├── manager/            # 审批管理器
                        │   ├── ApprovalManager.java
                        │   ├── ApprovalRegistry.java
                        │   └── ApprovalProcessor.java
                        ├── notification/       # 通知服务
                        │   ├── NotificationService.java
                        │   ├── NotificationChannel.java
                        │   ├── WebSocketNotifier.java
                        │   ├── EmailNotifier.java
                        │   └── DesktopNotifier.java
                        ├── timeout/            # 超时处理
                        │   ├── TimeoutHandler.java
                        │   ├── TimeoutStrategy.java
                        │   └── EscalationManager.java
                        ├── delegation/         # 代理审批
                        │   ├── DelegationManager.java
                        │   ├── DelegationScope.java
                        │   └── DelegationRecord.java
                        └── history/            # 审批历史
                            ├── ApprovalHistory.java
                            └── ApprovalArchive.java
```

### 3.12 WoAgent-knowledge (知识库模块)

实现知识存储、检索和共享。

**目录结构**：

```
WoAgent-knowledge/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── knowledge/
                        ├── api/                # 知识库 API
                        │   ├── KnowledgeBase.java
                        │   ├── KnowledgeEntry.java
                        │   ├── KnowledgeCategory.java
                        │   └── KnowledgeSource.java
                        ├── manager/            # 知识库管理器
                        │   ├── KnowledgeManager.java
                        │   └── KnowledgePromoter.java
                        ├── store/              # 知识存储
                        │   ├── KnowledgeRepository.java
                        │   └── KnowledgeIndexer.java
                        ├── search/             # 知识检索
                        │   ├── KnowledgeSearcher.java
                        │   ├── FullTextSearch.java
                        │   └── SemanticSearch.java
                        ├── experience/         # 经验系统
                        │   ├── ExperienceSystem.java
                        │   ├── Experience.java
                        │   └── ExperienceReplayer.java
                        └── sharing/            # 知识共享
                            ├── KnowledgeSharing.java
                            └── SwarmKnowledge.java
```

### 3.13 WoAgent-cache (缓存模块)

实现多级缓存和 Prompt Caching。

**目录结构**：

```
WoAgent-cache/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── cache/
                        ├── api/                # 缓存 API
                        │   ├── CacheManager.java
                        │   ├── CacheConfig.java
                        │   └── CacheStats.java
                        ├── local/              # 本地缓存
                        │   ├── LocalCache.java
                        │   └── CaffeineCache.java
                        ├── distributed/        # 分布式缓存
                        │   ├── DistributedCache.java
                        │   └── RedisCache.java
                        ├── prompt/             # Prompt 缓存
                        │   ├── PromptCache.java
                        │   ├── AnthropicPromptCache.java
                        │   └── OpenAIPromptCache.java
                        └── multilevel/         # 多级缓存
                            ├── MultiLevelCache.java
                            └── CacheCoordinator.java
```

### 3.14 WoAgent-gateway (网关模块)

实现 API 网关和流量管理。

**目录结构**：

```
WoAgent-gateway/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── gateway/
                        ├── config/             # 网关配置
                        │   ├── GatewayConfig.java
                        │   ├── RouteConfig.java
                        │   └── FilterConfig.java
                        ├── route/              # 路由管理
                        │   ├── RouteLocator.java
                        │   └── RouteHandler.java
                        ├── filter/             # 过滤器
                        │   ├── AuthFilter.java
                        │   ├── RateLimitFilter.java
                        │   ├── LoggingFilter.java
                        │   └── CircuitBreakerFilter.java
                        ├── handler/            # 处理器
                        │   ├── FallbackHandler.java
                        │   └── ErrorHandler.java
                        └── proxy/              # 代理服务
                            ├── ModelProviderProxy.java
                            └── ProxyConfig.java
```

### 3.15 WoAgent-observability (可观测性模块)

实现监控、追踪和告警。

**目录结构**：

```
WoAgent-observability/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── observability/
                        ├── metrics/            # 指标收集
                        │   ├── MetricsCollector.java
                        │   ├── MetricsRegistry.java
                        │   └── MetricsExporter.java
                        ├── trace/              # 链路追踪
                        │   ├── TraceCollector.java
                        │   ├── TraceSpan.java
                        │   └── TraceStore.java
                        ├── log/                # 日志管理
                        │   ├── StructuredLogger.java
                        │   └── LogAggregator.java
                        ├── alert/              # 告警管理
                        │   ├── AlertManager.java
                        │   ├── AlertRule.java
                        │   └── AlertNotifier.java
                        └── dashboard/          # 监控面板
                            ├── DashboardConfig.java
                            └── MetricsEndpoint.java
```

### 3.16 WoAgent-security (安全模块)

实现认证、授权和审计。

**目录结构**：

```
WoAgent-security/
├── pom.xml
└── src/
    └── main/
        └── java/
            └── com/
                └── WoAgent/
                    └── security/
                        ├── auth/               # 认证
                        │   ├── AuthenticationManager.java
                        │   ├── AuthenticationProvider.java
                        │   └── TokenProvider.java
                        ├── authz/              # 授权
                        │   ├── AuthorizationManager.java
                        │   ├── PermissionEvaluator.java
                        │   └── RoleManager.java
                        ├── audit/              # 审计
                        │   ├── AuditLogger.java
                        │   ├── AuditEvent.java
                        │   └── AuditStore.java
                        ├── encryption/         # 加密
                        │   ├── EncryptionService.java
                        │   └── KeyManager.java
                        └── sandbox/            # 沙箱
                            ├── SandboxManager.java
                            └── SandboxPolicy.java
```

---

## 4. 数据库设计

### 4.1 核心表结构

```sql
-- 会话表
CREATE TABLE sessions (
    id TEXT PRIMARY KEY,
    agent_id TEXT NOT NULL,
    workspace_id TEXT,
    status TEXT NOT NULL DEFAULT 'active',
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    metadata TEXT DEFAULT '{}'
);

-- 消息表
CREATE TABLE messages (
    id TEXT PRIMARY KEY,
    session_id TEXT NOT NULL,
    role TEXT NOT NULL,
    content TEXT NOT NULL,
    tokens INTEGER DEFAULT 0,
    created_at INTEGER NOT NULL,
    metadata TEXT DEFAULT '{}',
    FOREIGN KEY (session_id) REFERENCES sessions(id)
);

-- 记忆表
CREATE TABLE memories (
    id TEXT PRIMARY KEY,
    agent_id TEXT NOT NULL,
    category TEXT NOT NULL,
    key TEXT NOT NULL,
    content TEXT NOT NULL,
    embedding BLOB,
    importance REAL DEFAULT 0.5,
    access_count INTEGER DEFAULT 0,
    created_at INTEGER NOT NULL,
    accessed_at INTEGER,
    expires_at INTEGER,
    metadata TEXT DEFAULT '{}'
);

-- 知识表
CREATE TABLE knowledge (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    summary TEXT,
    category TEXT NOT NULL,
    tags TEXT DEFAULT '[]',
    source TEXT NOT NULL,
    source_agent TEXT,
    importance REAL DEFAULT 0.5,
    access_count INTEGER DEFAULT 0,
    version INTEGER DEFAULT 1,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

-- 经验表
CREATE TABLE experiences (
    id TEXT PRIMARY KEY,
    type TEXT NOT NULL,
    memory_system TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    context TEXT NOT NULL,
    outcome TEXT,
    lessons TEXT DEFAULT '[]',
    applicability TEXT DEFAULT '[]',
    confidence REAL DEFAULT 0.5,
    importance REAL DEFAULT 0.5,
    access_count INTEGER DEFAULT 0,
    consolidation_count INTEGER DEFAULT 0,
    source_agent TEXT NOT NULL,
    promoted INTEGER DEFAULT 0,
    created_at INTEGER NOT NULL,
    last_accessed INTEGER,
    last_consolidated INTEGER
);

-- MCP 服务器表
CREATE TABLE mcp_servers (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL UNIQUE,
    command TEXT NOT NULL,
    args TEXT DEFAULT '[]',
    env TEXT DEFAULT '{}',
    status TEXT NOT NULL DEFAULT 'stopped',
    auto_start INTEGER DEFAULT 0,
    enabled INTEGER DEFAULT 1,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

-- 工作流表
CREATE TABLE workflows (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    description TEXT,
    template_id TEXT,
    status TEXT NOT NULL DEFAULT 'created',
    current_sprint INTEGER DEFAULT 0,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

-- Sprint 表
CREATE TABLE sprints (
    id TEXT PRIMARY KEY,
    workflow_id TEXT NOT NULL,
    number INTEGER NOT NULL,
    goal TEXT,
    start_date INTEGER,
    end_date INTEGER,
    status TEXT NOT NULL DEFAULT 'planned',
    review_notes TEXT,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY (workflow_id) REFERENCES workflows(id)
);

-- 任务表
CREATE TABLE tasks (
    id TEXT PRIMARY KEY,
    sprint_id TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    assignee TEXT,
    status TEXT NOT NULL DEFAULT 'todo',
    priority TEXT NOT NULL DEFAULT 'medium',
    dependencies TEXT DEFAULT '[]',
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY (sprint_id) REFERENCES sprints(id)
);

-- 群聊消息表
CREATE TABLE swarm_chat_messages (
    id TEXT PRIMARY KEY,
    swarm_id TEXT NOT NULL,
    session_id TEXT NOT NULL,
    sender_id TEXT NOT NULL,
    sender_role TEXT,
    message_type TEXT NOT NULL,
    content TEXT NOT NULL,
    mentions TEXT DEFAULT '[]',
    thread_id TEXT,
    parent_message_id TEXT,
    metadata TEXT DEFAULT '{}',
    created_at INTEGER NOT NULL
);

-- 审批请求表
CREATE TABLE approval_requests (
    id TEXT PRIMARY KEY,
    type TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending',
    content TEXT NOT NULL,
    context TEXT DEFAULT '{}',
    priority TEXT NOT NULL DEFAULT 'medium',
    requester_id TEXT NOT NULL,
    requester_role TEXT,
    swarm_id TEXT,
    workflow_id TEXT,
    sprint_id TEXT,
    task_id TEXT,
    created_at INTEGER NOT NULL,
    expires_at INTEGER,
    processed_at INTEGER,
    processed_by TEXT,
    action TEXT,
    comment TEXT,
    metadata TEXT DEFAULT '{}'
);

-- 审批历史表
CREATE TABLE approval_history (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL,
    boss_id TEXT NOT NULL,
    action TEXT NOT NULL,
    comment TEXT,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (request_id) REFERENCES approval_requests(id)
);

-- 投票表
CREATE TABLE votes (
    id TEXT PRIMARY KEY,
    discussion_id TEXT NOT NULL,
    voter_id TEXT NOT NULL,
    voter_role TEXT,
    option TEXT NOT NULL,
    reason TEXT,
    weight INTEGER DEFAULT 1,
    created_at INTEGER NOT NULL
);

-- 共识记录表
CREATE TABLE consensus_records (
    id TEXT PRIMARY KEY,
    swarm_id TEXT NOT NULL,
    discussion_id TEXT,
    topic TEXT NOT NULL,
    consensus_score REAL NOT NULL,
    winning_option TEXT,
    approval_request_id TEXT,
    status TEXT NOT NULL DEFAULT 'pending',
    created_at INTEGER NOT NULL,
    confirmed_at INTEGER,
    FOREIGN KEY (approval_request_id) REFERENCES approval_requests(id)
);

-- 代理审批授权表
CREATE TABLE delegation_authorizations (
    id TEXT PRIMARY KEY,
    boss_id TEXT NOT NULL,
    delegate_id TEXT NOT NULL,
    scope TEXT DEFAULT '[]',
    start_at INTEGER NOT NULL,
    end_at INTEGER NOT NULL,
    status TEXT NOT NULL DEFAULT 'active',
    created_at INTEGER NOT NULL,
    revoked_at INTEGER
);

-- 审计日志表
CREATE TABLE audit_logs (
    id TEXT PRIMARY KEY,
    user_id TEXT,
    action TEXT NOT NULL,
    resource_type TEXT,
    resource_id TEXT,
    details TEXT DEFAULT '{}',
    ip_address TEXT,
    user_agent TEXT,
    created_at INTEGER NOT NULL
);

-- 全文搜索索引
CREATE VIRTUAL TABLE memories_fts USING fts5(
    key, content, content=memories, content_rowid=rowid
);

CREATE VIRTUAL TABLE knowledge_fts USING fts5(
    title, content, summary, content=knowledge, content_rowid=rowid
);

CREATE VIRTUAL TABLE experiences_fts USING fts5(
    title, description, outcome, content=experiences, content_rowid=rowid
);
```

---

## 5. 配置管理

### 5.1 主配置文件

```yaml
# application.yml
spring:
  application:
    name: WoAgent
  
  # 数据源配置
  r2dbc:
    url: r2dbc:sqlite:file:${WoAgent_DATA_DIR:~/.WoAgent}/data/WoAgent.db
    pool:
      enabled: true
      initial-size: 2
      max-size: 10
  
  # Redis 配置
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}
      database: 0
  
  # 缓存配置
  cache:
    type: caffeine
    caffeine:
      spec: maximumSize=10000,expireAfterWrite=5m

# WoAgent 配置
WoAgent:
  # 工作目录
  workspace:
    base-dir: ${WoAgent_WORKSPACE:~/.WoAgent/workspaces}
  
  # Agent 配置
  agent:
    default-agent: main
    max-sessions: 100
    session-timeout: 30m
  
  # 模型提供商配置
  providers:
    openai:
      enabled: true
      api-key: ${OPENAI_API_KEY:}
      base-url: https://api.openai.com
    anthropic:
      enabled: true
      api-key: ${ANTHROPIC_API_KEY:}
      base-url: https://api.anthropic.com
    ollama:
      enabled: true
      base-url: ${OLLAMA_HOST:http://localhost:11434}
  
  # MCP 配置
  mcp:
    enabled: true
    servers:
      - name: filesystem
        command: mcp-filesystem
        args: ["--root", "${WoAgent_WORKSPACE}"]
        auto-start: true
      - name: web-search
        command: mcp-web-search
        auto-start: false
  
  # 记忆配置
  memory:
    short-term:
      max-entries: 100
      ttl: 1h
    mid-term:
      max-entries: 1000
      ttl: 24h
    long-term:
      max-entries: 10000
      ttl: 30d
  
  # 缓存配置
  cache:
    local:
      enabled: true
      max-size: 10000
      default-ttl: 5m
    redis:
      enabled: true
      key-prefix: "WoAgent:"
      default-ttl: 1h
    prompt-caching:
      enabled: true
      anthropic:
        min-tokens: 1024
      openai:
        enabled: true
  
  # 安全配置
  security:
    enabled: true
    auth:
      type: token
      token-secret: ${WoAgent_TOKEN_SECRET:}
      token-expiration: 24h
    rbac:
      enabled: true
    audit:
      enabled: true
      retention-days: 90
  
  # 可观测性配置
  observability:
    metrics:
      enabled: true
      export-interval: 1m
    tracing:
      enabled: true
      sample-rate: 0.1
    logging:
      level: INFO
      format: json

# 日志配置
logging:
  level:
    root: INFO
    com.WoAgent: DEBUG
  file:
    name: ${WoAgent_DATA_DIR:~/.WoAgent}/logs/WoAgent.log
  pattern:
    file: "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n"
```

---

## 6. 部署架构

### 6.1 单机部署

```
┌─────────────────────────────────────────────────────────────────┐
│                         WoAgent 应用                               │
├─────────────────────────────────────────────────────────────────┤
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐             │
│  │   CLI 接口   │  │   Web API   │  │  WebSocket  │             │
│  └─────────────┘  └─────────────┘  └─────────────┘             │
│                              │                                   │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    Spring Boot Core                       │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                   │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐             │
│  │   SQLite    │  │    Redis    │  │  文件系统    │             │
│  └─────────────┘  └─────────────┘  └─────────────┘             │
└─────────────────────────────────────────────────────────────────┘
```

### 6.2 集群部署

```
                        ┌─────────────┐
                        │   负载均衡   │
                        └──────┬──────┘
                               │
         ┌─────────────────────┼─────────────────────┐
         │                     │                     │
  ┌──────▼──────┐       ┌──────▼──────┐       ┌──────▼──────┐
  │  WoAgent Node │       │  WoAgent Node │       │  WoAgent Node │
  │     (1)     │       │     (2)     │       │     (3)     │
  └──────┬──────┘       └──────┬──────┘       └──────┬──────┘
         │                     │                     │
         └─────────────────────┼─────────────────────┘
                               │
         ┌─────────────────────┼─────────────────────┐
         │                     │                     │
  ┌──────▼──────┐       ┌──────▼──────┐       ┌──────▼──────┐
  │ PostgreSQL  │       │ Redis 集群  │       │  对象存储    │
  │   (主从)    │       │  (Sentinel) │       │   (MinIO)   │
  └─────────────┘       └─────────────┘       └─────────────┘
```

---

## 7. 开发规范

### 7.1 代码规范

- 遵循阿里 Java 开发手册
- 使用 Lombok 减少样板代码
- 使用 MapStruct 进行对象映射
- 所有公共 API 必须有 Javadoc 注释
- 关键逻辑必须有中文注释

### 7.2 命名规范

| 类型 | 规范 | 示例 |
|------|------|------|
| 包名 | 全小写，单词间用点分隔 | com.WoAgent.core.agent |
| 类名 | 大驼峰 | AgentManager |
| 接口名 | 大驼峰，可以用 I 前缀 | IAgentService |
| 方法名 | 小驼峰 | createSession() |
| 常量名 | 全大写，下划线分隔 | MAX_SESSION_COUNT |
| 变量名 | 小驼峰 | sessionTimeout |

### 7.3 异常处理

```java
/**
 * 业务异常
 */
public class BusinessException extends WoAgentException {
    public BusinessException(String errorCode, String message) {
        super(errorCode, message);
    }
}

/**
 * 全局异常处理器
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    @ExceptionHandler(WoAgentException.class)
    public Mono<Result<Void>> handleWoAgentException(WoAgentException e) {
        return Mono.just(Result.error(e.getErrorCode(), e.getErrorMessage()));
    }
    
    @ExceptionHandler(Exception.class)
    public Mono<Result<Void>> handleException(Exception e) {
        log.error("Unexpected error", e);
        return Mono.just(Result.error("INTERNAL_ERROR", "系统内部错误"));
    }
}
```

### 7.4 日志规范

```java
// 使用结构化日志
log.info("Session created [sessionId={}, agentId={}, workspaceId={}]",
    sessionId, agentId, workspaceId);

// 错误日志包含上下文
log.error("Failed to execute tool [toolName={}, sessionId={}, error={}]",
    toolName, sessionId, e.getMessage(), e);

// 敏感信息脱敏
log.debug("API request [provider={}, apiKey={}***]",
    provider, apiKey.substring(0, 8));
```

---

## 8. 测试规范

### 8.1 单元测试

```java
@ExtendWith(MockitoExtension.class)
class AgentManagerTest {
    
    @Mock
    private SessionManager sessionManager;
    
    @Mock
    private ToolRegistry toolRegistry;
    
    @InjectMocks
    private AgentManagerImpl agentManager;
    
    @Test
    void shouldCreateAgentSuccessfully() {
        // Given
        AgentConfig config = AgentConfig.builder()
            .name("test-agent")
            .model("gpt-4o")
            .build();
        
        // When
        Agent agent = agentManager.createAgent(config);
        
        // Then
        assertThat(agent).isNotNull();
        assertThat(agent.getName()).isEqualTo("test-agent");
    }
}
```

### 8.2 集成测试

```java
@SpringBootTest
@TestPropertySource(locations = "classpath:application-test.yml")
class MCPIntegrationTest {
    
    @Autowired
    private MCPManager mcpManager;
    
    @Test
    void shouldRegisterAndStartMCPServer() {
        // Given
        MCPServerConfig config = MCPServerConfig.builder()
            .name("test-server")
            .command("node")
            .args(List.of("test-server.js"))
            .build();
        
        // When
        StepVerifier.create(
            mcpManager.registerServer(config)
                .then(mcpManager.startServer("test-server"))
        )
        .verifyComplete();
        
        // Then
        StepVerifier.create(mcpManager.getRunningServers())
            .expectNext("test-server")
            .verifyComplete();
    }
}
```

---

## 9. 版本规划

### 9.1 模块版本

| 版本 | 模块 | 功能 |
|------|------|------|
| v1.0.0 | WoAgent-core, WoAgent-agent, WoAgent-cli | 基础 Agent 功能 |
| v1.1.0 | WoAgent-mcp, WoAgent-tools | MCP 集成和工具系统 |
| v1.2.0 | WoAgent-memory, WoAgent-providers | 记忆系统和模型提供商 |
| v1.3.0 | WoAgent-channels, WoAgent-web | 多渠道支持和 Web API |
| v1.4.0 | WoAgent-swarm, WoAgent-workflow | 多代理集群、工作流、群聊沟通 |
| v1.5.0 | WoAgent-hitl | 人在回路、BOSS 审批、共识决策 |
| v1.6.0 | WoAgent-knowledge, WoAgent-cache | 知识库和缓存系统 |
| v2.0.0 | WoAgent-desktop, WoAgent-gateway | Desktop 界面和网关 |

### 9.2 开源版 vs 商业版

| 功能 | 开源版 | 商业版 |
|------|--------|--------|
| 核心 Agent | ✅ | ✅ |
| MCP 集成 | ✅ | ✅ |
| 基础工具 | ✅ | ✅ |
| 记忆系统 | ✅ | ✅ |
| 多代理集群 | 基础版 | 高级版 |
| 群聊沟通 | ✅ 基础版 | ✅ 高级版 |
| 工作流 | 基础版 | 高级版 |
| 人在回路 | ✅ 基础版 | ✅ 高级版 |
| BOSS 审批 | ✅ 基础版 | ✅ 高级版 |
| 共识决策 | ✅ 基础版 | ✅ 高级版 |
| 知识库 | 基础版 | 高级版 |
| 监控告警 | 基础版 | 高级版 |
| 安全审计 | 基础版 | 高级版 |
| Desktop 界面 | ❌ | ✅ |
| 集群部署 | ❌ | ✅ |
| 企业支持 | 社区 | 专属 |

---

## 10. 附录

### 10.1 父 POM 配置

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>

    <groupId>com.WoAgent</groupId>
    <artifactId>WoAgent-parent</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>

    <name>WoAgent Parent</name>
    <description>WoAgent AI Agent System - Parent POM</description>

    <modules>
        <module>WoAgent-bom</module>
        <module>WoAgent-common</module>
        <module>WoAgent-core</module>
        <module>WoAgent-agent</module>
        <module>WoAgent-mcp</module>
        <module>WoAgent-tools</module>
        <module>WoAgent-memory</module>
        <module>WoAgent-providers</module>
        <module>WoAgent-channels</module>
        <module>WoAgent-soul</module>
        <module>WoAgent-swarm</module>
        <module>WoAgent-workflow</module>
        <module>WoAgent-hitl</module>
        <module>WoAgent-knowledge</module>
        <module>WoAgent-cache</module>
        <module>WoAgent-gateway</module>
        <module>WoAgent-cron</module>
        <module>WoAgent-observability</module>
        <module>WoAgent-security</module>
        <module>WoAgent-config</module>
        <module>WoAgent-cli</module>
        <module>WoAgent-web</module>
        <module>WoAgent-desktop</module>
        <module>WoAgent-app</module>
    </modules>

    <properties>
        <java.version>21</java.version>
        <maven.compiler.source>21</maven.compiler.source>
        <maven.compiler.target>21</maven.compiler.target>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        
        <spring-boot.version>3.3.6</spring-boot.version>
        <spring-cloud.version>2023.0.3</spring-cloud.version>
        <spring-ai.version>1.0.0-M4</spring-ai.version>
        
        <sqlite-jdbc.version>3.47.1.0</sqlite-jdbc.version>
        <postgresql.version>42.7.4</postgresql.version>
        <r2dbc.version>1.0.0.RELEASE</r2dbc.version>
        
        <caffeine.version>3.1.8</caffeine.version>
        <lettuce.version>6.3.1.RELEASE</lettuce.version>
        
        <lombok.version>1.18.36</lombok.version>
        <mapstruct.version>1.6.3</mapstruct.version>
        <picocli.version>4.7.6</picocli.version>
        <jackson.version>2.18.2</jackson.version>
        <log4j2.version>2.24.3</log4j2.version>
        <micrometer.version>1.14.2</micrometer.version>
        
        <junit.version>5.11.3</junit.version>
        <mockito.version>5.14.2</mockito.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-dependencies</artifactId>
                <version>${spring-boot.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
            <dependency>
                <groupId>org.springframework.cloud</groupId>
                <artifactId>spring-cloud-dependencies</artifactId>
                <version>${spring-cloud.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
            <dependency>
                <groupId>com.WoAgent</groupId>
                <artifactId>WoAgent-bom</artifactId>
                <version>${project.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <pluginManagement>
            <plugins>
                <plugin>
                    <groupId>org.springframework.boot</groupId>
                    <artifactId>spring-boot-maven-plugin</artifactId>
                    <version>${spring-boot.version}</version>
                </plugin>
                <plugin>
                    <groupId>org.apache.maven.plugins</groupId>
                    <artifactId>maven-compiler-plugin</artifactId>
                    <version>3.13.0</version>
                    <configuration>
                        <source>${java.version}</source>
                        <target>${java.version}</target>
                        <parameters>true</parameters>
                        <annotationProcessorPaths>
                            <path>
                                <groupId>org.projectlombok</groupId>
                                <artifactId>lombok</artifactId>
                                <version>${lombok.version}</version>
                            </path>
                            <path>
                                <groupId>org.mapstruct</groupId>
                                <artifactId>mapstruct-processor</artifactId>
                                <version>${mapstruct.version}</version>
                            </path>
                        </annotationProcessorPaths>
                    </configuration>
                </plugin>
            </plugins>
        </pluginManagement>
    </build>
</project>
```

### 10.2 MCP 模块 POM 配置

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.WoAgent</groupId>
        <artifactId>WoAgent-parent</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>WoAgent-mcp</artifactId>
    <name>WoAgent MCP Module</name>
    <description>MCP (Model Context Protocol) integration module</description>

    <dependencies>
        <!-- WoAgent 内部依赖 -->
        <dependency>
            <groupId>com.WoAgent</groupId>
            <artifactId>WoAgent-core</artifactId>
        </dependency>
        <dependency>
            <groupId>com.WoAgent</groupId>
            <artifactId>WoAgent-tools</artifactId>
        </dependency>
        <dependency>
            <groupId>com.WoAgent</groupId>
            <artifactId>WoAgent-observability</artifactId>
        </dependency>

        <!-- Spring Boot -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>

        <!-- 响应式 -->
        <dependency>
            <groupId>io.projectreactor</groupId>
            <artifactId>reactor-core</artifactId>
        </dependency>

        <!-- JSON -->
        <dependency>
            <groupId>com.fasterxml.jackson.core</groupId>
            <artifactId>jackson-databind</artifactId>
        </dependency>

        <!-- 工具 -->
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <scope>provided</scope>
        </dependency>

        <!-- 测试 -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>io.projectreactor</groupId>
            <artifactId>reactor-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

### 10.3 MCP 客户端实现示例

```java
/**
 * MCP 客户端实现
 * 管理与单个 MCP 服务器的连接和通信
 */
@Slf4j
public class MCPClientImpl implements MCPClient {
    
    private final MCPServerConfig config;
    private final Process