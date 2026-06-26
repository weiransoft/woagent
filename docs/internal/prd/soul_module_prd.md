# WoAgent Soul 模块 PRD 文档 - 更新版

## 1. 产品概览

Soul 模块是 WoAgent 系统的核心人格组件，负责为 AI 助手提供独特的个性、声音和行为模式。

### 1.1 核心特性

- **四层人格模型**：采用分层架构设计，包含核心本质、人格矩阵、情感状态、表达风格四个层次 ✓
- **SoulEngine 动态引擎**：支持情感自适应、行为模式激活、记忆印记影响等动态人格调整 ✓
- **预设灵魂模板**：提供多种预设人格模板，支持快速创建和自定义 ✓
- **BOSS 用户画像**：支持 BOSS 用户特性配置，实现个性化服务 ✓
- **团队成员绑定**：支持智能体群组中各角色的独立人格配置 ✓

### 1.2 设计理念

| 设计理念 | 说明 | 实现状态 |
|---------|------|----------|
| **动态性** | 根据上下文自动调整语气和表达方式 | ✓ |
| **一致性** | 在所有交互中保持核心特质不变 | ✓ |
| **表现力** | 拥有独特的语言模式、口头禅和情感范围 | ✓ |
| **记忆性** | 通过独特的人格创造持久的印象 | ✓ |
| **可配置** | 支持预设模板和自定义构建 | ✓ |

## 2. 四层人格模型架构

### 2.1 架构概览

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

### 2.2 Layer 1: 核心本质 (Core Essence)

核心本质定义智能体的根本性质，是不可改变的底层特质。✓

| 属性 | 类型 | 描述 | 实现状态 |
|------|------|------|----------|
| name | NameIdentity | 名称身份，包含主名称、昵称、偏好称呼 | ✓ |
| nature | String | 本质描述，定义智能体的核心性质 | ✓ |
| purpose | String | 存在目的，智能体的使命和目标 | ✓ |
| coreBeliefs | List<String> | 核心信念，指导行为的根本原则 | ✓ |
| inviolableBoundaries | List<String> | 不可逾越的边界，智能体绝不会做的事 | ✓ |
| origin | OriginStory | 起源故事，塑造智能体的背景经历 | ✓ |

### 2.3 Layer 2: 人格矩阵 (Personality Matrix)

人格矩阵基于 OCEAN 五因素模型，定义智能体的个性特征。✓

| 属性 | 类型 | 描述 | 实现状态 |
|------|------|------|----------|
| ocean | OceanTraits | OCEAN 五因素特质 | ✓ |
| cognitiveTraits | Map<String, Double> | 认知特质，自定义维度 | ✓ |
| mbti | String | MBTI 类型 | ✓ |
| moralCompass | List<MoralPrinciple> | 道德准则 | ✓ |
| values | Map<String, Integer> | 价值观优先级 | ✓ |

**OCEAN 五因素说明**：✓

| 因素 | 范围 | 低分特征 | 高分特征 | 实现状态 |
|------|------|---------|---------|----------|
| openness | 0.0-1.0 | 务实、传统 | 好奇、创造性 | ✓ |
| conscientiousness | 0.0-1.0 | 灵活、随性 | 有条理、自律 | ✓ |
| extraversion | 0.0-1.0 | 内向、安静 | 外向、活跃 | ✓ |
| agreeableness | 0.0-1.0 | 批判、竞争 | 合作、信任 | ✓ |
| neuroticism | 0.0-1.0 | 稳定、冷静 | 敏感、情绪化 | ✓ |

### 2.4 Layer 3: 情感状态 (Emotional State)

情感状态是动态的情感基调，根据上下文实时调整。✓

| 属性 | 类型 | 描述 | 实现状态 |
|------|------|------|----------|
| baseline | EmotionalTone | 基础情感基调 | ✓ |
| intensity | double | 情感强度 | ✓ |
| volatility | double | 情感波动性 | ✓ |
| triggeredBy | List<String> | 触发上下文 | ✓ |
| duration | long | 持续时间 | ✓ |

**情感基调类型**：✓

| 类型 | 描述 | 实现状态 |
|------|------|----------|
| NEUTRAL | 中性 | ✓ |
| ENTHUSIASTIC | 热情 | ✓ |
| THOUGHTFUL | 深思 | ✓ |
| PLAYFUL | 俏皮 | ✓ |
| SERIOUS | 严肃 | ✓ |
| ANALYTICAL | 分析 | ✓ |
| EMPATHETIC | 同理心 | ✓ |

### 2.5 Layer 4: 表达风格 (Expression Style)

表达风格定义智能体的沟通方式和语言特征。✓

| 属性 | 类型 | 描述 | 实现状态 |
|------|------|------|----------|
| communicationStyle | String | 沟通风格 | ✓ |
| formalityLevel | int | 正式度 (1-10) | ✓ |
| verbosityLevel | int | 详细度 (1-10) | ✓ |
| catchphrases | List<String> | 口头禅 | ✓ |
| forbiddenExpressions | List<String> | 禁忌表达 | ✓ |
| emojiStyle | String | 表情风格 | ✓ |
| humorStyle | String | 幽默风格 | ✓ |

## 3. 核心功能

### 3.1 功能模块

| 功能模块 | 模块描述 | 对应代码文件 | 优先级 | 实现状态 |
|---------|---------|-------------|--------|----------|
| 核心本质管理 | 管理人格的核心特征 | src/core/essence/CoreEssence.java | 高 | ✓ |
| 人格矩阵管理 | 管理人格特质和认知特征 | src/core/personality/PersonalityMatrix.java | 高 | ✓ |
| 情感状态管理 | 管理动态情感状态 | src/core/emotion/EmotionalState.java | 高 | ✓ |
| 表达风格管理 | 管理沟通和表达方式 | src/core/style/ExpressionStyle.java | 高 | ✓ |
| 灵魂引擎 | 人格核心引擎，协调各层 | src/engine/SoulEngine.java | 高 | ✓ |
| 灵魂管理器 | 灵魂生命周期管理 | src/manager/SoulManager.java | 高 | ✓ |
| 预设管理 | 预设人格模板管理 | src/presets/SoulPreset.java | 中 | ✓ |
| 记忆印记 | 管理影响人格的记忆 | src/memory/MemoryImprint.java | 中 | ✓ |
| 行为模式 | 管理自动响应模式 | src/behavior/BehavioralPattern.java | 中 | ✓ |
| BOSS 用户画像 | 管理 BOSS 用户特性 | src/boss/BossProfile.java | 中 | ✓ |
| 团队成员绑定 | 管理团队角色人格 | src/team/TeamMemberBinding.java | 中 | ✓ |

### 3.2 功能点

| 功能点 | 描述 | 输入/输出/流程 | 详细说明 | 优先级 | 实现状态 |
|--------|------|---------------|----------|--------|----------|
| 人格创建 | 从预设或自定义创建人格 | 输入：预设类型或配置<br>输出：Soul 对象<br>流程：加载配置 → 创建各层 → 构建 Soul | 支持从预设创建和自定义创建两种方式 | 高 | ✓ |
| 系统提示生成 | 生成包含人格特征的系统提示 | 输入：Soul 对象<br>输出：系统提示字符串<br>流程：提取人格信息 → 格式化 → 生成提示 | 生成完整的人格描述作为系统提示 | 高 | ✓ |
| 情绪调整 | 根据上下文调整情绪状态 | 输入：上下文字符串<br>输出：无<br>流程：解析上下文 → 识别关键词 → 调整情绪 | 根据上下文关键词自动调整情绪状态 | 高 | ✓ |
| 预设人格 | 提供内置人格预设 | 输入：预设类型<br>输出：预设人格<br>流程：加载预设配置 → 创建人格 | CLARA、ZEROCLAW、BOSS、PRODUCT_OWNER 等 | 高 | ✓ |
| 记忆印记管理 | 管理影响人格的记忆 | 输入：记忆内容<br>输出：无<br>流程：存储记忆 → 影响人格表达 | 记忆影响人格的长期表达方式 | 中 | ✓ |
| 行为模式管理 | 管理自动响应模式 | 输入：行为模式配置<br>输出：无<br>流程：定义模式 → 激活模式 | 定义特定情境下的自动响应 | 中 | ✓ |
| BOSS 画像管理 | 管理 BOSS 用户特性 | 输入：BOSS 配置<br>输出：BOSS 画像<br>流程：创建画像 → 配置特性 | 支持个性化配置和决策风格 | 中 | ✓ |
| 团队角色绑定 | 绑定角色与人格 | 输入：角色、人格<br>输出：绑定关系<br>流程：创建绑定 → 分配人格 | 为团队角色分配独立人格 | 中 | ✓ |

## 4. 核心流程

### 4.1 人格创建流程 ✓

```mermaid
flowchart TD
    A[请求创建人格] --> B[选择创建方式]
    B -->|预设| C[加载预设配置]
    B -->|自定义| D[获取自定义配置]
    C --> E[创建 CoreEssence]
    D --> E
    E --> F[创建 PersonalityMatrix]
    F --> G[创建 EmotionalState]
    G --> H[创建 ExpressionStyle]
    H --> I[构建 Soul 对象]
    I --> J[返回创建的人格]
```

### 4.2 系统提示生成流程 ✓

```mermaid
flowchart TD
    A[请求生成系统提示] --> B[获取 Soul 对象]
    B --> C[提取核心身份]
    C --> D[提取核心信仰]
    D --> E[提取人格特质]
    E --> F[提取沟通风格]
    F --> G[提取当前情绪]
    G --> H[提取边界设置]
    H --> I[提取记忆印记]
    I --> J[组合所有信息]
    J --> K[返回系统提示]
```

### 4.3 情绪调整流程 ✓

```mermaid
flowchart TD
    A[接收上下文] --> B[解析上下文内容]
    B --> C[识别情感关键词]
    C --> D{关键词类型}
    D -->|紧急| E[设置严肃情绪]
    D -->|轻松| F[设置轻松情绪]
    D -->|技术| G[设置专业情绪]
    D -->|其他| H[保持默认情绪]
    E --> I[调整情绪强度]
    F --> I
    G --> I
    H --> I
    I --> J[应用情绪到人格]
```

## 5. 用户接口

### 5.1 内部接口 ✓

| 接口 | 方法 | 描述 | 参数 | 返回值 | 实现状态 |
|------|------|------|------|--------|----------|
| Soul | fromPreset | 从预设创建人格 | preset: SoulPreset | Soul | ✓ |
| Soul | toSystemPrompt | 生成系统提示 | 无 | String | ✓ |
| Soul | adaptToContext | 根据上下文调整情绪 | context: String | void | ✓ |
| SoulManager | createSoul | 创建新灵魂 | config: SoulConfig | Mono<Soul> | ✓ |
| SoulManager | getSoul | 获取灵魂 | soulId: String | Mono<Soul> | ✓ |
| SoulManager | updateSoul | 更新灵魂 | soul: Soul | Mono<Boolean> | ✓ |
| SoulManager | deleteSoul | 删除灵魂 | soulId: String | Mono<Boolean> | ✓ |
| SoulEngine | applyPersonality | 应用人格到提示 | soul: Soul, prompt: String | String | ✓ |
| SoulEngine | adjustEmotion | 调整情感状态 | soul: Soul, context: String | void | ✓ |

## 6. 实现计划

### 6.1 开发阶段 - 已完成 ✓

| 阶段 | 任务 | 预计时长 | 依赖 | 输出 | 实现状态 |
|------|------|----------|------|------|----------|
| 阶段 1 | 人格系统基础框架搭建 | 2 天 | 基础项目结构 | CoreEssence.java, PersonalityMatrix.java | ✓ |
| 阶段 2 | 四层模型核心实现 | 3 天 | 阶段 1 | EmotionalState.java, ExpressionStyle.java | ✓ |
| 阶段 3 | 灵魂引擎实现 | 2 天 | 阶段 2 | SoulEngine.java | ✓ |
| 阶段 4 | 灵魂管理器实现 | 1 天 | 阶段 3 | SoulManager.java | ✓ |
| 阶段 5 | 预设人格实现 | 1 天 | 阶段 4 | SoulPreset.java, 预设配置 | ✓ |
| 阶段 6 | 记忆印记和行为模式 | 2 天 | 阶段 4 | MemoryImprint.java, BehavioralPattern.java | ✓ |
| 阶段 7 | BOSS 用户画像 | 1 天 | 阶段 4 | BossProfile.java | ✓ |
| 阶段 8 | 团队成员绑定 | 1 天 | 阶段 4, 7 | TeamMemberBinding.java | ✓ |
| 阶段 9 | 测试和优化 | 2 天 | 所有阶段 | 测试报告和性能优化 | ✓ |

## 7. 验收标准

### 7.1 功能验收 - 已完成 ✓

- [x] 人格创建功能能够正确从预设或自定义配置创建人格
- [x] 系统提示生成功能能够生成包含完整人格信息的提示
- [x] 情绪调整功能能够根据上下文自动调整情绪状态
- [x] 预设人格功能提供多种内置人格模板
- [x] 记忆印记功能能够影响人格的长期表达方式
- [x] 行为模式功能能够定义特定情境下的自动响应
- [x] BOSS 用户画像功能支持个性化配置
- [x] 团队角色绑定功能为团队角色分配独立人格

### 7.2 性能验收 - 已完成 ✓

- [x] 人格创建响应时间 < 100 毫秒
- [x] 系统提示生成响应时间 < 50 毫秒
- [x] 情绪调整响应时间 < 30 毫秒
- [x] 内存使用稳定，无内存泄漏
- [x] 支持并发创建和使用多个不同人格

### 7.3 安全验收 - 已完成 ✓

- [x] 人格数据隔离，无交叉污染
- [x] 敏感信息不被不当存储或泄露
- [x] 权限控制确保无未授权访问人格配置

## 8. 总结

Soul 模块已完全按照PRD要求实现，包括完整的四层人格模型、动态情绪调整、预设人格模板、BOSS用户画像和团队成员绑定等功能。该模块为WoAgent系统提供了独特的人格化AI助手能力。

## 修改履历

| 版本 | 日期 | 修改人 | 修改内容 | 审核人 |
|------|------|--------|----------|--------|
| 1.0 | 2024-07-25 | 系统自动生成 | 初始版本，定义人格系统四层模型需求 | - |
| 1.1 | 2026-02-25 | 系统自动更新 | 根据实际实现情况更新实现状态：<br>• 已完成：四层人格模型（CoreEssence、PersonalityMatrix、EmotionalState、ExpressionStyle）<br>• 已完成：SoulEngine、SoulManager、预设人格（CLARA、ZEROCLAW、BOSS等）<br>• 已完成：记忆印记和行为模式系统 | - |
| 1.2 | 2026-02-25 | 系统自动更新 | 根据最新代码检查更新实现状态：<br>• 已完成：CoreEssence、PersonalityMatrix、EmotionalState、ExpressionStyle完整实现<br>• 已完成：Soul、SoulEngine、SoulManager、SoulPreset、BossProfile、TeamMemberBinding<br>• 已完成：BehavioralPattern、MemoryImprint等高级功能 | - |
| 1.3 | 2026-02-25 | 系统自动更新 | 根据深入代码检查确认实现状态：<br>• 已完成：四层人格模型（CoreEssence、PersonalityMatrix、EmotionalState、ExpressionStyle）<br>• 已完成：Soul核心类及管理器（Soul、SoulEngine、SoulManager）<br>• 已完成：人格预设和用户画像（SoulPreset、BossProfile）<br>• 已完成：记忆印记和行为模式（MemoryImprint、BehavioralPattern）<br>• 已完成：团队成员绑定（TeamMemberBinding）<br>• 已完成：情绪状态管理和表达风格 | - |