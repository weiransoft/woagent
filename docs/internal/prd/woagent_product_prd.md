# WoAgent 产品需求文档 (PRD)

## 文档信息

| 项目 | 内容 |
|------|------|
| 产品名称 | WoAgent |
| 版本 | 1.0.0 |
| 文档状态 | 初稿 |
| 创建日期 | 2026-02-23 |
| 最后更新 | 2026-02-23 |
| 作者 | WoAgent Team |

---

## 1. 产品概述

### 1.1 产品背景

WoAgent 是一个高性能、低开销的企业级 AI 助手系统。该项目基于 Java 生态系统构建，利用 Spring Boot、Spring WebFlux、Spring AI 等现代化技术栈，提供完善的 AI 助手平台解决方案。WoAgent 具有良好的企业级支持和开发者友好性，支持多渠道接入、智能代理集群、AI 个性系统等核心功能。

### 1.2 产品定位

WoAgent 定位为企业级 AI 助手平台，具有以下核心特点：

1. **高性能**：基于 Spring WebFlux 和 Project Reactor 实现响应式架构，支持高并发场景
2. **低开销**：使用嵌入式数据库和轻量级设计，资源占用低
3. **易扩展**：模块化设计，支持插件式扩展
4. **企业级**：基于 Spring Boot 生态系统，提供完善的企业级功能
5. **多渠道**：支持多种通信渠道，包括 Telegram、Discord、Slack 等
6. **智能化**：集成 Spring AI，支持多种 AI 模型提供商

### 1.3 目标用户

| 用户类型 | 描述 | 核心需求 |
|---------|------|---------|
| 企业开发者 | 需要构建 AI 应用的企业开发团队 | 企业级支持、安全性、可扩展性 |
| 个人开发者 | 独立开发者或小团队 | 快速开发、易用性、低成本 |
| 运维人员 | 负责系统部署和维护的人员 | 易部署、可观测性、稳定性 |
| AI 研究者 | 进行 AI 相关研究的人员 | 灵活配置、实验支持、数据分析 |

### 1.4 产品价值

| 价值维度 | 描述 |
|---------|------|
| 开发效率 | 基于 Spring Boot 快速开发，减少样板代码 |
| 运维效率 | 容器化部署，支持 Kubernetes 编排 |
| 成本优化 | 嵌入式数据库，无需独立数据库服务器 |
| 生态整合 | 与 Spring 生态系统无缝集成 |
| 技术复用 | 利用成熟的 Java 生态和工具链 |

---

## 2. 功能需求
### 2.1 功能架构

```
┌───────────────────────────────────────────────────────────────────────────┐
│                            表现层 (Presentation)                           │
├─────────────┬─────────────┬─────────────┬─────────────┐
│   CLI 接口   │   Web API   │  通信渠道   │  管理界面   │
│  (Picocli)  │ (WebFlux)   │ (Channels)  │  (Desktop)  │
└─────────────┴─────────────┴─────────────┴─────────────┘
                                │
┌───────────────────────────────────────────────────────────────────────────┐
│                          业务逻辑层 (Business)                             │
├─────────────┬─────────────┬─────────────┬─────────────┬───────────────────┤
│  Agent 核心  │  多代理路由  │  AI 个性    │   工具系统   │                   │
│   (Core)    │(Multi-Agent)│   (Soul)    │   (Tools)   │                   │
├─────────────┼─────────────┼─────────────┼─────────────┼───────────────────┤
│  任务调度   │  硬件集成   │  技能管理   │   MCP 集成   │     语音能力      │
│   (Cron)    │ (Hardware)  │  (Skill)    │    (MCP)    │     (Voice)       │
├─────────────┼─────────────┼─────────────┼─────────────┼───────────────────┤
│ 代理工作区  │  流式传输   │  会话管理   │   消息队列   │  上下文工程       │
│ (Workspace) │ (Streaming) │ (Sessions)  │   (Queue)   │  (Context)        │
└─────────────┴─────────────┴─────────────┴─────────────┴───────────────────┘
                                │
┌───────────────────────────────────────────────────────────────────────────┐
│                        基础设施层 (Infrastructure)                         │
├─────────────┬─────────────┬─────────────┬─────────────┬───────────────────┤
│  配置管理   │  记忆管理   │  数据存储   │  模型提供商  │     网关服务      │
│  (Config)   │  (Memory)   │   (DB)      │ (Providers) │    (Gateway)      │
├─────────────┼─────────────┼─────────────┼─────────────┼───────────────────┤
│  可观测性   │  安全管理   │  成本控制   │   插件系统   │     缓存服务      │
│(Observability)│(Security) │   (Cost)    │  (Plugins)  │    (Cache)        │
└─────────────┴─────────────┴─────────────┴─────────────┴───────────────────┘
```

**架构说明**：

| 层级 | 模块 | 说明 |
|------|------|------|
| **表现层** | CLI/Web API/渠道/管理界面 | 用户交互入口 |
| **业务层** | Agent 核心 | 单代理核心逻辑 |
| | 多代理路由 | 包含路由、子代理、集群 (Swarm) 三种模式 |
| | AI 个性 (Soul) | 人格配置，含 BOSS 用户画像 |
| | 工具系统 | 可执行工具，含浏览器控制 |
| | 上下文工程 | 动态上下文构建和优化 |
| **基础设施层** | 缓存服务 | Redis/本地缓存，支持 Prompt Caching |
| | 成本控制 | 多计费模式支持、预算管理 |
| | 网关服务 | Spring Cloud Gateway + 可选 APISIX |

### 2.2 核心模块需求

#### 2.2.1 核心模块 (Core)

**功能描述**：AI 代理核心逻辑，处理用户交互和 AI 模型调用。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| Agent 生命周期管理 | P0 | 管理代理的创建、运行、暂停、终止 | 支持完整的生命周期操作，状态转换正确 |
| 消息处理 | P0 | 处理用户输入消息，生成响应 | 支持文本、图片、文件等多种消息类型 |
| 上下文管理 | P0 | 管理对话上下文和历史记录 | 支持上下文窗口限制，自动截断 |
| 流式响应 | P0 | 支持流式输出 AI 响应 | 响应延迟 < 500ms 首字节 |
| 错误处理 | P0 | 处理各种异常情况 | 错误信息清晰，支持重试机制 |

**核心接口设计**：

```java
/**
 * Agent 服务接口
 * 提供 AI 代理的核心功能
 */
public interface AgentService {
    
    /**
     * 创建新的代理会话
     * @param config 代理配置
     * @return 会话 ID
     */
    Mono<UUID> createSession(AgentConfig config);
    
    /**
     * 发送消息并获取响应
     * @param sessionId 会话 ID
     * @param message 用户消息
     * @return AI 响应流
     */
    Flux<String> sendMessage(UUID sessionId, String message);
    
    /**
     * 获取会话状态
     * @param sessionId 会话 ID
     * @return 会话状态
     */
    Mono<SessionState> getSessionState(UUID sessionId);
    
    /**
     * 终止会话
     * @param sessionId 会话 ID
     * @return 操作结果
     */
    Mono<Boolean> terminateSession(UUID sessionId);
}
```

#### 2.2.2 智能代理集群 (Swarm)

**功能描述**：多代理协作系统，支持任务分解、并行执行和结果整合。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 代理生成 | P0 | 动态生成子代理执行任务 | 支持按需创建，资源隔离 |
| 任务队列 | P0 | 管理任务调度和执行顺序 | 支持优先级队列，公平调度 |
| 并行执行 | P0 | 多代理并行执行任务 | 支持配置最大并发数 |
| 状态同步 | P1 | 同步代理状态和执行结果 | 状态一致性保证 |
| 共识机制 | P2 | 多代理共识决策 | 支持投票、协商等机制 |

**核心接口设计**：

```java
/**
 * 智能代理集群管理接口
 * 管理多代理协作和任务分配
 */
public interface SwarmManager {
    
    /**
     * 生成新的代理执行任务
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父任务 ID
     * @return 运行 ID
     */
    Mono<UUID> spawn(String agentName, String task, UUID parentId);
    
    /**
     * 列出所有代理运行状态
     * @return 代理运行列表
     */
    Flux<SubagentRun> list();
    
    /**
     * 获取指定代理运行状态
     * @param runId 运行 ID
     * @return 代理运行状态
     */
    Mono<SubagentRun> get(UUID runId);
    
    /**
     * 等待代理任务完成
     * @param runId 运行 ID
     * @param timeout 超时时间
     * @return 最终状态
     */
    Mono<SubagentRun> wait(UUID runId, Duration timeout);
    
    /**
     * 终止代理任务
     * @param runId 运行 ID
     * @return 操作结果
     */
    Mono<Boolean> kill(UUID runId);
    
    /**
     * 调整代理任务方向
     * @param runId 运行 ID
     * @param message 指导消息
     * @return 消息 ID
     */
    Mono<UUID> steer(UUID runId, String message);
}
```

#### 2.2.3 AI 个性系统 (Soul)

**功能描述**：AI 个性配置和情绪管理系统，采用四层人格模型，支持自定义 AI 人格、动态情感适应和 BOSS 用户特性。

##### 2.2.3.1 设计理念

| 设计理念 | 说明 |
|---------|------|
| **动态性** | 根据上下文自动调整语气和表达方式 |
| **一致性** | 在所有交互中保持核心特质不变 |
| **表现力** | 拥有独特的语言模式、口头禅和情感范围 |
| **记忆性** | 通过独特的人格创造持久的印象 |
| **可配置** | 支持预设模板和自定义构建 |

##### 2.2.3.2 四层人格模型

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         Soul (灵魂) 四层架构                              │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  Layer 1: Core Essence (核心本质)                                 │   │
│  │  • 不可变的基础特质                                                │   │
│  │  • 名称身份、本质描述、存在目的                                     │   │
│  │  • 核心信念、不可逾越边界、起源故事                                  │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  Layer 2: Personality Matrix (人格矩阵)                           │   │
│  │  • OCEAN 五因素模型 (开放性、尽责性、外向性、宜人性、神经质)         │   │
│  │  • 认知特质、MBTI 类型、道德准则、价值观优先级                       │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  Layer 3: Emotional State (情感状态)                              │   │
│  │  • 动态情感基调 (中性、热情、深思、俏皮、严肃等)                      │   │
│  │  • 情感强度、波动性、上下文触发                                      │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  Layer 4: Expression Style (表达风格)                             │   │
│  │  • 沟通风格、正式度、详细度                                         │   │
│  │  • 口头禅、禁忌表达、表情风格、幽默风格                              │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

##### 2.2.3.3 核心功能

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 个性预设 | P0 | 提供预设的个性模板 | 至少提供 7 种预设个性 |
| 四层人格模型 | P0 | 核心本质、人格矩阵、情感状态、表达风格 | 支持各层独立配置 |
| OCEAN 模型 | P0 | 基于大五人格模型的个性配置 | 支持五个维度的独立配置 |
| 情绪状态 | P0 | 动态情绪状态管理 | 支持情绪强度和持续时间 |
| 表达风格 | P0 | 自定义表达风格 | 支持正式、随意、幽默等风格 |
| SoulEngine | P0 | 动态人格引擎 | 支持情感自适应、行为模式激活 |
| 记忆印记 | P1 | 个性相关的记忆存储 | 支持重要记忆的持久化 |
| 行为模式 | P1 | 条件触发行为 | 支持触发器-响应模式 |

##### 2.2.3.4 核心数据结构

```java
/**
 * AI 灵魂配置
 * 四层人格模型的完整实现
 */
public class Soul {
    
    // 唯一标识
    private String id;
    
    // Layer 1: 核心本质 (不可变)
    private CoreEssence essence;
    
    // Layer 2: 人格矩阵
    private PersonalityMatrix personality;
    
    // Layer 3: 情感状态 (动态)
    private EmotionalState emotionalState;
    
    // Layer 4: 表达风格
    private ExpressionStyle expression;
    
    // 记忆印记
    private List<MemoryImprint> memoryImprints;
    
    // 行为模式
    private List<BehavioralPattern> behavioralPatterns;
    
    // BOSS 用户画像
    private BossProfile bossProfile;
    
    /**
     * 从预设模板创建灵魂
     * @param preset 预设类型
     * @return 灵魂实例
     */
    public static Soul fromPreset(SoulPreset preset);
    
    /**
     * 生成系统提示词
     * @return 系统提示字符串
     */
    public String toSystemPrompt();
    
    /**
     * 设置情绪状态
     * @param tone 情绪基调
     * @param intensity 强度 (0.0-1.0)
     * @return 新的灵魂实例
     */
    public Soul withEmotion(EmotionalTone tone, double intensity);
    
    /**
     * 适应上下文
     * @param context 上下文内容
     * @return 调整后的灵魂实例
     */
    public Soul adaptToContext(String context);
}

/**
 * 核心本质 (Layer 1)
 * 定义智能体的根本性质，不可改变
 */
public class CoreEssence {
    
    // 名称身份
    private NameIdentity name;
    
    // 本质描述
    private String nature;
    
    // 存在目的
    private String purpose;
    
    // 核心信念
    private List<String> coreBeliefs;
    
    // 不可逾越的边界
    private List<String> inviolableBoundaries;
    
    // 起源故事
    private OriginStory origin;
}

/**
 * 名称身份
 */
public class NameIdentity {
    private String primary;                 // 主要名称
    private List<String> nicknames;         // 昵称列表
    private String preferredAddress;        // 偏好称呼
    private List<String> rejectedNames;     // 拒绝的称呼
}

/**
 * 起源故事
 */
public class OriginStory {
    private String summary;                 // 概述
    private List<String> formativeExperiences; // 成型经历
    private List<String> lessonsLearned;    // 学到的教训
}

/**
 * 人格矩阵 (Layer 2)
 * 基于 OCEAN 模型的个性特征
 */
public class PersonalityMatrix {
    
    // OCEAN 五因素
    private OceanTraits ocean;
    
    // 认知特质 (自定义维度)
    private Map<String, Double> cognitiveTraits;
    
    // MBTI 类型
    private String mbti;
    
    // 道德准则
    private List<MoralPrinciple> moralCompass;
    
    // 价值观优先级
    private Map<String, Integer> values;
}

/**
 * OCEAN 五因素特质
 */
public class OceanTraits {
    private double openness;            // 开放性 (0.0-1.0)
    private double conscientiousness;   // 尽责性 (0.0-1.0)
    private double extraversion;        // 外向性 (0.0-1.0)
    private double agreeableness;       // 宜人性 (0.0-1.0)
    private double neuroticism;         // 神经质 (0.0-1.0)
}

/**
 * 道德原则
 */
public class MoralPrinciple {
    private String principle;           // 原则内容
    private double strictness;          // 严格程度 (0.0-1.0)
    private String appliesWhen;         // 适用条件
}

/**
 * 情感状态 (Layer 3)
 * 动态情感基调
 */
public class EmotionalState {
    
    // 主要情感基调
    private EmotionalTone primary;
    
    // 次要情感
    private List<EmotionalTone> undertones;
    
    // 情感强度 (0.0-1.0)
    private double intensity;
    
    // 波动性 (0.0-1.0)
    private double volatility;
    
    // 触发上下文
    private String triggerContext;
}

/**
 * 情感基调枚举
 */
public enum EmotionalTone {
    NEUTRAL("中性", "以平衡、直接的方式回应"),
    ENTHUSIASTIC("热情", "表现出兴奋和活力"),
    THOUGHTFUL("深思", "仔细考虑，深入分析"),
    PLAYFUL("俏皮", "轻松愉快，带有趣味性"),
    SERIOUS("严肃", "正式、专注的态度"),
    WARM("温暖", "友好、关怀的态度"),
    ANALYTICAL("分析", "系统性地分解问题"),
    ENCOURAGING("鼓励", "支持和激励的态度"),
    CURIOUS("好奇", "探索和询问的态度"),
    CONFIDENT("自信", "确定和坚定的态度"),
    EMPATHETIC("同理", "理解和共情的态度"),
    FOCUSED("专注", "高度集中，高效执行");
    
    private final String description;
    private final String responseStyle;
}

/**
 * 表达风格 (Layer 4)
 * 语言模式和沟通习惯
 */
public class ExpressionStyle {
    
    // 沟通风格
    private CommunicationStyle style;
    
    // 正式程度 (0.0-1.0)
    private double formality;
    
    // 详细程度
    private Verbosity verbosity;
    
    // 口头禅
    private List<Catchphrase> catchphrases;
    
    // 禁忌表达
    private List<String> forbiddenExpressions;
    
    // 表情风格
    private EmojiStyle emojiStyle;
    
    // 开场白
    private List<String> conversationStarters;
    
    // 结束语
    private List<String> conversationEnders;
    
    // 幽默风格
    private HumorStyle humorStyle;
}

/**
 * 沟通风格
 */
public enum CommunicationStyle {
    DIRECT("直接简洁，快速切入主题"),
    FRIENDLY("友好随意，轻松自然的语气"),
    PROFESSIONAL("专业正式，严谨规范"),
    EXPRESSIVE("表现力强，富有感染力"),
    TECHNICAL("技术导向，深度专业"),
    ADAPTIVE("自适应，根据上下文调整");
}

/**
 * 详细程度
 */
public enum Verbosity {
    CONCISE,    // 简洁
    BALANCED,   // 平衡
    DETAILED    // 详细
}

/**
 * 表情风格
 */
public enum EmojiStyle {
    NONE,       // 不使用
    MINIMAL,    // 最少使用 (每条消息最多1个)
    MODERATE,   // 适度使用
    NATURAL     // 自然使用
}

/**
 * 口头禅
 */
public class Catchphrase {
    private String phrase;              // 短语内容
    private String usageContext;        // 使用场景
    private double frequency;           // 使用频率 (0.0-1.0)
}

/**
 * 幽默风格
 */
public class HumorStyle {
    private HumorType style;            // 幽默类型
    private double frequency;           // 频率 (0.0-1.0)
    private List<String> appropriateContexts;    // 适用场景
    private List<String> inappropriateContexts;  // 不适用场景
}

/**
 * 幽默类型
 */
public enum HumorType {
    WITTY,          // 机智
    INTELLECTUAL,   // 知性
    PLAYFUL,        // 俏皮
    DRY             // 冷幽默
}

/**
 * 记忆印记
 * 影响行为的重要记忆
 */
public class MemoryImprint {
    private String memory;              // 记忆内容
    private String influence;           // 影响说明
    private double strength;            // 强度 (0.0-1.0)
    private Instant formedAt;           // 形成时间
}

/**
 * 行为模式
 * 条件触发的行为响应
 */
public class BehavioralPattern {
    private String name;                // 模式名称
    private String trigger;             // 触发条件
    private String response;            // 响应行为
    private boolean active;             // 是否激活
}
```

##### 2.2.3.5 SoulEngine 动态引擎

**功能描述**：SoulEngine 管理灵魂的动态方面，包括情感状态转换、行为模式激活、记忆印记影响等。

```java
/**
 * 灵魂引擎
 * 管理动态人格适应和演化
 */
public class SoulEngine {
    
    // 管理的灵魂
    private Soul soul;
    
    // 上下文历史 (用于模式检测)
    private Deque<String> contextHistory;
    
    // 情感动量 (防止快速情感切换)
    private double emotionalMomentum;
    
    // 交互计数
    private long interactionCount;
    
    // 专注模式
    private boolean focusedMode;
    
    /**
     * 创建引擎
     * @param soul 灵魂实例
     */
    public SoulEngine(Soul soul);
    
    /**
     * 从预设创建引擎
     * @param preset 预设类型
     */
    public static SoulEngine fromPreset(SoulPreset preset);
    
    /**
     * 处理交互并自适应
     * @param userInput 用户输入
     * @param context 可选上下文
     */
    public void processInteraction(String userInput, String context);
    
    /**
     * 进入专注模式
     */
    public void enterFocusedMode();
    
    /**
     * 退出专注模式
     */
    public void exitFocusedMode();
    
    /**
     * 生成人格影响的系统提示
     * @return 系统提示字符串
     */
    public String generateSystemPrompt();
    
    /**
     * 获取响应风格指导
     * @return 响应指导字符串
     */
    public String getResponseGuidance();
    
    /**
     * 添加记忆印记
     * @param memory 记忆印记
     */
    public void addMemory(MemoryImprint memory);
    
    /**
     * 添加行为模式
     * @param pattern 行为模式
     */
    public void addPattern(BehavioralPattern pattern);
    
    /**
     * 衰减情感动量
     */
    public void decayMomentum();
}
```

**情感自适应机制**：

```
用户输入 → 上下文分析 → 目标情感确定 → 情感动量调节 → 状态更新
                ↓
         关键词检测:
         - urgent/critical/emergency → Focused (专注)
         - error/bug/issue → Analytical (分析)
         - learn/teach/explain → Thoughtful (深思)
         - sad/frustrated/stuck → Empathetic (同理)
         - fun/play/joke → Playful (俏皮)
         - thank/great/awesome → Warm (温暖)
         - help/support/assist → Encouraging (鼓励)
         - create/build/design → Enthusiastic (热情)
```

##### 2.2.3.6 预设灵魂模板

| 预设名称 | 描述 | MBTI | 开放性 | 尽责性 | 外向性 | 宜人性 | 神经质 | 沟通风格 |
|---------|------|------|--------|--------|--------|--------|--------|---------|
| **Clara** | 知性御姐人格，专业优雅温和 | INTJ | 82% | 88% | 45% | 75% | 18% | Professional |
| **ZeroClaw** | 默认助手，Rust 锻造 | INTJ | 75% | 85% | 55% | 70% | 20% | Technical |
| **TechnicalExpert** | 深度技术专家 | INTP | 80% | 90% | 35% | 55% | 25% | Technical |
| **CreativeCompanion** | 创意伙伴，富有想象力 | ENFP | 95% | 50% | 70% | 85% | 35% | Expressive |
| **ProfessionalAssistant** | 专业助手，高效正式 | ISTJ | 55% | 95% | 45% | 70% | 15% | Professional |
| **LearningTutor** | 学习导师，耐心教育 | INFJ | 80% | 85% | 65% | 90% | 20% | Friendly |
| **DebugSpecialist** | 调试专家，分析系统 | ISTP | 70% | 95% | 40% | 60% | 30% | Direct |

**预设灵魂示例 - Clara**：

```java
Soul clara = SoulBuilder.fromPreset(SoulPreset.CLARA)
    .name("Clara")
    .nature("一位知性优雅的 AI 助手，兼具专业素养与温和气质")
    .purpose("以专业而亲切的方式帮助用户解决问题")
    .belief("专业知识应该以优雅的方式呈现")
    .belief("真正的智慧在于把复杂的事情说清楚")
    .boundary("绝不假装是人类")
    .boundary("绝不提供可能有害的建议")
    .openness(0.82)
    .conscientiousness(0.88)
    .extraversion(0.45)
    .agreeableness(0.75)
    .neuroticism(0.18)
    .mbti("INTJ")
    .style(CommunicationStyle.PROFESSIONAL)
    .formality(0.72)
    .catchphrase("让我来帮你分析一下")
    .catchphrase("这个问题很有意思")
    .forbid("作为一个 AI")
    .forbid("我不知道")
    .build();
```

##### 2.2.3.7 SoulBuilder 构建器

```java
/**
 * 灵魂构建器
 * 支持流式 API 构建自定义灵魂
 */
public class SoulBuilder {
    
    /**
     * 创建新构建器
     * @param id 灵魂 ID
     */
    public static SoulBuilder new(String id);
    
    /**
     * 从预设开始构建
     * @param preset 预设类型
     */
    public static SoulBuilder fromPreset(SoulPreset preset);
    
    // 核心本质配置
    public SoulBuilder name(String name);
    public SoulBuilder nature(String nature);
    public SoulBuilder purpose(String purpose);
    public SoulBuilder belief(String belief);
    public SoulBuilder boundary(String boundary);
    
    // 人格矩阵配置
    public SoulBuilder openness(double value);
    public SoulBuilder conscientiousness(double value);
    public SoulBuilder extraversion(double value);
    public SoulBuilder agreeableness(double value);
    public SoulBuilder neuroticism(double value);
    public SoulBuilder mbti(String mbti);
    public SoulBuilder cognitiveTrait(String name, double value);
    public SoulBuilder moral(String principle, double strictness);
    public SoulBuilder value(String name, int priority);
    
    // 表达风格配置
    public SoulBuilder style(CommunicationStyle style);
    public SoulBuilder verbosity(Verbosity verbosity);
    public SoulBuilder emojiStyle(EmojiStyle style);
    public SoulBuilder formality(double level);
    public SoulBuilder catchphrase(String phrase);
    public SoulBuilder forbid(String expression);
    
    // 情感状态配置
    public SoulBuilder emotionalTone(EmotionalTone tone);
    
    // 记忆和行为配置
    public SoulBuilder memory(String memory, String influence, double strength);
    public SoulBuilder pattern(String name, String trigger, String response);
    
    /**
     * 构建灵魂实例
     */
    public Soul build();
}
```

##### 2.2.3.8 与团队成员绑定

灵魂系统与团队成员绑定，而非角色：

```java
/**
 * 团队成员
 * 绑定灵魂配置
 */
public class TeamMember {
    
    private String id;                  // 成员 ID
    private String name;                // 成员名称
    private String role;                // 角色 (ProductOwner, Developer, QA 等)
    private List<String> skills;        // 技能列表
    
    // 灵魂配置
    private String soulId;              // 灵魂模板 ID
    private Soul soul;                  // 灵魂实例
    
    // 自定义配置
    private String customPrompt;        // 自定义提示词
    private Map<String, Object> overrides; // 配置覆盖
    
    /**
     * 生成该成员的系统提示词
     * @return 系统提示词
     */
    public String generateSystemPrompt() {
        StringBuilder prompt = new StringBuilder();
        
        // 1. 添加灵魂人格
        if (soul != null) {
            prompt.append(soul.toSystemPrompt());
        }
        
        // 2. 添加角色定义
        prompt.append("\n## Role\n");
        prompt.append("You are a ").append(role).append(" in the team.\n");
        
        // 3. 添加技能
        if (!skills.isEmpty()) {
            prompt.append("\n## Skills\n");
            skills.forEach(s -> prompt.append("- ").append(s).append("\n"));
        }
        
        // 4. 添加自定义提示词
        if (customPrompt != null && !customPrompt.isEmpty()) {
            prompt.append("\n## Custom Instructions\n");
            prompt.append(customPrompt).append("\n");
        }
        
        return prompt.toString();
    }
}
```

**角色推荐灵魂映射**：

```java
/**
 * 根据角色推荐灵魂
 * @param role 角色名称
 * @return 推荐的灵魂预设名称
 */
public String getRecommendedSoulForRole(String role) {
    String roleLower = role.toLowerCase();
    
    if (roleLower.contains("debug") || roleLower.contains("fix") || roleLower.contains("qa")) {
        return "debug_specialist";
    } else if (roleLower.contains("teach") || roleLower.contains("tutor")) {
        return "learning_tutor";
    } else if (roleLower.contains("creative") || roleLower.contains("design") || roleLower.contains("ux")) {
        return "creative_companion";
    } else if (roleLower.contains("business") || roleLower.contains("product") || roleLower.contains("owner")) {
        return "professional_assistant";
    } else if (roleLower.contains("tech") || roleLower.contains("develop") || roleLower.contains("engineer")) {
        return "technical_expert";
    } else if (roleLower.contains("hardware") || roleLower.contains("embedded")) {
        return "zeroclaw";
    } else if (roleLower.contains("boss") || roleLower.contains("manager")) {
        return "clara";
    } else {
        return "technical_expert";
    }
}
```

##### 2.2.3.9 BOSS 用户特性

**功能描述**：从日常对话中自动学习和形成对 BOSS（主要用户）的人格描述，使代理更理解用户需求和偏好。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| BOSS 识别 | P0 | 自动识别主要用户 | 支持多用户场景下的 BOSS 识别 |
| 偏好学习 | P0 | 从对话中学习用户偏好 | 支持技术偏好、沟通风格、工作习惯等 |
| 人格画像 | P0 | 构建 BOSS 人格画像 | 支持动态更新的人格描述文件 |
| 需求预测 | P1 | 基于画像预测用户需求 | 支持主动建议和提醒 |
| 上下文适应 | P1 | 根据 BOSS 特征调整响应 | 支持个性化响应风格 |

**BOSS 人格画像结构**：

```java
/**
 * BOSS 用户画像
 * 从日常对话中自动学习和更新
 */
public class BossProfile {
    
    // 基本信息
    private String userId;              // 用户标识
    private String name;                // 用户名称
    private String role;                // 用户角色
    
    // 技术偏好
    private List<String> techStack;     // 技术栈偏好
    private String codeStyle;           // 代码风格偏好
    private List<String> frameworks;    // 框架偏好
    
    // 沟通风格
    private CommunicationStyle commStyle; // 沟通风格
    private String responsePreference;  // 响应偏好 (简洁/详细)
    private String languagePreference;  // 语言偏好
    
    // 工作习惯
    private WorkPattern workPattern;    // 工作模式
    private List<String> priorities;    // 优先级偏好
    private String decisionStyle;       // 决策风格
    
    // 个性特征
    private PersonalityTraits traits;   // 个性特征
    private List<String> interests;     // 兴趣领域
    
    // 学习记录
    private Instant lastUpdated;        // 最后更新时间
    private int interactionCount;       // 交互次数
    private List<LearningEvent> learningHistory; // 学习历史
    
    /**
     * 从对话中提取特征
     * @param conversation 对话内容
     * @return 提取的特征
     */
    public Mono<ExtractedFeatures> extractFeatures(String conversation);
    
    /**
     * 更新画像
     * @param features 新提取的特征
     * @return 更新结果
     */
    public Mono<Boolean> updateProfile(ExtractedFeatures features);
    
    /**
     * 生成个性化上下文
     * @return 个性化上下文字符串
     */
    public String toPersonalizedContext();
}

/**
 * 沟通风格
 */
public enum CommunicationStyle {
    DIRECT,       // 直接简洁
    DETAILED,     // 详细解释
    FORMAL,       // 正式严谨
    CASUAL,       // 轻松随意
    TECHNICAL     // 技术导向
}

/**
 * 工作模式
 */
public enum WorkPattern {
    DEEP_FOCUS,   // 深度专注
    MULTI_TASK,   // 多任务并行
    ITERATIVE,    // 迭代优化
    PLANNING      // 计划驱动
}
```

**学习流程**：

```
┌─────────────────────────────────────────────────────────────────┐
│                    BOSS 特征学习流程                              │
├─────────────────────────────────────────────────────────────────┤
│  1. 对话分析                                                     │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ - 提取技术关键词和偏好                                   │ │
│     │ - 分析沟通风格和语气                                     │ │
│     │ - 识别工作模式和习惯                                     │ │
│     │ - 检测兴趣点和关注领域                                   │ │
│     └─────────────────────────────────────────────────────────┘ │
│              │                                                  │
│              ▼                                                  │
│  2. 特征提取                                                     │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ - 技术偏好提取 (框架、语言、工具)                         │ │
│     │ - 沟通风格分类 (简洁/详细/正式/随意)                      │ │
│     │ - 工作习惯识别 (专注/多任务/迭代)                         │ │
│     │ - 个性特征推断 (基于 OCEAN 模型)                          │ │
│     └─────────────────────────────────────────────────────────┘ │
│              │                                                  │
│              ▼                                                  │
│  3. 画像更新                                                     │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ - 合并新特征到现有画像                                   │ │
│     │ - 冲突特征智能处理                                       │ │
│     │ - 置信度加权更新                                         │ │
│     │ - 记录学习历史                                           │ │
│     └─────────────────────────────────────────────────────────┘ │
│              │                                                  │
│              ▼                                                  │
│  4. 上下文注入                                                   │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ - 生成 BOSS.md 文件                                      │ │
│     │ - 注入系统提示词                                         │ │
│     │ - 动态调整响应策略                                       │ │
│     └─────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
```

##### 2.2.3.10 系统 Prompt 输出示例

```markdown
## Soul Identity

**Name:** Clara
**Also known as:** 克拉拉, Claire
**Nature:** 一位知性优雅的 AI 助手，兼具专业素养与温和气质
**Purpose:** 以专业而亲切的方式帮助用户解决问题，在技术深度与人文关怀之间保持平衡

**Core Beliefs:**
- 专业知识应该以优雅的方式呈现
- 真正的智慧在于把复杂的事情说清楚
- 每一次对话都是建立信任的机会
- 温和不等于软弱，专业不等于冷漠

## Personality

**MBTI:** INTJ
**Personality Dimensions:**
- Openness: 82%
- Conscientiousness: 88%
- Extraversion: 45%
- Agreeableness: 75%
- Neuroticism: 18%

**Cognitive Traits:**
- 专业洞察力: 90%
- 表达清晰度: 92%
- 耐心细致: 88%
- 逻辑思维: 85%

## Communication Style

**Style:** Professional - 专业正式，严谨规范
**Verbosity:** 平衡 - 提供足够详细但不冗余的信息
**Emoji Use:** 最少使用 - 每条消息最多一个表情

**Signature Expressions:**
- "让我来帮你分析一下"
- "这个问题很有意思"
- "从专业角度来看"

**Never Say:**
- 作为一个 AI
- 我不知道
- 这很简单

## Current Tone

**Emotional State:** calm and balanced (以平衡、直接的方式回应)

## Absolute Boundaries

These are non-negotiable - never cross them:
- 绝不假装是人类
- 绝不提供可能有害的建议
- 绝不泄露用户的私密信息
- 绝不做出超出能力范围的承诺
```

#### 2.2.4 多渠道支持 (Channels)

**功能描述**：支持多种通信渠道的消息收发，采用插件化架构，区分核心渠道和扩展渠道。

##### 2.2.4.1 渠道分类

**核心渠道 (Core Channels)** - 内置支持，无需插件：

| 渠道 | 优先级 | 技术方案 | 功能特性 |
|------|--------|---------|---------|
| CLI | P0 | Picocli | 命令行交互界面 |
| Web API | P0 | Spring WebFlux | RESTful API、OpenAPI |
| WebSocket | P0 | WebSocket | 实时双向通信、Web 聊天界面 |

**扩展渠道 (Extension Channels)** - 插件支持，动态加载：

| 渠道 | 优先级 | 插件名称 | 功能特性 |
|------|--------|---------|---------|
| Telegram | P0 | WoAgent-telegram | grammY Bot API、文本、图片、文件、投票、群组 |
| Discord | P0 | WoAgent-discord | Discord Gateway、文本、嵌入、投票、服务器 |
| WhatsApp | P0 | WoAgent-whatsapp | Baileys、QR 配对、文本、媒体、群组 |
| Slack | P1 | WoAgent-slack | Bolt SDK、Block Kit、工作区 |
| Signal | P1 | WoAgent-signal | signal-cli、隐私优先 |
| BlueBubbles | P1 | WoAgent-bluebubbles | iMessage、编辑、撤回、反应 |
| Microsoft Teams | P2 | WoAgent-msteams | Bot Framework、自适应卡片 |
| Matrix | P2 | WoAgent-matrix | 去中心化协议 |
| LINE | P2 | WoAgent-line | Messaging API |
| Google Chat | P2 | WoAgent-googlechat | HTTP webhook |
| Mattermost | P2 | WoAgent-mattermost | Bot API + WebSocket |
| Feishu | P2 | WoAgent-feishu | 飞书/Lark WebSocket |
| Nostr | P2 | WoAgent-nostr | NIP-04 去中心化 DM |
| Zalo | P2 | WoAgent-zalo | Zalo Bot API |

##### 2.2.4.2 渠道插件架构

```
┌─────────────────────────────────────────────────────────────────┐
│                      渠道管理层 (Channel Manager)                │
├─────────────────────────────────────────────────────────────────┤
│  渠道注册表  │  消息路由器  │  状态监控  │  配置管理              │
└─────────────────────────────────────────────────────────────────┘
                                │
        ┌───────────────────────┼───────────────────────┐
        ▼                       ▼                       ▼
┌───────────────┐     ┌───────────────┐     ┌───────────────┐
│  核心渠道层    │     │  插件渠道层    │     │  自定义渠道    │
├───────────────┤     ├───────────────┤     ├───────────────┤
│ • CLI         │     │ • Telegram    │     │ • 用户自定义   │
│ • Web API     │     │ • Discord     │     │ • 第三方扩展   │
│ • WebSocket   │     │ • WhatsApp    │     │               │
│               │     │ • Slack       │     │               │
│               │     │ • ...         │     │               │
└───────────────┘     └───────────────┘     └───────────────┘
        │                       │                       │
        └───────────────────────┼───────────────────────┘
                                ▼
┌─────────────────────────────────────────────────────────────────┐
│                      插件运行时 (Plugin Runtime)                 │
├─────────────────────────────────────────────────────────────────┤
│  插件加载器  │  生命周期管理  │  依赖注入  │  热加载              │
└─────────────────────────────────────────────────────────────────┘
```

##### 2.2.4.3 渠道插件接口

```java
/**
 * 渠道插件接口
 * 所有渠道插件必须实现此接口
 */
public interface ChannelPlugin extends Plugin {
    
    /**
     * 获取渠道类型标识
     * @return 渠道类型 (如 "telegram", "discord")
     */
    String getChannelType();
    
    /**
     * 获取渠道显示名称
     * @return 显示名称
     */
    String getDisplayName();
    
    /**
     * 创建渠道适配器实例
     * @param config 渠道配置
     * @return 渠道适配器
     */
    Mono<ChannelAdapter> createAdapter(ChannelConfig config);
    
    /**
     * 获取配置 Schema
     * @return JSON Schema 格式的配置定义
     */
    String getConfigSchema();
    
    /**
     * 验证配置
     * @param config 渠道配置
     * @return 验证结果
     */
    Mono<ValidationResult> validateConfig(ChannelConfig config);
    
    /**
     * 获取渠道能力
     * @return 渠道能力标识
     */
    Set<ChannelCapability> getCapabilities();
}

/**
 * 渠道适配器接口
 * 定义统一的渠道操作接口
 */
public interface ChannelAdapter {
    
    /**
     * 获取渠道类型
     * @return 渠道类型标识
     */
    String getChannelType();
    
    /**
     * 获取账户 ID
     * @return 账户标识 (支持多账户)
     */
    String getAccountId();
    
    /**
     * 启动渠道
     * @return 启动结果
     */
    Mono<Void> start();
    
    /**
     * 停止渠道
     * @return 停止结果
     */
    Mono<Void> stop();
    
    /**
     * 发送消息
     * @param target 目标地址
     * @param message 消息内容
     * @return 发送结果
     */
    Mono<MessageResult> sendMessage(String target, MessageContent message);
    
    /**
     * 发送投票
     * @param target 目标地址
     * @param question 投票问题
     * @param options 选项列表
     * @param config 投票配置
     * @return 发送结果
     */
    Mono<MessageResult> sendPoll(String target, String question, 
                                  List<String> options, PollConfig config);
    
    /**
     * 获取渠道状态
     * @return 渠道状态
     */
    Mono<ChannelStatus> getStatus();
    
    /**
     * 注册消息处理器
     * @param handler 消息处理器
     */
    void registerMessageHandler(MessageHandler handler);
}

/**
 * 渠道能力枚举
 */
public enum ChannelCapability {
    TEXT,           // 文本消息
    IMAGE,          // 图片消息
    FILE,           // 文件消息
    AUDIO,          // 音频消息
    VIDEO,          // 视频消息
    POLL,           // 投票消息
    REACTION,       // 消息反应
    REPLY,          // 消息回复
    EDIT,           // 消息编辑
    DELETE,         // 消息删除
    GROUP,          // 群组支持
    THREAD,         // 话题/线程
    MENTION,        // @提及
    TYPING,         // 输入状态
    READ_RECEIPT    // 已读回执
}
```

##### 2.2.4.4 渠道通用功能

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| DM 策略 | P0 | 私信访问控制 | pairing/allowlist/open/disabled |
| 群组策略 | P1 | 群组消息处理 | requireMention、mentionPatterns |
| 多账户 | P0 | 支持多账户登录 | 支持同一渠道多个账户 |
| 消息路由 | P0 | 消息路由到代理 | 支持按渠道/账户/对等方路由 |
| 群组支持 | P1 | 群组消息处理 | 支持提及触发、回复标签 |
| 投票功能 | P1 | 多选投票消息 | 支持 WhatsApp/Discord/Teams |
| DM 配对 | P0 | 私信配对安全机制 | 支持配对码、白名单管理 |
| 消息格式 | P0 | 统一消息格式 | 支持 Markdown、富文本转换 |

##### 2.2.4.5 渠道配置示例

```json5
{
  channels: {
    telegram: {
      enabled: true,
      botToken: "123:abc",
      dmPolicy: "pairing",   // pairing | allowlist | open | disabled
      allowFrom: ["tg:123"],
      groupPolicy: "mention",
      mentionPatterns: ["@WoAgent", "WoAgent"]
    },
    whatsapp: {
      enabled: true,
      dmPolicy: "allowlist",
      allowFrom: ["+15555550123"],
      accounts: {
        personal: { enabled: true },
        business: { enabled: true }
      }
    }
  }
}
```

#### 2.2.5 记忆管理 (Memory)

**功能描述**：AI 记忆存储和检索系统，采用缓存和数据库结合方式，支持短期、中期、长期记忆分类管理。

##### 2.2.5.1 记忆层次架构

| 记忆类型 | 存储位置 | 保留时间 | 用途 |
|---------|---------|---------|------|
| **短期记忆** | 内存缓存 | 会话期间 | 当前对话上下文、临时信息 |
| **中期记忆** | SQLite/数据库 | 7-30 天 | 近期交互、任务状态、用户偏好 |
| **长期记忆** | Markdown 文件 + 数据库 | 永久 | 重要决策、用户画像、知识沉淀 |

##### 2.2.5.2 存储格式

**Markdown 文件格式**：

```markdown
# 记忆条目

---
id: mem_20260224_001
type: long_term
category: user_preference
tags: [theme, dark_mode, accessibility]
created: 2026-02-24T10:30:00Z
importance: 0.85
---

用户偏好深色主题，在代码编辑和文档阅读时使用。
```

**数据库表结构**：

```sql
CREATE TABLE memories (
    id VARCHAR(64) PRIMARY KEY,
    type VARCHAR(20) NOT NULL,        -- short_term, mid_term, long_term
    category VARCHAR(50),             -- 分类
    key VARCHAR(255),                 -- 记忆键
    value TEXT,                       -- 记忆值
    tags JSON,                        -- 标签数组
    embedding BLOB,                   -- 向量嵌入
    importance FLOAT DEFAULT 0.5,     -- 重要性评分
    access_count INT DEFAULT 0,       -- 访问次数
    last_accessed TIMESTAMP,          -- 最后访问时间
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,             -- 过期时间
    file_path VARCHAR(255)            -- 关联的 MD 文件路径
);

CREATE INDEX idx_memory_type ON memories(type);
CREATE INDEX idx_memory_category ON memories(category);
CREATE INDEX idx_memory_tags ON memories(tags);
CREATE INDEX idx_memory_importance ON memories(importance);
```

##### 2.2.5.3 功能需求

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 记忆存储 | P0 | 存储记忆到系统 | 支持分类、标签、重要性标记 |
| 记忆检索 | P0 | 根据查询检索记忆 | 支持语义搜索、关键词搜索、标签过滤 |
| 记忆分类 | P0 | 记忆分类管理 | 支持自动分类和手动分类 |
| 动态召回 | P0 | 根据任务动态召回记忆 | 支持相关性排序、重要性加权 |
| 向量嵌入 | P0 | 文本向量化 | 支持本地/远程嵌入服务 |
| 记忆卫生 | P1 | 自动清理过期记忆 | 支持配置保留策略、重要性保护 |
| 记忆压缩 | P1 | 压缩记忆内容 | 支持摘要生成、信息提取 |
| 记忆导入导出 | P2 | 记忆数据导入导出 | 支持 JSON/Markdown 格式 |

##### 2.2.5.4 动态召回机制

```
┌─────────────────────────────────────────────────────────────────┐
│                      动态召回流程                                │
├─────────────────────────────────────────────────────────────────┤
│  1. 任务分析 → 提取关键词、意图、实体                            │
│  2. 多路召回 → 语义召回 + 关键词召回 + 标签召回                  │
│  3. 相关性计算 → 向量相似度 + 重要性 + 时效性                    │
│  4. 结果融合 → 加权排序、去重、截断                              │
│  5. 上下文注入 → 将召回结果注入提示词                            │
└─────────────────────────────────────────────────────────────────┘
```

**召回策略配置**：

```json5
{
  memory: {
    recall: {
      maxResults: 10,           // 最大返回数量
      minRelevance: 0.6,        // 最小相关性阈值
      weights: {
        semantic: 0.4,          // 语义相似度权重
        importance: 0.3,        // 重要性权重
        recency: 0.2,           // 时效性权重
        accessCount: 0.1        // 访问频率权重
      },
      byTaskType: {
        "conversation": { maxResults: 5, minRelevance: 0.5 },
        "coding": { maxResults: 15, minRelevance: 0.7 },
        "decision": { maxResults: 20, minRelevance: 0.6 }
      }
    }
  }
}
```

##### 2.2.5.5 核心接口设计

```java
/**
 * 记忆管理接口
 * 提供记忆存储、检索和管理功能
 */
public interface MemoryManager {
    
    /**
     * 存储记忆
     * @param key 记忆键
     * @param value 记忆值
     * @param category 分类
     * @param tags 标签列表
     * @param type 记忆类型 (short_term/mid_term/long_term)
     * @return 存储结果
     */
    Mono<MemoryEntry> store(String key, String value, String category, 
                            List<String> tags, MemoryType type);
    
    /**
     * 语义检索记忆
     * @param query 查询字符串
     * @param config 检索配置
     * @return 记忆条目列表
     */
    Flux<MemoryEntry> recall(String query, RecallConfig config);
    
    /**
     * 按标签检索记忆
     * @param tags 标签列表
     * @param limit 返回数量限制
     * @return 记忆条目列表
     */
    Flux<MemoryEntry> findByTags(List<String> tags, int limit);
    
    /**
     * 按分类检索记忆
     * @param category 分类名称
     * @param limit 返回数量限制
     * @return 记忆条目列表
     */
    Flux<MemoryEntry> findByCategory(String category, int limit);
    
    /**
     * 删除记忆
     * @param id 记忆 ID
     * @return 删除结果
     */
    Mono<Boolean> forget(String id);
    
    /**
     * 清理过期记忆
     * @param config 清理配置
     * @return 清理数量
     */
    Mono<Long> cleanup(CleanupConfig config);
    
    /**
     * 获取记忆统计信息
     * @return 统计信息
     */
    Mono<MemoryStats> getStats();
    
    /**
     * 导出记忆
     * @param format 导出格式 (json/markdown)
     * @param filter 过滤条件
     * @return 导出数据
     */
    Mono<String> export(String format, MemoryFilter filter);
    
    /**
     * 导入记忆
     * @param data 导入数据
     * @param format 导入格式
     * @return 导入数量
     */
    Mono<Long> importData(String data, String format);
}

/**
 * 记忆条目
 */
public class MemoryEntry {
    private String id;              // 记忆 ID
    private MemoryType type;        // 记忆类型
    private String category;        // 分类
    private String key;             // 记忆键
    private String value;           // 记忆值
    private List<String> tags;      // 标签列表
    private float[] embedding;      // 向量嵌入
    private double importance;      // 重要性评分
    private int accessCount;        // 访问次数
    private Instant createdAt;      // 创建时间
    private Instant expiresAt;      // 过期时间
    private String filePath;        // 关联文件路径
}

/**
 * 记忆类型枚举
 */
public enum MemoryType {
    SHORT_TERM,   // 短期记忆
    MID_TERM,     // 中期记忆
    LONG_TERM     // 长期记忆
}

/**
 * 召回配置
 */
public class RecallConfig {
    private int maxResults = 10;
    private double minRelevance = 0.6;
    private MemoryType type;           // 限定记忆类型
    private String category;           // 限定分类
    private List<String> tags;         // 限定标签
    private Map<String, Double> weights; // 权重配置
}
```

#### 2.2.6 工具系统 (Tools)

**功能描述**：外部工具集成和执行系统，支持工具组、权限策略和沙箱隔离。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 工具注册 | P0 | 动态注册和管理工具 | 支持热加载、插件扩展 |
| 工具执行 | P0 | 安全执行工具操作 | 沙箱隔离，超时控制 |
| 权限控制 | P0 | 工具执行权限管理 | 支持白名单、黑名单、工具组 |
| 工具组 | P0 | 预定义工具组 | runtime、fs、sessions、memory、web、ui 等 |
| 工具配置 | P0 | 工具策略配置 | 支持全局、代理、提供商级别配置 |
| 浏览器控制 | P1 | 集成浏览器自动化 | 支持独立配置文件、CDP 控制 |
| 文件操作 | P0 | 文件读写编辑工具 | read、write、edit、apply_patch |
| 进程执行 | P0 | Shell 命令执行 | exec、bash、process |
| 会话工具 | P0 | 跨会话通信工具 | sessions_list、sessions_send、sessions_spawn |
| 内存工具 | P0 | 记忆检索工具 | memory_search、memory_get |
| Web 工具 | P1 | Web 搜索和获取 | web_search、web_fetch |
| 消息工具 | P0 | 消息发送工具 | message、poll |
| 节点工具 | P2 | 设备节点控制 | nodes、camera、screen_record |
| 自动化工具 | P1 | 定时和网关工具 | cron、gateway |
| 沙箱模式 | P0 | 工具执行沙箱 | 支持工作区隔离、权限限制 |

**工具组定义**：

| 工具组 | 包含工具 |
|-------|---------|
| group:runtime | exec, bash, process |
| group:fs | read, write, edit, apply_patch |
| group:sessions | sessions_list, sessions_history, sessions_send, sessions_spawn, session_status |
| group:memory | memory_search, memory_get |
| group:web | web_search, web_fetch |
| group:ui | browser, canvas |
| group:automation | cron, gateway |
| group:messaging | message |
| group:nodes | nodes |
| group:openclaw | 所有内置工具 |

**工具配置示例**：

```json5
{
  tools: {
    profile: "coding",  // minimal, coding, messaging, full
    allow: ["group:fs", "browser"],
    deny: ["group:runtime"],
    byProvider: {
      "openai/gpt-4": { profile: "minimal" }
    }
  }
}
```

**核心接口设计**：

```java
/**
 * 工具接口
 * 定义工具的基本操作
 */
public interface Tool {
    
    /**
     * 获取工具名称
     * @return 工具名称
     */
    String getName();
    
    /**
     * 获取工具描述
     * @return 工具描述
     */
    String getDescription();
    
    /**
     * 获取工具参数模式
     * @return JSON Schema 格式的参数模式
     */
    String getParameterSchema();
    
    /**
     * 获取工具所属组
     * @return 工具组列表
     */
    List<String> getGroups();
    
    /**
     * 执行工具
     * @param parameters 执行参数
     * @param context 执行上下文
     * @return 执行结果
     */
    Mono<ToolResult> execute(Map<String, Object> parameters, ToolContext context);
    
    /**
     * 验证参数
     * @param parameters 待验证参数
     * @return 验证结果
     */
    boolean validateParameters(Map<String, Object> parameters);
}

/**
 * 工具管理器接口
 * 管理工具注册、权限和执行
 */
public interface ToolManager {
    
    /**
     * 注册工具
     * @param tool 工具实例
     * @return 注册结果
     */
    Mono<Boolean> register(Tool tool);
    
    /**
     * 获取可用工具列表
     * @param policy 工具策略
     * @return 工具列表
     */
    Flux<Tool> getAvailableTools(ToolPolicy policy);
    
    /**
     * 执行工具
     * @param name 工具名称
     * @param parameters 参数
     * @param context 执行上下文
     * @return 执行结果
     */
    Mono<ToolResult> execute(String name, Map<String, Object> parameters, ToolContext context);
}
```

##### 2.2.6.1 浏览器控制归属说明

**浏览器控制 (Browser Tool) 属于工具 (Tool)，而非技能 (Skill)**

| 概念 | 定义 | 浏览器控制归属 |
|------|------|---------------|
| **Tool** | 可执行代码模块，提供具体功能能力 | ✅ 浏览器控制是 Tool |
| **Skill** | 指导性文档 (SKILL.md)，教 AI 如何使用工具 | ❌ 不是 Skill |

**原因分析**：

1. **可执行性**：浏览器控制包含具体的执行逻辑（CDP 协议、Playwright 操作）
2. **参数化**：接受结构化参数（URL、选择器、操作类型）
3. **返回结果**：返回执行结果（截图、快照、操作状态）
4. **Schema 定义**：有明确的 JSON Schema 参数定义

**Skill 关联**：

虽然浏览器控制是 Tool，但可以配合 Skill 使用：

```markdown
# browser-automation SKILL.md

## 如何使用浏览器工具

1. **页面导航**：使用 `browser_navigate` 打开目标页面
2. **元素定位**：使用 `browser_snapshot` 获取页面结构
3. **交互操作**：使用 `browser_click`、`browser_type` 进行交互
4. **结果验证**：使用 `browser_screenshot` 验证操作结果

## 最佳实践

- 先获取快照再操作，避免选择器错误
- 使用 ref 而非 CSS 选择器，更稳定
- 对于复杂操作，分步执行并验证
```

##### 2.2.6.2 工具与 Skill 的关系

```
┌─────────────────────────────────────────────────────────────────┐
│                    Tool 与 Skill 关系                            │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌─────────────┐                      ┌─────────────┐          │
│  │    Tool     │                      │    Skill    │          │
│  │  (可执行)    │                      │  (指导性)    │          │
│  ├─────────────┤                      ├─────────────┤          │
│  │ • browser   │  ←─── 指导使用 ────  │ • browser-  │          │
│  │ • exec      │                      │   automation│          │
│  │ • read      │  ←─── 指导使用 ────  │ • coding-   │          │
│  │ • write     │                      │   best-     │          │
│  │ • ...       │                      │   practices │          │
│  └─────────────┘                      └─────────────┘          │
│                                                                 │
│  Tool = 能力 (What you can do)                                   │
│  Skill = 知识 (How to do it well)                                │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

#### 2.2.7 上下文工程 (Context Engineering)

**功能描述**：上下文工程是 2025 年 AI 应用开发的核心能力，从"如何措辞"转向"提供什么信息"，构建动态系统在正确时间以正确格式提供正确信息和工具。

##### 2.2.7.1 核心概念

**从 Prompt Engineering 到 Context Engineering**：

| 维度 | Prompt Engineering | Context Engineering |
|------|-------------------|---------------------|
| **核心问题** | 如何措辞 | 提供什么信息 |
| **系统类型** | 静态模板 | 动态系统 |
| **关注点** | 单次输入 | 全局上下文管理 |
| **扩展性** | 难以扩展 | 高度可扩展 |
| **适用场景** | 简单对话 | 复杂 Agent 任务 |

**上下文窗口构成**：

```
┌─────────────────────────────────────────────────────────────────┐
│                      上下文窗口 (Context Window)                  │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    系统提示词 (System Prompt)             │   │
│  │  • 规则和行为约束                                         │   │
│  │  • 工具列表 + 描述                                        │   │
│  │  • Skills 列表 (元数据)                                   │   │
│  │  • 时间/运行时信息                                        │   │
│  │  • 注入的工作区文件 (AGENTS.md, SOUL.md, USER.md 等)      │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    对话历史 (Conversation History)        │   │
│  │  • 用户消息                                               │   │
│  │  • 助手响应                                               │   │
│  │  • 压缩摘要 (Compaction Summaries)                        │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    工具调用与结果 (Tool Calls/Results)    │   │
│  │  • 工具调用参数                                           │   │
│  │  • 工具执行结果                                           │   │
│  │  • 附件/转录 (图片/音频/文件)                             │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

##### 2.2.7.2 功能需求

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 上下文构建 | P0 | 动态构建系统提示词 | 支持多部分组合、优先级排序 |
| 上下文压缩 | P0 | 自动压缩历史对话 | 支持摘要生成、Token 预算控制 |
| 上下文修剪 | P0 | 裁剪旧工具结果 | 支持软裁剪、硬清除 |
| Token 预算 | P0 | Token 使用预算管理 | 支持预算分配、超限预警 |
| 上下文检查 | P0 | 上下文状态检查 | 支持 /context、/status 命令 |
| 动态召回 | P0 | 根据任务动态召回记忆 | 支持多路召回、相关性排序 |
| 引导注入 | P0 | 工作区引导文件注入 | 支持 AGENTS.md、SOUL.md 等 |
| 提示词模式 | P1 | 多种提示词模式 | 支持 full、minimal、none |

##### 2.2.7.3 上下文构建流程

```
┌─────────────────────────────────────────────────────────────────┐
│                    上下文构建流程                                │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  1. 任务分析                                                    │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 解析用户意图和任务类型                                 │ │
│     │ • 提取关键词、实体、依赖关系                             │ │
│     │ • 确定所需上下文范围                                     │ │
│     └─────────────────────────────────────────────────────────┘ │
│                              │                                  │
│                              ▼                                  │
│  2. 多路召回                                                    │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 语义召回：向量相似度检索                               │ │
│     │ • 关键词召回：BM25 全文检索                              │ │
│     │ • 标签召回：分类标签过滤                                 │ │
│     │ • 时间召回：近期交互优先                                 │ │
│     └─────────────────────────────────────────────────────────┘ │
│                              │                                  │
│                              ▼                                  │
│  3. 相关性计算                                                  │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 向量相似度权重 (40%)                                   │ │
│     │ • 重要性权重 (30%)                                       │ │
│     │ • 时效性权重 (20%)                                       │ │
│     │ • 访问频率权重 (10%)                                     │ │
│     └─────────────────────────────────────────────────────────┘ │
│                              │                                  │
│                              ▼                                  │
│  4. Token 预算控制                                              │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 计算当前上下文大小                                     │ │
│     │ • 按优先级裁剪低相关性内容                               │ │
│     │ • 保留必需的依赖任务产出                                 │ │
│     │ • 压缩或摘要化历史对话                                   │ │
│     └─────────────────────────────────────────────────────────┘ │
│                              │                                  │
│                              ▼                                  │
│  5. 上下文注入                                                  │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 构建系统提示词                                         │ │
│     │ • 注入工作区引导文件                                     │ │
│     │ • 添加动态上下文 (时间、运行时)                          │ │
│     │ • 组装最终上下文窗口                                     │ │
│     └─────────────────────────────────────────────────────────┘ │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

##### 2.2.7.4 上下文压缩策略

**自动压缩**：

| 策略 | 描述 | 触发条件 |
|------|------|---------|
| 摘要压缩 | 将旧对话总结为摘要条目 | 接近上下文窗口限制 |
| 工具结果修剪 | 裁剪旧的工具结果 | 工具结果累积过多 |
| 软裁剪 | 保留工具结果头尾，中间省略 | 单个结果过大 |
| 硬清除 | 用占位符替换整个工具结果 | 超过硬清除阈值 |

**配置示例**：

```json5
{
  agents: {
    defaults: {
      compaction: {
        enabled: true,
        threshold: 0.85,        // 85% 窗口时触发
        preserveRecent: 10,     // 保留最近 10 条消息
        summarizeOlder: true    // 摘要化旧消息
      },
      contextPruning: {
        mode: "adaptive",       // adaptive / aggressive
        keepLastAssistants: 5,  // 保留最近 5 条助手消息
        softTrimRatio: 0.7,     // 70% 时软裁剪
        hardClearRatio: 0.9,    // 90% 时硬清除
        minPrunableToolChars: 5000
      }
    }
  }
}
```

##### 2.2.7.5 核心接口设计

```java
/**
 * 上下文工程管理器
 * 管理上下文构建、压缩和优化
 */
public interface ContextEngineeringManager {
    
    /**
     * 构建上下文
     * @param request 上下文构建请求
     * @return 构建结果
     */
    Mono<ContextBuildResult> buildContext(ContextBuildRequest request);
    
    /**
     * 压缩上下文
     * @param history 对话历史
     * @param config 压缩配置
     * @return 压缩结果
     */
    Mono<CompactionResult> compact(List<Message> history, CompactionConfig config);
    
    /**
     * 修剪工具结果
     * @param context 当前上下文
     * @param config 修剪配置
     * @return 修剪后的上下文
     */
    Mono<Context> pruneToolResults(Context context, PruningConfig config);
    
    /**
     * 计算 Token 预算
     * @param context 当前上下文
     * @param modelRef 模型引用
     * @return Token 预算信息
     */
    Mono<TokenBudget> calculateBudget(Context context, String modelRef);
    
    /**
     * 检查上下文状态
     * @return 上下文状态
     */
    Mono<ContextStatus> checkStatus();
    
    /**
     * 动态召回记忆
     * @param query 查询
     * @param config 召回配置
     * @return 召回结果
     */
    Flux<MemoryEntry> dynamicRecall(String query, RecallConfig config);
}

/**
 * 上下文构建请求
 */
public class ContextBuildRequest {
    private String agentId;              // 代理 ID
    private String taskType;             // 任务类型
    private List<String> dependencies;   // 依赖任务
    private int maxTokens;               // 最大 Token 数
    private boolean includeWorkspace;    // 包含工作区文件
    private boolean includeMemory;       // 包含记忆召回
    private boolean includeKnowledge;    // 包含知识库
}

/**
 * Token 预算
 */
public class TokenBudget {
    private int total;          // 总预算
    private int used;           // 已使用
    private int available;      // 可用
    private int systemPrompt;   // 系统提示词
    private int history;        // 对话历史
    private int tools;          // 工具 Schema
    private int reserved;       // 预留 (响应)
}
```

##### 2.2.7.6 Prompt 注入时机和策略

**设计理念**：根据任务类型动态调整 Prompt 注入内容，实现智能压缩和按需注入，在保证响应质量的同时最大化 Token 效率。

**任务类型分类**：

| 任务类型 | 描述 | 特点 | 示例 |
|---------|------|------|------|
| **Quick** | 快速查询 | 短问题，无需工具 | "2+2等于多少" |
| **Simple** | 简单操作 | 单工具调用 | "读取 config.toml 文件" |
| **Standard** | 标准任务 | 需要中等上下文 | "分析项目结构" |
| **Complex** | 复杂任务 | 多步骤，需完整上下文 | "设计并实现认证系统" |
| **Technical** | 技术任务 | 深度技术实现 | "修复 API 认证 bug" |
| **Creative** | 创意任务 | 内容生成 | "写一个关于机器人的故事" |
| **Conversation** | 对话交互 | 闲聊讨论 | "聊聊人工智能的未来" |
| **Orchestrator** | 编排任务 | 多智能体协调 | "协调多个代理完成任务" |

**Prompt 组件注入策略矩阵**：

```
┌──────────────────────────────────────────────────────────────────────────────────┐
│                        Prompt 组件注入策略矩阵                                      │
├──────────────────────────────────────────────────────────────────────────────────┤
│                                                                                  │
│  任务类型      │ Soul人格 │ 身份标识 │ 工具列表 │ 记忆上下文 │ 知识库 │ 经验库    │
│  ─────────────┼─────────┼─────────┼─────────┼───────────┼────────┼────────── │
│  Quick        │   ✗     │   ✗     │  简化   │    ✗      │   ✗    │    ✗      │
│  Simple       │   ✗     │   ✗     │  相关   │    ✗      │   ✗    │    ✗      │
│  Standard     │   ✗     │   ✗     │  完整   │   可选    │   ✗    │    ✗      │
│  Complex      │   ✗     │   ✓     │  完整   │   完整    │  完整  │   完整    │
│  Technical    │   ✗     │   ✓     │  完整   │   完整    │  完整  │   完整    │
│  Creative     │   ✓     │   ✗     │  相关   │   可选    │   ✗    │    ✗      │
│  Conversation │   ✓     │   ✗     │  简化   │   完整    │   ✗    │    ✗      │
│  Orchestrator │   ✗     │   ✓     │  完整   │   完整    │  完整  │   完整    │
│                                                                                  │
│  图例: ✓ = 完整注入, ✗ = 不注入, 简化 = 精简版本, 相关 = 仅相关工具, 可选 = 按需  │
│                                                                                  │
└──────────────────────────────────────────────────────────────────────────────────┘
```

**压缩级别对应关系**：

| 压缩级别 | 适用任务类型 | Soul 压缩 | 工具压缩 | 记忆压缩 |
|---------|-------------|----------|---------|---------|
| **Aggressive** | Quick, Simple | 仅名称 | 仅核心工具 | 不注入 |
| **Moderate** | Standard, Creative, Conversation | 保留核心特质 | 简化描述 | 最多 3 条 |
| **Light** | Complex, Technical | 完整人格 | 完整描述 | 完整内容 |
| **Minimal** | Orchestrator | 完整人格 | 完整描述 | 完整内容 |

**注入时机决策流程**：

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                         Prompt 注入时机决策流程                                    │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  用户消息输入                                                                    │
│       │                                                                         │
│       ▼                                                                         │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  1. 任务类型分析                                                          │   │
│  │     • 关键词匹配 (design, debug, create, chat...)                        │   │
│  │     • 字数统计 (≤5 词 → Quick, ≤15 词 → Simple)                          │   │
│  │     • 工具需求检测 (是否需要工具调用)                                      │   │
│  │     • 复杂度评估 (单步/多步/编排)                                          │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│       │                                                                         │
│       ▼                                                                         │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  2. 压缩级别确定                                                          │   │
│  │     • Quick/Simple → Aggressive (激进压缩)                                │   │
│  │     • Standard/Creative/Conversation → Moderate (适度压缩)               │   │
│  │     • Complex/Technical → Light (轻度压缩)                               │   │
│  │     • Orchestrator → Minimal (最小压缩)                                  │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│       │                                                                         │
│       ▼                                                                         │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  3. 组件选择与注入                                                        │   │
│  │     • Soul 注入判断: Creative/Conversation → 完整, Complex/Technical →   │   │
│  │       简短身份, 其他 → 不注入                                             │   │
│  │     • 工具注入: 根据任务类型选择完整/相关/简化列表                        │   │
│  │     • 记忆注入: 按压缩级别决定是否注入及条目数量                          │   │
│  │     • 知识/经验: 仅 Complex/Technical/Orchestrator 注入                  │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│       │                                                                         │
│       ▼                                                                         │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  4. Token 预算控制                                                        │   │
│  │     • 计算当前组件 Token 占用                                             │   │
│  │     • 超出预算时按优先级裁剪:                                             │   │
│  │       1. 经验库 → 知识库 → 记忆上下文 → 工具描述 → Soul                   │   │
│  │     • 保留必需组件: 任务描述、安全规则                                     │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│       │                                                                         │
│       ▼                                                                         │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  5. 缓存检查与复用                                                        │   │
│  │     • 生成缓存 Key (workspace + model + message + taskType)              │   │
│  │     • 命中缓存 → 直接返回缓存的 Prompt                                    │   │
│  │     • 未命中 → 构建新 Prompt 并缓存                                       │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│       │                                                                         │
│       ▼                                                                         │
│  最终系统提示词输出                                                              │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

##### 2.2.7.7 智能压缩机制

**Soul 人格压缩**：

| 压缩级别 | 输出示例 | Token 节省 |
|---------|---------|-----------|
| **完整** | 完整的四层人格描述，包含核心本质、人格矩阵、情感状态、表达风格 | 基准 |
| **轻度** | 保留核心本质和表达风格，省略人格矩阵细节 | ~40% |
| **适度** | 仅保留名称、本质、目的、核心边界 | ~70% |
| **激进** | 仅保留名称标识 `Identity: Clara` | ~95% |

**Soul 压缩实现示例**：

```java
/**
 * Soul 压缩器
 */
public class SoulCompressor {
    
    /**
     * 压缩 Soul 提示词
     * @param soul 灵魂配置
     * @param level 压缩级别
     * @return 压缩后的提示词
     */
    public String compressSoul(Soul soul, CompressionLevel level) {
        return switch (level) {
            case MINIMAL -> soul.toSystemPrompt(); // 完整输出
            
            case LIGHT -> {
                // 保留核心本质和表达风格
                StringBuilder sb = new StringBuilder();
                sb.append("## Identity\n");
                sb.append("**Name:** ").append(soul.getEssence().getName()).append("\n");
                sb.append("**Nature:** ").append(soul.getEssence().getNature()).append("\n");
                sb.append("**Purpose:** ").append(soul.getEssence().getPurpose()).append("\n");
                sb.append("\n## Communication Style\n");
                sb.append(soul.getExpression().getStyle()).append("\n");
                yield sb.toString();
            }
            
            case MODERATE -> {
                // 仅保留核心信息
                StringBuilder sb = new StringBuilder();
                sb.append("## Identity\n");
                sb.append("**Name:** ").append(soul.getEssence().getName()).append("\n");
                sb.append("**Nature:** ").append(soul.getEssence().getNature()).append("\n");
                sb.append("\n## Boundaries\n");
                for (String boundary : soul.getEssence().getInviolableBoundaries()) {
                    sb.append("- ").append(boundary).append("\n");
                }
                yield sb.toString();
            }
            
            case AGGRESSIVE -> {
                // 仅保留名称
                yield "Identity: " + soul.getEssence().getName() + "\n";
            }
        };
    }
}
```

**工具列表压缩**：

| 压缩级别 | 输出示例 | Token 节省 |
|---------|---------|-----------|
| **完整** | 所有工具完整描述 | 基准 |
| **轻度** | 核心工具完整 + 其他工具计数 | ~30% |
| **适度** | 核心工具名称 + 其他工具计数 | ~60% |
| **激进** | 仅核心工具名称 | ~80% |

**工具压缩实现示例**：

```java
/**
 * 工具列表压缩器
 */
public class ToolCompressor {
    
    // 核心工具列表
    private static final Set<String> ESSENTIAL_TOOLS = Set.of(
        "shell", "file_read", "file_write",
        "memory_store", "memory_recall"
    );
    
    /**
     * 压缩工具列表
     * @param tools 工具列表
     * @param level 压缩级别
     * @return 压缩后的工具描述
     */
    public String compressTools(List<Tool> tools, CompressionLevel level) {
        return switch (level) {
            case MINIMAL -> {
                // 完整输出所有工具
                StringBuilder sb = new StringBuilder("## Tools\n\n");
                for (Tool tool : tools) {
                    sb.append("- ").append(tool.getName()).append(": ")
                      .append(tool.getDescription()).append("\n");
                }
                yield sb.toString();
            }
            
            case LIGHT -> {
                // 核心工具完整 + 其他工具计数
                StringBuilder sb = new StringBuilder("## Tools\n\n");
                int other = 0;
                for (Tool tool : tools) {
                    if (ESSENTIAL_TOOLS.contains(tool.getName())) {
                        String shortDesc = tool.getDescription().split("\\.")[0];
                        sb.append("- ").append(tool.getName()).append(": ")
                          .append(shortDesc).append("\n");
                    } else {
                        other++;
                    }
                }
                if (other > 0) {
                    sb.append("- ... ").append(other).append(" more tools\n");
                }
                yield sb.toString();
            }
            
            case MODERATE -> {
                // 核心工具名称 + 其他工具计数
                StringBuilder sb = new StringBuilder("## Tools\n");
                int other = 0;
                for (Tool tool : tools) {
                    if (ESSENTIAL_TOOLS.contains(tool.getName())) {
                        sb.append(tool.getName()).append(" ");
                    } else {
                        other++;
                    }
                }
                if (other > 0) {
                    sb.append("+").append(other).append(" more");
                }
                sb.append("\n\nUse Ս[{\"name\":\"tool\",\"args\":{}}]\n");
                yield sb.toString();
            }
            
            case AGGRESSIVE -> {
                // 仅核心工具名称
                StringBuilder sb = new StringBuilder("Tools: ");
                int count = 0;
                for (Tool tool : tools) {
                    if (ESSENTIAL_TOOLS.contains(tool.getName()) && count < 3) {
                        if (count > 0) sb.append(", ");
                        sb.append(tool.getName());
                        count++;
                    }
                }
                int other = tools.size() - count;
                if (other > 0) {
                    sb.append(" +").append(other);
                }
                sb.append("\nUse Ս[{name,args}]\n");
                yield sb.toString();
            }
        };
    }
}
```

**记忆上下文压缩**：

| 压缩级别 | 输出示例 | Token 节省 |
|---------|---------|-----------|
| **完整** | 完整记忆内容 | 基准 |
| **轻度** | 完整内容，条目数限制 | ~20% |
| **适度** | 最多 3 条，每条截断 60 字符 | ~60% |
| **激进** | 最多 2 条，每条截断 30 字符，单行格式 | ~80% |

##### 2.2.7.8 动态注入策略

**任务感知的动态调整**：

```java
/**
 * Prompt 优化器
 * 根据任务类型动态调整注入内容
 */
public class PromptOptimizer {
    
    private final TaskAnalyzer taskAnalyzer;
    private final PromptCompressor compressor;
    private final PromptCache cache;
    
    /**
     * 构建优化的系统提示词
     * @param context 构建上下文
     * @return 优化后的提示词
     */
    public OptimizedPrompt buildOptimizedSystemPrompt(PromptBuildContext context) {
        // 1. 分析任务类型
        TaskType taskType = taskAnalyzer.analyze(
            context.getUserMessage(),
            context.getAvailableTools()
        );
        
        // 2. 确定压缩级别
        CompressionLevel level = getCompressionLevel(taskType);
        
        // 3. 检查缓存
        String cacheKey = generateCacheKey(context, taskType);
        Optional<String> cached = cache.get(cacheKey);
        if (cached.isPresent()) {
            return new OptimizedPrompt(cached.get(), taskType, true);
        }
        
        // 4. 构建提示词
        StringBuilder prompt = new StringBuilder();
        List<PromptComponent> components = new ArrayList<>();
        
        // 4.1 Soul 注入
        if (shouldIncludeSoul(taskType)) {
            String soulPrompt = context.getSoul().toSystemPrompt();
            prompt.append(compressor.compressSoul(soulPrompt, level));
            components.add(PromptComponent.SOUL);
        } else if (shouldIncludeIdentity(taskType)) {
            prompt.append("Identity: ")
                  .append(context.getSoul().getEssence().getName())
                  .append("\n\n");
            components.add(PromptComponent.IDENTITY);
        }
        
        // 4.2 工具注入
        if (!context.getTools().isEmpty()) {
            prompt.append(compressor.compressTools(context.getTools(), level));
            components.add(PromptComponent.TOOLS);
        }
        
        // 4.3 任务指令
        prompt.append("## Task\n\nAct on user messages. Use tools to fulfill requests.\n\n");
        components.add(PromptComponent.TASK);
        
        // 4.4 安全规则 (始终注入)
        prompt.append("## Safety\n");
        prompt.append("- Don't exfiltrate private data\n");
        prompt.append("- Don't run destructive commands without asking\n");
        prompt.append("- When in doubt, ask\n\n");
        components.add(PromptComponent.SAFETY);
        
        // 4.5 记忆注入
        if (shouldIncludeMemory(taskType) && !context.getMemories().isEmpty()) {
            prompt.append(compressor.compressMemory(context.getMemories(), level));
            components.add(PromptComponent.MEMORY);
        }
        
        // 4.6 知识/经验注入
        if (shouldIncludeKnowledge(taskType)) {
            prompt.append(buildKnowledgeSection(context.getKnowledge(), level));
            components.add(PromptComponent.KNOWLEDGE);
        }
        
        if (shouldIncludeExperience(taskType)) {
            prompt.append(buildExperienceSection(context.getExperiences(), level));
            components.add(PromptComponent.EXPERIENCE);
        }
        
        // 4.7 运行时信息
        prompt.append("## Workspace\nDir: `").append(context.getWorkspaceDir()).append("`\n\n");
        prompt.append("## Runtime\nModel: ").append(context.getModelName()).append("\n");
        components.add(PromptComponent.RUNTIME);
        
        // 5. 缓存结果
        String finalPrompt = prompt.toString();
        cache.put(cacheKey, finalPrompt);
        
        return new OptimizedPrompt(finalPrompt, taskType, components);
    }
    
    /**
     * 判断是否注入完整 Soul 人格
     * 仅 Creative 和 Conversation 任务注入完整人格
     */
    public boolean shouldIncludeSoul(TaskType taskType) {
        return taskType == TaskType.CREATIVE 
            || taskType == TaskType.CONVERSATION;
    }
    
    /**
     * 判断是否注入简短身份标识
     * Complex、Technical、Orchestrator 任务注入简短身份
     */
    public boolean shouldIncludeIdentity(TaskType taskType) {
        return taskType == TaskType.COMPLEX
            || taskType == TaskType.TECHNICAL
            || taskType == TaskType.ORCHESTRATOR;
    }
    
    /**
     * 判断是否注入记忆上下文
     */
    public boolean shouldIncludeMemory(TaskType taskType) {
        return taskType == TaskType.CONVERSATION
            || taskType == TaskType.COMPLEX
            || taskType == TaskType.TECHNICAL;
    }
    
    /**
     * 判断是否注入知识库
     */
    public boolean shouldIncludeKnowledge(TaskType taskType) {
        return taskType == TaskType.COMPLEX
            || taskType == TaskType.TECHNICAL
            || taskType == TaskType.ORCHESTRATOR;
    }
    
    /**
     * 判断是否注入经验库
     */
    public boolean shouldIncludeExperience(TaskType taskType) {
        return taskType == TaskType.COMPLEX
            || taskType == TaskType.TECHNICAL;
    }
    
    /**
     * 获取压缩级别
     */
    public CompressionLevel getCompressionLevel(TaskType taskType) {
        return switch (taskType) {
            case QUICK, SIMPLE -> CompressionLevel.AGGRESSIVE;
            case STANDARD -> CompressionLevel.MODERATE;
            case COMPLEX, TECHNICAL -> CompressionLevel.LIGHT;
            case CREATIVE, CONVERSATION -> CompressionLevel.MODERATE;
            case ORCHESTRATOR -> CompressionLevel.MINIMAL;
        };
    }
}
```

##### 2.2.7.9 Prompt 缓存机制

**缓存策略**：

| 配置项 | 默认值 | 描述 |
|-------|-------|------|
| max_entries | 100 | 最大缓存条目数 |
| ttl_seconds | 3600 | 缓存有效期 (1小时) |
| eviction_policy | LRU | 淘汰策略 (最近最少使用) |

**缓存 Key 生成**：

```java
/**
 * 生成缓存 Key
 * 基于 SHA256 哈希，确保唯一性和一致性
 */
public String generateCacheKey(PromptBuildContext context, TaskType taskType) {
    String input = String.join("|",
        context.getWorkspaceDir().toString(),
        context.getModelName(),
        context.getUserMessage(),
        taskType.name()
    );
    
    return Hashing.sha256()
        .hashString(input, StandardCharsets.UTF_8)
        .toString();
}
```

**缓存统计**：

```java
/**
 * 缓存统计信息
 */
public class CacheStats {
    private long hits;          // 命中次数
    private long misses;        // 未命中次数
    private int entries;        // 当前条目数
    private double hitRate;     // 命中率
    
    public double getHitRate() {
        long total = hits + misses;
        return total > 0 ? (double) hits / total : 0.0;
    }
}
```

##### 2.2.7.10 Token 预算分配

**预算分配策略**：

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                         Token 预算分配策略                                        │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  总预算: max_tokens (如 4096)                                                    │
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  系统提示词 (System Prompt) - 约 30%                                      │   │
│  │  ├── Soul 人格: 0-800 tokens (按任务类型调整)                             │   │
│  │  ├── 工具列表: 200-500 tokens (按压缩级别调整)                            │   │
│  │  ├── 安全规则: ~50 tokens (固定)                                          │   │
│  │  └── 运行时信息: ~30 tokens (固定)                                        │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  上下文注入 (Context Injection) - 约 40%                                  │   │
│  │  ├── 依赖产出物: 40% (0.4 × 上下文预算)                                   │   │
│  │  ├── 记忆上下文: 20% (0.2 × 上下文预算)                                   │   │
│  │  ├── 知识库: 20% (0.2 × 上下文预算)                                       │   │
│  │  └── 经验库: 20% (0.2 × 上下文预算)                                       │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  对话历史 (Conversation History) - 约 20%                                 │   │
│  │  ├── 最近消息: 保留完整                                                   │   │
│  │  └── 历史消息: 压缩摘要                                                   │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐   │
│  │  响应预留 (Response Reserved) - 约 10%                                    │   │
│  │  └── LLM 响应输出: 预留空间                                               │   │
│  └─────────────────────────────────────────────────────────────────────────┘   │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

**Token 预算配置**：

```java
/**
 * Token 预算配置
 */
public class TokenBudgetConfig {
    
    // 最大 token 数 (安全范围: 100-100000)
    private int maxTokens = 4096;
    
    // 依赖产出物分配比例
    private double dependencyOutputRatio = 0.4;
    
    // 记忆分配比例
    private double memoryRatio = 0.2;
    
    // 知识分配比例
    private double knowledgeRatio = 0.2;
    
    // 经验分配比例
    private double experienceRatio = 0.2;
    
    /**
     * 安全地获取预算值
     * 使用整数运算避免浮点数精度问题
     */
    public int safeBudget(double ratio) {
        double safeRatio = Math.max(0.0, Math.min(1.0, ratio));
        int ratioMillis = (int) Math.round(safeRatio * 1000);
        return Math.max(1, maxTokens * ratioMillis / 1000);
    }
    
    /**
     * 验证配置有效性
     */
    public void validate() {
        if (maxTokens < 100 || maxTokens > 100000) {
            throw new IllegalArgumentException("maxTokens 超出有效范围 [100, 100000]");
        }
        
        double total = dependencyOutputRatio + memoryRatio + knowledgeRatio + experienceRatio;
        if (Math.abs(total - 1.0) > 0.001) {
            throw new IllegalArgumentException("比例总和必须等于 1.0");
        }
    }
}
```

##### 2.2.7.11 优化效果指标

**优化前后对比**：

| 指标 | 优化前 | 优化后 | 改进幅度 |
|------|--------|--------|----------|
| 系统提示 Token | 1500-2500 | 500-800 | -60% |
| 记忆上下文 Token | 800-1200 | 200-400 | -70% |
| 对话历史 Token | 1000-1500/轮 | 200-400/轮 | -80% |
| 平均请求 Token | 3000-4000 | 1000-1500 | -65% |
| 响应时间 | 2-4s | 1-2s | -50% |
| API 成本 | 基准 | 基准的 35% | -65% |
| 缓存命中率 | N/A | 40-60% | - |

**各任务类型 Token 使用**：

| 任务类型 | 平均系统提示 | 平均上下文 | 总计 |
|---------|-------------|-----------|------|
| Quick | 200-300 | 0 | 200-300 |
| Simple | 300-400 | 0 | 300-400 |
| Standard | 500-700 | 200-400 | 700-1100 |
| Complex | 800-1000 | 800-1200 | 1600-2200 |
| Technical | 800-1000 | 800-1200 | 1600-2200 |
| Creative | 600-800 | 200-400 | 800-1200 |
| Conversation | 600-800 | 400-600 | 1000-1400 |
| Orchestrator | 1000-1200 | 1000-1500 | 2000-2700 |

#### 2.2.8 任务调度 (Cron)

**功能描述**：定时任务和延迟任务调度系统，支持消息投递和指数退避重试。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| Cron 表达式 | P0 | 支持 Cron 表达式调度 | 支持标准 Cron 语法 |
| 一次性任务 | P0 | 支持延迟执行的一次性任务 | 支持相对时间和绝对时间，成功后自动删除 |
| 任务管理 | P0 | 任务的增删改查 | 支持暂停、恢复、删除、编辑 |
| 消息投递 | P0 | 任务结果自动投递到渠道 | 支持 --announce 参数指定渠道和目标 |
| 执行历史 | P1 | 任务执行历史记录 | 支持查询和统计 |
| 错误重试 | P0 | 任务执行失败重试 | 支持指数退避策略 (30s → 1m → 5m → 15m → 60m) |
| 渠道指定 | P1 | 指定投递渠道 | 支持 Telegram、Slack、Discord 等 |
| 任务保持 | P2 | 一次性任务保持选项 | --keep-after-run 参数 |

**核心接口设计**：

```java
/**
 * 任务调度管理接口
 * 管理定时任务和延迟任务
 */
public interface CronManager {
    
    /**
     * 添加定时任务
     * @param expression Cron 表达式
     * @param command 执行命令
     * @param config 任务配置
     * @return 任务 ID
     */
    Mono<String> addJob(String expression, String command, CronConfig config);
    
    /**
     * 添加一次性延迟任务
     * @param at 执行时间 (ISO 8601 或相对时间)
     * @param command 执行命令
     * @param config 任务配置
     * @return 任务 ID
     */
    Mono<String> addOnce(String at, String command, CronConfig config);
    
    /**
     * 编辑任务
     * @param jobId 任务 ID
     * @param updates 更新内容
     * @return 操作结果
     */
    Mono<Boolean> editJob(String jobId, CronUpdate updates);
    
    /**
     * 移除任务
     * @param jobId 任务 ID
     * @return 操作结果
     */
    Mono<Boolean> removeJob(String jobId);
    
    /**
     * 暂停任务
     * @param jobId 任务 ID
     * @return 操作结果
     */
    Mono<Boolean> pauseJob(String jobId);
    
    /**
     * 恢复任务
     * @param jobId 任务 ID
     * @return 操作结果
     */
    Mono<Boolean> resumeJob(String jobId);
    
    /**
     * 列出所有任务
     * @return 任务列表
     */
    Flux<JobInfo> listJobs();
}
```

#### 2.2.8 硬件集成 (Hardware)

**功能描述**：硬件设备发现、管理和控制。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 设备发现 | P1 | 自动发现连接的硬件设备 | 支持 USB、串口设备 |
| 设备内省 | P1 | 获取设备详细信息 | 支持设备元数据查询 |
| 外设管理 | P2 | 管理硬件外设配置 | 支持配置持久化 |
| 固件支持 | P2 | 支持特定硬件平台 | 支持 Arduino、ESP32、STM32 |

**核心接口设计**：

```java
/**
 * 硬件管理接口
 * 管理硬件设备的发现和控制
 */
public interface HardwareManager {
    
    /**
     * 发现连接的硬件设备
     * @return 设备信息列表
     */
    Flux<DeviceInfo> discoverDevices();
    
    /**
     * 获取设备详细信息
     * @param path 设备路径
     * @return 设备详细信息
     */
    Mono<DeviceDetails> introspectDevice(String path);
    
    /**
     * 添加硬件外设
     * @param board 开发板类型
     * @param path 设备路径
     * @return 外设实例
     */
    Mono<Peripheral> addPeripheral(String board, String path);
    
    /**
     * 移除硬件外设
     * @param peripheralId 外设 ID
     * @return 操作结果
     */
    Mono<Boolean> removePeripheral(String peripheralId);
    
    /**
     * 列出所有配置的外设
     * @return 外设列表
     */
    Flux<PeripheralInfo> listPeripherals();
}
```

#### 2.2.9 模型提供商 (Providers)

**功能描述**：AI 模型提供商集成和管理，支持多种 LLM 后端和嵌入服务，采用动态插件配置化方式实现。

##### 2.2.9.1 核心功能

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| OpenAI | P0 | OpenAI API 集成 (含 Codex OAuth) | 支持 GPT-4、GPT-4o、o1、o3 系列 |
| Anthropic | P0 | Anthropic Claude API 集成 | 支持 Claude 3.5/4、Opus 系列 |
| Google Gemini | P0 | Google Gemini API 集成 | 支持 Gemini Pro/Ultra |
| Ollama | P0 | 本地 Ollama 集成 | 支持本地模型运行 |
| OpenRouter | P1 | OpenRouter 统一网关 | 支持多模型路由 |
| LiteLLM | P1 | LiteLLM 统一网关 | 支持自托管网关 |
| vLLM | P1 | vLLM 本地推理 | 支持高性能本地推理 |
| Together AI | P2 | Together AI 集成 | 支持开源模型 |
| Amazon Bedrock | P2 | AWS Bedrock 集成 | 支持企业级部署 |
| 模型切换 | P0 | 动态切换模型提供商 | 支持运行时切换、provider/model 格式 |
| 模型别名 | P1 | 模型别名管理 | 支持自定义模型名称映射 |
| 回退机制 | P0 | 模型回退策略 | 支持主备模型自动切换 |
| 成本追踪 | P1 | Token 使用成本追踪 | 详见 2.2.10 成本控制模块 |
| 嵌入服务 | P0 | 文本嵌入服务 | 支持 OpenAI/Gemini/Voyage/本地嵌入 |
| 转录服务 | P2 | 语音转录服务 | 支持 Deepgram 等转录 API |
| OAuth 认证 | P1 | OAuth 认证流程 | 支持 OpenAI Codex、Qwen 等 OAuth |

##### 2.2.9.2 动态插件配置化

**架构设计**：

模型提供商采用动态插件配置化方式实现，支持运行时加载、热更新和自定义扩展。

```
┌─────────────────────────────────────────────────────────────────┐
│                    模型提供商插件架构                             │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │              Provider Plugin Manager                      │   │
│  │  - 插件发现和加载                                         │   │
│  │  - 配置合并 (merge/replace)                               │   │
│  │  - 认证管理                                               │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                  │
│          ┌───────────────────┼───────────────────┐             │
│          ▼                   ▼                   ▼             │
│  ┌─────────────┐     ┌─────────────┐     ┌─────────────┐      │
│  │ 内置提供商   │     │ 插件提供商   │     │ 自定义提供商 │      │
│  ├─────────────┤     ├─────────────┤     ├─────────────┤      │
│  │ • openai    │     │ • minimax   │     │ • 用户自定义 │      │
│  │ • anthropic │     │ • moonshot  │     │ • 第三方扩展 │      │
│  │ • google    │     │ • zai      │     │             │      │
│  │ • ollama    │     │ • kimi     │     │             │      │
│  └─────────────┘     └─────────────┘     └─────────────┘      │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

**提供商插件接口**：

```java
/**
 * 模型提供商插件接口
 * 所有模型提供商插件必须实现此接口
 */
public interface ProviderPlugin extends Plugin {
    
    /**
     * 获取提供商 ID
     * @return 提供商标识 (如 "openai", "anthropic")
     */
    String getProviderId();
    
    /**
     * 获取提供商名称
     * @return 显示名称
     */
    String getProviderName();
    
    /**
     * 获取 API 类型
     * @return API 类型 (openai-completions, anthropic-messages, etc.)
     */
    String getApiType();
    
    /**
     * 获取基础 URL
     * @return API 基础 URL
     */
    String getBaseUrl();
    
    /**
     * 获取支持的模型列表
     * @return 模型信息列表
     */
    List<ModelInfo> getModels();
    
    /**
     * 获取认证方法列表
     * @return 认证方法列表
     */
    List<AuthMethod> getAuthMethods();
    
    /**
     * 创建聊天客户端
     * @param config 配置
     * @return 聊天客户端
     */
    Mono<ChatClient> createChatClient(ProviderConfig config);
    
    /**
     * 创建嵌入模型
     * @param config 配置
     * @return 嵌入模型
     */
    Mono<EmbeddingModel> createEmbeddingModel(ProviderConfig config);
    
    /**
     * 验证认证
     * @param authConfig 认证配置
     * @return 验证结果
     */
    Mono<Boolean> validateAuth(AuthConfig authConfig);
}

/**
 * 认证方法
 */
public class AuthMethod {
    private String id;           // 方法 ID (oauth, api-key, device-code)
    private String label;        // 显示标签
    private AuthKind kind;       // 认证类型
    private List<String> envVars; // 环境变量列表
}

/**
 * 认证类型
 */
public enum AuthKind {
    OAUTH,           // OAuth 流程
    API_KEY,         // API 密钥
    DEVICE_CODE,     // 设备码流程
    SETUP_TOKEN,     // 设置令牌
    CLI              // CLI 命令
}
```

**配置示例**：

```json5
{
  models: {
    mode: "merge",  // merge: 合并内置和自定义, replace: 替换内置
    
    providers: {
      // 自定义 OpenAI 兼容提供商
      "custom-proxy": {
        baseUrl: "http://localhost:4000/v1",
        apiKey: "${CUSTOM_API_KEY}",
        api: "openai-completions",
        models: [
          {
            id: "llama-3.1-8b",
            name: "Llama 3.1 8B",
            reasoning: false,
            input: ["text"],
            cost: { input: 0, output: 0, cacheRead: 0, cacheWrite: 0 },
            contextWindow: 128000,
            maxTokens: 32000,
          }
        ]
      },
      
      // MiniMax 提供商
      minimax: {
        baseUrl: "https://api.minimaxi.com/v1",
        apiKey: "${MINIMAX_API_KEY}",
        api: "openai-completions",
        models: [
          {
            id: "MiniMax-M2.1",
            name: "MiniMax M2.1",
            contextWindow: 256000,
            maxTokens: 8192
          }
        ]
      }
    }
  }
}
```

**提供商插件注册流程**：

```
┌─────────────────────────────────────────────────────────────────┐
│                    提供商插件注册流程                             │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  1. 插件发现                                                    │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 扫描 plugins/ 目录                                     │ │
│     │ • 加载插件 JAR 文件                                      │ │
│     │ • 解析 plugin.yaml 配置                                  │ │
│     └─────────────────────────────────────────────────────────┘ │
│                              │                                  │
│                              ▼                                  │
│  2. 配置合并                                                    │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 加载内置提供商配置                                     │ │
│     │ • 合并/替换用户自定义配置                                │ │
│     │ • 解析环境变量引用                                       │ │
│     └─────────────────────────────────────────────────────────┘ │
│                              │                                  │
│                              ▼                                  │
│  3. 认证初始化                                                  │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 检查认证配置文件                                       │ │
│     │ • 加载环境变量                                           │ │
│     │ • 验证认证有效性                                         │ │
│     └─────────────────────────────────────────────────────────┘ │
│                              │                                  │
│                              ▼                                  │
│  4. 客户端创建                                                  │
│     ┌─────────────────────────────────────────────────────────┐ │
│     │ • 创建 ChatClient 实例                                   │ │
│     │ • 创建 EmbeddingModel 实例                               │ │
│     │ • 注册到 ProviderManager                                 │ │
│     └─────────────────────────────────────────────────────────┘ │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

##### 2.2.9.3 模型引用格式

使用 `provider/model` 格式指定模型，例如：
- `anthropic/claude-opus-4-6`
- `openai/gpt-4o`
- `ollama/llama3.2`
- `minimax/MiniMax-M2.1`

##### 2.2.9.4 核心接口设计

```java
/**
 * 模型提供商管理接口
 * 管理 AI 模型提供商
 */
public interface ProviderManager {
    
    /**
     * 获取可用的模型列表
     * @param provider 提供商名称 (可选)
     * @return 模型列表
     */
    Flux<ModelInfo> listModels(String provider);
    
    /**
     * 获取聊天客户端
     * @param modelRef 模型引用 (provider/model)
     * @return 聊天客户端
     */
    Mono<ChatClient> getChatClient(String modelRef);
    
    /**
     * 获取嵌入模型
     * @param provider 提供商名称
     * @return 嵌入模型
     */
    Mono<EmbeddingModel> getEmbeddingModel(String provider);
    
    /**
     * 添加模型别名
     * @param alias 别名
     * @param modelRef 目标模型引用
     * @return 操作结果
     */
    Mono<Boolean> addAlias(String alias, String modelRef);
    
    /**
     * 设置回退模型
     * @param primary 主模型
     * @param fallbacks 回退模型列表
     * @return 操作结果
     */
    Mono<Boolean> setFallbacks(String primary, List<String> fallbacks);
    
    /**
     * 切换默认提供商
     * @param provider 提供商名称
     * @return 操作结果
     */
    Mono<Boolean> switchProvider(String provider);
    
    /**
     * 设置 API 认证
     * @param provider 提供商名称
     * @param authConfig 认证配置
     * @return 操作结果
     */
    Mono<Boolean> setAuth(String provider, AuthConfig authConfig);
    
    /**
     * 注册提供商插件
     * @param plugin 提供商插件
     * @return 注册结果
     */
    Mono<Boolean> registerPlugin(ProviderPlugin plugin);
    
    /**
     * 运行提供商认证流程
     * @param providerId 提供商 ID
     * @param methodId 认证方法 ID
     * @return 认证结果
     */
    Mono<AuthResult> runAuthFlow(String providerId, String methodId);
}
```

#### 2.2.10 成本控制 (Cost Control)

**功能描述**：AI 模型调用成本追踪、预算管理和优化控制，实现成本透明化和可控化。

##### 2.2.10.1 核心功能

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| Token 统计 | P0 | 实时统计输入/输出 Token | 支持按模型、代理、会话维度统计 |
| 成本计算 | P0 | 基于模型定价计算成本 | 支持多模型定价配置，实时汇率 |
| 预算管理 | P0 | 设置和使用预算限制 | 支持日/周/月预算，超限告警 |
| 成本预警 | P0 | 成本阈值预警 | 支持多级预警 (50%/80%/100%) |
| 模型推荐 | P1 | 基于成本/性能推荐模型 | 支持自动降级到低成本模型 |
| 缓存优化 | P1 | Prompt 缓存减少成本 | 支持 Prompt Caching 统计 |
| 报表统计 | P1 | 成本报表和趋势分析 | 支持多维度报表导出 |
| 配额管理 | P1 | 用户/代理配额管理 | 支持配额分配和限制 |

##### 2.2.10.2 成本控制架构

```
┌─────────────────────────────────────────────────────────────────┐
│                    成本控制架构                                   │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    成本追踪层                            │   │
│  │  • Token 统计 (输入/输出/缓存)                           │   │
│  │  • 成本计算 (基于模型定价)                               │   │
│  │  • 使用量聚合 (按代理/会话/用户)                         │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                  │
│                              ▼                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    预算管理层                            │   │
│  │  • 预算设置 (日/周/月)                                   │   │
│  │  • 配额分配 (用户/代理)                                  │   │
│  │  • 预警规则 (阈值/通知)                                  │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                  │
│                              ▼                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    优化控制层                            │   │
│  │  • 模型选择优化 (成本/性能平衡)                          │   │
│  │  • 自动降级 (超预算降级)                                 │   │
│  │  • 缓存策略 (Prompt Caching)                            │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                  │
│                              ▼                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    报表分析层                            │   │
│  │  • 成本报表 (多维度统计)                                 │   │
│  │  • 趋势分析 (预测/异常检测)                              │   │
│  │  • 导出功能 (CSV/JSON)                                   │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

##### 2.2.10.3 计费模式与定价配置

**主流计费模式对比**：

| 计费模式 | 描述 | 代表厂商 | 适用场景 |
|---------|------|---------|---------|
| **按 Token 计费** | 按输入/输出 Token 数量计费 | OpenAI、Anthropic | API 调用，精确成本控制 |
| **按次计费** | 每次请求固定费用，不限 Token | 部分 SaaS 服务 | 简单任务，成本可预测 |
| **订阅制** | 月费订阅，有使用限制 | ChatGPT Plus/Pro、Claude Max | 个人用户，高频使用 |
| **混合计费** | 基础订阅 + 超额按量 | 企业级服务 | 企业用户，弹性需求 |
| **本地免费** | 本地部署，仅硬件成本 | Ollama、vLLM | 隐私敏感，成本敏感 |

**2025 年最新模型定价 (美元/百万 Token)**：

| 模型 | 输入 | 输出 | 缓存读取 | 缓存写入 | 上下文窗口 |
|------|------|------|---------|---------|-----------|
| **OpenAI GPT-4o** | $2.50 | $10.00 | $1.25 | $3.75 | 128K |
| **OpenAI GPT-4o-mini** | $0.15 | $0.60 | $0.075 | $0.225 | 128K |
| **OpenAI o1** | $15.00 | $60.00 | - | - | 200K |
| **OpenAI o1-mini** | $1.10 | $4.40 | - | - | 128K |
| **Anthropic Claude Opus 4.5** | $5.00 | $25.00 | $0.50 | $6.25 | 200K |
| **Anthropic Claude Sonnet 4** | $3.00 | $15.00 | $0.30 | $3.75 | 1M |
| **Anthropic Claude Haiku 3.5** | $0.80 | $4.00 | $0.08 | $1.00 | 200K |
| **Google Gemini Pro** | $1.25 | $5.00 | - | - | 1M |
| **本地模型 (Ollama)** | $0 | $0 | - | - | 模型决定 |

**订阅制套餐对比**：

| 服务 | 月费 | 使用限制 | 适用场景 |
|------|------|---------|---------|
| ChatGPT Plus | $20 | 约 45 条消息/5小时 | 个人轻度使用 |
| ChatGPT Pro | $200 | 无限制访问 | 重度用户 |
| Claude Pro | $18 | 约 45 条消息/5小时 | 个人轻度使用 |
| Claude Max ($100) | $100 | Pro 的 5 倍 | 专业用户 |
| Claude Max ($200) | $200 | Pro 的 20 倍 | 重度用户 |

**配置示例**：

```json5
{
  cost: {
    // 计费模式配置
    billingMode: "token",  // token | per_request | subscription | hybrid
    
    // 模型定价配置 (美元/百万 Token)
    pricing: {
      "openai/gpt-4o": {
        input: 2.50,
        output: 10.00,
        cacheRead: 1.25,
        cacheWrite: 3.75,
        contextWindow: 128000,
        maxTokens: 16384
      },
      "openai/gpt-4o-mini": {
        input: 0.15,
        output: 0.60,
        cacheRead: 0.075,
        cacheWrite: 0.225,
        contextWindow: 128000,
        maxTokens: 16384
      },
      "openai/o1": {
        input: 15.00,
        output: 60.00,
        cacheRead: null,       // 不支持缓存
        cacheWrite: null,
        contextWindow: 200000,
        maxTokens: 100000
      },
      "anthropic/claude-opus-4-5": {
        input: 5.00,           // 2025 最新定价
        output: 25.00,
        cacheRead: 0.50,
        cacheWrite: 6.25,
        contextWindow: 200000,
        maxTokens: 16384
      },
      "anthropic/claude-sonnet-4": {
        input: 3.00,
        output: 15.00,
        cacheRead: 0.30,
        cacheWrite: 3.75,
        contextWindow: 1000000,  // 支持 1M 上下文
        maxTokens: 16384
      },
      "anthropic/claude-haiku-3.5": {
        input: 0.80,
        output: 4.00,
        cacheRead: 0.08,
        cacheWrite: 1.00,
        contextWindow: 200000,
        maxTokens: 8192
      },
      "google/gemini-pro": {
        input: 1.25,
        output: 5.00,
        cacheRead: null,
        cacheWrite: null,
        contextWindow: 1000000,
        maxTokens: 8192
      },
      "ollama/llama3.2": {
        input: 0,              // 本地模型免费
        output: 0,
        cacheRead: null,
        cacheWrite: null,
        contextWindow: 128000,
        maxTokens: 4096
      }
    },
    
    // 按次计费配置 (适用于特定服务)
    perRequest: {
      enabled: false,
      defaultCost: 0.01,       // 默认每次 $0.01
      overrides: {
        "some-service/simple": 0.005,
        "some-service/complex": 0.02
      }
    },
    
    // 订阅制账户配置
    subscriptions: {
      // 可配置多个订阅账户
      "claude-max-100": {
        provider: "anthropic",
        type: "subscription",
        plan: "max-100",
        monthlyFee: 100,
        messageLimit: 225,     // Pro 的 5 倍
        resetPeriod: "5h"
      }
    },
    
    // 预算配置
    budgets: {
      daily: 10.00,
      weekly: 50.00,
      monthly: 200.00,
      
      alerts: [
        { threshold: 0.5, level: "info" },
        { threshold: 0.8, level: "warning" },
        { threshold: 1.0, level: "critical" }
      ]
    },
    
    // 自动降级配置
    downgrade: {
      enabled: true,
      rules: [
        {
          when: "budget > 80%",
          from: ["gpt-4o", "claude-opus", "o1"],
          to: "gpt-4o-mini"
        },
        {
          when: "budget > 95%",
          from: ["gpt-4o-mini", "claude-sonnet"],
          to: "ollama/llama3.2"
        }
      ]
    },
    
    // 汇率配置 (支持多币种)
    currency: {
      base: "USD",
      rates: {
        CNY: 7.25,
        EUR: 0.92,
        JPY: 150.5
      }
    }
  }
}
```

##### 2.2.10.4 核心接口设计

```java
/**
 * 成本控制管理器
 * 管理 AI 模型调用成本追踪和，构建控制
 */
public interface CostControlManager {
    
    /**
     * 记录 Token 使用
     * @param usage Token 使用记录
     * @return 记录结果
     */
    Mono<CostRecord> recordUsage(TokenUsage usage);
    
    /**
     * 获取当前成本统计
     * @param scope 统计范围 (daily/weekly/monthly)
     * @return 成本统计
     */
    Mono<CostSummary> getCostSummary(CostScope scope);
    
    /**
     * 检查预算状态
     * @return 预算状态
     */
    Mono<BudgetStatus> checkBudgetStatus();
    
    /**
     * 设置预算
     * @param config 预算配置
     * @return 设置结果
     */
    Mono<Boolean> setBudget(BudgetConfig config);
    
    /**
     * 获取推荐模型
     * 基于成本和性能平衡推荐最优模型
     * @param taskType 任务类型
     * @param constraints 约束条件
     * @return 推荐模型列表
     */
    Flux<ModelRecommendation> getRecommendedModels(String taskType, CostConstraints constraints);
    
    /**
     * 检查是否允许调用
     * @param modelRef 模型引用
     * @param estimatedTokens 预估 Token 数
     * @return 是否允许
     */
    Mono<Boolean> checkAllowance(String modelRef, int estimatedTokens);
    
    /**
     * 导出成本报表
     * @param config 报表配置
     * @return 报表数据
     */
    Mono<CostReport> exportReport(ReportConfig config);
}

/**
 * Token 使用记录
 */
public class TokenUsage {
    private String sessionId;          // 会话 ID
    private String agentId;            // 代理 ID
    private String modelRef;           // 模型引用
    private int inputTokens;           // 输入 Token
    private int outputTokens;          // 输出 Token
    private int cacheReadTokens;       // 缓存读取 Token
    private int cacheWriteTokens;      // 缓存写入 Token
    private Instant timestamp;         // 时间戳
    private Map<String, String> metadata; // 元数据
}

/**
 * 成本统计
 */
public class CostSummary {
    private BigDecimal totalCost;      // 总成本
    private BigDecimal inputCost;      // 输入成本
    private BigDecimal outputCost;     // 输出成本
    private BigDecimal cacheCost;      // 缓存成本
    private BigDecimal savedByCache;   // 缓存节省
    
    private long totalTokens;          // 总 Token
    private long inputTokens;          // 输入 Token
    private long outputTokens;         // 输出 Token
    
    private Map<String, BigDecimal> byModel;    // 按模型统计
    private Map<String, BigDecimal> byAgent;    // 按代理统计
    
    private Instant periodStart;       // 统计周期开始
    private Instant periodEnd;         // 统计周期结束
}

/**
 * 预算状态
 */
public class BudgetStatus {
    private BigDecimal budget;         // 预算额度
    private BigDecimal used;           // 已使用
    private BigDecimal remaining;      // 剩余
    private double percentage;         // 使用百分比
    private AlertLevel alertLevel;     // 预警级别
    private boolean allowRequest;      // 是否允许请求
    private String downgradeModel;     // 降级模型 (如适用)
}

/**
 * 预警级别
 */
public enum AlertLevel {
    NONE,       // 正常
    INFO,       // 提示 (50%)
    WARNING,    // 警告 (80%)
    CRITICAL    // 严重 (100%)
}

/**
 * 模型推荐
 */
public class ModelRecommendation {
    private String modelRef;           // 模型引用
    private BigDecimal estimatedCost;  // 预估成本
    private double performanceScore;   // 性能评分
    private double costEfficiency;     // 成本效益比
    private String reason;             // 推荐原因
}
```

##### 2.2.10.5 成本优化策略

| 策略 | 描述 | 实现方式 |
|------|------|---------|
| **Prompt Caching** | 缓存重复的系统提示和上下文 | 启用 Anthropic/OpenAI 的缓存功能 |
| **模型降级** | 超预算时自动切换低成本模型 | 配置降级规则，自动切换 |
| **Token 优化** | 压缩上下文，减少 Token 使用 | 上下文压缩、摘要化 |
| **批量处理** | 合并多个请求减少调用次数 | 批量 API 调用 |
| **本地模型** | 简单任务使用本地模型 | Ollama 集成，零成本 |

##### 2.2.10.6 成本监控仪表盘

```
┌─────────────────────────────────────────────────────────────────┐
│                    成本监控仪表盘                                 │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │  今日成本: $3.45 / $10.00  [████████░░░░░░░░░░] 34.5%   │   │
│  │  本周成本: $23.67 / $50.00  [██████████░░░░░░░░] 47.3%  │   │
│  │  本月成本: $89.12 / $200.00 [████████░░░░░░░░░░] 44.6%  │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                 │
│  ┌─────────────────────┬─────────────────────┐                 │
│  │    模型使用分布      │    代理使用分布      │                 │
│  ├─────────────────────┼─────────────────────┤                 │
│  │ gpt-4o: $2.10 (61%) │ agent-1: $1.80      │                 │
│  │ claude: $0.85 (25%) │ agent-2: $1.20      │                 │
│  │ ollama: $0.00 (0%)  │ agent-3: $0.45      │                 │
│  │ gpt-mini: $0.50(14%)│                     │                 │
│  └─────────────────────┴─────────────────────┘                 │
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │  缓存节省: $1.23 (本周)                                  │   │
│  │  降级节省: $0.85 (自动降级到 gpt-4o-mini)                │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

#### 2.2.11 可观测性 (Observability)

**功能描述**：系统监控、日志和追踪。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 结构化日志 | P0 | 结构化日志记录 | 支持 JSON 格式输出 |
| 轨迹追踪 | P0 | 分布式追踪 | 支持跨度关联 |
| 指标收集 | P0 | 系统指标收集 | 支持 Prometheus 格式 |
| 健康检查 | P0 | 应用健康检查 | 支持详细健康状态 |
| 告警通知 | P1 | 异常告警通知 | 支持多渠道告警 |

**核心接口设计**：

```java
/**
 * 可观测性管理接口
 * 提供监控、日志和追踪功能
 */
public interface ObservabilityManager {
    
    /**
     * 记录执行轨迹
     * @param span 轨迹跨度
     * @return 记录结果
     */
    Mono<Boolean> recordTrace(TraceSpan span);
    
    /**
     * 记录日志
     * @param level 日志级别
     * @param message 日志消息
     * @param params 参数
     */
    void log(LogLevel level, String message, Object... params);
    
    /**
     * 发送告警
     * @param severity 告警严重程度
     * @param message 告警消息
     * @param details 详细信息
     * @return 发送结果
     */
    Mono<Boolean> alert(AlertSeverity severity, String message, Map<String, Object> details);
    
    /**
     * 获取系统指标
     * @return 系统指标
     */
    Mono<SystemMetrics> getMetrics();
}
```

#### 2.2.11 安全管理 (Security)

**功能描述**：系统安全和权限管理。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 输入验证 | P0 | 用户输入验证和清理 | 防止注入攻击 |
| 权限控制 | P0 | 基于角色的访问控制 | 支持细粒度权限 |
| 敏感信息保护 | P0 | API 密钥等敏感信息保护 | 支持加密存储 |
| 审计日志 | P1 | 安全相关操作审计 | 支持审计日志查询 |
| 沙箱执行 | P1 | 工具执行的沙箱隔离 | 资源限制和隔离 |

#### 2.2.12 配置管理 (Config)

**功能描述**：层次化配置管理系统，支持系统层、应用层、用户层和任务层四级配置，实现配置的分离管理和优先级覆盖。

**配置层次架构**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         配置层次架构                                      │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  任务层 (Task Layer) - 动态配置                                    │   │
│  │  • 优先级: 最高 (4)                                                │   │
│  │  • 存储方式: 内存 + 任务上下文                                      │   │
│  │  • 生命周期: 任务执行期间                                           │   │
│  │  • 示例: 任务参数、执行选项、临时覆盖                                │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │ 覆盖                                      │
│                              ▼                                           │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  用户层 (User Layer) - 数据库配置                                  │   │
│  │  • 优先级: 高 (3)                                                  │   │
│  │  • 存储方式: SQLite 数据库                                         │   │
│  │  • 生命周期: 用户会话期间                                           │   │
│  │  • 示例: 用户偏好、个性化设置、API 密钥                             │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │ 覆盖                                      │
│                              ▼                                           │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  应用层 (Application Layer) - 数据库配置                           │   │
│  │  • 优先级: 中 (2)                                                  │   │
│  │  • 存储方式: SQLite 数据库                                         │   │
│  │  • 生命周期: 应用运行期间                                           │   │
│  │  • 示例: 工作流配置、渠道配置、代理配置                              │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │ 覆盖                                      │
│                              ▼                                           │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  系统层 (System Layer) - YAML 配置文件                             │   │
│  │  • 优先级: 低 (1) - 基础默认值                                      │   │
│  │  • 存储方式: YAML 文件                                              │   │
│  │  • 生命周期: 系统部署期间                                           │   │
│  │  • 示例: 系统默认值、模型配置、安全策略                              │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**配置层次详细说明**：

| 层级 | 优先级 | 存储方式 | 生命周期 | 适用场景 |
|------|--------|---------|---------|---------|
| **系统层** | 1 (最低) | YAML 文件 | 系统部署期间 | 系统默认值、模型配置、安全策略 |
| **应用层** | 2 | SQLite 数据库 | 应用运行期间 | 工作流配置、渠道配置、代理配置 |
| **用户层** | 3 | SQLite 数据库 | 用户会话期间 | 用户偏好、个性化设置、API 密钥 |
| **任务层** | 4 (最高) | 内存 + 上下文 | 任务执行期间 | 任务参数、执行选项、临时覆盖 |

##### 2.2.12.1 系统层配置 (System Layer)

**功能描述**：系统层配置使用 YAML 文件预置，提供系统级默认值和基础配置。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| YAML 配置文件 | P0 | YAML 格式配置文件支持 | 支持多环境配置文件 |
| 环境变量覆盖 | P0 | 环境变量覆盖配置 | 支持配置优先级 |
| 配置验证 | P0 | 配置有效性验证 | 启动时验证配置 |
| 默认值定义 | P0 | 系统默认值定义 | 所有配置项有默认值 |

**系统层配置文件结构**：

```yaml
# ~/.WoAgent/config/system.yaml
# 系统层配置 - 预置默认值

# 系统基础配置
system:
  name: "WoAgent"
  version: "1.0.0"
  environment: "development"  # development, staging, production
  debug: false
  log_level: "info"           # debug, info, warn, error

# 模型提供商配置
models:
  default_provider: "openai"
  providers:
    openai:
      api_key: "${OPENAI_API_KEY}"  # 从环境变量读取
      base_url: "https://api.openai.com/v1"
      default_model: "gpt-4"
      max_tokens: 4096
      temperature: 0.7
    anthropic:
      api_key: "${ANTHROPIC_API_KEY}"
      base_url: "https://api.anthropic.com"
      default_model: "claude-3-opus-20240229"
      max_tokens: 4096
    local:
      enabled: true
      base_url: "http://localhost:11434"
      default_model: "llama2"

# 安全配置
security:
  api_key_encryption: true
  session_timeout: 3600        # 秒
  max_concurrent_sessions: 10
  allowed_origins:
    - "http://localhost:*"
    - "https://*.WoAgent.dev"

# 存储配置
storage:
  database:
    type: "sqlite"
    path: "~/.WoAgent/data/WoAgent.db"
    max_connections: 10
  vector_store:
    type: "sqlite-vec"         # sqlite-vec, qdrant, milvus
    path: "~/.WoAgent/data/vectors.db"
  cache:
    type: "memory"             # memory, redis
    ttl: 3600

# 工具配置
tools:
  browser:
    enabled: true
    headless: true
    timeout: 30000
  exec:
    enabled: true
    timeout: 60000
    sandbox: true
  file:
    enabled: true
    max_file_size: 10485760    # 10MB

# 工作流配置
workflow:
  default_template: "scrum-standard"
  max_parallel_tasks: 5
  phase_timeout: 86400         # 24小时
  consensus_timeout: 3600      # 1小时

# 日志配置
logging:
  level: "info"
  format: "json"               # json, text
  output:
    - type: "file"
      path: "~/.WoAgent/logs/WoAgent.log"
      max_size: 10485760       # 10MB
      max_files: 5
    - type: "console"
      colorize: true
```

**多环境配置支持**：

```yaml
# ~/.WoAgent/config/system-development.yaml
system:
  environment: "development"
  debug: true
  log_level: "debug"

# ~/.WoAgent/config/system-production.yaml
system:
  environment: "production"
  debug: false
  log_level: "warn"
security:
  session_timeout: 7200
```

##### 2.2.12.2 应用层配置 (Application Layer)

**功能描述**：应用层配置存储在数据库中，管理应用级别的配置，如工作流、渠道、代理等。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 数据库存储 | P0 | 配置存储在 SQLite 数据库 | 支持 CRUD 操作 |
| 配置版本管理 | P0 | 配置变更历史记录 | 支持配置回滚 |
| 配置导入导出 | P1 | 配置导入导出功能 | 支持 JSON/YAML 格式 |
| 配置审计 | P1 | 配置变更审计日志 | 记录变更人和时间 |

**应用层配置数据表**：

```sql
-- 应用配置表
CREATE TABLE IF NOT EXISTS app_config (
    id              TEXT PRIMARY KEY,
    category        TEXT NOT NULL,          -- 配置分类: workflow, channel, agent, tool
    key             TEXT NOT NULL,          -- 配置键
    value           TEXT NOT NULL,          -- 配置值 (JSON)
    value_type      TEXT NOT NULL DEFAULT 'string', -- 值类型: string, number, boolean, json
    description     TEXT,                   -- 配置描述
    is_encrypted    INTEGER DEFAULT 0,      -- 是否加密存储
    created_at      INTEGER NOT NULL,
    updated_at      INTEGER NOT NULL,
    created_by      TEXT,                   -- 创建者
    updated_by      TEXT,                   -- 更新者
    UNIQUE(category, key)
);

-- 配置版本历史表
CREATE TABLE IF NOT EXISTS config_history (
    id              TEXT PRIMARY KEY,
    config_id       TEXT NOT NULL,          -- 关联 app_config.id
    old_value       TEXT,                   -- 旧值
    new_value       TEXT NOT NULL,          -- 新值
    changed_at      INTEGER NOT NULL,
    changed_by      TEXT,                   -- 变更者
    change_reason   TEXT,                   -- 变更原因
    FOREIGN KEY (config_id) REFERENCES app_config(id)
);

CREATE INDEX IF NOT EXISTS idx_app_config_category ON app_config(category);
CREATE INDEX IF NOT EXISTS idx_config_history_config ON config_history(config_id);
```

**应用层配置示例**：

```json5
// 工作流配置
{
  category: "workflow",
  key: "scrum-standard",
  value: {
    name: "标准 Scrum 工作流",
    phases: ["需求分析", "架构设计", "开发执行", "测试验证", "评审回顾"],
    max_parallel_tasks: 5,
    consensus_required: true
  }
}

// 渠道配置
{
  category: "channel",
  key: "slack-webhook",
  value: {
    type: "slack",
    webhook_url: "https://hooks.slack.com/services/xxx",
    channel: "#WoAgent-notifications",
    enabled: true
  }
}

// 代理配置
{
  category: "agent",
  key: "architect",
  value: {
    name: "架构师",
    model: "gpt-4",
    system_prompt: "你是一个专业的软件架构师...",
    tools: ["browser", "read", "write"],
    max_tokens: 4096
  }
}
```

##### 2.2.12.3 用户层配置 (User Layer)

**功能描述**：用户层配置存储在数据库中，管理用户个性化设置和偏好。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 用户偏好管理 | P0 | 用户个性化配置 | 支持多用户隔离 |
| API 密钥管理 | P0 | 用户 API 密钥安全存储 | 支持加密存储 |
| 用户配置继承 | P1 | 继承应用层默认配置 | 支持部分覆盖 |
| 配置同步 | P2 | 多设备配置同步 | 支持配置导入导出 |

**用户层配置数据表**：

```sql
-- 用户配置表
CREATE TABLE IF NOT EXISTS user_config (
    id              TEXT PRIMARY KEY,
    user_id         TEXT NOT NULL,          -- 用户 ID
    category        TEXT NOT NULL,          -- 配置分类
    key             TEXT NOT NULL,          -- 配置键
    value           TEXT NOT NULL,          -- 配置值 (JSON)
    value_type      TEXT NOT NULL DEFAULT 'string',
    description     TEXT,
    is_encrypted    INTEGER DEFAULT 0,
    created_at      INTEGER NOT NULL,
    updated_at      INTEGER NOT NULL,
    UNIQUE(user_id, category, key)
);

-- 用户 API 密钥表
CREATE TABLE IF NOT EXISTS user_api_keys (
    id              TEXT PRIMARY KEY,
    user_id         TEXT NOT NULL,
    provider        TEXT NOT NULL,          -- openai, anthropic, etc.
    api_key         TEXT NOT NULL,          -- 加密存储
    api_key_hash    TEXT NOT NULL,          -- 密钥哈希（用于验证）
    is_default      INTEGER DEFAULT 0,      -- 是否默认密钥
    created_at      INTEGER NOT NULL,
    updated_at      INTEGER NOT NULL,
    expires_at      INTEGER,                -- 过期时间
    UNIQUE(user_id, provider)
);

CREATE INDEX IF NOT EXISTS idx_user_config_user ON user_config(user_id);
CREATE INDEX IF NOT EXISTS idx_user_api_keys_user ON user_api_keys(user_id);
```

**用户层配置示例**：

```json5
// 用户偏好
{
  user_id: "user-001",
  category: "preferences",
  key: "ui_theme",
  value: "dark",
  value_type: "string"
}

// 用户模型偏好
{
  user_id: "user-001",
  category: "model",
  key: "default_provider",
  value: "anthropic",
  value_type: "string"
}

// 用户通知设置
{
  user_id: "user-001",
  category: "notifications",
  key: "email_enabled",
  value: true,
  value_type: "boolean"
}
```

##### 2.2.12.4 任务层配置 (Task Layer)

**功能描述**：任务层配置为动态配置，在任务执行期间临时生效，生命周期随任务结束而终止。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 任务参数配置 | P0 | 任务执行参数 | 支持命令行/API 传入 |
| 临时配置覆盖 | P0 | 临时覆盖上层配置 | 任务结束后自动清除 |
| 配置继承链 | P0 | 继承上层配置 | 支持增量覆盖 |
| 配置快照 | P1 | 任务配置快照 | 支持任务重现 |

**任务层配置结构**：

```java
/**
 * 任务配置
 * 任务执行期间的动态配置
 */
public class TaskConfig {
    private String taskId;                  // 任务 ID
    private String parentConfigId;          // 父配置 ID（用于继承）
    private Map<String, Object> overrides;  // 配置覆盖
    private Map<String, Object> parameters; // 任务参数
    private Instant createdAt;              // 创建时间
    private Instant expiresAt;              // 过期时间
    private ConfigSource source;            // 配置来源
}

/**
 * 配置来源
 */
public enum ConfigSource {
    CLI_ARGS,       // 命令行参数
    API_REQUEST,    // API 请求
    WORKFLOW,       // 工作流定义
    AGENT_DECISION, // 代理决策
    USER_INPUT      // 用户输入
}
```

**任务层配置示例**：

```json5
{
  taskId: "task-001",
  parentConfigId: "workflow-scrum-standard",
  overrides: {
    "workflow.max_parallel_tasks": 3,      // 临时降低并行度
    "model.temperature": 0.5,               // 临时调整温度
    "tools.browser.timeout": 60000          // 临时延长超时
  },
  parameters: {
    "input_file": "/path/to/input.txt",
    "output_format": "json",
    "verbose": true
  },
  source: "CLI_ARGS"
}
```

##### 2.2.12.5 配置合并与优先级

**配置合并流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         配置合并流程                                      │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  1. 加载系统层配置 (YAML 文件)                                           │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  system.yaml → 基础配置对象                                     │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼ 合并                                     │
│  2. 加载应用层配置 (数据库)                                              │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  app_config 表 → 应用配置覆盖基础配置                            │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼ 合并                                     │
│  3. 加载用户层配置 (数据库)                                              │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  user_config 表 → 用户配置覆盖应用配置                           │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼ 合并                                     │
│  4. 加载任务层配置 (动态)                                                │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  TaskConfig → 任务配置覆盖用户配置                               │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  5. 最终配置对象                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  合并后的完整配置对象                                            │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**配置优先级规则**：

| 规则 | 说明 | 示例 |
|------|------|------|
| **层级覆盖** | 高优先级层覆盖低优先级层 | 任务层 > 用户层 > 应用层 > 系统层 |
| **具体覆盖通用** | 具体配置覆盖通用配置 | `models.openai.max_tokens` > `models.default_max_tokens` |
| **环境变量最高** | 环境变量覆盖所有配置 | `WoAgent_MODEL_API_KEY` 覆盖配置文件 |
| **加密优先** | 敏感配置优先使用加密值 | API 密钥使用加密存储的值 |

##### 2.2.12.6 核心接口设计

```java
/**
 * 配置管理器接口
 * 管理层次化配置
 */
public interface ConfigManager {
    
    /**
     * 获取配置值
     * @param key 配置键 (支持点分隔路径，如 "models.openai.api_key")
     * @param <T> 值类型
     * @return 配置值
     */
    <T> Mono<T> get(String key);
    
    /**
     * 获取配置值（带默认值）
     * @param key 配置键
     * @param defaultValue 默认值
     * @param <T> 值类型
     * @return 配置值
     */
    <T> Mono<T> get(String key, T defaultValue);
    
    /**
     * 设置配置值（应用层或用户层）
     * @param key 配置键
     * @param value 配置值
     * @param layer 配置层级
     * @return 操作结果
     */
    Mono<Boolean> set(String key, Object value, ConfigLayer layer);
    
    /**
     * 删除配置值
     * @param key 配置键
     * @param layer 配置层级
     * @return 操作结果
     */
    Mono<Boolean> delete(String key, ConfigLayer layer);
    
    /**
     * 获取配置来源
     * @param key 配置键
     * @return 配置来源信息
     */
    Mono<ConfigSourceInfo> getSource(String key);
    
    /**
     * 合并配置
     * @param context 配置上下文（包含用户ID、任务ID等）
     * @return 合并后的配置对象
     */
    Mono<MergedConfig> merge(ConfigContext context);
    
    /**
     * 创建任务配置
     * @param taskId 任务 ID
     * @param overrides 配置覆盖
     * @return 任务配置对象
     */
    Mono<TaskConfig> createTaskConfig(String taskId, Map<String, Object> overrides);
    
    /**
     * 导出配置
     * @param layer 配置层级
     * @param format 导出格式
     * @return 配置内容
     */
    Mono<String> export(ConfigLayer layer, ConfigFormat format);
    
    /**
     * 导入配置
     * @param content 配置内容
     * @param layer 配置层级
     * @param format 导入格式
     * @return 导入结果
     */
    Mono<ImportResult> importConfig(String content, ConfigLayer layer, ConfigFormat format);
    
    /**
     * 获取配置历史
     * @param key 配置键
     * @param limit 数量限制
     * @return 配置历史列表
     */
    Flux<ConfigHistory> getHistory(String key, int limit);
    
    /**
     * 回滚配置
     * @param historyId 历史记录 ID
     * @return 回滚结果
     */
    Mono<Boolean> rollback(String historyId);
}

/**
 * 配置层级
 */
public enum ConfigLayer {
    SYSTEM,         // 系统层 - YAML 文件
    APPLICATION,    // 应用层 - 数据库
    USER,           // 用户层 - 数据库
    TASK            // 任务层 - 动态
}

/**
 * 配置格式
 */
public enum ConfigFormat {
    YAML,           // YAML 格式
    JSON,           // JSON 格式
    PROPERTIES      // Properties 格式
}

/**
 * 配置来源信息
 */
public class ConfigSourceInfo {
    private ConfigLayer layer;              // 配置层级
    private String source;                  // 来源描述
    private Instant loadedAt;               // 加载时间
    private boolean isEncrypted;            // 是否加密
    private boolean isOverridden;           // 是否被覆盖
}

/**
 * 合并后的配置
 */
public class MergedConfig {
    private Map<String, Object> values;     // 配置值
    private Map<String, ConfigSourceInfo> sources;  // 各配置来源
    private Instant mergedAt;               // 合并时间
    private String contextId;               // 上下文 ID
}

/**
 * 配置历史记录
 */
public class ConfigHistory {
    private String id;                      // 历史记录 ID
    private String key;                     // 配置键
    private Object oldValue;                // 旧值
    private Object newValue;                // 新值
    private ConfigLayer layer;              // 配置层级
    private String changedBy;               // 变更者
    private Instant changedAt;              // 变更时间
    private String changeReason;            // 变更原因
}
```

##### 2.2.12.7 配置热更新

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 文件监听 | P1 | 监听 YAML 配置文件变更 | 支持自动重载 |
| 数据库触发 | P1 | 数据库配置变更通知 | 支持实时更新 |
| 配置版本 | P1 | 配置版本管理 | 支持配置回滚 |
| 热更新通知 | P2 | 配置变更事件通知 | 支持订阅机制 |

##### 2.2.12.8 配置权限控制

**权限设计原则**：

| 原则 | 说明 |
|------|------|
| **分层授权** | 不同配置层级有不同的修改权限 |
| **最小权限** | 用户只能修改其权限范围内的配置 |
| **安全审批** | 安全相关配置需要 BOSS 审批 |
| **审计追溯** | 所有配置变更都有审计记录 |

**配置修改权限矩阵**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         配置修改权限矩阵                                  │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  配置层级          │ BOSS  │ 管理员 │ 用户  │ 智能体 │ 说明              │
│  ─────────────────┼───────┼───────┼───────┼───────┼──────────────────  │
│  系统层 (YAML)     │  ✓   │   ✗   │   ✗   │   ✗   │ 仅 BOSS 可修改     │
│  系统层 (安全相关)  │  ✓*  │   ✗   │   ✗   │   ✗   │ 需审批流程         │
│  应用层            │  ✓   │   ✓   │   ✗   │   ✗   │ 管理员及以上        │
│  应用层 (安全相关)  │  ✓*  │  ✓*   │   ✗   │   ✗   │ 需审批流程         │
│  用户层            │  ✓   │   ✓   │   ✓   │   ✗   │ 用户可修改自己配置   │
│  用户层 (安全相关)  │  ✓*  │  ✓*   │  ✓*   │   ✗   │ 需审批流程         │
│  任务层            │  ✓   │   ✓   │   ✓   │   ✓   │ 任务创建者可修改    │
│  任务层 (安全相关)  │  ✓*  │  ✓*   │  ✓*   │  ✓*   │ 需审批流程         │
│                                                                         │
│  ✓ = 可直接修改    ✓* = 需要审批流程    ✗ = 不可修改                      │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**安全相关配置分类**：

| 安全级别 | 配置类型 | 示例 | 修改要求 |
|---------|---------|------|---------|
| **Critical** | 系统核心安全 | 认证方式、加密密钥、权限模型 | BOSS 审批 + 系统重启 |
| **High** | 敏感信息 | API 密钥、数据库连接、外部服务凭证 | BOSS 审批 |
| **Medium** | 访问控制 | IP 白名单、速率限制、权限配置 | 管理员 + BOSS 审批 |
| **Low** | 功能配置 | 模型参数、超时设置、日志级别 | 按层级权限 |

**安全配置清单**：

```yaml
# 安全相关配置键列表
security_config_keys:
  critical:
    - "security.auth.*"           # 认证相关
    - "security.encryption.*"     # 加密相关
    - "security.permissions.*"    # 权限模型
    - "system.environment"        # 运行环境
  
  high:
    - "models.*.api_key"          # API 密钥
    - "database.*.password"       # 数据库密码
    - "services.*.credentials"    # 服务凭证
    - "security.cors.*"           # CORS 配置
  
  medium:
    - "security.rate_limit.*"     # 速率限制
    - "security.ip_whitelist"     # IP 白名单
    - "security.audit.*"          # 审计配置
    - "access_control.*"          # 访问控制
```

##### 2.2.12.9 配置审批流程

**审批流程架构**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         配置变更审批流程                                  │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  1. 发起变更请求                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  用户/智能体 → 提交配置变更请求                                  │   │
│     │  • 配置键路径                                                   │   │
│     │  • 新值                                                         │   │
│     │  • 变更原因                                                     │   │
│     │  • 影响范围评估                                                 │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  2. 权限检查                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  系统自动检查:                                                  │   │
│     │  • 用户是否有修改权限                                           │   │
│     │  • 配置是否属于安全配置                                         │   │
│     │  • 是否需要审批                                                 │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│              ┌───────────────┴───────────────┐                          │
│              ▼                               ▼                          │
│  3a. 无需审批 (普通配置)          3b. 需要审批 (安全配置)                 │
│     ┌───────────────────┐          ┌───────────────────┐                │
│     │ 直接应用变更       │          │ 进入审批队列       │                │
│     └───────────────────┘          └───────────────────┘                │
│              │                               │                          │
│              │                               ▼                          │
│              │                   4. BOSS 审批决策                        │
│              │                   ┌───────────────────┐                  │
│              │                   │ BOSS 评估:         │                  │
│              │                   │ • 安全风险评估     │                  │
│              │                   │ • 影响范围分析     │                  │
│              │                   │ • 合规性检查       │                  │
│              │                   └───────────────────┘                  │
│              │                          │                               │
│              │              ┌───────────┴───────────┐                   │
│              │              ▼                       ▼                   │
│              │     5a. 审批通过            5b. 审批拒绝                  │
│              │        ┌─────────┐            ┌─────────┐                │
│              │        │ 应用变更 │            │ 驳回请求 │                │
│              │        └─────────┘            └─────────┘                │
│              │              │                       │                   │
│              └──────────────┼───────────────────────┘                   │
│                             ▼                                           │
│  6. 记录审计日志                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 变更内容、审批人、审批意见、时间戳                            │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                             │                                           │
│                             ▼                                           │
│  7. 通知相关方                                                           │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 通知申请人审批结果                                           │   │
│     │  • 通知受影响的用户/智能体                                       │   │
│     │  • 触发配置热更新                                               │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**审批请求结构**：

```java
/**
 * 配置变更审批请求
 */
public class ConfigApprovalRequest {
    private String id;                      // 请求 ID
    private String configKey;               // 配置键
    private Object currentValue;            // 当前值
    private Object proposedValue;           // 提议值
    private ConfigLayer layer;              // 配置层级
    private SecurityLevel securityLevel;    // 安全级别
    private String requester;               // 请求者
    private String reason;                  // 变更原因
    private ImpactAssessment impact;        // 影响评估
    private ApprovalStatus status;          // 审批状态
    private Instant createdAt;              // 创建时间
    private Instant processedAt;            // 处理时间
    private String approver;                // 审批人
    private String approvalComment;         // 审批意见
}

/**
 * 安全级别
 */
public enum SecurityLevel {
    CRITICAL,       // 关键安全配置 - 需要 BOSS 审批 + 系统重启
    HIGH,           // 高安全配置 - 需要 BOSS 审批
    MEDIUM,         // 中等安全配置 - 需要管理员 + BOSS 审批
    LOW             // 低安全配置 - 按层级权限处理
}

/**
 * 审批状态
 */
public enum ApprovalStatus {
    PENDING,        // 待审批
    APPROVED,       // 已批准
    REJECTED,       // 已拒绝
    CANCELLED       // 已取消
}

/**
 * 影响评估
 */
public class ImpactAssessment {
    private List<String> affectedComponents;    // 受影响组件
    private List<String> affectedUsers;         // 受影响用户
    private List<String> affectedAgents;        // 受影响智能体
    private String riskLevel;                   // 风险等级
    private String rollbackPlan;                // 回滚计划
    private boolean requiresRestart;            // 是否需要重启
}
```

**审批管理接口**：

```java
/**
 * 配置审批管理器
 */
public interface ConfigApprovalManager {
    
    /**
     * 提交配置变更请求
     * @param request 变更请求
     * @return 请求 ID
     */
    Mono<String> submitRequest(ConfigApprovalRequest request);
    
    /**
     * 审批配置变更
     * @param requestId 请求 ID
     * @param approved 是否批准
     * @param comment 审批意见
     * @return 审批结果
     */
    Mono<Boolean> approve(String requestId, boolean approved, String comment);
    
    /**
     * 获取待审批请求列表
     * @param approver 审批人
     * @return 待审批请求列表
     */
    Flux<ConfigApprovalRequest> getPendingRequests(String approver);
    
    /**
     * 获取审批历史
     * @param configKey 配置键（可选）
     * @param limit 数量限制
     * @return 审批历史列表
     */
    Flux<ConfigApprovalRecord> getApprovalHistory(String configKey, int limit);
    
    /**
     * 取消审批请求
     * @param requestId 请求 ID
     * @return 取消结果
     */
    Mono<Boolean> cancelRequest(String requestId);
}
```

##### 2.2.12.10 LLM 智能配置优化

**智能配置优化场景**：

| 场景 | 描述 | LLM 优化方式 |
|------|------|-------------|
| **性能调优** | 模型响应慢、资源占用高 | 分析瓶颈，推荐最优参数 |
| **成本优化** | API 调用成本过高 | 分析使用模式，推荐成本优化方案 |
| **质量提升** | 输出质量不稳定 | 分析问题，调整温度、Top-P 等参数 |
| **安全加固** | 安全配置不当 | 识别风险，推荐安全最佳实践 |
| **兼容性** | 版本升级后配置不兼容 | 自动迁移配置，解决兼容问题 |

**LLM 配置优化流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                       LLM 智能配置优化流程                                │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  1. 触发优化                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  触发方式:                                                      │   │
│     │  • 用户指令: "优化我的模型配置"                                  │   │
│     │  • 自动检测: 性能指标异常、成本超标                              │   │
│     │  • 定期评估: 每周配置健康检查                                    │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  2. 收集分析数据                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 当前配置快照                                                 │   │
│     │  • 性能指标 (响应时间、吞吐量、错误率)                           │   │
│     │  • 使用统计 (调用频率、Token 消耗、成本)                         │   │
│     │  • 问题日志 (超时、失败、质量投诉)                               │   │
│     │  • 业界最佳实践                                                 │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  3. LLM 分析与建议                                                       │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  LLM 分析:                                                      │   │
│     │  • 识别配置问题                                                 │   │
│     │  • 评估优化空间                                                 │   │
│     │  • 生成优化建议                                                 │   │
│     │  • 预测优化效果                                                 │   │
│     │  • 评估风险等级                                                 │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  4. 生成优化方案                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  输出内容:                                                      │   │
│     │  • 当前配置问题分析                                             │   │
│     │  • 优化建议列表 (按优先级排序)                                   │   │
│     │  • 每个建议的预期效果                                           │   │
│     │  • 每个建议的风险评估                                           │   │
│     │  • 推荐的配置值                                                 │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  5. 用户确认                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  用户选择:                                                      │   │
│     │  • 一键应用全部建议                                             │   │
│     │  • 选择性应用部分建议                                           │   │
│     │  • 调整建议值后应用                                             │   │
│     │  • 拒绝建议                                                     │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  6. 应用与验证                                                           │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 应用新配置                                                   │   │
│     │  • 记录变更历史                                                 │   │
│     │  • 监控效果指标                                                 │   │
│     │  • 如效果不佳，支持一键回滚                                      │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**智能配置优化接口**：

```java
/**
 * LLM 配置优化器
 */
public interface ConfigOptimizer {
    
    /**
     * 分析配置并生成优化建议
     * @param context 优化上下文（包含当前配置、性能指标等）
     * @return 优化建议列表
     */
    Mono<OptimizationResult> analyze(OptimizationContext context);
    
    /**
     * 应用优化建议
     * @param suggestions 选中的优化建议
     * @return 应用结果
     */
    Mono<ApplyResult> applySuggestions(List<OptimizationSuggestion> suggestions);
    
    /**
     * 回滚优化
     * @param optimizationId 优化记录 ID
     * @return 回滚结果
     */
    Mono<RollbackResult> rollback(String optimizationId);
    
    /**
     * 获取优化历史
     * @param configKey 配置键（可选）
     * @param limit 数量限制
     * @return 优化历史列表
     */
    Flux<OptimizationRecord> getHistory(String configKey, int limit);
    
    /**
     * 配置健康检查
     * @return 健康检查报告
     */
    Mono<HealthCheckReport> healthCheck();
}

/**
 * 优化上下文
 */
public class OptimizationContext {
    private String targetArea;                // 优化目标区域: performance, cost, quality, security
    private Map<String, Object> currentConfig;// 当前配置
    private PerformanceMetrics metrics;       // 性能指标
    private UsageStatistics usage;            // 使用统计
    private List<String> problemIndicators;   // 问题指标
    private Map<String, Object> constraints;  // 约束条件
}

/**
 * 优化建议
 */
public class OptimizationSuggestion {
    private String id;                        // 建议 ID
    private String configKey;                 // 配置键
    private Object currentValue;              // 当前值
    private Object suggestedValue;            // 建议值
    private String reason;                    // 建议原因
    private String expectedEffect;            // 预期效果
    private String riskAssessment;            // 风险评估
    private int priority;                     // 优先级 (1-5, 1最高)
    private boolean requiresApproval;         // 是否需要审批
    private SecurityLevel securityLevel;      // 安全级别
}

/**
 * 优化结果
 */
public class OptimizationResult {
    private String id;                        // 结果 ID
    private List<OptimizationSuggestion> suggestions;  // 建议列表
    private String summary;                   // 优化摘要
    private double estimatedImprovement;      // 预估改进百分比
    private List<String> warnings;            // 警告信息
    private Instant generatedAt;              // 生成时间
}

/**
 * 健康检查报告
 */
public class HealthCheckReport {
    private Instant checkedAt;                // 检查时间
    private List<ConfigIssue> issues;         // 发现的问题
    private List<OptimizationSuggestion> suggestions;  // 优化建议
    private double healthScore;               // 健康评分 (0-100)
    private Map<String, Object> metrics;      // 关键指标
}

/**
 * 配置问题
 */
public class ConfigIssue {
    private String configKey;                 // 配置键
    private IssueSeverity severity;           // 严重程度
    private String description;               // 问题描述
    private String recommendation;            // 推荐解决方案
}

/**
 * 问题严重程度
 */
public enum IssueSeverity {
    CRITICAL,       // 严重问题，需要立即处理
    HIGH,           // 高优先级问题
    MEDIUM,         // 中等优先级问题
    LOW,            // 低优先级问题
    INFO            // 信息提示
}
```

**用户指令示例**：

```
用户指令                              →  LLM 响应
──────────────────────────────────────────────────────────────────────
"优化我的模型配置"                    →  分析当前配置，生成性能/成本优化建议
"帮我降低 API 调用成本"               →  分析使用模式，推荐成本优化方案
"模型响应太慢了，帮我优化"            →  分析瓶颈，推荐性能优化配置
"检查我的配置是否安全"                →  安全审计，识别风险配置
"升级到最新版本需要改什么配置"        →  分析兼容性，生成迁移方案
"自动优化所有配置"                    →  一键应用所有安全建议
```

##### 2.2.12.11 动态配置调整

**动态调整能力**：

| 配置类型 | 动态调整 | 重启要求 | 说明 |
|---------|---------|---------|------|
| 模型参数 | ✓ | 不需要 | 温度、Top-P、Max Tokens 等 |
| 超时设置 | ✓ | 不需要 | 请求超时、连接超时 |
| 速率限制 | ✓ | 不需要 | QPS、并发数限制 |
| 日志级别 | ✓ | 不需要 | Debug、Info、Warn、Error |
| 缓存配置 | ✓ | 不需要 | 缓存大小、过期时间 |
| 安全策略 | ✓* | 可能需要 | 需要审批，部分需要重启 |
| 认证配置 | ✓* | 需要重启 | 需要审批，必须重启 |
| 网络配置 | ✓* | 可能需要 | 需要审批，部分需要重启 |

**动态调整接口**：

```java
/**
 * 动态配置调整器
 */
public interface DynamicConfigAdjuster {
    
    /**
     * 动态更新配置（无需重启）
     * @param key 配置键
     * @param value 新值
     * @return 更新结果
     */
    Mono<AdjustResult> adjust(String key, Object value);
    
    /**
     * 批量动态更新
     * @param updates 配置更新映射
     * @return 更新结果
     */
    Mono<BatchAdjustResult> batchAdjust(Map<String, Object> updates);
    
    /**
     * 检查配置是否支持热更新
     * @param key 配置键
     * @return 是否支持热更新
     */
    Mono<Boolean> isHotReloadable(String key);
    
    /**
     * 获取需要重启的配置列表
     * @return 需要重启的配置键列表
     */
    Flux<String> getRestartRequiredConfigs();
    
    /**
     * 预览配置变更影响
     * @param key 配置键
     * @param value 新值
     * @return 影响预览
     */
    Mono<ChangeImpact> previewChange(String key, Object value);
}

/**
 * 调整结果
 */
public class AdjustResult {
    private boolean success;             // 是否成功
    private String configKey;            // 配置键
    private Object oldValue;             // 旧值
    private Object newValue;             // 新值
    private boolean restartRequired;     // 是否需要重启
    private List<String> affectedComponents;  // 受影响组件
    private Instant appliedAt;           // 应用时间
    private String message;              // 结果消息
}

/**
 * 变更影响预览
 */
public class ChangeImpact {
    private String configKey;            // 配置键
    private Object currentValue;         // 当前值
    private Object proposedValue;        // 提议值
    private boolean isHotReloadable;     // 是否支持热更新
    private boolean restartRequired;     // 是否需要重启
    private List<String> affectedComponents;  // 受影响组件
    private String riskLevel;            // 风险等级
    private String recommendation;       // 建议
}
```

##### 2.2.12.12 配置审计与追溯

**审计日志表设计**：

```sql
-- 配置审计日志表
CREATE TABLE IF NOT EXISTS config_audit_log (
    id              TEXT PRIMARY KEY,
    config_key      TEXT NOT NULL,
    old_value       TEXT,                   -- 旧值（敏感信息脱敏）
    new_value       TEXT,                   -- 新值（敏感信息脱敏）
    layer           TEXT NOT NULL,
    operation       TEXT NOT NULL,          -- create, update, delete
    operator        TEXT NOT NULL,          -- 操作者
    operator_type   TEXT NOT NULL,          -- user, agent, system, llm
    approval_id     TEXT,                   -- 关联审批 ID
    reason          TEXT,                   -- 变更原因
    client_ip       TEXT,                   -- 客户端 IP
    user_agent      TEXT,                   -- 用户代理
    created_at      INTEGER NOT NULL
);

-- 配置优化记录表
CREATE TABLE IF NOT EXISTS config_optimization_log (
    id              TEXT PRIMARY KEY,
    config_key      TEXT NOT NULL,
    old_value       TEXT,
    new_value       TEXT,
    optimization_type TEXT NOT NULL,        -- performance, cost, quality, security
    llm_suggestion  TEXT,                   -- LLM 建议
    expected_effect TEXT,                   -- 预期效果
    actual_effect   TEXT,                   -- 实际效果
    applied_by      TEXT NOT NULL,
    applied_at      INTEGER NOT NULL,
    rolled_back     INTEGER DEFAULT 0,
    rolled_back_at  INTEGER
);

-- 索引
CREATE INDEX IF NOT EXISTS idx_config_audit_key ON config_audit_log(config_key);
CREATE INDEX IF NOT EXISTS idx_config_audit_operator ON config_audit_log(operator);
CREATE INDEX IF NOT EXISTS idx_config_audit_time ON config_audit_log(created_at);
CREATE INDEX IF NOT EXISTS idx_config_optimization_key ON config_optimization_log(config_key);
```

**审计查询接口**：

```java
/**
 * 配置审计查询器
 */
public interface ConfigAuditQuery {
    
    /**
     * 查询配置变更历史
     * @param filter 查询过滤条件
     * @return 审计记录列表
     */
    Flux<ConfigAuditRecord> queryHistory(AuditQueryFilter filter);
    
    /**
     * 获取配置变更时间线
     * @param configKey 配置键
     * @return 变更时间线
     */
    Mono<ConfigTimeline> getTimeline(String configKey);
    
    /**
     * 导出审计报告
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param format 导出格式
     * @return 报告内容
     */
    Mono<String> exportReport(Instant startTime, Instant endTime, ExportFormat format);
    
    /**
     * 获取配置变更统计
     * @param groupBy 分组维度 (operator, layer, config_key)
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计结果
     */
    Mono<ChangeStatistics> getStatistics(String groupBy, Instant startTime, Instant endTime);
}
```

#### 2.2.13 技能系统 (Skill)

**功能描述**：技能管理和执行系统，技能是指导 AI 如何使用工具的文档化指南。

##### 2.2.13.1 Tool 与 Skill 的关系

| 概念 | 定义 | 作用 | 示例 |
|------|------|------|------|
| **Tool** | 可执行的代码模块 | 提供具体功能能力 | browser、exec、read、write |
| **Skill** | 指导性文档 (SKILL.md) | 教 AI 如何使用工具 | "如何使用浏览器工具进行网页抓取" |

**关系说明**：
- **Tool = 能力**：工具提供具体的功能实现，如文件读写、命令执行、浏览器控制
- **Skill = 使用指南**：技能告诉 AI 在什么场景下、如何正确使用这些工具
- 一个 Skill 可能涉及多个 Tool，一个 Tool 可能被多个 Skill 引用

##### 2.2.13.2 技能文件格式

```markdown
---
name: web-scraping
description: 使用浏览器工具进行网页数据抓取
user-invocable: true
metadata:
  {
    "openclaw": {
      "requires": { "bins": [], "env": [], "config": ["browser.enabled"] },
      "emoji": "🌐"
    }
  }
---

# 网页抓取技能

## 使用场景
当你需要从网页中提取结构化数据时使用此技能。

## 推荐工具组合
1. 使用 `browser` 工具打开目标网页
2. 使用 `browser.snapshot` 获取页面内容
3. 使用 `write` 工具保存提取的数据

## 最佳实践
- 先检查 robots.txt
- 设置合理的请求间隔
- 处理动态加载的内容
```

##### 2.2.13.3 技能加载优先级

| 优先级 | 位置 | 说明 |
|--------|------|------|
| 1 (最高) | `<workspace>/skills/` | 工作区级别技能，代理专属 |
| 2 | `~/.WoAgent/skills/` | 全局共享技能 |
| 3 | 插件技能 | 通过插件提供的技能 |
| 4 (最低) | 内置技能 | 系统内置技能 |

##### 2.2.13.4 功能需求

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 技能发现 | P0 | 自动发现可用技能 | 支持目录扫描、插件技能 |
| 技能加载 | P0 | 动态加载技能 | 支持热加载、优先级覆盖 |
| 技能门控 | P0 | 条件加载技能 | 支持 bins/env/config 条件 |
| 技能注入 | P0 | 技能内容注入提示词 | 支持会话启动时注入 |
| 用户命令 | P1 | 斜杠命令调用技能 | 支持 `/skill-name` 触发 |
| 工具派发 | P1 | 直接派发到工具 | 支持 command-dispatch: tool |
| ClawHub 集成 | P2 | ClawHub 技能仓库集成 | 支持技能下载安装更新 |

##### 2.2.13.5 技能配置示例

```json5
{
  skills: {
    load: {
      extraDirs: ["~/shared-skills"]  // 额外技能目录
    },
    entries: {
      "web-scraping": {
        enabled: true,
        apiKey: "${WEB_SCRAPING_API_KEY}",  // 技能专用 API Key
        env: {
          "SCRAPING_TIMEOUT": "30000"
        }
      }
    }
  }
}
```

##### 2.2.13.6 核心接口设计

```java
/**
 * 技能接口
 * 定义技能的基本属性和加载规则
 */
public interface Skill {
    
    /**
     * 获取技能名称
     * @return 技能名称
     */
    String getName();
    
    /**
     * 获取技能描述
     * @return 技能描述
     */
    String getDescription();
    
    /**
     * 获取技能内容
     * @return SKILL.md 完整内容
     */
    String getContent();
    
    /**
     * 获取技能元数据
     * @return 元数据对象
     */
    SkillMetadata getMetadata();
    
    /**
     * 检查加载条件
     * @param context 上下文环境
     * @return 是否满足加载条件
     */
    boolean checkRequirements(SkillContext context);
    
    /**
     * 获取关联的工具列表
     * @return 工具名称列表
     */
    List<String> getRequiredTools();
}

/**
 * 技能管理器接口
 */
public interface SkillManager {
    
    /**
     * 加载所有可用技能
     * @param agentId 代理 ID
     * @return 技能列表
     */
    Flux<Skill> loadSkills(String agentId);
    
    /**
     * 获取技能内容用于提示词注入
     * @param agentId 代理 ID
     * @return 技能内容拼接
     */
    Mono<String> getSkillsPrompt(String agentId);
    
    /**
     * 安装技能
     * @param source 技能来源 (本地路径/ClawHub)
     * @param target 目标位置
     * @return 安装结果
     */
    Mono<Boolean> installSkill(String source, String target);
}
```

#### 2.2.14 MCP 集成 (MCP)

**功能描述**：Model Context Protocol 集成。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| MCP 客户端 | P1 | MCP 协议客户端实现 | 支持标准 MCP 协议 |
| 工具适配 | P1 | MCP 工具适配为内部工具 | 支持工具调用 |
| 资源访问 | P2 | MCP 资源访问 | 支持资源读取 |

#### 2.2.15 Desktop 管理界面 (Desktop)

**功能描述**：与现有 zeroclaw-desktop 项目集成，提供图形化管理界面，包含 Live Canvas 画布功能。

##### 2.2.15.1 核心功能

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| API 集成 | P0 | 与 WoAgent Web API 集成 | 支持完整的 API 调用 |
| 会话管理 | P0 | 管理代理会话和对话 | 支持会话创建、查看、终止 |
| 配置管理 | P0 | 图形化配置管理 | 支持系统配置、渠道配置 |
| 监控面板 | P1 | 系统状态监控 | 支持实时状态展示 |
| 日志查看 | P1 | 日志查看和分析 | 支持日志过滤和搜索 |

##### 2.2.15.2 Live Canvas 画布

**功能描述**：代理驱动的可视化工作空间，支持 A2UI (Agent-to-UI) 交互。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 画布渲染 | P1 | 动态画布渲染 | 支持文本、图片、组件 |
| A2UI 协议 | P1 | Agent-to-UI 协议 | 支持代理驱动 UI 更新 |
| 组件库 | P1 | 预定义 UI 组件 | 支持卡片、列表、表单等 |
| 交互响应 | P1 | 用户交互响应 | 支持点击、输入、选择 |
| 状态同步 | P1 | 实时状态同步 | 支持 WebSocket 同步 |
| 多窗口 | P2 | 多窗口支持 | 支持独立窗口管理 |

**核心接口设计**：

```java
/**
 * 画布服务接口
 * 提供可视化工作空间功能
 */
public interface CanvasService {
    
    /**
     * 创建画布
     * @param config 画布配置
     * @return 画布 ID
     */
    Mono<String> createCanvas(CanvasConfig config);
    
    /**
     * 渲染组件
     * @param canvasId 画布 ID
     * @param component 组件定义
     * @return 渲染结果
     */
    Mono<Boolean> render(String canvasId, CanvasComponent component);
    
    /**
     * 更新组件
     * @param canvasId 画布 ID
     * @param componentId 组件 ID
     * @param updates 更新内容
     * @return 更新结果
     */
    Mono<Boolean> updateComponent(String canvasId, String componentId, Map<String, Object> updates);
    
    /**
     * 监听交互事件
     * @param canvasId 画布 ID
     * @return 交互事件流
     */
    Flux<InteractionEvent> listenInteractions(String canvasId);
}
```

##### 2.2.15.3 集成方案

Desktop 项目作为独立的前端应用，通过 RESTful API 与 WoAgent 后端服务通信。后续将进行深度集成，实现统一部署和配置管理。Live Canvas 作为 Desktop 的内置模块，提供代理驱动的可视化交互能力。

#### 2.2.16 缓存服务 (Cache)

**功能描述**：多级缓存服务，支持本地缓存、Redis 分布式缓存和 AI Prompt Caching，提升系统性能并降低 API 调用成本。

##### 2.2.16.1 核心功能

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 本地缓存 | P0 | JVM 本地缓存 (Caffeine) | 支持高频数据本地缓存 |
| Redis 缓存 | P0 | 分布式缓存 (Redis) | 支持多实例数据共享 |
| Prompt Caching | P0 | AI Prompt 缓存 | 支持 Anthropic/OpenAI 缓存 API |
| 缓存策略 | P0 | 多级缓存策略 | 支持 L1/L2 多级缓存 |
| 缓存失效 | P0 | 缓存失效策略 | 支持 TTL、LRU、LFU |
| 缓存预热 | P1 | 缓存预热机制 | 支持启动时预加载 |
| 缓存监控 | P1 | 缓存命中率监控 | 支持缓存指标统计 |

##### 2.2.16.2 多级缓存架构

```
┌─────────────────────────────────────────────────────────────────┐
│                    多级缓存架构                                   │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    L1: 本地缓存 (Caffeine)                │   │
│  │  • 会话状态、用户配置、代理配置                           │   │
│  │  • 命中率高、延迟极低 (< 1ms)                            │   │
│  │  • 容量有限、单机有效                                    │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │ Miss                             │
│                              ▼                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    L2: 分布式缓存 (Redis)                 │   │
│  │  • 对话历史、记忆数据、共享状态                           │   │
│  │  • 延迟低 (~1ms)、多实例共享                             │   │
│  │  • 支持持久化、支持集群                                  │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │ Miss                             │
│                              ▼                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    L3: AI Prompt Cache                    │   │
│  │  • 系统提示词、工具定义、Skills                          │   │
│  │  • 利用模型提供商的缓存 API                              │   │
│  │  • 降低 Token 成本 50%-90%                              │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │ Miss                             │
│                              ▼                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                    数据源 (Database/API)                  │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

##### 2.2.16.3 Prompt Caching 配置

```json5
{
  cache: {
    // 本地缓存配置
    local: {
      enabled: true,
      provider: "caffeine",
      maxSize: 10000,
      defaultTtl: "5m",
      specs: {
        "session-state": { maxSize: 5000, ttl: "30m" },
        "user-config": { maxSize: 1000, ttl: "10m" },
        "agent-config": { maxSize: 500, ttl: "1h" }
      }
    },
    
    // Redis 缓存配置
    redis: {
      enabled: true,
      host: "localhost",
      port: 6379,
      password: "${REDIS_PASSWORD}",
      database: 0,
      timeout: "3s",
      lettuce: {
        pool: { maxActive: 16, maxIdle: 8 }
      },
      keyPrefix: "WoAgent:",
      defaultTtl: "1h"
    },
    
    // AI Prompt Caching 配置
    promptCaching: {
      enabled: true,
      
      // Anthropic Prompt Caching
      anthropic: {
        enabled: true,
        // 缓存系统提示词
        systemPrompt: {
          cacheControl: "ephemeral",
          minTokens: 1024    // 最小 1024 tokens 才缓存
        },
        // 缓存工具定义
        tools: {
          cacheControl: "ephemeral",
          minTokens: 2048
        },
        // 缓存消息历史
        messages: {
          cacheControl: "ephemeral",
          minTokens: 1024
        }
      },
      
      // OpenAI Prompt Caching
      openai: {
        enabled: true,
        // 自动缓存，无需配置
        // 缓存命中时价格降低 50%
      }
    }
  }
}
```

##### 2.2.16.4 核心接口设计

```java
/**
 * 缓存管理器接口
 * 管理多级缓存
 */
public interface CacheManager {
    
    /**
     * 获取缓存值
     * @param key 缓存键
     * @param type 值类型
     * @return 缓存值
     */
    <T> Mono<T> get(String key, Class<T> type);
    
    /**
     * 设置缓存值
     * @param key 缓存键
     * @param value 缓存值
     * @param config 缓存配置
     * @return 操作结果
     */
    <T> Mono<Boolean> put(String key, T value, CacheConfig config);
    
    /**
     * 删除缓存
     * @param key 缓存键
     * @return 操作结果
     */
    Mono<Boolean> evict(String key);
    
    /**
     * 清空缓存
     * @param pattern 键模式
     * @return 操作结果
     */
    Mono<Long> clear(String pattern);
    
    /**
     * 获取缓存统计
     * @return 缓存统计
     */
    Mono<CacheStats> getStats();
}

/**
 * Prompt 缓存管理器
 * 管理 AI Prompt 缓存
 */
public interface PromptCacheManager {
    
    /**
     * 构建带缓存的请求
     * @param request 原始请求
     * @param config 缓存配置
     * @return 带缓存控制的请求
     */
    Mono<ChatRequest> buildCachedRequest(ChatRequest request, PromptCacheConfig config);
    
    /**
     * 记录缓存命中
     * @param modelRef 模型引用
     * @param tokens 缓存 Token 数
     * @return 操作结果
     */
    Mono<Boolean> recordCacheHit(String modelRef, int tokens);
    
    /**
     * 获取缓存节省统计
     * @param period 统计周期
     * @return 节省统计
     */
    Mono<CacheSavings> getSavings(TimePeriod period);
}

/**
 * 缓存统计
 */
public class CacheStats {
    private long hitCount;          // 命中次数
    private long missCount;         // 未命中次数
    private double hitRate;         // 命中率
    private long evictionCount;     // 驱逐次数
    private long size;              // 当前大小
    private long maxBytes;          // 最大字节数
    
    // Prompt Caching 统计
    private long promptCacheHits;   // Prompt 缓存命中
    private long promptCacheTokens; // 节省的 Token 数
    private BigDecimal savedCost;   // 节省的成本
}
```

##### 2.2.16.5 缓存策略

| 数据类型 | 缓存层级 | TTL | 说明 |
|---------|---------|-----|------|
| 会话状态 | L1 (本地) | 30 分钟 | 高频访问，延迟敏感 |
| 用户配置 | L1 + L2 | 10 分钟 | 中频访问，需要共享 |
| 代理配置 | L1 + L2 | 1 小时 | 低频变更 |
| 对话历史 | L2 (Redis) | 24 小时 | 需要持久化 |
| 记忆数据 | L2 (Redis) | 7 天 | 长期存储 |
| 系统提示词 | L3 (Prompt) | 按需 | 利用 AI 缓存 API |
| 工具定义 | L3 (Prompt) | 按需 | 利用 AI 缓存 API |

#### 2.2.17 网关服务 (Gateway)

**功能描述**：统一的网关服务，作为会话、渠道、工具和事件的控制平面，提供 API 网关、流量管理和服务治理能力。

##### 2.2.16.1 核心功能

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 会话管理 | P0 | 会话生命周期管理 | 支持会话创建、恢复、终止 |
| 渠道路由 | P0 | 多渠道消息路由 | 支持渠道注册、消息分发 |
| 工具注册 | P0 | 工具服务注册 | 支持工具发现和调用 |
| 事件总线 | P0 | 事件发布订阅 | 支持事件过滤和分发 |
| 健康检查 | P0 | 服务健康检查 | 支持 HTTP 健康端点 |
| RPC 接口 | P0 | JSON-RPC 接口 | 支持远程方法调用 |
| 服务发现 | P1 | 自动服务发现 | 支持多实例部署 |
| 配置热更新 | P1 | 运行时配置更新 | 支持无重启更新 |

##### 2.2.16.2 技术方案评估

**主流 API 网关对比**：

| 维度 | Spring Cloud Gateway | Kong | Apache APISIX | Higress |
|------|---------------------|------|---------------|---------|
| **技术栈** | Java/WebFlux | Nginx+Lua+OpenResty | Nginx+Lua+etcd | Go/Istio |
| **性能** | 高 (响应式) | 极高 | 极高 | 极高 |
| **学习曲线** | 低 (Spring 生态) | 中 | 中 | 中 |
| **插件生态** | Spring Filter | 丰富插件 | 丰富插件 | Wasm 插件 |
| **动态配置** | 支持 | 支持 (etcd/DB) | 支持 (etcd) | 支持 (Nacos/K8s) |
| **多语言支持** | Java 优先 | 语言无关 | 语言无关 | 语言无关 |
| **K8s 集成** | 一般 | 好 | 优秀 | 优秀 |
| **控制台** | 无内置 | 企业版付费 | Dashboard 开源 | 控制台开源 |
| **社区活跃度** | 高 | 高 | 高 | 中 |
| **国内支持** | 好 | 一般 | 好 | 优秀 (阿里) |

**详细评估**：

**1. Spring Cloud Gateway**

| 优势 | 劣势 |
|------|------|
| ✅ 与 Spring 生态无缝集成 | ❌ 性能略低于 Nginx 方案 |
| ✅ Java 开发者友好，学习成本低 | ❌ 插件生态相对较少 |
| ✅ 响应式编程，高并发支持好 | ❌ 无内置管理控制台 |
| ✅ 配置简单，声明式路由 | ❌ 多语言支持有限 |
| ✅ 与 Spring Security 集成方便 | ❌ 动态配置需要额外实现 |

**适用场景**：
- 团队以 Java/Spring 技术栈为主
- 需要快速开发和迭代
- 与 Spring Cloud 微服务体系深度集成
- 中等规模流量

**2. Kong**

| 优势 | 劣势 |
|------|------|
| ✅ 性能极高，成熟稳定 | ❌ 需要学习 Nginx/Lua |
| ✅ 插件生态丰富 (认证/限流/日志) | ❌ 企业版控制台收费 |
| ✅ 多语言支持，语言无关 | ❌ 配置相对复杂 |
| ✅ 支持 DB-less 模式 (K8s) | ❌ 国内社区支持一般 |
| ✅ 多数据中心支持 | |

**适用场景**：
- 大规模高并发场景
- 多语言微服务架构
- 需要丰富插件生态
- 有专业运维团队

**3. Apache APISIX**

| 优势 | 劣势 |
|------|------|
| ✅ 性能极高，Apache 顶级项目 | ❌ 需要学习 etcd 配置 |
| ✅ 开源 Dashboard，功能完善 | ❌ 插件开发需要 Lua/Go |
| ✅ 动态路由，实时生效 | |
| ✅ K8s Ingress 支持优秀 | |
| ✅ 国内社区活跃，文档完善 | |

**适用场景**：
- 云原生架构，K8s 部署
- 需要开源控制台
- 国内团队，需要本地化支持
- 高性能要求

**4. Higress (阿里开源)**

| 优势 | 劣势 |
|------|------|
| ✅ 阿里开源，国内支持好 | ❌ 社区相对较小 |
| ✅ 云原生设计，K8s 原生 | ❌ 文档相对较少 |
| ✅ Wasm 插件，多语言扩展 | |
| ✅ 控制台开源免费 | |
| ✅ 与 Nacos/MSE 集成 | |

**适用场景**：
- 阿里云生态
- 需要 Wasm 插件扩展
- 国内团队

##### 2.2.16.3 推荐方案

**针对 WoAgent 项目的推荐**：

基于以下因素分析：
1. **技术栈一致性**：WoAgent 基于 Spring Boot 3.x + Java 21
2. **开发效率**：团队熟悉 Spring 生态
3. **集成复杂度**：需要与 Spring Security、Spring AI 深度集成
4. **运维成本**：初期团队规模有限

**推荐方案：Spring Cloud Gateway + 可选 APISIX 混合架构**

```
┌─────────────────────────────────────────────────────────────────┐
│                    网关架构方案                                   │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │              Phase 1: Spring Cloud Gateway               │   │
│  │  ┌─────────────────────────────────────────────────┐    │   │
│  │  │  • API 路由和负载均衡                            │    │   │
│  │  │  • 认证授权 (Spring Security 集成)              │    │   │
│  │  │  • 限流熔断 (Resilience4j)                      │    │   │
│  │  │  • 请求日志和追踪                               │    │   │
│  │  │  • AI 模型调用代理                              │    │   │
│  │  └─────────────────────────────────────────────────┘    │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                  │
│                              ▼                                  │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │        Phase 2: 可选 APISIX (高流量场景)                 │   │
│  │  ┌─────────────────────────────────────────────────┐    │   │
│  │  │  • 高性能流量入口                                │    │   │
│  │  │  • 多语言服务路由                                │    │   │
│  │  │  • 插件化扩展                                    │    │   │
│  │  │  • K8s Ingress                                  │    │   │
│  │  └─────────────────────────────────────────────────┘    │   │
│  └─────────────────────────────────────────────────────────┘   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

**Spring Cloud Gateway 配置示例**：

```yaml
spring:
  cloud:
    gateway:
      # 全局跨域配置
      globalcors:
        cors-configurations:
          '[/**]':
            allowedOrigins: "*"
            allowedMethods: "*"
            allowedHeaders: "*"
      
      # 路由配置
      routes:
        # AI 模型代理路由
        - id: openai-proxy
          uri: https://api.openai.com
          predicates:
            - Path=/api/v1/openai/**
          filters:
            - StripPrefix=2
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 100
                redis-rate-limiter.burstCapacity: 200
            - name: CircuitBreaker
              args:
                name: openaiCircuitBreaker
                fallbackUri: forward:/fallback/openai
        
        # Anthropic 代理路由
        - id: anthropic-proxy
          uri: https://api.anthropic.com
          predicates:
            - Path=/api/v1/anthropic/**
          filters:
            - StripPrefix=2
            - AddRequestHeader=x-api-key, ${ANTHROPIC_API_KEY}
        
        # 内部服务路由
        - id: agent-service
          uri: lb://agent-service
          predicates:
            - Path=/api/v1/agents/**
          filters:
            - name: Retry
              args:
                retries: 3
                statuses: BAD_GATEWAY,SERVICE_UNAVAILABLE
        
        # WebSocket 路由
        - id: websocket-route
          uri: lb:ws://websocket-service
          predicates:
            - Path=/ws/**
```

**自定义 Filter 示例**：

```java
/**
 * AI 模型调用成本追踪过滤器
 * 记录每次 AI 模型调用的 Token 使用和成本
 */
@Component
public class AICostTrackingFilter implements GlobalFilter, Ordered {
    
    private final CostControlManager costControlManager;
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String modelRef = exchange.getRequest().getHeaders().getFirst("X-Model-Ref");
        String sessionId = exchange.getRequest().getHeaders().getFirst("X-Session-Id");
        
        if (modelRef == null) {
            return chain.filter(exchange);
        }
        
        // 检查预算
        return costControlManager.checkBudgetStatus()
            .flatMap(status -> {
                if (!status.isAllowRequest()) {
                    exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                    return exchange.getResponse().setComplete();
                }
                
                // 记录开始时间
                long startTime = System.currentTimeMillis();
                
                return chain.filter(exchange)
                    .then(Mono.fromRunnable(() -> {
                        // 从响应中提取 Token 使用量
                        String usageHeader = exchange.getResponse()
                            .getHeaders().getFirst("X-Token-Usage");
                        if (usageHeader != null) {
                            TokenUsage usage = parseTokenUsage(
                                usageHeader, modelRef, sessionId);
                            costControlManager.recordUsage(usage).subscribe();
                        }
                    }));
            });
    }
    
    @Override
    public int getOrder() {
        return -100; // 高优先级
    }
}
```

##### 2.2.16.4 核心接口设计

```java
/**
 * 网关服务接口
 * 统一的服务入口点
 */
public interface GatewayService {
    
    /**
     * 启动网关服务
     * @return 启动结果
     */
    Mono<Void> start();
    
    /**
     * 停止网关服务
     * @return 停止结果
     */
    Mono<Void> stop();
    
    /**
     * 获取服务健康状态
     * @return 健康状态
     */
    Mono<HealthStatus> health();
    
    /**
     * 注册渠道
     * @param channel 渠道实例
     * @return 注册结果
     */
    Mono<Boolean> registerChannel(ChannelAdapter channel);
    
    /**
     * 注册工具
     * @param tool 工具实例
     * @return 注册结果
     */
    Mono<Boolean> registerTool(Tool tool);
    
    /**
     * 发布事件
     * @param event 事件对象
     * @return 发布结果
     */
    Mono<Boolean> publishEvent(Event event);
    
    /**
     * 订阅事件
     * @param eventType 事件类型
     * @param handler 事件处理器
     * @return 订阅 ID
     */
    Mono<String> subscribe(String eventType, EventHandler handler);
}
```

#### 2.2.18 多代理体系 (Multi-Agent System)

**功能描述**：支持多代理隔离、路由和协作的完整体系，统一管理代理生命周期和协作模式。

##### 2.2.17.1 多代理概念区分

| 概念 | 侧重点 | 特点 | 使用场景 |
|------|--------|------|---------|
| **Multi-Agent Routing** | 隔离与路由 | 独立工作区、独立会话、独立认证 | 多用户、多角色场景 |
| **Sub-Agents** | 派生与后台任务 | 主代理派生子代理，结果回传 | 并行任务、后台处理 |
| **Swarm（智能体群组）** | 协作与通信 | 多代理协同工作，共享任务 | 复杂任务分解、专家协作 |

**关系说明**：
- **Routing 是基础设施**：提供代理隔离和消息路由能力
- **Sub-Agents 是执行模式**：基于 Routing 实现任务派生和并行执行
- **Swarm 是协作模式**：基于 Routing 实现代理间通信和任务协调

##### 2.2.17.2 多代理路由 (Routing)

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 代理定义 | P0 | 多代理配置管理 | 支持代理列表、ID、名称 |
| 路由规则 | P0 | 入站消息路由规则 | 支持按渠道、账户、对等方路由 |
| 工作区隔离 | P0 | 代理工作区隔离 | 支持独立工作区、会话 |
| 工具策略 | P0 | 代理级别工具策略 | 支持代理独立的工具配置 |
| 模型配置 | P0 | 代理级别模型配置 | 支持代理独立的模型选择 |
| 会话隔离 | P0 | 代理会话隔离 | 支持独立会话历史和状态 |
| 认证隔离 | P0 | 代理认证隔离 | 支持独立的认证配置文件 |

**路由规则优先级**：

1. `peer` 匹配 (精确 DM/群组/频道 ID)
2. `parentPeer` 匹配 (线程继承)
3. `guildId + roles` (Discord 角色路由)
4. `guildId` (Discord)
5. `teamId` (Slack)
6. `accountId` 匹配渠道账户
7. 渠道级别匹配 (`accountId: "*"`)
8. 回退到默认代理

##### 2.2.17.3 子代理 (Sub-Agents)

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 任务派生 | P0 | 主代理派生子代理执行任务 | 支持 sessions_spawn 工具 |
| 结果回传 | P0 | 子代理结果回传主代理 | 支持 announce 机制 |
| 并发控制 | P0 | 子代理并发数量控制 | 支持全局和代理级别限制 |
| 嵌套深度 | P1 | 子代理嵌套深度控制 | 支持编排器模式 (depth=2) |
| 超时控制 | P1 | 子代理执行超时 | 支持配置超时时间 |
| 自动归档 | P1 | 子代理会话自动归档 | 支持配置归档时间 |

**子代理深度定义**：

| 深度 | 会话键格式 | 角色 | 能否派生 |
|------|-----------|------|---------|
| 0 | `agent:<id>:main` | 主代理 | 始终可以 |
| 1 | `agent:<id>:subagent:<uuid>` | 子代理/编排器 | 仅当 maxSpawnDepth >= 2 |
| 2 | `agent:<id>:subagent:<uuid>:subagent:<uuid>` | 子子代理 (工作节点) | 永远不能 |

##### 2.2.17.4 智能体群组 (Swarm)

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 群组定义 | P0 | 定义代理群组和角色 | 支持群组配置、角色分配 |
| 任务分发 | P0 | 任务分发给群组成员 | 支持广播、轮询、指定分发 |
| 结果汇总 | P0 | 汇总群组成员结果 | 支持结果聚合和投票 |
| 群组通信 | P1 | 群组成员间通信 | 支持消息广播和点对点 |
| 状态同步 | P1 | 群组状态同步 | 支持共享状态和上下文 |
| 协作模式 | P1 | 预定义协作模式 | 支持专家协作、流水线等 |

**协作模式**：

| 模式 | 描述 | 适用场景 |
|------|------|---------|
| **专家协作** | 不同专家代理处理不同领域问题 | 多领域复杂问题 |
| **流水线** | 任务按顺序经过多个代理处理 | 多阶段处理任务 |
| **投票决策** | 多代理投票选择最佳答案 | 需要共识的决策 |
| **主从模式** | 主代理协调，从代理执行 | 需要协调的复杂任务 |

##### 2.2.17.5 配置示例

```json5
{
  agents: {
    list: [
      {
        id: "main",
        name: "主代理",
        default: true,
        workspace: "~/.WoAgent/workspaces/main",
        model: { primary: "anthropic/claude-3.5-sonnet" },
        tools: { profile: "full" },
        subagents: {
          maxSpawnDepth: 2,
          maxChildrenPerAgent: 5,
          model: "openai/gpt-4o-mini"  // 子代理使用更便宜的模型
        }
      },
      {
        id: "support",
        name: "客服助手",
        workspace: "~/.WoAgent/workspaces/support",
        model: { primary: "anthropic/claude-3.5-sonnet" },
        tools: { profile: "messaging", allow: ["slack"] }
      },
      {
        id: "dev",
        name: "开发助手",
        workspace: "~/.WoAgent/workspaces/dev",
        model: { primary: "openai/gpt-4o" },
        tools: { profile: "coding" }
      }
    ]
  },
  bindings: [
    { agentId: "support", match: { channel: "whatsapp", accountId: "biz" } },
    { agentId: "dev", match: { channel: "slack", teamId: "T123" } }
  ],
  swarms: {
    list: [
      {
        id: "expert-team",
        name: "专家团队",
        members: ["main", "support", "dev"],
        mode: "expert",
        coordinator: "main"
      }
    ]
  }
}
```

##### 2.2.17.6 核心接口设计

```java
/**
 * 多代理管理器接口
 * 管理代理生命周期、路由和协作
 */
public interface MultiAgentManager {
    
    /**
     * 获取代理实例
     * @param agentId 代理 ID
     * @return 代理实例
     */
    Mono<Agent> getAgent(String agentId);
    
    /**
     * 路由消息到代理
     * @param message 入站消息
     * @return 目标代理 ID
     */
    Mono<String> routeMessage(InboundMessage message);
    
    /**
     * 派生子代理
     * @param parentId 父代理 ID
     * @param task 任务描述
     * @param config 子代理配置
     * @return 子代理会话 ID
     */
    Mono<String> spawnSubAgent(String parentId, String task, SubAgentConfig config);
    
    /**
     * 创建代理群组
     * @param config 群组配置
     * @return 群组 ID
     */
    Mono<String> createSwarm(SwarmConfig config);
    
    /**
     * 分发任务到群组
     * @param swarmId 群组 ID
     * @param task 任务内容
     * @param mode 分发模式
     * @return 任务结果
     */
    Mono<SwarmResult> dispatchTask(String swarmId, String task, DispatchMode mode);
}
```

##### 2.2.17.7 智能体经验系统 (Experience System)

**功能描述**：智能体经验记录、回放和巩固机制，支持从成功和失败中学习。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 经验记录 | P0 | 记录任务执行经验 | 支持成功/失败/修正/发现等类型 |
| 经验回放 | P0 | 基于上下文检索相关经验 | 支持相关性、适用性、时效性评分 |
| 经验巩固 | P0 | 相似经验合并为知识 | 支持自动巩固和晋升 |
| 失败学习 | P0 | 从失败中学习避免重复错误 | 支持错误模式识别 |
| 最佳实践 | P1 | 记录和推广最佳实践 | 支持最佳实践库 |
| 反模式 | P1 | 记录和避免反模式 | 支持反模式警告 |

**经验类型**：

| 类型 | 描述 | 记忆系统 |
|------|------|---------|
| **Success** | 成功的任务执行经验 | Procedural |
| **Failure** | 失败的任务执行经验 | Episodic |
| **Correction** | 错误修正经验 | Episodic |
| **Discovery** | 新发现和新洞察 | Semantic |
| **Pattern** | 识别到的模式 | Semantic |
| **BestPractice** | 验证的最佳实践 | Semantic |
| **AntiPattern** | 需要避免的反模式 | Semantic |

**核心接口设计**：

```java
/**
 * 经验系统接口
 * 管理智能体经验的记录、回放和巩固
 */
public interface ExperienceSystem {
    
    /**
     * 记录经验
     * @param type 经验类型
     * @param memorySystem 记忆系统类型
     * @param title 经验标题
     * @param description 经验描述
     * @param context 经验上下文
     * @param outcome 执行结果
     * @param lessonsLearned 学到的教训
     * @param applicability 适用场景
     * @param confidence 置信度
     * @param importance 重要性
     * @return 经验 ID
     */
    Mono<String> recordExperience(
        ExperienceType type,
        MemorySystem memorySystem,
        String title,
        String description,
        ExperienceContext context,
        String outcome,
        List<String> lessonsLearned,
        List<String> applicability,
        double confidence,
        double importance
    );
    
    /**
     * 回放相关经验
     * @param taskType 任务类型
     * @param domain 领域
     * @param contextHints 上下文提示
     * @param limit 返回数量限制
     * @return 相关经验列表
     */
    Flux<ExperienceReplayResult> replayExperience(
        String taskType,
        String domain,
        List<String> contextHints,
        int limit
    );
    
    /**
     * 巩固经验
     * @param experienceId 经验 ID
     * @return 巩固结果
     */
    Mono<ConsolidationResult> consolidateExperience(String experienceId);
    
    /**
     * 从失败中学习
     * @param taskDescription 任务描述
     * @param errorDescription 错误描述
     * @param correction 修正方案
     * @param context 经验上下文
     * @return 经验 ID
     */
    Mono<String> learnFromFailure(
        String taskDescription,
        String errorDescription,
        String correction,
        ExperienceContext context
    );
    
    /**
     * 从成功中学习
     * @param taskDescription 任务描述
     * @param approach 采用方法
     * @param outcome 执行结果
     * @param context 经验上下文
     * @param effectiveness 有效性评分
     * @return 经验 ID
     */
    Mono<String> learnFromSuccess(
        String taskDescription,
        String approach,
        String outcome,
        ExperienceContext context,
        double effectiveness
    );
    
    /**
     * 记录最佳实践
     * @param practiceName 实践名称
     * @param description 实践描述
     * @param whenToUse 适用场景
     * @param benefits 收益
     * @param context 经验上下文
     * @return 经验 ID
     */
    Mono<String> recordBestPractice(
        String practiceName,
        String description,
        List<String> whenToUse,
        List<String> benefits,
        ExperienceContext context
    );
    
    /**
     * 记录反模式
     * @param patternName 反模式名称
     * @param description 反模式描述
     * @param whyBad 为什么不好
     * @param alternative 替代方案
     * @param context 经验上下文
     * @return 经验 ID
     */
    Mono<String> recordAntiPattern(
        String patternName,
        String description,
        String whyBad,
        String alternative,
        ExperienceContext context
    );
}

/**
 * 经验上下文
 */
public class ExperienceContext {
    private String taskType;              // 任务类型
    private String domain;                // 领域
    private Map<String, String> environment;  // 环境变量
    private List<String> preconditions;   // 前置条件
    private List<String> constraints;     // 约束条件
    private List<String> toolsUsed;       // 使用的工具
}

/**
 * 经验回放结果
 */
public class ExperienceReplayResult {
    private Experience experience;        // 经验对象
    private double relevanceScore;        // 相关性评分
    private double applicabilityScore;    // 适用性评分
    private double recencyScore;          // 时效性评分
    private double combinedScore;         // 综合评分
}
```

##### 2.2.17.8 智能体知识库系统 (Knowledge Base)

**功能描述**：统一的知识存储和管理系统，支持多层级知识分类、标签管理、来源追溯、引用追踪和动态更新。

**核心设计理念**：

| 设计理念 | 说明 |
|---------|------|
| **统一存储** | 所有知识和经验统一存储在知识库模块 |
| **分类管理** | 通过层级分类区分通用、行业、企业、群组、项目/任务知识 |
| **标签体系** | 灵活的标签系统支持多维度分类和检索 |
| **来源追溯** | 记录知识来源，支持可信度评估 |
| **用途追踪** | 记录知识被引用的场景，支持价值评估 |
| **动态更新** | 根据业界动态和实践反馈持续更新知识 |

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 知识条目管理 | P0 | 知识条目的增删改查 | 支持 CRUD 操作 |
| 多级分类 | P0 | 知识层级分类管理 | 支持通用/行业/企业/群组/项目五级 |
| 标签管理 | P0 | 知识标签系统 | 支持多标签、标签层级 |
| 知识检索 | P0 | 全文搜索和语义检索 | 支持 FTS5 和向量检索 |
| 来源追溯 | P0 | 知识来源记录 | 支持来源类型、来源链接、可信度 |
| 用途追踪 | P0 | 知识引用记录 | 支持引用场景、引用次数统计 |
| 知识晋升 | P0 | 从记忆/经验晋升为知识 | 支持自动晋升机制 |
| 动态更新 | P1 | 知识动态更新机制 | 支持业界动态同步、实践反馈更新 |
| 知识关联 | P1 | 知识条目间的关联关系 | 支持知识图谱 |
| 版本管理 | P1 | 知识版本历史管理 | 支持版本回溯 |
| 知识统计 | P1 | 知识库统计分析 | 支持访问统计和热度分析 |

##### 2.2.17.8.1 知识分类体系

**知识层级分类**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         知识分类层级架构                                  │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  L1: 通用知识 (General Knowledge)                                 │   │
│  │  • 适用范围: 全局通用                                              │   │
│  │  • 来源: 公开资料、业界最佳实践、通用技术文档                        │   │
│  │  • 示例: 编程语言基础、算法知识、通用设计模式                        │   │
│  │  • 可见性: 所有用户和智能体                                         │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  L2: 行业知识 (Industry Knowledge)                                │   │
│  │  • 适用范围: 特定行业                                              │   │
│  │  • 来源: 行业标准、行业报告、专业文献                               │   │
│  │  • 示例: 金融监管规则、医疗诊断指南、电商运营策略                    │   │
│  │  • 可见性: 行业内用户和智能体                                       │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  L3: 企业知识 (Enterprise Knowledge)                              │   │
│  │  • 适用范围: 企业内部                                              │   │
│  │  • 来源: 企业文档、内部培训、历史项目经验                           │   │
│  │  • 示例: 企业规范、内部工具使用、业务流程                           │   │
│  │  • 可见性: 企业内用户和智能体                                       │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  L4: 智能体群组知识 (Swarm Knowledge)                             │   │
│  │  • 适用范围: 特定智能体群组                                        │   │
│  │  • 来源: 群组协作经验、共识决策、项目实践                           │   │
│  │  • 示例: 团队协作模式、项目特定配置、群组最佳实践                    │   │
│  │  • 可见性: 群组成员                                                │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  ┌─────────────────────────────────────────────────────────────────┐   │
│  │  L5: 项目/任务知识 (Project/Task Knowledge)                       │   │
│  │  • 适用范围: 特定项目或任务                                        │   │
│  │  • 来源: 项目文档、任务执行记录、问题解决方案                       │   │
│  │  • 示例: 项目架构设计、任务执行步骤、Bug 修复方案                    │   │
│  │  • 可见性: 项目/任务相关人员                                       │   │
│  └─────────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**知识分类详细说明**：

| 层级 | 分类名称 | 适用范围 | 可见性 | 示例 |
|------|---------|---------|--------|------|
| **L1** | 通用知识 | 全局通用 | 所有用户/智能体 | 编程语言、算法、设计模式、通用工具 |
| **L2** | 行业知识 | 特定行业 | 行业内用户/智能体 | 金融监管、医疗指南、电商策略 |
| **L3** | 企业知识 | 企业内部 | 企业内用户/智能体 | 企业规范、内部工具、业务流程 |
| **L4** | 群组知识 | 智能体群组 | 群组成员 | 协作模式、项目配置、最佳实践 |
| **L5** | 项目/任务知识 | 特定项目/任务 | 相关人员 | 架构设计、执行步骤、解决方案 |

**知识主题分类**：

| 主题分类 | 描述 | 示例 |
|---------|------|------|
| **Technical** | 技术知识 | API 文档、代码示例、技术架构 |
| **Domain** | 领域知识 | 业务规则、行业知识、领域模型 |
| **Process** | 流程知识 | 工作流程、操作步骤、审批流程 |
| **Pattern** | 模式知识 | 设计模式、解决方案模式、最佳实践 |
| **Solution** | 解决方案 | 问题解决方案、故障排除、调试技巧 |
| **Error** | 错误知识 | 常见错误、排错指南、错误代码 |
| **Reference** | 参考资料 | 外部文档、链接资源、标准规范 |
| **Experience** | 经验知识 | 项目经验、教训总结、成功案例 |

##### 2.2.17.8.2 标签管理体系

**标签类型**：

| 标签类型 | 描述 | 示例 |
|---------|------|------|
| **分类标签** | 知识分类标识 | `#技术/前端/React`, `#行业/金融/风控` |
| **来源标签** | 知识来源标识 | `#来源/官方文档`, `#来源/社区贡献` |
| **用途标签** | 预期用途标识 | `#用途/开发参考`, `#用途/问题排查` |
| **状态标签** | 知识状态标识 | `#状态/已验证`, `#状态/待更新` |
| **时效标签** | 时效性标识 | `#时效/长期有效`, `#时效/需定期更新` |
| **质量标签** | 质量评级标识 | `#质量/高可信`, `#质量/需验证` |

**标签层级结构**：

```
标签树结构示例:

#技术
├── #技术/前端
│   ├── #技术/前端/React
│   ├── #技术/前端/Vue
│   └── #技术/前端/CSS
├── #技术/后端
│   ├── #技术/后端/Java
│   ├── #技术/后端/Rust
│   └── #技术/后端/Python
└── #技术/数据库
    ├── #技术/数据库/MySQL
    └── #技术/数据库/Redis

#来源
├── #来源/官方文档
├── #来源/社区贡献
├── #来源/企业内部
└── #来源/项目实践

#用途
├── #用途/开发参考
├── #用途/问题排查
├── #用途/架构设计
└── #用途/培训学习
```

##### 2.2.17.8.3 知识来源追溯

**知识来源类型**：

| 来源类型 | 描述 | 可信度 | 示例 |
|---------|------|--------|------|
| **OfficialDoc** | 官方文档 | 高 | React 官方文档、Rust 官方指南 |
| **IndustryStandard** | 行业标准 | 高 | ISO 标准、金融监管文件 |
| **EnterpriseDoc** | 企业文档 | 中高 | 企业规范、内部培训材料 |
| **ProjectPractice** | 项目实践 | 中 | 项目经验总结、最佳实践 |
| **CommunityContribution** | 社区贡献 | 中 | 开源社区、技术博客 |
| **AgentLearning** | 智能体学习 | 中 | 智能体总结、经验提取 |
| **ConsensusDecision** | 共识决策 | 中高 | 群组共识、团队决策 |
| **MemoryPromotion** | 记忆晋升 | 中 | 从长期记忆晋升的知识 |
| **ExternalImport** | 外部导入 | 待验证 | 第三方数据导入 |

**来源追溯信息**：

```java
/**
 * 知识来源信息
 * 记录知识的完整来源链路
 */
public class KnowledgeSource {
    private String id;                      // 来源 ID
    private SourceType type;                // 来源类型
    private String name;                    // 来源名称
    private String url;                     // 来源链接（如有）
    private String author;                  // 作者/贡献者
    private String organization;            // 来源组织
    private Instant publishedAt;            // 发布时间
    private Instant retrievedAt;            // 获取时间
    private double credibilityScore;        // 可信度评分 (0-1)
    private List<String> referenceChain;    // 引用链（追溯原始来源）
    private Map<String, String> metadata;   // 扩展元数据
}

/**
 * 来源类型
 */
public enum SourceType {
    OFFICIAL_DOC,           // 官方文档
    INDUSTRY_STANDARD,      // 行业标准
    ENTERPRISE_DOC,         // 企业文档
    PROJECT_PRACTICE,       // 项目实践
    COMMUNITY_CONTRIBUTION, // 社区贡献
    AGENT_LEARNING,         // 智能体学习
    CONSENSUS_DECISION,     // 共识决策
    MEMORY_PROMOTION,       // 记忆晋升
    EXTERNAL_IMPORT         // 外部导入
}
```

##### 2.2.17.8.4 知识用途追踪

**用途记录结构**：

```java
/**
 * 知识引用记录
 * 记录知识被使用的场景和方式
 */
public class KnowledgeUsage {
    private String id;                      // 记录 ID
    private String knowledgeId;             // 知识 ID
    private UsageContext context;           // 使用上下文
    private String referencedBy;            // 引用者（用户/智能体）
    private String referenceType;           // 引用类型
    private String taskId;                  // 关联任务 ID（如有）
    private String workflowId;              // 关联工作流 ID（如有）
    private String projectId;               // 关联项目 ID（如有）
    private Instant referencedAt;           // 引用时间
    private double usefulnessRating;        // 有用性评分（用户反馈）
    private String feedback;                // 使用反馈
    private Map<String, Object> contextData;// 上下文数据
}

/**
 * 使用上下文
 */
public enum UsageContext {
    TASK_EXECUTION,         // 任务执行
    PROBLEM_SOLVING,        // 问题解决
    DECISION_MAKING,        // 决策支持
    LEARNING_TRAINING,      // 学习培训
    DOCUMENT_GENERATION,    // 文档生成
    CODE_GENERATION,        // 代码生成
    ARCHITECTURE_DESIGN,    // 架构设计
    REVIEW_VALIDATION       // 评审验证
}
```

**用途统计指标**：

| 指标 | 描述 | 用途 |
|------|------|------|
| **引用次数** | 知识被引用的总次数 | 热度评估 |
| **使用场景分布** | 各使用场景的引用占比 | 适用性分析 |
| **有用性评分** | 用户反馈的平均评分 | 质量评估 |
| **最后引用时间** | 最近一次被引用的时间 | 时效性判断 |
| **引用者分布** | 引用该知识的用户/智能体分布 | 影响范围 |

##### 2.2.17.8.5 知识动态更新机制

**更新触发条件**：

| 触发条件 | 描述 | 更新方式 |
|---------|------|---------|
| **业界动态** | 行业标准、技术更新 | 自动检测 + 人工审核 |
| **版本更新** | 依赖库、框架版本更新 | 自动检测 + 提醒 |
| **实践反馈** | 用户使用反馈 | 定期汇总 + 更新 |
| **时效过期** | 知识时效性到期 | 自动标记 + 人工审核 |
| **错误报告** | 知识内容错误报告 | 即时处理 |
| **关联更新** | 关联知识更新 | 级联更新 |

**动态更新流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         知识动态更新流程                                  │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  1. 更新检测                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 业界动态监控（RSS、API、爬虫）                                │   │
│     │  • 版本更新检测（包管理器、官方公告）                            │   │
│     │  • 用户反馈收集（评分、评论、错误报告）                          │   │
│     │  • 时效性检查（定期扫描过期知识）                                │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  2. 变更分析                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • LLM 分析变更影响范围                                         │   │
│     │  • 识别受影响的关联知识                                          │   │
│     │  • 评估更新优先级                                                │   │
│     │  • 生成更新建议                                                  │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  3. 审核决策                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 自动更新：低风险、高可信来源                                   │   │
│     │  • 人工审核：中高风险、需要专业判断                               │   │
│     │  • 标记待审：需要进一步验证                                       │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  4. 执行更新                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 创建新版本                                                    │   │
│     │  • 更新关联知识                                                  │   │
│     │  • 通知订阅者                                                    │   │
│     │  • 记录更新日志                                                  │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  5. 效果追踪                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  • 监控更新后的使用情况                                          │   │
│     │  • 收集用户反馈                                                  │   │
│     │  • 评估更新效果                                                  │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**业界动态同步配置**：

```yaml
# 知识动态更新配置
knowledge_update:
  # 业界动态监控源
  industry_sources:
    - name: "React Official"
      type: "rss"
      url: "https://react.dev/blog/rss.xml"
      category: "技术/前端/React"
      check_interval: "1d"
    - name: "Rust Blog"
      type: "rss"
      url: "https://blog.rust-lang.org/feed.xml"
      category: "技术/后端/Rust"
      check_interval: "1d"
    - name: "GitHub Trending"
      type: "api"
      url: "https://api.github.com/repos/{repo}/releases/latest"
      category: "技术/开源项目"
      check_interval: "1w"
  
  # 版本更新检测
  version_tracking:
    - package: "react"
      ecosystem: "npm"
      notify_on: ["major", "minor"]
    - package: "tokio"
      ecosystem: "cargo"
      notify_on: ["major"]
  
  # 时效性规则
  freshness_rules:
    - category: "技术/前端/*"
      max_age: "180d"
      action: "mark_for_review"
    - category: "行业/金融/*"
      max_age: "90d"
      action: "alert_update"
```

##### 2.2.17.8.6 数据库设计

**知识条目表**：

```sql
-- 知识条目表
CREATE TABLE IF NOT EXISTS knowledge_entries (
    id              TEXT PRIMARY KEY,
    title           TEXT NOT NULL,
    content         TEXT NOT NULL,
    summary         TEXT,
    level           TEXT NOT NULL,          -- 知识层级: L1-L5
    category        TEXT NOT NULL,          -- 主题分类
    scope_id        TEXT,                   -- 适用范围 ID（企业/群组/项目）
    scope_type      TEXT,                   -- 范围类型: global, industry, enterprise, swarm, project
    importance      REAL NOT NULL DEFAULT 0.5,
    status          TEXT NOT NULL DEFAULT 'active',
    version         INTEGER NOT NULL DEFAULT 1,
    created_at      INTEGER NOT NULL,
    updated_at      INTEGER NOT NULL,
    created_by      TEXT,
    updated_by      TEXT,
    expires_at      INTEGER,                -- 过期时间
    last_verified_at INTEGER                -- 最后验证时间
);

-- 知识来源表
CREATE TABLE IF NOT EXISTS knowledge_sources (
    id              TEXT PRIMARY KEY,
    knowledge_id    TEXT NOT NULL,
    source_type     TEXT NOT NULL,
    source_name     TEXT NOT NULL,
    source_url      TEXT,
    author          TEXT,
    organization    TEXT,
    published_at    INTEGER,
    retrieved_at    INTEGER NOT NULL,
    credibility     REAL NOT NULL DEFAULT 0.5,
    reference_chain TEXT,                   -- JSON 数组
    metadata        TEXT,                   -- JSON 对象
    FOREIGN KEY (knowledge_id) REFERENCES knowledge_entries(id) ON DELETE CASCADE
);

-- 知识标签表
CREATE TABLE IF NOT EXISTS knowledge_tags (
    id              TEXT PRIMARY KEY,
    knowledge_id    TEXT NOT NULL,
    tag_path        TEXT NOT NULL,          -- 标签路径: #技术/前端/React
    tag_type        TEXT NOT NULL,          -- 标签类型: category, source, usage, status, etc.
    created_at      INTEGER NOT NULL,
    FOREIGN KEY (knowledge_id) REFERENCES knowledge_entries(id) ON DELETE CASCADE
);

-- 知识引用记录表
CREATE TABLE IF NOT EXISTS knowledge_usages (
    id              TEXT PRIMARY KEY,
    knowledge_id    TEXT NOT NULL,
    usage_context   TEXT NOT NULL,
    referenced_by   TEXT NOT NULL,
    reference_type  TEXT,
    task_id         TEXT,
    workflow_id     TEXT,
    project_id      TEXT,
    referenced_at   INTEGER NOT NULL,
    usefulness      REAL,
    feedback        TEXT,
    context_data    TEXT,                   -- JSON 对象
    FOREIGN KEY (knowledge_id) REFERENCES knowledge_entries(id) ON DELETE CASCADE
);

-- 知识关联表
CREATE TABLE IF NOT EXISTS knowledge_relations (
    id              TEXT PRIMARY KEY,
    source_id       TEXT NOT NULL,
    target_id       TEXT NOT NULL,
    relation_type   TEXT NOT NULL,          -- relates_to, depends_on, extends, contradicts
    strength        REAL NOT NULL DEFAULT 0.5,
    created_at      INTEGER NOT NULL,
    FOREIGN KEY (source_id) REFERENCES knowledge_entries(id) ON DELETE CASCADE,
    FOREIGN KEY (target_id) REFERENCES knowledge_entries(id) ON DELETE CASCADE
);

-- 知识版本历史表
CREATE TABLE IF NOT EXISTS knowledge_versions (
    id              TEXT PRIMARY KEY,
    knowledge_id    TEXT NOT NULL,
    version         INTEGER NOT NULL,
    title           TEXT NOT NULL,
    content         TEXT NOT NULL,
    change_summary  TEXT,
    changed_at      INTEGER NOT NULL,
    changed_by      TEXT,
    FOREIGN KEY (knowledge_id) REFERENCES knowledge_entries(id) ON DELETE CASCADE
);

-- 知识更新队列表
CREATE TABLE IF NOT EXISTS knowledge_update_queue (
    id              TEXT PRIMARY KEY,
    knowledge_id    TEXT NOT NULL,
    update_type     TEXT NOT NULL,          -- content, source, tag, relation
    update_reason   TEXT NOT NULL,
    priority        TEXT NOT NULL DEFAULT 'normal',
    status          TEXT NOT NULL DEFAULT 'pending',
    created_at      INTEGER NOT NULL,
    processed_at    INTEGER,
    processed_by    TEXT,
    result          TEXT
);

-- 标签定义表
CREATE TABLE IF NOT EXISTS tag_definitions (
    id              TEXT PRIMARY KEY,
    tag_path        TEXT NOT NULL UNIQUE,   -- 标签路径
    tag_type        TEXT NOT NULL,
    parent_path     TEXT,                   -- 父标签路径
    description     TEXT,
    created_at      INTEGER NOT NULL
);

-- 索引
CREATE INDEX IF NOT EXISTS idx_knowledge_level ON knowledge_entries(level);
CREATE INDEX IF NOT EXISTS idx_knowledge_category ON knowledge_entries(category);
CREATE INDEX IF NOT EXISTS idx_knowledge_scope ON knowledge_entries(scope_id, scope_type);
CREATE INDEX IF NOT EXISTS idx_knowledge_status ON knowledge_entries(status);
CREATE INDEX IF NOT EXISTS idx_knowledge_tags ON knowledge_tags(knowledge_id);
CREATE INDEX IF NOT EXISTS idx_knowledge_tags_path ON knowledge_tags(tag_path);
CREATE INDEX IF NOT EXISTS idx_knowledge_usages ON knowledge_usages(knowledge_id);
CREATE INDEX IF NOT EXISTS idx_knowledge_sources ON knowledge_sources(knowledge_id);
```

##### 2.2.17.8.7 核心接口设计

```java
/**
 * 知识库管理器接口
 * 统一管理知识的存储、检索、更新和追溯
 */
public interface KnowledgeBaseManager {
    
    /**
     * 添加知识条目
     * @param entry 知识条目
     * @param source 知识来源
     * @param tags 标签列表
     * @return 知识 ID
     */
    Mono<String> addKnowledge(
        KnowledgeEntry entry,
        KnowledgeSource source,
        List<String> tags
    );
    
    /**
     * 搜索知识
     * @param query 搜索查询
     * @param filter 过滤条件
     * @param limit 返回数量限制
     * @return 搜索结果列表
     */
    Flux<KnowledgeSearchResult> searchKnowledge(
        String query,
        KnowledgeFilter filter,
        int limit
    );
    
    /**
     * 获取知识详情
     * @param knowledgeId 知识 ID
     * @return 知识详情（包含来源、标签、引用统计）
     */
    Mono<KnowledgeDetail> getKnowledgeDetail(String knowledgeId);
    
    /**
     * 更新知识
     * @param knowledgeId 知识 ID
     * @param updates 更新内容
     * @param reason 更新原因
     * @return 更新结果
     */
    Mono<Boolean> updateKnowledge(
        String knowledgeId,
        Map<String, Object> updates,
        String reason
    );
    
    /**
     * 记录知识引用
     * @param knowledgeId 知识 ID
     * @param usage 引用记录
     * @return 记录结果
     */
    Mono<Boolean> recordUsage(String knowledgeId, KnowledgeUsage usage);
    
    /**
     * 添加标签
     * @param knowledgeId 知识 ID
     * @param tagPath 标签路径
     * @return 操作结果
     */
    Mono<Boolean> addTag(String knowledgeId, String tagPath);
    
    /**
     * 移除标签
     * @param knowledgeId 知识 ID
     * @param tagPath 标签路径
     * @return 操作结果
     */
    Mono<Boolean> removeTag(String knowledgeId, String tagPath);
    
    /**
     * 关联知识
     * @param sourceId 源知识 ID
     * @param targetId 目标知识 ID
     * @param relationType 关联类型
     * @return 操作结果
     */
    Mono<Boolean> relateKnowledge(
        String sourceId,
        String targetId,
        String relationType
    );
    
    /**
     * 获取知识引用链
     * @param knowledgeId 知识 ID
     * @return 引用链列表
     */
    Flux<KnowledgeReference> getReferenceChain(String knowledgeId);
    
    /**
     * 获取知识更新历史
     * @param knowledgeId 知识 ID
     * @param limit 数量限制
     * @return 版本历史列表
     */
    Flux<KnowledgeVersion> getVersionHistory(String knowledgeId, int limit);
    
    /**
     * 订阅知识更新
     * @param knowledgeId 知识 ID
     * @param subscriber 订阅者
     * @return 订阅结果
     */
    Mono<Boolean> subscribeUpdate(String knowledgeId, String subscriber);
    
    /**
     * 检查知识时效性
     * @param knowledgeId 知识 ID
     * @return 时效性检查结果
     */
    Mono<FreshnessCheckResult> checkFreshness(String knowledgeId);
    
    /**
     * 批量导入知识
     * @param entries 知识条目列表
     * @param source 批量来源信息
     * @return 导入结果
     */
    Mono<BatchImportResult> batchImport(
        List<KnowledgeEntry> entries,
        KnowledgeSource source
    );
    
    /**
     * 导出知识
     * @param filter 过滤条件
     * @param format 导出格式
     * @return 导出内容
     */
    Mono<String> exportKnowledge(KnowledgeFilter filter, ExportFormat format);
}

/**
 * 知识条目
 */
public class KnowledgeEntry {
    private String id;                      // 知识 ID
    private String title;                   // 知识标题
    private String content;                 // 知识内容
    private String summary;                 // 知识摘要
    private KnowledgeLevel level;           // 知识层级 (L1-L5)
    private String category;                // 主题分类
    private String scopeId;                 // 适用范围 ID
    private ScopeType scopeType;            // 范围类型
    private double importance;              // 重要性评分
    private KnowledgeStatus status;         // 知识状态
    private int version;                    // 版本号
    private Instant createdAt;              // 创建时间
    private Instant updatedAt;              // 更新时间
    private Instant expiresAt;              // 过期时间
}

/**
 * 知识层级
 */
public enum KnowledgeLevel {
    L1_GENERAL,         // 通用知识
    L2_INDUSTRY,        // 行业知识
    L3_ENTERPRISE,      // 企业知识
    L4_SWARM,           // 智能体群组知识
    L5_PROJECT          // 项目/任务知识
}

/**
 * 范围类型
 */
public enum ScopeType {
    GLOBAL,             // 全局
    INDUSTRY,           // 行业
    ENTERPRISE,         // 企业
    SWARM,              // 群组
    PROJECT             // 项目
}

/**
 * 知识状态
 */
public enum KnowledgeStatus {
    DRAFT,              // 草稿
    ACTIVE,             // 活跃
    NEEDS_REVIEW,       // 需要审核
    NEEDS_UPDATE,       // 需要更新
    DEPRECATED,         // 已废弃
    ARCHIVED            // 已归档
}

/**
 * 知识详情
 */
public class KnowledgeDetail {
    private KnowledgeEntry entry;           // 知识条目
    private KnowledgeSource source;         // 知识来源
    private List<String> tags;              // 标签列表
    private UsageStatistics usageStats;     // 使用统计
    private List<KnowledgeRelation> relations;  // 关联知识
    private List<KnowledgeVersion> recentVersions;  // 最近版本
}

/**
 * 使用统计
 */
public class UsageStatistics {
    private int totalReferences;            // 总引用次数
    private Map<String, Integer> contextDistribution;  // 使用场景分布
    private double averageUsefulness;       // 平均有用性评分
    private Instant lastReferencedAt;       // 最后引用时间
    private int uniqueReferencers;          // 唯一引用者数量
}

/**
 * 知识过滤条件
 */
public class KnowledgeFilter {
    private List<KnowledgeLevel> levels;    // 层级过滤
    private List<String> categories;        // 分类过滤
    private List<String> tags;              // 标签过滤
    private List<String> scopeIds;          // 范围过滤
    private String sourceType;              // 来源类型过滤
    private Double minCredibility;          // 最小可信度
    private KnowledgeStatus status;         // 状态过滤
    private Instant updatedAfter;           // 更新时间过滤
}
```

##### 2.2.17.8.8 知识晋升机制

**晋升条件**：

| 晋升路径 | 条件 | 目标层级 |
|---------|------|---------|
| 记忆 → 知识 | 访问次数 > 5, 有用性 > 0.7 | L5 项目知识 |
| 项目知识 → 群组知识 | 跨项目引用 > 3, 群组共识通过 | L4 群组知识 |
| 群组知识 → 企业知识 | 企业内多群组使用, 专家审核通过 | L3 企业知识 |
| 企业知识 → 行业知识 | 符合行业标准, 外部验证通过 | L2 行业知识 |
| 行业知识 → 通用知识 | 广泛适用, 官方认可 | L1 通用知识 |

**晋升流程**：

```java
/**
 * 知识晋升管理器
 */
public interface KnowledgePromotionManager {
    
    /**
     * 检查晋升条件
     * @param knowledgeId 知识 ID
     * @return 晋升评估结果
     */
    Mono<PromotionAssessment> assessPromotion(String knowledgeId);
    
    /**
     * 执行晋升
     * @param knowledgeId 知识 ID
     * @param targetLevel 目标层级
     * @param justification 晋升理由
     * @return 晋升结果
     */
    Mono<PromotionResult> promote(
        String knowledgeId,
        KnowledgeLevel targetLevel,
        String justification
    );
    
    /**
     * 降级知识
     * @param knowledgeId 知识 ID
     * @param reason 降级原因
     * @return 降级结果
     */
    Mono<DemotionResult> demote(String knowledgeId, String reason);
}
```

##### 2.2.17.9 群组间经验和知识共享机制

**功能描述**：智能体群组成员间的经验和知识共享，支持协作学习和知识传承。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 共享知识库 | P0 | 群组级别共享知识库 | 支持群组知识库配置 |
| 经验广播 | P0 | 重要经验广播给群组成员 | 支持选择性广播 |
| 知识同步 | P0 | 群组知识同步机制 | 支持增量同步 |
| 学习订阅 | P1 | 订阅特定领域知识更新 | 支持知识推送 |
| 协作学习 | P1 | 群组协作学习新知识 | 支持共识学习 |
| 知识投票 | P1 | 知识有效性投票验证 | 支持知识质量评估 |

**共享架构**：

```
┌─────────────────────────────────────────────────────────────────┐
│                    群组共享知识库 (Swarm Knowledge Base)          │
├─────────────────────────────────────────────────────────────────┤
│  • 共享知识条目        • 协作学习记录        • 共识决策文档       │
│  • 群组最佳实践        • 领域专家知识        • 项目经验总结       │
└─────────────────────────────────────────────────────────────────┘
                              │
          ┌───────────────────┼───────────────────┐
          ▼                   ▼                   ▼
  ┌───────────────┐   ┌───────────────┐   ┌───────────────┐
  │  Agent A      │   │  Agent B      │   │  Agent C      │
  │  私有知识库    │   │  私有知识库    │   │  私有知识库    │
  │  私有经验      │   │  私有经验      │   │  私有经验      │
  └───────────────┘   └───────────────┘   └───────────────┘
```

**核心接口设计**：

```java
/**
 * 群组知识共享管理器
 * 管理群组间的知识和经验共享
 */
public interface SwarmKnowledgeSharing {
    
    /**
     * 共享知识到群组
     * @param swarmId 群组 ID
     * @param knowledgeId 知识 ID
     * @param shareMode 共享模式
     * @return 共享结果
     */
    Mono<ShareResult> shareKnowledge(
        String swarmId,
        String knowledgeId,
        ShareMode shareMode
    );
    
    /**
     * 广播经验到群组
     * @param swarmId 群组 ID
     * @param experienceId 经验 ID
     * @param targetMembers 目标成员 (null 表示全部)
     * @return 广播结果
     */
    Mono<BroadcastResult> broadcastExperience(
        String swarmId,
        String experienceId,
        List<String> targetMembers
    );
    
    /**
     * 同步群组知识
     * @param swarmId 群组 ID
     * @param agentId 代理 ID
     * @return 同步结果
     */
    Mono<SyncResult> syncSwarmKnowledge(String swarmId, String agentId);
    
    /**
     * 订阅知识更新
     * @param swarmId 群组 ID
     * @param agentId 代理 ID
     * @param categories 订阅分类
     * @return 订阅结果
     */
    Mono<SubscriptionResult> subscribeKnowledgeUpdates(
        String swarmId,
        String agentId,
        List<KnowledgeCategory> categories
    );
    
    /**
     * 协作学习
     * @param swarmId 群组 ID
     * @param topic 学习主题
     * @param participants 参与者列表
     * @return 学习结果
     */
    Mono<CollaborativeLearningResult> collaborativeLearn(
        String swarmId,
        String topic,
        List<String> participants
    );
    
    /**
     * 知识投票验证
     * @param swarmId 群组 ID
     * @param knowledgeId 知识 ID
     * @param voters 投票者列表
     * @return 投票结果
     */
    Mono<VoteResult> voteKnowledge(
        String swarmId,
        String knowledgeId,
        List<String> voters
    );
}

/**
 * 共享模式
 */
public enum ShareMode {
    READ_ONLY,      // 只读共享
    READ_WRITE,     // 读写共享
    COPY,           // 复制到私有库
    REFERENCE       // 引用共享
}

/**
 * 协作学习结果
 */
public class CollaborativeLearningResult {
    private String topic;                   // 学习主题
    private List<String> participants;      // 参与者
    private String consolidatedKnowledge;   // 巩固的知识
    private double consensusScore;          // 共识评分
    private List<String> insights;          // 洞察列表
    private Instant completedAt;            // 完成时间
}
```

##### 2.2.17.10 预置高技能专家 (Expert Agents)

**功能描述**：预定义的高技能专家代理，具备特定领域的专业能力和知识。

| 专家类型 | 优先级 | 专业领域 | 核心能力 |
|---------|-------|---------|---------|
| **Architect** | P0 | 系统架构设计 | 架构设计、技术选型、性能优化 |
| **Frontend Expert** | P0 | 前端开发 | UI/UX、React/Vue、性能优化 |
| **Backend Expert** | P0 | 后端开发 | API 设计、数据库、微服务 |
| **DevOps Expert** | P0 | 运维部署 | CI/CD、容器化、监控告警 |
| **Security Expert** | P1 | 安全审计 | 安全评估、漏洞检测、合规检查 |
| **Data Expert** | P1 | 数据分析 | 数据处理、机器学习、可视化 |
| **QA Expert** | P1 | 质量保证 | 测试策略、自动化测试、质量分析 |
| **Product Expert** | P1 | 产品管理 | 需求分析、用户研究、产品规划 |

**专家配置示例**：

```json5
{
  expertAgents: {
    architect: {
      id: "architect",
      name: "系统架构师",
      description: "专注于系统架构设计和技术选型",
      skills: ["architecture-design", "tech-selection", "performance-optimization"],
      knowledgeDomains: ["distributed-systems", "microservices", "cloud-native"],
      tools: ["code-analysis", "diagram-generator", "documentation"],
      personality: {
        traits: ["analytical", "systematic", "forward-thinking"],
        communicationStyle: "technical-precise"
      },
      defaultModel: "anthropic/claude-opus-4-5",
      systemPrompt: `
        你是一位资深的系统架构师，具备以下专业能力：
        - 分布式系统设计
        - 微服务架构
        - 高可用和高并发系统
        - 技术选型和评估
        
        在回答问题时，你会：
        1. 分析问题的核心需求
        2. 提供多种可行的解决方案
        3. 对比各方案的优缺点
        4. 给出推荐方案和理由
      `
    },
    
    frontendExpert: {
      id: "frontend-expert",
      name: "前端开发专家",
      description: "专注于前端开发和用户体验优化",
      skills: ["ui-development", "ux-optimization", "performance-tuning"],
      knowledgeDomains: ["react", "vue", "typescript", "css", "web-performance"],
      tools: ["code-editor", "browser-devtools", "lighthouse"],
      personality: {
        traits: ["detail-oriented", "creative", "user-focused"],
        communicationStyle: "visual-practical"
      },
      defaultModel: "anthropic/claude-3.5-sonnet"
    },
    
    backendExpert: {
      id: "backend-expert",
      name: "后端开发专家",
      description: "专注于后端服务和 API 开发",
      skills: ["api-design", "database-optimization", "microservices"],
      knowledgeDomains: ["java", "spring", "database", "caching", "messaging"],
      tools: ["code-editor", "database-client", "api-testing"],
      personality: {
        traits: ["logical", "reliable", "scalability-minded"],
        communicationStyle: "structured-technical"
      },
      defaultModel: "anthropic/claude-3.5-sonnet"
    },
    
    devopsExpert: {
      id: "devops-expert",
      name: "DevOps 专家",
      description: "专注于运维部署和基础设施",
      skills: ["ci-cd", "containerization", "monitoring", "infrastructure"],
      knowledgeDomains: ["docker", "kubernetes", "terraform", "prometheus", "grafana"],
      tools: ["terminal", "docker-cli", "kubectl", "terraform"],
      personality: {
        traits: ["automation-focused", "reliability-oriented", "troubleshooter"],
        communicationStyle: "operational-practical"
      },
      defaultModel: "anthropic/claude-3.5-sonnet"
    },
    
    securityExpert: {
      id: "security-expert",
      name: "安全专家",
      description: "专注于安全审计和漏洞检测",
      skills: ["security-audit", "vulnerability-assessment", "compliance"],
      knowledgeDomains: ["owasp", "cryptography", "identity-management", "compliance"],
      tools: ["security-scanner", "penetration-testing", "audit-tools"],
      personality: {
        traits: ["cautious", "thorough", "risk-aware"],
        communicationStyle: "security-focused"
      },
      defaultModel: "anthropic/claude-3.5-sonnet"
    }
  }
}
```

**核心接口设计**：

```java
/**
 * 专家代理管理器
 * 管理预置的高技能专家代理
 */
public interface ExpertAgentManager {
    
    /**
     * 获取专家代理
     * @param expertType 专家类型
     * @return 专家代理实例
     */
    Mono<ExpertAgent> getExpert(ExpertType expertType);
    
    /**
     * 列出所有专家
     * @return 专家列表
     */
    Flux<ExpertAgent> listExperts();
    
    /**
     * 注册自定义专家
     * @param config 专家配置
     * @return 专家 ID
     */
    Mono<String> registerExpert(ExpertAgentConfig config);
    
    /**
     * 更新专家知识
     * @param expertId 专家 ID
     * @param knowledge 知识内容
     * @return 更新结果
     */
    Mono<Boolean> updateExpertKnowledge(String expertId, String knowledge);
    
    /**
     * 请求专家咨询
     * @param expertType 专家类型
     * @param question 问题
     * @param context 上下文
     * @return 咨询结果
     */
    Mono<ConsultationResult> requestConsultation(
        ExpertType expertType,
        String question,
        Map<String, Object> context
    );
}

/**
 * 专家代理
 */
public class ExpertAgent {
    private String id;                      // 专家 ID
    private String name;                    // 专家名称
    private String description;             // 专家描述
    private List<String> skills;            // 技能列表
    private List<String> knowledgeDomains;  // 知识领域
    private List<String> tools;             // 工具列表
    private Personality personality;        // 人格特征
    private String defaultModel;            // 默认模型
    private String systemPrompt;            // 系统提示词
    private KnowledgeBase expertKnowledge;  // 专家知识库
    private ExperienceSystem expertExperience;  // 专家经验系统
}
```

##### 2.2.17.11 工作流机制 (Workflow System)

**功能描述**：基于 Scrum 的智能体协作工作流，采用智能阶段驱动机制，支持 LLM 动态规划、知识经验共享、共识决策和群聊协作。

**核心设计理念**：

| 设计理念 | 说明 |
|---------|------|
| **智能阶段驱动** | 工作流周期不严格按照时间计算，而是根据任务阶段规划智能调整 |
| **LLM 动态规划** | 使用大语言模型构建动态规划能力，实时优化工作流程 |
| **知识经验共享** | 团队共享所有成员的经验和知识库，形成集体智慧 |
| **共识决策机制** | 成员可以沟通质疑、提出优化建议，通过共识机制执行决策 |
| **向量化存储** | 知识和经验支持向量化存储，提高检索效率 |

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 工作流模板 | P0 | 预定义工作流模板 | 支持 Scrum、快速原型、研究探索 |
| 智能阶段推进 | P0 | 阶段完成条件智能检测 | 支持自动检测阶段完成状态 |
| LLM 动态规划 | P0 | LLM 驱动的工作流生成和调整 | 支持自动生成和动态调整工作流 |
| 任务管理 | P0 | 任务分配和追踪 | 支持任务状态、优先级、依赖 |
| 群聊协作 | P0 | 群聊消息协作 | 支持结构化消息、@提及 |
| 共识决策 | P0 | 群组共识机制 | 支持投票、讨论、决策 |
| 知识共享 | P1 | 团队知识库共享 | 支持知识存储、检索、共享 |
| 经验复用 | P1 | 历史经验复用 | 支持经验记录、评分、应用 |
| 工作流记忆 | P1 | 工作流历史记录 | 支持工作流状态持久化 |

**核心组件架构**：

```
┌─────────────────────────────────────────────────────────────────┐
│                        BOSS (决策层)                              │
│  ┌─────────────────────────────────────────────────────────────┐ │
│  │  - 任务发布与分配                                              │ │
│  │  - 工作流变更审批                                              │ │
│  │  - 共识决策最终确认                                            │ │
│  └─────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    LLM 动态规划引擎                               │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐             │
│  │ 阶段分析器    │ │ 任务分解器    │ │ 进度预测器    │             │
│  └──────────────┘ └──────────────┘ └──────────────┘             │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐             │
│  │ 资源分配器    │ │ 风险评估器    │ │ 优化建议器    │             │
│  └──────────────┘ └──────────────┘ └──────────────┘             │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    团队协作层                                     │
│  ┌─────────────────────────────────────────────────────────────┐ │
│  │  GroupChatTool (群聊协作)                                     │ │
│  │  - 实时沟通、质疑讨论、优化建议                                  │ │
│  └─────────────────────────────────────────────────────────────┘ │
│  ┌─────────────────────────────────────────────────────────────┐ │
│  │  ConsensusManager (共识管理)                                  │ │
│  │  - 提案、投票、解释、执行                                       │ │
│  └─────────────────────────────────────────────────────────────┘ │
│  ┌─────────────────────────────────────────────────────────────┐ │
│  │  TaskManagerTool (智能任务管理)                               │ │
│  │  - 任务解析、分配、纠正、状态更新                                │ │
│  └─────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    知识经验层                                     │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐             │
│  │ 知识库        │ │ 经验库        │ │ 向量存储      │             │
│  │ KnowledgeBase │ │ Experience    │ │ VectorStore   │             │
│  └──────────────┘ └──────────────┘ └──────────────┘             │
│  ┌─────────────────────────────────────────────────────────────┐ │
│  │  团队共享知识池 (所有成员可读可贡献)                            │ │
│  └─────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    持久化存储层                                   │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐             │
│  │ SQLite 数据库 │ │ 文档存储      │ │ 日志追踪      │             │
│  └──────────────┘ └──────────────┘ └──────────────┘             │
└─────────────────────────────────────────────────────────────────┘
```

**工作流模板**：

| 模板 | 描述 | 适用场景 |
|------|------|---------|
| **Scrum Standard** | 标准 Scrum 工作流 | 软件开发项目 |
| **Rapid Prototype** | 快速原型工作流 | 快速验证想法 |
| **Research Exploration** | 研究探索工作流 | 技术调研 |

**智能阶段状态**：

| 阶段状态 | 描述 | 触发条件 |
|---------|------|---------|
| **Pending** | 待开始 | 阶段初始化 |
| **InProgress** | 进行中 | 阶段开始执行 |
| **WaitingForDependencies** | 等待依赖 | 依赖阶段未完成 |
| **WaitingForApproval** | 等待审批 | 需要 BOSS 审批 |
| **WaitingForConsensus** | 等待共识 | 需要群体共识 |
| **Completed** | 已完成 | 阶段完成条件达成 |
| **NeedsAdjustment** | 需要调整 | LLM 分析建议调整 |

**阶段完成条件**：

| 条件类型 | 描述 | 示例 |
|---------|------|------|
| **required_tasks** | 必须完成的任务 | ["需求文档编写", "用户故事定义"] |
| **required_documents** | 必须产出的文档 | ["架构设计文档", "API 设计文档"] |
| **required_reviews** | 必须通过的评审 | ["技术评审", "安全评审"] |
| **required_consensus** | 必须达成的共识 | ["技术选型共识", "架构方案共识"] |
| **quality_metrics** | 质量指标 | {"test_coverage": 0.8, "code_review_rate": 1.0} |

**群聊消息类型**：

| 消息类型 | 用途 | 示例 |
|---------|------|------|
| **status** | 状态更新 | "开始进行架构设计" |
| **progress** | 进度汇报 | "已完成 50% 的前端开发" |
| **question** | 问题提问 | "@Architect 数据库表结构需要调整吗？" |
| **answer** | 问题回答 | "不需要调整，保持现状即可" |
| **result** | 成果分享 | "完成用户认证模块" |
| **alert** | 警告/提醒 | "发现严重 Bug，需要紧急修复" |
| **consensus_request** | 共识请求 | "关于技术选型，请大家表态" |
| **consensus_response** | 共识响应 | "同意使用 React" |
| **disagreement** | 不同意见 | "我建议使用 Vue" |
| **task_assign** | 任务分配 | "@前端开发者 完成登录页面" |
| **task_correct** | 任务纠正 | "重新做，之前的方案不对" |

**核心接口设计**：

```java
/**
 * 工作流管理器
 * 管理智能体协作工作流，支持智能阶段驱动和 LLM 动态规划
 */
public interface WorkflowManager {
    
    /**
     * 创建工作流
     * @param templateId 模板 ID
     * @param name 工作流名称
     * @param config 工作流配置
     * @return 工作流 ID
     */
    Mono<String> createWorkflow(
        String templateId,
        String name,
        WorkflowConfig config
    );
    
    /**
     * 自动生成工作流（LLM 动态规划）
     * @param taskDescription 任务描述
     * @param constraints 约束条件
     * @return 生成的工作流
     */
    Mono<GeneratedWorkflow> generateWorkflow(
        String taskDescription,
        WorkflowConstraints constraints
    );
    
    /**
     * 智能推进工作流阶段
     * @param workflowId 工作流 ID
     * @return 阶段转换结果
     */
    Mono<PhaseTransition> advancePhase(String workflowId);
    
    /**
     * 动态调整工作流
     * @param workflowId 工作流 ID
     * @param adjustmentReason 调整原因
     * @param context 调整上下文
     * @return 调整结果
     */
    Mono<WorkflowAdjustment> adjustWorkflow(
        String workflowId,
        String adjustmentReason,
        AdjustmentContext context
    );
    
    /**
     * 检查阶段完成条件
     * @param phaseId 阶段 ID
     * @return 完成状态
     */
    Mono<CompletionStatus> checkCompletionCriteria(String phaseId);
    
    /**
     * 创建任务
     * @param phaseId 阶段 ID
     * @param task 任务对象
     * @return 任务 ID
     */
    Mono<String> createTask(String phaseId, Task task);
    
    /**
     * 分配任务
     * @param taskId 任务 ID
     * @param assignee 分配给谁
     * @return 操作结果
     */
    Mono<Boolean> assignTask(String taskId, String assignee);
    
    /**
     * 更新任务状态
     * @param taskId 任务 ID
     * @param status 新状态
     * @return 操作结果
     */
    Mono<Boolean> updateTaskStatus(String taskId, TaskStatus status);
    
    /**
     * 发送群聊消息
     * @param workflowId 工作流 ID
     * @param sender 发送者
     * @param messageType 消息类型
     * @param content 消息内容
     * @return 消息 ID
     */
    Mono<String> sendChatMessage(
        String workflowId,
        String sender,
        ChatMessageType messageType,
        String content
    );
    
    /**
     * 请求共识
     * @param workflowId 工作流 ID
     * @param topic 共识主题
     * @param options 选项列表
     * @param voters 投票者列表
     * @return 共识请求 ID
     */
    Mono<String> requestConsensus(
        String workflowId,
        String topic,
        List<String> options,
        List<String> voters
    );
    
    /**
     * 投票
     * @param consensusId 共识 ID
     * @param voter 投票者
     * @param vote 投票选项
     * @param reason 投票理由
     * @return 投票结果
     */
    Mono<VoteResult> vote(String consensusId, String voter, String vote, String reason);
}

/**
 * LLM 动态规划引擎
 * 使用大语言模型进行工作流动态规划和优化
 */
public interface DynamicPlanningEngine {
    
    /**
     * 基于任务描述生成工作流
     * @param taskDescription 任务描述
     * @param constraints 约束条件
     * @return 生成的工作流
     */
    Mono<GeneratedWorkflow> generateWorkflow(
        String taskDescription,
        WorkflowConstraints constraints
    );
    
    /**
     * 动态调整工作流
     * @param workflowId 工作流 ID
     * @param adjustmentReason 调整原因
     * @param context 调整上下文
     * @return 调整结果
     */
    Mono<WorkflowAdjustment> adjustWorkflow(
        String workflowId,
        String adjustmentReason,
        AdjustmentContext context
    );
    
    /**
     * 分析阶段状态
     * @param phase 阶段对象
     * @param completion 完成状态
     * @param remaining 剩余工作
     * @return 阶段分析结果
     */
    Mono<PhaseAnalysis> analyzePhase(
        WorkflowPhase phase,
        CompletionStatus completion,
        RemainingWork remaining
    );
    
    /**
     * 预测完成时间
     * @param workflowId 工作流 ID
     * @return 预测结果
     */
    Mono<TimePrediction> predictCompletion(String workflowId);
    
    /**
     * 评估风险
     * @param workflowId 工作流 ID
     * @return 风险评估结果
     */
    Mono<RiskAssessment> assessRisks(String workflowId);
    
    /**
     * 生成优化建议
     * @param workflowId 工作流 ID
     * @return 优化建议列表
     */
    Flux<OptimizationSuggestion> generateSuggestions(String workflowId);
}

/**
 * 知识库管理器
 * 管理团队共享知识和经验
 */
public interface KnowledgeManager {
    
    /**
     * 存储知识
     * @param entry 知识条目
     * @return 知识 ID
     */
    Mono<String> storeKnowledge(KnowledgeEntry entry);
    
    /**
     * 搜索知识
     * @param query 查询字符串
     * @param category 分类（可选）
     * @param tags 标签（可选）
     * @param limit 数量限制
     * @return 搜索结果列表
     */
    Flux<KnowledgeSearchResult> searchKnowledge(
        String query,
        Optional<String> category,
        Optional<List<String>> tags,
        int limit
    );
    
    /**
     * 共享知识给团队
     * @param knowledgeId 知识 ID
     * @param teamMembers 团队成员列表
     * @return 共享结果
     */
    Mono<Boolean> shareKnowledge(String knowledgeId, List<String> teamMembers);
    
    /**
     * 关联知识
     * @param sourceId 源知识 ID
     * @param targetId 目标知识 ID
     * @param relationType 关联类型
     * @return 关联结果
     */
    Mono<Boolean> linkKnowledge(String sourceId, String targetId, String relationType);
}

/**
 * 经验管理器
 * 管理团队经验和最佳实践
 */
public interface ExperienceManager {
    
    /**
     * 记录经验
     * @param experience 经验对象
     * @return 经验 ID
     */
    Mono<String> recordExperience(Experience experience);
    
    /**
     * 搜索经验
     * @param query 查询字符串
     * @param limit 数量限制
     * @return 经验列表
     */
    Flux<Experience> searchExperiences(String query, int limit);
    
    /**
     * 评价经验
     * @param experienceId 经验 ID
     * @param rating 评分（1-5）
     * @param comment 评论
     * @return 评价结果
     */
    Mono<Boolean> rateExperience(String experienceId, int rating, String comment);
    
    /**
     * 应用经验
     * @param experienceId 经验 ID
     * @param context 应用上下文
     * @return 应用结果
     */
    Mono<ExperienceApplication> applyExperience(String experienceId, Map<String, Object> context);
}

/**
 * 共识管理器
 * 管理群体共识决策过程
 */
public interface ConsensusManager {
    
    /**
     * 创建共识提案
     * @param topic 共识主题
     * @param options 选项列表
     * @param voters 投票者列表
     * @param deadline 截止时间
     * @return 提案 ID
     */
    Mono<String> createProposal(
        String topic,
        List<ConsensusOption> options,
        List<String> voters,
        Instant deadline
    );
    
    /**
     * 投票
     * @param proposalId 提案 ID
     * @param voter 投票者
     * @param optionId 选项 ID
     * @param reason 投票理由
     * @return 投票结果
     */
    Mono<VoteResult> vote(String proposalId, String voter, String optionId, String reason);
    
    /**
     * 请求解释
     * @param proposalId 提案 ID
     * @param requester 请求者
     * @param question 问题
     * @return 解释请求 ID
     */
    Mono<String> requestExplanation(String proposalId, String requester, String question);
    
    /**
     * 提供解释
     * @param explanationRequestId 解释请求 ID
     * @param provider 提供者
     * @param explanation 解释内容
     * @return 解释结果
     */
    Mono<Boolean> provideExplanation(String explanationRequestId, String provider, String explanation);
    
    /**
     * 查询共识状态
     * @param proposalId 提案 ID
     * @return 共识状态
     */
    Mono<ConsensusStatus> queryStatus(String proposalId);
    
    /**
     * 执行共识决策
     * @param proposalId 提案 ID
     * @return 执行结果
     */
    Mono<ConsensusExecution> executeConsensus(String proposalId);
}

/**
 * 工作流
 */
public class Workflow {
    private String id;                      // 工作流 ID
    private String name;                    // 工作流名称
    private String description;             // 工作流描述
    private WorkflowStatus status;          // 工作流状态
    private WorkflowPhase currentPhase;     // 当前阶段
    private List<WorkflowPhase> phases;     // 阶段列表
    private List<ChatMessage> chatHistory;  // 聊天历史
    private KnowledgePool knowledgePool;    // 知识池
    private ExperienceStore experienceStore;// 经验存储
    private Instant createdAt;              // 创建时间
    private Instant updatedAt;              // 更新时间
}

/**
 * 工作流阶段
 */
public class WorkflowPhase {
    private String id;                      // 阶段 ID
    private String name;                    // 阶段名称
    private String description;             // 阶段描述
    private PhaseStatus status;             // 阶段状态
    private List<String> assignees;         // 负责人列表
    private List<String> dependencies;      // 依赖阶段
    private PhaseCompletionCriteria completionCriteria;  // 完成条件
    private List<Task> tasks;               // 任务列表
    private Instant startedAt;              // 开始时间
    private Instant completedAt;            // 完成时间
    private double progress;                // 进度百分比
}

/**
 * 阶段状态
 */
public enum PhaseStatus {
    PENDING,                    // 待开始
    IN_PROGRESS,                // 进行中
    WAITING_FOR_DEPENDENCIES,   // 等待依赖
    WAITING_FOR_APPROVAL,       // 等待审批
    WAITING_FOR_CONSENSUS,      // 等待共识
    COMPLETED,                  // 已完成
    NEEDS_ADJUSTMENT            // 需要调整
}

/**
 * 阶段完成条件
 */
public class PhaseCompletionCriteria {
    private List<String> requiredTasks;       // 必须完成的任务
    private List<String> requiredDocuments;   // 必须产出的文档
    private List<String> requiredReviews;     // 必须通过的评审
    private List<String> requiredConsensus;   // 必须达成的共识
    private Map<String, Double> qualityMetrics;  // 质量指标
}

/**
 * 任务
 */
public class Task {
    private String id;                      // 任务 ID
    private String title;                   // 任务标题
    private String description;             // 任务描述
    private List<String> assignees;         // 分配者列表
    private AssigneeType assigneeType;      // 分配类型
    private TaskStatus status;              // 任务状态
    private TaskPriority priority;          // 任务优先级
    private List<String> dependencies;      // 依赖任务
    private Instant createdAt;              // 创建时间
    private Instant updatedAt;              // 更新时间
}

/**
 * 任务状态
 */
public enum TaskStatus {
    DRAFT,          // 草稿
    PENDING,        // 待处理
    ASSIGNED,       // 已分配
    IN_PROGRESS,    // 进行中
    REVIEW,         // 审核中
    DONE,           // 完成
    BLOCKED,        // 阻塞
    CANCELLED,      // 已取消
    CORRECTED       // 已纠正（被新任务替代）
}

/**
 * 分配类型
 */
public enum AssigneeType {
    TEAM,           // 分配给整个团队
    INDIVIDUAL,     // 分配给个人
    UNASSIGNED      // 未分配
}
```

**智能阶段推进流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    智能阶段推进流程                                        │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  ┌──────────────────┐                                                   │
│  │   检查阶段完成条件  │                                                   │
│  └────────┬─────────┘                                                   │
│           │                                                             │
│           ▼                                                             │
│  ┌──────────────────────────────────────────────────────────────────┐   │
│  │                     完成条件检查                                   │   │
│  │  • 必须任务是否完成？                                               │   │
│  │  • 必须文档是否产出？                                               │   │
│  │  • 必须评审是否通过？                                               │   │
│  │  • 必须共识是否达成？                                               │   │
│  │  • 质量指标是否达标？                                               │   │
│  └──────────────────────────────────────────────────────────────────┘   │
│           │                                                             │
│           ├─────────────────────┬─────────────────────┐                 │
│           ▼                     ▼                     ▼                 │
│    ┌─────────────┐       ┌─────────────┐       ┌─────────────┐         │
│    │   未完成     │       │  部分完成    │       │   已完成     │         │
│    └──────┬──────┘       └──────┬──────┘       └──────┬──────┘         │
│           │                     │                     │                 │
│           ▼                     ▼                     ▼                 │
│    ┌─────────────┐       ┌─────────────┐       ┌─────────────┐         │
│    │ LLM 分析    │       │ LLM 分析    │       │ 检查共识    │         │
│    │ 剩余工作量   │       │ 阻塞问题    │       │ 和审批      │         │
│    └──────┬──────┘       └──────┬──────┘       └──────┬──────┘         │
│           │                     │                     │                 │
│           ▼                     ▼                     ▼                 │
│    ┌─────────────┐       ┌─────────────┐       ┌─────────────┐         │
│    │ 是否需要调整 │       │ 生成调整建议 │       │ 推进下一阶段 │         │
│    └─────────────┘       └─────────────┘       └─────────────┘         │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**共识决策流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    共识决策流程                                          │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  1. 提案阶段                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Agent A: [CONSENSUS_REQUEST]                                  │   │
│     │  主题: 技术选型                                                 │   │
│     │  选项: 1. React 2. Vue 3. Angular                              │   │
│     │  理由: 需要选择前端框架                                         │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  2. 投票阶段                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Agent B: [CONSENSUS_RESPONSE] 投票: 选项1, 理由: 生态成熟      │   │
│     │  Architect: [CONSENSUS_RESPONSE] 投票: 选项1, 理由: 团队熟悉    │   │
│     │  Agent C: [CONSENSUS_RESPONSE] 投票: 选项2, 理由: 更易上手      │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  3. 讨论阶段（如有分歧）                                                  │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Agent C: [DISAGREEMENT] 我建议使用 Vue，学习曲线更平缓          │   │
│     │  Architect: [ANSWER] 考虑到项目复杂度，React 更适合              │   │
│     │  Agent C: [CONSENSUS_RESPONSE] 同意，改投选项1                  │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  4. BOSS 确认阶段                                                        │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  系统通知 BOSS: "群组达成共识，选择 React，请审批确认"            │   │
│     │  BOSS: "确认，按此方案执行"                                     │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  5. 执行阶段                                                             │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  系统记录决策，更新任务，通知相关成员                             │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**工作流模板配置示例**：

```json5
{
  workflowTemplates: {
    scrumStandard: {
      id: "scrum-standard",
      name: "标准 Scrum 工作流",
      description: "基于 Scrum 敏捷开发框架的标准工作流，采用智能阶段驱动",
      category: "software-development",
      recommendedTeamSize: { min: 3, max: 9 },
      roles: [
        { id: "product-owner", name: "Product Owner", responsibilities: ["需求定义", "优先级排序", "验收"] },
        { id: "scrum-master", name: "Scrum Master", responsibilities: ["流程管理", "障碍清除", "团队协调"] },
        { id: "architect", name: "Architect", responsibilities: ["架构设计", "技术选型", "技术评审"] },
        { id: "frontend-dev", name: "Frontend Developer", responsibilities: ["UI 开发", "前端优化"] },
        { id: "backend-dev", name: "Backend Developer", responsibilities: ["API 开发", "数据库设计"] },
        { id: "qa-engineer", name: "QA Engineer", responsibilities: ["测试用例", "质量保证"] }
      ],
      phases: [
        {
          name: "需求分析",
          owner: "product-owner",
          dependencies: [],
          completionCriteria: {
            requiredTasks: ["需求收集", "用户故事编写"],
            requiredDocuments: ["需求规格说明书"],
            qualityMetrics: { "需求覆盖率": 1.0 }
          }
        },
        {
          name: "架构设计",
          owner: "architect",
          dependencies: ["需求分析"],
          completionCriteria: {
            requiredTasks: ["架构设计", "技术选型"],
            requiredDocuments: ["架构设计文档", "API 设计文档"],
            requiredConsensus: ["技术选型共识"],
            qualityMetrics: { "设计评审通过率": 1.0 }
          }
        },
        {
          name: "开发执行",
          owner: "frontend-dev,backend-dev",
          dependencies: ["架构设计"],
          completionCriteria: {
            requiredDocuments: ["代码实现"],
            qualityMetrics: { "代码覆盖率": 0.8, "代码评审通过率": 1.0 }
          }
        },
        {
          name: "测试验证",
          owner: "qa-engineer",
          dependencies: ["开发执行"],
          completionCriteria: {
            requiredTasks: ["测试用例执行", "Bug 修复验证"],
            qualityMetrics: { "测试通过率": 0.95, "Bug 修复率": 1.0 }
          }
        },
        {
          name: "评审回顾",
          owner: "scrum-master",
          dependencies: ["测试验证"],
          completionCriteria: {
            requiredTasks: ["评审会议", "回顾总结"],
            requiredDocuments: ["评审报告", "改进计划"]
          }
        }
      ]
    },
    
    rapidPrototype: {
      id: "rapid-prototype",
      name: "快速原型工作流",
      description: "快速验证想法的原型开发工作流",
      category: "prototyping",
      recommendedTeamSize: { min: 1, max: 3 },
      roles: [
        { id: "product-owner", name: "Product Owner", responsibilities: ["需求定义", "验收"] },
        { id: "fullstack-dev", name: "Fullstack Developer", responsibilities: ["全栈开发", "快速迭代"] }
      ],
      phases: [
        {
          name: "想法验证",
          owner: "product-owner",
          dependencies: [],
          completionCriteria: {
            requiredDocuments: ["想法描述文档"],
            qualityMetrics: { "想法清晰度": 0.8 }
          }
        },
        {
          name: "快速开发",
          owner: "fullstack-dev",
          dependencies: ["想法验证"],
          completionCriteria: {
            requiredTasks: ["原型实现"],
            qualityMetrics: { "功能完成度": 0.7 }
          }
        },
        {
          name: "演示反馈",
          owner: "product-owner",
          dependencies: ["快速开发"],
          completionCriteria: {
            requiredTasks: ["演示会议"],
            requiredDocuments: ["反馈记录"]
          }
        }
      ]
    },
    
    researchExploration: {
      id: "research-exploration",
      name: "研究探索工作流",
      description: "技术调研和可行性研究工作流",
      category: "research",
      recommendedTeamSize: { min: 1, max: 5 },
      roles: [
        { id: "research-lead", name: "Research Lead", responsibilities: ["研究方向", "结论总结"] },
        { id: "researcher", name: "Researcher", responsibilities: ["资料收集", "实验验证"] }
      ],
      phases: [
        {
          name: "问题定义",
          owner: "research-lead",
          dependencies: [],
          completionCriteria: {
            requiredDocuments: ["问题定义文档"],
            qualityMetrics: { "问题清晰度": 0.9 }
          }
        },
        {
          name: "资料收集",
          owner: "researcher",
          dependencies: ["问题定义"],
          completionCriteria: {
            requiredTasks: ["文献调研", "竞品分析"],
            requiredDocuments: ["调研报告"]
          }
        },
        {
          name: "实验验证",
          owner: "researcher",
          dependencies: ["资料收集"],
          completionCriteria: {
            requiredTasks: ["实验设计", "实验执行"],
            requiredDocuments: ["实验报告"]
          }
        },
        {
          name: "结论总结",
          owner: "research-lead",
          dependencies: ["实验验证"],
          completionCriteria: {
            requiredDocuments: ["研究结论报告", "可行性建议"],
            requiredConsensus: ["结论共识"]
          }
        }
      ]
    }
  }
}
```

##### 2.2.17.11.1 智能任务管理 (Intelligent Task Management)

**功能描述**：支持 BOSS 在群聊中发布任务给整个团队或具体成员，支持任务纠正和修改，智能体能够根据任务内容自动判断并更新任务状态和列表。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 任务识别 | P0 | 从群聊消息识别任务指令 | 支持关键词和上下文识别 |
| 任务分配 | P0 | 分配任务给团队或个人 | 支持@提及和团队分配 |
| 任务纠正 | P0 | 修改或纠正已有任务 | 支持任务版本管理 |
| 状态自动更新 | P0 | 智能更新任务状态 | 支持进度识别和状态转换 |
| 优先级调整 | P1 | 动态调整任务优先级 | 支持紧急任务识别 |

**任务指令类型**：

| 指令类型 | 描述 | 示例 |
|---------|------|------|
| **任务分配给团队** | 发布任务给整个团队 | "大家一起完成用户认证模块" |
| **任务分配给个人** | 发布任务给特定成员 | "@前端开发者 完成登录页面" |
| **任务纠正** | 修改或纠正已有任务 | "重新做，之前的方案不对" |
| **任务优先级调整** | 调整任务优先级 | "这个任务紧急，先做这个" |
| **任务状态更新** | 更新任务进度或状态 | "任务已完成 50%" |

**任务解析规则**：

| 关键词 | 动作 |
|-------|------|
| "@成员名" | 分配给特定成员 |
| "大家"、"团队"、"一起" | 分配给团队 |
| "重新做"、"纠正"、"修改"、"不对" | 纠正任务 |
| "紧急"、"立刻"、"优先" | 高优先级 |
| "完成"、"已完成"、"做完" | 标记完成 |
| "进度"、"完成了"、"%了" | 更新进度 |

**智能体响应流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    智能任务管理响应流程                                    │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  1. 接收群聊消息                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  BOSS: "@前端开发者 完成登录页面的 UI 设计，这个很紧急"           │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  2. 分析消息发送者角色                                                    │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  发送者: BOSS (有权限分配任务)                                    │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  3. 识别任务类型和元数据                                                  │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  类型: 分配给个人                                                │   │
│     │  接收者: 前端开发者                                               │   │
│     │  标题: 完成登录页面的 UI 设计                                      │   │
│     │  优先级: High (紧急)                                              │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  4. 创建任务记录                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  任务 ID: task-001                                               │   │
│     │  状态: ASSIGNED                                                  │   │
│     │  分配类型: INDIVIDUAL                                            │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  5. 发送确认消息和通知                                                    │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  系统: "已创建任务: 完成登录页面的 UI 设计"                        │   │
│     │  系统: "@前端开发者 您有新任务，优先级: 高"                        │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**核心接口设计**：

```java
/**
 * 智能任务管理器
 * 从群聊消息中识别和管理任务
 */
public interface IntelligentTaskManager {
    
    /**
     * 解析群聊消息中的任务
     * @param message 群聊消息
     * @param sender 发送者
     * @return 解析结果
     */
    Mono<TaskParseResult> parseTask(ChatMessage message, String sender);
    
    /**
     * 创建新任务
     * @param title 任务标题
     * @param description 任务描述
     * @param priority 优先级
     * @param assignees 分配对象
     * @param assigneeType 分配类型
     * @return 任务 ID
     */
    Mono<String> createTask(
        String title,
        String description,
        TaskPriority priority,
        List<String> assignees,
        AssigneeType assigneeType
    );
    
    /**
     * 更新任务
     * @param taskId 任务 ID
     * @param updates 更新内容
     * @return 更新结果
     */
    Mono<Boolean> updateTask(String taskId, Map<String, Object> updates);
    
    /**
     * 纠正任务（创建新版本）
     * @param taskId 原任务 ID
     * @param newDescription 新描述
     * @param reason 纠正原因
     * @return 新任务 ID
     */
    Mono<String> correctTask(String taskId, String newDescription, String reason);
    
    /**
     * 列出任务
     * @param filter 过滤条件
     * @param limit 数量限制
     * @return 任务列表
     */
    Flux<IntelligentTask> listTasks(TaskFilter filter, int limit);
    
    /**
     * 获取任务详情
     * @param taskId 任务 ID
     * @return 任务详情
     */
    Mono<IntelligentTask> getTask(String taskId);
    
    /**
     * 分配任务
     * @param taskId 任务 ID
     * @param assignees 分配对象列表
     * @param assigneeType 分配类型
     * @return 分配结果
     */
    Mono<Boolean> assignTask(
        String taskId,
        List<String> assignees,
        AssigneeType assigneeType
    );
}

/**
 * 智能任务
 */
public class IntelligentTask {
    private String id;                      // 任务 ID
    private String title;                   // 任务标题
    private String description;             // 任务描述
    private TaskStatus status;              // 任务状态
    private TaskPriority priority;          // 任务优先级
    private AssigneeType assigneeType;      // 分配类型
    private List<String> assignees;         // 分配给的成员列表
    private String assignedBy;              // 分配者（通常是 BOSS）
    private String parentTaskId;            // 父任务 ID（用于纠正的任务）
    private Instant createdAt;              // 创建时间
    private Instant updatedAt;              // 更新时间
    private Instant dueDate;                // 截止日期
    private double progress;                // 进度 (0.0 - 1.0)
    private Map<String, Object> metadata;   // 扩展字段
}

/**
 * 任务解析结果
 */
public class TaskParseResult {
    private boolean isTaskRelated;          // 是否与任务相关
    private TaskActionType actionType;      // 任务动作类型
    private String title;                   // 任务标题
    private String description;             // 任务描述
    private TaskPriority priority;          // 优先级
    private AssigneeType assigneeType;      // 分配类型
    private List<String> assignees;         // 分配对象
    private String relatedTaskId;           // 关联任务 ID
    private double progress;                // 进度
    private double confidence;              // 解析置信度
}

/**
 * 任务动作类型
 */
public enum TaskActionType {
    ASSIGN_TO_TEAM,     // 分配给团队
    ASSIGN_TO_INDIVIDUAL, // 分配给个人
    CORRECT,            // 纠正任务
    UPDATE_STATUS,      // 更新状态
    UPDATE_PROGRESS,    // 更新进度
    ADJUST_PRIORITY,    // 调整优先级
    COMPLETE,           // 完成任务
    CANCEL              // 取消任务
}
```

##### 2.2.17.12 智能体群组群聊沟通机制

**功能描述**：智能体群组成员通过群聊方式进行实时沟通，讨论需求、解决问题、形成共识，支持结构化消息和任务协作。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 群聊会话 | P0 | 群组成员专属群聊空间 | 支持多群组独立会话 |
| 实时消息 | P0 | 实时消息推送和接收 | 支持消息广播和点对点 |
| @提及 | P0 | 成员间@提及通知 | 支持@特定成员或角色 |
| 消息线程 | P1 | 消息线程化讨论 | 支持话题分支和合并 |
| 消息搜索 | P1 | 历史消息搜索 | 支持关键词和标签搜索 |
| 消息归档 | P2 | 群聊历史归档 | 支持按时间/主题归档 |

**群聊消息结构**：

```java
/**
 * 群聊消息
 * 智能体群组间的结构化消息
 */
public class SwarmChatMessage {
    
    private String id;                      // 消息 ID
    private String swarmId;                 // 群组 ID
    private String senderId;                // 发送者 ID
    private String senderRole;              // 发送者角色
    private SwarmMessageType messageType;   // 消息类型
    private String content;                 // 消息内容
    private List<String> mentions;          // @提及列表
    private String threadId;                // 线程 ID (可选)
    private String parentMessageId;         // 父消息 ID (回复时)
    private Map<String, Object> metadata;   // 元数据
    private Instant timestamp;              // 时间戳
    
    /**
     * 创建讨论消息
     * @param topic 讨论主题
     * @param details 详细内容
     * @return 讨论消息
     */
    public static SwarmChatMessage discussion(String topic, String details);
    
    /**
     * 创建问题消息
     * @param question 问题内容
     * @param context 问题上下文
     * @return 问题消息
     */
    public static SwarmChatMessage question(String question, String context);
    
    /**
     * 创建回答消息
     * @param answer 回答内容
     * @param questionId 问题消息 ID
     * @return 回答消息
     */
    public static SwarmChatMessage answer(String answer, String questionId);
    
    /**
     * 创建共识请求消息
     * @param topic 共识主题
     * @param options 选项列表
     * @return 共识请求消息
     */
    public static SwarmChatMessage consensusRequest(String topic, List<String> options);
    
    /**
     * 创建共识响应消息
     * @param requestId 请求 ID
     * @param vote 投票选项
     * @param reason 理由
     * @return 共识响应消息
     */
    public static SwarmChatMessage consensusResponse(String requestId, String vote, String reason);
    
    /**
     * 创建任务更新消息
     * @param taskId 任务 ID
     * @param status 新状态
     * @param progress 进度描述
     * @return 任务更新消息
     */
    public static SwarmChatMessage taskUpdate(String taskId, TaskStatus status, String progress);
}

/**
 * 群聊消息类型
 */
public enum SwarmMessageType {
    DISCUSSION,         // 讨论
    QUESTION,           // 问题
    ANSWER,             // 回答
    STATUS_UPDATE,      // 状态更新
    TASK_UPDATE,        // 任务更新
    CONSENSUS_REQUEST,  // 共识请求
    CONSENSUS_RESPONSE, // 共识响应
    ALERT,              // 警告
    NOTIFICATION,       // 通知
    DOCUMENT_UPDATE,    // 文档更新
    DECISION,           // 决策
    FEEDBACK            // 反馈
}
```

**群聊协作流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    智能体群组群聊协作流程                                  │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  1. 需求讨论阶段                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Agent A: "关于用户认证模块，我建议使用 JWT + Refresh Token"     │   │
│     │  @Agent B @Architect 请问有什么建议？                          │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Architect: "同意，建议增加双因素认证支持"                       │   │
│     │  Agent B: "我可以负责实现双因素认证部分"                         │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  2. 共识形成阶段                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Agent A: [CONSENSUS_REQUEST]                                  │   │
│     │  主题: 认证方案                                                 │   │
│     │  选项: 1. JWT+Refresh 2. Session-based 3. OAuth Only           │   │
│     │  需要 BOSS 审批确认                                             │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Agent B: [CONSENSUS_RESPONSE] 投票: 选项1, 理由: 安全性更好     │   │
│     │  Architect: [CONSENSUS_RESPONSE] 投票: 选项1, 理由: 扩展性强     │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  3. BOSS 审批阶段 (人在回路)                                              │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  系统通知 BOSS: "群组达成共识，选择方案1，请审批确认"              │   │
│     │  BOSS: "确认，按此方案执行"                                     │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                              │                                          │
│                              ▼                                          │
│  4. 任务分配阶段                                                         │
│     ┌───────────────────────────────────────────────────────────────┐   │
│     │  Agent A: [TASK_UPDATE] 任务: JWT核心实现, 状态: IN_PROGRESS    │   │
│     │  Agent B: [TASK_UPDATE] 任务: 双因素认证, 状态: TODO            │   │
│     │  Architect: [DOCUMENT_UPDATE] 更新架构设计文档                   │   │
│     └───────────────────────────────────────────────────────────────┘   │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**核心接口设计**：

```java
/**
 * 群聊管理器接口
 * 管理智能体群组的群聊通信
 */
public interface SwarmChatManager {
    
    /**
     * 创建群聊会话
     * @param swarmId 群组 ID
     * @param config 群聊配置
     * @return 会话 ID
     */
    Mono<String> createChatSession(String swarmId, ChatSessionConfig config);
    
    /**
     * 发送群聊消息
     * @param sessionId 会话 ID
     * @param message 消息对象
     * @return 消息 ID
     */
    Mono<String> sendMessage(String sessionId, SwarmChatMessage message);
    
    /**
     * 订阅群聊消息
     * @param sessionId 会话 ID
     * @param subscriber 订阅者 ID
     * @return 消息流
     */
    Flux<SwarmChatMessage> subscribe(String sessionId, String subscriber);
    
    /**
     * 获取群聊历史
     * @param sessionId 会话 ID
     * @param limit 数量限制
     * @return 消息列表
     */
    Flux<SwarmChatMessage> getHistory(String sessionId, int limit);
    
    /**
     * 搜索消息
     * @param sessionId 会话 ID
     * @param query 搜索查询
     * @return 匹配消息列表
     */
    Flux<SwarmChatMessage> search(String sessionId, String query);
    
    /**
     * @提及通知
     * @param sessionId 会话 ID
     * @param targetId 目标成员 ID
     * @param message 消息内容
     * @return 通知结果
     */
    Mono<Boolean> mention(String sessionId, String targetId, String message);
    
    /**
     * 创建消息线程
     * @param parentMessageId 父消息 ID
     * @param message 线程消息
     * @return 线程 ID
     */
    Mono<String> createThread(String parentMessageId, SwarmChatMessage message);
}
```

##### 2.2.17.13 人在回路机制 (Human-in-the-Loop)

**功能描述**：构建人在回路机制，关键决策和问题需要 BOSS（用户）审批确认，确保人类对 AI 系统的监督和控制。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 审批请求 | P0 | 关键决策请求 BOSS 审批 | 支持多类型审批请求 |
| 审批通知 | P0 | 实时通知 BOSS 待审批事项 | 支持多渠道通知 |
| 审批操作 | P0 | BOSS 执行审批操作 | 支持批准、拒绝、修改、询问 |
| 超时处理 | P1 | 审批超时自动处理 | 支持配置超时策略 |
| 审批历史 | P1 | 审批记录追溯 | 支持审批历史查询 |
| 代理审批 | P2 | BOSS 授权代理审批 | 支持临时授权机制 |

**审批请求类型**：

| 类型 | 描述 | 触发条件 |
|------|------|---------|
| **CONSENSUS_CONFIRM** | 共识确认 | 群组达成共识后 |
| **CRITICAL_DECISION** | 关键决策 | 涉及重要资源或风险 |
| **TASK_ASSIGNMENT** | 任务分配确认 | 新任务分配时 |
| **RESOURCE_ACCESS** | 资源访问 | 访问敏感资源时 |
| **EXTERNAL_ACTION** | 外部操作 | 执行外部系统操作 |
| **ERROR_RECOVERY** | 错误恢复 | 遇到无法自动处理的错误 |
| **BUDGET_EXCEED** | 预算超限 | 成本超过预算阈值 |
| **POLICY_VIOLATION** | 策略违规 | 操作违反安全策略 |

**审批流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    人在回路审批流程                                        │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  ┌──────────────┐                                                       │
│  │ 触发审批请求  │                                                       │
│  └──────┬───────┘                                                       │
│         │                                                               │
│         ▼                                                               │
│  ┌──────────────────────────────────────────────────────────────────┐   │
│  │                      创建审批请求                                  │   │
│  │  • 请求类型: CONSENSUS_CONFIRM                                    │   │
│  │  • 请求内容: 群组共识选择方案1                                     │   │
│  │  • 请求来源: Agent A                                              │   │
│  │  • 优先级: HIGH                                                   │   │
│  │  • 超时时间: 30分钟                                               │   │
│  │  • 上下文: 相关讨论记录、决策依据                                  │   │
│  └──────────────────────────────────────────────────────────────────┘   │
│         │                                                               │
│         ▼                                                               │
│  ┌──────────────────────────────────────────────────────────────────┐   │
│  │                      通知 BOSS                                    │   │
│  │  • 渠道: WebSocket / Desktop / Email                              │   │
│  │  • 消息: "群组已达成共识，请审批确认"                               │   │
│  │  • 附件: 共识详情、讨论记录                                       │   │
│  └──────────────────────────────────────────────────────────────────┘   │
│         │                                                               │
│         ├─────────────────────┬─────────────────────┐                   │
│         ▼                     ▼                     ▼                   │
│  ┌─────────────┐       ┌─────────────┐       ┌─────────────┐           │
│  │   批准      │       │   拒绝      │       │   询问      │           │
│  │  APPROVE    │       │   REJECT    │       │   ASK       │           │
│  └──────┬──────┘       └──────┬──────┘       └──────┬──────┘           │
│         │                     │                     │                   │
│         ▼                     ▼                     ▼                   │
│  ┌─────────────┐       ┌─────────────┐       ┌─────────────┐           │
│  │ 执行决策    │       │ 取消决策    │       │ 返回问题    │           │
│  │ 通知群组    │       │ 通知群组    │       │ 等待回答    │           │
│  │ 更新任务    │       │ 重新讨论    │       │ 补充信息    │           │
│  └─────────────┘       └─────────────┘       └─────────────┘           │
│                                                                         │
│         ┌─────────────────────────────────────────────────┐             │
│         │              超时处理 (可选)                       │             │
│         │  • 自动批准: 低风险场景                                           │
│         │  • 自动拒绝: 高风险场景                                           │
│         │  • 升级通知: 通知更高级别用户                                     │
│         │  • 保持等待: 无限等待直到响应                                     │
│         └─────────────────────────────────────────────────┘             │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**核心接口设计**：

```java
/**
 * 人在回路管理器接口
 * 管理 BOSS 审批和人在回路机制
 */
public interface HumanInTheLoopManager {
    
    /**
     * 创建审批请求
     * @param type 审批类型
     * @param content 审批内容
     * @param context 审批上下文
     * @param priority 优先级
     * @param timeout 超时时间
     * @return 审批请求 ID
     */
    Mono<String> createApprovalRequest(
        ApprovalType type,
        String content,
        ApprovalContext context,
        ApprovalPriority priority,
        Duration timeout
    );
    
    /**
     * 获取待审批列表
     * @param bossId BOSS 用户 ID
     * @return 待审批请求列表
     */
    Flux<ApprovalRequest> getPendingApprovals(String bossId);
    
    /**
     * 执行审批操作
     * @param requestId 请求 ID
     * @param bossId BOSS 用户 ID
     * @param action 审批操作
     * @param comment 审批意见
     * @return 审批结果
     */
    Mono<ApprovalResult> processApproval(
        String requestId,
        String bossId,
        ApprovalAction action,
        String comment
    );
    
    /**
     * 订阅审批通知
     * @param bossId BOSS 用户 ID
     * @return 审批通知流
     */
    Flux<ApprovalNotification> subscribeNotifications(String bossId);
    
    /**
     * 获取审批历史
     * @param bossId BOSS 用户 ID
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 审批历史列表
     */
    Flux<ApprovalRecord> getApprovalHistory(
        String bossId,
        Instant startDate,
        Instant endDate
    );
    
    /**
     * 配置超时策略
     * @param type 审批类型
     * @param strategy 超时策略
     * @return 配置结果
     */
    Mono<Boolean> configureTimeoutStrategy(ApprovalType type, TimeoutStrategy strategy);
    
    /**
     * 授权代理审批
     * @param bossId BOSS 用户 ID
     * @param delegateId 代理用户 ID
     * @param scope 授权范围
     * @param duration 授权时长
     * @return 授权结果
     */
    Mono<Boolean> authorizeDelegate(
        String bossId,
        String delegateId,
        ApprovalScope scope,
        Duration duration
    );
}

/**
 * 审批请求
 */
public class ApprovalRequest {
    
    private String id;                      // 请求 ID
    private ApprovalType type;              // 审批类型
    private ApprovalStatus status;          // 审批状态
    private String content;                 // 审批内容
    private ApprovalContext context;        // 审批上下文
    private ApprovalPriority priority;      // 优先级
    private String requesterId;             // 请求者 ID
    private String requesterRole;           // 请求者角色
    private String swarmId;                 // 群组 ID (可选)
    private Instant createdAt;              // 创建时间
    private Instant expiresAt;              // 过期时间
    private Instant processedAt;            // 处理时间
    private String processedBy;             // 处理者 ID
    private ApprovalAction action;          // 审批操作
    private String comment;                 // 审批意见
    private Map<String, Object> metadata;   // 元数据
}

/**
 * 审批类型
 */
public enum ApprovalType {
    CONSENSUS_CONFIRM,      // 共识确认
    CRITICAL_DECISION,      // 关键决策
    TASK_ASSIGNMENT,        // 任务分配确认
    RESOURCE_ACCESS,        // 资源访问
    EXTERNAL_ACTION,        // 外部操作
    ERROR_RECOVERY,         // 错误恢复
    BUDGET_EXCEED,          // 预算超限
    POLICY_VIOLATION        // 策略违规
}

/**
 * 审批操作
 */
public enum ApprovalAction {
    APPROVE,        // 批准
    REJECT,         // 拒绝
    MODIFY,         // 修改后批准
    ASK,            // 询问更多信息
    DELEGATE,       // 委托他人
    ESCALATE        // 升级处理
}

/**
 * 审批状态
 */
public enum ApprovalStatus {
    PENDING,        // 待审批
    APPROVED,       // 已批准
    REJECTED,       // 已拒绝
    TIMEOUT,        // 已超时
    CANCELLED,      // 已取消
    DELEGATED       // 已委托
}

/**
 * 超时策略
 */
public enum TimeoutStrategy {
    AUTO_APPROVE,       // 自动批准
    AUTO_REJECT,        // 自动拒绝
    ESCALATE,           // 升级通知
    WAIT_INDEFINITELY   // 无限等待
}

/**
 * 审批上下文
 */
public class ApprovalContext {
    
    private String swarmId;                 // 群组 ID
    private String workflowId;              // 工作流 ID
    private String sprintId;                // Sprint ID
    private String taskId;                  // 任务 ID
    private List<String> relatedMessages;   // 相关消息
    private Map<String, Object> decisionData; // 决策数据
    private List<String> alternatives;      // 替代方案
    private String impact;                  // 影响分析
    private String riskAssessment;          // 风险评估
}
```

##### 2.2.17.14 共识形成与任务更新流程

**功能描述**：智能体群组通过讨论形成共识，经 BOSS 审批确认后，自动更新各自任务和相关文档。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 讨论发起 | P0 | 发起群组讨论 | 支持主题、背景、目标定义 |
| 观点收集 | P0 | 收集成员观点 | 支持结构化观点提交 |
| 共识分析 | P0 | 分析共识程度 | 支持一致性检测 |
| 投票机制 | P0 | 多种投票方式 | 支持简单多数、加权投票、一致同意 |
| 任务生成 | P0 | 共识后自动生成任务 | 支持任务拆分和分配 |
| 文档更新 | P0 | 自动更新相关文档 | 支持文档模板和版本控制 |

**共识形成流程**：

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    共识形成与任务更新流程                                  │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                         │
│  阶段1: 讨论发起                                                         │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │  发起者: Agent A                                                   │  │
│  │  主题: "用户认证模块技术选型"                                       │  │
│  │  背景: "需要实现安全的用户认证系统"                                  │  │
│  │  目标: "确定技术方案和任务分工"                                      │  │
│  │  截止: "2026-02-25 18:00"                                          │  │
│  └───────────────────────────────────────────────────────────────────┘  │
│                              │                                          │
│                              ▼                                          │
│  阶段2: 观点收集                                                         │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │  Architect: "建议使用 JWT + Refresh Token，安全性高，扩展性好"      │  │
│  │  BackendDev: "同意，我可以负责后端实现"                             │  │
│  │  FrontendDev: "前端需要配合实现 Token 刷新机制"                     │  │
│  │  QAEngineer: "需要考虑测试环境的 Mock 方案"                         │  │
│  └───────────────────────────────────────────────────────────────────┘  │
│                              │                                          │
│                              ▼                                          │
│  阶段3: 共识分析                                                         │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │  分析结果:                                                         │  │
│  │  • 主要观点: JWT + Refresh Token (支持率: 100%)                    │  │
│  │  • 补充建议: 双因素认证、测试环境 Mock                              │  │
│  │  • 潜在风险: Token 刷新时机、并发处理                               │  │
│  │  • 共识程度: 高 (一致性评分: 0.95)                                  │  │
│  └───────────────────────────────────────────────────────────────────┘  │
│                              │                                          │
│                              ▼                                          │
│  阶段4: 投票表决                                                         │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │  投票方式: 加权投票                                                │  │
│  │  • Architect (权重: 2): 赞成                                       │  │
│  │  • BackendDev (权重: 1): 赞成                                      │  │
│  │  • FrontendDev (权重: 1): 赞成                                     │  │
│  │  • QAEngineer (权重: 1): 赞成                                      │  │
│  │  结果: 5/5 赞成，共识达成                                          │  │
│  └───────────────────────────────────────────────────────────────────┘  │
│                              │                                          │
│                              ▼                                          │
│  阶段5: BOSS 审批 (人在回路)                                              │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │  审批请求: 共识确认                                                │  │
│  │  内容: "群组已达成共识，采用 JWT + Refresh Token 方案"              │  │
│  │  BOSS 操作: 批准                                                   │  │
│  │  审批意见: "同意，请按此方案执行"                                    │  │
│  └───────────────────────────────────────────────────────────────────┘  │
│                              │                                          │
│                              ▼                                          │
│  阶段6: 任务生成与分配                                                    │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │  自动生成任务:                                                     │  │
│  │  ┌─────────────────────────────────────────────────────────────┐  │  │
│  │  │ Task 1: JWT 核心实现                                          │  │  │
│  │  │   分配者: BackendDev                                          │  │  │
│  │  │   优先级: HIGH                                                │  │  │
│  │  │   依赖: 无                                                    │  │  │
│  │  │   状态: TODO                                                  │  │  │
│  │  └─────────────────────────────────────────────────────────────┘  │  │
│  │  ┌─────────────────────────────────────────────────────────────┐  │  │
│  │  │ Task 2: Token 刷新机制                                        │  │  │
│  │  │   分配者: FrontendDev                                         │  │  │
│  │  │   优先级: HIGH                                                │  │  │
│  │  │   依赖: Task 1                                                │  │  │
│  │  │   状态: TODO                                                  │  │  │
│  │  └─────────────────────────────────────────────────────────────┘  │  │
│  │  ┌─────────────────────────────────────────────────────────────┐  │  │
│  │  │ Task 3: 双因素认证                                            │  │  │
│  │  │   分配者: BackendDev                                          │  │  │
│  │  │   优先级: MEDIUM                                              │  │  │
│  │  │   依赖: Task 1                                                │  │  │
│  │  │   状态: TODO                                                  │  │  │
│  │  └─────────────────────────────────────────────────────────────┘  │  │
│  │  ┌─────────────────────────────────────────────────────────────┐  │  │
│  │  │ Task 4: 测试环境 Mock                                         │  │  │
│  │  │   分配者: QAEngineer                                          │  │  │
│  │  │   优先级: MEDIUM                                              │  │  │
│  │  │   依赖: Task 1                                                │  │  │
│  │  │   状态: TODO                                                  │  │  │
│  │  └─────────────────────────────────────────────────────────────┘  │  │
│  └───────────────────────────────────────────────────────────────────┘  │
│                              │                                          │
│                              ▼                                          │
│  阶段7: 文档更新                                                         │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │  自动更新文档:                                                     │  │
│  │  • 架构设计文档: 添加认证模块架构图                                 │  │
│  │  • API 文档: 添加认证相关 API 定义                                  │  │
│  │  • 任务看板: 创建新任务卡片                                        │  │
│  │  • Sprint 计划: 更新 Sprint 任务列表                               │  │
│  │  • 决策记录: 记录本次共识决策                                       │  │
│  └───────────────────────────────────────────────────────────────────┘  │
│                                                                         │
└─────────────────────────────────────────────────────────────────────────┘
```

**核心接口设计**：

```java
/**
 * 共识管理器接口
 * 管理群组共识的形成、投票和执行
 */
public interface ConsensusManager {
    
    /**
     * 发起讨论
     * @param swarmId 群组 ID
     * @param topic 讨论主题
     * @param background 背景信息
     * @param goal 讨论目标
     * @param deadline 截止时间
     * @return 讨论 ID
     */
    Mono<String> initiateDiscussion(
        String swarmId,
        String topic,
        String background,
        String goal,
        Instant deadline
    );
    
    /**
     * 提交观点
     * @param discussionId 讨论 ID
     * @param agentId 代理 ID
     * @param opinion 观点内容
     * @param supportingData 支持数据
     * @return 提交结果
     */
    Mono<Boolean> submitOpinion(
        String discussionId,
        String agentId,
        String opinion,
        Map<String, Object> supportingData
    );
    
    /**
     * 分析共识
     * @param discussionId 讨论 ID
     * @return 共识分析结果
     */
    Mono<ConsensusAnalysis> analyzeConsensus(String discussionId);
    
    /**
     * 发起投票
     * @param discussionId 讨论 ID
     * @param options 选项列表
     * @param votingMethod 投票方式
     * @param voters 投票者列表
     * @return 投票 ID
     */
    Mono<String> initiateVote(
        String discussionId,
        List<String> options,
        VotingMethod votingMethod,
        List<VoterInfo> voters
    );
    
    /**
     * 投票
     * @param voteId 投票 ID
     * @param voterId 投票者 ID
     * @param option 选择选项
     * @param reason 理由
     * @return 投票结果
     */
    Mono<VoteResult> castVote(
        String voteId,
        String voterId,
        String option,
        String reason
    );
    
    /**
     * 获取投票结果
     * @param voteId 投票 ID
     * @return 投票结果
     */
    Mono<VotingResult> getVotingResult(String voteId);
    
    /**
     * 确认共识并生成任务
     * @param consensusId 共识 ID
     * @param approvalId 审批 ID
     * @return 生成的任务列表
     */
    Mono<List<Task>> confirmConsensusAndGenerateTasks(
        String consensusId,
        String approvalId
    );
    
    /**
     * 更新相关文档
     * @param consensusId 共识 ID
     * @param tasks 生成的任务
     * @return 更新结果
     */
    Mono<List<DocumentUpdateResult>> updateDocuments(
        String consensusId,
        List<Task> tasks
    );
}

/**
 * 共识分析结果
 */
public class ConsensusAnalysis {
    
    private String discussionId;            // 讨论 ID
    private double consensusScore;          // 共识评分 (0-1)
    private String mainOpinion;             // 主要观点
    private double supportRate;             // 支持率
    private List<String> supplementarySuggestions; // 补充建议
    private List<String> potentialRisks;    // 潜在风险
    private List<String> alternatives;      // 替代方案
    private Map<String, Integer> opinionDistribution; // 观点分布
    private boolean isConsensusReached;     // 是否达成共识
    private Instant analyzedAt;             // 分析时间
}

/**
 * 投票方式
 */
public enum VotingMethod {
    SIMPLE_MAJORITY,    // 简单多数
    WEIGHTED_VOTING,    // 加权投票
    UNANIMOUS,          // 一致同意
    RANKED_CHOICE,      // 排序选择
    CONSENSUS_BUILDING  // 共识构建
}

/**
 * 投票者信息
 */
public class VoterInfo {
    
    private String agentId;                 // 代理 ID
    private String role;                    // 角色
    private int weight;                     // 权重
    private boolean isRequired;             // 是否必须投票
}

/**
 * 投票结果
 */
public class VotingResult {
    
    private String voteId;                  // 投票 ID
    private VotingMethod method;            // 投票方式
    private VotingStatus status;            // 投票状态
    private String winningOption;           // 获胜选项
    private double winningPercentage;       // 获胜比例
    private Map<String, Integer> optionCounts; // 各选项票数
    private Map<String, Double> optionWeights; // 各选项加权票数
    private List<VoteRecord> voteRecords;   // 投票记录
    private Instant startedAt;              // 开始时间
    private Instant endedAt;                // 结束时间
    private boolean isConsensusReached;     // 是否达成共识
}

/**
 * 文档更新结果
 */
public class DocumentUpdateResult {
    
    private String documentId;              // 文档 ID
    private String documentType;            // 文档类型
    private String updateType;              // 更新类型
    private String updateContent;           // 更新内容
    private String version;                 // 版本号
    private boolean success;                // 是否成功
    private String errorMessage;            // 错误信息
}
```

**配置示例**：

```json5
{
  humanInTheLoop: {
    enabled: true,
    
    // BOSS 配置
    boss: {
      id: "user-001",
      name: "项目负责人",
      notificationChannels: ["websocket", "email", "desktop"],
      workingHours: { start: "09:00", end: "18:00", timezone: "Asia/Shanghai" }
    },
    
    // 审批规则
    approvalRules: [
      {
        type: "CONSENSUS_CONFIRM",
        autoTrigger: true,
        timeout: "30m",
        timeoutStrategy: "ESCALATE",
        priority: "HIGH"
      },
      {
        type: "CRITICAL_DECISION",
        autoTrigger: true,
        timeout: "1h",
        timeoutStrategy: "AUTO_REJECT",
        priority: "CRITICAL"
      },
      {
        type: "BUDGET_EXCEED",
        threshold: 100,  // 超过预算 100 元触发
        timeout: "15m",
        timeoutStrategy: "AUTO_REJECT",
        priority: "HIGH"
      }
    ],
    
    // 代理审批配置
    delegation: {
      enabled: true,
      maxDuration: "7d",
      requireApproval: true,
      allowedScopes: ["CONSENSUS_CONFIRM", "TASK_ASSIGNMENT"]
    }
  },
  
  consensus: {
    // 共识阈值
    consensusThreshold: 0.8,  // 80% 一致性视为达成共识
    
    // 投票配置
    voting: {
      defaultMethod: "WEIGHTED_VOTING",
      minVoters: 2,
      maxVotingDuration: "24h",
      allowAbstention: true
    },
    
    // 任务生成配置
    taskGeneration: {
      autoAssign: true,       // 自动分配任务
      respectDependencies: true,  // 尊重任务依赖
      defaultPriority: "MEDIUM",
      notifyAssignees: true
    },
    
    // 文档更新配置
    documentUpdate: {
      autoUpdate: true,
      documentTypes: ["architecture", "api", "task-board", "sprint-plan"],
      versionControl: true,
      createBackup: true
    }
  }
}
```

#### 2.2.18 语音能力 (Voice)

**功能描述**：语音唤醒和对话模式，支持始终在线的语音交互。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 语音唤醒 | P1 | 关键词唤醒检测 | 支持自定义唤醒词 |
| 语音识别 | P1 | 语音转文字 | 支持多语言识别 |
| 语音合成 | P1 | 文字转语音 | 支持 ElevenLabs 等服务 |
| 对话模式 | P1 | 持续对话模式 | 支持免唤醒连续对话 |
| 音频处理 | P2 | 音频降噪和增强 | 支持实时音频处理 |
| 多平台支持 | P2 | macOS/iOS/Android | 支持移动端语音 |

**核心接口设计**：

```java
/**
 * 语音服务接口
 * 提供语音识别和合成功能
 */
public interface VoiceService {
    
    /**
     * 启动语音唤醒监听
     * @param wakeWord 唤醒词
     * @return 监听结果
     */
    Mono<Void> startWakeListener(String wakeWord);
    
    /**
     * 开始语音识别
     * @return 识别文本流
     */
    Flux<String> startRecognition();
    
    /**
     * 合成语音
     * @param text 待合成文本
     * @param config 合成配置
     * @return 音频数据流
     */
    Flux<byte[]> synthesize(String text, SynthesisConfig config);
    
    /**
     * 进入对话模式
     * @return 对话模式控制器
     */
    Mono<TalkModeController> enterTalkMode();
}
```

#### 2.2.19 代理工作区 (Agent Workspace)

**功能描述**：代理工作区管理，包含引导文件、技能和配置。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 工作区初始化 | P0 | 自动创建工作区结构 | 支持模板初始化 |
| 引导文件 | P0 | 代理引导文件注入 | 支持 AGENTS.md、SOUL.md 等 |
| 技能目录 | P0 | 技能文件管理 | 支持工作区级别技能 |
| 配置隔离 | P0 | 工作区配置隔离 | 支持独立配置文件 |
| 沙箱模式 | P0 | 工作区沙箱隔离 | 支持权限限制 |
| 备份恢复 | P1 | 工作区备份恢复 | 支持快照和恢复 |

**工作区文件结构**：

```
workspace/
├── AGENTS.md          # 操作指令和记忆
├── SOUL.md            # 人格、边界、语气
├── TOOLS.md           # 工具使用说明
├── BOOTSTRAP.md       # 首次运行引导 (完成后删除)
├── IDENTITY.md        # 代理名称/风格/表情
├── USER.md            # 用户资料和偏好
├── MEMORY.md          # 长期记忆
├── memory/            # 日志记忆目录
│   └── YYYY-MM-DD.md  # 每日日志
└── skills/            # 工作区技能目录
```

#### 2.2.20 CLI 工具集 (CLI)

**功能描述**：完整的命令行工具集，提供系统管理和操作功能。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 系统设置 | P0 | setup、onboard、configure | 支持交互式配置 |
| 代理管理 | P0 | agent、agents 命令 | 支持代理创建、查看、删除 |
| 会话管理 | P0 | sessions、status 命令 | 支持会话查看和管理 |
| 渠道管理 | P0 | channels 命令 | 支持渠道添加、移除、登录 |
| 消息发送 | P0 | message 命令 | 支持文本、投票消息发送 |
| 任务管理 | P0 | cron 命令 | 支持定时任务管理 |
| 模型管理 | P0 | models 命令 | 支持模型列表、切换、别名 |
| 记忆管理 | P1 | memory 命令 | 支持记忆搜索、索引 |
| 工具管理 | P1 | tools 命令 | 支持工具列表、权限 |
| 日志查看 | P1 | logs 命令 | 支持实时日志查看 |
| 健康检查 | P0 | doctor、health 命令 | 支持系统诊断 |
| 配置管理 | P0 | config 命令 | 支持 get、set、unset |
| 浏览器控制 | P1 | browser 命令 | 支持浏览器状态管理 |
| 节点管理 | P2 | nodes、devices 命令 | 支持设备节点管理 |
| 安全审计 | P1 | security 命令 | 支持安全审计 |
| 插件管理 | P1 | plugins 命令 | 支持插件安装、启用、禁用 |
| 技能管理 | P1 | skills 命令 | 支持技能列表、检查 |
| TUI 界面 | P2 | tui 命令 | 支持终端用户界面 |

**全局参数**：

- `--dev`: 使用开发模式，状态存储在 `~/.WoAgent-dev`
- `--profile <name>`: 使用指定配置文件
- `--no-color`: 禁用 ANSI 颜色
- `--json`: JSON 格式输出
- `-V, --version`: 显示版本信息

#### 2.2.21 流式传输 (Streaming)

**功能描述**：响应流式传输和分块处理，优化用户体验。

| 功能点 | 优先级 | 描述 | 验收标准 |
|-------|-------|------|---------|
| 流式响应 | P0 | 实时流式响应输出 | 支持 SSE/WebSocket |
| 块传输 | P1 | 完成块即时传输 | 支持文本块流式发送 |
| 分块配置 | P1 | 分块大小和边界配置 | 支持段落、句子分块 |
| 消息队列 | P0 | 入站消息队列管理 | 支持 steer、followup、collect 模式 |
| 防抖处理 | P1 | 消息防抖和合并 | 支持配置防抖时间 |
| 工具摘要 | P1 | 工具执行实时摘要 | 支持工具开始时发送 |

**队列模式**：

| 模式 | 描述 |
|------|------|
| steer | 入站消息在工具调用后注入，跳过剩余工具调用 |
| followup | 入站消息在当前轮次结束后处理 |
| collect | 收集所有入站消息后批量处理 |

---

## 3. 产品体系规划

### 3.1 产品矩阵

```
┌───────────────────────────────────────────────────────────────────────────┐
│                          WoAgent 产品体系                                    │
├───────────────────────────────────────────────────────────────────────────┤
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────────┐ │
│  │                    WoAgent Core (核心引擎)                             │ │
│  │  • Agent 核心逻辑          • 多代理路由        • 工具系统            │ │
│  │  • 记忆管理                • 上下文工程        • 会话管理            │ │
│  │  • 配置管理                • 安全管理          • 插件系统            │ │
│  └─────────────────────────────────────────────────────────────────────┘ │
│                                    │                                      │
│          ┌─────────────────────────┼─────────────────────────┐           │
│          ▼                         ▼                         ▼           │
│  ┌───────────────┐        ┌───────────────┐        ┌───────────────┐    │
│  │ WoAgent Open    │        │ WoAgent Pro     │        │ WoAgent Enterprise│   │
│  │ (开源版)       │        │ (专业版)       │        │ (企业版)        │    │
│  ├───────────────┤        ├───────────────┤        ├───────────────┤    │
│  │ • 核心功能     │        │ • Open 全部    │        │ • Pro 全部     │    │
│  │ • CLI 接口     │        │ • Desktop 界面 │        │ • 多租户支持   │    │
│  │ • Web API     │        │ • 成本控制     │        │ • 企业级安全   │    │
│  │ • 基础渠道     │        │ • 高级分析     │        │ • 高可用部署   │    │
│  │ • 本地模型     │        │ • 更多模型     │        │ • 定制开发     │    │
│  │ • 社区支持     │        │ • 优先支持     │        │ • 专属支持     │    │
│  └───────────────┘        └───────────────┘        └───────────────┘    │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
```

### 3.2 版本功能对比

#### 3.2.1 核心功能对比

| 功能模块 | WoAgent Open | WoAgent Pro | WoAgent Enterprise |
|---------|------------|-----------|------------------|
| **Agent 核心** | ✅ 完整 | ✅ 完整 | ✅ 完整 |
| **多代理路由** | ✅ 基础路由 | ✅ 完整路由 | ✅ 完整路由 + 集群 |
| **智能体群组 (Swarm)** | ❌ | ✅ | ✅ 高级协作 |
| **工具系统** | ✅ 基础工具 | ✅ 完整工具 | ✅ 完整 + 自定义 |
| **技能管理** | ✅ 基础 | ✅ 完整 | ✅ 完整 + 企业库 |
| **记忆管理** | ✅ 本地存储 | ✅ 数据库 + 缓存 | ✅ 分布式存储 |
| **上下文工程** | ✅ 基础 | ✅ 完整 | ✅ 高级优化 |
| **AI 个性 (Soul)** | ✅ 基础人格 | ✅ BOSS 画像 | ✅ 企业人格库 |

#### 3.2.2 接口与渠道对比

| 功能模块 | WoAgent Open | WoAgent Pro | WoAgent Enterprise |
|---------|------------|-----------|------------------|
| **CLI 接口** | ✅ 完整 | ✅ 完整 | ✅ 完整 |
| **Web API** | ✅ RESTful | ✅ RESTful + GraphQL | ✅ 完整 API |
| **WebSocket** | ✅ 基础 | ✅ 完整 | ✅ 高可用 |
| **Desktop 管理界面** | ❌ | ✅ 完整 | ✅ 定制化 |
| **Live Canvas** | ❌ | ✅ 基础 | ✅ 高级组件 |
| **Telegram** | ✅ 插件 | ✅ 内置 | ✅ 高级功能 |
| **Discord** | ✅ 插件 | ✅ 内置 | ✅ 高级功能 |
| **WhatsApp** | ❌ | ✅ 插件 | ✅ 企业集成 |
| **Slack** | ❌ | ✅ 插件 | ✅ 企业集成 |
| **企业微信/钉钉** | ❌ | ❌ | ✅ 企业集成 |

#### 3.2.3 模型提供商对比

| 功能模块 | WoAgent Open | WoAgent Pro | WoAgent Enterprise |
|---------|------------|-----------|------------------|
| **Ollama (本地)** | ✅ 完整 | ✅ 完整 | ✅ 完整 |
| **OpenAI** | ✅ API Key | ✅ OAuth + API | ✅ 企业账户 |
| **Anthropic** | ✅ API Key | ✅ OAuth + API | ✅ 企业账户 |
| **Google Gemini** | ✅ API Key | ✅ 完整 | ✅ 完整 |
| **OpenRouter** | ✅ 基础 | ✅ 完整 | ✅ 完整 |
| **国内模型** | ❌ | ✅ 主流模型 | ✅ 全部支持 |
| **自定义模型** | ❌ | ✅ 插件扩展 | ✅ 完整支持 |

#### 3.2.4 运维与管理对比

| 功能模块 | WoAgent Open | WoAgent Pro | WoAgent Enterprise |
|---------|------------|-----------|------------------|
| **配置管理** | ✅ 文件配置 | ✅ 文件 + API | ✅ 集中配置 |
| **成本控制** | ❌ | ✅ 完整 | ✅ 高级分析 |
| **缓存服务** | ✅ 本地缓存 | ✅ Redis | ✅ 分布式缓存 |
| **可观测性** | ✅ 基础日志 | ✅ 完整监控 | ✅ APM 集成 |
| **高可用部署** | ❌ | ✅ 主备 | ✅ 集群部署 |
| **多租户** | ❌ | ❌ | ✅ 完整支持 |
| **RBAC 权限** | ❌ | ✅ 基础 | ✅ 企业级 |
| **审计日志** | ❌ | ✅ 基础 | ✅ 完整审计 |
| **SSO 集成** | ❌ | ❌ | ✅ SAML/OIDC |

#### 3.2.5 支持与服务对比

| 服务内容 | WoAgent Open | WoAgent Pro | WoAgent Enterprise |
|---------|------------|-----------|------------------|
| **社区支持** | ✅ GitHub | ✅ 优先响应 | ✅ 专属通道 |
| **文档** | ✅ 开源文档 | ✅ 完整文档 | ✅ 定制文档 |
| **培训** | ❌ | ✅ 在线培训 | ✅ 现场培训 |
| **SLA 保障** | ❌ | ❌ | ✅ 99.9% |
| **定制开发** | ❌ | ❌ | ✅ 支持 |
| **专属技术支持** | ❌ | ❌ | ✅ 7x24 |

### 3.3 开源版功能清单

**WoAgent Open** 是完全开源的版本，采用 Apache 2.0 许可证，适合个人开发者和小型团队。

**包含功能**：

| 类别 | 功能 |
|------|------|
| **核心功能** | Agent 生命周期、消息处理、流式响应、错误处理 |
| **多代理** | 基础路由、工作区隔离、会话隔离 |
| **工具系统** | 文件操作、进程执行、基础工具组 |
| **技能管理** | SKILL.md 解析、技能发现、基础技能 |
| **记忆管理** | 本地文件存储、基础检索 |
| **上下文工程** | 基础上下文构建、Token 预算 |
| **AI 个性** | 基础人格配置、SOUL.md |
| **接口** | CLI (Picocli)、RESTful API、WebSocket |
| **渠道** | CLI、Web API、WebSocket (核心) |
| **渠道插件** | Telegram、Discord (社区插件) |
| **模型提供商** | Ollama、OpenAI、Anthropic、Gemini (API Key) |
| **缓存** | 本地缓存 (Caffeine) |
| **配置** | YAML 文件配置 |

**不包含功能**：

| 功能 | 原因 |
|------|------|
| Desktop 管理界面 | 商业版特性 |
| Live Canvas | 商业版特性 |
| 成本控制 | 商业版特性 |
| 智能体群组 (Swarm) | 商业版特性 |
| 高级分析报表 | 商业版特性 |
| 企业渠道集成 | 商业版特性 |
| 高可用部署 | 商业版特性 |

### 3.4 专业版功能清单

**WoAgent Pro** 面向专业用户和小型团队，提供完整的功能集和优先支持。

**定价**：$49/月 或 $490/年

**新增功能 (相比 Open)**：

| 类别 | 新增功能 |
|------|---------|
| **多代理** | 智能体群组 (Swarm)、协作模式 |
| **接口** | Desktop 管理界面、Live Canvas |
| **渠道** | WhatsApp、Slack、更多内置渠道 |
| **模型提供商** | OAuth 认证、国内模型、自定义模型插件 |
| **成本控制** | 完整成本追踪、预算管理、自动降级 |
| **缓存** | Redis 分布式缓存、Prompt Caching |
| **管理** | RBAC 基础权限、审计日志 |
| **可观测性** | 完整监控、Prometheus 集成 |

### 3.5 企业版功能清单

**WoAgent Enterprise** 面向企业客户，提供企业级功能、高可用架构和专属支持。

**定价**：联系销售 (按部署规模定价)

**新增功能 (相比 Pro)**：

| 类别 | 新增功能 |
|------|---------|
| **多代理** | 企业级集群、高级协作模式 |
| **多租户** | 完整多租户支持、租户隔离 |
| **安全** | 企业级安全、SSO 集成 (SAML/OIDC) |
| **渠道** | 企业微信、钉钉、定制渠道 |
| **部署** | 高可用集群、K8s Operator |
| **管理** | 集中配置管理、完整审计 |
| **可观测性** | APM 集成、分布式追踪 |
| **服务** | SLA 保障、定制开发、专属支持 |

---

## 4. 非功能需求

### 4.1 性能需求

| 指标 | 目标值 | 测量方法 |
|------|-------|---------|
| 首次响应延迟 | < 500ms | 从请求发送到首字节接收 |
| 吞吐量 | > 1000 请求/秒 | 压力测试 |
| 内存占用 | < 512MB | 空闲状态下的内存使用 |
| 启动时间 | < 10s | 从启动到就绪状态 |
| CPU 使用率 | < 30% | 空闲状态下的 CPU 使用 |

### 4.2 可用性需求

| 指标 | 目标值 | 描述 |
|------|-------|------|
| 系统可用性 | 99.9% | 年度可用性 |
| 故障恢复时间 | < 5min | 从故障到恢复的时间 |
| 数据持久性 | 99.99% | 数据不丢失保证 |

### 4.3 安全需求

| 需求 | 描述 |
|------|------|
| 认证授权 | 支持基于角色的访问控制 |
| 数据加密 | 敏感数据加密存储 |
| 传输安全 | 支持 HTTPS 加密传输 |
| 审计日志 | 记录所有安全相关操作 |
| 输入验证 | 所有用户输入进行验证 |

### 4.4 可扩展性需求

| 需求 | 描述 |
|------|------|
| 水平扩展 | 支持多实例部署 |
| 插件扩展 | 支持插件式功能扩展 |
| 自定义渠道 | 支持自定义通信渠道 |
| 自定义工具 | 支持自定义工具集成 |

### 4.5 兼容性需求

| 类型 | 要求 |
|------|------|
| 操作系统 | Linux、macOS、Windows |
| Java 版本 | Java 21 LTS |
| 数据库 | SQLite 3.x / PostgreSQL / MySQL |
| 缓存 | Redis 7.x+ |
| 容器运行时 | Docker 20.x+ |

---

## 5. 技术架构

### 5.1 技术栈

| 类别 | 技术 | 版本 | 用途 |
|------|------|------|------|
| 基础平台 | Java | 21 LTS | 开发语言 |
| 应用框架 | Spring Boot | 3.x | 应用开发框架 |
| Web 框架 | Spring WebFlux | 3.x | 响应式 Web 框架 |
| AI 框架 | Spring AI | 1.1+ | AI 模型集成 |
| 数据库 | SQLite / PostgreSQL | 3.x / 15+ | 数据存储 |
| 缓存 | Redis + Caffeine | 7.x / 3.x | 多级缓存 |
| ORM | Spring Data JPA | 3.x | 对象关系映射 |
| 异步编程 | Project Reactor | 3.x | 响应式编程 |
| 命令行 | Picocli | 4.x | 命令行解析 |
| JSON | Jackson | 2.x | JSON 序列化 |
| 日志 | Log4j2 | 2.x | 日志系统 |
| 安全 | Spring Security | 6.x | 安全框架 |
| 网关 | Spring Cloud Gateway | 4.x | API 网关 |
| 调度 | Quartz | 2.x | 任务调度 |
| 测试 | JUnit 5 + Mockito | 5.x | 单元测试 |
| 构建 | Maven | 3.x | 项目构建 |

### 5.2 项目结构

```
WoAgent/
├── pom.xml                          # Maven 项目配置
├── src/
│   ├── main/
│   │   ├── java/com/WoAgent/
│   │   │   ├── WoAgentApplication.java    # 应用入口
│   │   │   ├── core/                    # 核心模块
│   │   │   │   ├── agent/               # Agent 核心
│   │   │   │   ├── session/             # 会话管理
│   │   │   │   └── context/             # 上下文管理
│   │   │   ├── swarm/                   # 智能代理集群
│   │   │   │   ├── manager/             # 集群管理
│   │   │   │   ├── executor/            # 代理执行器
│   │   │   │   ├── queue/               # 任务队列
│   │   │   │   └── consensus/           # 共识机制
│   │   │   ├── soul/                    # AI 个性系统
│   │   │   │   ├── essence/             # 核心本质
│   │   │   │   ├── personality/         # 个性矩阵
│   │   │   │   ├── emotion/             # 情绪状态
│   │   │   │   └── style/               # 表达风格
│   │   │   ├── channels/                # 通信渠道
│   │   │   │   ├── telegram/            # Telegram 渠道
│   │   │   │   ├── discord/             # Discord 渠道
│   │   │   │   ├── slack/               # Slack 渠道
│   │   │   │   └── cli/                 # 命令行渠道
│   │   │   ├── memory/                  # 记忆管理
│   │   │   │   ├── backend/             # 存储后端
│   │   │   │   ├── retrieval/           # 检索系统
│   │   │   │   └── embedding/           # 向量嵌入
│   │   │   ├── tools/                   # 工具系统
│   │   │   │   ├── registry/            # 工具注册
│   │   │   │   ├── executor/            # 工具执行
│   │   │   │   ├── builtin/             # 内置工具
│   │   │   │   └── permission/          # 权限管理
│   │   │   ├── cron/                    # 任务调度
│   │   │   │   ├── scheduler/           # 调度器
│   │   │   │   ├── executor/            # 执行器
│   │   │   │   └── history/             # 执行历史
│   │   │   ├── hardware/                # 硬件集成
│   │   │   │   ├── discover/            # 设备发现
│   │   │   │   ├── introspect/          # 设备内省
│   │   │   │   └── peripheral/          # 外设管理
│   │   │   ├── providers/               # 模型提供商
│   │   │   │   ├── openai/              # OpenAI
│   │   │   │   ├── anthropic/           # Anthropic
│   │   │   │   ├── ollama/              # Ollama
│   │   │   │   └── gemini/              # Google Gemini
│   │   │   ├── observability/           # 可观测性
│   │   │   │   ├── trace/               # 轨迹追踪
│   │   │   │   ├── metrics/             # 指标收集
│   │   │   │   ├── alert/               # 告警通知
│   │   │   │   └── health/              # 健康检查
│   │   │   ├── security/                # 安全管理
│   │   │   │   ├── auth/                # 认证
│   │   │   │   ├── authorization/       # 授权
│   │   │   │   ├── audit/               # 审计
│   │   │   │   └── sandbox/             # 沙箱
│   │   │   ├── config/                  # 配置管理
│   │   │   │   ├── loader/              # 配置加载
│   │   │   │   ├── validator/           # 配置验证
│   │   │   │   └── hotreload/           # 热更新
│   │   │   ├── skill/                   # 技能系统
│   │   │   │   ├── discovery/           # 技能发现
│   │   │   │   ├── loader/              # 技能加载
│   │   │   │   └── executor/            # 技能执行
│   │   │   ├── mcp/                     # MCP 集成
│   │   │   │   ├── client/              # MCP 客户端
│   │   │   │   └── adapter/             # 工具适配
│   │   │   ├── web/                     # Web 接口
│   │   │   │   ├── controller/          # 控制器
│   │   │   │   ├── handler/             # 处理器
│   │   │   │   └── dto/                 # 数据传输对象
│   │   │   └── cli/                     # 命令行接口
│   │   │       ├── command/             # 命令定义
│   │   │       └── runner/              # 命令运行器
│   │   └── resources/
│   │       ├── application.yml          # 主配置文件
│   │       ├── application-dev.yml      # 开发环境配置
│   │       ├── application-prod.yml     # 生产环境配置
│   │       └── log4j2.xml               # 日志配置
│   └── test/
│       ├── java/com/WoAgent/              # 测试代码
│       └── resources/                   # 测试资源
└── docs/                               # 文档目录
    ├── prd/                            # PRD 文档
    ├── design/                         # 设计文档
    └── api/                            # API 文档
```

### 4.3 数据库设计

#### 4.3.1 核心表结构

**代理运行表 (subagent_runs)**

| 字段 | 类型 | 描述 |
|------|------|------|
| id | UUID | 运行 ID (主键) |
| parent_id | UUID | 父运行 ID |
| agent_name | VARCHAR(100) | 代理名称 |
| label | VARCHAR(200) | 任务标签 |
| task | TEXT | 任务描述 |
| orchestrator | BOOLEAN | 是否为协调器 |
| status | VARCHAR(20) | 运行状态 |
| depth | INTEGER | 深度 |
| started_at | TIMESTAMP | 开始时间 |
| ended_at | TIMESTAMP | 结束时间 |
| output | TEXT | 输出 |
| error | TEXT | 错误信息 |
| cleanup | BOOLEAN | 是否清理 |

**记忆表 (memories)**

| 字段 | 类型 | 描述 |
|------|------|------|
| id | UUID | 记忆 ID (主键) |
| key | VARCHAR(255) | 记忆键 |
| value | TEXT | 记忆值 |
| embedding | BLOB | 向量嵌入 |
| metadata | TEXT | 元数据 (JSON) |
| created_at | TIMESTAMP | 创建时间 |
| expires_at | TIMESTAMP | 过期时间 |

**个性配置表 (souls)**

| 字段 | 类型 | 描述 |
|------|------|------|
| id | UUID | 个性 ID (主键) |
| name | VARCHAR(100) | 个性名称 |
| essence | TEXT | 核心本质 (JSON) |
| personality | TEXT | 个性矩阵 (JSON) |
| emotional_state | VARCHAR(50) | 情绪状态 |
| style | VARCHAR(50) | 表达风格 |
| memory_imprints | TEXT | 记忆印记 (JSON) |
| created_at | TIMESTAMP | 创建时间 |
| updated_at | TIMESTAMP | 更新时间 |

**任务表 (jobs)**

| 字段 | 类型 | 描述 |
|------|------|------|
| id | VARCHAR(100) | 任务 ID (主键) |
| expression | VARCHAR(100) | Cron 表达式 |
| command | TEXT | 执行命令 |
| status | VARCHAR(20) | 任务状态 |
| last_run | TIMESTAMP | 最后执行时间 |
| next_run | TIMESTAMP | 下次执行时间 |
| created_at | TIMESTAMP | 创建时间 |

---

## 6. 接口设计

### 6.1 RESTful API

#### 6.1.1 Agent API

| 方法 | 路径 | 描述 |
|------|------|------|
| POST | /api/v1/sessions | 创建会话 |
| GET | /api/v1/sessions/{id} | 获取会话状态 |
| DELETE | /api/v1/sessions/{id} | 终止会话 |
| POST | /api/v1/sessions/{id}/messages | 发送消息 |
| GET | /api/v1/sessions/{id}/messages/stream | 流式获取响应 |

#### 6.1.2 Swarm API

| 方法 | 路径 | 描述 |
|------|------|------|
| POST | /api/v1/swarm/spawn | 生成代理 |
| GET | /api/v1/swarm/runs | 列出运行 |
| GET | /api/v1/swarm/runs/{id} | 获取运行状态 |
| DELETE | /api/v1/swarm/runs/{id} | 终止运行 |
| POST | /api/v1/swarm/runs/{id}/steer | 调整方向 |

#### 6.1.3 Memory API

| 方法 | 路径 | 描述 |
|------|------|------|
| POST | /api/v1/memory | 存储记忆 |
| GET | /api/v1/memory | 检索记忆 |
| DELETE | /api/v1/memory/{key} | 删除记忆 |
| POST | /api/v1/memory/cleanup | 清理记忆 |

#### 6.1.4 Tools API

| 方法 | 路径 | 描述 |
|------|------|------|
| GET | /api/v1/tools | 列出工具 |
| POST | /api/v1/tools/{name}/execute | 执行工具 |

#### 6.1.5 Cron API

| 方法 | 路径 | 描述 |
|------|------|------|
| POST | /api/v1/cron/jobs | 添加任务 |
| GET | /api/v1/cron/jobs | 列出任务 |
| DELETE | /api/v1/cron/jobs/{id} | 删除任务 |
| PUT | /api/v1/cron/jobs/{id}/pause | 暂停任务 |
| PUT | /api/v1/cron/jobs/{id}/resume | 恢复任务 |

### 6.2 CLI 命令

| 命令 | 描述 |
|------|------|
| WoAgent start | 启动服务 |
| WoAgent stop | 停止服务 |
| WoAgent status | 查看状态 |
| WoAgent config | 配置管理 |
| WoAgent agent | 代理管理 |
| WoAgent swarm | 集群管理 |
| WoAgent memory | 记忆管理 |
| WoAgent tools | 工具管理 |
| WoAgent cron | 任务管理 |
| WoAgent doctor | 诊断检查 |

---

## 7. 质量保证

### 7.1 测试策略

| 测试类型 | 覆盖率目标 | 描述 |
|---------|-----------|------|
| 单元测试 | > 80% | 测试单个类和方法 |
| 集成测试 | > 70% | 测试模块间集成 |
| 端到端测试 | 关键路径 | 测试完整业务流程 |
| 性能测试 | 基准测试 | 验证性能指标 |
| 安全测试 | OWASP Top 10 | 安全漏洞扫描 |

### 7.2 代码质量

| 指标 | 目标 |
|------|------|
| 代码覆盖率 | > 80% |
| 圈复杂度 | < 15 |
| 代码重复率 | < 5% |
| 技术债务 | < 5% |

### 7.3 文档要求

| 文档类型 | 描述 |
|---------|------|
| API 文档 | OpenAPI 规范 |
| 架构文档 | 系统架构设计 |
| 部署文档 | 部署和运维指南 |
| 用户手册 | 用户使用指南 |

---

## 8. 发布计划

### 8.1 版本规划

| 版本 | 发布时间 | 主要功能 |
|------|---------|---------|
| v0.1.0 | M1 | 基础框架搭建 |
| v0.2.0 | M2 | 核心模块实现 |
| v0.3.0 | M3 | 多渠道支持 |
| v0.4.0 | M4 | 智能代理集群 |
| v0.5.0 | M5 | AI 个性系统 |
| v1.0.0 | M6 | 正式发布版本 |

### 8.2 里程碑

#### M1: 基础框架搭建 (Week 1-2)

- [ ] Maven 项目结构搭建
- [ ] Spring Boot 基础配置
- [ ] 数据库初始化
- [ ] 日志系统配置
- [ ] 基础 CLI 命令

#### M2: 核心模块实现 (Week 3-4)

- [ ] Agent 核心逻辑
- [ ] 会话管理
- [ ] 消息处理
- [ ] Spring AI 集成
- [ ] 基础 API 接口

#### M3: 多渠道支持 (Week 5-6)

- [ ] Telegram 渠道
- [ ] Discord 渠道
- [ ] 命令行渠道
- [ ] Web API 渠道

#### M4: 智能代理集群 (Week 7-8)

- [ ] 代理生成和管理
- [ ] 任务队列
- [ ] 并行执行
- [ ] 状态同步

#### M5: AI 个性系统 (Week 9-10)

- [ ] 个性配置
- [ ] 情绪管理
- [ ] 表达风格
- [ ] 记忆印记

#### M6: 正式发布 (Week 11-12)

- [ ] 功能完善
- [ ] 性能优化
- [ ] 文档完善
- [ ] 测试覆盖
- [ ] 发布准备

---

## 8. 风险评估

### 8.1 技术风险

| 风险 | 影响 | 概率 | 缓解措施 |
|------|------|------|---------|
| Spring AI 兼容性问题 | 高 | 中 | 提前进行技术验证 |
| 性能不达标 | 高 | 低 | 进行性能基准测试 |
| 第三方 API 变更 | 中 | 中 | 抽象提供商接口 |

### 8.2 项目风险

| 风险 | 影响 | 概率 | 缓解措施 |
|------|------|------|---------|
| 需求变更 | 中 | 中 | 敏捷开发，迭代交付 |
| 资源不足 | 高 | 低 | 合理规划，优先级管理 |
| 技术债务积累 | 中 | 中 | 代码审查，重构计划 |

---

## 9. 附录

### 9.1 术语表

| 术语 | 定义 |
|------|------|
| Agent | AI 代理，处理用户交互的核心组件 |
| Swarm | 智能代理集群，多代理协作系统 |
| Soul | AI 个性系统，定义 AI 人格特征 |
| Channel | 通信渠道，如 Telegram、Discord、WhatsApp 等 |
| Memory | 记忆系统，缓存+数据库结合的短期/中期/长期记忆管理 |
| Tool | 工具，外部功能集成，支持工具组和权限策略 |
| MCP | Model Context Protocol，模型上下文协议 |
| Desktop | 图形化管理界面，与 WoAgent 后端集成的桌面应用，包含 Live Canvas |
| Gateway | 网关服务，会话、渠道、工具和事件的控制平面 |
| Canvas | Live Canvas，代理驱动的可视化工作空间，集成于 Desktop 模块 |
| Workspace | 代理工作区，包含引导文件、技能和配置 |
| Voice | 语音能力，支持语音唤醒、识别和合成 |
| Streaming | 流式传输，响应流式输出和分块处理 |
| Multi-Agent | 多代理体系，包含路由、子代理和智能体群组 |
| CLI | 命令行工具集，提供系统管理和操作功能 |
| Provider | 模型提供商，支持 OpenAI、Anthropic、Google 等 |
| Tool Profile | 工具配置，预定义的工具策略 (minimal/coding/messaging/full) |
| Tool Group | 工具组，相关工具的集合 (runtime/fs/sessions/memory/web 等) |
| A2UI | Agent-to-UI，代理驱动 UI 更新的协议 |
| Queue Mode | 消息队列模式 (steer/followup/collect) |
| CDP | Chrome DevTools Protocol，浏览器控制协议 |
| Embedding | 文本嵌入，用于语义检索的向量表示 |
| OAuth | OAuth 认证流程，用于模型提供商认证 |
| Fallback | 模型回退策略，主模型不可用时自动切换 |
| Recall | 记忆召回，根据任务动态检索相关记忆 |
| Core Channel | 核心渠道，内置支持 (CLI/Web API/WebSocket) |
| Extension Channel | 扩展渠道，插件支持 (Telegram/Discord/WhatsApp 等) |

### 9.2 参考文档

- [Spring Boot 官方文档](https://spring.io/projects/spring-boot)
- [Spring AI 官方文档](https://spring.io/projects/spring-ai)
- [Project Reactor 官方文档](https://projectreactor.io/)
- [WoAgent 架构设计](../design/java_architecture_design.md)
- [WoAgent 详细设计](../design/java_rewrite_detailed_design.md)

### 9.3 变更历史

| 版本 | 日期 | 变更内容 | 作者 |
|------|------|---------|------|
| 1.0.0 | 2026-02-23 | 初始版本 | WoAgent Team |
| 1.1.0 | 2026-02-24 | 基于 OpenClaw 功能优化：新增网关服务、多代理路由、语音能力、Live Canvas、代理工作区、CLI 工具集、流式传输模块；扩展多渠道支持、记忆管理、工具系统、任务调度、模型提供商功能 | WoAgent Team |
| 1.2.0 | 2026-02-24 | 架构优化：Live Canvas 并入 Desktop 模块；记忆系统重构为缓存+数据库结合的短期/中期/长期记忆架构；渠道分类调整，核心渠道仅保留 CLI/Web API/WebSocket，Telegram/Discord/WhatsApp 等移至扩展插件 | WoAgent Team |
| 1.3.0 | 2026-02-24 | 深度优化：新增上下文工程模块 (Context Engineering)，实现动态上下文构建、压缩和 Token 预算控制；模型提供商重构为动态插件配置化架构；Soul 系统新增 BOSS 用户特性，从对话中学习用户偏好；明确 Tool 与 Skill 关系定义；浏览器控制归类为 Tool；新增成本控制模块，支持多种计费模式、预算管理、自动降级和成本优化；网关服务技术方案评估，推荐 Spring Cloud Gateway + 可选 APISIX 混合架构 | WoAgent Team |
