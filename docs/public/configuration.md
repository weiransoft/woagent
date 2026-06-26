# WoAgent 配置参考

> 适用版本：WoAgent 2026.06（Spring Boot 3.3.4）
>
> 本文档系统化描述 WoAgent 的 **四层配置体系**、**完整 `application.yml` 结构**、**关键配置项**、**环境变量映射**、**多环境 Profile**、**配置热更新**与**加密配置**等机制。

---

## 1. 配置体系总览

WoAgent 沿用 Spring Boot 标准 **PropertySource 优先级**，并在此之上引入 **4 层业务配置**：

```
优先级（高 → 低）：
1. 命令行参数 (--jwt.secret=...)
2. 环境变量 (JWT_SECRET=...)
3. application-{profile}.yml
4. application.yml
5. 业务配置（SystemConfigService -> DB 表 system_config）
   - 系统配置 (system 级)
   - 应用配置 (workspace 级)
   - 用户配置 (user 级)
   - 任务配置 (task 级，运行时覆盖)
```

| 层 | 存储 | 修改方式 | 生效方式 | 典型场景 |
| --- | --- | --- | --- | --- |
| 系统配置 | DB `system_config` 表（key 前缀 `sys.`） | 管理员 API / SQL | 推送 `@RefreshScope` Bean | 全局开关、限流阈值 |
| 应用配置 | DB `system_config` 表（key 前缀 `app.`） | 管理员 API | 推送 Bean | LLM 默认提供商 |
| 用户配置 | DB `user_config` 表 | 用户 API | 按需加载 | 用户偏好 LLM |
| 任务配置 | DB `task_config` 表 | 任务 API / 调用时 | 进程内传递 | 单次任务的模型覆盖 |

> 启动阶段仅加载 application*.yml 与系统配置；用户/任务配置在请求阶段通过 `SystemConfigService` 实时读取并缓存（TTL 5 min）。

---

## 2. application.yml 完整结构

> 真实文件位于 `woagent-app/src/main/resources/application.yml`。下面给出**所有可配置字段**与默认值的清单。

```yaml
# ============================================================
# Spring 基础
# ============================================================
spring:
  application:
    name: WoAgent
  profiles:
    active: dev              # dev | test | cli | docker | kubernetes | production
  main:
    allow-bean-definition-overriding: true
    allow-circular-references: true
    web-application-type: servlet
    lazy-initialization: false
    banner-mode: console
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration
      - org.springframework.boot.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration
      - org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration
  webflux:
    base-path: /

  # Spring AI 配置
  ai:
    openai:
      api-key: ${LLM_API_KEY}
      base-url: ${LLM_BASE_URL}
      chat:
        options:
          model: ${LLM_MODEL}

  # JPA / Hibernate
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    database-platform: org.hibernate.dialect.MySQLDialect
    properties:
      hibernate:
        jdbc.batch_size: 50
        order_inserts: true
        order_updates: true
        jdbc.fetch_size: 100
    repositories:
      enabled: true

  # 数据源
  datasource:
    url: ${SPRING_DATASOURCE_URL}
    driver-class-name: ${SPRING_DATASOURCE_DRIVER}
    username: ${SPRING_DATASOURCE_USERNAME}
    password: ${SPRING_DATASOURCE_PASSWORD}
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000
      pool-name: woagent-pool

  # 缓存
  cache:
    type: redis                # none | redis | caffeine

  # SQL 初始化
  sql:
    init:
      mode: never              # always | embedded | never

# ============================================================
# WoAgent 业务配置
# ============================================================
woagent:

  # ---- LLM ----
  llm:
    default-provider: deepseek
    default-model: deepseek-v4-flash
    deepseek:
      enabled: true
      apiKey: ${DEEPSEEK_API_KEY}
      baseUrl: ${DEEPSEEK_BASE_URL:https://api.deepseek.com}
      defaultModel: ${DEEPSEEK_MODEL:deepseek-v4-flash}
    openai:
      enabled: false
      apiKey: ${OPENAI_API_KEY:}
      baseUrl: ${OPENAI_BASE_URL:https://api.openai.com}
      defaultModel: ${OPENAI_MODEL:gpt-4o-mini}
    ollama:
      enabled: false
      baseUrl: ${OLLAMA_BASE_URL:http://localhost:11434}
      defaultModel: ${OLLAMA_MODEL:qwen2.5:7b}
    vllm:
      enabled: false
      baseUrl: ${VLLM_BASE_URL:http://localhost:8000}
      defaultModel: ${VLLM_MODEL:meta-llama/Llama-3-8B-Instruct}
    moka:
      enabled: true
      api-keys: ${MOKA_API_KEYS:}
      base-url: ${MOKA_BASE_URL:https://api.moka-ai.com}
      default-model: ${MOKA_MODEL:moka/claude-sonnet-4-5}
      models: ${MOKA_MODELS:moka/claude-sonnet-4-5,moka/claude-haiku-4-5}
    fallback:
      providers: [deepseek, openai, moka]   # 故障转移顺序
      timeout-seconds: 30
    rate-limit:
      requests-per-minute: 20

  # ---- 安全 ----
  security:
    input-validation:
      max-input-length: 10000
      max-query-length: 500
      enable-sanitization: true
    api-key:
      enable-rotation: true
      health-check-interval: 300
      max-retry-attempts: 3
    rate-limit:
      enabled: true
      requests-per-minute: 60
      requests-per-hour: 1000
      requests-per-second: 600
    encryption:
      algorithm: AES/GCM/NoPadding
      key-length: 256
      key-rotation-days: 90
    cors:
      allowed-origins: ${CORS_ALLOWED_ORIGINS:http://localhost:3000}
      allowed-methods: GET,POST,PUT,DELETE,OPTIONS
      allowed-headers: "*"
      allow-credentials: true
      max-age: 3600

  # ---- Swarm ----
  swarm:
    default-timeout: 300
    max-concurrent-runs: 100
    cleanup-interval: 3600000
    vote:
      default-strategy: MAJORITY       # MAJORITY | UNANIMOUS | WEIGHTED
      default-timeout: 300

  # ---- Workflow ----
  workflow:
    default-timeout: 1800
    max-nodes: 200
    max-concurrent-executions: 50
    templates-dir: classpath:workflow-templates/

  # ---- Tool ----
  tool:
    timeout-seconds: 60
    max-concurrent: 200
    rate-limit:
      default-per-minute: 100

  # ---- 可观测性 ----
  observability:
    otel:
      enabled: ${OTEL_ENABLED:true}
      endpoint: ${OTEL_EXPORTER_OTLP_ENDPOINT:http://localhost:4317}
      service-version: ${OTEL_SERVICE_VERSION:1.0.0}
    tracing:
      enabled: true
      sampling-rate: 0.1
    metrics:
      enabled: true
      export-interval: 60

  # ---- BOSS 通信 ----
  boss:
    communication:
      enabled: true
      approval-timeout: 10
      question-timeout: 5
      progress-report-interval: 1
      auto-approve: false
      smart-batching:
        enabled: true
        batch-size: 5
        batch-wait-hours: 2
      websocket:
        enabled: true
        endpoint: /ws/boss

# ============================================================
# Spring Boot Actuator
# ============================================================
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  endpoint:
    health:
      show-details: when_authorized
      probes:
        enabled: true
  tracing:
    sampling:
      probability: ${OTEL_TRACES_SAMPLER_ARG:1.0}
  observations:
    annotations:
      enabled: true

# ============================================================
# JWT
# ============================================================
jwt:
  secret: ${JWT_SECRET:please-replace-me-with-48-bytes-random}
  expiration: 86400000
  refresh-expiration: 604800000
  issuer: woagent

# ============================================================
# Logging
# ============================================================
logging:
  level:
    root: INFO
    com.weiransoft.woagent: INFO
    org.springframework: WARN
    org.hibernate: WARN
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n"
    file:    "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n"
  file:
    name: logs/woagent.log
    max-size: 100MB
    max-history: 30
```

---

## 3. 关键配置项

### 3.1 数据库

```yaml
spring:
  datasource:
    url: jdbc:postgresql://pg-cluster:5432/woagent
    username: woagent
    password: ${POSTGRES_PASSWORD}
    hikari:
      maximum-pool-size: 30
      connection-timeout: 5000
```

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `spring.datasource.url` | sqlite 本地文件 | 生产必须替换为 PostgreSQL |
| `spring.jpa.hibernate.ddl-auto` | `update` | 仅用于轻量迁移；大表改用 Flyway |
| `spring.jpa.properties.hibernate.jdbc.batch_size` | `50` | 批量插入性能 |
| `spring.datasource.hikari.maximum-pool-size` | `20` | 经验值 = (峰值 QPS × 平均查询耗时) / 1000 × 1.5 |

### 3.2 LLM

| 字段 | 说明 |
| --- | --- |
| `woagent.llm.default-provider` | 全局默认 LLM 提供商 |
| `woagent.llm.<provider>.enabled` | 是否启用该 Provider |
| `woagent.llm.<provider>.apiKey` | API Key；**必须通过环境变量注入** |
| `woagent.llm.fallback.providers` | 故障转移顺序列表 |
| `woagent.llm.rate-limit.requests-per-minute` | 每用户每分钟最大调用次数 |

### 3.3 安全

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `jwt.secret` | _占位_ | HS256 密钥，**禁止硬编码** |
| `jwt.expiration` | `86400000` | Token 有效期（ms） |
| `woagent.security.input-validation.max-input-length` | `10000` | 防止超大请求体耗尽内存 |
| `woagent.security.rate-limit.enabled` | `true` | 关闭后将由网关统一限流 |
| `woagent.security.encryption.algorithm` | `AES/GCM/NoPadding` | 数据库敏感字段加密算法 |
| `woagent.security.encryption.key-rotation-days` | `90` | 加密密钥自动轮询周期 |

### 3.4 监控

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `woagent.observability.otel.enabled` | `true` | 关闭后使用 NoOp 实现 |
| `woagent.observability.otel.endpoint` | `http://localhost:4317` | OTLP gRPC |
| `woagent.observability.tracing.sampling-rate` | `0.1` | 采样率 0.0~1.0 |
| `management.endpoints.web.exposure.include` | `health,info,metrics,prometheus` | Actuator 暴露范围 |

### 3.5 Swarm

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `woagent.swarm.default-timeout` | `300` | 群组任务默认超时（秒） |
| `woagent.swarm.max-concurrent-runs` | `100` | 全局最大并发 Swarm 数 |
| `woagent.swarm.vote.default-strategy` | `MAJORITY` | 投票策略 |

### 3.6 Tool

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `woagent.tool.timeout-seconds` | `60` | 工具默认超时 |
| `woagent.tool.max-concurrent` | `200` | 工具最大并发 |
| `woagent.tool.rate-limit.default-per-minute` | `100` | 工具默认限流 |

---

## 4. 环境变量映射

> 命名规则：Spring 属性 `lower.case.dot` → 环境变量 `UPPER_SNAKE_CASE`，并在 `application.yml` 中通过 `${VAR:default}` 注入。

| Spring 属性 | 环境变量 | 默认 | 必填 |
| --- | --- | --- | --- |
| `spring.profiles.active` | `SPRING_PROFILES_ACTIVE` | `dev` | × |
| `server.port` | `SERVER_PORT` | `8080` | × |
| `spring.datasource.url` | `SPRING_DATASOURCE_URL` | sqlite | × |
| `spring.datasource.username` | `SPRING_DATASOURCE_USERNAME` | _空_ | × |
| `spring.datasource.password` | `SPRING_DATASOURCE_PASSWORD` | _空_ | √（生产） |
| `jwt.secret` | `JWT_SECRET` | _占位_ | √ |
| `woagent.security.encryption.key` | `WOAGENT_SECURITY_ENCRYPTION_KEY` | _空_ | √ |
| `woagent.llm.deepseek.apiKey` | `DEEPSEEK_API_KEY` | _空_ | × |
| `woagent.llm.deepseek.baseUrl` | `DEEPSEEK_BASE_URL` | `https://api.deepseek.com` | × |
| `woagent.llm.deepseek.defaultModel` | `DEEPSEEK_MODEL` | `deepseek-v4-flash` | × |
| `spring.ai.openai.api-key` | `OPENAI_API_KEY` | _空_ | × |
| `spring.ai.openai.base-url` | `OPENAI_BASE_URL` | _空_ | × |
| `woagent.llm.moka.api-keys` | `MOKA_API_KEYS` | _空_ | × |
| `woagent.llm.moka.base-url` | `MOKA_BASE_URL` | `https://api.moka-ai.com` | × |
| `woagent.llm.moka.default-model` | `MOKA_MODEL` | `moka/claude-sonnet-4-5` | × |
| `woagent.observability.otel.enabled` | `OTEL_ENABLED` | `true` | × |
| `woagent.observability.otel.endpoint` | `OTEL_EXPORTER_OTLP_ENDPOINT` | `http://localhost:4317` | × |
| `management.tracing.sampling.probability` | `OTEL_TRACES_SAMPLER_ARG` | `1.0` | × |
| `spring.security.cors.allowed-origins` | `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | × |
| `woagent.boss.communication.enabled` | `WOAGENT_BOSS_COMMUNICATION_ENABLED` | `true` | × |

> Spring 默认也会将 `LOWER_DOT` 转为 `UPPER_UNDERSCORE`（relaxed binding），因此 `JWT_SECRET` 会被自动映射到 `jwt.secret`。**官方推荐使用显式 `${JWT_SECRET}` 形式**以便审计。

---

## 5. 多环境 Profile

WoAgent 默认提供 5 个 Profile（位于 `woagent-app/src/main/resources/`）：

| Profile | 用途 | 数据源 | Web 类型 | 关键差异 |
| --- | --- | --- | --- | --- |
| `dev` | 本地开发 | 同主配置 | servlet | 启用 Spring DevTools 友好日志 |
| `test` | 单元/集成测试 | H2 / Testcontainers | servlet | 关闭 JWT 中间件 |
| `cli` | CLI 客户端 | SQLite | none | 关闭 HTTP、WS、Mail |
| `docker` | 容器 | 由环境变量指定 | servlet | 适配容器时区与资源限制 |
| `kubernetes` | K8s | 由环境变量指定 | servlet | 启用 OTEL、K8s 服务发现 |
| `production` | 生产 | 强制 PostgreSQL | servlet | 严格日志级别、开启审计 |

### 5.1 激活方式

```bash
# 命令行
java -jar woagent-app.jar --spring.profiles.active=production

# 环境变量
SPRING_PROFILES_ACTIVE=production java -jar woagent-app.jar

# 启动脚本
./scripts/woagent-start.sh -p production
```

### 5.2 profile 专属 application-{profile}.yml

`application-cli.yml` 示例（节选）：

```yaml
spring:
  config:
    activate:
      on-profile: cli
  main:
    web-application-type: none
    banner-mode: off
    lazy-initialization: true
  datasource:
    url: jdbc:sqlite:./data/WoAgent.db
    driver-class-name: org.sqlite.JDBC
```

> 多 Profile 可叠加：`SPRING_PROFILES_ACTIVE=production,monitoring`，`application-monitoring.yml` 会被一并加载。

---

## 6. 配置热更新机制

### 6.1 系统/应用配置

`SystemConfigService` 监听 DB `system_config` 表变更事件（通过 PostgreSQL `LISTEN/NOTIFY` 或定时轮询），触发 `@RefreshScope` Bean 重建。

启用步骤：

1. 引入 `spring-cloud-context`（已包含）
2. 配置 DB 通知：
   ```yaml
   spring:
     datasource:
       url: jdbc:postgresql://pg:5432/woagent
   woagent:
     config:
       refresh:
         enabled: true
         mode: notify     # notify | poll
         poll-interval-seconds: 30
   ```
3. 暴露 actuator 端点：`management.endpoints.web.exposure.include` 加上 `refresh,configprops,beans`

调用刷新：

```bash
curl -X POST http://localhost:8080/actuator/refresh \
  -H "Authorization: Bearer ${ADMIN_TOKEN}"
```

### 6.2 用户/任务配置

- 用户配置：通过 `GET /api/users/{id}/preferences` 读取，前端在用户修改后主动调用 `PUT` 即可。
- 任务配置：仅在执行请求的 payload 中覆盖（`task.taskMetadata`），不持久化全局。

### 6.3 K8s ConfigMap 热更新（推荐）

```bash
kubectl -n woagent edit cm woagent-config
# ConfigMap 不会自动 reload Pod
kubectl -n woagent rollout restart deploy/woagent
```

---

## 7. 加密配置项

### 7.1 加密范围

| 字段 | 加密方式 | 存储位置 |
| --- | --- | --- |
| 数据库敏感列（API Key、Pairing Token） | AES-256-GCM | DB `bytea` / `BLOB` |
| LLM API Key | AES-256-GCM | DB `provider.api_key` |
| 用户密码 | BCrypt（cost=12） | DB `user.password_hash` |
| Token | HS256 签名 | 无（无状态） |
| 配置文件密钥 | 不加密 | 注入到 K8s Secret |

### 7.2 密钥生成

```bash
# JWT 密钥（≥ 48 字节随机）
openssl rand -base64 48
# 加密密钥（32 字节，Base64）
openssl rand -base64 32
```

### 7.3 配置示例

```yaml
woagent:
  security:
    encryption:
      algorithm: AES/GCM/NoPadding
      key-length: 256
      key-rotation-days: 90
      # 旧密钥（轮换期间兼容）
      previous-key: ${WOAGENT_SECURITY_ENCRYPTION_PREV_KEY:}
```

### 7.4 密钥轮换

1. 生成 `NEW_KEY`，写入 `WOAGENT_SECURITY_ENCRYPTION_KEY`
2. 将旧密钥写入 `WOAGENT_SECURITY_ENCRYPTION_PREV_KEY`
3. 启动后，加密使用 NEW_KEY，解密兼容两种密钥
4. 异步任务重加密：扫描 `cost_record`、`provider.api_key` 等敏感表，写回 NEW_KEY
5. 重加密完成后移除 `previous-key`，进入下一轮换周期

---

## 8. 配置最佳实践

1. **绝不** 把真实密钥写入 `application.yml`，仅使用 `${ENV:default}` 形式
2. **永远** 显式声明 `jwt.secret` 与 `woagent.security.encryption.key`，避免默认值进入生产
3. **分层** 配置：基础设施（DB、Redis）放环境变量，业务开关放 DB 系统配置
4. **审计**：所有系统配置变更通过 `audit_log` 表留痕，可在 `Admin Console` 检索
5. **验证**：CI 流水线使用 `spring-boot-configuration-processor` + `spring-boot-starter-test` 的 `@ConfigurationPropertiesBindingPostProcessor` 进行配置 schema 校验
6. **文档**：每次配置变更必须同步更新本文档，PR Reviewer 强制 review

---

## 9. 常见问题

- Q：为什么改了 `application.yml` 没生效？
  A：检查 `SPRING_PROFILES_ACTIVE` 与 `spring.config.location`；Spring Boot 4.0 起会优先使用 OS 环境变量。
- Q：K8s 中 ConfigMap 更新后 Pod 内配置不变？
  A：`ConfigMap` 默认不会触发 Pod 重建，需 `kubectl rollout restart`。
- Q：为什么 LLM API Key 总是 `Invalid`？
  A：检查 `woagent.llm.<provider>.apiKey` 是否同时设置了环境变量与 yml，二者优先级以环境变量为准。
