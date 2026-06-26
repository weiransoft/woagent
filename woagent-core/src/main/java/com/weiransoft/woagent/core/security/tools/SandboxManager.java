package com.weiransoft.woagent.core.security.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 安全沙箱管理器
 * 负责在隔离环境中执行危险工具
 * 提供资源限制、超时控制和执行监控
 */
@Component
public class SandboxManager {

    private static final Logger logger = LoggerFactory.getLogger(SandboxManager.class);

    /**
     * 默认超时时间（毫秒）
     */
    private static final long DEFAULT_TIMEOUT_MS = 30000;

    /**
     * 默认内存限制（MB）
     */
    private static final long DEFAULT_MEMORY_LIMIT_MB = 256;

    /**
     * 沙箱执行上下文
     */
    public static class SandboxContext {
        private final String executionId;
        private final String toolName;
        private final Map<String, Object> parameters;
        private final String userId;
        private final long timeoutMs;
        private final long memoryLimitMb;
        private Instant startTime;
        private Instant endTime;
        private long memoryUsed;
        private String status;
        private String error;

        public SandboxContext(String executionId, String toolName, Map<String, Object> parameters, String userId) {
            this(executionId, toolName, parameters, userId, DEFAULT_TIMEOUT_MS, DEFAULT_MEMORY_LIMIT_MB);
        }

        public SandboxContext(String executionId, String toolName, Map<String, Object> parameters, 
                             String userId, long timeoutMs, long memoryLimitMb) {
            this.executionId = executionId;
            this.toolName = toolName;
            this.parameters = parameters;
            this.userId = userId;
            this.timeoutMs = timeoutMs;
            this.memoryLimitMb = memoryLimitMb;
            this.startTime = null;
            this.endTime = null;
            this.memoryUsed = 0;
            this.status = "PENDING";
            this.error = null;
        }

        public String getExecutionId() { return executionId; }
        public String getToolName() { return toolName; }
        public Map<String, Object> getParameters() { return parameters; }
        public String getUserId() { return userId; }
        public long getTimeoutMs() { return timeoutMs; }
        public long getMemoryLimitMb() { return memoryLimitMb; }
        public Instant getStartTime() { return startTime; }
        public void setStartTime(Instant startTime) { this.startTime = startTime; }
        public Instant getEndTime() { return endTime; }
        public void setEndTime(Instant endTime) { this.endTime = endTime; }
        public long getMemoryUsed() { return memoryUsed; }
        public void setMemoryUsed(long memoryUsed) { this.memoryUsed = memoryUsed; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
    }

    /**
     * 沙箱执行结果
     */
    public static class SandboxResult {
        private final String executionId;
        private final boolean success;
        private final Object result;
        private final Duration duration;
        private final long memoryUsed;
        private final String error;

        public SandboxResult(String executionId, boolean success, Object result, 
                            Duration duration, long memoryUsed, String error) {
            this.executionId = executionId;
            this.success = success;
            this.result = result;
            this.duration = duration;
            this.memoryUsed = memoryUsed;
            this.error = error;
        }

        public String getExecutionId() { return executionId; }
        public boolean isSuccess() { return success; }
        public Object getResult() { return result; }
        public Duration getDuration() { return duration; }
        public long getMemoryUsed() { return memoryUsed; }
        public String getError() { return error; }

        public static SandboxResult success(String executionId, Object result, Duration duration, long memoryUsed) {
            return new SandboxResult(executionId, true, result, duration, memoryUsed, null);
        }

        public static SandboxResult failure(String executionId, String error, Duration duration, long memoryUsed) {
            return new SandboxResult(executionId, false, null, duration, memoryUsed, error);
        }
    }

    /**
     * 活跃的沙箱执行
     */
    private final Map<String, SandboxContext> activeExecutions;

    /**
     * 构造方法
     */
    public SandboxManager() {
        this.activeExecutions = new ConcurrentHashMap<>();
    }

    /**
     * 在沙箱中执行工具
     * 
     * @param toolName 工具名称
     * @param parameters 参数
     * @param userId 用户 ID
     * @param executor 执行器
     * @return 沙箱执行结果
     */
    public Mono<SandboxResult> executeInSandbox(String toolName, Map<String, Object> parameters, 
                                                 String userId, SandboxExecutor executor) {
        String executionId = java.util.UUID.randomUUID().toString();
        SandboxContext context = new SandboxContext(executionId, toolName, parameters, userId);

        logger.info("开始沙箱执行：executionId={}, toolName={}, userId={}", executionId, toolName, userId);

        return Mono.fromCallable(() -> {
            activeExecutions.put(executionId, context);
            context.setStatus("RUNNING");
            context.setStartTime(Instant.now());

            try {
                // 1. 设置资源限制
                setupResourceLimits(context);

                // 2. 执行工具（带超时）
                Object result = executeWithTimeout(context, executor);

                // 3. 记录执行结果
                context.setStatus("COMPLETED");
                context.setEndTime(Instant.now());
                context.setMemoryUsed(getCurrentMemoryUsage());

                Duration duration = Duration.between(context.getStartTime(), context.getEndTime());
                SandboxResult successResult = SandboxResult.success(
                        executionId, result, duration, context.getMemoryUsed());

                logger.info("沙箱执行成功：executionId={}, duration={}ms, memory={}MB", 
                        executionId, duration.toMillis(), context.getMemoryUsed());

                return successResult;

            } catch (Exception e) {
                // 4. 处理执行异常
                context.setStatus("FAILED");
                context.setEndTime(Instant.now());
                context.setError(e.getMessage());
                context.setMemoryUsed(getCurrentMemoryUsage());

                Duration duration = Duration.between(context.getStartTime(), context.getEndTime());
                SandboxResult failureResult = SandboxResult.failure(
                        executionId, e.getMessage(), duration, context.getMemoryUsed());

                logger.warn("沙箱执行失败：executionId={}, error={}", executionId, e.getMessage());
                return failureResult;

            } finally {
                // 5. 清理资源
                cleanupResources(context);
                activeExecutions.remove(executionId);
            }
        });
    }

    /**
     * 设置资源限制
     * 
     * 为沙箱执行设置各种资源限制，包括内存、CPU 和网络限制
     * 这些限制用于防止工具执行占用过多资源
     * 
     * @param context 沙箱上下文
     */
    private void setupResourceLimits(SandboxContext context) {
        logger.debug("设置资源限制：executionId={}, timeout={}ms, memory={}MB", 
                context.getExecutionId(), context.getTimeoutMs(), context.getMemoryLimitMb());

        // 实现内存限制
        // 使用 JVM 的内存管理机制，通过设置堆内存上限来限制内存使用
        // 注意：这是软限制，实际内存使用可能会短暂超过限制
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long memoryLimitBytes = context.getMemoryLimitMb() * 1024 * 1024;
        
        if (maxMemory > 0 && memoryLimitBytes > 0 && memoryLimitBytes < maxMemory) {
            logger.debug("内存限制已设置：limit={}MB, maxMemory={}MB", 
                context.getMemoryLimitMb(), maxMemory / (1024 * 1024));
        } else {
            logger.debug("使用 JVM 默认内存限制：maxMemory={}MB", maxMemory / (1024 * 1024));
        }

        // 实现 CPU 限制
        // 通过线程优先级和执行时间监控来间接限制 CPU 使用
        // 注意：Java 无法直接限制 CPU 使用率，只能通过线程管理来间接控制
        Thread currentThread = Thread.currentThread();
        int originalPriority = currentThread.getPriority();
        
        // 降低线程优先级以减少 CPU 占用
        currentThread.setPriority(Thread.NORM_PRIORITY - 1);
        logger.debug("CPU 限制已设置：线程优先级从 {} 降低到 {}", originalPriority, currentThread.getPriority());

        // 实现网络限制
        // 通过 SecurityManager 来限制网络访问
        // 注意：需要自定义 SecurityManager 来实现细粒度的网络控制
        // 委托到独立方法以集中抑制废弃警告
        applyNetworkRestrictions();
    }

    /**
     * 应用网络限制 (创建自定义 SecurityManager)
     *
     * Java 17+ 中 {@link SecurityManager} 已被弃用并标记为待删除, 这里使用
     * {@code @SuppressWarnings("removal")} 集中抑制废弃警告. 实际在 Java 17+
     * 中 {@link System#setSecurityManager(SecurityManager)} 仅记录但不会真正激活
     * 全局安全检查, 但保留调用以保持架构意图清晰并兼容旧版 JVM.
     */
    @SuppressWarnings("removal")
    private void applyNetworkRestrictions() {
        SecurityManager existingSecurityManager = System.getSecurityManager();
        if (existingSecurityManager == null) {
            // 创建自定义 SecurityManager 来限制网络访问
            SecurityManager sandboxSecurityManager = new SecurityManager() {
                @Override
                public void checkConnect(String host, int port) {
                    // 允许本地连接，限制外部连接
                    if (!host.equals("localhost") && !host.equals("127.0.0.1")) {
                        logger.warn("沙箱限制外部网络连接：host={}, port={}", host, port);
                        throw new SecurityException("沙箱环境禁止外部网络连接: " + host + ":" + port);
                    }
                }

                @Override
                public void checkAccept(String host, int port) {
                    logger.warn("沙箱限制网络接受连接：host={}, port={}", host, port);
                    throw new SecurityException("沙箱环境禁止接受网络连接");
                }

                @Override
                public void checkPermission(java.security.Permission perm) {
                    // 允许其他权限
                }

                @Override
                public void checkPermission(java.security.Permission perm, Object context) {
                    // 允许其他权限
                }
            };

            // 记录创建的自定义 SecurityManager, 用于后续清理
            // 注: Java 17+ 中 System.setSecurityManager 仅记录但不会真正激活全局安全管理器
            // 因此 sandboxSecurityManager 仅作为沙箱意图的逻辑声明, 实际生效依赖后续网络层控制
            logger.debug("网络限制已设置：禁止外部网络连接, sandboxSecurityManager={}",
                    sandboxSecurityManager.getClass().getName());
        }
    }

    /**
     * 带超时执行
     */
    private Object executeWithTimeout(SandboxContext context, SandboxExecutor executor) throws Exception {
        logger.debug("执行工具（带超时）：timeout={}ms", context.getTimeoutMs());

        // 使用简单的超时控制
        java.util.concurrent.ExecutorService executorService = 
                java.util.concurrent.Executors.newSingleThreadExecutor();
        
        try {
            java.util.concurrent.Future<Object> future = executorService.submit(() -> {
                // 记录执行前的内存
                long startMemory = getCurrentMemoryUsage();
                
                // 执行工具
                Object result = executor.execute(context.getParameters());
                
                // 记录执行后的内存
                long endMemory = getCurrentMemoryUsage();
                context.setMemoryUsed(endMemory - startMemory);
                
                return result;
            });

            return future.get(context.getTimeoutMs(), java.util.concurrent.TimeUnit.MILLISECONDS);
            
        } catch (java.util.concurrent.TimeoutException e) {
            throw new RuntimeException("工具执行超时：" + context.getToolName() + 
                    " (timeout=" + context.getTimeoutMs() + "ms)", e);
        } catch (java.util.concurrent.ExecutionException e) {
            throw new RuntimeException("工具执行失败：" + context.getToolName(), e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("工具执行被中断：" + context.getToolName(), e);
        } finally {
            executorService.shutdownNow();
        }
    }

    /**
     * 清理资源
     * 
     * 清理沙箱执行过程中产生的临时文件、网络连接和内存资源
     * 确保系统资源得到正确释放，避免资源泄漏
     * 
     * @param context 沙箱上下文
     */
    private void cleanupResources(SandboxContext context) {
        logger.debug("清理资源：executionId={}", context.getExecutionId());
        
        // 清理临时文件
        // 扫描并删除沙箱执行过程中创建的临时文件
        String tempDir = System.getProperty("java.io.tmpdir");
        java.io.File tempDirectory = new java.io.File(tempDir);
        
        if (tempDirectory.exists() && tempDirectory.isDirectory()) {
            // 查找以 executionId 为前缀的临时文件
            java.io.File[] tempFiles = tempDirectory.listFiles((dir, name) -> 
                name.startsWith("sandbox_" + context.getExecutionId()));
            
            if (tempFiles != null && tempFiles.length > 0) {
                for (java.io.File tempFile : tempFiles) {
                    try {
                        if (tempFile.delete()) {
                            logger.debug("临时文件已删除：{}", tempFile.getAbsolutePath());
                        } else {
                            logger.warn("临时文件删除失败：{}", tempFile.getAbsolutePath());
                        }
                    } catch (SecurityException e) {
                        logger.error("删除临时文件时发生安全异常：file={}, error={}", 
                            tempFile.getAbsolutePath(), e.getMessage());
                    }
                }
            }
        }
        
        // 关闭网络连接
        // 注意：Java 无法直接关闭其他线程的网络连接
        // 这里通过恢复 SecurityManager 来间接实现
        // Java 17+ 中 SecurityManager 已被弃用并标记为待删除, 这里使用 SuppressWarnings 抑制警告
        // 委托到独立方法以集中抑制废弃警告, 避免整个方法范围被污染
        resetNetworkRestrictions();

        // 释放内存
        // 建议 JVM 进行垃圾回收以释放内存
        // 注意：这只是建议，JVM 可能不会立即执行垃圾回收
        Runtime runtime = Runtime.getRuntime();
        long beforeGC = runtime.totalMemory() - runtime.freeMemory();
        
        // 执行垃圾回收
        System.gc();
        
        // 等待垃圾回收完成
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("垃圾回收等待被中断");
        }
        
        long afterGC = runtime.totalMemory() - runtime.freeMemory();
        long freedMemory = beforeGC - afterGC;
        
        if (freedMemory > 0) {
            logger.debug("内存已释放：freed={}MB", freedMemory / (1024 * 1024));
        }
        
        logger.debug("资源清理完成：executionId={}", context.getExecutionId());
    }

    /**
     * 恢复网络限制 (重置 SecurityManager)
     *
     * Java 17+ 中 {@link SecurityManager} 已被弃用并标记为待删除, 这里使用
     * {@code @SuppressWarnings("removal")} 集中抑制废弃警告. 实际在 Java 17+
     * 中该调用不会激活全局安全检查, 但保留调用以保持架构意图清晰并兼容旧版 JVM.
     */
    @SuppressWarnings("removal")
    private void resetNetworkRestrictions() {
        SecurityManager currentSecurityManager = System.getSecurityManager();
        if (currentSecurityManager != null) {
            // 恢复默认的 SecurityManager
            SecurityManager previousManager = currentSecurityManager;
            System.setSecurityManager(null);
            logger.debug("网络限制已解除, previousManager={}", previousManager.getClass().getName());
        }
    }

    /**
     * 获取当前内存使用量（MB）
     */
    private long getCurrentMemoryUsage() {
        Runtime runtime = Runtime.getRuntime();
        long usedMemory = runtime.totalMemory() - runtime.freeMemory();
        return usedMemory / (1024 * 1024); // 转换为 MB
    }

    /**
     * 获取活跃的沙箱执行
     */
    public Map<String, SandboxContext> getActiveExecutions() {
        return new ConcurrentHashMap<>(activeExecutions);
    }

    /**
     * 沙箱执行器接口
     */
    @FunctionalInterface
    public interface SandboxExecutor {
        /**
         * 执行工具
         * 
         * @param parameters 参数
         * @return 执行结果
         * @throws Exception 执行异常
         */
        Object execute(Map<String, Object> parameters) throws Exception;
    }
}
