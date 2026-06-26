# WoAgent 系统架构设计文档

## 更新履历

| 版本 | 日期 | 更新人 | 更新内容 | 审核状态 |
|------|------|--------|----------|----------|
| v1.0.0 | 2026-03-10 | 架构师 | 初始架构审查与规范文档 | 待审核 |

## 1. 架构概述

WoAgent 是一个基于 Java 21 和 Spring Boot 3.3 的响应式 AI 助手平台。系统采用多模块 Maven 结构，旨在提供高度可扩展的智能体（Agent）管理、任务调度和工作流执行能力。

### 1.1 设计原则
- **响应式优先**: 使用 Spring WebFlux 和 Project Reactor 处理高并发 AI 交互。
- **模块化设计**: 严格分离核心引擎（WoAgent-core）、业务逻辑（WoAgent-business）和外部接口（WoAgent-interface）。
- **插件化**: 支持通过 WoAgent-plugins 扩展系统能力。

## 2. 模块设计

### 2.1 核心模块 (WoAgent-core)
- **AgentManager**: 管理智能体的生命周期、注册和发现。
- **MemoryManager**: 处理智能体的多种记忆模式（情景、语义等），集成向量检索。
- **ChannelManager**: 提供统一的外部通信抽象。

### 2.2 业务模块 (WoAgent-business)
- **WorkflowEngine**: 基于事件驱动的异步工作流引擎。
- **TaskManager**: 负责任务的规划、分解、依赖管理和持久化。
- **ApprovalManager**: 提供全系统的审批工作流。

### 2.3 接口模块 (WoAgent-interface)
- **REST API**: 基于 WebFlux 的响应式 REST 接口。
- **GlobalExceptionHandler**: 统一的异常处理机制。

## 3. 数据模型

### 3.1 持久化层
- **JPA (JDBC)**: 用于任务、审批、配置等结构化数据的存储。
- **SQLite**: 默认作为嵌入式数据库，适合单机运行。
- **PostgreSQL**: 建议作为生产环境的分布式数据库。

## 4. 部署架构

系统当前设计为单体应用部署。
- **前端**: 可通过 REST API 进行集成。
- **后端**: 运行在 Java 21 虚拟机上。
- **外部依赖**: LLM 服务（OpenAI, Aliyun 等）、向量数据库（可选）。

## 5. 待改进架构点

1. **解耦 JPA 与 WebFlux**: 目前在 WebFlux 线程中执行阻塞式 JPA 调用，需迁移至 `Schedulers.boundedElastic()`。
2. **测试代码隔离**: 修正测试代码放置在 `src/main/java` 的错误。
3. **外部化配置**: 移除硬编码的数据库路径，完全依赖 `application.yml` 和环境变量。
4. **统一安全框架**: 移除 Shiro 依赖，完全转向 Spring Security。
