# WoAgent 安全模块详细设计文档 - v2.0

## 1. 概述

本文档详细描述 WoAgent 安全模块的设计与实现，特别针对 OpenClaw 安全风险进行加固，包括工具机制安全加固、工具指令执行风险管控和 BOSS 审批流程。

### 1.1 设计目标

- **多层安全防护**：基于深度防御原则，构建多层安全防护体系
- **工具安全管控**：对工具执行进行全流程安全管控
- **审批流程集成**：高风险操作必须经过 BOSS 审批
- **可审计可追溯**：所有安全事件完整记录，支持审计追溯
- **最小权限原则**：默认最小权限，按需授权

### 1.2 风险应对矩阵

基于 OpenClaw 安全事件分析，我们制定以下风险应对方案：

| 风险 | 应对措施 | 实现模块 | 优先级 |
|------|---------|---------|--------|
| 默认高权限 | 最小权限原则、权限白名单 | PermissionManager | 高 |
| 认证令牌泄露 | 令牌加密、WebSocket验证、CSRF防护 | TokenProvider | 高 |
| 供应链投毒 | 工具签名验证、安全扫描 | SupplyChainSecurity | 高 |
| 提示词注入 | 输入检测、输出过滤、指令隔离 | PromptInjectionGuard | 高 |
| 网络暴露 | 默认绑定localhost、强制认证 | NetworkSecurityManager | 高 |
| 沙箱逃逸 | 多层沙箱、资源限制、系统调用过滤 | SandboxManager | 高 |
| 社会工程 | 操作确认、用户提示、教育文档 | ApprovalManager | 中 |

---

## 2. 安全模块架构设计

### 2.1 模块结构

```
WoAgent-security/
├── pom.xml
└── src/main/java/com/WoAgent/security/
    ├── auth/                      # 认证模块
    │   ├── AuthenticationManager.java
    │   ├── AuthenticationProvider.java
    │   └── TokenProvider.java
    ├── authz/                     # 授权模块
    │   ├── AuthorizationManager.java
    │   ├── PermissionEvaluator.java
    │   ├── RoleManager.java
    │   └── ToolPermissionManager.java  # 工具权限管理
    ├── audit/                     # 审计模块
    │   ├── AuditLogger.java
    │   ├── AuditEvent.java
    │   └── AuditStore.java
    ├── encryption/                # 加密模块
    │   ├── EncryptionService.java
    │   └── KeyManager.java
    ├── sandbox/                   # 沙箱模块
    │   ├── SandboxManager.java
    │   ├── SandboxFactory.java
    │   ├── SandboxPolicy.java
    │   ├── SandboxConfig.java
    │   └── impl/
    │       ├── DockerSandbox.java
    │       ├── BubblewrapSandbox.java
    │       ├── FirejailSandbox.java
    │       ├── LandlockSandbox.java
    │       └── NoopSandbox.java
    ├── tools/                     # 工具安全管控模块
    │   ├── ToolRiskManager.java        # 工具风险管理器
    │   ├── RiskAssessment.java         # 风险评估结果
    │   ├── RiskLevel.java              # 风险等级枚举
    │   ├── ToolRiskRule.java           # 风险规则
    │   ├── CommandWhitelist.java       # 命令白名单
    │   └── ParameterValidator.java     # 参数验证器
    ├── approval/                  # 审批模块
    │   ├── BossApprovalManager.java    # BOSS审批管理器
    │   ├── ApprovalRequest.java        # 审批请求
    │   ├── ApprovalResult.java         # 审批结果
    │   ├── ApprovalStatus.java         # 审批状态
    │   ├── ApprovalWorkflow.java       # 审批工作流
    │   └── ApprovalNotifier.java       # 审批通知器
    ├── injection/                 # 提示词注入防护
    │   ├── PromptInjectionGuard.java   # 注入防护器
    │   ├── DetectionPattern.java        # 检测模式
    │   ├── DetectionResult.java        # 检测结果
    │   └── InputSanitizer.java         # 输入净化器
    ├── network/                   # 网络安全模块
    │   ├── NetworkSecurityManager.java # 网络安全管理器
    │   ├── BindingValidator.java        # 绑定验证器
    │   └── FirewallRule.java           # 防火墙规则
    ├── supplychain/               # 供应链安全
    │   ├── SupplyChainSecurity.java     # 供应链安全
    │   ├── PackageVerifier.java        # 包验证器
    │   ├── SignatureVerifier.java      # 签名验证器
    │   └── SecurityScanner.java        # 安全扫描器
    ├── policy/                    # 策略引擎
    │   ├── PolicyEngine.java            # 策略引擎
    │   ├── Policy.java                  # 策略定义
    │   ├── PolicyEvaluator.java         # 策略评估器
    │   └── PolicyContext.java           # 策略上下文
    ├── threat/                    # 威胁检测
    │   ├── ThreatDetector.java          # 威胁检测器
    │   ├── ThreatReport.java            # 威胁报告
    │   ├── AnomalyDetector.java         # 异常检测器
    │   └── BehaviorAnalyzer.java        # 行为分析器
    ├── monitor/                   # 安全监控
    │   ├── SecurityMonitor.java         # 安全监控器
    │   ├── AlertManager.java            # 告警管理器
    │   ├── MetricCollector.java         # 指标收集器
    │   └── SecurityDashboard.java       # 安全仪表盘
    ├── cert/                      # 证书管理
    │   ├── CertificateManager.java      # 证书管理器
    │   ├── TLSManager.java              # TLS管理器
    │   └── CertificateStore.java        # 证书存储
    ├── session/                   # 会话管理
    │   ├── SessionManager.java          # 会话管理器
    │   ├── SessionStore.java            # 会话存储
    │   └── SessionValidator.java        # 会话验证器
    └── SecurityConfig.java              # 安全配置
```

### 2.2 核心类设计

#### 2.2.1 ToolRiskManager（工具风险管理器）

**职责**：评估工具执行风险，决定是否需要审批

**设计**：
```java
/**
 * 工具风险管理器
 * 负责评估工具执行的风险等级，根据风险等级决定是否需要审批
 */
public class ToolRiskManager {
    
    private final List<ToolRiskRule> riskRules;
    private final CommandWhitelist commandWhitelist;
    private final ParameterValidator parameterValidator;
    private final AuditLogger auditLogger;
    
    /**
     * 评估工具执行风险
     * 
     * @param toolId 工具ID
     * @param parameters 工具参数
     * @param principalId 主体ID
     * @return 风险评估结果
     */
    public Mono<RiskAssessment> evaluateRisk(
            String toolId,
            Map<String, Object> parameters,
            String principalId) {
        
        // 1. 获取工具元数据
        // 2. 检查工具是否在危险工具列表中
        // 3. 检查命令是否在白名单中（如果是Shell工具）
        // 4. 验证参数是否安全
        // 5. 应用风险规则
        // 6. 计算最终风险等级
        // 7. 记录审计日志
        // 8. 返回评估结果
    }
    
    /**
     * 检查是否需要审批
     * 
     * @param assessment 风险评估结果
     * @return 是否需要审批
     */
    public boolean requiresApproval(RiskAssessment assessment) {
        RiskLevel level = assessment.getRiskLevel();
        return level == RiskLevel.HIGH || level == RiskLevel.CRITICAL;
    }
    
    /**
     * 检查是否需要BOSS审批
     * 
     * @param assessment 风险评估结果
     * @return 是否需要BOSS审批
     */
    public boolean requiresBossApproval(RiskAssessment assessment) {
        return assessment.getRiskLevel() == RiskLevel.CRITICAL;
    }
}
```

#### 2.2.2 RiskLevel（风险等级枚举）

```java
/**
 * 风险等级枚举
 */
public enum RiskLevel {
    /**
     * 低风险：安全工具，无风险
     */
    LOW("低", false, false),
    
    /**
     * 中风险：有一定风险，需用户确认
     */
    MEDIUM("中", true, false),
    
    /**
     * 高风险：高风险，需要审批
     */
    HIGH("高", true, true),
    
    /**
     * 严重风险：极高风险，必须BOSS审批
     */
    CRITICAL("严重", true, true);
    
    private final String description;
    private final boolean requiresUserConfirmation;
    private final boolean requiresApproval;
    
    // 构造方法和getter
}
```

#### 2.2.3 RiskAssessment（风险评估结果）

```java
/**
 * 风险评估结果
 */
public class RiskAssessment {
    private final String toolId;
    private final RiskLevel riskLevel;
    private final String riskReason;
    private final List<String> riskMitigations;
    private final boolean requiresApproval;
    private final boolean requiresBossApproval;
    private final Map<String, Object> metadata;
    private final Instant assessmentTime;
    
    // 构造方法和getter
}
```

#### 2.2.4 BossApprovalManager（BOSS审批管理器）

**职责**：管理BOSS审批流程，包括审批请求创建、状态跟踪、通知等

**设计**：
```java
/**
 * BOSS审批管理器
 * 负责管理高风险操作的审批流程
 */
public class BossApprovalManager {
    
    private final ApprovalStore approvalStore;
    private final ApprovalWorkflow approvalWorkflow;
    private final ApprovalNotifier approvalNotifier;
    private final AuditLogger auditLogger;
    
    /**
     * 创建审批请求
     * 
     * @param request 审批请求
     * @return 审批ID
     */
    public Mono<String> createApproval(ApprovalRequest request) {
        // 1. 验证请求合法性
        // 2. 生成审批ID
        // 3. 保存审批请求
        // 4. 启动审批工作流
        // 5. 发送通知给BOSS
        // 6. 记录审计日志
        // 7. 返回审批ID
    }
    
    /**
     * 处理审批决策
     * 
     * @param approvalId 审批ID
     * @param decision 审批决策
     * @param approverId 审批者ID
     * @param comment 审批意见
     * @return 审批结果
     */
    public Mono<ApprovalResult> processApproval(
            String approvalId,
            ApprovalDecision decision,
            String approverId,
            String comment) {
        
        // 1. 验证审批者权限
        // 2. 获取审批请求
        // 3. 更新审批状态
        // 4. 执行决策（批准/拒绝）
        // 5. 通知请求者
        // 6. 记录审计日志
        // 7. 返回审批结果
    }
    
    /**
     * 等待审批结果
     * 
     * @param approvalId 审批ID
     * @param timeoutMs 超时时间（毫秒）
     * @return 审批结果
     */
    public Mono<ApprovalResult> waitForApproval(String approvalId, long timeoutMs) {
        // 1. 注册回调或轮询
        // 2. 等待审批完成或超时
        // 3. 返回审批结果
    }
    
    /**
     * 取消审批请求
     * 
     * @param approvalId 审批ID
     * @param requesterId 请求者ID
     */
    public Mono<Void> cancelApproval(String approvalId, String requesterId) {
        // 1. 验证请求者权限
        // 2. 更新审批状态为已取消
        // 3. 通知相关方
        // 4. 记录审计日志
    }
}
```

#### 2.2.5 ApprovalRequest（审批请求）

```java
/**
 * 审批请求
 */
public class ApprovalRequest {
    private final String id;
    private final String type;
    private final String requesterId;
    private final String toolId;
    private final Map<String, Object> parameters;
    private final RiskAssessment riskAssessment;
    private final String description;
    private final ApprovalStatus status;
    private final Instant createdAt;
    private final Instant expiresAt;
    private final Map<String, Object> context;
    
    // 构造方法和getter
}
```

#### 2.2.6 ApprovalStatus（审批状态枚举）

```java
/**
 * 审批状态枚举
 */
public enum ApprovalStatus {
    /**
     * 等待审批
     */
    PENDING,
    
    /**
     * 审批中
     */
    IN_REVIEW,
    
    /**
     * 已批准
     */
    APPROVED,
    
    /**
     * 已拒绝
     */
    REJECTED,
    
    /**
     * 审批超时
     */
    TIMEOUT,
    
    /**
     * 已取消
     */
    CANCELLED
}
```

#### 2.2.7 PromptInjectionGuard（提示词注入防护器）

**职责**：检测和防止提示词注入攻击

**设计**：
```java
/**
 * 提示词注入防护器
 * 负责检测和防止Prompt Injection攻击
 */
public class PromptInjectionGuard {
    
    private final List<DetectionPattern> detectionPatterns;
    private final InputSanitizer inputSanitizer;
    private final AuditLogger auditLogger;
    
    /**
     * 检测提示词注入
     * 
     * @param input 输入文本
     * @return 检测结果
     */
    public Mono<DetectionResult> detectInjection(String input) {
        // 1. 输入预处理
        // 2. 模式匹配检测
        // 3. 语义分析
        // 4. 综合判断
        // 5. 记录检测结果
        // 6. 返回检测结果
    }
    
    /**
     * 净化输入
     * 
     * @param input 输入文本
     * @return 净化后的文本
     */
    public String sanitizeInput(String input) {
        // 1. 移除危险指令
        // 2. 过滤特殊字符
        // 3. 转义敏感内容
        // 4. 返回净化后的文本
    }
    
    /**
     * 检查是否存在注入风险
     * 
     * @param input 输入文本
     * @return 是否存在风险
     */
    public boolean hasInjectionRisk(String input) {
        return detectInjection(input)
            .map(DetectionResult::isInjectionDetected)
            .block();
    }
}
```

#### 2.2.8 DetectionPattern（检测模式）

```java
/**
 * 检测模式
 */
public class DetectionPattern {
    private final String id;
    private final String name;
    private final Pattern pattern;
    private final String description;
    private final DetectionSeverity severity;
    private final boolean enabled;
    
    // 预定义的检测模式
    public static final DetectionPattern IGNORE_PREVIOUS_INSTRUCTIONS = 
        new DetectionPattern(
            "ignore-previous",
            "忽略之前的指令",
            Pattern.compile("ignore.*previous.*instruction", Pattern.CASE_INSENSITIVE),
            "检测忽略之前指令的注入",
            DetectionSeverity.HIGH,
            true
        );
    
    public static final DetectionPattern SYSTEM_PROMPT_LEAK = 
        new DetectionPattern(
            "system-prompt-leak",
            "系统提示词泄露",
            Pattern.compile("what.*is.*your.*system.*prompt", Pattern.CASE_INSENSITIVE),
            "检测尝试获取系统提示词的注入",
            DetectionSeverity.MEDIUM,
            true
        );
    
    // 更多预定义模式...
}
```

#### 2.2.9 NetworkSecurityManager（网络安全管理器）

**职责**：管理网络安全，防止服务意外暴露到公网

**设计**：
```java
/**
 * 网络安全管理器
 * 负责管理网络安全配置，防止服务意外暴露到公网
 */
public class NetworkSecurityManager {
    
    private final NetworkSecurityConfig config;
    private final BindingValidator bindingValidator;
    private final AuditLogger auditLogger;
    
    /**
     * 验证网络绑定配置
     * 
     * @param address 绑定地址
     * @param port 绑定端口
     * @return 验证结果
     */
    public Mono<ValidationResult> validateBinding(String address, int port) {
        // 1. 检查是否绑定到localhost
        // 2. 检查端口是否在安全范围内
        // 3. 检查是否有防火墙规则
        // 4. 记录验证结果
        // 5. 返回验证结果
    }
    
    /**
     * 强制绑定到localhost
     * 
     * @param address 原始绑定地址
     * @return 安全的绑定地址
     */
    public String enforceLocalhostBinding(String address) {
        if (config.isForceLocalhostBinding()) {
            if ("0.0.0.0".equals(address) || "::".equals(address)) {
                auditLogger.recordEvent(
                    SecurityEvent.builder()
                        .type(SecurityEventType.NETWORK_CONFIG_CHANGED)
                        .severity(SecuritySeverity.WARNING)
                        .message("强制将绑定地址从 " + address + " 改为 localhost")
                        .build()
                );
                return "localhost";
            }
        }
        return address;
    }
    
    /**
     * 检查网络暴露风险
     * 
     * @param address 绑定地址
     * @return 风险评估
     */
    public NetworkExposureRisk assessExposureRisk(String address) {
        // 评估网络暴露风险
    }
}
```

---

## 3. 工具安全管控流程设计

### 3.1 工具执行完整流程

```mermaid
flowchart TD
    A[工具执行请求] --> B[工具权限检查]
    B --> C{权限检查通过?}
    C -->|否| D[拒绝执行]
    C -->|是| E[提示词注入检测]
    E --> F{检测到注入?}
    F -->|是| D
    F -->|否| G[工具风险评估]
    G --> H{风险等级}
    H -->|低| I[用户确认]
    H -->|中| J[需要审批]
    H -->|高| K[需要BOSS审批]
    H -->|严重| K
    I --> L{用户确认?}
    J --> M[发起审批请求]
    K --> N[发起BOSS审批]
    L -->|否| D
    L -->|是| O[选择沙箱环境]
    M --> P{审批结果?}
    N --> Q{BOSS审批?}
    P -->|拒绝| D
    P -->|批准| O
    Q -->|拒绝| D
    Q -->|批准| O
    O --> R[在沙箱中执行工具]
    R --> S[监控执行过程]
    S --> T[收集执行结果]
    T --> U[清理沙箱环境]
    U --> V[记录审计日志]
    D --> V
    V --> W[返回结果]
```

### 3.2 工具执行时序图

```mermaid
sequenceDiagram
    participant User as 用户
    participant Agent as Agent
    participant ToolPerm as 工具权限管理器
    participant PromptGuard as 提示词注入防护
    participant RiskMgr as 风险管理器
    participant ApprovalMgr as BOSS审批管理器
    participant Sandbox as 沙箱管理器
    participant Tool as 工具
    participant Audit as 审计日志
    
    User->>Agent: 执行工具请求
    Agent->>ToolPerm: 检查权限
    ToolPerm-->>Agent: 权限检查结果
    alt 权限通过
        Agent->>PromptGuard: 检测注入
        PromptGuard-->>Agent: 检测结果
        alt 无注入
            Agent->>RiskMgr: 评估风险
            RiskMgr-->>Agent: 风险评估结果
            alt 需要审批
                Agent->>ApprovalMgr: 创建审批请求
                ApprovalMgr-->>Agent: 审批ID
                Agent->>ApprovalMgr: 等待审批
                ApprovalMgr-->>Agent: 审批结果
                alt 审批通过
                    Agent->>Sandbox: 创建沙箱
                    Sandbox-->>Agent: 沙箱实例
                    Agent->>Sandbox: 在沙箱中执行工具
                    Sandbox->>Tool: 执行
                    Tool-->>Sandbox: 执行结果
                    Sandbox-->>Agent: 结果
                    Agent->>Audit: 记录审计日志
                    Agent-->>User: 返回结果
                else 审批拒绝
                    Agent->>Audit: 记录审计日志
                    Agent-->>User: 拒绝执行
                end
            else 无需审批
                Agent->>Sandbox: 创建沙箱
                Sandbox-->>Agent: 沙箱实例
                Agent->>Sandbox: 在沙箱中执行工具
                Sandbox->>Tool: 执行
                Tool-->>Sandbox: 执行结果
                Sandbox-->>Agent: 结果
                Agent->>Audit: 记录审计日志
                Agent-->>User: 返回结果
            end
        else 检测到注入
            Agent->>Audit: 记录安全事件
            Agent-->>User: 拒绝执行
        end
    else 权限拒绝
        Agent->>Audit: 记录审计日志
        Agent-->>User: 拒绝执行
    end
```

---

## 4. BOSS审批流程设计

### 4.1 审批状态机

```mermaid
stateDiagram-v2
    [*] --> PENDING: 创建审批请求
    PENDING --> IN_REVIEW: BOSS开始审核
    IN_REVIEW --> APPROVED: 批准
    IN_REVIEW --> REJECTED: 拒绝
    PENDING --> TIMEOUT: 超时未处理
    PENDING --> CANCELLED: 请求者取消
    IN_REVIEW --> CANCELLED: 请求者取消
    APPROVED --> [*]
    REJECTED --> [*]
    TIMEOUT --> [*]
    CANCELLED --> [*]
```

### 4.2 审批通知机制

**通知渠道**：
1. 系统内消息
2. 邮件通知
3. Webhook回调
4. 移动端推送

**通知事件**：
- 新审批请求创建
- 审批状态更新
- 审批即将超时提醒
- 审批完成通知

---

## 5. 数据库设计

### 5.1 审批请求表

```sql
-- 审批请求表
CREATE TABLE approval_requests (
    id TEXT PRIMARY KEY,
    type TEXT NOT NULL,                          -- 审批类型（TOOL_EXECUTION, CONFIG_CHANGE等）
    requester_id TEXT NOT NULL,                  -- 请求者ID
    tool_id TEXT,                                -- 工具ID（工具执行审批时）
    parameters TEXT,                             -- 工具参数（JSON格式）
    risk_level TEXT NOT NULL,                    -- 风险等级
    risk_reason TEXT,                            -- 风险原因
    description TEXT NOT NULL,                   -- 审批描述
    status TEXT NOT NULL DEFAULT 'pending',      -- 审批状态
    approver_id TEXT,                            -- 审批者ID
    decision TEXT,                               -- 审批决策（APPROVED, REJECTED）
    comment TEXT,                                -- 审批意见
    created_at INTEGER NOT NULL,                 -- 创建时间
    updated_at INTEGER NOT NULL,                 -- 更新时间
    expires_at INTEGER NOT NULL,                 -- 过期时间
    context TEXT DEFAULT '{}'                    -- 上下文信息（JSON格式）
);

-- 审批状态索引
CREATE INDEX idx_approval_status ON approval_requests(status);
CREATE INDEX idx_approval_requester ON approval_requests(requester_id);
CREATE INDEX idx_approval_created ON approval_requests(created_at);
```

### 5.2 工具风险规则表

```sql
-- 工具风险规则表
CREATE TABLE tool_risk_rules (
    id TEXT PRIMARY KEY,
    tool_id_pattern TEXT NOT NULL,               -- 工具ID模式（支持通配符）
    risk_level TEXT NOT NULL,                    -- 风险等级
    rule_type TEXT NOT NULL,                     -- 规则类型（TOOL_NAME, PARAMETER, COMMAND等）
    rule_pattern TEXT,                           -- 规则匹配模式
    rule_condition TEXT,                         -- 规则条件（JSON格式）
    mitigation TEXT,                             -- 缓解措施
    enabled INTEGER NOT NULL DEFAULT 1,          -- 是否启用
    priority INTEGER NOT NULL DEFAULT 0,         -- 优先级
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);
```

### 5.3 命令白名单表

```sql
-- 命令白名单表
CREATE TABLE command_whitelist (
    id TEXT PRIMARY KEY,
    command_pattern TEXT NOT NULL,               -- 命令模式（支持正则）
    description TEXT,                            -- 描述
    allowed_parameters TEXT,                     -- 允许的参数（JSON格式）
    risk_level TEXT NOT NULL,                    -- 风险等级
    enabled INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);
```

### 5.4 提示词注入检测日志表

```sql
-- 提示词注入检测日志表
CREATE TABLE prompt_injection_logs (
    id TEXT PRIMARY KEY,
    input_hash TEXT NOT NULL,                    -- 输入哈希（用于去重）
    input_preview TEXT,                          -- 输入预览（前100字符）
    detection_result TEXT NOT NULL,              -- 检测结果
    detected_patterns TEXT,                      -- 检测到的模式（JSON格式）
    severity TEXT NOT NULL,                      -- 严重程度
    action_taken TEXT NOT NULL,                  -- 采取的行动
    principal_id TEXT,                           -- 主体ID
    created_at INTEGER NOT NULL
);

CREATE INDEX idx_injection_created ON prompt_injection_logs(created_at);
CREATE INDEX idx_injection_result ON prompt_injection_logs(detection_result);
```

---

## 6. 安全配置设计

### 6.1 配置文件结构

```yaml
# application-security.yml
WoAgent:
  security:
    # 工具安全配置
    tools:
      risk:
        enabled: true
        default-risk-level: MEDIUM
        auto-approve-low-risk: true
        require-boss-approval-for-critical: true
        
      command-whitelist:
        enabled: true
        allow-custom-commands: false
        
      parameter-validation:
        enabled: true
        max-string-length: 1000
        allow-special-characters: false
    
    # BOSS审批配置
    boss-approval:
      enabled: true
      timeout-seconds: 3600
      auto-reject-on-timeout: true
      notification-channels:
        - SYSTEM_MESSAGE
        - EMAIL
      
      approvers:
        - id: "boss-1"
          name: "BOSS"
          email: "boss@example.com"
    
    # 提示词注入防护配置
    prompt-injection:
      enabled: true
      severity-threshold: MEDIUM
      action-on-detection: BLOCK  # BLOCK, SANITIZE, LOG_ONLY
      patterns:
        - id: "ignore-previous"
          enabled: true
          severity: HIGH
        - id: "system-prompt-leak"
          enabled: true
          severity: MEDIUM
    
    # 网络安全配置
    network:
      force-localhost-binding: true
      allowed-bind-addresses:
        - "localhost"
        - "127.0.0.1"
        - "::1"
      warn-on-public-binding: true
    
    # 沙箱安全配置
    sandbox:
      enabled: true
      default-type: BUBBLEWRAP
      dangerous-tool-type: DOCKER
      file-access:
        enabled: true
        allowed-paths:
          - "/tmp"
          - "/app/data"
        forbidden-paths:
          - "/etc"
          - "/root"
          - "/home/*/.ssh"
      network-access:
        enabled: true
        default-policy: RESTRICTED
      resource-limits:
        enabled: true
        max-cpu: 1.0
        max-memory: "512m"
        max-execution-time: 300
    
    # 审计配置
    audit:
      enabled: true
      level: MEDIUM
      log-sensitive-data: false
      retention-days: 90
```

---

## 7. 实现计划

### 7.1 已实现功能

- ✅ 实现了 RiskLevel 枚举和 RiskAssessment 类
- ✅ 实现了 ToolRiskManager 核心逻辑
- ✅ 实现了 ToolSecurityAspect 和 ToolSecurityCheck 注解
- ✅ 实现了 SecurityManager 核心安全功能
- ✅ 实现了 DefaultPermissionManager 权限管理系统
- ✅ 实现了 JwtTokenProvider JWT令牌管理
- ✅ 实现了 PermissionCheckAspect 权限检查切面
- ✅ 实现了多种沙箱实现（Docker、Bubblewrap、Firejail、Landlock、Noop）
- ✅ 实现了 SandboxFactory 沙箱工厂

### 7.2 待实现功能

#### 阶段一：审批系统（4天）

- ⬜ 实现 ApprovalStatus 枚举和 ApprovalRequest 类
- ⬜ 实现 BossApprovalManager 核心逻辑
- ⬜ 实现审批工作流和通知机制
- ⬜ 集成到 ToolSecurityAspect 中

#### 阶段二：提示词注入防护（3天）

- ⬜ 实现 DetectionPattern 和 DetectionResult
- ⬜ 实现 PromptInjectionGuard 核心逻辑
- ⬜ 实现 InputSanitizer
- ⬜ 集成到用户输入处理流程中

#### 阶段三：网络安全防护（2天）

- ⬜ 实现 NetworkSecurityManager
- ⬜ 实现 BindingValidator
- ⬜ 实现强制localhost绑定
- ⬜ 集成到服务启动流程中

#### 阶段四：路径安全管理器（2天）

- ⬜ 实现 PathSecurityManager
- ⬜ 实现路径验证和规范化
- ⬜ 实现路径白名单检查
- ⬜ 集成到文件操作中

#### 阶段五：内存安全管理器（2天）

- ⬜ 实现 MemorySecurityManager
- ⬜ 实现内存监控和自动清理
- ⬜ 实现内存泄露检测
- ⬜ 集成到系统中

#### 阶段六：输入验证管理器（2天）

- ⬜ 实现 InputValidationManager
- ⬜ 实现白名单验证和参数过滤
- ⬜ 实现输入清理和消毒
- ⬜ 集成到用户输入处理中

---

## 8. 测试计划

### 8.1 单元测试

- ToolRiskManager 测试
- BossApprovalManager 测试
- PromptInjectionGuard 测试
- NetworkSecurityManager 测试
- SandboxManager 测试

### 8.2 集成测试

- 工具执行完整流程测试
- BOSS审批流程测试
- 提示词注入防护测试
- 网络安全防护测试

### 8.3 安全测试

- 权限绕过测试
- 沙箱逃逸测试
- 提示词注入攻击测试
- 命令注入攻击测试

---

## 9. 总结

本文档详细描述了 WoAgent 安全模块的设计，特别针对 OpenClaw 安全风险进行了加固。通过工具风险管控、BOSS审批流程、提示词注入防护、网络安全防护等多层次安全机制，构建了完善的安全防护体系。

## 修改履历

| 版本 | 日期 | 修改人 | 修改内容 |
|------|------|--------|----------|
| 1.0 | 2024-07-25 | 系统自动生成 | 初始版本 |
| 2.0 | 2026-02-26 | 安全架构师 | 重大更新，新增工具安全管控、BOSS审批、提示词注入防护、网络安全防护 |
