# WoAgent BOSS 通知渠道插件 PRD 文档 v3.0

**评审版本** | 基于多角色评审团队反馈更新
**评审日期**：2026-04-03
**评审团队**：架构师、产品经理、测试专家、独立开发者
**评审状态**：✅ 已完成，已整合改进建议

## 1. 产品概览

BOSS 通知渠道插件是 WoAgent Agent 主动沟通机制的重要组成部分，负责将 Agent 的批准请求、问题询问、进度反馈等信息通过多种渠道实时通知给 BOSS（用户），确保人机协作的及时性和有效性。

### 1.1 背景

当前 WoAgent 已实现：
- ✅ 核心服务层：BossApprovalService、BossQuestionService、BossFeedbackService
- ✅ Agent 工具层：AskBossTool、ReportToBossTool、BossApproverTool
- ✅ REST API 层：BossCommunicationController（15+ 端点）
- ⚠️ 配置文件：存在 WebSocket/Email/钉钉配置但未实现

### 1.2 核心目标

1. **轻量级设计**：不直接继承 `woagent-core/channels` 的 Channel 基类，避免引入不必要的复杂性
2. **统一通知接口**：提供统一的 NotificationChannel 接口
3. **多渠道支持**：WebSocket、邮件、钉钉、Slack 等
4. **智能路由**：根据消息优先级和类型选择合适的通知渠道
5. **配置化管理**：通过配置文件灵活启用/禁用渠道

---

## 2. 架构设计

### 2.1 整体架构

```
┌─────────────────────────────────────────────────────────────┐
│                    BOSS Communication Layer                  │
│  (BossApprovalService, BossQuestionService, BossFeedbackService) │
│                    发布 BossCommunicationEvent                │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│         BossNotificationDispatcher (@EventListener)          │
│  • 监听 BossCommunicationEvent                               │
│  • 根据优先级和类型选择通知渠道                                │
│  • 支持多渠道并发通知（Flux.merge）                           │
└────────────────────────┬────────────────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────────────────┐
│           NotificationChannelRegistry (注册表)               │
│  • 管理所有通知渠道实例                                        │
│  • 渠道注册、查询、过滤                                        │
│  • 线程安全（ConcurrentHashMap）                              │
└────────────────────────┬────────────────────────────────────┘
                         │
         ┌───────────────┼───────────────┬───────────────┐
         ▼               ▼               ▼               ▼
┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌─────────────┐
│  WebSocket  │ │    Email    │ │   DingTalk  │ │    Slack    │
│   Channel   │ │   Channel   │ │   Channel   │ │   Channel   │
└─────────────┘ └─────────────┘ └─────────────┘ └─────────────┘
```

### 2.2 核心组件

| 组件 | 职责 | 位置 | 优先级 | 依赖 |
|------|------|------|--------|------|
| NotificationChannel | 通知渠道接口 | woagent-business/boss/notification/ | P0 | 无 |
| NotificationMessage | 通知消息模型 | woagent-business/boss/notification/ | P0 | 无 |
| NotificationResult | 通知结果模型 | woagent-business/boss/notification/ | P0 | 无 |
| BossNotificationDispatcher | 通知分发器（事件监听） | woagent-business/boss/notification/ | P0 | NotificationChannelRegistry, EventBus |
| NotificationChannelRegistry | 渠道注册表 | woagent-business/boss/notification/ | P0 | NotificationChannel |
| WebSocketNotificationChannel | WebSocket 通知实现 | woagent-business/boss/notification/channels/ | P1 | Spring WebSocket, SimpMessagingTemplate |
| EmailNotificationChannel | 邮件通知实现 | woagent-business/boss/notification/channels/ | P1 | Spring Mail, JavaMailSender |
| DingTalkNotificationChannel | 钉钉通知实现 | woagent-business/boss/notification/channels/ | P2 | DingTalk SDK |
| SlackNotificationChannel | Slack 通知实现 | woagent-business/boss/notification/channels/ | P2 | Slack SDK |

### 2.3 与现有架构的关系

**不直接继承 woagent-core/channels 的 Channel 基类**，原因：
1. `Channel` 基类面向双向通信（send + receive），而通知渠道只需单向发送
2. `Channel` 使用 Reactor Sinks 管理消息流，通知场景更适合简单的 Mono 返回
3. 避免引入不必要的复杂性（如 ChannelMonitor、RateLimiter 等）

**借鉴的设计模式**：
- ✅ 工厂模式：NotificationChannelRegistry 管理渠道实例
- ✅ 策略模式：不同渠道实现统一接口
- ✅ 观察者模式：监听 BossCommunicationEvent
- ✅ 配置化管理：通过 @ConfigurationProperties 加载配置

---

## 3. 核心功能

### 3.1 功能模块

| 功能模块 | 描述 | 输入/输出 | 优先级 | 实现状态 |
|---------|------|----------|--------|----------|
| 事件监听 | 监听 BossCommunicationEvent | 输入：Event<br>输出：通知任务 | P0 | 待实现 |
| 渠道选择 | 根据优先级选择通知渠道 | 输入：消息类型、优先级<br>输出：渠道列表 | P0 | 待实现 |
| 消息转换 | 将业务消息转换为通知消息 | 输入：业务对象<br>输出：NotificationMessage | P0 | 待实现 |
| 并发通知 | 多渠道并发发送通知 | 输入：渠道列表、消息<br>输出：发送结果 | P1 | 待实现 |
| 失败重试 | 通知失败自动重试 | 输入：失败记录<br>输出：重试结果 | P1 | 待实现 |
| 通知历史 | 记录通知发送历史 | 输入：通知记录<br>输出：持久化 | P2 | 待实现 |
| 免打扰时段 | 支持免打扰时段配置 | 输入：时间配置<br>输出：是否发送 | P1 | 待实现 |
| 频率限制 | 防止通知过载 | 输入：频率配置<br>输出：限流结果 | P1 | 待实现 |
| 通知去重 | 短时间内相同内容去重 | 输入：消息内容<br>输出：是否重复 | P2 | 待实现 |
| 模板渲染 | 支持通知模板管理 | 输入：模板+数据<br>输出：渲染结果 | P2 | 待实现 |

### 3.2 通知类型与渠道映射

| 通知类型 | 优先级 | 推荐渠道 | 说明 |
|---------|--------|---------|------|
| 批准请求 | HIGH | WebSocket + 邮件 | 需要 BOSS 及时响应 |
| 紧急问题 | URGENT | WebSocket + 钉钉 + 邮件 | 多渠道确保送达 |
| 普通问题 | NORMAL | WebSocket | 实时通知即可 |
| 异常反馈 | HIGH | WebSocket + 钉钉 | 需要及时关注 |
| 进度反馈 | LOW | 批量通知 |
| 完成反馈 | MEDIUM | WebSocket + 邮件 | 重要节点通知 |

---

## 4. 接口设计

### 4.1 NotificationChannel 接口

```java
public interface NotificationChannel {
    /**
     * 发送通知
     * @param message 通知消息
     * @return 发送结果
     */
    Mono<NotificationResult> send(NotificationMessage message);

    /**
     * 获取渠道名称
     */
    String getChannelName();

    /**
     * 检查渠道是否启用
     */
    boolean isEnabled();

    /**
     * 获取渠道优先级（数字越小优先级越高）
     */
    int getPriority();

    /**
     * 获取最小通知优先级（低于此优先级的消息不发送）
     */
    AgentMessage.MessagePriority getMinPriority();
}`

### 4.2 NotificationMessage 模型

```java
public class NotificationMessage {
    private String messageId;
    private String title;
    private String content;
    private AgentMessage.MessagePriority priority;
    private NotificationType type;  // APPROVAL_REQUEST, QUESTION, FEEDBACK
    private Map<String, Object> data;
    private Instant timestamp;

    // ✅ 评审改进：渠道特定配置
    private Map<String, Object> channelConfig;  // 如 {"email": {"cc": ["admin@example.com"]}}

    // ✅ 评审改进：重试配置
    private int maxRetries = 3;
    private Duration retryInterval = Duration.ofMinutes(1);
}
```

### 4.3 BossNotificationDispatcher 核心方法

```java
@Service
public class BossNotificationDispatcher {

    @Async  // ✅ 评审改进：异步处理，避免阻塞事件发布线程
    @EventListener
    public void onBossCommunicationEvent(BossCommunicationEvent event) {
        // 解析事件，创建通知消息
        NotificationMessage message = buildNotificationMessage(event);

        // 选择渠道
        List<NotificationChannel> channels = selectChannels(message);

        // 并发发送（✅ 评审改进：增加异常隔离）
        Flux.fromIterable(channels)
            .flatMap(channel -> channel.send(message))
            .onErrorContinue((error, obj) -> {
                // 单个渠道失败不影响其他渠道
                log.error("渠道发送失败: {}", obj, error);
                recordFailure(obj, error);
            })
            .subscribe(result -> handleResult(result));
    }

    private List<NotificationChannel> selectChannels(NotificationMessage message) {
        return registry.getAllChannels().stream()
            .filter(NotificationChannel::isEnabled)
            .filter(ch -> message.getPriority().ordinal() >= ch.getMinPriority().ordinal())
            .sorted(Comparator.comparingInt(NotificationChannel::getPriority))
            .collect(Collectors.toList());
    }
}
```

---

## 5. 详细任务分解

### 阶段 1：基础架构（P0 - 2 天）

**任务 1.1：定义核心接口和模型**（0.5 天）
- 输入：PRD 需求文档
- 输出：
  - `NotificationChannel.java` - 通知渠道接口
  - `NotificationMessage.java` - 通知消息模型
  - `NotificationResult.java` - 通知结果模型
  - `NotificationType.java` - 通知类型枚举
- 验收标准：
  - 接口方法签名清晰，支持 Mono 返回
  - 消息模型包含必要字段（标题、内容、优先级、类型）
  - 结果模型包含成功/失败状态和错误信息

**任务 1.2：实现渠道注册表n- 输入：NotificationChannel 接口
- 输出：`NotificationChannelRegistry.java`
- 功能：
  - 注册/注销渠道
  - 根据名称获取渠道
  - 获取所有启用的渠道
  - 根据优先级过滤渠道
- 验收标准：
  - 支持动态注册渠道
  - 线程安全（使用 ConcurrentHashMap）
  - 提供查询和过滤方法

**任务 1.3：实现通知分发器**（1 天）
- 输入：NotificationChannelRegistry、EventBus
- 输出：`BossNotificationDispatcher.java`
- 功能：
  - 监听 BossCommunicationEvent（@EventListener）
  - 根据消息类型和优先级选择渠道
  - 并发发送通知到多个渠道（Flux.merge）
  - 记录发送结果
- 验收标准：
  - 能正确监听事件
  - 渠道选择逻辑正确
  - 支持并发发送
  - 异常处理完善

### 阶段 2：WebSocket 通知（P1 - 2 天）

**任务 2.1：配置 WebSocket 基础设施**（0.5 天）
- 输入：Spring WebSocket 依赖
- 输出：
  - `WebSocketConfig.java` - WebSocket 配置类
  - `BossWebSocketHandler.java` - WebSocket 处理器
- 功能：
  - 配置 WebSocket 端点 `/ws/boss`
  - 管理 WebSocket 会话
  - 支持心跳检测
- 验收标准：
  - WebSocket 连接正常建立
  - 支持多客户端连接
  - 心跳检测正常工作

**任务 2.2：实现 WebSocket 通知渠道**（1 天）
- 输入：NotificationChannel 接口、SimpMessagingTemplate
- 输出：`WebSocketNotificationChannel.java`
- 功能：
  - 实现 NotificationChannel 接口
  - 通过 SimpMessagingTemplate 推送消息
  - 支持消息格式化（JSON）
  - 处理连接异常
- 验收标准：
  - 能成功推送消息到前端
  - 消息格式正确
  - 异常处理完善

**任务 2.3：WebSocket 单元测试**（0.5 天）
- 输入：WebSocketNotificationChannel
- 输出：`WebSocketNotificationChannelTest.java`
- 验收标准：
  - 测试覆盖率 > 80%
  - 包含正常发送、异常处理测试用例

### 阶段 3：邮件通知（P1 - 1.5 天）

**任务 3.1：配置邮件基础设施**（0.5 天）
- 输入：Spring Mail 依赖
- 输出：
  - `EmailNotificationProperties.java` - 邮件配置属性
- 功能：
  - 配置 SMTP 服务器
  - 支持 TLS/SSL
  - 配置发件人信息
- 验收标准：
  - 邮件配置正确加载
  - 支持环境变量配置

**任务 3.2：实现邮件通知渠道**（0.5 天）
- 输入：NotificationChannel 接口、JavaMailSender
- 输出：`EmailNotificationChannel.java`
- 功能：
  - 实现 NotificationChannel 接口
  - 支持 HTML 邮件模板
  - 支持多收件人
  - 异步发送邮件
- 验收标准：
  - 能成功发送邮件
  - HTML 模板渲染正确
  - 异常处理完善

**任务 3.3：邮件单元测试**（0.5 天）
- 输入：EmailNotificationChannel
- 输出：`EmailNotificationChannelTest.java`
- 验收标准：
  - 测试覆盖率 > 80%
  - 使用 Mock 测试邮件发送

### 阶段 4：配置和集成（P1 - 1 天）

**任务 4.1：配置文件管理**（0.5 天）
- 输入：所有渠道配置需求
- 输出：`application-boss-notification.yml`
- 功能：
  - 定义所有渠道配置项
  - 支持环境变量替换
  - 提供默认值
- 验收标准：
  - 配置结构清晰
  - 支持启用/禁用渠道
  - 敏感信息使用环境变量

**任务 4.2：Spring Boot 自动配置**（0.5 天）
- 输入：所有渠道实现类
- 输出：`BossNotificationAutoConfiguration.java`
- 功能：
  - 自动注册所有启用的渠道
  - 初始化 BossNotificationDispatcher
  - 配置事件监听
- 验收标准：
  - 自动配置正常工作
  - 只初始化启用的渠道
  - 依赖注入正确

### 阶段 5：钉钉和 Slack 通知（P2 - 2 天）

**任务 5.1：实现钉钉通知渠道**（1 天）
- 输入：NotificationChannel 接口、DingTalk SDK
- 输出：`DingTalkNotificationChannel.java`
- 功能：
  - 实现 NotificationChannel 接口
  - 支持钉钉机器人 Webhook
  - 支持消息签名
  - 支持 Markdown 格式
- 验收标准：
  - 能成功发送钉钉消息
  - 签名验证正确
  - 异常处理完善

**任务 5.2：实现 Slack 通知渠道**（1 天）
- 输入：NotificationChannel 接口、Slack SDK
- 输出：`SlackNotificationChannel.java`
- 功能：
  - 实现 NotificationChannel 接口
  - 支持 Slack Webhook
  - 支持 Block Kit 格式
  - 支持频道选择
- 验收标准：
  - 能成功发送 Slack 消息
  - 消息格式正确
  - 异常处理完善

### 阶段 6：测试和优化（P1 - 2 天）

**任务 6.1：集成测试**（1 天）
- 输入：所有实现的渠道
- 输出：`BossNotificationIntegrationTest.java`
- 测试场景：
  - 批准请求通知流程
  - 问题询问通知流程
  - 反馈通知流程
  - 多渠道并发通知
  - 失败重试机制
- 验收标准：
  - 所有场景测试通过
  - 测试覆盖率 > 70%

**任务 6.2：性能优化和文档**（1 天）
- 输入：集成测试结果
- 输出：
  - 性能优化报告
  - 使用文档
  - API 文档
- 验收标准：
  - 通知延迟 < 1 秒
  - 支持并发 100+ 通知
  - 文档完整清晰

**总计**：约 8.5 天

---

## 5.7 评审后调整的实施计划

基于多角色评审团队的反馈，调整后的实施计划：

| 阶段 | 原估算 | 调整后 | 调整原因 |
|------|--------|--------|----------|
| 基础架构 | 2 天 | 2.5 天 | 增加接口优化（批量发送）和文档编写 |
| WebSocket | 2 天 | 2.5 天 | 增加会话管理、消息缓存和配置学习时间 |
| 邮件 | 1.5 天 | 2 天 | 增加模板渲染（Thymeleaf）和兼容性测试 |
| 配置和集成 | 1 天 | 1 天 | 保持不变 |
| 钉钉/Slack | 2 天 | 2.5 天 | 增加 SDK 调研和测试时间 |
| 测试和优化 | 2 天 | 2.5 天 | 增加边界测试、安全测试、性能测试 |
| **总计** | **8.5 天** | **10.5 天** | **增加 2 天缓冲** |

**新增任务**：

1. **免打扰和频率限制**（0.5 天）- 阶段 4
   - 实现免打扰时段检查
   - 实现频率限制（基于 Caffeine Cache）
   - 单元测试

2. **通知去重**（0.5 天）- 阶段 4
   - 实现基于内容哈希的去重
   - 5 分钟去重窗口
   - 单元测试

3. **通知模板**（0.5 天）- 阶段 3
   - 集成 Thymeleaf 模板引擎
   - 创建邮件和钉钉模板
   - 模板渲染测试

4. **WebSocket 会话管理**（0.5 天）- 阶段 2
   - 实现会话管理器
   - 消息缓存机制
   - 断线重连测试

5. **渠道健康检查**（0.5 天）- 阶段 6
   - 实现 ChannelHealthIndicator
   - 集成 Spring Boot Actuator
   - 健康检查端点

---

## 6. 配置设计

```yaml
woagent:
  boss:
    communication:
      enabled: true

      # 通知渠道配置
      notification:
        # WebSocket 实时通知
        websocket:
          enabled: true
          endpoint: /ws/boss
          priority: 1
          min-priority: LOW

        # 邮件通知
        email:
          enabled: true
          priority: 2
          min-priority: HIGH
          smtp:
            host: smtp.example.com
            port: 587
            username: ${EMAIL_USERNAME}
            password: ${EMAIL_PASSWORD}
            from: WoAgent <noreply@example.com>
          recipients:
            - boss@example.com

        # 钉钉通知
        dingtalk:
          enabled: false
          priority: 2
          min-priority: URGENT
          webhook: ${DINGTALK_WEBHOOK}
          secret: ${DINGTALK_SECRET}

        # Slack 通知
        slack:
          enabled: false
          priority: 3
          min-priority: HIGH
          webhook: ${SLACK_WEBHOOK}
          channel: "#boss-notifications"

      # 通知策略
      notification-strategy:
        concurrent: true
        max-retries: 3
        retry-interval: 60
        history-retention-days: 30

        # ✅ 评审改进：免打扰时段
        quiet-hours:
          enabled: true
          start: "22:00"
          end: "08:00"
          timezone: "Asia/Shanghai"

        # ✅ 评审改进：频率限制
        rate-limit:
          email:
            max-per-hour: 10
            max-per-day: 50
          dingtalk:
            max-per-hour: 20
            max-per-day: 100

        # ✅ 评审改进：通知去重
        deduplication:
          enabled: true
          window-minutes: 5
          cache-size: 1000

        # ✅ 评审改进：通知模板
        templates:
          email:
            approval-request: "classpath:templates/email/approval-request.html"
            question: "classpath:templates/email/question.html"
            feedback: "classpath:templates/email/feedback.html"
          dingtalk:
            approval-request: "classpath:templates/dingtalk/approval-request.md"
            question: "classpath:templates/dingtalk/question.md"
```

---

## 7. 技术选型

### 7.1 Maven 依赖

```xml
<!-- Spring WebSocket -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-websocket</artifactId>
</dependency>

<!-- Spring Mail -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-mail</artifactId>
</dependency>

<!-- 钉钉 SDK -->
<dependency>
    <groupId>com.aliyun</groupId>
    <artifactId>alibaba-dingtalk-service-sdk</artifactId>
    <version>2.0.0</version>
</dependency>

<!-- Slack SDK -->
<dependency>
    <groupId>com.slack.api</groupId>
    <artifactId>slack-api-client</artifactId>
    <version>1.39.3</version>
</dependency>
```

---

## 8. 验收标准

### 8.1 功能验收

- [ ] NotificationChannel 接口定义完整
- [ ] BossNotificationDispatcher 能正确分发通知（异步 + 异常隔离）
- [ ] NotificationChannelRegistry 能管理渠道生命周期
- [ ] WebSocket 通知能实时推送到前端
- [ ] 邮件通知能发送到指定收件人
- [ ] 钉钉通知能发送到钉钉群
- [ ] 多渠道并发通知正常工作
- [ ] 失败重试机制正常工作
- [ ] 优先级过滤正常工作
- [ ] 配置化管理正常工作
- [ ] ✅ 免打扰时段正常工作
- [ ] ✅ 频率限制正常工作
- [ ] ✅ 通知去重正常工作
- [ ] ✅ 模板渲染正常工作
- [ ] ✅ WebSocket 会话管理正常工作
- [ ] ✅ 渠道健康检查正常工作

### 8.2 性能验收

- [ ] 通知延迟 < 1 秒
- [ ] 支持并发 100+ 通知
- [ ] 邮件发送成功率 > 99%
- [ ] WebSocket 连接稳定性 > 99.9%

### 8.3 边界测试验收（✅ 评审新增）

- [ ] 网络故障场景测试通过
- [ ] 消息过大场景测试通过
- [ ] 并发冲突场景测试通过
- [ ] WebSocket 断线重连测试通过

### 8.4 安全测试验收（✅ 评审新增）

- [ ] XSS 注入测试通过
- [ ] SQL 注入测试通过
- [ ] 敏感信息脱敏测试通过

### 8.5 性能测试验收（✅ 评审新增）

- [ ] 压力测试：持续 1 小时发送 10000 条通知，成功率 > 99%
- [ ] 负载测试：并发 500 个 WebSocket 连接，成功率 > 99%
- [ ] 稳定性测试：7x24 小时运行，无内存泄漏

---

## 9. 评审改进总结

### 9.1 架构改进

| 改进项 | 原设计 | 改进后 | 优先级 |
|--------|--------|--------|--------|
| 事件监听 | 同步 `@EventListener` | 异步 `@Async @EventListener` | P0 |
| 异常处理 | 单个渠道失败影响整体 | `onErrorContinue` 异常隔离 | P0 |
| 消息模型 | 基础字段 | 增加 `channelConfig` 和重试配置 | P1 |
| 会话管理 | 未考虑 | WebSocket 会话管理和消息缓存 | P1 |
| 健康检查 | 未考虑 | 渠道健康检查 + Actuator 集成 | P2 |

### 9.2 产品改进

| 改进项 | 说明 | 优先级 |
|--------|------|--------|
| 免打扰时段 | 22:00-08:00 不发送通知 | P1 |
| 频率限制 | 邮件 10/小时，钉钉 20/小时 | P1 |
| 通知去重 | 5 分钟内相同内容只发送一次 | P2 |
| 通知模板 | Thymeleaf 模板渲染 | P2 |
| 用户偏好 | 支持用户级别通知偏好配置 | P2 |

### 9.3 测试改进

| 测试类型 | 新增测试用例 |
|---------|-------------|
| 边界测试 | 网络故障、消息过大、并发冲突、WebSocket 断线 |
| 安全测试 | XSS 注入、SQL 注入、敏感信息脱敏 |
| 性能测试 | 压力测试（10000 条/小时）、负载测试（500 并发）、稳定性测试（7x24） |
| 恢复测试 | 系统重启、渠道恢复 |

### 9.4 工期调整

- **原计划**：8.5 天
- **调整后**：10.5 天
- **增加内容**：
  - 免打扰和频率限制（0.5 天）
  - 通知去重（0.5 天）
  - 通知模板（0.5 天）
  - WebSocket 会话管理（0.5 天）
  - 渠道健康检查（0.5 天）
  - 边界、安全、性能测试（1 天）

### 9.5 风险缓解

| 风险 | 缓解措施 | 状态 |
|------|---------|------|
| 事件监听阻塞 | 使用 `@Async` 异步处理 | ✅ 已纳入 |
| 通知过载 | 实现频率限制和免打扰 | ✅ 已纳入 |
| WebSocket 连接不稳定 | 实现会话管理和消息缓存 | ✅ 已纳入 |
| 依赖冲突 | 提前检查依赖树 | ⚠️ 待执行 |
| 工期延误 | 预留 2 天缓冲时间 | ✅ 已纳入 |

---

## 10. 修改履历

| 版本 | 日期 | 修改人 | 修改内容 | 审核人 |
|------|------|--------|----------|--------|
| 1.0 | 2026-04-03 | Architect | 初始版本 | - |
| 2.0 | 2026-04-03 | Architect | 调整架构设计，详细任务分解，准备多角色评审 | - |
| 3.0 | 2026-04-03 | Architect | 基于多角色评审反馈更新：<br>• 事件监听改为异步（@Async）<br>• 增加异常隔离（onErrorContinue）<br>• 增加免打扰时段配置<br>• 增加频率限制配置<br>• 增加通知去重机制<br>• 增加通知模板管理<br>• 增加 WebSocket 会话管理<br>• 增加渠道健康检查<br>• 补充边界、安全、性能测试<br>• 工期调整为 10.5 天 | 架构师、产品经理、测试专家、独立开发者 |

