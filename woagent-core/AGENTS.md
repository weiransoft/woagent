# woagent-core

> 2026-06-26 | 510 files | 126105 lines
> langs: xml, markdown, json, java, c
> frameworks: Beans, Stereotype, Context, Boot, Jdbc, Publisher, Data, Woagent, Scheduler, Transaction, Ai, Core, Http, Web, Scheduling, Cache, R2dbc, Security, Expression, Resilience4j

## MODULES

- **/pom.xml** (1f, 345l)
- **/AGENTS.md** (1f, 257l)
- **/data** (3f, 844l)
- **/main** (505f, 124659l)
  - classes: RerankerManager, Qwen3RerankerService, RerankerService, RerankResult, RerankOptions

## CLASSES


### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `RuleGenerator` | `src/main/java/com/weiransoft/woagent/core/rules/generator/RuleGenerator.java` | 252 | - |
| `CollaborationConfig` | `src/main/java/com/weiransoft/woagent/core/collaboration/DocumentCollaborationMechanism.java` | 246 | - |
| `MokaAILLMService` | `src/main/java/com/weiransoft/woagent/core/llm/MokaAILLMService.java` | 236 | - |
| `LLMServiceManager` | `src/main/java/com/weiransoft/woagent/core/llm/LLMServiceManager.java` | 227 | - |
| `ContextFilter` | `src/main/java/com/weiransoft/woagent/core/context/ContextFilter.java` | 227 | - |
| `DocumentSyncManager` | `src/main/java/com/weiransoft/woagent/core/document/DocumentSyncManager.java` | 227 | - |
| `DeepSeekLLMService` | `src/main/java/com/weiransoft/woagent/core/llm/DeepSeekLLMService.java` | 225 | - |
| `ChannelManager` | `src/main/java/com/weiransoft/woagent/core/channels/ChannelManager.java` | 223 | - |
| `SoulPreset` | `src/main/java/com/weiransoft/woagent/core/soul/SoulPreset.java` | 218 | - |
| `MonitorConfig` | `src/main/java/com/weiransoft/woagent/core/security/monitor/SecurityMonitor.java` | 208 | - |

### SERVICE

| class | file | methods | extends |
|-------|------|--------|--------|
| `CostTracker` | `src/main/java/com/weiransoft/woagent/core/cost/service/CostTracker.java` | 194 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `MetricsService` | `src/main/java/com/weiransoft/woagent/core/observability/MetricsService.java` | 188 | - |
| `DuckDBTraceStore` | `src/main/java/com/weiransoft/woagent/core/observability/trace/DuckDBTraceStore.java` | 184 | - |
| `VLLMLLMService` | `src/main/java/com/weiransoft/woagent/core/llm/VLLMLLMService.java` | 183 | - |
| `SecurityManager` | `src/main/java/com/weiransoft/woagent/core/security/SecurityManager.java` | 182 | - |

### SERVICE

| class | file | methods | extends |
|-------|------|--------|--------|
| `CostStorage` | `src/main/java/com/weiransoft/woagent/core/cost/service/CostStorage.java` | 181 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `SQLiteTraceStore` | `src/main/java/com/weiransoft/woagent/core/observability/trace/SQLiteTraceStore.java` | 175 | - |
| `SoulEngine` | `src/main/java/com/weiransoft/woagent/core/soul/SoulEngine.java` | 169 | - |
| `RuleEngine` | `src/main/java/com/weiransoft/woagent/core/rules/RuleEngine.java` | 168 | - |
| `AliyunLLMService` | `src/main/java/com/weiransoft/woagent/core/llm/AliyunLLMService.java` | 161 | - |

### CONFIG

| class | file | methods | extends |
|-------|------|--------|--------|
| `CostModuleConfig` | `src/main/java/com/weiransoft/woagent/core/cost/config/CostModuleConfig.java` | 161 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `AgentPromptManager` | `src/main/java/com/weiransoft/woagent/core/prompt/AgentPromptManager.java` | 154 | - |
| `SoulManager` | `src/main/java/com/weiransoft/woagent/core/soul/SoulManager.java` | 154 | - |

### DOMAIN

| class | file | methods | extends |
|-------|------|--------|--------|
| `AuditLogEntityR2dbc` | `src/main/java/com/weiransoft/woagent/core/entity/r2dbc/AuditLogEntityR2dbc.java` | 152 | - |

### SERVICE

| class | file | methods | extends |
|-------|------|--------|--------|
| `LLMBudgetManager` | `src/main/java/com/weiransoft/woagent/core/cost/service/LLMBudgetManager.java` | 149 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `Soul` | `src/main/java/com/weiransoft/woagent/core/soul/Soul.java` | 146 | - |
| `AtomicCounter` | `src/main/java/com/weiransoft/woagent/core/observability/AlertManager.java` | 140 | - |
| `MemorySecurityManager` | `src/main/java/com/weiransoft/woagent/core/security/memory/MemorySecurityManager.java` | 138 | - |
| `ContextManager` | `src/main/java/com/weiransoft/woagent/core/context/ContextManager.java` | 136 | - |
| `Fact` | `src/main/java/com/weiransoft/woagent/core/memory/MemoryMiddleware.java` | 136 | - |
| `CleanupConfig` | `src/main/java/com/weiransoft/woagent/core/memory/MemoryHygiene.java` | 132 | - |

### DOMAIN

| class | file | methods | extends |
|-------|------|--------|--------|
| `AuditLogEntity` | `src/main/java/com/weiransoft/woagent/core/entity/AuditLogEntity.java` | 131 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `BossProfileService` | `src/main/java/com/weiransoft/woagent/core/soul/BossProfileService.java` | 129 | - |
| `GitManager` | `src/main/java/com/weiransoft/woagent/core/git/GitManager.java` | 127 | - |
| `EventType` | `src/main/java/com/weiransoft/woagent/core/observability/ObserverEvent.java` | 125 | - |
| `RateLimiter` | `src/main/java/com/weiransoft/woagent/core/security/threat/ThreatDetector.java` | 124 | - |
| `RuleManager` | `src/main/java/com/weiransoft/woagent/core/rules/RuleManager.java` | 124 | - |
| `AgentPopulation` | `src/main/java/com/weiransoft/woagent/core/evolution/AgentPopulation.java` | 123 | - |
| `AgentCodePool` | `src/main/java/com/weiransoft/woagent/core/evolution/AgentCodePool.java` | 123 | - |
| `MemoryManager` | `src/main/java/com/weiransoft/woagent/core/memory/MemoryManager.java` | 122 | - |
| `ProgressListener` | `src/main/java/com/weiransoft/woagent/core/observability/progress/ProgressMonitor.java` | 121 | - |
| `ChunkingConfig` | `src/main/java/com/weiransoft/woagent/core/memory/chunking/MemoryChunker.java` | 120 | - |

### CONFIG

| class | file | methods | extends |
|-------|------|--------|--------|
| `ConfigLayer` | `src/main/java/com/weiransoft/woagent/core/config/LayeredConfigManager.java` | 119 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `TraceObserver` | `src/main/java/com/weiransoft/woagent/core/observability/TraceObserver.java` | 119 | - |
| `ProgressiveContextLoader` | `src/main/java/com/weiransoft/woagent/core/context/ProgressiveContextLoader.java` | 118 | - |
| `TagDimension` | `src/main/java/com/weiransoft/woagent/core/memory/tag/TagManager.java` | 118 | - |
| `TriggerType` | `src/main/java/com/weiransoft/woagent/core/soul/BehavioralPattern.java` | 118 | - |
| `BossThoughtMonitor` | `src/main/java/com/weiransoft/woagent/core/context/BossThoughtMonitor.java` | 117 | - |

### MIDDLEWARE

| class | file | methods | extends |
|-------|------|--------|--------|
| `CostTrackingAspect` | `src/main/java/com/weiransoft/woagent/core/cost/aspect/CostTrackingAspect.java` | 117 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `RuleConcurrencyService` | `src/main/java/com/weiransoft/woagent/core/concurrency/RuleConcurrencyService.java` | 116 | - |
| `Mutator` | `src/main/java/com/weiransoft/woagent/core/evolution/Mutator.java` | 116 | - |

### DOMAIN

| class | file | methods | extends |
|-------|------|--------|--------|
| `MemoryEntityR2dbc` | `src/main/java/com/weiransoft/woagent/core/entity/r2dbc/MemoryEntityR2dbc.java` | 115 | - |
| `WorkflowExecutionEntity` | `src/main/java/com/weiransoft/woagent/core/entity/WorkflowExecutionEntity.java` | 114 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `CrossDomainTransfer` | `src/main/java/com/weiransoft/woagent/core/evolution/CrossDomainTransfer.java` | 114 | - |

### SERVICE

| class | file | methods | extends |
|-------|------|--------|--------|
| `ResourceUpdateTaskService` | `src/main/java/com/weiransoft/woagent/core/service/ResourceUpdateTaskService.java` | 114 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `OllamaLLMService` | `src/main/java/com/weiransoft/woagent/core/llm/OllamaLLMService.java` | 113 | - |

### SERVICE

| class | file | methods | extends |
|-------|------|--------|--------|
| `MergeResult` | `src/main/java/com/weiransoft/woagent/core/service/BatchMergeService.java` | 113 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `CodeMapGenerator` | `src/main/java/com/weiransoft/woagent/core/codemap/CodeMapGenerator.java` | 112 | - |
| `SandboxResult` | `src/main/java/com/weiransoft/woagent/core/security/tools/SandboxManager.java` | 109 | - |
| `OpenAILLMService` | `src/main/java/com/weiransoft/woagent/core/llm/OpenAILLMService.java` | 108 | - |
| `RuleSelector` | `src/main/java/com/weiransoft/woagent/core/rules/selector/RuleSelector.java` | 108 | - |

### DOMAIN

| class | file | methods | extends |
|-------|------|--------|--------|
| `Memory` | `src/main/java/com/weiransoft/woagent/core/entity/Memory.java` | 107 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `MemoryOwnerService` | `src/main/java/com/weiransoft/woagent/core/concurrency/MemoryOwnerService.java` | 107 | - |
| `OllamaConnector` | `src/main/java/com/weiransoft/woagent/core/connector/OllamaConnector.java` | 106 | DefaultModelConnector |
| `OpenAIConnector` | `src/main/java/com/weiransoft/woagent/core/connector/OpenAIConnector.java` | 104 | DefaultModelConnector |
| `CacheFirstContextManager` | `src/main/java/com/weiransoft/woagent/core/llm/cachefirst/CacheFirstContextManager.java` | 103 | - |
| `HumorStyle` | `src/main/java/com/weiransoft/woagent/core/soul/ExpressionStyle.java` | 103 | - |

### CONFIG

| class | file | methods | extends |
|-------|------|--------|--------|
| `AtomicCounter` | `src/main/java/com/weiransoft/woagent/core/config/approval/ConfigApprovalManager.java` | 102 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `ExperienceRecommender` | `src/main/java/com/weiransoft/woagent/core/context/ExperienceRecommender.java` | 101 | - |
| `ContextPersister` | `src/main/java/com/weiransoft/woagent/core/context/ContextPersister.java` | 100 | - |

### DOMAIN

| class | file | methods | extends |
|-------|------|--------|--------|
| `KnowledgeItemR2dbc` | `src/main/java/com/weiransoft/woagent/core/entity/r2dbc/KnowledgeItemR2dbc.java` | 100 | - |
| `ExperienceR2dbc` | `src/main/java/com/weiransoft/woagent/core/entity/r2dbc/ExperienceR2dbc.java` | 100 | - |

### MIDDLEWARE

| class | file | methods | extends |
|-------|------|--------|--------|
| `MethodObservabilityAspect` | `src/main/java/com/weiransoft/woagent/core/observability/aspect/MethodObservabilityAspect.java` | 100 | - |

### CORE

| class | file | methods | extends |
|-------|------|--------|--------|
| `KnowledgeBaseManager` | `src/main/java/com/weiransoft/woagent/core/knowledge/KnowledgeBaseManager.java` | 99 | - |
| `SubagentRun` | `src/main/java/com/weiransoft/woagent/core/subagent/SubagentManager.java` | 99 | - |
| `ExperienceManager` | `src/main/java/com/weiransoft/woagent/core/memory/ExperienceManager.java` | 98 | - |
| `MemoryHygieneManager` | `src/main/java/com/weiransoft/woagent/core/memory/hygiene/MemoryHygieneManager.java` | 98 | - |
| `ResilientLLMService` | `src/main/java/com/weiransoft/woagent/core/resilience/ResilientLLMService.java` | 98 | - |
| `MemoryType` | `src/main/java/com/weiransoft/woagent/core/soul/MemoryImprint.java` | 97 | - |
| `CacheService` | `src/main/java/com/weiransoft/woagent/core/cache/CacheService.java` | 96 | - |

## CALL CHAINS

```
```

### Entry Points

- `file:src/main/java/com/weiransoft/woagent/core/observability/LogObserver.java`
- `file:src/main/java/com/weiransoft/woagent/core/observability/TraceObserver.java`
- `file:src/main/java/com/weiransoft/woagent/core/observability/Observer.java`
- `file:src/main/java/com/weiransoft/woagent/core/observability/NoopObserver.java`

---

*Generated by WoAgent CodeMap v1.0*
