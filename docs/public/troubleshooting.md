# WoAgent 故障排查

> 本文系统化梳理 WoAgent 在生产与开发过程中 **最常见** 的 10 类问题，每类问题给出 **症状、原因、解决方案、参考代码路径**。
>
> 排查路径推荐顺序：日志 → 指标 → 配置 → 代码 → 数据库。

---

## 1. 启动失败

### 症状

- `WoAgentApplication` 启动后立即退出，进程退出码非 0
- 启动日志尾部出现 `APPLICATION FAILED TO START`
- K8s Pod 处于 `CrashLoopBackOff`

### 常见原因与解决方案

| 原因 | 排查方法 | 解决 |
| --- | --- | --- |
| `JWT_SECRET` 缺失或过短 | 启动日志中 `MissingRequiredPropertyException` | 注入 ≥ 48 字节随机串：`export JWT_SECRET=$(openssl rand -base64 48)` |
| 数据库连接失败 | `HikariPool-1 - Exception during pool initialization` | 检查 `SPRING_DATASOURCE_*` 与网络连通性；PostgreSQL 默认端口 5432、MySQL 3306 |
| 端口占用 | `Web server failed to start. Port 8080 was already in use` | `lsof -i :8080` 杀掉占用进程或改 `SERVER_PORT` |
| 加密密钥缺失 | `IllegalStateException: encryption key is not configured` | 注入 `WOAGENT_SECURITY_ENCRYPTION_KEY`（Base64 32 字节） |
| JPA 字段冲突 | `Schema-validation: wrong column type encountered` | 调整 `spring.jpa.hibernate.ddl-auto=update`；或显式 Flyway 迁移 |
| 缺 OpenTelemetry 端点（开启 OTEL 时） | `OTLP gRPC endpoint unreachable` | 启动时 `OTEL_ENABLED=false` 临时关闭；或部署 OTel Collector |
| OOM | `java.lang.OutOfMemoryError` | 调大 `JAVA_TOOL_OPTIONS=-Xmx`；K8s 中调高 `resources.limits.memory` |

### 参考代码路径

- `woagent-app/src/main/java/com/weiransoft/woagent/app/WoAgentApplication.java`
- `woagent-app/src/main/resources/application.yml`（autoconfigure exclude 列表）

---

## 2. LLM 调用超时

### 症状

- `POST /api/llm/services/.../chat` 返回 `code=11002 "LLM 服务超时"`
- 日志出现 `Timeout on blocking read for 30000 MILLISECONDS`
- 前端 SSE 流停在 `event: error`

### 常见原因

1. **Provider 端限流**：DeepSeek/OpenAI 返回 429
2. **Prompt 过大**：单次请求 tokens > 32k
3. **网络抖动**：出口防火墙拦截大包
4. **未配置超时**：默认 30 s，对于长上下文不足

### 解决方案

```yaml
woagent:
  llm:
    deepseek:
      timeout-seconds: 90          # 调大全局
    fallback:
      providers: [deepseek, moka, openai]  # 配置 fallback
      timeout-seconds: 30
    rate-limit:
      requests-per-minute: 20
```

```bash
# 验证 Provider 可达性
curl -I https://api.deepseek.com
# K8s 抓包
kubectl -n woagent exec deploy/woagent -- \
  curl -m 10 -s -o /dev/null -w "%{http_code}\n" https://api.deepseek.com
```

### 参考代码路径

- `woagent-core/src/main/java/com/weiransoft/woagent/core/llm/SecureLLMCaller.java`
- `woagent-core/src/main/java/com/weiransoft/woagent/core/llm/LLMServiceManager.java`

---

## 3. 断路器打开

### 症状

- LLM 调用立即失败，无延迟
- 日志出现 `CircuitBreaker 'llm-deepseek' is OPEN and does not permit further calls`
- 业务响应 `code=11003 "LLM 服务不可用"`

### 解决方案

1. **查看触发原因**：
   ```bash
   curl http://localhost:8080/actuator/health | jq
   curl http://localhost:8080/actuator/metrics/resilience4j.circuitbreaker.state
   ```
2. **等待半开**：默认 30 s 后进入 HALF_OPEN 探测
3. **手动重置**（仅紧急）：
   ```bash
   curl -X POST http://localhost:8080/actuator/circuitbreakers \
     -H "Content-Type: application/json" \
     -d '{"name":"llm-deepseek","action":"FORCE_CLOSED"}'
   ```
4. **调整阈值**：
   ```yaml
   resilience4j:
     circuitbreaker:
       instances:
         llm-deepseek:
           failureRateThreshold: 60
           waitDurationInOpenState: 60s
           permittedNumberOfCallsInHalfOpenState: 5
   ```

### 参考代码路径

- `woagent-core/src/main/java/com/weiransoft/woagent/core/resilience/CircuitBreakerRegistryConfig.java`

---

## 4. 限流被拒

### 症状

- 响应 HTTP 429 + 业务码 429
- 响应头 `Retry-After: 30`

### 解决方案

| 原因 | 措施 |
| --- | --- |
| 单 IP 高频 | 配置网关（NGINX `limit_req_zone`）或提升 `woagent.security.rate-limit.requests-per-second` |
| 单用户高频 | 引导用户登录；为 VIP 用户提升额度；客户端退避 + 抖 |
| LLM 调用高频 | 拆批、合并请求、缓存；调高 `woagent.llm.rate-limit.requests-per-minute` |
| 工具执行高频 | 异步队列 + 工作流编排；调高 `woagent.tool.rate-limit.default-per-minute` |

```bash
# 临时禁用限流（仅本地）
export WOAGENT_SECURITY_RATE_LIMIT_ENABLED=false
```

### 参考代码路径

- `woagent-core/src/main/java/com/weiransoft/woagent/core/security/RateLimiter.java`

---

## 5. 上下文溢出（Context Overflow）

### 症状

- LLM 返回 400：`This model's maximum context length is 32768 tokens`
- 业务日志：`Token count 45231 exceeds limit 32768`
- Agent 报错 `code=8002 智能体执行失败`

### 解决方案

1. **压缩上下文**：`woagent.agent.context.compression.enabled=true`
2. **滚动摘要**：保留最近 N 轮 + 早期摘要
3. **切分任务**：长文档先分段再分别处理
4. **换大窗口模型**：`moka/claude-sonnet-4-5`（200K）、`deepseek-v4-flash`（128K）
5. **统计 Token 预算**：
   ```bash
   curl -X POST http://localhost:8080/api/llm/services/deepseek/tokens/text \
     -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
     -d '{"text":"<your prompt>"}'
   ```

### 参考代码路径

- `woagent-core/src/main/java/com/weiransoft/woagent/core/prompt/TokenBudgetManager.java`
- `woagent-core/src/main/java/com/weiransoft/woagent/core/context/ContextManager.java`

---

## 6. 数据库锁等待

### 症状

- 业务接口无返回；线程 dump 出现大量 `BLOCKED on java.util.concurrent.locks.ReentrantLock`
- 数据库侧：`lock wait timeout exceeded; try restarting transaction`

### 解决方案

```sql
-- MySQL：找到锁源
SELECT * FROM information_schema.innodb_trx WHERE trx_state='RUNNING' ORDER BY trx_started;
SELECT * FROM performance_schema.data_locks WHERE OBJECT_SCHEMA='woagent' LIMIT 50;
-- 终止（谨慎）
KILL <trx_mysql_thread_id>;
```

```sql
-- PostgreSQL：找到阻塞会话
SELECT pid, usename, pg_blocking_pids(pid), query, age(clock_timestamp(), query_start)
FROM pg_stat_activity
WHERE pg_blocking_pids(pid)::text != '{}'
ORDER BY query_start;
-- 终止
SELECT pg_terminate_backend(<pid>);
```

**配置缓解**：

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 30
      connection-timeout: 5000
  jpa:
    properties:
      hibernate:
        jdbc.batch_size: 50
        order_inserts: true
        order_updates: true
```

**代码规范**：

- 事务方法粒度 ≤ 200 ms 业务量
- 禁止在事务内调用远程 LLM / 工具
- 长事务拆分为多步 saga

### 参考代码路径

- `woagent-core/src/main/java/com/weiransoft/woagent/core/database/DatabaseManager.java`
- `woagent-app/src/main/java/com/weiransoft/woagent/app/config/JpaConfig.java`

---

## 7. Swarm 共识失败

### 症状

- 投票长时间停留在 `ACTIVE` 状态，最终 `FAILED`
- 日志：`Consensus timeout: 5/9 nodes did not respond`
- API 返回 `code=9004 共识失败`

### 解决方案

1. **提高参与率**：确保所有 Agent 在线且能访问 `MEMORY` 通道
2. **调整超时**：
   ```yaml
   woagent:
     swarm:
       vote:
         default-strategy: MAJORITY
         default-timeout: 600   # 拉长到 10 分钟
         min-participation: 0.6
   ```
3. **查 agent 状态**：
   ```bash
   curl -H "Authorization: Bearer $TOKEN" \
     http://localhost:8080/api/swarms/swarm-100/agents
   ```
4. **改用加权投票**：高权重节点不在线时仍能形成多数
5. **捕获中断**：
   ```java
   swarm.onConsensusTimeout()
        .doOnTerminate(() -> logger.warn("Swarm consensus timed out"))
        .subscribe();
   ```

### 参考代码路径

- `woagent-business/src/main/java/com/weiransoft/woagent/business/swarm/SwarmManager.java`
- `woagent-business/src/main/java/com/weiransoft/woagent/business/swarm/consensus/VotingConsensus.java`

---

## 8. 工具执行异常

### 症状

- `POST /api/tools/execute` 返回 `code=6001 工具执行失败` / `code=6002 工具超时`
- 工具日志：`Tool web-search exited with code 137 (OOM killed)`

### 解决方案

1. **调超时**：
   ```yaml
   woagent:
     tool:
       timeout-seconds: 120
       max-concurrent: 50
   ```
2. **隔离运行环境**：使用 Docker / Firecracker 沙箱执行外部工具
3. **限制输入**：通过 `woagent.security.input-validation.max-input-length=10000`
4. **重试与熔断**：
   ```yaml
   resilience4j:
     retry:
       instances:
         tool-web-search:
           maxAttempts: 3
           waitDuration: 2s
   ```
5. **审计**：
   ```bash
   grep "ToolExecutionStats" logs/woagent.log | tail -100
   ```

### 参考代码路径

- `woagent-business/src/main/java/com/weiransoft/woagent/business/tools/ToolExecutor.java`
- `woagent-core/src/main/java/com/weiransoft/woagent/core/monitor/ToolExecutionStats.java`

---

## 9. 性能下降

### 症状

- 业务 P99 延迟从 200 ms 上升至 2 s
- Prometheus：`histogram_quantile(0.99, rate(woagent_llm_call_seconds_bucket[5m])) > 5`
- 监控告警：`WoAgentHighLatency`

### 排查路径

```bash
# 1) 看是否有 LLM 慢调用
curl -s http://localhost:8080/actuator/metrics/woagent.llm.call.seconds | jq
# 2) 看 DB 连接池
curl -s http://localhost:8080/actuator/metrics/hikaricp.connections.active | jq
# 3) JVM
jcmd <pid> GC.heap_info
# 4) 抓 thread dump
jstack <pid> > /tmp/woagent-threads.txt
# 5) 看业务热点
grep "completed" logs/woagent.log | awk '{print $NF}' | sort | uniq -c | sort -rn | head
```

### 解决方案

| 根因 | 措施 |
| --- | --- |
| LLM 调用慢 | 切换更小模型 / 启用流式 / 加缓存 |
| DB 慢查询 | 启用 `spring.jpa.show-sql=true` 抓取 SQL，添加索引；或迁移到 Flyway + 物化视图 |
| 连接池耗尽 | 调高 `maximum-pool-size` 或优化调用方释放 |
| GC 频繁 | 切换 G1GC，调高 `-Xmx`，减少大对象 |
| Netty 线程阻塞 | Reactor `Schedulers.boundedElastic()` 包装阻塞调用 |
| 缓存未命中 | 启用 Redis，调整 TTL |

### 参考代码路径

- `woagent-core/src/main/java/com/weiransoft/woagent/core/cache/CacheService.java`
- `woagent-core/src/main/java/com/weiransoft/woagent/core/observability/LogObserver.java`

---

## 10. 内存泄漏

### 症状

- 长时间运行后 OOMKilled（K8s）
- 监控：堆使用率持续增长且 GC 后不下降
- `jcmd <pid> GC.heap_info` 出现 `used > 90% of max`

### 排查流程

1. **生成 Heap Dump**：
   ```bash
   jmap -dump:live,format=b,file=/tmp/woagent.hprof <pid>
   # 或通过 OOM 自动 dump
   -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp/woagent-oom.hprof
   ```
2. **使用 Eclipse MAT / VisualVM 分析**：
   - 查找 `Leak Suspects` 报告
   - 重点关注 `java.util.HashMap$Node[]`、`java.lang.ref.Finalizer`、`org.springframework.web.reactive.function.client.WebClient`
3. **常见泄漏点**：
   - 静态 `Map` 缓存无界增长 → 改用 Caffeine `maximumSize`
   - 监听器未注销 → `@PreDestroy` 中清理
   - `ThreadLocal` 未清理 → `try/finally` 包裹
   - 订阅未取消 → `Disposable.dispose()` 显式释放
   - 第三方连接未关闭 → try-with-resources

### 解决方案

```yaml
spring:
  cache:
    type: caffeine
    caffeine:
      spec: maximumSize=10000,expireAfterWrite=10m
```

```java
// 取消订阅的标准范式
Disposable subscription = stream.subscribe();
Runtime.getRuntime().addShutdownHook(new Thread(subscription::dispose));
```

### 参考代码路径

- `woagent-core/src/main/java/com/weiransoft/woagent/core/cache/CacheConfig.java`
- `woagent-core/src/main/java/com/weiransoft/woagent/core/event/EventBus.java`

---

## 附录 A：通用排查命令速查

```bash
# 查看最近 200 行日志
kubectl -n woagent logs deploy/woagent --tail=200 -f

# 进入 Pod 调试
kubectl -n woagent exec -it deploy/woagent -- sh

# 端口转发 + 本地 curl
kubectl -n woagent port-forward svc/woagent 8080:80

# 健康 + 指标
curl -s http://localhost:8080/actuator/health
curl -s http://localhost:8080/actuator/metrics | jq

# 实时 GC
jstat -gc <pid> 1s 5

# 火焰图（async-profiler）
./profiler.sh -d 30 -f /tmp/flame.html <pid>
```

## 附录 B：常用日志关键字

| 关键字 | 含义 |
| --- | --- |
| `CIRCUIT BREAKER OPEN` | 断路器已打开 |
| `RATE LIMIT EXCEEDED` | 限流拒绝 |
| `TOKEN BUDGET EXCEEDED` | Token 超限 |
| `CONSENSUS TIMEOUT` | Swarm 共识超时 |
| `TOOL EXIT CODE 137` | 工具 OOMKilled |
| `LLM upstream returned 429` | LLM 厂商限流 |
| `LOCK WAIT TIMEOUT` | 数据库锁等待 |
| `TRANSACTION ROLLED BACK` | 事务回滚 |
| `EXCEPTION in async scheduler` | 后台任务异常 |

如问题仍无法定位，请在 GitHub Issue 中附上：

1. WoAgent 版本（`/actuator/info`）
2. 完整的启动参数与环境变量（**脱敏后**）
3. 至少 200 行相关日志
4. 复现步骤与预期/实际表现
5. 已尝试的排查动作

我们将依据这些信息快速定位问题。
