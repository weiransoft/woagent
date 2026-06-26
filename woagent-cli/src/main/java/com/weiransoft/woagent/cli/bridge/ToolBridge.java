package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.business.tools.ToolExecutor;
import com.weiransoft.woagent.business.tools.ToolRegistry;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolResult;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 工具服务桥接
 * 精确映射到 ToolRegistry 和 ToolExecutor
 * 
 * 审计验证：ToolRegistry.java, ToolExecutor.java (woagent-business/woagent-plugins)
 * @since 1.0.0
 */
public class ToolBridge {

    private final ToolRegistry toolRegistry;
    private final ToolExecutor toolExecutor;

    /**
     * 构造函数
     * 
     * @param toolRegistry 工具注册表
     * @param toolExecutor 工具执行器
     */
    public ToolBridge(ToolRegistry toolRegistry, ToolExecutor toolExecutor) {
        this.toolRegistry = toolRegistry;
        this.toolExecutor = toolExecutor;
    }

    /**
     * 默认构造函数（用于非 Spring 环境）
     */
    public ToolBridge() {
        this.toolRegistry = null;
        this.toolExecutor = null;
    }

    /**
     * CLI: 列出所有工具
     * 映射：ToolRegistry.getAllTools()
     * 
     * @return 工具列表 Flux
     */
    public reactor.core.publisher.Flux<Tool> listTools() {
        if (toolRegistry == null) {
            return reactor.core.publisher.Flux.empty();
        }
        return toolRegistry.getAllTools();
    }

    /**
     * CLI: 搜索工具
     * 通过关键词过滤工具
     * 
     * @param keyword 搜索关键词
     * @return 匹配的工具列表 Flux
     */
    public reactor.core.publisher.Flux<Tool> searchTools(String keyword) {
        if (toolRegistry == null) {
            return reactor.core.publisher.Flux.empty();
        }
        return toolRegistry.getAllTools()
            .filter(tool -> {
                String name = tool.getName();
                String description = tool.getDescription();
                String category = tool.getCategory();
                return (name != null && name.contains(keyword)) ||
                       (description != null && description.contains(keyword)) ||
                       (category != null && category.contains(keyword));
            });
    }

    /**
     * CLI: 获取工具详情
     * 
     * @param toolName 工具名称
     * @return 工具 Mono
     */
    public Mono<Tool> getTool(String toolName) {
        if (toolRegistry == null) {
            return Mono.empty();
        }
        return toolRegistry.getTool(toolName);
    }

    /**
     * CLI: 执行工具
     * 映射：ToolExecutor.execute(userId, toolName, parameters)
     * 
     * @param toolName 工具名称
     * @param parameters 执行参数
     * @param userId 用户 ID（用于权限检查）
     * @return 执行结果 Mono
     */
    public Mono<ToolResult> executeTool(String toolName, Map<String, Object> parameters, String userId) {
        if (toolExecutor == null) {
            return Mono.error(new UnsupportedOperationException("ToolExecutor 不可用"));
        }
        if (toolRegistry == null) {
            return Mono.error(new UnsupportedOperationException("ToolRegistry 不可用"));
        }
        
        // 先检查工具是否存在
        return toolRegistry.getTool(toolName)
            .switchIfEmpty(Mono.error(new IllegalArgumentException("工具不存在：" + toolName)))
            .flatMap(tool -> {
                // 执行工具（注意参数顺序：userId, toolName, parameters）
                return toolExecutor.execute(userId, toolName, parameters);
            });
    }

    /**
     * CLI: 按分类获取工具
     * 
     * @param category 工具分类
     * @return 工具列表 Flux
     */
    public reactor.core.publisher.Flux<Tool> getToolsByCategory(String category) {
        if (toolRegistry == null) {
            return reactor.core.publisher.Flux.empty();
        }
        return toolRegistry.getToolsByCategory(category);
    }

    /**
     * CLI: 检查工具是否存在
     * 
     * @param toolName 工具名称
     * @return 是否存在 Mono
     */
    public Mono<Boolean> toolExists(String toolName) {
        if (toolRegistry == null) {
            return Mono.just(false);
        }
        return toolRegistry.exists(toolName);
    }

    /**
     * 获取 ToolRegistry 实例
     * 
     * @return ToolRegistry 实例
     */
    public ToolRegistry getToolRegistry() {
        return toolRegistry;
    }

    /**
     * 获取 ToolExecutor 实例
     * 
     * @return ToolExecutor 实例
     */
    public ToolExecutor getToolExecutor() {
        return toolExecutor;
    }
}
