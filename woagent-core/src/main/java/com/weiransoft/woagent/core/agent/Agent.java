package com.weiransoft.woagent.core.agent;

import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 智能体接口
 */
public interface Agent {

    /**
     * 获取智能体ID
     * @return 智能体ID
     */
    String getAgentId();

    /**
     * 获取智能体名称
     * @return 智能体名称
     */
    String getAgentName();

    /**
     * 获取智能体类型
     * @return 智能体类型
     */
    String getAgentType();

    /**
     * 初始化智能体
     * @param config 配置
     * @return 是否成功
     */
    Mono<Boolean> initialize(Map<String, Object> config);

    /**
     * 启动智能体
     * @return 是否成功
     */
    Mono<Boolean> start();

    /**
     * 停止智能体
     * @return 是否成功
     */
    Mono<Boolean> stop();

    /**
     * 执行任务
     * @param task 任务
     * @param config 配置
     * @return 执行结果
     */
    Mono<AgentResponse> execute(AgentTask task, Map<String, Object> config);

    /**
     * 获取智能体状态
     * @return 智能体状态
     */
    Mono<AgentStatus> getStatus();

    /**
     * 更新智能体配置
     * @param config 配置
     * @return 是否成功
     */
    Mono<Boolean> updateConfig(Map<String, Object> config);

    /**
     * 获取智能体配置
     * @return 智能体配置
     */
    Mono<Map<String, Object>> getConfig();
}
