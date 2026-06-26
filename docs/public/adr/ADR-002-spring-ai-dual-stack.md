# ADR-002：Spring AI 1.0.0-M5 + spring-ai-alibaba 双栈集成

- **状态**：已采纳（Accepted）
- **日期**：2026-06-12
- **决策者**：架构师
- **影响范围**：`woagent-bom` / `woagent-core` / `woagent-business` / `woagent-app`

---

## 1. 背景（Context）

WoAgent 需要在同一运行时内灵活调用多种 LLM provider：

- **OpenAI / DeepSeek / 阿里云 DashScope**：云端 HTTP API。
- **Ollama / VLLM**：本地私有化部署，OpenAI 兼容协议。
- **Tool Calling / Function Calling**：必须遵循统一抽象，便于 Prompt 模板与模型解耦。
- **国产化需求**：阿里云通义千问（DashScope）在国内部署与合规上具备优势。

若每个 provider 自研适配层，会面临：

- Prompt 模板、Token 计数、Tool schema 描述、消息格式（system/user/tool）每家不同，需重复实现 5+ 套。
- 升级 provider SDK 时业务代码被迫改动。
- 流式响应（SSE）、Embedding、Function Calling 等能力没有统一测试用例。

## 2. 决策（Decision）

**采用 Spring AI 1.0.0-M5 作为统一抽象层 + spring-ai-alibaba 1.0.0.2 补充 DashScope / Agent Framework 能力。**

```mermaid
graph TB
    subgraph App["WoAgent 业务层"]
        SA["SmartAgent"]
        WFE["WorkflowEngine"]
        SK["SkillManager"]
    end

    subgraph SpringAI["Spring AI 1.0.0-M5 (统一抽象)"]
        CC["ChatClient"]
        EM["EmbeddingModel"]
        TC["ToolCallback"]
        AD["Advisor API"]
    end

    subgraph AliB["spring-ai-alibaba 1.0.0.2"]
        DASH["DashScope ChatModel"]
        GAF["Graph Agent Framework"]
        RACT["ReAct Engine"]
    end

    subgraph Provider["Provider 实现"]
        OPENAI["OpenAI Starter"]
        OLLAMA["Ollama Starter"]
        VLLM["VLLM Connector"]
    end

    SA --> CC
    WFE --> CC
    SK --> TC
    CC --> DASH
    CC --> OPENAI
    CC --> OLLAMA
    SA --> GAF
    SA --> RACT
    DASH --> AliAPI["DashScope HTTP"]
    OPENAI --> OpenAI["OpenAI / DeepSeek API"]
    OLLAMA --> Ollama["本地 Ollama"]
```

### 2.1 版本与依赖

- **Spring AI BOM**：`1.0.0-M5`（见 `woagent-bom/pom.xml:27-34`）
- **spring-ai-alibaba**：`1.0.0.2`（见 `woagent-bom/pom.xml:36-48`）
- **Spring AI Core**：`woagent-core/pom.xml:83-101` 引入 `spring-ai-core` + `spring-ai-openai-spring-boot-starter` + `spring-ai-ollama-spring-boot-starter`
- **运行时配置**：`application.yml:18-24` 通过 `spring.ai.openai.*` 配置 API Key / BaseURL / Model，**默认 provider 为 deepseek**（`application.yml:71`）

## 3. 备选方案

| 方案 | 优点 | 否决理由 |
|------|------|----------|
| 自研统一抽象层 | 完全可控 | 需重写 ChatModel/Embedding/Tool schema；流式、错误码、Token 计数全部自实现；维护成本高 |
| LangChain4j | 社区活跃、Java 友好 | 与 Spring Boot 3.3 集成需额外胶水；MCP / Tool Calling 抽象未对齐 Spring 生态；2026 年 Spring AI 1.0 正式版发布后趋于边缘化 |
| 单一 provider（如 OpenAI） | 简单 | 国产化合规风险；本地私有化部署受限；商业绑定 |
| 微软 Semantic Kernel | 跨语言 | .NET 起家，Java 端功能滞后；与 Project Reactor 集成不原生 |

## 4. 后果（Consequences）

### 4.1 正面

- **Provider 热切换**：通过 `application.yml` 的 `woagent.llm.default-provider` 与 `LLMServiceProperties`（`woagent-core/.../llm/LLMServiceProperties.java`）运行时切换；`LLMServiceManager.services`（`Caffeine` 注册中心）支持同框 5+ provider。
- **多 Key 轮询**：`LLMServiceManager` 内置 `apiKeyAvailability` + `currentKeyIndex`（`LLMServiceManager.java:47-52`），单 provider 多 Key 自动轮询与故障转移。
- **Tool 协议统一**：`ToolCallback` 把 `woagent-business` 的 `Tool` 适配为 Spring AI Function Calling schema；自定义 Tool 可同时被 OpenAI / DashScope / Ollama 复用。
- **Alibaba Agent Framework 加持**：`spring-ai-alibaba-agent-framework` 提供 `Graph` / `ReAct` 高级模式，WoAgent 的 `SmartAgent` 可直接复用。

### 4.2 负面 / 代价

- **M5 里程碑版本**：`1.0.0-M5` 不是 GA 版本，API 可能在 1.0.0 正式版有 Breaking Change；需在升级窗口做完整回归测试。
- **Alibaba 与官方版本对齐**：`spring-ai-alibaba` 1.0.0.2 锁定 Spring AI `1.0.0-M5`，官方 M5 与 Alibaba 1.0.0.2 之间存在版本强耦合，升级必须同时替换两者。
- **OpenAI Starter 锁定 M4**：`woagent-core/pom.xml:89-101` 显式声明 `spring-ai-openai-spring-boot-starter:1.0.0-M4` 和 `spring-ai-ollama-spring-boot-starter:1.0.0-M4`（与 BOM 中的 M5 不一致），原因是 Alibaba BOM 未管理这两个 starter，需后续统一切到 M5。

## 5. 实现要点

- `LLMServiceManager` 是所有 provider 的统一入口，使用 `Caffeine` Cache 缓存 `LLMService` 实例：
  ```java
  this.services = Caffeine.newBuilder()
      .maximumSize(100)
      .expireAfterAccess(Duration.ofHours(24))
      .recordStats()
      .build();
  ```
- Provider 自定义实现位于 `woagent-core/.../llm/`：`AliyunLLMService / DeepSeekLLMService / OpenAILLMService / OllamaLLMService / TestAliyunLLMService`。
- 兼容老接口的 `connector/`：`OllamaConnector / OpenAIConnector / VLLMConnector`（自定义协议层）。

## 6. 升级路径与待办

- 2026-Q3：跟踪 Spring AI 1.0.0 GA 发布，准备 1.0.0 升级 PR（同时升级 Alibaba 到对应版本）。
- 统一 `woagent-core` 中 M4 starter 到 M5（修改 `pom.xml:93,100`）。
- 在 `LLMServiceProperties` 增补 `embedding` provider 配置，对齐 `EmbeddingModel` 抽象。

## 7. 参考代码

- `woagent-bom/pom.xml:27-48`（Spring AI BOM + Alibaba）
- `woagent-core/pom.xml:83-101`（Spring AI starters）
- `woagent-core/src/main/java/com/weiransoft/woagent/core/llm/LLMServiceManager.java`（注册中心）
- `woagent-core/src/main/java/com/weiransoft/woagent/core/llm/LLMServiceProperties.java`（配置类）
- `woagent-app/src/main/resources/application.yml:18-24,69-82`（运行时配置）
- `pom.xml:35-36`（版本属性）
