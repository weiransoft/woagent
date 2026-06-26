# WoAgent 安全模型

> 文档版本：1.0.0  
> 适用代码版本：WoAgent 1.0.0-SNAPSHOT  
> 维护人：WoAgent 安全团队  
> 最近更新：2026-06-12

本文档系统阐述 WoAgent 项目的安全模型与最佳实践，涵盖 14 项核心安全特性、部署安全检查清单、漏洞报告流程、已知风险矩阵与 OWASP Top 10 合规参考。

## 1. 安全模型总览

WoAgent 安全模型采用"纵深防御"（Defense in Depth）原则，从输入到输出、从静态到传输、从应用到数据，部署 14 项核心安全特性：

```mermaid
graph TB
    subgraph 输入层
        A1[输入清理<br/>PromptSanitizer]
        A2[Prompt Injection 检测]
    end

    subgraph 权限层
        B1[工具权限矩阵<br/>RiskLevel]
        B2[路径白名单<br/>PathSecurityManager]
        B3[审计日志<br/>SecurityManager]
    end

    subgraph 执行层
        C1[沙箱执行<br/>Sandbox 接口]
        C2[内存隔离]
        C3[并发控制]
    end

    subgraph 弹性层
        D1[速率限制]
        D2[威胁检测<br/>ThreatDetector]
        D3[审计追踪]
    end

    subgraph 数据层
        E1[加密静态数据<br/>AES/GCM]
        E2[加密传输 TLS 1.3]
        E3[API Key 轮换]
        E4[输出过滤]
    end

    A1 --> B1
    A2 --> B1
    B1 --> C1
    C1 --> D1
    D1 --> E1
```

## 2. 14 项核心安全特性

### 2.1 沙箱执行（Sandbox）

WoAgent 通过 `Sandbox` 接口（`woagent-core/.../security/sandbox/Sandbox.java`）抽象多种沙箱实现，提供文件系统隔离、网络访问控制、资源限制、进程隔离能力：

```java
// 来源：woagent-core/src/main/java/com/weiransoft/woagent/core/security/sandbox/Sandbox.java
public interface Sandbox {
    SandboxType getType();
    boolean isAvailable();
    SandboxResult execute(List<String> command, Path workingDirectory,
                          Map<String, String> environment, long timeoutMs);
    Path createTempDirectory();
    void cleanupTempDirectory(Path path);
    SandboxConfig getConfig();
    void setConfig(SandboxConfig config);
}
```

**支持的沙箱实现**（依据 `Sandbox.java:77-` 枚举）：

| 沙箱类型 | 适用平台 | 安全等级 |
|---------|---------|---------|
| `NOOP` | 测试/开发 | 0（无隔离） |
| `BUBBLEWRAP` | Linux | 高 |
| `FIREJAIL` | Linux | 高 |
| `DOCKER` | 跨平台 | 中 |
| `LANDLOCK` | Linux 5.13+ | 高（内核级） |

**沙箱配置**（`SandboxConfig.java`）：

- `networkAllowed`：网络访问（默认 `false`）
- `memoryLimitMb`：内存限制（默认 512 MB）
- `cpuTimeLimitSec`：CPU 时间限制（默认 30 秒）
- `maxFileSizeMb`：最大文件大小（默认 10 MB）
- `maxProcesses`：最大进程数（默认 10）
- `execAllowed`：是否允许执行新程序（默认 `true`）
- `strictConfig()`：严格配置（256MB / 10s / 5MB / 5 进程 / 禁止 exec）

### 2.2 工具权限矩阵（Tool Permission Matrix）

工具风险由 `woagent-core/.../security/tools/RiskLevel.java` 定义 4 级风险：

| 风险等级 | 描述 | 用户确认 | 审批 | BOSS 审批 |
|---------|------|---------|------|----------|
| `LOW` | 低风险：安全工具，无风险 | 否 | 否 | 否 |
| `MEDIUM` | 中风险：建议用户确认 | 是 | 否 | 否 |
| `HIGH` | 高风险：需要审批 | 是 | 是 | 否 |
| `CRITICAL` | 严重风险：必须 BOSS 审批 | 是 | 是 | 是 |

**关联组件**：

- `ToolPermissionChecker.java`：权限检查器
- `ToolRiskManager.java`：风险评估
- `ToolSecurityAspect.java`：AOP 切面拦截
- `ToolSecurityCheck.java`：安全检查注解
- `ApprovalManager.java`：审批管理
- `ApprovalRepository.java`：审批持久化
- `SandboxManager.java`：沙箱管理

### 2.3 审计日志（Audit Log）

由 `SecurityManager.java`（`woagent-core/.../security/SecurityManager.java`）实现：

- **审计日志存储**：`CopyOnWriteArrayList<AuditLogEntry>`（线程安全）
- **最大保留条数**：`MAX_AUDIT_LOG_SIZE = 1000`
- **审计字段**：用户、动作、时间戳、IP、结果、签名
- **HMAC 签名算法**：`HmacSHA256`
- **Token 默认有效期**：`24L * 60L * 60L * 1000L`（24 小时）

关联实体：`woagent-core/.../entity/AuditLogEntity.java` 与 `AuditLogEntityTest.java` 单元测试。

### 2.4 威胁检测（Threat Detector）

由 `woagent-core/.../security/threat/ThreatDetector.java` 实现 4 级威胁评估：

| 威胁级别 | 等级值 | 描述 |
|---------|--------|------|
| `LOW` | 1 | 低风险威胁 |
| `MEDIUM` | 2 | 中风险威胁 |
| `HIGH` | 3 | 高风险威胁 |
| `CRITICAL` | 4 | 严重威胁 |

**支持能力**：

- 多种威胁类型检测
- 异常行为分析
- 实时威胁监控
- 威胁评分
- 威胁情报集成

### 2.5 路径白名单（Path Whitelist）

由 `woagent-core/.../security/path/PathSecurityManager.java` 实现：

```java
// 默认安全路径
this.whitelistPaths = new ArrayList<>();
addWhitelistPath(Paths.get("/tmp"));
addWhitelistPath(Paths.get(System.getProperty("java.io.tmpdir")));
```

**关键能力**：

- 路径规范化（防止 `../` 路径遍历）
- 白名单检查
- 验证结果返回（`Mono<Boolean>`）
- 通过 `addWhitelistPath(Path)` 动态扩展

### 2.6 内存隔离（Memory Isolation）

`woagent-core/.../security/memory/MemorySecurityManager.java` 提供：

- 记忆内容加密
- 用户级隔离（不同用户记忆不可见）
- 敏感信息脱敏
- 记忆清理接口

### 2.7 输入清理（PromptSanitizer）

由 `woagent-core/.../security/PromptSanitizer.java` 实现，防止 Prompt Injection 攻击：

```java
// 来源：woagent-core/src/main/java/com/weiransoft/woagent/core/security/PromptSanitizer.java
private static final Pattern INJECTION_PATTERN = Pattern.compile(
    "(ignore\\s+previous|disregard|new\\s+instructions|system:|assistant:|user:|" +
    "forget\\s+everything|override|bypass|jailbreak|prompt\\s+injection)",
    Pattern.CASE_INSENSITIVE
);

private static final Pattern DANGEROUS_CHARS = Pattern.compile(
    "(```|###|<\\|im_start\\|>|<\\|im_end\\|>|<\\|system\\|>|<\\|assistant\\|>)"
);

private static final int MAX_INPUT_LENGTH = 10000;

public String sanitize(String userInput) {
    // 1. 长度检查
    if (userInput.length() > MAX_INPUT_LENGTH) {
        throw new SecurityException("Input exceeds maximum allowed length");
    }
    // 2. Injection 模式检测
    if (INJECTION_PATTERN.matcher(userInput).find()) {
        throw new SecurityException("Potential prompt injection detected");
    }
    // 3. 危险字符移除
    if (DANGEROUS_CHARS.matcher(userInput).find()) {
        userInput = DANGEROUS_CHARS.matcher(userInput).replaceAll("");
    }
    return userInput.trim();
}
```

**关联防护**：

- `injection/InputSanitizer.java`：通用输入清理
- `injection/PromptInjectionGuard.java`：Prompt Injection 守卫
- `injection/DetectionPattern.java`：检测模式
- `injection/DetectionResult.java`：检测结果
- `validation/InputValidationManager.java`：验证管理

**测试覆盖**：`woagent-core/.../security/PromptSanitizerTest.java`。

### 2.8 输出过滤（Output Filter）

通过 `InputSanitizer.java` 与 `OutputRenderer.java`（`woagent-cli/.../ui/OutputRenderer.java`）实现：

- LLM 输出敏感信息脱敏（API Key、Token、密码）
- CLI 输出限制（如日志级别）
- 结构化错误响应（不暴露内部堆栈）

### 2.9 加密静态数据（Encryption at Rest）

由 `woagent-core/.../security/EncryptionService.java` 实现：

```java
// 来源：woagent-core/src/main/java/com/weiransoft/woagent/core/security/EncryptionService.java
private static final String ALGORITHM = "AES";
private static final String TRANSFORMATION = "AES/GCM/NoPadding";
private static final int KEY_SIZE = 128;
private static final int IV_LENGTH = 12;       // 96 bit GCM IV
private static final int TAG_LENGTH = 128;     // 128 bit GCM Tag

public String encrypt(String data, String secretKey) {
    SecretKey key = generateKey(secretKey);
    SecureRandom random = new SecureRandom();
    byte[] iv = new byte[IV_LENGTH];
    random.nextBytes(iv);
    
    Cipher cipher = Cipher.getInstance(TRANSFORMATION);
    GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(TAG_LENGTH, iv);
    cipher.init(Cipher.ENCRYPT_MODE, key, gcmParameterSpec);
    
    byte[] encrypted = cipher.doFinal(data.getBytes(StandardCharsets.UTF_8));
    // IV + 加密数据合并 + Base64
    return Base64.getEncoder().encodeToString(encryptedWithIv);
}
```

**关键算法**：

- **对称加密**：AES-128 GCM 模式（认证加密，防篡改）
- **IV 长度**：12 字节（96 位，符合 NIST SP 800-38D 推荐）
- **Tag 长度**：128 位（最大完整性保护）
- **派生算法**：HKDF（`EncryptionServiceHkdfTest.java` 验证）

### 2.10 加密传输（TLS 1.3）

生产环境配置 TLS 1.3 加密传输：

```yaml
# docs/SECURITY.md 建议
server:
  ssl:
    enabled: true
    protocol: TLS
    enabled-protocols: TLSv1.3
    key-store: classpath:keystore.p12
    key-store-password: ${KEYSTORE_PASSWORD}
    key-store-type: PKCS12
    key-alias: woagent
```

**证书管理最佳实践**：

- 使用 Let's Encrypt 或企业 CA 签发证书
- 启用 HSTS（HTTP Strict Transport Security）
- 配置 OCSP Stapling
- 90 天自动轮换

### 2.11 API Key 轮换（API Key Rotation）

依据 `docs/SECURITY.md` 章节"API Key 管理"：

```bash
# 环境变量配置（永不在代码中硬编码）
export OPENAI_API_KEY="your-api-key"
export ALIYUN_API_KEY="your-api-key"
export MOKA_API_KEYS="key1,key2,key3"  # 多 Key 轮询
```

```yaml
woagent:
  llm:
    providers:
      moka:
        api-keys: ${MOKA_API_KEYS:}  # 逗号分隔
```

**核心特性**：

- **多 Key 轮询**：提高可用性，单 Key 失效时自动切换
- **健康检查**：定期检查 API Key 可用性
- **加密存储**：`ProviderEntity.java` 中 API Key 字段使用 `EncryptionService` 加密
- **轮换周期**：建议 90 天

**已知问题**（来自 `docs/SECURITY-PERFORMANCE-REVIEW-REPORT.md`）：`ProviderService.java:49` 与 `JwtTokenProvider.java:27` 存在硬编码默认密钥 `REPLACED_JASYPT_PASSWORD`，需在生产环境强制覆盖：

```java
// 修复建议
@Value("${woagent.security.encryption-key}")  // 移除默认值
private String encryptionKey;

@PostConstruct
public void validateKey() {
    if (encryptionKey == null || encryptionKey.length() < 32) {
        throw new IllegalStateException("encryption-key must be at least 32 characters");
    }
}
```

### 2.12 速率限制（Rate Limiting）

```yaml
# 引用 docs/SECURITY.md 章节"速率限制"
woagent:
  security:
    rate-limit:
      enabled: true
      requests-per-minute: 60
      requests-hour: 1000
```

**实现算法**：Token Bucket（令牌桶），通过 `woagent-core/.../security/...` 集成 Resilience4j RateLimiter。

**关联指标**：`woagent_rate_limiter_rejected_total`（`alerts.yml:127`）。

### 2.13 并发控制（Concurrency Control）

```yaml
# 引用 docs/SECURITY.md 章节"并发控制"
woagent:
  swarm:
    max-concurrent-runs: 100
    default-timeout: 300  # 秒
```

**实现要点**：

- 使用 `Semaphore` 或 `RateLimiter` 限制最大并发
- 异步操作统一超时（默认 300 秒）
- 监控活跃连接数，超过阈值时拒绝新请求
- 防止资源耗尽攻击（DoS）

### 2.14 审计追踪（Audit Trail）

审计追踪覆盖用户所有关键操作：

| 审计事件 | 触发条件 | 持久化位置 |
|---------|---------|----------|
| 用户登录/登出 | `AuthenticationService` | `AuditLogEntity` |
| 权限检查失败 | `PermissionCheckAspect` | `AuditLogEntity` |
| 工具执行 | `ToolSecurityAspect` | `ToolExecutionStats` |
| 高风险操作 | `RiskLevel.HIGH/CRITICAL` | `AuditLogEntity` + `ApprovalRequest` |
| API Key 轮换 | `ProviderService` | `AuditLogEntity` |
| 配对事件 | `PairingGuard` | `AuditLogEntity` |

**审计 API**（`SecurityManager`）：

```java
public List<AuditLogEntry> getAuditLogs();  // 复制副本，线程安全
public void logAction(String userId, String action, Map<String, String> context);
```

## 3. 部署安全检查清单

### 3.1 部署前检查

```mermaid
graph LR
    A[部署前检查] --> B[密钥管理]
    A --> C[网络配置]
    A --> D[访问控制]
    A --> E[数据保护]
    A --> F[监控告警]
    A --> G[依赖管理]
    A --> H[日志审计]

    B --> B1[所有 API Key 通过环境变量注入]
    B --> B2[密钥长度 ≥ 32 字符]
    B --> B3[启用密钥轮换]

    C --> C1[启用 HTTPS / TLS 1.3]
    C --> C2[配置 CORS 白名单]
    C --> C3[防火墙规则最小化]

    D --> D1[启用速率限制]
    D --> D2[配置并发上限]
    D --> D3[JWT Token 有效期 ≤ 24h]

    E --> E1[静态数据加密 AES-128 GCM]
    E --> E2[敏感字段加密存储]
    E --> E3[数据库连接使用 TLS]

    F --> F1[配置 Prometheus 抓取]
    F --> F2[导入 Grafana 仪表板]
    F --> F3[配置告警通知 Webhook]

    G --> G1[运行 mvn dependency-check:check]
    G --> G2[更新所有依赖到最新稳定版]

    H --> H1[启用审计日志]
    H --> H2[配置日志脱敏]
    H --> H3[日志保留 ≥ 30 天]
```

### 3.2 详细检查表

**密钥与认证**：

- [ ] 所有 API Key 使用环境变量（无硬编码）
- [ ] `woagent.security.encryption-key` 长度 ≥ 32 字符
- [ ] `jwt.secret` 长度 ≥ 64 字符
- [ ] 多 API Key 轮询配置
- [ ] 配对码使用 `SecureRandom`（**已知问题**：旧版 `PairingGuard.java:251-255` 使用 `Math.random()`，需修复）

**网络与传输**：

- [ ] 启用 HTTPS（TLS 1.3）
- [ ] 配置 CORS 白名单
- [ ] 数据库连接使用 TLS
- [ ] 防火墙仅开放必要端口（8080, 9090, 3000）

**访问控制**：

- [ ] 启用速率限制（60 req/min、1000 req/h）
- [ ] 配置并发上限（100）
- [ ] 工具风险等级与审批流程配置
- [ ] JWT Token 黑名单启用

**数据保护**：

- [ ] 静态数据 AES-128 GCM 加密
- [ ] API Key 字段加密存储
- [ ] 敏感日志脱敏（API Key 仅显示前后 4 位）
- [ ] 数据库连接密码使用环境变量

**监控告警**：

- [ ] Prometheus 抓取 `/actuator/prometheus` 正常
- [ ] 12 条告警规则全部加载
- [ ] 告警通知 Webhook 配置完成
- [ ] Grafana 仪表板导入成功

**依赖安全**：

- [ ] 运行 `mvn dependency-check:check` 无严重漏洞
- [ ] Spring Boot 3.3.4（最新稳定版）
- [ ] Spring Security 6.3.3
- [ ] Jackson 2.17.2

**日志审计**：

- [ ] 审计日志启用并保留 ≥ 1000 条
- [ ] 审计日志持久化到 `AuditLogEntity`
- [ ] 日志脱敏规则生效

### 3.3 运行时监控

- [ ] 监控异常请求频率（5xx 错误率告警：5m > 5%）
- [ ] 监控 API Key 使用情况（`woagent_llm_calls_total{provider,status}`）
- [ ] 监控并发连接数（`woagent_active_tasks`、`woagent_swarm_active_runs`）
- [ ] 监控错误日志（每日审计 `WoAgent-error.log`）
- [ ] 监控威胁检测事件（`ThreatDetector` 触发）
- [ ] 监控限流拒绝率（`woagent_rate_limiter_rejected_total`）

## 4. 漏洞报告流程

### 4.1 报告渠道

```mermaid
flowchart LR
    A[发现漏洞] --> B[发送邮件]
    B --> C[security@weiransoft.com]
    C --> D{48h 内确认}
    D -->|确认| E[分配 CVE 编号]
    D -->|驳回| F[解释驳回理由]
    E --> G[开发修复]
    G --> H[内部测试]
    H --> I[安全审查]
    I --> J[发布补丁]
    J --> K[公开致谢]
    F --> L[归档]
```

### 4.2 报告模板

```markdown
## 漏洞标题
[简明描述]

## 严重程度
[Critical / High / Medium / Low]

## 受影响版本
[WoAgent 1.0.0-SNAPSHOT 及更早版本]

## 漏洞描述
[详细说明]

## 复现步骤
1. [步骤 1]
2. [步骤 2]
3. [观察到的结果]

## 预期行为
[应有什么行为]

## 实际行为
[实际观察到的行为]

## 修复建议
[可选，但有帮助]

## 联系信息
[报告者邮箱]
```

### 4.3 响应时效

| 严重程度 | 确认时效 | 修复时效 | 公开时效 |
|---------|---------|---------|---------|
| Critical | 24h | 7 天 | 修复后立即 |
| High | 48h | 30 天 | 修复后立即 |
| Medium | 72h | 90 天 | 修复后 30 天 |
| Low | 7 天 | 下一次发版 | 下一次发版 |

### 4.4 协调披露原则

- **请勿公开披露**安全漏洞，直至我们有机会修复（依据 `docs/SECURITY.md`）
- 修复发布前提供 **90 天协调期**
- 公开致谢漏洞报告者（除非要求匿名）

## 5. 已知安全风险矩阵

依据 `docs/SECURITY-PERFORMANCE-REVIEW-REPORT.md`（2026-04-02 审查）整理：

### 5.1 风险总览

| 风险等级 | 数量 | 状态 |
|---------|------|------|
| 🔴 高风险 | 23 个 | 4 个待修复 |
| 🟡 中风险 | 31 个 | 长期优化 |
| 🟢 低风险 | 18 个 | 监控中 |
| **总计** | **72 个** | - |

### 5.2 关键已识别风险

| 风险 ID | 描述 | 等级 | 状态 | 引用文件 |
|--------|------|------|------|---------|
| SEC-001 | 硬编码加密密钥 | 🔴 高 | 待修复 | `ProviderService.java:49`、`JwtTokenProvider.java:27` |
| SEC-002 | 配对码使用 `Math.random()` | 🔴 高 | 待修复 | `PairingGuard.java:251-255` |
| SEC-003 | 敏感信息可能泄露到日志 | 🔴 高 | 监控中 | `docs/SECURITY.md` |
| SEC-004 | 缺少 LLM Prompt Injection 防护 | 🔴 高 | ✅ 已实现 | `PromptSanitizer.java` |
| SEC-005 | 缺少 JPA 参数化查询保护 | 🟡 中 | 监控中 | `*Repository.java` |
| SEC-006 | 缺少 HSTS 配置 | 🟡 中 | 长期优化 | `application.yml` |
| SEC-007 | 缺少 CSRF Token | 🟡 中 | 长期优化 | `SecurityConfig.java` |
| SEC-008 | 数据库连接池无密码强度检查 | 🟢 低 | 已记录 | `application.yml` |

### 5.3 修复优先级

```mermaid
graph TB
    A[关键风险修复] --> B[SEC-001 移除硬编码密钥]
    A --> C[SEC-002 SecureRandom 替换]
    B --> D[影响所有加密操作]
    C --> E[影响配对码生成]
    D --> F[发布 v1.0.1 修复]
    E --> F
    F --> G[长期风险优化]
    G --> H[SEC-005/006/007]
```

## 6. OWASP Top 10 合规参考

WoAgent 安全模型与 OWASP Top 10（2021 版）逐项对应：

| OWASP 风险 | WoAgent 对应特性 | 引用 |
|----------|----------------|------|
| **A01: 访问控制失效** | 工具权限矩阵（`RiskLevel`）、JWT Token 黑名单、Permission Manager | `PermissionManager.java`、`TokenBlacklistService.java` |
| **A02: 加密机制失效** | AES-128 GCM 静态加密、TLS 1.3 传输加密、密钥管理 | `EncryptionService.java` |
| **A03: 注入** | PromptSanitizer、JPA 参数化查询、InputSanitizer | `PromptSanitizer.java`、`injection/` |
| **A04: 不安全设计** | 沙箱执行、路径白名单、风险等级矩阵 | `sandbox/`、`path/`、`tools/RiskLevel.java` |
| **A05: 安全配置错误** | 部署安全检查清单、CORS 白名单、JWT 密钥强度校验 | `docs/SECURITY.md` |
| **A06: 脆弱和过时的组件** | 依赖检查（`mvn dependency-check:check`）、定期更新 | `SECURITY-PERFORMANCE-REVIEW-REPORT.md` |
| **A07: 身份识别和认证失效** | SecureRandom 配对码、JWT 24h 有效期、Token 黑名单 | `PairingGuard.java`、`JwtTokenProvider.java` |
| **A08: 软件和数据完整性失效** | HMAC-SHA256 Token 签名、SHA-256 缓存键、审计日志 | `SecurityManager.java` |
| **A09: 安全日志和监控失效** | Prometheus 指标、Grafana 仪表板、12 条告警规则 | `observability.md` |
| **A10: 服务器端请求伪造（SSRF）** | 沙箱网络隔离（`networkAllowed=false`）、路径白名单 | `SandboxConfig.java` |

## 7. 持续安全改进

### 7.1 安全开发生命周期（SDL）

```mermaid
graph LR
    A[需求阶段<br/>威胁建模] --> B[设计阶段<br/>安全设计审查]
    B --> C[编码阶段<br/>安全编码规范]
    C --> D[测试阶段<br/>安全测试 + 渗透测试]
    D --> E[部署阶段<br/>安全配置检查]
    E --> F[运行阶段<br/>监控 + 应急响应]
    F --> G[复盘阶段<br/>安全复盘 + 改进]
    G --> A
```

### 7.2 推荐工具链

| 工具 | 用途 | 集成方式 |
|------|------|---------|
| OWASP ZAP | 动态应用安全测试（DAST） | `docs/tests/README.md` |
| SonarQube | 静态代码分析（SAST） | Maven 插件 |
| Dependency-Check | 依赖漏洞扫描 | `mvn dependency-check:check` |
| Trivy | 容器镜像扫描 | CI 流水线 |
| Falco | 运行时威胁检测 | Kubernetes DaemonSet |

### 7.3 定期安全任务

- **每周**：审计 `WoAgent-error.log`，分析异常事件
- **每月**：运行 `mvn dependency-check:check`，更新有漏洞的依赖
- **每季度**：执行渗透测试，更新威胁模型
- **每年**：第三方安全审计，CSP（云安全配置）合规检查

---

## 附录 A：安全相关源文件路径

```
woagent-core/src/main/java/com/weiransoft/woagent/core/security/
├── AuthenticationService.java
├── DefaultPermissionManager.java
├── EncryptionService.java              # AES-128 GCM
├── FilePermissionStorage.java
├── JwtTokenProvider.java
├── PairingGuard.java                   # 配对码（需修复 SEC-002）
├── PairingGuardConfig.java
├── PasswordEncoder.java
├── PermissionCheckAspect.java          # AOP 切面
├── PermissionDeniedException.java
├── PermissionManager.java
├── PermissionStorage.java
├── PromptSanitizer.java                # Prompt 注入防护
├── RequirePermission.java              # 权限注解
├── SecurityManager.java                # 安全管理核心
├── TokenBlacklistService.java
├── injection/
│   ├── DetectionPattern.java
│   ├── DetectionResult.java
│   ├── InputSanitizer.java
│   └── PromptInjectionGuard.java
├── memory/
│   └── MemorySecurityManager.java
├── monitor/
│   └── SecurityMonitor.java
├── path/
│   └── PathSecurityManager.java
├── policy/
│   └── PolicyEngine.java
├── sandbox/
│   ├── Sandbox.java                    # 沙箱接口
│   ├── BubblewrapSandbox.java
│   ├── DockerSandbox.java
│   ├── FirejailSandbox.java
│   ├── LandlockSandbox.java
│   ├── NoopSandbox.java
│   ├── SandboxConfig.java
│   └── SandboxFactory.java
├── threat/
│   └── ThreatDetector.java
├── tools/
│   ├── ApprovalManager.java
│   ├── ApprovalRepository.java
│   ├── ApprovalRequest.java
│   ├── RiskAssessment.java
│   ├── RiskLevel.java                  # 4 级风险
│   ├── SandboxManager.java
│   ├── ToolPermissionChecker.java
│   ├── ToolRiskManager.java
│   ├── ToolSecurityAspect.java
│   └── ToolSecurityCheck.java
└── validation/
    └── InputValidationManager.java
```

## 附录 B：安全测试覆盖

```
woagent-core/src/test/java/com/weiransoft/woagent/core/security/
├── AuthenticationServiceIntegrationTest.java
├── EncryptionServiceHkdfTest.java
├── JwtTokenProviderTest.java
├── PairingGuardTest.java              # SEC-002 回归测试
├── PermissionManagerIntegrationTest.java
├── PromptSanitizerTest.java           # SEC-004 验证
├── SecurityManagerHmacTest.java
├── SecurityManagerIntegrationTest.java
├── SecurityManagerTest.java
├── SecurityTestFramework.java
└── policy/
    └── PolicySetterTest.java
```

## 附录 C：联系方式

- **安全邮箱**：security@weiransoft.com
- **PGP 公钥**：参见 [WoAgent 安全公告](https://woagent.com/security)
- **GitHub Security Advisories**：https://github.com/WoAgent/WoAgent/security/advisories
- **应急热线**：仅 Critical 漏洞，发送邮件后等待响应（24h 内）

---

**参考资源**：

- [OWASP Top 10 (2021)](https://owasp.org/www-project-top-ten/)
- [NIST SP 800-38D (GCM 模式)](https://csrc.nist.gov/publications/detail/sp/800-38d/final)
- [Spring Security 参考](https://spring.io/projects/spring-security)
- [Java 安全编码指南](https://www.oracle.com/java/technologies/javase/seccodeguide.html)
- [WoAgent SECURITY.md](../SECURITY.md)
- [WoAgent SECURITY-PERFORMANCE-REVIEW-REPORT.md](../SECURITY-PERFORMANCE-REVIEW-REPORT.md)
