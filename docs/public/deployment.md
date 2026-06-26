# WoAgent 部署指南

> 适用版本：WoAgent 2026.06（Java 21 LTS · Spring Boot 3.3.4 · Spring AI 1.0.0-M5）
>
> 本文档覆盖 **单机 / Docker / Kubernetes** 三种部署模式，提供可立即使用的 Compose 与 K8s 清单、环境变量清单、监控集成、备份恢复、高可用、性能调优与安全加固等运维能力。

---

## 1. 部署模式概览

| 模式 | 适用场景 | 数据存储 | 启动时间 | 水平扩展 | 运维复杂度 |
| --- | --- | --- | --- | --- | --- |
| 单机直跑 | 本地开发、调试、PoC | SQLite 文件 | < 10 s | × | 低 |
| Docker Compose | 小团队、CI、内部测试 | SQLite / PostgreSQL | < 60 s | 受限 | 中 |
| Kubernetes | 生产、SLA 99.9%+ | PostgreSQL（外部托管或 StatefulSet） | < 5 min | √ | 高 |

**架构边界**：WoAgent **不**承载 LLM 推理；推理侧使用外部服务（DeepSeek、OpenAI、MokaAI、本地 vLLM/Ollama）。WoAgent 仅做**调用编排、状态持久化、Agent/Swarm 协作**。

---

## 2. 单机部署

### 2.1 环境要求

- JDK 21 LTS（`java -version` 验证）
- Maven 3.9+（仅源码部署时需要）
- 8 GB 内存 / 4 vCPU 起步

### 2.2 源码启动

```bash
git clone https://github.com/weiransoft/WoAgent.git
cd WoAgent
./scripts/woagent-start.sh --profile dev
```

脚本内部执行：

```bash
mvn clean compile -pl woagent-app -am -DskipTests
mvn spring-boot:run -pl woagent-app -Dspring-boot.run.profiles=dev -DskipTests
```

### 2.3 预编译包启动

```bash
java -jar woagent-app/target/woagent-app-1.0.0.jar \
  --spring.profiles.active=production \
  --server.port=8080
```

### 2.4 systemd 单元（推荐用于内网单机）

```ini
# /etc/systemd/system/woagent.service
[Unit]
Description=WoAgent Server
After=network.target

[Service]
Type=simple
User=woagent
Environment=WOAGENT_PROFILE=production
Environment=JWT_SECRET=please-change-me-to-32-bytes-random
Environment=WOAGENT_SECURITY_ENCRYPTION_KEY=base64-32bytes-random
Environment=DEEPSEEK_API_KEY=sk-xxxxxxxx
ExecStart=/usr/bin/java -Xms512m -Xmx2g -jar /opt/woagent/woagent-app.jar
Restart=on-failure
RestartSec=5
LimitNOFILE=65535

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload && sudo systemctl enable --now woagent
sudo journalctl -u woagent -f
```

---

## 3. Docker Compose 部署

### 3.1 完整 Compose 模板

> 文件路径：`deploy/docker/docker-compose.yml`

```yaml
version: "3.9"

services:
  woagent:
    image: weiransoft/woagent:1.0.0
    container_name: woagent-app
    restart: unless-stopped
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: docker
      TZ: Asia/Shanghai
      # LLM
      DEEPSEEK_API_KEY: ${DEEPSEEK_API_KEY:?required}
      DEEPSEEK_BASE_URL: ${DEEPSEEK_BASE_URL:-https://api.deepseek.com}
      DEEPSEEK_MODEL: ${DEEPSEEK_MODEL:-deepseek-v4-flash}
      # 安全
      JWT_SECRET: ${JWT_SECRET:?required}
      WOAGENT_SECURITY_ENCRYPTION_KEY: ${WOAGENT_SECURITY_ENCRYPTION_KEY:?required}
      # 监控
      OTEL_ENABLED: "true"
      OTEL_EXPORTER_OTLP_ENDPOINT: http://otel-collector:4317
      OTEL_SERVICE_VERSION: 1.0.0
      # 限流
      WOAGENT_SECURITY_RATE_LIMIT_REQUESTS_PER_MINUTE: "60"
    depends_on:
      postgres:
        condition: service_healthy
      otel-collector:
        condition: service_started
    volumes:
      - woagent-data:/opt/woagent/data
      - woagent-logs:/opt/woagent/logs
    healthcheck:
      test: ["CMD", "wget", "-qO-", "http://localhost:8080/api/health"]
      interval: 15s
      timeout: 5s
      retries: 5
      start_period: 60s
    deploy:
      resources:
        limits: { cpus: "2.0", memory: 3G }
        reservations: { cpus: "0.5", memory: 1G }

  postgres:
    image: postgres:16-alpine
    container_name: woagent-db
    restart: unless-stopped
    environment:
      POSTGRES_DB: woagent
      POSTGRES_USER: woagent
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:?required}
      TZ: Asia/Shanghai
    volumes:
      - pgdata:/var/lib/postgresql/data
      - ./initdb:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U woagent -d woagent"]
      interval: 10s
      timeout: 3s
      retries: 10
    deploy:
      resources:
        limits: { cpus: "1.5", memory: 1.5G }

  otel-collector:
    image: otel/opentelemetry-collector-contrib:0.104.0
    container_name: woagent-otel
    restart: unless-stopped
    command: ["--config=/etc/otelcol-contrib/config.yaml"]
    volumes:
      - ./otel-collector-config.yaml:/etc/otelcol-contrib/config.yaml:ro
    ports:
      - "4317:4317"   # OTLP gRPC
      - "4318:4318"   # OTLP HTTP

  prometheus:
    image: prom/prometheus:v2.55.0
    container_name: woagent-prom
    restart: unless-stopped
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml:ro
    ports:
      - "9090:9090"
    depends_on: [otel-collector]

  grafana:
    image: grafana/grafana:11.2.0
    container_name: woagent-grafana
    restart: unless-stopped
    environment:
      GF_SECURITY_ADMIN_PASSWORD: ${GRAFANA_ADMIN_PASSWORD:?required}
    volumes:
      - grafana-data:/var/lib/grafana
      - ./grafana/provisioning:/etc/grafana/provisioning:ro
    ports:
      - "3000:3000"
    depends_on: [prometheus]

volumes:
  woagent-data:
  woagent-logs:
  pgdata:
  grafana-data:
```

### 3.2 启动与停止

```bash
cp .env.example .env   # 填入 DEEPSEEK_API_KEY / JWT_SECRET / POSTGRES_PASSWORD 等
docker compose -f deploy/docker/docker-compose.yml up -d
docker compose -f deploy/docker/docker-compose.yml logs -f woagent
docker compose -f deploy/docker/docker-compose.yml down
```

### 3.3 验证

```bash
curl http://localhost:8080/api/health
# {"code":"200","message":"success","data":{"status":"UP","message":"WoAgent is running"}}
```

---

## 4. Kubernetes 部署

> 文件路径：`deploy/k8s/`，通过 `kubectl apply -k deploy/k8s/overlays/prod` 一键部署。

### 4.1 命名空间

```yaml
# 00-namespace.yaml
apiVersion: v1
kind: Namespace
metadata:
  name: woagent
  labels: { app: woagent, layer: app }
```

### 4.2 ConfigMap

```yaml
# 10-config.yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: woagent-config
  namespace: woagent
data:
  application.yml: |
    spring:
      profiles:
        active: kubernetes
      jpa:
        hibernate:
          ddl-auto: update
        properties:
          hibernate:
            jdbc.batch_size: 50
    woagent:
      observability:
        otel:
          enabled: "true"
          endpoint: http://otel-collector.observability.svc:4317
      swarm:
        default-timeout: 300
        max-concurrent-runs: 200
      security:
        rate-limit:
          requests-per-minute: "120"
    management:
      endpoints:
        web:
          exposure:
            include: health,info,metrics,prometheus
  logback-spring.xml: |
    <configuration>
      <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder><pattern>%d{HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n</pattern></encoder>
      </appender>
      <root level="INFO"><appender-ref ref="STDOUT"/></root>
    </configuration>
```

### 4.3 Secret（**生产前必须替换**）

```yaml
# 20-secret.yaml
apiVersion: v1
kind: Secret
metadata:
  name: woagent-secret
  namespace: woagent
type: Opaque
stringData:
  # 通过 `openssl rand -base64 48` 生成
  JWT_SECRET: "REPLACE_ME_48_BYTES_BASE64"
  WOAGENT_SECURITY_ENCRYPTION_KEY: "REPLACE_ME_32_BYTES_BASE64"
  DEEPSEEK_API_KEY: "sk-REPLACE_ME"
  POSTGRES_PASSWORD: "REPLACE_ME_DB_PASSWORD"
  MOKA_API_KEYS: "sk-REPLACE_ME"
  GRAFANA_ADMIN_PASSWORD: "REPLACE_ME"
```

> 强烈建议在生产中使用 **External Secrets Operator / Vault Agent** 注入，禁止将真实密钥提交到 Git。

### 4.4 Deployment

```yaml
# 30-deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: woagent
  namespace: woagent
  labels: { app: woagent }
spec:
  replicas: 3
  strategy:
    type: RollingUpdate
    rollingUpdate: { maxSurge: 1, maxUnavailable: 0 }
  selector:
    matchLabels: { app: woagent }
  template:
    metadata:
      labels: { app: woagent }
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/path: "/actuator/prometheus"
        prometheus.io/port: "8080"
    spec:
      affinity:
        podAntiAffinity:
          preferredDuringSchedulingIgnoredDuringExecution:
            - weight: 100
              podAffinityTerm:
                labelSelector: { matchLabels: { app: woagent } }
                topologyKey: kubernetes.io/hostname
      containers:
        - name: woagent
          image: weiransoft/woagent:1.0.0
          imagePullPolicy: IfNotPresent
          ports:
            - { name: http, containerPort: 8080 }
          envFrom:
            - configMapRef: { name: woagent-config }
            - secretRef:    { name: woagent-secret }
          env:
            - { name: SPRING_PROFILES_ACTIVE, value: kubernetes }
            - { name: JAVA_TOOL_OPTIONS,        value: "-XX:+UseG1GC -XX:MaxRAMPercentage=75.0" }
          resources:
            requests: { cpu: "500m", memory: "1Gi" }
            limits:   { cpu: "2",    memory: "3Gi" }
          startupProbe:
            httpGet: { path: /api/health, port: http }
            periodSeconds: 5
            failureThreshold: 30      # 容忍 150 s 冷启动
          livenessProbe:
            httpGet: { path: /api/health, port: http }
            periodSeconds: 15
            failureThreshold: 3
          readinessProbe:
            httpGet: { path: /api/health, port: http }
            periodSeconds: 5
            failureThreshold: 3
          volumeMounts:
            - { name: logs, mountPath: /opt/woagent/logs }
            - { name: data, mountPath: /opt/woagent/data }
      volumes:
        - name: logs
          emptyDir: {}
        - name: data
          emptyDir: {}
      terminationGracePeriodSeconds: 30
```

### 4.5 Service

```yaml
# 40-service.yaml
apiVersion: v1
kind: Service
metadata:
  name: woagent
  namespace: woagent
  labels: { app: woagent }
spec:
  type: ClusterIP
  ports:
    - { name: http, port: 80, targetPort: http }
  selector: { app: woagent }
```

### 4.6 Ingress（基于 ingress-nginx）

```yaml
# 50-ingress.yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: woagent
  namespace: woagent
  annotations:
    nginx.ingress.kubernetes.io/proxy-body-size: "32m"
    nginx.ingress.kubernetes.io/proxy-read-timeout: "300"
    nginx.ingress.kubernetes.io/proxy-send-timeout: "300"
    cert-manager.io/cluster-issuer: letsencrypt-prod
spec:
  ingressClassName: nginx
  tls:
    - hosts: [woagent.example.com]
      secretName: woagent-tls
  rules:
    - host: woagent.example.com
      http:
        paths:
          - path: /api
            pathType: Prefix
            backend: { service: { name: woagent, port: { number: 80 } } }
          - path: /actuator
            pathType: Prefix
            backend: { service: { name: woagent, port: { number: 80 } } }
          - path: /sse
            pathType: Prefix
            backend: { service: { name: woagent, port: { number: 80 } } }
          - path: /ws
            pathType: Prefix
            backend: { service: { name: woagent, port: { number: 80 } } }
```

### 4.7 HPA

```yaml
# 60-hpa.yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata: { name: woagent, namespace: woagent }
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: woagent
  minReplicas: 3
  maxReplicas: 10
  metrics:
    - type: Resource
      resource:
        name: cpu
        target: { type: Utilization, averageUtilization: 70 }
    - type: Resource
      resource:
        name: memory
        target: { type: Utilization, averageUtilization: 75 }
```

### 4.8 PodDisruptionBudget

```yaml
# 70-pdb.yaml
apiVersion: policy/v1
kind: PodDisruptionBudget
metadata: { name: woagent, namespace: woagent }
spec:
  minAvailable: 2
  selector: { matchLabels: { app: woagent } }
```

### 4.9 部署命令

```bash
kubectl apply -f deploy/k8s/00-namespace.yaml
kubectl -n woagent apply -f deploy/k8s/10-config.yaml
kubectl -n woagent apply -f deploy/k8s/20-secret.yaml       # 替换占位后
kubectl -n woagent apply -f deploy/k8s/30-deployment.yaml
kubectl -n woagent apply -f deploy/k8s/40-service.yaml
kubectl -n woagent apply -f deploy/k8s/50-ingress.yaml
kubectl -n woagent apply -f deploy/k8s/60-hpa.yaml
kubectl -n woagent apply -f deploy/k8s/70-pdb.yaml

kubectl -n woagent get pods,svc,hpa,pdb
kubectl -n woagent logs -f deploy/woagent --tail=200
```

---

## 5. 环境变量清单

> **命名规则**：`WOAGENT_<MODULE>_<KEY>`。Spring 属性使用 `.` 分段；环境变量使用 `_` 分段并在 `application.yml` 中通过 `${VAR:default}` 注入。

### 5.1 基础与运行时

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `dev` | dev/test/cli/docker/kubernetes/production |
| `SERVER_PORT` | `8080` | HTTP 监听端口 |
| `TZ` | `UTC` | 容器时区，建议 `Asia/Shanghai` |
| `JAVA_TOOL_OPTIONS` | _空_ | JVM 调优参数 |
| `WOAGENT_LOG_LEVEL` | `INFO` | 根日志级别 |

### 5.2 数据库

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:sqlite:./data/WoAgent.db` | JDBC URL；集群模式需为 PostgreSQL/MySQL |
| `SPRING_DATASOURCE_USERNAME` | `woagent` | DB 用户名 |
| `SPRING_DATASOURCE_PASSWORD` | _必填_ | DB 密码 |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | `update` | 慎用 `create-drop` |
| `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE` | `20` | 最大连接数 |
| `SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE` | `5` | 最小空闲连接 |

### 5.3 安全

| 变量 | 必填 | 说明 |
| --- | --- | --- |
| `JWT_SECRET` | √ | HS256 签发密钥，**≥ 48 字节** |
| `WOAGENT_SECURITY_ENCRYPTION_KEY` | √ | AES-256 主密钥，**Base64 32 字节** |
| `WOAGENT_SECURITY_RATE_LIMIT_REQUESTS_PER_MINUTE` | × | 默认 `60` |
| `WOAGENT_SECURITY_RATE_LIMIT_REQUESTS_PER_HOUR` | × | 默认 `1000` |
| `CORS_ALLOWED_ORIGINS` | × | 逗号分隔，例 `https://woagent.example.com` |

### 5.4 LLM

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `DEEPSEEK_API_KEY` | _必填（启用时）_ | DeepSeek API Key |
| `DEEPSEEK_BASE_URL` | `https://api.deepseek.com` | DeepSeek 入口 |
| `DEEPSEEK_MODEL` | `deepseek-v4-flash` | 默认模型 |
| `OPENAI_API_KEY` | _可选_ | OpenAI 兼容 |
| `OPENAI_BASE_URL` | _可选_ | 兼容 OpenAI 协议（vLLM / Ollama） |
| `MOKA_API_KEYS` | _可选_ | MokaAI 聚合，多 key 逗号分隔 |
| `MOKA_BASE_URL` | `https://api.moka-ai.com` | MokaAI 入口 |
| `MOKA_MODEL` | `moka/claude-sonnet-4-5` | MokaAI 默认模型 |
| `LLM_API_KEY` / `LLM_BASE_URL` / `LLM_MODEL` | _可选_ | 通用兜底 |

### 5.5 可观测性

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `OTEL_ENABLED` | `true` | 总开关 |
| `OTEL_EXPORTER_OTLP_ENDPOINT` | `http://localhost:4317` | OTLP gRPC |
| `OTEL_SERVICE_VERSION` | `1.0.0` | 服务版本 |
| `OTEL_TRACES_SAMPLER_ARG` | `1.0` | 采样率（0.0~1.0） |
| `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` | `health,info,metrics,prometheus` | Actuator 暴露 |

### 5.6 Swarm / Workflow / Tool

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `WOAGENT_SWARM_DEFAULT_TIMEOUT` | `300` | 群组默认超时（秒） |
| `WOAGENT_SWARM_MAX_CONCURRENT_RUNS` | `100` | 最大并发群组运行数 |
| `WOAGENT_BOSS_COMMUNICATION_ENABLED` | `true` | BOSS 通道 |
| `WOAGENT_BOSS_COMMUNICATION_APPROVAL_TIMEOUT` | `10` | 审批超时（分钟） |
| `WOAGENT_BOSS_COMMUNICATION_AUTO_APPROVE` | `false` | 生产必须 false |

### 5.7 持久化与备份

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `WOAGENT_DATA_DIR` | `./data` | SQLite / 上传文件目录 |
| `WOAGENT_LOG_DIR` | `./logs` | 日志目录 |
| `WOAGENT_BACKUP_BUCKET` | _可选_ | S3 兼容桶名（启用自动备份时） |
| `WOAGENT_BACKUP_CRON` | `0 2 * * *` | 备份 cron |

---

## 6. 数据库选型

| 数据库 | 适用 | 关键差异 |
| --- | --- | --- |
| **SQLite** | 单机、本地、PoC | 文件型、零运维；不适用于多副本 |
| **PostgreSQL 15+** | 生产、K8s 集群 | 推荐；支持 JSONB、向量扩展（pgvector）、并发性能好 |
| **MySQL 8+** | 已有 MySQL 体系 | 兼容；推荐 8.0+ 使用 utf8mb4 |

**推荐组合**：PostgreSQL 16（云托管：阿里云 RDS / 腾讯云 TDSQL / AWS Aurora / 自建 StatefulSet）。

**PG 初始化脚本**（`initdb/01-schema.sql`）由 woagent-app 自带 `mysql-schema.sql` 派生，可改写为 PG 方言后由 `docker-entrypoint-initdb.d` 启动时执行。

---

## 7. 监控集成

### 7.1 Prometheus Operator

```yaml
# servicemonitor.yaml
apiVersion: monitoring.coreos.com/v1
kind: ServiceMonitor
metadata:
  name: woagent
  namespace: woagent
  labels: { release: prometheus }
spec:
  selector:
    matchLabels: { app: woagent }
  endpoints:
    - port: http
      path: /actuator/prometheus
      interval: 30s
      scrapeTimeout: 10s
```

### 7.2 Grafana Operator / Dashboard

将 `woagent-app/monitoring/grafana-dashboard.json` 导入或作为 ConfigMap 挂载到 GrafanaOperator 的 `GrafanaDashboard` CR 中。

### 7.3 关键指标

| 指标 | 来源 | 告警阈值建议 |
| --- | --- | --- |
| `woagent_llm_call_total` | `LLMService` 计数器 | error rate > 5% |
| `woagent_llm_call_seconds` | Timer | p99 > 10s |
| `woagent_swarm_active_runs` | Gauge | > 80% of `max-concurrent-runs` |
| `woagent_tool_executions_total{status=...}` | `ToolRegistry` | failure > 10/min |
| `woagent_db_pool_active` | Hikari | > 90% of max |
| `jvm_memory_used_bytes{area="heap"}` | Micrometer | > 80% heap |

### 7.4 告警示例（PrometheusRule）

```yaml
apiVersion: monitoring.coreos.com/v1
kind: PrometheusRule
metadata: { name: woagent-alerts, namespace: woagent }
spec:
  groups:
    - name: woagent
      rules:
        - alert: WoAgentLLMHighErrorRate
          expr: |
            sum(rate(woagent_llm_call_total{status="error"}[5m]))
              / sum(rate(woagent_llm_call_total[5m])) > 0.05
          for: 5m
          labels: { severity: warning }
          annotations:
            summary: "WoAgent LLM 错误率 > 5%"
            description: "近 5 分钟 LLM 调用错误率 {{ $value | humanizePercentage }}"
        - alert: WoAgentHighLatency
          expr: histogram_quantile(0.99, sum(rate(woagent_llm_call_seconds_bucket[5m])) by (le)) > 10
          for: 10m
          labels: { severity: warning }
        - alert: WoAgentSwarmSaturated
          expr: woagent_swarm_active_runs > 200
          for: 5m
          labels: { severity: critical }
```

---

## 8. 备份与恢复

### 8.1 备份策略

| 数据 | 频率 | 保留 | 工具 |
| --- | --- | --- | --- |
| PostgreSQL 全量 | 每日 02:00 | 30 天 | `pg_dump` + 压缩 + S3 |
| PostgreSQL WAL | 持续归档 | 7 天 | `pg_basebackup` + WAL-G |
| SQLite | 每小时 | 24 份 | `sqlite3 .backup` |
| 上传文件/工作流 | 每日 | 30 天 | `restic` / `velero` |
| 应用日志 | 实时 | 30 天 | Loki / 归档到 OSS |

### 8.2 备份脚本示例

```bash
#!/usr/bin/env bash
# /opt/woagent/scripts/backup.sh
set -euo pipefail
TS=$(date +%Y%m%d-%H%M%S)
OUT=/var/backups/woagent
mkdir -p "$OUT"

# PostgreSQL
PGPASSWORD="$POSTGRES_PASSWORD" pg_dump \
  -h postgres -U woagent -d woagent \
  --format=custom --compress=9 \
  > "$OUT/woagent-pg-$TS.dump"

# 工作流与上传文件
tar czf "$OUT/woagent-data-$TS.tar.gz" -C /opt/woagent data

# 上传至 S3（可选）
aws s3 cp "$OUT/woagent-pg-$TS.dump"     "s3://$WOAGENT_BACKUP_BUCKET/db/"
aws s3 cp "$OUT/woagent-data-$TS.tar.gz" "s3://$WOAGENT_BACKUP_BUCKET/data/"

# 清理 30 天前的本地文件
find "$OUT" -type f -mtime +30 -delete
```

### 8.3 恢复流程

```bash
# 1) 恢复 PostgreSQL
pg_restore -h postgres -U woagent -d woagent --clean --if-exists \
  /var/backups/woagent/woagent-pg-20260612-020000.dump

# 2) 恢复数据目录
sudo systemctl stop woagent
sudo rm -rf /opt/woagent/data
sudo tar xzf /var/backups/woagent/woagent-data-20260612-020000.tar.gz -C /opt/woagent
sudo systemctl start woagent

# 3) 验证
curl http://localhost:8080/api/health
```

---

## 9. 高可用设计

| 维度 | 措施 |
| --- | --- |
| 应用无状态 | WoAgent Pod 全部无状态；`emptyDir` 存日志，**不依赖本地卷** |
| 反向代理 | K8s Service (ClusterIP) + Ingress (nginx) 终结 TLS、限流 |
| 多副本 | 至少 3 副本 + 跨可用区反亲和（`topology.kubernetes.io/zone`） |
| 滚动更新 | `maxSurge=1, maxUnavailable=0`，配合 `readinessProbe` 实现零停机 |
| 数据库 | PostgreSQL 集群（Patroni / 云托管）+ WAL 归档 + PITR |
| 缓存 | Redis Cluster（可选，用于热点限流 / 会话） |
| 配置中心 | Apollo / Nacos / K8s ConfigMap（视团队技术栈） |
| 故障隔离 | 不同 Agent 类型部署到不同 Pod，通过 Swagger 网关聚合 |
| 灾备 | 跨 Region PostgreSQL 复制（异步）+ DNS 故障切换 |

---

## 10. 性能调优参数

### 10.1 JVM

```bash
JAVA_TOOL_OPTIONS="-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError \
                   -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp/woagent-oom.hprof \
                   -Djava.security.egd=file:/dev/./urandom"
```

### 10.2 Reactor Netty

```yaml
spring:
  codec:
    max-in-memory-size: 16MB
woagent:
  netty:
    worker-threads: 32
    io-ratio: 50
```

### 10.3 HikariCP

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 30
      minimum-idle: 5
      connection-timeout: 5000
      idle-timeout: 600000
      max-lifetime: 1800000
      pool-name: woagent-pool
```

### 10.4 LLM 客户端

- 连接池：`webclient.max-in-memory-size=16MB`、调整 `connectionProvider` 复用
- 限流：默认 20 req/min/服务，按业务峰值 × 2 调整

---

## 11. 安全加固清单

| 项 | 状态 | 建议 |
| --- | --- | --- |
| HTTPS | 必选 | 全部流量走 TLS；禁用 HTTP 明文 |
| JWT 密钥 | 必选 | ≥ 48 字节随机；定期轮换；不提交 Git |
| 加密密钥 | 必选 | AES-256 Base64；由 KMS 注入 |
| 限流 | 必选 | 网关层 + 应用层双重 |
| CORS | 必选 | 仅放行可信域名 |
| CSRF | 推荐 | 浏览器场景开启 |
| 输入校验 | 必选 | `woagent.security.input-validation.max-input-length=10000` |
| 敏感日志脱敏 | 必选 | 自定义 Logback `LogFilter` 过滤 token / apiKey |
| 镜像签名 | 推荐 | `cosign verify` |
| 容器非 root | 必选 | USER 65532 |
| 只读根文件系统 | 推荐 | `securityContext.readOnlyRootFilesystem: true` |
| NetworkPolicy | 必选 | 仅允许 Ingress 与 DB 子网 |
| 漏洞扫描 | 推荐 | Trivy / Grype 在 CI 阻断 HIGH 漏洞 |
| 审计 | 必选 | `audit_log` 表 + 实时同步到 SIEM |

---

## 12. 故障转移与灾备

### 12.1 区域级故障

1. DNS TTL ≤ 60 s
2. 主备 Region 间通过 PostgreSQL 异步复制
3. 切换时执行：
   ```bash
   kubectl -n woagent scale deploy/woagent --replicas=0
   kubectl -n woagent scale deploy/woagent --replicas=3
   # 在主备库之间执行 pg promote
   ```
4. 通过蓝绿 / Argo Rollouts 实现版本级回滚

### 12.2 数据损坏

1. 立即切换到上一份 PITR 备份
2. 启用只读模式：`woagent.system.maintenance=true`
3. 启动诊断 Pod 抓取 heap dump + thread dump

### 12.3 LLM 厂商故障

- 多供应商路由：`woagent.llm.fallback.providers=[deepseek,openai,moka]`
- 熔断：`Resilience4j` CircuitBreaker 阈值默认 50% 失败率，30 s 半开

---

## 13. 升级与回滚

```bash
# 升级
kubectl -n woagent set image deploy/woagent woagent=weiransoft/woagent:1.0.1
kubectl -n woagent rollout status deploy/woagent

# 回滚
kubectl -n woagent rollout undo deploy/woagent
kubectl -n woagent rollout history deploy/woagent
```

数据库 schema 变更在升级前必须做兼容性评估：
- **新增列**：向后兼容，可平滑升级
- **删除列**：需双写期 ≥ 7 天
- **修改列类型**：必须使用扩展字段 + 数据迁移脚本

---

## 14. 附录：检查清单

- [ ] `JWT_SECRET` 长度 ≥ 48 字节
- [ ] `WOAGENT_SECURITY_ENCRYPTION_KEY` 长度 = 32 字节 Base64
- [ ] 数据库密码、API Key 通过 Secret 注入
- [ ] Ingress 启用 TLS、HTTP 自动 308 → HTTPS
- [ ] Prometheus + Grafana 已配置告警与值班
- [ ] PostgreSQL 已开启 PITR / WAL 归档
- [ ] 备份脚本在 7 天内至少成功执行一次
- [ ] HPA 上限 ≥ 历史峰值 × 1.5
- [ ] Pod 反亲和跨节点 / 跨可用区
- [ ] NetworkPolicy 默认拒绝，仅放行必要源
- [ ] 镜像已通过 Trivy 扫描且无 HIGH 漏洞
- [ ] 资源 limit 已设置（防 OOM 影响邻居）
