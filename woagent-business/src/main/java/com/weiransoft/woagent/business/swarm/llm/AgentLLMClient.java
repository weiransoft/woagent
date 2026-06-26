package com.weiransoft.woagent.business.swarm.llm;

import reactor.core.publisher.Mono;

/**
 * 智能体 LLM 客户端
 * 为智能体提供 LLM 调用能力
 * 
 * 根据智能代理集群模块 PRD，AgentLLMClient 负责：
 * - 封装 LLM 调用
 * - 提供便捷的 API
 * - 自动处理优先级和超时
 */
public class AgentLLMClient {

    /**
     * 智能体名称
     */
    private final String agentName;

    /**
     * LLM 协调器
     */
    private final LLMConcurrencyCoordinator coordinator;

    /**
     * 默认优先级
     */
    private final LLMConcurrencyCoordinator.RequestPriority defaultPriority;

    /**
     * 默认超时时间（秒）
     */
    private final long defaultTimeoutSecs;

    /**
     * 构造方法
     * 
     * @param agentName 智能体名称
     * @param coordinator LLM 协调器
     */
    public AgentLLMClient(String agentName, LLMConcurrencyCoordinator coordinator) {
        this.agentName = agentName;
        this.coordinator = coordinator;
        this.defaultPriority = LLMConcurrencyCoordinator.RequestPriority.NORMAL;
        this.defaultTimeoutSecs = 60;
    }

    /**
     * 构造方法
     * 
     * @param agentName 智能体名称
     * @param coordinator LLM 协调器
     * @param defaultPriority 默认优先级
     * @param defaultTimeoutSecs 默认超时时间
     */
    public AgentLLMClient(String agentName, LLMConcurrencyCoordinator coordinator,
                          LLMConcurrencyCoordinator.RequestPriority defaultPriority,
                          long defaultTimeoutSecs) {
        this.agentName = agentName;
        this.coordinator = coordinator;
        this.defaultPriority = defaultPriority;
        this.defaultTimeoutSecs = defaultTimeoutSecs;
    }

    /**
     * 执行补全请求
     * 
     * @param prompt 提示词
     * @return 响应内容 Mono
     */
    public Mono<String> complete(String prompt) {
        return coordinator.submitRequest(
                agentName,
                prompt,
                defaultPriority,
                LLMConcurrencyCoordinator.LLMRequestType.COMPLETION,
                defaultTimeoutSecs
        ).map(LLMConcurrencyCoordinator.LLMResponse::getContent);
    }

    /**
     * 执行紧急补全请求
     * 
     * @param prompt 提示词
     * @return 响应内容 Mono
     */
    public Mono<String> completeUrgent(String prompt) {
        return coordinator.submitRequest(
                agentName,
                prompt,
                LLMConcurrencyCoordinator.RequestPriority.URGENT,
                LLMConcurrencyCoordinator.LLMRequestType.COMPLETION,
                defaultTimeoutSecs
        ).map(LLMConcurrencyCoordinator.LLMResponse::getContent);
    }

    /**
     * 执行任务分解请求
     * 
     * @param prompt 提示词
     * @return 响应内容 Mono
     */
    public Mono<String> decomposeTask(String prompt) {
        return coordinator.submitRequest(
                agentName,
                prompt,
                defaultPriority,
                LLMConcurrencyCoordinator.LLMRequestType.DECOMPOSE,
                defaultTimeoutSecs * 2 // 分解任务需要更长时间
        ).map(LLMConcurrencyCoordinator.LLMResponse::getContent);
    }

    /**
     * 执行代码生成请求
     * 
     * @param prompt 提示词
     * @return 响应内容 Mono
     */
    public Mono<String> generateCode(String prompt) {
        return coordinator.submitRequest(
                agentName,
                prompt,
                defaultPriority,
                LLMConcurrencyCoordinator.LLMRequestType.CODE_GENERATION,
                defaultTimeoutSecs * 2
        ).map(LLMConcurrencyCoordinator.LLMResponse::getContent);
    }

    /**
     * 执行分析请求
     * 
     * @param prompt 提示词
     * @return 响应内容 Mono
     */
    public Mono<String> analyze(String prompt) {
        return coordinator.submitRequest(
                agentName,
                prompt,
                defaultPriority,
                LLMConcurrencyCoordinator.LLMRequestType.ANALYSIS,
                defaultTimeoutSecs
        ).map(LLMConcurrencyCoordinator.LLMResponse::getContent);
    }

    /**
     * 执行对话请求
     * 
     * @param prompt 提示词
     * @return 响应内容 Mono
     */
    public Mono<String> chat(String prompt) {
        return coordinator.submitRequest(
                agentName,
                prompt,
                defaultPriority,
                LLMConcurrencyCoordinator.LLMRequestType.CHAT,
                defaultTimeoutSecs
        ).map(LLMConcurrencyCoordinator.LLMResponse::getContent);
    }

    /**
     * 执行自定义请求
     * 
     * @param prompt 提示词
     * @param priority 优先级
     * @param type 请求类型
     * @param timeoutSecs 超时时间
     * @return 响应 Mono
     */
    public Mono<LLMConcurrencyCoordinator.LLMResponse> execute(
            String prompt,
            LLMConcurrencyCoordinator.RequestPriority priority,
            LLMConcurrencyCoordinator.LLMRequestType type,
            long timeoutSecs) {
        return coordinator.submitRequest(agentName, prompt, priority, type, timeoutSecs);
    }

    /**
     * 获取智能体名称
     * 
     * @return 智能体名称
     */
    public String getAgentName() {
        return agentName;
    }

    /**
     * 获取默认优先级
     * 
     * @return 默认优先级
     */
    public LLMConcurrencyCoordinator.RequestPriority getDefaultPriority() {
        return defaultPriority;
    }

    /**
     * 获取默认超时时间
     * 
     * @return 默认超时时间（秒）
     */
    public long getDefaultTimeoutSecs() {
        return defaultTimeoutSecs;
    }
}
