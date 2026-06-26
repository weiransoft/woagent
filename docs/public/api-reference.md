# WoAgent API 参考手册

> 版本：1.0.0  ·  适用代码基线：WoAgent 2026.06（Spring Boot 3.3.4 / Java 21 LTS / Project Reactor / Spring AI 1.0.0-M5）
>
> 本文档面向 **集成开发者**，描述 WoAgent 对外暴露的全部 HTTP / WebSocket / SSE 端点、错误模型、认证机制、限流策略与多语言 SDK 最小示例。所有示例均在 Linux 与 macOS 下可执行。

---

## 1. 概述

WoAgent 是一套多智能体（Agent）+ 群组协作（Swarm）+ 工作流（Workflow）执行平台。HTTP 层基于 Spring WebFlux（Reactor Netty）实现，所有非 SSE/WS 端点默认返回 `application/json;charset=UTF-8`。

| 基础项 | 值 |
| --- | --- |
| Base URL（开发） | `http://localhost:8080` |
| Base URL（生产） | 通过反向代理或 K8s Ingress 暴露，根路径由部署决定 |
| 默认端口 | `8080`（可通过 `server.port` 覆盖） |
| 内容类型 | `application/json;charset=UTF-8` |
| 字符编码 | UTF-8（请求/响应均强制） |
| 时间格式 | ISO-8601（例 `2026-06-12T10:00:00Z`） |
| 全局前缀 | `/api` |
| 健康检查 | `GET /api/health` |
| 指标端点 | `GET /actuator/prometheus`（需开启 Actuator） |

### 1.1 资源路径约定

| 前缀 | 模块 | 主要职责 |
| --- | --- | --- |
| `/api/auth` | 认证 | 登录、注册、刷新、登出、Pairing |
| `/api/agents` | 智能体 | 智能体的 CRUD、启停、执行 |
| `/api/swarms` | 群组 | 群组管理、消息、投票、子代理 |
| `/api/workflows` | 工作流 | 工作流定义、执行、模板 |
| `/api/llm` | LLM 服务 | 提供商、模型、单轮/多轮/流式对话、Token 计数 |
| `/api/tools` | 工具市场 | 工具注册、调用 |
| `/api/skills` | 技能 | 技能搜索、安装、启用、执行、统计 |
| `/api/health` | 健康检查 | 系统与依赖健康 |
| `/actuator/*` | 治理 | 健康、指标、Prometheus、Info |

### 1.2 通用响应格式

所有非流式响应统一包装在 `com.weiransoft.woagent.common.models.Response<T>` 中：

```json
{
  "code": "200",
  "message": "success",
  "data": { /* 业务负载，可为对象/数组/字符串/布尔/null */ }
}
```

| 字段 | 类型 | 含义 |
| --- | --- | --- |
| `code` | String | 业务码；`"200"` 表示成功，其他值表示业务失败或系统错误 |
| `message` | String | 人类可读描述，可直接展示给最终用户 |
| `data` | 任意 | 业务负载；失败时为 `null` |

> 业务级错误码采用 `1000~12000` 区间，与 HTTP 状态码互补；客户端应同时判断 HTTP 状态（网络层）与 `code`（业务层）。

---

## 2. 认证

WoAgent 支持 **三种** 鉴权方式，可在不同端点混合使用。

### 2.1 JWT 认证

登录成功后获取访问令牌，**所有受保护端点**必须在请求头携带：

```http
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

- 算法：HS256
- 默认有效期：86400 秒（可通过 `jwt.expiration` 调整）
- 签发密钥：必须从 `JWT_SECRET` 环境变量注入（详见 `configuration.md`）
- 刷新机制：`POST /api/auth/refresh`

### 2.2 Pairing Token（设备配对码）

CLI 客户端首次接入 web 端时使用 6 位短码配对：

1. CLI 调用 `POST /api/auth/pairing-code` 申请短码
2. 用户在 web 端输入短码完成绑定
3. CLI 轮询 `GET /api/auth/pairing-status?code=XXXXXX` 直至 `status=APPROVED`
4. 绑定成功后获得 `accessToken` 与 `refreshToken`

### 2.3 API Key（机器对机器）

集成方（CI、自动化任务）可申请长期 API Key：

```http
X-API-Key: wg_live_5f8a3b2c1d9e0f4a6b7c8d9e0f1a2b3c
```

API Key 由 `woagent.security.api-key.*` 配置管理，启用自动轮询与健康检查。

---

## 3. 错误码

### 3.1 HTTP 状态码约定

| 状态码 | 场景 | 客户端建议 |
| --- | --- | --- |
| 200 | 业务成功 | 读取 `data` |
| 400 | 请求体/参数校验失败 | 检查参数与 `message` |
| 401 | 未认证或 Token 失效 | 刷新 Token 或重新登录 |
| 403 | 权限不足（角色缺失） | 联系管理员授予权限 |
| 404 | 资源不存在 | 核对资源 ID |
| 409 | 资源冲突（如重复创建） | 更换 ID 或合并资源 |
| 429 | 触发限流 | 按 `Retry-After` 退避 |
| 500 | 系统内部错误 | 重试或联系运维 |
| 503 | 依赖不可用 | 等待服务恢复 |

### 3.2 业务错误码（`code` 字段）

完整枚举见 `woagent-common/src/main/java/com/weiransoft/woagent/common/exceptions/ErrorCode.java`：

| 区间 | 类别 | 典型码值 |
| --- | --- | --- |
| 1000-1999 | 通用 | `1000` 成功、`1001` 未知错误、`1002` 参数无效、`1003` 缺少参数、`1004` 格式错误 |
| 2000-2999 | 认证授权 | `2000` 未授权、`2001` Token 无效、`2002` Token 过期、`2003` 账号或密码错误、`2004` 用户不存在、`2005` 权限不足 |
| 3000-3999 | 任务 | `3000` 任务不存在、`3001` 任务已存在、`3004` 任务执行失败 |
| 4000-4999 | 工作流 | `4000` 工作流不存在、`4002` 执行失败、`4004` 模板不存在 |
| 5000-5999 | 审批 | `5000` 审批不存在、`5001` 已通过、`5002` 已拒绝、`5003` 已过期 |
| 6000-6999 | 工具 | `6000` 工具不存在、`6001` 工具执行失败、`6002` 工具超时、`6003` 工具权限不足 |
| 7000-7999 | 记忆 | `7000` 记忆不存在、`7001` 记忆存储失败 |
| 8000-8999 | 智能体 | `8000` 智能体不存在、`8001` 已存在、`8002` 执行失败 |
| 9000-9999 | 群组 | `9000` 群组不存在、`9001` 已存在、`9002/9003` 成员关系不存在/已存在 |
| 10000-10999 | 数据库 | `10000` 数据库错误、`10001` 连接错误、`10002~10004` 查询/更新/删除错误 |
| 11000-11999 | 外部服务 | `11000` 外部服务错误、`11001` LLM 服务错误、`11002` LLM 超时、`11003` LLM 不可用 |
| 12000-12999 | 系统 | `12000` 系统错误、`12001` 系统繁忙、`12002` 系统维护中 |

### 3.3 错误响应示例

```json
{
  "code": "8000",
  "message": "智能体不存在: agent-42",
  "data": null
}
```

---

## 4. 核心端点

> **示例约定**：所有示例中的 `{TOKEN}` 为合法 JWT；`{BASE}` 默认 `http://localhost:8080`。

### 4.1 认证模块

#### 4.1.1 用户登录

`POST /api/auth/login`

```bash
curl -X POST "{BASE}/api/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Admin@2026"}'
```

```java
// Java 17+ HttpClient
var client = java.net.http.HttpClient.newHttpClient();
var req = java.net.http.HttpRequest.newBuilder()
    .uri(java.net.URI.create("http://localhost:8080/api/auth/login"))
    .header("Content-Type", "application/json")
    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(
        "{\"username\":\"admin\",\"password\":\"Admin@2026\"}"))
    .build();
var resp = client.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
System.out.println(resp.body());
```

```python
import requests
r = requests.post("http://localhost:8080/api/auth/login",
                  json={"username": "admin", "password": "Admin@2026"})
print(r.json())  # {"code":"200","message":"success","data":{"token":"...","expiresAt":"..."}}
```

#### 4.1.2 刷新 Token

`POST /api/auth/refresh`，Body: `{"token":"<old-jwt>"}`

### 4.2 Agent 模块

#### 4.2.1 列出所有智能体

`GET /api/agents`

```bash
curl -X GET "{BASE}/api/agents" \
  -H "Authorization: Bearer {TOKEN}"
```

```java
// 使用 Reactor Netty WebClient（推荐）
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

WebClient client = WebClient.builder()
    .baseUrl("http://localhost:8080")
    .defaultHeader("Authorization", "Bearer " + TOKEN)
    .build();
Mono<Map> agents = client.get().uri("/api/agents").retrieve().bodyToMono(Map.class);
agents.subscribe(System.out::println);
```

```python
import requests
r = requests.get("http://localhost:8080/api/agents",
                 headers={"Authorization": f"Bearer {TOKEN}"})
print(r.json()["data"])
```

#### 4.2.2 创建智能体

`POST /api/agents`（*注：当前实现推荐先在数据库初始化内置模板；外部创建端点规划中，下方为规范草案*）

```bash
curl -X POST "{BASE}/api/agents" \
  -H "Authorization: Bearer {TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
        "agentId": "agent-1001",
        "name": "数据分析代理",
        "description": "用于销售趋势分析",
        "config": {"model": "deepseek-v4-flash", "temperature": 0.2}
      }'
```

```java
import java.net.http.*;
var body = """
{"agentId":"agent-1001","name":"数据分析代理",
 "description":"用于销售趋势分析",
 "config":{"model":"deepseek-v4-flash","temperature":0.2}}""";
var req = HttpRequest.newBuilder(URI.create("http://localhost:8080/api/agents"))
    .header("Authorization", "Bearer " + TOKEN)
    .header("Content-Type", "application/json")
    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
System.out.println(HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString()).body());
```

```python
import requests
r = requests.post("http://localhost:8080/api/agents",
    headers={"Authorization": f"Bearer {TOKEN}"},
    json={"agentId":"agent-1001","name":"数据分析代理",
          "description":"用于销售趋势分析",
          "config":{"model":"deepseek-v4-flash","temperature":0.2}})
print(r.json())
```

#### 4.2.3 执行智能体任务

`POST /api/agents/{agentId}/execute?swarmId={swarmId}`

```bash
curl -X POST "{BASE}/api/agents/agent-1001/execute?swarmId=swarm-dev" \
  -H "Authorization: Bearer {TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
        "taskId": "task-2026-06-12-001",
        "taskType": "ANALYSIS",
        "taskName": "销售趋势分析",
        "taskDescription": "分析最近 30 天销售数据趋势",
        "taskData": {"dataSource": "sales_2026_q2.csv", "analysisType": "trend"},
        "taskMetadata": {"priority": "HIGH"}
      }'
```

```java
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.util.Map;

WebClient client = WebClient.builder()
    .baseUrl("http://localhost:8080")
    .defaultHeader("Authorization", "Bearer " + TOKEN).build();

Map<String,Object> task = Map.of(
    "taskId", "task-2026-06-12-001",
    "taskType", "ANALYSIS",
    "taskName", "销售趋势分析",
    "taskDescription", "分析最近 30 天销售数据趋势",
    "taskData", Map.of("dataSource","sales_2026_q2.csv","analysisType","trend"),
    "taskMetadata", Map.of("priority","HIGH")
);
Mono<Map> resp = client.post().uri("/api/agents/{id}/execute?swarmId=swarm-dev","agent-1001")
    .bodyValue(task).retrieve().bodyToMono(Map.class);
resp.subscribe(System.out::println);
```

```python
import requests
r = requests.post(
    "http://localhost:8080/api/agents/agent-1001/execute",
    params={"swarmId": "swarm-dev"},
    headers={"Authorization": f"Bearer {TOKEN}"},
    json={
        "taskId":"task-2026-06-12-001","taskType":"ANALYSIS",
        "taskName":"销售趋势分析","taskDescription":"分析最近 30 天销售数据趋势",
        "taskData":{"dataSource":"sales_2026_q2.csv","analysisType":"trend"},
        "taskMetadata":{"priority":"HIGH"}
    })
print(r.json())
```

#### 4.2.4 智能体生命周期

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| `GET` | `/api/agents/{agentId}` | 获取详情 |
| `POST` | `/api/agents/{agentId}/start` | 启动 |
| `POST` | `/api/agents/{agentId}/stop` | 停止 |
| `POST` | `/api/agents/{agentId}/restart` | 重启 |

### 4.3 Workflow 模块

#### 4.3.1 列出工作流

`GET /api/workflows`

```bash
curl -X GET "{BASE}/api/workflows" -H "Authorization: Bearer {TOKEN}"
```

```java
import org.springframework.web.reactive.function.client.WebClient;
WebClient.create("http://localhost:8080")
    .get().uri("/api/workflows")
    .header("Authorization", "Bearer " + TOKEN)
    .retrieve().bodyToMono(String.class)
    .subscribe(System.out::println);
```

```python
import requests; print(requests.get(
    "http://localhost:8080/api/workflows",
    headers={"Authorization": f"Bearer {TOKEN}"}).json())
```

#### 4.3.2 创建工作流

`POST /api/workflows?workflowId=wf-001&name=数据处理&description=示例`

```bash
curl -X POST "{BASE}/api/workflows?workflowId=wf-001&name=%E6%95%B0%E6%8D%AE%E5%A4%84%E7%90%86&description=demo" \
  -H "Authorization: Bearer {TOKEN}"
```

```java
import java.net.http.*;
var uri = "http://localhost:8080/api/workflows?workflowId=wf-001&name=数据处理&description=demo";
var req = HttpRequest.newBuilder(URI.create(uri))
    .header("Authorization","Bearer "+TOKEN).POST(HttpRequest.BodyPublishers.noBody()).build();
System.out.println(HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString()).body());
```

```python
import requests
r = requests.post(
    "http://localhost:8080/api/workflows",
    params={"workflowId":"wf-001","name":"数据处理","description":"demo"},
    headers={"Authorization": f"Bearer {TOKEN}"})
print(r.json())
```

#### 4.3.3 从模板创建工作流

`POST /api/workflows/from-template?templateId=task_processing&workflowId=wf-002`，Body: 模板参数 Map。

#### 4.3.4 执行 / 停止

- `POST /api/workflows/{workflowId}/execute`，Body: 执行上下文
- `POST /api/workflows/stop?executionId=exec-...`

### 4.4 Swarm 模块

#### 4.4.1 列出群组

`GET /api/swarms`

```bash
curl -X GET "{BASE}/api/swarms" -H "Authorization: Bearer {TOKEN}"
```

```java
WebClient.create("http://localhost:8080").get().uri("/api/swarms")
    .header("Authorization","Bearer "+TOKEN)
    .retrieve().bodyToFlux(Map.class).subscribe(System.out::println);
```

```python
import requests
r = requests.get("http://localhost:8080/api/swarms",
    headers={"Authorization":f"Bearer {TOKEN}"}); print(r.json())
```

#### 4.4.2 在群组中发起对话（chat）

`POST /api/swarms/{swarmId}/chat` — 注：内部由 `/api/swarms/{swarmId}/messages` 触发并广播，可结合 SSE `/sse/swarms/{swarmId}` 订阅消息流。

```bash
curl -X POST "{BASE}/api/swarms/swarm-100/messages" \
  -H "Authorization: Bearer {TOKEN}" -H "Content-Type: application/json" \
  -d '{"senderId":"agent-1","senderName":"设计代理","content":"完成原型 v2","agentRole":"designer"}'
```

```java
import org.springframework.web.reactive.function.client.WebClient;
import java.util.Map;
WebClient.create("http://localhost:8080").post()
    .uri("/api/swarms/{id}/messages","swarm-100")
    .header("Authorization","Bearer "+TOKEN)
    .bodyValue(Map.of(
        "senderId","agent-1","senderName","设计代理",
        "content","完成原型 v2","agentRole","designer"))
    .retrieve().bodyToMono(String.class).subscribe(System.out::println);
```

```python
import requests
r = requests.post("http://localhost:8080/api/swarms/swarm-100/messages",
    headers={"Authorization":f"Bearer {TOKEN}"},
    json={"senderId":"agent-1","senderName":"设计代理",
          "content":"完成原型 v2","agentRole":"designer"})
print(r.json())
```

其他 Swarm 端点：`POST /api/swarms`（创建）、`PUT /api/swarms/{id}`、`DELETE /api/swarms/{id}`、`POST /api/swarms/{id}/agents`、`DELETE /api/swarms/{id}/agents/{agentId}`、`POST /api/swarms/{id}/votes`、`POST /api/swarms/votes/{sessionId}`、`GET /api/swarms/votes/{sessionId}`、`POST /api/swarms/subagents`、`GET /api/swarms/subagents/{runId}`、`DELETE /api/swarms/subagents/{runId}`。

### 4.5 LLM 模块

#### 4.5.1 列出模型提供商

`GET /api/llm/services`（文档约定的 `/api/llm/providers` 等价端点）

```bash
curl -X GET "{BASE}/api/llm/services" -H "Authorization: Bearer {TOKEN}"
```

```java
WebClient.create("http://localhost:8080").get().uri("/api/llm/services")
    .header("Authorization","Bearer "+TOKEN)
    .retrieve().bodyToMono(String.class).subscribe(System.out::println);
```

```python
import requests
print(requests.get("http://localhost:8080/api/llm/services",
      headers={"Authorization":f"Bearer {TOKEN}"}).json())
```

#### 4.5.2 单轮对话

`POST /api/llm/services/{serviceName}/chat`，Body: `{"systemPrompt":"...","userMessage":"..."}`

```bash
curl -X POST "{BASE}/api/llm/services/deepseek/chat" \
  -H "Authorization: Bearer {TOKEN}" -H "Content-Type: application/json" \
  -d '{"systemPrompt":"You are a helpful assistant.","userMessage":"用一句话介绍 Spring AI。"}'
```

```java
import org.springframework.web.reactive.function.client.WebClient;
import java.util.Map;
WebClient.create("http://localhost:8080").post()
    .uri("/api/llm/services/{s}/chat","deepseek")
    .header("Authorization","Bearer "+TOKEN)
    .bodyValue(Map.of("systemPrompt","You are a helpful assistant.",
                      "userMessage","用一句话介绍 Spring AI。"))
    .retrieve().bodyToMono(String.class).subscribe(System.out::println);
```

```python
import requests
r = requests.post("http://localhost:8080/api/llm/services/deepseek/chat",
    headers={"Authorization":f"Bearer {TOKEN}"},
    json={"systemPrompt":"You are a helpful assistant.",
          "userMessage":"用一句话介绍 Spring AI。"})
print(r.json())
```

#### 4.5.3 流式对话（SSE）

`POST /api/llm/services/{serviceName}/chat/stream`，响应 `text/event-stream` 逐 token 推送。

```bash
curl -N -X POST "{BASE}/api/llm/services/deepseek/chat/stream" \
  -H "Authorization: Bearer {TOKEN}" -H "Content-Type: application/json" \
  -d '{"systemPrompt":"","userMessage":"写一首关于 2026 春天的五言绝句。"}'
```

```java
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
WebClient.create("http://localhost:8080").post()
    .uri("/api/llm/services/{s}/chat/stream","deepseek")
    .header("Authorization","Bearer "+TOKEN)
    .contentType(MediaType.APPLICATION_JSON)
    .bodyValue("{\"userMessage\":\"写一首关于 2026 春天的五言绝句。\"}")
    .retrieve().bodyToFlux(String.class)
    .doOnNext(System.out::print).blockLast();
```

```python
import requests
with requests.post(
    "http://localhost:8080/api/llm/services/deepseek/chat/stream",
    headers={"Authorization":f"Bearer {TOKEN}"},
    json={"userMessage":"写一首关于 2026 春天的五言绝句。"},
    stream=True) as r:
    for chunk in r.iter_content(chunk_size=None, decode_unicode=True):
        print(chunk, end="", flush=True)
```

### 4.6 Tool 模块

#### 4.6.1 列出已注册工具

`GET /api/tools`

```bash
curl -X GET "{BASE}/api/tools" -H "Authorization: Bearer {TOKEN}"
```

#### 4.6.2 调用工具

`POST /api/tools/execute`，Body: `{"name":"web-search","arguments":{"query":"Spring AI 1.0 release notes"}}`

```bash
curl -X POST "{BASE}/api/tools/execute" \
  -H "Authorization: Bearer {TOKEN}" -H "Content-Type: application/json" \
  -d '{"name":"web-search","arguments":{"query":"Spring AI 1.0 release notes"}}'
```

```java
import org.springframework.web.reactive.function.client.WebClient;
import java.util.Map;
WebClient.create("http://localhost:8080").post().uri("/api/tools/execute")
    .header("Authorization","Bearer "+TOKEN)
    .bodyValue(Map.of("name","web-search",
                      "arguments",Map.of("query","Spring AI 1.0 release notes")))
    .retrieve().bodyToMono(String.class).subscribe(System.out::println);
```

```python
import requests
r = requests.post("http://localhost:8080/api/tools/execute",
    headers={"Authorization":f"Bearer {TOKEN}"},
    json={"name":"web-search",
          "arguments":{"query":"Spring AI 1.0 release notes"}})
print(r.json())
```

### 4.7 Skill 模块

#### 4.7.1 搜索 / 列出技能

`GET /api/skills/search?query=web&limit=10` 与 `GET /api/skills?limit=20`

```bash
curl -X GET "{BASE}/api/skills/search?query=web&limit=10" -H "Authorization: Bearer {TOKEN}"
```

#### 4.7.2 安装技能

`POST /api/skills/install`，Body: `{"skillId":"web-search","version":"1.0.0","userId":"admin"}`

```bash
curl -X POST "{BASE}/api/skills/install" \
  -H "Authorization: Bearer {TOKEN}" -H "Content-Type: application/json" \
  -d '{"skillId":"web-search","version":"1.0.0","userId":"admin"}'
```

```java
WebClient.create("http://localhost:8080").post().uri("/api/skills/install")
    .header("Authorization","Bearer "+TOKEN)
    .bodyValue("{\"skillId\":\"web-search\",\"version\":\"1.0.0\",\"userId\":\"admin\"}")
    .retrieve().bodyToMono(String.class).subscribe(System.out::println);
```

```python
import requests
r = requests.post("http://localhost:8080/api/skills/install",
    headers={"Authorization":f"Bearer {TOKEN}"},
    json={"skillId":"web-search","version":"1.0.0","userId":"admin"})
print(r.json())
```

#### 4.7.3 启用 / 禁用 / 执行 / 卸载

- `POST /api/skills/{skillId}/enable`
- `POST /api/skills/{skillId}/disable`
- `POST /api/skills/execute`，Body: `{"skillName":"web-search","arguments":{"query":"..."}}`
- `DELETE /api/skills/{skillId}/uninstall`

---

## 5. WebSocket 端点

> 端点：`/ws/agents`、`/ws/swarms`、`/ws/boss`
>
> 子协议：`json.protocol.v1`，鉴权通过 query 参数 `?token=<jwt>` 或握手时 `Sec-WebSocket-Protocol` 头注入 JWT。

### 5.1 智能体事件流：`/ws/agents`

监听 `task.started`、`task.completed`、`agent.status.changed` 等事件。

```bash
# 使用 websocat（Linux/macOS 通用）
websocat "ws://localhost:8080/ws/agents?token=${TOKEN}"
# 服务器将持续推送：
# {"type":"task.started","taskId":"...","agentId":"...","ts":"2026-06-12T10:00:00Z"}
```

```java
// Spring WebFlux WebSocketClient
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;
import reactor.core.publisher.Flux;
import java.net.URI;
var client = new ReactorNettyWebSocketClient();
client.execute(URI.create("ws://localhost:8080/ws/agents?token=" + TOKEN),
    session -> session.receive()
                     .map(WebSocketMessage::getPayloadAsText)
                     .doOnNext(System.out::println)
                     .then()).block();
```

```python
# Python websockets>=11
import asyncio, websockets, json
async def main():
    async with websockets.connect(f"ws://localhost:8080/ws/agents?token={TOKEN}") as ws:
        async for msg in ws:
            print(json.loads(msg))
asyncio.run(main())
```

### 5.2 群组消息流：`/ws/swarms/{swarmId}`

订阅指定群组的实时消息、投票事件、子代理产出。

```bash
websocat "ws://localhost:8080/ws/swarms/swarm-100?token=${TOKEN}"
```

### 5.3 BOSS 通道：`/ws/boss`

用于 CLI 客户端接收审批/提问事件；详见 `application-boss-communication.yml`。

---

## 6. SSE 端点

服务端推送（Server-Sent Events）基于 `Flux<String>`，默认以 `text/event-stream` 协议流式返回。

| 路径 | 用途 | 主要事件 |
| --- | --- | --- |
| `GET /sse/chat` | LLM 多轮对话 | `token`、`done`、`error` |
| `GET /sse/tasks` | 任务进度 | `progress`、`completed`、`failed` |
| `GET /sse/swarms/{swarmId}` | 群组消息 | `message`、`vote`、`subagent` |

```bash
curl -N "{BASE}/sse/tasks?token={TOKEN}"
# event: progress
# data: {"taskId":"task-001","percent":42}
# event: completed
# data: {"taskId":"task-001","output":"..."}
```

```java
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
Flux<String> stream = WebClient.create("http://localhost:8080")
    .get().uri("/sse/tasks?token={t}", TOKEN)
    .retrieve().bodyToFlux(String.class);
stream.doOnNext(System.out::println).blockLast();
```

```python
import requests
with requests.get("http://localhost:8080/sse/tasks",
                  params={"token":TOKEN}, stream=True) as r:
    for line in r.iter_lines(decode_unicode=True):
        if line: print(line)
```

---

## 7. 限流策略

WoAgent 通过**应用层 + 网关层**两层限流协同防护，应用层实现位于 `woagent-core/security/RateLimiter`，网关层由反向代理（NGINX / Envoy / APISIX）实现。

| 维度 | 限流键 | 默认阈值 | 配置项 | 触发响应 |
| --- | --- | --- | --- | --- |
| 全局 RPS | IP | 600 req/s | `woagent.security.rate-limit.requests-per-second` | 429 + `Retry-After` |
| 每分钟 | 用户/JWT | 60 req/min | `woagent.security.rate-limit.requests-per-minute` | 429 |
| 每小时 | 用户/JWT | 1000 req/h | `woagent.security.rate-limit.requests-per-hour` | 429 |
| LLM 调用 | 用户/服务 | 20 req/min | `woagent.llm.rate-limit.*` | 429 + 业务码 `11001` |
| 工具执行 | 工具名 | 100 req/min | `woagent.tools.rate-limit.*` | 429 + 业务码 `6001` |

退避策略：客户端收到 429 后，应等待 `Retry-After`（秒）后重试；指数退避仅作为兜底。

---

## 8. SDK 客户端最小示例

> 这些示例可直接拷贝进集成项目，**不依赖任何内部包**。

### 8.1 Java 17+（JDK 原生 `HttpClient`）

```java
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * WoAgent Java 最小客户端（零外部依赖）
 * 适用于任意 Spring/Javalin/Quarkus 集成
 */
public final class WoAgentClient {
    private final String baseUrl;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json = new ObjectMapper();

    public WoAgentClient(String baseUrl, String token) {
        this.baseUrl = baseUrl; this.token = token;
    }

    public JsonNode get(String path) throws Exception {
        var req = HttpRequest.newBuilder(URI.create(baseUrl + path))
            .header("Authorization", "Bearer " + token)
            .header("Accept", "application/json").GET().build();
        return json.readTree(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
    }

    public JsonNode post(String path, Object body) throws Exception {
        var payload = json.writeValueAsString(body);
        var req = HttpRequest.newBuilder(URI.create(baseUrl + path))
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
        return json.readTree(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
    }

    public static void main(String[] args) throws Exception {
        var client = new WoAgentClient("http://localhost:8080", System.getenv("WOAGENT_TOKEN"));
        System.out.println(client.get("/api/agents"));
        System.out.println(client.post("/api/llm/services/deepseek/chat",
            java.util.Map.of("userMessage", "Hello WoAgent")));
    }
}
```

### 8.2 Python（httpx / requests）

```python
"""WoAgent Python 最小客户端（仅依赖 requests）"""
import os, requests

class WoAgentClient:
    def __init__(self, base_url: str, token: str):
        self.base_url = base_url.rstrip("/")
        self.session = requests.Session()
        self.session.headers.update({
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json",
        })

    def get(self, path: str):
        r = self.session.get(f"{self.base_url}{path}")
        r.raise_for_status(); return r.json()

    def post(self, path: str, payload: dict | None = None):
        r = self.session.post(f"{self.base_url}{path}", json=payload or {})
        r.raise_for_status(); return r.json()

if __name__ == "__main__":
    cli = WoAgentClient("http://localhost:8080", os.environ["WOAGENT_TOKEN"])
    print(cli.get("/api/agents"))
    print(cli.post("/api/llm/services/deepseek/chat",
                   {"userMessage": "Hello WoAgent"}))
```

### 8.3 TypeScript（fetch + EventSource）

```typescript
/**
 * WoAgent TypeScript 最小客户端
 * 可在 Node 20+ 与现代浏览器中直接运行（fetch / EventSource 为 Web 平台标准）。
 */
export class WoAgentClient {
  constructor(private baseUrl: string, private token: string) {}

  private headers(extra: Record<string, string> = {}): Record<string, string> {
    return { Authorization: `Bearer ${this.token}`, "Content-Type": "application/json", ...extra };
  }

  async get<T = unknown>(path: string): Promise<T> {
    const r = await fetch(`${this.baseUrl}${path}`, { headers: this.headers() });
    if (!r.ok) throw new Error(`GET ${path} -> ${r.status}`);
    return r.json() as Promise<T>;
  }

  async post<T = unknown>(path: string, body?: unknown): Promise<T> {
    const r = await fetch(`${this.baseUrl}${path}`, {
      method: "POST", headers: this.headers(),
      body: body ? JSON.stringify(body) : undefined,
    });
    if (!r.ok) throw new Error(`POST ${path} -> ${r.status}`);
    return r.json() as Promise<T>;
  }

  /** 订阅 SSE 流，回调逐行解析后的 data 字段。 */
  streamSse(path: string, onMessage: (data: string) => void): EventSource {
    const es = new EventSource(`${this.baseUrl}${path}?token=${this.token}`);
    es.onmessage = (e) => onMessage(e.data);
    return es;
  }
}

// 用法：
// const c = new WoAgentClient("http://localhost:8080", process.env.WOAGENT_TOKEN!);
// await c.get("/api/agents");
// await c.post("/api/llm/services/deepseek/chat", { userMessage: "Hello WoAgent" });
// c.streamSse("/sse/tasks", console.log);
```

---

## 9. 附录：调用约定速查

| 关注点 | 约定 |
| --- | --- |
| 时间字段 | ISO-8601 UTC（如 `2026-06-12T10:00:00Z`） |
| 枚举值 | 全部以**大写字符串**给出（`RUNNING`/`STOPPED`/`COMPLETED`） |
| 分页 | 暂无统一分页字段，列表端点直接返回集合；客户端按需自实现分页 |
| 幂等键 | 创建类请求支持 `Idempotency-Key` 头（可选，TTL=10min） |
| TraceID | 响应头 `X-WoAgent-Trace-Id`；可用于跨服务日志关联 |
| 版本协商 | 请求头 `Accept: application/vnd.woagent.v1+json`（非强制） |

如需在内部模块（如 woagent-bom、woagent-core、woagent-business）层面进行集成，**请优先引入 `woagent-interface` 模块**而非直接拼接 HTTP 调用，以便复用 Reactive 类型契约与限流上下文。
