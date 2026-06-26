# WoAgent R2DBC 高频实体迁移架构设计

| 文档版本 | 编制日期 | 编制人 | 适用项目 |
| :--- | :--- | :--- | :--- |
| v1.0 | 2026-06-13 | 架构师 | WoAgent (JPA → R2DBC) |

---

## 0. 背景与目标

### 0.1 背景

WoAgent 当前业务侧基于 Spring Data JPA + Hibernate 提供数据库访问能力，但 Agent 记忆、审计日志、知识库、经验库、Prompt 模板等模块存在以下痛点：

1. **高频写入阻塞线程**：AuditLogEntity 在每个 HTTP 请求拦截后同步落库，单条插入 5-15 ms 阻塞 Servlet 线程；Memory 在每个 Agent 推理周期内连续写入 1-5 条；知识库向量写入 BLOB 字段阻塞时间更长。
2. **高频查询全表扫描**：按 `agent_id` 拉取记忆、按 `run_id` 拉取消息、审计日志按时间范围导出，三类查询单次返回 1k-50k 条记录，阻塞期间其他请求无法处理。
3. **批写入能力缺失**：JPA 单条 INSERT 路径在 100 并发下数据库 CPU 80%+，连接池满后请求大量超时。
4. **背压不友好**：JPA 没有响应式流语义，无法在调用方与数据库之间形成自然的反压链路。

R2DBC（Reactive Relational Database Connectivity）作为 Spring 官方响应式关系数据库访问规范，能够在 Netty/虚拟线程上提供非阻塞的连接获取与结果读取，并通过 Reactor 的 Mono/Flux 提供完整背压能力。

### 0.2 目标

本次迁移针对以下 5 个高频实体，将 R2DBC 作为高频路径的标准实现，JPA 版本作为冷路径/兼容层保留：

| 序号 | 实体 | 业务域 | 单机预估 QPS（写） | 单机预估 QPS（读） |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Memory | Agent 记忆 | 200-500 | 100-300 |
| 2 | KnowledgeItem | 知识库 | 50-200 | 80-150 |
| 3 | AuditLogEntity | 审计日志 | 1000-5000 | 100-500 |
| 4 | Experience | 经验库 | 30-100 | 50-120 |
| 5 | AgentPromptTemplateEntity | Prompt 模板 | 10-30 | 200-800 |

### 0.3 非目标

- 不替换或下线 JPA 实体，JPA 版本作为冷路径/迁移期兼容层长期保留。
- 不引入 NoSQL、不做数据库分片、不做读写分离。
- 不修改表结构 DDL，所有迁移在 DDL 不变的前提下完成（除新增 R2DBC 性能相关索引外，见 1.2.x）。
- 不修改 BOM 已声明的技术栈（spring-boot-starter-data-r2dbc、r2dbc-postgresql、r2dbc-mysql、r2dbc-h2 已在 BOM 中）。

---

## 1. 架构设计

### 1.1 系统边界与模块划分

#### 1.1.1 包结构

新增 R2DBC 实体与仓库使用与现有 `ChatMessageEntityR2dbc` 相同的目录约定：

```
woagent-core
├── entity
│   ├── Memory.java                       (JPA 版本，保留)
│   ├── KnowledgeItem.java                (JPA 版本，保留)
│   ├── AuditLogEntity.java               (JPA 版本，保留)
│   ├── Experience.java                   (JPA 版本，保留)
│   ├── AgentPromptTemplateEntity.java    (JPA 版本，保留)
│   └── r2dbc                             (新增 R2DBC 实体包)
│       ├── ChatMessageEntityR2dbc.java               (已存在)
│       ├── MemoryEntityR2dbc.java
│       ├── KnowledgeItemR2dbc.java
│       ├── AuditLogEntityR2dbc.java
│       ├── ExperienceR2dbc.java
│       └── AgentPromptTemplateEntityR2dbc.java
└── repository
    ├── MemoryRepository.java                          (JPA，保留)
    ├── KnowledgeItemRepository.java                   (JPA，保留)
    ├── ExperienceRepository.java                      (JPA，保留)
    ├── AgentPromptTemplateRepository.java             (JPA，保留)
    └── r2dbc                                          (新增 R2DBC 仓库包)
        ├── ReactiveChatMessageRepository.java         (已存在)
        ├── ReactiveMemoryRepository.java
        ├── ReactiveKnowledgeItemRepository.java
        ├── ReactiveAuditLogRepository.java
        ├── ReactiveExperienceRepository.java
        └── ReactiveAgentPromptTemplateRepository.java

woagent-business
├── audit
│   └── ReactiveAuditLogService.java                   (位于 audit 包)
└── service
    ├── ReactiveChatMessageService.java                (已存在，作为基准)
    ├── ReactiveMemoryService.java
    ├── ReactiveKnowledgeItemService.java
    ├── ReactiveExperienceService.java
    └── ReactiveAgentPromptTemplateService.java
```

> **命名规范**：R2DBC 实体类名以 `R2dbc` 后缀结尾（与现有 `ChatMessageEntityR2dbc` 一致），R2DBC 仓库以 `Reactive` 前缀（与 Spring Data R2DBC 官方约定一致）。

#### 1.1.2 模块依赖

```mermaid
graph TB
    subgraph 业务调用方
        A[WebFlux Controller / Agent Runtime / Job]
    end

    subgraph 业务服务层
        B[ReactiveMemoryService]
        C[ReactiveKnowledgeItemService]
        D[ReactiveAuditLogService]
        E[ReactiveExperienceService]
        F[ReactiveAgentPromptTemplateService]
    end

    subgraph 数据访问层
        G[ReactiveMemoryRepository]
        H[ReactiveKnowledgeItemRepository]
        I[ReactiveAuditLogRepository]
        J[ReactiveExperienceRepository]
        K[ReactiveAgentPromptTemplateRepository]
    end

    subgraph 数据源
        L[(R2DBC ConnectionFactory<br/>PostgreSQL / MySQL / H2)]
    end

    A -->|高频写读| B
    A -->|高频写读| C
    A -->|高频写| D
    A -->|高频写读| E
    A -->|高频读| F

    B --> G
    C --> H
    D --> I
    E --> J
    F --> K

    G --> L
    H --> L
    I --> L
    J --> L
    K --> L
```

**模块依赖规则**：
- `woagent-core` 模块提供实体 + 仓库，R2DBC 实体通过 `fromJpa(JPA)` 静态方法创建、通过 `toJpa()` 实例方法转回 JPA 实体。
- `woagent-business` 模块提供服务层，调用 `woagent-core` 提供的 R2DBC 仓库。
- 不允许 Service 层直接持有 JPA 实体与 R2DBC 实体两套引用——为保持业务侧 API 稳定，Service 对外暴露 JPA 实体（与现状一致），内部通过 `fromJpa / toJpa` 转换。
- 测试位于 `woagent-business/src/test` 与 `woagent-core/src/test`，脚本位于 `tests/scripts/`，符合仓库测试规范。

#### 1.1.3 兼容策略总览

| 阶段 | 范围 | 写入路径 | 读取路径 | 退出条件 |
| :--- | :--- | :--- | :--- | :--- |
| 阶段一 双写 | 5 实体全部 | Service 同时写 JPA + R2DBC | 仍走 JPA | 数据一致性校验通过 7 天 |
| 阶段二 R2DBC 主导 | 5 实体全部 | Service 优先写 R2DBC，异步补偿写 JPA | 高频读路径切到 R2DBC | R2DBC 错误率 < 0.1% 持续 14 天 |
| 阶段三 JPA 兜底 | 5 实体全部 | Service 写 R2DBC；JPA 路径保留为只读 fallback | R2DBC 为唯一读路径 | 持续运行 |
| 阶段四 JPA 下线（可选） | 待评估 | 删除 JPA Service 路径 | 删除 JPA 路径 | 业务方全部接受纯 R2DBC |

> 本次交付重点为阶段一（双写期）的代码骨架与切换开关，阶段二/三/四以配置开关形式预留。

---

### 1.2 数据模型设计

#### 1.2.1 通用约束

所有 R2DBC 实体遵循以下约定：

1. **包路径**：`com.weiransoft.woagent.core.entity.r2dbc.<Name>R2dbc`
2. **注解**：
   - `@Table("表名")` 与 JPA `@Table(name=...)` 一致，**不**使用 `@Table` 的 JPA 注解。
   - `@Id` 来自 `org.springframework.data.annotation.Id`（非 JPA）。
   - `@Column("列名")` 来自 `org.springframework.data.relational.core.mapping.Column`。
   - **禁止**使用 `@GeneratedValue`（R2DBC 不支持 JPA 主键生成策略）。主键生成在 Service 层 `prepareForPersist` 中调用 `UUID.randomUUID().toString()` 注入，对应列保持 `VARCHAR(36)`。
3. **字段类型映射**（R2DBC 与 JPA 差异点）：

   | JPA 字段类型 | R2DBC 字段类型 | 说明 |
   | :--- | :--- | :--- |
   | `String` | `String` | VARCHAR/TEXT 直接支持 |
   | `Integer` | `Integer` | R2DBC 1.0 完整支持 |
   | `Long` | `Long` | R2DBC 1.0 完整支持 |
   | `Double` | `Double` | R2DBC 1.0 完整支持 |
   | `boolean` | `boolean` | 映射为 BIT/BOOLEAN |
   | `Boolean` | `Boolean` | 可空 BOOLEAN |
   | `Instant` | `Instant` | R2DBC PostgreSQL 1.0.5+ 支持 |
   | `byte[]` | `byte[]` | 映射为 BLOB/bytea，统一使用 `R2dbcRepository.save()` 标准写入，由驱动层处理字节流；不强制引入 `DatabaseClient` 自定义 INSERT |
   | `Enum` | `String` | 实体中保存为字符串；当前 `AgentPromptTemplateEntity.TemplateType` 在 `AgentPromptTemplateEntityR2dbc.fromJpa/toJpa` 中手工转换，不依赖全局 `CustomConversions` |
   | `@PrePersist` 钩子 | **删除** | R2DBC 不支持生命周期回调；改为实体提供实例方法 `applyAuditTimestamps()`，由 Service 层在持久化前显式调用 |
   | `@PreUpdate` 钩子 | **删除** | 同上 |
   | `Optional<T>` 返回 | `Mono<T>` | R2DBC 仓库自然返回 Mono |
   | `List<T>` 返回 | `Flux<T>` | R2DBC 仓库自然返回 Flux |

4. **索引**：R2DBC 实体不写 `@Index` 注解（R2DBC 不支持），索引通过 Flyway/Liquibase 迁移脚本显式维护。

#### 1.2.2 Memory 实体

| 项 | 设计 |
| :--- | :--- |
| 表名 | `memories` |
| R2DBC 实体类 | `com.weiransoft.woagent.core.entity.r2dbc.MemoryEntityR2dbc` |
| 主键策略 | UUID 在 Service 层生成，类型 `String(36)` |
| 时间字段 | `createdAt`（NOT NULL，service 显式 set）、`updatedAt`（NOT NULL，service 显式 set） |
| 唯一约束 | （无；依赖应用层幂等） |
| 索引建议 | `idx_memory_agent_type (agent_id, memory_type)`、`idx_memory_agent_imp (agent_id, importance DESC)`、`idx_memory_conv (conversation_id)`、`idx_memory_created (created_at)` |
| 与 JPA 差异 | 1) 删除 `@PrePersist/@PreUpdate`，Service 层调用 `MemoryEntityR2dbc.applyAuditTimestamps()` 实例方法；2) `byte[] embedding` 字段保留，使用 `R2dbcRepository.save()` 标准写入，由驱动层处理字节流；3) 增加 `importance` 复合索引，配合 `findByAgentIdOrderByImportanceDesc` 高频读 |
| 核心查询 | `findByAgentIdAndMemoryType`、`findByAgentIdOrderByImportanceDesc`、`findByAgentIdOrderByAccessCountDesc`、`incrementAccessCount`（自定义 UPDATE，返回 Mono<Long>） |

#### 1.2.3 KnowledgeItem 实体

| 项 | 设计 |
| :--- | :--- |
| 表名 | `knowledge_items` |
| R2DBC 实体类 | `com.weiransoft.woagent.core.entity.r2dbc.KnowledgeItemR2dbc` |
| 主键策略 | UUID 在 Service 层生成 |
| 时间字段 | `createdAt`、`updatedAt`、`expiresAt`、`lastAccessedAt` |
| 索引建议 | `idx_knowledge_workspace_type (workspace_id, knowledge_type)`、`idx_knowledge_workspace_category (workspace_id, category)`、`idx_knowledge_expires (expires_at)`（部分索引 `WHERE expires_at IS NOT NULL`） |
| 与 JPA 差异 | 1) 删除 `@PrePersist/@PreUpdate`，Service 层调用 `KnowledgeItemR2dbc.applyAuditTimestamps()` 实例方法；2) `setDescription` 方法删除（与 `setContent` 重名，造成 R2DBC 写入歧义），迁移到 Service 层处理；3) `embedding` 字段保留，使用 `R2dbcRepository.save()` 标准写入；4) 增加 `expires_at` 索引，支持后台过期清理任务 `cleanupExpired(Instant cutoffTime)` |
| 核心查询 | `findByWorkspaceIdAndKnowledgeType`、`findByWorkspaceIdAndCategory`、`findBySourceId`、`findAllByOrderByAccessCountDesc`、`incrementAccessById`、`deleteExpired`（DELETE） |

#### 1.2.4 AuditLogEntity 实体

| 项 | 设计 |
| :--- | :--- |
| 表名 | `audit_logs` |
| R2DBC 实体类 | `com.weiransoft.woagent.core.entity.r2dbc.AuditLogEntityR2dbc` |
| 主键策略 | UUID 在 Service 层生成 |
| 时间字段 | `timestamp`（NOT NULL，默认 Instant.now()） |
| 索引建议 | `idx_audit_logs_user_ts (user_id, timestamp DESC)`、`idx_audit_logs_ws_ts (workspace_id, timestamp DESC)`、`idx_audit_logs_action_ts (action, timestamp DESC)`、`idx_audit_logs_risk_ts (risk_level, timestamp DESC) WHERE risk_level IN ('HIGH','CRITICAL')` |
| 与 JPA 差异 | 1) 删除 `@PrePersist`，Service 层调用 `AuditLogEntityR2dbc.applyAuditTimestamps()` 实例方法；2) `Boolean isRead` 保留为包装类型，默认 `false`，数据库列保持 `NOT NULL DEFAULT false`；3) 移除 `addTag` 业务方法，标签拼接由 Service 层处理；4) 增加 `idx_audit_logs_covering (timestamp, event_type, risk_level)` 用于按时间范围导出审计报表的覆盖索引；5) **关键**：审计批量写入通过 `ReactiveAuditLogRepository.batchInsert()` 默认实现（复用 `R2dbcRepository.saveAll()`），由 Service 层 `Flux.buffer(50)` 分批调用，单批内事务保证原子性 |
| 核心查询 | `findByUserIdOrderByTimestampDesc`、`findByWorkspaceIdAndTimestampBetween`、`findByActionAndTimestampBetween`、`countByRiskLevelAndTimestampGreaterThan`、`batchInsert(List<AuditLogEntityR2dbc>)`（默认实现复用 `saveAll()`，后续可替换为自定义多值 INSERT）、`deleteOlderThan`（保留 90 天） |

#### 1.2.5 Experience 实体

| 项 | 设计 |
| :--- | :--- |
| 表名 | `experiences` |
| R2DBC 实体类 | `com.weiransoft.woagent.core.entity.r2dbc.ExperienceR2dbc` |
| 主键策略 | UUID 在 Service 层生成 |
| 时间字段 | `createdAt`、`updatedAt`、`lastUsedAt` |
| 索引建议 | `idx_exp_agent_type (agent_id, experience_type)`、`idx_exp_imp (importance DESC, usage_count DESC)`、`idx_exp_created (created_at)` |
| 与 JPA 差异 | 1) 删除 `@PrePersist/@PreUpdate`，Service 层调用 `ExperienceR2dbc.applyAuditTimestamps()` 实例方法；2) `createSuccess` / `createFailure` 静态工厂方法保留；3) `incrementUsage` 业务方法删除，改为 `ReactiveExperienceRepository.incrementUsageById(String id, Instant now)` 返回 `Mono<Long>`，避免 R2DBC 不支持的实体 dirty checking；4) `byte[] embedding` 字段保留，使用 `R2dbcRepository.save()` 标准写入 |
| 核心查询 | `findByAgentIdAndExperienceType`、`findByAgentIdAndCategory`、`findAllByOrderByImportanceDesc`、`findAllByOrderByUsageCountDesc`、`incrementUsageById` |

#### 1.2.6 AgentPromptTemplateEntity 实体

| 项 | 设计 |
| :--- | :--- |
| 表名 | `agent_prompt_templates` |
| R2DBC 实体类 | `com.weiransoft.woagent.core.entity.r2dbc.AgentPromptTemplateEntityR2dbc` |
| 主键策略 | UUID 在 Service 层生成 |
| 时间字段 | `createdAt`、`updatedAt` |
| 索引建议 | `uk_prompt_role_version (role_type, version)` UNIQUE、`idx_prompt_role_active (role_type, is_active) WHERE is_active = true`（部分唯一索引，确保每个角色只有 1 条激活模板）、`idx_prompt_created (created_at)` |
| 与 JPA 差异 | 1) 删除 `@PrePersist/@PreUpdate`，Service 层调用 `AgentPromptTemplateEntityR2dbc.applyAuditTimestamps()` 实例方法；2) `Enum TemplateType` 改为 `String templateType` 存储，实体 `fromJpa/toJpa` 中手工 `Enum.name()`/`Enum.valueOf()` 转换，不依赖全局 `CustomConversions`；3) `boolean isActive` 字段保留；4) `findActiveByRoleType` 改为 `Mono<AgentPromptTemplateEntityR2dbc> findFirstByRoleTypeAndIsActiveTrueOrderByVersionDesc(String roleType)`；5) `deactivateAllByRoleType` 与 `activateById` 为自定义 UPDATE，按 1.3.1 约定返回 `Mono<Long>`；6) **关键**：模板生效走事务：`@Transactional` 方法 `activateNewVersion(roleType, newVersionId)` 在事务内先 `deactivateAllByRoleType(roleType)` 再 `activateById(newVersionId)` |
| 核心查询 | `findByRoleTypeOrderByVersionDesc`、`findFirstByRoleTypeAndIsActiveTrueOrderByVersionDesc`、`findByRoleTypeAndTemplateTypeOrderByVersionDesc`、`findByRoleTypeAndVersion`、`deactivateAllByRoleType`、`activateById`、`searchTemplates(roleType, templateType, isActive)` |

---

### 1.3 Repository 设计

#### 1.3.1 通用约定

```java
package com.weiransoft.woagent.core.repository.r2dbc;

import com.weiransoft.woagent.core.entity.r2dbc.<Name>R2dbc;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface Reactive<Name>Repository extends R2dbcRepository<<Name>R2dbc, String> {
    // @Query 方法集中在此处
}
```

**强制约束**：
- **必须**继承 `R2dbcRepository<T, ID>`（Spring Data R2DBC 提供 `save/saveAll/findById/existsById/count/deleteById` 等基础方法）。
- **必须**使用 `@Repository` 注解（被 `R2dbcConfig.R2dbcRepositoryConfiguration` 的 `@EnableR2dbcRepositories` 扫描）。
- **必须**避免出现阻塞调用（R2DBC 仓库方法返回 Mono/Flux 后，下游 `subscribe` 也不允许出现 `.block()`）。
- `@Query` 中的 SQL 与现有 JPA `@Query` 语义一致，但 JPQL 改为原生 SQL：表名/列名与 DDL 保持一致。
- 自定义更新/删除操作返回 `Mono<Long>`（受影响行数）；标记类更新（如 `markAsRead`）返回 `Mono<Integer>`。

#### 1.3.2 5 个仓库的方法签名（节选关键方法）

##### ReactiveMemoryRepository

```java
Flux<MemoryEntityR2dbc> findByAgentId(String agentId);
Flux<MemoryEntityR2dbc> findByWorkspaceId(String workspaceId);
Flux<MemoryEntityR2dbc> findByMemoryType(String memoryType);
Flux<MemoryEntityR2dbc> findByAgentIdAndMemoryType(String agentId, String memoryType);
Flux<MemoryEntityR2dbc> findByConversationId(String conversationId);
Flux<MemoryEntityR2dbc> findBySource(String source);
Flux<MemoryEntityR2dbc> findByAgentIdOrderByImportanceDesc(String agentId);
Flux<MemoryEntityR2dbc> findByAgentIdOrderByAccessCountDesc(String agentId);

@Query("UPDATE memories SET access_count = COALESCE(access_count, 0) + 1, " +
           "last_accessed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = :id")
    Mono<Long> incrementAccessCount(@Param("id") String id);

@Query("UPDATE memories SET decay_factor = COALESCE(decay_factor, 1.0) * (1 - :decayRate), " +
       "updated_at = CURRENT_TIMESTAMP WHERE id = :id")
Mono<Long> applyDecay(@Param("id") String id, @Param("decayRate") Double decayRate);

@Query("DELETE FROM memories WHERE agent_id = :agentId")
Mono<Long> deleteByAgentId(String agentId);

@Query("DELETE FROM memories WHERE id = :id")
Mono<Long> deleteByIdReturningCount(@Param("id") String id);

Mono<Long> countByAgentId(@Param("agentId") String agentId);
```

##### ReactiveKnowledgeItemRepository

```java
Flux<KnowledgeItemR2dbc> findByWorkspaceId(String workspaceId);
Flux<KnowledgeItemR2dbc> findByKnowledgeType(String knowledgeType);
Flux<KnowledgeItemR2dbc> findByCategory(String category);
Flux<KnowledgeItemR2dbc> findBySource(String source);
Flux<KnowledgeItemR2dbc> findBySourceId(String sourceId);
Flux<KnowledgeItemR2dbc> findByWorkspaceIdAndKnowledgeType(String workspaceId, String knowledgeType);
Flux<KnowledgeItemR2dbc> findByWorkspaceIdAndCategory(String workspaceId, String category);
Flux<KnowledgeItemR2dbc> findByCreatedBy(String createdBy);
Flux<KnowledgeItemR2dbc> findByPurpose(String purpose);
Flux<KnowledgeItemR2dbc> findAllByOrderByAccessCountDesc();

@Query("UPDATE knowledge_items SET access_count = COALESCE(access_count, 0) + 1, " +
           "last_accessed_at = :now, updated_at = :now WHERE id = :id")
    Mono<Long> incrementAccessById(@Param("id") String id, @Param("now") Instant now);

@Query("DELETE FROM knowledge_items WHERE expires_at IS NOT NULL AND expires_at < :cutoffTime")
Mono<Long> deleteExpired(@Param("cutoffTime") Instant cutoffTime);

@Query("DELETE FROM knowledge_items WHERE id = :id")
Mono<Long> deleteByIdReturningCount(@Param("id") String id);

Mono<Long> countByWorkspaceId(@Param("workspaceId") String workspaceId);
```

##### ReactiveAuditLogRepository

```java
Flux<AuditLogEntityR2dbc> findByUserId(String userId);

Flux<AuditLogEntityR2dbc> findByUserIdAndTimestampBetween(String userId, Instant start, Instant end);

Flux<AuditLogEntityR2dbc> findByAction(String action);

Flux<AuditLogEntityR2dbc> findByResource(String resource);

Flux<AuditLogEntityR2dbc> findByResourceStartingWith(String resourcePrefix);

Flux<AuditLogEntityR2dbc> findByGranted(boolean granted);

@Query("SELECT * FROM audit_logs WHERE granted = false ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> findDeniedLogs();

Flux<AuditLogEntityR2dbc> findByRiskLevel(String riskLevel);

@Query("SELECT * FROM audit_logs WHERE risk_level IN ('HIGH', 'CRITICAL') ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> findHighRiskLogs();

@Query("SELECT * FROM audit_logs WHERE timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> findByTimestampBetweenOrderByTimestampDesc(Instant start, Instant end);

Flux<AuditLogEntityR2dbc> findByWorkspaceId(String workspaceId);

Flux<AuditLogEntityR2dbc> findBySessionId(String sessionId);

Flux<AuditLogEntityR2dbc> findByRequestId(String requestId);

Flux<AuditLogEntityR2dbc> findByUserIdAndGranted(String userId, boolean granted);

Mono<Long> countByUserId(String userId);

@Query("SELECT COUNT(*) FROM audit_logs WHERE granted = false")
Mono<Long> countDeniedLogs();

Mono<Long> countByTimestampBetween(Instant start, Instant end);

Mono<Long> countByAction(String action);

@Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT :limit")
Flux<AuditLogEntityR2dbc> findRecentLogs(int limit);

@Query("UPDATE audit_logs SET is_read = true WHERE log_id = :logId")
Mono<Integer> markAsRead(String logId);

@Query("UPDATE audit_logs SET is_read = true WHERE log_id IN (:logIds)")
Mono<Integer> markMultipleAsRead(Iterable<String> logIds);

@Query("DELETE FROM audit_logs WHERE timestamp < :before")
Mono<Long> deleteByTimestampBefore(Instant before);

@Query("SELECT * FROM audit_logs WHERE " +
       "user_id = COALESCE(:userId, user_id) AND " +
       "action = COALESCE(:action, action) AND " +
       "granted = COALESCE(:granted, granted) AND " +
       "timestamp >= COALESCE(:start, timestamp) AND " +
       "timestamp <= COALESCE(:end, timestamp) " +
       "ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> searchLogs(
        String userId, String action, Boolean granted, Instant start, Instant end);

@Query("SELECT * FROM audit_logs WHERE user_id = :userId ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> findByUserIdOrderByTimestampDesc(String userId);

@Query("SELECT * FROM audit_logs WHERE user_id = :userId ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
Flux<AuditLogEntityR2dbc> findByUserIdOrderByTimestampDesc(
        String userId, int limit, long offset);

@Query("SELECT * FROM audit_logs WHERE workspace_id = :workspaceId AND " +
       "timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> findByWorkspaceIdAndTimestampBetween(
        String workspaceId, Instant start, Instant end);

@Query("SELECT * FROM audit_logs WHERE action = :action AND " +
       "timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> findByActionAndTimestampBetween(
        String action, Instant start, Instant end);

@Query("SELECT * FROM audit_logs WHERE risk_level = :riskLevel AND " +
       "timestamp > :start ORDER BY timestamp DESC")
Flux<AuditLogEntityR2dbc> findByRiskLevelAndTimestampGreaterThan(
        String riskLevel, Instant start);

@Query("SELECT COUNT(*) FROM audit_logs WHERE risk_level = :riskLevel AND timestamp > :start")
Mono<Long> countByRiskLevelAndTimestampGreaterThan(String riskLevel, Instant start);

@Query("SELECT COUNT(*) FROM audit_logs WHERE user_id = :userId AND timestamp >= :start")
Mono<Long> countByUserIdSince(String userId, Instant start);

@Query("SELECT COUNT(*) FROM audit_logs WHERE risk_level IN ('HIGH', 'CRITICAL') AND timestamp >= :start")
Mono<Long> countHighRiskSince(Instant start);

@Query("DELETE FROM audit_logs WHERE timestamp < :cutoffTime")
Mono<Long> deleteOlderThan(Instant cutoffTime);

// 批量插入：默认实现复用 saveAll，服务层通过 Flux.buffer(50) 分批调用
default Flux<AuditLogEntityR2dbc> batchInsert(Collection<AuditLogEntityR2dbc> entities) {
    return saveAll(entities);
}
```

##### ReactiveExperienceRepository

```java
Flux<ExperienceR2dbc> findByAgentId(String agentId);
Flux<ExperienceR2dbc> findByWorkspaceId(String workspaceId);
Flux<ExperienceR2dbc> findByExperienceType(String experienceType);
Flux<ExperienceR2dbc> findByCategory(String category);
Flux<ExperienceR2dbc> findByAgentIdAndExperienceType(String agentId, String experienceType);
Flux<ExperienceR2dbc> findByAgentIdAndCategory(String agentId, String category);
Flux<ExperienceR2dbc> findBySource(String source);
Flux<ExperienceR2dbc> findAllByOrderByImportanceDesc();
Flux<ExperienceR2dbc> findAllByOrderByUsageCountDesc();

@Query("UPDATE experiences SET usage_count = COALESCE(usage_count, 0) + 1, last_used_at = :now, updated_at = :now WHERE id = :id")
Mono<Long> incrementUsageById(@Param("id") String id, @Param("now") Instant now);

@Query("DELETE FROM experiences WHERE id = :id")
Mono<Long> deleteByIdReturningCount(@Param("id") String id);

Mono<Long> countByAgentId(@Param("agentId") String agentId);
```

##### ReactiveAgentPromptTemplateRepository

```java
Flux<AgentPromptTemplateEntityR2dbc> findByRoleTypeOrderByVersionDesc(String roleType);
Flux<AgentPromptTemplateEntityR2dbc> findByRoleTypeAndIsActiveOrderByVersionDesc(String roleType, boolean isActive);
Mono<AgentPromptTemplateEntityR2dbc> findFirstByRoleTypeAndIsActiveTrueOrderByVersionDesc(String roleType);
Flux<AgentPromptTemplateEntityR2dbc> findByRoleTypeAndTemplateTypeOrderByVersionDesc(String roleType, String templateType);
Mono<AgentPromptTemplateEntityR2dbc> findByRoleTypeAndVersion(String roleType, String version);
Flux<AgentPromptTemplateEntityR2dbc> findByCreatedByOrderByCreatedAtDesc(String createdBy);
Flux<AgentPromptTemplateEntityR2dbc> findByTemplateTypeAndIsActiveOrderByRoleType(String templateType, boolean isActive);
Flux<AgentPromptTemplateEntityR2dbc> findByTaskRequirementContaining(String keyword);

@Query("UPDATE agent_prompt_templates SET is_active = false, updated_at = :now WHERE role_type = :roleType AND is_active = true")
Mono<Long> deactivateAllByRoleType(@Param("roleType") String roleType, @Param("now") Instant now);

@Query("UPDATE agent_prompt_templates SET is_active = true, updated_at = :now WHERE id = :id")
Mono<Long> activateById(@Param("id") String id, @Param("now") Instant now);

@Query("SELECT t.* FROM agent_prompt_templates t WHERE " +
       "(:roleType IS NULL OR t.role_type = :roleType) AND " +
       "(:templateType IS NULL OR t.template_type = :templateType) AND " +
       "(:isActive IS NULL OR t.is_active = :isActive) " +
       "ORDER BY t.created_at DESC LIMIT :limit OFFSET :offset")
Flux<AgentPromptTemplateEntityR2dbc> searchTemplates(
    @Param("roleType") String roleType,
    @Param("templateType") String templateType,
    @Param("isActive") Boolean isActive,
    @Param("limit") int limit,
    @Param("offset") long offset);

boolean existsByRoleTypeAndIsActive(String roleType, boolean isActive);
Mono<Long> countByRoleType(String roleType);
```

#### 1.3.3 事务边界

R2DBC 事务与 JPA `@Transactional` 行为不同，需注意：

- **R2DBC `@Transactional` 必须在 Service 层显式标注**（`org.springframework.transaction.annotation.Transactional` + `ReactiveTransactionManager` 已由 `R2dbcConfig` 提供）。
- 事务内**禁止**调用 `block()`，否则会触发 Netty EventLoop 死锁。
- 单事务默认最大 30 秒（与现有配置保持一致），超过触发 `R2dbcException`。

**事务边界**：
- `ReactiveAgentPromptTemplateService.activateNewVersion(roleType, newId)` —— 单一事务内先 `deactivateAllByRoleType`，再 `activateById`，保证版本切换原子性。
- `ReactiveAuditLogService.batchRecord(List)` / `logBatch(List)` —— 单事务内批量写入 50 条，失败回滚整批。
- `ReactiveMemoryService.incrementAccess(memoryId)` —— 单条 `incrementAccessCount`，无显式事务（R2DBC 单语句自动提交）。

#### 1.3.4 ID 注入规范

R2DBC 不支持 `@GeneratedValue`，所有 ID 在 Service 层 `save` 之前注入。同时为避免响应式管道污染调用方对象，Service 层在 `Mono.fromCallable` 中先对入参进行防御性克隆，再注入 ID 并调用实体实例方法 `applyAuditTimestamps()`：

```java
// 伪代码示意（以 Memory 为例，其他实体同理）
public Mono<Memory> save(Memory memory) {
    return Mono.fromCallable(() -> prepareForPersist(memory))  // 克隆 + ID 注入
        .map(MemoryEntityR2dbc::fromJpa)
        .doOnNext(MemoryEntityR2dbc::applyAuditTimestamps)    // 实例方法，非静态
        .flatMap(reactiveRepository::save)
        .map(MemoryEntityR2dbc::toJpa);
}

private Memory prepareForPersist(Memory source) {
    Memory copy = cloneMemory(source);  // 深拷贝，避免污染入参
    if (copy.getId() == null || copy.getId().isEmpty()) {
        copy.setId(UUID.randomUUID().toString());
    }
    return copy;
}
```

> 注意：各 R2DBC 实体提供 `applyAuditTimestamps()` **实例方法**（非静态），由 Service 层在 `save/saveAll` 前通过 `doOnNext` 显式调用，以替代 JPA 的 `@PrePersist/@PreUpdate`。

---

### 1.4 Service 层响应式化

#### 1.4.1 通用约定

- **类名**：`Reactive<Name>Service`。
  - 除 `ReactiveAuditLogService` 位于 `com.weiransoft.woagent.business.audit` 包外，其余均位于 `com.weiransoft.woagent.business.service` 包。
- **构造注入**：`public Reactive<Name>Service(Reactive<Name>Repository repo)`，便于 `@ExtendWith(MockitoExtension.class)` 单测。
- **方法返回值**：实体读写返回 `Mono<Entity>`，列表返回 `Flux<Entity>`，批写入返回 `Flux<Entity>`（保存后的实体）。
- **对外 API 形态**：Service 对外暴露 JPA 实体（与现状一致），具体方法签名以本文档 1.4.4 清单为准；业务调用方切换时须核对签名，不可默认与现有 JPA Service 完全同名。
- **内部转换**：每个方法在第一个 `Mono.fromCallable / Mono.just` 中调用 `XxxR2dbc.fromJpa(jpa)`，最后 `map(XxxR2dbc::toJpa)` 转回。
- **不允许 `.block()`**——单测除外（用 `StepVerifier`）。

#### 1.4.2 错误处理

所有 Service 方法遵循以下错误处理模式：

```java
public Mono<ChatMessageEntity> findById(String messageId) {
    return reactiveRepository.findById(messageId)
        .switchIfEmpty(Mono.error(new EntityNotFoundException("ChatMessage not found: " + messageId)))
        .map(ChatMessageEntityR2dbc::toJpa)
        .doOnSuccess(entity -> logger.debug("查询消息 {} 成功: {}", messageId, entity != null))
        .doOnError(error -> logger.error("查询消息 {} 失败: {}", messageId, error.getMessage()));
}
```

**错误处理规则**：

| 异常类型 | 处理策略 |
| :--- | :--- |
| `org.springframework.dao.DataAccessResourceFailureException` | `onErrorResume` 转 `R2dbcConnectionException` 业务异常 |
| `org.springframework.dao.DuplicateKeyException` | 透传，调用方根据 SQL 错误码判断重试 |
| `org.springframework.dao.OptimisticLockingFailureException` | 透传，提示版本冲突 |
| `org.springframework.r2dbc.BadSqlGrammarException` | 透传，标记为可监控告警 |
| 自定义 `EntityNotFoundException` | 业务方 try/catch |
| 其他未知异常 | 透传，触发全局 `ExceptionHandler` |

#### 1.4.3 日志埋点

每个 Service 方法统一埋点：
- 入参：`logger.debug("服务名.方法名 入参: key=value, ...")`（不记录大文本/敏感字段）
- 出参：`logger.debug("服务名.方法名 完成: resultSize={}, latencyMs={}")`
- 异常：`logger.error("服务名.方法名 失败: {}", error.getMessage(), error)`（保留堆栈）

业务关键事件使用 `logger.info`（如审计写入、模板激活、记忆衰减）。

#### 1.4.4 5 个 Service 的方法清单

##### ReactiveMemoryService

| 方法 | 返回 | 说明 |
| :--- | :--- | :--- |
| `save(Memory)` | `Mono<Memory>` | 单条保存（ID、时间戳在 Service 层注入） |
| `createEpisodic(agentId, content, context)` | `Mono<Memory>` | 创建情景记忆并立即入库 |
| `createSemantic(agentId, content, keywords)` | `Mono<Memory>` | 创建语义记忆 |
| `createProcedural(agentId, content, summary)` | `Mono<Memory>` | 创建程序记忆 |
| `findById(id)` | `Mono<Memory>` | 单条查询 |
| `findByAgentId(agentId)` | `Flux<Memory>` | 全量记忆 |
| `findByAgentIdAndType(agentId, type)` | `Flux<Memory>` | 类型过滤 |
| `findByConversationId(conversationId)` | `Flux<Memory>` | 按会话 ID 查询 |
| `findByAgentIdOrderByImportance(agentId)` | `Flux<Memory>` | 重要性降序 |
| `findByAgentIdOrderByAccessCount(agentId)` | `Flux<Memory>` | 热度降序 |
| `incrementAccess(memoryId)` | `Mono<Boolean>` | 增加访问计数，返回是否成功 |
| `applyDecay(memoryId, decayRate)` | `Mono<Boolean>` | 应用衰减因子，返回是否成功 |
| `deleteById(id)` | `Mono<Boolean>` | 删除单条记忆，返回是否删除 |
| `deleteByAgentId(agentId)` | `Mono<Long>` | 删除某 Agent 全部记忆 |
| `saveAll(Iterable<Memory>)` | `Flux<Memory>` | 批量保存，背压敏感 |
| `countByAgentId(agentId)` | `Mono<Long>` | 统计某 Agent 记忆数量 |

##### ReactiveKnowledgeItemService

| 方法 | 返回 | 说明 |
| :--- | :--- | :--- |
| `save(KnowledgeItem)` | `Mono<KnowledgeItem>` | 单条保存（ID、时间戳在 Service 层注入） |
| `create(title, content, type, category)` | `Mono<KnowledgeItem>` | 工厂创建并入库 |
| `findById(id)` | `Mono<KnowledgeItem>` | 单条查询 |
| `findByWorkspaceId(workspaceId)` | `Flux<KnowledgeItem>` | 工作空间隔离查询 |
| `findByWorkspaceIdAndType(workspaceId, type)` | `Flux<KnowledgeItem>` | 工作空间+类型 |
| `findByWorkspaceIdAndCategory(workspaceId, category)` | `Flux<KnowledgeItem>` | 工作空间+分类 |
| `findBySourceId(sourceId)` | `Flux<KnowledgeItem>` | 来源溯源 |
| `findAllByOrderByAccessCount()` | `Flux<KnowledgeItem>` | 按访问次数倒序查询全部 |
| `recordAccess(itemId)` | `Mono<Boolean>` | 访问计数，返回是否成功 |
| `cleanupExpired(cutoffTime)` | `Mono<Long>` | 清理过期项，返回删除数 |
| `deleteById(id)` | `Mono<Boolean>` | 删除单条知识项，返回是否删除 |
| `countByWorkspaceId(workspaceId)` | `Mono<Long>` | 统计工作空间知识项数量 |
| `saveAll(Iterable<KnowledgeItem>)` | `Flux<KnowledgeItem>` | 批量保存 |

##### ReactiveAuditLogService

| 方法 | 返回 | 说明 |
| :--- | :--- | :--- |
| `logAsync(log)` | `Mono<AuditLogEntity>` | 单条异步写入（核心入口） |
| `record(actorId, action, resource, granted)` | `Mono<AuditLogEntity>` | 单条记录 |
| `recordUserOperation(actorId, action, resource, workspaceId)` | `Mono<AuditLogEntity>` | 用户操作 |
| `recordSystemEvent(action, resource, sourceSystem)` | `Mono<AuditLogEntity>` | 系统事件 |
| `recordErrorEvent(actorId, action, resource, errorMsg)` | `Mono<AuditLogEntity>` | 错误事件（高风险） |
| `batchRecord(List<AuditLogEntity>)` | `Flux<AuditLogEntity>` | **关键** 批量缓冲写入，每 50 条一批 |
| `logBatch(List<AuditLogEntity>)` | `Mono<Long>` | 批量写入，返回实际保存条数 |
| `findById(logId)` | `Mono<AuditLogEntity>` | 单条查询 |
| `findByUserId(userId)` | `Flux<AuditLogEntity>` | 按用户查询 |
| `findByUserId(userId, page, size)` | `Flux<AuditLogEntity>` | 分页查询（分页参数走 `LIMIT/OFFSET`） |
| `findByTimeRange(start, end)` | `Flux<AuditLogEntity>` | 时间范围查询 |
| `findByWorkspaceIdAndTimeRange(workspaceId, start, end)` | `Flux<AuditLogEntity>` | 时间范围导出 |
| `findByActionAndTimeRange(action, start, end)` | `Flux<AuditLogEntity>` | 行为时间范围 |
| `findDeniedLogs()` | `Flux<AuditLogEntity>` | 授权失败日志 |
| `findHighRiskLogs()` | `Flux<AuditLogEntity>` | 高风险日志 |
| `findRecentLogs(limit)` | `Flux<AuditLogEntity>` | 最近日志 |
| `searchLogs(userId, action, granted, start, end)` | `Flux<AuditLogEntity>` | 多条件搜索 |
| `markAsRead(logId)` | `Mono<Integer>` | 标记单条已读 |
| `markMultipleAsRead(logIds)` | `Mono<Integer>` | 批量标记已读（自动分批 500） |
| `countHighRiskSince(start)` | `Mono<Long>` | 风险统计 |
| `countDeniedLogs()` | `Mono<Long>` | 授权失败数量 |
| `countByTimeRange(start, end)` | `Mono<Long>` | 时间范围数量 |
| `deleteBefore(before)` | `Mono<Long>` | 按时间删除（别名） |
| `cleanupOlderThan(cutoffTime)` | `Mono<Long>` | 保留期清理 |

##### ReactiveExperienceService

| 方法 | 返回 | 说明 |
| :--- | :--- | :--- |
| `save(Experience)` | `Mono<Experience>` | 单条保存（ID、时间戳在 Service 层注入） |
| `createSuccess(agentId, title, desc, solution)` | `Mono<Experience>` | 工厂创建 |
| `createFailure(agentId, title, desc, context)` | `Mono<Experience>` | 工厂创建 |
| `findById(id)` | `Mono<Experience>` | 单条查询 |
| `findByAgentId(agentId)` | `Flux<Experience>` | Agent 维度 |
| `findByAgentIdAndType(agentId, type)` | `Flux<Experience>` | Agent + 类型 |
| `findByAgentIdAndCategory(agentId, category)` | `Flux<Experience>` | Agent + 分类 |
| `findAllByOrderByImportance()` | `Flux<Experience>` | 全局重要性倒序 |
| `findAllByOrderByUsageCount()` | `Flux<Experience>` | 全局热度倒序 |
| `recordUsage(expId)` | `Mono<Boolean>` | 增加使用计数，返回是否成功 |
| `deleteById(id)` | `Mono<Boolean>` | 删除单条经验，返回是否删除 |
| `countByAgentId(agentId)` | `Mono<Long>` | 统计某 Agent 经验数量 |
| `saveAll(Iterable<Experience>)` | `Flux<Experience>` | 批量保存 |

##### ReactiveAgentPromptTemplateService

| 方法 | 返回 | 说明 |
| :--- | :--- | :--- |
| `save(template)` | `Mono<AgentPromptTemplateEntity>` | 保存模板 |
| `create(roleType, roleGoal, content, version, type)` | `Mono<AgentPromptTemplateEntity>` | 工厂创建 |
| `findById(id)` | `Mono<AgentPromptTemplateEntity>` | 单条查询 |
| `findActiveByRoleType(roleType)` | `Mono<AgentPromptTemplateEntity>` | 当前激活模板 |
| `findByRoleTypeOrderByVersionDesc(roleType)` | `Flux<AgentPromptTemplateEntity>` | 历史版本 |
| `findByRoleTypeAndVersion(roleType, version)` | `Mono<AgentPromptTemplateEntity>` | 指定版本 |
| `searchTemplates(roleType, type, isActive, page, size)` | `Flux<AgentPromptTemplateEntity>` | 多条件搜索 |
| `activateById(newId)` | `Mono<Boolean>` | 激活指定版本 |
| `activateNewVersion(roleType, newId)` | `Mono<Boolean>` | **事务方法** 版本切换 |
| `deactivateAllByRoleType(roleType)` | `Mono<Long>` | 停用某角色全部模板 |
| `existsByRoleTypeAndActive(roleType, isActive)` | `Mono<Boolean>` | 判断是否存在指定状态模板 |
| `countByRoleType(roleType)` | `Mono<Long>` | 统计某角色模板数量 |

#### 1.4.5 与 JPA Service 协作

迁移期内，业务调用方可以**同时**调用 JPA Service 与 R2DBC Service。本次迁移**不主动删除** JPA Service，但建议在 Controller 侧将高频路径切换到 R2DBC Service。切换策略见 1.6。

---

### 1.5 背压与连接池

#### 1.5.1 R2DBC 连接池配置

> **当前状态**：`application.yml` 默认排除了 `R2dbcAutoConfiguration`，且仓库中尚未提供 `ConnectionFactory` Bean，因此 R2DBC 路径默认不启用。`R2dbcConfig` 通过 `@ConditionalOnSingleCandidate(ConnectionFactory.class)` 在无 `ConnectionFactory` 时保持静默，不影响 JPA 路径启动。
>
> 如需启用 R2DBC，必须：
> 1. 移除 `spring.autoconfigure.exclude` 中的 `org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration`，或显式提供 `ConnectionFactory` Bean；
> 2. 新增 `application-r2dbc.yml`（生产环境）或主 `application.yml` 的 `spring.r2dbc.*` 配置。

生产环境推荐配置（`application-r2dbc.yml`）：

```yaml
spring:
  r2dbc:
    url: r2dbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:woagent}
    username: ${DB_USER:woagent}
    password: ${DB_PASSWORD}
    pool:
      enabled: true
      initial-size: 8
      max-size: 64                # 峰值并发 64 个连接
      max-idle-time: 30s
      max-acquire-time: 5s
      validation-query: SELECT 1
      validation-depth: LOCAL
```

**生产配置**：
- `max-size: 64`：与 PostgreSQL `max_connections=200`、MySQL `max_connections=300` 预留 30% 余量。
- `max-acquire-time: 5s`：超时立即失败，触发熔断。
- `initial-size: 8`：避免冷启动连接风暴。

#### 1.5.2 批量插入策略

针对 AuditLogEntity 等高频写入场景，引入 `Flux.buffer()` + R2DBC 批量：

```java
public Flux<AuditLogEntity> batchRecord(List<AuditLogEntity> events) {
    return Flux.fromIterable(events)
        .map(this::prepareForPersist)
        .map(AuditLogEntityR2dbc::fromJpa)
        .doOnNext(AuditLogEntityR2dbc::applyAuditTimestamps)
        .buffer(50)                              // 每 50 条一批
        .flatMap(batch -> reactiveRepository.batchInsert(batch)
                                          .collectList())
        .flatMapIterable(list -> list)
        .map(AuditLogEntityR2dbc::toJpa)
        .doOnComplete(() -> logger.info("批量写入审计日志完成: {}条", events.size()))
        .doOnError(error -> logger.error("批量写入审计日志失败: {}", error.getMessage()));
}
```

**批量策略**：
- `Flux.buffer(50)`：每 50 条一批调用 `ReactiveAuditLogRepository.batchInsert(batch)`。
- `batchInsert` 当前默认实现复用 `R2dbcRepository.saveAll()`；后续可替换为 `DatabaseClient.execute().sql("INSERT ... VALUES ($1, $2, ...)").bind(...)` 自定义多值 INSERT，参数化绑定防止 SQL 注入。
- 单批次失败不影响其他批次（`flatMap` 默认串行，但 R2DBC 事务隔离保证批次内原子性）。
- 默认批次大小 50 由 `ReactiveAuditLogService.BATCH_SIZE` 常量定义，后续可通过配置 `woagent.r2dbc.audit.batch-size` 外部化。

#### 1.5.3 RateLimiter 限流（阶段二 / 预留）

> **当前状态**：以下配置为阶段二（R2DBC 主导期）预留设计，当前代码中尚未实现 R2DBC 专属 `RateLimiter` 实例与对应 YAML。

针对外部 HTTP 入口（Controller 侧）使用 Resilience4j `RateLimiter` 限制下游 R2DBC 调用：

```yaml
resilience4j.ratelimiter:
  instances:
    memoryWrite:
      limit-refresh-period: 1s
      limit-for-period: 500             # 每秒 500 次记忆写入
      timeout-duration: 100ms
    auditWrite:
      limit-refresh-period: 1s
      limit-for-period: 5000            # 审计写入
      timeout-duration: 200ms
    promptRead:
      limit-refresh-period: 1s
      limit-for-period: 2000            # Prompt 模板读取
      timeout-duration: 50ms
```

Service 层使用 `@RateLimiter(name = "memoryWrite")` 注解保护入口。

#### 1.5.4 背压传播

- 入口 `WebFlux` 已经使用 `application/x-nstream` 等背压友好编码。
- Service 层不使用 `subscribeOn(parallel())`，统一在 Netty EventLoop 线程执行。
- 大结果集查询（`findByWorkspaceIdAndTimestampBetween`）使用 `Flux.limitRate(64)` 显式分块消费，避免下游背压失效。

#### 1.5.5 熔断与降级（阶段二 / 预留）

> **当前状态**：以下配置为阶段二（R2DBC 主导期）预留设计，当前代码中尚未实现 R2DBC 专属 `CircuitBreaker` 实例、YAML 与 Service 层降级逻辑。

针对 R2DBC 调用失败，引入 Resilience4j `CircuitBreaker`：

```yaml
resilience4j.circuitbreaker:
  instances:
    r2dbc:
      sliding-window-size: 20
      failure-rate-threshold: 50
      wait-duration-in-open-state: 10s
      permitted-number-of-calls-in-half-open-state: 5
      slow-call-duration-threshold: 1s
```

熔断打开后，Service 层降级策略：
- 审计写入：丢弃非关键事件（`recordErrorEvent` 仍需保证）。
- 记忆写入：写入本地 Caffeine 缓存（10 秒 TTL），恢复后批量回放。
- 模板读取：返回进程内缓存（`PromptTemplateCache`）的最后已知值。

---

### 1.6 兼容性策略

#### 1.6.1 双写期（Dual Write）

> **当前状态**：本节为阶段一（双写期）设计目标。当前 PR 已完成 5 实体的 R2DBC 单路径骨架（Repository + Service），但尚未实现 `woagent.r2dbc.migration.*` 配置开关、双写 Service、JPA fallback 与 `dual_write_failure` 监控指标。后续 PR 按本节设计补齐。

**目标**：5 实体全部新增 R2DBC 路径，JPA 路径保留。Service 层通过配置开关选择单一路径或双写。

**实现**：

1. **配置开关**（`application.yml`）：
   ```yaml
   woagent:
     r2dbc:
       migration:
         memory: dual              # off | dual | r2dbc-only
         knowledge: dual
         audit: r2dbc-only         # 审计推荐直接切换
         experience: dual
         prompt: r2dbc-only        # 模板读取推荐直接切换
   ```

2. **Service 入口**：
   - `off`：`@Service` 仅注入 JPA `Repository`，R2DBC `Service` 不创建 Bean。
   - `dual`：同时注入 JPA `Repository` 与 R2DBC `Repository`；写入时先 R2DBC 再 JPA；读取优先 R2DBC。
   - `r2dbc-only`：仅注入 R2DBC `Repository`；JPA `Repository` 不创建 Bean。

3. **双写顺序**：
   - 写入顺序：先 R2DBC，R2DBC 成功后再 JPA。
   - R2DBC 失败 → 立即返回错误，不写 JPA。
   - R2DBC 成功、JPA 失败 → 记录 `dual_write_failure` 监控指标，触发告警；不阻断业务。
   - 事务一致性：R2DBC 与 JPA 分属不同事务管理器，无法保证严格一致；接受最终一致。

4. **数据校验**：
   - 后台 Job 每小时对比 R2DBC 与 JPA 行数（按主键集合）差异。
   - 差异率 < 0.01% 视为通过；否则告警。

#### 1.6.2 灰度切换

**按业务域切换**：
1. 第 1 周：仅内部测试环境 `r2dbc-only` 切换 `AuditLogEntity` 与 `AgentPromptTemplateEntity`（写入/读取最简单）。
2. 第 2 周：测试环境 `r2dbc-only` 切换 `Memory` 与 `Experience`。
3. 第 3 周：预发布环境 5 实体全 `dual`，监控错误率。
4. 第 4 周：预发布环境 5 实体全 `r2dbc-only`，观察 7 天。
5. 第 5 周：生产环境 5 实体全 `r2dbc-only`。

**按租户灰度**（可选）：
- 租户级开关 `woagent.r2dbc.tenant.<tenantId>.enabled: true`。
- 灰度发布平台控制租户流量。

#### 1.6.3 回滚方案

1. **配置回滚**：将 `woagent.r2dbc.migration.*` 改回 `off`，下次重启生效（Spring `@ConfigurationProperties` 动态刷新）。
2. **代码回滚**：保留 JPA 实体与仓库，删除 R2DBC 路径不影响编译。
3. **数据回滚**：
   - 阶段二/三期间：R2DBC 与 JPA 共存，回滚时 R2DBC 数据由后台 Job 增量同步到 JPA。
   - 阶段四（JPA 下线后）：回滚窗口期 30 天保留 R2DBC 表 + JPA 视图（`CREATE VIEW ... AS SELECT ... FROM memories`），可快速切换。
4. **熔断自动回滚**：Resilience4j `CircuitBreaker` 打开后，Service 自动降级到 JPA 路径（如果 `migration.dual=true`）。

#### 1.6.4 监控指标（阶段二 / 预留）

> **当前状态**：以下 Micrometer 指标为阶段二（R2DBC 主导期）预留设计，当前代码中尚未实现；在 R2DBC 路径正式启用后补齐。

计划通过 Micrometer 暴露以下指标：

| 指标名 | 类型 | 标签 | 说明 |
| :--- | :--- | :--- | :--- |
| `woagent.r2dbc.save.count` | Counter | `entity=memory\|...`, `result=success\|failure` | R2DBC 写入次数 |
| `woagent.r2dbc.save.latency` | Timer | `entity` | 写入耗时分布 |
| `woagent.r2dbc.query.latency` | Timer | `entity`, `method` | 查询耗时分布 |
| `woagent.r2dbc.dual.write.failure` | Counter | `entity` | 双写期 JPA 失败次数 |
| `woagent.r2dbc.circuitbreaker.state` | Gauge | `entity` | 熔断器状态（0/1/2） |
| `woagent.r2dbc.batch.size` | DistributionSummary | `entity` | 批写入分布 |
| `woagent.r2dbc.pool.acquired` | Gauge | `entity` | 当前连接池占用 |
| `woagent.r2dbc.pool.pending` | Gauge | `entity` | 等待获取连接的线程数 |

---

## 2. 5 个实体的字段映射表

### 2.1 Memory

| JPA 字段 | JPA 类型 | JPA 注解 | R2DBC 字段 | R2DBC 类型 | R2DBC 注解 | 差异 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| id | String | @Id @GeneratedValue(UUID) @Column(name="id", length=36) | id | String | @Id @Column("id") | 删除 @GeneratedValue，Service 层 UUID |
| agentId | String | @Column(name="agent_id", length=36) | agentId | String | @Column("agent_id") | 一致 |
| workspaceId | String | @Column(name="workspace_id", length=36) | workspaceId | String | @Column("workspace_id") | 一致 |
| conversationId | String | @Column(name="conversation_id", length=36) | conversationId | String | @Column("conversation_id") | 一致 |
| memoryType | String | @Column(name="memory_type", length=20, nullable=false) | memoryType | String | @Column("memory_type") | 一致 |
| content | String | @Column(name="content", columnDefinition="TEXT") | content | String | @Column("content") | 一致 |
| summary | String | @Column(name="summary", length=1000) | summary | String | @Column("summary") | 一致 |
| context | String | @Column(name="context", columnDefinition="TEXT") | context | String | @Column("context") | 一致 |
| keywords | String | @Column(name="keywords", columnDefinition="TEXT") | keywords | String | @Column("keywords") | 一致 |
| emotion | String | @Column(name="emotion", length=50) | emotion | String | @Column("emotion") | 一致 |
| importance | Integer | @Column(name="importance") | importance | Integer | @Column("importance") | 一致 |
| accessCount | Integer | @Column(name="access_count") | accessCount | Integer | @Column("access_count") | 一致 |
| lastAccessedAt | Instant | @Column(name="last_accessed_at") | lastAccessedAt | Instant | @Column("last_accessed_at") | 一致 |
| decayFactor | Double | @Column(name="decay_factor") | decayFactor | Double | @Column("decay_factor") | 一致 |
| embedding | byte[] | @Column(name="embedding", columnDefinition="BLOB") | embedding | byte[] | @Column("embedding") | 统一使用 R2dbcRepository.save() 标准写入，驱动层处理字节流 |
| source | String | @Column(name="source", length=20) | source | String | @Column("source") | 一致 |
| sourceId | String | @Column(name="source_id", length=36) | sourceId | String | @Column("source_id") | 一致 |
| relatedMemories | String | @Column(name="related_memories", columnDefinition="TEXT") | relatedMemories | String | @Column("related_memories") | 一致 |
| metadata | String | @Column(name="metadata", columnDefinition="TEXT") | metadata | String | @Column("metadata") | 一致 |
| classification | String | @Column(name="classification", length=50) | classification | String | @Column("classification") | 一致 |
| createdAt | Instant | @Column(name="created_at", nullable=false, updatable=false) | createdAt | Instant | @Column("created_at") | 删除 updatable=false，Service 层 set |
| updatedAt | Instant | @Column(name="updated_at") | updatedAt | Instant | @Column("updated_at") | Service 层 set |
| onPersist() | Method | @PrePersist | applyAuditTimestamps() | Instance Method | — | 钩子改为显式实例方法 |
| onUpdate() | Method | @PreUpdate | applyAuditTimestamps() | Instance Method | — | 同上 |
| incrementAccess() | Method | — | incrementAccessCount(id) | Repository Method | @Query UPDATE | 删除，改为 repo.incrementAccessCount |
| applyDecay(rate) | Method | — | applyDecay(id, rate) | Repository Method | @Query UPDATE | 保留为 Repository 自定义更新，Service 返回 Mono<Boolean> |
| calculateStrength() | Method | — | calculateStrength() | Instance Method | — | 一致 |

### 2.2 KnowledgeItem

| JPA 字段 | JPA 类型 | JPA 注解 | R2DBC 字段 | R2DBC 类型 | R2DBC 注解 | 差异 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| id | String | @Id @GeneratedValue(UUID) | id | String | @Id @Column("id") | Service 层 UUID |
| workspaceId | String | @Column(name="workspace_id", length=36) | workspaceId | String | @Column("workspace_id") | 一致 |
| title | String | @Column(name="title", length=500, nullable=false) | title | String | @Column("title") | 一致 |
| content | String | @Column(name="content", columnDefinition="TEXT") | content | String | @Column("content") | 一致 |
| setDescription | Method | 别名写入 content | — | — | — | 删除别名方法 |
| knowledgeType | String | @Column(name="knowledge_type", length=20, nullable=false) | knowledgeType | String | @Column("knowledge_type") | 一致 |
| category | String | @Column(name="category", length=100) | category | String | @Column("category") | 一致 |
| tags | String | @Column(name="tags", columnDefinition="TEXT") | tags | String | @Column("tags") | 一致 |
| source | String | @Column(name="source", length=20) | source | String | @Column("source") | 一致 |
| sourceUrl | String | @Column(name="source_url", length=512) | sourceUrl | String | @Column("source_url") | 一致 |
| sourceId | String | @Column(name="source_id", length=36) | sourceId | String | @Column("source_id") | 一致 |
| purpose | String | @Column(name="purpose", length=50) | purpose | String | @Column("purpose") | 一致 |
| embedding | byte[] | @Column(name="embedding", columnDefinition="BLOB") | embedding | byte[] | @Column("embedding") | 统一使用 R2dbcRepository.save() 标准写入，驱动层处理字节流 |
| accessCount | Integer | @Column(name="access_count") | accessCount | Integer | @Column("access_count") | 一致 |
| lastAccessedAt | Instant | @Column(name="last_accessed_at") | lastAccessedAt | Instant | @Column("last_accessed_at") | 一致 |
| expiresAt | Instant | @Column(name="expires_at") | expiresAt | Instant | @Column("expires_at") | 一致 |
| metadata | String | @Column(name="metadata", columnDefinition="TEXT") | metadata | String | @Column("metadata") | 一致 |
| createdBy | String | @Column(name="created_by", length=36) | createdBy | String | @Column("created_by") | 一致 |
| createdAt | Instant | @Column(name="created_at", nullable=false, updatable=false) | createdAt | Instant | @Column("created_at") | Service 层 set |
| updatedAt | Instant | @Column(name="updated_at") | updatedAt | Instant | @Column("updated_at") | Service 层 set |
| onPersist() / onUpdate() | Method | @PrePersist / @PreUpdate | applyAuditTimestamps() | Instance Method | — | 改为显式实例方法 |
| incrementAccess() | Method | — | incrementAccessById(id, now) | Repository Method | @Query UPDATE | 删除，改为 repo.incrementAccessById |

### 2.3 AuditLogEntity

| JPA 字段 | JPA 类型 | JPA 注解 | R2DBC 字段 | R2DBC 类型 | R2DBC 注解 | 差异 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| logId | String | @Id @GeneratedValue(UUID) @Column(name="log_id", length=36) | logId | String | @Id @Column("log_id") | Service 层 UUID |
| userId | String | @Column(name="user_id", length=36) | userId | String | @Column("user_id") | 一致 |
| action | String | @Column(name="action", length=100, nullable=false) | action | String | @Column("action") | 一致 |
| resource | String | @Column(name="resource", length=500) | resource | String | @Column("resource") | 一致 |
| granted | boolean | @Column(name="granted", nullable=false) | granted | boolean | @Column("granted") | 一致 |
| reason | String | @Column(name="reason", length=1000) | reason | String | @Column("reason") | 一致 |
| timestamp | Instant | @Column(name="timestamp", nullable=false) | timestamp | Instant | @Column("timestamp") | Service 层 set |
| ipAddress | String | @Column(name="ip_address", length=45) | ipAddress | String | @Column("ip_address") | 一致 |
| userAgent | String | @Column(name="user_agent", length=500) | userAgent | String | @Column("user_agent") | 一致 |
| workspaceId | String | @Column(name="workspace_id", length=36) | workspaceId | String | @Column("workspace_id") | 一致 |
| sessionId | String | @Column(name="session_id", length=36) | sessionId | String | @Column("session_id") | 一致 |
| requestId | String | @Column(name="request_id", length=36) | requestId | String | @Column("request_id") | 一致 |
| details | String | @Column(name="details", columnDefinition="TEXT") | details | String | @Column("details") | 一致 |
| riskLevel | String | @Column(name="risk_level", length=20) | riskLevel | String | @Column("risk_level") | 一致 |
| sourceSystem | String | @Column(name="source_system", length=100) | sourceSystem | String | @Column("source_system") | 一致 |
| eventType | String | @Column(name="event_type", length=50) | eventType | String | @Column("event_type") | 一致 |
| objectType | String | @Column(name="object_type", length=50) | objectType | String | @Column("object_type") | 一致 |
| objectId | String | @Column(name="object_id", length=36) | objectId | String | @Column("object_id") | 一致 |
| beforeData | String | @Column(name="before_data", columnDefinition="TEXT") | beforeData | String | @Column("before_data") | 一致 |
| afterData | String | @Column(name="after_data", columnDefinition="TEXT") | afterData | String | @Column("after_data") | 一致 |
| durationMs | Long | @Column(name="duration_ms") | durationMs | Long | @Column("duration_ms") | 一致 |
| statusCode | String | @Column(name="status_code", length=20) | statusCode | String | @Column("status_code") | 一致 |
| errorMessage | String | @Column(name="error_message", columnDefinition="TEXT") | errorMessage | String | @Column("error_message") | 一致 |
| clientInfo | String | @Column(name="client_info", columnDefinition="TEXT") | clientInfo | String | @Column("client_info") | 一致 |
| location | String | @Column(name="location", length=200) | location | String | @Column("location") | 一致 |
| deviceFingerprint | String | @Column(name="device_fingerprint", length=100) | deviceFingerprint | String | @Column("device_fingerprint") | 一致 |
| isRead | Boolean | @Column(name="is_read") | isRead | Boolean | @Column("is_read") | 保留 Boolean 包装类型，默认 false，数据库 NOT NULL DEFAULT false |
| tags | String | @Column(name="tags", length=500) | tags | String | @Column("tags") | 一致 |
| extraData | String | @Column(name="extra_data", columnDefinition="TEXT") | extraData | String | @Column("extra_data") | 一致 |
| onPersist() | Method | @PrePersist | applyAuditTimestamps() | Instance Method | — | 改为显式实例方法 |
| addTag(tag) | Method | — | — | — | — | 删除，Service 层 appendTag |
| setHighRisk/setCriticalRisk/markAsRead | Method | — | — | — | — | 保留为业务方法 |

### 2.4 Experience

| JPA 字段 | JPA 类型 | JPA 注解 | R2DBC 字段 | R2DBC 类型 | R2DBC 注解 | 差异 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| id | String | @Id @GeneratedValue(UUID) | id | String | @Id @Column("id") | Service 层 UUID |
| agentId | String | @Column(name="agent_id", length=36) | agentId | String | @Column("agent_id") | 一致 |
| workspaceId | String | @Column(name="workspace_id", length=36) | workspaceId | String | @Column("workspace_id") | 一致 |
| experienceType | String | @Column(name="experience_type", length=20, nullable=false) | experienceType | String | @Column("experience_type") | 一致 |
| category | String | @Column(name="category", length=100) | category | String | @Column("category") | 一致 |
| title | String | @Column(name="title", length=500) | title | String | @Column("title") | 一致 |
| description | String | @Column(name="description", columnDefinition="TEXT") | description | String | @Column("description") | 一致 |
| content | String | @Column(name="content", columnDefinition="TEXT") | content | String | @Column("content") | 一致 |
| context | String | @Column(name="context", columnDefinition="TEXT") | context | String | @Column("context") | 一致 |
| solution | String | @Column(name="solution", columnDefinition="TEXT") | solution | String | @Column("solution") | 一致 |
| tags | String | @Column(name="tags", columnDefinition="TEXT") | tags | String | @Column("tags") | 一致 |
| importance | Integer | @Column(name="importance") | importance | Integer | @Column("importance") | 一致 |
| usageCount | Integer | @Column(name="usage_count") | usageCount | Integer | @Column("usage_count") | 一致 |
| lastUsedAt | Instant | @Column(name="last_used_at") | lastUsedAt | Instant | @Column("last_used_at") | 一致 |
| embedding | byte[] | @Column(name="embedding", columnDefinition="BLOB") | embedding | byte[] | @Column("embedding") | 统一使用 R2dbcRepository.save() 标准写入，驱动层处理字节流 |
| source | String | @Column(name="source", length=20) | source | String | @Column("source") | 一致 |
| sourceId | String | @Column(name="source_id", length=36) | sourceId | String | @Column("source_id") | 一致 |
| createdAt | Instant | @Column(name="created_at", nullable=false, updatable=false) | createdAt | Instant | @Column("created_at") | Service 层 set |
| updatedAt | Instant | @Column(name="updated_at") | updatedAt | Instant | @Column("updated_at") | Service 层 set |
| onPersist() / onUpdate() | Method | @PrePersist / @PreUpdate | applyAuditTimestamps() | Instance Method | — | 改为显式实例方法 |
| incrementUsage() | Method | — | incrementUsageById(id, now) | Repository Method | @Query UPDATE | 删除，改为 repo.incrementUsageById |

### 2.5 AgentPromptTemplateEntity

| JPA 字段 | JPA 类型 | JPA 注解 | R2DBC 字段 | R2DBC 类型 | R2DBC 注解 | 差异 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| id | String | @Id @GeneratedValue(UUID) | id | String | @Id @Column("id") | Service 层 UUID |
| roleType | String | @Column(name="role_type", length=100, nullable=false) | roleType | String | @Column("role_type") | 一致 |
| roleGoal | String | @Column(name="role_goal", length=2000, nullable=false) | roleGoal | String | @Column("role_goal") | 一致 |
| templateContent | String | @Column(name="template_content", length=10000, nullable=false) | templateContent | String | @Column("template_content") | 一致 |
| version | String | @Column(name="version", length=20, nullable=false) | version | String | @Column("version") | 一致 |
| isActive | boolean | @Column(name="is_active", nullable=false) | isActive | boolean | @Column("is_active") | 一致 |
| templateType | TemplateType (Enum) | @Column(name="template_type", length=20, nullable=false) @Enumerated(EnumType.STRING) | templateType | String | @Column("template_type") | Enum → String，自定义转换 |
| taskRequirement | String | @Column(name="task_requirement", length=2000) | taskRequirement | String | @Column("task_requirement") | 一致 |
| capabilities | String | @Column(name="capabilities", length=4000) | capabilities | String | @Column("capabilities") | 一致 |
| examples | String | @Column(name="examples", length=8000) | examples | String | @Column("examples") | 一致 |
| constraints | String | @Column(name="constraints", length=4000) | constraints | String | @Column("constraints") | 一致 |
| outputFormat | String | @Column(name="output_format", length=2000) | outputFormat | String | @Column("output_format") | 一致 |
| createdBy | String | @Column(name="created_by", length=36) | createdBy | String | @Column("created_by") | 一致 |
| updatedBy | String | @Column(name="updated_by", length=36) | updatedBy | String | @Column("updated_by") | 一致 |
| createdAt | Instant | @Column(name="created_at", nullable=false) | createdAt | Instant | @Column("created_at") | Service 层 set |
| updatedAt | Instant | @Column(name="updated_at", nullable=false) | updatedAt | Instant | @Column("updated_at") | Service 层 set |
| remark | String | @Column(name="remark", length=1000) | remark | String | @Column("remark") | 一致 |
| TemplateType (Enum) | Inner Enum | — | — | — | — | 保留为业务枚举，实体 fromJpa/toJpa 中手工转换 |
| onCreate() / onUpdate() | Method | @PrePersist / @PreUpdate | applyAuditTimestamps() | Instance Method | — | 改为显式实例方法 |

---

## 3. 验收标准

### 3.1 单元测试覆盖率

- 5 个 R2DBC 实体 + 5 个 Reactive Repository + 5 个 Reactive Service，共 15 个新增类，**单测覆盖率 > 80%**。
- 覆盖率统计使用 `jacoco-maven-plugin`，`mvn verify` 后报告位于 `target/site/jacoco/index.html`。
- 覆盖率门禁：行覆盖率 ≥ 80%、分支覆盖率 ≥ 75%（CI 阶段由 `jacoco:check` 强制）。

### 3.2 集成测试（5 场景）

测试位于 `woagent-core/src/test/java/com/weiransoft/woagent/core/integration/r2dbc/` 与 `woagent-business/src/test/java/com/weiransoft/woagent/business/integration/r2dbc/`。

| 场景 | 测试类 | 验证点 |
| :--- | :--- | :--- |
| 1. CRUD 端到端 | `MemoryEntityR2dbcCrudIT`、`KnowledgeItemR2dbcCrudIT`、`ExperienceR2dbcCrudIT`、`AuditLogR2dbcCrudIT`、`PromptTemplateR2dbcCrudIT` | 单条插入、查询、更新、删除各 1 次，验证 SQL 实际生效 |
| 2. 分页查询 | `PromptTemplatePaginationIT` | `searchTemplates` 分页 1000 条模板，验证 `limit/offset` 准确 |
| 3. 事务边界 | `PromptTemplateActivationIT` | `activateNewVersion` 并发执行 10 次，验证只有 1 条 `is_active=true` |
| 4. 背压传播 | `AuditLogBackpressureIT` | 1000 条 `Flux` 推送 `buffer(50)`，验证 `pending` 计数器与并发连接数受控 |
| 5. 故障恢复 | `R2dbcCircuitBreakerIT` | 注入 R2DBC 连接故障，验证熔断器打开 → 降级 → 半开 → 恢复 |

集成测试使用 `@SpringBootTest` + Testcontainers 启动 PostgreSQL/MySQL 真实数据库，CI 环境跳过（仅本地与预发执行）。

### 3.3 编译通过

- `mvn clean compile -DskipTests` 通过。
- 编译告警（`mvn compile -Xlint:all`）零错误、零警告。
- Checkstyle / SpotBugs（如果已配置）零违规。

### 3.4 性能基准

在预发布环境（4C8G 容器，PostgreSQL 14）执行 JMH 基准测试 `R2dbcVsJpaBenchmark`：

| 场景 | 100 并发 | R2DBC 吞吐量 | JPA 吞吐量 | R2DBC 优势 |
| :--- | :--- | :--- | :--- | :--- |
| 记忆写入（单条） | 100 | 待测试 | 待测试 | ≥ 30% |
| 记忆查询（按 agentId） | 100 | 待测试 | 待测试 | ≥ 20% |
| 审计写入（单条） | 100 | 待测试 | 待测试 | ≥ 50% |
| 审计批量写入（50 条/批） | 100 | 待测试 | 待测试 | ≥ 100% |
| 模板读取（按 roleType） | 100 | 待测试 | 待测试 | ≥ 20% |
| 模板搜索（多条件分页） | 100 | 待测试 | 待测试 | ≥ 20% |

**P99 延迟**：
- R2DBC 写入 P99 ≤ 30 ms。
- R2DBC 读取 P99 ≤ 50 ms（单条）、P99 ≤ 200 ms（千条结果集）。
- 批量写入（50 条）P99 ≤ 150 ms。

**资源占用**：
- 峰值线程数 R2DBC ≤ 32（Netty EventLoop + 业务），JPA 现状 200+。
- 数据库连接数峰值 ≤ 64（连接池上限）。

### 3.5 回归测试

- 现有 `MemoryRepositoryTest`、`ReactiveChatMessageServiceTest` 等单测**全部通过**。
- 现有业务调用方代码（Controller / Agent Runtime / Job）**零修改**。
- 兼容性测试 `DualWriteCompatIT`：双写期 24 小时运行，业务侧调用结果与 R2DBC 单写一致。

### 3.6 文档交付

- 本文档（`r2dbc_high_freq_entities_migration.md`）作为架构基线。
- 后续 PR 必须引用本文档对应章节，无章节引用不允许合入。
- 操作 Runbook（部署、回滚、监控告警）单独维护在 `docs/internal/operations/r2dbc_runbook.md`（如需）。

---

## 4. 风险清单与缓解

| 风险 | 等级 | 缓解措施 |
| :--- | :--- | :--- |
| R2DBC 驱动与 Hibernate 共享数据库连接池，导致连接泄漏 | 中 | R2DBC 与 JPA 使用独立连接池；监控 `pending` 指标 |
| `byte[] embedding` 在 PostgreSQL `bytea` 与 MySQL `BLOB` 表现不一致 | 中 | 统一通过 `R2dbcRepository.save()` 标准写入，由驱动层处理字节流映射；如后续出现跨库差异，再抽象 `EmbeddingCodec` |
| `Enum` 字段缺少 JPA 默认 `@Enumerated(EnumType.STRING)` 等价机制 | 低 | `AgentPromptTemplateEntity.TemplateType` 在 R2DBC 端以 `String` 存储，由实体 `fromJpa/toJpa` 手工 `Enum.name()/valueOf()` 转换，不依赖全局 `CustomConversions` |
| 双写期事务不一致 | 中 | 接受最终一致；后台 Job 比对；监控 `dual.write.failure` 指标 |
| `Flux` 链路上意外 `block()` 触发 Netty 死锁 | 高 | 静态扫描（`SpotBugs` 自定义规则禁止 `.block()`）；Code Review 强约束 |
| 灰度切换租户不均 | 低 | 灰度发布平台强制按租户均匀切流 |
| 性能基准不达预期 | 中 | 提供 JPA fallback 路径；按实体独立灰度 |
| 审计日志保留 90 天清理窗口数据量过大 | 低 | 分区表（PostgreSQL `pg_partman`、MySQL `PARTITION BY RANGE`）在后续迭代处理 |

---

## 5. 实施路线图

| 周次 | 任务 | 验收 |
| :--- | :--- | :--- |
| W1 | 5 个 R2DBC 实体 + 5 个仓库 + 5 个 Service 骨架 | 编译通过；Service 单测覆盖率 > 80% |
| W2 | 集成测试（Testcontainers PostgreSQL） | 5 场景集成测试通过 |
| W3 | 性能基准（JMH + Grafana） | 100 并发压测报告，R2DBC 优势符合预期 |
| W4 | 内部测试环境双写 + 灰度配置 | 24 小时双写对比报告 |
| W5 | 预发布环境 `r2dbc-only` 切换 | 预发 5 实体 7 天零故障 |
| W6 | 生产环境 `r2dbc-only` 切换 + 监控告警上线 | 生产 30 天零故障 |
| W7+ | 评估 JPA 路径下线 | 待 W6 复盘 |

---

## 6. 参考资料

- 已迁移基线：[ChatMessageEntityR2dbc.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/entity/r2dbc/ChatMessageEntityR2dbc.java)
- 已迁移基线：[ReactiveChatMessageRepository.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/repository/r2dbc/ReactiveChatMessageRepository.java)
- 已迁移基线：[ReactiveChatMessageService.java](file:///Users/wangwei/claw/WoAgent/woagent-business/src/main/java/com/weiransoft/woagent/business/service/ReactiveChatMessageService.java)
- 已迁移基线：[ReactiveChatMessageServiceTest.java](file:///Users/wangwei/claw/WoAgent/woagent-business/src/test/java/com/weiransoft/woagent/business/service/ReactiveChatMessageServiceTest.java)
- 配置：[R2dbcConfig.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/config/R2dbcConfig.java)
- BOM：[woagent-bom/pom.xml](file:///Users/wangwei/claw/WoAgent/woagent-bom/pom.xml)（R2DBC 依赖 179-205 行）
- JPA 实体：
  - [Memory.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/entity/Memory.java)
  - [KnowledgeItem.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/entity/KnowledgeItem.java)
  - [AuditLogEntity.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/entity/AuditLogEntity.java)
  - [Experience.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/entity/Experience.java)
  - [AgentPromptTemplateEntity.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/entity/AgentPromptTemplateEntity.java)
- JPA 仓库：
  - [MemoryRepository.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/repository/MemoryRepository.java)
  - [KnowledgeItemRepository.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/repository/KnowledgeItemRepository.java)
  - [ExperienceRepository.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/repository/ExperienceRepository.java)
  - [AgentPromptTemplateRepository.java](file:///Users/wangwei/claw/WoAgent/woagent-core/src/main/java/com/weiransoft/woagent/core/repository/AgentPromptTemplateRepository.java)

---

> **本文档定稿后，将作为 W1-W6 所有 PR 评审的基线。任何对 5 实体 R2DBC 化方案的偏离，必须先更新本文档并通过架构师评审。**
