# WoAgent 监控栈部署指南

## 架构

```
WoAgent App
   ↓ /actuator/prometheus
Prometheus (抓取)
   ↓
Grafana (可视化)
   ↓
AlertManager (告警)
```

## 快速启动（Docker Compose）

```yaml
version: '3.8'
services:
  prometheus:
    image: prom/prometheus:latest
    container_name: woagent-prometheus
    ports:
      - "9090:9090"
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
      - ./alerts.yml:/etc/prometheus/alerts.yml
    command:
      - '--config.file=/etc/prometheus/prometheus.yml'
      - '--storage.tsdb.path=/prometheus'

  grafana:
    image: grafana/grafana:latest
    container_name: woagent-grafana
    ports:
      - "3000:3000"
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=admin
    volumes:
      - grafana-storage:/var/lib/grafana
    depends_on:
      - prometheus

  alertmanager:
    image: prom/alertmanager:latest
    container_name: woagent-alertmanager
    ports:
      - "9093:9093"
    volumes:
      - ./alertmanager.yml:/etc/alertmanager/alertmanager.yml

volumes:
  grafana-storage:
```

## 启动命令

```bash
# 启动监控栈
docker-compose up -d

# 验证 Prometheus 抓取
curl http://localhost:9090/api/v1/targets

# 访问 Grafana
open http://localhost:3000
# 默认账号: admin / admin

# 导入 WoAgent Dashboard
# 1. 进入 Grafana -> Dashboards -> Import
# 2. 上传 grafana-dashboard.json
# 3. 选择 Prometheus 数据源
# 4. 完成
```

## WoAgent 应用配置

确保 `application.yml` 暴露 Prometheus 端点：

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
```

启动 WoAgent 后，验证 Prometheus 端点：

```bash
curl http://localhost:8080/actuator/prometheus
```

应看到类似以下指标：

```
# HELP woagent_llm_calls_total LLM call count
# TYPE woagent_llm_calls_total counter
woagent_llm_calls_total{provider="openai",status="success"} 1234.0
woagent_llm_calls_total{provider="deepseek",status="success"} 567.0

# HELP woagent_llm_latency_seconds LLM call latency
# TYPE woagent_llm_latency_seconds histogram
woagent_llm_latency_seconds_bucket{le="0.5"} 100.0
woagent_llm_latency_seconds_bucket{le="1.0"} 150.0
woagent_llm_latency_seconds_bucket{le="+Inf"} 200.0
```

## 告警通知

告警触发后，AlertManager 会推送通知。常见集成：

- 飞书: 通过 Webhook 机器人
- 钉钉: 通过 Webhook 机器人
- 企微: 通过 Webhook 机器人
- 邮件: SMTP 配置
- Slack: Incoming Webhook

## 关键指标说明

| 指标名 | 类型 | 说明 |
|--------|------|------|
| `woagent_llm_calls_total` | Counter | LLM 调用次数（按 provider/status 标签） |
| `woagent_llm_latency_seconds` | Histogram | LLM 调用延迟分布 |
| `woagent_llm_tokens_total` | Counter | LLM Token 使用量（按 provider 标签） |
| `woagent_active_tasks` | Gauge | 当前活跃任务数 |
| `woagent_tasks_completed_total` | Counter | 已完成任务数 |
| `woagent_tasks_failed_total` | Counter | 失败任务数 |
| `woagent_circuit_breaker_state` | Gauge | 断路器状态（0=CLOSED, 1=OPEN, 2=HALF_OPEN） |
| `woagent_circuit_breaker_rejected_total` | Counter | 熔断器拒绝调用次数 |
| `woagent_retry_attempts_total` | Counter | 重试次数 |
| `woagent_rate_limiter_rejected_total` | Counter | 限流器拒绝次数 |
| `woagent_queue_wait_seconds` | Histogram | 队列等待时间分布 |
| `woagent_execution_time_seconds` | Histogram | 任务执行时间分布 |
