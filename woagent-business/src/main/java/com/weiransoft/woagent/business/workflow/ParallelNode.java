package com.weiransoft.woagent.business.workflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 并行执行节点
 * 同时执行多个子节点
 * 
 * 功能特性：
 * - 支持多节点并行执行
 * - 支持超时控制
 * - 支持失败策略（全部完成/任一失败即停止）
 * - 支持结果聚合
 * - 支持可配置线程池
 */
public class ParallelNode extends WorkflowNode {

    private static final Logger logger = LoggerFactory.getLogger(ParallelNode.class);

    /**
     * 并行执行的子节点列表
     */
    private final List<WorkflowNode> children;

    /**
     * 执行器服务
     */
    private ExecutorService executorService;

    /**
     * 线程池大小
     */
    private int threadPoolSize = -1;

    /**
     * 超时时间（毫秒）
     */
    private long timeoutMs = 60000;

    /**
     * 失败策略
     */
    private FailureStrategy failureStrategy = FailureStrategy.CONTINUE_ON_ERROR;

    /**
     * 是否已初始化执行器
     */
    private boolean executorInitialized = false;

    /**
     * 自定义线程工厂
     */
    private static class ParallelNodeThreadFactory implements ThreadFactory {
        private final AtomicInteger threadNumber = new AtomicInteger(1);
        private final String namePrefix;

        ParallelNodeThreadFactory(String nodeId) {
            this.namePrefix = "parallel-node-" + nodeId + "-thread-";
        }

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r);
            t.setName(namePrefix + threadNumber.getAndIncrement());
            t.setDaemon(true);
            if (t.getPriority() != Thread.NORM_PRIORITY) {
                t.setPriority(Thread.NORM_PRIORITY);
            }
            return t;
        }
    }

    /**
     * 失败策略枚举
     */
    public enum FailureStrategy {
        /**
         * 任一失败即停止所有执行
         */
        FAIL_FAST("快速失败", "任一子节点失败即停止"),

        /**
         * 出错继续执行其他节点
         */
        CONTINUE_ON_ERROR("继续执行", "子节点失败后继续执行其他节点"),

        /**
         * 等待所有节点完成
         */
        WAIT_ALL("等待全部", "等待所有节点完成");

        private final String displayName;
        private final String description;

        FailureStrategy(String displayName, String description) {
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
     * 并行执行结果
     */
    public static class ParallelResult {
        private final Map<String, Object> results = new ConcurrentHashMap<>();
        private final Map<String, String> errors = new ConcurrentHashMap<>();
        private final List<String> successNodes = new ArrayList<>();
        private final List<String> failedNodes = new ArrayList<>();
        private boolean allSuccess = true;
        private long executionTimeMs = 0;

        /**
         * 添加成功结果
         */
        public void addSuccess(String nodeId, Object result) {
            results.put(nodeId, result);
            successNodes.add(nodeId);
        }

        /**
         * 添加失败结果
         */
        public void addFailure(String nodeId, String error) {
            errors.put(nodeId, error);
            failedNodes.add(nodeId);
            allSuccess = false;
        }

        public Map<String, Object> getResults() {
            return results;
        }

        public Map<String, String> getErrors() {
            return errors;
        }

        public List<String> getSuccessNodes() {
            return successNodes;
        }

        public List<String> getFailedNodes() {
            return failedNodes;
        }

        public boolean isAllSuccess() {
            return allSuccess;
        }

        public long getExecutionTimeMs() {
            return executionTimeMs;
        }

        public void setExecutionTimeMs(long executionTimeMs) {
            this.executionTimeMs = executionTimeMs;
        }
    }

    /**
     * 构造方法
     * 
     * @param nodeId 节点 ID
     * @param name 节点名称
     */
    public ParallelNode(String nodeId, String name) {
        super(nodeId, name, "parallel");
        this.children = new ArrayList<>();
    }

    /**
     * 构造方法（带线程池）
     * 
     * @param nodeId 节点 ID
     * @param name 节点名称
     * @param threadPoolSize 线程池大小
     */
    public ParallelNode(String nodeId, String name, int threadPoolSize) {
        super(nodeId, name, "parallel");
        this.children = new ArrayList<>();
        this.threadPoolSize = threadPoolSize;
        this.executorService = createExecutorService(threadPoolSize);
        this.executorInitialized = true;
    }

    /**
     * 创建执行器服务
     * 
     * @param poolSize 线程池大小
     * @return 执行器服务
     */
    private ExecutorService createExecutorService(int poolSize) {
        if (poolSize <= 0) {
            // 使用默认大小：CPU 核心数
            poolSize = Runtime.getRuntime().availableProcessors();
        }
        
        logger.debug("创建并行节点线程池：nodeId={}, poolSize={}", getNodeId(), poolSize);
        return Executors.newFixedThreadPool(poolSize, new ParallelNodeThreadFactory(getNodeId()));
    }

    /**
     * 添加子节点
     * 
     * @param node 子节点
     * @return 当前节点（支持链式调用）
     */
    public ParallelNode addChild(WorkflowNode node) {
        children.add(node);
        return this;
    }

    /**
     * 设置超时时间
     * 
     * @param timeoutMs 超时时间（毫秒）
     * @return 当前节点（支持链式调用）
     */
    public ParallelNode setTimeout(long timeoutMs) {
        this.timeoutMs = timeoutMs;
        return this;
    }

    /**
     * 设置线程池大小
     * 
     * @param threadPoolSize 线程池大小
     * @return 当前节点（支持链式调用）
     */
    public ParallelNode setThreadPoolSize(int threadPoolSize) {
        this.threadPoolSize = threadPoolSize;
        // 如果已经初始化了执行器，需要重新创建
        if (executorInitialized && executorService != null) {
            executorService.shutdown();
            executorInitialized = false;
        }
        this.executorService = createExecutorService(threadPoolSize);
        this.executorInitialized = true;
        return this;
    }

    /**
     * 设置失败策略
     * 
     * @param strategy 失败策略
     * @return 当前节点（支持链式调用）
     */
    public ParallelNode setFailureStrategy(FailureStrategy strategy) {
        this.failureStrategy = strategy;
        return this;
    }

    /**
     * 执行并行节点
     * 
     * @param context 执行上下文
     * @return 并行执行结果
     */
    @Override
    public Object execute(Map<String, Object> context) {
        logger.info("开始执行并行节点：nodeId={}, children={}, strategy={}", 
                getNodeId(), children.size(), failureStrategy);
        
        // 确保执行器已初始化
        ensureExecutorInitialized();

        ParallelResult result = new ParallelResult();
        long startTime = System.currentTimeMillis();

        if (children.isEmpty()) {
            logger.warn("并行节点没有子节点：nodeId={}", getNodeId());
            result.setExecutionTimeMs(0);
            return result;
        }

        try {
            // 根据失败策略选择执行方式
            switch (failureStrategy) {
                case FAIL_FAST:
                    executeFailFast(context, result);
                    break;
                case CONTINUE_ON_ERROR:
                    executeContinueOnError(context, result);
                    break;
                case WAIT_ALL:
                    executeWaitAll(context, result);
                    break;
            }
            
            logger.info("并行节点执行完成：nodeId={}, success={}, failed={}, timeMs={}ms", 
                    getNodeId(), result.successNodes.size(), result.failedNodes.size(), 
                    result.getExecutionTimeMs());
        } catch (Exception e) {
            logger.error("并行节点执行异常：nodeId={}, error={}", getNodeId(), e.getMessage(), e);
            result.addFailure(getNodeId(), "并行执行异常: " + e.getMessage());
        }

        result.setExecutionTimeMs(System.currentTimeMillis() - startTime);
        return result;
    }

    /**
     * 快速失败执行
     */
    private void executeFailFast(Map<String, Object> context, ParallelResult result) 
            throws Exception {
        // 创建所有任务的 Future
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        
        for (WorkflowNode child : children) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                try {
                    Object childResult = child.execute(context);
                    result.addSuccess(child.getNodeId(), childResult);
                } catch (Exception e) {
                    result.addFailure(child.getNodeId(), e.getMessage());
                    throw new RuntimeException(e);
                }
            }, executorService);

            futures.add(future);
        }

        try {
            // 等待所有任务完成或任一失败
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            // 任一失败，取消所有任务
            futures.forEach(f -> f.cancel(true));
        }
    }

    /**
     * 继续执行（忽略错误）
     */
    private void executeContinueOnError(Map<String, Object> context, ParallelResult result) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (WorkflowNode child : children) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                try {
                    Object childResult = child.execute(context);
                    result.addSuccess(child.getNodeId(), childResult);
                } catch (Exception e) {
                    result.addFailure(child.getNodeId(), e.getMessage());
                }
            }, executorService);

            futures.add(future);
        }

        try {
            // 等待所有任务完成
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            result.addFailure(getNodeId(), "等待超时: " + e.getMessage());
        }
    }

    /**
     * 等待所有完成
     */
    private void executeWaitAll(Map<String, Object> context, ParallelResult result) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (WorkflowNode child : children) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                try {
                    Object childResult = child.execute(context);
                    result.addSuccess(child.getNodeId(), childResult);
                } catch (Exception e) {
                    result.addFailure(child.getNodeId(), e.getMessage());
                }
            }, executorService);

            futures.add(future);
        }

        try {
            // 等待所有任务完成，忽略中断
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            // 记录超时但继续等待
            result.addFailure(getNodeId(), "执行超时: " + e.getMessage());
        }
    }

    /**
     * 确保执行器已初始化
     */
    private void ensureExecutorInitialized() {
        if (!executorInitialized) {
            int poolSize = threadPoolSize;
            if (poolSize <= 0) {
                // 默认大小：根据子节点数量和 CPU 核心数动态决定
                poolSize = Math.max(1, Math.min(children.size(), Runtime.getRuntime().availableProcessors()));
            }
            
            logger.debug("初始化并行节点执行器：nodeId={}, poolSize={}", getNodeId(), poolSize);
            this.executorService = createExecutorService(poolSize);
            this.executorInitialized = true;
        }
    }

    /**
     * 关闭执行器
     */
    public void shutdown() {
        if (executorService != null && executorInitialized) {
            executorService.shutdown();
            try {
                if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                executorService.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * 获取子节点列表
     * 
     * @return 子节点列表
     */
    public List<WorkflowNode> getChildren() {
        return children;
    }

    /**
     * 获取超时时间
     * 
     * @return 超时时间（毫秒）
     */
    public long getTimeoutMs() {
        return timeoutMs;
    }

    /**
     * 获取失败策略
     * 
     * @return 失败策略
     */
    public FailureStrategy getFailureStrategy() {
        return failureStrategy;
    }
}
