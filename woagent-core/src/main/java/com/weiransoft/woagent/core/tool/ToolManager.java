package com.weiransoft.woagent.core.tool;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 工具管理器接口
 * 定义工具的注册、查询和生命周期管理能力
 * 供 woagent-plugins 等上层模块依赖，避免循环依赖 woagent-business
 *
 * @since 1.0.0
 */
public interface ToolManager {

    /**
     * 注册工具到管理器
     *
     * @param tool 待注册的工具实例
     * @return 注册结果：true 表示注册成功，false 表示工具已存在
     */
    Mono<Boolean> registerTool(Tool tool);

    /**
     * 注销工具
     *
     * @param toolName 工具名称
     * @return 注销结果：true 表示注销成功
     */
    Mono<Boolean> unregisterTool(String toolName);

    /**
     * 根据名称获取工具
     *
     * @param toolName 工具名称
     * @return 工具实例
     */
    Mono<Tool> getTool(String toolName);

    /**
     * 获取所有已注册的工具
     *
     * @return 工具流
     */
    Flux<Tool> getAllTools();

    /**
     * 检查工具是否已注册
     *
     * @param toolName 工具名称
     * @return 是否存在
     */
    Mono<Boolean> exists(String toolName);

    /**
     * 获取已注册工具的数量
     *
     * @return 工具数量
     */
    int getToolCount();

    /**
     * 获取所有已注册工具的名称列表
     *
     * @return 工具名称列表
     */
    Mono<List<String>> getAllToolNames();
}
