# WoAgent 快速开始（5 分钟上手）

> 目标：从零开始，在 5 分钟内跑通 WoAgent CLI，并启动你的第一个智能体团队。
>
> 适用版本：WoAgent 1.0.0-SNAPSHOT（2026-06 基线）

---

## 0. 前置条件清单

| 项目 | 要求 | 检查命令 |
|------|------|----------|
| **JDK** | 21 LTS 及以上 | `java -version` |
| **Maven** | 3.9 及以上 | `mvn -version` |
| **磁盘** | 至少 5 GB 可用 | `df -h .` |
| **内存** | 至少 2 GB 可用 | `free -h`（macOS 用 `vm_stat`） |
| **LLM API Key** | 至少配置一个 Provider | 见下方配置说明 |
| **操作系统** | macOS 12+ / Ubuntu 20.04+ / Windows 11 (WSL2) | - |

> **重要**：Maven 首次构建会下载约 800 MB 依赖，请确保网络通畅（推荐使用 Aliyun 镜像，已在 `pom.xml` 中预设）。

---

## 步骤 1：环境准备

### 1.1 安装 JDK 21

**macOS**：

```bash
brew install openjdk@21
echo 'export PATH="/opt/homebrew/opt/openjdk@21/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

**Ubuntu / Debian**：

```bash
sudo apt update
sudo apt install openjdk-21-jdk -y
```

**验证**：

```bash
java -version
# openjdk version "21.x.x" ...
```

### 1.2 安装 Maven 3.9+

**macOS**：

```bash
brew install maven
```

**Ubuntu / Debian**：

```bash
sudo apt install maven -y
```

**验证**：

```bash
mvn -version
# Apache Maven 3.9.x ...
```

### 1.3 克隆代码

```bash
git clone https://github.com/WoAgent/WoAgent.git
cd WoAgent
```

---

## 步骤 2：克隆与构建

```bash
# 完整构建（首次约 5-10 分钟）
mvn clean install -DskipTests

# 或者只构建 CLI 启动所需的模块（推荐，节省时间）
mvn clean install -DskipTests -pl woagent-bom,woagent-common,woagent-core,woagent-business,woagent-interface,woagent-app,woagent-cli -am
```

构建成功后，控制台会输出 `BUILD SUCCESS`。可执行 JAR 位于：

```
woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar
```

---

## 步骤 3：配置 LLM（OpenAI / 阿里云 / Ollama 三选一）

WoAgent 的 LLM 配置在 `woagent-app/src/main/resources/application.yml`，由 `LLMServiceProperties`（`woagent-core/.../llm/LLMServiceProperties.java`）加载。

### 方案 A：OpenAI（推荐新手）

```bash
export LLM_API_KEY="sk-..."
export LLM_BASE_URL="https://api.openai.com"
export LLM_MODEL="gpt-4o"
```

### 方案 B：阿里云 DashScope（国内推荐）

```bash
export DASHSCOPE_API_KEY="sk-..."
```

编辑 `woagent-app/src/main/resources/application-cli.yml`：

```yaml
woagent:
  llm:
    default-provider: aliyun
    default-model: qwen-max
    aliyun:
      enabled: true
      api-key: ${DASHSCOPE_API_KEY}
      base-url: https://dashscope.aliyuncs.com
      default-model: qwen-max
```

### 方案 C：Ollama（完全本地，离线可用）

1. 安装 [Ollama](https://ollama.com/) 并拉取模型：

   ```bash
   ollama pull qwen2.5:7b
   ollama serve
   ```

2. 配置：

```bash
export OLLAMA_BASE_URL="http://localhost:11434"
```

编辑 `application-cli.yml`：

```yaml
woagent:
  llm:
    default-provider: ollama
    default-model: qwen2.5:7b
    ollama:
      enabled: true
      base-url: ${OLLAMA_BASE_URL}
      default-model: qwen2.5:7b
```

> 完整 Provider 列表（DeepSeek、VLLM、Zhipu、Moka 等）见 `LLMServiceProperties.java` 注释。

---

## 步骤 4：启动 CLI

### 方式一：使用启动脚本（推荐）

```bash
cd WoAgent
./scripts/woagent-start.sh            # 交互式聊天
./scripts/woagent-start.sh --verbose  # 详细日志
./scripts/woagent-start.sh --test     # 验证环境（15s 超时）
```

### 方式二：Maven 直接运行

```bash
cd woagent-app
mvn spring-boot:run -Dspring-boot.run.profiles=cli
```

### 方式三：运行打包后的 JAR

```bash
java -jar woagent-app/target/woagent-app-1.0.0-SNAPSHOT.jar --spring.profiles.active=cli
```

启动成功后，你会看到：

```
╔════════════════════════════════════════════════════════╗
║              WoAgent CLI - 对话式命令行工具            ║
║              Version: 1.0.0                            ║
╚════════════════════════════════════════════════════════╝
woagent> 
```

---

## 步骤 5：第一次对话

在 `woagent>` 提示符下直接输入自然语言：

```text
woagent> 你好，介绍一下你自己
```

观察输出（Claude 风格渲染）：

```
⏳ Clara 正在思考...
────────────────────────────────────────────
🤖 智能体: 我是 WoAgent，一个基于 Java 21 与 Spring AI 的多智能体框架……
────────────────────────────────────────────
⚡ 100% ctx | $0.0023 | 1.2s | 🤖 gpt-4o
```

### 常用命令

| 命令 | 说明 |
|------|------|
| `help` 或 `?` | 查看帮助 |
| `list agent` | 列出所有 Agent |
| `list task` | 列出所有任务 |
| `list swarm` | 列出所有 Swarm 团队 |
| `create task <title>` | 创建任务 |
| `clear` | 清屏 |
| `exit` / `quit` | 退出 CLI |

完整命令清单见 `woagent-cli/src/main/java/com/weiransoft/woagent/cli/intent/IntentRecognizer.java`。

---

## 步骤 6：创建自定义 Agent

### 通过 YAML 模板

编辑 `woagent-app/src/main/resources/agent-templates.yml`，添加：

```yaml
woagent:
  agent-templates:
    my_data_analyst:
      type: data_analyst
      role: Data Analyst
      description: 专注于数据分析与可视化的智能体
      capabilities:
        - SQL 查询
        - Python 脚本
        - 趋势分析
      available-tools:
        - file_read
        - shell
        - web_search
      constraints:
        - 严格基于数据回答，不编造
      system-prompt: |
        你是一名专业的数据分析师，擅长使用 SQL 和 Python 分析数据。
```

重启 CLI 后执行：

```text
woagent> create agent from my_data_analyst
woagent> chat agent my_data_analyst "分析 sales 表的 Q1 销售趋势"
```

### 通过 REST API

```bash
# 登录获取 Token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | jq -r .data.accessToken)

# 创建 Agent
curl -X POST http://localhost:8080/api/agents \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "数据分析师",
    "type": "data_analyst",
    "systemPrompt": "你是一名专业的数据分析师……"
  }'
```

实现见 `woagent-interface/.../web/AgentController.java` 和 `woagent-business/.../template/AgentTemplateService.java`。

---

## 步骤 7：启动 Swarm 团队

```text
woagent> create swarm "内容创作组"
woagent> add member --swarm swarm-001 --role writer --name 小编
woagent> add member --swarm swarm-001 --role reviewer --name 审核
woagent> swarm chat swarm-001 "为 WoAgent 写一篇 500 字的产品介绍"
```

底层流程：

1. `SwarmManager.createSwarm()` 创建群组
2. `IntelligentTaskAllocator` 分配任务
3. 各成员 Agent 并行执行子任务
4. `VotingConsensus` 汇总结果或投票决策
5. `LongTaskCoordinator` 处理跨时区/跨进程交接

详见 `docs/prd/swarm_module_prd.md`。

---

## 下一步

恭喜！你已经跑通 WoAgent。后续可以探索：

| 方向 | 推荐文档 |
|------|----------|
| 深入架构设计 | [docs/public/architecture.md](architecture.md) |
| 调用 REST API | [docs/public/api-reference.md](api-reference.md) |
| 启用 MCP Server | `docs/prd/mcp_module_prd.md` |
| 部署监控栈 | `woagent-app/monitoring/README.md` |
| 工具开发 | `docs/prd/tools_module_prd.md` |
| 安全加固 | `docs/SECURITY.md` 与 `docs/INTEGRATION-GUIDE.md` |
| 常见问题 | [docs/public/faq.md](faq.md) |

### 常用测试脚本

```bash
# CLI 集成测试
bash tests/scripts/cli-integration-test.sh

# API 性能测试
bash tests/scripts/api_performance_test.sh

# 完整场景测试
bash tests/scripts/comprehensive_scenario_test.sh
```

---

## 故障排查

| 现象 | 可能原因 | 解决方法 |
|------|----------|----------|
| `java: command not found` | JDK 未安装或未配置 PATH | 重新执行步骤 1.1 |
| `BUILD FAILURE: cannot find symbol` | JDK 版本低于 21 | 升级到 JDK 21 |
| CLI 启动后无响应 | LLM API Key 未配置 | 检查步骤 3 |
| 提示 `401 Unauthorized` 调用 API | JWT Token 失效或缺失 | 重新登录获取新 Token |
| SQLite 锁等待 | 多实例并发访问 | 检查是否有其他进程占用 `data/WoAgent.db` |
| MCP 工具调用失败 | `woagent.mcp.enabled=false` | 在 `application.yml` 中启用 |

更多排错信息见 [FAQ](faq.md#故障排查) 与 `docs/SECURITY-PERFORMANCE-REVIEW-REPORT.md`。
