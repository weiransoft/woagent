# WoAgent 成本模块产品需求文档 (PRD)

## 1. 产品概览

成本模块是 WoAgent 系统的重要组件，负责跟踪和管理 AI 服务的使用成本，确保系统在预算范围内运行。

- 该模块提供详细的成本跟踪、预算管理和使用统计功能，帮助用户监控和控制 AI 服务的支出
- 支持多供应商、多计费模式（Token、次数、包月）、多币种
- 支持按会话、日、月等时间周期聚合成本数据，提供多维度的成本分析
- 使用 AOP（面向切面编程）实现自动成本跟踪，无需修改业务代码
- 支持预算限制达到后自动切换到其他供应商，确保服务连续性
- 目标是实现一个准确、可靠、灵活的成本管理系统，帮助用户合理规划和控制 AI 服务的使用成本

## 2. 核心功能

### 2.1 多供应商成本跟踪

**功能描述**：支持多个 AI 服务供应商的成本跟踪，每个供应商可以有不同的定价策略和计费模式。

**实现细节**：
- 支持注册多个供应商的定价配置
- 每个供应商可以设置独立的计费模式（Token、次数、包月、混合）
- 支持供应商优先级配置
- 记录每次 API 调用的供应商信息
- 按供应商汇总成本和使用情况

**使用场景**：
- 用户同时使用 OpenAI、Anthropic、Google Gemini 等多个供应商
- 根据不同供应商的定价策略选择最优方案
- 监控各供应商的使用情况和成本

### 2.2 多计费模式支持

**功能描述**：支持多种计费模式，适应不同供应商的定价策略。

**计费模式**：

1. **按 Token 计费 (TOKEN_BASED)**
   - 根据输入和输出的 token 数量计算成本
   - 支持输入和输出 token 的不同单价
   - 适用于 OpenAI、Anthropic 等主流供应商

2. **按次数计费 (REQUEST_BASED)**
   - 每次调用固定费用
   - 不考虑 token 数量
   - 适用于某些固定价格的 API

3. **包月计费 (MONTHLY_SUBSCRIPTION)**
   - 固定月费，包含一定额度的使用量
   - 超出部分按超额价格计费
   - 适用于订阅制服务

4. **混合计费 (HYBRID)**
   - 结合多种计费方式
   - 例如：基础费用 + Token 费用
   - 适用于复杂的定价策略

**实现细节**：
- 每个供应商可以配置不同的计费模式
- 支持同一供应商下不同模型的不同定价
- 自动根据计费模式计算成本
- 提供计费模式切换功能

**使用场景**：
- OpenAI 使用按 Token 计费
- 某些本地模型使用按次数计费
- 企业级服务使用包月计费

### 2.3 多币种支持

**功能描述**：支持多种货币，方便不同地区的用户使用。

**支持的货币**：
- 美元 (USD)
- 人民币 (CNY)
- 欧元 (EUR)
- 日元 (JPY)
- 英镑 (GBP)
- 港币 (HKD)

**实现细节**：
- 每个供应商可以设置不同的货币类型
- 成本记录包含货币信息
- 预算配置支持指定货币
- 提供货币符号显示
- 支持货币转换（可选）

**使用场景**：
- 中国用户使用人民币设置预算
- 美国用户使用美元设置预算
- 欧洲用户使用欧元设置预算

### 2.4 预算管理与自动切换

**功能描述**：设置和管理 AI 服务的使用预算，包括每日和每月限额。当预算达到限制时，自动切换到备选供应商。

**实现细节**：
- 支持设置每日和每月的预算限额
- 支持多币种预算设置
- 在请求前检查预算，防止超出限额
- 当接近预算限额时发出警告
- 支持预算覆盖功能，允许用户在必要时超出预算
- 支持配置备选供应商列表（按优先级排序）
- 当预算超出时，自动切换到下一个可用的供应商
- 支持供应商健康检查，确保切换到健康的供应商

**使用场景**：
- 用户设置每日预算为 10 美元
- 当 OpenAI 的使用达到 8 美元时发出警告
- 当 OpenAI 的使用达到 10 美元时，自动切换到 Anthropic
- 确保服务连续性，避免因预算限制而中断

### 2.5 AOP 自动成本跟踪

**功能描述**：使用 AOP（面向切面编程）实现自动成本跟踪，无需修改业务代码。

**实现细节**：
- 使用 Spring AOP 实现切面
- 通过 `@TrackCost` 注解标记需要跟踪成本的方法
- 自动拦截方法调用，记录成本信息
- 支持响应式编程（Reactor）
- 自动从方法参数中提取供应商、模型等信息
- 自动从响应中提取 token 使用情况
- 支持预算检查和自动供应商切换

**使用场景**：
- 在 ModelProvider 的 infer 方法上添加 `@TrackCost` 注解
- 自动跟踪所有 API 调用的成本
- 无需在业务代码中添加成本跟踪逻辑

### 2.6 成本汇总与分析

**功能描述**：提供多维度的成本汇总和分析功能。

**实现细节**：
- 按会话、日、月聚合成本数据
- 按供应商汇总成本和使用情况
- 按模型类型汇总成本和使用情况
- 计算总 token 使用量和请求次数
- 生成详细的成本报告
- 提供成本趋势分析
- 计算平均每次请求的成本和 token 数量

**使用场景**：
- 用户需要了解系统的成本使用情况
- 生成成本分析报告
- 优化供应商和模型选择

### 2.7 成本存储与持久化

**功能描述**：将成本记录持久化存储，确保数据安全和可追溯性。

**实现细节**：
- 使用 JSONL 格式存储成本记录
- 使用读写锁保证并发安全
- 支持按日期、会话、供应商、模型等条件查询
- 支持删除过期记录
- 确保数据写入的原子性和持久性
- 处理存储文件的创建和管理

**使用场景**：
- 系统运行过程中持续存储成本记录
- 确保数据不丢失，便于后续分析和审计
- 支持系统重启后恢复成本数据

## 3. 核心流程

### 3.1 成本跟踪流程（AOP）

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant AOP as CostTrackingAspect
    participant Tracker as CostTracker
    participant Storage as CostStorage
    participant Provider as ModelProvider

    Client->>Provider: API 调用请求
    Note over Provider: 方法标记了 @TrackCost
    AOP->>AOP: 拦截方法调用
    AOP->>Tracker: 检查预算
    Tracker-->>AOP: 预算检查结果
    alt 预算超出
        AOP-->>Client: 返回预算超出错误
        AOP->>Tracker: 切换到备选供应商
    else 预算允许
        AOP->>Provider: 执行方法
        Provider-->>AOP: 返回响应
        AOP->>AOP: 提取 token 使用情况
        AOP->>AOP: 计算成本
        AOP->>Tracker: 记录使用情况
        Tracker->>Storage: 持久化存储
        AOP-->>Client: 返回响应
    end
```

### 3.2 预算检查与供应商切换流程

```mermaid
flowchart TD
    A[API 调用请求] --> B[检查成本跟踪是否启用]
    B -->|否| C[直接允许请求]
    B -->|是| D[检查预算]
    D --> E{预算检查结果}
    E -->|允许| F[执行 API 调用]
    E -->|警告| G[执行 API 调用并发出警告]
    E -->|超出| H{是否启用自动切换}
    H -->|是| I[获取备选供应商]
    I --> J{备选供应商可用}
    J -->|是| K[切换到备选供应商]
    K --> F
    J -->|否| L[返回预算超出错误]
    H -->|否| L
    F --> M[记录使用情况]
    G --> M
    M --> N[计算成本]
    N --> O[持久化存储]
    O --> P[更新聚合数据]
    P --> Q[返回 API 响应]
    L --> R[返回预算超出错误]
```

### 3.3 多供应商成本管理流程

1. **供应商注册**：系统启动时注册所有供应商的定价配置
2. **供应商选择**：根据优先级和可用性选择供应商
3. **成本跟踪**：每次 API 调用后记录成本和供应商信息
4. **预算监控**：实时监控各供应商的成本使用情况
5. **自动切换**：当某个供应商超出预算时，自动切换到备选供应商
6. **成本汇总**：按供应商汇总成本和使用情况

## 4. 用户接口

### 4.1 配置接口

**配置文件**：`~/.WoAgent/config.yaml` 中的 `cost` 部分

**主要配置项**：

```yaml
cost:
  # 是否启用成本跟踪
  enabled: true
  
  # 默认货币
  default_currency: USD
  
  # 预算配置
  budget:
    # 货币类型
    currency: USD
    # 每日预算限额
    daily_limit: 10.0
    # 每月预算限额
    monthly_limit: 300.0
    # 警告阈值（百分比）
    warning_threshold: 80.0
    # 是否允许超出预算
    allow_override: false
    # 是否启用自动切换供应商
    auto_switch_provider: true
    # 备选供应商列表（按优先级排序）
    fallback_providers:
      - anthropic
      - google
  
  # 供应商定价配置
  providers:
    openai:
      # 是否启用
      enabled: true
      # 优先级（数字越小优先级越高）
      priority: 1
      # 计费模式
      billing_mode: token_based
      # 货币类型
      currency: USD
      # 输入 token 单价（每 1000 token）
      input_token_price: 0.0015
      # 输出 token 单价（每 1000 token）
      output_token_price: 0.002
      # 模型价格映射
      model_pricing:
        gpt-4:
          input_token_price: 0.03
          output_token_price: 0.06
        gpt-3.5-turbo:
          input_token_price: 0.0015
          output_token_price: 0.002
    
    anthropic:
      enabled: true
      priority: 2
      billing_mode: token_based
      currency: USD
      input_token_price: 0.0008
      output_token_price: 0.0024
    
    google:
      enabled: true
      priority: 3
      billing_mode: monthly_subscription
      currency: USD
      monthly_price: 20.0
      monthly_token_limit: 1000000
      overage_token_price: 0.001
```

### 4.2 程序接口

**成本跟踪器初始化**：
```java
CostTracker costTracker = new CostTracker();
costTracker.setEnabled(true);
costTracker.setDefaultCurrency(Currency.USD);

// 注册供应商定价
ProviderPricing openaiPricing = new ProviderPricing();
openaiPricing.setProviderName("openai");
openaiPricing.setBillingMode(BillingMode.TOKEN_BASED);
openaiPricing.setCurrency(Currency.USD);
openaiPricing.setInputTokenPrice(new BigDecimal("0.0015"));
openaiPricing.setOutputTokenPrice(new BigDecimal("0.002"));
costTracker.registerProviderPricing(openaiPricing);

// 设置预算配置
BudgetConfig budgetConfig = new BudgetConfig();
budgetConfig.setCurrency(Currency.USD);
budgetConfig.setDailyLimit(new BigDecimal("10.0"));
budgetConfig.setMonthlyLimit(new BigDecimal("300.0"));
budgetConfig.setWarningThreshold(80.0);
budgetConfig.setAutoSwitchProvider(true);
budgetConfig.setFallbackProviders(Arrays.asList("anthropic", "google"));
costTracker.setBudgetConfig(budgetConfig);
```

**预算检查**：
```java
BudgetCheckResult result = costTracker.checkBudget(
    "openai", 
    "gpt-4", 
    1000,  // input tokens
    500     // output tokens
);

if (result.isAllowed()) {
    // 允许请求
    if (result.isWarning()) {
        System.out.println("警告: " + result.getWarningMessage());
    }
} else if (result.isExceeded()) {
    // 超出预算
    System.out.println("超出预算: " + result.getWarningMessage());
    if (result.shouldSwitchProvider()) {
        String suggestedProvider = result.getSuggestedProvider();
        costTracker.setCurrentProvider(suggestedProvider);
    }
}
```

**记录使用**：
```java
CostRecord record = new CostRecord();
record.setId(UUID.randomUUID().toString());
record.setSessionId(sessionId);
record.setProviderName("openai");
record.setModelName("gpt-4");
record.setBillingMode(BillingMode.TOKEN_BASED);
record.setCurrency(Currency.USD);
record.setInputTokens(1000);
record.setOutputTokens(500);
record.setRequestTime(LocalDateTime.now());
record.setResponseTime(LocalDateTime.now());

boolean success = costTracker.recordUsage(record);
```

**获取成本汇总**：
```java
CostSummary summary = costTracker.getSummary();

System.out.println("每日成本: " + summary.getDailyCost());
System.out.println("每月成本: " + summary.getMonthlyCost());
System.out.println("总请求数: " + summary.getTotalRequests());
System.out.println("总 token 数: " + summary.getTotalTokens());

// 按模型统计
for (ModelStats stats : summary.getModelStats()) {
    System.out.println("模型: " + stats.getModelName());
    System.out.println("  请求数: " + stats.getRequestCount());
    System.out.println("  Token 数: " + stats.getTotalTokens());
    System.out.println("  成本: " + stats.getTotalCost());
}
```

### 4.3 AOP 注解使用

**在 ModelProvider 方法上添加注解**：
```java
@Component
public class OpenAIProvider implements ModelProvider {
    
    @TrackCost(
        providerName = "openai",
        modelNameParam = "modelName",
        inputParam = "input",
        checkBudget = true
    )
    @Override
    public Mono<ModelResponse> infer(String modelName, ModelInput input, Map<String, Object> config) {
        // 业务逻辑
        // 成本跟踪由 AOP 自动处理
    }
}
```

## 5. 实现计划

### 5.1 技术选型

- **开发语言**：Java 17 LTS
- **框架**：Spring Boot 3.x
- **AOP 框架**：Spring AOP + AspectJ
- **响应式编程**：Project Reactor
- **存储格式**：JSONL
- **日期时间处理**：Java 8+ DateTime API
- **并发控制**：Java 并发库（ReentrantReadWriteLock）
- **序列化**：Jackson 库
- **文件操作**：Java NIO.2

### 5.2 核心类设计

| 类名 | 描述 | 职责 |
|------|------|------|
| `CostTracker` | 成本跟踪器 | 管理成本跟踪、预算检查和供应商切换 |
| `CostStorage` | 成本存储 | 持久化存储成本记录 |
| `CostRecord` | 成本记录 | 存储详细的成本记录 |
| `CostSummary` | 成本汇总 | 提供成本汇总数据 |
| `ModelStats` | 模型统计 | 提供特定模型的使用统计 |
| `ProviderPricing` | 供应商定价 | 定义供应商的计费模式和价格 |
| `ModelPricing` | 模型价格 | 定义单个模型的价格信息 |
| `BudgetConfig` | 预算配置 | 定义成本预算限制和警告阈值 |
| `BudgetCheckResult` | 预算检查结果 | 表示预算检查的结果 |
| `CostTrackingAspect` | 成本跟踪切面 | 使用 AOP 自动跟踪成本 |
| `TrackCost` | 成本跟踪注解 | 标记需要跟踪成本的方法 |
| `BillingMode` | 计费模式枚举 | 定义不同的计费方式 |
| `Currency` | 货币类型枚举 | 支持多种货币 |

### 5.3 关键方法实现

#### `CostTracker.checkBudget(String providerName, String modelName, int inputTokens, int outputTokens)`

**功能**：检查请求是否在预算范围内

**参数**：
- `providerName`：供应商名称
- `modelName`：模型名称
- `inputTokens`：输入 token 数量
- `outputTokens`：输出 token 数量

**返回值**：`BudgetCheckResult` 对象，表示预算检查结果

**实现步骤**：
1. 检查成本跟踪是否启用
2. 获取供应商定价配置
3. 计算预估成本
4. 获取当前的每日和每月成本
5. 检查是否超出每日限额
6. 检查是否超出每月限额
7. 检查是否接近预算阈值
8. 返回相应的预算检查结果

#### `CostTracker.recordUsage(CostRecord record)`

**功能**：记录 API 使用情况

**参数**：`CostRecord` 对象，包含使用详情

**返回值**：`boolean` 表示记录是否成功

**实现步骤**：
1. 检查成本跟踪是否启用
2. 验证使用记录的有效性
3. 计算总 token 数量和总成本
4. 将记录持久化到存储
5. 更新成本缓存
6. 返回记录结果

#### `CostTracker.getSummary()`

**功能**：获取成本汇总信息

**参数**：无

**返回值**：`CostSummary` 对象，包含详细的成本汇总数据

**实现步骤**：
1. 获取当前的每日和每月成本
2. 获取所有成本记录
3. 统计总 token 使用量和请求数
4. 按模型汇总数据
5. 构建并返回成本汇总对象

#### `CostTrackingAspect.trackCost(ProceedingJoinPoint joinPoint, TrackCost trackCost)`

**功能**：AOP 切面，自动跟踪成本

**参数**：
- `joinPoint`：连接点，包含方法调用信息
- `trackCost`：成本跟踪注解

**返回值**：方法执行结果

**实现步骤**：
1. 检查成本跟踪是否启用
2. 从方法参数中提取供应商、模型等信息
3. 检查预算
4. 记录请求时间
5. 执行目标方法
6. 从响应中提取 token 使用情况
7. 计算成本
8. 记录使用情况
9. 返回响应

## 6. 测试计划

### 6.1 单元测试

- **测试计费模式**：测试不同计费模式的成本计算
- **测试多供应商**：测试多供应商的成本跟踪和切换
- **测试预算检查**：测试预算检查的各种场景（允许、警告、超出）
- **测试成本存储**：测试成本记录的持久化和读取
- **测试成本汇总**：测试成本汇总功能的正确性
- **测试多币种**：测试不同货币的成本计算和显示
- **测试并发安全**：测试并发访问成本存储的安全性

### 6.2 集成测试

- **测试完整成本跟踪流程**：测试从 API 调用到成本记录的完整流程
- **测试 AOP 切面**：测试 AOP 切面的正确拦截和处理
- **测试预算管理**：测试预算设置和管理的完整流程
- **测试供应商切换**：测试预算超出时的自动供应商切换
- **测试多模型成本跟踪**：测试同时使用多个模型时的成本跟踪
- **测试存储持久化**：测试系统重启后成本数据的恢复

### 6.3 测试脚本

- **成本跟踪测试**：`tests/scripts/test_cost_tracking.sh`
- **预算管理测试**：`tests/scripts/test_budget_management.sh`
- **供应商切换测试**：`tests/scripts/test_provider_switching.sh`
- **成本汇总测试**：`tests/scripts/test_cost_summary.sh`

## 7. 风险评估

### 7.1 潜在风险

- **成本计算准确性**：不同供应商的定价策略可能不同，成本计算可能存在误差
- **存储性能**：大量的成本记录可能导致存储文件过大，影响性能
- **并发访问**：多线程并发访问成本存储可能导致数据不一致
- **预算检查延迟**：预算检查可能增加 API 调用的延迟
- **配置错误**：用户配置错误可能导致成本跟踪不准确或预算设置不合理
- **供应商切换失败**：备选供应商不可用时可能导致服务中断
- **货币汇率波动**：多币种情况下，汇率波动可能影响成本比较

### 7.2 风险缓解措施

- **成本计算验证**：实现成本计算的验证机制，确保计算结果的准确性
- **存储优化**：实现存储文件的轮转和压缩机制，控制文件大小
- **并发控制**：使用线程安全的存储访问机制，确保数据一致性
- **预算检查优化**：优化预算检查的性能，减少对 API 调用延迟的影响
- **配置验证**：在加载配置时验证配置的有效性，提供详细的错误信息
- **供应商健康检查**：在切换前检查备选供应商的健康状态
- **汇率更新机制**：定期更新汇率，确保成本比较的准确性

### 7.3 边界情况处理

- **零 token 使用**：处理输入或输出 token 为零的情况
- **负成本**：处理可能出现的负成本计算结果
- **无限成本**：处理可能出现的无限成本计算结果
- **存储文件损坏**：处理存储文件损坏的情况，确保系统能够正常运行
- **磁盘空间不足**：处理磁盘空间不足的情况，避免系统崩溃
- **所有供应商不可用**：处理所有备选供应商都不可用的情况
- **预算配置冲突**：处理每日和每月预算配置冲突的情况

## 8. 总结

成本模块是 WoAgent 系统的重要组成部分，通过提供详细的成本跟踪、预算管理和使用统计功能，帮助用户监控和控制 AI 服务的支出。

该模块的核心价值在于：

- **成本透明度**：提供详细的成本跟踪和分析，使 AI 服务的使用成本更加透明
- **预算控制**：通过设置和管理预算，帮助用户控制 AI 服务的支出，避免意外的高额费用
- **多供应商支持**：支持多个供应商的成本跟踪和自动切换，提高服务可用性和成本效益
- **灵活计费**：支持多种计费模式，适应不同供应商的定价策略
- **多币种支持**：支持多种货币，方便不同地区的用户使用
- **使用优化**：通过成本分析，帮助用户优化 AI 服务的使用方式，提高成本效益
- **数据可靠性**：通过持久化存储和数据验证，确保成本数据的准确性和可靠性
- **开发便捷**：使用 AOP 实现自动成本跟踪，无需修改业务代码

通过实现成本模块，WoAgent 系统将能够更好地满足用户对成本管理的需求，为用户提供更加经济、高效、可靠的 AI 服务体验。
