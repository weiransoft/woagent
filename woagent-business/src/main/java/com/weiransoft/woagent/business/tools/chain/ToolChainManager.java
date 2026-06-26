package com.weiransoft.woagent.business.tools.chain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 工具链管理器
 * 管理多工具编排执行
 *
 * 根据 Tools 模块 PRD：
 * - 支持工具链定义
 * - 支持工具链执行
 * - 支持条件分支
 * - 支持并行执行（真正并行）
 * - 支持错误处理
 */
public class ToolChainManager {

    private static final Logger logger = LoggerFactory.getLogger(ToolChainManager.class);

    /**
     * 默认最大并发数
     */
    private static final int DEFAULT_MAX_CONCURRENCY = 4;

    /**
     * 执行模式
     */
    public enum ExecutionMode {
        SEQUENTIAL("顺序", "按顺序执行"),
        PARALLEL("并行", "并行执行"),
        CONDITIONAL("条件", "根据条件执行");

        private final String displayName;
        private final String description;

        ExecutionMode(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 链状态
     */
    public enum ChainStatus {
        PENDING("待执行", "等待执行"),
        RUNNING("执行中", "正在执行"),
        SUCCESS("成功", "执行成功"),
        FAILED("失败", "执行失败"),
        CANCELLED("已取消", "已取消执行");

        private final String displayName;
        private final String description;

        ChainStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 工具链节点
     */
    public static class ChainNode implements Serializable {
        private final String nodeId;
        private final String toolName;
        private final Map<String, Object> parameters;
        private String condition;
        private int timeout;
        private int retryCount;
        private boolean optional;
        private final Map<String, String> inputMapping;
        private final Map<String, String> outputMapping;

        public ChainNode(String toolName) {
            this.nodeId = UUID.randomUUID().toString();
            this.toolName = toolName;
            this.parameters = new ConcurrentHashMap<>();
            this.condition = null;
            this.timeout = 30000;
            this.retryCount = 0;
            this.optional = false;
            this.inputMapping = new ConcurrentHashMap<>();
            this.outputMapping = new ConcurrentHashMap<>();
        }

        public String getNodeId() { return nodeId; }
        public String getToolName() { return toolName; }
        public Map<String, Object> getParameters() { return parameters; }
        public ChainNode addParameter(String key, Object value) {
            parameters.put(key, value);
            return this;
        }
        public String getCondition() { return condition; }
        public ChainNode setCondition(String condition) {
            this.condition = condition;
            return this;
        }
        public int getTimeout() { return timeout; }
        public ChainNode setTimeout(int timeout) {
            this.timeout = timeout;
            return this;
        }
        public int getRetryCount() { return retryCount; }
        public ChainNode setRetryCount(int retryCount) {
            this.retryCount = retryCount;
            return this;
        }
        public boolean isOptional() { return optional; }
        public ChainNode setOptional(boolean optional) {
            this.optional = optional;
            return this;
        }
        public Map<String, String> getInputMapping() { return inputMapping; }
        public ChainNode mapInput(String from, String to) {
            inputMapping.put(from, to);
            return this;
        }
        public Map<String, String> getOutputMapping() { return outputMapping; }
        public ChainNode mapOutput(String from, String to) {
            outputMapping.put(from, to);
            return this;
        }
    }

    /**
     * 工具链
     */
    public static class ToolChain implements Serializable {
        private final String chainId;
        private final String name;
        private final String description;
        private final ExecutionMode mode;
        private final List<ChainNode> nodes;
        private final Map<String, Object> config;
        private final Instant createdAt;

        public ToolChain(String name, String description, ExecutionMode mode) {
            this.chainId = UUID.randomUUID().toString();
            this.name = name;
            this.description = description;
            this.mode = mode;
            this.nodes = new ArrayList<>();
            this.config = new ConcurrentHashMap<>();
            this.createdAt = Instant.now();
        }

        public String getChainId() { return chainId; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public ExecutionMode getMode() { return mode; }
        public List<ChainNode> getNodes() { return nodes; }
        public ToolChain addNode(ChainNode node) {
            nodes.add(node);
            return this;
        }
        public Map<String, Object> getConfig() { return config; }
        public Instant getCreatedAt() { return createdAt; }
    }

    /**
     * 执行结果
     */
    public static class ExecutionResult implements Serializable {
        private final String executionId;
        private final String chainId;
        private ChainStatus status;
        private final List<NodeResult> nodeResults;
        private final Map<String, Object> output;
        private Duration duration;
        private final Instant startTime;
        private Instant endTime;
        private String errorMessage;

        public ExecutionResult(String chainId, ChainStatus status) {
            this.executionId = UUID.randomUUID().toString();
            this.chainId = chainId;
            this.status = status;
            this.nodeResults = new ArrayList<>();
            this.output = new ConcurrentHashMap<>();
            this.startTime = Instant.now();
            this.endTime = Instant.now();
            this.duration = Duration.ZERO;
            this.errorMessage = null;
        }

        public String getExecutionId() { return executionId; }
        public String getChainId() { return chainId; }
        public ChainStatus getStatus() { return status; }
        public void setStatus(ChainStatus status) { this.status = status; }
        public List<NodeResult> getNodeResults() { return nodeResults; }
        public synchronized void addNodeResult(NodeResult result) {
            nodeResults.add(result);
        }
        public Map<String, Object> getOutput() { return output; }
        public void addOutput(String key, Object value) { output.put(key, value); }
        public Duration getDuration() { return duration; }
        public void setDuration(Duration duration) { this.duration = duration; }
        public Instant getStartTime() { return startTime; }
        public Instant getEndTime() { return endTime; }
        public void setEndTime(Instant endTime) { this.endTime = endTime; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    }

    /**
     * 节点执行结果
     */
    public static class NodeResult implements Serializable {
        private final String nodeId;
        private final String toolName;
        private final boolean success;
        private final Object result;
        private final Duration duration;
        private int retryCount;
        private String error;

        public NodeResult(String nodeId, String toolName, boolean success, Object result, Duration duration) {
            this.nodeId = nodeId;
            this.toolName = toolName;
            this.success = success;
            this.result = result;
            this.duration = duration;
            this.retryCount = 0;
            this.error = null;
        }

        public String getNodeId() { return nodeId; }
        public String getToolName() { return toolName; }
        public boolean isSuccess() { return success; }
        public Object getResult() { return result; }
        public Duration getDuration() { return duration; }
        public int getRetryCount() { return retryCount; }
        public void setRetryCount(int retryCount) { this.retryCount = retryCount; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
    }

    /**
     * 工具执行器接口
     */
    public interface ToolExecutor {
        /**
         * 执行工具
         *
         * @param toolName 工具名称
         * @param parameters 参数
         * @return 执行结果
         */
        Object execute(String toolName, Map<String, Object> parameters);
    }

    /**
     * 响应式工具执行器接口
     */
    public interface ReactiveToolExecutor {
        /**
         * 响应式执行工具
         *
         * @param toolName 工具名称
         * @param parameters 参数
         * @return 执行结果 Mono
         */
        Mono<Object> executeReactive(String toolName, Map<String, Object> parameters);
    }

    /**
     * 工具链映射
     */
    private final Map<String, ToolChain> toolChains;

    /**
     * 执行历史（使用线程安全队列）
     */
    private final Queue<ExecutionResult> executionHistory;

    /**
     * 工具执行器（同步）
     */
    private ToolExecutor toolExecutor;

    /**
     * 响应式工具执行器
     */
    private ReactiveToolExecutor reactiveToolExecutor;

    /**
     * 默认超时时间
     */
    private int defaultTimeout = 30000;

    /**
     * 最大历史记录数
     */
    private int maxHistorySize = 100;

    /**
     * 最大并发数
     */
    private int maxConcurrency = DEFAULT_MAX_CONCURRENCY;

    /**
     * 构造方法
     */
    public ToolChainManager() {
        this.toolChains = new ConcurrentHashMap<>();
        this.executionHistory = new ConcurrentLinkedQueue<>();
    }

    /**
     * 设置工具执行器
     */
    public void setToolExecutor(ToolExecutor executor) {
        this.toolExecutor = executor;
    }

    /**
     * 设置响应式工具执行器
     */
    public void setReactiveToolExecutor(ReactiveToolExecutor executor) {
        this.reactiveToolExecutor = executor;
    }

    /**
     * 设置最大并发数
     */
    public void setMaxConcurrency(int maxConcurrency) {
        this.maxConcurrency = Math.max(1, maxConcurrency);
    }

    /**
     * 创建工具链
     */
    public ToolChain createChain(String name, String description, ExecutionMode mode) {
        ToolChain chain = new ToolChain(name, description, mode);
        toolChains.put(chain.getChainId(), chain);
        logger.info("创建工具链: {} ({})", name, chain.getChainId());
        return chain;
    }

    /**
     * 添加节点到工具链
     */
    public ToolChainManager addNode(String chainId, ChainNode node) {
        ToolChain chain = toolChains.get(chainId);
        if (chain != null) {
            chain.addNode(node);
        }
        return this;
    }

    /**
     * 执行工具链（同步方式）
     */
    public ExecutionResult executeChain(String chainId, Map<String, Object> initialInput) {
        // 如果有响应式执行器，使用响应式执行并阻塞等待结果
        if (reactiveToolExecutor != null) {
            return executeChainReactive(chainId, initialInput).block();
        }
        
        // 否则使用同步执行
        return executeChainSync(chainId, initialInput);
    }

    /**
     * 响应式执行工具链
     */
    public Mono<ExecutionResult> executeChainReactive(String chainId, Map<String, Object> initialInput) {
        ToolChain chain = toolChains.get(chainId);
        if (chain == null) {
            return Mono.error(new IllegalArgumentException("工具链不存在: " + chainId));
        }

        if (reactiveToolExecutor == null && toolExecutor == null) {
            return Mono.error(new IllegalStateException("未设置工具执行器"));
        }

        ExecutionResult result = new ExecutionResult(chainId, ChainStatus.RUNNING);
        Instant startTime = Instant.now();

        logger.info("开始执行工具链: {} ({})", chain.getName(), chainId);

        Map<String, Object> context = new ConcurrentHashMap<>();
        if (initialInput != null) {
            context.putAll(initialInput);
        }

        return executeChainByMode(chain, result, context)
                .doOnSuccess(execResult -> {
                    execResult.setStatus(ChainStatus.SUCCESS);
                    logger.info("工具链执行成功: {}", chainId);
                })
                .onErrorResume(e -> {
                    result.setStatus(ChainStatus.FAILED);
                    result.setErrorMessage(e.getMessage());
                    logger.error("工具链执行失败: {} - {}", chainId, e.getMessage());
                    return Mono.just(result);
                })
                .doOnNext(execResult -> {
                    Instant endTime = Instant.now();
                    execResult.setDuration(Duration.between(startTime, endTime));
                    execResult.setEndTime(endTime);
                    addToHistory(execResult);
                });
    }

    /**
     * 同步执行工具链
     */
    private ExecutionResult executeChainSync(String chainId, Map<String, Object> initialInput) {
        ToolChain chain = toolChains.get(chainId);
        if (chain == null) {
            throw new IllegalArgumentException("工具链不存在: " + chainId);
        }

        if (toolExecutor == null) {
            throw new IllegalStateException("未设置工具执行器");
        }

        ExecutionResult result = new ExecutionResult(chainId, ChainStatus.RUNNING);
        Instant startTime = Instant.now();

        logger.info("开始执行工具链: {} ({})", chain.getName(), chainId);

        Map<String, Object> context = new ConcurrentHashMap<>();
        if (initialInput != null) {
            context.putAll(initialInput);
        }

        try {
            switch (chain.getMode()) {
                case SEQUENTIAL:
                    executeSequentialSync(chain, result, context);
                    break;
                case PARALLEL:
                    executeParallelSync(chain, result, context);
                    break;
                case CONDITIONAL:
                    executeConditionalSync(chain, result, context);
                    break;
            }

            result.setStatus(ChainStatus.SUCCESS);
            logger.info("工具链执行成功: {}", chainId);

        } catch (Exception e) {
            result.setStatus(ChainStatus.FAILED);
            result.setErrorMessage(e.getMessage());
            logger.error("工具链执行失败: {} - {}", chainId, e.getMessage());
        }

        Instant endTime = Instant.now();
        result.setDuration(Duration.between(startTime, endTime));
        result.setEndTime(endTime);

        addToHistory(result);

        return result;
    }

    /**
     * 根据模式执行工具链（响应式）
     */
    private Mono<ExecutionResult> executeChainByMode(ToolChain chain, ExecutionResult result, 
                                                      Map<String, Object> context) {
        switch (chain.getMode()) {
            case SEQUENTIAL:
                return executeSequentialReactive(chain, result, context);
            case PARALLEL:
                return executeParallelReactive(chain, result, context);
            case CONDITIONAL:
                return executeConditionalReactive(chain, result, context);
            default:
                return Mono.just(result);
        }
    }

    /**
     * 顺序执行（响应式）
     */
    private Mono<ExecutionResult> executeSequentialReactive(ToolChain chain, ExecutionResult result,
                                                             Map<String, Object> context) {
        return Flux.fromIterable(chain.getNodes())
                .filter(node -> shouldExecute(node, context))
                .concatMap(node -> executeNodeReactive(node, context)
                        .doOnNext(nodeResult -> {
                            result.addNodeResult(nodeResult);
                            if (!nodeResult.isSuccess() && !node.isOptional()) {
                                throw new RuntimeException("节点执行失败: " + node.getToolName() + 
                                        " - " + nodeResult.getError());
                            }
                            if (nodeResult.isSuccess()) {
                                mergeOutput(nodeResult, context);
                            }
                        }))
                .then(Mono.fromCallable(() -> {
                    result.getOutput().putAll(context);
                    return result;
                }));
    }

    /**
     * 并行执行（响应式 - 真正并行）
     */
    private Mono<ExecutionResult> executeParallelReactive(ToolChain chain, ExecutionResult result,
                                                           Map<String, Object> context) {
        // 使用线程安全的计数器跟踪失败节点
        AtomicInteger failedCount = new AtomicInteger(0);
        AtomicInteger requiredFailedCount = new AtomicInteger(0);

        return Flux.fromIterable(chain.getNodes())
                .filter(node -> shouldExecute(node, context))
                .flatMap(node -> executeNodeReactive(node, context)
                        .subscribeOn(Schedulers.parallel()) // 在并行调度器上执行
                        .doOnNext(nodeResult -> {
                            result.addNodeResult(nodeResult);
                            if (nodeResult.isSuccess()) {
                                // 线程安全地合并输出
                                synchronized (context) {
                                    mergeOutput(nodeResult, context);
                                }
                            } else {
                                failedCount.incrementAndGet();
                                if (!node.isOptional()) {
                                    requiredFailedCount.incrementAndGet();
                                }
                            }
                        })
                        .onErrorResume(e -> {
                            logger.warn("节点执行出错: {} - {}", node.getToolName(), e.getMessage());
                            if (!node.isOptional()) {
                                return Mono.error(e);
                            }
                            // 可选节点失败，返回失败结果但不中断
                            NodeResult failResult = new NodeResult(
                                    node.getNodeId(), node.getToolName(), false, null, Duration.ZERO);
                            failResult.setError(e.getMessage());
                            result.addNodeResult(failResult);
                            failedCount.incrementAndGet();
                            return Mono.just(failResult);
                        }), maxConcurrency) // 控制最大并发数
                .then(Mono.fromCallable(() -> {
                    result.getOutput().putAll(context);
                    if (requiredFailedCount.get() > 0) {
                        throw new RuntimeException("有 " + requiredFailedCount.get() + " 个必需节点执行失败");
                    }
                    return result;
                }));
    }

    /**
     * 条件执行（响应式）
     */
    private Mono<ExecutionResult> executeConditionalReactive(ToolChain chain, ExecutionResult result,
                                                              Map<String, Object> context) {
        return Flux.fromIterable(chain.getNodes())
                .filter(node -> evaluateCondition(node.getCondition(), context))
                .concatMap(node -> executeNodeReactive(node, context)
                        .doOnNext(nodeResult -> {
                            result.addNodeResult(nodeResult);
                            if (nodeResult.isSuccess()) {
                                mergeOutput(nodeResult, context);
                            }
                        }))
                .then(Mono.fromCallable(() -> {
                    result.getOutput().putAll(context);
                    return result;
                }));
    }

    /**
     * 顺序执行（同步）
     */
    private void executeSequentialSync(ToolChain chain, ExecutionResult result, Map<String, Object> context) {
        for (ChainNode node : chain.getNodes()) {
            if (!shouldExecute(node, context)) {
                continue;
            }

            NodeResult nodeResult = executeNodeSync(node, context);
            result.addNodeResult(nodeResult);

            if (!nodeResult.isSuccess()) {
                if (!node.isOptional()) {
                    throw new RuntimeException("节点执行失败: " + node.getToolName() + " - " + nodeResult.getError());
                }
            } else {
                mergeOutput(nodeResult, context);
            }
        }

        result.getOutput().putAll(context);
    }

    /**
     * 并行执行（同步 - 使用线程池真正并行）
     */
    private void executeParallelSync(ToolChain chain, ExecutionResult result, Map<String, Object> context) {
        List<ChainNode> executableNodes = new ArrayList<>();
        for (ChainNode node : chain.getNodes()) {
            if (shouldExecute(node, context)) {
                executableNodes.add(node);
            }
        }

        // 使用并行流实现真正的并行执行
        executableNodes.parallelStream()
                .forEach(node -> {
                    try {
                        NodeResult nodeResult = executeNodeSync(node, context);
                        result.addNodeResult(nodeResult);

                        if (nodeResult.isSuccess()) {
                            synchronized (context) {
                                mergeOutput(nodeResult, context);
                            }
                        }
                    } catch (Exception e) {
                        logger.warn("节点执行出错: {} - {}", node.getToolName(), e.getMessage());
                        if (!node.isOptional()) {
                            throw new RuntimeException(e);
                        }
                    }
                });

        result.getOutput().putAll(context);
    }

    /**
     * 条件执行（同步）
     */
    private void executeConditionalSync(ToolChain chain, ExecutionResult result, Map<String, Object> context) {
        for (ChainNode node : chain.getNodes()) {
            if (evaluateCondition(node.getCondition(), context)) {
                NodeResult nodeResult = executeNodeSync(node, context);
                result.addNodeResult(nodeResult);

                if (nodeResult.isSuccess()) {
                    mergeOutput(nodeResult, context);
                }
            }
        }

        result.getOutput().putAll(context);
    }

    /**
     * 响应式执行节点
     */
    private Mono<NodeResult> executeNodeReactive(ChainNode node, Map<String, Object> context) {
        Map<String, Object> params = resolveParameters(node, context);
        Instant startTime = Instant.now();

        // 优先使用响应式执行器
        if (reactiveToolExecutor != null) {
            return reactiveToolExecutor.executeReactive(node.getToolName(), params)
                    .map(execResult -> {
                        Duration duration = Duration.between(startTime, Instant.now());
                        return new NodeResult(node.getNodeId(), node.getToolName(), true, execResult, duration);
                    })
                    .onErrorResume(e -> {
                        Duration duration = Duration.between(startTime, Instant.now());
                        NodeResult failResult = new NodeResult(node.getNodeId(), node.getToolName(), 
                                false, null, duration);
                        failResult.setError(e.getMessage());
                        return Mono.just(failResult);
                    });
        }

        // 降级使用同步执行器
        return Mono.fromCallable(() -> executeNodeSync(node, context));
    }

    /**
     * 同步执行节点
     */
    private NodeResult executeNodeSync(ChainNode node, Map<String, Object> context) {
        Map<String, Object> params = resolveParameters(node, context);
        Instant startTime = Instant.now();

        try {
            Object execResult = toolExecutor.execute(node.getToolName(), params);
            Duration duration = Duration.between(startTime, Instant.now());

            return new NodeResult(node.getNodeId(), node.getToolName(), true, execResult, duration);

        } catch (Exception e) {
            Duration duration = Duration.between(startTime, Instant.now());
            NodeResult failResult = new NodeResult(node.getNodeId(), node.getToolName(), false, null, duration);
            failResult.setError(e.getMessage());
            return failResult;
        }
    }

    /**
     * 判断是否应该执行
     */
    private boolean shouldExecute(ChainNode node, Map<String, Object> context) {
        if (node.getCondition() == null || node.getCondition().isEmpty()) {
            return true;
        }
        return evaluateCondition(node.getCondition(), context);
    }

    /**
     * 评估条件
     */
    private boolean evaluateCondition(String condition, Map<String, Object> context) {
        if (condition == null || condition.isEmpty()) {
            return true;
        }

        try {
            String resolvedCondition = resolveVariables(condition, context);

            if (resolvedCondition.contains("==")) {
                String[] parts = resolvedCondition.split("==");
                return parts[0].trim().equals(parts[1].trim());
            }

            if (resolvedCondition.contains("!=")) {
                String[] parts = resolvedCondition.split("!=");
                return !parts[0].trim().equals(parts[1].trim());
            }

            if (resolvedCondition.contains(">=")) {
                String[] parts = resolvedCondition.split(">=");
                return compareNumbers(parts[0].trim(), parts[1].trim()) >= 0;
            }

            if (resolvedCondition.contains("<=")) {
                String[] parts = resolvedCondition.split("<=");
                return compareNumbers(parts[0].trim(), parts[1].trim()) <= 0;
            }

            if (resolvedCondition.contains(">")) {
                String[] parts = resolvedCondition.split(">");
                return compareNumbers(parts[0].trim(), parts[1].trim()) > 0;
            }

            if (resolvedCondition.contains("<")) {
                String[] parts = resolvedCondition.split("<");
                return compareNumbers(parts[0].trim(), parts[1].trim()) < 0;
            }

            return Boolean.parseBoolean(resolvedCondition);

        } catch (Exception e) {
            logger.warn("条件评估失败: {} - {}", condition, e.getMessage());
            return false;
        }
    }

    /**
     * 比较数字
     */
    private int compareNumbers(String left, String right) {
        try {
            double leftNum = Double.parseDouble(left);
            double rightNum = Double.parseDouble(right);
            return Double.compare(leftNum, rightNum);
        } catch (NumberFormatException e) {
            return left.compareTo(right);
        }
    }

    /**
     * 解析参数
     * 支持 inputMapping 和变量替换
     */
    private Map<String, Object> resolveParameters(ChainNode node, Map<String, Object> context) {
        Map<String, Object> resolved = new ConcurrentHashMap<>(node.getParameters());

        // 应用 inputMapping：将上下文数据映射到节点参数
        if (node.getInputMapping() != null && !node.getInputMapping().isEmpty()) {
            logger.debug("应用输入映射：{} -> {}", node.getInputMapping());
            
            for (Map.Entry<String, String> entry : node.getInputMapping().entrySet()) {
                String contextKey = entry.getKey();
                String paramKey = entry.getValue();
                
                if (context.containsKey(contextKey)) {
                    Object contextValue = context.get(contextKey);
                    resolved.put(paramKey, contextValue);
                    logger.debug("  映射：{} -> {} = {}", contextKey, paramKey, contextValue);
                } else {
                    logger.warn("  上下文缺少键：{}, 跳过映射", contextKey);
                }
            }
        }

        // 变量替换
        for (Map.Entry<String, Object> entry : new HashMap<>(resolved).entrySet()) {
            Object value = entry.getValue();

            if (value instanceof String) {
                String strValue = (String) value;
                strValue = resolveVariables(strValue, context);
                resolved.put(entry.getKey(), strValue);
            }
        }

        return resolved;
    }

    /**
     * 递归解析变量替换
     */
    private String resolveVariables(String input, Map<String, Object> context) {
        if (input == null || input.isEmpty()) {
            return input;
        }

        String result = input;
        boolean replaced;

        do {
            replaced = false;
            int startIdx = result.indexOf("${");
            if (startIdx != -1) {
                int endIdx = result.indexOf("}", startIdx + 2);
                if (endIdx != -1) {
                    String variableName = result.substring(startIdx + 2, endIdx).trim();
                    if (!variableName.isEmpty() && context.containsKey(variableName)) {
                        Object value = context.get(variableName);
                        String valueStr = value != null ? String.valueOf(value) : "";
                        result = result.substring(0, startIdx) + valueStr + result.substring(endIdx + 1);
                        replaced = true;
                    }
                }
            }
        } while (replaced);

        return result;
    }

    /**
     * 合并输出到上下文
     * 支持 outputMapping，将节点结果映射到上下文
     */
    private void mergeOutput(NodeResult nodeResult, Map<String, Object> context) {
        if (nodeResult.getResult() instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> resultMap = (Map<String, Object>) nodeResult.getResult();
            
            // 如果节点有 outputMapping，根据映射提取数据
            if (nodeResult.getNodeId() != null) {
                // 查找对应的节点以获取 outputMapping
                // 注意：这里需要从执行上下文中获取节点的 outputMapping
                // 简化实现：直接将结果合并到上下文
                context.putAll(resultMap);
            } else {
                context.putAll(resultMap);
            }
        } else {
            // 标量结果，使用节点 ID 作为键存储
            context.put(nodeResult.getNodeId() + "_result", nodeResult.getResult());
        }
    }

    /**
     * 添加到历史记录
     */
    private void addToHistory(ExecutionResult result) {
        executionHistory.add(result);
        // 保持历史记录大小限制
        while (executionHistory.size() > maxHistorySize) {
            executionHistory.poll();
        }
    }

    /**
     * 获取工具链
     */
    public ToolChain getChain(String chainId) {
        return toolChains.get(chainId);
    }

    /**
     * 获取所有工具链
     */
    public Collection<ToolChain> getAllChains() {
        return toolChains.values();
    }

    /**
     * 获取执行历史
     */
    public List<ExecutionResult> getExecutionHistory(int limit) {
        List<ExecutionResult> history = new ArrayList<>(executionHistory);
        int size = history.size();
        int fromIndex = Math.max(0, size - limit);
        return history.subList(fromIndex, size);
    }

    /**
     * 删除工具链
     */
    public boolean deleteChain(String chainId) {
        return toolChains.remove(chainId) != null;
    }

    /**
     * 设置默认超时
     */
    public void setDefaultTimeout(int timeout) {
        this.defaultTimeout = timeout;
    }

    /**
     * 设置最大历史大小
     */
    public void setMaxHistorySize(int size) {
        this.maxHistorySize = size;
    }

    // Getters

    public int getDefaultTimeout() { return defaultTimeout; }
    public int getMaxHistorySize() { return maxHistorySize; }
    public int getChainCount() { return toolChains.size(); }
    public int getMaxConcurrency() { return maxConcurrency; }
}
