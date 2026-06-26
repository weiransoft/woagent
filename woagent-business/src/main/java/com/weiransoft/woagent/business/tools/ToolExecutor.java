package com.weiransoft.woagent.business.tools;

import com.weiransoft.woagent.core.tool.Tool;
import com.weiransoft.woagent.core.tool.ToolExecutionContext;
import com.weiransoft.woagent.core.tool.ToolResult;
import com.weiransoft.woagent.core.security.tools.ToolPermissionChecker;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.security.tools.ToolSecurityCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * 工具执行器
 * 执行工具操作，管理执行流程
 * 
 * 根据工具系统模块 PRD，ToolExecutor 负责：
 * - 工具执行：执行工具操作
 * - 权限检查：检查工具执行权限
 * - 超时处理：处理工具执行超时
 * - 执行统计：记录执行统计信息
 * 
 * 线程安全说明：
 * - 所有操作都是响应式的，支持异步处理
 * - 使用 LongAdder 保证统计数据的线程安全和性能
 */
@Component
public class ToolExecutor {

    private static final Logger logger = LoggerFactory.getLogger(ToolExecutor.class);

    /**
     * 默认超时时间（毫秒）
     */
    private static final long DEFAULT_TIMEOUT_MS = 30000;

    /**
     * 最大重试次数
     */
    private static final int MAX_RETRY_ATTEMPTS = 3;

    /**
     * 初始重试间隔（毫秒）
     */
    private static final long INITIAL_RETRY_INTERVAL_MS = 100;

    /**
     * 最大重试间隔（毫秒）
     */
    private static final long MAX_RETRY_INTERVAL_MS = 5000;

    /**
     * 工具注册表
     */
    private final ToolRegistry registry;

    /**
     * 执行统计（使用 LongAdder 提高并发性能）
     */
    private final LongAdder totalExecutions;
    private final LongAdder successCount;
    private final LongAdder failureCount;
    private final LongAdder totalExecutionTime;
    
    /**
     * 工具安全检查
     */
    private final ToolPermissionChecker toolSecurityCheck;

    /**
     * 构造方法，通过构造器注入依赖
     * @param registry 工具注册表
     * @param toolSecurityCheck 工具安全检查
     */
    public ToolExecutor(ToolRegistry registry, ToolPermissionChecker toolSecurityCheck) {
        this.registry = registry;
        this.toolSecurityCheck = toolSecurityCheck;
        this.totalExecutions = new LongAdder();
        this.successCount = new LongAdder();
        this.failureCount = new LongAdder();
        this.totalExecutionTime = new LongAdder();
    }

    /**
     * 执行工具（默认用户）
     * 
     * @param toolName 工具名称
     * @param parameters 执行参数
     * @return 执行结果 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.TOOL_CALL_START,
            message = "执行工具：#toolName",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    public Mono<ToolResult> execute(String toolName, Map<String, Object> parameters) {
        return execute("system", toolName, parameters);
    }

    /**
     * 执行工具（指定用户）
     * 
     * @param userId 用户 ID
     * @param toolName 工具名称
     * @param parameters 执行参数
     * @return 执行结果 Mono
     */
    @Observe(
            eventType = ObserverEvent.EventType.TOOL_CALL_START,
            message = "执行工具：#toolName, userId=#userId",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true
    )
    @ToolSecurityCheck(toolId = "#toolName")
    public Mono<ToolResult> execute(String userId, String toolName, Map<String, Object> parameters) {
        long startTime = System.currentTimeMillis();
        totalExecutions.increment();

        return registry.getTool(toolName)
                .flatMap(tool -> executeTool(userId, tool, parameters, startTime))
                .switchIfEmpty(Mono.defer(() -> {
                    failureCount.increment();
                    return Mono.just(ToolResult.notFound(toolName, toolName));
                }));
    }

    /**
     * 执行工具的核心逻辑（指定用户）
     * 
     * @param userId 用户 ID
     * @param tool 工具实例
     * @param parameters 执行参数
     * @param startTime 开始时间
     * @return 执行结果 Mono
     */
    private Mono<ToolResult> executeTool(String userId, Tool tool, Map<String, Object> parameters, long startTime) {
        String toolName = tool.getName();
        String toolId = tool.getToolId();

        // 验证参数
        String validationError = tool.validateParameters(parameters);
        if (validationError != null) {
            failureCount.increment();
            return Mono.just(ToolResult.invalidInput(toolId, toolName, validationError));
        }

        // 权限检查（传入用户 ID）
        if (tool.isDangerous() && toolSecurityCheck != null) {
            return checkPermissionAndExecute(userId, tool, parameters, startTime);
        }

        // 直接执行
        return doExecute(tool, parameters, startTime);
    }

    /**
     * 检查权限并执行（指定用户）
     */
    private Mono<ToolResult> checkPermissionAndExecute(String userId, Tool tool, Map<String, Object> parameters, long startTime) {
        String toolId = tool.getToolId();
        String toolName = tool.getName();

        return Mono.fromCallable(() -> {
                boolean hasPermission;
                if (toolSecurityCheck != null) {
                    hasPermission = toolSecurityCheck.checkPermission(userId, toolName, parameters);
                } else {
                    hasPermission = true; // 没有安全检查器时默认允许
                }
                if (!hasPermission) {
                    failureCount.increment();
                    logger.warn("用户 {} 权限不足，拒绝执行工具 {}", userId, toolName);
                    return ToolResult.permissionDenied(toolId, toolName);
                }
                logger.debug("用户 {} 权限验证通过，执行工具 {}", userId, toolName);
                return null; // 继续执行
            })
            .flatMap(result -> {
                if (result != null) {
                    return Mono.just(result);
                }
                return doExecute(tool, parameters, startTime);
            })
            .onErrorResume(e -> {
                logger.error("权限检查失败：{} - {}", toolName, e.getMessage());
                failureCount.increment();
                return Mono.just(ToolResult.failure(toolId, toolName, 
                        "权限检查失败：" + e.getMessage(), System.currentTimeMillis() - startTime));
            });
    }

    /**
     * 执行工具（带超时和指数退避重试）
     */
    private Mono<ToolResult> doExecute(Tool tool, Map<String, Object> parameters, long startTime) {
        String toolId = tool.getToolId();
        String toolName = tool.getName();
        long timeoutMs = tool.getTimeoutMs() > 0 ? tool.getTimeoutMs() : DEFAULT_TIMEOUT_MS;

        // 创建执行上下文
        ToolExecutionContext context = ToolExecutionContext.builder()
                .toolId(toolId)
                .parameters(parameters)
                .timeoutMs(timeoutMs)
                .build();

        return tool.execute(context)
                .timeout(Duration.ofMillis(timeoutMs))
                .retryWhen(Retry.backoff(MAX_RETRY_ATTEMPTS, Duration.ofMillis(INITIAL_RETRY_INTERVAL_MS))
                        .maxBackoff(Duration.ofMillis(MAX_RETRY_INTERVAL_MS))
                        .filter(this::isRetryableException)
                        .doBeforeRetry(retrySignal -> 
                                logger.warn("工具执行重试: {} (第{}次)", toolName, retrySignal.totalRetries() + 1)))
                .onErrorResume(e -> handleExecutionError(e, toolId, toolName, startTime))
                .doOnNext(result -> recordResult(result, tool, startTime));
    }

    /**
     * 判断异常是否可重试
     */
    private boolean isRetryableException(Throwable e) {
        // 超时、网络错误等可重试
        return e instanceof java.util.concurrent.TimeoutException ||
               e instanceof java.io.IOException ||
               e.getMessage() != null && (
                       e.getMessage().contains("timeout") ||
                       e.getMessage().contains("connection") ||
                       e.getMessage().contains("temporarily unavailable"));
    }

    /**
     * 处理执行错误
     */
    private Mono<ToolResult> handleExecutionError(Throwable e, String toolId, String toolName, long startTime) {
        long executionTime = System.currentTimeMillis() - startTime;
        failureCount.increment();

        if (e instanceof java.util.concurrent.TimeoutException) {
            return Mono.just(ToolResult.timeout(toolId, toolName, executionTime));
        }

        logger.error("工具执行失败: {} - {}", toolName, e.getMessage());
        return Mono.just(ToolResult.failure(toolId, toolName, e.getMessage(), executionTime));
    }

    /**
     * 记录执行结果
     */
    private void recordResult(ToolResult result, Tool tool, long startTime) {
        long executionTime = System.currentTimeMillis() - startTime;
        
        if (result.isSuccess()) {
            successCount.increment();
        } else {
            failureCount.increment();
        }
        
        totalExecutionTime.add(executionTime);
        
        // 添加元数据
        result.addMetadata("executionTime", executionTime);
        result.addMetadata("toolVersion", tool.getVersion());
        result.addMetadata("toolCategory", tool.getCategory());
    }

    /**
     * 批量执行工具
     * 
     * @param executions 执行请求列表
     * @return 执行结果列表 Flux
     */
    public Flux<ToolResult> executeBatch(List<ToolExecutionRequest> executions) {
        return Flux.fromIterable(executions)
                .flatMap(req -> execute(req.getToolName(), req.getParameters()));
    }

    /**
     * 并行执行工具
     * 
     * @param executions 执行请求列表
     * @param maxConcurrency 最大并发数
     * @return 执行结果列表 Flux
     */
    public Flux<ToolResult> executeParallel(List<ToolExecutionRequest> executions, int maxConcurrency) {
        return Flux.fromIterable(executions)
                .flatMap(req -> execute(req.getToolName(), req.getParameters()), maxConcurrency);
    }

    /**
     * 获取执行统计
     * 
     * @return 执行统计 Mono
     */
    public Mono<ExecutionStats> getStats() {
        return Mono.fromCallable(() -> {
            ExecutionStats stats = new ExecutionStats();
            stats.setTotalExecutions(totalExecutions.sum());
            stats.setSuccessCount(successCount.sum());
            stats.setFailureCount(failureCount.sum());
            stats.setTotalExecutionTime(totalExecutionTime.sum());
            
            long total = totalExecutions.sum();
            if (total > 0) {
                stats.setAverageExecutionTime(totalExecutionTime.sum() / total);
                stats.setSuccessRate((double) successCount.sum() / total);
            }
            
            return stats;
        });
    }

    /**
     * 重置统计
     */
    public void resetStats() {
        totalExecutions.reset();
        successCount.reset();
        failureCount.reset();
        totalExecutionTime.reset();
        logger.info("重置执行统计");
    }

    /**
     * 获取所有可用工具
     * 
     * @return 工具名称和描述映射 Mono
     */
    public Mono<Map<String, String>> getAllTools() {
        return registry.getAllToolNames()
                .map(toolNames -> {
                    Map<String, String> toolsMap = new ConcurrentHashMap<>();
                    for (String name : toolNames) {
                        registry.getTool(name)
                                .map(tool -> {
                                    toolsMap.put(name, tool.getDescription());
                                    return true;
                                })
                                .subscribe(
                                        success -> logger.debug("获取工具信息: {}", name),
                                        error -> logger.warn("获取工具信息失败: {}", name)
                                );
                    }
                    logger.info("获取到 {} 个可用工具", toolsMap.size());
                    return toolsMap;
                });
    }

    /**
     * 获取工具详情
     * 
     * @param toolName 工具名称
     * @return 工具详情 Mono
     */
    public Mono<Map<String, Object>> getToolInfo(String toolName) {
        return registry.getTool(toolName)
                .map(tool -> {
                    Map<String, Object> info = new ConcurrentHashMap<>();
                    info.put("toolId", tool.getToolId());
                    info.put("name", tool.getName());
                    info.put("description", tool.getDescription());
                    info.put("version", tool.getVersion());
                    info.put("type", tool.getType());
                    info.put("category", tool.getCategory());
                    info.put("dangerous", tool.isDangerous());
                    info.put("timeoutMs", tool.getTimeoutMs());
                    info.put("example", tool.getExample());
                    info.put("parameters", tool.getParameters());
                    logger.info("获取工具详情: {}", toolName);
                    return info;
                });
    }

    /**
     * 执行请求类
     */
    public static class ToolExecutionRequest {
        private String toolName;
        private Map<String, Object> parameters;

        public ToolExecutionRequest() {
            this.parameters = new ConcurrentHashMap<>();
        }

        public ToolExecutionRequest(String toolName, Map<String, Object> parameters) {
            this.toolName = toolName;
            this.parameters = parameters != null ? new ConcurrentHashMap<>(parameters) : new ConcurrentHashMap<>();
        }

        public String getToolName() { return toolName; }
        public void setToolName(String toolName) { this.toolName = toolName; }
        public Map<String, Object> getParameters() { return parameters; }
        public void setParameters(Map<String, Object> parameters) { this.parameters = parameters; }

        public ToolExecutionRequest addParameter(String key, Object value) {
            parameters.put(key, value);
            return this;
        }
    }

    /**
     * 执行统计类
     */
    public static class ExecutionStats {
        private long totalExecutions;
        private long successCount;
        private long failureCount;
        private long totalExecutionTime;
        private double averageExecutionTime;
        private double successRate;

        // Getters and Setters
        public long getTotalExecutions() { return totalExecutions; }
        public void setTotalExecutions(long totalExecutions) { this.totalExecutions = totalExecutions; }
        public long getSuccessCount() { return successCount; }
        public void setSuccessCount(long successCount) { this.successCount = successCount; }
        public long getFailureCount() { return failureCount; }
        public void setFailureCount(long failureCount) { this.failureCount = failureCount; }
        public long getTotalExecutionTime() { return totalExecutionTime; }
        public void setTotalExecutionTime(long totalExecutionTime) { this.totalExecutionTime = totalExecutionTime; }
        public double getAverageExecutionTime() { return averageExecutionTime; }
        public void setAverageExecutionTime(double averageExecutionTime) { this.averageExecutionTime = averageExecutionTime; }
        public double getSuccessRate() { return successRate; }
        public void setSuccessRate(double successRate) { this.successRate = successRate; }
    }
}
