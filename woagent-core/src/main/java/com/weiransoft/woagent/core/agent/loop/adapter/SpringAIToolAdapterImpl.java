package com.weiransoft.woagent.core.agent.loop.adapter;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolParameter;
import com.weiransoft.woagent.core.tool.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Spring AI Tool 适配器实现
 *
 * 核心职责：将WoAgent的Tool系统适配到Spring AI的函数调用体系
 *
 * 实现细节：
 * 1. 将WoAgent的Tool转换为FunctionDefinition
 * 2. 通过ToolExecutionService执行工具
 * 3. 统一错误处理
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class SpringAIToolAdapterImpl implements SpringAIToolAdapter {

    private static final Logger log = LoggerFactory.getLogger(SpringAIToolAdapterImpl.class);

    /**
     * 工具执行服务
     * 抽象接口，用于解耦
     */
    @Autowired
    private ToolExecutionService toolExecutionService;

    /**
     * 函数定义缓存
     */
    private final Map<String, FunctionDefinition> functionDefinitionCache = new ConcurrentHashMap<>();

    /**
     * 函数元数据缓存
     */
    private final Map<String, FunctionMetadata> functionMetadataCache = new ConcurrentHashMap<>();

    @Override
    public FunctionDefinition adapt(Tool tool) {
        return functionDefinitionCache.computeIfAbsent(tool.getName(), name -> {
            log.info("创建FunctionDefinition适配器: toolName={}", name);
            // 同时创建并缓存 FunctionMetadata，确保 validateParameters 可以正常工作
            createFunctionMetadata(tool);
            return createFunctionDefinition(tool);
        });
    }

    @Override
    public List<FunctionDefinition> adaptAll(List<Tool> tools) {
        return tools.stream()
                .map(this::adapt)
                .collect(Collectors.toList());
    }

    @Override
    public String executeTool(String functionName, Map<String, Object> parameters) {
        log.info("执行工具调用: functionName={}, parameters={}", functionName, parameters);

        try {
            ToolExecutionContext context = ToolExecutionContext.builder()
                    .parameters(parameters)
                    .build();

            ToolResult result = toolExecutionService.execute(functionName, context).block();

            if (result != null && result.isSuccess()) {
                String output = result.getOutputString();
                log.info("工具执行成功: functionName={}, output长度={}", functionName, output != null ? output.length() : 0);
                return output != null ? output : "执行成功";
            } else {
                String error = result != null ? result.getError() : "Unknown error";
                log.warn("工具执行失败: functionName={}, error={}", functionName, error);
                return "Error: " + error;
            }
        } catch (Exception e) {
            log.error("工具执行异常: functionName={}, error={}", functionName, e.getMessage(), e);
            return "Error: " + e.getMessage();
        }
    }

    @Override
    public FunctionMetadata createFunctionMetadata(Tool tool) {
        return functionMetadataCache.computeIfAbsent(tool.getName(), name -> {
            Map<String, ParameterDefinition> paramMetadata = new HashMap<>();

            List<ToolParameter> params = tool.getParameters();
            if (params != null) {
                for (ToolParameter param : params) {
                    paramMetadata.put(param.getName(), new ParameterDefinition(
                            param.getName(),
                            param.getType() != null ? param.getType() : "string",
                            param.getDescription() != null ? param.getDescription() : "",
                            param.isRequired(),
                            param.getDefaultValue()
                    ));
                }
            }

            return new FunctionMetadata(
                    tool.getName(),
                    tool.getDescription(),
                    paramMetadata,
                    tool.isDangerous(),
                    tool.getCategory()
            );
        });
    }

    @Override
    public boolean validateParameters(String functionName, Map<String, Object> parameters) {
        FunctionMetadata metadata = functionMetadataCache.get(functionName);
        if (metadata == null) {
            return true;
        }

        for (Map.Entry<String, ParameterDefinition> entry : metadata.parameters().entrySet()) {
            String paramName = entry.getKey();
            ParameterDefinition paramDef = entry.getValue();

            if (paramDef.required() && !parameters.containsKey(paramName)) {
                log.warn("缺少必需参数: functionName={}, paramName={}", functionName, paramName);
                return false;
            }
        }

        return true;
    }

    @Override
    public List<String> getSupportedToolNames() {
        return new java.util.ArrayList<>(functionDefinitionCache.keySet());
    }

    @Override
    public boolean isToolSupported(String toolName) {
        return functionDefinitionCache.containsKey(toolName);
    }

    /**
     * 创建FunctionDefinition
     */
    private FunctionDefinition createFunctionDefinition(Tool tool) {
        Map<String, ParameterDefinition> paramDefs = new HashMap<>();

        List<ToolParameter> params = tool.getParameters();
        if (params != null) {
            for (ToolParameter param : params) {
                paramDefs.put(param.getName(), new ParameterDefinition(
                        param.getName(),
                        param.getType() != null ? param.getType() : "string",
                        param.getDescription() != null ? param.getDescription() : "",
                        param.isRequired(),
                        param.getDefaultValue()
                ));
            }
        }

        String toolName = tool.getName();

        return new FunctionDefinition(
                toolName,
                tool.getDescription(),
                paramDefs,
                paramsMap -> executeTool(toolName, paramsMap)
        );
    }

    /**
     * 工具执行服务接口
     * 定义在core模块，解耦具体的工具执行实现
     */
    public interface ToolExecutionService {
        reactor.core.publisher.Mono<ToolResult> execute(String toolName, ToolExecutionContext context);
    }
}