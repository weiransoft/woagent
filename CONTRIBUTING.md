# 贡献指南

> 感谢你考虑为 **WoAgent** 做出贡献！本文档是项目维护者与社区共同遵守的协作公约。
>
> 阅读本文前请先阅读 [`CODE_OF_CONDUCT.md`](./CODE_OF_CONDUCT.md) — 它定义了我们在社区中的行为准则。

---

## 1. 行为准则

本项目采用 [Contributor Covenant 2.1](./CODE_OF_CONDUCT.md) 作为社区行为准则。
所有贡献者、评审者、维护者均受其约束。违反准则的行为请通过 `conduct@weiransoft.com` 反馈。

---

## 2. 提交流程

### 2.1 Fork & Pull Request

1. 在 GitHub 上 Fork 本仓库到个人 namespace
2. 克隆到本地：
   ```bash
   git clone https://github.com/<your-name>/WoAgent.git
   cd WoAgent
   git remote add upstream https://github.com/weiransoft/WoAgent.git
   ```
3. 从 `main` 切出特性分支（见下文命名规范）
4. 编码 → 写单测 → 跑 `mvn verify` → 写 changelog
5. 推送分支并创建 Pull Request
6. CI 全绿 + 至少 1 位 Maintainer Approve 后可合并

### 2.2 分支策略

| 类型 | 命名 | 来源 | 目标 |
| --- | --- | --- | --- |
| 主干 | `main` | — | 任何热修复/版本分支 |
| 特性 | `feature/<scope>-<short-desc>` | `main` | `main` |
| 缺陷 | `fix/<scope>-<short-desc>` | `main` | `main` |
| 文档 | `docs/<short-desc>` | `main` | `main` |
| 重构 | `refactor/<scope>-<short-desc>` | `main` | `main` |
| 性能 | `perf/<scope>-<short-desc>` | `main` | `main` |
| 紧急修复 | `hotfix/<version>-<short-desc>` | `release/*` | `main` + `release/*` |
| 发布 | `release/v<MAJOR>.<MINOR>` | `main` | `main` |

示例：
```bash
git checkout -b feature/agent-loop-stream-token
git checkout -b fix/workflow-execution-id-null
git checkout -b docs/deployment-guide
```

### 2.3 Commit 规范（Conventional Commits）

```
<type>(<scope>): <subject>

<body>

<footer>
```

**type**：`feat` | `fix` | `docs` | `style` | `refactor` | `perf` | `test` | `build` | `ci` | `chore` | `revert`

**scope**（建议）：`agent` | `swarm` | `workflow` | `tool` | `skill` | `llm` | `core` | `interface` | `app` | `cli` | `bom` | `common` | `docs` | `infra`

**示例**：
```
feat(agent): 支持流式 token 输出并自动取消

- 新增 SmartAgent.chatStream(Mono<AgentTask>)
- 引入 Project Reactor 背压机制
- 关闭时通过 CancellationException 中断 LLM 调用

Closes #123
```

**Breaking Change 标记**：在 footer 中以 `BREAKING CHANGE: <说明>` 显式声明。

---

## 3. 代码规范

### 3.1 强制项（CI 红线）

- **阿里 Java 规范**（最新版 `p3c-pmd`）
  - 类名 UpperCamelCase；方法/变量 lowerCamelCase；常量 UPPER_SNAKE_CASE
  - 禁止魔法值（必须 `static final` 常量）
  - 禁止 `System.out.println`，统一走 `LoggerFactory`
  - 集合初始化必须指定容量
- **SonarQube Quality Gate**
  - 新代码 Coverage ≥ 80%（整体 ≥ 70%）
  - 新代码异味 / 漏洞为 0
- **Checkstyle**（配置：`build-tools/checkstyle.xml`）
- **OWASP Dependency-Check**：禁止引入 HIGH 及以上漏洞依赖
- **不允许简化 / 模拟 / Mock 实现规避问题** — 所有 TODO/FIXME 必须有实现

### 3.2 推荐项

- 注释**中文** + 关键英文术语，遵循《阿里巴巴 Java 开发手册》注释规约
- 函数级 Javadoc：必须写明职责、参数、返回值、异常、并发安全
- 公共 API 必须有 `@param` `@return` `@throws` 完整说明
- 长方法拆分；类行数上限 800 行；单个方法 ≤ 80 行
- 优先使用 `record`、`sealed`、`var` 等 Java 21 特性

### 3.3 提交前自检清单

```bash
mvn -q spotless:apply          # 格式化
mvn -q checkstyle:check        # 静态检查
mvn -q pmd:check               # 阿里规范
mvn -q verify -Pcoverage       # 测试 + 覆盖率
```

---

## 4. 测试要求

### 4.1 覆盖率门槛

| 层级 | 门槛 | 验证命令 |
| --- | --- | --- |
| 单元测试 | **≥ 80%**（模块级行覆盖） | `mvn -pl <module> test` |
| 集成测试 | 全部核心场景 | `mvn -pl <module> verify -Pintegration` |
| 端到端 | 关键路径 100% | `tests/scripts/run-all-tests.sh` |

### 4.2 测试目录约定

```
src/test/java/...        # 单元测试
src/test/resources/      # 测试资源（application-test.yml 等）
tests/java/...           # 跨模块集成测试
tests/scripts/           # shell / python 测试脚本
```

### 4.3 命名

- 单元测试：`XxxTest`（JUnit 5）
- 集成测试：`XxxIT`（Maven Failsafe 插件）
- 端到端：`tests/scripts/test-scenario-*.sh`

### 4.4 强制项

- 新增功能必须**先**写测试用例（参考 `docs/prd/` 设计），再写实现
- 任何 PR 必须包含**单元测试**；涉及 API 变更的必须包含**集成测试**
- 性能敏感代码必须包含**基准测试**（JMH / k6）

---

## 5. Pull Request 模板

> 提交 PR 时请将以下内容复制到描述中。

```markdown
## 变更类型
- [ ] Bug Fix
- [ ] New Feature
- [ ] Breaking Change
- [ ] Documentation
- [ ] Performance
- [ ] Refactor

## 变更说明
<!-- 用 1-3 行说明本 PR 解决了什么问题 -->

## 关联 Issue
Closes #<issue-number>

## 截图 / 录屏（若涉及 UI）
<!-- 粘贴或链接 -->

## 自检清单
- [ ] 已阅读并遵守 `CONTRIBUTING.md` 与 `CODE_OF_CONDUCT.md`
- [ ] 已执行 `mvn verify` 且全部通过
- [ ] 新增/修改的代码包含单元测试，覆盖率 ≥ 80%
- [ ] 新增/修改的接口包含集成测试（`tests/scripts/` 或 `XxxIT.java`）
- [ ] 已更新 `CHANGELOG.md`
- [ ] 已更新相关文档（`docs/public/*.md`）
- [ ] Commit 符合 Conventional Commits 规范
- [ ] 重大变更已签署 DCO（见下文第 7 节）

## 评审关注点
<!-- 列出希望评审者特别关注的点，例如并发安全、向后兼容、性能热点 -->
```

---

## 6. 评审 SLA

| 阶段 | SLA | 说明 |
| --- | --- | --- |
| 首次响应 | **24 小时内** | 由 Maintainer 或机器人 Bot 给出明确反馈（Approve / Request Changes / Comment） |
| 简单 PR | 72 小时内合并 | 仅文档、错别字、单测修复 |
| 普通 PR | 5 个工作日内合并 | 不涉及核心架构 |
| 重大 PR | 10 个工作日 | 涉及 `woagent-core`、安全、数据库 schema 等关键路径 |
| 紧急修复 | 24 小时内合并 | 安全 CVE、生产事故；需 2 名 Maintainer Approve |

> 若 72 小时内无任何响应，可 @ 项目 Lead：`@weiransoft/maintainers`。

---

## 7. 开发者证书（Developer Certificate of Origin）

本项目采用 [DCO 1.1](https://developercertificate.org/) 提交者认证机制。
**每一个 commit 必须包含 `Signed-off-by:` 行**：

```bash
git commit -s -m "feat(agent): 支持流式 token 输出"
# 实际生成：
# feat(agent): 支持流式 token 输出
#
# Signed-off-by: Your Name <your.email@example.com>
```

开启自动签名（仅在确认邮箱与 Git 账户一致时使用）：
```bash
git config --global user.name "Your Name"
git config --global user.email "your.email@example.com"
```

CI 会通过 [`probot/dco`](https://github.com/probot/dco) 检查每个 PR 的 DCO 状态。

完整 DCO 文本如下：

> By making a contribution to this project, I certify that:
>
> (a) The contribution was created in whole or in part by me and I have the right to submit it under the open source license indicated in the file; or
>
> (b) The contribution is based upon previous work that, to the best of my knowledge, is covered under an appropriate open source license and I have the right under that license to submit that work with modifications, whether created in whole or in part by me, under the same open source license (unless I am permitted to submit under a different license), as indicated in the file; or
>
> (c) The contribution was provided directly to me by some other person who certified (a), (b) or (c) and I have not modified it.
>
> (d) I understand and agree that this project and the contribution are public and that a record of the contribution (including all personal information I submit with it, including my sign-off) is maintained indefinitely and may be redistributed consistent with this project or the open source license(s) involved.

---

## 8. 发布流程（仅 Maintainer）

1. 从 `main` 切出 `release/vX.Y.Z`
2. 更新 `pom.xml` 版本号、生成 `CHANGELOG.md` 变更条目
3. `mvn -B clean verify -P release` 全量验证
4. 推送 tag：`git tag -s vX.Y.Z -m "release vX.Y.Z"`
5. `git push upstream --tags` 触发 CI 发布 Docker 镜像 / GitHub Release
6. 合并 release 分支回 `main` 并删除

---

## 9. 安全披露

发现潜在安全漏洞时，**请勿** 在公开 Issue 跟踪。邮件至 `security@weiransoft.com`，
我们承诺 48 小时内响应，并协调修复与披露时间表。详细策略见 [`SECURITY.md`](./SECURITY.md)。

---

## 10. 联系我们

- GitHub Discussions：<https://github.com/weiransoft/WoAgent/discussions>
- 邮件：<dev@weiransoft.com>
- 微信群：见 README 顶部二维码

再次感谢你的贡献！🎉
