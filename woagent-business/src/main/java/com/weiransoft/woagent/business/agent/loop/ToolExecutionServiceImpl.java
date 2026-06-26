package com.weiransoft.woagent.business.agent.loop;

import com.weiransoft.woagent.core.agent.loop.adapter.SpringAIToolAdapterImpl;
import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具执行服务实现
 *
 * 该类负责：
 * 1. 注册WoAgent的工具到SpringAIToolAdapter
 * 2. 执行工具调用
 * 3. 处理工具执行结果
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class ToolExecutionServiceImpl implements SpringAIToolAdapterImpl.ToolExecutionService {

    private static final Logger log = LoggerFactory.getLogger(ToolExecutionServiceImpl.class);

    /**
     * WoAgent工具执行器
     */
    @Autowired
    private com.weiransoft.woagent.business.tools.ToolExecutor toolExecutor;

    /**
     * WoAgent工具注册表
     */
    @Autowired
    private com.weiransoft.woagent.business.tools.ToolRegistry toolRegistry;

    /**
     * Spring AI Tool适配器
     */
    @Autowired
    private SpringAIToolAdapterImpl springAIToolAdapter;

    /**
     * 工具注册映射
     * key: 工具名称
     * value: WoAgent Tool
     */
    private final Map<String, Tool> registeredTools = new ConcurrentHashMap<>();

    /**
     * 初始化方法
     * 将WoAgent的工具注册到SpringAIToolAdapter
     */
    @PostConstruct
    public void init() {
        registerTools();
    }

    /**
     * 注册所有工具到适配器
     */
    private void registerTools() {
        try {
            toolRegistry.getAllTools()
                    .doOnNext(tool -> {
                        registeredTools.put(tool.getName(), tool);
                        springAIToolAdapter.adapt(tool);
                        log.info("注册工具到SpringAIToolAdapter: toolName={}", tool.getName());
                    })
                    .doOnComplete(() -> log.info("工具注册完成: total={}", registeredTools.size()))
                    .doOnError(e -> log.error("注册工具失败: {}", e.getMessage(), e))
                    .subscribe();
        } catch (Exception e) {
            log.error("注册工具失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 注册单个工具
     */
    public void registerTool(Tool tool) {
        if (tool != null && tool.getName() != null) {
            registeredTools.put(tool.getName(), tool);
            springAIToolAdapter.adapt(tool);
            log.info("注册工具: toolName={}", tool.getName());
        }
    }

    /**
     * 注销工具
     */
    public void unregisterTool(String toolName) {
        if (toolName != null) {
            registeredTools.remove(toolName);
            log.info("注销工具: toolName={}", toolName);
        }
    }

    /**
     * 执行工具
     */
    @Override
    public Mono<ToolResult> execute(String toolName, ToolExecutionContext context) {
        log.debug("执行工具: toolName={}, context={}", toolName, context);

        if (!registeredTools.containsKey(toolName)) {
            log.warn("工具未注册: toolName={}", toolName);
            return Mono.just(ToolResult.notFound(toolName, "工具未注册: " + toolName));
        }

        try {
            Map<String, Object> params = context != null && context.getParameters() != null ?
                    context.getParameters() : Map.of();

            return toolExecutor.execute(toolName, params)
                    .map(result -> {
                        if (result != null && result.isSuccess()) {
                            return result;
                        }
                        return ToolResult.failure(
                                result.getToolName() != null ? result.getToolName() : toolName,
                                result.getError() != null ? result.getError() : "Unknown error",
                                0);
                    })
                    .onErrorResume(e -> {
                        log.error("工具执行异常: toolName={}, error={}", toolName, e.getMessage(), e);
                        return Mono.just(ToolResult.failure(toolName, e.getMessage(), 0));
                    });
        } catch (Exception e) {
            log.error("工具执行失败: toolName={}, error={}", toolName, e.getMessage(), e);
            return Mono.just(ToolResult.failure(toolName, e.getMessage(), 0));
        }
    }

    /**
     * 获取已注册的工具列表
     */
    public List<String> getRegisteredToolNames() {
        return List.copyOf(registeredTools.keySet());
    }

    /**
     * 检查工具是否已注册
     */
    public boolean isToolRegistered(String toolName) {
        return registeredTools.containsKey(toolName);
    }
}